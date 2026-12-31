package com.example.hamkit.ui.screen.ft8

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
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

/**
 * QSO 通联日志（Material 3 版）的全部弹窗：新增/编辑、修改通联时间、放弃修改确认、
 * 自定义日期范围、导出。
 *
 * 与 [QsoLogDialogsMiuix] 行为与文案完全等价。
 */

/**
 * 必填字段 label：文本后追加红色 `*` 标记（Material 版）。
 *
 * Material3 OutlinedTextField 的 label 接受 @Composable，可直接给星号套 error 色。
 */
@Composable
private fun requiredLabelMaterial(label: String): AnnotatedString = buildAnnotatedString {
    append(label)
    withStyle(SpanStyle(color = MaterialTheme.colorScheme.error)) { append(" *") }
}

/** 字段级辅助 / 软提示 */
@Composable
private fun QsoFieldHintMaterial(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

/**
 * 新增 / 编辑弹窗。
 *
 * 表单按语义分三段（基本信息 / 通联信息 / 补充信息），必填项集中在第一段；
 * 字段错误就地显示在输入框下方；操作按钮固定在弹窗底部不随内容滚动。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QsoEditDialogMaterial(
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

    AlertDialog(
        onDismissRequest = { onRequestClose() },
        title = {
            Text(
                stringResource(
                    if (record.id == 0L) R.string.qso_log_add_title else R.string.qso_log_edit_title
                )
            )
        },
        text = {
            QsoLogImeGuard()
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imeNestedScroll()
            ) {
                // ── 基本信息（必填） ──
                QsoSectionHeaderMaterial(
                    title = stringResource(R.string.qso_log_section_basic),
                    badge = stringResource(R.string.qso_log_badge_required),
                )
                OutlinedTextField(
                    value = state.callsign,
                    onValueChange = state::onCallsignChange,
                    label = { requiredLabelMaterial(stringResource(R.string.qso_log_field_callsign)) },
                    placeholder = { Text(stringResource(R.string.qso_log_field_callsign_hint)) },
                    isError = state.callsignError != null,
                    supportingText = state.callsignError?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.qso_log_field_band_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                QsoBandSelectorMaterial(
                    selected = state.band,
                    onSelect = state::onBandChange,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.freqMhz,
                    onValueChange = state::onFreqChange,
                    label = { requiredLabelMaterial(stringResource(R.string.qso_log_field_freq)) },
                    placeholder = { Text(stringResource(R.string.qso_log_field_freq_hint)) },
                    isError = state.freqError != null,
                    supportingText = state.freqError?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (state.freqError == null && state.freqAutoFilled) {
                    QsoFieldHintMaterial(
                        text = stringResource(R.string.qso_log_freq_auto_filled),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.bandFreqMismatch) {
                    QsoFieldHintMaterial(
                        text = stringResource(R.string.qso_log_freq_band_mismatch_inline),
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

                // ── 通联信息（可选） ──
                QsoSectionHeaderMaterial(
                    title = stringResource(R.string.qso_log_section_qso),
                    badge = stringResource(R.string.qso_log_badge_optional),
                )
                OutlinedTextField(
                    value = state.grid,
                    onValueChange = state::onGridChange,
                    label = { Text(stringResource(R.string.qso_log_field_grid)) },
                    placeholder = { Text(stringResource(R.string.qso_log_field_grid_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.reportSent,
                        onValueChange = state::onReportSentChange,
                        label = { Text(stringResource(R.string.qso_log_field_rst_sent)) },
                        placeholder = { Text(stringResource(R.string.qso_log_field_rst_hint)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    OutlinedTextField(
                        value = state.reportReceived,
                        onValueChange = state::onReportReceivedChange,
                        label = { Text(stringResource(R.string.qso_log_field_rst_rcvd)) },
                        placeholder = { Text(stringResource(R.string.qso_log_field_rst_hint)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

                // ── 补充信息 ──
                QsoSectionHeaderMaterial(
                    title = stringResource(R.string.qso_log_section_extra),
                    badge = stringResource(R.string.qso_log_badge_optional),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.qso_log_field_time_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = QsoTimeText.formatDateTime(state.qsoTime),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = {
                        state.onQsoTimeChange(System.currentTimeMillis())
                    }) {
                        Text(stringResource(R.string.qso_log_time_now))
                    }
                    TextButton(onClick = { onRequestTimeEdit() }) {
                        Text(stringResource(R.string.qso_log_time_edit))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.qso_log_field_complete),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    Switch(
                        checked = state.isComplete,
                        onCheckedChange = state::onCompleteChange,
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.comment,
                    onValueChange = state::onCommentChange,
                    label = { Text(stringResource(R.string.qso_log_field_comment)) },
                    placeholder = { Text(stringResource(R.string.qso_log_field_comment_hint)) },
                    supportingText = {
                        Text(
                            text = stringResource(
                                R.string.qso_log_comment_counter,
                                state.comment.length,
                                QSO_COMMENT_MAX_LENGTH,
                            ),
                            color = if (state.commentAtLimit) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onDelete?.let { delete ->
                    TextButton(onClick = delete) {
                        Text(
                            text = stringResource(R.string.qso_log_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onRequestClose() }) {
                    Text(stringResource(R.string.qso_log_cancel))
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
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
                }) {
                    Text(stringResource(R.string.qso_log_save))
                }
            }
        },
    )
}

/** 表单分区标题（带「必填 / 可选」角标） */
@Composable
private fun QsoSectionHeaderMaterial(title: String, badge: String) {
    Row(
        modifier = Modifier.padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .background(
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(Radii.Badge),
                )
                .padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

/** 频段选择：胶囊按行平铺，宽度自适应 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoBandSelectorMaterial(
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
            FilterChip(
                selected = band == selected,
                onClick = { onSelect(band) },
                label = { Text(band.displayName) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** 放弃未保存修改确认框 */
@Composable
internal fun QsoDiscardConfirmMaterial(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qso_log_discard_title)) },
        text = {
            QsoLogImeGuard()
            Text(stringResource(R.string.qso_log_discard_message))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.qso_log_discard_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.qso_log_discard_keep_editing))
            }
        },
    )
}

/**
 * 通联时间修改弹窗：文本输入 yyyy-MM-dd HH:mm，可一键设为现在。
 * 允许补录历史通联（此前新增记录的时间被强制为"现在"）。
 */
@Composable
internal fun QsoTimeEditDialogMaterial(
    initialMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var text by remember { mutableStateOf(QsoTimeText.formatDateTime(initialMs)) }
    val parsed = QsoTimeText.parseDateTime(text)
    val invalid = parsed == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qso_log_time_edit_title)) },
        text = {
            QsoLogImeGuard()
            OutlinedTextField(
                value = text,
                onValueChange = { text = sanitizeDateTimeInput(it) },
                label = { Text(stringResource(R.string.qso_log_time_edit_hint)) },
                isError = invalid,
                supportingText = if (invalid) {
                    { Text(stringResource(R.string.qso_log_time_invalid)) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            )
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.qso_log_cancel))
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = { onConfirm(System.currentTimeMillis()) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.qso_log_time_now))
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = { parsed?.let(onConfirm) },
                    enabled = parsed != null,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.qso_log_time_custom_confirm))
                }
            }
        },
    )
}

/**
 * 自定义日期范围弹窗（Material 版）：开始/结束日期各一个 yyyy-MM-dd 文本输入。
 * 校验：格式合法、开始 <= 结束；不合法时禁用确定按钮并就地提示原因。
 */
@Composable
internal fun QsoCustomRangeDialogMaterial(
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qso_log_time_custom_title)) },
        text = {
            QsoLogImeGuard()
            Column {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = sanitizeDateInput(it) },
                    label = { Text(stringResource(R.string.qso_log_time_custom_start)) },
                    placeholder = { Text(dateHint) },
                    isError = errorText != null,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = sanitizeDateInput(it) },
                    label = { Text(stringResource(R.string.qso_log_time_custom_end)) },
                    placeholder = { Text(dateHint) },
                    isError = errorText != null,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                if (errorText != null) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { range?.let { onConfirm(it.first, it.second) } },
                enabled = range != null,
            ) {
                Text(stringResource(R.string.qso_log_time_custom_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.qso_log_cancel))
            }
        },
    )
}

/**
 * 导出弹窗：格式（ADIF / XML）+ 范围（当前筛选 / 全部记录 / 所选），可保存到文件或分享。
 * 摘要直接说明"将导出多少条"，避免"子集冒充全量"。
 */
@Composable
internal fun QsoExportDialogMaterial(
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qso_log_export)) },
        text = {
            QsoLogImeGuard()
            Column {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        count == 0 -> MaterialTheme.colorScheme.error
                        scope == QsoExportScope.ALL && hasActiveFilters ->
                            MaterialTheme.colorScheme.error

                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.qso_export_format),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QsoExportFormat.entries.forEach { f ->
                        QsoChoiceChipMaterial(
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
                    text = stringResource(R.string.qso_export_scope),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                if (selectedOnly) {
                    // 从「导出所选」进入：范围固定为多选集合
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = {
                            Text(
                                text = stringResource(
                                    R.string.qso_export_chip_count,
                                    stringResource(R.string.qso_export_scope_selected),
                                    selectedCount,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QsoChoiceChipMaterial(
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
                        QsoChoiceChipMaterial(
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
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                // 导出所选时不展示当前筛选条件，避免误以为仍受筛选影响
                if (!selectedOnly) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.qso_export_filter_summary, summary),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSaveToFile(format, scope) },
                enabled = count > 0,
            ) {
                Text(stringResource(R.string.qso_export_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onShare(format, scope) },
                enabled = count > 0,
            ) {
                Text(stringResource(R.string.qso_export_share))
            }
        },
    )
}

/** 导出弹窗里的二选一胶囊（格式 / 范围），语义上是单选，故用 FilterChip */
@Composable
private fun QsoChoiceChipMaterial(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, style = MaterialTheme.typography.labelSmall) },
        modifier = modifier,
    )
}
