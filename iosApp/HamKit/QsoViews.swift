import SwiftUI
import UIKit
import Shared

/// QSO 日志列表：对应 Android `QsoLogScreen`（Miuix 版与 Material 版同一套行为）。
///
/// 已对齐上游 `475e47bc` / `bdc215fc` 的交互：
/// - 呼号必填与格式校验、频率范围校验 + 频段偏差软提示（见 `QsoEditView`）；
/// - 呼号前缀 / 精确两种匹配、自定义日期区间筛选；
/// - 删除改为一步执行 + 10 秒撤销（`DeletedRecordBuffer`），列表滑动删除也不再弹二次确认；
/// - 长按进入多选：全选 / 取消全选、导出所选、批量删除（同样支持 10 秒撤销）；
/// - 导出前展示当前筛选条件与条数对比（筛选 N / 全部 M），支持导出筛选结果或全部。
struct QsoLogListView: View {

    @ObservedObject var store = QsoStore.shared

    @State private var editing: QsoEntry?
    @State private var showingNew = false
    @State private var exportURL: URL?
    @State private var exportError: String?

    // 筛选
    @State private var filter = QsoFilter()
    @State private var customStart = Date()
    @State private var customEnd = Date()

    // 多选
    @State private var selectionMode = false
    @State private var selectedIDs: Set<UUID> = []

    // 删除撤销（Snackbar 等价：底部浮条）
    @State private var undoMessage: String?
    @State private var undoBatchSeq: Int = 0
    @State private var hiddenPendingIDs: Set<UUID> = []
    @State private var deleteBuffer: DeletedRecordBuffer?

    // 导出确认弹窗
    @State private var showExportDialog = false
    @State private var showExportSelectedDialog = false
    @State private var exportScopeChosen: [QsoEntry] = []

    private static let allBands: [String] = [
        "160m", "80m", "60m", "40m", "30m", "20m", "17m", "15m", "12m", "10m", "6m", "2m",
    ]

    var body: some View {
        ZStack(alignment: .bottom) {
            List {
                if !selectionMode {
                    Section {
                        DisclosureGroup("筛选（已选 \(visibleRecords.count) / 共 \(store.entries.count) 条）") {
                            VStack(alignment: .leading, spacing: 10) {
                                HStack(spacing: 8) {
                                    Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
                                    TextField("按呼号筛选", text: $filter.callsign)
                                        .textInputAutocapitalization(.characters)
                                        .autocorrectionDisabled()
                                    if !filter.callsign.isEmpty {
                                        Button {
                                            filter.callsign = ""
                                        } label: {
                                            Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                                        }
                                        .buttonStyle(.borderless)
                                    }
                                }
                                Picker("匹配方式", selection: $filter.matchMode) {
                                    ForEach(QsoCallsignMatchMode.allCases) { mode in
                                        Text(mode.label).tag(mode)
                                    }
                                }
                                .pickerStyle(.segmented)

                                Picker("频段", selection: Binding(
                                    get: { filter.bandName ?? "" },
                                    set: { filter.bandName = $0.isEmpty ? nil : $0 }
                                )) {
                                    Text("全部频段").tag("")
                                    ForEach(Self.allBands, id: \.self) { band in
                                        Text(band).tag(band)
                                    }
                                }

                                Picker("时间范围", selection: $filter.timeRange) {
                                    ForEach(QsoTimeRange.allCases) { range in
                                        Text(range.label).tag(range)
                                    }
                                }
                                if filter.timeRange == .custom {
                                    DatePicker("开始", selection: $customStart, displayedComponents: .date)
                                    DatePicker("结束", selection: $customEnd, displayedComponents: .date)
                                }

                                if filter.isActive {
                                    HStack {
                                        Button("清除筛选") { filter = QsoFilter() }
                                            .font(.caption)
                                        Spacer()
                                    }
                                }
                            }
                            .padding(.vertical, 4)
                        }
                    }
                }

                if visibleRecords.isEmpty {
                    Section {
                        Text(store.entries.isEmpty
                             ? "还没有通联记录；点右上角 + 新增，或等 FT8 自动记入。"
                             : "当前筛选条件下没有记录。")
                            .foregroundStyle(.secondary)
                    }
                } else {
                    Section("记录（\(visibleRecords.count)）") {
                        ForEach(visibleRecords) { entry in
                            rowView(entry)
                        }
                        .onDelete { offsets in
                            let ids = offsets.map { visibleRecords[$0].id }
                            beginDelete(ids: ids)
                        }
                    }
                }

                if !selectionMode {
                    Section("导出") {
                        Button {
                            showExportDialog = true
                        } label: {
                            Label("导出通联日志（ADIF / ADX）", systemImage: "square.and.arrow.up")
                        }
                        .disabled(store.entries.isEmpty)
                    }
                }
            }
            .listStyle(.insetGrouped)

            // 底部：多选操作栏 或 删除撤销条
            if selectionMode {
                selectionBottomBar
            } else if let undoMessage {
                undoBar(undoMessage)
            }
        }
        .navigationTitle(selectionMode ? "已选 \(selectedIDs.count) 项" : "QSO 日志")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if selectionMode {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("取消") { exitSelection() }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(allVisibleSelected ? "取消全选" : "全选") { toggleSelectAll() }
                }
            } else {
                ToolbarItem(placement: .navigationBarTrailing) {
                    HStack(spacing: 14) {
                        Button("选择") { selectionMode = true }
                            .disabled(store.entries.isEmpty)
                        Button {
                            showingNew = true
                        } label: {
                            Image(systemName: "plus")
                        }
                    }
                }
            }
        }
        .onAppear { ensureDeleteBuffer() }
        .onDisappear { flushPendingDeletes() }
        .onChange(of: filter.timeRange) { _ in syncCustomRange() }
        .onChange(of: customStart) { _ in syncCustomRange() }
        .onChange(of: customEnd) { _ in syncCustomRange() }
        .sheet(isPresented: $showingNew) {
            NavigationStack {
                QsoEditView(entry: QsoEntry(
                    callsign: "",
                    grid: "",
                    reportSent: "-99",
                    reportReceived: "-99",
                    bandName: "40m",
                    freqHz: 7_074_000,
                    mode: "FT8",
                    qsoTime: Date(),
                    isComplete: true,
                    operatorCallsign: "",
                    myGrid: "",
                    comment: ""
                ))
            }
        }
        .sheet(item: $editing) { entry in
            NavigationStack {
                QsoEditView(entry: entry)
            }
        }
        .sheet(item: Binding(
            get: { exportURL.map { ExportFile(url: $0) } },
            set: { if $0 == nil { exportURL = nil } }
        )) { file in
            ShareSheet(url: file.url)
        }
        .confirmationDialog(
            "导出范围确认",
            isPresented: $showExportDialog,
            titleVisibility: .visible
        ) {
            Button("导出当前筛选结果（\(filteredRecords.count) 条）ADIF") {
                export(format: "adi", entries: filteredRecords)
            }
            Button("导出当前筛选结果（\(filteredRecords.count) 条）ADX") {
                export(format: "xml", entries: filteredRecords)
            }
            Button("导出全部（\(store.entries.count) 条）ADIF") {
                export(format: "adi", entries: store.entries)
            }
            Button("导出全部（\(store.entries.count) 条）ADX") {
                export(format: "xml", entries: store.entries)
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("\(filter.summaryText)\n当前筛选 \(filteredRecords.count) 条，全部共 \(store.entries.count) 条。")
        }
        .confirmationDialog(
            "导出所选",
            isPresented: $showExportSelectedDialog,
            titleVisibility: .visible
        ) {
            Button("导出所选 \(exportScopeChosen.count) 条 ADIF") {
                export(format: "adi", entries: exportScopeChosen)
            }
            Button("导出所选 \(exportScopeChosen.count) 条 ADX") {
                export(format: "xml", entries: exportScopeChosen)
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("只导出本次选中的 \(exportScopeChosen.count) 条通联记录（全部共 \(store.entries.count) 条）。")
        }
    }

    // MARK: - 列表行与多选

    private var filteredRecords: [QsoEntry] {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        return store.entries.filter { filter.matches($0, nowMs: nowMs) }
    }

    private var visibleRecords: [QsoEntry] {
        filteredRecords.filter { !hiddenPendingIDs.contains($0.id) }
    }

    private var allVisibleSelected: Bool {
        !visibleRecords.isEmpty && visibleRecords.allSatisfy { selectedIDs.contains($0.id) }
    }

    private func rowView(_ entry: QsoEntry) -> some View {
        Button {
            if selectionMode {
                toggleSelection(entry.id)
            } else {
                editing = entry
            }
        } label: {
            HStack(spacing: 10) {
                if selectionMode {
                    Image(systemName: selectedIDs.contains(entry.id) ? "checkmark.circle.fill" : "circle")
                        .font(.title3)
                        .foregroundStyle(selectedIDs.contains(entry.id) ? MiuixTheme.primary : MiuixTheme.textTertiary)
                }
                VStack(alignment: .leading, spacing: 4) {
                    HStack {
                        Text(entry.callsign).font(.headline).foregroundStyle(.primary)
                        Spacer()
                        Text(entry.bandName)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        if entry.isComplete {
                            Image(systemName: "checkmark.seal.fill")
                                .font(.caption)
                                .foregroundStyle(MiuixTheme.successIcon)
                        }
                    }
                    HStack(spacing: 10) {
                        Text(Self.dateFormatter.string(from: entry.qsoTime))
                        Text(entry.mode)
                        if !entry.grid.isEmpty { Text(entry.grid) }
                        Spacer()
                        Text(Self.freqText(entry.freqHz))
                    }
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(.secondary)
                }
            }
        }
        .buttonStyle(.plain)
        // 长按进入多选并选中该行（上游 bdc215fc）
        .onLongPressGesture(minimumDuration: 0.45) {
            if !selectionMode {
                selectionMode = true
            }
            toggleSelection(entry.id)
        }
    }

    private var selectionBottomBar: some View {
        VStack(spacing: 8) {
            if let exportError {
                Text(exportError).font(.caption2).foregroundStyle(MiuixTheme.danger)
            }
            HStack(spacing: 12) {
                Button {
                    exportSelected()
                } label: {
                    Label("导出所选（\(selectedIDs.count)）", systemImage: "square.and.arrow.up")
                        .font(.subheadline.weight(.medium))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(MiuixTheme.primary.opacity(0.12))
                        .foregroundStyle(MiuixTheme.primary)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                .disabled(selectedIDs.isEmpty)

                Button {
                    beginDelete(ids: Array(selectedIDs))
                    exitSelection()
                } label: {
                    Label("删除所选（\(selectedIDs.count)）", systemImage: "trash")
                        .font(.subheadline.weight(.medium))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(MiuixTheme.danger.opacity(0.12))
                        .foregroundStyle(MiuixTheme.danger)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                .disabled(selectedIDs.isEmpty)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(MiuixTheme.card)
    }

    private func undoBar(_ message: String) -> some View {
        HStack {
            Text(message)
                .font(.subheadline)
                .foregroundStyle(.white)
                .lineLimit(2)
            Spacer()
            Button("撤销") { undoLastDelete() }
                .foregroundStyle(.yellow)
                .font(.subheadline.weight(.semibold))
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(Color.black.opacity(0.82))
        .clipShape(Capsule())
        .padding(.horizontal, 16)
        .padding(.bottom, 10)
        .transition(.move(edge: .bottom).combined(with: .opacity))
    }

    private func toggleSelection(_ id: UUID) {
        if selectedIDs.contains(id) {
            selectedIDs.remove(id)
        } else {
            selectedIDs.insert(id)
        }
    }

    private func toggleSelectAll() {
        if allVisibleSelected {
            selectedIDs.removeAll()
        } else {
            selectedIDs = Set(visibleRecords.map { $0.id })
        }
    }

    private func exitSelection() {
        selectionMode = false
        selectedIDs.removeAll()
    }

    // MARK: - 删除 / 撤销（10 秒缓冲，到期真正落库）

    private func ensureDeleteBuffer() {
        guard deleteBuffer == nil else { return }
        deleteBuffer = DeletedRecordBuffer(onExpire: { records in
            // 超时：真正从 QSO.json 落库删除
            let ids = Set(records.map { $0.id })
            DispatchQueue.main.async {
                self.store.delete(ids: ids)
                self.hiddenPendingIDs.subtract(ids)
                if self.undoBatchSeq == 0 { self.undoMessage = nil }
            }
        })
    }

    private func beginDelete(ids: [UUID]) {
        ensureDeleteBuffer()
        let target = store.entries.filter { ids.contains($0.id) }
        guard !target.isEmpty else { return }

        // 界面立即隐藏，10 秒内可撤销（撤销只是取消缓冲、解除隐藏，无需重新写库）。
        hiddenPendingIDs.formUnion(ids)
        let label = target.count == 1
            ? "已删除 \(target[0].callsign)"
            : "已删除 \(target.count) 条记录"
        undoBatchSeq = deleteBuffer?.buffer(target) ?? 0
        withAnimation { undoMessage = label }
    }

    private func undoLastDelete() {
        if let records = deleteBuffer?.restore(seq: undoBatchSeq) ?? deleteBuffer?.restoreLast() {
            hiddenPendingIDs.subtract(records.map { $0.id })
        }
        withAnimation { undoMessage = nil }
    }

    /// 页面离开时：仍在缓冲里的删除立即落库，避免「以为删了又回来」。
    private func flushPendingDeletes() {
        guard !hiddenPendingIDs.isEmpty else { return }
        store.delete(ids: hiddenPendingIDs)
        hiddenPendingIDs.removeAll()
        deleteBuffer?.clear()
        undoMessage = nil
    }

    // MARK: - 导出

    private func exportSelected() {
        let chosen = store.entries.filter { selectedIDs.contains($0.id) && !hiddenPendingIDs.contains($0.id) }
        guard !chosen.isEmpty else { return }
        exportScopeChosen = chosen
        showExportSelectedDialog = true
    }

    private func export(format: String, entries: [QsoEntry]) {
        if let url = store.export(format: format, entries: entries) {
            exportURL = url
            exportError = nil
        } else {
            exportError = entries.isEmpty ? "没有可导出的记录" : "导出失败：无法写入临时文件"
        }
    }

    private func syncCustomRange() {
        var startComponents = Calendar.current.dateComponents([.year, .month, .day], from: customStart)
        startComponents.hour = 0
        startComponents.minute = 0
        startComponents.second = 0
        var endComponents = Calendar.current.dateComponents([.year, .month, .day], from: customEnd)
        endComponents.hour = 23
        endComponents.minute = 59
        endComponents.second = 59
        let startDate = Calendar.current.date(from: startComponents) ?? customStart
        let endDate = Calendar.current.date(from: endComponents) ?? customEnd
        let startMs = Int64(startDate.timeIntervalSince1970 * 1000)
        let endMs = Int64(endDate.timeIntervalSince1970 * 1000)
        filter.customRangeMs = (min(startMs, endMs), max(startMs, endMs))
    }

    private static let dateFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM-dd HH:mm"
        return f
    }()

    private static func freqText(_ hz: Int64) -> String {
        String(format: "%.3f MHz", Double(hz) / 1_000_000)
    }
}

/// 新增 / 编辑 QSO（上游 475e47bc：呼号 / 频率必填与格式校验、频段-频率联动、软偏差提示）。
struct QsoEditView: View {

    @State var entry: QsoEntry
    @ObservedObject var store = QsoStore.shared
    @Environment(\.dismiss) private var dismiss

    @State private var callsignError: String?
    @State private var freqError: String?
    @State private var freqDeviationWarning: String?
    @State private var showDeleteConfirm = false

    private let bands: [(String, Int64)] = [
        ("160m", 1_840_000), ("80m", 3_573_000), ("60m", 5_357_000),
        ("40m", 7_074_000), ("30m", 10_136_000), ("20m", 14_074_000),
        ("17m", 18_100_000), ("15m", 21_074_000), ("12m", 24_915_000),
        ("10m", 28_074_000), ("6m", 50_313_000), ("2m", 144_174_000),
    ]

    private var dialFreqHz: Int64? {
        bands.first { $0.0 == entry.bandName }?.1
    }

    private var isExisting: Bool {
        store.entries.contains { $0.id == entry.id }
    }

    var body: some View {
        Form {
            Section("对方") {
                TextField("呼号（必填）", text: $entry.callsign)
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                    .onChange(of: entry.callsign) { value in
                        // 与 Android 输入过滤一致：自动大写、上限 12 字符
                        let upper = value.uppercased()
                        if upper != value { entry.callsign = upper }
                        if entry.callsign.count > QsoValidation.callsignMaxLength {
                            entry.callsign = String(entry.callsign.prefix(QsoValidation.callsignMaxLength))
                        }
                        callsignError = QsoValidation.validateCallsign(entry.callsign)
                    }
                if let callsignError {
                    Text(callsignError).font(.caption).foregroundStyle(MiuixTheme.danger)
                }
                TextField("网格（可选）", text: $entry.grid)
                    .textInputAutocapitalization(.characters)
            }

            Section("报告") {
                TextField("发送（RST）", text: $entry.reportSent)
                TextField("接收（RST）", text: $entry.reportReceived)
            }

            Section("频段") {
                Picker("频段", selection: $entry.bandName) {
                    ForEach(bands, id: \.0) { band in
                        Text(band.0).tag(band.0)
                    }
                }
                .onChange(of: entry.bandName) { name in
                    // 上游「频段一致性修复」：编辑模式改频段时自动联动拨号频率
                    if let match = bands.first(where: { $0.0 == name }) {
                        entry.freqHz = match.1
                    }
                    updateSoftWarnings()
                }
                TextField("频率（Hz）", value: $entry.freqHz, format: .number)
                    .keyboardType(.numberPad)
                    .onChange(of: entry.freqHz) { _ in updateSoftWarnings() }
                if let freqError {
                    Text(freqError).font(.caption).foregroundStyle(MiuixTheme.danger)
                }
                if let freqDeviationWarning {
                    Text(freqDeviationWarning).font(.caption).foregroundStyle(MiuixTheme.warningIcon)
                }
                TextField("模式", text: $entry.mode)
            }

            Section("时间") {
                DatePicker("QSO 时间", selection: $entry.qsoTime)
            }

            Section("本台") {
                TextField("操作员呼号", text: $entry.operatorCallsign)
                TextField("本台网格", text: $entry.myGrid)
                TextField("备注", text: $entry.comment)
            }

            Section {
                Toggle("通联完成", isOn: $entry.isComplete)
            }

            Section {
                Button("保存") {
                    save()
                }
                .disabled(!canSave)
                if isExisting {
                    Button("删除", role: .destructive) {
                        showDeleteConfirm = true
                    }
                }
            }
        }
        .navigationTitle(entry.callsign.isEmpty ? "新增 QSO" : "编辑 QSO")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarLeading) {
                Button("取消") { dismiss() }
            }
        }
        .confirmationDialog(
            "确认删除这条通联记录？",
            isPresented: $showDeleteConfirm,
            titleVisibility: .visible
        ) {
            Button("删除", role: .destructive) {
                store.delete(id: entry.id)
                dismiss()
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("编辑页内删除立即生效，无法撤销。")
        }
        .onAppear { updateSoftWarnings() }
    }

    private var canSave: Bool {
        QsoValidation.validateCallsign(entry.callsign) == nil
            && QsoValidation.validateFrequency(entry.freqHz) == nil
    }

    private func updateSoftWarnings() {
        freqError = QsoValidation.validateFrequency(entry.freqHz)
        if let dial = dialFreqHz, freqError == nil {
            freqDeviationWarning = QsoValidation.isFreqFarFromBand(freqHz: entry.freqHz, bandDialHz: dial)
                ? "频率与 \(entry.bandName) 波段拨号频率偏差超过 20%，请确认频段选择正确"
                : nil
        } else {
            freqDeviationWarning = nil
        }
    }

    private func save() {
        callsignError = QsoValidation.validateCallsign(entry.callsign)
        updateSoftWarnings()
        guard callsignError == nil, freqError == nil else { return }
        store.upsert(entry)
        dismiss()
    }
}

/// 导出文件包装（用于 sheet(item:)）。
private struct ExportFile: Identifiable {
    let url: URL
    var id: String { url.absoluteString }
}

/// UIActivityViewController 包装，用于分享导出的 ADIF/XML。
struct ShareSheet: UIViewControllerRepresentable {
    let url: URL

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: [url], applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
