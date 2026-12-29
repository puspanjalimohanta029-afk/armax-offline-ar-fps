package com.promyth74.armax.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.armaxSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "armax_settings",
)

/**
 * Offline DataStore Preferences repository persisting all gameplay, graphics, audio,
 * control, sensor, theme color, custom font, and custom loading screen settings.
 */
class ArmaxSettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val keySettingsJson = stringPreferencesKey("armax_settings_json")

    val settingsFlow: Flow<ArmaxSettings> = context.armaxSettingsDataStore.data
        .catch { ex ->
            if (ex is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw ex
            }
        }
        .map { prefs ->
            val raw = prefs[keySettingsJson]
            if (raw.isNullOrBlank()) {
                ArmaxSettings()
            } else {
                runCatching { json.decodeFromString(ArmaxSettings.serializer(), raw) }
                    .getOrDefault(ArmaxSettings())
            }
        }

    suspend fun saveSettings(settings: ArmaxSettings) {
        val encoded = json.encodeToString(ArmaxSettings.serializer(), settings)
        context.armaxSettingsDataStore.edit { prefs ->
            prefs[keySettingsJson] = encoded
        }
    }

    suspend fun resetToDefaults() {
        saveSettings(ArmaxSettings())
    }

    suspend fun updateLoadingConfig(transform: (CustomLoadingConfig) -> CustomLoadingConfig) {
        context.armaxSettingsDataStore.edit { prefs ->
            val current = prefs[keySettingsJson]?.let { raw ->
                runCatching { json.decodeFromString(ArmaxSettings.serializer(), raw) }
                    .getOrDefault(ArmaxSettings())
            } ?: ArmaxSettings()
            val updated = current.copy(loading = transform(current.loading))
            prefs[keySettingsJson] = json.encodeToString(ArmaxSettings.serializer(), updated)
        }
    }

    suspend fun updateTheme(transform: (ArmaxThemeConfig) -> ArmaxThemeConfig) {
        context.armaxSettingsDataStore.edit { prefs ->
            val current = prefs[keySettingsJson]?.let { raw ->
                runCatching { json.decodeFromString(ArmaxSettings.serializer(), raw) }
                    .getOrDefault(ArmaxSettings())
            } ?: ArmaxSettings()
            val updated = current.copy(theme = transform(current.theme))
            prefs[keySettingsJson] = json.encodeToString(ArmaxSettings.serializer(), updated)
        }
    }
}
