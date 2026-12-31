package com.example.hamkit.ui.screen.ft8

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.hamkit.R
import com.example.hamkit.data.ft8.Ft8Band
import com.example.hamkit.data.ft8.Ft8QsoRecord
import com.example.hamkit.data.qso.QsoExportFormat
import com.example.hamkit.ui.theme.Radii
import com.example.hamkit.ui.util.QsoLogEvent
import com.example.hamkit.ui.util.QsoLogEventTracker
import com.example.hamkit.ui.viewmodel.QsoCallsignMatchMode
import com.example.hamkit.ui.viewmodel.QsoExportScope
import com.example.hamkit.ui.viewmodel.QsoTimeRange
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * QSO 通联日志（Miuix 版）的全部弹窗：新增/编辑、修改通联时间、放弃修改确认、
 * 自定义日期范围、导出。
 *
 * 从 [QsoLogScreen] 拆分出来，避免单文件过长；对外由页面组合调用。
 */

/**
 * 必填字段标记：Miuix TextField 的 label 是纯 String，无法在 label 内混色，
 * 在输入框 trailingIcon 位置放红色 `*`（与 Material 版 label 内嵌红星等价）。
 */
@Composable
private fun requiredMarkerMiuix(): @Composable () -> Unit = {
    Text(
        "*",
        color = colorScheme.error,
        style = MiuixTheme.textStyles.body1,
        modifier = Modifier.padding(end = 4.dp),
    )
}

/**
 * 新增 / 编辑弹窗。
 *
 * 表单按语义分三段（基本信息 / 通联信息 / 补充信息），必填项集中在第一段；
 * 字段错误就地显示在输入框下方；保存按钮固定在弹窗底部不随内容滚动。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QsoEditDialogMiuix(
    state: QsoLogFormState,
    onOpened: () -> Unit = {},
    onRequestClose: () -> Unit,
    onRequestTimeEdit: () -> Unit,
    onSave: (Ft8QsoRecord) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val record = state.original
    val context = LocalContext.current

    // 埋点：对话框组合即视为打开（record_edit_opened），仅触发一次
    DisposableEffect(record.id) {
        onOpened()
        onDispose { }
    }

    WindowDialog(
        show = true,
        title = stringResource(
            if (record.id == 0L) R.string.qso_log_add_title else R.string.qso_log_edit_title
        ),
        modifier = Modifier.widthIn(max = 560.dp),
        onDismissRequest = { onRequestClose() },
        content = {
            QsoLogImeGuard()
            Column {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .imeNestedScroll(),
                ) {
                    // ── 基本信息（必填） ──
                    QsoSectionHeaderMiuix(
                        title = stringResource(R.string.qso_log_section_basic),
                        badge = stringResource(R.string.qso_log_badge_required),
                    )
                    TextField(
                        value = state.callsign,
                        onValueChange = state::onCallsignChange,
                        label = stringResource(R.string.qso_log_field_callsign),
                        trailingIcon = requiredMarkerMiuix(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    QsoFieldErrorMiuix(state.callsignError)

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.qso_log_field_band_label),
                        style = MiuixTheme.textStyles.footnote1,
                        color = colorScheme.onSurfaceSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    QsoBandSelectorMiuix(
                        selected = state.band,
                        onSelect = state::onBandChange,
                    )

                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = state.freqMhz,
                        onValueChange = state::onFreqChange,
                        label = stringResource(R.string.qso_log_field_freq),
                        trailingIcon = requiredMarkerMiuix(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    QsoFieldErrorMiuix(state.freqError)
                    if (state.freqError == null && state.freqAutoFilled) {
                        QsoFieldHintMiuix(
                            text = stringResource(R.string.qso_log_freq_auto_filled),
                            color = colorScheme.onSurfaceSecondary,
                        )
                    }
                    if (state.bandFreqMismatch) {
                        QsoFieldHintMiuix(
                            text = stringResource(R.string.qso_log_freq_band_mismatch_inline),
                            color = colorScheme.error,
                        )
                    }

                    QsoDividerMiuix()

                    // ── 通联信息（可选） ──
                    QsoSectionHeaderMiuix(
                        title = stringResource(R.string.qso_log_section_qso),
                        badge = stringResource(R.string.qso_log_badge_optional),
                    )
                    TextField(
                        value = state.grid,
                        onValueChange = state::onGridChange,
                        label = stringResource(R.string.qso_log_field_grid),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextField(
                            value = state.reportSent,
                            onValueChange = state::onReportSentChange,
                            label = stringResource(R.string.qso_log_field_rst_sent),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        )
                        TextField(
                            value = state.reportReceived,
                            onValueChange = state::onReportReceivedChange,
                            label = stringResource(R.string.qso_log_field_rst_rcvd),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        )
                    }

                    QsoDividerMiuix()

                    // ── 补充信息 ──
                    QsoSectionHeaderMiuix(
                        title = stringResource(R.string.qso_log_section_extra),
                        badge = stringResource(R.string.qso_log_badge_optional),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.qso_log_field_time_label),
                                style = MiuixTheme.textStyles.body2,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = QsoTimeText.formatDateTime(state.qsoTime),
                                style = MiuixTheme.textStyles.footnote2,
                                color = colorScheme.onSurfaceSecondary,
                            )
                        }
                        TextButton(
                            text = stringResource(R.string.qso_log_time_now),
                            onClick = { state.onQsoTimeChange(System.currentTimeMillis()) },
                        )
                        TextButton(
                            text = stringResource(R.string.qso_log_time_edit),
                            onClick = { onRequestTimeEdit() },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.qso_log_field_complete),
                            style = MiuixTheme.textStyles.body2,
                            color = colorScheme.onSurface,
                        )
                        Spacer(Modifier.weight(1f))
                        Switch(checked = state.isComplete, onCheckedChange = state::onCompleteChange)
                    }
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = state.comment,
                        onValueChange = state::onCommentChange,
                        label = stringResource(R.string.qso_log_field_comment) + "（" +
                            stringResource(R.string.qso_log_field_comment_hint) + "）",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.qso_log_comment_counter,
                                state.comment.length,
                                QSO_COMMENT_MAX_LENGTH,
                            ),
                            style = MiuixTheme.textStyles.footnote2,
                            color = if (state.commentAtLimit) {
                                colorScheme.primary
                            } else {
                                colorScheme.onSurfaceSecondary
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                QsoDividerMiuix()

                // ── 固定底部操作区：保存按钮始终可见 ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    onDelete?.let {
                        TextButton(
                            text = stringResource(R.string.qso_log_delete),
                            onClick = it,
                            colors = ButtonDefaults.textButtonColors(
                                textColor = colorScheme.error,
                            ),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        text = stringResource(R.string.qso_log_cancel),
                        onClick = { onRequestClose() },
                    )
                    Spacer(Modifier.width(12.dp))
                    TextButton(
                        text = stringResource(R.string.qso_log_save),
                        onClick = {
                            if (!state.validate()) {
                                QsoLogEventTracker.log(QsoLogEvent.RecordSaveBlocked)
                                Toast.makeText(
                                    context,
                                    state.callsignError ?: state.freqError.orEmpty(),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@TextButton
                            }
                            QsoLogEventTracker.log(QsoLogEvent.RecordSavedFromDialog)
                            onSave(state.buildRecord())
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

/** 表单分区标题（带「必填 / 可选」角标） */
@Composable
private fun QsoSectionHeaderMiuix(title: String, badge: String) {
    Row(
        modifier = Modifier.padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.title3,
            color = colorScheme.onSurface,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = badge,
            style = MiuixTheme.textStyles.footnote2,
            color = colorScheme.onSurfaceSecondary,
            modifier = Modifier
                .background(
                    color = colorScheme.onSurfaceSecondary.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(Radii.Badge),
                )
                .padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

/** 字段级错误提示（就地显示，不用 Toast 代替） */
@Composable
private fun QsoFieldErrorMiuix(message: String?) {
    if (message == null) return
    Text(
        text = message,
        style = MiuixTheme.textStyles.footnote2,
        color = colorScheme.error,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

/** 字段级辅助 / 软提示 */
@Composable
private fun QsoFieldHintMiuix(text: String, color: Color) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote2,
        color = color,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun QsoDividerMiuix() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp)
            .height(1.dp)
            .background(colorScheme.onSurface.copy(alpha = 0.08f)),
    )
}

/** 频段选择：胶囊按行平铺，宽度自适应 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoBandSelectorMiuix(
    selected: Ft8Band,
    onSelect: (Ft8Band) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = 4,
    ) {
        Ft8Band.entries.forEach { band ->
            val isSelected = band == selected
            Button(
                onClick = { onSelect(band) },
                modifier = Modifier.weight(1f),
                colors = if (isSelected) {
                    ButtonDefaults.buttonColorsPrimary()
                } else {
                    ButtonDefaults.buttonColors(
                        color = colorScheme.onSurface.copy(alpha = 0.06f),
                        contentColor = colorScheme.onSurfaceSecondary,
                    )
                },
            ) {
                Text(band.displayName, style = MiuixTheme.textStyles.footnote2)
            }
        }
    }
}

/** 放弃未保存修改确认框 */
@Composable
internal fun QsoDiscardConfirmMiuix(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    WindowDialog(
        show = true,
        title = stringResource(R.string.qso_log_discard_title),
        onDismissRequest = onDismiss,
        content = {
            QsoLogImeGuard()
            Column {
                Text(
                    text = stringResource(R.string.qso_log_discard_message),
                    style = MiuixTheme.textStyles.body2,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.height(16.dp))
                Row {
                    TextButton(
                        text = stringResource(R.string.qso_log_discard_keep_editing),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(16.dp))
                    TextButton(
                        text = stringResource(R.string.qso_log_discard_confirm),
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

/**
 * 通联时间修改弹窗：文本输入 yyyy-MM-dd HH:mm，可一键设为现在。
 * 允许补录历史通联（此前新增记录的时间被强制为"现在"）。
 */
@Composable
internal fun QsoTimeEditDialogMiuix(
    initialMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var text by remember { mutableStateOf(QsoTimeText.formatDateTime(initialMs)) }
    val parsed = QsoTimeText.parseDateTime(text)
    val invalid = parsed == null

    WindowDialog(
        show = true,
        title = stringResource(R.string.qso_log_time_edit_title),
        onDismissRequest = onDismiss,
        content = {
            QsoLogImeGuard()
            Column {
                TextField(
                    value = text,
                    onValueChange = { text = sanitizeDateTimeInput(it) },
                    label = stringResource(R.string.qso_log_time_edit_hint),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                if (invalid) {
                    QsoFieldErrorMiuix(stringResource(R.string.qso_log_time_invalid))
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        text = stringResource(R.string.qso_log_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        text = stringResource(R.string.qso_log_time_now),
                        onClick = { onConfirm(System.currentTimeMillis()) },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        text = stringResource(R.string.qso_log_time_custom_confirm),
                        onClick = { parsed?.let(onConfirm) },
                        enabled = parsed != null,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

/**
 * 自定义日期范围弹窗（Miuix 版）：开始/结束日期各一个 yyyy-MM-dd 文本输入。
 * 校验：格式合法、开始 <= 结束；不合法时禁用确定按钮并就地提示原因。
 */
@Composable
internal fun QsoCustomRangeDialogMiuix(
    initialRange: Pair<Long, Long>?,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit,
) {
    var startText by remember {
        mutableStateOf(initialRange?.first?.let { QsoTimeText.formatDate(it) } ?: "")
    }
    var endText by remember {
        mutableStateOf(initialRange?.second?.let { QsoTimeText.formatDate(it) } ?: "")
    }

    val startStart = QsoTimeText.parseDateStart(startText)
    val endStart = QsoTimeText.parseDateStart(endText)
    val range = QsoTimeText.parseDateRange(startText, endText)
    val errorText = when {
        startText.isNotBlank() && startStart == null -> stringResource(R.string.qso_log_date_invalid)
        endText.isNotBlank() && endStart == null -> stringResource(R.string.qso_log_date_invalid)
        startStart != null && endStart != null && startStart > endStart ->
            stringResource(R.string.qso_log_date_range_invalid)

        else -> null
    }
    val dateHint = stringResource(R.string.qso_log_date_hint)

    WindowDialog(
        show = true,
        title = stringResource(R.string.qso_log_time_custom_title),
        onDismissRequest = onDismiss,
        content = {
            QsoLogImeGuard()
            Column {
                TextField(
                    value = startText,
                    onValueChange = { startText = sanitizeDateInput(it) },
                    label = "${stringResource(R.string.qso_log_time_custom_start)}（$dateHint）",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = endText,
                    onValueChange = { endText = sanitizeDateInput(it) },
                    label = "${stringResource(R.string.qso_log_time_custom_end)}（$dateHint）",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                if (errorText != null) {
                    QsoFieldErrorMiuix(errorText)
                }
                Spacer(Modifier.height(12.dp))
                Row {
                    TextButton(
                        text = stringResource(R.string.qso_log_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(20.dp))
                    TextButton(
                        text = stringResource(R.string.qso_log_time_custom_confirm),
                        onClick = { range?.let { onConfirm(it.first, it.second) } },
                        enabled = range != null,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

/**
 * 导出弹窗：格式（ADIF / XML）+ 范围（当前筛选 / 全部记录 / 所选），可保存到文件或分享。
 * 弹窗摘要直接说明"将导出多少条"，避免"子集冒充全量"。
 */
@Composable
internal fun QsoExportDialogMiuix(
    onDismiss: () -> Unit,
    filteredCount: Int,
    totalCount: Int,
    selectedCount: Int,
    selectedOnly: Boolean,
    filterCallsign: String,
    filterBand: Ft8Band?,
    timeRange: QsoTimeRange,
    customRange: Pair<Long, Long>?,
    callsignMatchMode: QsoCallsignMatchMode,
    onSaveToFile: (QsoExportFormat, QsoExportScope) -> Unit,
    onShare: (QsoExportFormat, QsoExportScope) -> Unit,
) {
    var format by remember { mutableStateOf(QsoExportFormat.ADIF) }
    var scope by remember {
        mutableStateOf(
            if (selectedOnly) QsoExportScope.SELECTED else QsoExportScope.FILTERED
        )
    }
    fun countFor(target: QsoExportScope): Int = when (target) {
        QsoExportScope.FILTERED -> filteredCount
        QsoExportScope.ALL -> totalCount
        QsoExportScope.SELECTED -> selectedCount
    }
    val count = countFor(scope)

    val summary = buildFilterSummary(
        callsign = filterCallsign,
        band = filterBand,
        timeRange = timeRange,
        customRange = customRange,
        callsignMatchMode = callsignMatchMode,
    )
    val hasActiveFilters = filteredCount < totalCount

    // 埋点：导出格式 / 范围切换（仅在用户主动切换时记录）
    fun logFormatChange(f: QsoExportFormat) {
        QsoLogEventTracker.log(QsoLogEvent.ExportFormatChanged(f.name))
    }
    fun logScopeChange(target: QsoExportScope) {
        QsoLogEventTracker.log(
            QsoLogEvent.ExportScopeChanged(target.name.lowercase(), countFor(target))
        )
    }

    // 摘要文案：空 → 提示无可导出；筛选结果 → 明示匹配条数；
    // 全部 + 有活跃筛选 → 警告不受筛选限制；所选 → 明示选中条数
    val summaryText = when {
        count == 0 -> stringResource(R.string.qso_export_empty)
        scope == QsoExportScope.FILTERED ->
            stringResource(R.string.qso_export_confirm_filtered, filteredCount)
        scope == QsoExportScope.SELECTED ->
            stringResource(R.string.qso_export_confirm_selected, selectedCount)
        hasActiveFilters ->
            stringResource(R.string.qso_export_confirm_all_warning, totalCount)
        else -> stringResource(R.string.qso_log_count, totalCount)
    }
    val summaryColor = when {
        count == 0 -> colorScheme.error
        scope == QsoExportScope.ALL && hasActiveFilters -> colorScheme.error
        else -> colorScheme.onSurface
    }

    WindowDialog(
        show = true,
        title = stringResource(R.string.qso_log_export),
        summary = summaryText,
        summaryColor = summaryColor,
        modifier = Modifier.widthIn(max = 560.dp),
        onDismissRequest = onDismiss,
        content = {
            QsoLogImeGuard()
            Column {
                Text(
                    stringResource(R.string.qso_export_format),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colorScheme.onSurfaceSecondary,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QsoExportFormat.entries.forEach { f ->
                        ChoiceChipButton(
                            label = if (f == QsoExportFormat.ADIF) "ADIF (.adi)" else "XML (.xml)",
                            selected = format == f,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                format = f
                                logFormatChange(f)
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.qso_export_scope),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colorScheme.onSurfaceSecondary,
                )
                Spacer(Modifier.height(6.dp))
                if (selectedOnly) {
                    // 从「导出所选」进入：范围固定为多选集合，不再提供筛选/全量切换
                    Text(
                        text = stringResource(
                            R.string.qso_export_chip_count,
                            stringResource(R.string.qso_export_scope_selected),
                            selectedCount,
                        ),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colorScheme.onSurfaceSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = colorScheme.onSurface.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(8.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChipButton(
                            label = stringResource(
                                R.string.qso_export_chip_count,
                                stringResource(R.string.qso_export_scope_filtered),
                                filteredCount,
                            ),
                            selected = scope == QsoExportScope.FILTERED,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope = QsoExportScope.FILTERED
                                logScopeChange(QsoExportScope.FILTERED)
                            },
                        )
                        ChoiceChipButton(
                            label = stringResource(
                                R.string.qso_export_chip_count,
                                stringResource(R.string.qso_export_scope_all),
                                totalCount,
                            ),
                            selected = scope == QsoExportScope.ALL,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope = QsoExportScope.ALL
                                logScopeChange(QsoExportScope.ALL)
                            },
                        )
                    }
                }
                // 两个范围条数不同 → 用强调色提示差异，避免"子集冒充全量"
                if (hasActiveFilters && !selectedOnly) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.qso_export_diff_warning, totalCount - filteredCount),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colorScheme.primary,
                    )
                }
                // 导出所选时不展示当前筛选条件，避免误以为仍受筛选影响
                if (!selectedOnly) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.qso_export_filter_summary, summary),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colorScheme.onSurfaceSecondary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row {
                    TextButton(
                        text = stringResource(R.string.qso_export_save),
                        onClick = { onSaveToFile(format, scope) },
                        enabled = count > 0,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                    Spacer(Modifier.width(20.dp))
                    TextButton(
                        text = stringResource(R.string.qso_export_share),
                        onClick = { onShare(format, scope) },
                        enabled = count > 0,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    )
}

@Composable
private fun ChoiceChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = if (selected) {
            ButtonDefaults.buttonColorsPrimary()
        } else {
            ButtonDefaults.buttonColors(
                color = colorScheme.onSurface.copy(alpha = 0.06f),
                contentColor = colorScheme.onSurfaceSecondary,
            )
        },
    ) {
        Text(label, style = MiuixTheme.textStyles.footnote1)
    }
}
