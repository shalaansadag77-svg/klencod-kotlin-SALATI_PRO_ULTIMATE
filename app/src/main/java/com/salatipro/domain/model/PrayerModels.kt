package com.salatipro.domain.model

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZonedDateTime

enum class PrayerType(val arabicName: String, val englishName: String, val isObligatory: Boolean) {
    FAJR("الفجر", "Fajr", true),
    SUNRISE("الشروق", "Sunrise", false),
    DHUHR("الظهر", "Dhuhr", true),
    ASR("العصر", "Asr", true),
    MAGHRIB("المغرب", "Maghrib", true),
    ISHA("العشاء", "Isha", true);

    companion object {
        val obligatoryPrayers: List<PrayerType> = listOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)
    }
}

enum class CalculationMethod(
    val arabicName: String,
    val englishName: String,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaIntervalMinutes: Int? = null
) {
    UMM_AL_QURA("أم القرى (مكة المكرمة)", "Umm Al-Qura (Makkah)", 18.5, null, 90),
    MUSLIM_WORLD_LEAGUE("رابطة العالم الإسلامي", "Muslim World League", 18.0, 17.0),
    EGYPTIAN("الهيئة المصرية العامة للمساحة", "Egyptian General Authority", 19.5, 17.5),
    KARACHI("جامعة العلوم الإسلامية بكراتشي", "University of Islamic Sciences, Karachi", 18.0, 18.0),
    ISNA("الجمعية الإسلامية لأمريكا الشمالية", "ISNA (North America)", 15.0, 15.0)
}

enum class AsrJuristicMethod(val arabicName: String, val englishName: String, val shadowFactor: Int) {
    SHAFI("الجمهور (الشافعي / المالكي / الحنبلي)", "Standard (Shafi'i, Maliki, Hanbali)", 1),
    HANAFI("المذهب الحنفي", "Hanafi", 2)
}

enum class HighLatitudeRule(val arabicName: String, val englishName: String) {
    MIDDLE_OF_NIGHT("منتصف الليل", "Middle of the Night"),
    SEVENTH_OF_NIGHT("سُبع الليل", "One-Seventh of the Night"),
    TWILIGHT_ANGLE("نسبة الزاوية", "Angle-Based")
}

@Serializable
data class ManualTimeOffsets(
    val fajr: Int = 0,
    val sunrise: Int = 0,
    val dhuhr: Int = 0,
    val asr: Int = 0,
    val maghrib: Int = 0,
    val isha: Int = 0
) {
    fun offsetFor(type: PrayerType): Int = when (type) {
        PrayerType.FAJR -> fajr
        PrayerType.SUNRISE -> sunrise
        PrayerType.DHUHR -> dhuhr
        PrayerType.ASR -> asr
        PrayerType.MAGHRIB -> maghrib
        PrayerType.ISHA -> isha
    }
}

@Serializable
data class CityInfo(
    val id: String,
    val arabicName: String,
    val englishName: String,
    val countryArabic: String,
    val countryEnglish: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String
)

data class PrayerTimesDay(
    val date: LocalDate,
    val fajr: ZonedDateTime,
    val sunrise: ZonedDateTime,
    val dhuhr: ZonedDateTime,
    val asr: ZonedDateTime,
    val maghrib: ZonedDateTime,
    val isha: ZonedDateTime,
    val imsak: ZonedDateTime
) {
    fun timeFor(type: PrayerType): ZonedDateTime = when (type) {
        PrayerType.FAJR -> fajr
        PrayerType.SUNRISE -> sunrise
        PrayerType.DHUHR -> dhuhr
        PrayerType.ASR -> asr
        PrayerType.MAGHRIB -> maghrib
        PrayerType.ISHA -> isha
    }

    fun allOrdered(): List<Pair<PrayerType, ZonedDateTime>> = listOf(
        PrayerType.FAJR to fajr,
        PrayerType.SUNRISE to sunrise,
        PrayerType.DHUHR to dhuhr,
        PrayerType.ASR to asr,
        PrayerType.MAGHRIB to maghrib,
        PrayerType.ISHA to isha
    )
}

data class NextPrayerInfo(
    val prayerType: PrayerType,
    val targetTime: ZonedDateTime,
    val remainingMillis: Long,
    val isTomorrow: Boolean
)
