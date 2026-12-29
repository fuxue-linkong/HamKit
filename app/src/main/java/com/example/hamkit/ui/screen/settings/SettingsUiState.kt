package com.example.hamkit.ui.screen.settings

import androidx.compose.runtime.Immutable
import com.example.hamkit.data.reminder.ReminderItem
import com.example.hamkit.data.reminder.ReminderSettings
import com.example.hamkit.data.wearable.WearableStatus
import com.example.hamkit.ui.util.LatestVersionInfo
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.example.hamkit.ui.UiMode

@Immutable
data class SettingsUiState(
    val uiMode: String = UiMode.DEFAULT_VALUE,
    val checkUpdate: Boolean = true,
    /** 是否允许接收 CI 自动构建版更新，默认关闭。 */
    val allowBuildUpdates: Boolean = false,
    val themeMode: Int = 0,
    val miuixMonet: Boolean = false,
    val keyColor: Int = 0,
    val colorStyle: String = PaletteStyle.TonalSpot.name,
    val colorSpec: String = ColorSpec.SpecVersion.Default.name,
    val enablePredictiveBack: Boolean = false,
    val enableBlur: Boolean = true,
    val enableFloatingBottomBar: Boolean = true,
    val enableFloatingBottomBarBlur: Boolean = true,
    val pageScale: Float = 1.0f,
    /** 背景不透明度：1f 不透明，0.5f 半透明。 */
    val backgroundAlpha: Float = 1f,
    /** 动效速度：STANDARD / FAST / OFF。 */
    val motionScale: String = "STANDARD",
    val customBackgroundUri: String = "",
    /** AI 助手开关：默认关闭，关闭时导航栏不显示 AI 页。 */
    val aiAssistantEnabled: Boolean = false,
    // ── 更新检查与下载 ──
    val updateChecking: Boolean = false,
    val updateAvailable: Boolean = false,
    val updateError: Boolean = false,
    /** 下载/校验失败的具体原因；为空时显示通用文案。 */
    val updateErrorMessage: String = "",
    val latestVersionInfo: LatestVersionInfo = LatestVersionInfo(),
    /** 下载进度 0-100，-1 表示未在下载，100 表示已完成 */
    val downloadProgress: Int = -1,
)

/**
 * 业务设置聚合：提醒设置、提醒列表。
 * 从 [com.example.hamkit.ui.MainViewModel] 收集。
 */
@Immutable
data class SettingsBusinessState(
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val reminderItems: List<ReminderItem> = emptyList(),
    /** 手环链路状态，展示在「手环提醒」分组 */
    val wearableStatus: WearableStatus = WearableStatus.Disabled,
)

@Immutable
data class SettingsScreenActions(
    val onSetCheckUpdate: (Boolean) -> Unit,
    /** 开关“接收构建版”更新。 */
    val onSetAllowBuildUpdates: (Boolean) -> Unit = {},
    val onOpenTheme: () -> Unit,
    val onSetUiModeIndex: (Int) -> Unit,
    val onOpenAbout: () -> Unit,
    /** 打开 AI 助手设置（协议 / API Key / 内网 / 隐私）。 */
    val onOpenAiSettings: () -> Unit = {},
    /** 开关 AI 助手：关闭时导航栏不显示 AI 页。 */
    val onSetAiAssistantEnabled: (Boolean) -> Unit = {},
    val onOpenPrivacy: () -> Unit = {},
    // 业务相关回调
    val onUpdateReminderSettings: (ReminderSettings) -> Unit = {},
    val onOpenReminderList: () -> Unit = {},
    /** 打开权限页（后台提醒相关的通知/精确闹钟/电池优化配置） */
    val onOpenPermissions: () -> Unit = {},
    /** 打开实验性功能页（手环、超级岛与测试入口集中地） */
    val onOpenLab: () -> Unit = {},
    /** 发一条测试提醒到手环，验证整条链路 */
    val onTestWearableAlert: () -> Unit = {},
    // 更新相关回调
    val onCheckUpdateNow: () -> Unit = {},
    val onDownloadAndInstall: () -> Unit = {},
    val onClearUpdateResult: () -> Unit = {},
    // 卫星分类配置导入 / 导出回调
    val onExportSatelliteCategories: () -> Unit = {},
    val onImportSatelliteCategories: () -> Unit = {},
)
