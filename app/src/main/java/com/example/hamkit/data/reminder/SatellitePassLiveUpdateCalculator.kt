package com.example.hamkit.data.reminder

import kotlin.math.roundToInt

/**
 * 卫星过境 Live Update 通知的阶段。
 */
enum class PassLiveUpdatePhase {
    /** 即将入境：尚未到达 AOS（在提醒触发到 AOS 之间） */
    APPROACHING,

    /** 正在过境：AOS ≤ now < LOS */
    IN_PASS,

    /** 过境结束：now ≥ LOS */
    ENDED,
}

/**
 * 单次卫星过境 Live Update 在某一时刻的纯展示快照（供通知构建器与单元测试共用）。
 *
 * 进度条坐标系（总长度 = [PROGRESS_MAX] = 1000）：
 * - [APPROACHING]（即将入境）：采用两段结构（若存在等待窗口）
 *   - 第 1 段「准备中（提醒触发 → AOS）」：长度 [approachingSegmentLength]
 *   - 第 2 段「过境中（AOS → LOS）」：长度 [inPassSegmentLength]
 *   - AOS 处打点 [aosPointPosition]；TCA 已知时打点 [tcaPointPosition]
 *   - [progress] 在第 1 段内从 0 线性推进至 [aosPointPosition]
 * - [IN_PASS]（过境进行中）：
 *   - 若无前置准备段（例如过境开始后才启动 Live Update），则整条进度条代表 AOS → LOS，
 *     若已知 TCA 则拆为「上升段（AOS → TCA）」与「下降段（TCA → LOS）」并在 TCA 处打点
 *   - 若从提醒阶段延续而来，同样平滑过渡到过境段（或直接以 AOS→LOS 整条展开，
 *     让用户清晰看到在境比例与 TCA 峰值位置）
 * - [ENDED]（过境结束）：[progress] = [PROGRESS_MAX]，用于通知自动收尾/移除。
 *
 * 为保证在境阶段进度条的分辨率和可读性（一次过境 5~15 分钟，而提前提醒可能 10~30 分钟），
 * 这里在两个阶段采用清晰聚焦的语义：
 * - [APPROACHING]：整条条形表示「提醒触发 → AOS」准备进度（0..1000），状态栏芯片显示距 AOS 倒计时；
 * - [IN_PASS]：整条条形表示「AOS → LOS」在境进度（0..1000），按 TCA（若有效）拆为「升仰角段 / 降仰角段」
 *   并在 TCA 位置打里程碑点，状态栏芯片显示距 LOS 剩余时间。
 */
data class PassLiveUpdateSnapshot(
    val phase: PassLiveUpdatePhase,
    /** 当前进度 [0, PROGRESS_MAX] */
    val progress: Int,
    /** 进度条最大值（所有段长之和） */
    val progressMax: Int = SatellitePassLiveUpdateCalculator.PROGRESS_MAX,
    /** 进度条各段定义（长度之和等于 [progressMax]） */
    val segments: List<PassProgressSegment>,
    /** 进度条上的里程碑打点（如 TCA 最大仰角点） */
    val points: List<PassProgressPoint>,
    /**
     * 状态栏芯片（Status Chip）短文本（Android 16 规定 <7 字符最稳妥地完整展示）。
     * 如 `5m` / `42s` / `余3m` / `余18s`。
     */
    val shortCriticalText: String,
    /** 通知 `when` 时间戳：即将入境指向 AOS，在境指向 LOS（供系统自带倒计时/时间参考） */
    val targetTimeMillis: Long,
    /** 距目标时刻（AOS 或 LOS）的剩余毫秒数，>= 0 */
    val remainingMillis: Long,
    /** 距离过境彻底结束（LOS）的剩余毫秒数（含微小宽限），<= 0 表示已结束 */
    val timeoutAfterMillis: Long,
)

data class PassProgressSegment(
    val id: Int,
    val length: Int,
    val colorArgb: Int,
)

data class PassProgressPoint(
    val id: Int,
    val position: Int,
    val colorArgb: Int,
)

/**
 * 卫星过境 Live Update 的纯计算引擎（不依赖 Android Context/Notification）。
 */
object SatellitePassLiveUpdateCalculator {

    const val PROGRESS_MAX = 1_000

    /** 段 ID 常量 */
    const val SEGMENT_APPROACHING = 1
    const val SEGMENT_ASCENDING = 2
    const val SEGMENT_DESCENDING = 3

    /** 里程碑点 ID 常量 */
    const val POINT_TCA = 10

    /** 进度条配色（兼容浅/深色锁屏与通知栏的高对比度色值） */
    const val COLOR_APPROACHING: Int = 0xFF42A5F5.toInt()   // 蓝色：即将入境倒计时
    const val COLOR_ASCENDING: Int = 0xFF26A69A.toInt()     // 青绿：AOS → TCA 仰角攀升
    const val COLOR_DESCENDING: Int = 0xFFFFA726.toInt()    // 琥珀：TCA → LOS 仰角回落
    const val COLOR_TCA_POINT: Int = 0xFFFFD54F.toInt()     // 金黄：最大仰角 TCA 节点

    /** LOS 之后宽限时间（毫秒），让通知在极短时间后自动消失 */
    const val POST_LOS_GRACE_MS = 3_000L

    /**
     * 按当前时间 [nowMillis] 与通知启动时刻 [startedAtMillis] 推导 Live Update 快照。
     *
     * @param item 过境条目（至少包含 AOS / LOS，可选 TCA [ReminderItem.maxElevationTimeMillis]）
     * @param startedAtMillis 本次 Live Update 首次展示的时刻（用于计算「即将入境」段进度）
     * @param nowMillis 当前时刻（UTC 毫秒）
     */
    fun compute(
        item: ReminderItem,
        startedAtMillis: Long,
        nowMillis: Long,
    ): PassLiveUpdateSnapshot {
        val aos = item.aosTimeMillis
        val los = item.losTimeMillis.coerceAtLeast(aos)
        val tca = item.maxElevationTimeMillis
        val hasValidPass = los > aos
        val timeoutAfter = (los - nowMillis + POST_LOS_GRACE_MS).coerceAtLeast(0L)

        // 1. 已过境（或非法零时长且已过 AOS）
        if (nowMillis >= los || (!hasValidPass && nowMillis >= aos)) {
            return PassLiveUpdateSnapshot(
                phase = PassLiveUpdatePhase.ENDED,
                progress = PROGRESS_MAX,
                progressMax = PROGRESS_MAX,
                segments = listOf(
                    PassProgressSegment(SEGMENT_DESCENDING, PROGRESS_MAX, COLOR_DESCENDING)
                ),
                points = emptyList(),
                shortCriticalText = "已结束",
                targetTimeMillis = los,
                remainingMillis = 0L,
                timeoutAfterMillis = 0L,
            )
        }

        // 2. 即将入境（now < AOS）
        if (nowMillis < aos) {
            val remaining = (aos - nowMillis).coerceAtLeast(0L)
            val totalLead = (aos - startedAtMillis).coerceAtLeast(1_000L)
            val elapsed = (nowMillis - startedAtMillis).coerceIn(0L, totalLead)
            val progress = ((elapsed.toDouble() / totalLead.toDouble()) * PROGRESS_MAX)
                .roundToInt()
                .coerceIn(0, PROGRESS_MAX)

            return PassLiveUpdateSnapshot(
                phase = PassLiveUpdatePhase.APPROACHING,
                progress = progress,
                progressMax = PROGRESS_MAX,
                segments = listOf(
                    PassProgressSegment(SEGMENT_APPROACHING, PROGRESS_MAX, COLOR_APPROACHING)
                ),
                points = emptyList(),
                shortCriticalText = formatShortChip(remaining, inPass = false),
                targetTimeMillis = aos,
                remainingMillis = remaining,
                timeoutAfterMillis = timeoutAfter,
            )
        }

        // 3. 正在过境（AOS <= now < LOS）
        val duration = (los - aos).coerceAtLeast(1L)
        val elapsed = (nowMillis - aos).coerceIn(0L, duration)
        val remaining = (los - nowMillis).coerceAtLeast(0L)
        val progress = ((elapsed.toDouble() / duration.toDouble()) * PROGRESS_MAX)
            .roundToInt()
            .coerceIn(0, PROGRESS_MAX)

        // 若记录了有效 TCA（严格落在 AOS 与 LOS 之间），分成「上升段 + 下降段」并在 TCA 打点
        val tcaPos = computeTcaPosition(aos, los, tca)
        val segments: List<PassProgressSegment>
        val points: List<PassProgressPoint>
        if (tcaPos != null) {
            segments = listOf(
                PassProgressSegment(SEGMENT_ASCENDING, tcaPos, COLOR_ASCENDING),
                PassProgressSegment(SEGMENT_DESCENDING, PROGRESS_MAX - tcaPos, COLOR_DESCENDING),
            )
            points = listOf(
                PassProgressPoint(POINT_TCA, tcaPos, COLOR_TCA_POINT)
            )
        } else {
            segments = listOf(
                PassProgressSegment(SEGMENT_ASCENDING, PROGRESS_MAX, COLOR_ASCENDING)
            )
            points = emptyList()
        }

        return PassLiveUpdateSnapshot(
            phase = PassLiveUpdatePhase.IN_PASS,
            progress = progress,
            progressMax = PROGRESS_MAX,
            segments = segments,
            points = points,
            shortCriticalText = formatShortChip(remaining, inPass = true),
            targetTimeMillis = los,
            remainingMillis = remaining,
            timeoutAfterMillis = timeoutAfter,
        )
    }

    /**
     * 计算 TCA 在进度条上的坐标；若 TCA 未记录或超出 (AOS, LOS) 范围返回 null。
     * 钳制在 [1, PROGRESS_MAX - 1]，确保上升段和下降段长度均为正整数
     * （Android `ProgressStyle.Segment` 要求 length > 0）。
     */
    internal fun computeTcaPosition(aosMillis: Long, losMillis: Long, tcaMillis: Long): Int? {
        if (tcaMillis <= 0L || losMillis <= aosMillis) return null
        if (tcaMillis <= aosMillis || tcaMillis >= losMillis) return null
        val ratio = (tcaMillis - aosMillis).toDouble() / (losMillis - aosMillis).toDouble()
        return (ratio * PROGRESS_MAX).roundToInt().coerceIn(1, PROGRESS_MAX - 1)
    }

    /**
     * 生成状态栏 Status Chip 短文本（严格控制在 6 字符以内，满足 Android 16 规范
     * 「少于 7 个字符时完整展示」）。
     *
     * - 即将入境：`10m` / `1m` / `45s`
     * - 在境剩余：`余5m` / `余45s`
     */
    fun formatShortChip(remainingMillis: Long, inPass: Boolean): String {
        val totalSec = ((remainingMillis.coerceAtLeast(0L) + 999L) / 1_000L)
        val value = when {
            totalSec >= 3600L -> "${(totalSec + 1800L) / 3600L}h"
            totalSec >= 60L -> "${(totalSec + 30L) / 60L}m"
            else -> "${totalSec}s"
        }
        return if (inPass) "余$value" else value
    }

    /**
     * 根据当前阶段和剩余时间计算下一次通知刷新的等待间隔（毫秒）。
     *
     * 权衡实时性与电量/系统限流：
     * - 距离 AOS/LOS 超过 2 分钟：每 15 秒刷新一次（进度平滑且避免频繁 notify 被系统节流）
     * - 距离 AOS/LOS 在 2 分钟以内：每 2 秒刷新一次（临近入境与在境末段秒级跟进，
     *   同时精确对齐到 AOS 与 LOS 边界，不错过阶段切换）
     */
    fun nextRefreshDelayMs(
        item: ReminderItem,
        nowMillis: Long,
    ): Long {
        val aos = item.aosTimeMillis
        val los = item.losTimeMillis.coerceAtLeast(aos)
        if (nowMillis >= los) return 0L

        val nextMilestone = if (nowMillis < aos) aos else los
        val toMilestone = (nextMilestone - nowMillis).coerceAtLeast(0L)
        val interval = when {
            // 在境全程（一般 5~15 分钟）采用较高频率刷新，让进度条和芯片平滑推进
            nowMillis >= aos && toMilestone <= 60_000L -> 2_000L
            nowMillis >= aos -> 5_000L
            // 即将入境：最后 60 秒 2 秒一刷，其余 15 秒一刷
            toMilestone <= 60_000L -> 2_000L
            else -> 15_000L
        }
        // 不跨过 AOS/LOS 里程碑，最小 500ms 防空转
        return minOf(interval, toMilestone).coerceAtLeast(500L)
    }

    /**
     * 格式化友好的剩余时长文案（用于通知标题/正文）：如 `9 分 30 秒` / `45 秒` / `1 小时 5 分`。
     */
    fun formatFriendlyDuration(remainingMillis: Long): String {
        val totalSec = ((remainingMillis.coerceAtLeast(0L) + 500L) / 1_000L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return when {
            hours > 0 -> if (minutes > 0) "${hours} 小时 ${minutes} 分" else "${hours} 小时"
            minutes > 0 -> if (seconds > 0 && minutes < 5) "${minutes} 分 ${seconds} 秒" else "${minutes} 分钟"
            else -> "${seconds} 秒"
        }
    }
}
