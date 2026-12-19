package com.example.hamkit.ui.screen.satellite

import com.example.hamkit.data.satellite.SatelliteInfo
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 过境卡片在当前时刻的展示相位。
 *
 * 由 [satellitePassClockState] 按当前时间实时推导，不依赖预测时刻写入的
 * `isCurrentlyVisible` 快照，保证 AOS/LOS 到点时展示立即切换。
 */
sealed interface SatellitePassClockState {
    /** 该卫星在当前预测窗口内没有过境 */
    data object None : SatellitePassClockState

    /** 尚未入境：显示 AOS 时间与距 AOS 倒计时 */
    data class Upcoming(val aosText: String, val remainingText: String) : SatellitePassClockState

    /** 正在过境：显示 LOS 时间与距 LOS 剩余时间 */
    data class InPass(val losText: String, val remainingText: String) : SatellitePassClockState

    /** 已结束，等待 ViewModel 补算/移除下一次过境 */
    data object Ended : SatellitePassClockState
}

private val passTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

/**
 * 按当前时刻计算过境卡片相位。
 *
 * @param nowMillis 当前时刻（UTC 毫秒），由页面每秒更新
 * @param zone 展示时区，默认系统时区
 */
fun satellitePassClockState(
    pass: SatelliteInfo?,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    formatter: DateTimeFormatter = passTimeFormatter,
): SatellitePassClockState {
    if (pass == null) return SatellitePassClockState.None

    val aosMillis = pass.aosTime.toEpochMilli()
    val losMillis = pass.losTime.toEpochMilli()
    return when {
        nowMillis < aosMillis -> SatellitePassClockState.Upcoming(
            aosText = pass.aosTime.atZone(zone).format(formatter),
            remainingText = formatPassRemaining(aosMillis - nowMillis),
        )
        nowMillis < losMillis -> SatellitePassClockState.InPass(
            losText = pass.losTime.atZone(zone).format(formatter),
            remainingText = formatPassRemaining(losMillis - nowMillis),
        )
        else -> SatellitePassClockState.Ended
    }
}

/**
 * 在境进度：入境（AOS）时为 1f，随时间线性减少，出境（LOS）时归零。
 *
 * 只用于「在境」背景填充：即将入境、已结束或无过境都返回 0f。
 * 与 [satellitePassClockState] 使用同一套时间口径。
 */
fun satellitePassProgress(pass: SatelliteInfo?, nowMillis: Long): Float {
    if (pass == null) return 0f
    val aosMillis = pass.aosTime.toEpochMilli()
    val losMillis = pass.losTime.toEpochMilli()
    // 零长度/倒置时间视为无有效过境，避免除零
    if (losMillis <= aosMillis) return 0f
    if (nowMillis < aosMillis || nowMillis >= losMillis) return 0f
    return ((losMillis - nowMillis).toDouble() / (losMillis - aosMillis).toDouble())
        .toFloat()
        .coerceIn(0f, 1f)
}

/**
 * 倒计时格式：不足 1 小时显示 `m:ss`，满 1 小时显示 `h:mm:ss`。
 * 列表行与详情页共用，保证同一剩余时间的显示口径一致。
 */
fun formatPassRemaining(remainingMillis: Long): String {
    val totalSeconds = remainingMillis.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

