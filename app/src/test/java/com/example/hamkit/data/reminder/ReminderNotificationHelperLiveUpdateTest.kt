package com.example.hamkit.data.reminder

import android.app.Notification
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 过境 Live Update 通知构建与 Intent 协议测试。
 *
 * 本机 Robolectric 以 SDK 34 运行，`NotificationCompat.ProgressStyle` 在 API < 36 上会
 * 自动降级为 `setProgress`，但 promotion / 短文案等兼容字段仍写入 extras，
 * 可用于验证构建逻辑不抛异常且关键字段完备。
 */
@RunWith(RobolectricTestRunner::class)
class ReminderNotificationHelperLiveUpdateTest {

    private lateinit var context: Context
    private lateinit var helper: ReminderNotificationHelper

    private val aos = 1_000_000_000L
    private val los = aos + 10 * 60_000L
    private val tca = aos + 4 * 60_000L

    private fun item() = ReminderItem(
        catalogNumber = 25544,
        name = "ISS",
        aosTimeMillis = aos,
        losTimeMillis = los,
        maxElevation = 42.0,
        aosAzimuth = 128,
        losAzimuth = 300,
        modes = listOf("FM"),
        enabled = true,
        maxElevationTimeMillis = tca,
    )

    @org.junit.Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        helper = ReminderNotificationHelper(context)
        helper.createChannel(ReminderSettings())
    }

    @Test
    fun `live update notification is ongoing, promoted and carries progress style extras`() {
        val now = aos - 30_000L
        val notification = helper.buildPassLiveUpdateNotification(
            item = item(),
            startedAtMillis = aos - 60_000L,
            nowMillis = now,
            firstAlert = true,
        )

        assertTrue(
            "Live Update 必须为 ongoing",
            notification.flags and Notification.FLAG_ONGOING_EVENT != 0,
        )
        val extras = notification.extras
        assertTrue(
            "应请求提升为 promoted ongoing",
            extras.getBoolean("android.requestPromotedOngoing", false),
        )
        assertEquals("30s", extras.getString("android.shortCriticalText"))
        assertNotNull("必须提供 deleteIntent 捕获用户划掉", notification.deleteIntent)
        assertTrue(
            (extras.getCharSequence(Notification.EXTRA_TITLE) ?: "").contains("即将过境"),
        )
        assertTrue(
            (extras.getCharSequence(Notification.EXTRA_TEXT) ?: "").contains("距入境"),
        )
        // API < 36 降级路径：进度写入标准 progress extras（max = 1000）
        assertEquals(SatellitePassLiveUpdateCalculator.PROGRESS_MAX, extras.getInt(Notification.EXTRA_PROGRESS_MAX))
    }

    @Test
    fun `in pass live update updates title and remaining text`() {
        val now = aos + 5 * 60_000L
        val notification = helper.buildPassLiveUpdateNotification(
            item = item(),
            startedAtMillis = aos - 60_000L,
            nowMillis = now,
            firstAlert = false,
        )
        val extras = notification.extras
        assertTrue(
            (extras.getCharSequence(Notification.EXTRA_TITLE) ?: "").contains("正在过境"),
        )
        assertTrue(
            (extras.getCharSequence(Notification.EXTRA_TEXT) ?: "").contains("距出境"),
        )
        assertTrue(extras.getString("android.shortCriticalText")!!.startsWith("余"))
        assertEquals(500, extras.getInt(Notification.EXTRA_PROGRESS))
    }

    @Test
    fun `static fallback notification keeps big text style and is not ongoing`() {
        val notification = helper.buildStaticPassReminderNotification(item())
        assertFalse(
            "静态兜底通知不应为 ongoing",
            notification.flags and Notification.FLAG_ONGOING_EVENT != 0,
        )
        assertNotNull(notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
    }

    @Test
    fun `service start intent round trips all reminder fields`() {
        val original = item()
        val intent = SatellitePassLiveUpdateService.buildStartIntent(context, original)
        val parsed = SatellitePassLiveUpdateService.extractReminderItem(intent)
        assertNotNull(parsed)
        assertEquals(original.catalogNumber, parsed!!.catalogNumber)
        assertEquals(original.name, parsed.name)
        assertEquals(original.aosTimeMillis, parsed.aosTimeMillis)
        assertEquals(original.losTimeMillis, parsed.losTimeMillis)
        assertEquals(original.maxElevationTimeMillis, parsed.maxElevationTimeMillis)
        assertEquals(original.maxElevation, parsed.maxElevation, 1e-6)
        assertEquals(original.aosAzimuth, parsed.aosAzimuth)
        assertEquals(original.losAzimuth, parsed.losAzimuth)
        assertEquals(original.modes, parsed.modes)
    }

    @Test
    fun `dismiss intent carries catalog and los for re-publish suppression`() {
        val item = item()
        val intent: Intent = SatellitePassLiveUpdateService.buildUserDismissedIntent(context, item)
        assertEquals(SatellitePassLiveUpdateService.ACTION_USER_DISMISSED, intent.action)
        assertEquals(25544, intent.getIntExtra("catalog", -1))
        assertEquals(los, intent.getLongExtra("los", 0L))
    }

    @Test
    fun `tryStart returns false on pre API 36 and never crashes`() {
        // Robolectric 默认 SDK 34：旧系统不启动前台服务，由调用方退回静态通知
        assertFalse(SatellitePassLiveUpdateService.tryStart(context, item()))
        assertNull(SatellitePassLiveUpdateService.extractReminderItem(Intent()))
    }
}
