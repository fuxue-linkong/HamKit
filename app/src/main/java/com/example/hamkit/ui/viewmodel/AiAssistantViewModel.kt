package com.example.hamkit.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import com.example.hamkit.R
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.hamkit.data.ai.AiAttachment
import com.example.hamkit.data.ai.AiAttachmentKind
import com.example.hamkit.data.ai.AiAttachmentParser
import com.example.hamkit.data.ai.AiAttachmentStatus
import com.example.hamkit.data.ai.AiBlock
import com.example.hamkit.data.ai.AiChatMessage
import com.example.hamkit.data.ai.AiClientFactory
import com.example.hamkit.data.ai.AiConfig
import com.example.hamkit.data.ai.AiConfigStore
import com.example.hamkit.data.ai.AiError
import com.example.hamkit.data.ai.AiErrorKind
import com.example.hamkit.data.ai.AiEvent
import com.example.hamkit.data.ai.AiHttp
import com.example.hamkit.data.ai.AiKeyStore
import com.example.hamkit.data.ai.AiModelProfile
import com.example.hamkit.data.ai.AiProfileStore
import com.example.hamkit.data.mcp.McpController
import com.example.hamkit.data.ai.AiMessage
import com.example.hamkit.data.ai.AiNetworkPolicy
import com.example.hamkit.data.ai.AiPrompts
import com.example.hamkit.data.ai.AiRequest
import com.example.hamkit.data.ai.stripDsml
import com.example.hamkit.data.ai.AiRole
import com.example.hamkit.data.ai.AiSession
import com.example.hamkit.data.ai.AiSessionSummary
import com.example.hamkit.data.ai.AiToolSnapshot
import com.example.hamkit.data.ai.AiSessionStore
import com.example.hamkit.data.ai.AiStopReason
import com.example.hamkit.data.ai.AiUsage
import com.example.hamkit.data.ai.tool.AiAppFacade
import com.example.hamkit.data.ai.tool.AiCard
import com.example.hamkit.data.ai.tool.AiToolCall
import com.example.hamkit.data.ai.tool.AiToolContext
import com.example.hamkit.data.ai.tool.AiToolExecutor
import com.example.hamkit.data.ai.tool.AiToolRegistry
import com.example.hamkit.data.ai.tool.AiToolSpec
import com.example.hamkit.data.ai.tool.AiToolRouter
import com.example.hamkit.data.ai.tool.truncateToolResult
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import com.example.hamkit.data.ai.tool.ToolOutcome
import com.example.hamkit.data.ai.tool.ToolRisk
import com.example.hamkit.data.ai.tool.errorOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import com.example.hamkit.data.ai.AiHttp
import com.example.hamkit.data.ai.modelVisionSupport
import com.example.hamkit.data.ai.AiReasoningEffort

/** 工具卡状态。 */
enum class AiToolUiState { RUNNING, SUCCESS, ERROR }

/** 一条工具调用的 UI 状态。 */
data class AiToolUi(
    val callId: String,
    val name: String,
    val title: String,
    val argsPreview: String,
    val state: AiToolUiState,
    val progress: Float? = null,
    val stage: String? = null,
    val summary: String? = null,
    val error: String? = null,
)

/** 对话列表里的一条消息（UI 模型，与持久化模型分开）。 */
data class AiChatMessageUi(
    val id: String,
    val role: AiRole,
    val text: String,
    val isStreaming: Boolean = false,
    val error: String? = null,
    val elapsedMs: Long? = null,
    val tools: List<AiToolUi> = emptyList(),
    val cards: List<AiCard> = emptyList(),
    val attachments: List<AiAttachment> = emptyList(),
    /** 推理过程文本（OFF 时为空）。 */
    val reasoning: String = "",
    val reasoningDone: Boolean = false,
)

/** 对话页状态。 */
data class AiChatUiState(
    val messages: List<AiChatMessageUi> = emptyList(),
    val input: String = "",
    val isStreaming: Boolean = false,
    val config: AiConfig = AiConfig(),
    val hasKey: Boolean = false,
    val sessionId: String? = null,
    val initialized: Boolean = false,
    val error: String? = null,
    /** 待发送附件（文本已读入 / 音频已由 SSTV 解码）。 */
    val attachments: List<AiAttachment> = emptyList(),
    /** 历史会话列表（最近在前）。 */
    val sessions: List<AiSessionSummary> = emptyList(),
    /** 已配置的模型列表。 */
    val profiles: List<AiModelProfile> = emptyList(),
    /** 当前使用的提供商（profile）id。 */
    val activeProfileId: String = AiModelProfile.DEFAULT_ID,
    /** 当前使用的模型条目 id。 */
    val activeModelId: String? = null,
    /** 等待用户确认的副作用操作。 */
    val pendingConfirm: AiConfirmRequest? = null,
)

/** 副作用工具执行前的确认请求。 */
data class AiConfirmRequest(val id: String, val title: String, val message: String)

/**
 * AI 对话状态机（P1：工具调用）。
 *
 * 一次发送最多 [MAX_TOOL_ROUNDS] 轮「模型 → 工具 → 模型」。协议差异（tool_calls /
 * tool_use / functionCall）已在协议层收敛成 [AiEvent]；这里只做参数聚合、执行与回传。
 */
class AiAssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val configStore = AiConfigStore(application)
    private val keyStore = AiKeyStore(application)
    private val profileStore = AiProfileStore(application)
    private val sessionStore = AiSessionStore(application)

    private val registry = AiToolRegistry()
    private val executor = AiToolExecutor(registry)

    /** 由 UI 层注入（页面销毁时置空），工具通过它访问 App 能力。 */
    private var facade: AiAppFacade? = null

    /** SSTV 解码器（音频附件解析用）；页面销毁时置空。 */
    private var sstv: SstvViewModel? = null

    private val confirmWaiters = mutableMapOf<String, CompletableDeferred<Boolean>>()

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null
    private var sessionCreatedAt = System.currentTimeMillis()

    /** 多轮工具调用的协议消息（与 UI 消息分开维护）。 */
    private val conversation = mutableListOf<AiMessage>()

    private val settingsPrefs = application.getSharedPreferences(
        AiConfigStore.PREFS_NAME,
        Context.MODE_PRIVATE,
    )
    private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        reloadConfig()
    }

    init {
        settingsPrefs.registerOnSharedPreferenceChangeListener(settingsListener)
        viewModelScope.launch { initialize() }
    }

    override fun onCleared() {
        settingsPrefs.unregisterOnSharedPreferenceChangeListener(settingsListener)
        super.onCleared()
    }

    // ── 对外接口 ────────────────────────────────────────────────────────────

    fun attachFacade(value: AiAppFacade) {
        facade = value
        McpController.setFacade(getApplication(), value)
    }

    fun detachFacade() {
        // 保留 MCP 已绑定的 facade，避免切到设置页后 tools/call 变成 not ready
        facade = null
    }

    fun attachSstv(value: SstvViewModel) {
        sstv = value
    }

    fun detachSstv() {
        sstv = null
    }

    fun addAttachments(uris: List<Uri>) {
        uris.take(MAX_ATTACHMENTS).forEach { uri ->
            val meta = queryMeta(uri)
            val kind = AiAttachmentParser.kindOf(meta.name, meta.mime)
            val attachment = AiAttachment(
                id = UUID.randomUUID().toString(),
                uri = uri,
                name = meta.name,
                mime = meta.mime,
                sizeBytes = meta.size,
                kind = kind,
            )
            _uiState.update {
                it.copy(attachments = (it.attachments + attachment).take(MAX_ATTACHMENTS))
            }
            when (kind) {
                AiAttachmentKind.TEXT -> viewModelScope.launch { parseTextAttachment(attachment) }
                AiAttachmentKind.AUDIO -> viewModelScope.launch { parseAudioAttachment(attachment) }
                AiAttachmentKind.IMAGE -> viewModelScope.launch { parseImageAttachment(attachment) }
                AiAttachmentKind.UNSUPPORTED -> updateAttachment(attachment.id) {
                    it.copy(status = AiAttachmentStatus.ERROR, error = "暂不支持该文件类型")
                }
            }
        }
    }

    fun resolveConfirm(approved: Boolean) {
        val request = _uiState.value.pendingConfirm ?: return
        confirmWaiters[request.id]?.complete(approved)
    }

    private suspend fun awaitConfirm(callId: String, title: String): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        confirmWaiters[callId] = deferred
        _uiState.update {
            it.copy(
                pendingConfirm = AiConfirmRequest(
                    id = callId,
                    title = title,
                    message = "AI 请求执行「$title」，该操作会写入本机（如创建系统提醒）。",
                ),
            )
        }
        return try {
            withTimeoutOrNull(60_000) { deferred.await() } ?: false
        } finally {
            confirmWaiters.remove(callId)
            _uiState.update { it.copy(pendingConfirm = null) }
        }
    }

    fun removeAttachment(id: String) {
        _uiState.update { state ->
            state.copy(attachments = state.attachments.filterNot { it.id == id })
        }
    }

    private data class AttachmentMeta(val name: String, val mime: String, val size: Long)

    private fun queryMeta(uri: Uri): AttachmentMeta {
        val resolver = getApplication<Application>().contentResolver
        var name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "附件"
        var size = 0L
        runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null, null, null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) cursor.getString(nameIndex)?.takeIf { it.isNotBlank() }?.let { name = it }
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                }
            }
        }
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        return AttachmentMeta(name, mime, size)
    }

    private suspend fun parseTextAttachment(attachment: AiAttachment) {
        val text = withContext(Dispatchers.IO) {
            AiAttachmentParser.readText(getApplication(), attachment.uri)
        }
        updateAttachment(attachment.id) {
            if (text.isNullOrBlank()) {
                it.copy(status = AiAttachmentStatus.ERROR, error = "无法读取文本内容（编码或权限问题）")
            } else {
                it.copy(status = AiAttachmentStatus.READY, text = text)
            }
        }
    }

    private suspend fun parseImageAttachment(attachment: AiAttachment) {
        val base64 = withContext(Dispatchers.IO) {
            AiAttachmentParser.readImageBase64(getApplication(), attachment.uri)
        }
        updateAttachment(attachment.id) {
            if (base64.isNullOrBlank()) {
                it.copy(status = AiAttachmentStatus.ERROR, error = "图片读取失败（文件损坏或权限不足）")
            } else {
                it.copy(status = AiAttachmentStatus.READY, imageBase64 = base64)
            }
        }
    }

    private suspend fun parseAudioAttachment(attachment: AiAttachment) {
        val decoder = sstv
        if (decoder == null) {
            updateAttachment(attachment.id) {
                it.copy(status = AiAttachmentStatus.ERROR, error = "SSTV 模块未就绪，请稍后重试")
            }
            return
        }
        val finished = withTimeoutOrNull(SSTV_DECODE_TIMEOUT_MS) {
            decoder.importAudio(attachment.uri)
            snapshotFlow { decoder.uiState.value.importing }.first { !it }
            true
        } ?: false
        val state = decoder.uiState.value
        updateAttachment(attachment.id) {
            when {
                !finished -> it.copy(status = AiAttachmentStatus.ERROR, error = "SSTV 解码超时")
                state.error != null -> it.copy(status = AiAttachmentStatus.ERROR, error = state.error)
                state.savedFileName == null -> it.copy(
                    status = AiAttachmentStatus.READY,
                    sstvMode = state.mode?.name,
                    error = "已解码但未保存（可能未识别到有效图像）",
                )
                else -> it.copy(
                    status = AiAttachmentStatus.READY,
                    sstvMode = state.mode?.name,
                    sstvFile = File(
                        getApplication<Application>().filesDir,
                        "sstv/${state.savedFileName}",
                    ).absolutePath,
                )
            }
        }
    }

    private fun updateAttachment(id: String, transform: (AiAttachment) -> AiAttachment) {
        _uiState.update { state ->
            state.copy(
                attachments = state.attachments.map {
                    if (it.id == id) transform(it) else it
                },
            )
        }
    }

    fun onInputChange(value: String) {
        _uiState.update { it.copy(input = value) }
    }

    fun reloadConfig() {
        viewModelScope.launch {
            val legacy = withContext(Dispatchers.IO) { configStore.load() }
            val profiles = withContext(Dispatchers.IO) { profileStore.list() }
            val active = profiles.firstOrNull { it.id == _uiState.value.activeProfileId }
                ?: profileStore.active(profiles)
            val hasKey = withContext(Dispatchers.IO) { keyStoreFor(active.id).hasKey() }
            _uiState.update {
                it.copy(
                    config = active.applyTo(legacy),
                    hasKey = hasKey,
                    profiles = profiles,
                    activeProfileId = active.id,
                    activeModelId = active.currentEntry?.id,
                )
            }
        }
    }

    /** 切换当前模型；生成中不允许切换。 */
    fun switchProfile(id: String) {
        if (_uiState.value.isStreaming) {
            _uiState.update { it.copy(error = "生成中不能切换模型") }
            return
        }
        viewModelScope.launch {
            val legacy = withContext(Dispatchers.IO) { configStore.load() }
            val profiles = withContext(Dispatchers.IO) { profileStore.list() }
            val target = profiles.firstOrNull { it.id == id } ?: return@launch
            withContext(Dispatchers.IO) { profileStore.setActive(id) }
            val hasKey = withContext(Dispatchers.IO) { keyStoreFor(id).hasKey() }
            _uiState.update {
                it.copy(
                    config = target.applyTo(legacy),
                    hasKey = hasKey,
                    profiles = profiles,
                    activeProfileId = id,
                    activeModelId = target.currentEntry?.id,
                    error = null,
                )
            }
        }
    }

    /** 切换到指定提供商的指定模型。 */
    fun switchModel(profileId: String, modelId: String) {
        if (_uiState.value.isStreaming) {
            _uiState.update { it.copy(error = "生成中不能切换模型") }
            return
        }
        viewModelScope.launch {
            val legacy = withContext(Dispatchers.IO) { configStore.load() }
            val profiles = withContext(Dispatchers.IO) { profileStore.list() }
            val target = profiles.firstOrNull { it.id == profileId } ?: return@launch
            val entry = target.models.firstOrNull { it.id == modelId } ?: return@launch
            val updated = target.copy(selectedModelId = entry.id)
            withContext(Dispatchers.IO) { profileStore.upsert(updated) }
            val nextProfiles = profiles.map { if (it.id == updated.id) updated else it }
            val hasKey = withContext(Dispatchers.IO) { keyStoreFor(updated.id).hasKey() }
            _uiState.update {
                it.copy(
                    config = updated.applyTo(legacy),
                    hasKey = hasKey,
                    profiles = nextProfiles,
                    activeProfileId = updated.id,
                    activeModelId = entry.id,
                    error = null,
                )
            }
        }
    }

    private fun keyStoreFor(profileId: String): AiKeyStore =
        AiKeyStore(getApplication(), if (profileId == AiModelProfile.DEFAULT_ID) "" else profileId)

    fun consumeError() {
        _uiState.update { it.copy(error = null) }
    }

    fun newSession() {
        streamJob?.cancel()
        streamJob = null
        conversation.clear()
        sessionCreatedAt = System.currentTimeMillis()
        _uiState.update {
            it.copy(messages = emptyList(), sessionId = null, error = null, isStreaming = false)
        }
    }

    fun send() {
        val state = _uiState.value
        if (state.isStreaming) return
        val activeProfile = state.profiles.firstOrNull { it.id == state.activeProfileId }
        val activeModelId = activeProfile?.currentModelId.orEmpty()
        val hasImage = state.attachments.any {
            it.kind == AiAttachmentKind.IMAGE && it.status == AiAttachmentStatus.READY
        }
        // 模型级「输入类型」优先；没设置时退回按模型名的启发式判断
        val visionSupport = activeProfile?.currentEntry?.vision
            ?: modelVisionSupport(activeModelId)
        if (hasImage && visionSupport == false) {
            _uiState.update {
                it.copy(
                    error = "当前模型不支持图片输入，请切换到视觉模型" +
                        "（如 Qwen3-VL / GPT-4o / Claude / Gemini）或移除图片",
                )
            }
            return
        }
        val text = state.input.trim()
        if (text.isEmpty()) return
        val activeFacade = facade
        if (activeFacade == null) {
            _uiState.update { it.copy(error = str(R.string.ai_err_not_ready)) }
            return
        }
        if (!state.hasKey) {
            _uiState.update { it.copy(error = str(R.string.ai_err_no_key)) }
            return
        }
        if (state.attachments.any { it.status == AiAttachmentStatus.PARSING }) {
            _uiState.update { it.copy(error = str(R.string.ai_err_parsing)) }
            return
        }
        AiNetworkPolicy.validate(state.config.baseUrl, state.config.allowCleartext)?.let { reason ->
            _uiState.update { it.copy(error = reason) }
            return
        }

        // 历史会话作为上下文（只带文本；工具调用结果不跨会话保留）
        conversation.clear()
        conversation += state.messages
            .filter { (it.role == AiRole.USER || it.role == AiRole.ASSISTANT) && it.text.isNotBlank() }
            .takeLast(MAX_CONTEXT_MESSAGES)
            .map { AiMessage(it.role, listOf(AiBlock.Text(it.text))) }
        val userBlocks = buildList {
            add(AiBlock.Text(text + buildAttachmentContext(state.attachments)))
            state.attachments
                .filter { it.kind == AiAttachmentKind.IMAGE && it.status == AiAttachmentStatus.READY }
                .forEach { image ->
                    image.imageBase64?.let {
                        add(AiBlock.Image(it, image.mime.ifBlank { "image/jpeg" }))
                    }
                }
        }
        conversation += AiMessage(AiRole.USER, userBlocks)

        val userMessage = AiChatMessageUi(
            id = UUID.randomUUID().toString(),
            role = AiRole.USER,
            text = text,
            attachments = state.attachments,
        )
        val assistantMessage = AiChatMessageUi(
            id = UUID.randomUUID().toString(),
            role = AiRole.ASSISTANT,
            text = "",
            isStreaming = true,
        )
        _uiState.update {
            it.copy(
                messages = it.messages + userMessage + assistantMessage,
                input = "",
                attachments = emptyList(),
                isStreaming = true,
                error = null,
            )
        }
        state.attachments
            .filter { it.kind == AiAttachmentKind.AUDIO && it.status == AiAttachmentStatus.READY }
            .forEach { audio -> appendCardToUi(AiCard.Sstv(audio.sstvMode, audio.sstvFile)) }
        streamJob = viewModelScope.launch { runConversation(activeFacade, text) }
    }

    fun stop() {
        streamJob?.cancel()
        // 阻塞读不会随协程取消中断，必须显式取消 OkHttp 请求
        AiHttp.cancelActive()
        streamJob = null
        // 立即把按钮从「停止」切回「发送」，finally 里还会做一次收尾
        _uiState.update { it.copy(isStreaming = false) }
    }

    fun retry() {
        val state = _uiState.value
        if (state.isStreaming) return
        val lastUserIndex = state.messages.indexOfLast { it.role == AiRole.USER }
        if (lastUserIndex < 0) return
        val prompt = state.messages[lastUserIndex].text
        _uiState.update {
            it.copy(
                messages = state.messages.subList(0, lastUserIndex),
                input = prompt,
                error = null,
            )
        }
        send()
    }

    fun refreshSessions() {
        viewModelScope.launch {
            val list = sessionStore.summaries()
            _uiState.update { it.copy(sessions = list) }
        }
    }

    fun loadSession(id: String) {
        streamJob?.cancel()
        streamJob = null
        viewModelScope.launch {
            val session = sessionStore.load(id) ?: return@launch
            conversation.clear()
            sessionCreatedAt = session.createdAt
            // 旧版本可能写入空 id 或重复 id；LazyColumn 以 id 为 key，重复会导致消息重叠
            val seenIds = mutableSetOf<String>()
            val restored = session.messages.mapIndexed { index, message ->
                val uniqueId = message.id.takeIf { it.isNotBlank() && seenIds.add(it) }
                    ?: "m${index}_${UUID.randomUUID()}".also { seenIds.add(it) }
                message.copy(id = uniqueId).toUi()
            }
            _uiState.update {
                it.copy(
                    sessionId = id,
                    messages = restored,
                    error = null,
                    isStreaming = false,
                    attachments = emptyList(),
                )
            }
        }
    }

    fun deleteSession(id: String) {
        viewModelScope.launch {
            sessionStore.delete(id)
            if (_uiState.value.sessionId == id) newSession()
            refreshSessions()
        }
    }

    /** 导出为 Markdown（明文）；调用方负责写入 SAF。 */
    suspend fun exportMarkdown(id: String): String? {
        val session = sessionStore.load(id) ?: return null
        return buildString {
            append("# ").append(session.title).append("\n\n")
            session.messages.forEach { message ->
                append(if (message.role == AiRole.USER) "## 用户\n\n" else "## AI\n\n")
                append(message.text).append("\n\n")
            }
            append("\n---\n\n由 HamKit AI 导出\n")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            sessionStore.clear()
            newSession()
        }
    }

    // ── 初始化 / 持久化 ────────────────────────────────────────────────────

    private suspend fun initialize() {
        val legacy = withContext(Dispatchers.IO) { configStore.load() }
        // 首次升级：把旧版单模型配置迁移成 default profile，旧 Key 继续沿用
        val profile = withContext(Dispatchers.IO) {
            profileStore.ensureMigrated(legacy, keyStore.hasKey())
        }
        val hasKey = withContext(Dispatchers.IO) { keyStoreFor(profile.id).hasKey() }
        // 每次进入都是新对话：不再自动恢复上次会话，历史只在「历史」抽屉里手动打开。
        val sessions = sessionStore.summaries()
        sessionCreatedAt = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                config = profile.applyTo(legacy),
                hasKey = hasKey,
                initialized = true,
                sessions = sessions,
                profiles = profileStore.list(),
                activeProfileId = profile.id,
                activeModelId = profile.currentEntry?.id,
            )
        }
    }

    private suspend fun persistSession(usage: AiUsage?) {
        val state = _uiState.value
        if (!state.config.saveHistory) return
        val visible = state.messages.filter { it.text.isNotBlank() || it.error != null }
        if (visible.isEmpty()) return
        val lastAssistantIndex = visible.indexOfLast { it.role == AiRole.ASSISTANT }
        val messages = visible.mapIndexed { index, message ->
            message.toRecord(if (index == lastAssistantIndex) usage else null)
        }

        val id = state.sessionId ?: UUID.randomUUID().toString().also { newId ->
            _uiState.update { it.copy(sessionId = newId) }
        }
        val title = messages.firstOrNull { it.role == AiRole.USER }?.text
            ?.replace('\n', ' ')
            ?.take(24)
            .orEmpty()
        val session = AiSession(
            id = id,
            title = title.ifBlank { "新对话" },
            createdAt = sessionCreatedAt,
            updatedAt = System.currentTimeMillis(),
            messages = messages,
        )
        withContext(Dispatchers.IO) {
            runCatching { sessionStore.save(session) }
        }
        refreshSessions()
    }

    // ── 多轮工具调用 ────────────────────────────────────────────────────────

    private suspend fun runConversation(activeFacade: AiAppFacade, userText: String) {
        val apiKey = withContext(Dispatchers.IO) {
            keyStoreFor(_uiState.value.activeProfileId).load()
        }
        if (apiKey.isNullOrBlank()) {
            finishStreaming("", null, str(R.string.ai_err_key_read), 0L)
            return
        }

        val startedAt = System.currentTimeMillis()
        // 按用户意图裁剪工具集；未命中任何分类时下发全部，避免限制能力
        val route = AiToolRouter.route(userText)
        val toolSpecs = registry.specs(_uiState.value.config.disabledTools)
            .filter { route.isEmpty() || it.name in route }
        var usage: AiUsage? = null
        var errorText: String? = null
        var lastStop: AiStopReason? = null
        var textDeltaCount = 0
        val finalText = StringBuilder()
        val finalReasoning = StringBuilder()

        var cancelled = false
        val toolCache = java.util.concurrent.ConcurrentHashMap<String, ToolOutcome>()
        try {
            var round = 0
            while (round < MAX_TOOL_ROUNDS) {
                round++
                val result = streamOnce(conversation.toList(), toolSpecs, apiKey)
                usage = result.usage ?: usage
                lastStop = result.stop ?: lastStop
                textDeltaCount += result.textDeltaCount
                if (result.error != null) {
                    errorText = result.error
                    break
                }
                if (result.text.isNotBlank()) finalText.append(stripDsml(result.text))
                if (result.stop == AiStopReason.MAX_TOKENS && result.error == null) {
                    finalText.append("\n\n> ⚠️ 输出达到长度上限，回复「继续」可接着生成")
                }
                if (result.reasoning.isNotBlank()) {
                    finalReasoning.append(result.reasoning)
                    updateStreamingReasoning(finalReasoning.toString())
                }
                if (result.toolCalls.isEmpty()) break

                val calls = dedupeToolCalls(result.toolCalls)
                conversation += AiMessage(
                    AiRole.ASSISTANT,
                    buildList {
                        if (result.text.isNotBlank()) add(AiBlock.Text(stripDsml(result.text)))
                        calls.forEach { add(AiBlock.ToolCall(it.id, it.name, it.argsJson)) }
                    },
                )
                registerToolsInUi(calls)

                val toolResults = mutableListOf<AiBlock.ToolResult>()
                // 同一轮内多个只读工具并行；副作用/导航保持串行
                suspend fun runCall(call: AiToolCall): Pair<AiToolCall, ToolOutcome> {
                    val cacheKey = "${'$'}{call.name}|${'$'}{call.argsJson}"
                    val cached = toolCache[cacheKey]
                    val outcome = if (cached != null) {
                        completeTool(
                            call.id,
                            registry.find(call.name)?.spec?.title ?: call.name,
                            cached,
                        )
                        cached
                    } else {
                        executeTool(activeFacade, call).also { toolCache[cacheKey] = it }
                    }
                    return call to outcome
                }
                val outcomes = if (
                    calls.size > 1 &&
                    calls.all { registry.find(it.name)?.spec?.risk == ToolRisk.READ_ONLY }
                ) {
                    coroutineScope {
                        calls.map { call -> async { runCall(call) } }.awaitAll()
                    }
                } else {
                    calls.map { runCall(it) }
                }
                outcomes.forEach { (call, outcome) ->
                    toolResults += AiBlock.ToolResult(
                        callId = call.id,
                        content = outcome.modelText,
                        isError = outcome.error != null,
                        name = call.name,
                    )
                    outcome.card?.let { card -> appendCardToUi(card) }
                }
                conversation += AiMessage(AiRole.TOOL, toolResults)
            }

            // 轮次用尽或模型只调工具没回答：强制一次「不再带工具」的总结请求
            if (finalText.isBlank() && errorText == null && conversation.isNotEmpty()) {
                val summary = streamOnce(conversation.toList(), emptyList(), apiKey)
                if (summary.error != null) {
                    errorText = summary.error
                } else {
                    finalText.append(summary.text)
                    usage = summary.usage ?: usage
                    textDeltaCount += summary.textDeltaCount
                }
            }
        } catch (cancel: CancellationException) {
            // 用户点“停止”：保留已显示的部分文本，不能把 streaming 状态卡死
            cancelled = true
            throw cancel
        } finally {
            if (cancelled) {
                finishCancelled()
            } else {
                val effectiveError = errorText ?: if (finalText.isBlank() && textDeltaCount == 0) {
                    str(R.string.ai_err_empty, lastStop?.name ?: "?")
                } else {
                    null
                }
                finishStreaming(
                    text = finalText.toString(),
                    usage = usage,
                    error = effectiveError,
                    elapsedMs = System.currentTimeMillis() - startedAt,
                )
            }
        }
    }

    /** 取消收尾：不覆盖已显示的文本，只把 streaming 标记复位。 */
    private fun finishCancelled() {
        _uiState.update { state ->
            state.copy(
                isStreaming = false,
                messages = state.messages.map { message ->
                    if (!message.isStreaming) return@map message
                    message.copy(
                        isStreaming = false,
                        tools = message.tools.map { tool ->
                            if (tool.state == AiToolUiState.RUNNING) {
                                tool.copy(state = AiToolUiState.ERROR, error = "已中断")
                            } else {
                                tool
                            }
                        },
                    )
                },
            )
        }
        streamJob = null
    }

    private data class PendingCall(
        val index: Int,
        var id: String = "",
        var name: String = "",
        val args: StringBuilder = StringBuilder(),
    )

    private data class StreamResult(
        val text: String,
        val toolCalls: List<AiToolCall>,
        val usage: AiUsage?,
        val stop: AiStopReason?,
        val error: String?,
        val textDeltaCount: Int,
        val reasoning: String = "",
    )

    /** 单轮流式请求：聚合文本与工具参数。 */
    private suspend fun streamOnce(
        messages: List<AiMessage>,
        tools: List<AiToolSpec>,
        apiKey: String,
    ): StreamResult {
        val config = _uiState.value.config
        val request = AiRequest(
            system = _uiState.value.config.systemPrompt.ifBlank { AiPrompts.DEFAULT_SYSTEM_PROMPT },
            messages = messages,
            tools = tools,
            reasoningEffort = config.reasoningEffort,
        )
        val text = StringBuilder()
        val reasoning = StringBuilder()
        val calls = LinkedHashMap<Int, PendingCall>()
        var usage: AiUsage? = null
        var stop: AiStopReason? = null
        var error: String? = null
        var deltaCount = 0
        var lastFlush = 0L

        try {
            AiClientFactory.create(config.protocol).stream(config, request, apiKey).collect { event ->
                when (event) {
                    is AiEvent.TextDelta -> {
                        deltaCount++
                        text.append(event.text)
                        val now = System.currentTimeMillis()
                        if (now - lastFlush >= STREAM_FLUSH_INTERVAL_MS) {
                            lastFlush = now
                            updateStreamingText(text.toString())
                        }
                    }

                    is AiEvent.ToolCallStarted -> {
                        val pending = calls.getOrPut(event.index) { PendingCall(event.index) }
                        if (event.id.isNotBlank()) pending.id = event.id
                        if (event.name.isNotBlank()) pending.name = event.name
                    }

                    is AiEvent.ToolArgsDelta -> {
                        calls.getOrPut(event.index) { PendingCall(event.index) }
                            .args.append(event.delta)
                    }

                    is AiEvent.Usage -> usage = AiUsage(event.input, event.output)
                    is AiEvent.Finished -> stop = event.stop
                    is AiEvent.Failed -> error = humanize(event.error)
                    is AiEvent.ReasoningDelta -> reasoning.append(event.text)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            error = humanize(AiError.fromThrowable(t))
        }

        val toolCalls = calls.values
            .filter { it.name.isNotBlank() }
            .map {
                AiToolCall(
                    id = it.id.ifBlank { "call_${it.name}_${it.index}" },
                    name = it.name,
                    argsJson = it.args.toString().ifBlank { "{}" },
                )
            }
        return StreamResult(
            text.toString(),
            toolCalls,
            usage,
            stop,
            error,
            deltaCount,
            reasoning.toString(),
        )
    }

    private suspend fun executeTool(activeFacade: AiAppFacade, call: AiToolCall): ToolOutcome {
        val spec = registry.find(call.name)?.spec
        val title = spec?.title ?: call.name
        if (spec?.risk == ToolRisk.SIDE_EFFECT && _uiState.value.config.confirmSideEffects) {
            if (!awaitConfirm(call.id, title)) {
                val cancelled = errorOutcome("用户取消了「$title」")
                completeTool(call.id, title, cancelled)
                return cancelled
            }
        }
        val context = AiToolContext(activeFacade) { fraction, stage ->
            updateToolProgress(call.id, fraction, stage)
        }
        val outcome = executor.execute(call, context)
        completeTool(call.id, title, outcome)
        // 回传模型前统一截断，避免超长结果占满上下文
        return outcome.copy(modelText = truncateToolResult(outcome.modelText))
    }

    // ── UI 状态同步 ─────────────────────────────────────────────────────────

    /** 服务商可能返回空/重复的 tool_call id；统一补成唯一 id，避免工具卡互相覆盖。 */
    private fun dedupeToolCalls(calls: List<AiToolCall>): List<AiToolCall> {
        val seen = mutableSetOf<String>()
        return calls.mapIndexed { index, call ->
            val id = call.id.takeIf { it.isNotBlank() && seen.add(it) }
                ?: "call_${index}_${call.name}"
            if (id == call.id) call else call.copy(id = id)
        }
    }

    private fun updateStreamingReasoning(value: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.isStreaming) message.copy(reasoning = value) else message
                },
            )
        }
    }

    /** 切换推理等级（OFF/LOW/MEDIUM/HIGH）并持久化。 */
    fun setReasoningEffort(effort: AiReasoningEffort) {
        _uiState.update { it.copy(config = it.config.copy(reasoningEffort = effort)) }
        configStore.save(_uiState.value.config)
        // 模型条目显式设置过推理等级时同步更新，否则下次 applyTo 会把这次选择覆盖回去
        syncReasoningEffortToEntry(effort)
    }

    private fun syncReasoningEffortToEntry(effort: AiReasoningEffort) {
        val state = _uiState.value
        val profile = state.profiles.firstOrNull { it.id == state.activeProfileId } ?: return
        val entry = profile.currentEntry ?: return
        if (entry.reasoningEffort == null) return
        val updated = profile.copy(
            models = profile.models.map { item ->
                if (item.id == entry.id) item.copy(reasoningEffort = effort) else item
            },
        )
        viewModelScope.launch {
            withContext(Dispatchers.IO) { profileStore.upsert(updated) }
            _uiState.update { current ->
                current.copy(
                    profiles = current.profiles.map { p -> if (p.id == updated.id) updated else p },
                )
            }
        }
    }

    private fun updateStreamingText(value: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.isStreaming) message.copy(text = stripDsml(value)) else message
                },
            )
        }
    }

    private fun registerToolsInUi(calls: List<AiToolCall>) {
        val tools = calls.map { call ->
            AiToolUi(
                callId = call.id,
                name = call.name,
                title = registry.find(call.name)?.spec?.title ?: call.name,
                argsPreview = call.argsJson.take(80),
                state = AiToolUiState.RUNNING,
            )
        }
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.isStreaming) message.copy(tools = message.tools + tools) else message
                },
            )
        }
    }

    private fun updateToolProgress(callId: String, fraction: Float?, stage: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    message.copy(
                        tools = message.tools.map { tool ->
                            if (tool.callId == callId) tool.copy(progress = fraction, stage = stage)
                            else tool
                        },
                    )
                },
            )
        }
    }

    private fun completeTool(callId: String, title: String, outcome: ToolOutcome) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    message.copy(
                        tools = message.tools.map { tool ->
                            if (tool.callId != callId) return@map tool
                            tool.copy(
                                title = title,
                                state = if (outcome.error != null) AiToolUiState.ERROR else AiToolUiState.SUCCESS,
                                progress = if (outcome.error != null) tool.progress else 1f,
                                stage = null,
                                summary = outcome.summary,
                                error = outcome.error,
                            )
                        },
                    )
                },
            )
        }
    }

    private fun appendCardToUi(card: AiCard) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.isStreaming) message.copy(cards = message.cards + card) else message
                },
            )
        }
    }

    private suspend fun finishStreaming(
        text: String,
        usage: AiUsage?,
        error: String?,
        elapsedMs: Long,
    ) {
        _uiState.update { state ->
            state.copy(
                isStreaming = false,
                messages = state.messages.map { message ->
                    if (!message.isStreaming) return@map message
                    message.copy(
                        text = stripDsml(text),
                        reasoningDone = true,
                        isStreaming = false,
                        error = error,
                        elapsedMs = elapsedMs,
                        tools = message.tools.map { tool ->
                            if (tool.state == AiToolUiState.RUNNING) {
                                tool.copy(state = AiToolUiState.ERROR, error = "已中断")
                            } else {
                                tool
                            }
                        },
                    )
                },
                error = if (text.isBlank() && error != null) error else null,
            )
        }
        withContext(NonCancellable) {
            persistSession(usage)
        }
        streamJob = null
    }

    /** 把 READY 附件拼进用户消息（文本内容 / 音频解码结果）。 */
    private fun buildAttachmentContext(attachments: List<AiAttachment>): String = buildString {
        attachments.filter { it.status == AiAttachmentStatus.ERROR }.forEach { attachment ->
            append("\n\n[附件：${attachment.name} 未能解析：${attachment.error ?: "未知原因"}]")
        }
        attachments.filter { it.status == AiAttachmentStatus.READY }.forEach { attachment ->
            when (attachment.kind) {
                AiAttachmentKind.TEXT -> attachment.text?.let { text ->
                    append("\n\n[附件：${attachment.name}]\n```\n")
                    append(text.take(MAX_ATTACHMENT_TEXT_CHARS))
                    append("\n```")
                }

                AiAttachmentKind.IMAGE -> {
                    append(
                        "\n\n[图片附件：${attachment.name}]已作为图像输入，" +
                            "请直接识别图片内容；看不清时说明，不要编造。",
                    )
                }

                AiAttachmentKind.AUDIO -> {
                    append("\n\n[音频附件：${attachment.name}]")
                    if (attachment.status == AiAttachmentStatus.ERROR) {
                        append("解析失败：${attachment.error ?: "未知原因"}")
                    } else {
                        append("已由 App 的 SSTV 解码器离线解码")
                        attachment.sstvMode?.let { append("，模式 $it") }
                        attachment.sstvFile?.let { append("，图片已保存到图库（$it）") }
                    }
                }

                else -> Unit
            }
        }
    }

    private fun str(@StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    private fun humanize(error: AiError): String = when (error.kind) {
        AiErrorKind.AUTH -> str(R.string.ai_err_auth, error.status ?: "?")
        AiErrorKind.RATE_LIMIT -> str(R.string.ai_err_rate)
        AiErrorKind.INVALID_REQUEST -> str(R.string.ai_err_invalid, error.message)
        AiErrorKind.SERVER -> str(R.string.ai_err_server, error.message)
        AiErrorKind.NETWORK -> str(R.string.ai_err_network, error.message)
        AiErrorKind.TIMEOUT -> str(R.string.ai_err_timeout)
        AiErrorKind.PARSE -> str(R.string.ai_err_parse, error.message)
        AiErrorKind.NO_CONFIG -> error.message
        AiErrorKind.SSL -> str(R.string.ai_err_ssl)
    }

    private fun AiChatMessageUi.toRecord(usage: AiUsage?): AiChatMessage = AiChatMessage(
        id = id,
        role = role,
        text = text,
        createdAt = System.currentTimeMillis(),
        reasoning = reasoning.takeIf { it.isNotBlank() },
        usage = usage,
        elapsedMs = elapsedMs,
        error = error,
        tools = tools.map { tool ->
            AiToolSnapshot(
                callId = tool.callId,
                name = tool.name,
                title = tool.title,
                state = tool.state.name,
                summary = tool.summary,
            )
        },
    )

    private fun AiChatMessage.toUi(): AiChatMessageUi = AiChatMessageUi(
        id = id,
        role = role,
        text = text,
        reasoning = reasoning.orEmpty(),
        reasoningDone = true,
        error = error,
        elapsedMs = elapsedMs,
        tools = tools.map { tool ->
            AiToolUi(
                callId = tool.callId.ifBlank { UUID.randomUUID().toString() },
                name = tool.name,
                title = tool.title,
                argsPreview = "",
                state = runCatching { AiToolUiState.valueOf(tool.state) }
                    .getOrDefault(AiToolUiState.SUCCESS),
                summary = tool.summary,
            )
        },
    )

    private companion object {
        const val STREAM_FLUSH_INTERVAL_MS = 48L
        const val MAX_CONTEXT_MESSAGES = 24
        const val MAX_TOOL_ROUNDS = 6

        const val MAX_ATTACHMENTS = 5
        const val MAX_ATTACHMENT_TEXT_CHARS = 8_000
        const val SSTV_DECODE_TIMEOUT_MS = 180_000L
    }
}
