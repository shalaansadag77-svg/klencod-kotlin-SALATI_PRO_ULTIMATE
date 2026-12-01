package com.salatipro.core.scheduling

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.salatipro.MainActivity
import com.salatipro.R
import com.salatipro.core.notifications.NotificationHelper
import com.salatipro.domain.model.DhikrAlertStyle

class DhikrReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationHelper.createChannels(context)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "ذكر الله"
        val text = intent.getStringExtra(EXTRA_TEXT) ?: "سبحان الله وبحمده"
        val style = runCatching {
            DhikrAlertStyle.valueOf(intent.getStringExtra(EXTRA_STYLE) ?: DhikrAlertStyle.VIBRATE.name)
        }.getOrDefault(DhikrAlertStyle.VIBRATE)

        val openIntent = PendingIntent.getActivity(
            context, 8299,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification_mosque)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setSilent(style == DhikrAlertStyle.SILENT)

        NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % 10000).toInt(), builder.build())
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_STYLE = "extra_style"
    }
}
