package com.salatipro.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.salatipro.domain.model.AppSettings
import com.salatipro.domain.model.ReadingProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.salatiDataStore: DataStore<Preferences> by preferencesDataStore(name = "salati_pro_prefs")

class SettingsDataStore(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val settingsKey = stringPreferencesKey("app_settings_json")
    private val readingProgressKey = stringPreferencesKey("reading_progress_json")

    val settingsFlow: Flow<AppSettings> = context.salatiDataStore.data.map { prefs ->
        val raw = prefs[settingsKey]
        if (raw.isNullOrBlank()) AppSettings()
        else runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    val readingProgressFlow: Flow<ReadingProgress> = context.salatiDataStore.data.map { prefs ->
        val raw = prefs[readingProgressKey]
        if (raw.isNullOrBlank()) ReadingProgress()
        else runCatching { json.decodeFromString<ReadingProgress>(raw) }.getOrDefault(ReadingProgress())
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.salatiDataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let {
                runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull()
            } ?: AppSettings()
            val updated = transform(current)
            prefs[settingsKey] = json.encodeToString(updated)
        }
    }

    suspend fun saveSettings(settings: AppSettings) {
        context.salatiDataStore.edit { prefs ->
            prefs[settingsKey] = json.encodeToString(settings)
        }
    }

    suspend fun saveReadingProgress(progress: ReadingProgress) {
        context.salatiDataStore.edit { prefs ->
            prefs[readingProgressKey] = json.encodeToString(progress)
        }
    }
}
