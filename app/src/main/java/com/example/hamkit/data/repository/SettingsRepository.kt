package com.example.hamkit.data.repository

interface SettingsRepository {
    var uiMode: String
    var checkUpdate: Boolean
    /** 允许检查/安装 CI 自动构建版（默认关闭）。 */
    var allowBuildUpdates: Boolean
    var themeMode: Int
    var miuixMonet: Boolean
    var keyColor: Int
    var colorStyle: String
    var colorSpec: String
    var enablePredictiveBack: Boolean
    var enableBlur: Boolean
    var enableFloatingBottomBar: Boolean
    var enableFloatingBottomBarBlur: Boolean
    var pageScale: Float
    var backgroundAlpha: Float
    var motionScale: String
    var customBackgroundUri: String

    /** AI 助手开关：默认关闭，关闭时导航栏不显示 AI 页。 */
    var aiAssistantEnabled: Boolean
}
