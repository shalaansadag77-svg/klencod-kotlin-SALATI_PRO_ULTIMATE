package com.salatipro.domain.usecase

import com.salatipro.core.calculation.PrayerTimesCalculator
import com.salatipro.domain.model.AppSettings
import com.salatipro.domain.model.NextPrayerInfo
import com.salatipro.domain.model.PrayerTimesDay
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class CalculatePrayerTimesUseCase {
    operator fun invoke(date: LocalDate, settings: AppSettings): PrayerTimesDay {
        val zone = runCatching { ZoneId.of(settings.selectedCity.timeZoneId) }.getOrDefault(ZoneId.systemDefault())
        return PrayerTimesCalculator.calculateForDate(
            date = date,
            latitude = settings.selectedCity.latitude,
            longitude = settings.selectedCity.longitude,
            zoneId = zone,
            method = settings.calculationMethod,
            asrMethod = settings.asrMethod,
            highLatitudeRule = settings.highLatitudeRule,
            manualOffsets = settings.manualOffsets,
            imsakMinutesBeforeFajr = settings.imsakMinutesBeforeFajr
        )
    }
}

class GetNextPrayerUseCase(private val calculatePrayerTimes: CalculatePrayerTimesUseCase) {
    operator fun invoke(settings: AppSettings, now: ZonedDateTime = ZonedDateTime.now()): Pair<PrayerTimesDay, NextPrayerInfo> {
        val zone = runCatching { ZoneId.of(settings.selectedCity.timeZoneId) }.getOrDefault(ZoneId.systemDefault())
        val localNow = now.withZoneSameInstant(zone)
        val today = calculatePrayerTimes(localNow.toLocalDate(), settings)
        val tomorrow = calculatePrayerTimes(localNow.toLocalDate().plusDays(1), settings)
        val next = PrayerTimesCalculator.findNextPrayer(localNow, today, tomorrow)
        return today to next
    }
}
