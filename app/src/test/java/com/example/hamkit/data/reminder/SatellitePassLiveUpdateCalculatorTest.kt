package com.example.hamkit.data.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 卫星过境 Live Update 纯逻辑测试：阶段切换、进度条分段、TCA 打点、状态栏芯片文案、
 * 自适应刷新节拍与友好时长文案。
 */
class SatellitePassLiveUpdateCalculatorTest {

    private val aos = 1_000_000_000L
    private val los = aos + 10 * 60_000L // 10 分钟过境
    private val tca = aos + 4 * 60_000L  // 峰值在入境后 4 分钟

    private fun item(
        tcaMillis: Long = tca,
        aosMillis: Long = aos,
        losMillis: Long = los,
    ) = ReminderItem(
        catalogNumber = 25544,
        name = "ISS",
        aosTimeMillis = aosMillis,
        losTimeMillis = losMillis,
        maxElevation = 42.0,
        aosAzimuth = 128,
        losAzimuth = 300,
        modes = listOf("FM"),
        enabled = true,
        maxElevationTimeMillis = tcaMillis,
    )

    @Test
    fun `approaching phase starts at zero progress and counts down to AOS`() {
        val startedAt = aos - 10 * 60_000L // 提醒提前 10 分钟触发
        val snapshot = SatellitePassLiveUpdateCalculator.compute(
            item = item(),
            startedAtMillis = startedAt,
            nowMillis = startedAt,
        )

        assertEquals(PassLiveUpdatePhase.APPROACHING, snapshot.phase)
        assertEquals(0, snapshot.progress)
        assertEquals(SatellitePassLiveUpdateCalculator.PROGRESS_MAX, snapshot.progressMax)
        assertEquals(1, snapshot.segments.size)
        assertEquals(SatellitePassLiveUpdateCalculator.PROGRESS_MAX, snapshot.segments.single().length)
        assertEquals(SatellitePassLiveUpdateCalculator.COLOR_APPROACHING, snapshot.segments.single().colorArgb)
        assertTrue(snapshot.points.isEmpty())
        assertEquals(aos, snapshot.targetTimeMillis)
        assertEquals(10 * 60_000L, snapshot.remainingMillis)
        assertTrue(snapshot.shortCriticalText.length < 7)
    }

    @Test
    fun `approaching progress advances linearly to halfway at mid lead window`() {
        val startedAt = aos - 10 * 60_000L
        val snapshot = SatellitePassLiveUpdateCalculator.compute(
            item = item(),
            startedAtMillis = startedAt,
            nowMillis = startedAt + 5 * 60_000L,
        )

        assertEquals(PassLiveUpdatePhase.APPROACHING, snapshot.phase)
        assertEquals(500, snapshot.progress)
        assertEquals("5m", snapshot.shortCriticalText)
    }

    @Test
    fun `in pass phase splits segments at TCA and adds TCA milestone point`() {
        val mid = aos + 5 * 60_000L
        val snapshot = SatellitePassLiveUpdateCalculator.compute(
            item = item(),
            startedAtMillis = aos - 10 * 60_000L,
            nowMillis = mid,
        )

        assertEquals(PassLiveUpdatePhase.IN_PASS, snapshot.phase)
        assertEquals(500, snapshot.progress)
        assertEquals(2, snapshot.segments.size)
        assertEquals(
            SatellitePassLiveUpdateCalculator.SEGMENT_ASCENDING,
            snapshot.segments[0].id,
        )
        assertEquals(
            SatellitePassLiveUpdateCalculator.SEGMENT_DESCENDING,
            snapshot.segments[1].id,
        )
        // TCA 在 4/10 位置 → 400
        assertEquals(400, snapshot.segments[0].length)
        assertEquals(600, snapshot.segments[1].length)
        assertEquals(
            "所有段长度之和必须等于进度条最大值",
            snapshot.progressMax,
            snapshot.segments.sumOf { it.length },
        )
        val point = snapshot.points.single()
        assertEquals(SatellitePassLiveUpdateCalculator.POINT_TCA, point.id)
        assertEquals(400, point.position)
        assertEquals(SatellitePassLiveUpdateCalculator.COLOR_TCA_POINT, point.colorArgb)
        assertEquals(los, snapshot.targetTimeMillis)
        assertEquals(5 * 60_000L, snapshot.remainingMillis)
    }

    @Test
    fun `in pass phase without TCA degrades to a single segment without points`() {
        val snapshot = SatellitePassLiveUpdateCalculator.compute(
            item = item(tcaMillis = 0L),
            startedAtMillis = aos - 10 * 60_000L,
            nowMillis = aos + 2 * 60_000L,
        )

        assertEquals(PassLiveUpdatePhase.IN_PASS, snapshot.phase)
        assertEquals(200, snapshot.progress)
        assertEquals(1, snapshot.segments.size)
        assertEquals(SatellitePassLiveUpdateCalculator.SEGMENT_ASCENDING, snapshot.segments.single().id)
        assertEquals(SatellitePassLiveUpdateCalculator.PROGRESS_MAX, snapshot.segments.single().length)
        assertTrue(snapshot.points.isEmpty())
    }

    @Test
    fun `TCA outside pass window or at boundaries is ignored`() {
        assertEquals(
            null,
            SatellitePassLiveUpdateCalculator.computeTcaPosition(aos, los, aos),
        )
        assertEquals(
            null,
            SatellitePassLiveUpdateCalculator.computeTcaPosition(aos, los, los),
        )
        assertEquals(
            null,
            SatellitePassLiveUpdateCalculator.computeTcaPosition(aos, los, los + 5_000L),
        )
        assertEquals(
            null,
            SatellitePassLiveUpdateCalculator.computeTcaPosition(aos, los, 0L),
        )
        // 极端贴近 AOS 的 TCA 被钳制到 1，避免 0 长度段
        assertEquals(
            1,
            SatellitePassLiveUpdateCalculator.computeTcaPosition(aos, los, aos + 1L),
        )
        // 极端贴近 LOS 的 TCA 被钳制到 999
        assertEquals(
            999,
            SatellitePassLiveUpdateCalculator.computeTcaPosition(aos, los, los - 1L),
        )
    }

    @Test
    fun `ended phase reports full progress and zero remaining timeout`() {
        val ended = SatellitePassLiveUpdateCalculator.compute(
            item = item(),
            startedAtMillis = aos - 10 * 60_000L,
            nowMillis = los + 1L,
        )
        assertEquals(PassLiveUpdatePhase.ENDED, ended.phase)
        assertEquals(SatellitePassLiveUpdateCalculator.PROGRESS_MAX, ended.progress)
        assertEquals(0L, ended.timeoutAfterMillis)
        assertEquals(0L, ended.remainingMillis)
        assertEquals("已结束", ended.shortCriticalText)
    }

    @Test
    fun `timeoutAfterMillis covers LOS plus grace window`() {
        val snapshot = SatellitePassLiveUpdateCalculator.compute(
            item = item(),
            startedAtMillis = aos - 10 * 60_000L,
            nowMillis = los - 30_000L,
        )
        assertEquals(30_000L + SatellitePassLiveUpdateCalculator.POST_LOS_GRACE_MS, snapshot.timeoutAfterMillis)
    }

    @Test
    fun `short chip stays under 7 characters across all regimes`() {
        assertEquals("10m", SatellitePassLiveUpdateCalculator.formatShortChip(10 * 60_000L, inPass = false))
        assertEquals("1m", SatellitePassLiveUpdateCalculator.formatShortChip(60_000L, inPass = false))
        assertEquals("30s", SatellitePassLiveUpdateCalculator.formatShortChip(30_000L, inPass = false))
        assertEquals("余5m", SatellitePassLiveUpdateCalculator.formatShortChip(5 * 60_000L, inPass = true))
        assertEquals("余45s", SatellitePassLiveUpdateCalculator.formatShortChip(45_000L, inPass = true))
        assertEquals("余1h", SatellitePassLiveUpdateCalculator.formatShortChip(60 * 60_000L, inPass = true))
        listOf(
            30_000L, 45_000L, 5 * 60_000L, 30 * 60_000L, 2 * 3_600_000L,
        ).forEach { ms ->
            assertTrue(
                "芯片文案必须少于 7 个字符：${SatellitePassLiveUpdateCalculator.formatShortChip(ms, true)}",
                SatellitePassLiveUpdateCalculator.formatShortChip(ms, true).length < 7,
            )
        }
    }

    @Test
    fun `refresh delay is bursty near milestones and calmer far away`() {
        // 即将入境且距 AOS 超过 60 秒：15 秒一刷
        assertEquals(
            15_000L,
            SatellitePassLiveUpdateCalculator.nextRefreshDelayMs(item(), aos - 5 * 60_000L),
        )
        // 即将入境最后 60 秒内：2 秒一刷，且不跨过 AOS
        assertEquals(
            2_000L,
            SatellitePassLiveUpdateCalculator.nextRefreshDelayMs(item(), aos - 30_000L),
        )
        assertEquals(
            1_500L,
            SatellitePassLiveUpdateCalculator.nextRefreshDelayMs(item(), aos - 1_500L),
        )
        // 刚入境：5 秒一刷
        assertEquals(
            5_000L,
            SatellitePassLiveUpdateCalculator.nextRefreshDelayMs(item(), aos + 10_000L),
        )
        // 在境最后 60 秒：2 秒一刷
        assertEquals(
            2_000L,
            SatellitePassLiveUpdateCalculator.nextRefreshDelayMs(item(), los - 20_000L),
        )
        // 已结束：0
        assertEquals(
            0L,
            SatellitePassLiveUpdateCalculator.nextRefreshDelayMs(item(), los + 1_000L),
        )
    }

    @Test
    fun `friendly duration formatting is readable`() {
        assertEquals("30 秒", SatellitePassLiveUpdateCalculator.formatFriendlyDuration(29_600L))
        assertEquals("4 分钟", SatellitePassLiveUpdateCalculator.formatFriendlyDuration(4 * 60_000L))
        assertEquals("2 分 30 秒", SatellitePassLiveUpdateCalculator.formatFriendlyDuration(150_000L))
        assertEquals("1 小时 5 分", SatellitePassLiveUpdateCalculator.formatFriendlyDuration(65 * 60_000L))
        assertEquals("2 小时", SatellitePassLiveUpdateCalculator.formatFriendlyDuration(2 * 3_600_000L))
    }

    @Test
    fun `zero length pass is treated as ended instead of dividing by zero`() {
        val snapshot = SatellitePassLiveUpdateCalculator.compute(
            item = item(aosMillis = aos, losMillis = aos, tcaMillis = 0L),
            startedAtMillis = aos - 60_000L,
            nowMillis = aos,
        )
        assertEquals(PassLiveUpdatePhase.ENDED, snapshot.phase)
        assertEquals(0L, snapshot.timeoutAfterMillis)
        assertNotNull(snapshot.segments)
    }
}
