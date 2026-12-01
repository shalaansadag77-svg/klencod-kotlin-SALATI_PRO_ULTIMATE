package com.salatipro.core.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.salatipro.core.calculation.HijriCalendarEngine
import com.salatipro.core.calculation.PrayerTimesCalculator
import com.salatipro.core.util.DateTimeUtils
import com.salatipro.domain.model.AdhanSound
import com.salatipro.domain.model.AlertMode
import com.salatipro.domain.model.AppSettings
import com.salatipro.domain.model.PrayerType
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class AdhanAlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true
    }

    fun scheduleForSettings(settings: AppSettings, sounds: List<AdhanSound>) {
        val zone = runCatching { ZoneId.of(settings.selectedCity.timeZoneId) }.getOrDefault(ZoneId.systemDefault())
        val now = ZonedDateTime.now(zone)
        val soundMap = sounds.associateBy { it.id }

        for (dayOffset in 0L..1L) {
            val targetDate = LocalDate.now(zone).plusDays(dayOffset)
            val times = PrayerTimesCalculator.calculateForDate(
                date = targetDate,
                latitude = settings.selectedCity.latitude,
                longitude = settings.selectedCity.longitude,
                zoneId = zone,
                method = settings.calculationMethod,
                asrMethod = settings.asrMethod,
                highLatitudeRule = settings.highLatitudeRule,
                manualOffsets = settings.manualOffsets,
                imsakMinutesBeforeFajr = settings.imsakMinutesBeforeFajr
            )

            PrayerType.obligatoryPrayers.forEachIndexed { index, prayer ->
                val config = settings.prayerAlerts[prayer] ?: return@forEachIndexed
                val reqCodeBase = (dayOffset.toInt() * 100) + (index * 10)
                if (config.mode == AlertMode.OFF) {
                    cancelAlarm(reqCodeBase)
                    cancelAlarm(reqCodeBase + 1)
                    return@forEachIndexed
                }

                val triggerZdt = times.timeFor(prayer)
                val sound = soundMap[config.soundId]

                if (triggerZdt.isAfter(now)) {
                    val intent = Intent(context, AdhanAlarmReceiver::class.java).apply {
                        putExtra(AdhanAlarmReceiver.EXTRA_PRAYER_NAME, prayer.arabicName)
                        putExtra(AdhanAlarmReceiver.EXTRA_PRAYER_TIME, DateTimeUtils.formatTime(triggerZdt))
                        putExtra(AdhanAlarmReceiver.EXTRA_CITY_NAME, settings.selectedCity.arabicName)
                        putExtra(AdhanAlarmReceiver.EXTRA_ALERT_MODE, config.mode.name)
                        putExtra(AdhanAlarmReceiver.EXTRA_RAW_RES, sound?.rawResName ?: "adhan_default")
                        putExtra(AdhanAlarmReceiver.EXTRA_CUSTOM_URI, sound?.customUri)
                        putExtra(AdhanAlarmReceiver.EXTRA_VOLUME, settings.adhanVolumePercent)
                        putExtra(AdhanAlarmReceiver.EXTRA_VIBRATE, settings.vibrationEnabled && config.vibrate)
                        putExtra(AdhanAlarmReceiver.EXTRA_VIBRATION_PATTERN, settings.vibrationPattern.name)
                        putExtra(AdhanAlarmReceiver.EXTRA_RESPECT_SILENT, settings.respectSilentMode)
                        putExtra(AdhanAlarmReceiver.EXTRA_RESPECT_DND, settings.respectDndMode)
                        putExtra(AdhanAlarmReceiver.EXTRA_IS_PRE_ADHAN, false)
                    }
                    scheduleExact(reqCodeBase, triggerZdt.toInstant().toEpochMilli(), intent)
                }

                if (config.preAdhanEnabled && config.preAdhanMinutes > 0) {
                    val preZdt = triggerZdt.minusMinutes(config.preAdhanMinutes.toLong())
                    if (preZdt.isAfter(now)) {
                        val preIntent = Intent(context, AdhanAlarmReceiver::class.java).apply {
                            putExtra(AdhanAlarmReceiver.EXTRA_PRAYER_NAME, prayer.arabicName)
                            putExtra(AdhanAlarmReceiver.EXTRA_PRAYER_TIME, DateTimeUtils.formatTime(triggerZdt))
                            putExtra(AdhanAlarmReceiver.EXTRA_CITY_NAME, settings.selectedCity.arabicName)
                            putExtra(AdhanAlarmReceiver.EXTRA_ALERT_MODE, AlertMode.SHORT_ALERT.name)
                            putExtra(AdhanAlarmReceiver.EXTRA_RAW_RES, "pre_adhan_tone")
                            putExtra(AdhanAlarmReceiver.EXTRA_VOLUME, settings.adhanVolumePercent)
                            putExtra(AdhanAlarmReceiver.EXTRA_VIBRATE, settings.vibrationEnabled)
                            putExtra(AdhanAlarmReceiver.EXTRA_VIBRATION_PATTERN, settings.vibrationPattern.name)
                            putExtra(AdhanAlarmReceiver.EXTRA_RESPECT_SILENT, settings.respectSilentMode)
                            putExtra(AdhanAlarmReceiver.EXTRA_RESPECT_DND, settings.respectDndMode)
                            putExtra(AdhanAlarmReceiver.EXTRA_IS_PRE_ADHAN, true)
                            putExtra(AdhanAlarmReceiver.EXTRA_PRE_MINUTES, config.preAdhanMinutes)
                        }
                        scheduleExact(reqCodeBase + 1, preZdt.toInstant().toEpochMilli(), preIntent)
                    }
                } else {
                    cancelAlarm(reqCodeBase + 1)
                }
            }

            if (HijriCalendarEngine.isRamadan(targetDate, settings.hijriDayOffset) && settings.suhoorAlertEnabled) {
                val suhoorTime = times.imsak.minusMinutes(30)
                if (suhoorTime.isAfter(now)) {
                    val suhoorIntent = Intent(context, AdhanAlarmReceiver::class.java).apply {
                        putExtra(AdhanAlarmReceiver.EXTRA_PRAYER_NAME, "السحور")
                        putExtra(AdhanAlarmReceiver.EXTRA_PRAYER_TIME, DateTimeUtils.formatTime(suhoorTime))
                        putExtra(AdhanAlarmReceiver.EXTRA_CITY_NAME, settings.selectedCity.arabicName)
                        putExtra(AdhanAlarmReceiver.EXTRA_ALERT_MODE, AlertMode.SHORT_ALERT.name)
                        putExtra(AdhanAlarmReceiver.EXTRA_RAW_RES, "pre_adhan_tone")
                        putExtra(AdhanAlarmReceiver.EXTRA_VOLUME, settings.adhanVolumePercent)
                        putExtra(AdhanAlarmReceiver.EXTRA_VIBRATE, settings.vibrationEnabled)
                    }
                    scheduleExact(500 + dayOffset.toInt(), suhoorTime.toInstant().toEpochMilli(), suhoorIntent)
                }
            }
        }
    }

    private fun cancelAlarm(requestCode: Int) {
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AdhanAlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleExact(requestCode: Int, triggerAtMillis: Long, intent: Intent) {
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            if (canScheduleExactAlarms()) {
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, pi)
                alarmManager.setAlarmClock(info, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }
}
