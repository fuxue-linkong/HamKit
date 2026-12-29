import SwiftUI

/// 「实验性功能」页：对应 Android `ui/screen/lab/LabRouteScreen.kt`（上游 `aa1dbc54`）。
///
/// 与设置页的稳定功能隔离，集中放置测试入口。
/// - 「发送测试过境通知」：与真实提醒同一条链路（`NotificationManager` 本地通知），
///   用假的 ISS 条目（AOS = 现在 + 15 秒），无需等待真实过境即可验证提醒弹不弹；
/// - 手环提醒、小米超级岛是 Android / HyperOS 专属（XMS 快应用 SDK、MIUI 扩展参数），
///   iOS 没有对应能力，这里以说明文字标注而不提供假开关。
struct LabView: View {

    @State private var testNotice: String?
    @State private var testSucceeded = false

    var body: some View {
        MiuixPage {
            // 说明卡：声明实验性质（对齐上游 lab_desc 卡）
            MiuixGroupCard {
                Text("这里集中放置尚未纳入常规设置或需要额外验证的实验功能与测试入口。")
                    .font(.system(size: 14))
                    .foregroundStyle(MiuixTheme.text)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(MiuixTheme.cardPadding)
            }

            // 通知测试
            VStack(alignment: .leading, spacing: 6) {
                SettingsSectionTitle("通知测试")
                MiuixGroupCard {
                    MiuixArrowRow(
                        title: "发送测试过境通知",
                        summary: "模拟一颗 15 秒后入境的 ISS，立即发出与真实提醒同链路的本地通知",
                        systemImage: "bell.badge"
                    ) {
                        NotificationManager.shared.sendTestPassNotification { granted in
                            testSucceeded = granted
                            testNotice = granted
                                ? "测试通知已发出：约 5 秒后投递，留意通知横幅或通知中心。"
                                : "通知未发出：请在系统设置里允许 HamKit 通知（或稍后再试）。"
                        }
                    }
                }
            }

            if let testNotice {
                StatusNoticeBar(text: testNotice, tone: testSucceeded ? .success : .error)
            }

            // Android 专属项的透明说明
            VStack(alignment: .leading, spacing: 6) {
                SettingsSectionTitle("Android 专属（不在 iOS 提供）")
                MiuixGroupCard {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("手环提醒（小米手环 9 快应用）与超级岛 / 实时动态通知依赖 XMS Android SDK 与 HyperOS 通知扩展参数，iOS 没有等价能力。")
                            .font(.system(size: 14))
                            .foregroundStyle(MiuixTheme.textSecondary)
                        Text("Android 16 的「Live Updates」是系统通知栏形态，iOS 对应的原生能力是「实时活动（Live Activities）」，需要单独立项开发。")
                            .font(.system(size: 14))
                            .foregroundStyle(MiuixTheme.textSecondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(MiuixTheme.cardPadding)
                }
            }
        }
        .navigationTitle("实验性功能")
        .navigationBarTitleDisplayMode(.inline)
        .tint(MiuixTheme.primary)
    }
}
