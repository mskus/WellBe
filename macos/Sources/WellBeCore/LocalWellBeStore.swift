import Foundation

/// Offline-first local JSON store for macOS.
/// Also mirrors a compact WidgetSnapshot to App Group defaults when available for WidgetKit.
public final class LocalWellBeStore {
    public static var appGroupId: String {
        if let configured = Bundle.main.object(forInfoDictionaryKey: "WellBeAppGroupIdentifier") as? String,
           !configured.isEmpty,
           !configured.contains("$(") {
            return configured
        }
        return "group.com.wellbe.shared"
    }
    public static let widgetSnapshotKey = "wellbe_widget_snapshot_v1"

    private let fileURL: URL
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()

    public init() {
        let appSupport = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let dir = appSupport.appendingPathComponent("WellBe", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        self.fileURL = dir.appendingPathComponent("wellbe_state_v1.json")
    }

    public func load() -> WellBePersistedState {
        guard let data = try? Data(contentsOf: fileURL),
              let decoded = try? decoder.decode(WellBePersistedState.self, from: data) else {
            return WellBePersistedState()
        }
        return decoded
    }

    public func save(_ state: WellBePersistedState) {
        if let data = try? encoder.encode(state) {
            try? data.write(to: fileURL, options: .atomic)
        }
        writeWidgetSnapshot(from: state)
    }

    public func todaySummary(in state: WellBePersistedState) -> DailySummary {
        let key = WellBeDate.todayString()
        return state.summaries[key] ?? DailySummary(date: key)
    }

    private func writeWidgetSnapshot(from state: WellBePersistedState) {
        let today = todaySummary(in: state)
        let breakdown = WellBeScoreCalculator.calculate(
            summary: today,
            habits: state.habits,
            weights: state.scoreWeights,
            goals: state.routineGoals
        )
        let snapshot = WidgetSnapshot(
            date: today.date,
            score: breakdown.totalScore,
            missingDomainsCount: breakdown.missingDomains.count,
            macActiveMinutes: today.digitalBalance.macActiveMinutes,
            macSocialMinutes: today.digitalBalance.macSocialMinutes,
            sleepMinutes: today.health.sleepMinutes,
            steps: today.health.steps,
            moodLabel: today.checkIn.moodLevel.map(WellBeScoreCalculator.moodLabelTr),
            showSensitive: state.reductionSettings.showSensitiveInWidget,
            smokingCount: state.reductionSettings.showSensitiveInWidget ? today.reduction.smokingCount : nil,
            smokingTarget: state.reductionSettings.smokingTargetDaily,
            updatedAt: Date()
        )

        if let data = try? encoder.encode(snapshot) {
            UserDefaults(suiteName: Self.appGroupId)?.set(data, forKey: Self.widgetSnapshotKey)
            UserDefaults.standard.set(data, forKey: Self.widgetSnapshotKey)
        }
    }
}
