package com.example.hamkit.data.reminder

import com.example.hamkit.data.satellite.SatellitePredictor
import com.example.hamkit.data.satellite.SourcedTLE
import kotlinx.coroutines.CancellationException
import java.time.Instant

/**
 * 单颗卫星「下一次可提醒的过境」规划器。
 *
 * 背景：提醒是链式的——每当一次过境提醒被闹钟触发，Receiver 就在无网络、
 * 无 WorkManager 的条件下用本地缓存 TLE 算出同一颗卫星的下一次过境并立刻排上闹钟。
 * 这个规划器同时被 Receiver（接力）与 ReminderRefreshWorker（兜底）复用，
 * 保证「白天模式」「提前量」等规则只有一份实现。
 *
 * 只做纯计算：不读写存储、不调度闹钟、不发通知。
 */

/** 白天提醒窗口的本地小时范围（与 [ReminderScheduler] 共用同一份判定，含两端）。 */
private const val DAYTIME_START_HOUR = 6
private const val DAYTIME_END_HOUR = 21

/**
 * 判断某个触发时刻是否落在「仅白天提醒」窗口内。
 *
 * 注：原实现放在 [ReminderScheduler] 内，抽到这里以便规划器与调度器共用。
 */
internal fun isWithinDaytimeWindow(
    triggerAtMillis: Long,
    settings: ReminderSettings,
): Boolean {
    if (settings.repeatMode != RepeatMode.DAYTIME_ONLY) return true
    val hour = Instant.ofEpochMilli(triggerAtMillis)
        .atZone(java.time.ZoneId.systemDefault())
        .hour
    return hour in DAYTIME_START_HOUR..DAYTIME_END_HOUR
}

object ReminderNextPassPlanner {

    /** 相邻两次过境之间留的缓冲，避免把刚刚结束的本次过境又当成下一次。 */
    private const val PASS_GAP_MS = 60_000L

    /** 连续白天模式跳过夜间候选项的最大轮数，防止异常 TLE 导致死循环。 */
    private const val MAX_ITERATIONS = 32

    /** 默认搜索窗口：7 天。 */
    const val DEFAULT_SEARCH_HOURS = 168

    /**
     * 计算下一项可提醒的过境。
     *
     * 处理两类需要“继续往后找”的情况：
     * 1. 预测器对正在境内的卫星会返回本次（AOS 已过去）——跳过到本次 LOS 之后再找；
     * 2. 仅白天模式下候选项的提醒时刻落在夜间——同样跳到该次 LOS 之后再找。
     *
     * @param sourcedTle  该卫星的 TLE
     * @param latitude    地面站纬度（度）
     * @param longitude   地面站经度（度）
     * @param altitude    地面站海拔（米），沿用现有预测链路的 0.0
     * @param afterMillis 预测起点（本次 LOS 之后），结果 AOS 必须严格晚于它
     * @param settings    提醒设置（提前量、白天模式）
     * @param name        卫星显示名回退值
     * @param enabled     生成项是否启用（保留用户原有状态）
     * @param searchHours 搜索窗口小时数
     * @return 下一次可提醒的 [ReminderItem]；窗口内没有、GEO 或异常时返回 null
     */
    suspend fun nextReminder(
        sourcedTle: SourcedTLE,
        latitude: Double,
        longitude: Double,
        afterMillis: Long,
        settings: ReminderSettings,
        name: String,
        enabled: Boolean,
        altitude: Double = 0.0,
        searchHours: Int = DEFAULT_SEARCH_HOURS,
    ): ReminderItem? {
        val predictor = SatellitePredictor()
        val leadMs = settings.leadMinutes.coerceIn(0, 1440) * 60_000L
        val deadlineMillis = afterMillis + searchHours.coerceAtLeast(1) * 3_600_000L
        var cursor = afterMillis
        var iterations = 0

        while (iterations < MAX_ITERATIONS && cursor < deadlineMillis) {
            iterations++

            // 搜索窗口随 cursor 缩短，避免窗口越界；向上取整保证最后一分钟也覆盖到
            val remainingHours = ((deadlineMillis - cursor + 3_599_999L) / 3_600_000L)
                .toInt().coerceAtLeast(1)

            val sat = try {
                predictor.predictUpcomingPasses(
                    sourcedTles = listOf(sourcedTle),
                    latitude = latitude,
                    longitude = longitude,
                    altitude = altitude,
                    hoursAhead = remainingHours,
                    now = Instant.ofEpochMilli(cursor),
                ).firstOrNull { it.catalogNumber == sourcedTle.tle.catalogNumber }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // TLE 异常或数值问题：放弃本次规划，由 Worker / 下次前台兜底
                return null
            } ?: return null

            // GEO/恒定可见卫星不是「过境」事件，现状提醒链路也不会为它建提醒项；
            // 继续循环只会每次拿到 AOS=now 的同一个结果，直接结束。
            if (sat.isGeo) return null

            val aosMillis = sat.aosTime.toEpochMilli()
            val losMillis = sat.losTime.toEpochMilli()

            // 预测器对在境卫星返回的是本次过境（AOS 已过去）；跳过本次往后找下一次。
            // 同时要求 AOS 严格晚于起点，避免把刚触发提醒的这一次又排一遍。
            if (aosMillis <= cursor) {
                cursor = losMillis + PASS_GAP_MS
                continue
            }

            // 仅白天提醒：触发时刻不在 6-21 点时跳过一次，继续向后找下一个白天过境
            if (!isWithinDaytimeWindow(aosMillis - leadMs, settings)) {
                cursor = losMillis + PASS_GAP_MS
                continue
            }

            return ReminderItem(
                catalogNumber = sat.catalogNumber,
                name = sat.name.ifBlank { name },
                aosTimeMillis = aosMillis,
                losTimeMillis = losMillis,
                maxElevation = sat.maxElevation,
                aosAzimuth = sat.aosAzimuth,
                losAzimuth = sat.losAzimuth,
                modes = sat.modes,
                enabled = enabled,
                maxElevationTimeMillis = sat.maxElevationTime?.toEpochMilli() ?: 0L,
            )
        }
        return null
    }
}
