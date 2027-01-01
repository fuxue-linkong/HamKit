package com.example.hamkit.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat
import com.materialkolor.rememberDynamicColorScheme

@Composable
fun rememberHamKitColorScheme(appSettings: AppSettings): ColorScheme {
    val context = LocalContext.current
    val darkTheme = appSettings.colorMode.isDark || (appSettings.colorMode.isSystem && isSystemInDarkTheme())
    val amoledMode = appSettings.colorMode.isAmoled
    val dynamicColor = appSettings.keyColor == 0
    val colorStyle = appSettings.paletteStyle
    val colorSpec = appSettings.colorSpec

    return if (dynamicColor) {
        val baseScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        rememberDynamicColorScheme(
            seedColor = Color.Unspecified,
            isDark = darkTheme,
            isAmoled = amoledMode,
            style = colorStyle,
            specVersion = colorSpec,
            primary = baseScheme.primary,
            secondary = baseScheme.secondary,
            tertiary = baseScheme.tertiary,
            neutral = baseScheme.surface,
            neutralVariant = baseScheme.surfaceVariant,
            error = baseScheme.error
        )
    } else {
        rememberDynamicColorScheme(
            seedColor = Color(appSettings.keyColor),
            isDark = darkTheme,
            isAmoled = amoledMode,
            style = colorStyle,
            specVersion = colorSpec,
        )
    }
}

@Composable
fun MaterialHamKitTheme(
    appSettings: AppSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val darkTheme = appSettings.colorMode.isDark || (appSettings.colorMode.isSystem && isSystemInDarkTheme())

    LaunchedEffect(darkTheme) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialExpressiveTheme(
        colorScheme = rememberHamKitColorScheme(appSettings),
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}

/**
 * 在 Miuix UI 模式下为 Material3 组件桥接与 App 主题一致的配色。
 *
 * MiuixHamKitTheme 只提供 MiuixTheme，不提供 MaterialTheme.colorScheme；
 * 页面里若混用 Material3 组件（如勾选框、对话框），需要这层桥接才能拿到与
 * 主页面相同的颜色（含动态取色/暗色模式/AMOLED），否则会回落到默认浅色方案。
 */
@Composable
fun MiuixMaterialColorBridgeTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val appSettings = remember(context) { ThemeController.getAppSettings(context) }
    MaterialExpressiveTheme(
        colorScheme = rememberHamKitColorScheme(appSettings),
        content = content,
    )
}
