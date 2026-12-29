package com.example.hamkit.ui.viewmodel

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.hamkit.data.repository.SettingsRepository
import com.example.hamkit.data.repository.SettingsRepositoryImpl
import com.example.hamkit.radioApp
import com.example.hamkit.ui.UiMode
import com.example.hamkit.ui.theme.ThemeController

class MainActivityViewModel(
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val prefs = radioApp.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val settingRepo: SettingsRepository = SettingsRepositoryImpl()
    private val mainPageState = MainPageState(savedStateHandle, prefs)
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key in observedKeys) {
            _uiState.value = readUiState()
        }
    }

    private val _uiState = MutableStateFlow(readUiState())
    val uiState: StateFlow<MainActivityUiState> = _uiState.asStateFlow()
    val selectedMainPage: StateFlow<Int> = mainPageState.selectedPage

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
        super.onCleared()
    }

    fun setSelectedMainPage(page: Int) {
        mainPageState.updateSelectedPage(page)
    }

    private fun readUiState(): MainActivityUiState {
        return MainActivityUiState(
            appSettings = ThemeController.getAppSettings(radioApp),
            pageScale = settingRepo.pageScale,
            enableBlur = settingRepo.enableBlur,
            enableFloatingBottomBar = settingRepo.enableFloatingBottomBar,
            enableFloatingBottomBarBlur = settingRepo.enableFloatingBottomBarBlur,
            uiMode = UiMode.fromValue(settingRepo.uiMode),
            aiAssistantEnabled = settingRepo.aiAssistantEnabled,
        )
    }

    private companion object {
        val observedKeys = setOf(
            "color_mode",
            "key_color",
            "color_style",
            "color_spec",
            "page_scale",
            "enable_blur",
            "enable_floating_bottom_bar",
            "enable_floating_bottom_bar_blur",
            "ui_mode",
            "ai_assistant_enabled",
        )
    }
}

private const val SELECTED_MAIN_PAGE_KEY = "selected_main_page"

private class MainPageState(
    private val savedStateHandle: SavedStateHandle,
    private val prefs: SharedPreferences,
) {
    init {
        val savedPage = savedStateHandle.get<Int>(SELECTED_MAIN_PAGE_KEY) ?: 0
        // 旧版本只有 2 页（0=首页，1=设置）；新增 AI 页后设置页移到 2。
        savedStateHandle[SELECTED_MAIN_PAGE_KEY] = MainPagerConfig.migrateLegacyPage(savedPage, prefs)
    }

    val selectedPage: StateFlow<Int> = savedStateHandle.getStateFlow(SELECTED_MAIN_PAGE_KEY, 0)

    fun updateSelectedPage(page: Int) {
        // 页数随 AI 开关变化，保存前按当前布局收敛索引
        savedStateHandle[SELECTED_MAIN_PAGE_KEY] = MainPagerConfig.coercePage(
            page = page,
            aiEnabled = prefs.getBoolean(MainPagerConfig.KEY_AI_ASSISTANT_ENABLED, false),
        )
    }
}

/** 主导航的一级页面。页序由 [MainPagerConfig.pages] 决定。 */
enum class MainPage { HOME, SATELLITE, AI, SETTINGS }

object MainPagerConfig {
    /** 与 SettingsRepositoryImpl 共用的 prefs key。 */
    const val KEY_AI_ASSISTANT_ENABLED = "ai_assistant_enabled"

    private const val MIGRATION_KEY = "main_page_ai_migrated"

    /** 当前开关下的页序：首页 → 卫星 →（AI）→ 设置。 */
    fun pages(aiEnabled: Boolean): List<MainPage> = buildList {
        add(MainPage.HOME)
        add(MainPage.SATELLITE)
        if (aiEnabled) add(MainPage.AI)
        add(MainPage.SETTINGS)
    }

    /** 设置页在当前布局中的下标（切换 AI 开关后当前页落回这里）。 */
    fun settingsIndex(aiEnabled: Boolean): Int = pages(aiEnabled).indexOf(MainPage.SETTINGS)

    fun coercePage(page: Int, aiEnabled: Boolean): Int =
        page.coerceIn(0, pages(aiEnabled).lastIndex)

    /**
     * 旧存档迁移：两页时代 `selected_main_page = 1` 表示"设置"，
     * 新增 AI 页后设置页移到 2。只在升级后的首次调用执行一次。
     */
    fun migrateLegacyPage(savedPage: Int, prefs: SharedPreferences): Int {
        val aiEnabled = prefs.getBoolean(KEY_AI_ASSISTANT_ENABLED, false)
        if (prefs.getBoolean(MIGRATION_KEY, false)) return coercePage(savedPage, aiEnabled)
        val migrated = when (savedPage) {
            1 -> 2
            else -> savedPage
        }
        prefs.edit().putBoolean(MIGRATION_KEY, true).apply()
        return coercePage(migrated, aiEnabled)
    }
}
