package com.example.hamkit.ui.screen.satellite

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.hamkit.ui.theme.Radii
import kotlin.math.PI
import kotlin.math.sin

/**
 * 卫星卡片的在境倒计时背景容器。
 *
 * 背景层从右向左收缩的淡色填充 + 右缘水波 + 随剩余进度由主色渐隐的边框，
 * 绘制在内容之下。进度每秒更新一次，但动画过渡用 1 秒线性插值，视觉上连续收缩；
 * 水波相位无限循环；所有动画状态都只在 Canvas 的 draw 阶段读取，不触发每帧重组。
 *
 * 非在境（active=false）时不绘制任何填充或边框，出境瞬间即清零。
 *
 * @param progress 目标进度 0..1（1=入境满格，0=出境）
 * @param active   是否处于在境阶段
 * @param accentColor 主题主色，填充与边框均由此派生
 * @param totalDurationMillis 本次过境总时长（AOS→LOS），用于计算最后 3 秒的边框渐隐
 */
@Composable
fun SatellitePassCardContainer(
    progress: Float,
    active: Boolean,
    accentColor: Color,
    totalDurationMillis: Long,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val animatedProgress = remember { Animatable(0f) }
    val wasActive = remember { mutableStateOf(false) }

    LaunchedEffect(active, progress) {
        val target = progress.coerceIn(0f, 1f)
        when {
            !active -> {
                // 非在境立即清零，不留收缩尾巴
                wasActive.value = false
                animatedProgress.snapTo(0f)
            }
            !wasActive.value -> {
                // 入境瞬间直接满格（或中途进入页面时直接显示当前进度），不做从 0 补满
                wasActive.value = true
                animatedProgress.snapTo(target)
            }
            else -> {
                // 页面每秒刷新一次进度，用 1 秒线性过渡衔接，避免每秒跳一格
                animatedProgress.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 1_000, easing = LinearEasing),
                )
            }
        }
    }

    // 水波相位：只在在境时创建，离开在境不保留无限动画
    val wavePhase: State<Float>? = if (active) {
        val transition = rememberInfiniteTransition(label = "satellitePassWave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2_400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "satellitePassWavePhase",
        )
    } else {
        null
    }

    // 复用水波 Path，避免 60fps 绘制时反复分配
    val mainWave = remember { Path() }
    val secondWave = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.Control))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            // 状态只在绘制阶段读取：动画只触发重绘，不触发重组
            val p = animatedProgress.value
            val phase = wavePhase?.value ?: 0f
            if (!active || p <= 0.001f) return@Canvas

            val fillMain = accentColor.copy(alpha = 0.14f)
            val fillSecond = accentColor.copy(alpha = 0.08f)

            if (p >= 0.999f) {
                // 接近满格时直接铺满，避免波峰越出边界
                drawRect(color = fillMain)
            } else {
                val baseX = size.width * p
                val stepPx = 2.dp.toPx().coerceAtLeast(1f)

                // 副波先画（更淡、波长更长、相位错开），再叠主波，形成水纹起伏
                buildWavePath(
                    path = secondWave,
                    height = size.height,
                    baseX = baseX,
                    amplitude = 2.5.dp.toPx(),
                    wavelength = 40.dp.toPx(),
                    phase = phase + PI.toFloat(),
                    stepPx = stepPx,
                )
                drawPath(secondWave, color = fillSecond)

                buildWavePath(
                    path = mainWave,
                    height = size.height,
                    baseX = baseX,
                    amplitude = 4.dp.toPx(),
                    wavelength = 28.dp.toPx(),
                    phase = phase,
                    stepPx = stepPx,
                )
                drawPath(mainWave, color = fillMain)
            }

            // 边框：整个在境期间保持主色，只在出境前最后 3 秒逐渐淡成透明
            val strokePx = 1.5.dp.toPx()
            val inset = strokePx / 2f
            val borderAlpha = satellitePassBorderAlpha(p, totalDurationMillis)
            val borderColor = lerp(accentColor, Color.White, 1f - borderAlpha)
                .copy(alpha = borderAlpha)
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(inset, inset),
                size = Size((size.width - strokePx).coerceAtLeast(0f), (size.height - strokePx).coerceAtLeast(0f)),
                cornerRadius = CornerRadius((Radii.Control.toPx() - inset).coerceAtLeast(0f)),
                style = Stroke(width = strokePx),
            )
        }
        content()
    }
}

/**
 * 构建左侧填充、右缘为正弦波的闭合路径。
 * 左边界固定在 x=0，右边界为 `baseX + amplitude * sin(2π*y/wavelength + phase)`。
 */
private fun DrawScope.buildWavePath(
    path: Path,
    height: Float,
    baseX: Float,
    amplitude: Float,
    wavelength: Float,
    phase: Float,
    stepPx: Float,
) {
    path.reset()
    path.moveTo(0f, 0f)

    var y = 0f
    while (y <= height) {
        val edgeX = waveEdgeX(y, baseX, amplitude, wavelength, phase)
        path.lineTo(edgeX, y)
        y += stepPx
    }
    // 确保底边闭合（最后一次循环可能已超过 height）
    path.lineTo(waveEdgeX(height, baseX, amplitude, wavelength, phase), height)
    path.lineTo(0f, height)
    path.close()
}

private fun waveEdgeX(
    y: Float,
    baseX: Float,
    amplitude: Float,
    wavelength: Float,
    phase: Float,
): Float {
    val angle = 2.0 * PI * y / wavelength + phase
    return baseX + amplitude * sin(angle).toFloat()
}
