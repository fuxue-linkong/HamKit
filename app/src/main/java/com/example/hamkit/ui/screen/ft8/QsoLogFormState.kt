package com.example.hamkit.ui.screen.ft8

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.hamkit.data.ft8.Ft8Band
import com.example.hamkit.data.ft8.Ft8QsoRecord
import com.example.hamkit.data.ft8.QsoRecordValidator
import com.example.hamkit.data.qso.AdifExporter

/**
 * QSO 新增 / 编辑表单的状态容器。
 *
 * 与 UI 主题无关：Miuix 与 Material 两套弹窗共用同一份状态与校验规则，
 * 避免两处实现漂移。
 *
 * 设计要点：
 * 1. **哨兵值对用户不可见**：数据库用 [QSO_REPORT_SENTINEL]（"-99"）表示"未填报告"，
 *    表单里一律显示空串，输入框用 placeholder 提示格式，避免用户看到 "-99" 这种魔法值。
 * 2. **频率与频段的联动可预测**：切换频段时，只有在用户没有手动改过频率的情况下才回填
 *    频段默认频率；一旦用户手动输入过频率，后续切频段不再覆盖用户填的值，
 *    改为给出"与频段不一致"的软提示（不拦截保存）。
 * 3. **错误就地可见**：呼号 / 频率的校验结果保存在字段上（[callsignError] / [freqError]），
 *    UI 在对应输入框下方直接展示，而不是只弹一个转瞬即逝的 Toast。
 */
@Stable
class QsoLogFormState(
    /** 编辑前的原始记录；新增模式传入 id = 0 的空记录 */
    val original: Ft8QsoRecord,
    /** 字段变更回调（埋点用，field 为语义化字段名） */
    private val onFieldChange: (String) -> Unit = {},
) {

    // ── 表单字段 ──────────────────────────────────────────────────────────

    var callsign by mutableStateOf(original.callsign)
    var grid by mutableStateOf(original.grid ?: "")
    var reportSent by mutableStateOf(original.reportSent.takeIf { it != QSO_REPORT_SENTINEL }.orEmpty())
    var reportReceived by mutableStateOf(original.reportReceived.takeIf { it != QSO_REPORT_SENTINEL }.orEmpty())
    var band by mutableStateOf(original.band)
    var freqMhz by mutableStateOf(AdifExporter.formatMhz(original.freqHz))
    var comment by mutableStateOf(original.comment ?: "")
    var isComplete by mutableStateOf(original.isComplete)

    /** 通联时间戳；新增模式默认当前时刻，可改为历史时间以补录日志 */
    var qsoTime by mutableStateOf(original.qsoTime)

    // ── 校验 / 提示状态 ───────────────────────────────────────────────────

    /** 呼号字段级错误文案（null = 通过） */
    var callsignError by mutableStateOf<String?>(null)

    /** 频率字段级错误文案（null = 通过） */
    var freqError by mutableStateOf<String?>(null)

    /** 频率与所选频段偏差过大（软提示，不拦截保存） */
    var bandFreqMismatch by mutableStateOf(false)

    /** 用户是否手动改过频率：改过之后切换频段不再覆盖用户填的值 */
    private var freqTouched by mutableStateOf(false)

    /** 新增模式（id = 0） */
    val isAddMode: Boolean get() = original.id == 0L

    /** 备注是否已达长度上限 */
    val commentAtLimit: Boolean get() = comment.length >= QSO_COMMENT_MAX_LENGTH

    /** 表单是否被改动过（用于关闭时提示"放弃未保存的修改"） */
    val isDirty: Boolean
        get() = callsign != original.callsign ||
            grid != (original.grid ?: "") ||
            reportSent != original.reportSent.takeIf { it != QSO_REPORT_SENTINEL }.orEmpty() ||
            reportReceived != original.reportReceived.takeIf { it != QSO_REPORT_SENTINEL }.orEmpty() ||
            band != original.band ||
            freqMhz != AdifExporter.formatMhz(original.freqHz) ||
            comment != (original.comment ?: "") ||
            isComplete != original.isComplete ||
            qsoTime != original.qsoTime

    // ── 字段变更入口 ──────────────────────────────────────────────────────

    fun onCallsignChange(value: String) {
        callsign = value.uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .take(QsoRecordValidator.CALLSIGN_MAX_LENGTH)
        callsignError = null
        onFieldChange("callsign")
    }

    fun onGridChange(value: String) {
        grid = value.uppercase().filter { it.isLetterOrDigit() }.take(8)
        onFieldChange("grid")
    }

    fun onReportSentChange(value: String) {
        reportSent = value.uppercase()
            .filter { it.isDigit() || it == '+' || it == '-' || it == 'R' }
            .take(4)
        onFieldChange("report_sent")
    }

    fun onReportReceivedChange(value: String) {
        reportReceived = value.uppercase()
            .filter { it.isDigit() || it == '+' || it == '-' || it == 'R' }
            .take(4)
        onFieldChange("report_received")
    }

    /**
     * 切换频段：未手动改过频率时按频段回填默认频率；改过则保留用户输入，
     * 并重新计算"频率与频段是否偏离"的软提示。
     */
    fun onBandChange(next: Ft8Band) {
        band = next
        if (!freqTouched) {
            freqMhz = AdifExporter.formatMhz(next.freqHz)
            freqError = null
        }
        refreshBandMismatch()
        onFieldChange("band")
    }

    fun onFreqChange(value: String) {
        freqMhz = value.filter { it.isDigit() || it == '.' }.take(10)
        freqTouched = true
        freqError = null
        refreshBandMismatch()
        onFieldChange("freq")
    }

    fun onCommentChange(value: String) {
        if (value.length <= QSO_COMMENT_MAX_LENGTH) {
            comment = value
        }
        onFieldChange("comment")
    }

    fun onCompleteChange(value: Boolean) {
        isComplete = value
        onFieldChange("is_complete")
    }

    fun onQsoTimeChange(value: Long) {
        qsoTime = value
        onFieldChange("qso_time")
    }

    // ── 校验与提交 ────────────────────────────────────────────────────────

    /**
     * 校验全部硬约束（呼号 + 频率）。
     * 返回 true 表示可保存；返回 false 时字段级错误已写入 [callsignError] / [freqError]。
     */
    fun validate(): Boolean {
        val callsignProblem = QsoRecordValidator.validateCallsign(callsign)
        val (mhzValue, freqProblem) = QsoRecordValidator.validateFreqMhz(freqMhz)
        callsignError = callsignProblem
        freqError = freqProblem
        bandFreqMismatch = freqProblem == null && mhzValue != null &&
            QsoRecordValidator.isFreqFarFromBand(mhzValue, band)
        return callsignProblem == null && freqProblem == null
    }

    /** 校验通过后构造最终记录（字段归一化在此收口） */
    fun buildRecord(): Ft8QsoRecord {
        val mhz = freqMhz.toDoubleOrNull() ?: 0.0
        return original.copy(
            callsign = callsign.trim().uppercase(),
            grid = grid.trim().uppercase().ifEmpty { null },
            reportSent = reportSent.trim().ifBlank { QSO_REPORT_SENTINEL },
            reportReceived = reportReceived.trim().ifBlank { QSO_REPORT_SENTINEL },
            band = band,
            freqHz = (mhz * 1_000_000).toLong(),
            comment = comment.trim().ifEmpty { null },
            isComplete = isComplete,
            qsoTime = qsoTime,
        )
    }

    /** 按当前频段与频率重新计算一致性提示 */
    private fun refreshBandMismatch() {
        val mhz = freqMhz.toDoubleOrNull() ?: return
        bandFreqMismatch = QsoRecordValidator.isFreqFarFromBand(mhz, band)
    }
}
