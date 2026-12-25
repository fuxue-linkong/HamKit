package com.example.hamkit.data.repository

import android.content.Context
import androidx.core.content.edit
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.example.hamkit.radioApp
import com.example.hamkit.ui.UiMode

class SettingsRepositoryImpl : SettingsRepository {

    private val prefs by lazy {
        radioApp.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }

    override var uiMode: String
        get() = prefs.getString("ui_mode", UiMode.DEFAULT_VALUE) ?: UiMode.DEFAULT_VALUE
        set(value) = prefs.edit { putString("ui_mode", value) }

    override var checkUpdate: Boolean
        get() = prefs.getBoolean("check_update", true)
        set(value) = prefs.edit { putBoolean("check_update", value) }

    // 构建版更新默认关闭：需用户在设置页显式开启
    override var allowBuildUpdates: Boolean
        get() = prefs.getBoolean("allow_build_updates", false)
        set(value) = prefs.edit { putBoolean("allow_build_updates", value) }

    override var themeMode: Int
        get() = prefs.getInt("color_mode", 0)
        set(value) = prefs.edit { putInt("color_mode", value) }

    override var miuixMonet: Boolean
        get() = prefs.getBoolean("miuix_monet", false)
        set(value) = prefs.edit { putBoolean("miuix_monet", value) }

    override var keyColor: Int
        get() = prefs.getInt("key_color", 0)
        set(value) = prefs.edit { putInt("key_color", value) }

    override var colorStyle: String
        get() = prefs.getString("color_style", PaletteStyle.TonalSpot.name) ?: PaletteStyle.TonalSpot.name
        set(value) = prefs.edit { putString("color_style", value) }

    override var colorSpec: String
        get() = prefs.getString("color_spec", ColorSpec.SpecVersion.Default.name) ?: ColorSpec.SpecVersion.Default.name
        set(value) = prefs.edit { putString("color_spec", value) }

    override var enablePredictiveBack: Boolean
        get() = prefs.getBoolean("enable_predictive_back", false)
        set(value) = prefs.edit { putBoolean("enable_predictive_back", value) }

    override var enableBlur: Boolean
        get() = prefs.getBoolean("enable_blur", false)
        set(value) = prefs.edit { putBoolean("enable_blur", value) }

    override var enableFloatingBottomBar: Boolean
        get() = prefs.getBoolean("enable_floating_bottom_bar", true)
        set(value) = prefs.edit { putBoolean("enable_floating_bottom_bar", value) }

    override var enableFloatingBottomBarBlur: Boolean
        get() = prefs.getBoolean("enable_floating_bottom_bar_blur", true)
        set(value) = prefs.edit { putBoolean("enable_floating_bottom_bar_blur", value) }

    override var motionScale: String
        get() = prefs.getString("motion_scale", "STANDARD") ?: "STANDARD"
        set(value) = prefs.edit { putString("motion_scale", value) }

    override var backgroundAlpha: Float
        get() = prefs.getFloat("background_alpha", 1f).coerceIn(0.5f, 1f)
        set(value) = prefs.edit { putFloat("background_alpha", value.coerceIn(0.5f, 1f)) }

    override var pageScale: Float
        get() = prefs.getFloat("page_scale", 1.0f)
        set(value) = prefs.edit { putFloat("page_scale", value) }

    override var customBackgroundUri: String
        get() = prefs.getString("custom_bg_uri", "") ?: ""
        set(value) = prefs.edit { putString("custom_bg_uri", value) }

    // AI 助手默认关闭：新装/升级后导航栏只有首页、卫星、设置三页
    override var aiAssistantEnabled: Boolean
        get() = prefs.getBoolean("ai_assistant_enabled", false)
        set(value) = prefs.edit { putBoolean("ai_assistant_enabled", value) }
}
