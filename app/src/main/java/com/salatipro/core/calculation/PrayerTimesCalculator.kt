package com.salatipro.core.calculation

import com.salatipro.domain.model.AsrJuristicMethod
import com.salatipro.domain.model.CalculationMethod
import com.salatipro.domain.model.HighLatitudeRule
import com.salatipro.domain.model.ManualTimeOffsets
import com.salatipro.domain.model.NextPrayerInfo
import com.salatipro.domain.model.PrayerTimesDay
import com.salatipro.domain.model.PrayerType
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pure astronomical offline prayer times calculation engine based on Jean Meeus / USNO
 * solar position equations. Supports Umm Al-Qura, MWL, Egyptian, Karachi, ISNA,
 * Shafi'i/Hanafi Asr, high-latitude adjustments, timezone offsets, and manual calibration.
 */
object PrayerTimesCalculator {

    private const val DEG_TO_RAD = Math.PI / 180.0
    private const val RAD_TO_DEG = 180.0 / Math.PI

    fun calculateForDate(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId,
        method: CalculationMethod = CalculationMethod.UMM_AL_QURA,
        asrMethod: AsrJuristicMethod = AsrJuristicMethod.SHAFI,
        highLatitudeRule: HighLatitudeRule = HighLatitudeRule.MIDDLE_OF_NIGHT,
        manualOffsets: ManualTimeOffsets = ManualTimeOffsets(),
        imsakMinutesBeforeFajr: Int = 10
    ): PrayerTimesDay {
        val midnight = date.atStartOfDay(zoneId)
        val tzHours = midnight.offset.totalSeconds / 3600.0
        val jd = julianDate(date.year, date.monthValue, date.dayOfMonth) - longitude / (15.0 * 24.0)

        // Initial approximations (fractions of a day)
        var fajr = 5.0 / 24.0
        var sunrise = 6.0 / 24.0
        var dhuhr = 12.0 / 24.0
        var asr = 13.0 / 24.0
        var maghrib = 18.0 / 24.0
        var isha = 18.0 / 24.0

        // Two refinement iterations for sub-minute astronomical accuracy
        repeat(2) {
            dhuhr = computeMidDay(jd + dhuhr)
            sunrise = computeSunAngleTime(jd + sunrise, 0.833, latitude, ccw = true)
            maghrib = computeSunAngleTime(jd + maghrib, 0.833, latitude, ccw = false)
            fajr = computeSunAngleTime(jd + fajr, method.fajrAngle, latitude, ccw = true)
            asr = computeAsrTime(jd + asr, asrMethod.shadowFactor, latitude)
            isha = if (method.ishaAngle != null) {
                computeSunAngleTime(jd + isha, method.ishaAngle, latitude, ccw = false)
            } else {
                maghrib + (method.ishaIntervalMinutes ?: 90) / 60.0
            }

            // Convert from hours to day fractions for next iteration
            fajr /= 24.0
            sunrise /= 24.0
            dhuhr /= 24.0
            asr /= 24.0
            maghrib /= 24.0
            isha /= 24.0
        }

        // Convert to local clock hours
        var fajrH = fajr * 24.0 + tzHours - longitude / 15.0
        var sunriseH = sunrise * 24.0 + tzHours - longitude / 15.0
        var dhuhrH = dhuhr * 24.0 + tzHours - longitude / 15.0
        var asrH = asr * 24.0 + tzHours - longitude / 15.0
        var maghribH = maghrib * 24.0 + tzHours - longitude / 15.0
        var ishaH = isha * 24.0 + tzHours - longitude / 15.0

        // Handle Umm Al-Qura fixed interval (90 min after Maghrib)
        if (method.ishaIntervalMinutes != null) {
            ishaH = maghribH + method.ishaIntervalMinutes / 60.0
        }

        // High-latitude safety adjustment when twilight fails to reach angle
        val nightDuration = timeDiff(maghribH, sunriseH)
        if (fajrH.isNaN() || timeDiff(fajrH, sunriseH) > nightPortion(method.fajrAngle, highLatitudeRule) * nightDuration) {
            fajrH = sunriseH - nightPortion(method.fajrAngle, highLatitudeRule) * nightDuration
        }
        val ishaAngle = method.ishaAngle
        if (ishaAngle != null && (ishaH.isNaN() || timeDiff(maghribH, ishaH) > nightPortion(ishaAngle, highLatitudeRule) * nightDuration)) {
            ishaH = maghribH + nightPortion(ishaAngle, highLatitudeRule) * nightDuration
        }

        val fajrZdt = hoursToZonedDateTime(date, zoneId, fajrH).plusMinutes(manualOffsets.fajr.toLong())
        val sunriseZdt = hoursToZonedDateTime(date, zoneId, sunriseH).plusMinutes(manualOffsets.sunrise.toLong())
        val dhuhrZdt = hoursToZonedDateTime(date, zoneId, dhuhrH).plusMinutes(manualOffsets.dhuhr.toLong())
        val asrZdt = hoursToZonedDateTime(date, zoneId, asrH).plusMinutes(manualOffsets.asr.toLong())
        val maghribZdt = hoursToZonedDateTime(date, zoneId, maghribH).plusMinutes(manualOffsets.maghrib.toLong())
        val ishaZdt = hoursToZonedDateTime(date, zoneId, ishaH).plusMinutes(manualOffsets.isha.toLong())
        val imsakZdt = fajrZdt.minusMinutes(imsakMinutesBeforeFajr.toLong())

        return PrayerTimesDay(
            date = date,
            fajr = fajrZdt,
            sunrise = sunriseZdt,
            dhuhr = dhuhrZdt,
            asr = asrZdt,
            maghrib = maghribZdt,
            isha = ishaZdt,
            imsak = imsakZdt
        )
    }

    fun findNextPrayer(
        now: ZonedDateTime,
        today: PrayerTimesDay,
        tomorrow: PrayerTimesDay
    ): NextPrayerInfo {
        val obligatoryToday = listOf(
            PrayerType.FAJR to today.fajr,
            PrayerType.DHUHR to today.dhuhr,
            PrayerType.ASR to today.asr,
            PrayerType.MAGHRIB to today.maghrib,
            PrayerType.ISHA to today.isha
        )
        for ((type, time) in obligatoryToday) {
            if (time.isAfter(now)) {
                return NextPrayerInfo(
                    prayerType = type,
                    targetTime = time,
                    remainingMillis = Duration.between(now, time).toMillis().coerceAtLeast(0L),
                    isTomorrow = false
                )
            }
        }
        return NextPrayerInfo(
            prayerType = PrayerType.FAJR,
            targetTime = tomorrow.fajr,
            remainingMillis = Duration.between(now, tomorrow.fajr).toMillis().coerceAtLeast(0L),
            isTomorrow = true
        )
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2.0 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l)) / 15.0
        val eqTime = q / 15.0 - fixHour(ra)
        val decl = asinDeg(sinDeg(e) * sinDeg(l))
        return decl to eqTime
    }

    private fun computeMidDay(jd: Double): Double {
        val (_, eqTime) = sunPosition(jd)
        return fixHour(12.0 - eqTime)
    }

    private fun computeSunAngleTime(jd: Double, angle: Double, lat: Double, ccw: Boolean): Double {
        val (decl, _) = sunPosition(jd)
        val noon = computeMidDay(jd)
        val numerator = -sinDeg(angle) - sinDeg(decl) * sinDeg(lat)
        val denominator = cosDeg(decl) * cosDeg(lat)
        val ratio = numerator / denominator
        if (ratio < -1.0 || ratio > 1.0) return Double.NaN
        val t = (1.0 / 15.0) * acosDeg(ratio)
        return noon + if (ccw) -t else t
    }

    private fun computeAsrTime(jd: Double, factor: Int, lat: Double): Double {
        val (decl, _) = sunPosition(jd)
        val angle = -acotDeg(factor + tanDeg(abs(lat - decl)))
        return computeSunAngleTime(jd, angle, lat, ccw = false)
    }

    private fun nightPortion(angle: Double, rule: HighLatitudeRule): Double = when (rule) {
        HighLatitudeRule.MIDDLE_OF_NIGHT -> 0.5
        HighLatitudeRule.SEVENTH_OF_NIGHT -> 1.0 / 7.0
        HighLatitudeRule.TWILIGHT_ANGLE -> angle / 60.0
    }

    private fun hoursToZonedDateTime(date: LocalDate, zoneId: ZoneId, hours: Double): ZonedDateTime {
        val totalMinutes = kotlin.math.round(hours * 60.0).toLong()
        return date.atStartOfDay(zoneId).plusMinutes(totalMinutes)
    }

    private fun timeDiff(t1: Double, t2: Double): Double = fixHour(t2 - t1)
    private fun fixAngle(a: Double): Double = a - 360.0 * floor(a / 360.0)
    private fun fixHour(h: Double): Double = h - 24.0 * floor(h / 24.0)

    private fun sinDeg(d: Double) = sin(d * DEG_TO_RAD)
    private fun cosDeg(d: Double) = cos(d * DEG_TO_RAD)
    private fun tanDeg(d: Double) = tan(d * DEG_TO_RAD)
    private fun asinDeg(x: Double) = asin(x) * RAD_TO_DEG
    private fun acosDeg(x: Double) = acos(x) * RAD_TO_DEG
    private fun atan2Deg(y: Double, x: Double) = atan2(y, x) * RAD_TO_DEG
    private fun acotDeg(x: Double) = atan(1.0 / x) * RAD_TO_DEG
}
