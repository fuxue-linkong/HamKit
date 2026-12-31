package com.example.hamkit.ui.screen.ft8

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.hamkit.R
import com.example.hamkit.data.ft8.Ft8Band
import com.example.hamkit.data.ft8.QsoRecordValidator
import com.example.hamkit.data.qso.QsoExportFormat
import com.example.hamkit.data.qso.QsoExporter
import com.example.hamkit.ui.viewmodel.QsoCallsignMatchMode
import com.example.hamkit.ui.viewmodel.QsoExportScope
import com.example.hamkit.ui.viewmodel.QsoLogUiState
import com.example.hamkit.ui.viewmodel.QsoLogViewModel
import com.example.hamkit.ui.viewmodel.QsoPendingDelete
import com.example.hamkit.ui.viewmodel.QsoTimeRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 通联日志页共用的小工具：与 UI 主题无关，Miuix / Material 两套实现共享。
 */

/** 数据库里代表「未填写报告」的哨兵值（ADIF 中对应空 RST） */
internal const val QSO_REPORT_SENTINEL = "-99"

/** 备注最大长度 */
internal const val QSO_COMMENT_MAX_LENGTH = 60

/**
 * 响应式断点。
 *
 * - 宽屏（≥ [wide]）：桌面 / 平板横屏。筛选区变为左侧常驻侧栏，记录列表自适应双列。
 * - 紧凑（< [wide]）：手机。筛选区为列表上方可展开的筛选栏，记录列表单列。
 */
internal object QsoBreakpoints {
    /** 宽屏断点 */
    val wide: Dp = 840.dp

    /** 中等宽度断点（平板竖屏）：字段改为两列排布 */
    val medium: Dp = 600.dp
}

// ── 输入清洗（表单与筛选框共用，保证两套主题与状态层口径一致） ────────────

/** 呼号输入：转大写、仅字母数字、最多 12 位 */
internal fun sanitizeCallsignInput(value: String): String =
    value.uppercase()
        .filter { it in 'A'..'Z' || it in '0'..'9' }
        .take(QsoRecordValidator.CALLSIGN_MAX_LENGTH)

/** 网格输入：转大写、仅字母数字、最多 8 位 */
internal fun sanitizeGridInput(value: String): String =
    value.uppercase().filter { it.isLetterOrDigit() }.take(8)

/** RST 报告输入：转大写、仅数字 / + / - / R、最多 4 位 */
internal fun sanitizeRstInput(value: String): String =
    value.uppercase()
        .filter { it.isDigit() || it == '+' || it == '-' || it == 'R' }
        .take(4)

/** 频率输入（MHz）：仅数字与小数点、最多 10 位 */
internal fun sanitizeFrequencyInput(value: String): String =
    value.filter { it.isDigit() || it == '.' }.take(10)

/** 日期输入（yyyy-MM-dd）：仅数字与连字符、最多 10 位 */
internal fun sanitizeDateInput(value: String): String =
    value.filter { it.isDigit() || it == '-' }.take(10)

/** 日期时间输入（yyyy-MM-dd HH:mm）：仅数字、-、:、空格，最多 16 位 */
internal fun sanitizeDateTimeInput(value: String): String =
    value.filter { it.isDigit() || it == '-' || it == ':' || it == ' ' }.take(16)

/**
 * 筛选条件 chip：标签文案 + 单独清除该条件的回调。
 *
 * 折叠态下用 chip 汇总"当前生效了哪些筛选"，每个 chip 可单独清除，
 * 避免"隐藏的筛选条件"让用户以为自己看到的是全量记录（尤其配合导出时）。
 */
internal data class QsoFilterChip(
    /** 条件标识（callsign / band / time），用于埋点与去重 */
    val key: String,
    /** chip 上显示的文案 */
    val label: String,
    /** 单独清除该条件 */
    val onClear: () -> Unit,
)

/**
 * 通联时间 / 日期的格式化与解析（统一走本地时区）。
 *
 * 页面上所有时间文案（卡片、筛选摘要、编辑表单）都从这里取，
 * 避免各文件各写一套 DateTimeFormatter 导致格式漂移。
 */
internal object QsoTimeText {

    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val dateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /** "yyyy-MM-dd HH:mm" */
    fun formatDateTime(epochMs: Long): String =
        dateTimeFormatter.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMs))

    /** "yyyy-MM-dd" */
    fun formatDate(epochMs: Long): String =
        dateFormatter.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMs))

    /** 解析 "yyyy-MM-dd HH:mm" → 毫秒时间戳；非法返回 null */
    fun parseDateTime(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return try {
            LocalDateTime.parse(trimmed, dateTimeFormatter)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    /** 解析 "yyyy-MM-dd" → 当天 00:00（本地时区）的毫秒时间戳；非法返回 null */
    fun parseDateStart(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return try {
            LocalDate.parse(trimmed, dateFormatter)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 解析 "yyyy-MM-dd" → 当天最后一毫秒（本地时区）。
     *
     * 用「次日 00:00 减 1ms」而非「当日 00:00 + 24h - 1」，避免夏令时切换日误差。
     */
    fun parseDateEnd(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return try {
            LocalDate.parse(trimmed, dateFormatter)
                .plusDays(1)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli() - 1
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 解析一组 "yyyy-MM-dd" 起止日期为闭区间时间戳。
     * 非法格式或开始晚于结束时返回 null。
     */
    fun parseDateRange(startText: String, endText: String): Pair<Long, Long>? {
        val startStart = parseDateStart(startText) ?: return null
        val endStart = parseDateStart(endText) ?: return null
        if (startStart > endStart) return null
        val endEnd = parseDateEnd(endText) ?: return null
        return startStart to endEnd
    }
}

/**
 * 时间范围档位的短标签（用于 chip / 摘要）。
 * 全部时间返回 null（表示未启用该筛选）。
 */
@Composable
internal fun qsoTimeRangeLabel(
    timeRange: QsoTimeRange,
    customRange: Pair<Long, Long>?,
): String? = when (timeRange) {
    QsoTimeRange.ALL -> null
    QsoTimeRange.TODAY -> stringResource(R.string.qso_log_time_today)
    QsoTimeRange.LAST_7_DAYS -> stringResource(R.string.qso_log_time_7d)
    QsoTimeRange.LAST_30_DAYS -> stringResource(R.string.qso_log_time_30d)
    QsoTimeRange.CUSTOM -> customRange?.let { (start, end) ->
        stringResource(
            R.string.qso_log_time_custom_summary,
            QsoTimeText.formatDate(start),
            QsoTimeText.formatDate(end),
        )
    } ?: stringResource(R.string.qso_log_time_custom)
}

/**
 * 当前生效的筛选条件 → 可单独清除的 chip 列表。
 *
 * 呼号处于精确匹配时在 chip 上显式标注「精确」，避免折叠控件后看不出匹配语义。
 */
@Composable
internal fun buildQsoFilterChips(
    uiState: QsoLogUiState,
    onClearCallsign: () -> Unit,
    onClearBand: () -> Unit,
    onClearTime: () -> Unit,
): List<QsoFilterChip> {
    // stringResource 是 @Composable，必须先取好文案再组装列表
    val callsignLabel = if (uiState.filterCallsign.isNotBlank()) {
        val callsign = uiState.filterCallsign.trim().uppercase()
        if (uiState.callsignMatchMode == QsoCallsignMatchMode.EXACT) {
            stringResource(R.string.qso_log_filter_chip_callsign_exact, callsign)
        } else {
            stringResource(R.string.qso_log_filter_chip_callsign, callsign)
        }
    } else {
        null
    }
    val timeLabel = qsoTimeRangeLabel(uiState.timeRange, uiState.customRange)
    val bandLabel = uiState.filterBand?.displayName

    return buildList {
        callsignLabel?.let { add(QsoFilterChip("callsign", it, onClearCallsign)) }
        bandLabel?.let { add(QsoFilterChip("band", it, onClearBand)) }
        timeLabel?.let { add(QsoFilterChip("time", it, onClearTime)) }
    }
}

/** 生效中的筛选条件数量（用于筛选按钮上的角标） */
internal fun qsoActiveFilterCount(uiState: QsoLogUiState): Int {
    var count = 0
    if (uiState.filterCallsign.isNotBlank()) count++
    if (uiState.filterBand != null) count++
    if (uiState.timeRange != QsoTimeRange.ALL) count++
    return count
}

/** 空态类型：三种场景各自给出对应文案与下一步动作 */
internal enum class QsoEmptyKind {
    /** 一条记录都没有 */
    NoRecords,

    /** 仅启用了呼号筛选且无结果 */
    CallsignOnlyNoMatch,

    /** 其他筛选组合无结果 */
    NoMatch,
}

/**
 * 根据当前筛选结果判断空态类型。
 *
 * 只有「仅呼号筛选」时才展示"未找到匹配的呼号"；呼号 + 频段/时间组合无结果时
 * 归入通用无匹配，避免误导用户只清呼号却仍然为空。
 */
internal fun qsoEmptyStateKind(uiState: QsoLogUiState): QsoEmptyKind = when {
    uiState.totalCount == 0 -> QsoEmptyKind.NoRecords
    uiState.filterCallsign.isNotBlank() && qsoActiveFilterCount(uiState) == 1 ->
        QsoEmptyKind.CallsignOnlyNoMatch

    else -> QsoEmptyKind.NoMatch
}

/**
 * 汇总当前生效的筛选条件为一句可读摘要，供导出对话框展示。
 *
 * 与 ViewModel 的过滤语义保持一致：呼号空 / 频段 null / 时间 ALL 视为未启用。
 * 无任何生效条件时返回"无筛选"文案。
 */
@Composable
internal fun buildFilterSummary(
    callsign: String,
    band: Ft8Band?,
    timeRange: QsoTimeRange,
    customRange: Pair<Long, Long>? = null,
    callsignMatchMode: QsoCallsignMatchMode = QsoCallsignMatchMode.PREFIX,
): String {
    val parts = buildList {
        if (callsign.isNotBlank()) {
            val normalized = callsign.trim().uppercase()
            add(
                if (callsignMatchMode == QsoCallsignMatchMode.EXACT) {
                    stringResource(R.string.qso_export_filter_callsign_part_exact, normalized)
                } else {
                    stringResource(R.string.qso_export_filter_callsign_part, normalized)
                }
            )
        }
        band?.let { add(it.displayName) }
        qsoTimeRangeLabel(timeRange, customRange)?.let { add(it) }
    }.filter { it.isNotBlank() }
    return if (parts.isEmpty()) {
        stringResource(R.string.qso_export_filter_none)
    } else {
        parts.joinToString("，")
    }
}

// ── 导出 / 分享 / 删除提示的共用执行逻辑 ─────────────────────────────────

/**
 * 将导出内容写入 SAF 目标 Uri。
 * 返回 true 表示写入成功；流打开失败或写入抛异常返回 false。
 */
internal suspend fun writeQsoExport(
    context: Context,
    uri: Uri,
    viewModel: QsoLogViewModel,
    format: QsoExportFormat,
    scope: QsoExportScope,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val content = viewModel.buildExport(format, scope)
        context.contentResolver.openOutputStream(uri)?.use { output ->
            output.write(content.toByteArray(Charsets.UTF_8))
        } != null
    }.getOrDefault(false)
}

/**
 * 生成临时导出文件并通过 FileProvider 拉起系统分享面板。
 * 任一步骤失败返回 false，由调用方给出失败提示。
 */
internal suspend fun shareQsoExport(
    context: Context,
    viewModel: QsoLogViewModel,
    format: QsoExportFormat,
    scope: QsoExportScope,
    chooserTitle: String,
): Boolean {
    return try {
        val content = viewModel.buildExport(format, scope)
        val uri = withContext(Dispatchers.IO) {
            val file = File(context.cacheDir, QsoExporter.suggestFilename(format))
            file.writeText(content, Charsets.UTF_8)
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_STREAM, uri)
            setDataAndType(uri, format.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
        true
    } catch (_: Exception) {
        false
    }
}

/** 待撤销删除操作的 Snackbar 文案（单条显示呼号，批量显示条数） */
internal fun buildDeletedSnackbarMessage(context: Context, pending: QsoPendingDelete): String =
    if (pending.items.size == 1) {
        context.getString(
            R.string.qso_log_deleted_snackbar,
            pending.items.first().callsign,
        )
    } else {
        context.getString(R.string.qso_log_deleted_many_snackbar, pending.items.size)
    }
