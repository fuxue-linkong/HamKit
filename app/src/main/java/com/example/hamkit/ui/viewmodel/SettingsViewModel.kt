package com.example.hamkit.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.hamkit.BuildConfig
import com.example.hamkit.radioApp
import com.example.hamkit.data.repository.SettingsRepository
import com.example.hamkit.data.repository.SettingsRepositoryImpl
import com.example.hamkit.ui.screen.settings.SettingsUiState
import com.example.hamkit.ui.theme.ColorMode
import com.example.hamkit.ui.util.ApkVerifier
import com.example.hamkit.ui.util.LatestVersionInfo
import com.example.hamkit.ui.util.checkNewVersion
import com.example.hamkit.ui.util.compareVersionNames
import com.example.hamkit.ui.util.downloadApk
import com.example.hamkit.ui.util.isAllowedUpdateUrl
import java.io.File

class SettingsViewModel(
    private val repo: SettingsRepository = SettingsRepositoryImpl()
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val checkUpdate = repo.checkUpdate
            val allowBuildUpdates = repo.allowBuildUpdates
            val themeMode = repo.themeMode
            val miuixMonet = repo.miuixMonet
            val keyColor = repo.keyColor
            val enablePredictiveBack = repo.enablePredictiveBack
            val enableBlur = repo.enableBlur
            val backgroundAlpha = repo.backgroundAlpha
            val motionScale = repo.motionScale
            val enableFloatingBottomBar = repo.enableFloatingBottomBar
            val enableFloatingBottomBarBlur = repo.enableFloatingBottomBarBlur
            val pageScale = repo.pageScale
            val colorStyle = repo.colorStyle
            val colorSpec = repo.colorSpec
            val uiMode = repo.uiMode
            val customBackgroundUri = repo.customBackgroundUri
            val aiAssistantEnabled = repo.aiAssistantEnabled

            _uiState.update {
                it.copy(
                    uiMode = uiMode,
                    checkUpdate = checkUpdate,
                    allowBuildUpdates = allowBuildUpdates,
                    themeMode = themeMode,
                    miuixMonet = miuixMonet,
                    keyColor = keyColor,
                    enablePredictiveBack = enablePredictiveBack,
                    enableBlur = enableBlur,
                    backgroundAlpha = backgroundAlpha,
                    motionScale = motionScale,
                    enableFloatingBottomBar = enableFloatingBottomBar,
                    enableFloatingBottomBarBlur = enableFloatingBottomBarBlur,
                    pageScale = pageScale,
                    colorStyle = colorStyle,
                    colorSpec = colorSpec,
                    customBackgroundUri = customBackgroundUri,
                    aiAssistantEnabled = aiAssistantEnabled,
                )
            }
        }
    }

    /** 开关 AI 助手：导航栏页签数量随之变化，由 MainActivity 的 listener 感知。 */
    fun setAiAssistantEnabled(enabled: Boolean) {
        repo.aiAssistantEnabled = enabled
        _uiState.update { it.copy(aiAssistantEnabled = enabled) }
    }

    fun setCheckUpdate(enabled: Boolean) {
        repo.checkUpdate = enabled
        _uiState.update { it.copy(checkUpdate = enabled) }
    }

    /** 开关“接收构建版”：切换后清掉旧检查结果，开启时立即按新渠道检查一次。 */
    fun setAllowBuildUpdates(enabled: Boolean) {
        repo.allowBuildUpdates = enabled
        _uiState.update { it.copy(allowBuildUpdates = enabled) }
        if (_uiState.value.updateAvailable || _uiState.value.latestVersionInfo.versionName.isNotEmpty()) {
            clearUpdateResult()
        }
        // 仅自动检查开启时立即检查，避免自动更新关闭时仍弹出更新框
        if (enabled && _uiState.value.checkUpdate) {
            checkUpdateNow(force = true)
        }
    }

    fun setUiMode(mode: String) {
        val oldMode = repo.uiMode
        val currentThemeMode = repo.themeMode

        val newThemeMode = when (oldMode) {
            "material" if mode == "miuix" -> {
                val colorMode = ColorMode.fromValue(currentThemeMode)
                val baseMode = if (colorMode == ColorMode.DARK_AMOLED) 2 else currentThemeMode
                if (repo.miuixMonet && !colorMode.isMonet) {
                    ColorMode.fromValue(baseMode).toMonetMode()
                } else if (!repo.miuixMonet && colorMode.isMonet) {
                    ColorMode.fromValue(baseMode).toNonMonetMode()
                } else baseMode
            }

            "miuix" if mode == "material" -> {
                val colorMode = ColorMode.fromValue(currentThemeMode)
                if (colorMode.isMonet) {
                    colorMode.toNonMonetMode()
                } else currentThemeMode
            }

            else -> currentThemeMode
        }

        repo.uiMode = mode
        repo.themeMode = newThemeMode
        _uiState.update { it.copy(uiMode = mode, themeMode = newThemeMode) }
    }

    fun setThemeMode(mode: Int) {
        val currentUiMode = repo.uiMode
        val effectiveMode = if (currentUiMode == "miuix" && _uiState.value.miuixMonet) {
            mode + 3
        } else {
            mode
        }
        repo.themeMode = effectiveMode
        _uiState.update { it.copy(themeMode = effectiveMode) }
    }

    fun setColorMode(mode: ColorMode) {
        repo.themeMode = mode.value
        _uiState.update { it.copy(themeMode = mode.value) }
    }

    fun setMiuixMonet(enabled: Boolean) {
        val currentThemeMode = repo.themeMode
        val colorMode = ColorMode.fromValue(currentThemeMode)
        val newThemeMode = if (enabled) {
            if (!colorMode.isMonet) colorMode.toMonetMode() else currentThemeMode
        } else {
            if (colorMode.isMonet) colorMode.toNonMonetMode() else currentThemeMode
        }
        repo.miuixMonet = enabled
        repo.themeMode = newThemeMode
        _uiState.update { it.copy(miuixMonet = enabled, themeMode = newThemeMode) }
    }

    fun setKeyColor(color: Int) {
        repo.keyColor = color
        _uiState.update { it.copy(keyColor = color) }
    }

    fun setColorStyle(style: String) {
        repo.colorStyle = style
        _uiState.update { it.copy(colorStyle = style) }
    }

    fun setColorSpec(spec: String) {
        repo.colorSpec = spec
        _uiState.update { it.copy(colorSpec = spec) }
    }

    fun setEnablePredictiveBack(enabled: Boolean) {
        repo.enablePredictiveBack = enabled
        _uiState.update { it.copy(enablePredictiveBack = enabled) }
    }

    fun setMotionScale(value: String) {
        repo.motionScale = value
        _uiState.update { it.copy(motionScale = value) }
    }

    fun setBackgroundAlpha(value: Float) {
        val v = value.coerceIn(0.5f, 1f)
        repo.backgroundAlpha = v
        _uiState.update { it.copy(backgroundAlpha = v) }
    }

    fun setEnableBlur(enabled: Boolean) {
        repo.enableBlur = enabled
        _uiState.update { it.copy(enableBlur = enabled) }
    }

    fun setEnableFloatingBottomBar(enabled: Boolean) {
        repo.enableFloatingBottomBar = enabled
        _uiState.update { it.copy(enableFloatingBottomBar = enabled) }
    }

    fun setEnableFloatingBottomBarBlur(enabled: Boolean) {
        repo.enableFloatingBottomBarBlur = enabled
        _uiState.update { it.copy(enableFloatingBottomBarBlur = enabled) }
    }

    fun setPageScale(scale: Float) {
        repo.pageScale = scale
        _uiState.update { it.copy(pageScale = scale) }
    }

    fun setCustomBackgroundUri(uri: String) {
        repo.customBackgroundUri = uri
        _uiState.update { it.copy(customBackgroundUri = uri) }
    }

    fun clearCustomBackgroundUri() {
        repo.customBackgroundUri = ""
        _uiState.update { it.copy(customBackgroundUri = "") }
    }

    // ── 更新检查与下载安装 ──────────────────────────────────────────

    /**
     * 自动检查节流间隔：6 小时。
     *
     * 未认证 GitHub API 限额 60 次/小时/IP，避免用户频繁进出应用消耗额度。
     * 仅对自动检查路径（force = false）生效；设置页"立即检查"按钮强制检查。
     */
    private val updateThrottleMs = 6L * 60 * 60 * 1000

    private val updatePrefs by lazy {
        radioApp.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }

    /**
     * 检查更新。
     *
     * - [force] = true（默认）：跳过节流，立即请求。设置页"立即检查"按钮使用。
     * - [force] = false：节流生效，距上次检查不足 [updateThrottleMs] 则跳过。自动检查路径使用。
     *
     * 检查中设置 [SettingsUiState.updateChecking]，完成后填充
     * [SettingsUiState.latestVersionInfo] 和 [SettingsUiState.updateAvailable]。
     */
    fun checkUpdateNow(force: Boolean = true) {
        if (_uiState.value.updateChecking) return
        if (!force) {
            val last = updatePrefs.getLong("last_update_check_time", 0L)
            if (last > 0 && System.currentTimeMillis() - last < updateThrottleMs) return
        }
        updatePrefs.edit { putLong("last_update_check_time", System.currentTimeMillis()) }
        _uiState.update { it.copy(updateChecking = true, updateError = false, updateErrorMessage = "") }
        viewModelScope.launch {
            val allowBuild = repo.allowBuildUpdates
            val info = withContext(kotlinx.coroutines.Dispatchers.IO) { checkNewVersion(allowBuild) }
            // 请求期间用户关闭了构建版开关：丢弃可能已经查到的构建版结果
            if (info.isBuildVersion && !repo.allowBuildUpdates) {
                _uiState.update {
                    it.copy(
                        updateChecking = false,
                        latestVersionInfo = LatestVersionInfo(),
                        updateAvailable = false,
                        updateError = false,
                        updateErrorMessage = "",
                        downloadProgress = -1,
                    )
                }
                return@launch
            }
            val hasUpdate = isUpdateAvailable(info)
            _uiState.update {
                it.copy(
                    updateChecking = false,
                    latestVersionInfo = info,
                    updateAvailable = hasUpdate,
                    updateError = false,
                    updateErrorMessage = "",
                    downloadProgress = -1,
                )
            }
        }
    }

    /**
     * 判断检查结果是否比当前版本更新。
     *
     * 优先按版本名比较（支持构建版第 4 位小版本号）；
     * 手工发布导致版本名无法解析时，回退到 versionCode 比较。
     */
    private fun isUpdateAvailable(info: LatestVersionInfo): Boolean {
        if (info.downloadUrl.isEmpty()) return false
        val compared = compareVersionNames(info.versionName, BuildConfig.VERSION_NAME)
        return when {
            compared == null -> info.versionCode > BuildConfig.VERSION_CODE
            compared > 0 -> true
            // 版本名相同但 versionCode 增加（手工补发）仍视为更新
            compared == 0 -> info.versionCode > BuildConfig.VERSION_CODE
            else -> false
        }
    }

    /**
     * 下载最新版 APK 并触发安装。
     *
     * 下载进度通过 [SettingsUiState.downloadProgress] 暴露（0-100，-1 表示未下载）。
     * 下载完成后通过 FileProvider + ACTION_VIEW 触发系统安装器。
     */
    fun downloadAndInstall() {
        val info = _uiState.value.latestVersionInfo
        if (info.downloadUrl.isEmpty()) return
        if (_uiState.value.downloadProgress >= 0) return // 正在下载中
        if (!isAllowedUpdateUrl(info.downloadUrl)) {
            _uiState.update {
                it.copy(
                    downloadProgress = -1,
                    updateError = true,
                    updateErrorMessage = "更新地址不在允许的域名内，已拒绝下载",
                )
            }
            return
        }
        _uiState.update {
            it.copy(downloadProgress = 0, updateError = false, updateErrorMessage = "")
        }
        viewModelScope.launch {
            // 构建版共用基础 versionCode，缓存文件名带上完整版本名避免相互覆盖
            val safeVersionName = info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val destFile = File(radioApp.cacheDir, "update_${safeVersionName}_${info.versionCode}.apk")
            val success = withContext(kotlinx.coroutines.Dispatchers.IO) {
                downloadApk(info.downloadUrl, destFile) { progress ->
                    _uiState.update { it.copy(downloadProgress = progress) }
                }
            }
            if (!success) {
                _uiState.update {
                    it.copy(
                        downloadProgress = -1,
                        updateError = true,
                        updateErrorMessage = "更新包下载失败或地址不可信",
                    )
                }
                return@launch
            }

            val verification = withContext(kotlinx.coroutines.Dispatchers.IO) {
                ApkVerifier.verify(radioApp, destFile, info.sha256)
            }
            if (!verification.ok) {
                destFile.delete()
                _uiState.update {
                    it.copy(
                        downloadProgress = -1,
                        updateError = true,
                        updateErrorMessage = verification.message.ifBlank { "更新包校验失败" },
                    )
                }
                return@launch
            }

            installApk(destFile)
            // 安装器接管后清掉更新态：安装失败/取消返回 App 时不再复弹更新弹层
            clearUpdateResult()
        }
    }

    /** 清除更新检查结果（关闭对话框时调用）。 */
    fun clearUpdateResult() {
        _uiState.update {
            it.copy(
                updateAvailable = false,
                updateErrorMessage = "",
                latestVersionInfo = LatestVersionInfo(),
                // 必须一并重置错误态与进度：否则 UpdateDialogs 的 updateError 分支
                // 会继续组合错误弹窗，取消/返回/点弹窗外都关不掉
                updateError = false,
                downloadProgress = -1,
            )
        }
    }

    /**
     * 通过 FileProvider 共享 APK 文件，启动系统安装器。
     * APK 存放在 cacheDir，已在 filepaths.xml 中配置 cache-path。
     */
    private fun installApk(apkFile: File) {
        val context = radioApp
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

}
