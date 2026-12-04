package com.example.hamkit.ui.screen.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hamkit.R
import com.example.hamkit.data.ai.AiModelEntry
import com.example.hamkit.data.ai.AiPreset
import com.example.hamkit.data.ai.AiProtocol
import com.example.hamkit.data.ai.AiReasoningEffort
import com.example.hamkit.data.ai.AiTokenFormat
import com.example.hamkit.data.ai.modelVisionSupport
import com.example.hamkit.data.ai.tool.AiToolRegistry
import com.example.hamkit.ui.LocalUiMode
import com.example.hamkit.ui.UiMode
import com.example.hamkit.ui.appViewModel
import com.example.hamkit.ui.component.dialog.rememberConfirmDialog
import com.example.hamkit.ui.theme.Radii
import com.example.hamkit.ui.theme.SafeColors
import com.example.hamkit.ui.viewmodel.AiSettingsUiState
import com.example.hamkit.ui.viewmodel.AiSettingsViewModel
import com.example.hamkit.ui.viewmodel.ProviderDraft
import com.example.hamkit.ui.viewmodel.ProviderEditorTab
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/**
 * AI 设置页（从「设置」或 AI 页右上角进入）。
 *
 * 风格分发入口；两种风格共用 [AiSettingsViewModel]。
 */
@Composable
fun AiSettingsScreen(onBack: () -> Unit = {}) {
    when (LocalUiMode.current) {
        UiMode.Miuix -> AiSettingsScreenMiuix(onBack)
        UiMode.Material -> AiSettingsScreenMaterial(onBack)
    }
}

@Composable
fun AiSettingsScreenMiuix(onBack: () -> Unit = {}) {
    val viewModel = appViewModel<AiSettingsViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // C4 整改：清除历史是破坏性操作，必须二次确认
    val clearHistoryConfirm = rememberConfirmDialog(
        onConfirm = { viewModel.clearHistory() },
    )
    // 顶栏随滚动收起大标题，内容不再在大标题下方被硬边裁切（与 About/色板/APRS 设置页一致）
    val scrollBehavior = MiuixScrollBehavior()

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.ai_settings_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            tint = colorScheme.onBackground,
                        )
                    }
                },
            )
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars
            .add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusCardMiuix(
                state = state,
                onTestConnection = viewModel::testConnection,
            )
            ModelProvidersCardMiuix(
                state = state,
                onActivate = viewModel::activateProvider,
                onEdit = viewModel::openEditProvider,
                onDelete = viewModel::deleteProvider,
                onAdd = viewModel::openCreateProvider,
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SwitchPreference(
                        title = "允许明文 HTTP（仅内网）",
                        summary = "只对 10.x / 172.16-31.x / 192.168.x / .local 生效；HTTP 不加密。",
                        startAction = {},
                        checked = state.config.allowCleartext,
                        onCheckedChange = viewModel::setAllowCleartext,
                    )
                    SwitchPreference(
                        title = "信任自签证书（仅内网）",
                        summary = "用于自签 HTTPS / 反向代理；只对私有地址生效，公网仍强制校验。",
                        startAction = {},
                        checked = state.config.allowSelfSigned,
                        onCheckedChange = viewModel::setAllowSelfSigned,
                    )
                    SwitchPreference(
                        title = "保存对话历史",
                        summary = stringResource(R.string.ai_settings_history_hint),
                        startAction = {},
                        checked = state.config.saveHistory,
                        onCheckedChange = viewModel::setSaveHistory,
                    )
                    // C4：字符串在组合期解析后传给 onClick，回调内不能调用 @Composable
                    val clearTitle = stringResource(R.string.ai_settings_clear_history)
                    val clearDesc = stringResource(R.string.ai_settings_clear_history_hint)
                    val clearLabel = stringResource(R.string.ai_settings_clear)
                    val cancelLabel = stringResource(R.string.cancel)
                    ArrowPreference(
                        title = clearTitle,
                        summary = clearDesc,
                        onClick = {
                            clearHistoryConfirm.showConfirm(
                                title = clearTitle,
                                content = clearDesc,
                                confirm = clearLabel,
                                dismiss = cancelLabel,
                            )
                        },
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.ai_settings_system_prompt), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.ai_settings_prompt_hint),
                        fontSize = 10.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(8.dp))
                    TextField(
                        value = state.config.systemPrompt,
                        onValueChange = viewModel::setSystemPrompt,
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 6,
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.ai_settings_tools), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        stringResource(R.string.ai_settings_tools_hint),
                        fontSize = 10.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                    SwitchPreference(
                        title = stringResource(R.string.ai_settings_confirm),
                        summary = stringResource(R.string.ai_settings_confirm_hint),
                        startAction = {},
                        checked = state.config.confirmSideEffects,
                        onCheckedChange = viewModel::setConfirmSideEffects,
                    )
                    AiToolRegistry.ALL.forEach { tool ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(tool.spec.title, fontSize = 12.sp)
                                Text(
                                    tool.spec.name,
                                    fontSize = 9.sp,
                                    color = colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Switch(
                                checked = tool.spec.name !in state.config.disabledTools,
                                onCheckedChange = { enabled ->
                                    viewModel.toggleTool(tool.spec.name, enabled)
                                },
                            )
                        }
                    }
                }
            }

            McpCardMiuix(
                state = state,
                onToggle = viewModel::setMcpEnabled,
                onPort = viewModel::setMcpPort,
                onResetToken = viewModel::resetMcpToken,
            )

            // 全局开关/提示词等由这里统一落盘（模型编辑走各自的保存按钮）
            Button(
                onClick = { viewModel.saveConfig() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(stringResource(R.string.ai_settings_save))
            }
            Spacer(Modifier.height(24.dp))
        }

        state.draft?.let { draft ->
            ProviderEditorDialogMiuix(
                draft = draft,
                state = state,
                onDismiss = viewModel::closeEditor,
                onTab = viewModel::setDraftTab,
                onName = viewModel::setDraftName,
                onPreset = viewModel::setDraftPreset,
                onProtocol = viewModel::setDraftProtocol,
                onBaseUrl = viewModel::setDraftBaseUrl,
                onKey = viewModel::setDraftKey,
                onAddModel = viewModel::draftAddModel,
                onUpdateModel = viewModel::draftUpdateModel,
                onDeleteModel = viewModel::draftDeleteModel,
                onFetchModels = viewModel::draftFetchModels,
                onTestConnection = viewModel::draftTestConnection,
                onSave = { viewModel.saveDraft() },
            )
        }
    }
}

/**
 * 顶部状态卡：当前提供商 / 模型 / 协议 + 连接测试。
 * 旧版这里是「当前模型卡 + 模型选择弹窗」，现在切换入口收敛到下面的列表。
 */
@Composable
private fun StatusCardMiuix(
    state: AiSettingsUiState,
    onTestConnection: () -> Unit,
) {
    val active = state.activeProfile
    val entry = active?.currentEntry
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row {
                Text(
                    "${active?.name ?: "未配置"} · " +
                        (entry?.label ?: stringResource(R.string.ai_model_none_selected)),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    when {
                        state.probe?.ok == true -> "已连接"
                        state.probe != null -> "连接失败"
                        else -> "未测试"
                    },
                    fontSize = 11.sp,
                    color = if (state.probe?.ok == true) colorScheme.primary else colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(4.dp))
            val meta = buildString {
                append("协议：${state.config.protocol.label} · ")
                append(if (state.config.allowCleartext) "允许内网 HTTP" else "仅 HTTPS")
                entry?.contextWindow?.let { append(" · 上下文 ${AiTokenFormat.format(it)}") }
            }
            Text(meta, fontSize = 11.sp, color = colorScheme.onSurfaceVariantSummary)

            Spacer(Modifier.height(10.dp))
            InlineTextButton(
                text = if (state.testing) {
                    stringResource(R.string.ai_settings_testing)
                } else {
                    stringResource(R.string.ai_settings_test)
                },
                onClick = onTestConnection,
            )
            state.error?.let { error ->
                ProbeNoticeMiuix(text = error, container = SafeColors.statusColors(SafeColors.StatusTone.ERROR).container)
            }
            state.notice?.let { notice ->
                ProbeNoticeMiuix(text = notice, container = SafeColors.statusColors(SafeColors.StatusTone.SUCCESS).container)
            }
            state.probe?.let { probe ->
                ProbeNoticeMiuix(
                    text = if (probe.ok) {
                        stringResource(R.string.ai_settings_probe_ok, probe.latencyMs.toInt())
                    } else {
                        stringResource(R.string.ai_settings_probe_fail, probe.error?.message ?: "?")
                    },
                    container = if (probe.ok) {
                        SafeColors.statusColors(SafeColors.StatusTone.SUCCESS).container
                    } else {
                        SafeColors.statusColors(SafeColors.StatusTone.ERROR).container
                    },
                )
            }
        }
    }
}

/**
 * 模型提供商列表：点行切换当前提供商，右侧编辑 / 删除，底部虚线按钮新增。
 * 对应设计稿的「模型」页。
 */
@Composable
private fun ModelProvidersCardMiuix(
    state: AiSettingsUiState,
    onActivate: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(
                stringResource(R.string.ai_models_title),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.ai_model_providers_hint),
                fontSize = 10.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))

            state.profiles.forEach { profile ->
                val isActive = profile.id == state.activeProfileId
                val entry = profile.currentEntry
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radii.Control))
                        .background(
                            if (isActive) colorScheme.primary.copy(alpha = 0.06f) else Color.Transparent,
                        )
                        .border(
                            width = 1.dp,
                            color = if (isActive) {
                                colorScheme.primary.copy(alpha = 0.35f)
                            } else {
                                colorScheme.onSurface.copy(alpha = 0.06f)
                            },
                            shape = RoundedCornerShape(Radii.Control),
                        )
                        .clickable { onActivate(profile.id) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(profile.name, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            if (profile.preset == AiPreset.CUSTOM) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stringResource(R.string.ai_model_custom_tag),
                                    fontSize = 9.sp,
                                    color = colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(colorScheme.onSurface.copy(alpha = 0.06f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                            if (isActive) {
                                Spacer(Modifier.width(6.dp))
                                Text("●", fontSize = 9.sp, color = colorScheme.primary)
                            }
                        }
                        val subtitle = buildString {
                            append(entry?.modelId?.ifBlank { "未填写模型" } ?: "未填写模型")
                            entry?.contextWindow?.let { append(" · ${AiTokenFormat.format(it)} 上下文") }
                        }
                        Text(subtitle, fontSize = 10.sp, color = colorScheme.onSurfaceVariantSummary)
                    }
                    InlineTextButton(
                        text = stringResource(R.string.ai_model_edit),
                        onClick = { onEdit(profile.id) },
                    )
                    if (state.profiles.size > 1) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onDelete(profile.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.ai_model_delete),
                                tint = colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radii.Control))
                    .dashedBorder(colorScheme.onSurface.copy(alpha = 0.22f))
                    .clickable(onClick = onAdd)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.ai_model_provider_add),
                    fontSize = 12.sp,
                    color = colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 提供商编辑器（全屏 Dialog）。
 *
 * 两个页签：第三方模型提供商（预设）/ 自定义模型 API，
 * 共同包含密钥与「模型目录」行编辑；保存才落库。
 */
@Composable
private fun ProviderEditorDialogMiuix(
    draft: ProviderDraft,
    state: AiSettingsUiState,
    onDismiss: () -> Unit,
    onTab: (ProviderEditorTab) -> Unit,
    onName: (String) -> Unit,
    onPreset: (AiPreset) -> Unit,
    onProtocol: (AiProtocol) -> Unit,
    onBaseUrl: (String) -> Unit,
    onKey: (String) -> Unit,
    onAddModel: () -> Unit,
    onUpdateModel: (AiModelEntry) -> Unit,
    onDeleteModel: (String) -> Unit,
    onFetchModels: () -> Unit,
    onTestConnection: () -> Unit,
    onSave: () -> Unit,
) {
    var showKey by remember(draft.id) { mutableStateOf(false) }
    var advanced by remember(draft.id) { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.surface)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // 顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(
                        if (draft.isNew) R.string.ai_model_editor_add else R.string.ai_model_editor_edit,
                    ),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.ai_close),
                        tint = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // 页签
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    ProviderEditorTab.PRESET to stringResource(R.string.ai_model_preset_tab),
                    ProviderEditorTab.CUSTOM to stringResource(R.string.ai_model_custom_tab),
                ).forEach { (tab, label) ->
                    TabPillMiuix(
                        text = label,
                        selected = draft.tab == tab,
                        onClick = { onTab(tab) },
                    )
                }
            }
            SectionRuleMiuix()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(16.dp))
                Text(
                    if (draft.tab == ProviderEditorTab.PRESET) {
                        "从内置目录中选择 OpenAI、Anthropic、Kimi 等提供商，填入其 API 密钥即可使用。"
                    } else {
                        "连接中转站、自部署服务或其他兼容 OpenAI / Anthropic / Gemini 协议的接口，需填写 API 地址、协议和模型。"
                    },
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(18.dp))

                if (draft.tab == ProviderEditorTab.PRESET) {
                    EditorLabelMiuix("提供商")
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AiPreset.entries.filter { it != AiPreset.CUSTOM }.forEach { preset ->
                            ChipMiuix(
                                text = preset.label,
                                selected = draft.preset == preset,
                                onClick = { onPreset(preset) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        text = if (advanced) "▾ 自定义设置" else "▸ 自定义设置",
                        onClick = { advanced = !advanced },
                    )
                    if (advanced) {
                        EditorFieldMiuix(
                            label = stringResource(R.string.ai_model_name),
                            value = draft.name,
                            onValueChange = onName,
                        )
                        Spacer(Modifier.height(14.dp))
                        EditorFieldMiuix(
                            label = "API 地址",
                            value = draft.baseUrl,
                            onValueChange = onBaseUrl,
                        )
                    }
                } else {
                    EditorFieldMiuix(
                        label = stringResource(R.string.ai_model_name),
                        value = draft.name,
                        onValueChange = onName,
                    )
                    Spacer(Modifier.height(14.dp))
                    EditorFieldMiuix(
                        label = "API 地址",
                        value = draft.baseUrl,
                        onValueChange = onBaseUrl,
                    )
                    Spacer(Modifier.height(14.dp))
                    EditorLabelMiuix("API 协议")
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AiProtocol.entries.forEach { protocol ->
                            ChipMiuix(
                                text = protocol.label,
                                selected = draft.protocol == protocol,
                                onClick = { onProtocol(protocol) },
                            )
                        }
                    }
                }

                // ── API 密钥 ──────────────────────────────────────────────
                Spacer(Modifier.height(28.dp))
                SectionRuleMiuix()
                Spacer(Modifier.height(20.dp))
                EditorLabelMiuix(stringResource(R.string.ai_model_provider_key))
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = draft.keyInput,
                    onValueChange = onKey,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    draft.keyMasked?.let { stringResource(R.string.ai_model_key_saved, it) }
                        ?: stringResource(R.string.ai_settings_not_saved),
                    fontSize = 10.sp,
                    color = if (draft.keyMasked != null) colorScheme.onSurfaceVariantSummary else colorScheme.error,
                )

                // ── 模型目录 ──────────────────────────────────────────────
                Spacer(Modifier.height(28.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.ai_model_catalog),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = if (state.fetchingModels) {
                            stringResource(R.string.ai_settings_fetching)
                        } else {
                            stringResource(R.string.ai_settings_fetch_models)
                        },
                        onClick = onFetchModels,
                        enabled = !state.fetchingModels,
                    )
                }
                Text(
                    if (state.models.isEmpty()) {
                        stringResource(R.string.ai_model_catalog_empty)
                    } else {
                        "已获取 ${state.models.size} 个模型，已自动加入下方列表"
                    },
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                state.modelsError?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, fontSize = 10.sp, color = colorScheme.error)
                }
                Spacer(Modifier.height(12.dp))

                if (draft.models.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Radii.Control))
                            .dashedBorder(colorScheme.onSurface.copy(alpha = 0.18f))
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.ai_model_catalog_empty),
                            fontSize = 10.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                } else {
                    draft.models.forEach { entry ->
                        ModelRowEditorMiuix(
                            entry = entry,
                            onUpdate = onUpdateModel,
                            onDelete = { onDeleteModel(entry.id) },
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
                DashedAddButtonMiuix(stringResource(R.string.ai_model_new), onAddModel)

                // ── 连接测试 ──────────────────────────────────────────────
                Spacer(Modifier.height(28.dp))
                SectionRuleMiuix()
                Spacer(Modifier.height(20.dp))
                Text("连接测试", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                InlineTextButton(
                    text = if (state.testing) {
                        stringResource(R.string.ai_settings_testing)
                    } else {
                        stringResource(R.string.ai_settings_test)
                    },
                    onClick = onTestConnection,
                )
                state.error?.let { error ->
                    ProbeNoticeMiuix(text = error, container = SafeColors.statusColors(SafeColors.StatusTone.ERROR).container)
                }
                state.probe?.let { probe ->
                    ProbeNoticeMiuix(
                        text = if (probe.ok) {
                            stringResource(R.string.ai_settings_probe_ok, probe.latencyMs.toInt())
                        } else {
                            stringResource(R.string.ai_settings_probe_fail, probe.error?.message ?: "?")
                        },
                        container = if (probe.ok) {
                            SafeColors.statusColors(SafeColors.StatusTone.SUCCESS).container
                        } else {
                            SafeColors.statusColors(SafeColors.StatusTone.ERROR).container
                        },
                    )
                }
                Spacer(Modifier.height(32.dp))
            }

            SectionRuleMiuix()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.ai_model_cancel),
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .border(
                            1.dp,
                            colorScheme.onSurface.copy(alpha = 0.16f),
                            RoundedCornerShape(12.dp),
                        ),
                )
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    enabled = !state.saving,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(
                        if (state.saving) {
                            stringResource(R.string.ai_model_saving)
                        } else if (draft.isNew) {
                            stringResource(R.string.ai_model_editor_create)
                        } else {
                            stringResource(R.string.ai_model_save)
                        },
                    )
                }
            }
        }
    }
}

/** 模型目录里的一条可编辑模型卡（ID / 显示名称 / 上下文 / 输出上限 / 输入类型 / 推理等级）。 */
@Composable
private fun ModelRowEditorMiuix(
    entry: AiModelEntry,
    onUpdate: (AiModelEntry) -> Unit,
    onDelete: () -> Unit,
) {
    // 输入过程中保留原始文本（1M / 128K），只以条目 id 作为 remember key
    var contextText by remember(entry.id) {
        mutableStateOf(AiTokenFormat.format(entry.contextWindow))
    }
    var outputText by remember(entry.id) {
        mutableStateOf(AiTokenFormat.format(entry.maxOutputTokens))
    }
    val visionEffective = entry.vision ?: (modelVisionSupport(entry.modelId) == true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                1.dp,
                colorScheme.onSurface.copy(alpha = 0.08f),
                RoundedCornerShape(12.dp),
            )
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("≡", fontSize = 13.sp, color = colorScheme.onSurfaceVariantSummary)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                EditorLabelMiuix(stringResource(R.string.ai_model_id))
                Spacer(Modifier.height(6.dp))
                TextField(
                    value = entry.modelId,
                    onValueChange = { onUpdate(entry.copy(modelId = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.ai_model_delete),
                    tint = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        EditorLabelMiuix(stringResource(R.string.ai_model_name))
        Spacer(Modifier.height(6.dp))
        TextField(
            value = entry.displayName.orEmpty(),
            onValueChange = { onUpdate(entry.copy(displayName = it.ifBlank { null })) },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 1,
        )

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                EditorLabelMiuix(stringResource(R.string.ai_model_context_window))
                Spacer(Modifier.height(6.dp))
                TextField(
                    value = contextText,
                    onValueChange = { value ->
                        contextText = value.take(12)
                        val parsed = AiTokenFormat.parse(contextText)
                        if (contextText.isBlank() || parsed != null) {
                            onUpdate(entry.copy(contextWindow = parsed))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1,
                )
            }
            Column(Modifier.weight(1f)) {
                EditorLabelMiuix(stringResource(R.string.ai_model_max_output))
                Spacer(Modifier.height(6.dp))
                TextField(
                    value = outputText,
                    onValueChange = { value ->
                        outputText = value.take(12)
                        val parsed = AiTokenFormat.parse(outputText)
                        if (outputText.isBlank() || parsed != null) {
                            onUpdate(entry.copy(maxOutputTokens = parsed))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                EditorLabelMiuix(stringResource(R.string.ai_model_input_types))
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(R.string.ai_model_text),
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
            Text(stringResource(R.string.ai_model_image), fontSize = 11.sp)
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = visionEffective,
                onCheckedChange = { onUpdate(entry.copy(vision = it)) },
            )
        }

        Spacer(Modifier.height(12.dp))
        EditorLabelMiuix(stringResource(R.string.ai_model_reasoning))
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // null = 跟随助手页的全局选择
            (listOf<AiReasoningEffort?>(null) + AiReasoningEffort.entries).forEach { effort ->
                ChipMiuix(
                    text = effort?.label ?: stringResource(R.string.ai_model_reasoning_default),
                    selected = entry.reasoningEffort == effort,
                    onClick = { onUpdate(entry.copy(reasoningEffort = effort)) },
                )
            }
        }
    }
}

@Composable
private fun EditorFieldMiuix(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        EditorLabelMiuix(label)
        Spacer(Modifier.height(6.dp))
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 1,
        )
    }
}

/** 字段/区块小标题。 */
@Composable
private fun EditorLabelMiuix(text: String) {
    Text(text, fontSize = 11.sp, color = colorScheme.onSurfaceVariantSummary)
}

/** 区块之间的细分隔线。 */
@Composable
private fun SectionRuleMiuix() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colorScheme.onSurface.copy(alpha = 0.08f)),
    )
}

/** 虚线「添加模型」按钮。 */
@Composable
private fun DashedAddButtonMiuix(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.Control))
            .dashedBorder(colorScheme.onSurface.copy(alpha = 0.24f))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 12.sp, color = colorScheme.primary)
    }
}

/** 编辑器里的分段页签 / 推理等级选项。 */
@Composable
private fun TabPillMiuix(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) colorScheme.primary else colorScheme.surfaceVariant,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

@Composable
private fun ChipMiuix(text: String, selected: Boolean, onClick: () -> Unit) {
    // A8 整改：选中态加 1dp primary 边框 + ripple 反馈，可点击性更明确
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) colorScheme.primary else colorScheme.surfaceVariant,
                RoundedCornerShape(50),
            )
            .then(
                if (selected) Modifier.border(1.dp, colorScheme.onPrimary.copy(alpha = 0.5f), RoundedCornerShape(50))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

/** B3：探针/反馈信息条，用状态色容器包裹（替代裸文本堆在页尾）。 */
@Composable
private fun ProbeNoticeMiuix(text: String, container: Color) {
    Text(
        text = text,
        fontSize = 11.sp,
        color = colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.Control))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

private fun Modifier.dashedBorder(color: Color, radius: Dp = 12.dp): Modifier = this.drawBehind {
    drawRoundRect(
        color = color,
        style = Stroke(
            width = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
        ),
        cornerRadius = CornerRadius(radius.toPx()),
    )
}

@Composable
private fun McpCardMiuix(
    state: AiSettingsUiState,
    onToggle: (Boolean) -> Unit,
    onPort: (Int) -> Unit,
    onResetToken: () -> Unit,
) {
    var portInput by remember(state.mcpPort) { mutableStateOf(state.mcpPort.toString()) }
    val clipboard = LocalClipboardManager.current
    // A9 整改：「重置」是危险动作（旧 Token 立即失效），加确认弹窗并降级为次要按钮
    val resetTokenConfirm = rememberConfirmDialog(onConfirm = onResetToken)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "局域网 MCP",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = state.mcpEnabled, onCheckedChange = onToggle)
            }
            Text(
                if (state.mcpRunning) "运行中" else "已关闭",
                fontSize = 10.sp,
                color = if (state.mcpRunning) colorScheme.primary else colorScheme.onSurfaceVariantSummary,
            )
            if (state.mcpRunning) {
                Spacer(Modifier.height(8.dp))
                Text("地址", fontSize = 10.sp, color = colorScheme.onSurfaceVariantSummary)
                // A9 整改：长地址等宽字体 + 自动换行，避免溢出或挤压
                Text(
                    state.mcpAddress.ifBlank { "请连接 Wi-Fi 后重试" },
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                Text("Token", fontSize = 10.sp, color = colorScheme.onSurfaceVariantSummary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // A9 续：Token 单行省略，长值不再把右侧按钮挤出卡片
                    Text(
                        state.mcpToken,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    InlineTextButton(
                        text = "复制",
                        onClick = { clipboard.setText(AnnotatedString(state.mcpToken)) },
                    )
                    Spacer(Modifier.width(6.dp))
                    InlineTextButton(
                        text = "重置",
                        onClick = resetTokenConfirm::show,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("端口", fontSize = 10.sp, color = colorScheme.onSurfaceVariantSummary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextField(
                        value = portInput,
                        onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(8.dp))
                    InlineTextButton(
                        text = "应用",
                        onClick = { onPort(portInput.toIntOrNull() ?: state.mcpPort) },
                    )
                }
            }
            state.mcpError?.let {
                Text(it, fontSize = 10.sp, color = colorScheme.error)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "仅只读工具；写操作（QSO/提醒）不开放。仅限可信局域网。",
                fontSize = 10.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

/**
 * 卡片内联动作按钮：[TextButton] 默认规格是 58dp 最小宽度 + 16×13dp 内边距 + 大号按钮字，
 * 放进 Token/端口这类密集信息行时，视觉上会比旁边的正文大一号、把字段挤扁。
 * 这里保持 40dp 最小高度（沿用 Miuix 默认，不回退触控区），只收窄宽度、内边距与字号。
 */
@Composable
private fun InlineTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        minWidth = 48.dp,
        minHeight = 40.dp,
        cornerRadius = 10.dp,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        textStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    )
}

@Composable
private fun DividerMiuix() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .height(1.dp)
            .background(colorScheme.onSurface.copy(alpha = 0.08f)),
    )
}
