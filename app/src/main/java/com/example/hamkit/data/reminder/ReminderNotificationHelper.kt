package com.example.hamkit.data.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.hamkit.R
import com.example.hamkit.data.sstv.SstvLaunchIntent
import com.example.hamkit.data.sstv.SstvSatelliteLink
import com.example.hamkit.ui.MainActivity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 通知渠道与通知构建器。
 *
 * 渠道创建一次后系统持久化保存；用户可在系统设置中再次修改。
 * 通知样式：
 * - 普通提醒：标题为卫星名 + "即将过境"，正文为 AOS/LOS/仰角/方位/模式
 * - Android 16+ Live Update：使用 [NotificationCompat.ProgressStyle] 展示
 *   「准备入境倒计时 → 在境进度（TCA 最大仰角打点）→ LOS 结束」的实时动态卡片，
 *   配合 [SatellitePassLiveUpdateService] 持续推进进度。
 */
class ReminderNotificationHelper(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    /**
     * 创建通知渠道。重复调用安全（系统会忽略重复创建）。
     *
     * 渠道重要性依据 [ReminderSettings]：
     * - 声音开启 -> IMPORTANCE_HIGH（带声音 + 横幅）
     * - 仅振动 -> IMPORTANCE_DEFAULT
     * - 都关闭 -> IMPORTANCE_LOW（静默）
     *
     * Live Updates 资格要求渠道重要性不得为 IMPORTANCE_MIN；上述三档均满足。
     */
    fun createChannel(settings: ReminderSettings) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val importance = when {
            settings.soundEnabled -> NotificationManager.IMPORTANCE_HIGH
            settings.vibrationEnabled -> NotificationManager.IMPORTANCE_DEFAULT
            else -> NotificationManager.IMPORTANCE_LOW
        }

        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
            description = CHANNEL_DESC
            enableVibration(settings.vibrationEnabled)
            if (settings.soundEnabled) {
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(soundUri, attrs)
            } else {
                setSound(null, null)
            }
            enableLights(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun recreateChannel(settings: ReminderSettings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.deleteNotificationChannel(CHANNEL_ID)
        }
        createChannel(settings)
    }

    /**
     * 发送过境提醒通知（传统单次通知，也是 Live Update 启动失败时的兜底）。
     * 通知 ID 使用卫星 NORAD 编号，避免不同卫星通知互相覆盖。
     *
     * **SSTV 卫星的直达接收态（二期 T8）**：若该卫星支持 SSTV，通知的正文点击与「接收 SSTV」
     * 动作都会带上 [SstvLaunchIntent] 的 extra，点一下即进入解码器并开始接收。
     */
    fun showPassReminder(item: ReminderItem) {
        val now = System.currentTimeMillis()
        // Android 16+：即使前台推进服务不可用，也先发一条 Live Update 快照（含进度条、
        // 状态栏芯片与 LOS 自动消失 timeout）；过境已结束则不再补发。
        if (Build.VERSION.SDK_INT >= 36 && item.losTimeMillis > item.aosTimeMillis) {
            if (now >= item.losTimeMillis) return
            val snapshotNotification = buildPassLiveUpdateNotification(
                item = item,
                startedAtMillis = now,
                nowMillis = now,
                firstAlert = true,
            )
            notifySafely(item.catalogNumber, snapshotNotification)
            return
        }
        val notification = buildStaticPassReminderNotification(item)
        notifySafely(item.catalogNumber, notification)
    }

    /**
     * 构建传统单次过境提醒通知（非持续活动，无实时进度）。
     */
    fun buildStaticPassReminderNotification(item: ReminderItem): Notification {
        val isSstv = SstvSatelliteLink.isSstvSatellite(item.modes, item.catalogNumber)
        val sstvPresetMode = if (isSstv) {
            SstvSatelliteLink.presetModeNameFor(item.catalogNumber)
        } else {
            null
        }

        val pendingIntent = contentPendingIntent(item, sstvPresetMode)

        val formatter = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault())
        val utcFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.of("UTC"))

        val aosLocal = formatter.format(Instant.ofEpochMilli(item.aosTimeMillis))
        val losLocal = formatter.format(Instant.ofEpochMilli(item.losTimeMillis))
        val aosUtc = utcFormatter.format(Instant.ofEpochMilli(item.aosTimeMillis))

        val modeText = if (item.modes.isEmpty()) {
            context.getString(R.string.mode_unknown)
        } else {
            item.modes.joinToString("/")
        }

        val contentText = context.getString(
            R.string.reminder_notification_content,
            aosLocal,
            item.maxElevation.toInt(),
            item.aosAzimuth,
            modeText
        )

        val subText = context.getString(
            R.string.reminder_notification_sub,
            losLocal,
            aosUtc
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle(context.getString(R.string.reminder_notification_title, item.name))
            .setContentText(contentText)
            .setSubText(subText)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$contentText\n$subText"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .apply {
                if (isSstv) {
                    val actionPendingIntent = sstvActionPendingIntent(item, sstvPresetMode)
                    addAction(0, context.getString(R.string.sstv_reminder_action_receive), actionPendingIntent)
                }
            }
            .build()
    }

    /**
     * 构建 Android 16+ 卫星过境 Live Update 通知（ProgressStyle + 状态栏芯片 + 实时进度）。
     *
     * 资格要求（Android 16 Live Updates 官方规范）：
     * - 使用允许的样式（[NotificationCompat.ProgressStyle]）
     * - `setOngoing(true)` + `setRequestPromotedOngoing(true)`
     * - 设置了 `contentTitle`，未设置 customContentView / groupSummary / colorized
     * - 渠道重要性不为 IMPORTANCE_MIN（[createChannel] 三种配置均满足）
     *
     * @param startedAtMillis 本轮 Live Update 首次展示的时刻（「即将入境」阶段进度起点）
     * @param nowMillis 当前时刻
     * @param firstAlert 是否允许本次更新响铃/振动（仅首次发布为 true，后续进度刷新静默）
     */
    fun buildPassLiveUpdateNotification(
        item: ReminderItem,
        startedAtMillis: Long,
        nowMillis: Long,
        firstAlert: Boolean,
    ): Notification {
        val snapshot = SatellitePassLiveUpdateCalculator.compute(
            item = item,
            startedAtMillis = startedAtMillis,
            nowMillis = nowMillis,
        )
        val isSstv = SstvSatelliteLink.isSstvSatellite(item.modes, item.catalogNumber)
        val sstvPresetMode = if (isSstv) {
            SstvSatelliteLink.presetModeNameFor(item.catalogNumber)
        } else {
            null
        }
        val pendingIntent = contentPendingIntent(item, sstvPresetMode)

        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault())
        val aosText = timeFormatter.format(Instant.ofEpochMilli(item.aosTimeMillis))
        val losText = timeFormatter.format(Instant.ofEpochMilli(item.losTimeMillis))
        val tcaText = if (item.maxElevationTimeMillis > 0L) {
            timeFormatter.format(Instant.ofEpochMilli(item.maxElevationTimeMillis))
        } else {
            null
        }
        val maxElText = "${item.maxElevation.toInt()}°"
        val remaining = SatellitePassLiveUpdateCalculator.formatFriendlyDuration(snapshot.remainingMillis)

        val inPass = snapshot.phase == PassLiveUpdatePhase.IN_PASS
        val title = if (inPass) {
            context.getString(R.string.reminder_live_title_in_pass, item.name)
        } else {
            context.getString(R.string.reminder_live_title_approaching, item.name)
        }
        val contentText = when {
            inPass && tcaText != null -> context.getString(
                R.string.reminder_live_content_in_pass_tca,
                remaining,
                maxElText,
                tcaText,
            )
            inPass -> context.getString(
                R.string.reminder_live_content_in_pass,
                remaining,
                maxElText,
            )
            else -> context.getString(
                R.string.reminder_live_content_approaching,
                remaining,
                aosText,
                maxElText,
            )
        }
        val subText = context.getString(
            R.string.reminder_live_sub,
            aosText,
            losText,
        )

        val progressStyle = NotificationCompat.ProgressStyle()
        progressStyle.setStyledByProgress(true)
        progressStyle.setProgress(snapshot.progress)
        progressStyle.setProgressSegments(
            snapshot.segments.map { seg ->
                NotificationCompat.ProgressStyle.Segment(seg.length)
                    .setId(seg.id)
                    .setColor(seg.colorArgb)
            }
        )
        if (snapshot.points.isNotEmpty()) {
            progressStyle.setProgressPoints(
                snapshot.points.map { point ->
                    NotificationCompat.ProgressStyle.Point(point.position)
                        .setId(point.id)
                        .setColor(point.colorArgb)
                }
            )
        }
        progressStyle.setProgressTrackerIcon(
            IconCompat.createWithResource(context, R.drawable.ic_satellite_live)
        )

        val deleteIntent = PendingIntent.getService(
            context,
            item.catalogNumber + DISMISS_REQUEST_OFFSET,
            SatellitePassLiveUpdateService.buildUserDismissedIntent(context, item),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_satellite_live)
            .setContentTitle(title)
            .setContentText(contentText)
            .setSubText(subText)
            .setStyle(progressStyle)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!firstAlert)
            .setShowWhen(false)
            .setWhen(snapshot.targetTimeMillis)
            .setShortCriticalText(snapshot.shortCriticalText)
            .setRequestPromotedOngoing(true)
            .setTimeoutAfter(snapshot.timeoutAfterMillis)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setDeleteIntent(deleteIntent)
            .apply {
                if (isSstv) {
                    val actionPendingIntent = sstvActionPendingIntent(item, sstvPresetMode)
                    addAction(0, context.getString(R.string.sstv_reminder_action_receive), actionPendingIntent)
                }
            }
            .build()
    }

    private fun contentPendingIntent(item: ReminderItem, sstvPresetMode: String?): PendingIntent {
        val isSstv = sstvPresetMode != null
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (isSstv) SstvLaunchIntent.putLaunchRequest(intent, sstvPresetMode)
        return PendingIntent.getActivity(
            context,
            item.catalogNumber,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun sstvActionPendingIntent(item: ReminderItem, sstvPresetMode: String?): PendingIntent {
        val actionIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        SstvLaunchIntent.putLaunchRequest(actionIntent, sstvPresetMode)
        // requestCode 必须与正文 PendingIntent 不同，否则系统会复用同一个
        return PendingIntent.getActivity(
            context,
            item.catalogNumber + SSTV_ACTION_REQUEST_OFFSET,
            actionIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    /**
     * 安全发送/更新通知：部分设备通知权限被禁用或 ROM 限制，忽略 [SecurityException] 避免崩溃。
     */
    fun notifySafely(catalogNumber: Int, notification: Notification) {
        try {
            notificationManager.notify(catalogNumber, notification)
        } catch (_: SecurityException) {
            // 部分设备通知权限被禁用，忽略避免崩溃
        }
    }

    /**
     * 发送"自动添加提醒成功"的轻量提示通知。
     * 通知 ID 固定为 AUTO_ADD_ID，多次添加只显示最新一条。
     */
    fun showAutoAddedReminder(item: ReminderItem) {
        val formatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
            .withZone(ZoneId.systemDefault())
        val aosTime = formatter.format(Instant.ofEpochMilli(item.aosTimeMillis))

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_add)
            .setContentTitle(context.getString(R.string.reminder_auto_added_title))
            .setContentText(context.getString(R.string.reminder_auto_added_text, item.name, aosTime))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()

        try {
            notificationManager.notify(AUTO_ADD_ID, notification)
        } catch (_: SecurityException) {
            // 通知权限被禁用，忽略
        }
    }

    /**
     * 取消指定卫星的通知。
     */
    fun cancel(catalogNumber: Int) {
        notificationManager.cancel(catalogNumber)
    }

    /**
     * 取消所有提醒通知（不取消闹钟调度，调度由 [ReminderScheduler] 负责）。
     *
     * 逐个按 catalogNumber 取消，避免 [NotificationManager.cancelAll] 误清
     * 其他功能（如 APRS、下载进度）的通知。
     */
    fun cancelAll(catalogNumbers: List<Int>) {
        catalogNumbers.forEach { notificationManager.cancel(it) }
        notificationManager.cancel(AUTO_ADD_ID)
    }

    companion object {
        const val CHANNEL_ID = "satellite_pass_reminder"
        const val AUTO_ADD_ID = 9001

        /**
         * SSTV 动作按钮的 PendingIntent requestCode 偏移。
         *
         * 必须与正文的 requestCode（即 NORAD 编号本身）区分开：`PendingIntent` 的复用判定
         * 只看 requestCode + `Intent.filterEquals`，而 extras 不参与比较，两者若同号会被
         * 系统判为同一个 PendingIntent。偏移取 10 万，NORAD 编号远小于该量级，不会撞号。
         */
        private const val SSTV_ACTION_REQUEST_OFFSET = 100_000
        private const val DISMISS_REQUEST_OFFSET = 300_000

        private const val CHANNEL_NAME = "卫星过境提醒"
        private const val CHANNEL_DESC = "在已开启过境提醒的卫星过境前推送通知"
    }
}
