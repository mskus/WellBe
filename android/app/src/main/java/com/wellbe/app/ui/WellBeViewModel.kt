package com.wellbe.app.ui

import android.app.Application
import android.content.Intent
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wellbe.app.data.health.HealthConnectAvailability
import com.wellbe.app.data.health.HealthConnectInspection
import com.wellbe.app.data.health.HealthConnectRepository
import com.wellbe.app.data.local.LocalWellBeStore
import com.wellbe.app.data.model.DailySummary
import com.wellbe.app.data.model.DataVerificationStatus
import com.wellbe.app.data.model.HabitFrequency
import com.wellbe.app.data.model.HabitItem
import com.wellbe.app.data.model.HabitStatus
import com.wellbe.app.data.model.ReductionSettings
import com.wellbe.app.data.model.ScoreBreakdown
import com.wellbe.app.data.model.ScoreWeights
import com.wellbe.app.data.model.WellBePersistedState
import com.wellbe.app.data.model.WellBeScoreCalculator
import com.wellbe.app.data.sync.CloudSyncStatus
import com.wellbe.app.data.sync.FirebaseSyncRepository
import com.wellbe.app.data.usage.PhoneUsageRepository
import com.wellbe.app.data.usage.PhoneUsageSnapshot
import com.wellbe.app.widget.WellBeGlanceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class WellBeUiState(
    val persisted: WellBePersistedState = WellBePersistedState(),
    val today: DailySummary = DailySummary(),
    val scoreBreakdown: ScoreBreakdown = ScoreBreakdown(null, emptyList(), emptyList()),
    val healthInspection: HealthConnectInspection? = null,
    val phoneUsage: PhoneUsageSnapshot? = null,
    val cloudStatus: CloudSyncStatus = CloudSyncStatus(false, null, null, "Başlatılıyor"),
    val isRefreshingSources: Boolean = false,
    val statusBanner: String? = null
)

class WellBeViewModel(application: Application) : AndroidViewModel(application) {

    private val store = LocalWellBeStore(application)
    private val healthRepo = HealthConnectRepository(application)
    private val usageRepo = PhoneUsageRepository(application)
    private val firebaseRepo = FirebaseSyncRepository(application)

    private val _uiState = MutableStateFlow(WellBeUiState())
    val uiState: StateFlow<WellBeUiState> = _uiState.asStateFlow()

    init {
        loadInitialState()
        refreshPlatformSources()
    }

    private fun loadInitialState() {
        val loaded = store.load()
        val today = store.todaySummary(loaded)
        val breakdown = WellBeScoreCalculator.calculate(
            summary = today,
            habits = loaded.habits,
            weights = loaded.scoreWeights,
            goals = loaded.routineGoals
        )
        _uiState.value = WellBeUiState(
            persisted = loaded,
            today = today,
            scoreBreakdown = breakdown,
            cloudStatus = firebaseRepo.currentStatus()
        )
    }

    fun refreshPlatformSources() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isRefreshingSources = true) }

            val currentPersisted = _uiState.value.persisted
            val inspection = healthRepo.inspectAndReadToday(currentPersisted.preferredHealthSourcePackage)
            val usage = usageRepo.readTodayUsage(currentPersisted.digitalSettings)

            mutateToday { current ->
                // Preserve manual health entry if Health Connect currently has no verified data
                val mergedHealth = if (inspection.summary.verificationStatus == DataVerificationStatus.VERIFIED) {
                    inspection.summary
                } else if (current.health.verificationStatus == DataVerificationStatus.MANUAL) {
                    current.health.copy(probes = inspection.summary.probes)
                } else {
                    inspection.summary
                }

                val nowMs = System.currentTimeMillis()
                val mergedDigital = current.digitalBalance.copy(
                    androidActiveMinutes = usage.totalActiveMinutes,
                    androidSocialMinutes = usage.socialMinutes,
                    androidTopApps = usage.topApps,
                    androidStatus = usage.status,
                    androidUpdatedAtEpochMs = if (usage.totalActiveMinutes != null) nowMs else current.digitalBalance.androidUpdatedAtEpochMs,
                    lastSyncedEpochMs = nowMs
                )

                current.copy(
                    health = mergedHealth,
                    digitalBalance = mergedDigital
                )
            }

            _uiState.update {
                it.copy(
                    healthInspection = inspection,
                    phoneUsage = usage,
                    cloudStatus = firebaseRepo.currentStatus(it.cloudStatus.lastSyncMessage),
                    isRefreshingSources = false
                )
            }
        }
    }

    fun getUsageAccessSettingsIntent(): Intent = usageRepo.createUsageAccessSettingsIntent()

    fun getHealthPermissionsToRequest(includeBackground: Boolean): Set<String> {
        val perms = HealthConnectRepository.CORE_READ_PERMISSIONS.toMutableSet()
        if (includeBackground && _uiState.value.healthInspection?.backgroundReadSupported == true) {
            perms += HealthConnectRepository.BACKGROUND_READ_PERMISSION
        }
        return perms
    }

    fun updateCheckIn(
        moodLevel: Int? = _uiState.value.today.checkIn.moodLevel,
        energyLevel: Int? = _uiState.value.today.checkIn.energyLevel,
        sleepQualityLevel: Int? = _uiState.value.today.checkIn.sleepQualityLevel,
        note: String = _uiState.value.today.checkIn.note
    ) {
        mutateToday { current ->
            current.copy(
                checkIn = current.checkIn.copy(
                    moodLevel = moodLevel,
                    energyLevel = energyLevel,
                    sleepQualityLevel = sleepQualityLevel,
                    note = note.take(200),
                    recordedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun saveManualHealthEntry(sleepMinutes: Int?, steps: Long?, exerciseMinutes: Int?) {
        mutateToday { current ->
            current.copy(
                health = current.health.copy(
                    sleepMinutes = sleepMinutes ?: current.health.sleepMinutes,
                    steps = steps ?: current.health.steps,
                    exerciseMinutes = exerciseMinutes ?: current.health.exerciseMinutes,
                    sourceLabel = "Manuel giriş",
                    verificationStatus = DataVerificationStatus.MANUAL,
                    lastSyncedEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun cycleHabitStatus(habitId: String) {
        mutateToday { current ->
            val next = when (current.taskStatuses[habitId]) {
                null, HabitStatus.NOT_DONE -> HabitStatus.COMPLETED
                HabitStatus.COMPLETED -> HabitStatus.PARTIAL
                HabitStatus.PARTIAL -> HabitStatus.SKIPPED
                HabitStatus.SKIPPED -> HabitStatus.NOT_DONE
            }
            current.copy(taskStatuses = current.taskStatuses + (habitId to next))
        }
    }

    fun addHabit(title: String, frequency: HabitFrequency, reminderTime: String?) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val newItem = HabitItem(
            id = "habit_${UUID.randomUUID().toString().take(8)}",
            title = clean,
            frequency = frequency,
            reminderTime = reminderTime?.takeIf { it.isNotBlank() },
            updatedAtEpochMs = System.currentTimeMillis()
        )
        mutatePersisted { state ->
            state.copy(habits = state.habits + newItem)
        }
    }

    fun logSmoking(delta: Int, cravingLevel: Int? = null, trigger: String? = null) {
        mutateToday { current ->
            val nextCount = ((current.reduction.smokingCount ?: 0) + delta).coerceAtLeast(0)
            current.copy(
                reduction = current.reduction.copy(
                    smokingCount = nextCount,
                    smokingCravingLevel = cravingLevel ?: current.reduction.smokingCravingLevel,
                    smokingTrigger = trigger ?: current.reduction.smokingTrigger
                )
            )
        }
    }

    fun logMasturbation(delta: Int, cravingLevel: Int? = null, trigger: String? = null) {
        mutateToday { current ->
            val nextCount = ((current.reduction.masturbationCount ?: 0) + delta).coerceAtLeast(0)
            current.copy(
                reduction = current.reduction.copy(
                    masturbationCount = nextCount,
                    masturbationCravingLevel = cravingLevel ?: current.reduction.masturbationCravingLevel,
                    masturbationTrigger = trigger ?: current.reduction.masturbationTrigger
                )
            )
        }
    }

    fun updateReductionSettings(transform: (ReductionSettings) -> ReductionSettings) {
        mutatePersisted { state ->
            state.copy(reductionSettings = transform(state.reductionSettings))
        }
    }

    fun updateScoreWeights(weights: ScoreWeights) {
        mutatePersisted { state ->
            state.copy(
                scoreWeights = weights,
                scoreWeightsUpdatedAtEpochMs = System.currentTimeMillis()
            )
        }
    }

    fun toggleDigitalTrackingPaused(paused: Boolean) {
        mutatePersisted { state ->
            state.copy(digitalSettings = state.digitalSettings.copy(paused = paused))
        }
        refreshPlatformSources()
    }

    fun updateSocialPackages(packagesCsv: String) {
        val list = packagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        mutatePersisted { state ->
            state.copy(digitalSettings = state.digitalSettings.copy(socialPackages = list))
        }
        refreshPlatformSources()
    }

    fun updateExcludedPackages(packagesCsv: String) {
        val list = packagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        mutatePersisted { state ->
            state.copy(digitalSettings = state.digitalSettings.copy(excludedPackages = list))
        }
        refreshPlatformSources()
    }

    fun signInFirebase(email: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = firebaseRepo.signInWithEmail(email, password)
            val msg = result.fold(
                onSuccess = { "Oturum açıldı (UID kilitli); eşitleniyor..." },
                onFailure = { it.localizedMessage ?: "Giriş başarısız" }
            )
            _uiState.update {
                it.copy(
                    cloudStatus = firebaseRepo.currentStatus(msg),
                    statusBanner = msg
                )
            }
            if (result.isSuccess) {
                syncToCloudNow()
            }
        }
    }

    fun signOutFirebase() {
        firebaseRepo.signOut()
        _uiState.update {
            it.copy(
                cloudStatus = firebaseRepo.currentStatus("Oturum kapatıldı"),
                statusBanner = "Oturum kapatıldı; kayıtlar yerel cihazda saklanmaya devam eder."
            )
        }
    }

    fun syncToCloudNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val currentPersisted = _uiState.value.persisted
            val allowSensitive = currentPersisted.reductionSettings.syncSensitiveToCloud

            // 1. Pull remote state from Firestore (Android <-> macOS shared contract)
            val pullRes = firebaseRepo.pullRemoteState(allowSensitive)
            if (pullRes.isFailure) {
                val err = pullRes.exceptionOrNull()?.localizedMessage
                    ?: "Eşitleme başarısız; çevrimdışı kayıtlar cihazda güvende"
                _uiState.update {
                    it.copy(
                        cloudStatus = firebaseRepo.currentStatus(err),
                        statusBanner = err
                    )
                }
                return@launch
            }

            val remote = pullRes.getOrThrow()

            // 2. Deterministic timestamp-based merge preserving offline days and platform telemetry
            val allDates = (currentPersisted.summaries.keys + remote.summaries.keys).sorted()
            val mergedSummaries = linkedMapOf<String, DailySummary>()
            var pulledCount = 0

            for (date in allDates) {
                val localDay = currentPersisted.summaries[date]
                val remoteDay = remote.summaries[date]
                mergedSummaries[date] = when {
                    localDay != null && remoteDay != null -> {
                        pulledCount++
                        com.wellbe.app.data.model.WellBeSyncMerger.mergeDailySummary(
                            local = localDay,
                            remote = remoteDay,
                            allowSensitiveSync = allowSensitive
                        )
                    }
                    localDay != null -> localDay.copy(pendingCloudSync = true)
                    else -> {
                        pulledCount++
                        remoteDay!!.copy(pendingCloudSync = false)
                    }
                }
            }

            val mergedHabits = com.wellbe.app.data.model.WellBeSyncMerger.mergeHabits(
                local = currentPersisted.habits,
                remote = remote.habits
            )
            val useRemoteWeights = remote.scoreWeights != null &&
                remote.scoreWeightsUpdatedAtEpochMs > currentPersisted.scoreWeightsUpdatedAtEpochMs
            val mergedWeights = if (useRemoteWeights) remote.scoreWeights!! else currentPersisted.scoreWeights
            val mergedWeightsTs = maxOf(currentPersisted.scoreWeightsUpdatedAtEpochMs, remote.scoreWeightsUpdatedAtEpochMs)

            // Persist merged state locally first so offline data is never lost
            mutatePersisted { state ->
                state.copy(
                    summaries = mergedSummaries,
                    habits = mergedHabits,
                    scoreWeights = mergedWeights,
                    scoreWeightsUpdatedAtEpochMs = mergedWeightsTs
                )
            }

            // 3. Push all pending local/merged daily summaries + habits + weights back to Firestore
            val latestState = _uiState.value.persisted
            var pushedCount = 0
            var pushFailed = false
            val syncedDates = mutableSetOf<String>()

            for ((date, day) in latestState.summaries) {
                if (!day.pendingCloudSync) continue
                val bd = WellBeScoreCalculator.calculate(
                    summary = day,
                    habits = latestState.habits,
                    weights = latestState.scoreWeights,
                    goals = latestState.routineGoals
                )
                val res = firebaseRepo.pushDailySummary(
                    summary = day,
                    breakdown = bd,
                    reductionSettings = latestState.reductionSettings
                )
                if (res.isSuccess) {
                    pushedCount++
                    syncedDates += date
                } else {
                    pushFailed = true
                }
            }

            val settingsRes = firebaseRepo.pushSettingsAndHabits(
                habits = latestState.habits,
                weights = latestState.scoreWeights,
                weightsUpdatedAtEpochMs = latestState.scoreWeightsUpdatedAtEpochMs
            )
            if (settingsRes.isFailure) pushFailed = true

            if (syncedDates.isNotEmpty()) {
                mutatePersisted { state ->
                    val cleared = state.summaries.mapValues { (d, s) ->
                        if (d in syncedDates) s.copy(pendingCloudSync = false) else s
                    }
                    state.copy(summaries = cleared)
                }
            }

            val msg = if (!pushFailed) {
                "İki yönlü eşitlendi ($pulledCount gün alındı, $pushedCount gün gönderildi)"
            } else {
                "Kısmi eşitleme ($pulledCount alındı, $pushedCount gönderildi); bekleyenler yerelde güvende"
            }
            _uiState.update {
                it.copy(
                    cloudStatus = firebaseRepo.currentStatus(msg),
                    statusBanner = msg
                )
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun mutateToday(transform: (DailySummary) -> DailySummary) {
        val todayKey = LocalDate.now().toString()
        mutatePersisted { persisted ->
            val current = persisted.summaries[todayKey] ?: DailySummary(date = todayKey)
            val updated = transform(current).copy(
                date = todayKey,
                updatedAtEpochMs = System.currentTimeMillis(),
                pendingCloudSync = true
            )
            persisted.copy(summaries = persisted.summaries + (todayKey to updated))
        }
    }

    private fun mutatePersisted(transform: (WellBePersistedState) -> WellBePersistedState) {
        val nextPersisted = transform(_uiState.value.persisted)
        store.save(nextPersisted)
        val today = store.todaySummary(nextPersisted)
        val breakdown = WellBeScoreCalculator.calculate(
            summary = today,
            habits = nextPersisted.habits,
            weights = nextPersisted.scoreWeights,
            goals = nextPersisted.routineGoals
        )
        _uiState.update {
            it.copy(
                persisted = nextPersisted,
                today = today,
                scoreBreakdown = breakdown
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { WellBeGlanceWidget().updateAll(getApplication()) }
        }
    }
}
