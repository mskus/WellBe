package com.wellbe.app.data.local

import android.content.Context
import com.wellbe.app.data.model.DailySummary
import com.wellbe.app.data.model.WellBePersistedState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/**
 * Offline-first local JSON store.
 * All daily entries stay on-device when offline and sync to Firestore when connected.
 */
class LocalWellBeStore(context: Context) {
    private val file = File(context.filesDir, "wellbe_state_v1.json")
    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): WellBePersistedState {
        if (!file.exists()) return WellBePersistedState()
        return runCatching {
            json.decodeFromString<WellBePersistedState>(file.readText())
        }.getOrElse {
            WellBePersistedState()
        }
    }

    fun save(state: WellBePersistedState) {
        runCatching {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(state))
            tmp.renameTo(file)
        }
    }

    fun todaySummary(state: WellBePersistedState): DailySummary {
        val today = LocalDate.now().toString()
        return state.summaries[today] ?: DailySummary(date = today)
    }
}
