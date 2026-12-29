import SwiftUI
import Shared

/// iOS 端根视图：底部 Tab（首页 / 工具 / 设置），对应 Android 的
/// 「Home + 功能子页面 + 设置」结构。
///
/// 全局只持有一份 `TrackerModel` 与 `LocationProvider`，三个 Tab 共享，
/// 避免 TLE 重复拉取、定位重复请求（Android 端由 MainViewModel 承担同样职责）。
struct AppRootView: View {

    @StateObject private var model = TrackerModel()
    @StateObject private var location = LocationProvider()
    @ObservedObject private var theme = ThemeStore.shared
    @ObservedObject private var flags = FeatureFlagsStore.shared
    /// 当前选中的 Tab（用于「切换 AI 开关后当前页落回设置页」）。
    @State private var selectedTab: AppTab = .home
    /// 隐私同意状态：未同意时不请求定位（对齐 Android 首启流程：同意前不申请权限）。
    @StateObject private var consent = PrivacyConsentStore.shared
    @Environment(\.scenePhase) private var scenePhase
    /// 首页的导航栈。平时由 `NavigationLink(value:)` 驱动；
    /// CI 冒烟场景（`-smokeManage` / `-smokeDetail`）需要代码里主动入栈，
    /// 所以把它提成可写的 path。
    @State private var homePath = NavigationPath()

    var body: some View {
        TabView(selection: $selectedTab) {
            NavigationStack(path: $homePath) {
                ContentView(model: model, location: location)
                    .navigationDestination(for: Route.self) { route in
                        RouteDestination(route: route, model: model, location: location)
                    }
            }
            .tabItem {
                Label("首页", systemImage: "house.fill")
            }
            .tag(AppTab.home)

            // 卫星独立为一级页：复用卫星管理页内容，作为 Tab 根页自然没有返回按钮
            // （对齐上游 2590c604；定位/首页仍可通过路由进入卫星管理页）。
            NavigationStack {
                SatelliteManagementView(
                    model: model,
                    location: location,
                    isTopLevelTab: true
                )
                .navigationDestination(for: Route.self) { route in
                    RouteDestination(route: route, model: model, location: location)
                }
            }
            .tabItem {
                Label("卫星", systemImage: "scope")
            }
            .tag(AppTab.satellite)

            // AI 助手开关（默认关闭）开启时才出现在导航栏
            if flags.aiAssistantEnabled {
                NavigationStack {
                    AiAssistantView()
                        .navigationDestination(for: Route.self) { route in
                            RouteDestination(route: route, model: model, location: location)
                        }
                }
                .tabItem {
                    Label("AI", systemImage: "sparkles")
                }
                .tag(AppTab.ai)
            }

            NavigationStack {
                ToolsView(model: model)
                    .navigationDestination(for: Route.self) { route in
                        RouteDestination(route: route, model: model, location: location)
                    }
            }
            .tabItem {
                Label("工具", systemImage: "wrench.and.screwdriver.fill")
            }
            .tag(AppTab.tools)

            NavigationStack {
                SettingsView(model: model)
                    .navigationDestination(for: Route.self) { route in
                        RouteDestination(route: route, model: model, location: location)
                    }
            }
            .tabItem {
                Label("设置", systemImage: "gearshape.fill")
            }
            .tag(AppTab.settings)
        }
        .onChange(of: flags.aiAssistantEnabled) { _ in
            // 对齐上游：切换 AI 开关后当前页落回设置页（关闭时 AI 页消失，需要重新选页）。
            selectedTab = .settings
        }
        // 主题：强调色 + 深浅模式（设置里改完立即生效）
        .tint(theme.accentColor)
        .preferredColorScheme(theme.appearance.colorScheme)
        // 首启隐私同意：盖住整个 Tab（Android 是独立 Activity，iOS 用全屏覆盖）。
        // v2 起：老用户（同意过 v1）只弹「协议更新」页，不重复介绍功能。
        .overlay {
            if !consent.accepted {
                PrivacyConsentView(isAgreementUpdate: consent.needsAgreementUpdate) { aprsPublic in
                    // 先取补看标记再 accept（accept 会把它清掉）：
                    // 老用户定位早已授权，不重复请求；首启用户在同意后立即请求。
                    let isAgreementUpdate = consent.needsAgreementUpdate
                    consent.accept(aprsPublic: aprsPublic)
                    if !isAgreementUpdate {
                        location.requestLocation()
                    }
                }
                .transition(.opacity)
            }
        }
        .onAppear {
            // 数据层必须在启动时就接上：之前 SatelliteStore.configure 只在
            // 「卫星管理」页的 init 里调用，导致筛选页 / 分类页 / 详情页在首次
            // 进入管理页之前全是空数据——表现就是「必须退出再进一次才看得到」。
            SatelliteStore.shared.configure(model: model)
            // AI 工具层需要同一份卫星 / 定位数据；「打开页面」走首页导航栈
            AiAppFacadeImpl.shared.attach(model: model)
            AiAppFacadeImpl.shared.attach(location: location)
            AiAppFacadeImpl.shared.onNavigate = { [self] route in
                homePath.append(route)
            }
            model.start()
            // 只有已经同意过隐私政策的用户才主动要定位；
            // 首启时等用户在同意页点「同意并继续」再请求（见上面的 overlay）。
            // AI 截图场景不需要定位，跳过请求以免系统权限弹窗挡住界面；
            // 卫星相关冒烟仍照常请求。
            let args = ProcessInfo.processInfo.arguments
            let aiSmoke = args.contains("-smokeAI")
                || args.contains("-smokeAISettings")
                || args.contains("-smokeAISettingsSheet")
                || args.contains("-smokeAIModels")
            if consent.accepted && !aiSmoke {
                location.requestLocation()
            }
            runSmokeScenarioIfNeeded()
        }
        .onReceive(location.$coordinate.dropFirst()) { coordinate in
            guard let coordinate else { return }
            model.updateStation(latitude: coordinate.latitude, longitude: coordinate.longitude)
        }
        .onChange(of: scenePhase) { phase in
            switch phase {
            case .background:
                // 申请后台提醒刷新；音频会话保持激活以尽量延续接收
                BackgroundReminderScheduler.shared.schedule()
                AprsStore.shared.appDidEnterBackground()
            case .active:
                AudioSession.refreshIfNeeded()
                // 每次回前台主动重建一次提醒通知（iOS 的 BGAppRefresh 时机由系统决定、
                // 不可靠；主动重排等价于上游「无后台过境提醒」的自接力兜底）。
                model.applyReminderSettings()
                BackgroundReminderScheduler.shared.schedule()
                // APRS-IS 是常驻 TCP：进后台会被系统挂起，回前台必须确认还在线
                AprsStore.shared.appDidBecomeActive()
            default:
                break
            }
        }
    }

    /// CI 冒烟场景：没有 Mac 的机器上只能靠截图验证。
    ///
    /// - `-smokeManage`：等 TLE 拉取完成后自动进入「卫星管理」页（截图里能看到
    ///   轨道目录 / 业余卫星两个计数）；
    /// - `-smokeDetail`：再进一层卫星详情，验证「点卫星直接进详情」。
    ///
    /// 正常启动时这两个分支都不会命中，对用户零影响。
    private func runSmokeScenarioIfNeeded() {
        let args = ProcessInfo.processInfo.arguments
        // 冒烟/截图场景是全新安装，隐私同意页会挡在前面；CI 只验证界面，
        // 这类启动参数下直接记为已同意，避免截图全部停在同意页。
        if args.contains(where: { $0.hasPrefix("-smoke") }), !consent.accepted {
            consent.accept(aprsPublic: false)
        }
        // AI 截图：进入 AI 助手（-smokeAISettings 再进一层设置；
        // -smokeAIModels 由 AiAssistantView 自己弹出模型切换面板）。
        if args.contains("-smokeAI")
            || args.contains("-smokeAISettings")
            || args.contains("-smokeAISettingsSheet")
            || args.contains("-smokeAIModels") {
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { [self] in
                self.homePath.append(Route.aiAssistant)
                guard args.contains("-smokeAISettings") else { return }
                DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { [self] in
                    self.homePath.append(Route.aiSettings)
                }
            }
            return
        }

        let wantsManage = args.contains("-smokeManage") || args.contains("-smokeDetail")
        guard wantsManage else { return }
        // 给 TLE（业余源 + 全量目录）留出下载与解析时间。
        // 转义闭包里必须显式写 self（Swift 的 capture 规则），@State 的存储是引用盒，
        // 拷贝出去的 self 仍然指向同一份 NavigationPath。
        DispatchQueue.main.asyncAfter(deadline: .now() + 10) { [self] in
            self.homePath.append(Route.satelliteManagement)
            guard args.contains("-smokeDetail") else { return }
            DispatchQueue.main.asyncAfter(deadline: .now() + 2) { [self] in
                self.homePath.append(Route.satelliteDetail(norad: 25544))
            }
        }
    }
}

/// 主导航一级页（对应上游 `MainPage`：HOME → SATELLITE →（AI）→ SETTINGS，
/// iOS 额外保留自有的「工具」Tab 作为功能总入口）。
private enum AppTab: Hashable {
    case home
    case satellite
    case ai
    case tools
    case settings
}

#Preview {
    AppRootView()
}