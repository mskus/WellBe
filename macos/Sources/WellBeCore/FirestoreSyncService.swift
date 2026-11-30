import Foundation

public struct FirebaseMacConfig: Codable, Equatable {
    public var projectId: String
    public var webApiKey: String

    public var isValid: Bool {
        !projectId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
        !webApiKey.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    public init(projectId: String = "", webApiKey: String = "") {
        self.projectId = projectId
        self.webApiKey = webApiKey
    }
}

public struct FirebaseAuthSession: Codable, Equatable {
    public let uid: String
    public let email: String
    public let idToken: String
}

public struct RemoteWellBePayload {
    public let summaries: [String: DailySummary]
    public let habits: [HabitItem]
    public let scoreWeights: ScoreWeights?
    public let scoreWeightsUpdatedAtEpochMs: Int64
}

/// Bidirectional Firebase Auth + UID-locked Firestore REST sync client for macOS.
/// Uses the exact nested Firestore document contract shared with Android's FirebaseSyncRepository.
/// Keeps zero credentials in the repository and only syncs sensitive reduction fields if explicitly enabled.
public final class FirestoreSyncService {
    private let session: URLSession = .shared

    public init() {}

    public func signIn(config: FirebaseMacConfig, email: String, password: String) async throws -> FirebaseAuthSession {
        guard config.isValid else {
            throw NSError(domain: "WellBeSync", code: 1, userInfo: [NSLocalizedDescriptionKey: "Firebase Project ID ve API Key gerekli."])
        }
        guard let url = URL(string: "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=\(config.webApiKey)") else {
            throw URLError(.badURL)
        }

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "email": email.trimmingCharacters(in: .whitespacesAndNewlines),
            "password": password,
            "returnSecureToken": true
        ]
        req.httpBody = try JSONSerialization.data(withJSONObject: body)

        let (data, response) = try await session.data(for: req)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
            throw NSError(domain: "WellBeSync", code: 2, userInfo: [NSLocalizedDescriptionKey: "Firebase oturum açma başarısız."])
        }
        let json = try JSONSerialization.jsonObject(with: data) as? [String: Any]
        guard let uid = json?["localId"] as? String,
              let idToken = json?["idToken"] as? String else {
            throw NSError(domain: "WellBeSync", code: 3, userInfo: [NSLocalizedDescriptionKey: "Geçersiz oturum yanıtı."])
        }
        return FirebaseAuthSession(uid: uid, email: email, idToken: idToken)
    }

    public func pullRemoteState(
        config: FirebaseMacConfig,
        auth: FirebaseAuthSession,
        allowSensitiveSync: Bool
    ) async throws -> RemoteWellBePayload {
        let base = "https://firestore.googleapis.com/v1/projects/\(config.projectId)/databases/(default)/documents/users/\(auth.uid)"

        // 1. Daily summaries
        let summaryDocs = try await fetchCollection(urlString: "\(base)/dailySummaries", idToken: auth.idToken)
        var summaries: [String: DailySummary] = [:]
        for doc in summaryDocs {
            if let parsed = parseDailySummary(doc: doc, allowSensitiveSync: allowSensitiveSync) {
                summaries[parsed.date] = parsed
            }
        }

        // 2. Habits
        let habitDocs = try await fetchCollection(urlString: "\(base)/habits", idToken: auth.idToken)
        let habits = habitDocs.compactMap { parseHabit(doc: $0) }

        // 3. Score weights
        let (weights, weightsTs) = try await fetchScoreWeights(urlString: "\(base)/settings/scoreWeights", idToken: auth.idToken)

        return RemoteWellBePayload(
            summaries: summaries,
            habits: habits,
            scoreWeights: weights,
            scoreWeightsUpdatedAtEpochMs: weightsTs
        )
    }

    /// Pushes ONLY daily summary fields matching the shared Android <-> macOS nested schema.
    /// Never sends full URLs, window titles, page titles, raw sensor samples, or minute events.
    public func pushDailySummary(
        config: FirebaseMacConfig,
        auth: FirebaseAuthSession,
        summary: DailySummary,
        breakdown: ScoreBreakdown,
        reductionSettings: ReductionSettings
    ) async throws {
        let base = "https://firestore.googleapis.com/v1/projects/\(config.projectId)/databases/(default)/documents"
        var maskPaths = [
            "date",
            "updatedAtEpochMs",
            "score",
            "checkIn",
            "healthSummary",
            "digitalBalance",
            "taskStatuses"
        ]
        if reductionSettings.syncSensitiveToCloud {
            maskPaths.append("reductionSummary")
        }
        let maskQuery = maskPaths.map { "updateMask.fieldPaths=\($0)" }.joined(separator: "&")
        guard let url = URL(string: "\(base)/users/\(auth.uid)/dailySummaries/\(summary.date)?\(maskQuery)") else {
            throw URLError(.badURL)
        }

        var domainScoreFields: [String: Any] = [:]
        for detail in breakdown.details {
            domainScoreFields[detail.domain.firestoreKey] = detail.score.map(fsInt) ?? fsNull()
        }
        let scoreMap = fsMap([
            "value": breakdown.totalScore.map(fsInt) ?? fsNull(),
            "missingDomains": fsStringArray(breakdown.missingDomains.map(\.firestoreKey)),
            "domainScores": fsMap(domainScoreFields)
        ])

        let checkInMap = fsMap([
            "moodLevel": summary.checkIn.moodLevel.map(fsInt) ?? fsNull(),
            "energyLevel": summary.checkIn.energyLevel.map(fsInt) ?? fsNull(),
            "sleepQualityLevel": summary.checkIn.sleepQualityLevel.map(fsInt) ?? fsNull(),
            "note": fsString(String(summary.checkIn.note.prefix(200))),
            "recordedAtEpochMs": fsInt64(summary.checkIn.recordedAtEpochMs)
        ])

        let healthMap = fsMap([
            "steps": summary.health.steps.map(fsInt) ?? fsNull(),
            "sleepMinutes": summary.health.sleepMinutes.map(fsInt) ?? fsNull(),
            "exerciseMinutes": summary.health.exerciseMinutes.map(fsInt) ?? fsNull(),
            "distanceMeters": summary.health.distanceMeters.map(fsDouble) ?? fsNull(),
            "totalCaloriesKcal": summary.health.totalCaloriesKcal.map(fsDouble) ?? fsNull(),
            "avgHeartRateBpm": summary.health.avgHeartRateBpm.map(fsInt) ?? fsNull(),
            "restingHeartRateBpm": summary.health.restingHeartRateBpm.map(fsInt) ?? fsNull(),
            "oxygenSaturationPct": summary.health.oxygenSaturationPct.map(fsDouble) ?? fsNull(),
            "sourceLabel": fsString(summary.health.sourceLabel),
            "sourcePackage": summary.health.sourcePackage.map(fsString) ?? fsNull(),
            "verificationStatus": fsString(summary.health.verificationStatus.rawValue),
            "lastSyncedEpochMs": summary.health.lastSyncedEpochMs.map(fsInt64) ?? fsNull()
        ])

        let topMacApps = summary.digitalBalance.macTopApps.prefix(5).map { "\($0.name):\($0.minutes)" }
        let topMacDomains = summary.digitalBalance.macDomainSeconds
            .sorted { $0.value > $1.value }
            .prefix(5)
            .map { "\($0.key):\($0.value / 60)" }

        var digitalFields: [String: Any] = [
            "macActiveMinutes": summary.digitalBalance.macActiveMinutes.map(fsInt) ?? fsNull(),
            "macSocialMinutes": summary.digitalBalance.macSocialMinutes.map(fsInt) ?? fsNull(),
            "macTopApps": fsStringArray(topMacApps),
            "macTopDomains": fsStringArray(topMacDomains),
            "macStatus": fsString(summary.digitalBalance.macStatus.rawValue),
            "macUpdatedAtEpochMs": fsInt64(summary.digitalBalance.macUpdatedAtEpochMs)
        ]
        // Preserve already-merged Android telemetry so Mac writes never erase Android's phone usage.
        if let aMin = summary.digitalBalance.androidActiveMinutes {
            digitalFields["androidActiveMinutes"] = fsInt(aMin)
            digitalFields["androidSocialMinutes"] = summary.digitalBalance.androidSocialMinutes.map(fsInt) ?? fsNull()
            digitalFields["androidTopApps"] = fsStringArray(Array(summary.digitalBalance.androidTopApps.prefix(5)))
            digitalFields["androidStatus"] = fsString(summary.digitalBalance.androidStatus.rawValue)
            digitalFields["androidUpdatedAtEpochMs"] = fsInt64(summary.digitalBalance.androidUpdatedAtEpochMs)
        }

        var taskFields: [String: Any] = [:]
        for (habitId, status) in summary.taskStatuses {
            taskFields[habitId] = fsString(status.rawValue)
        }

        var fields: [String: Any] = [
            "date": fsString(summary.date),
            "updatedAtEpochMs": fsInt64(summary.updatedAtEpochMs),
            "score": scoreMap,
            "checkIn": checkInMap,
            "healthSummary": healthMap,
            "digitalBalance": fsMap(digitalFields),
            "taskStatuses": fsMap(taskFields)
        ]

        if reductionSettings.syncSensitiveToCloud {
            fields["reductionSummary"] = fsMap([
                "smokingCount": summary.reduction.smokingCount.map(fsInt) ?? fsNull(),
                "smokingCravingLevel": summary.reduction.smokingCravingLevel.map(fsInt) ?? fsNull(),
                "smokingTrigger": fsString(String(summary.reduction.smokingTrigger.prefix(120))),
                "masturbationCount": summary.reduction.masturbationCount.map(fsInt) ?? fsNull(),
                "masturbationCravingLevel": summary.reduction.masturbationCravingLevel.map(fsInt) ?? fsNull(),
                "masturbationTrigger": fsString(String(summary.reduction.masturbationTrigger.prefix(120))),
                "syncSensitiveToCloud": ["booleanValue": true]
            ])
        }

        var req = URLRequest(url: url)
        req.httpMethod = "PATCH"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue("Bearer \(auth.idToken)", forHTTPHeaderField: "Authorization")
        req.httpBody = try JSONSerialization.data(withJSONObject: ["fields": fields])

        let (_, response) = try await session.data(for: req)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
            throw NSError(domain: "WellBeSync", code: 4, userInfo: [NSLocalizedDescriptionKey: "Firestore eşitleme başarısız (kuralları/oturumu kontrol edin)."])
        }
    }

    public func pushSettingsAndHabits(
        config: FirebaseMacConfig,
        auth: FirebaseAuthSession,
        habits: [HabitItem],
        weights: ScoreWeights,
        weightsUpdatedAtEpochMs: Int64
    ) async throws {
        let base = "https://firestore.googleapis.com/v1/projects/\(config.projectId)/databases/(default)/documents/users/\(auth.uid)"

        if let weightsUrl = URL(string: "\(base)/settings/scoreWeights") {
            let fields: [String: Any] = [
                "mood": fsInt(weights.mood),
                "sleep": fsInt(weights.sleep),
                "movement": fsInt(weights.movement),
                "tasks": fsInt(weights.tasks),
                "digital_balance": fsInt(weights.digitalBalance),
                "updatedAtEpochMs": fsInt64(weightsUpdatedAtEpochMs)
            ]
            try await patchDocument(url: weightsUrl, idToken: auth.idToken, fields: fields)
        }

        for habit in habits {
            guard let hUrl = URL(string: "\(base)/habits/\(habit.id)") else { continue }
            let fields: [String: Any] = [
                "id": fsString(habit.id),
                "title": fsString(habit.title),
                "iconKey": fsString(habit.iconKey),
                "frequency": fsString(habit.frequency.rawValue),
                "reminderTime": habit.reminderTime.map(fsString) ?? fsNull(),
                "isArchived": ["booleanValue": habit.isArchived],
                "updatedAtEpochMs": fsInt64(habit.updatedAtEpochMs)
            ]
            try await patchDocument(url: hUrl, idToken: auth.idToken, fields: fields)
        }
    }

    // MARK: - Firestore REST Helpers

    private func patchDocument(url: URL, idToken: String, fields: [String: Any]) async throws {
        var req = URLRequest(url: url)
        req.httpMethod = "PATCH"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        req.httpBody = try JSONSerialization.data(withJSONObject: ["fields": fields])
        let (_, response) = try await session.data(for: req)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
            throw NSError(domain: "WellBeSync", code: 5, userInfo: [NSLocalizedDescriptionKey: "Ayar/alışkanlık eşitleme başarısız."])
        }
    }

    private func fetchCollection(urlString: String, idToken: String) async throws -> [[String: Any]] {
        guard let url = URL(string: urlString) else { return [] }
        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        let (data, response) = try await session.data(for: req)
        guard let http = response as? HTTPURLResponse else { return [] }
        if http.statusCode == 404 { return [] }
        guard (200...299).contains(http.statusCode) else {
            throw NSError(domain: "WellBeSync", code: 6, userInfo: [NSLocalizedDescriptionKey: "Firestore verisi okunamadı (HTTP \(http.statusCode))."])
        }
        let json = try JSONSerialization.jsonObject(with: data) as? [String: Any]
        return (json?["documents"] as? [[String: Any]]) ?? []
    }

    private func fetchScoreWeights(urlString: String, idToken: String) async throws -> (ScoreWeights?, Int64) {
        guard let url = URL(string: urlString) else { return (nil, 0) }
        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        let (data, response) = try await session.data(for: req)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
            return (nil, 0)
        }
        let json = try JSONSerialization.jsonObject(with: data) as? [String: Any]
        guard let fields = json?["fields"] as? [String: Any],
              let mood = readInt(fields["mood"]) else { return (nil, 0) }
        let weights = ScoreWeights(
            mood: mood,
            sleep: readInt(fields["sleep"]) ?? 20,
            movement: readInt(fields["movement"]) ?? 20,
            tasks: readInt(fields["tasks"]) ?? 20,
            digitalBalance: readInt(fields["digital_balance"]) ?? readInt(fields["digitalBalance"]) ?? 20
        )
        let ts = readInt64(fields["updatedAtEpochMs"]) ?? 0
        return (weights, ts)
    }

    private func parseDailySummary(doc: [String: Any], allowSensitiveSync: Bool) -> DailySummary? {
        guard let fields = doc["fields"] as? [String: Any] else { return nil }
        let docName = (doc["name"] as? String) ?? ""
        let docId = docName.split(separator: "/").last.map(String.init) ?? ""
        let date = readString(fields["date"]) ?? docId
        guard date.range(of: "^[0-9]{4}-[0-9]{2}-[0-9]{2}$", options: .regularExpression) != nil else { return nil }

        var summary = DailySummary(date: date)
        summary.updatedAtEpochMs = readInt64(fields["updatedAtEpochMs"]) ?? 0
        summary.pendingCloudSync = false

        if let cMap = readMap(fields["checkIn"]) {
            summary.checkIn = CheckInEntry(
                moodLevel: readInt(cMap["moodLevel"]),
                energyLevel: readInt(cMap["energyLevel"]),
                sleepQualityLevel: readInt(cMap["sleepQualityLevel"]),
                note: readString(cMap["note"]) ?? "",
                recordedAtEpochMs: readInt64(cMap["recordedAtEpochMs"]) ?? 0
            )
        }

        if let hMap = readMap(fields["healthSummary"]) {
            summary.health = HealthSummary(
                steps: readInt(hMap["steps"]),
                sleepMinutes: readInt(hMap["sleepMinutes"]),
                exerciseMinutes: readInt(hMap["exerciseMinutes"]),
                distanceMeters: readDouble(hMap["distanceMeters"]),
                totalCaloriesKcal: readDouble(hMap["totalCaloriesKcal"]),
                avgHeartRateBpm: readInt(hMap["avgHeartRateBpm"]),
                restingHeartRateBpm: readInt(hMap["restingHeartRateBpm"]),
                oxygenSaturationPct: readDouble(hMap["oxygenSaturationPct"]),
                sourceLabel: readString(hMap["sourceLabel"]) ?? "Eksik",
                sourcePackage: readString(hMap["sourcePackage"]),
                verificationStatus: DataVerificationStatus(rawValue: (readString(hMap["verificationStatus"]) ?? "missing").lowercased()) ?? .missing,
                lastSyncedEpochMs: readInt64(hMap["lastSyncedEpochMs"])
            )
        }

        if let dMap = readMap(fields["digitalBalance"]) {
            var digital = DigitalBalanceSummary()
            digital.androidActiveMinutes = readInt(dMap["androidActiveMinutes"])
            digital.androidSocialMinutes = readInt(dMap["androidSocialMinutes"])
            digital.androidTopApps = readStringArray(dMap["androidTopApps"])
            digital.androidStatus = DataVerificationStatus(rawValue: (readString(dMap["androidStatus"]) ?? "missing").lowercased()) ?? .missing
            digital.androidUpdatedAtEpochMs = readInt64(dMap["androidUpdatedAtEpochMs"]) ?? 0
            digital.macActiveMinutes = readInt(dMap["macActiveMinutes"])
            digital.macSocialMinutes = readInt(dMap["macSocialMinutes"])
            digital.macStatus = DataVerificationStatus(rawValue: (readString(dMap["macStatus"]) ?? "missing").lowercased()) ?? .missing
            digital.macUpdatedAtEpochMs = readInt64(dMap["macUpdatedAtEpochMs"]) ?? 0
            digital.lastSyncedEpochMs = summary.updatedAtEpochMs > 0 ? summary.updatedAtEpochMs : nil
            summary.digitalBalance = digital
        }

        if let tMap = readMap(fields["taskStatuses"]) {
            var statuses: [String: HabitStatus] = [:]
            for (k, v) in tMap {
                if let raw = readString(v), let st = HabitStatus(rawValue: raw.lowercased()) {
                    statuses[k] = st
                }
            }
            summary.taskStatuses = statuses
        }

        if allowSensitiveSync, let rMap = readMap(fields["reductionSummary"]), readBool(rMap["syncSensitiveToCloud"]) == true {
            var red = ReductionDailyEntry()
            red.smokingCount = readInt(rMap["smokingCount"])
            red.smokingCravingLevel = readInt(rMap["smokingCravingLevel"])
            red.smokingTrigger = readString(rMap["smokingTrigger"]) ?? ""
            red.masturbationCount = readInt(rMap["masturbationCount"])
            red.masturbationCravingLevel = readInt(rMap["masturbationCravingLevel"])
            red.masturbationTrigger = readString(rMap["masturbationTrigger"]) ?? ""
            summary.reduction = red
        }

        return summary
    }

    private func parseHabit(doc: [String: Any]) -> HabitItem? {
        guard let fields = doc["fields"] as? [String: Any],
              let title = readString(fields["title"]), !title.isEmpty else { return nil }
        let docId = ((doc["name"] as? String) ?? "").split(separator: "/").last.map(String.init) ?? UUID().uuidString
        let id = readString(fields["id"]) ?? docId
        let freq = HabitFrequency(rawValue: (readString(fields["frequency"]) ?? "daily").lowercased()) ?? .daily
        return HabitItem(
            id: id,
            title: title,
            iconKey: readString(fields["iconKey"]) ?? "checkmark.circle",
            frequency: freq,
            reminderTime: readString(fields["reminderTime"]),
            isArchived: readBool(fields["isArchived"]) ?? false,
            updatedAtEpochMs: readInt64(fields["updatedAtEpochMs"]) ?? 0
        )
    }

    private func fsString(_ value: String) -> [String: Any] { ["stringValue": value] }
    private func fsInt(_ value: Int) -> [String: Any] { ["integerValue": String(value)] }
    private func fsInt64(_ value: Int64) -> [String: Any] { ["integerValue": String(value)] }
    private func fsDouble(_ value: Double) -> [String: Any] { ["doubleValue": value] }
    private func fsNull() -> [String: Any] { ["nullValue": NSNull()] }
    private func fsMap(_ fields: [String: Any]) -> [String: Any] { ["mapValue": ["fields": fields]] }
    private func fsStringArray(_ values: [String]) -> [String: Any] {
        ["arrayValue": ["values": values.map { ["stringValue": $0] }]]
    }

    private func readString(_ raw: Any?) -> String? {
        (raw as? [String: Any])?["stringValue"] as? String
    }
    private func readInt(_ raw: Any?) -> Int? {
        if let s = (raw as? [String: Any])?["integerValue"] as? String { return Int(s) }
        if let n = (raw as? [String: Any])?["integerValue"] as? Int { return n }
        return nil
    }
    private func readInt64(_ raw: Any?) -> Int64? {
        if let s = (raw as? [String: Any])?["integerValue"] as? String { return Int64(s) }
        if let n = (raw as? [String: Any])?["integerValue"] as? Int64 { return n }
        return nil
    }
    private func readDouble(_ raw: Any?) -> Double? {
        if let d = (raw as? [String: Any])?["doubleValue"] as? Double { return d }
        if let i = readInt(raw) { return Double(i) }
        return nil
    }
    private func readBool(_ raw: Any?) -> Bool? {
        (raw as? [String: Any])?["booleanValue"] as? Bool
    }
    private func readMap(_ raw: Any?) -> [String: Any]? {
        ((raw as? [String: Any])?["mapValue"] as? [String: Any])?["fields"] as? [String: Any]
    }
    private func readStringArray(_ raw: Any?) -> [String] {
        guard let arr = ((raw as? [String: Any])?["arrayValue"] as? [String: Any])?["values"] as? [[String: Any]] else {
            return []
        }
        return arr.compactMap { $0["stringValue"] as? String }
    }
}

private extension ScoreDomain {
    var firestoreKey: String {
        switch self {
        case .mood: return "mood"
        case .sleep: return "sleep"
        case .movement: return "movement"
        case .tasks: return "tasks"
        case .digitalBalance: return "digital_balance"
        }
    }
}
