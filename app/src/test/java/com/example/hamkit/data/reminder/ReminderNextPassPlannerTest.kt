package com.example.hamkit.data.reminder

import com.example.hamkit.data.satellite.SourcedTLE
import com.example.hamkit.data.satellite.predict.SatellitePropagator
import com.example.hamkit.data.satellite.predict.TleElements
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone

/**
 * [ReminderNextPassPlanner] 的回归测试。
 *
 * 关键约束：
 * - 起点在本次 LOS 之后时，必须返回严格更晚的下一次过境，不能把刚刚触发的本次又返回；
 * - 仅白天模式下，返回项的提醒时刻必须落在 6-21 点本地时间。
 */
class ReminderNextPassPlannerTest {

    // 真实 ISS TLE（2026 年 220 日历元）
    private val sourcedTle = SourcedTLE(
        tle = TleElements.fromThreeLines(
            arrayOf(
                "ISS (ZARYA)",
                "1 25544U 98067A   26220.50489838  .00004539  00000+0  89319-4 0  9991",
                "2 25544  51.6323  41.1734 0007358  25.6275 334.5077 15.49385107579869"
            )
        ),
        source = "TEST",
    )

    private val latitude = 39.9
    private val longitude = 116.4

    // 2026-08-09 00:00 UTC
    private val afterMillis = Instant.parse("2026-08-09T00:00:00Z").toEpochMilli()

    @Test
    fun `next reminder is strictly after the given start`() = runBlocking {
        val next = ReminderNextPassPlanner.nextReminder(
            sourcedTle = sourcedTle,
            latitude = latitude,
            longitude = longitude,
            afterMillis = afterMillis,
            settings = ReminderSettings(leadMinutes = 10),
            name = "ISS",
            enabled = true,
        )

        assertNotNull("7 天内 ISS 应有下一次过境", next!!)
        assertTrue("下一次 AOS 必须严格晚于起点", next.aosTimeMillis > afterMillis)
        assertTrue("LOS 必须晚于 AOS", next.losTimeMillis > next.aosTimeMillis)
        assertTrue("应保留传入的启用状态", next.enabled)
        assertTrue("提醒项应记录 TCA 时刻（可用于进度条打点）", next.maxElevationTimeMillis > 0L)
    }

    @Test
    fun `daytime mode only returns passes whose reminder time is in the daytime window`() = runBlocking {
        // 固定时区，避免 CI 机器时区影响 6-21 点的判断
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val settings = ReminderSettings(leadMinutes = 10, repeatMode = RepeatMode.DAYTIME_ONLY)
            val next = ReminderNextPassPlanner.nextReminder(
                sourcedTle = sourcedTle,
                latitude = latitude,
                longitude = longitude,
                afterMillis = afterMillis,
                settings = settings,
                name = "ISS",
                enabled = true,
            )
            assertNotNull("7 天内应有白天过境", next!!)
            val triggerHour = Instant.ofEpochMilli(next.aosTimeMillis - 10 * 60_000L)
                .atZone(ZoneId.of("UTC"))
                .hour
            assertTrue("提醒触发小时应在 6-21，实际 $triggerHour", triggerHour in 6..21)
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun `in-pass moment is skipped and the following pass is returned`() = runBlocking {
        val inPass = findInPassMoment() ?: throw AssertionError("±12 小时内找不到在境时刻")
        val next = ReminderNextPassPlanner.nextReminder(
            sourcedTle = sourcedTle,
            latitude = latitude,
            longitude = longitude,
            afterMillis = inPass.toEpochMilli(),
            settings = ReminderSettings(leadMinutes = 10),
            name = "ISS",
            enabled = true,
        )

        assertNotNull("在境时刻之后仍应找到下一次过境", next!!)
        assertTrue(
            "返回的必须是当前本次之后的下一次过境，而不是正在进行的本次：" +
                "aos=${next.aosTimeMillis} inPass=${inPass.toEpochMilli()}",
            next.aosTimeMillis > inPass.toEpochMilli(),
        )
    }

    @Test
    fun `daytime window helper matches scheduler rule`() {
        val settings = ReminderSettings(repeatMode = RepeatMode.DAYTIME_ONLY)
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            fun millisAt(hour: Int): Long =
                Instant.parse("2026-08-09T00:00:00Z").plusSeconds(hour * 3600L).toEpochMilli()
            assertTrue(isWithinDaytimeWindow(millisAt(6), settings))
            assertTrue(isWithinDaytimeWindow(millisAt(21), settings))
            assertTrue(!isWithinDaytimeWindow(millisAt(5), settings))
            assertTrue(!isWithinDaytimeWindow(millisAt(22), settings))
            assertTrue(
                "非白天模式不受小时限制",
                isWithinDaytimeWindow(millisAt(23), ReminderSettings(repeatMode = RepeatMode.ALWAYS))
            )
        } finally {
            TimeZone.setDefault(original)
        }
    }

    /** 在 TLE 历元附近找一段北京可见的在境时刻。 */
    private fun findInPassMoment(): Instant? {
        val propagator = SatellitePropagator(sourcedTle.tle, latitude, longitude)
        val base = afterMillis
        val t = base
        val end = base + 24L * 60L * 60L * 1000L
        var cursor = t
        while (cursor <= end) {
            val el = propagator.getPosition(cursor)
                ?.let { Math.toDegrees(it.elevationRad) }
            if (el != null && el > 5.0) return Instant.ofEpochMilli(cursor)
            cursor += 2L * 60L * 1000L
        }
        return null
    }
}
