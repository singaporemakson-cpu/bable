package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bableDataStore: DataStore<Preferences> by preferencesDataStore(name = "bable_preferences")

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hapticsEnabled: Boolean = true,
    val pushAlertsEnabled: Boolean = true,
)

class ThemePreferencesRepository(private val context: Context) {
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyHaptics = booleanPreferencesKey("haptics_enabled")
    private val keyPush = booleanPreferencesKey("push_alerts_enabled")

    val preferences: Flow<AppPreferences> = context.bableDataStore.data.map { prefs ->
        val mode = prefs[keyTheme]?.let { saved ->
            ThemeMode.entries.firstOrNull { it.name == saved }
        } ?: ThemeMode.SYSTEM
        AppPreferences(
            themeMode = mode,
            hapticsEnabled = prefs[keyHaptics] ?: true,
            pushAlertsEnabled = prefs[keyPush] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.bableDataStore.edit { it[keyTheme] = mode.name }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.bableDataStore.edit { it[keyHaptics] = enabled }
    }

    suspend fun setPushAlertsEnabled(enabled: Boolean) {
        context.bableDataStore.edit { it[keyPush] = enabled }
    }
}
