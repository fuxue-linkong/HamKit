package com.example.hamkit.ui.screen.satellite

import com.example.hamkit.data.satellite.SatelliteInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * 过境实时展示相位与倒计时格式测试。
 */
class SatellitePassClockTest {

    private val formatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
    private val utc = ZoneOffset.UTC

    private fun pass(aos: Instant, los: Instant) = SatelliteInfo(
        name = "ISS",
        catalogNumber = 25544,
        modes = emptyList(),
        aosTime = aos,
        losTime = los,
        maxElevation = 42.0,
        aosAzimuth = 0,
        losAzimuth = 0,
    )

    private fun millis(text: String): Long = Instant.parse(text).toEpochMilli()

    @Test
    fun `no pass yields None`() {
        assertEquals(
            SatellitePassClockState.None,
            satellitePassClockState(null, millis("2026-08-09T10:00:00Z"), utc, formatter),
        )
    }

    @Test
    fun `before AOS shows upcoming with live countdown`() {
        val now = Instant.parse("2026-08-09T10:00:00Z")
        val state = satellitePassClockState(
            pass = pass(aos = Instant.parse("2026-08-09T10:01:30Z"), los = Instant.parse("2026-08-09T10:10:00Z")),
            nowMillis = now.toEpochMilli(),
            zone = utc,
            formatter = formatter,
        )
        assertEquals(
            SatellitePassClockState.Upcoming(aosText = "08-09 10:01", remainingText = "1:30"),
            state,
        )
    }

    @Test
    fun `between AOS and LOS shows in-pass with remaining time`() {
        val now = Instant.parse("2026-08-09T10:05:00Z")
        val state = satellitePassClockState(
            pass = pass(aos = Instant.parse("2026-08-09T10:00:00Z"), los = Instant.parse("2026-08-09T10:05:59Z")),
            nowMillis = now.toEpochMilli(),
            zone = utc,
            formatter = formatter,
        )
        assertEquals(
            SatellitePassClockState.InPass(losText = "08-09 10:05", remainingText = "0:59"),
            state,
        )
    }

    @Test
    fun `after LOS shows ended regardless of stale visibility flag`() {
        val now = Instant.parse("2026-08-09T10:10:01Z")
        val state = satellitePassClockState(
            // 即使预测快照仍标记为在境，实时相位也必须已经结束
            pass = pass(aos = Instant.parse("2026-08-09T10:00:00Z"), los = Instant.parse("2026-08-09T10:10:00Z"))
                .copy(isCurrentlyVisible = true),
            nowMillis = now.toEpochMilli(),
            zone = utc,
            formatter = formatter,
        )
        assertTrue(state is SatellitePassClockState.Ended)
    }

    @Test
    fun `remaining time uses m ss below one hour and h mm ss above`() {
        assertEquals("0:59", formatPassRemaining(59_999L))
        assertEquals("0:00", formatPassRemaining(-5_000L))
        assertEquals("1:00:00", formatPassRemaining(3_600_000L))
        assertEquals("1:01:01", formatPassRemaining(3_661_000L))
        assertEquals("47:59:59", formatPassRemaining(47L * 3600L * 1000L + 59L * 60_000L + 59_000L))
    }

    @Test
    fun `detail pass countdown reuses the same remaining formatter`() {
        val aos = Instant.parse("2026-08-09T11:00:00Z")
        val los = Instant.parse("2026-08-09T11:10:00Z")
        val before = Instant.parse("2026-08-09T10:00:00Z")

        assertEquals(
            "距 AOS 1:00:00",
            formatPassCountdown(aos, los, before.toEpochMilli()),
        )
        assertEquals(
            "在境 · 距 LOS 10:00",
            formatPassCountdown(aos, los, Instant.parse("2026-08-09T11:00:00Z").toEpochMilli()),
        )
        assertEquals(
            "过境已结束",
            formatPassCountdown(aos, los, Instant.parse("2026-08-09T11:10:01Z").toEpochMilli()),
        )
        assertEquals("", formatPassCountdown(null, null, before.toEpochMilli()))
    }

    @Test
    fun `pass progress is full at AOS and drains to zero at LOS`() {
        val aos = 100_000L
        val los = 200_000L
        val item = pass(Instant.ofEpochMilli(aos), Instant.ofEpochMilli(los))

        assertEquals(0f, satellitePassProgress(item, aos - 1L), 0f)
        assertEquals("入境瞬间满格", 1f, satellitePassProgress(item, aos), 0f)
        assertEquals("中点剩余一半", 0.5f, satellitePassProgress(item, aos + 50_000L), 1e-4f)
        assertEquals("剩余四分之一", 0.25f, satellitePassProgress(item, aos + 75_000L), 1e-4f)
        assertEquals("出境瞬间归零", 0f, satellitePassProgress(item, los), 0f)
        assertEquals("出境之后保持为零", 0f, satellitePassProgress(item, los + 1_000L), 0f)
        assertEquals("无过境时为零", 0f, satellitePassProgress(null, aos), 0f)
    }

    @Test
    fun `pass progress rejects zero-length or inverted interval`() {
        val at = Instant.parse("2026-08-09T10:00:00Z")
        assertEquals(
            0f,
            satellitePassProgress(pass(at, at), at.toEpochMilli()),
            0f,
        )
        assertEquals(
            0f,
            satellitePassProgress(
                pass(aos = Instant.parse("2026-08-09T10:10:00Z"), los = at),
                at.toEpochMilli(),
            ),
            0f,
        )
    }

    @Test
    fun `border stays opaque until the final 3 seconds`() {
        val duration = 480_000L // 8 分钟过境
        // 剩余 10 秒：进度 10/480，不在最后 3 秒内 → 完全不透明
        assertEquals(1f, satellitePassBorderAlpha(10_000f / duration.toFloat(), duration), 1e-4f)
        // 剩余 3 秒：刚好进入渐隐起点 → 仍为 1
        assertEquals(1f, satellitePassBorderAlpha(3_000f / duration.toFloat(), duration), 1e-4f)
        // 剩余 1.5 秒：淡到一半
        assertEquals(0.5f, satellitePassBorderAlpha(1_500f / duration.toFloat(), duration), 1e-4f)
        // 剩余 0.6 秒：淡到 0.2
        assertEquals(0.2f, satellitePassBorderAlpha(600f / duration.toFloat(), duration), 1e-4f)
        // 出境：透明
        assertEquals(0f, satellitePassBorderAlpha(0f, duration), 1e-4f)
        // 异常时长：透明，避免除零
        assertEquals(0f, satellitePassBorderAlpha(0.5f, 0L), 1e-4f)
    }

    @Test
    fun `short pass fades over its whole duration`() {
        // 过境不足 3 秒时按整段淡出
        assertEquals(0.5f, satellitePassBorderAlpha(0.5f, 1_500L), 1e-4f)
        assertEquals(0f, satellitePassBorderAlpha(0f, 1_500L), 1e-4f)
        assertEquals(1f, satellitePassBorderAlpha(1f, 1_500L), 1e-4f)
    }
}
