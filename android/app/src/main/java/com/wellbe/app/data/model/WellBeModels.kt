package com.wellbe.app.data.model

import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.roundToInt

@Serializable
enum class DataVerificationStatus(val labelTr: String) {
    VERIFIED("Doğrulandı"),
    MANUAL("Manuel"),
    MISSING("Eksik"),
    DEMO("Örnek / Demo")
}

@Serializable
enum class HabitStatus(val labelTr: String) {
    NOT_DONE("Yapılmadı"),
    PARTIAL("Kısmi"),
    COMPLETED("Tam"),
    SKIPPED("Atlandı")
}

@Serializable
enum class HabitFrequency(val labelTr: String) {
    ONCE("Tek seferlik"),
    DAILY("Günlük"),
    WEEKDAYS("Hafta içi"),
    WEEKLY("Haftalık")
}

@Serializable
enum class ScoreDomain(val labelTr: String) {
    MOOD("Ruh Hâli"),
    SLEEP("Uyku"),
    MOVEMENT("Hareket"),
    TASKS("Görevler"),
    DIGITAL_BALANCE("Dijital Denge")
}

@Serializable
data class ScoreWeights(
    val mood: Int = 20,
    val sleep: Int = 20,
    val movement: Int = 20,
    val tasks: Int = 20,
    val digitalBalance: Int = 20
) {
    fun weightFor(domain: ScoreDomain): Int = when (domain) {
        ScoreDomain.MOOD -> mood
        ScoreDomain.SLEEP -> sleep
        ScoreDomain.MOVEMENT -> movement
        ScoreDomain.TASKS -> tasks
        ScoreDomain.DIGITAL_BALANCE -> digitalBalance
    }
}

@Serializable
data class DomainScoreDetail(
    val domain: ScoreDomain,
    val score: Int?, // 0..100, null means missing (never auto-zeroed)
    val weightPercent: Int,
    val status: DataVerificationStatus,
    val explanation: String
)

@Serializable
data class ScoreBreakdown(
    val totalScore: Int?, // null if zero domains have data
    val details: List<DomainScoreDetail>,
    val missingDomains: List<ScoreDomain>
)

@Serializable
data class CheckInEntry(
    val moodLevel: Int? = null, // 1..5, supportive non-judgmental labels
    val energyLevel: Int? = null, // 1..5
    val sleepQualityLevel: Int? = null, // 1..5
    val note: String = "",
    val recordedAtEpochMs: Long = 0L
) {
    val hasAnyInput: Boolean
        get() = moodLevel != null || energyLevel != null || sleepQualityLevel != null
}

@Serializable
data class HealthRecordProbe(
    val id: String,
    val titleTr: String,
    val permissionGranted: Boolean,
    val recordCount: Int,
    val sourcePackages: List<String> = emptyList(),
    val prioritizedSource: String? = null,
    val summaryText: String = "Veri yok"
)

@Serializable
data class HealthSummary(
    val steps: Long? = null,
    val sleepMinutes: Int? = null,
    val exerciseMinutes: Int? = null,
    val distanceMeters: Double? = null,
    val totalCaloriesKcal: Double? = null,
    val avgHeartRateBpm: Int? = null,
    val restingHeartRateBpm: Int? = null,
    val oxygenSaturationPct: Double? = null,
    val sourceLabel: String = "Eksik",
    val sourcePackage: String? = null,
    val verificationStatus: DataVerificationStatus = DataVerificationStatus.MISSING,
    val lastSyncedEpochMs: Long? = null,
    val probes: List<HealthRecordProbe> = emptyList()
)

@Serializable
data class AppUsageItem(
    val packageName: String,
    val label: String,
    val minutes: Int,
    val isSocial: Boolean = false
)

@Serializable
data class DigitalBalanceSummary(
    val androidActiveMinutes: Int? = null,
    val androidSocialMinutes: Int? = null,
    val androidTopApps: List<AppUsageItem> = emptyList(),
    val androidStatus: DataVerificationStatus = DataVerificationStatus.MISSING,
    val androidUpdatedAtEpochMs: Long = 0L,
    val macActiveMinutes: Int? = null,
    val macSocialMinutes: Int? = null,
    val macTopApps: List<String> = emptyList(),
    val macTopDomains: List<String> = emptyList(),
    val macStatus: DataVerificationStatus = DataVerificationStatus.MISSING,
    val macUpdatedAtEpochMs: Long = 0L,
    val lastSyncedEpochMs: Long? = null
)

@Serializable
data class HabitItem(
    val id: String,
    val title: String,
    val iconKey: String = "check",
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    val reminderTime: String? = null, // HH:mm
    val isArchived: Boolean = false,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class ReductionDailyEntry(
    val smokingCount: Int? = null,
    val smokingCravingLevel: Int? = null, // 1..5
    val smokingTrigger: String = "",
    val masturbationCount: Int? = null,
    val masturbationCravingLevel: Int? = null, // 1..5
    val masturbationTrigger: String = ""
)

@Serializable
data class ReductionSettings(
    val trackSmoking: Boolean = true,
    val smokingBaselineDaily: Int = 15,
    val smokingTargetDaily: Int = 5,
    val cigarettePackPriceTry: Double = 75.0,
    val cigarettesPerPack: Int = 20,
    val trackMasturbation: Boolean = true,
    val masturbationWeeklyTarget: Int = 2,
    val showSensitiveInWidget: Boolean = false,
    val syncSensitiveToCloud: Boolean = false
)

@Serializable
data class RoutineGoals(
    val stepTarget: Int = 8000,
    val sleepTargetMinutes: Int = 450, // 7h 30m
    val exerciseTargetMinutes: Int = 30,
    val bedtimeTarget: String = "23:30",
    val wakeTarget: String = "07:00",
    val gentleReminderEnabled: Boolean = true,
    val socialMediaDailyLimitMinutes: Int = 60,
    val totalScreenTargetMinutes: Int = 240
)

@Serializable
data class DigitalTrackingSettings(
    val paused: Boolean = false,
    val socialPackages: List<String> = listOf(
        "com.instagram.android",
        "com.twitter.android",
        "com.zhiliaoapp.musically",
        "com.google.android.youtube",
        "com.reddit.frontpage"
    ),
    val excludedPackages: List<String> = listOf("com.wellbe.app")
)

@Serializable
data class DailySummary(
    val date: String = LocalDate.now().toString(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val checkIn: CheckInEntry = CheckInEntry(),
    val health: HealthSummary = HealthSummary(),
    val digitalBalance: DigitalBalanceSummary = DigitalBalanceSummary(),
    val taskStatuses: Map<String, HabitStatus> = emptyMap(),
    val reduction: ReductionDailyEntry = ReductionDailyEntry(),
    val pendingCloudSync: Boolean = true
)

@Serializable
data class WellBePersistedState(
    val summaries: Map<String, DailySummary> = emptyMap(),
    val habits: List<HabitItem> = defaultHabits(),
    val scoreWeights: ScoreWeights = ScoreWeights(),
    val scoreWeightsUpdatedAtEpochMs: Long = 0L,
    val routineGoals: RoutineGoals = RoutineGoals(),
    val reductionSettings: ReductionSettings = ReductionSettings(),
    val digitalSettings: DigitalTrackingSettings = DigitalTrackingSettings(),
    val preferredHealthSourcePackage: String = "com.xiaomi.wearable"
) {
    companion object {
        fun defaultHabits(): List<HabitItem> = listOf(
            HabitItem("sleep_routine", "Yatma rutini (ekransız 20 dk)", "bedtime", HabitFrequency.DAILY, "23:00"),
            HabitItem("movement_walk", "Hareket / yürüyüş", "directions_walk", HabitFrequency.DAILY, "18:00"),
            HabitItem("water_focus", "Gün içi su ve mola", "water_drop", HabitFrequency.DAILY, "14:00")
        )
    }
}

/**
 * Deterministic bidirectional conflict resolver shared conceptually with macOS.
 * - Preserves offline-only days on both sides.
 * - Resolves shared user fields (checkIn, taskStatuses, reduction) by update timestamp.
 * - Preserves platform-owned telemetry (Android phone/Health Connect vs Mac active/social)
 *   so neither device wipes the other's metrics.
 */
object WellBeSyncMerger {
    fun mergeDailySummary(
        local: DailySummary,
        remote: DailySummary,
        allowSensitiveSync: Boolean
    ): DailySummary {
        val localNewer = local.updatedAtEpochMs >= remote.updatedAtEpochMs

        val mergedCheckIn = when {
            !local.checkIn.hasAnyInput && remote.checkIn.hasAnyInput -> remote.checkIn
            local.checkIn.hasAnyInput && !remote.checkIn.hasAnyInput -> local.checkIn
            local.checkIn.recordedAtEpochMs > remote.checkIn.recordedAtEpochMs -> local.checkIn
            remote.checkIn.recordedAtEpochMs > local.checkIn.recordedAtEpochMs -> remote.checkIn
            else -> if (localNewer) local.checkIn else remote.checkIn
        }

        val mergedHealth = mergeHealth(local.health, remote.health, localNewer)

        val useLocalAndroid = when {
            local.digitalBalance.androidActiveMinutes != null && remote.digitalBalance.androidActiveMinutes == null -> true
            local.digitalBalance.androidActiveMinutes == null && remote.digitalBalance.androidActiveMinutes != null -> false
            else -> local.digitalBalance.androidUpdatedAtEpochMs >= remote.digitalBalance.androidUpdatedAtEpochMs
        }
        val useLocalMac = when {
            local.digitalBalance.macActiveMinutes != null && remote.digitalBalance.macActiveMinutes == null -> true
            local.digitalBalance.macActiveMinutes == null && remote.digitalBalance.macActiveMinutes != null -> false
            else -> local.digitalBalance.macUpdatedAtEpochMs >= remote.digitalBalance.macUpdatedAtEpochMs
        }

        val mergedDigital = DigitalBalanceSummary(
            androidActiveMinutes = if (useLocalAndroid) local.digitalBalance.androidActiveMinutes else remote.digitalBalance.androidActiveMinutes,
            androidSocialMinutes = if (useLocalAndroid) local.digitalBalance.androidSocialMinutes else remote.digitalBalance.androidSocialMinutes,
            androidTopApps = if (useLocalAndroid) local.digitalBalance.androidTopApps else remote.digitalBalance.androidTopApps,
            androidStatus = if (useLocalAndroid) local.digitalBalance.androidStatus else remote.digitalBalance.androidStatus,
            androidUpdatedAtEpochMs = maxOf(local.digitalBalance.androidUpdatedAtEpochMs, remote.digitalBalance.androidUpdatedAtEpochMs),
            macActiveMinutes = if (useLocalMac) local.digitalBalance.macActiveMinutes else remote.digitalBalance.macActiveMinutes,
            macSocialMinutes = if (useLocalMac) local.digitalBalance.macSocialMinutes else remote.digitalBalance.macSocialMinutes,
            macTopApps = if (useLocalMac) local.digitalBalance.macTopApps else remote.digitalBalance.macTopApps,
            macTopDomains = if (useLocalMac) local.digitalBalance.macTopDomains else remote.digitalBalance.macTopDomains,
            macStatus = if (useLocalMac) local.digitalBalance.macStatus else remote.digitalBalance.macStatus,
            macUpdatedAtEpochMs = maxOf(local.digitalBalance.macUpdatedAtEpochMs, remote.digitalBalance.macUpdatedAtEpochMs),
            lastSyncedEpochMs = maxOf(local.digitalBalance.lastSyncedEpochMs ?: 0L, remote.digitalBalance.lastSyncedEpochMs ?: 0L).takeIf { it > 0L }
        )

        val mergedTasks = if (localNewer) {
            remote.taskStatuses + local.taskStatuses
        } else {
            local.taskStatuses + remote.taskStatuses
        }

        val mergedReduction = if (!allowSensitiveSync) {
            local.reduction
        } else if (localNewer) {
            local.reduction
        } else {
            remote.reduction
        }

        val mergedUpdatedAt = maxOf(local.updatedAtEpochMs, remote.updatedAtEpochMs)
        val merged = DailySummary(
            date = local.date,
            updatedAtEpochMs = mergedUpdatedAt,
            checkIn = mergedCheckIn,
            health = mergedHealth,
            digitalBalance = mergedDigital,
            taskStatuses = mergedTasks,
            reduction = mergedReduction,
            pendingCloudSync = false
        )
        // Push back to Firestore if local had unsynced changes or merged state differs from remote.
        val needsPush = local.pendingCloudSync ||
            merged.checkIn != remote.checkIn ||
            merged.taskStatuses != remote.taskStatuses ||
            merged.digitalBalance.androidActiveMinutes != remote.digitalBalance.androidActiveMinutes ||
            merged.health.steps != remote.health.steps ||
            merged.health.sleepMinutes != remote.health.sleepMinutes ||
            (allowSensitiveSync && merged.reduction != remote.reduction)

        return merged.copy(pendingCloudSync = needsPush)
    }

    private fun mergeHealth(local: HealthSummary, remote: HealthSummary, localNewer: Boolean): HealthSummary {
        if (local.verificationStatus == DataVerificationStatus.VERIFIED && remote.verificationStatus != DataVerificationStatus.VERIFIED) {
            return local
        }
        if (remote.verificationStatus == DataVerificationStatus.VERIFIED && local.verificationStatus != DataVerificationStatus.VERIFIED) {
            return remote.copy(probes = local.probes)
        }
        val localTs = local.lastSyncedEpochMs ?: 0L
        val remoteTs = remote.lastSyncedEpochMs ?: 0L
        return when {
            localTs > remoteTs -> local
            remoteTs > localTs -> remote.copy(probes = local.probes)
            localNewer -> local
            else -> remote.copy(probes = local.probes)
        }
    }

    fun mergeHabits(local: List<HabitItem>, remote: List<HabitItem>): List<HabitItem> {
        val byId = linkedMapOf<String, HabitItem>()
        local.forEach { byId[it.id] = it }
        remote.forEach { rem ->
            val cur = byId[rem.id]
            if (cur == null || rem.updatedAtEpochMs > cur.updatedAtEpochMs) {
                byId[rem.id] = rem
            }
        }
        return byId.values.toList()
    }
}

object WellBeScoreCalculator {
    fun moodLabelTr(level: Int): String = when (level) {
        1 -> "Zorlu"
        2 -> "Düşük"
        3 -> "Dengeli"
        4 -> "İyi"
        5 -> "Canlı"
        else -> "Belirtilmedi"
    }

    fun calculate(
        summary: DailySummary,
        habits: List<HabitItem>,
        weights: ScoreWeights,
        goals: RoutineGoals
    ): ScoreBreakdown {
        val details = mutableListOf<DomainScoreDetail>()

        // 1. Mood / self check-in (supportive scale: even a tough day has a base of 35, never "0 = failure")
        val moodScore: Int? = if (summary.checkIn.hasAnyInput) {
            val values = listOfNotNull(
                summary.checkIn.moodLevel,
                summary.checkIn.energyLevel,
                summary.checkIn.sleepQualityLevel
            )
            val avg = values.average() // 1..5
            (35.0 + ((avg - 1.0) / 4.0) * 65.0).roundToInt().coerceIn(0, 100)
        } else null
        details += DomainScoreDetail(
            domain = ScoreDomain.MOOD,
            score = moodScore,
            weightPercent = weights.mood,
            status = if (moodScore != null) DataVerificationStatus.MANUAL else DataVerificationStatus.MISSING,
            explanation = if (moodScore != null) {
                val moodText = summary.checkIn.moodLevel?.let { moodLabelTr(it) } ?: "Kayıtlı"
                "Öz değerlendirme: $moodText (destekleyici ölçek)"
            } else {
                "Bugün check-in girilmedi (puan dışarıda bırakıldı)"
            }
        )

        // 2. Sleep
        val sleepMin = summary.health.sleepMinutes
        val sleepScore = sleepMin?.let {
            val ratio = it.toDouble() / goals.sleepTargetMinutes.coerceAtLeast(1)
            (ratio.coerceIn(0.0, 1.0) * 100.0).roundToInt()
        }
        details += DomainScoreDetail(
            domain = ScoreDomain.SLEEP,
            score = sleepScore,
            weightPercent = weights.sleep,
            status = if (sleepMin != null) summary.health.verificationStatus else DataVerificationStatus.MISSING,
            explanation = if (sleepMin != null) {
                "${sleepMin / 60}s ${sleepMin % 60}dk / hedef ${goals.sleepTargetMinutes / 60}s ${goals.sleepTargetMinutes % 60}dk (${summary.health.sourceLabel})"
            } else {
                "Uyku verisi yok (eksik sayıldı, sıfırlanmadı)"
            }
        )

        // 3. Movement (steps and/or exercise)
        val steps = summary.health.steps
        val exercise = summary.health.exerciseMinutes
        val movementScore: Int? = when {
            steps != null && exercise != null -> {
                val stepPart = (steps.toDouble() / goals.stepTarget.coerceAtLeast(1)).coerceIn(0.0, 1.0)
                val exPart = (exercise.toDouble() / goals.exerciseTargetMinutes.coerceAtLeast(1)).coerceIn(0.0, 1.0)
                (((stepPart * 0.6) + (exPart * 0.4)) * 100.0).roundToInt()
            }
            steps != null -> ((steps.toDouble() / goals.stepTarget.coerceAtLeast(1)).coerceIn(0.0, 1.0) * 100.0).roundToInt()
            exercise != null -> ((exercise.toDouble() / goals.exerciseTargetMinutes.coerceAtLeast(1)).coerceIn(0.0, 1.0) * 100.0).roundToInt()
            else -> null
        }
        details += DomainScoreDetail(
            domain = ScoreDomain.MOVEMENT,
            score = movementScore,
            weightPercent = weights.movement,
            status = if (movementScore != null) summary.health.verificationStatus else DataVerificationStatus.MISSING,
            explanation = if (movementScore != null) {
                val parts = buildList {
                    if (steps != null) add("$steps adım")
                    if (exercise != null) add("$exercise dk egzersiz")
                }
                "${parts.joinToString(" • ")} (${summary.health.sourceLabel})"
            } else {
                "Adım/egzersiz verisi yok"
            }
        )

        // 4. Tasks & Habits (skipped tasks are neutral and excluded from denominator)
        val activeHabits = habits.filterNot { it.isArchived }
        val nonSkipped = activeHabits.filter { summary.taskStatuses[it.id] != HabitStatus.SKIPPED }
        val recordedAnyTask = activeHabits.any { summary.taskStatuses.containsKey(it.id) }
        val tasksScore: Int? = if (nonSkipped.isNotEmpty() && recordedAnyTask) {
            val points = nonSkipped.sumOf { habit ->
                when (summary.taskStatuses[habit.id]) {
                    HabitStatus.COMPLETED -> 1.0
                    HabitStatus.PARTIAL -> 0.5
                    HabitStatus.NOT_DONE, null -> 0.0
                    HabitStatus.SKIPPED -> 0.0
                }
            }
            ((points / nonSkipped.size) * 100.0).roundToInt()
        } else null
        details += DomainScoreDetail(
            domain = ScoreDomain.TASKS,
            score = tasksScore,
            weightPercent = weights.tasks,
            status = if (tasksScore != null) DataVerificationStatus.MANUAL else DataVerificationStatus.MISSING,
            explanation = if (tasksScore != null) {
                val doneCount = activeHabits.count { summary.taskStatuses[it.id] == HabitStatus.COMPLETED }
                "$doneCount/${nonSkipped.size} görev tamamlandı (atlananlar nötr)"
            } else {
                "Bugün görev durumu işaretlenmedi"
            }
        )

        // 5. Digital Balance (Android + Mac active & social minutes)
        val totalSocial = listOfNotNull(
            summary.digitalBalance.androidSocialMinutes,
            summary.digitalBalance.macSocialMinutes
        ).takeIf { it.isNotEmpty() }?.sum()
        val totalActive = listOfNotNull(
            summary.digitalBalance.androidActiveMinutes,
            summary.digitalBalance.macActiveMinutes
        ).takeIf { it.isNotEmpty() }?.sum()

        val digitalScore: Int? = if (totalSocial != null || totalActive != null) {
            val socialLimit = goals.socialMediaDailyLimitMinutes.coerceAtLeast(15)
            val socialRatio = (totalSocial ?: 0).toDouble() / socialLimit
            val socialComponent = if (socialRatio <= 1.0) 100.0 else (100.0 - (socialRatio - 1.0) * 60.0).coerceIn(25.0, 100.0)
            val activeLimit = goals.totalScreenTargetMinutes.coerceAtLeast(60)
            val activeRatio = (totalActive ?: 0).toDouble() / activeLimit
            val activeComponent = if (activeRatio <= 1.0) 100.0 else (100.0 - (activeRatio - 1.0) * 45.0).coerceIn(30.0, 100.0)
            ((socialComponent * 0.65) + (activeComponent * 0.35)).roundToInt()
        } else null

        val digitalStatus = when {
            summary.digitalBalance.androidStatus == DataVerificationStatus.VERIFIED ||
                summary.digitalBalance.macStatus == DataVerificationStatus.VERIFIED -> DataVerificationStatus.VERIFIED
            summary.digitalBalance.androidStatus == DataVerificationStatus.DEMO ||
                summary.digitalBalance.macStatus == DataVerificationStatus.DEMO -> DataVerificationStatus.DEMO
            digitalScore != null -> DataVerificationStatus.MANUAL
            else -> DataVerificationStatus.MISSING
        }
        details += DomainScoreDetail(
            domain = ScoreDomain.DIGITAL_BALANCE,
            score = digitalScore,
            weightPercent = weights.digitalBalance,
            status = digitalStatus,
            explanation = if (digitalScore != null) {
                "Aktif: ${totalActive ?: 0} dk • Sosyal: ${totalSocial ?: 0}/${goals.socialMediaDailyLimitMinutes} dk"
            } else {
                "Kullanım verisi henüz doğrulanmadı"
            }
        )

        // Weighted average over AVAILABLE domains only (missing domains never count as 0)
        val available = details.filter { it.score != null && it.weightPercent > 0 }
        val totalWeight = available.sumOf { it.weightPercent }
        val totalScore = if (available.isNotEmpty() && totalWeight > 0) {
            (available.sumOf { (it.score ?: 0) * it.weightPercent }.toDouble() / totalWeight).roundToInt()
        } else null

        return ScoreBreakdown(
            totalScore = totalScore,
            details = details,
            missingDomains = details.filter { it.score == null }.map { it.domain }
        )
    }
}
