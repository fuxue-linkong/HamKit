import SwiftUI

/// 数字强调档位：与 Android `StatCell` 的 `StatEmphasis` 一致（单位 pt ≈ Android sp）。
///
/// 上游提交：`99d8f98c`（统一数字对组件 StatCell，收敛详情/管理/雷达/地图/AI 卡 10 处实现）。
enum StatEmphasis {
    case hero
    case primary
    case inline

    var fontSize: CGFloat {
        switch self {
        case .hero:    return 30
        case .primary: return 22
        case .inline:  return 15
        }
    }
}

/// 统一的「数字 + 标签」组件（对齐 Android `ui/component/StatCell.kt`）。
///
/// 字号固定三档（30 / 22 / 15），避免各页面 9.5–30sp 混用；数字启用等宽字形防跳动，
/// 颜色取主题色或正文色，标签取 60% 次要文字色。
struct StatCell: View {

    let value: String
    let label: String
    var emphasis: StatEmphasis = .inline
    var valueColor: Color = MiuixTheme.primary
    var centered: Bool = false

    var body: some View {
        VStack(alignment: centered ? .center : .leading, spacing: 2) {
            Text(value)
                .font(.system(size: emphasis.fontSize, weight: .semibold))
                .monospacedDigit()
                .foregroundStyle(valueColor)
            Text(label)
                .font(.system(size: emphasis == .hero ? 12 : 11))
                .foregroundStyle(MiuixTheme.textSecondary)
        }
        .frame(maxWidth: centered ? .infinity : nil)
    }
}

/// 状态语义色（对齐 Android `SafeColors.statusColors` 的三件套：
/// foreground / container / onContainer）。
///
/// 上游提交：`6ede6bcc`（状态色令牌化）。iOS 端 `MiuixTheme` 已有对应的
/// success/error/info 图标与容器色，这里补 warning 并统一成按语义取色入口，
/// 供探针结果条、权限卡、状态徽章等场景使用，避免各处再写硬编码 `0x...`。
enum StatusTone {
    case success
    case error
    case info
    case warning
}

struct StatusColors {
    let foreground: Color
    let container: Color
    let onContainer: Color
}

extension MiuixTheme {

    static let warningIcon = dynamic(light: 0xE68600, dark: 0xFFB74D)
    static let warningContainer = dynamic(light: 0xFFF3D6, dark: 0x3A2A0B)

    static func statusColors(_ tone: StatusTone) -> StatusColors {
        switch tone {
        case .success:
            return StatusColors(
                foreground: successIcon,
                container: successContainer,
                onContainer: text
            )
        case .error:
            return StatusColors(
                foreground: errorIcon,
                container: errorContainer,
                onContainer: text
            )
        case .info:
            return StatusColors(
                foreground: infoIcon,
                container: infoContainer,
                onContainer: text
            )
        case .warning:
            return StatusColors(
                foreground: warningIcon,
                container: warningContainer,
                onContainer: text
            )
        }
    }
}

/// 设置页分区标题（对齐 Android `SettingsSectionTitle`）：14sp Medium 次要文字，
/// 左内边距 16，与下方卡片间距 6。
struct SettingsSectionTitle: View {

    let title: String

    init(_ title: String) {
        self.title = title
    }

    var body: some View {
        Text(title)
            .font(.system(size: 14, weight: .medium))
            .foregroundStyle(MiuixTheme.textSecondary)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 4)
            .padding(.top, 2)
    }
}

/// 状态色结果条（对应 Android `ProbeNotice`）：圆角 12、容器色底、左侧状态点 + 正文。
/// 用于把「测试连接」等探针结果就近显示在触发按钮所在的卡里。
struct StatusNoticeBar: View {

    let text: String
    let tone: StatusTone

    var body: some View {
        let colors = MiuixTheme.statusColors(tone)
        HStack(alignment: .top, spacing: 8) {
            Circle()
                .fill(colors.foreground)
                .frame(width: 8, height: 8)
                .padding(.top, 6)
            Text(text)
                .font(.system(size: 14))
                .foregroundStyle(colors.onContainer)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(12)
        .background(colors.container)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}
