package com.example.hamkit.data.satellite

import com.example.hamkit.data.satellite.predict.SatellitePropagator
import com.example.hamkit.data.satellite.predict.TleElements
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * [syncSatellitePassVisibility] / [predictNextPassAfter] 的回归测试。
 *
 * 背景：卫星列表此前只在重新预测时翻转「在境」标志，过境结束后也不会自动
 * 推进到下一次；这里保证实时状态机在 AOS/LOS 边界的行为正确。
 */
class SatellitePassLiveSyncTest {

    private fun pass(
        catalog: Int,
        aosMillis: Long,
        losMillis: Long,
        visible: Boolean = false,
        geo: Boolean = false,
    ) = SatelliteInfo(
        name = "SAT-$catalog",
        catalogNumber = catalog,
        modes = emptyList(),
        aosTime = Instant.ofEpochMilli(aosMillis),
        losTime = Instant.ofEpochMilli(losMillis),
        maxElevation = 10.0,
        aosAzimuth = 0,
        losAzimuth = 0,
        isCurrentlyVisible = visible,
        isGeo = geo,
    )

    @Test
    fun `sync flips visibility at AOS and LOS and reports ended satellites`() {
        val now = 10_000L
        val upcoming = pass(1, aosMillis = 20_000L, losMillis = 30_000L)
        val inPass = pass(2, aosMillis = 5_000L, losMillis = 15_000L, visible = false)
        val ended = pass(3, aosMillis = 1_000L, losMillis = 9_000L, visible = true)
        val geo = pass(4, aosMillis = 1_000L, losMillis = 2_000L, visible = true, geo = true)

        val result = syncSatellitePassVisibility(listOf(upcoming, inPass, ended, geo), now)

        assertTrue("状态变化应标记 changed", result.changed)
        val byCatalog = result.passes.associateBy { it.catalogNumber }
        assertFalse("AOS 前应不在境", byCatalog.getValue(1).isCurrentlyVisible)
        assertTrue("AOS~LOS 之间应强制在境", byCatalog.getValue(2).isCurrentlyVisible)
        assertFalse("LOS 后应不再在境", byCatalog.getValue(3).isCurrentlyVisible)
        assertTrue("GEO 保持预测器的恒定可见语义", byCatalog.getValue(4).isCurrentlyVisible)

        assertEquals(
            "只有非 GEO 且已过 LOS 的卫星进入 ended 列表",
            setOf(3),
            result.endedCatalogNumbers,
        )
    }

    @Test
    fun `sync returns the original list instance when nothing changes`() {
        val now = 10_000L
        val list = listOf(
            pass(1, aosMillis = 20_000L, losMillis = 30_000L, visible = false),
            pass(2, aosMillis = 5_000L, losMillis = 15_000L, visible = true),
        )

        val result = syncSatellitePassVisibility(list, now)

        assertFalse(result.changed)
        assertSame("无变化时不应创建新列表触发重组", list, result.passes)
        assertTrue(result.endedCatalogNumbers.isEmpty())
    }

    @Test
    fun `replace replaces existing pass and removes when next is null`() {
        val old = pass(1, aosMillis = 1_000L, losMillis = 2_000L)
        val next = pass(1, aosMillis = 100_000L, losMillis = 200_000L)
        val other = pass(2, aosMillis = 3_000L, losMillis = 4_000L)
        val list = listOf(old, other)

        val replaced = replaceSatellitePass(list, catalogNumber = 1, next = next)
        assertEquals(listOf(next, other), replaced)

        val removed = replaceSatellitePass(replaced, catalogNumber = 1, next = null)
        assertEquals(listOf(other), removed)

        // 不存在的卫星且无下一次：不改列表
        val unchanged = replaceSatellitePass(list, catalogNumber = 99, next = null)
        assertSame(list, unchanged)
    }

    // ── predictNextPassAfter ──

    private val sourcedTle = SourcedTLE(
        tle = TleElements.fromThreeLines(
            arrayOf(
                "ISS (ZARYA)",
                "1 25544U 98067A   26220.50489838  .00004539  00000+0  89319-4 0  9991",
                "2 25544  51.6323  41.1734 0007358  25.6275 334.5077 15.49385107579869",
            )
        ),
        source = "TEST",
    )
    private val latitude = 39.9
    private val longitude = 116.4
    private val afterMillis = Instant.parse("2026-08-09T00:00:00Z").toEpochMilli()

    @Test
    fun `next pass is strictly after the given instant when not in pass`() = runBlocking {
        val start = findBelowHorizonMoment() ?: throw AssertionError("±12 小时内找不到不在境的时刻")
        val next = predictNextPassAfter(
            sourcedTle = sourcedTle,
            latitude = latitude,
            longitude = longitude,
            afterMillis = start.toEpochMilli(),
        )

        assertNotNull("48 小时内 ISS 应有下一次过境", next)
        assertTrue("不在境时返回的 AOS 必须严格晚于起点", next!!.aosTime.toEpochMilli() > start.toEpochMilli())
        assertTrue("LOS 必须晚于 AOS", next.losTime.isAfter(next.aosTime))
        assertFalse("下一次过境不应被标记为当前在境", next.isCurrentlyVisible)
    }

    @Test
    fun `if the reference instant is inside a pass that in-progress pass is returned`() = runBlocking {
        val inPass = findInPassMoment() ?: throw AssertionError("±12 小时内找不到在境时刻")
        val current = SatellitePredictor().predictUpcomingPasses(
            sourcedTles = listOf(sourcedTle),
            latitude = latitude,
            longitude = longitude,
            hoursAhead = 12,
            now = inPass,
        ).firstOrNull { it.catalogNumber == sourcedTle.tle.catalogNumber }
        assertNotNull("在境时刻应能预测到正在进行的本次过境", current)

        val result = predictNextPassAfter(
            sourcedTle = sourcedTle,
            latitude = latitude,
            longitude = longitude,
            afterMillis = inPass.toEpochMilli(),
        )

        assertNotNull("起点在境时应返回正在进行的本次过境，避免恢复页面后跳过它", result)
        val resultAos = result!!.aosTime.toEpochMilli()
        val resultLos = result.losTime.toEpochMilli()
        assertTrue("返回的过境在起点时尚未结束", resultLos > inPass.toEpochMilli())
        assertTrue("返回的过境在起点时已经开始", resultAos <= inPass.toEpochMilli())
        assertTrue(
            "在境本次应标记为可见",
            result.isCurrentlyVisible,
        )
    }

    @Test
    fun `just after a pass ends the next future pass is returned`() = runBlocking {
        val first = predictNextPassAfter(
            sourcedTle = sourcedTle,
            latitude = latitude,
            longitude = longitude,
            afterMillis = afterMillis,
        )
        assertNotNull(first)
        val afterFirstEnds = first!!.losTime.toEpochMilli() + 1_000L

        val next = predictNextPassAfter(
            sourcedTle = sourcedTle,
            latitude = latitude,
            longitude = longitude,
            afterMillis = afterFirstEnds,
        )

        assertNotNull("一次过境刚结束后应找到下一次未来过境", next)
        assertTrue(
            "刚结束的过境不能再次返回；AOS 应晚于起点",
            next!!.aosTime.toEpochMilli() > afterFirstEnds,
        )
        assertFalse("未来过境不应标记为在境", next.isCurrentlyVisible)
    }

    @Test
    fun `no pass within window returns null`() = runBlocking {
        // 用一个明显不可能在 48h 内过境的窗口反证：把纬度放到极地且用低倾角卫星
        // 用 TleParser 构造合法列宽/校验和的低倾角卫星，避免手工改列位引入噪声
        val (year, refEpoch) = TleParser.parseEpoch("2026-08-08 12:07:03")!!
        val line1 = TleParser.buildLine1(
            noradCatId = 90001,
            classification = "U",
            objectId = "1998-067A",
            year = year,
            refEpoch = refEpoch,
            meanMotionDot = 0.00010980,
            meanMotionDdot = 0.0,
            bstar = 0.00011606,
            ephemerisType = "0",
            elementSetNo = 999,
        )
        val line2 = TleParser.buildLine2(
            noradCatId = 90001,
            inclination = 0.5,
            raan = 247.4627,
            eccentricity = 0.0006703,
            argPerigee = 130.5360,
            meanAnomaly = 325.0288,
            meanMotion = 15.50028952,
            revAtEpoch = 9995,
        )
        val lowInclination = SourcedTLE(
            tle = TleElements.fromThreeLines(arrayOf("EQUATORIAL", line1, line2)),
            source = "TEST",
        )
        val result = predictNextPassAfter(
            sourcedTle = lowInclination,
            latitude = 80.0,
            longitude = 0.0,
            afterMillis = afterMillis,
        )
        assertNull("几何不可见的卫星应返回 null", result)
    }

    private fun findBelowHorizonMoment(): Instant? {
        val propagator = SatellitePropagator(sourcedTle.tle, latitude, longitude)
        val end = afterMillis + 24L * 60L * 60L * 1000L
        var cursor = afterMillis
        while (cursor <= end) {
            val el = propagator.getPosition(cursor)?.let { Math.toDegrees(it.elevationRad) }
            if (el != null && el < -5.0) return Instant.ofEpochMilli(cursor)
            cursor += 2L * 60L * 1000L
        }
        return null
    }

    private fun findInPassMoment(): Instant? {
        val propagator = SatellitePropagator(sourcedTle.tle, latitude, longitude)
        val end = afterMillis + 24L * 60L * 60L * 1000L
        var cursor = afterMillis
        while (cursor <= end) {
            val el = propagator.getPosition(cursor)?.let { Math.toDegrees(it.elevationRad) }
            if (el != null && el > 5.0) return Instant.ofEpochMilli(cursor)
            cursor += 2L * 60L * 1000L
        }
        return null
    }
}
