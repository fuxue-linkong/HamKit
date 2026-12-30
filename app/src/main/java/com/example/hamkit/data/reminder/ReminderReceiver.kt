package com.example.hamkit.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.hamkit.data.satellite.FavoriteSatellitesStore
import com.example.hamkit.data.satellite.SatelliteCategoryStore
import com.example.hamkit.data.wearable.WearableAlertDispatcher
import kotlinx.coroutines.runBlocking

/**
 * 接收 [AlarmManager] 触发的提醒广播。
 *
 * 由 [ReminderScheduler] 注册的闹钟触发，通过 Intent extra 携带提醒详情，
 * 构建并发送通知。
 *
 * 直接从 Intent extra 读取数据，避免 Receiver 内做 DB IO（10s 限制）。
 *
 * 无后台送达的关键：本次提醒发完后，会立刻调用 [ReminderContinuation] 用本地缓存
 * 离线预测同一颗卫星的下一次过境并排上当前通道的下一个闹钟（自接力），不再只依赖
 * 每天一次的 WorkManager 刷新。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // SharedPreferences 读取 + 通知构建/渠道创建属磁盘 IO，转后台线程避免主线程 ANR
        val pendingResult = goAsync()
        Thread {
            try {
                handleReminder(context.applicationContext, intent)
            } finally {
                // Robolectric 直接调用 onReceive 时 goAsync() 可能为 null；生产环境非空
                pendingResult?.finish()
            }
        }.start()
    }

    /**
     * 解析广播并完成「本次投递 + 下一次接力」。
     *
     * 抽成 internal 函数是为了让单元测试可以同步调用，避免依赖真实的后台线程；
     * 生产路径仍由 [onReceive] 在 goAsync 的后台线程中执行。
     */
    internal fun handleReminder(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRIGGER_REMINDER) return

        val catalogNumber = intent.getIntExtra(EXTRA_CATALOG, -1)
        if (catalogNumber < 0) return

        val name = intent.getStringExtra(EXTRA_NAME) ?: return
        val aosTimeMillis = intent.getLongExtra(EXTRA_AOS, 0L)
        if (aosTimeMillis <= 0L) return

        val item = ReminderItem(
            catalogNumber = catalogNumber,
            name = name,
            aosTimeMillis = aosTimeMillis,
            losTimeMillis = intent.getLongExtra(EXTRA_LOS, 0L),
            maxElevation = intent.getDoubleExtra(EXTRA_MAX_EL, 0.0),
            aosAzimuth = intent.getIntExtra(EXTRA_AOS_AZ, 0),
            losAzimuth = intent.getIntExtra(EXTRA_LOS_AZ, 0),
            modes = intent.getStringArrayExtra(EXTRA_MODES)?.toList() ?: emptyList(),
            enabled = true,
            maxElevationTimeMillis = intent.getLongExtra(EXTRA_TCA, 0L)
        )

        val store = ReminderStore(context)
        // 同一个 Receiver 服务两种闹钟：手机通知（AOS - leadMinutes）与
        // 手环提醒（AOS - 60s），用 extra 区分，避免再多注册一个 Receiver。
        val channel = intent.getStringExtra(EXTRA_CHANNEL) ?: CHANNEL_PHONE
        val channelEnum = if (channel == CHANNEL_WEARABLE) {
            ReminderChannel.WEARABLE
        } else {
            ReminderChannel.PHONE
        }

        val settings = try {
            store.loadSettings()
        } catch (e: Exception) {
            Log.w(TAG, "load reminder settings failed for $catalogNumber", e)
            return
        }

        // 复核提醒开关：调度注册后用户可能已关闭总开关或取消该星提醒，
        // 此时残留广播不应再弹通知，也不应继续接力
        if (!settings.enabled || !isReminderEnabled(context, catalogNumber)) {
            ReminderScheduler(context).cancelForChannel(catalogNumber, channelEnum)
            if (channelEnum == ReminderChannel.PHONE) {
                SatellitePassLiveUpdateService.cancelSatellite(context, catalogNumber)
            }
            return
        }

        // 手环未开启时，残留的手环广播既不投递也不接力；
        // 手机通道即使通知权限/构建异常导致本次不可见，也要继续排下一次
        val activeForChannel = channelEnum == ReminderChannel.PHONE || settings.wearableEnabled
        if (!activeForChannel) return

        try {
            if (channelEnum == ReminderChannel.WEARABLE) {
                WearableAlertDispatcher.get(context).dispatch(item)
            } else {
                val helper = ReminderNotificationHelper(context)
                // 渠道可能未创建（首次触发）或被用户修改，重新创建一次保证一致
                helper.createChannel(settings)
                // Android 16+：优先启动前台服务推进 Live Update（准备入境 → 在境 → LOS 收尾）；
                // 不满足条件（旧系统 / 后台启动受限）时退回一次性静态通知，保证不漏提醒。
                if (!SatellitePassLiveUpdateService.tryStart(context, item)) {
                    helper.showPassReminder(item)
                }
            }
        } catch (e: Exception) {
            // 本次投递失败（如系统资源/ROM 异常）不能阻断下一次过境的接力
            Log.w(TAG, "reminder delivery failed for $catalogNumber", e)
        }

        // 自接力：只排当前通道的下一次，避免覆盖另一通道尚未触发的本次闹钟。
        // 接力失败（无缓存 TLE/位置等）不影响已完成的本次投递，由 Worker 兜底。
        try {
            runBlocking {
                ReminderContinuation(context).scheduleNext(item, channelEnum, settings)
            }
        } catch (e: Exception) {
            Log.w(TAG, "schedule next pass failed for $catalogNumber", e)
        }
    }

    /** 该卫星的提醒开关是否仍开启（与前台/Worker 共用同一套 reminderFlags 判定）。 */
    private fun isReminderEnabled(context: Context, catalogNumber: Int): Boolean {
        return try {
            val legacyFavorites = FavoriteSatellitesStore(context).load()
            val config = SatelliteCategoryStore(context)
                .loadConfigWithLegacyMigration(legacyFavorites)
            catalogNumber in config.reminderFlags
        } catch (e: Exception) {
            // 存储异常时保守处理：沿用本次 intent 继续投递，避免主流程异常导致不提醒
            Log.w(TAG, "check reminder flag failed for $catalogNumber", e)
            true
        }
    }

    companion object {
        private const val TAG = "ReminderReceiver"

        const val ACTION_TRIGGER_REMINDER = "com.example.hamkit.ACTION_TRIGGER_REMINDER"
        const val EXTRA_CATALOG = "catalog"
        const val EXTRA_NAME = "name"
        const val EXTRA_AOS = "aos"
        const val EXTRA_LOS = "los"
        const val EXTRA_MAX_EL = "max_el"
        const val EXTRA_AOS_AZ = "aos_az"
        const val EXTRA_LOS_AZ = "los_az"
        /** TCA（最大仰角/过境最近点）时刻，用于 Live Update 进度条打点 */
        const val EXTRA_TCA = "tca"
        const val EXTRA_MODES = "modes"
        /** 闹钟用途：手机通知 / 手环提醒 */
        const val EXTRA_CHANNEL = "channel"

        const val CHANNEL_PHONE = "phone"
        const val CHANNEL_WEARABLE = "wearable"
    }
}
