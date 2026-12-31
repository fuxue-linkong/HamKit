package com.example.hamkit.ui.screen.ft8

import com.example.hamkit.data.ft8.Ft8Band
import com.example.hamkit.ui.viewmodel.QsoLogUiState
import com.example.hamkit.ui.viewmodel.QsoTimeRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * QSO 日志共用工具单测：输入清洗、时间解析与范围、筛选计数与空态判定。
 */
class QsoLogCommonTest {

    @Test
    fun `呼号输入清洗转大写过滤非法字符并截断到 12 位`() {
        assertEquals("BG7SJU", sanitizeCallsignInput("bg7sju/"))
        assertEquals("ABCDEFGHIJKL", sanitizeCallsignInput("abcdefghijklmnop"))
    }

    @Test
    fun `网格输入清洗转大写仅字母数字最多 8 位`() {
        assertEquals("OM44", sanitizeGridInput("om-44"))
        assertEquals("ABCDEFGH", sanitizeGridInput("abcdefghijkl"))
    }

    @Test
    fun `报告输入清洗支持数字正负号与 R 最多 4 位`() {
        assertEquals("R-12", sanitizeRstInput("r-12!x"))
        assertEquals("+005", sanitizeRstInput("+00599"))
    }

    @Test
    fun `频率输入清洗仅保留数字小数点最多 10 位`() {
        assertEquals("14.074", sanitizeFrequencyInput("14.074 MHz"))
        assertEquals("14.0740000", sanitizeFrequencyInput("14.0740000999"))
    }

    @Test
    fun `日期与时间输入清洗限制字符集和长度`() {
        assertEquals("2026-12-31", sanitizeDateInput("2026-12-31x999"))
        assertEquals("2026-12-31 22:25", sanitizeDateTimeInput("2026-12-31 22:25abc999"))
    }

    @Test
    fun `时间文本解析与格式化往返一致`() {
        val ms = QsoTimeText.parseDateTime("2026-06-15 12:34")
        assertNotNull(ms)
        assertEquals("2026-06-15 12:34", QsoTimeText.formatDateTime(ms!!))
        assertNull(QsoTimeText.parseDateTime("2026-06-15"))
        assertNull(QsoTimeText.parseDateTime("not-a-date"))
    }

    @Test
    fun `日期范围解析要求合法格式且开始不晚于结束`() {
        val range = QsoTimeText.parseDateRange("2026-06-15", "2026-06-16")
        assertNotNull(range)
        assertEquals(QsoTimeText.parseDateStart("2026-06-15"), range!!.first)
        assertEquals(QsoTimeText.parseDateEnd("2026-06-16"), range.second)
        assertTrue(range.first < range.second)

        assertNull(QsoTimeText.parseDateRange("2026-06-16", "2026-06-15"))
        assertNull(QsoTimeText.parseDateRange("2026/06/15", "2026-06-16"))
        assertNull(QsoTimeText.parseDateRange("", "2026-06-16"))
    }

    @Test
    fun `生效筛选数量分别统计呼号频段与时间`() {
        assertEquals(0, qsoActiveFilterCount(QsoLogUiState()))
        assertEquals(1, qsoActiveFilterCount(QsoLogUiState(filterCallsign = "BG")))
        assertEquals(1, qsoActiveFilterCount(QsoLogUiState(filterBand = Ft8Band.BAND_20M)))
        assertEquals(1, qsoActiveFilterCount(QsoLogUiState(timeRange = QsoTimeRange.TODAY)))
        assertEquals(
            3,
            qsoActiveFilterCount(
                QsoLogUiState(
                    filterCallsign = "BG",
                    filterBand = Ft8Band.BAND_20M,
                    timeRange = QsoTimeRange.LAST_7_DAYS,
                )
            ),
        )
    }

    @Test
    fun `空态判定区分无记录仅呼号无结果与组合筛选无结果`() {
        assertEquals(
            QsoEmptyKind.NoRecords,
            qsoEmptyStateKind(
                QsoLogUiState(
                    records = emptyList(),
                    totalCount = 0,
                    filterCallsign = "BG",
                )
            ),
        )
        assertEquals(
            QsoEmptyKind.CallsignOnlyNoMatch,
            qsoEmptyStateKind(
                QsoLogUiState(
                    records = emptyList(),
                    totalCount = 3,
                    filterCallsign = "BG",
                )
            ),
        )
        // 呼号 + 其他筛选同时生效且为空时，不应误报为"仅呼号搜不到"
        assertEquals(
            QsoEmptyKind.NoMatch,
            qsoEmptyStateKind(
                QsoLogUiState(
                    records = emptyList(),
                    totalCount = 3,
                    filterCallsign = "BG",
                    filterBand = Ft8Band.BAND_20M,
                )
            ),
        )
        assertEquals(
            QsoEmptyKind.NoMatch,
            qsoEmptyStateKind(
                QsoLogUiState(
                    records = emptyList(),
                    totalCount = 3,
                    filterBand = Ft8Band.BAND_20M,
                )
            ),
        )
    }
}
