package com.salatipro.domain.model

import kotlinx.serialization.Serializable

enum class AppThemeMode(val arabicName: String) {
    SYSTEM("تلقائي حسب النظام"),
    LIGHT("الوضع النهاري"),
    DARK("الوضع الليلي")
}

enum class AppColorAccent(val arabicName: String, val primaryHex: Long, val deepHex: Long) {
    EMERALD("الأخضر الزمردي", 0xFF0F6D4F, 0xFF073B2B),
    DEEP_FOREST("الأخضر الإسلامي العميق", 0xFF0B5345, 0xFF052E26),
    ROYAL_TEAL("الفيروزي الهادئ", 0xFF0D7377, 0xFF063A3D),
    MIDNIGHT_SKY("السماوي الليلي", 0xFF1A5276, 0xFF0E2F44)
}

enum class AppLanguage(val arabicName: String, val code: String) {
    ARABIC("العربية", "ar"),
    ENGLISH("English", "en")
}

enum class AiRoutingMode(val arabicName: String) {
    AUTOMATIC("تلقائي (سحابي ثم محلي)"),
    CLOUD_ONLY("الذكاء السحابي فقط"),
    LOCAL_ONLY("الذكاء المحلي فقط (خصوصية كاملة)")
}

enum class DhikrAlertStyle(val arabicName: String) {
    SOUND("نغمة تنبيه"),
    VIBRATE("اهتزاز فقط"),
    SILENT("إشعار صامت")
}

@Serializable
data class DhikrReminderSettings(
    val enabled: Boolean = true,
    val intervalHours: Int = 2,
    val dailyCount: Int = 6,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 6,
    val morningEveningEnabled: Boolean = true,
    val afterPrayerEnabled: Boolean = true,
    val istighfarSalawatEnabled: Boolean = true,
    val alertStyle: DhikrAlertStyle = DhikrAlertStyle.VIBRATE
)

@Serializable
data class AppSettings(
    val language: AppLanguage = AppLanguage.ARABIC,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val colorAccent: AppColorAccent = AppColorAccent.EMERALD,
    val quranFontSizeSp: Float = 24f,
    val quranNightMode: Boolean = false,
    val quranMushafContinuousMode: Boolean = false,
    val selectedReciterId: String = "ar.alafasy",
    val useGpsLocation: Boolean = false,
    val selectedCity: CityInfo = DEFAULT_CITY,
    val calculationMethod: CalculationMethod = CalculationMethod.UMM_AL_QURA,
    val asrMethod: AsrJuristicMethod = AsrJuristicMethod.SHAFI,
    val highLatitudeRule: HighLatitudeRule = HighLatitudeRule.MIDDLE_OF_NIGHT,
    val manualOffsets: ManualTimeOffsets = ManualTimeOffsets(),
    val hijriDayOffset: Int = 0,
    val adhanVolumePercent: Int = 85,
    val vibrationEnabled: Boolean = true,
    val vibrationPattern: VibrationPattern = VibrationPattern.STANDARD,
    val respectSilentMode: Boolean = false,
    val respectDndMode: Boolean = false,
    val tasbihSoundEnabled: Boolean = false,
    val showMuezzinAnimation: Boolean = true,
    val reducedMotion: Boolean = false,
    val showAyahOnHome: Boolean = true,
    val showWorshipOnHome: Boolean = true,
    val aiMemoryEnabled: Boolean = true,
    val preferGpuForLlm: Boolean = true,
    val aiRoutingMode: AiRoutingMode = AiRoutingMode.AUTOMATIC,
    val cloudProxyUrl: String = "",
    val cloudAppToken: String = "",
    val cloudModelId: String = "gemini-3.5-flash-lite",
    val fridayReminderEnabled: Boolean = true,
    val suhoorAlertEnabled: Boolean = true,
    val iftarAlertEnabled: Boolean = true,
    val imsakMinutesBeforeFajr: Int = 10,
    val dhikrReminders: DhikrReminderSettings = DhikrReminderSettings(),
    val prayerAlerts: Map<PrayerType, PrayerAlertConfig> = defaultPrayerAlerts()
) {
    companion object {
        val DEFAULT_CITY = CityInfo(
            id = "makkah",
            arabicName = "مكة المكرمة",
            englishName = "Makkah",
            countryArabic = "المملكة العربية السعودية",
            countryEnglish = "Saudi Arabia",
            latitude = 21.4225,
            longitude = 39.8262,
            timeZoneId = "Asia/Riyadh"
        )

        fun defaultPrayerAlerts(): Map<PrayerType, PrayerAlertConfig> = mapOf(
            PrayerType.FAJR to PrayerAlertConfig(
                prayerType = PrayerType.FAJR,
                mode = AlertMode.FULL_ADHAN,
                soundId = "adhan_fajr",
                preAdhanMinutes = 15,
                preAdhanEnabled = true,
                vibrate = true
            ),
            PrayerType.DHUHR to PrayerAlertConfig(PrayerType.DHUHR, AlertMode.FULL_ADHAN, "adhan_default"),
            PrayerType.ASR to PrayerAlertConfig(PrayerType.ASR, AlertMode.FULL_ADHAN, "adhan_default"),
            PrayerType.MAGHRIB to PrayerAlertConfig(PrayerType.MAGHRIB, AlertMode.FULL_ADHAN, "adhan_default"),
            PrayerType.ISHA to PrayerAlertConfig(PrayerType.ISHA, AlertMode.FULL_ADHAN, "adhan_default")
        )
    }
}

@Serializable
data class PrayerLogEntry(
    val dateIso: String,
    val fajr: Boolean = false,
    val dhuhr: Boolean = false,
    val asr: Boolean = false,
    val maghrib: Boolean = false,
    val isha: Boolean = false
) {
    fun completedCount(): Int = listOf(fajr, dhuhr, asr, maghrib, isha).count { it }
}

@Serializable
data class FastingLogEntry(
    val dateIso: String,
    val fasted: Boolean = false,
    val note: String = ""
)
