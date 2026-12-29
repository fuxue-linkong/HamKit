import Foundation
import Combine

// MARK: - 校验器（上游 QsoRecordValidator.kt 的 iOS 等价，475e47bc）

enum QsoValidation {
    static let messagesEmpty = "请输入呼号"
    static let messagesTooLong = "呼号不能超过 12 个字符"
    static let messagesChars = "呼号仅允许字母和数字"
    static let messagesFreq = "请输入有效频率（1-10000 MHz）"

    static let callsignMaxLength = 12
    static let freqMinHz: Int64 = 1_000_000
    static let freqMaxHz: Int64 = 10_000_000_000
    static let bandDeviationThreshold = 0.20

    /// 返回 nil 表示通过，否则为错误文案（字段名 "callsign"）。
    static func validateCallsign(_ callsign: String) -> String? {
        let value = callsign.trimmingCharacters(in: .whitespacesAndNewlines)
        if value.isEmpty { return messagesEmpty }
        if value.count > callsignMaxLength { return messagesTooLong }
        for ch in value {
            let isASCIIAlnum = ch.isASCII && (ch.isLetter || ch.isNumber)
            if !isASCIIAlnum { return messagesChars }
        }
        return nil
    }

    /// 频率（Hz）硬校验：1 - 10000 MHz。
    static func validateFrequency(_ freqHz: Int64) -> String? {
        guard freqHz >= freqMinHz && freqHz <= freqMaxHz else { return messagesFreq }
        return nil
    }

    /// 软校验：频率与频段拨号频率偏差超过 ±20% 时返回 true（仅提示，不拦截）。
    static func isFreqFarFromBand(freqHz: Int64, bandDialHz: Int64) -> Bool {
        guard bandDialHz > 0 else { return false }
        let diff = Double(freqHz - bandDialHz)
        let base = Double(bandDialHz)
        return abs(diff) / base > bandDeviationThreshold
    }
}

// MARK: - 筛选模型（上游 QsoTimeRange / QsoCallsignMatchMode / QsoFilter 等价）

enum QsoCallsignMatchMode: String, CaseIterable, Identifiable {
    case prefix
    case exact

    var id: String { rawValue }
    var label: String { self == .prefix ? "前缀" : "精确" }
}

enum QsoTimeRange: String, CaseIterable, Identifiable {
    case all
    case today
    case last7Days
    case last30Days
    case custom

    var id: String { rawValue }
    var label: String {
        switch self {
        case .all:        return "全部时间"
        case .today:      return "今天"
        case .last7Days:  return "近 7 天"
        case .last30Days: return "近 30 天"
        case .custom:     return "自定义区间"
        }
    }
}

struct QsoFilter {
    var callsign: String = ""
    var matchMode: QsoCallsignMatchMode = .prefix
    /// nil 表示全部频段（存频段名，如 "20m"，与 `QsoEntry.bandName` 一致）
    var bandName: String? = nil
    var timeRange: QsoTimeRange = .all
    /// 自定义区间（闭区间，毫秒）
    var customRangeMs: (start: Int64, end: Int64)? = nil

    var isActive: Bool {
        !callsign.trimmingCharacters(in: .whitespaces).isEmpty
            || bandName != nil
            || timeRange != .all
    }

    /// 供导出确认弹窗展示的筛选条件摘要（上游「导出范围确认：条件可见」）。
    var summaryText: String {
        var parts: [String] = []
        let query = callsign.trimmingCharacters(in: .whitespaces)
        if !query.isEmpty {
            parts.append("呼号\(matchMode.label)「\(query.uppercased())」")
        }
        if let bandName {
            parts.append("频段 \(bandName)")
        }
        if timeRange != .all {
            parts.append("时间：\(timeRange.label)")
        }
        return parts.isEmpty ? "未设置筛选条件（等于全部）" : parts.joined(separator: " · ")
    }

    func matches(_ entry: QsoEntry, nowMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)) -> Bool {
        let query = callsign.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        let target = entry.callsign.uppercased()
        let callsignOK: Bool
        if query.isEmpty {
            callsignOK = true
        } else {
            switch matchMode {
            case .prefix: callsignOK = target.hasPrefix(query)
            case .exact:  callsignOK = target == query
            }
        }
        let bandOK = bandName == nil || entry.bandName == bandName
        let timeMs = Int64(entry.qsoTime.timeIntervalSince1970 * 1000)
        let dayStart = Calendar.current.startOfDay(for: Date(timeIntervalSince1970: Double(nowMs) / 1000))
        let dayStartMs = Int64(dayStart.timeIntervalSince1970 * 1000)
        let timeOK: Bool
        switch timeRange {
        case .all:        timeOK = true
        case .today:      timeOK = timeMs >= dayStartMs
        case .last7Days:  timeOK = timeMs >= dayStartMs - Int64(6 * 86_400_000)
        case .last30Days: timeOK = timeMs >= dayStartMs - Int64(29 * 86_400_000)
        case .custom:
            if let range = customRangeMs {
                timeOK = timeMs >= range.start && timeMs <= range.end
            } else {
                timeOK = true
            }
        }
        return callsignOK && bandOK && timeOK
    }
}

// MARK: - 删除缓冲（上游 DeletedRecordBuffer.kt 等价：10 秒窗口内可撤销）

/// 内存删除缓冲：删除先移出显示、暂存于此，10 秒内可撤销；超时后由 `onExpire` 真正落库删除。
///
/// 每条/每批独立倒计时，互不影响；进程退出时缓冲丢失即视为删除完成（与上游注释口径一致）。
final class DeletedRecordBuffer {

    struct Entry {
        let seq: Int
        let records: [QsoEntry]
        let timer: Timer
    }

    static let defaultTimeout: TimeInterval = 10

    private var seqCounter = 0
    private var entries: [Int: Entry] = [:]
    private let timeout: TimeInterval
    private let onExpire: ([QsoEntry]) -> Void

    init(timeout: TimeInterval = DeletedRecordBuffer.defaultTimeout, onExpire: @escaping ([QsoEntry]) -> Void) {
        self.timeout = timeout
        self.onExpire = onExpire
    }

    deinit {
        clear()
    }

    /// 把一批记录放进缓冲并启动倒计时，返回本批序号（供精确撤销）。
    @discardableResult
    func buffer(_ records: [QsoEntry]) -> Int {
        guard !records.isEmpty else { return 0 }
        seqCounter += 1
        let seq = seqCounter
        let ids = Set(records.map { $0.id })
        // 同 id 旧条目作废（连续删除 / 撤销后再删）
        for (key, existing) in entries where !existing.records.filter({ ids.contains($0.id) }).isEmpty {
            existing.timer.invalidate()
            entries.removeValue(forKey: key)
        }
        let timer = Timer(timeInterval: timeout, repeats: false) { [weak self] _ in
            self?.expire(seq)
        }
        // 放到 common mode，列表滚动时倒计时也不会停走
        RunLoop.main.add(timer, forMode: .common)
        entries[seq] = Entry(seq: seq, records: records, timer: timer)
        return seq
    }

    /// 撤销指定批次，返回要恢复的记录；不存在则返回 nil。
    func restore(seq: Int) -> [QsoEntry]? {
        guard let entry = entries.removeValue(forKey: seq) else { return nil }
        entry.timer.invalidate()
        return entry.records
    }

    func restoreLast() -> [QsoEntry]? {
        guard let lastSeq = entries.keys.max() else { return nil }
        return restore(seq: lastSeq)
    }

    func clear() {
        for (_, entry) in entries { entry.timer.invalidate() }
        entries.removeAll()
    }

    private func expire(_ seq: Int) {
        guard let entry = entries.removeValue(forKey: seq) else { return }
        onExpire(entry.records)
    }
}
