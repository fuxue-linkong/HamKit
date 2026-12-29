import SwiftUI
import Shared

/// AI 设置页（对应 Android `AiSettingsScreen`）。
///
/// 结构对齐 miuix 最新版：
/// - 顶部「当前模型」摘要卡 + 切换提供商；
/// - 模型区按「预设服务商 / 自定义 API」分 Tab，提供商下可维护多个模型
///   （每个模型有 ID 与可选显示名称），统一保存 / 取消；
/// - API Key 按提供商独立保存（钥匙串槽位）；
/// - 全局项（系统提示词、工具、历史）仍即时保存。
private struct AiToolRow: Identifiable {
    let name: String
    let title: String
    let risk: String
    var id: String { name }
}

struct AiSettingsView: View {

    /// 以 sheet 呈现时显示「完成」；作为导航栈里的页面时只保留系统返回键。
    var isModal = false

    @ObservedObject private var store = AiSettingsStore.shared
    @ObservedObject private var history = AiHistoryStore.shared
    @Environment(\.dismiss) private var dismiss

    @State private var draft: AiProfile?
    @State private var customApi = false
    @State private var keyDraft = ""
    @State private var showKey = false
    @State private var showProfilePicker = false
    @State private var showPromptEditor = false
    @State private var promptDraft = ""
    @State private var showClearAll = false
    @State private var catalog: [String] = []
    @State private var fetchingCatalog = false
    @State private var catalogError: String?
    @State private var notice: String?
    @State private var errorMessage: String?
    @State private var showSaveError = false
    /// MCP Token 重置确认弹窗（A9 整改，自 miuix 41e14c6 移植）。
    @State private var showTokenResetConfirm = false
    /// 测试连接状态：进行中小转圈、结果就近在连接卡显示（上游 B3 / ProbeNotice 语义）
    @State private var testingConnection = false
    @State private var probeText: String?
    @State private var probeTone: StatusTone = .info

    private var presets: [String] {
        AiBridge.shared.presetNames().split(separator: ",").map(String.init)
    }

    private var protocols: [String] {
        AiBridge.shared.protocolNames().split(separator: ",").map(String.init)
    }

    /// 工具清单来自内核（名称 + 标题 + 风险），设置页只做开关。
    private var tools: [AiToolRow] {
        let json = AiBridge.shared.toolCatalogJson(toolbox: AiToolbox(facade: AiAppFacadeImpl.shared))
        guard let data = json.data(using: .utf8),
              let array = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return []
        }
        return array.map {
            AiToolRow(
                name: $0["name"] as? String ?? "",
                title: $0["title"] as? String ?? "",
                risk: $0["risk"] as? String ?? "READ_ONLY"
            )
        }
    }

    var body: some View {
        Form {
            activeModelSection

            if let binding = draftBinding {
                connectionSection(profile: binding)
                modelSection(profile: binding)
                apiKeySection(profile: binding.wrappedValue)
            }

            generationSection
            promptSection
            toolsSection
            mcpSection
            historySection
            saveSection
        }
        .navigationTitle("AI 设置")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if isModal {
                ToolbarItem(placement: .cancellationAction) {
                    Button("完成") {
                        // 离开前把能保存的改动落盘，避免用户以为「完成」= 保存。
                        persistDraftIfValid()
                        dismiss()
                    }
                }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("保存") {
                    saveDraft()
                    if errorMessage == nil {
                        dismiss()
                    } else {
                        showSaveError = true
                    }
                }
                .disabled(draft == nil)
            }
        }
        .onAppear {
            if draft == nil { loadDraft() }
            loadMcpState()
        }
        .sheet(isPresented: $showProfilePicker) {
            NavigationStack {
                AiProfilePickerView(
                    store: store,
                    onSelect: { id in
                        // 与 Android 一致：切换前先把当前表单写回，避免丢改动。
                        persistDraftIfValid()
                        store.selectProfile(id)
                        showProfilePicker = false
                        loadDraft()
                    },
                    onAdd: {
                        persistDraftIfValid()
                        _ = store.addProfile()
                        showProfilePicker = false
                        loadDraft()
                    },
                    onDeletedActive: {
                        showProfilePicker = false
                        loadDraft()
                    }
                )
            }
        }
        .sheet(isPresented: $showPromptEditor) {
            NavigationStack {
                TextEditor(text: $promptDraft)
                    .font(.callout)
                    .padding(8)
                    .navigationTitle("系统提示词")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("取消") { showPromptEditor = false }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button("保存") {
                                store.updateGlobal { $0.systemPrompt = promptDraft }
                                showPromptEditor = false
                            }
                        }
                        ToolbarItem(placement: .bottomBar) {
                            Button("恢复默认") { promptDraft = "" }
                        }
                    }
            }
        }
        .confirmationDialog(
            "清除所有对话？",
            isPresented: $showClearAll,
            titleVisibility: .visible
        ) {
            Button("清除", role: .destructive) {
                history.deleteAll()
                AiChatModel.shared.newSession()
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("只删除本机的对话记录，不影响服务商侧的数据。")
        }
        .alert(
            "无法保存",
            isPresented: $showSaveError
        ) {
            Button("好") {}
        } message: {
            Text(errorMessage ?? "")
        }
        .confirmationDialog(
            "重新生成 MCP 访问令牌？",
            isPresented: $showTokenResetConfirm,
            titleVisibility: .visible
        ) {
            Button("重新生成", role: .destructive) {
                mcpToken = McpController.shared.resetToken()
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("旧令牌会立即失效，已连接的客户端需要更新 Token 才能重新连接。")
        }
    }

    // MARK: - 当前模型

    private var activeModelSection: some View {
        Section {
            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 6) {
                        Text(store.activeProfile.name)
                            .font(.headline)
                        Text("当前")
                            .font(.caption2)
                            .foregroundStyle(Color.accentColor)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Color.accentColor.opacity(0.12))
                            .clipShape(Capsule())
                    }
                    Text(
                        "\(store.activeProfile.protocolLabel) · " +
                            (store.activeProfile.currentModelId.isEmpty
                                ? "未配置模型"
                                : store.activeProfile.currentModelId)
                    )
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                }
                Spacer()
                Button("切换") { showProfilePicker = true }
            }
        } header: {
            Text("当前模型")
        } footer: {
            Text("切换只影响连接参数；系统提示词、工具与历史为全局设置。")
        }
    }

    // MARK: - 模型配置

    @ViewBuilder
    /// 连接卡：配置方式 / 协议 / Base URL / 显示名称 + 测试连接（与模型卡分离，上游 B2/B3）。
    private func connectionSection(profile: Binding<AiProfile>) -> some View {
        Section {
            Picker("配置方式", selection: $customApi) {
                Text("预设服务商").tag(false)
                Text("自定义 API").tag(true)
            }
            .pickerStyle(.segmented)

            if customApi {
                Picker("协议", selection: profile.protocolName) {
                    ForEach(protocols, id: \.self) { name in
                        Text(AiBridge.shared.protocolLabel(name: name)).tag(name)
                    }
                }
                TextField("Base URL", text: profile.baseUrl)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .keyboardType(.URL)
            } else {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(presets, id: \.self) { name in
                            presetChip(name, profile: profile)
                        }
                    }
                    .padding(.vertical, 2)
                }
            }

            TextField("显示名称", text: profile.name)

            // 测试连接：内嵌转圈指示器 + 结果就近显示（B3 探针结果不离按钮太远）
            HStack {
                Button {
                    Task { await testConnection(for: profile.wrappedValue) }
                } label: {
                    HStack(spacing: 8) {
                        if testingConnection {
                            ProgressView()
                                .controlSize(.small)
                        }
                        Text(testingConnection ? "测试中…" : "测试连接")
                            .font(.body.weight(.medium))
                    }
                }
                .disabled(testingConnection)

                if testingConnection {
                    Text("正在请求模型目录…")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            if let probeText {
                StatusNoticeBar(text: probeText, tone: probeTone)
            }
        } header: {
            Text("连接")
        } footer: {
            Text("测试连接会用当前 Base URL 与 API Key 拉取模型目录验证连通性；自签 HTTPS 仅对内网地址生效。")
        }
        .onChange(of: profile.wrappedValue.baseUrl) { _ in
            probeText = nil
        }
    }

    private func modelSection(profile: Binding<AiProfile>) -> some View {
        Section {
            HStack {
                Text("模型目录")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Spacer()
                Button(fetchingCatalog ? "获取中…" : "获取模型列表") {
                    Task { await fetchCatalog(for: profile.wrappedValue) }
                }
                .font(.caption)
                .disabled(fetchingCatalog)
            }

            if let catalogError {
                Text(catalogError)
                    .font(.caption2)
                    .foregroundStyle(.red)
            }
            if catalog.isEmpty {
                // 有报错时只留上面那行红字，避免两句几乎一样的话叠在一起。
                if catalogError == nil {
                    Text(
                        catalogKeyAvailable(for: profile.wrappedValue)
                            ? "还没获取模型；目录外 ID 仍可直接填写。"
                            : "还没获取模型；先在下方填写 API Key，再点「获取模型列表」。"
                    )
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                }
            } else {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(catalog, id: \.self) { model in
                            let active = profile.wrappedValue.models.contains { $0.modelId == model }
                            Button(model) {
                                pickCatalogModel(model, in: profile)
                            }
                            .font(.caption2)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 5)
                            .background(
                                active
                                    ? Color.accentColor
                                    : Color.secondary.opacity(0.12)
                            )
                            .foregroundStyle(active ? Color.white : Color.primary)
                            .clipShape(Capsule())
                        }
                    }
                    .padding(.vertical, 2)
                }
            }

            ForEach(profile.wrappedValue.models) { entry in
                modelRow(entry, profile: profile)
            }

            Button {
                appendModel(to: profile)
            } label: {
                Label("新建模型", systemImage: "plus")
            }

            Button {
                addProvider()
            } label: {
                Label("添加模型提供商", systemImage: "plus.circle")
                    .font(.callout)
                    .foregroundStyle(Color.accentColor)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .strokeBorder(
                                style: StrokeStyle(lineWidth: 1, dash: [6, 6])
                            )
                            .foregroundStyle(Color.secondary.opacity(0.35))
                    )
            }
            .buttonStyle(.plain)
            .padding(.vertical, 2)
        } header: {
            Text("模型")
        } footer: {
            Text("一个提供商下可保存多个模型；高亮的是当前使用的模型。目录拉到模型后会自动填入列表。")
        }
    }

    private func presetChip(_ name: String, profile: Binding<AiProfile>) -> some View {
        let selected = profile.wrappedValue.preset == name
        return Button {
            applyPreset(name, to: profile)
        } label: {
            Text(AiBridge.shared.presetLabel(name: name))
                .font(.caption)
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(selected ? Color.accentColor : Color.secondary.opacity(0.12))
                .foregroundStyle(selected ? Color.white : Color.primary)
                .clipShape(Capsule())
        }
        .buttonStyle(.plain)
    }

    /// 两行结构对齐 miuix 最新版：第一行「≡ + 模型 ID + 删除」，第二行缩进填显示名称。
    private func modelRow(_ entry: AiModelEntry, profile: Binding<AiProfile>) -> some View {
        let selected = profile.wrappedValue.selectedModelId == entry.id
        return VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 6) {
                Text("≡")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .accessibilityHidden(true)
                TextField("模型 ID", text: modelIdBinding(entry.id, profile: profile))
                    .font(.callout.monospaced())
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                Button {
                    removeModel(entry.id, from: profile)
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(.secondary)
                        .frame(width: 32, height: 32)
                        .contentShape(Circle())
                }
                .buttonStyle(.borderless)
                .accessibilityLabel("删除模型")
            }
            HStack(spacing: 0) {
                Spacer()
                    .frame(width: 24)
                TextField("显示名称（可选）", text: displayNameBinding(entry.id, profile: profile))
                    .font(.caption)
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
        .background(
            selected
                ? Color.accentColor.opacity(0.08)
                : Color.secondary.opacity(0.06)
        )
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        .contentShape(Rectangle())
        // 用 simultaneousGesture 而不是 onTapGesture：避免抢走 TextField 的点击焦点。
        .simultaneousGesture(
            TapGesture().onEnded {
                // 删除按钮也会触发这个手势；条目已不在列表时不要再回写选中项。
                guard profile.wrappedValue.models.contains(where: { $0.id == entry.id }) else { return }
                profile.wrappedValue.selectedModelId = entry.id
            }
        )
    }

    // MARK: - API Key

    private func apiKeySection(profile: AiProfile) -> some View {
        Section {
            HStack {
                if showKey {
                    TextField("API Key", text: $keyDraft)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                } else {
                    SecureField("API Key", text: $keyDraft)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                }
                Button {
                    showKey.toggle()
                } label: {
                    Image(systemName: showKey ? "eye.slash" : "eye")
                }
                .buttonStyle(.borderless)
            }
            Button("保存 Key") {
                store.saveApiKey(keyDraft, for: profile.id)
                keyDraft = ""
                notice = "API Key 已保存"
                errorMessage = nil
            }
            .disabled(keyDraft.trimmingCharacters(in: .whitespaces).isEmpty)
            if store.keyExists(for: profile.id) {
                Button("清除 Key", role: .destructive) {
                    store.clearApiKey(for: profile.id)
                    notice = "API Key 已清除"
                }
            }
        } header: {
            Text("API Key")
        } footer: {
            if let masked = store.maskedApiKey(for: profile.id) {
                Text("已保存：\(masked)。每个提供商使用独立的钥匙串槽位，不同步 iCloud、不进 iTunes 备份。")
            } else {
                Text("当前提供商还没有保存 Key。Key 只在本机钥匙串加密保存，不写入日志。")
            }
        }
    }

    // MARK: - 生成参数

    private var generationSection: some View {
        Section {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text("温度")
                    Spacer()
                    Text(String(format: "%.2f", draft?.temperature ?? 0.6))
                        .foregroundStyle(.secondary)
                }
                Slider(
                    value: Binding(
                        get: { draft?.temperature ?? 0.6 },
                        set: { draft?.temperature = $0 }
                    ),
                    in: 0...2,
                    step: 0.1
                )
            }
            Stepper(
                "最大输出 \(draft?.maxOutputTokens ?? 8192) tokens",
                value: Binding(
                    get: { draft?.maxOutputTokens ?? 8192 },
                    set: { draft?.maxOutputTokens = $0 }
                ),
                in: 256...65536,
                step: 256
            )
            Picker("推理等级", selection: Binding(
                get: { store.global.reasoningEffort },
                set: { value in store.updateGlobal { $0.reasoningEffort = value } }
            )) {
                ForEach(reasoningEfforts, id: \.name) { effort in
                    Text(effort.label).tag(effort.name)
                }
            }
            Stepper(
                "工具往返上限 \(store.global.maxToolRounds) 次",
                value: Binding(
                    get: { store.global.maxToolRounds },
                    set: { value in store.updateGlobal { $0.maxToolRounds = value } }
                ),
                in: 1...8
            )
            Toggle("信任自签 HTTPS（仅内网）", isOn: Binding(
                get: { store.global.allowSelfSigned },
                set: { value in store.updateGlobal { $0.allowSelfSigned = value } }
            ))
        } header: {
            Text("生成参数")
        } footer: {
            Text("温度与最大输出随提供商配置保存；推理等级、工具往返与自签开关为全局设置。" +
                 "推理会占用输出额度，HIGH 档会自动抬高请求上限；" +
                 "「信任自签」只对内网地址（192.168 / 10. / .local 等）生效，公网仍走系统证书校验。")
        }
    }

    /// 推理等级选项（名称与展示标签都来自内核，与 Android 同源）。
    private var reasoningEfforts: [(name: String, label: String)] {
        AiBridge.shared.reasoningEffortNames()
            .split(separator: ",")
            .map { name in
                let key = String(name)
                return (key, AiBridge.shared.reasoningEffortLabel(name: key))
            }
    }

    // MARK: - 系统提示词

    private var promptSection: some View {
        Section {
            Button {
                promptDraft = store.global.systemPrompt
                showPromptEditor = true
            } label: {
                LabeledContent("系统提示词") {
                    Text(store.global.systemPrompt.isEmpty ? "默认" : "自定义")
                        .foregroundStyle(.secondary)
                }
            }
        } footer: {
            Text("留空使用内置提示词（已写明可调用的工具与「不要编造数据」的要求）。")
        }
    }

    // MARK: - 工具

    private var toolsSection: some View {
        Section {
            ForEach(tools) { tool in
                Toggle(isOn: Binding(
                    get: { !store.global.disabledTools.contains(tool.name) },
                    set: { enabled in
                        store.updateGlobal { global in
                            if enabled {
                                global.disabledTools.remove(tool.name)
                            } else {
                                global.disabledTools.insert(tool.name)
                            }
                        }
                    }
                )) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(tool.title)
                        Text(tool.name + (tool.risk == "SIDE_EFFECT" ? " · 会改本地状态" : ""))
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            Toggle("副作用工具执行前确认", isOn: Binding(
                get: { store.global.confirmSideEffects },
                set: { value in store.updateGlobal { $0.confirmSideEffects = value } }
            ))
        } header: {
            Text("工具")
        } footer: {
            Text("关掉的工具不会出现在请求里，模型完全看不到，也就不会调用。")
        }
    }

    // MARK: - 局域网 MCP 服务

    /// 局域网 MCP（对齐 miuix `220ab7a`）：本机起 JSON-RPC over HTTP 服务，
    /// 让同一局域网内的其它设备调用 HamKit 的只读 AI 工具。
    private var mcpSection: some View {
        Section {
            Toggle("启用局域网 MCP 服务", isOn: Binding(
                get: { McpSettingsStore.shared.enabled },
                set: { enabled in
                    let running = McpController.shared.setEnabled(enabled)
                    mcpRunning = McpController.shared.isRunning
                    mcpError = enabled && !running ? "启动失败：端口可能被占用" : nil
                    refreshMcpUI()
                }
            ))
            HStack {
                Text("端口")
                Spacer()
                TextField("8765", text: $mcpPortDraft)
                    .keyboardType(.numberPad)
                    .multilineTextAlignment(.trailing)
                    .frame(width: 90)
                    .onSubmit { applyMcpPort() }
            }
            LabeledContent("访问令牌") {
                Text(mcpToken)
                    .font(.caption.monospaced())
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .truncationMode(.middle)
                    .textSelection(.enabled)
            }
            Button("重新生成令牌") {
                // A9 整改（自 miuix 41e14c6 移植）：重置是危险动作，旧 Token 立即
                // 失效，已连接的客户端会全部掉线，先加确认弹窗。
                showTokenResetConfirm = true
            }
            if !mcpAddress.isEmpty {
                LabeledContent("本机地址") {
                    Text(mcpAddress)
                        .font(.caption.monospaced())
                        .foregroundStyle(.secondary)
                        .textSelection(.enabled)
                }
            }
            if mcpRunning {
                Label("服务运行中（App 退到后台会暂停）", systemImage: "checkmark.circle")
                    .font(.caption)
                    .foregroundStyle(.green)
            }
            if let mcpError {
                Text(mcpError)
                    .font(.caption)
                    .foregroundStyle(.red)
            }
        } header: {
            Text("局域网 MCP 服务")
        } footer: {
            Text("局域网内其它设备可用 MCP 客户端连接 http://本机IP:端口/mcp，" +
                 "以 Bearer Token 鉴权，只开放只读工具（查卫星 / 定位 / FT8 / APRS / QSO）。" +
                 "写工具与导航不开放，令牌泄露请立即重新生成。")
        }
    }

    @State private var mcpPortDraft = ""
    @State private var mcpToken = ""
    @State private var mcpAddress = ""
    @State private var mcpRunning = false
    @State private var mcpError: String?

    private func applyMcpPort() {
        guard let port = Int(mcpPortDraft), (1024...65535).contains(port) else {
            mcpError = "端口需在 1024-65535 之间"
            return
        }
        let running = McpController.shared.setPort(port)
        mcpRunning = McpController.shared.isRunning
        mcpError = McpSettingsStore.shared.enabled && !running ? "端口被占用，请换一个" : nil
        refreshMcpAddress()
    }

    private func refreshMcpAddress() {
        let port = McpSettingsStore.shared.port
        let ip = McpController.shared.wifiIPv4Address()
        mcpAddress = ip.map { "http://\($0):\(port)/mcp" } ?? ""
    }

    private func loadMcpState() {
        mcpPortDraft = String(McpSettingsStore.shared.port)
        mcpToken = McpSettingsStore.shared.ensureToken()
        mcpRunning = McpController.shared.isRunning
        mcpError = nil
        refreshMcpAddress()
        // 开关开着但服务没跑（例如刚从后台恢复），尝试拉起
        if McpSettingsStore.shared.enabled {
            _ = McpController.shared.maybeStart()
            mcpRunning = McpController.shared.isRunning
        }
    }

    private func refreshMcpUI() {
        refreshMcpAddress()
    }

    // MARK: - 历史

    private var historySection: some View {
        Section("历史") {
            Toggle("保存对话历史", isOn: Binding(
                get: { store.global.saveHistory },
                set: { value in store.updateGlobal { $0.saveHistory = value } }
            ))
            Button("清除所有对话", role: .destructive) {
                showClearAll = true
            }
        }
    }

    // MARK: - 保存

    /// 统一保存提供商配置（连接参数 / 模型列表 / 选中项 / 生成参数）。
    /// 全局项（提示词、工具、历史）在各自开关处即时保存。
    private var saveSection: some View {
        Section {
            Button {
                saveDraft()
            } label: {
                Text("保存设置")
                    .font(.body.weight(.semibold))
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            Button("取消修改") { loadDraft() }
                .frame(maxWidth: .infinity)

            if let notice {
                Text(notice)
                    .font(.caption)
                    .foregroundStyle(.green)
            }
            if let errorMessage {
                Text(errorMessage)
                    .font(.caption)
                    .foregroundStyle(.red)
            }
        } footer: {
            Text("保存当前提供商的连接参数、模型列表与生成参数；系统提示词、工具与历史为即时保存。")
        }
    }

    // MARK: - 草稿与操作

    private var draftBinding: Binding<AiProfile>? {
        guard draft != nil else { return nil }
        return Binding(
            get: { self.draft ?? AiProfile.fallback },
            set: { self.draft = $0 }
        )
    }

    private func loadDraft() {
        let profile = store.activeProfile
        draft = profile
        customApi = profile.preset == "CUSTOM"
        keyDraft = ""
        showKey = false
        catalog = []
        catalogError = nil
        notice = nil
        errorMessage = nil
        probeText = nil
        probeTone = .info
    }

    private func saveDraft() {
        guard var value = draft else { return }
        value = value.normalized()
        guard !value.baseUrl.isEmpty else {
            errorMessage = "Base URL 不能为空"
            return
        }
        guard !value.models.isEmpty else {
            errorMessage = "至少填写一个模型 ID"
            return
        }
        guard let url = URL(string: value.baseUrl),
              let scheme = url.scheme?.lowercased(),
              (scheme == "https" || scheme == "http"),
              url.host?.isEmpty == false else {
            errorMessage = "Base URL 格式不正确（需要 http/https）"
            return
        }
        draft = value
        _ = store.updateProfile(value)
        catalog = []
        catalogError = nil
        notice = "设置已保存"
        errorMessage = nil
    }

    private func persistDraftIfValid() {
        guard let value = draft, !value.models.isEmpty, !value.baseUrl.isEmpty else { return }
        _ = store.updateProfile(value)
    }

    private func addProvider() {
        persistDraftIfValid()
        let profile = store.addProfile()
        draft = profile
        customApi = profile.preset == "CUSTOM"
        keyDraft = ""
        catalog = []
        catalogError = nil
        notice = "已新建「\(profile.name)」，请填写 Key"
        errorMessage = nil
    }

    private func applyPreset(_ name: String, to profile: Binding<AiProfile>) {
        var value = profile.wrappedValue
        value.preset = name
        value.protocolName = AiBridge.shared.presetProtocol(name: name)
        let base = AiBridge.shared.presetBaseUrl(name: name)
        if !base.isEmpty { value.baseUrl = base }
        if value.models.isEmpty {
            let model = AiBridge.shared.presetDefaultModel(name: name)
            if !model.isEmpty {
                value.models = [AiModelEntry(id: "m1", modelId: model)]
                value.selectedModelId = "m1"
            }
        }
        profile.wrappedValue = value
        catalog = []
        catalogError = nil
    }

    private func appendModel(to profile: Binding<AiProfile>) {
        var value = profile.wrappedValue
        let entry = AiModelEntry(id: "m_" + Self.shortId(), modelId: "", displayName: nil)
        value.models.append(entry)
        value.selectedModelId = entry.id
        profile.wrappedValue = value
        notice = nil
        errorMessage = nil
    }

    /// 点模型目录 chip：已存在就选中；当前行还是空 ID 就直接填入；否则新增一行。
    ///
    /// 与 miuix 最新版的差异：上游会覆盖当前行；iOS 这边保留多模型列表语义，
    /// 只有空行才复用，避免误改已经配置好的模型。
    private func pickCatalogModel(_ modelId: String, in profile: Binding<AiProfile>) {
        var value = profile.wrappedValue
        if let existing = value.models.first(where: { $0.modelId == modelId }) {
            value.selectedModelId = existing.id
        } else if let selectedId = value.selectedModelId,
                  let index = value.models.firstIndex(where: { $0.id == selectedId }),
                  value.models[index].modelId.isEmpty {
            value.models[index].modelId = modelId
        } else {
            let entry = AiModelEntry(id: "m_" + Self.shortId(), modelId: modelId, displayName: nil)
            value.models.append(entry)
            value.selectedModelId = entry.id
        }
        profile.wrappedValue = value
        errorMessage = nil
    }

    private func removeModel(_ entryId: String, from profile: Binding<AiProfile>) {
        var value = profile.wrappedValue
        guard value.models.count > 1 else {
            errorMessage = "至少保留一个模型"
            return
        }
        value.models.removeAll { $0.id == entryId }
        if value.selectedModelId == entryId {
            value.selectedModelId = value.models.first?.id
        }
        profile.wrappedValue = value
        errorMessage = nil
    }

    private func modelIdBinding(_ entryId: String, profile: Binding<AiProfile>) -> Binding<String> {
        Binding(
            get: { profile.wrappedValue.models.first { $0.id == entryId }?.modelId ?? "" },
            set: { newValue in
                var value = profile.wrappedValue
                guard let index = value.models.firstIndex(where: { $0.id == entryId }) else { return }
                value.models[index].modelId = newValue
                profile.wrappedValue = value
            }
        )
    }

    private func displayNameBinding(_ entryId: String, profile: Binding<AiProfile>) -> Binding<String> {
        Binding(
            get: { profile.wrappedValue.models.first { $0.id == entryId }?.displayName ?? "" },
            set: { newValue in
                var value = profile.wrappedValue
                guard let index = value.models.firstIndex(where: { $0.id == entryId }) else { return }
                let trimmed = newValue.trimmingCharacters(in: .whitespacesAndNewlines)
                value.models[index].displayName = trimmed.isEmpty ? nil : newValue
                profile.wrappedValue = value
            }
        )
    }

    /// 当前表单里已经有可用的 Key（刚粘贴但还没点「保存 Key」也算）。
    ///
    /// 之前这里只认钥匙串：新建提供商后 Key 槽位是空的，点「获取模型列表」
    /// 会在最底部留一行谁也看不见的提示，看起来就像按钮没反应。
    private func catalogKeyAvailable(for profile: AiProfile) -> Bool {
        !keyDraft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            || store.keyExists(for: profile.id)
    }

    @MainActor
    private func testConnection(for profile: AiProfile) async {
        guard !testingConnection else { return }
        let typedKey = keyDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        let key = typedKey.isEmpty ? store.apiKey(for: profile.id) : typedKey
        guard !key.isEmpty else {
            probeTone = .warning
            probeText = "请先在下方「API Key」填写 Key（或保存后再测试）。"
            return
        }
        testingConnection = true
        probeText = nil
        do {
            let models = try await AiModelCatalog.fetch(
                profile: profile,
                apiKey: key,
                allowSelfSigned: store.global.allowSelfSigned
            )
            probeTone = .success
            probeText = "连接成功，服务商返回 \(models.count) 个可用模型。若要用它们对话，请到下方「模型目录」点「获取模型列表」填入。"
        } catch {
            probeTone = .error
            probeText = "连接失败：\(error.localizedDescription)"
        }
        testingConnection = false
    }

    @MainActor
    private func fetchCatalog(for profile: AiProfile) async {
        if fetchingCatalog { return }

        // 优先用输入框里的 Key：用户「粘贴 Key → 点获取」就够，不必先保存；
        // 输入框为空时再回落到钥匙串里已保存的那把。
        let typedKey = keyDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        let key = typedKey.isEmpty ? store.apiKey(for: profile.id) : typedKey
        guard !key.isEmpty else {
            catalogError = "请先在下方「API Key」里填写 Key，再获取模型列表。"
            return
        }

        fetchingCatalog = true
        catalogError = nil
        errorMessage = nil
        do {
            catalog = try await AiModelCatalog.fetch(
                profile: profile,
                apiKey: key,
                allowSelfSigned: store.global.allowSelfSigned
            )
            // 与 miuix 一致：获取成功后自动填充模型列表（保留已有行，缺的补上）
            autoFillModels(from: catalog)
        } catch {
            catalogError = error.localizedDescription
        }
        fetchingCatalog = false
    }

    /// 获取目录成功后自动填充：已有行按目录顺序重排/补齐，保留显示名称与选中项。
    ///
    /// 与 miuix `9cc0b59` 对齐——之前只把目录当「可点的 chips」，用户还得逐个手动添加；
    /// 现在拉到列表就直接落进模型行，目录外自定义的模型仍保留在末尾。
    private func autoFillModels(from catalog: [String]) {
        guard var value = draft, !catalog.isEmpty else { return }
        var usedEmptySlot = false
        var entries: [AiModelEntry] = []
        for modelId in catalog {
            // 目录里第一个命中已有空行的，复用那一行（避免留下一个空模型行）
            if !usedEmptySlot,
               let index = value.models.firstIndex(where: { $0.modelId.isEmpty }),
               !entries.contains(where: { $0.modelId == modelId }) {
                entries.append(
                    AiModelEntry(
                        id: value.models[index].id,
                        modelId: modelId,
                        displayName: value.models[index].displayName
                    )
                )
                usedEmptySlot = true
                continue
            }
            if let existing = value.models.first(where: { $0.modelId == modelId }) {
                entries.append(existing)
            } else {
                entries.append(AiModelEntry(id: "m_" + Self.shortId(), modelId: modelId, displayName: nil))
            }
        }
        // 目录外的自定义模型排在最后
        entries += value.models.filter { entry in
            !entry.modelId.isEmpty && !catalog.contains(entry.modelId)
        }
        if let selected = value.selectedModelId, entries.contains(where: { $0.id == selected }) {
            value.selectedModelId = selected
        } else {
            value.selectedModelId = entries.first?.id
        }
        value.models = entries
        draft = value
        notice = "已自动填充 \(catalog.count) 个模型，记得点右上角「保存」。"
    }

    private static func shortId() -> String {
        String(UUID().uuidString.replacingOccurrences(of: "-", with: "").prefix(8)).lowercased()
    }
}

// MARK: - 提供商切换

/// 提供商列表：切换、新建、删除（至少保留一个）。
struct AiProfilePickerView: View {

    @ObservedObject var store: AiSettingsStore
    /// 选中某个提供商（父页会先保存当前草稿再切换）。
    let onSelect: (String) -> Void
    /// 新建提供商（父页会先保存当前草稿）。
    let onAdd: () -> Void
    /// 删掉的是当前提供商时通知父页重新载入草稿。
    let onDeletedActive: () -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var errorMessage: String?

    var body: some View {
        List {
            Section {
                ForEach(store.profiles) { profile in
                    Button {
                        withAnimation(.spring(response: 0.32, dampingFraction: 0.78)) {
                            onSelect(profile.id)
                        }
                        dismiss()
                    } label: {
                        HStack(spacing: 12) {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(profile.name)
                                    .font(.body.weight(.medium))
                                    .foregroundStyle(.primary)
                                Text(
                                    "\(profile.protocolLabel) · " +
                                        (profile.currentModelId.isEmpty ? "未配置模型" : profile.currentModelId)
                                )
                                .font(.caption)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                            }
                            Spacer()
                            if profile.id == store.activeProfileId {
                                Text("当前")
                                    .font(.caption2.weight(.medium))
                                    .foregroundStyle(MiuixTheme.primary)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(MiuixTheme.primary.opacity(0.12))
                                    .clipShape(Capsule())
                            }
                            Image(systemName: "chevron.right")
                                .font(.caption)
                                .foregroundStyle(MiuixTheme.textTertiary)
                        }
                        .padding(14)
                        .background(MiuixTheme.cardElevated.opacity(0.55))
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        // 选中项用主色描边与阴影区分层次（上游 1771fe98：提供商弹窗卡片层次与灵动弹效）
                        .overlay(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .strokeBorder(
                                    profile.id == store.activeProfileId ? MiuixTheme.primary.opacity(0.6) : Color.clear,
                                    lineWidth: 1.5
                                )
                        )
                        .shadow(color: Color.black.opacity(0.06), radius: 6, x: 0, y: 2)
                    }
                    .buttonStyle(.plain)
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets(top: 5, leading: 12, bottom: 5, trailing: 12))
                    .listRowSeparator(.hidden)
                }
                .onDelete { offsets in
                    guard let index = offsets.first,
                          store.profiles.indices.contains(index) else { return }
                    let profile = store.profiles[index]
                    let wasActive = profile.id == store.activeProfileId
                    if !store.deleteProfile(profile.id) {
                        errorMessage = "至少保留一个模型提供商"
                    } else if wasActive {
                        onDeletedActive()
                        dismiss()
                    }
                }
            } footer: {
                Text("切换只影响连接参数；系统提示词、工具与历史为全局设置。")
            }

            Section {
                Button {
                    onAdd()
                    dismiss()
                } label: {
                    Label("新建模型提供商", systemImage: "plus")
                }
            }
        }
        .navigationTitle("模型")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("关闭") { dismiss() }
            }
            ToolbarItem(placement: .navigationBarTrailing) {
                EditButton()
            }
        }
        .alert(
            "提示",
            isPresented: Binding(
                get: { errorMessage != nil },
                set: { if !$0 { errorMessage = nil } }
            )
        ) {
            Button("好") { errorMessage = nil }
        } message: {
            Text(errorMessage ?? "")
        }
    }
}
