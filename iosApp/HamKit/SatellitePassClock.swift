import Foundation
import SwiftUI
import Shared

// MARK: - 过境卡片实时相位（上游 SatellitePassClock.kt 的 iOS 等价）

/// 过境卡片在当前时刻的展示相位。
/// 不依赖预测时刻写入的 `isCurrentlyVisible` 快照，AOS / LOS 到点立即切换。
enum SatellitePassPhase: Equatable {
    case none
    case upcoming(aosText: String, remainingText: String)
    case inPass(losText: String, remainingText: String)
    case ended
}

private let satellitePassClockFormatter: DateFormatter = {
    let f = DateFormatter()
    f.dateFormat = "MM-dd HH:mm"
    return f
}()

func formatPassRemaining(_ intervalSeconds: Int) -> String {
    let s = max(0, intervalSeconds)
    let hours = s / 3600
    let minutes = (s % 3600) / 60
    if hours > 0 { return "\(hours)小时\(minutes)分" }
    if minutes > 0 { return "\(minutes)分\(s % 60)秒" }
    return "\(s)秒"
}

/// 按当前时刻计算过境卡片相位（`nowMs` 为 UTC 毫秒）。
func satellitePassClockState(pass: PassSnapshot?, nowMs: Int64) -> SatellitePassPhase {
    guard let pass else { return .none }
    let aos = pass.aosMs
    let los = pass.losMs
    if nowMs < aos {
        let remaining = Int((aos - nowMs) / 1000)
        return .upcoming(
            aosText: satellitePassClockFormatter.string(from: Date(timeIntervalSince1970: Double(aos) / 1000)),
            remainingText: formatPassRemaining(remaining)
        )
    }
    if nowMs < los {
        let remaining = Int((los - nowMs) / 1000)
        return .inPass(
            losText: satellitePassClockFormatter.string(from: Date(timeIntervalSince1970: Double(los) / 1000)),
            remainingText: formatPassRemaining(remaining)
        )
    }
    return .ended
}

/// 当前是否处于在境（实时推导；GEO 恒定可见的卡片同样适用 AOS..LOS 窗口）。
func satellitePassIsActive(pass: PassSnapshot?, nowMs: Int64) -> Bool {
    guard let pass, pass.losMs > pass.aosMs else { return false }
    return nowMs >= pass.aosMs && nowMs < pass.losMs
}

/// 在境进度：入境为 1，随时间线性减少，出境归零（非在境返回 0）。
func satellitePassProgress(pass: PassSnapshot?, nowMs: Int64) -> CGFloat {
    guard let pass, pass.losMs > pass.aosMs else { return 0 }
    if nowMs < pass.aosMs || nowMs >= pass.losMs { return 0 }
    let ratio = Double(pass.losMs - nowMs) / Double(pass.losMs - pass.aosMs)
    return CGFloat(min(max(ratio, 0), 1))
}

/// 边框仅在出境前 3 秒渐隐（上游 `09f05ce3`）：非在境时返回 nil（不画边框）。
func satellitePassBorderAlpha(pass: PassSnapshot?, nowMs: Int64) -> CGFloat? {
    guard satellitePassIsActive(pass: pass, nowMs: nowMs), let pass else { return nil }
    let remainingMs = pass.losMs - nowMs
    let fadeWindowMs: Int64 = 3_000
    if remainingMs >= fadeWindowMs { return 1 }
    return CGFloat(max(Double(remainingMs) / Double(fadeWindowMs), 0))
}

// MARK: - 在境卡片容器（上游 SatellitePassProgressBackground.kt 的 iOS 等价）

/// 在境倒计时卡片容器：背景从右向左收缩的淡色填充 + 右缘双层水波，
/// 外框随进度由主色渐隐并在最后 3 秒淡出；非在境时不绘制任何填充或边框。
///
/// 与上游一致：入场瞬间直接对齐当前进度，不播从 0 补满动画；进度只在绘制阶段读取，
/// 每秒更新不产生跳变感（Canvas 曲线按相位连续计算）。
struct SatellitePassCardContainer<Content: View>: View {

    let progress: CGFloat
    let active: Bool
    let borderAlpha: CGFloat?
    var accentColor: Color = MiuixTheme.primary
    @ViewBuilder let content: () -> Content

    private let cornerRadius: CGFloat = MiuixTheme.radius

    var body: some View {
        content()
            .background(progressLayer)
            .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
            .overlay(
                // 边框与容器使用同一个圆角常量，避免四角被裁（上游 cd01e424）
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .strokeBorder(
                        accentColor.opacity(borderAlpha ?? 0),
                        lineWidth: 1.5
                    )
                    .allowsHitTesting(false)
            )
            .animation(.linear(duration: 1), value: progress)
            .animation(.easeInOut(duration: 0.3), value: active)
    }

    @ViewBuilder
    private var progressLayer: some View {
        if active, progress > 0.001 {
            // 在境时用水波持续流动；非在境不挂 TimelineView，不给列表增加无谓重绘
            TimelineView(.periodic(from: .now, by: 0.1)) { context in
                waveCanvas(phase: context.date.timeIntervalSinceReferenceDate)
            }
        } else {
            Color.clear
        }
    }

    private func waveCanvas(phase time: TimeInterval) -> some View {
        let phase = CGFloat((time.truncatingRemainder(dividingBy: 2.4)) / 2.4 * 2 * .pi)
        return Canvas { context, size in
            let p = min(max(progress, 0), 1)
            if p >= 0.999 {
                context.fill(
                    Path(CGRect(origin: .zero, size: size)),
                    with: .color(accentColor.opacity(0.14))
                )
            } else {
                let baseX = size.width * p
                drawWave(
                    context: &context,
                    size: size,
                    baseX: baseX,
                    amplitude: 2.5,
                    wavelength: 40,
                    phase: phase + .pi,
                    color: accentColor.opacity(0.08)
                )
                drawWave(
                    context: &context,
                    size: size,
                    baseX: baseX,
                    amplitude: 4,
                    wavelength: 28,
                    phase: phase,
                    color: accentColor.opacity(0.14)
                )
            }
        }
    }

    private func drawWave(
        context: inout GraphicsContext,
        size: CGSize,
        baseX: CGFloat,
        amplitude: CGFloat,
        wavelength: CGFloat,
        phase: CGFloat,
        color: Color
    ) {
        var path = Path()
        let step: CGFloat = 2
        var y: CGFloat = 0
        path.move(to: CGPoint(x: baseX + waveOffset(y: 0, amplitude: amplitude, wavelength: wavelength, phase: phase), y: 0))
        while y <= size.height {
            let x = baseX + waveOffset(y: y, amplitude: amplitude, wavelength: wavelength, phase: phase)
            path.addLine(to: CGPoint(x: x, y: y))
            y += step
        }
        path.addLine(to: CGPoint(x: baseX, y: size.height))
        path.addLine(to: CGPoint(x: baseX, y: 0))
        path.closeSubpath()
        context.fill(path, with: .color(color))
    }

    private func waveOffset(y: CGFloat, amplitude: CGFloat, wavelength: CGFloat, phase: CGFloat) -> CGFloat {
        let rad = y / max(wavelength, 1) * 2 * .pi + phase
        return amplitude * CGFloat(sin(Double(rad)))
    }

}
