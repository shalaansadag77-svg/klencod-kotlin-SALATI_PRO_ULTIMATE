package com.salatipro

import android.app.Application
import com.salatipro.core.notifications.NotificationHelper
import com.salatipro.core.scheduling.DailyRescheduleWorker
import com.salatipro.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SalatiProApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
        DailyRescheduleWorker.enqueue(this)

        appScope.launch {
            container.adhkarRepository.ensureDefaultTasbihCounters()
            val settings = container.settingsRepository.settings.first()
            val sounds = container.adhanRepository.allSounds.first()
            container.alarmScheduler.scheduleForSettings(settings, sounds)
            container.dhikrReminderScheduler.schedule(settings.dhikrReminders)
        }
    }
}
