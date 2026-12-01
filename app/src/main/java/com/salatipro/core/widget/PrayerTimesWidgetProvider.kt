package com.salatipro.core.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.salatipro.MainActivity
import com.salatipro.R
import com.salatipro.SalatiProApplication
import com.salatipro.core.calculation.HijriCalendarEngine
import com.salatipro.core.util.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class PrayerTimesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        CoroutineScope(Dispatchers.IO).launch {
            val app = context.applicationContext as? SalatiProApplication ?: return@launch
            val settings = app.container.settingsRepository.settings.first()
            val (today, next) = app.container.getNextPrayerUseCase(settings)
            val hijri = HijriCalendarEngine.gregorianToHijri(LocalDate.now(), settings.hijriDayOffset)

            val launchIntent = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (id in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_prayer_times).apply {
                    setOnClickPendingIntent(R.id.widget_root, launchIntent)
                    setTextViewText(R.id.widget_city, "صلاتي برو • ${settings.selectedCity.arabicName}")
                    setTextViewText(R.id.widget_hijri, hijri.formattedArabic())
                    setTextViewText(
                        R.id.widget_next_prayer,
                        "${next.prayerType.arabicName} — ${DateTimeUtils.formatTime(next.targetTime)}"
                    )
                    setTextViewText(R.id.widget_remaining, DateTimeUtils.formatCountdown(next.remainingMillis))
                    setTextViewText(R.id.widget_fajr, "فجر\n${DateTimeUtils.formatTime(today.fajr)}")
                    setTextViewText(R.id.widget_dhuhr, "ظهر\n${DateTimeUtils.formatTime(today.dhuhr)}")
                    setTextViewText(R.id.widget_asr, "عصر\n${DateTimeUtils.formatTime(today.asr)}")
                    setTextViewText(R.id.widget_maghrib, "مغرب\n${DateTimeUtils.formatTime(today.maghrib)}")
                    setTextViewText(R.id.widget_isha, "عشاء\n${DateTimeUtils.formatTime(today.isha)}")
                }
                appWidgetManager.updateAppWidget(id, views)
            }
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PrayerTimesWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, PrayerTimesWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
