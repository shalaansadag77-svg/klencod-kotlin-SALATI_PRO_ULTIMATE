package com.salatipro.domain.model

import java.time.LocalDate

data class HijriDate(
    val year: Int,
    val month: Int,
    val day: Int
) {
    val monthArabicName: String
        get() = HIJRI_MONTHS_AR.getOrElse(month - 1) { "" }

    val monthEnglishName: String
        get() = HIJRI_MONTHS_EN.getOrElse(month - 1) { "" }

    fun formattedArabic(): String = "$day $monthArabicName $year هـ"
    fun formattedEnglish(): String = "$day $monthEnglishName $year AH"

    companion object {
        val HIJRI_MONTHS_AR = listOf(
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
            "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
            "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
        )
        val HIJRI_MONTHS_EN = listOf(
            "Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani",
            "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Sha'ban",
            "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
        )
    }
}

data class IslamicOccasion(
    val id: String,
    val arabicTitle: String,
    val descriptionArabic: String,
    val hijriMonth: Int,
    val hijriDay: Int,
    val approximateGregorianDate: LocalDate,
    val daysRemaining: Long
)
