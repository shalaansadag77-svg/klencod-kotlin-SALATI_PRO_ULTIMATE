package com.salatipro.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationHelper {
    const val CHANNEL_ADHAN = "salati_adhan_channel"
    const val CHANNEL_PRE_ADHAN = "salati_pre_adhan_channel"
    const val CHANNEL_REMINDERS = "salati_reminders_channel"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val adhanChannel = NotificationChannel(
            CHANNEL_ADHAN,
            "تنبيهات الأذان والصلوات",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "إشعارات دخول وقت الصلاة وتشغيل الأذان"
            setSound(null, null) // Audio is managed directly by AdhanForegroundService via Media3
            enableVibration(true)
        }

        val preAdhanChannel = NotificationChannel(
            CHANNEL_PRE_ADHAN,
            "التنبيه قبل الصلاة",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "تذكير قبل دخول وقت الصلاة بمدة يحددها المستخدم"
        }

        val remindersChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "تنبيهات رمضان والجمعة والأذكار",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "تذكير السحور والإفطار وسورة الكهف يوم الجمعة"
        }

        nm.createNotificationChannels(listOf(adhanChannel, preAdhanChannel, remindersChannel))
    }
}
