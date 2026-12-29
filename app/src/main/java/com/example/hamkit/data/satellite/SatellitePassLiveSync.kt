package com.example.hamkit.data.satellite

import kotlinx.coroutines.CancellationException
import java.time.Instant

/**
 * 过境 LOS 时间由 10 秒精度二分法给出，可能仍落在仰角刚过 0° 的瞬间。
 * 结束判定后至少再等这个缓冲，避免「刚结束的本次」被预测器再次当成在境过境返回。
 */
const val PASS_END_GUARD_MS = 15_000L

/**
 * 卫星过境的实时状态推进（纯逻辑，便于单测）。
 *
 * 页面打开期间由 MainViewModel 每秒调用一次：
 * - 即将过境的卫星在 AOS 前保持「不在境」；
 * - AOS 到 LOS 之间强制标记为「在境」；
 * - LOS 之后标记为「不在境」并列入 [PassLiveSyncResult.endedCatalogNumbers]，
 *   由调用方为这一颗卫星单独重算下一次过境。
 *
 * GEO 卫星（`isGeo == true`）是恒定可见语义，不参与上述过渡与重算。
 */
data class PassLiveSyncResult(
    val passes: List<SatelliteInfo>,
    /** 本次调用时已过境结束、需要重算下一次过境的卫星编号 */
    val endedCatalogNumbers: Set<Int>,
    /** 是否有可见性标志发生变化；false 时 [passes] 为原列表实例，避免无谓的状态写入 */
    val changed: Boolean,
)

/**
 * 按当前时刻校正每颗卫星过境的 `isCurrentlyVisible` 标志。
 */
fun syncSatellitePassVisibility(
    passes: List<SatelliteInfo>,
    nowMillis: Long,
): PassLiveSyncResult {
    var changed = false
    val ended = HashSet<Int>()
    val updated = passes.map { sat ->
        // GEO 保持预测器给出的恒定可见语义
        if (sat.isGeo) return@map sat

        val aosMillis = sat.aosTime.toEpochMilli()
        val losMillis = sat.losTime.toEpochMilli()
        val visibleNow = nowMillis >= aosMillis && nowMillis < losMillis
        if (nowMillis >= losMillis) ended.add(sat.catalogNumber)

        if (sat.isCurrentlyVisible != visibleNow) {
            changed = true
            sat.copy(isCurrentlyVisible = visibleNow)
        } else {
            sat
        }
    }
    return PassLiveSyncResult(
        passes = if (changed) updated else passes,
        endedCatalogNumbers = ended,
        changed = changed,
    )
}

/**
 * 用下一次过境替换/移除指定卫星的条目。
 *
 * @param next 为 null 时移除该星（预测窗口内没有下一次过境）
 */
fun replaceSatellitePass(
    passes: List<SatelliteInfo>,
    catalogNumber: Int,
    next: SatelliteInfo?,
): List<SatelliteInfo> {
    val existing = passes.any { it.catalogNumber == catalogNumber }
    return when {
        next == null -> if (existing) passes.filterNot { it.catalogNumber == catalogNumber } else passes
        existing -> passes.map { if (it.catalogNumber == catalogNumber) next else it }
        else -> passes + next
    }
}

/**
 * 求指定卫星在 [afterMillis] 时刻「尚未结束」的第一次过境：
 * 若此刻卫星正在过境，返回正在进行的本次（AOS 可能早于起点）；
 * 否则返回下一次未来过境。
 *
 * 用途：实时过境进度中，本次过境 LOS 之后为这一颗卫星补算下一次过境。
 * 页面长时间处于后台后恢复时，now 可能已经落在此后的某次过境中，
 * 这时必须返回「正在进行的本次」并标记为在境，而不是跳过它。
 * 只跳过在起点之前已经完全结束的过境。
 *
 * 不应用过境提醒的「仅白天」等业务设置，只做几何预测。
 *
 * @param hoursAhead 从 [afterMillis] 起算的搜索窗口（小时），与现有全量预测默认窗口一致
 * @return 可用过境；窗口内没有、GEO 或异常时返回 null
 */
suspend fun predictNextPassAfter(
    sourcedTle: SourcedTLE,
    latitude: Double,
    longitude: Double,
    afterMillis: Long,
    hoursAhead: Int = 48,
): SatelliteInfo? {
    val predictor = SatellitePredictor()
    val deadlineMillis = afterMillis + hoursAhead.coerceAtLeast(1) * 3_600_000L
    var cursor = afterMillis

    // 一般一次就命中；若起点正处在一次过境中，最多再重试两次
    repeat(3) {
        if (cursor >= deadlineMillis) return null

        val remainingHours = ((deadlineMillis - cursor + 3_599_999L) / 3_600_000L)
            .toInt().coerceAtLeast(1)
        val sat = try {
            predictor.predictUpcomingPasses(
                sourcedTles = listOf(sourcedTle),
                latitude = latitude,
                longitude = longitude,
                hoursAhead = remainingHours,
                now = Instant.ofEpochMilli(cursor),
            ).firstOrNull { it.catalogNumber == sourcedTle.tle.catalogNumber }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        } ?: return null

        // GEO/恒定可见卫星不是「一次过境」，继续找只会得到同一个结果
        if (sat.isGeo) return null

        val aosMillis = sat.aosTime.toEpochMilli()
        val losMillis = sat.losTime.toEpochMilli()

        // LOS 精度约 10 秒，刚结束的本次可能仍被预测器当成「在境」返回。
        // 已结束、或正处于最后 15 秒尾部的过境一律跳过并留出安全缓冲，
        // 保证本次结束后的立刻重算拿到的是下一次过境（而不是同一次）。
        val inEndingTail = aosMillis <= cursor && losMillis <= cursor + PASS_END_GUARD_MS
        if (losMillis <= cursor || inEndingTail) {
            cursor = maxOf(losMillis, cursor) + PASS_END_GUARD_MS
            return@repeat
        }
        return sat.copy(
            isCurrentlyVisible = aosMillis <= cursor && cursor < losMillis,
        )
    }
    return null
}
