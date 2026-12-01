package com.salatipro.core.audio

import android.content.Context
import android.media.AudioAttributes as AndroidAudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.RawResourceDataSource
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdhanPreviewState(
    val activeSoundId: String? = null,
    val title: String = "",
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

/**
 * Unified crash-proof internal Adhan audio player.
 * Primary engine: Media3 ExoPlayer (Main-thread guarded, audio focus managed).
 * Automatic fallback: Android native MediaPlayer if ExoPlayer fails on a specific local codec/URI.
 */
class AdhanAudioPlayer(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var exoPlayer: ExoPlayer? = null
    private var fallbackMediaPlayer: MediaPlayer? = null
    private var lastVolume: Float = 0.85f
    private var onCompletedCallback: (() -> Unit)? = null

    private val _previewState = MutableStateFlow(AdhanPreviewState())
    val previewState: StateFlow<AdhanPreviewState> = _previewState.asStateFlow()

    private val progressTicker = object : Runnable {
        override fun run() {
            val exo = exoPlayer
            val mp = fallbackMediaPlayer
            if (exo == null && mp == null) return
            runCatching {
                val pos = exo?.currentPosition?.coerceAtLeast(0L)
                    ?: mp?.currentPosition?.toLong()?.coerceAtLeast(0L) ?: 0L
                val dur = exo?.duration?.takeIf { it != C.TIME_UNSET && it > 0 }
                    ?: mp?.duration?.toLong()?.takeIf { it > 0 }
                    ?: _previewState.value.durationMs
                val playing = exo?.isPlaying ?: mp?.isPlaying ?: false
                _previewState.value = _previewState.value.copy(
                    positionMs = pos,
                    durationMs = dur,
                    isPlaying = playing
                )
            }
            if (exoPlayer != null || fallbackMediaPlayer != null) {
                mainHandler.postDelayed(this, 250L)
            }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else mainHandler.post(block)
    }

    fun playRawResource(
        rawResName: String,
        volumePercent: Int = 85,
        soundId: String = rawResName,
        title: String = "معاينة الأذان",
        useAlarmUsage: Boolean = false,
        onCompleted: (() -> Unit)? = null
    ) {
        val resId = context.resources.getIdentifier(rawResName, "raw", context.packageName)
        if (resId == 0) {
            _previewState.value = AdhanPreviewState(errorMessage = "ملف الصوت المدمج غير موجود ($rawResName)")
            onCompleted?.invoke()
            return
        }
        val uri = RawResourceDataSource.buildRawResourceUri(resId)
        playUri(uri, volumePercent, soundId, title, useAlarmUsage, onCompleted)
    }

    fun playUri(
        uri: Uri,
        volumePercent: Int = 85,
        soundId: String? = null,
        title: String = "الأذان",
        useAlarmUsage: Boolean = false,
        onCompleted: (() -> Unit)? = null
    ) {
        runOnMain {
            stopInternal()
            onCompletedCallback = onCompleted
            lastVolume = (volumePercent.coerceIn(5, 100)) / 100f

            val exoAttempt = runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(if (useAlarmUsage) C.USAGE_ALARM else C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build()

                val exo = ExoPlayer.Builder(context.applicationContext).build().apply {
                    setAudioAttributes(attrs, true)
                    volume = lastVolume
                    setMediaItem(MediaItem.fromUri(uri))
                    addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _previewState.value = _previewState.value.copy(
                                isPlaying = isPlaying,
                                isPaused = !isPlaying && playbackState == Player.STATE_READY
                            )
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            when (playbackState) {
                                Player.STATE_READY -> {
                                    val dur = duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
                                    _previewState.value = _previewState.value.copy(durationMs = dur, errorMessage = null)
                                }
                                Player.STATE_ENDED -> {
                                    val cb = onCompletedCallback
                                    stopInternal()
                                    cb?.invoke()
                                }
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            // Automatic fallback to native Android MediaPlayer before surfacing error
                            tryNativeMediaPlayerFallback(uri, soundId, title, useAlarmUsage)
                        }
                    })
                    prepare()
                    play()
                }
                exoPlayer = exo
                _previewState.value = AdhanPreviewState(
                    activeSoundId = soundId,
                    title = title,
                    isPlaying = true,
                    isPaused = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    errorMessage = null
                )
                mainHandler.post(progressTicker)
            }

            exoAttempt.onFailure {
                tryNativeMediaPlayerFallback(uri, soundId, title, useAlarmUsage)
            }
        }
    }

    private fun tryNativeMediaPlayerFallback(
        uri: Uri,
        soundId: String?,
        title: String,
        useAlarmUsage: Boolean
    ) {
        val savedCallback = onCompletedCallback
        stopInternal()
        onCompletedCallback = savedCallback
        val res = runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AndroidAudioAttributes.Builder()
                        .setUsage(if (useAlarmUsage) AndroidAudioAttributes.USAGE_ALARM else AndroidAudioAttributes.USAGE_MEDIA)
                        .setContentType(AndroidAudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context.applicationContext, uri)
                setVolume(lastVolume, lastVolume)
                setOnCompletionListener {
                    val cb = onCompletedCallback
                    stopInternal()
                    cb?.invoke()
                }
                setOnErrorListener { _, _, _ ->
                    val cb = onCompletedCallback
                    stopInternal()
                    _previewState.value = AdhanPreviewState(
                        errorMessage = "تعذر تشغيل الملف الصوتي. تأكد أن الملف سليم وبصيغة مدعومة (MP3 / M4A / AAC / WAV)."
                    )
                    cb?.invoke()
                    true
                }
                prepare()
                start()
            }
            fallbackMediaPlayer = mp
            _previewState.value = AdhanPreviewState(
                activeSoundId = soundId,
                title = title,
                isPlaying = true,
                isPaused = false,
                positionMs = 0L,
                durationMs = mp.duration.toLong().coerceAtLeast(0L),
                errorMessage = null
            )
            mainHandler.post(progressTicker)
        }
        res.onFailure {
            val cb = onCompletedCallback
            stopInternal()
            _previewState.value = AdhanPreviewState(
                errorMessage = "الملف الصوتي تالف أو غير مدعوم. اختر ملفاً آخر بصيغة MP3 أو M4A أو WAV."
            )
            cb?.invoke()
        }
    }

    fun togglePauseResume() {
        runOnMain {
            runCatching {
                exoPlayer?.let { exo ->
                    if (exo.isPlaying) {
                        exo.pause()
                        _previewState.value = _previewState.value.copy(isPlaying = false, isPaused = true)
                    } else {
                        exo.play()
                        _previewState.value = _previewState.value.copy(isPlaying = true, isPaused = false)
                    }
                    return@runOnMain
                }
                fallbackMediaPlayer?.let { mp ->
                    if (mp.isPlaying) {
                        mp.pause()
                        _previewState.value = _previewState.value.copy(isPlaying = false, isPaused = true)
                    } else {
                        mp.start()
                        _previewState.value = _previewState.value.copy(isPlaying = true, isPaused = false)
                    }
                }
            }
        }
    }

    fun seekTo(positionMs: Long) {
        runOnMain {
            val safe = positionMs.coerceAtLeast(0L)
            runCatching {
                exoPlayer?.seekTo(safe)
                fallbackMediaPlayer?.seekTo(safe.toInt())
                _previewState.value = _previewState.value.copy(positionMs = safe)
            }
        }
    }

    fun setVolumePercent(volumePercent: Int) {
        runOnMain {
            lastVolume = (volumePercent.coerceIn(5, 100)) / 100f
            runCatching {
                exoPlayer?.volume = lastVolume
                fallbackMediaPlayer?.setVolume(lastVolume, lastVolume)
            }
        }
    }

    fun setMuted(muted: Boolean) {
        runOnMain {
            val v = if (muted) 0f else lastVolume
            runCatching {
                exoPlayer?.volume = v
                fallbackMediaPlayer?.setVolume(v, v)
            }
        }
    }

    fun stop() {
        runOnMain { stopInternal() }
    }

    private fun stopInternal() {
        mainHandler.removeCallbacks(progressTicker)
        onCompletedCallback = null
        runCatching {
            exoPlayer?.stop()
            exoPlayer?.release()
        }
        exoPlayer = null
        runCatching {
            fallbackMediaPlayer?.stop()
            fallbackMediaPlayer?.release()
        }
        fallbackMediaPlayer = null
        _previewState.value = AdhanPreviewState()
    }
}
