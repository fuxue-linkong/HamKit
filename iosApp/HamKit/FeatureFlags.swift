import Foundation
import Combine

/// 实验 / 可选功能开关（持久化在 UserDefaults）。
///
/// 对齐 Android `MainPagerConfig` / `SettingsRepository.aiAssistantEnabled`：
/// AI 助手默认关闭，开启后导航栏才出现 AI 助手页，设置里才显示 AI 助手设置入口。
final class FeatureFlagsStore: ObservableObject {

    static let shared = FeatureFlagsStore()

    static let keyAiAssistantEnabled = "ai_assistant_enabled"

    @Published var aiAssistantEnabled: Bool {
        didSet { defaults.set(aiAssistantEnabled, forKey: Self.keyAiAssistantEnabled) }
    }

    private let defaults = UserDefaults.standard

    private init() {
        aiAssistantEnabled = defaults.object(forKey: Self.keyAiAssistantEnabled) as? Bool ?? false
    }
}
