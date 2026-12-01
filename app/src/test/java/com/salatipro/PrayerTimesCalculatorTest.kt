package com.salatipro

import com.salatipro.core.calculation.PrayerTimesCalculator
import com.salatipro.domain.model.AsrJuristicMethod
import com.salatipro.domain.model.CalculationMethod
import com.salatipro.domain.model.ManualTimeOffsets
import com.salatipro.domain.model.PrayerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PrayerTimesCalculatorTest {

    @Test
    fun makkahPrayerTimesAreStrictlyOrderedAndIshaIs90MinAfterMaghrib() {
        val date = LocalDate.of(2026, 3, 20)
        val times = PrayerTimesCalculator.calculateForDate(
            date = date,
            latitude = 21.4225,
            longitude = 39.8262,
            zoneId = ZoneId.of("Asia/Riyadh"),
            method = CalculationMethod.UMM_AL_QURA
        )
        assertTrue(times.imsak.isBefore(times.fajr))
        assertTrue(times.fajr.isBefore(times.sunrise))
        assertTrue(times.sunrise.isBefore(times.dhuhr))
        assertTrue(times.dhuhr.isBefore(times.asr))
        assertTrue(times.asr.isBefore(times.maghrib))
        assertTrue(times.maghrib.isBefore(times.isha))
        assertEquals(times.maghrib.plusMinutes(90), times.isha)
    }

    @Test
    fun hanafiAsrIsLaterThanShafiAsr() {
        val date = LocalDate.of(2026, 6, 15)
        val zone = ZoneId.of("Africa/Cairo")
        val shafi = PrayerTimesCalculator.calculateForDate(date, 30.0444, 31.2357, zone, CalculationMethod.EGYPTIAN, AsrJuristicMethod.SHAFI)
        val hanafi = PrayerTimesCalculator.calculateForDate(date, 30.0444, 31.2357, zone, CalculationMethod.EGYPTIAN, AsrJuristicMethod.HANAFI)
        assertTrue(hanafi.asr.isAfter(shafi.asr))
    }

    @Test
    fun manualOffsetsShiftPrayerTimesAccurately() {
        val date = LocalDate.of(2026, 5, 1)
        val zone = ZoneId.of("Asia/Aden")
        val base = PrayerTimesCalculator.calculateForDate(date, 15.3694, 44.1910, zone)
        val shifted = PrayerTimesCalculator.calculateForDate(
            date, 15.3694, 44.1910, zone,
            manualOffsets = ManualTimeOffsets(fajr = 3, maghrib = -2)
        )
        assertEquals(base.fajr.plusMinutes(3), shifted.fajr)
        assertEquals(base.maghrib.minusMinutes(2), shifted.maghrib)
    }

    @Test
    fun nextPrayerRollsOverToTomorrowFajrAfterIsha() {
        val date = LocalDate.of(2026, 4, 10)
        val zone = ZoneId.of("Asia/Riyadh")
        val today = PrayerTimesCalculator.calculateForDate(date, 24.7136, 46.6753, zone)
        val tomorrow = PrayerTimesCalculator.calculateForDate(date.plusDays(1), 24.7136, 46.6753, zone)
        val afterIsha = today.isha.plusMinutes(20)
        val next = PrayerTimesCalculator.findNextPrayer(afterIsha, today, tomorrow)
        assertEquals(PrayerType.FAJR, next.prayerType)
        assertTrue(next.isTomorrow)
    }
}
