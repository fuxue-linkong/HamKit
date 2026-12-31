package com.example.hamkit.ui.screen.ft8

import com.example.hamkit.data.ft8.Ft8Band
import com.example.hamkit.data.ft8.Ft8QsoRecord
import com.example.hamkit.data.ft8.QsoRecordValidator
import com.example.hamkit.data.ft8.ValidationMessages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * QSO 编辑表单状态的单元测试。
 *
 * 覆盖改版中引入的关键行为：哨兵值对用户不可见、频段与频率的联动策略、
 * 字段级校验与提交归一化、未保存修改的判定。
 */
class QsoLogFormStateTest {

    private fun newRecord(
        id: Long = 0L,
        callsign: String = "BG7SJU",
        grid: String? = "OM44",
        reportSent: String = "-99",
        reportReceived: String = "-99",
        band: Ft8Band = Ft8Band.BAND_40M,
        freqHz: Long = 7_074_000L,
        comment: String? = null,
        isComplete: Boolean = false,
        qsoTime: Long = 1_700_000_000_000L,
    ) = Ft8QsoRecord(
        id = id,
        callsign = callsign,
        grid = grid,
        reportSent = reportSent,
        reportReceived = reportReceived,
        band = band,
        freqHz = freqHz,
        comment = comment,
        isComplete = isComplete,
        qsoTime = qsoTime,
    )

    @Test
    fun `报告哨兵值在表单里显示为空`() {
        val state = QsoLogFormState(newRecord())
        assertEquals("", state.reportSent)
        assertEquals("", state.reportReceived)
    }

    @Test
    fun `报告留空保存后回写哨兵值`() {
        val state = QsoLogFormState(newRecord())
        assertTrue(state.validate())
        assertEquals(QSO_REPORT_SENTINEL, state.buildRecord().reportSent)
        assertEquals(QSO_REPORT_SENTINEL, state.buildRecord().reportReceived)
    }

    @Test
    fun `报告输入后原样保存`() {
        val state = QsoLogFormState(newRecord())
        state.onReportSentChange("-12")
        state.onReportReceivedChange("-08")
        val record = state.buildRecord()
        assertEquals("-12", record.reportSent)
        assertEquals("-08", record.reportReceived)
    }

    @Test
    fun `呼号输入自动转大写并过滤非法字符`() {
        val state = QsoLogFormState(newRecord())
        state.onCallsignChange("bg7sju/")
        assertEquals("BG7SJU", state.callsign)
    }

    @Test
    fun `呼号超长被截断到上限`() {
        val state = QsoLogFormState(newRecord())
        state.onCallsignChange("ABCDEFGHIJKLMNOP")
        assertEquals(QsoRecordValidator.CALLSIGN_MAX_LENGTH, state.callsign.length)
    }

    @Test
    fun `未手动改过频率时切换频段自动回填频率`() {
        val state = QsoLogFormState(newRecord())
        state.onBandChange(Ft8Band.BAND_20M)
        assertEquals("14.074", state.freqMhz)
    }

    @Test
    fun `手动改过频率后切换频段不再覆盖用户输入`() {
        val state = QsoLogFormState(newRecord())
        state.onFreqChange("14.030")
        state.onBandChange(Ft8Band.BAND_40M)
        assertEquals("14.030", state.freqMhz)
    }

    @Test
    fun `频率远离频段时给出软提示但不拦截保存`() {
        val state = QsoLogFormState(newRecord(band = Ft8Band.BAND_20M, freqHz = 14_074_000L))
        state.onFreqChange("7.074")
        assertTrue(state.validate())
        assertTrue(state.bandFreqMismatch)
    }

    @Test
    fun `空呼号被拦截并写入字段级错误`() {
        val state = QsoLogFormState(newRecord(callsign = ""))
        assertFalse(state.validate())
        assertEquals(ValidationMessages.CALLSIGN_EMPTY, state.callsignError)
    }

    @Test
    fun `非法频率被拦截并写入字段级错误`() {
        val state = QsoLogFormState(newRecord())
        state.onFreqChange("")
        assertFalse(state.validate())
        assertNull(state.callsignError)
        assertEquals(ValidationMessages.FREQUENCY_INVALID, state.freqError)
    }

    @Test
    fun `修改字段后清除该字段的错误`() {
        val state = QsoLogFormState(newRecord(callsign = ""))
        assertFalse(state.validate())
        state.onCallsignChange("BG7SJU")
        assertNull(state.callsignError)
    }

    @Test
    fun `网格为空保存为 null 备注为空保存为 null`() {
        val state = QsoLogFormState(newRecord(grid = null, comment = null))
        val record = state.buildRecord()
        assertNull(record.grid)
        assertNull(record.comment)
    }

    @Test
    fun `网格自动转大写`() {
        val state = QsoLogFormState(newRecord(grid = null))
        state.onGridChange("om44")
        assertEquals("OM44", state.buildRecord().grid)
    }

    @Test
    fun `未修改时表单不算脏`() {
        val state = QsoLogFormState(newRecord())
        assertFalse(state.isDirty)
    }

    @Test
    fun `修改任一字段后表单变脏`() {
        val state = QsoLogFormState(newRecord())
        state.onCallsignChange("BG7TST")
        assertTrue(state.isDirty)
    }

    @Test
    fun `补充信息的时间可改 用于补录历史通联`() {
        val original = newRecord()
        val state = QsoLogFormState(original)
        state.onQsoTimeChange(original.qsoTime - 86_400_000L)
        assertTrue(state.isDirty)
        assertEquals(original.qsoTime - 86_400_000L, state.buildRecord().qsoTime)
    }

    @Test
    fun `备注超过上限时不写入`() {
        val state = QsoLogFormState(newRecord())
        state.onCommentChange("x".repeat(QSO_COMMENT_MAX_LENGTH))
        assertEquals(QSO_COMMENT_MAX_LENGTH, state.comment.length)
        assertTrue(state.commentAtLimit)
        // 超过上限的整段值被拒绝，保留上一次合法内容，不会静默截断成半截
        state.onCommentChange("y".repeat(QSO_COMMENT_MAX_LENGTH + 10))
        assertEquals(QSO_COMMENT_MAX_LENGTH, state.comment.length)
        assertEquals("x".repeat(QSO_COMMENT_MAX_LENGTH), state.comment)
    }

    @Test
    fun `构建记录时频率换算为赫兹`() {
        val state = QsoLogFormState(newRecord())
        state.onFreqChange("7.074")
        assertEquals(7_074_000L, state.buildRecord().freqHz)
    }

    @Test
    fun `保存保留原始记录的其他字段`() {
        val original = newRecord(id = 42L, comment = "原备注")
        val state = QsoLogFormState(original)
        state.onCallsignChange("BG7TST")
        val record = state.buildRecord()
        assertEquals(42L, record.id)
        assertEquals("原备注", record.comment)
        assertEquals("FT8", record.mode)
    }

    @Test
    fun `频段自动回填频率时置位提示并同时记录两个字段变更`() {
        val fields = mutableListOf<String>()
        val state = QsoLogFormState(newRecord(), onFieldChange = { fields += it })
        assertFalse(state.freqAutoFilled)

        state.onBandChange(Ft8Band.BAND_20M)
        assertEquals("14.074", state.freqMhz)
        assertTrue(state.freqAutoFilled)
        assertTrue(fields.contains("freq"))
        assertTrue(fields.contains("band"))

        state.onFreqChange("14.080")
        assertFalse(state.freqAutoFilled)
        assertEquals("14.080", state.freqMhz)
    }

    @Test
    fun `手动改过频率后切换频段不显示自动回填提示`() {
        val state = QsoLogFormState(newRecord())
        state.onFreqChange("14.030")
        state.onBandChange(Ft8Band.BAND_20M)
        assertEquals("14.030", state.freqMhz)
        assertFalse(state.freqAutoFilled)
    }

    @Test
    fun `拒绝超长备注时不触发字段变更回调`() {
        val fields = mutableListOf<String>()
        val state = QsoLogFormState(newRecord(), onFieldChange = { fields += it })
        state.onCallsignChange("BG7TST")
        state.onCommentChange("x".repeat(QSO_COMMENT_MAX_LENGTH + 1))
        assertEquals(listOf("callsign"), fields)
    }
}
