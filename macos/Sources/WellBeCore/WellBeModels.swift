import Foundation

public enum DataVerificationStatus: String, Codable, CaseIterable {
    case verified
    case manual
    case missing
    case demo

    public var labelTr: String {
        switch self {
        case .verified: return "Doğrulandı"
        case .manual: return "Manuel"
        case .missing: return "Eksik"
        case .demo: return "Örnek / Demo"
        }
    }
}

public enum HabitStatus: String, Codable, CaseIterable {
    case notDone = "not_done"
    case partial
    case completed
    case skipped

    public var labelTr: String {
        switch self {
        case .notDone: return "Yapılmadı"
        case .partial: return "Kısmi"
        case .completed: return "Tam"
        case .skipped: return "Atlandı"
        }
    }

    public func next() -> HabitStatus {
        switch self {
        case .notDone: return .completed
        case .completed: return .partial
        case .partial: return .skipped
        case .skipped: return .notDone
        }
    }
}

public enum HabitFrequency: String, Codable, CaseIterable {
    case once
    case daily
    case weekdays
    case weekly

    public var labelTr: String {
        switch self {
        case .once: return "Tek seferlik"
        case .daily: return "Günlük"
        case .weekdays: return "Hafta içi"
        case .weekly: return "Haftalık"
        }
    }
}

public enum ScoreDomain: String, Codable, CaseIterable, Identifiable {
    case mood
    case sleep
    case movement
    case tasks
    case digitalBalance

    public var id: String { rawValue }

    public var labelTr: String {
        switch self {
        case .mood: return "Ruh Hâli"
        case .sleep: return "Uyku"
        case .movement: return "Hareket"
        case .tasks: return "Görevler"
        case .digitalBalance: return "Dijital Denge"
        }
    }
}

public struct ScoreWeights: Codable, Equatable {
    public var mood: Int = 20
    public var sleep: Int = 20
    public var movement: Int = 20
    public var tasks: Int = 20
    public var digitalBalance: Int = 20

    public init(mood: Int = 20, sleep: Int = 20, movement: Int = 20, tasks: Int = 20, digitalBalance: Int = 20) {
        self.mood = mood
        self.sleep = sleep
        self.movement = movement
        self.tasks = tasks
        self.digitalBalance = digitalBalance
    }
}

public struct DomainScoreDetail: Identifiable, Codable, Equatable {
    public var id: String { domain.rawValue }
    public let domain: ScoreDomain
    public let score: Int?
    public let weightPercent: Int
    public let status: DataVerificationStatus
    public let explanation: String
}

public struct ScoreBreakdown: Codable, Equatable {
    public let totalScore: Int?
    public let details: [DomainScoreDetail]
    public let missingDomains: [ScoreDomain]
}

public struct CheckInEntry: Codable, Equatable {
    public var moodLevel: Int?
    public var energyLevel: Int?
    public var sleepQualityLevel: Int?
    public var note: String = ""
    public var recordedAtEpochMs: Int64 = 0

    public var hasAnyInput: Bool {
        moodLevel != nullInt || energyLevel != nullInt || sleepQualityLevel != nullInt
    }
    private var nullInt: Int? { nil }

    public init(moodLevel: Int? = nil, energyLevel: Int? = nil, sleepQualityLevel: Int? = nil, note: String = "", recordedAtEpochMs: Int64 = 0) {
        self.moodLevel = moodLevel
        self.energyLevel = energyLevel
        self.sleepQualityLevel = sleepQualityLevel
        self.note = note
        self.recordedAtEpochMs = recordedAtEpochMs
    }
}

public struct HealthSummary: Codable, Equatable {
    public var steps: Int?
    public var sleepMinutes: Int?
    public var exerciseMinutes: Int?
    public var distanceMeters: Double?
    public var totalCaloriesKcal: Double?
    public var avgHeartRateBpm: Int?
    public var restingHeartRateBpm: Int?
    public var oxygenSaturationPct: Double?
    public var sourceLabel: String = "Eksik"
    public var sourcePackage: String?
    public var verificationStatus: DataVerificationStatus = .missing
    public var lastSyncedEpochMs: Int64?

    public init(
        steps: Int? = nil,
        sleepMinutes: Int? = nil,
        exerciseMinutes: Int? = nil,
        distanceMeters: Double? = nil,
        totalCaloriesKcal: Double? = nil,
        avgHeartRateBpm: Int? = nil,
        restingHeartRateBpm: Int? = nil,
        oxygenSaturationPct: Double? = nil,
        sourceLabel: String = "Eksik",
        sourcePackage: String? = nil,
        verificationStatus: DataVerificationStatus = .missing,
        lastSyncedEpochMs: Int64? = nil
    ) {
        self.steps = steps
        self.sleepMinutes = sleepMinutes
        self.exerciseMinutes = exerciseMinutes
        self.distanceMeters = distanceMeters
        self.totalCaloriesKcal = totalCaloriesKcal
        self.avgHeartRateBpm = avgHeartRateBpm
        self.restingHeartRateBpm = restingHeartRateBpm
        self.oxygenSaturationPct = oxygenSaturationPct
        self.sourceLabel = sourceLabel
        self.sourcePackage = sourcePackage
        self.verificationStatus = verificationStatus
        self.lastSyncedEpochMs = lastSyncedEpochMs
    }
}

public struct MacAppUsageItem: Codable, Equatable, Identifiable {
    public var id: String { bundleId }
    public let bundleId: String
    public let name: String
    public var activeSeconds: Int
    public var isSocial: Bool

    public var minutes: Int { activeSeconds / 60 }

    public init(bundleId: String, name: String, activeSeconds: Int, isSocial: Bool) {
        self.bundleId = bundleId
        self.name = name
        self.activeSeconds = activeSeconds
        self.isSocial = isSocial
    }
}

public struct DigitalBalanceSummary: Codable, Equatable {
    public var androidActiveMinutes: Int?
    public var androidSocialMinutes: Int?
    public var androidTopApps: [String] = []
    public var androidStatus: DataVerificationStatus = .missing
    public var androidUpdatedAtEpochMs: Int64 = 0
    public var macActiveMinutes: Int?
    public var macSocialMinutes: Int?
    public var macTopApps: [MacAppUsageItem] = []
    public var macDomainSeconds: [String: Int] = [:]
    public var macStatus: DataVerificationStatus = .missing
    public var macUpdatedAtEpochMs: Int64 = 0
    public var lastSyncedEpochMs: Int64?

    public init() {}
}

public struct HabitItem: Codable, Equatable, Identifiable {
    public let id: String
    public var title: String
    public var iconKey: String
    public var frequency: HabitFrequency
    public var reminderTime: String?
    public var isArchived: Bool
    public var updatedAtEpochMs: Int64

    public init(
        id: String,
        title: String,
        iconKey: String = "checkmark.circle",
        frequency: HabitFrequency = .daily,
        reminderTime: String? = nil,
        isArchived: Bool = false,
        updatedAtEpochMs: Int64 = 0
    ) {
        self.id = id
        self.title = title
        self.iconKey = iconKey
        self.frequency = frequency
        self.reminderTime = reminderTime
        self.isArchived = isArchived
        self.updatedAtEpochMs = updatedAtEpochMs
    }
}

public struct ReductionDailyEntry: Codable, Equatable {
    public var smokingCount: Int?
    public var smokingCravingLevel: Int?
    public var smokingTrigger: String = ""
    public var masturbationCount: Int?
    public var masturbationCravingLevel: Int?
    public var masturbationTrigger: String = ""

    public init() {}
}

public struct ReductionSettings: Codable, Equatable {
    public var trackSmoking: Bool = true
    public var smokingBaselineDaily: Int = 15
    public var smokingTargetDaily: Int = 5
    public var cigarettePackPriceTry: Double = 75.0
    public var cigarettesPerPack: Int = 20
    public var trackMasturbation: Bool = true
    public var masturbationWeeklyTarget: Int = 2
    public var showSensitiveInWidget: Bool = false
    public var syncSensitiveToCloud: Bool = false

    public init() {}
}

public struct RoutineGoals: Codable, Equatable {
    public var stepTarget: Int = 8000
    public var sleepTargetMinutes: Int = 450
    public var exerciseTargetMinutes: Int = 30
    public var bedtimeTarget: String = "23:30"
    public var wakeTarget: String = "07:00"
    public var socialMediaDailyLimitMinutes: Int = 60
    public var totalScreenTargetMinutes: Int = 360

    public init() {}
}

public struct MacTrackingSettings: Codable, Equatable {
    public var paused: Bool = false
    /// Browser domain extraction via Apple Events is OFF by default and strictly opt-in.
    public var enableBrowserDomainTracking: Bool = false
    public var socialBundleIds: [String] = [
        "com.tinyspeck.slackmacgap"
    ]
    public var socialDomains: [String] = [
        "x.com",
        "twitter.com",
        "instagram.com",
        "youtube.com",
        "reddit.com",
        "tiktok.com"
    ]
    public var excludedBundleIds: [String] = []
    public var excludedDomains: [String] = []

    public init() {}
}

public struct DailySummary: Codable, Equatable, Identifiable {
    public var id: String { date }
    public var date: String
    public var updatedAtEpochMs: Int64
    public var checkIn: CheckInEntry
    public var health: HealthSummary
    public var digitalBalance: DigitalBalanceSummary
    public var taskStatuses: [String: HabitStatus]
    public var reduction: ReductionDailyEntry
    public var pendingCloudSync: Bool

    public init(date: String = WellBeDate.todayString()) {
        self.date = date
        self.updatedAtEpochMs = Int64(Date().timeIntervalSince1970 * 1000)
        self.checkIn = CheckInEntry()
        self.health = HealthSummary()
        self.digitalBalance = DigitalBalanceSummary()
        self.taskStatuses = [:]
        self.reduction = ReductionDailyEntry()
        self.pendingCloudSync = true
    }
}

public struct WellBePersistedState: Codable, Equatable {
    public var summaries: [String: DailySummary] = [:]
    public var habits: [HabitItem] = WellBePersistedState.defaultHabits()
    public var scoreWeights: ScoreWeights = ScoreWeights()
    public var scoreWeightsUpdatedAtEpochMs: Int64 = 0
    public var routineGoals: RoutineGoals = RoutineGoals()
    public var reductionSettings: ReductionSettings = ReductionSettings()
    public var macTrackingSettings: MacTrackingSettings = MacTrackingSettings()

    public init() {}

    public static func defaultHabits() -> [HabitItem] {
        [
            HabitItem(id: "sleep_routine", title: "Yatma rutini (ekransız 20 dk)", iconKey: "moon.stars", frequency: .daily, reminderTime: "23:00"),
            HabitItem(id: "movement_walk", title: "Hareket / yürüyüş", iconKey: "figure.walk", frequency: .daily, reminderTime: "18:00"),
            HabitItem(id: "water_focus", title: "Gün içi su ve mola", iconKey: "drop", frequency: .daily, reminderTime: "14:00")
        ]
    }
}

/// Deterministic bidirectional conflict resolver matching Android's WellBeSyncMerger.
public enum WellBeSyncMerger {
    public static func mergeDailySummary(
        local: DailySummary,
        remote: DailySummary,
        allowSensitiveSync: Bool
    ) -> DailySummary {
        let localNewer = local.updatedAtEpochMs >= remote.updatedAtEpochMs

        let mergedCheckIn: CheckInEntry = {
            if !local.checkIn.hasAnyInput && remote.checkIn.hasAnyInput { return remote.checkIn }
            if local.checkIn.hasAnyInput && !remote.checkIn.hasAnyInput { return local.checkIn }
            if local.checkIn.recordedAtEpochMs > remote.checkIn.recordedAtEpochMs { return local.checkIn }
            if remote.checkIn.recordedAtEpochMs > local.checkIn.recordedAtEpochMs { return remote.checkIn }
            return localNewer ? local.checkIn : remote.checkIn
        }()

        let mergedHealth: HealthSummary = {
            if local.health.verificationStatus == .verified && remote.health.verificationStatus != .verified {
                return local.health
            }
            if remote.health.verificationStatus == .verified && local.health.verificationStatus != .verified {
                return remote.health
            }
            let localTs = local.health.lastSyncedEpochMs ?? 0
            let remoteTs = remote.health.lastSyncedEpochMs ?? 0
            if localTs > remoteTs { return local.health }
            if remoteTs > localTs { return remote.health }
            return localNewer ? local.health : remote.health
        }()

        let useLocalAndroid: Bool = {
            if local.digitalBalance.androidActiveMinutes != nil && remote.digitalBalance.androidActiveMinutes == nil { return true }
            if local.digitalBalance.androidActiveMinutes == nil && remote.digitalBalance.androidActiveMinutes != nil { return false }
            return local.digitalBalance.androidUpdatedAtEpochMs >= remote.digitalBalance.androidUpdatedAtEpochMs
        }()

        let useLocalMac: Bool = {
            if local.digitalBalance.macActiveMinutes != nil && remote.digitalBalance.macActiveMinutes == nil { return true }
            if local.digitalBalance.macActiveMinutes == nil && remote.digitalBalance.macActiveMinutes != nil { return false }
            return local.digitalBalance.macUpdatedAtEpochMs >= remote.digitalBalance.macUpdatedAtEpochMs
        }()

        var mergedDigital = DigitalBalanceSummary()
        mergedDigital.androidActiveMinutes = useLocalAndroid ? local.digitalBalance.androidActiveMinutes : remote.digitalBalance.androidActiveMinutes
        mergedDigital.androidSocialMinutes = useLocalAndroid ? local.digitalBalance.androidSocialMinutes : remote.digitalBalance.androidSocialMinutes
        mergedDigital.androidTopApps = useLocalAndroid ? local.digitalBalance.androidTopApps : remote.digitalBalance.androidTopApps
        mergedDigital.androidStatus = useLocalAndroid ? local.digitalBalance.androidStatus : remote.digitalBalance.androidStatus
        mergedDigital.androidUpdatedAtEpochMs = max(local.digitalBalance.androidUpdatedAtEpochMs, remote.digitalBalance.androidUpdatedAtEpochMs)
        mergedDigital.macActiveMinutes = useLocalMac ? local.digitalBalance.macActiveMinutes : remote.digitalBalance.macActiveMinutes
        mergedDigital.macSocialMinutes = useLocalMac ? local.digitalBalance.macSocialMinutes : remote.digitalBalance.macSocialMinutes
        mergedDigital.macTopApps = useLocalMac ? local.digitalBalance.macTopApps : remote.digitalBalance.macTopApps
        mergedDigital.macDomainSeconds = useLocalMac ? local.digitalBalance.macDomainSeconds : remote.digitalBalance.macDomainSeconds
        mergedDigital.macStatus = useLocalMac ? local.digitalBalance.macStatus : remote.digitalBalance.macStatus
        mergedDigital.macUpdatedAtEpochMs = max(local.digitalBalance.macUpdatedAtEpochMs, remote.digitalBalance.macUpdatedAtEpochMs)
        let maxSync = max(local.digitalBalance.lastSyncedEpochMs ?? 0, remote.digitalBalance.lastSyncedEpochMs ?? 0)
        mergedDigital.lastSyncedEpochMs = maxSync > 0 ? maxSync : nil

        var mergedTasks = localNewer ? remote.taskStatuses : local.taskStatuses
        for (k, v) in (localNewer ? local.taskStatuses : remote.taskStatuses) {
            mergedTasks[k] = v
        }

        let mergedReduction: ReductionDailyEntry = {
            if !allowSensitiveSync { return local.reduction }
            return localNewer ? local.reduction : remote.reduction
        }()

        var merged = DailySummary(date: local.date)
        merged.updatedAtEpochMs = max(local.updatedAtEpochMs, remote.updatedAtEpochMs)
        merged.checkIn = mergedCheckIn
        merged.health = mergedHealth
        merged.digitalBalance = mergedDigital
        merged.taskStatuses = mergedTasks
        merged.reduction = mergedReduction
        merged.pendingCloudSync = local.pendingCloudSync
            || merged.checkIn != remote.checkIn
            || merged.taskStatuses != remote.taskStatuses
            || merged.digitalBalance.macActiveMinutes != remote.digitalBalance.macActiveMinutes
            || (allowSensitiveSync && merged.reduction != remote.reduction)
        return merged
    }

    public static func mergeHabits(local: [HabitItem], remote: [HabitItem]) -> [HabitItem] {
        var order: [String] = []
        var byId: [String: HabitItem] = [:]
        for h in local {
            order.append(h.id)
            byId[h.id] = h
        }
        for rem in remote {
            if let cur = byId[rem.id] {
                if rem.updatedAtEpochMs > cur.updatedAtEpochMs {
                    byId[rem.id] = rem
                }
            } else {
                order.append(rem.id)
                byId[rem.id] = rem
            }
        }
        return order.compactMap { byId[$0] }
    }
}

public struct WidgetSnapshot: Codable, Equatable {
    public let date: String
    public let score: Int?
    public let missingDomainsCount: Int
    public let macActiveMinutes: Int?
    public let macSocialMinutes: Int?
    public let sleepMinutes: Int?
    public let steps: Int?
    public let moodLabel: String?
    public let showSensitive: Bool
    public let smokingCount: Int?
    public let smokingTarget: Int
    public let updatedAt: Date
}

public enum WellBeDate {
    private static let formatter: DateFormatter = {
        let df = DateFormatter()
        df.calendar = Calendar(identifier: .gregorian)
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        return df
    }()

    public static func todayString() -> String {
        formatter.string(from: Date())
    }

    public static func string(daysAgo: Int) -> String {
        let date = Calendar.current.date(byAdding: .day, value: -daysAgo, to: Date()) ?? Date()
        return formatter.string(from: date)
    }
}

public enum WellBeScoreCalculator {
    public static func moodLabelTr(_ level: Int) -> String {
        switch level {
        case 1: return "Zorlu"
        case 2: return "Düşük"
        case 3: return "Dengeli"
        case 4: return "İyi"
        case 5: return "Canlı"
        default: return "Belirtilmedi"
        }
    }

    public static func calculate(
        summary: DailySummary,
        habits: [HabitItem],
        weights: ScoreWeights,
        goals: RoutineGoals
    ) -> ScoreBreakdown {
        var details: [DomainScoreDetail] = []

        // 1. Mood (supportive non-judgmental scale: base 35, never 0 = failure)
        let moodInputs = [summary.checkIn.moodLevel, summary.checkIn.energyLevel, summary.checkIn.sleepQualityLevel].compactMap { $0 }
        let moodScore: Int? = moodInputs.isEmpty ? nil : {
            let avg = Double(moodInputs.reduce(0, +)) / Double(moodInputs.count)
            return Int((35.0 + ((avg - 1.0) / 4.0) * 65.0).rounded()).clamped(to: 0...100)
        }()
        details.append(DomainScoreDetail(
            domain: .mood,
            score: moodScore,
            weightPercent: weights.mood,
            status: moodScore != nil ? .manual : .missing,
            explanation: moodScore != nil
                ? "Öz değerlendirme: \(summary.checkIn.moodLevel.map(moodLabelTr) ?? "Kayıtlı")"
                : "Bugün check-in girilmedi (puan dışarıda bırakıldı)"
        ))

        // 2. Sleep
        let sleepScore: Int? = summary.health.sleepMinutes.map { mins in
            let ratio = Double(mins) / Double(max(goals.sleepTargetMinutes, 1))
            return Int((min(max(ratio, 0.0), 1.0) * 100.0).rounded())
        }
        details.append(DomainScoreDetail(
            domain: .sleep,
            score: sleepScore,
            weightPercent: weights.sleep,
            status: sleepScore != nil ? summary.health.verificationStatus : .missing,
            explanation: summary.health.sleepMinutes.map { "\($0 / 60)s \($0 % 60)dk (\(summary.health.sourceLabel))" }
                ?? "Uyku verisi yok (sıfırlanmadı)"
        ))

        // 3. Movement
        let movementScore: Int? = {
            switch (summary.health.steps, summary.health.exerciseMinutes) {
            case let (s?, e?):
                let sp = min(max(Double(s) / Double(max(goals.stepTarget, 1)), 0.0), 1.0)
                let ep = min(max(Double(e) / Double(max(goals.exerciseTargetMinutes, 1)), 0.0), 1.0)
                return Int(((sp * 0.6 + ep * 0.4) * 100.0).rounded())
            case let (s?, nil):
                return Int((min(max(Double(s) / Double(max(goals.stepTarget, 1)), 0.0), 1.0) * 100.0).rounded())
            case let (nil, e?):
                return Int((min(max(Double(e) / Double(max(goals.exerciseTargetMinutes, 1)), 0.0), 1.0) * 100.0).rounded())
            default:
                return nil
            }
        }()
        details.append(DomainScoreDetail(
            domain: .movement,
            score: movementScore,
            weightPercent: weights.movement,
            status: movementScore != nil ? summary.health.verificationStatus : .missing,
            explanation: movementScore != nil ? "Kaynak: \(summary.health.sourceLabel)" : "Adım/egzersiz verisi yok"
        ))

        // 4. Tasks
        let activeHabits = habits.filter { !$0.isArchived }
        let nonSkipped = activeHabits.filter { summary.taskStatuses[$0.id] != .skipped }
        let hasRecordedTask = activeHabits.contains { summary.taskStatuses[$0.id] != nil }
        let tasksScore: Int? = (hasRecordedTask && !nonSkipped.isEmpty) ? {
            let pts = nonSkipped.reduce(0.0) { acc, h in
                switch summary.taskStatuses[h.id] {
                case .completed: return acc + 1.0
                case .partial: return acc + 0.5
                default: return acc
                }
            }
            return Int(((pts / Double(nonSkipped.count)) * 100.0).rounded())
        }() : nil
        details.append(DomainScoreDetail(
            domain: .tasks,
            score: tasksScore,
            weightPercent: weights.tasks,
            status: tasksScore != nil ? .manual : .missing,
            explanation: tasksScore != nil ? "Atlanan görevler nötr sayılır" : "Bugün görev işaretlenmedi"
        ))

        // 5. Digital Balance
        let activeParts = [summary.digitalBalance.macActiveMinutes, summary.digitalBalance.androidActiveMinutes].compactMap { $0 }
        let socialParts = [summary.digitalBalance.macSocialMinutes, summary.digitalBalance.androidSocialMinutes].compactMap { $0 }
        let digitalScore: Int? = (!activeParts.isEmpty || !socialParts.isEmpty) ? {
            let totalActive = activeParts.reduce(0, +)
            let totalSocial = socialParts.reduce(0, +)
            let socialRatio = Double(totalSocial) / Double(max(goals.socialMediaDailyLimitMinutes, 15))
            let socialComp = socialRatio <= 1.0 ? 100.0 : max(25.0, 100.0 - (socialRatio - 1.0) * 60.0)
            let activeRatio = Double(totalActive) / Double(max(goals.totalScreenTargetMinutes, 60))
            let activeComp = activeRatio <= 1.0 ? 100.0 : max(30.0, 100.0 - (activeRatio - 1.0) * 45.0)
            return Int((socialComp * 0.65 + activeComp * 0.35).rounded())
        }() : nil
        details.append(DomainScoreDetail(
            domain: .digitalBalance,
            score: digitalScore,
            weightPercent: weights.digitalBalance,
            status: digitalScore != nil ? summary.digitalBalance.macStatus : .missing,
            explanation: digitalScore != nil
                ? "Aktif: \(activeParts.reduce(0, +)) dk • Sosyal: \(socialParts.reduce(0, +))/\(goals.socialMediaDailyLimitMinutes) dk"
                : "Kullanım verisi henüz ölçülmedi"
        ))

        // Re-normalize across available domains only (missing never counts as 0)
        let available = details.filter { $0.score != nil && $0.weightPercent > 0 }
        let totalWeight = available.reduce(0) { $0 + $1.weightPercent }
        let totalScore: Int? = (totalWeight > 0) ? {
            let weightedSum = available.reduce(0) { $0 + (($1.score ?? 0) * $1.weightPercent) }
            return Int((Double(weightedSum) / Double(totalWeight)).rounded())
        }() : nil

        return ScoreBreakdown(
            totalScore: totalScore,
            details: details,
            missingDomains: details.filter { $0.score == nil }.map(\.domain)
        )
    }
}

private extension Int {
    func clamped(to range: ClosedRange<Int>) -> Int {
        Swift.min(Swift.max(self, range.lowerBound), range.upperBound)
    }
}
