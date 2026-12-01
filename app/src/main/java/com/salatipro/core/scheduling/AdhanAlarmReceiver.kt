package com.salatipro.core.scheduling

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.salatipro.R
import com.salatipro.core.audio.AdhanForegroundService
import com.salatipro.core.notifications.NotificationHelper
import com.salatipro.domain.model.AlertMode
import com.salatipro.domain.model.VibrationPattern

class AdhanAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationHelper.createChannels(context)
        val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: "الصلاة"
        val prayerTime = intent.getStringExtra(EXTRA_PRAYER_TIME) ?: ""
        val cityName = intent.getStringExtra(EXTRA_CITY_NAME) ?: ""
        val mode = runCatching {
            AlertMode.valueOf(intent.getStringExtra(EXTRA_ALERT_MODE) ?: AlertMode.FULL_ADHAN.name)
        }.getOrDefault(AlertMode.FULL_ADHAN)
        val isPre = intent.getBooleanExtra(EXTRA_IS_PRE_ADHAN, false)
        val preMinutes = intent.getIntExtra(EXTRA_PRE_MINUTES, 10)

        val title = if (isPre) "متبقي $preMinutes دقيقة على صلاة $prayerName" else "حان الآن موعد صلاة $prayerName"
        val body = if (cityName.isNotBlank()) "صلاتي برو • $cityName" else "صلاتي برو"

        if (mode == AlertMode.SILENT_NOTIFICATION) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                val notif = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_PRE_ADHAN)
                    .setSmallIcon(R.drawable.ic_notification_mosque)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setAutoCancel(true)
                    .build()
                NotificationManagerCompat.from(context).notify(prayerName.hashCode(), notif)
            }
            return
        }

        val serviceIntent = Intent(context, AdhanForegroundService::class.java).apply {
            action = AdhanForegroundService.ACTION_PLAY
            putExtra(AdhanForegroundService.EXTRA_TITLE, title)
            putExtra(AdhanForegroundService.EXTRA_BODY, body)
            putExtra(AdhanForegroundService.EXTRA_PRAYER_NAME, prayerName)
            putExtra(AdhanForegroundService.EXTRA_PRAYER_TIME, prayerTime)
            putExtra(AdhanForegroundService.EXTRA_CITY_NAME, cityName)
            putExtra(
                AdhanForegroundService.EXTRA_RAW_RES,
                if (mode == AlertMode.SHORT_ALERT) "pre_adhan_tone"
                else intent.getStringExtra(EXTRA_RAW_RES) ?: "adhan_default"
            )
            if (mode == AlertMode.FULL_ADHAN) {
                putExtra(AdhanForegroundService.EXTRA_CUSTOM_URI, intent.getStringExtra(EXTRA_CUSTOM_URI))
            }
            putExtra(AdhanForegroundService.EXTRA_VOLUME, intent.getIntExtra(EXTRA_VOLUME, 85))
            putExtra(AdhanForegroundService.EXTRA_VIBRATE, intent.getBooleanExtra(EXTRA_VIBRATE, true))
            putExtra(AdhanForegroundService.EXTRA_VIBRATE_ONLY, mode == AlertMode.VIBRATE_ONLY)
            putExtra(
                AdhanForegroundService.EXTRA_VIBRATION_PATTERN,
                intent.getStringExtra(EXTRA_VIBRATION_PATTERN) ?: VibrationPattern.STANDARD.name
            )
            putExtra(AdhanForegroundService.EXTRA_RESPECT_SILENT, intent.getBooleanExtra(EXTRA_RESPECT_SILENT, false))
            putExtra(AdhanForegroundService.EXTRA_RESPECT_DND, intent.getBooleanExtra(EXTRA_RESPECT_DND, false))
            putExtra(AdhanForegroundService.EXTRA_LAUNCH_FULL_SCREEN, !isPre && mode == AlertMode.FULL_ADHAN)
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }

    companion object {
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_TIME = "extra_prayer_time"
        const val EXTRA_CITY_NAME = "extra_city_name"
        const val EXTRA_ALERT_MODE = "extra_alert_mode"
        const val EXTRA_RAW_RES = "extra_raw_res"
        const val EXTRA_CUSTOM_URI = "extra_custom_uri"
        const val EXTRA_VOLUME = "extra_volume"
        const val EXTRA_VIBRATE = "extra_vibrate"
        const val EXTRA_VIBRATION_PATTERN = "extra_vibration_pattern"
        const val EXTRA_RESPECT_SILENT = "extra_respect_silent"
        const val EXTRA_RESPECT_DND = "extra_respect_dnd"
        const val EXTRA_IS_PRE_ADHAN = "extra_is_pre_adhan"
        const val EXTRA_PRE_MINUTES = "extra_pre_minutes"
    }
}
