package com.wellbe.app.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.wellbe.app.data.model.DataVerificationStatus
import com.wellbe.app.data.model.HealthRecordProbe
import com.wellbe.app.data.model.HealthSummary
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

enum class HealthConnectAvailability(val labelTr: String) {
    AVAILABLE("Health Connect hazır"),
    UPDATE_REQUIRED("Health Connect güncellemesi gerekli"),
    UNAVAILABLE("Bu cihazda Health Connect desteklenmiyor")
}

data class HealthConnectInspection(
    val availability: HealthConnectAvailability,
    val grantedPermissions: Set<String>,
    val backgroundReadSupported: Boolean,
    val backgroundReadGranted: Boolean,
    val summary: HealthSummary
)

/**
 * Reads health metrics strictly through Health Connect (Mi Fitness -> Health Connect -> WellBe).
 * Never assumes all record types are written by Mi Fitness; probes each type independently,
 * surfaces dataOrigin packages, and prioritizes the preferred source to prevent double counting.
 */
class HealthConnectRepository(private val context: Context) {

    companion object {
        const val MI_FITNESS_PACKAGE = "com.xiaomi.wearable"

        val CORE_READ_PERMISSIONS: Set<String> = setOf(
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(SleepSessionRecord::class),
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(DistanceRecord::class),
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(OxygenSaturationRecord::class),
            HealthPermission.getReadPermission(RestingHeartRateRecord::class)
        )

        val BACKGROUND_READ_PERMISSION: String = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
    }

    fun checkAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    suspend fun inspectAndReadToday(
        preferredSourcePackage: String = MI_FITNESS_PACKAGE
    ): HealthConnectInspection {
        val availability = checkAvailability()
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return HealthConnectInspection(
                availability = availability,
                grantedPermissions = emptySet(),
                backgroundReadSupported = false,
                backgroundReadGranted = false,
                summary = HealthSummary(
                    sourceLabel = availability.labelTr,
                    verificationStatus = DataVerificationStatus.MISSING
                )
            )
        }

        val client = HealthConnectClient.getOrCreate(context)
        val granted = runCatching { client.permissionController.getGrantedPermissions() }
            .getOrDefault(emptySet())

        val bgSupported = runCatching {
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)
        val bgGranted = bgSupported && granted.contains(BACKGROUND_READ_PERMISSION)

        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant()
        // Sleep sessions often start the night before; inspect last 24h ending now.
        val sleepWindowStart = startOfDay.minus(Duration.ofHours(6))

        val probes = mutableListOf<HealthRecordProbe>()
        val detectedSources = linkedSetOf<String>()

        // 1. Steps
        val stepsPerm = HealthPermission.getReadPermission(StepsRecord::class)
        var resolvedSteps: Long? = null
        if (granted.contains(stepsPerm)) {
            val records = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        StepsRecord::class,
                        TimeRangeFilter.between(startOfDay, now)
                    )
                ).records
            }.getOrDefault(emptyList())
            val bySource = records.groupBy { it.metadata.dataOrigin.packageName }
            val chosen = pickPreferredSource(bySource.keys, preferredSourcePackage)
            if (chosen != null) {
                detectedSources += bySource.keys
                resolvedSteps = bySource[chosen]?.sumOf { it.count }
            }
            probes += HealthRecordProbe(
                id = "steps",
                titleTr = "Adım",
                permissionGranted = true,
                recordCount = records.size,
                sourcePackages = bySource.keys.toList(),
                prioritizedSource = chosen,
                summaryText = resolvedSteps?.let { "$it adım (${shortSourceName(chosen)})" } ?: "Kayıt bulunamadı"
            )
        } else {
            probes += HealthRecordProbe("steps", "Adım", false, 0, summaryText = "İzin verilmedi")
        }

        // 2. Sleep sessions & stages
        val sleepPerm = HealthPermission.getReadPermission(SleepSessionRecord::class)
        var resolvedSleepMin: Int? = null
        if (granted.contains(sleepPerm)) {
            val records = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        SleepSessionRecord::class,
                        TimeRangeFilter.between(sleepWindowStart, now)
                    )
                ).records
            }.getOrDefault(emptyList())
            val bySource = records.groupBy { it.metadata.dataOrigin.packageName }
            val chosen = pickPreferredSource(bySource.keys, preferredSourcePackage)
            if (chosen != null) {
                detectedSources += bySource.keys
                val chosenRecords = bySource[chosen].orEmpty()
                val totalMin = chosenRecords.sumOf {
                    Duration.between(it.startTime, it.endTime).toMinutes().coerceAtLeast(0)
                }.toInt()
                resolvedSleepMin = totalMin.takeIf { it > 0 }
                val stageCount = chosenRecords.sumOf { it.stages.size }
                probes += HealthRecordProbe(
                    id = "sleep",
                    titleTr = "Uyku",
                    permissionGranted = true,
                    recordCount = records.size,
                    sourcePackages = bySource.keys.toList(),
                    prioritizedSource = chosen,
                    summaryText = resolvedSleepMin?.let {
                        "${it / 60}s ${it % 60}dk • $stageCount aşama (${shortSourceName(chosen)})"
                    } ?: "Kayıt bulunamadı"
                )
            } else {
                probes += HealthRecordProbe("sleep", "Uyku", true, 0, summaryText = "Kayıt bulunamadı")
            }
        } else {
            probes += HealthRecordProbe("sleep", "Uyku", false, 0, summaryText = "İzin verilmedi")
        }

        // 3. Exercise sessions
        val exercisePerm = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        var resolvedExerciseMin: Int? = null
        if (granted.contains(exercisePerm)) {
            val records = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        ExerciseSessionRecord::class,
                        TimeRangeFilter.between(startOfDay, now)
                    )
                ).records
            }.getOrDefault(emptyList())
            val bySource = records.groupBy { it.metadata.dataOrigin.packageName }
            val chosen = pickPreferredSource(bySource.keys, preferredSourcePackage)
            if (chosen != null) {
                detectedSources += bySource.keys
                resolvedExerciseMin = bySource[chosen].orEmpty().sumOf {
                    Duration.between(it.startTime, it.endTime).toMinutes().coerceAtLeast(0)
                }.toInt()
            }
            probes += HealthRecordProbe(
                id = "exercise",
                titleTr = "Egzersiz",
                permissionGranted = true,
                recordCount = records.size,
                sourcePackages = bySource.keys.toList(),
                prioritizedSource = chosen,
                summaryText = resolvedExerciseMin?.let { "$it dk (${shortSourceName(chosen)})" } ?: "Bugün egzersiz kaydı yok"
            )
        } else {
            probes += HealthRecordProbe("exercise", "Egzersiz", false, 0, summaryText = "İzin verilmedi")
        }

        // 4. Heart rate
        val hrPerm = HealthPermission.getReadPermission(HeartRateRecord::class)
        var resolvedAvgHr: Int? = null
        if (granted.contains(hrPerm)) {
            val records = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        HeartRateRecord::class,
                        TimeRangeFilter.between(startOfDay, now)
                    )
                ).records
            }.getOrDefault(emptyList())
            val bySource = records.groupBy { it.metadata.dataOrigin.packageName }
            val chosen = pickPreferredSource(bySource.keys, preferredSourcePackage)
            if (chosen != null) {
                detectedSources += bySource.keys
                val samples = bySource[chosen].orEmpty().flatMap { it.samples }
                if (samples.isNotEmpty()) {
                    resolvedAvgHr = samples.map { it.beatsPerMinute }.average().roundToInt()
                }
            }
            probes += HealthRecordProbe(
                id = "heart_rate",
                titleTr = "Kalp Atışı",
                permissionGranted = true,
                recordCount = records.size,
                sourcePackages = bySource.keys.toList(),
                prioritizedSource = chosen,
                summaryText = resolvedAvgHr?.let { "Ort. $it bpm (${shortSourceName(chosen)})" } ?: "Kayıt bulunamadı"
            )
        } else {
            probes += HealthRecordProbe("heart_rate", "Kalp Atışı", false, 0, summaryText = "İzin verilmedi")
        }

        // 5. Distance
        val distPerm = HealthPermission.getReadPermission(DistanceRecord::class)
        var resolvedDistance: Double? = null
        if (granted.contains(distPerm)) {
            val records = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        DistanceRecord::class,
                        TimeRangeFilter.between(startOfDay, now)
                    )
                ).records
            }.getOrDefault(emptyList())
            val bySource = records.groupBy { it.metadata.dataOrigin.packageName }
            val chosen = pickPreferredSource(bySource.keys, preferredSourcePackage)
            if (chosen != null) {
                detectedSources += bySource.keys
                resolvedDistance = bySource[chosen].orEmpty().sumOf { it.distance.inMeters }
            }
            probes += HealthRecordProbe(
                id = "distance",
                titleTr = "Mesafe",
                permissionGranted = true,
                recordCount = records.size,
                sourcePackages = bySource.keys.toList(),
                prioritizedSource = chosen,
                summaryText = resolvedDistance?.let {
                    String.format("%.2f km (%s)", it / 1000.0, shortSourceName(chosen))
                } ?: "Kayıt bulunamadı"
            )
        } else {
            probes += HealthRecordProbe("distance", "Mesafe", false, 0, summaryText = "İzin verilmedi")
        }

        // 6. Total Calories Burned
        val calPerm = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
        var resolvedCalories: Double? = null
        if (granted.contains(calPerm)) {
            val records = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        TotalCaloriesBurnedRecord::class,
                        TimeRangeFilter.between(startOfDay, now)
                    )
                ).records
            }.getOrDefault(emptyList())
            val bySource = records.groupBy { it.metadata.dataOrigin.packageName }
            val chosen = pickPreferredSource(bySource.keys, preferredSourcePackage)
            if (chosen != null) {
                detectedSources += bySource.keys
                resolvedCalories = bySource[chosen].orEmpty().sumOf { it.energy.inKilocalories }
            }
            probes += HealthRecordProbe(
                id = "calories",
                titleTr = "Kalori",
                permissionGranted = true,
                recordCount = records.size,
                sourcePackages = bySource.keys.toList(),
                prioritizedSource = chosen,
                summaryText = resolvedCalories?.let { "${it.roundToInt()} kcal (${shortSourceName(chosen)})" } ?: "Kayıt bulunamadı"
            )
        } else {
            probes += HealthRecordProbe("calories", "Kalori", false, 0, summaryText = "İzin verilmedi")
        }

        // 7. Blood Oxygen (SpO2) - optional, not assumed present
        val spo2Perm = HealthPermission.getReadPermission(OxygenSaturationRecord::class)
        var resolvedSpo2: Double? = null
        if (granted.contains(spo2Perm)) {
            val records = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        OxygenSaturationRecord::class,
                        TimeRangeFilter.between(startOfDay, now)
                    )
                ).records
            }.getOrDefault(emptyList())
            val bySource = records.groupBy { it.metadata.dataOrigin.packageName }
            val chosen = pickPreferredSource(bySource.keys, preferredSourcePackage)
            if (chosen != null) {
                detectedSources += bySource.keys
                resolvedSpo2 = bySource[chosen].orEmpty().lastOrNull()?.percentage?.value
            }
            probes += HealthRecordProbe(
                id = "spo2",
                titleTr = "Kandaki Oksijen (SpO2)",
                permissionGranted = true,
                recordCount = records.size,
                sourcePackages = bySource.keys.toList(),
                prioritizedSource = chosen,
                summaryText = resolvedSpo2?.let { "%${it.roundToInt()} (${shortSourceName(chosen)})" } ?: "Saat/uygulama kayıt yazmadı"
            )
        } else {
            probes += HealthRecordProbe("spo2", "Kandaki Oksijen (SpO2)", false, 0, summaryText = "İzin verilmedi")
        }

        // 8. Resting Heart Rate - optional, not assumed present
        val rhrPerm = HealthPermission.getReadPermission(RestingHeartRateRecord::class)
        var resolvedRhr: Int? = null
        if (granted.contains(rhrPerm)) {
            val records = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        RestingHeartRateRecord::class,
                        TimeRangeFilter.between(startOfDay, now)
                    )
                ).records
            }.getOrDefault(emptyList())
            val bySource = records.groupBy { it.metadata.dataOrigin.packageName }
            val chosen = pickPreferredSource(bySource.keys, preferredSourcePackage)
            if (chosen != null) {
                detectedSources += bySource.keys
                resolvedRhr = bySource[chosen].orEmpty().lastOrNull()?.beatsPerMinute?.toInt()
            }
            probes += HealthRecordProbe(
                id = "rhr",
                titleTr = "Dinlenik Nabız",
                permissionGranted = true,
                recordCount = records.size,
                sourcePackages = bySource.keys.toList(),
                prioritizedSource = chosen,
                summaryText = resolvedRhr?.let { "$it bpm (${shortSourceName(chosen)})" } ?: "Saat/uygulama kayıt yazmadı"
            )
        } else {
            probes += HealthRecordProbe("rhr", "Dinlenik Nabız", false, 0, summaryText = "İzin verilmedi")
        }

        val hasAnyData = listOf(
            resolvedSteps,
            resolvedSleepMin,
            resolvedExerciseMin,
            resolvedAvgHr,
            resolvedDistance,
            resolvedCalories,
            resolvedSpo2,
            resolvedRhr
        ).any { it != null }

        val primarySource = pickPreferredSource(detectedSources, preferredSourcePackage)
        val summary = HealthSummary(
            steps = resolvedSteps,
            sleepMinutes = resolvedSleepMin,
            exerciseMinutes = resolvedExerciseMin,
            distanceMeters = resolvedDistance,
            totalCaloriesKcal = resolvedCalories,
            avgHeartRateBpm = resolvedAvgHr,
            restingHeartRateBpm = resolvedRhr,
            oxygenSaturationPct = resolvedSpo2,
            sourceLabel = if (hasAnyData) "Health Connect • ${shortSourceName(primarySource)}" else "Health Connect (veri yok)",
            sourcePackage = primarySource,
            verificationStatus = if (hasAnyData) DataVerificationStatus.VERIFIED else DataVerificationStatus.MISSING,
            lastSyncedEpochMs = System.currentTimeMillis(),
            probes = probes
        )

        return HealthConnectInspection(
            availability = availability,
            grantedPermissions = granted,
            backgroundReadSupported = bgSupported,
            backgroundReadGranted = bgGranted,
            summary = summary
        )
    }

    private fun pickPreferredSource(sources: Set<String>, preferred: String): String? {
        if (sources.isEmpty()) return null
        if (sources.contains(preferred)) return preferred
        if (sources.contains(MI_FITNESS_PACKAGE)) return MI_FITNESS_PACKAGE
        return sources.sorted().firstOrNull()
    }

    private fun shortSourceName(pkg: String?): String = when (pkg) {
        null -> "Bilinmiyor"
        MI_FITNESS_PACKAGE -> "Mi Fitness"
        "com.google.android.apps.fitness" -> "Google Fit (HC)"
        else -> pkg.substringAfterLast('.')
    }
}
