import Foundation
import SwiftUI
import WellBeCore
#if canImport(WidgetKit)
import WidgetKit
#endif

@MainActor
public final class WellBeMacViewModel: ObservableObject {
    @Published public var persisted: WellBePersistedState
    @Published public var today: DailySummary
    @Published public var breakdown: ScoreBreakdown
    @Published public var observerStatus: String = "Başlatılıyor"

    // Local-only Firebase configuration (never committed to repo)
    @Published public var firebaseConfig: FirebaseMacConfig = FirebaseMacConfig()
    @Published public var authSession: FirebaseAuthSession?
    @Published public var syncStatusMessage: String = "Yerel mod (offline-first)"

    private let store = LocalWellBeStore()
    private let observer = MacUsageObserver()
    private let syncService = FirestoreSyncService()

    public init() {
        let loaded = store.load()
        let todaySummary = store.todaySummary(in: loaded)
        let calc = WellBeScoreCalculator.calculate(
            summary: todaySummary,
            habits: loaded.habits,
            weights: loaded.scoreWeights,
            goals: loaded.routineGoals
        )
        self.persisted = loaded
        self.today = todaySummary
        self.breakdown = calc

        observer.onStatusChange = { [weak self] status in
            Task { @MainActor in
                self?.observerStatus = status
            }
        }
        observer.onActiveSample = { [weak self] sample in
            Task { @MainActor in
                self?.recordMacUsageSample(sample)
            }
        }
        observer.start(with: loaded.macTrackingSettings)
    }

    private func recordMacUsageSample(_ sample: MacUsageSample) {
        mutateToday { current in
            var digital = current.digitalBalance
            let settings = persisted.macTrackingSettings
            let nowMs = Int64(Date().timeIntervalSince1970 * 1000)

            var apps = digital.macTopApps
            if let idx = apps.firstIndex(where: { $0.bundleId == sample.bundleId }) {
                apps[idx].activeSeconds += sample.seconds
            } else {
                apps.append(MacAppUsageItem(
                    bundleId: sample.bundleId,
                    name: sample.appName,
                    activeSeconds: sample.seconds,
                    isSocial: settings.socialBundleIds.contains(sample.bundleId)
                ))
            }
            apps.sort { $0.activeSeconds > $1.activeSeconds }

            var domains = digital.macDomainSeconds
            if let host = sample.domain {
                domains[host, default: 0] += sample.seconds
            }

            let totalSec = apps.reduce(0) { $0 + $1.activeSeconds }
            let socialAppSec = apps.filter(\.isSocial).reduce(0) { $0 + $1.activeSeconds }
            let socialDomainSec = domains
                .filter { host, _ in settings.socialDomains.contains(where: { host == $0 || host.hasSuffix(".\($0)") }) }
                .reduce(0) { $0 + $1.value }

            digital.macTopApps = apps
            digital.macDomainSeconds = domains
            digital.macActiveMinutes = totalSec / 60
            digital.macSocialMinutes = (socialAppSec + socialDomainSec) / 60
            digital.macStatus = .verified
            digital.macUpdatedAtEpochMs = nowMs
            digital.lastSyncedEpochMs = nowMs

            var updated = current
            updated.digitalBalance = digital
            return updated
        }
    }

    public func updateCheckIn(mood: Int? = nil, energy: Int? = nil, sleepQuality: Int? = nil, note: String? = nil) {
        mutateToday { current in
            var copy = current
            if let mood { copy.checkIn.moodLevel = mood }
            if let energy { copy.checkIn.energyLevel = energy }
            if let sleepQuality { copy.checkIn.sleepQualityLevel = sleepQuality }
            if let note { copy.checkIn.note = String(note.prefix(200)) }
            copy.checkIn.recordedAtEpochMs = Int64(Date().timeIntervalSince1970 * 1000)
            return copy
        }
    }

    public func cycleHabitStatus(_ habitId: String) {
        mutateToday { current in
            var copy = current
            let prev = copy.taskStatuses[habitId] ?? .notDone
            copy.taskStatuses[habitId] = prev.next()
            return copy
        }
    }

    public func addHabit(title: String, frequency: HabitFrequency, reminder: String?) {
        let clean = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        let item = HabitItem(
            id: "habit_\(UUID().uuidString.prefix(8))",
            title: clean,
            frequency: frequency,
            reminderTime: reminder?.isEmpty == true ? nil : reminder,
            updatedAtEpochMs: Int64(Date().timeIntervalSince1970 * 1000)
        )
        mutatePersisted { state in
            var next = state
            next.habits.append(item)
            return next
        }
    }

    public func logSmoking(delta: Int, craving: Int? = nil, trigger: String? = nil) {
        mutateToday { current in
            var copy = current
            let nextCount = max(0, (copy.reduction.smokingCount ?? 0) + delta)
            copy.reduction.smokingCount = nextCount
            if let craving { copy.reduction.smokingCravingLevel = craving }
            if let trigger { copy.reduction.smokingTrigger = String(trigger.prefix(120)) }
            return copy
        }
    }

    public func logMasturbation(delta: Int, craving: Int? = nil, trigger: String? = nil) {
        mutateToday { current in
            var copy = current
            let nextCount = max(0, (copy.reduction.masturbationCount ?? 0) + delta)
            copy.reduction.masturbationCount = nextCount
            if let craving { copy.reduction.masturbationCravingLevel = craving }
            if let trigger { copy.reduction.masturbationTrigger = String(trigger.prefix(120)) }
            return copy
        }
    }

    public func updateTrackingSettings(_ transform: (inout MacTrackingSettings) -> Void) {
        mutatePersisted { state in
            var next = state
            transform(&next.macTrackingSettings)
            return next
        }
        observer.updateSettings(persisted.macTrackingSettings)
    }

    public func updateReductionSettings(_ transform: (inout ReductionSettings) -> Void) {
        mutatePersisted { state in
            var next = state
            transform(&next.reductionSettings)
            return next
        }
    }

    public func updateScoreWeights(_ weights: ScoreWeights) {
        mutatePersisted { state in
            var next = state
            next.scoreWeights = weights
            next.scoreWeightsUpdatedAtEpochMs = Int64(Date().timeIntervalSince1970 * 1000)
            return next
        }
    }

    public func signInFirebase(email: String, password: String) {
        Task {
            do {
                let session = try await syncService.signIn(config: firebaseConfig, email: email, password: password)
                self.authSession = session
                self.syncStatusMessage = "Oturum açıldı (\(session.email)); eşitleniyor..."
                await performBidirectionalSync()
            } catch {
                self.syncStatusMessage = error.localizedDescription
            }
        }
    }

    public func signOutFirebase() {
        authSession = nil
        syncStatusMessage = "Oturum kapatıldı (yerel mod)"
    }

    public func syncNow() {
        Task {
            await performBidirectionalSync()
        }
    }

    private func performBidirectionalSync() async {
        guard let auth = authSession else {
            syncStatusMessage = "Eşitleme için önce Firebase oturumu açın."
            return
        }

        let allowSensitive = persisted.reductionSettings.syncSensitiveToCloud

        do {
            // 1. Pull remote summaries, habits, and score weights
            let remote = try await syncService.pullRemoteState(
                config: firebaseConfig,
                auth: auth,
                allowSensitiveSync: allowSensitive
            )

            // 2. Deterministic merge preserving offline days and platform-specific metrics
            let allDates = Set(persisted.summaries.keys).union(remote.summaries.keys).sorted()
            var mergedSummaries: [String: DailySummary] = [:]
            var pulledCount = 0

            for date in allDates {
                switch (persisted.summaries[date], remote.summaries[date]) {
                case let (localDay?, remoteDay?):
                    pulledCount += 1
                    mergedSummaries[date] = WellBeSyncMerger.mergeDailySummary(
                        local: localDay,
                        remote: remoteDay,
                        allowSensitiveSync: allowSensitive
                    )
                case let (localDay?, nil):
                    var kept = localDay
                    kept.pendingCloudSync = true
                    mergedSummaries[date] = kept
                case let (nil, remoteDay?):
                    pulledCount += 1
                    var incoming = remoteDay
                    incoming.pendingCloudSync = false
                    mergedSummaries[date] = incoming
                case (nil, nil):
                    break
                }
            }

            let mergedHabits = WellBeSyncMerger.mergeHabits(local: persisted.habits, remote: remote.habits)
            let useRemoteWeights = remote.scoreWeights != nil && remote.scoreWeightsUpdatedAtEpochMs > persisted.scoreWeightsUpdatedAtEpochMs
            let mergedWeights = useRemoteWeights ? (remote.scoreWeights ?? persisted.scoreWeights) : persisted.scoreWeights
            let mergedWeightsTs = max(persisted.scoreWeightsUpdatedAtEpochMs, remote.scoreWeightsUpdatedAtEpochMs)

            // Save merged state locally first so offline changes are never lost
            mutatePersisted { state in
                var next = state
                next.summaries = mergedSummaries
                next.habits = mergedHabits
                next.scoreWeights = mergedWeights
                next.scoreWeightsUpdatedAtEpochMs = mergedWeightsTs
                return next
            }

            // 3. Push all pending local/merged summaries + habits + weights back to Firestore
            var pushedCount = 0
            var syncedDates: Set<String> = []
            for (date, day) in persisted.summaries where day.pendingCloudSync {
                let bd = WellBeScoreCalculator.calculate(
                    summary: day,
                    habits: persisted.habits,
                    weights: persisted.scoreWeights,
                    goals: persisted.routineGoals
                )
                try await syncService.pushDailySummary(
                    config: firebaseConfig,
                    auth: auth,
                    summary: day,
                    breakdown: bd,
                    reductionSettings: persisted.reductionSettings
                )
                pushedCount += 1
                syncedDates.insert(date)
            }

            try await syncService.pushSettingsAndHabits(
                config: firebaseConfig,
                auth: auth,
                habits: persisted.habits,
                weights: persisted.scoreWeights,
                weightsUpdatedAtEpochMs: persisted.scoreWeightsUpdatedAtEpochMs
            )

            if !syncedDates.isEmpty {
                mutatePersisted { state in
                    var next = state
                    for d in syncedDates {
                        next.summaries[d]?.pendingCloudSync = false
                    }
                    return next
                }
            }

            syncStatusMessage = "İki yönlü eşitlendi (\(pulledCount) gün alındı, \(pushedCount) gün gönderildi)."
        } catch {
            syncStatusMessage = "\(error.localizedDescription) (çevrimdışı kayıtlar yerelde güvende)"
        }
    }

    private func mutateToday(_ transform: (DailySummary) -> DailySummary) {
        let key = WellBeDate.todayString()
        mutatePersisted { state in
            var next = state
            let current = next.summaries[key] ?? DailySummary(date: key)
            var updated = transform(current)
            updated.date = key
            updated.updatedAtEpochMs = Int64(Date().timeIntervalSince1970 * 1000)
            updated.pendingCloudSync = true
            next.summaries[key] = updated
            return next
        }
    }

    private func mutatePersisted(_ transform: (WellBePersistedState) -> WellBePersistedState) {
        let next = transform(persisted)
        store.save(next)
        let todaySummary = store.todaySummary(in: next)
        let calc = WellBeScoreCalculator.calculate(
            summary: todaySummary,
            habits: next.habits,
            weights: next.scoreWeights,
            goals: next.routineGoals
        )
        self.persisted = next
        self.today = todaySummary
        self.breakdown = calc
        #if canImport(WidgetKit)
        WidgetCenter.shared.reloadAllTimelines()
        #endif
    }
}
