package com.example.hamkit.data.reminder

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.hamkit.data.SettingsStore
import com.example.hamkit.data.satellite.SatelliteCacheStore
import com.example.hamkit.data.satellite.SatelliteCategoryStore
import com.example.hamkit.data.satellite.SourcedTLE
import com.example.hamkit.data.satellite.TleParser
import com.example.hamkit.data.satellite.predict.TleElements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * [ReminderReceiver] 的「自接力」链路测试。
 *
 * 验证：手机通道触发本次提醒后，在无网络、无 Worker 的情况下会用缓存 TLE
 * 自动排上下一次过境闹钟，且不会覆盖手环通道尚未触发的本次闹钟。
 */
@RunWith(RobolectricTestRunner::class)
class ReminderReceiverChainTest {

    private lateinit var context: Context
    private lateinit var scheduler: ReminderScheduler

    /** 以当前时刻为历元构造合成 ISS TLE，保证预测基准附近总有可见过境 */
    private fun currentEpochTleLines(): Array<String> {
        val epochStr = LocalDateTime.now(ZoneOffset.UTC)
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        val (year, refEpoch) = TleParser.parseEpoch(epochStr)!!
        val line1 = TleParser.buildLine1(
            noradCatId = 25544,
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
            noradCatId = 25544,
            inclination = 51.6416,
            raan = 247.4627,
            eccentricity = 0.0006703,
            argPerigee = 130.5360,
            meanAnomaly = 325.0288,
            meanMotion = 15.50028952,
            revAtEpoch = 9995,
        )
        return arrayOf("ISS (ZARYA)", line1, line2)
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ShadowAlarmManager.reset()
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        scheduler = ReminderScheduler(context)

        // 准备 Receiver 接力所需的本地状态：缓存 TLE + 最后位置 + 提醒开关
        val tleLines = currentEpochTleLines()
        val sourcedTle = SourcedTLE(
            tle = TleElements.fromThreeLines(tleLines),
            source = "TEST",
            // 必须带原始三行：SatelliteCacheStore 只用 rawLines 序列化，
            // 少了它缓存读回来是空 TLE，接力会拿不到 TLE 而直接放弃
            rawLines = tleLines,
        )
        SatelliteCacheStore(context).save(listOf(sourcedTle), Instant.now())
        SettingsStore(context).apply {
            lastLatitude = 39.9
            lastLongitude = 116.4
        }
        SatelliteCategoryStore(context).saveReminderFlags(setOf(25544))
    }

    private fun currentItem(): ReminderItem {
        val aos = System.currentTimeMillis() + 30 * 60_000L
        return ReminderItem(
            catalogNumber = 25544,
            name = "ISS",
            aosTimeMillis = aos,
            losTimeMillis = aos + 10 * 60_000L,
            maxElevation = 40.0,
            aosAzimuth = 100,
            losAzimuth = 200,
            modes = listOf("FM"),
            enabled = true,
        )
    }

    private fun triggerIntent(item: ReminderItem, channel: String): Intent =
        Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderReceiver.EXTRA_CHANNEL, channel)
            putExtra(ReminderReceiver.EXTRA_CATALOG, item.catalogNumber)
            putExtra(ReminderReceiver.EXTRA_NAME, item.name)
            putExtra(ReminderReceiver.EXTRA_AOS, item.aosTimeMillis)
            putExtra(ReminderReceiver.EXTRA_LOS, item.losTimeMillis)
            putExtra(ReminderReceiver.EXTRA_MAX_EL, item.maxElevation)
            putExtra(ReminderReceiver.EXTRA_AOS_AZ, item.aosAzimuth)
            putExtra(ReminderReceiver.EXTRA_LOS_AZ, item.losAzimuth)
            putExtra(ReminderReceiver.EXTRA_MODES, item.modes.toTypedArray())
        }

    private fun alarms(): List<ShadowAlarmManager.ScheduledAlarm> {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return Shadows.shadowOf(alarmManager).scheduledAlarms
    }

    @Test
    fun `phone trigger schedules the next pass without overwriting the wearable alarm of this pass`() {
        val item = currentItem()
        val settings = ReminderSettings(leadMinutes = 10, wearableEnabled = true)

        // 本次的手环闹钟（AOS-60s）尚未触发
        scheduler.scheduleForChannel(item, settings, ReminderChannel.WEARABLE)
        assertEquals("应已存在本次手环闹钟", 1, alarms().size)

        // 同步调用内部处理函数，避免依赖后台线程调度
        ReminderReceiver().handleReminder(
            context,
            triggerIntent(item, ReminderReceiver.CHANNEL_PHONE),
        )

        val scheduled = alarms()
        val wearableAlarm = scheduled.firstOrNull {
            // 手环闹钟的触发时间仍应是本次 AOS-60s
            it.triggerAtMs == item.aosTimeMillis - 60_000L
        }
        assertNotNull("本次手环闹钟不应被下一次过境覆盖", wearableAlarm)
        assertNull("手环闹钟不应使用 setAlarmClock", wearableAlarm!!.alarmClockInfo)

        val phoneAlarm = scheduled.firstOrNull { it.alarmClockInfo != null }
        assertNotNull(
            "下一次手机提醒应走 setAlarmClock，实际闹钟=${scheduled.map { it.triggerAtMs to (it.alarmClockInfo != null) }}",
            phoneAlarm,
        )
        assertTrue(
            "下一次手机闹钟应在本次 LOS 之后，实际 ${phoneAlarm!!.triggerAtMs}",
            phoneAlarm.triggerAtMs > item.losTimeMillis,
        )

        // 提醒项已更新为下一次过境
        val stored = ReminderStore(context).loadItems().firstOrNull { it.catalogNumber == item.catalogNumber }
        assertNotNull("接力后应把下一次过境写入 ReminderStore", stored)
        assertTrue(
            "ReminderStore 中的 AOS 应晚于本次 LOS",
            stored!!.aosTimeMillis > item.losTimeMillis,
        )
    }

    @Test
    fun `trigger is ignored when the satellite reminder flag was turned off`() {
        SatelliteCategoryStore(context).saveReminderFlags(emptySet())
        val item = currentItem()

        ReminderReceiver().handleReminder(
            context,
            triggerIntent(item, ReminderReceiver.CHANNEL_PHONE),
        )

        assertEquals("提醒关闭后不应再排下一次闹钟", 0, alarms().size)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(
            "提醒关闭后不应再弹通知",
            0,
            Shadows.shadowOf(nm).size(),
        )
    }

    @Test
    fun `continuation schedules next pass from cached tle and location`() = runBlocking {
        val item = currentItem()
        val ok = ReminderContinuation(context).scheduleNext(
            item = item,
            channel = ReminderChannel.PHONE,
            settings = ReminderSettings(leadMinutes = 10),
        )

        assertTrue("接力应成功排上下一次过境（缓存 TLE + 位置均已准备）", ok)
        val scheduled = alarms()
        assertEquals("应注册一个下一次手机闹钟", 1, scheduled.size)
        assertNotNull("手机闹钟应使用 setAlarmClock", scheduled.single().alarmClockInfo)
        assertTrue(
            "下一次闹钟应晚于本次 LOS",
            scheduled.single().triggerAtMs > item.losTimeMillis,
        )
    }
}
