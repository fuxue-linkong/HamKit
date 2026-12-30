package com.example.hamkit.data.reminder

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * 卫星过境 Live Update 后台推进服务（Android 16+ / API 36+）。
 *
 * 职责：
 * - 在过境提醒触发（即将入境）到过境结束（LOS）期间，用前台服务持有并发出
 *   `NotificationCompat.ProgressStyle` + `setRequestPromotedOngoing(true)` 实时动态通知；
 * - 按 [SatellitePassLiveUpdateCalculator.nextRefreshDelayMs] 的自适应节拍持续更新进度条、
 *   阶段标题（即将入境 → 正在过境）、TCA 打点与状态栏芯片（Status Chip）；
 * - 到达 LOS、用户手动划掉通知（[ACTION_USER_DISMISSED]）或关闭提醒（[ACTION_CANCEL_SATELLITE]）时
 *   立即收起对应通知；当所有活跃卫星过境均结束时自动 `stopForeground` 并 `stopSelf()`。
 *
 * 合规与鲁棒性：
 * - Manifest 声明 `foregroundServiceType="specialUse"` 及 `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`，
 *   避开 `dataSync` 的每日 6 小时累计配额；
 * - 由 `ReminderScheduler` 的 `setAlarmClock` 精确闹钟或应用前台交互拉起，属于 Android 12~16
 *   官方豁免的后台启动前台服务场景；
 * - 若未获精确闹钟豁免、ROM 拦截或通知权限缺失导致启动失败，`startOrFallback` 会静默退回到
 *   单次静态通知，绝不崩溃进程或漏提醒；
 * - 用户手动划掉某颗卫星的 Live Update 后，本轮过境记录在 [dismissedPasses] 中，
 *   不再重复弹出打扰用户（遵循 Android 16 Live Updates 官方 UX 规范）。
 */
class SatellitePassLiveUpdateService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private data class ActivePassSession(
        val item: ReminderItem,
        val startedAtMillis: Long,
        var job: Job? = null,
    )

    private val sessions = ConcurrentHashMap<Int, ActivePassSession>()

    /** 记录「本轮已被用户手动划掉」的 (catalogNumber -> losTimeMillis)，防止同一轮过境再次弹回 */
    private val dismissedPasses = ConcurrentHashMap<Int, Long>()

    /** 当前前台服务绑定在哪个通知 ID（即某颗活跃卫星的 catalogNumber）上 */
    @Volatile
    private var foregroundNotificationId: Int = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_OR_UPDATE -> handleStartOrUpdate(intent)
            ACTION_USER_DISMISSED -> {
                val catalog = intent.getIntExtra(EXTRA_CATALOG, -1)
                val los = intent.getLongExtra(EXTRA_LOS, 0L)
                if (catalog > 0) {
                    if (los > 0L) dismissedPasses[catalog] = los
                    stopSession(catalog, cancelNotification = false)
                }
                ensureForegroundOrStop()
            }
            ACTION_CANCEL_SATELLITE -> {
                val catalog = intent.getIntExtra(EXTRA_CATALOG, -1)
                if (catalog > 0) {
                    stopSession(catalog, cancelNotification = true)
                }
                ensureForegroundOrStop()
            }
            ACTION_STOP_ALL -> {
                stopAllSessions(cancelNotifications = true)
                stopForegroundAndSelf()
            }
            else -> ensureForegroundOrStop()
        }
        return START_NOT_STICKY
    }

    private fun handleStartOrUpdate(intent: Intent) {
        val item = extractReminderItem(intent)
        if (item == null) {
            ensureForegroundOrStop()
            return
        }

        val now = System.currentTimeMillis()
        // 已经过境结束，无需再启动前台追踪
        if (item.losTimeMillis <= item.aosTimeMillis || now >= item.losTimeMillis) {
            ensureForegroundOrStop()
            return
        }

        // 用户已手动划掉同一轮过境的 Live Update：遵守官方指南，不重复推回
        val dismissedLos = dismissedPasses[item.catalogNumber]
        if (dismissedLos != null && dismissedLos == item.losTimeMillis) {
            ensureForegroundOrStop()
            return
        }

        val helper = ReminderNotificationHelper(applicationContext)
        val settings = ReminderStore(applicationContext).loadSettings()
        helper.createChannel(settings)

        val existing = sessions[item.catalogNumber]
        val startedAt = if (existing != null && existing.item.aosTimeMillis == item.aosTimeMillis) {
            existing.startedAtMillis
        } else {
            now
        }
        existing?.job?.cancel()

        val initialNotification = helper.buildPassLiveUpdateNotification(
            item = item,
            startedAtMillis = startedAt,
            nowMillis = now,
            firstAlert = existing == null,
        )

        // 先履行 startForegroundService 的 5 秒内 startForeground 义务
        if (!promoteOrNotify(item.catalogNumber, initialNotification, helper)) {
            // 前台登记被系统拒绝：退回一次性提醒通知并安全收起服务
            helper.showPassReminder(item)
            ensureForegroundOrStop()
            return
        }

        val session = ActivePassSession(item = item, startedAtMillis = startedAt)
        sessions[item.catalogNumber] = session
        session.job = serviceScope.launch {
            runPassUpdateLoop(session, helper)
        }
    }

    /**
     * 若当前还没有绑定前台通知，则以该卫星的通知登记前台；否则直接通过 NotificationManager 更新。
     *
     * @return true 表示通知已成功展示；false 表示前台登记被系统/ROM 拒绝。
     */
    private fun promoteOrNotify(
        catalogNumber: Int,
        notification: android.app.Notification,
        helper: ReminderNotificationHelper,
    ): Boolean {
        if (foregroundNotificationId == 0 || foregroundNotificationId == catalogNumber) {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            val err = runCatching {
                ServiceCompat.startForeground(this, catalogNumber, notification, fgsType)
            }.exceptionOrNull()
            if (err != null) {
                Log.w(TAG, "startForeground failed for $catalogNumber", err)
                // 参照 SstvCaptureService：用 type=0 补交一次消除 5s 超时炸弹，随后立即撤销
                if (foregroundNotificationId == 0) {
                    runCatching { ServiceCompat.startForeground(this, catalogNumber, notification, 0) }
                    runCatching {
                        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    }
                }
                return false
            }
            foregroundNotificationId = catalogNumber
            return true
        } else {
            helper.notifySafely(catalogNumber, notification)
            return true
        }
    }

    private suspend fun CoroutineScope.runPassUpdateLoop(
        session: ActivePassSession,
        helper: ReminderNotificationHelper,
    ) {
        val catalog = session.item.catalogNumber
        while (isActive) {
            val now = System.currentTimeMillis()
            if (now >= session.item.losTimeMillis) {
                break
            }
            val delayMs = SatellitePassLiveUpdateCalculator.nextRefreshDelayMs(session.item, now)
            if (delayMs <= 0L) break
            delay(delayMs)
            if (!isActive) return

            val tickNow = System.currentTimeMillis()
            if (tickNow >= session.item.losTimeMillis) {
                break
            }

            val updated = helper.buildPassLiveUpdateNotification(
                item = session.item,
                startedAtMillis = session.startedAtMillis,
                nowMillis = tickNow,
                firstAlert = false,
            )
            helper.notifySafely(catalog, updated)
        }

        // 过境结束（到达 LOS）：移除该卫星的实时动态通知，若无其它在途卫星则停掉服务
        stopSession(catalog, cancelNotification = true)
        ensureForegroundOrStop()
    }

    private fun stopSession(catalogNumber: Int, cancelNotification: Boolean) {
        val removed = sessions.remove(catalogNumber)
        removed?.job?.cancel()
        if (cancelNotification && foregroundNotificationId != catalogNumber) {
            ReminderNotificationHelper(applicationContext).cancel(catalogNumber)
        }
        if (foregroundNotificationId == catalogNumber) {
            // 当前前台绑定的那条要退出了：如果还有别的活跃过境，把前台身份切过去
            val another = sessions.values.firstOrNull()
            if (another != null) {
                val helper = ReminderNotificationHelper(applicationContext)
                val rebond = helper.buildPassLiveUpdateNotification(
                    item = another.item,
                    startedAtMillis = another.startedAtMillis,
                    nowMillis = System.currentTimeMillis(),
                    firstAlert = false,
                )
                foregroundNotificationId = 0
                promoteOrNotify(another.item.catalogNumber, rebond, helper)
                if (cancelNotification) {
                    helper.cancel(catalogNumber)
                }
            } else {
                foregroundNotificationId = 0
                runCatching {
                    ServiceCompat.stopForeground(
                        this,
                        if (cancelNotification) {
                            ServiceCompat.STOP_FOREGROUND_REMOVE
                        } else {
                            ServiceCompat.STOP_FOREGROUND_DETACH
                        }
                    )
                }
            }
        }
    }

    private fun stopAllSessions(cancelNotifications: Boolean) {
        val keys = sessions.keys.toList()
        keys.forEach { key ->
            sessions.remove(key)?.job?.cancel()
            if (cancelNotifications && key != foregroundNotificationId) {
                ReminderNotificationHelper(applicationContext).cancel(key)
            }
        }
        foregroundNotificationId = 0
    }

    private fun ensureForegroundOrStop() {
        if (sessions.isEmpty()) {
            stopForegroundAndSelf()
        }
    }

    private fun stopForegroundAndSelf() {
        foregroundNotificationId = 0
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    /** Android 15+ 前台服务超时安全钩子：即便将来系统扩展配额也能优雅退出不崩溃 */
    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "FGS onTimeout triggered (fgsType=$fgsType), stopping gracefully")
        stopAllSessions(cancelNotifications = false)
        stopForegroundAndSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        sessions.clear()
        // 被直接 stopService/系统回收时也收回前台通知，避免残留无法划掉的通知
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PassLiveUpdateService"

        const val ACTION_START_OR_UPDATE = "com.example.hamkit.action.PASS_LIVE_START"
        const val ACTION_USER_DISMISSED = "com.example.hamkit.action.PASS_LIVE_DISMISSED"
        const val ACTION_CANCEL_SATELLITE = "com.example.hamkit.action.PASS_LIVE_CANCEL_SAT"
        const val ACTION_STOP_ALL = "com.example.hamkit.action.PASS_LIVE_STOP_ALL"

        private const val EXTRA_CATALOG = "catalog"
        private const val EXTRA_NAME = "name"
        private const val EXTRA_AOS = "aos"
        private const val EXTRA_LOS = "los"
        private const val EXTRA_TCA = "tca"
        private const val EXTRA_MAX_EL = "max_el"
        private const val EXTRA_AOS_AZ = "aos_az"
        private const val EXTRA_LOS_AZ = "los_az"
        private const val EXTRA_MODES = "modes"

        /**
         * 判断当前运行环境是否满足启动卫星过境 Live Update 服务的条件。
         *
         * - 仅在 Android 16 (API 36)+ 开启实时推进（Android 15 及以下保持原有一次性通知，零额外后台开销）
         * - 需要基础前台服务权限、specialUse 权限与 POST_NOTIFICATIONS 权限
         */
        fun canRunLiveUpdateService(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < 36) return false
            if (ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.FOREGROUND_SERVICE,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
            if (ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.FOREGROUND_SERVICE_SPECIAL_USE,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
            if (ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
            return true
        }

        /**
         * 尝试启动过境 Live Update 前台服务持续推进进度。
         *
         * @return true 表示服务启动请求已被系统接受；false 表示不满足条件或后台启动受限
         *   （如用户未授予精确闹钟权限导致非精确闹钟唤醒无 FGS 豁免），调用方应回退单次通知。
         */
        fun tryStart(context: Context, item: ReminderItem): Boolean {
            val now = System.currentTimeMillis()
            if (item.losTimeMillis <= item.aosTimeMillis || now >= item.losTimeMillis) {
                return false
            }
            if (!canRunLiveUpdateService(context)) {
                return false
            }
            val intent = buildStartIntent(context, item)
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.onFailure { err ->
                Log.w(TAG, "startForegroundService rejected, falling back to single notification", err)
            }.getOrDefault(false)
        }

        /** 取消某颗卫星正在运行的 Live Update（不要求必须走前台启动）。 */
        fun cancelSatellite(context: Context, catalogNumber: Int) {
            val intent = Intent(context, SatellitePassLiveUpdateService::class.java).apply {
                action = ACTION_CANCEL_SATELLITE
                putExtra(EXTRA_CATALOG, catalogNumber)
            }
            // 若服务未运行，直接调用 startService 停止即可，无需 startForegroundService；
            // 后台被拒时至少把通知清掉，避免残留。
            runCatching { context.startService(intent) }
                .onFailure { ReminderNotificationHelper(context).cancel(catalogNumber) }
        }

        /** 停止全部正在运行的过境 Live Update 并收起所有相关通知。 */
        fun stopAll(context: Context) {
            val intent = Intent(context, SatellitePassLiveUpdateService::class.java).apply {
                action = ACTION_STOP_ALL
            }
            val sent = runCatching { context.startService(intent) }.isSuccess
            if (!sent) {
                context.stopService(Intent(context, SatellitePassLiveUpdateService::class.java))
            }
        }

        internal fun buildUserDismissedIntent(context: Context, item: ReminderItem): Intent =
            Intent(context, SatellitePassLiveUpdateService::class.java).apply {
                action = ACTION_USER_DISMISSED
                putExtra(EXTRA_CATALOG, item.catalogNumber)
                putExtra(EXTRA_LOS, item.losTimeMillis)
            }

        internal fun buildStartIntent(context: Context, item: ReminderItem): Intent =
            Intent(context, SatellitePassLiveUpdateService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_CATALOG, item.catalogNumber)
                putExtra(EXTRA_NAME, item.name)
                putExtra(EXTRA_AOS, item.aosTimeMillis)
                putExtra(EXTRA_LOS, item.losTimeMillis)
                putExtra(EXTRA_TCA, item.maxElevationTimeMillis)
                putExtra(EXTRA_MAX_EL, item.maxElevation)
                putExtra(EXTRA_AOS_AZ, item.aosAzimuth)
                putExtra(EXTRA_LOS_AZ, item.losAzimuth)
                putExtra(EXTRA_MODES, item.modes.toTypedArray())
            }

        internal fun extractReminderItem(intent: Intent): ReminderItem? {
            val catalog = intent.getIntExtra(EXTRA_CATALOG, -1)
            if (catalog < 0) return null
            val name = intent.getStringExtra(EXTRA_NAME) ?: return null
            val aos = intent.getLongExtra(EXTRA_AOS, 0L)
            if (aos <= 0L) return null
            return ReminderItem(
                catalogNumber = catalog,
                name = name,
                aosTimeMillis = aos,
                losTimeMillis = intent.getLongExtra(EXTRA_LOS, 0L),
                maxElevation = intent.getDoubleExtra(EXTRA_MAX_EL, 0.0),
                aosAzimuth = intent.getIntExtra(EXTRA_AOS_AZ, 0),
                losAzimuth = intent.getIntExtra(EXTRA_LOS_AZ, 0),
                modes = intent.getStringArrayExtra(EXTRA_MODES)?.toList() ?: emptyList(),
                enabled = true,
                maxElevationTimeMillis = intent.getLongExtra(EXTRA_TCA, 0L),
            )
        }
    }
}
