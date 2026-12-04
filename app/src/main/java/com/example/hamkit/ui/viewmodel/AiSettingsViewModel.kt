package com.example.hamkit.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.hamkit.data.ai.AiClientFactory
import com.example.hamkit.data.ai.AiConfig
import com.example.hamkit.data.ai.AiConfigStore
import com.example.hamkit.data.ai.AiKeyStore
import com.example.hamkit.data.ai.AiModelEntry
import com.example.hamkit.data.ai.AiModelProfile
import com.example.hamkit.data.ai.AiProfileStore
import com.example.hamkit.data.mcp.McpController
import com.example.hamkit.data.ai.AiErrorKind
import com.example.hamkit.data.ai.AiModelList
import com.example.hamkit.data.ai.AiModelListException
import com.example.hamkit.data.ai.AiNetworkPolicy
import com.example.hamkit.data.ai.AiPreset
import com.example.hamkit.data.ai.AiProbeResult
import com.example.hamkit.data.ai.AiProtocol
import com.example.hamkit.data.ai.AiSessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID
import kotlinx.coroutines.withContext

/** 提供商编辑器的两个页签。 */
enum class ProviderEditorTab { PRESET, CUSTOM }

/**
 * 提供商编辑草稿。
 *
 * 只存在于内存：点「保存 / 创建提供商」才写入 [AiProfileStore]，
 * 点「取消」直接丢弃，因此不会出现「编辑到一半污染已有配置」的情况。
 */
data class ProviderDraft(
    val id: String,
    /** true 表示新建（id 已预生成，用于派生 Key 槽位）。 */
    val isNew: Boolean,
    val tab: ProviderEditorTab,
    val name: String,
    val preset: AiPreset,
    val protocol: AiProtocol,
    val baseUrl: String,
    val models: List<AiModelEntry>,
    val selectedModelId: String?,
    /** 预设页签上一次选择的预设，用于「自定义 → 预设」来回切换时恢复。 */
    val presetTabPreset: AiPreset,
    /** 用户新输入的 Key（明文，仅内存）；保存时才加密落盘。 */
    val keyInput: String = "",
    /** 已保存 Key 的掩码，用于展示「已保存：sk-••••7f3a」。 */
    val keyMasked: String? = null,
)

/** AI 设置页状态。 */
data class AiSettingsUiState(
    val config: AiConfig = AiConfig(),
    val keyMasked: String? = null,
    val testing: Boolean = false,
    val probe: AiProbeResult? = null,
    val notice: String? = null,
    val error: String? = null,
    /** 「获取模型列表」返回的候选模型。 */
    val models: List<String> = emptyList(),
    val fetchingModels: Boolean = false,
    val modelsError: String? = null,
    /** 已配置的提供商列表。 */
    val profiles: List<AiModelProfile> = emptyList(),
    /** 当前生效的提供商 id。 */
    val activeProfileId: String = AiModelProfile.DEFAULT_ID,
    /** 保存中（按钮禁用/显示保存中）。 */
    val saving: Boolean = false,
    /** 非空表示提供商编辑器打开。 */
    val draft: ProviderDraft? = null,
    val mcpEnabled: Boolean = false,
    val mcpPort: Int = 8765,
    val mcpToken: String = "",
    val mcpAddress: String = "",
    val mcpRunning: Boolean = false,
    val mcpError: String? = null,
) {
    val hasKey: Boolean get() = keyMasked != null

    /** 当前生效的提供商（列表页高亮用）。 */
    val activeProfile: AiModelProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId }
}

/**
 * AI 设置页状态机。
 *
 * 分工：
 * - 「模型」区块走草稿 [ProviderDraft]，保存后整体写入 profile；
 * - 网络 / 系统提示词 / 工具 / MCP / 历史属于全局配置，改内存、由 [saveConfig] 落盘。
 */
class AiSettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val configStore = AiConfigStore(application)
    private val keyStore = AiKeyStore(application)
    private val profileStore = AiProfileStore(application)
    private val sessionStore = AiSessionStore(application)

    private val _uiState = MutableStateFlow(AiSettingsUiState())
    val uiState: StateFlow<AiSettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val legacy = withContext(Dispatchers.IO) { configStore.load() }
            val profile = withContext(Dispatchers.IO) {
                profileStore.ensureMigrated(legacy, keyStore.hasKey())
            }
            val masked = withContext(Dispatchers.IO) { keyStoreFor(profile.id).masked() }
            _uiState.update {
                it.copy(
                    config = profile.applyTo(legacy),
                    keyMasked = masked,
                    profiles = profileStore.list(),
                    activeProfileId = profile.id,
                )
            }
            loadMcp()
        }
    }

    // ── MCP ────────────────────────────────────────────────────────────────

    private fun loadMcp() {
        val enabled = McpController.enabled(getApplication())
        val port = McpController.port(getApplication())
        val token = McpController.token(getApplication())
        val ip = wifiIpAddress()
        _uiState.update {
            it.copy(
                mcpEnabled = enabled,
                mcpPort = port,
                mcpToken = token,
                mcpAddress = ip?.let { host -> "http://$host:$port/mcp" } ?: "",
                mcpRunning = McpController.isRunning(),
            )
        }
    }

    fun setMcpEnabled(enabled: Boolean) {
        val running = McpController.setEnabled(getApplication(), enabled)
        loadMcp()
        _uiState.update {
            it.copy(
                mcpError = if (enabled && !running) "启动失败：端口可能被占用或 AI 页尚未打开" else null,
            )
        }
    }

    fun setMcpPort(port: Int) {
        val value = port.coerceIn(1024, 65535)
        val running = McpController.setPort(getApplication(), value)
        loadMcp()
        _uiState.update {
            it.copy(mcpError = if (_uiState.value.mcpEnabled && !running) "端口被占用，请换一个" else null)
        }
    }

    fun resetMcpToken() {
        McpController.resetToken(getApplication())
        loadMcp()
    }

    fun refreshMcp() = loadMcp()

    private fun wifiIpAddress(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { address ->
                address is Inet4Address &&
                    !address.isLoopbackAddress &&
                    !address.isLinkLocalAddress
            }
            ?.hostAddress
    }.getOrNull()

    // ── 提供商列表 ─────────────────────────────────────────────────────────

    private fun keyStoreFor(profileId: String): AiKeyStore =
        AiKeyStore(getApplication(), if (profileId == AiModelProfile.DEFAULT_ID) "" else profileId)

    private fun newModelId(): String = "m_" + UUID.randomUUID().toString().take(8)

    /** 打开「添加模型提供商」草稿。 */
    fun openCreateProvider() {
        val state = _uiState.value
        val preset = if (state.config.preset == AiPreset.CUSTOM) AiPreset.DEEPSEEK else state.config.preset
        val entry = AiModelEntry(id = newModelId(), modelId = "")
        _uiState.update {
            it.copy(
                error = null,
                notice = null,
                models = emptyList(),
                modelsError = null,
                probe = null,
                draft = ProviderDraft(
                    id = "p_" + UUID.randomUUID().toString().take(8),
                    isNew = true,
                    tab = ProviderEditorTab.PRESET,
                    name = "",
                    preset = preset,
                    protocol = preset.protocol,
                    baseUrl = preset.baseUrl,
                    models = listOf(entry),
                    selectedModelId = entry.id,
                    presetTabPreset = preset,
                ),
            )
        }
    }

    /** 打开已有提供商的编辑草稿。 */
    fun openEditProvider(id: String) {
        val profile = profileStore.list().firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val masked = withContext(Dispatchers.IO) { keyStoreFor(profile.id).masked() }
            _uiState.update {
                it.copy(
                    error = null,
                    notice = null,
                    models = emptyList(),
                    modelsError = null,
                    probe = null,
                    draft = ProviderDraft(
                        id = profile.id,
                        isNew = false,
                        tab = if (profile.preset == AiPreset.CUSTOM) {
                            ProviderEditorTab.CUSTOM
                        } else {
                            ProviderEditorTab.PRESET
                        },
                        name = profile.name,
                        preset = profile.preset,
                        protocol = profile.protocol,
                        baseUrl = profile.baseUrl,
                        models = profile.models,
                        selectedModelId = profile.selectedModelId
                            ?: profile.models.firstOrNull()?.id,
                        // 自定义提供商切回「预设」页签时落到一个可用的预设，而不是 CUSTOM
                        presetTabPreset = if (profile.preset == AiPreset.CUSTOM) {
                            AiPreset.DEEPSEEK
                        } else {
                            profile.preset
                        },
                        keyMasked = masked,
                    ),
                )
            }
        }
    }

    fun closeEditor() {
        if (_uiState.value.saving) return
        _uiState.update {
            it.copy(draft = null, error = null, modelsError = null, models = emptyList(), probe = null)
        }
    }

    /** 列表点击：切换当前提供商并同步全局配置。 */
    fun activateProvider(id: String) {
        val state = _uiState.value
        if (id == state.activeProfileId) return
        val profiles = profileStore.list()
        val target = profiles.firstOrNull { it.id == id } ?: return
        profileStore.setActive(id)
        viewModelScope.launch {
            val masked = withContext(Dispatchers.IO) { keyStoreFor(id).masked() }
            _uiState.update {
                it.copy(
                    config = target.applyTo(it.config),
                    keyMasked = masked,
                    profiles = profiles,
                    activeProfileId = id,
                    probe = null,
                    error = null,
                    notice = "已切换到「${target.name}」",
                )
            }
        }
    }

    /** 删除提供商；不允许删掉最后一个。 */
    fun deleteProvider(id: String) {
        if (!profileStore.delete(id)) {
            _uiState.update { it.copy(error = "至少保留一个提供商") }
            return
        }
        viewModelScope.launch {
            val profiles = withContext(Dispatchers.IO) { profileStore.list() }
            val active = profileStore.active(profiles)
            val masked = withContext(Dispatchers.IO) { keyStoreFor(active.id).masked() }
            _uiState.update {
                it.copy(
                    profiles = profiles,
                    activeProfileId = active.id,
                    config = active.applyTo(it.config),
                    keyMasked = masked,
                    notice = "已删除提供商",
                    error = null,
                )
            }
        }
    }

    // ── 编辑器：字段与模型目录 ─────────────────────────────────────────────

    private fun updateDraft(block: (ProviderDraft) -> ProviderDraft) {
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            state.copy(draft = block(draft), error = null)
        }
    }

    fun setDraftTab(tab: ProviderEditorTab) {
        updateDraft { draft ->
            when (tab) {
                ProviderEditorTab.CUSTOM -> draft.copy(tab = tab, preset = AiPreset.CUSTOM)
                ProviderEditorTab.PRESET -> draft.copy(
                    tab = tab,
                    preset = draft.presetTabPreset,
                    protocol = draft.presetTabPreset.protocol,
                    baseUrl = draft.presetTabPreset.baseUrl,
                )
            }
        }
    }

    fun setDraftName(value: String) = updateDraft { it.copy(name = value) }

    fun setDraftPreset(preset: AiPreset) {
        updateDraft {
            it.copy(
                preset = preset,
                presetTabPreset = preset,
                protocol = preset.protocol,
                baseUrl = preset.baseUrl,
            )
        }
    }

    fun setDraftProtocol(protocol: AiProtocol) = updateDraft { it.copy(protocol = protocol) }

    fun setDraftBaseUrl(value: String) = updateDraft { it.copy(baseUrl = value) }

    fun setDraftKey(value: String) = updateDraft { it.copy(keyInput = value) }

    fun draftAddModel() {
        updateDraft { draft ->
            val entry = AiModelEntry(id = newModelId(), modelId = "")
            draft.copy(models = draft.models + entry, selectedModelId = entry.id)
        }
    }

    /** 整条替换：UI 每次把完整条目传回来，避免多组参数逐个透传。 */
    fun draftUpdateModel(entry: AiModelEntry) {
        updateDraft { draft ->
            draft.copy(models = draft.models.map { if (it.id == entry.id) entry else it })
        }
    }

    fun draftDeleteModel(entryId: String) {
        updateDraft { draft ->
            val remaining = draft.models.filterNot { it.id == entryId }
            draft.copy(
                models = remaining,
                selectedModelId = draft.selectedModelId?.takeIf { id -> remaining.any { it.id == id } }
                    ?: remaining.firstOrNull()?.id,
            )
        }
    }

    fun draftSelectModel(entryId: String) = updateDraft { it.copy(selectedModelId = entryId) }

    private fun draftKey(draft: ProviderDraft): String? =
        draft.keyInput.trim().ifBlank { null } ?: keyStoreFor(draft.id).load()

    private fun draftConfig(draft: ProviderDraft, base: AiConfig): AiConfig =
        base.normalized().copy(
            preset = draft.preset,
            protocol = draft.protocol,
            baseUrl = draft.baseUrl.trim(),
        )

    /** 用草稿的连接信息 + Key 拉取模型列表，成功后自动填充空条目。 */
    fun draftFetchModels() {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (state.fetchingModels) return
        val config = draftConfig(draft, state.config)
        AiNetworkPolicy.validate(config.baseUrl, config.allowCleartext)?.let { reason ->
            _uiState.update { it.copy(error = reason) }
            return
        }
        if (config.baseUrl.isBlank()) {
            _uiState.update { it.copy(error = "请先填写 API 地址") }
            return
        }
        val key = draftKey(draft)
        if (key.isNullOrBlank()) {
            _uiState.update { it.copy(error = "请先填写 API 密钥") }
            return
        }
        _uiState.update { it.copy(fetchingModels = true, modelsError = null, error = null) }
        viewModelScope.launch {
            AiModelList.fetch(config, key)
                .onSuccess { models ->
                    _uiState.update { current ->
                        val value = current.draft ?: return@update current
                        val working = value.models.toMutableList()
                        val pending = models.toMutableList()
                        // 先把空的模型 ID 填上，再追加目录里没出现过的新模型
                        working.indices
                            .filter { working[it].modelId.isBlank() }
                            .forEach { index ->
                                val next = pending.firstOrNull() ?: return@forEach
                                working[index] = working[index].copy(modelId = next)
                                pending.remove(next)
                            }
                        val existingIds = working.map { it.modelId }.toSet()
                        pending.filter { it !in existingIds }.forEach { modelId ->
                            working += AiModelEntry(id = newModelId(), modelId = modelId)
                        }
                        val selected = value.selectedModelId
                            ?.takeIf { id -> working.any { it.id == id } }
                            ?: working.firstOrNull()?.id
                        current.copy(
                            fetchingModels = false,
                            models = models,
                            modelsError = null,
                            draft = value.copy(models = working, selectedModelId = selected),
                            notice = "已获取 ${models.size} 个模型",
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(fetchingModels = false, modelsError = fetchErrorMessage(throwable))
                    }
                }
        }
    }

    private fun fetchErrorMessage(throwable: Throwable): String {
        val message = (throwable as? AiModelListException)?.error?.let { error ->
            when (error.kind) {
                AiErrorKind.SSL -> "HTTPS 握手失败：该端口可能是 HTTP 服务，请把地址改成 http://；" +
                    "自签 HTTPS 请安装内网 CA 或开启「信任自签证书」"
                AiErrorKind.AUTH -> "API Key 无效或没有权限"
                AiErrorKind.RATE_LIMIT -> "请求过于频繁，请稍后再试"
                AiErrorKind.NETWORK -> "网络不可用：${error.message}"
                else -> error.message
            }
        }
        return message ?: throwable.message ?: "获取模型列表失败"
    }

    /** 编辑器内测试连接：优先用草稿 Key，其次用已保存 Key。 */
    fun draftTestConnection() {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (state.testing) return
        val config = draftConfig(draft, state.config)
        AiNetworkPolicy.validate(config.baseUrl, config.allowCleartext)?.let { reason ->
            _uiState.update { it.copy(error = reason) }
            return
        }
        val key = draftKey(draft)
        if (key.isNullOrBlank()) {
            _uiState.update { it.copy(error = "请先填写或保存 API Key") }
            return
        }
        _uiState.update { it.copy(testing = true, probe = null, error = null) }
        viewModelScope.launch {
            val result = runCatching {
                AiClientFactory.create(config.protocol).probe(config, key)
            }.getOrElse { throwable ->
                AiProbeResult(
                    ok = false,
                    latencyMs = 0,
                    error = com.example.hamkit.data.ai.AiError.fromThrowable(throwable),
                )
            }
            _uiState.update { it.copy(testing = false, probe = result) }
        }
    }

    /** 保存草稿：写 profile（新建时设为当前）+ 写入新 Key。 */
    fun saveDraft(onSaved: (Boolean) -> Unit = {}) {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (state.saving) return
        val config = state.config
        val baseUrl = draft.baseUrl.trim()
        AiNetworkPolicy.validate(baseUrl, config.allowCleartext)?.let { reason ->
            _uiState.update { it.copy(error = reason) }
            onSaved(false)
            return
        }
        if (baseUrl.isBlank()) {
            _uiState.update { it.copy(error = "API 地址不能为空") }
            onSaved(false)
            return
        }
        val models = draft.models.filter { it.modelId.isNotBlank() }
        if (models.isEmpty()) {
            _uiState.update { it.copy(error = "至少填写一个模型 ID") }
            onSaved(false)
            return
        }
        val profile = AiModelProfile(
            id = draft.id,
            name = draft.name.trim().ifBlank { draft.preset.label.ifBlank { "未命名" } },
            preset = draft.preset,
            protocol = draft.protocol,
            baseUrl = baseUrl,
            models = models,
            selectedModelId = draft.selectedModelId
                ?.takeIf { id -> models.any { it.id == id } }
                ?: models.first().id,
            temperature = config.temperature,
            maxOutputTokens = config.maxOutputTokens,
        ).normalized()

        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    profileStore.upsert(profile)
                    if (draft.keyInput.isNotBlank()) keyStoreFor(profile.id).save(draft.keyInput)
                    // 新建的提供商默认设为当前，符合「创建后立即使用」的预期
                    if (draft.isNew) profileStore.setActive(profile.id)
                }
                val profiles = withContext(Dispatchers.IO) { profileStore.list() }
                val nextActiveId = if (draft.isNew) profile.id else _uiState.value.activeProfileId
                val active = profiles.firstOrNull { it.id == nextActiveId }
                    ?: profiles.firstOrNull()
                    ?: profile
                val masked = withContext(Dispatchers.IO) { keyStoreFor(active.id).masked() }
                _uiState.update {
                    it.copy(
                        saving = false,
                        draft = null,
                        profiles = profiles,
                        activeProfileId = active.id,
                        config = active.applyTo(it.config),
                        keyMasked = masked,
                        notice = "已保存「${profile.name}」",
                        error = null,
                        probe = null,
                        models = emptyList(),
                        modelsError = null,
                    )
                }
                onSaved(true)
            } catch (t: Throwable) {
                _uiState.update { it.copy(saving = false, error = t.message ?: "保存失败") }
                onSaved(false)
            }
        }
    }

    // ── 全局配置 ───────────────────────────────────────────────────────────

    /** 保存网络 / 历史 / 提示词 / 工具等全局配置（不再写 profile）。 */
    fun saveConfig(onSaved: (Boolean) -> Unit = {}) {
        val config = _uiState.value.config.normalized()
        AiNetworkPolicy.validate(config.baseUrl, config.allowCleartext)?.let { reason ->
            _uiState.update { it.copy(config = config, error = reason) }
            onSaved(false)
            return
        }
        if (config.baseUrl.isBlank()) {
            _uiState.update { it.copy(config = config, error = "API 地址不能为空") }
            onSaved(false)
            return
        }
        configStore.save(config)
        _uiState.update { it.copy(config = config, notice = "设置已保存", error = null) }
        onSaved(true)
    }

    /** 状态卡上的连接测试：使用当前生效配置 + 已保存的 Key。 */
    fun testConnection() {
        val state = _uiState.value
        if (state.testing) return
        val config = state.config.normalized()
        AiNetworkPolicy.validate(config.baseUrl, config.allowCleartext)?.let { reason ->
            _uiState.update { it.copy(error = reason) }
            return
        }
        if (!state.hasKey) {
            _uiState.update { it.copy(error = "请先保存 API Key") }
            return
        }
        _uiState.update { it.copy(testing = true, probe = null, error = null) }
        viewModelScope.launch {
            val apiKey = withContext(Dispatchers.IO) { keyStoreFor(_uiState.value.activeProfileId).load() }
            if (apiKey.isNullOrBlank()) {
                _uiState.update { it.copy(testing = false, error = "API Key 读取失败，请重新保存") }
                return@launch
            }
            val result = runCatching {
                AiClientFactory.create(config.protocol).probe(config, apiKey)
            }.getOrElse { throwable ->
                AiProbeResult(
                    ok = false,
                    latencyMs = 0,
                    error = com.example.hamkit.data.ai.AiError.fromThrowable(throwable),
                )
            }
            _uiState.update { it.copy(testing = false, probe = result) }
        }
    }

    // ── 全局开关 ───────────────────────────────────────────────────────────

    fun setSaveHistory(enabled: Boolean) {
        _uiState.update { it.copy(config = it.config.copy(saveHistory = enabled)) }
    }

    fun setConfirmSideEffects(enabled: Boolean) {
        _uiState.update { it.copy(config = it.config.copy(confirmSideEffects = enabled)) }
    }

    fun toggleTool(name: String, enabled: Boolean) {
        _uiState.update { state ->
            val disabled = state.config.disabledTools.toMutableSet()
            if (enabled) disabled.remove(name) else disabled.add(name)
            state.copy(config = state.config.copy(disabledTools = disabled))
        }
    }

    fun setSystemPrompt(value: String) {
        _uiState.update { it.copy(config = it.config.copy(systemPrompt = value)) }
    }

    fun setAllowCleartext(enabled: Boolean) {
        _uiState.update { it.copy(config = it.config.copy(allowCleartext = enabled), error = null) }
    }

    /** 信任自签 HTTPS（仅对私有地址生效）。 */
    fun setAllowSelfSigned(enabled: Boolean) {
        _uiState.update { it.copy(config = it.config.copy(allowSelfSigned = enabled), error = null) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { sessionStore.clear() }
            _uiState.update { it.copy(notice = "对话历史已清除") }
        }
    }

    fun consumeNotice() {
        _uiState.update { it.copy(notice = null) }
    }

    fun consumeError() {
        _uiState.update { it.copy(error = null) }
    }
}
