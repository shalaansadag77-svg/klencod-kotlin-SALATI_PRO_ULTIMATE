package com.salatipro.domain.model

import kotlinx.serialization.Serializable

enum class AlertMode(val arabicName: String, val englishName: String) {
    FULL_ADHAN("أذان كامل", "Full Adhan"),
    SHORT_ALERT("تنبيه مختصر", "Short Alert"),
    VIBRATE_ONLY("اهتزاز فقط", "Vibrate Only"),
    SILENT_NOTIFICATION("إشعار صامت", "Silent Notification"),
    OFF("متوقف", "Off")
}

enum class VibrationPattern(val arabicName: String, val timings: LongArray) {
    OFF("بدون اهتزاز", longArrayOf()),
    GENTLE("نبض هادئ", longArrayOf(0, 250, 250, 250)),
    STANDARD("متوازن", longArrayOf(0, 400, 250, 400, 250, 400)),
    STRONG("قوي متكرر", longArrayOf(0, 600, 200, 600, 200, 600))
}

@Serializable
data class AdhanSound(
    val id: String,
    val arabicName: String,
    val englishName: String,
    val muezzinArabic: String,
    val rawResName: String? = null,
    val customUri: String? = null,
    val isFajrSpecial: Boolean = false,
    val isUserImported: Boolean = false
)

@Serializable
data class PrayerAlertConfig(
    val prayerType: PrayerType,
    val mode: AlertMode = AlertMode.FULL_ADHAN,
    val soundId: String = "adhan_default",
    val preAdhanMinutes: Int = 10,
    val preAdhanEnabled: Boolean = false,
    val vibrate: Boolean = true
)
