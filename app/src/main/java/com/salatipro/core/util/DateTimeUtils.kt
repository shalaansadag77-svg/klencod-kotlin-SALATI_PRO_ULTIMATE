package com.salatipro.core.util

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeUtils {
    private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale("ar"))
    private val time24Formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val gregorianArabicFormatter = DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", Locale("ar"))

    fun formatTime(zdt: ZonedDateTime): String = zdt.format(timeFormatter)
    fun formatTime24(zdt: ZonedDateTime): String = zdt.format(time24Formatter)
    fun formatGregorianArabic(date: LocalDate): String = date.format(gregorianArabicFormatter)

    fun formatCountdown(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatMediaTime(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun greetingForTime(time: LocalTime = LocalTime.now()): String = when (time.hour) {
        in 4..11 -> "صباح الخير والبركة"
        in 12..16 -> "طاب يومك بذكر الله"
        in 17..20 -> "مساء الخير والسكينة"
        else -> "ليلة مباركة وهادئة"
    }
}
