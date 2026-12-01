package com.salatipro.core.calculation

import com.salatipro.domain.model.HijriDate
import com.salatipro.domain.model.IslamicOccasion
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit

data class HijriMonthDayCell(
    val hijriDay: Int,
    val gregorianDate: LocalDate,
    val isWhiteDay: Boolean,
    val isToday: Boolean
)

object HijriCalendarEngine {

    fun gregorianToHijri(date: LocalDate, dayOffset: Int = 0): HijriDate {
        val adjusted = date.plusDays(dayOffset.toLong())
        val hijrah = HijrahDate.from(adjusted)
        return HijriDate(
            year = hijrah.get(ChronoField.YEAR_OF_ERA),
            month = hijrah.get(ChronoField.MONTH_OF_YEAR),
            day = hijrah.get(ChronoField.DAY_OF_MONTH)
        )
    }

    fun hijriToGregorian(year: Int, month: Int, day: Int, dayOffset: Int = 0): LocalDate {
        val hijrah = HijrahDate.of(year, month.coerceIn(1, 12), day.coerceIn(1, 29))
        return LocalDate.from(hijrah).minusDays(dayOffset.toLong())
    }

    fun getCurrentHijriMonthGrid(today: LocalDate, dayOffset: Int = 0): List<HijriMonthDayCell> {
        val hToday = gregorianToHijri(today, dayOffset)
        val firstHijrah = HijrahDate.of(hToday.year, hToday.month, 1)
        val monthLength = firstHijrah.lengthOfMonth()
        return (1..monthLength).map { d ->
            val gDate = LocalDate.from(HijrahDate.of(hToday.year, hToday.month, d)).minusDays(dayOffset.toLong())
            HijriMonthDayCell(
                hijriDay = d,
                gregorianDate = gDate,
                isWhiteDay = d in 13..15,
                isToday = d == hToday.day
            )
        }
    }

    fun isRamadan(date: LocalDate, dayOffset: Int = 0): Boolean = gregorianToHijri(date, dayOffset).month == 9
    fun isFriday(date: LocalDate): Boolean = date.dayOfWeek == DayOfWeek.FRIDAY

    fun getUpcomingOccasions(today: LocalDate, dayOffset: Int = 0): List<IslamicOccasion> {
        val currentHijri = gregorianToHijri(today, dayOffset)
        val definitions = mutableListOf(
            Triple("ramadan", "غرة شهر رمضان المبارك", "بداية شهر الصيام والقيام والقرآن") to (9 to 1),
            Triple("last_10", "بداية العشر الأواخر من رمضان", "الاجتهاد في العبادة وتحري ليلة القدر") to (9 to 21),
            Triple("laylat_qadr", "ليلة السابع والعشرين من رمضان", "من أرجى ليالي العشر الأواخر لليلة القدر") to (9 to 27),
            Triple("eid_fitr", "عيد الفطر المبارك", "أول أيام شوال وفرحة الصائمين") to (10 to 1),
            Triple("arafah", "يوم عرفة", "التاسع من ذي الحجة، صيامه يكفر سنتين") to (12 to 9),
            Triple("eid_adha", "عيد الأضحى المبارك", "العاشر من ذي الحجة وأيام النحر") to (12 to 10),
            Triple("islamic_new_year", "رأس السنة الهجرية", "غرة شهر محرم الحرام") to (1 to 1),
            Triple("ashura", "يوم عاشوراء", "العاشر من محرم، صيامه يكفر السنة الماضية") to (1 to 10)
        )

        val occasions = definitions.map { (meta, md) ->
            val (id, title, desc) = meta
            val (hMonth, hDay) = md
            var targetGreg = hijriToGregorian(currentHijri.year, hMonth, hDay, dayOffset)
            if (targetGreg.isBefore(today)) {
                targetGreg = hijriToGregorian(currentHijri.year + 1, hMonth, hDay, dayOffset)
            }
            IslamicOccasion(
                id = id,
                arabicTitle = title,
                descriptionArabic = desc,
                hijriMonth = hMonth,
                hijriDay = hDay,
                approximateGregorianDate = targetGreg,
                daysRemaining = ChronoUnit.DAYS.between(today, targetGreg)
            )
        }.toMutableList()

        // Next White Days (13th of current or next Hijri month)
        val whiteMonth = if (currentHijri.day <= 15) currentHijri.month else (currentHijri.month % 12) + 1
        val whiteYear = if (currentHijri.day <= 15 || currentHijri.month < 12) currentHijri.year else currentHijri.year + 1
        val whiteGreg = hijriToGregorian(whiteYear, whiteMonth, 13, dayOffset)
        occasions.add(
            IslamicOccasion(
                id = "white_days",
                arabicTitle = "الأيام البيض (13 و14 و15 ${HijriDate.HIJRI_MONTHS_AR[whiteMonth - 1]})",
                descriptionArabic = "يُستحب صيام الأيام الثلاثة البيض من كل شهر هجري",
                hijriMonth = whiteMonth,
                hijriDay = 13,
                approximateGregorianDate = whiteGreg,
                daysRemaining = ChronoUnit.DAYS.between(today, whiteGreg).coerceAtLeast(0L)
            )
        )

        return occasions.sortedBy { it.daysRemaining }
    }
}
