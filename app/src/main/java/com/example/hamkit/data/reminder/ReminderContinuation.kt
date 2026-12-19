package com.example.hamkit.data.reminder

import android.content.Context
import com.example.hamkit.data.SettingsStore
import com.example.hamkit.data.satellite.SatelliteCacheStore

/**
 * 过境提醒的「自接力」协调器。
 *
 * 一次提醒被闹钟触发后，[ReminderReceiver] 在后台线程调用这里：
 * 用本地缓存的 TLE + 最后已知位置离线算出同一颗卫星的下一次过境，并立刻排上
 * 当前通道的下一个闹钟。整个过程不联网、不依赖 WorkManager/应用进程存活。
 *
 * 只用 Intent 里自带的本次过境信息作为起点（[ReminderItem.losTimeMillis]），
 * 不从 ReminderStore 读取当前项——另一通道可能已经把它更新成下一轮了。
 */
class ReminderContinuation(private val context: Context) {

    /**
     * 为下一次过境排当前通道的闹钟，并更新提醒项。
     *
     * @return true 表示已排上；无缓存 TLE / 无位置 / 预测无结果 / 已完成调度但被跳过时为 false
     */
    suspend fun scheduleNext(
        item: ReminderItem,
        channel: ReminderChannel,
        settings: ReminderSettings,
    ): Boolean {
        if (!settings.enabled || !item.enabled) return false

        val sourcedTle = SatelliteCacheStore(context).load()
            ?.tles
            ?.firstOrNull { it.tle.catalogNumber == item.catalogNumber }
            ?: return false

        val location = SettingsStore(context)
        if (!location.hasLastLocation()) return false

        // 起点取「本次 LOS 之后」与当前时间的较大值，避免把正在过境的本次又排一遍
        val afterMillis = maxOf(System.currentTimeMillis(), item.losTimeMillis + LOS_BUFFER_MS)

        val next = ReminderNextPassPlanner.nextReminder(
            sourcedTle = sourcedTle,
            latitude = location.lastLatitude,
            longitude = location.lastLongitude,
            afterMillis = afterMillis,
            settings = settings,
            name = item.name,
            enabled = item.enabled,
        ) ?: return false

        ReminderStore(context).upsertItem(next)
        return ReminderScheduler(context).scheduleForChannel(next, settings, channel)
    }

    companion object {
        /** 本次 LOS 与下一次预测起点之间的缓冲，防止毫秒级边界把本次当成下一次 */
        private const val LOS_BUFFER_MS = 60_000L
    }
}
