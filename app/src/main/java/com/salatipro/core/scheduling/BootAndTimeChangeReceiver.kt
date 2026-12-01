package com.salatipro.core.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.salatipro.SalatiProApplication
import com.salatipro.core.widget.PrayerTimesWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootAndTimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? SalatiProApplication ?: return@launch
                val settings = app.container.settingsRepository.settings.first()
                val sounds = app.container.adhanRepository.allSounds.first()
                app.container.alarmScheduler.scheduleForSettings(settings, sounds)
                app.container.dhikrReminderScheduler.schedule(settings.dhikrReminders)
                PrayerTimesWidgetProvider.updateAllWidgets(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
