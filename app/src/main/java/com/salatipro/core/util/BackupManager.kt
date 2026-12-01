package com.salatipro.core.util

import com.salatipro.domain.model.AppSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SalatiBackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: AppSettings
)

object BackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportSettingsJson(settings: AppSettings): String {
        return json.encodeToString(SalatiBackupPayload(settings = settings))
    }

    fun importSettingsJson(rawJson: String): Result<AppSettings> = runCatching {
        json.decodeFromString<SalatiBackupPayload>(rawJson).settings
    }
}
