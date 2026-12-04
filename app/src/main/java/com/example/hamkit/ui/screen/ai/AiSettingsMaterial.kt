package com.example.hamkit.ui.screen.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import com.example.hamkit.ui.appViewModel
import com.example.hamkit.ui.component.dialog.rememberConfirmDialog
import com.example.hamkit.ui.component.material.SwitchItem
import com.example.hamkit.ui.theme.Radii
import com.example.hamkit.ui.theme.SafeColors
import com.example.hamkit.ui.viewmodel.AiSettingsUiState
import com.example.hamkit.ui.viewmodel.AiSettingsViewModel
import com.example.hamkit.ui.viewmodel.ProviderDraft
import com.example.hamkit.ui.viewmodel.ProviderEditorTab

/** Material 风格实现，与 Miuix 版共用 [AiSettingsViewModel]。 */
@Composable
fun AiSettingsScreenMaterial(onBack: () -> Unit = {}) {
    val viewModel = appViewModel<AiSettingsViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // C4 整改：清除历史是破坏性操作，必须二次确认
    val clearHistoryConfirm = rememberConfirmDialog(
        onConfirm = { viewModel.clearHistory() },
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ai_settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusCardMaterial(state = state, onTestConnection = viewModel::testConnection)
            ModelProvidersCardMaterial(
                state = state,
                onActivate = viewModel::activateProvider,
                onEdit = viewModel::openEditProvider,
                onDelete = viewModel::deleteProvider,
                onAdd = viewModel::openCreateProvider,
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SwitchItem(
                        title = "允许明文 HTTP（仅内网）",
                        summary = "只对 10.x / 172.16-31.x / 192.168.x / .local 生效；HTTP 不加密。",
                        checked = state.config.allowCleartext,
                        onCheckedChange = viewModel::setAllowCleartext,
                    )
                    SwitchItem(
                        title = "信任自签证书（仅内网）",
                        summary = "用于自签 HTTPS / 反向代理；只对私有地址生效，公网仍强制校验。",
                        checked = state.config.allowSelfSigned,
                        onCheckedChange = viewModel::setAllowSelfSigned,
                    )
                    SwitchItem(
                        title = "保存对话历史",
                        summary = stringResource(R.string.ai_settings_history_hint),
                        checked = state.config.saveHistory,
                        onCheckedChange = viewModel::setSaveHistory,
                    )
                    // C4：字符串在组合期解析后传给 onClick，回调内不能调用 @Composable
                    val clearTitle = stringResource(R.string.ai_settings_clear_history)
                    val clearDesc = stringResource(R.string.ai_settings_clear_history_hint)
                    val clearLabel = stringResource(R.string.ai_settings_clear)
                    val cancelLabel = stringResource(R.string.cancel)
                    Row(Modifier.padding(horizontal = 14.dp), Arrangement.SpaceBetween) {
                        Text(
                            clearTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            clearHistoryConfirm.showConfirm(
                                title = clearTitle,
                                content = clearDesc,
                                confirm = clearLabel,
                                dismiss = cancelLabel,
                            )
                        }) { Text(clearLabel) }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.ai_settings_system_prompt), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.ai_settings_prompt_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.config.systemPrompt,
                        onValueChange = viewModel::setSystemPrompt,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 8,
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(
                        stringResource(R.string.ai_settings_tools),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                    SwitchItem(
                        title = stringResource(R.string.ai_settings_confirm),
                        summary = stringResource(R.string.ai_settings_confirm_hint),
                        checked = state.config.confirmSideEffects,
                        onCheckedChange = viewModel::setConfirmSideEffects,
                    )
                    AiToolRegistry.ALL.forEach { tool ->
                        SwitchItem(
                            title = tool.spec.title,
                            summary = tool.spec.name,
                            checked = tool.spec.name !in state.config.disabledTools,
                            onCheckedChange = { enabled ->
                                viewModel.toggleTool(tool.spec.name, enabled)
                            },
                        )
                    }
                }
            }

            McpCardMaterial(
                state = state,
                onToggle = viewModel::setMcpEnabled,
                onPort = viewModel::setMcpPort,
                onResetToken = viewModel::resetMcpToken,
            )

            // 全局开关/提示词等由这里统一落盘（模型编辑走各自的保存按钮）
            Button(
                onClick = { viewModel.saveConfig() },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.ai_settings_save))
            }
            Spacer(Modifier.height(24.dp))
        }

        state.draft?.let { draft ->
            ProviderEditorDialogMaterial(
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

/** 顶部状态卡：当前提供商 / 模型 / 协议 + 连接测试（切换入口在下方列表）。 */
@Composable
private fun StatusCardMaterial(
    state: AiSettingsUiState,
    onTestConnection: () -> Unit,
) {
    val active = state.activeProfile
    val entry = active?.currentEntry
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row {
                Text(
                    "${active?.name ?: "未配置"} · " +
                        (entry?.label ?: stringResource(R.string.ai_model_none_selected)),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    when {
                        state.probe?.ok == true -> "已连接"
                        state.probe != null -> "连接失败"
                        else -> "未测试"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.probe?.ok == true) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
            val meta = buildString {
                append("协议：${state.config.protocol.label} · ")
                append(if (state.config.allowCleartext) "允许内网 HTTP" else "仅 HTTPS")
                entry?.contextWindow?.let { append(" · 上下文 ${AiTokenFormat.format(it)}") }
            }
            Text(
                meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onTestConnection, enabled = !state.testing) {
                Text(
                    if (state.testing) {
                        stringResource(R.string.ai_settings_testing)
                    } else {
                        stringResource(R.string.ai_settings_test)
                    },
                )
            }
            state.error?.let { error ->
                ProbeNoticeMaterial(text = error, container = SafeColors.statusColors(SafeColors.StatusTone.ERROR).container)
            }
            state.notice?.let { notice ->
                ProbeNoticeMaterial(text = notice, container = SafeColors.statusColors(SafeColors.StatusTone.SUCCESS).container)
            }
            state.probe?.let { probe ->
                ProbeNoticeMaterial(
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

/** 模型提供商列表：点行切换，右侧编辑 / 删除，底部虚线按钮新增。 */
@Composable
private fun ModelProvidersCardMaterial(
    state: AiSettingsUiState,
    onActivate: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                stringResource(R.string.ai_models_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.ai_model_providers_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            if (isActive) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
                            } else {
                                Color.Transparent
                            },
                        )
                        .border(
                            width = 1.dp,
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                            },
                            shape = RoundedCornerShape(Radii.Control),
                        )
                        .clickable { onActivate(profile.id) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(profile.name, style = MaterialTheme.typography.bodyMedium)
                            if (profile.preset == AiPreset.CUSTOM) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stringResource(R.string.ai_model_custom_tag),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                            if (isActive) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "●",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        val subtitle = buildString {
                            append(entry?.modelId?.ifBlank { "未填写模型" } ?: "未填写模型")
                            entry?.contextWindow?.let { append(" · ${AiTokenFormat.format(it)} 上下文") }
                        }
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onEdit(profile.id) }) {
                        Text(stringResource(R.string.ai_model_edit))
                    }
                    if (state.profiles.size > 1) {
                        IconButton(onClick = { onDelete(profile.id) }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.ai_model_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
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
                    .dashedBorderMaterial(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
                    .clickable(onClick = onAdd)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.ai_model_provider_add),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 提供商编辑器（全屏 Dialog）：预设 / 自定义两个页签 + 密钥 + 模型目录行编辑。
 */
@Composable
private fun ProviderEditorDialogMaterial(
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
                .background(MaterialTheme.colorScheme.surface)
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
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.ai_close),
                        modifier = Modifier.size(20.dp),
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
                    FilterChip(
                        selected = draft.tab == tab,
                        onClick = { onTab(tab) },
                        label = { Text(label) },
                    )
                }
            }
            SectionRuleMaterial()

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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(18.dp))

                if (draft.tab == ProviderEditorTab.PRESET) {
                    EditorLabelMaterial("提供商")
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AiPreset.entries.filter { it != AiPreset.CUSTOM }.forEach { preset ->
                            FilterChip(
                                selected = draft.preset == preset,
                                onClick = { onPreset(preset) },
                                label = { Text(preset.label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { advanced = !advanced }) {
                        Text(if (advanced) "▾ 自定义设置" else "▸ 自定义设置")
                    }
                    if (advanced) {
                        Spacer(Modifier.height(2.dp))
                        EditorFieldMaterial(stringResource(R.string.ai_model_name), draft.name, onName)
                        Spacer(Modifier.height(14.dp))
                        EditorFieldMaterial("API 地址", draft.baseUrl, onBaseUrl)
                    }
                } else {
                    EditorFieldMaterial(stringResource(R.string.ai_model_name), draft.name, onName)
                    Spacer(Modifier.height(14.dp))
                    EditorFieldMaterial("API 地址", draft.baseUrl, onBaseUrl)
                    Spacer(Modifier.height(14.dp))
                    EditorLabelMaterial("API 协议")
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AiProtocol.entries.forEach { protocol ->
                            FilterChip(
                                selected = draft.protocol == protocol,
                                onClick = { onProtocol(protocol) },
                                label = { Text(protocol.label) },
                            )
                        }
                    }
                }

                // ── API 密钥 ──────────────────────────────────────────────
                Spacer(Modifier.height(28.dp))
                SectionRuleMaterial()
                Spacer(Modifier.height(20.dp))
                EditorLabelMaterial(stringResource(R.string.ai_model_provider_key))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.keyInput,
                    onValueChange = onKey,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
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
                            )
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    draft.keyMasked?.let { stringResource(R.string.ai_model_key_saved, it) }
                        ?: stringResource(R.string.ai_settings_not_saved),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (draft.keyMasked != null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )

                // ── 模型目录 ──────────────────────────────────────────────
                Spacer(Modifier.height(28.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.ai_model_catalog),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onFetchModels, enabled = !state.fetchingModels) {
                        Text(
                            if (state.fetchingModels) {
                                stringResource(R.string.ai_settings_fetching)
                            } else {
                                stringResource(R.string.ai_settings_fetch_models)
                            },
                        )
                    }
                }
                Text(
                    if (state.models.isEmpty()) {
                        stringResource(R.string.ai_model_catalog_empty)
                    } else {
                        "已获取 ${state.models.size} 个模型，已自动加入下方列表"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.modelsError?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(12.dp))

                if (draft.models.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Radii.Control))
                            .dashedBorderMaterial(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.ai_model_catalog_empty),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                } else {
                    draft.models.forEach { entry ->
                        ModelRowEditorMaterial(
                            entry = entry,
                            onUpdate = onUpdateModel,
                            onDelete = { onDeleteModel(entry.id) },
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
                DashedAddButtonMaterial(stringResource(R.string.ai_model_new), onAddModel)

                // ── 连接测试 ──────────────────────────────────────────────
                Spacer(Modifier.height(28.dp))
                SectionRuleMaterial()
                Spacer(Modifier.height(20.dp))
                Text("连接测试", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onTestConnection, enabled = !state.testing) {
                    Text(
                        if (state.testing) {
                            stringResource(R.string.ai_settings_testing)
                        } else {
                            stringResource(R.string.ai_settings_test)
                        },
                    )
                }
                state.error?.let { error ->
                    ProbeNoticeMaterial(text = error, container = SafeColors.statusColors(SafeColors.StatusTone.ERROR).container)
                }
                state.probe?.let { probe ->
                    ProbeNoticeMaterial(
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

            SectionRuleMaterial()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text(stringResource(R.string.ai_model_cancel))
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    enabled = !state.saving,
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

/** 模型目录里的一条可编辑模型卡。 */
@Composable
private fun ModelRowEditorMaterial(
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
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                RoundedCornerShape(12.dp),
            )
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "≡",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                EditorLabelMaterial(stringResource(R.string.ai_model_id))
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = entry.modelId,
                    onValueChange = { onUpdate(entry.copy(modelId = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.ai_model_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        EditorLabelMaterial(stringResource(R.string.ai_model_name))
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = entry.displayName.orEmpty(),
            onValueChange = { onUpdate(entry.copy(displayName = it.ifBlank { null })) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                EditorLabelMaterial(stringResource(R.string.ai_model_context_window))
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = contextText,
                    onValueChange = { value ->
                        contextText = value.take(12)
                        val parsed = AiTokenFormat.parse(contextText)
                        if (contextText.isBlank() || parsed != null) {
                            onUpdate(entry.copy(contextWindow = parsed))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            Column(Modifier.weight(1f)) {
                EditorLabelMaterial(stringResource(R.string.ai_model_max_output))
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = outputText,
                    onValueChange = { value ->
                        outputText = value.take(12)
                        val parsed = AiTokenFormat.parse(outputText)
                        if (outputText.isBlank() || parsed != null) {
                            onUpdate(entry.copy(maxOutputTokens = parsed))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                EditorLabelMaterial(stringResource(R.string.ai_model_input_types))
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(R.string.ai_model_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(stringResource(R.string.ai_model_image), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = visionEffective,
                onCheckedChange = { onUpdate(entry.copy(vision = it)) },
            )
        }

        Spacer(Modifier.height(12.dp))
        EditorLabelMaterial(stringResource(R.string.ai_model_reasoning))
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // null = 跟随助手页的全局选择
            (listOf<AiReasoningEffort?>(null) + AiReasoningEffort.entries).forEach { effort ->
                FilterChip(
                    selected = entry.reasoningEffort == effort,
                    onClick = { onUpdate(entry.copy(reasoningEffort = effort)) },
                    label = {
                        Text(effort?.label ?: stringResource(R.string.ai_model_reasoning_default))
                    },
                )
            }
        }
    }
}

@Composable
private fun EditorFieldMaterial(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        EditorLabelMaterial(label)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
    }
}

/** 字段/区块小标题。 */
@Composable
private fun EditorLabelMaterial(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 区块之间的细分隔线。 */
@Composable
private fun SectionRuleMaterial() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    )
}

/** 虚线「添加模型」按钮。 */
@Composable
private fun DashedAddButtonMaterial(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.Control))
            .dashedBorderMaterial(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ProbeNoticeMaterial(text: String, container: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.Control))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

private fun Modifier.dashedBorderMaterial(color: Color, radius: Dp = 12.dp): Modifier = this.drawBehind {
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
private fun McpCardMaterial(
    state: AiSettingsUiState,
    onToggle: (Boolean) -> Unit,
    onPort: (Int) -> Unit,
    onResetToken: () -> Unit,
) {
    var portInput by remember(state.mcpPort) { mutableStateOf(state.mcpPort.toString()) }
    val clipboard = LocalClipboardManager.current
    // A9 整改：「重置」加确认弹窗；Token 等宽字体
    val resetTokenConfirm = rememberConfirmDialog(onConfirm = onResetToken)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "局域网 MCP",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = state.mcpEnabled, onCheckedChange = onToggle)
            }
            Text(
                if (state.mcpRunning) "运行中" else "已关闭",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.mcpRunning) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (state.mcpRunning) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "地址",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    state.mcpAddress.ifBlank { "请连接 Wi-Fi 后重试" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Token",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        state.mcpToken,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { clipboard.setText(AnnotatedString(state.mcpToken)) }) {
                        Text("复制")
                    }
                    TextButton(onClick = resetTokenConfirm::show) { Text("重置") }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "端口",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = portInput,
                        onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { onPort(portInput.toIntOrNull() ?: state.mcpPort) }) {
                        Text("应用")
                    }
                }
            }
            state.mcpError?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "仅只读工具；写操作（QSO/提醒）不开放。仅限可信局域网。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DividerMaterial() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    )
}
