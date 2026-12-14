package com.platewise.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.plateWiseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "platewise_prefs",
)

/** Planner values that should be remembered between visits. */
data class UserSettings(
    val lastBudgetPhp: Int = 0,
    val days: Int = 7,
    val people: Int = 1,
    val avoidFoods: String = "",
)

/**
 * Storage boundary for the planner settings. Keeping it an interface lets the
 * ViewModel be tested on the JVM without Android/DataStore.
 */
interface SettingsStore {
    val settings: Flow<UserSettings>
    suspend fun save(settings: UserSettings)
}

class UserPreferences(private val context: Context) : SettingsStore {

    override val settings: Flow<UserSettings> = context.plateWiseDataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw error
        }
        .map { prefs ->
            UserSettings(
                lastBudgetPhp = prefs[LAST_BUDGET] ?: 0,
                days = prefs[DAYS] ?: 7,
                people = prefs[PEOPLE] ?: 1,
                avoidFoods = prefs[AVOID] ?: "",
            )
        }

    override suspend fun save(settings: UserSettings) {
        context.plateWiseDataStore.edit { prefs ->
            prefs[LAST_BUDGET] = settings.lastBudgetPhp
            prefs[DAYS] = settings.days
            prefs[PEOPLE] = settings.people
            prefs[AVOID] = settings.avoidFoods
        }
    }

    private companion object {
        val LAST_BUDGET = intPreferencesKey("last_budget_php")
        val DAYS = intPreferencesKey("days")
        val PEOPLE = intPreferencesKey("people")
        val AVOID = stringPreferencesKey("avoid_foods")
    }
}
