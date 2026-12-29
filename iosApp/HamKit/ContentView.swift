import SwiftUI
import Combine
import CoreLocation
import Foundation
import Shared

/// iOS 端首页：对齐 fork miuix 分支 `HomeMiuix.kt` 的卡片结构 ——
/// 时间卡（本地时间大字 + UTC + 天气 + 每日一言）→（AI 助手入口，受开关控制）→
/// 双区定位 / CW / APRS / FT8 / SSTV / QSO 入口卡。
///
/// 对齐上游 `0701faa2`（移除首页卫星列表入口，卫星已独立为一级 Tab）与
/// `6cd512b9`（定位入口标题改为「双区定位」）。
///
/// 与 Android 的差异：
/// - 天气走 iOS 侧 WeatherStore（高德 Web 服务），嵌在时间卡里；
/// - 雷达图移到「卫星详情」子页（Android 在 SatelliteDetail 页展示）。
struct ContentView: View {

    @ObservedObject var model: TrackerModel
    @ObservedObject var location: LocationProvider
    @ObservedObject private var flags = FeatureFlagsStore.shared

    var body: some View {
        MiuixPage {
            HomeTimeCard()

            // 卫星列表入口已移除（卫星独立为一级 Tab，上游 0701faa2）。

            if flags.aiAssistantEnabled {
                EntryCard(
                    title: "AI 助手",
                    summary: "卫星过境 / 频率 / 分区，直接问；可调用工具查真实数据",
                    systemImage: "sparkles",
                    route: .aiAssistant
                )
            }

            EntryCard(
                title: "双区定位",
                summary: "查看定位状态与位置地图",
                systemImage: "location.fill",
                route: .locationDetail
            )

            EntryCard(title: "CW 练习", summary: "自由练习 / 教程 / 摩斯电码编解码", systemImage: "dot.radiowaves.left.and.right", route: .cwPractice)
            // 原来的 dot.circle.and.cursorlines.rectangle 不是合法 SF Symbol，图标位是空的
            EntryCard(title: "APRS", summary: "业余无线电位置报告", systemImage: "antenna.radiowaves.left.and.right", route: .aprsMain)
            EntryCard(title: "FT8", summary: "数字模式编解码与通联", systemImage: "waveform.path.ecg", route: .ft8Main)
            EntryCard(title: "SSTV", summary: "慢扫描电视接收与解码", systemImage: "photo.on.rectangle.angled", route: .sstvMain(presetModeName: nil, autoStart: false))
            EntryCard(title: "QSO 日志", summary: "通联记录与 ADIF 导出", systemImage: "book.closed", route: .qsoLogList)
        }
        .navigationTitle("HamKit")
        // 必须显式 inline：默认 .large 会在状态栏下预留约 120pt 大标题区，
        // 而 Miuix 卡片页面上大标题不可见，表现就是首页顶部一大块空白。
        // 工具 / 设置页均为 inline，首页对齐（卡片顶到状态栏只留标准间距）。
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            WeatherStore.shared.refresh(latitude: model.latitude, longitude: model.longitude)
        }
        .onReceive(model.$latitude.dropFirst()) { _ in
            WeatherStore.shared.refresh(latitude: model.latitude, longitude: model.longitude)
        }
    }
}

// MARK: - 时间卡

/// 时间 + 日期 + UTC + 每日一言，对齐 Android `HomeHeaderMiuix` 的时间卡：
/// 本地时间大字（有天气 → primary，无 → outline），UTC 为次要文字行（无胶囊）。
/// 时钟每秒刷新只在本组件内部持有，避免整个首页跟着每秒重建。
private struct HomeTimeCard: View {

    @ObservedObject private var weather = WeatherStore.shared
    @ObservedObject private var quote = DailyQuoteStore.shared
    @State private var now = Date()
    private let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    /// 对齐 fork：时间色跟天气状态联动（拿到天气 → primary；还没有 → outline）。
    private var timeColor: Color {
        weather.now != nil ? MiuixTheme.primary : MiuixTheme.outline
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .firstTextBaseline) {
                Text(Self.timeFormatter.string(from: now))
                    .font(.system(size: 34, weight: .semibold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(timeColor)
                Spacer()
                Text(Self.dateFormatter.string(from: now))
                    .font(.system(size: 13))
                    .foregroundStyle(MiuixTheme.textSecondary)
            }

            // UTC 单独一行次要文字：HAM 习惯按 UTC 记时间，扫一眼就要能定位
            Text(Self.utcFormatter.string(from: now) + " UTC")
                .font(.system(size: 14).monospacedDigit())
                .foregroundStyle(MiuixTheme.textSecondary)

            // 天气尚未拿到且正在请求时给转圈指示（上游 b0ebfd94：加载场景补转圈）
            if weather.isLoading && weather.now == nil {
                HStack(spacing: 8) {
                    ProgressView()
                        .controlSize(.small)
                    Text(weather.summary)
                        .font(.system(size: 14))
                        .foregroundStyle(MiuixTheme.textSecondary)
                }
            } else {
                Text(weather.summary)
                    .font(.system(size: 14))
                    .foregroundStyle(MiuixTheme.textSecondary)
            }

            Text(quote.displayText)
                .font(.system(size: 12))
                .foregroundStyle(MiuixTheme.textTertiary)
                .lineLimit(2)
                .padding(.top, 2)
        }
        .miuixCard()
        .onReceive(timer) { now = $0 }
        .onAppear { quote.refreshIfNeeded() }
    }

    private static let timeFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "HH:mm:ss"
        return f
    }()
    private static let utcFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "HH:mm"
        f.timeZone = TimeZone(identifier: "UTC")
        return f
    }()
    private static let dateFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "EEE  yyyy-MM-dd"
        return f
    }()
}

// MARK: - 通用入口卡

/// 功能入口卡：对齐 miuix `ArrowPreference` 规格——
/// startAction 图标 24pt（onBackground 色，对齐 fork 各页 startAction 的 tint）、
/// 标题 17 Medium、摘要 14 次要色、右侧 40% 正色箭头。
struct EntryCard: View {

    let title: String
    let summary: String
    let systemImage: String
    /// 统一用值式导航：与页面内「设置」等 Route 链接走同一套 NavigationPath，
    /// 避免视图式 + 值式混用时新页面被压到栈底（点了没反应、返回才出现）。
    let route: Route

    var body: some View {
        NavigationLink(value: route) {
            MiuixRow(title: title, summary: summary, systemImage: systemImage, showsChevron: true)
                .background(MiuixTheme.card)
                .clipShape(RoundedRectangle(cornerRadius: MiuixTheme.radius, style: .continuous))
        }
        .buttonStyle(.plain)
    }
}

private extension Int64 {
    var date: Date { Date(timeIntervalSince1970: Double(self) / 1000.0) }
}

#Preview {
    NavigationStack {
        ContentView(model: TrackerModel(), location: LocationProvider())
    }
}
