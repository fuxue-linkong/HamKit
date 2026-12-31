package com.example.hamkit.ui.screen.ft8

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.hamkit.R
import com.example.hamkit.ui.viewmodel.QsoLogUiState
import com.example.hamkit.ui.viewmodel.QsoTimeRange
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
 * - 宽屏（≥ [wide]）：桌面 / 平板横屏。筛选区变为左侧常驻侧栏，记录列表双列。
 * - 紧凑（< [wide]）：手机。筛选区为列表上方可展开的筛选栏，记录列表单列。
 */
internal object QsoBreakpoints {
    /** 宽屏断点 */
    val wide: Dp = 840.dp

    /** 中等宽度断点（平板竖屏）：字段改为两列排布 */
    val medium: Dp = 600.dp
}

/**
 * 筛选条件 chip：标签文案 + 单独清除该条件的回调。
 *
 * 折叠态下用 chip 汇总"当前生效了哪些筛选"，每个 chip 可单独清除，
 * 避免"隐藏的筛选条件"让用户以为自己看的是全量。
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

    private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    /** "yyyy-MM-dd HH:mm" */
    fun formatDateTime(epochMs: Long): String =
        dateTimeFormatter.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMs))

    /** "yyyy-MM-dd" */
    fun formatDate(epochMs: Long): String =
        dateFormatter.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMs))

    /** "HH:mm" */
    fun formatTime(epochMs: Long): String =
        timeFormatter.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMs))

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

    /** 解析 "yyyy-MM-dd" → 当天 23:59:59.999（本地时区）的毫秒时间戳；非法返回 null */
    fun parseDateEnd(text: String): Long? =
        parseDateStart(text)?.plus(24L * 60 * 60 * 1000)?.minus(1)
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
 * 折叠态下用 chip 把"正在被什么条件过滤"显式摊开，
 * 避免用户以为看到的是全量记录（尤其配合导出时）。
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
        stringResource(
            R.string.qso_log_filter_chip_callsign,
            uiState.filterCallsign.trim().uppercase(),
        )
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
