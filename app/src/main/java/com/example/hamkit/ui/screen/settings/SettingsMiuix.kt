package com.example.hamkit.ui.screen.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.ContactPage
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.hamkit.R
import com.example.hamkit.data.reminder.RepeatMode
import com.example.hamkit.ui.UiMode
import com.example.hamkit.ui.component.dialog.rememberLoadingDialog
import com.example.hamkit.ui.component.miuix.SendLogDialog
import com.example.hamkit.ui.theme.LocalEnableBlur
import com.example.hamkit.ui.util.BlurredBar
import com.example.hamkit.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 设置页（Miuix）：按七个分区组织 —— 更新 / 外观 / 日程提醒 / 实验性功能 /
 * 数据管理 / AI 助手 / 关于与帮助，每区一个标题 + 一张卡。
 *
 * @author weishu
 * @date 2023/1/1.
 */
@Composable
fun SettingPagerMiuix(
    uiState: SettingsUiState,
    businessState: SettingsBusinessState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else colorScheme.surface
    val loadingDialog = rememberLoadingDialog()
    val showSendLogDialog = rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BlurredBar(backdrop) {
                TopAppBar(
                    color = barColor,
                    title = stringResource(R.string.settings),
                    scrollBehavior = scrollBehavior
                )
            }
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item {
                    // ── 更新 ──
                    SettingsSectionTitle(stringResource(R.string.settings_section_update))
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SwitchPreference(
                            title = stringResource(id = R.string.settings_check_update),
                            summary = stringResource(id = R.string.settings_check_update_summary),
                            startAction = {
                                PrefIcon(Icons.Rounded.Update, stringResource(id = R.string.settings_check_update))
                            },
                            checked = uiState.checkUpdate,
                            onCheckedChange = actions.onSetCheckUpdate
                        )
                        SwitchPreference(
                            title = stringResource(id = R.string.settings_allow_build_updates),
                            summary = stringResource(id = R.string.settings_allow_build_updates_summary),
                            startAction = {
                                PrefIcon(Icons.Rounded.Build, stringResource(id = R.string.settings_allow_build_updates))
                            },
                            checked = uiState.allowBuildUpdates,
                            onCheckedChange = actions.onSetAllowBuildUpdates
                        )
                        ArrowPreference(
                            title = stringResource(id = R.string.settings_check_update_now),
                            summary = stringResource(id = R.string.settings_check_update_now_summary),
                            startAction = {
                                PrefIcon(Icons.Rounded.Download, stringResource(id = R.string.settings_check_update_now))
                            },
                            onClick = actions.onCheckUpdateNow
                        )
                    }

                    // ── 外观 ──
                    SettingsSectionTitle(stringResource(R.string.settings_section_appearance))
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        OverlayDropdownPreference(
                            title = stringResource(id = R.string.settings_ui_mode),
                            summary = stringResource(id = R.string.settings_ui_mode_summary),
                            items = UiMode.entries.map { it.name },
                            startAction = {
                                PrefIcon(Icons.Rounded.Dashboard, stringResource(id = R.string.settings_ui_mode))
                            },
                            selectedIndex = if (uiState.uiMode == UiMode.Material.value) 1 else 0,
                            onSelectedIndexChange = actions.onSetUiModeIndex
                        )
                        ArrowPreference(
                            title = stringResource(id = R.string.settings_theme),
                            summary = stringResource(id = R.string.settings_theme_summary),
                            startAction = {
                                PrefIcon(Icons.Rounded.Palette, stringResource(id = R.string.settings_theme))
                            },
                            onClick = actions.onOpenTheme
                        )
                    }

                    // ── 日程提醒 ──
                    SettingsSectionTitle(stringResource(R.string.reminder_section_title))
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SwitchPreference(
                            title = stringResource(id = R.string.reminder_master_switch),
                            summary = stringResource(id = R.string.reminder_section_desc),
                            startAction = {
                                PrefIcon(Icons.Rounded.Notifications, stringResource(id = R.string.reminder_master_switch))
                            },
                            checked = businessState.reminderSettings.enabled,
                            onCheckedChange = { enabled ->
                                actions.onUpdateReminderSettings(
                                    businessState.reminderSettings.copy(enabled = enabled)
                                )
                            }
                        )
                        OverlayDropdownPreference(
                            title = stringResource(id = R.string.reminder_lead_time),
                            items = listOf("5", "10", "15", "30"),
                            startAction = {
                                PrefIcon(Icons.Rounded.Schedule, stringResource(id = R.string.reminder_lead_time))
                            },
                            selectedIndex = when (businessState.reminderSettings.leadMinutes) {
                                5 -> 0
                                10 -> 1
                                15 -> 2
                                30 -> 3
                                else -> 1
                            },
                            onSelectedIndexChange = { index ->
                                val minutes = when (index) {
                                    0 -> 5
                                    1 -> 10
                                    2 -> 15
                                    3 -> 30
                                    else -> 10
                                }
                                actions.onUpdateReminderSettings(
                                    businessState.reminderSettings.copy(leadMinutes = minutes)
                                )
                            }
                        )
                        OverlayDropdownPreference(
                            title = stringResource(id = R.string.reminder_repeat_mode),
                            items = listOf(
                                stringResource(id = R.string.reminder_repeat_always),
                                stringResource(id = R.string.reminder_repeat_daytime)
                            ),
                            startAction = {
                                PrefIcon(Icons.Rounded.Repeat, stringResource(id = R.string.reminder_repeat_mode))
                            },
                            selectedIndex = if (businessState.reminderSettings.repeatMode == RepeatMode.DAYTIME_ONLY) 1 else 0,
                            onSelectedIndexChange = { index ->
                                val mode = if (index == 1) RepeatMode.DAYTIME_ONLY else RepeatMode.ALWAYS
                                actions.onUpdateReminderSettings(
                                    businessState.reminderSettings.copy(repeatMode = mode)
                                )
                            }
                        )
                        SwitchPreference(
                            title = stringResource(id = R.string.reminder_sound),
                            startAction = {
                                PrefIcon(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(id = R.string.reminder_sound))
                            },
                            checked = businessState.reminderSettings.soundEnabled,
                            onCheckedChange = { enabled ->
                                actions.onUpdateReminderSettings(
                                    businessState.reminderSettings.copy(soundEnabled = enabled)
                                )
                            }
                        )
                        SwitchPreference(
                            title = stringResource(id = R.string.reminder_vibration),
                            startAction = {
                                PrefIcon(Icons.Rounded.Vibration, stringResource(id = R.string.reminder_vibration))
                            },
                            checked = businessState.reminderSettings.vibrationEnabled,
                            onCheckedChange = { enabled ->
                                actions.onUpdateReminderSettings(
                                    businessState.reminderSettings.copy(vibrationEnabled = enabled)
                                )
                            }
                        )
                        // 后台送达可靠性引导：通知权限/精确闹钟/电池白名单集中在权限页配置
                        ArrowPreference(
                            title = stringResource(id = R.string.reminder_background_title),
                            summary = stringResource(id = R.string.reminder_background_summary),
                            startAction = {
                                PrefIcon(Icons.Rounded.BatteryFull, stringResource(id = R.string.reminder_background_title))
                            },
                            onClick = actions.onOpenPermissions
                        )
                        ArrowPreference(
                            title = stringResource(id = R.string.reminder_view_list),
                            summary = if (businessState.reminderItems.isEmpty()) {
                                stringResource(id = R.string.reminder_list_empty)
                            } else {
                                stringResource(id = R.string.reminder_count) + ": ${businessState.reminderItems.size}"
                            },
                            startAction = {
                                PrefIcon(Icons.AutoMirrored.Rounded.ListAlt, stringResource(id = R.string.reminder_view_list))
                            },
                            onClick = actions.onOpenReminderList
                        )
                    }

                    // ── 实验性功能：手环、超级岛与测试入口集中在实验页 ──
                    SettingsSectionTitle(stringResource(R.string.lab_title))
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        ArrowPreference(
                            title = stringResource(id = R.string.lab_title),
                            summary = stringResource(id = R.string.lab_entry_desc),
                            startAction = {
                                PrefIcon(Icons.Rounded.Science, stringResource(id = R.string.lab_title))
                            },
                            onClick = actions.onOpenLab
                        )
                    }

                    // ── 数据管理：卫星分类配置导入 / 导出 ──
                    SettingsSectionTitle(stringResource(R.string.settings_section_data))
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        ArrowPreference(
                            title = stringResource(id = R.string.settings_export_categories),
                            summary = stringResource(id = R.string.settings_export_categories_summary),
                            startAction = {
                                PrefIcon(Icons.Rounded.Upload, stringResource(id = R.string.settings_export_categories))
                            },
                            onClick = actions.onExportSatelliteCategories
                        )
                        ArrowPreference(
                            title = stringResource(id = R.string.settings_import_categories),
                            summary = stringResource(id = R.string.settings_import_categories_summary),
                            startAction = {
                                PrefIcon(Icons.Rounded.Download, stringResource(id = R.string.settings_import_categories))
                            },
                            onClick = actions.onImportSatelliteCategories
                        )
                    }

                    // ── AI 助手：开关控制导航栏是否出现 AI 页 ──
                    SettingsSectionTitle(stringResource(R.string.settings_ai_assistant))
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SwitchPreference(
                            title = stringResource(id = R.string.settings_ai_assistant),
                            summary = stringResource(id = R.string.settings_ai_assistant_toggle_summary),
                            startAction = {
                                PrefIcon(Icons.Rounded.AutoAwesome, stringResource(id = R.string.settings_ai_assistant))
                            },
                            checked = uiState.aiAssistantEnabled,
                            onCheckedChange = actions.onSetAiAssistantEnabled,
                        )
                        if (uiState.aiAssistantEnabled) {
                            ArrowPreference(
                                title = stringResource(id = R.string.settings_ai_assistant_settings),
                                summary = stringResource(id = R.string.settings_ai_assistant_summary),
                                startAction = {
                                    PrefIcon(Icons.Rounded.Settings, stringResource(id = R.string.settings_ai_assistant_settings))
                                },
                                onClick = actions.onOpenAiSettings,
                            )
                        }
                    }

                    // ── 关于与帮助 ──
                    SettingsSectionTitle(stringResource(R.string.settings_section_about_help))
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        ArrowPreference(
                            title = stringResource(id = R.string.about_privacy),
                            startAction = {
                                PrefIcon(Icons.Rounded.Security, stringResource(id = R.string.about_privacy))
                            },
                            onClick = actions.onOpenPrivacy,
                        )
                        ArrowPreference(
                            title = stringResource(id = R.string.about),
                            startAction = {
                                PrefIcon(Icons.Rounded.ContactPage, stringResource(id = R.string.about))
                            },
                            onClick = actions.onOpenAbout,
                        )
                        ArrowPreference(
                            title = stringResource(id = R.string.send_log),
                            startAction = {
                                PrefIcon(Icons.Rounded.BugReport, stringResource(id = R.string.send_log))
                            },
                            onClick = { showSendLogDialog.value = true },
                        )
                    }
                    Spacer(Modifier.height(bottomInnerPadding + 12.dp))
                }
            }
        }
        // 发送日志弹窗独立于列表组合，避免嵌在 Card 内部
        SendLogDialog(
            show = showSendLogDialog.value,
            onDismissRequest = { showSendLogDialog.value = false },
            loadingDialog = loadingDialog
        )
        // UpdateDialogs 已提升到 MainScreen 顶层渲染（启动自动检查与设置页共用）
    }
}

/** 分区标题：沿用仓库 Miuix 页面既有写法（body1 + 次级色）。 */
@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.body1,
        color = colorScheme.onSurfaceSecondary,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** 偏好行首图标：统一间距与 tint，保证每行都有图标。 */
@Composable
private fun PrefIcon(imageVector: ImageVector, contentDescription: String) {
    Icon(
        imageVector,
        modifier = Modifier.padding(end = 6.dp),
        contentDescription = contentDescription,
        tint = colorScheme.onBackground,
    )
}
