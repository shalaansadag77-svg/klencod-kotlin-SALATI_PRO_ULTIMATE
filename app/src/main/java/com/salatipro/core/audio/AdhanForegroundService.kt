package com.salatipro.core.audio

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.salatipro.R
import com.salatipro.SalatiProApplication
import com.salatipro.core.notifications.NotificationHelper
import com.salatipro.domain.model.VibrationPattern
import com.salatipro.presentation.adhan.AdhanActivity

class AdhanForegroundService : Service() {

    private lateinit var audioPlayer: AdhanAudioPlayer

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        audioPlayer = AdhanAudioPlayer(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_MUTE -> {
                val nowMuted = !AdhanPlaybackState.state.value.isMuted
                audioPlayer.setMuted(nowMuted)
                AdhanPlaybackState.update { it.copy(isMuted = nowMuted) }
                return START_NOT_STICKY
            }
        }

        // Stop any in-app preview so two Adhans never overlap
        (applicationContext as? SalatiProApplication)?.container?.audioPlayer?.stop()

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "حان الآن موعد الصلاة"
        val body = intent?.getStringExtra(EXTRA_BODY) ?: "صلاتي برو"
        val prayerName = intent?.getStringExtra(EXTRA_PRAYER_NAME) ?: "الصلاة"
        val prayerTime = intent?.getStringExtra(EXTRA_PRAYER_TIME) ?: ""
        val cityName = intent?.getStringExtra(EXTRA_CITY_NAME) ?: ""
        val rawResName = intent?.getStringExtra(EXTRA_RAW_RES) ?: "adhan_default"
        val customUri = intent?.getStringExtra(EXTRA_CUSTOM_URI)
        val volume = intent?.getIntExtra(EXTRA_VOLUME, 85) ?: 85
        val vibrate = intent?.getBooleanExtra(EXTRA_VIBRATE, true) ?: true
        val vibrateOnly = intent?.getBooleanExtra(EXTRA_VIBRATE_ONLY, false) ?: false
        val patternName = intent?.getStringExtra(EXTRA_VIBRATION_PATTERN) ?: VibrationPattern.STANDARD.name
        val respectSilent = intent?.getBooleanExtra(EXTRA_RESPECT_SILENT, false) ?: false
        val respectDnd = intent?.getBooleanExtra(EXTRA_RESPECT_DND, false) ?: false
        val launchFullScreen = intent?.getBooleanExtra(EXTRA_LAUNCH_FULL_SCREEN, true) ?: true

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val isPhoneSilent = audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT ||
            audioManager.ringerMode == AudioManager.RINGER_MODE_VIBRATE
        val isDndActive = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

        val suppressAudio = vibrateOnly || (respectSilent && isPhoneSilent) || (respectDnd && isDndActive)

        val fullScreenIntent = PendingIntent.getActivity(
            this, 10,
            Intent(this, AdhanActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this, 11,
            Intent(this, AdhanForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_ADHAN)
            .setSmallIcon(R.drawable.ic_notification_mosque)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(fullScreenIntent)
            .setFullScreenIntent(fullScreenIntent, true)
            .addAction(0, "إيقاف الأذان", stopIntent)
            .setOngoing(true)
            .build()

        // Android 14 (SDK 34) compliant foreground service start
        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }.onFailure {
            startForeground(NOTIFICATION_ID, notification)
        }

        val pattern = runCatching { VibrationPattern.valueOf(patternName) }.getOrDefault(VibrationPattern.STANDARD)
        if (vibrate && pattern != VibrationPattern.OFF) {
            triggerVibration(pattern)
        }

        AdhanPlaybackState.update {
            LiveAdhanState(
                isPlaying = !suppressAudio,
                isMuted = suppressAudio,
                prayerName = prayerName,
                prayerTimeFormatted = prayerTime,
                cityName = cityName
            )
        }

        if (launchFullScreen) {
            runCatching {
                startActivity(
                    Intent(this, AdhanActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                )
            }
        }

        if (!suppressAudio) {
            if (!customUri.isNullOrBlank()) {
                audioPlayer.playUri(Uri.parse(customUri), volume, useAlarmUsage = true) { stopPlaybackAndSelf() }
            } else {
                audioPlayer.playRawResource(rawResName, volume, useAlarmUsage = true) { stopPlaybackAndSelf() }
            }
        } else {
            // Auto-stop foreground service cleanly after vibration finishes so it never hangs
            Handler(Looper.getMainLooper()).postDelayed({ stopPlaybackAndSelf() }, 4500L)
        }

        return START_NOT_STICKY
    }

    private fun triggerVibration(pattern: VibrationPattern) {
        if (pattern.timings.isEmpty()) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern.timings, -1))
            }
        }
    }

    private fun stopPlaybackAndSelf() {
        audioPlayer.stop()
        AdhanPlaybackState.reset()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        audioPlayer.stop()
        AdhanPlaybackState.reset()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_PLAY = "com.salatipro.ACTION_PLAY_ADHAN"
        const val ACTION_STOP = "com.salatipro.ACTION_STOP_ADHAN"
        const val ACTION_TOGGLE_MUTE = "com.salatipro.ACTION_TOGGLE_MUTE"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_TIME = "extra_prayer_time"
        const val EXTRA_CITY_NAME = "extra_city_name"
        const val EXTRA_RAW_RES = "extra_raw_res"
        const val EXTRA_CUSTOM_URI = "extra_custom_uri"
        const val EXTRA_VOLUME = "extra_volume"
        const val EXTRA_VIBRATE = "extra_vibrate"
        const val EXTRA_VIBRATE_ONLY = "extra_vibrate_only"
        const val EXTRA_VIBRATION_PATTERN = "extra_vibration_pattern"
        const val EXTRA_RESPECT_SILENT = "extra_respect_silent"
        const val EXTRA_RESPECT_DND = "extra_respect_dnd"
        const val EXTRA_LAUNCH_FULL_SCREEN = "extra_launch_full_screen"
        private const val NOTIFICATION_ID = 7001
    }
}
