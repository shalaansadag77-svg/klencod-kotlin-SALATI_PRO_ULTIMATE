package com.salatipro.core.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.salatipro.domain.model.DhikrReminderSettings
import java.time.LocalTime
import java.time.ZonedDateTime

class DhikrReminderScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(config: DhikrReminderSettings) {
        cancelAll()
        if (!config.enabled) return

        val now = ZonedDateTime.now()
        val phrases = listOf(
            "سبحان الله وبحمده، سبحان الله العظيم",
            "أستغفر الله العظيم وأتوب إليه",
            "اللهم صلِّ وسلم على نبينا محمد ﷺ",
            "لا حول ولا قوة إلا بالله العلي العظيم",
            "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير",
            "رَبِّ اغْفِرْ لِي وَتُبْ عَلَيَّ إِنَّكَ أَنْتَ التَّوَّابُ الرَّحِيمُ"
        )

        var scheduled = 0
        var candidate = now.plusHours(config.intervalHours.coerceIn(1, 12).toLong())
        var guard = 0
        while (scheduled < config.dailyCount.coerceIn(1, 12) && guard < 24) {
            guard++
            val h = candidate.hour
            if (!isQuietHour(h, config.quietStartHour, config.quietEndHour)) {
                val intent = Intent(context, DhikrReminderReceiver::class.java).apply {
                    putExtra(DhikrReminderReceiver.EXTRA_TITLE, "ذكر الله — صلاتي برو")
                    putExtra(DhikrReminderReceiver.EXTRA_TEXT, phrases[scheduled % phrases.size])
                    putExtra(DhikrReminderReceiver.EXTRA_STYLE, config.alertStyle.name)
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    BASE_REQ_CODE + scheduled,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, candidate.toInstant().toEpochMilli(), pi)
                scheduled++
            }
            candidate = candidate.plusHours(config.intervalHours.coerceIn(1, 12).toLong())
        }
    }

    fun cancelAll() {
        for (i in 0 until 12) {
            val pi = PendingIntent.getBroadcast(
                context,
                BASE_REQ_CODE + i,
                Intent(context, DhikrReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun isQuietHour(hour: Int, start: Int, end: Int): Boolean {
        return if (start <= end) hour in start until end
        else hour >= start || hour < end
    }

    companion object {
        private const val BASE_REQ_CODE = 8200
    }
}
