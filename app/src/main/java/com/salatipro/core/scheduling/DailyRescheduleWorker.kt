package com.salatipro.core.scheduling

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.salatipro.SalatiProApplication
import com.salatipro.core.widget.PrayerTimesWidgetProvider
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class DailyRescheduleWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SalatiProApplication ?: return Result.success()
        val settings = app.container.settingsRepository.settings.first()
        val sounds = app.container.adhanRepository.allSounds.first()
        app.container.alarmScheduler.scheduleForSettings(settings, sounds)
        PrayerTimesWidgetProvider.updateAllWidgets(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "salati_daily_reschedule"

        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyRescheduleWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
