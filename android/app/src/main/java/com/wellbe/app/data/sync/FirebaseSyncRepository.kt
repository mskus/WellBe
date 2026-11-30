package com.wellbe.app.data.sync

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.wellbe.app.data.model.AppUsageItem
import com.wellbe.app.data.model.CheckInEntry
import com.wellbe.app.data.model.DailySummary
import com.wellbe.app.data.model.DataVerificationStatus
import com.wellbe.app.data.model.DigitalBalanceSummary
import com.wellbe.app.data.model.HabitFrequency
import com.wellbe.app.data.model.HabitItem
import com.wellbe.app.data.model.HabitStatus
import com.wellbe.app.data.model.HealthSummary
import com.wellbe.app.data.model.ReductionDailyEntry
import com.wellbe.app.data.model.ReductionSettings
import com.wellbe.app.data.model.ScoreBreakdown
import com.wellbe.app.data.model.ScoreDomain
import com.wellbe.app.data.model.ScoreWeights
import kotlinx.coroutines.tasks.await

data class CloudSyncStatus(
    val firebaseConfigured: Boolean,
    val signedInUid: String?,
    val signedInEmail: String?,
    val lastSyncMessage: String
)

data class RemoteWellBePayload(
    val summaries: Map<String, DailySummary>,
    val habits: List<HabitItem>,
    val scoreWeights: ScoreWeights?,
    val scoreWeightsUpdatedAtEpochMs: Long
)

/**
 * Bidirectional Firebase Auth + UID-locked Cloud Firestore synchronization.
 * - Works safely when google-services.json is absent (local-only mode).
 * - Uses the exact nested Firestore document contract shared with macOS.
 * - Never sends full URLs, page titles, window titles, raw sensor samples, or minute-by-minute events.
 * - Sensitive reduction fields are only synced when syncSensitiveToCloud == true.
 */
class FirebaseSyncRepository(private val context: Context) {

    fun isConfigured(): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    fun currentStatus(lastMessage: String = "Hazır"): CloudSyncStatus {
        if (!isConfigured()) {
            return CloudSyncStatus(
                firebaseConfigured = false,
                signedInUid = null,
                signedInEmail = null,
                lastSyncMessage = "Yerel mod (google-services.json eklenmedi)"
            )
        }
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        return CloudSyncStatus(
            firebaseConfigured = true,
            signedInUid = user?.uid,
            signedInEmail = user?.email,
            lastSyncMessage = lastMessage
        )
    }

    suspend fun signInWithEmail(email: String, password: String): Result<String> {
        if (!isConfigured()) return Result.failure(IllegalStateException("Firebase yapılandırılmadı"))
        return runCatching {
            val result = FirebaseAuth.getInstance().signInWithEmailAndPassword(email.trim(), password).await()
            result.user?.uid ?: error("Oturum açılamadı")
        }
    }

    fun signOut() {
        if (isConfigured()) {
            runCatching { FirebaseAuth.getInstance().signOut() }
        }
    }

    suspend fun pullRemoteState(allowSensitiveSync: Boolean): Result<RemoteWellBePayload> {
        if (!isConfigured()) return Result.failure(IllegalStateException("Firebase yapılandırılmadı"))
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: return Result.failure(IllegalStateException("Oturum açılmadı"))

        return runCatching {
            val db = FirebaseFirestore.getInstance()
            val userRef = db.collection("users").document(uid)

            val summarySnap = userRef.collection("dailySummaries").get().await()
            val remoteSummaries = linkedMapOf<String, DailySummary>()
            for (doc in summarySnap.documents) {
                parseDailySummary(doc, allowSensitiveSync)?.let { remoteSummaries[it.date] = it }
            }

            val habitsSnap = userRef.collection("habits").get().await()
            val remoteHabits = habitsSnap.documents.mapNotNull { parseHabit(it) }

            val weightsDoc = userRef.collection("settings").document("scoreWeights").get().await()
            val (weights, weightsTs) = parseScoreWeights(weightsDoc)

            RemoteWellBePayload(
                summaries = remoteSummaries,
                habits = remoteHabits,
                scoreWeights = weights,
                scoreWeightsUpdatedAtEpochMs = weightsTs
            )
        }
    }

    suspend fun pushDailySummary(
        summary: DailySummary,
        breakdown: ScoreBreakdown,
        reductionSettings: ReductionSettings
    ): Result<Unit> {
        if (!isConfigured()) return Result.failure(IllegalStateException("Firebase yapılandırılmadı"))
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: return Result.failure(IllegalStateException("Oturum açılmadı"))

        return runCatching {
            val db = FirebaseFirestore.getInstance()
            val digitalMap = hashMapOf<String, Any?>(
                "androidActiveMinutes" to summary.digitalBalance.androidActiveMinutes,
                "androidSocialMinutes" to summary.digitalBalance.androidSocialMinutes,
                "androidTopApps" to summary.digitalBalance.androidTopApps.take(5).map { "${it.label}:${it.minutes}" },
                "androidStatus" to summary.digitalBalance.androidStatus.name.lowercase(),
                "androidUpdatedAtEpochMs" to summary.digitalBalance.androidUpdatedAtEpochMs
            )
            // Preserve macOS fields when already merged locally so merge writes stay consistent.
            if (summary.digitalBalance.macActiveMinutes != null) {
                digitalMap["macActiveMinutes"] = summary.digitalBalance.macActiveMinutes
                digitalMap["macSocialMinutes"] = summary.digitalBalance.macSocialMinutes
                digitalMap["macTopApps"] = summary.digitalBalance.macTopApps.take(5)
                digitalMap["macTopDomains"] = summary.digitalBalance.macTopDomains.take(5)
                digitalMap["macStatus"] = summary.digitalBalance.macStatus.name.lowercase()
                digitalMap["macUpdatedAtEpochMs"] = summary.digitalBalance.macUpdatedAtEpochMs
            }

            val payload = hashMapOf<String, Any?>(
                "date" to summary.date,
                "updatedAtEpochMs" to summary.updatedAtEpochMs,
                "score" to mapOf(
                    "value" to breakdown.totalScore,
                    "missingDomains" to breakdown.missingDomains.map { it.name.lowercase() },
                    "domainScores" to breakdown.details.associate { it.domain.name.lowercase() to it.score }
                ),
                "checkIn" to mapOf(
                    "moodLevel" to summary.checkIn.moodLevel,
                    "energyLevel" to summary.checkIn.energyLevel,
                    "sleepQualityLevel" to summary.checkIn.sleepQualityLevel,
                    "note" to summary.checkIn.note.take(200),
                    "recordedAtEpochMs" to summary.checkIn.recordedAtEpochMs
                ),
                "healthSummary" to mapOf(
                    "steps" to summary.health.steps,
                    "sleepMinutes" to summary.health.sleepMinutes,
                    "exerciseMinutes" to summary.health.exerciseMinutes,
                    "distanceMeters" to summary.health.distanceMeters,
                    "totalCaloriesKcal" to summary.health.totalCaloriesKcal,
                    "avgHeartRateBpm" to summary.health.avgHeartRateBpm,
                    "restingHeartRateBpm" to summary.health.restingHeartRateBpm,
                    "oxygenSaturationPct" to summary.health.oxygenSaturationPct,
                    "sourceLabel" to summary.health.sourceLabel,
                    "sourcePackage" to summary.health.sourcePackage,
                    "verificationStatus" to summary.health.verificationStatus.name.lowercase(),
                    "lastSyncedEpochMs" to summary.health.lastSyncedEpochMs
                ),
                "digitalBalance" to digitalMap,
                "taskStatuses" to summary.taskStatuses.mapValues { it.value.name.lowercase() }
            )

            // Sensitive reduction records are ONLY synced if the user explicitly opts in.
            if (reductionSettings.syncSensitiveToCloud) {
                payload["reductionSummary"] = mapOf(
                    "smokingCount" to summary.reduction.smokingCount,
                    "smokingCravingLevel" to summary.reduction.smokingCravingLevel,
                    "smokingTrigger" to summary.reduction.smokingTrigger.take(120),
                    "masturbationCount" to summary.reduction.masturbationCount,
                    "masturbationCravingLevel" to summary.reduction.masturbationCravingLevel,
                    "masturbationTrigger" to summary.reduction.masturbationTrigger.take(120),
                    "syncSensitiveToCloud" to true
                )
            }

            db.collection("users")
                .document(uid)
                .collection("dailySummaries")
                .document(summary.date)
                .set(payload, SetOptions.merge())
                .await()
        }
    }

    suspend fun pushSettingsAndHabits(
        habits: List<HabitItem>,
        weights: ScoreWeights,
        weightsUpdatedAtEpochMs: Long
    ): Result<Unit> {
        if (!isConfigured()) return Result.failure(IllegalStateException("Firebase yapılandırılmadı"))
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: return Result.failure(IllegalStateException("Oturum açılmadı"))

        return runCatching {
            val db = FirebaseFirestore.getInstance()
            val userRef = db.collection("users").document(uid)
            userRef.collection("settings").document("scoreWeights")
                .set(
                    mapOf(
                        ScoreDomain.MOOD.name.lowercase() to weights.mood,
                        ScoreDomain.SLEEP.name.lowercase() to weights.sleep,
                        ScoreDomain.MOVEMENT.name.lowercase() to weights.movement,
                        ScoreDomain.TASKS.name.lowercase() to weights.tasks,
                        ScoreDomain.DIGITAL_BALANCE.name.lowercase() to weights.digitalBalance,
                        "updatedAtEpochMs" to weightsUpdatedAtEpochMs
                    ),
                    SetOptions.merge()
                ).await()

            habits.forEach { habit ->
                userRef.collection("habits").document(habit.id)
                    .set(
                        mapOf(
                            "id" to habit.id,
                            "title" to habit.title,
                            "iconKey" to habit.iconKey,
                            "frequency" to habit.frequency.name.lowercase(),
                            "reminderTime" to habit.reminderTime,
                            "isArchived" to habit.isArchived,
                            "updatedAtEpochMs" to habit.updatedAtEpochMs
                        ),
                        SetOptions.merge()
                    ).await()
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseDailySummary(doc: DocumentSnapshot, allowSensitiveSync: Boolean): DailySummary? {
        val date = doc.getString("date") ?: doc.id
        if (!Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(date)) return null
        val updatedAt = doc.getLong("updatedAtEpochMs") ?: 0L

        val checkInMap = doc.get("checkIn") as? Map<String, Any?>
        val checkIn = CheckInEntry(
            moodLevel = (checkInMap?.get("moodLevel") as? Number)?.toInt(),
            energyLevel = (checkInMap?.get("energyLevel") as? Number)?.toInt(),
            sleepQualityLevel = (checkInMap?.get("sleepQualityLevel") as? Number)?.toInt(),
            note = (checkInMap?.get("note") as? String).orEmpty(),
            recordedAtEpochMs = (checkInMap?.get("recordedAtEpochMs") as? Number)?.toLong() ?: 0L
        )

        val healthMap = doc.get("healthSummary") as? Map<String, Any?>
        val health = HealthSummary(
            steps = (healthMap?.get("steps") as? Number)?.toLong(),
            sleepMinutes = (healthMap?.get("sleepMinutes") as? Number)?.toInt(),
            exerciseMinutes = (healthMap?.get("exerciseMinutes") as? Number)?.toInt(),
            distanceMeters = (healthMap?.get("distanceMeters") as? Number)?.toDouble(),
            totalCaloriesKcal = (healthMap?.get("totalCaloriesKcal") as? Number)?.toDouble(),
            avgHeartRateBpm = (healthMap?.get("avgHeartRateBpm") as? Number)?.toInt(),
            restingHeartRateBpm = (healthMap?.get("restingHeartRateBpm") as? Number)?.toInt(),
            oxygenSaturationPct = (healthMap?.get("oxygenSaturationPct") as? Number)?.toDouble(),
            sourceLabel = (healthMap?.get("sourceLabel") as? String) ?: "Eksik",
            sourcePackage = healthMap?.get("sourcePackage") as? String,
            verificationStatus = parseVerificationStatus(healthMap?.get("verificationStatus") as? String),
            lastSyncedEpochMs = (healthMap?.get("lastSyncedEpochMs") as? Number)?.toLong()
        )

        val digitalMap = doc.get("digitalBalance") as? Map<String, Any?>
        val androidTopAppsRaw = (digitalMap?.get("androidTopApps") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val androidTopApps = androidTopAppsRaw.mapNotNull { entry ->
            val parts = entry.split(":")
            val label = parts.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val minutes = parts.getOrNull(1)?.toIntOrNull() ?: 0
            AppUsageItem(packageName = label, label = label, minutes = minutes)
        }
        val digital = DigitalBalanceSummary(
            androidActiveMinutes = (digitalMap?.get("androidActiveMinutes") as? Number)?.toInt(),
            androidSocialMinutes = (digitalMap?.get("androidSocialMinutes") as? Number)?.toInt(),
            androidTopApps = androidTopApps,
            androidStatus = parseVerificationStatus(digitalMap?.get("androidStatus") as? String),
            androidUpdatedAtEpochMs = (digitalMap?.get("androidUpdatedAtEpochMs") as? Number)?.toLong() ?: 0L,
            macActiveMinutes = (digitalMap?.get("macActiveMinutes") as? Number)?.toInt(),
            macSocialMinutes = (digitalMap?.get("macSocialMinutes") as? Number)?.toInt(),
            macTopApps = (digitalMap?.get("macTopApps") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            macTopDomains = (digitalMap?.get("macTopDomains") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            macStatus = parseVerificationStatus(digitalMap?.get("macStatus") as? String),
            macUpdatedAtEpochMs = (digitalMap?.get("macUpdatedAtEpochMs") as? Number)?.toLong() ?: 0L,
            lastSyncedEpochMs = updatedAt.takeIf { it > 0L }
        )

        val tasksMap = doc.get("taskStatuses") as? Map<String, Any?>
        val tasks = tasksMap.orEmpty().mapNotNull { (k, v) ->
            val status = parseHabitStatus(v as? String) ?: return@mapNotNull null
            k to status
        }.toMap()

        val reductionMap = if (allowSensitiveSync) doc.get("reductionSummary") as? Map<String, Any?> else null
        val reduction = if (reductionMap != null && reductionMap["syncSensitiveToCloud"] == true) {
            ReductionDailyEntry(
                smokingCount = (reductionMap["smokingCount"] as? Number)?.toInt(),
                smokingCravingLevel = (reductionMap["smokingCravingLevel"] as? Number)?.toInt(),
                smokingTrigger = (reductionMap["smokingTrigger"] as? String).orEmpty(),
                masturbationCount = (reductionMap["masturbationCount"] as? Number)?.toInt(),
                masturbationCravingLevel = (reductionMap["masturbationCravingLevel"] as? Number)?.toInt(),
                masturbationTrigger = (reductionMap["masturbationTrigger"] as? String).orEmpty()
            )
        } else {
            ReductionDailyEntry()
        }

        return DailySummary(
            date = date,
            updatedAtEpochMs = updatedAt,
            checkIn = checkIn,
            health = health,
            digitalBalance = digital,
            taskStatuses = tasks,
            reduction = reduction,
            pendingCloudSync = false
        )
    }

    private fun parseHabit(doc: DocumentSnapshot): HabitItem? {
        val title = doc.getString("title")?.takeIf { it.isNotBlank() } ?: return null
        val id = doc.getString("id") ?: doc.id
        val freq = when (doc.getString("frequency")?.lowercase()) {
            "once" -> HabitFrequency.ONCE
            "weekdays" -> HabitFrequency.WEEKDAYS
            "weekly" -> HabitFrequency.WEEKLY
            else -> HabitFrequency.DAILY
        }
        return HabitItem(
            id = id,
            title = title,
            iconKey = doc.getString("iconKey") ?: "check",
            frequency = freq,
            reminderTime = doc.getString("reminderTime"),
            isArchived = doc.getBoolean("isArchived") ?: false,
            updatedAtEpochMs = doc.getLong("updatedAtEpochMs") ?: 0L
        )
    }

    private fun parseScoreWeights(doc: DocumentSnapshot): Pair<ScoreWeights?, Long> {
        if (!doc.exists()) return null to 0L
        val mood = doc.getLong("mood")?.toInt() ?: return null to 0L
        val sleep = doc.getLong("sleep")?.toInt() ?: 20
        val movement = doc.getLong("movement")?.toInt() ?: 20
        val tasks = doc.getLong("tasks")?.toInt() ?: 20
        val digital = doc.getLong("digital_balance")?.toInt()
            ?: doc.getLong("digitalBalance")?.toInt()
            ?: 20
        val ts = doc.getLong("updatedAtEpochMs") ?: 0L
        return ScoreWeights(mood, sleep, movement, tasks, digital) to ts
    }

    private fun parseVerificationStatus(raw: String?): DataVerificationStatus = when (raw?.lowercase()) {
        "verified" -> DataVerificationStatus.VERIFIED
        "manual" -> DataVerificationStatus.MANUAL
        "demo" -> DataVerificationStatus.DEMO
        else -> DataVerificationStatus.MISSING
    }

    private fun parseHabitStatus(raw: String?): HabitStatus? = when (raw?.lowercase()) {
        "completed" -> HabitStatus.COMPLETED
        "partial" -> HabitStatus.PARTIAL
        "skipped" -> HabitStatus.SKIPPED
        "not_done", "notdone" -> HabitStatus.NOT_DONE
        else -> null
    }
}
