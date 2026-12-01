package com.salatipro.core.audio

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.salatipro.domain.model.QuranReciter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class QuranPlaybackState(
    val isPlaying: Boolean = false,
    val surahNumber: Int = 0,
    val activeAyahNumber: Int = 0,
    val totalAyahsInSurah: Int = 0,
    val reciterId: String = "ar.alafasy",
    val repeatMode: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val isDownloading: Boolean = false,
    val downloadedStorageMb: Double = 0.0,
    val statusText: String? = null
)

class QuranAudioController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private val _state = MutableStateFlow(QuranPlaybackState(downloadedStorageMb = computeStorageMb()))
    val state: StateFlow<QuranPlaybackState> = _state.asStateFlow()

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else mainHandler.post(block)
    }

    private fun ensurePlayer(): ExoPlayer {
        return player ?: ExoPlayer.Builder(context.applicationContext).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                true
            )
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.value = _state.value.copy(isPlaying = isPlaying)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) handleTrackEnded()
                }

                override fun onPlayerError(error: PlaybackException) {
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        statusText = "تعذر تشغيل التلاوة — تحقق من الاتصال أو نزّل السورة محلياً"
                    )
                }
            })
            player = this
        }
    }

    private fun handleTrackEnded() {
        val st = _state.value
        when {
            st.activeAyahNumber > 0 && st.repeatMode == 1 -> {
                playAyah(st.surahNumber, st.activeAyahNumber, st.totalAyahsInSurah, st.reciterId)
            }
            st.activeAyahNumber > 0 && st.activeAyahNumber < st.totalAyahsInSurah -> {
                playAyah(st.surahNumber, st.activeAyahNumber + 1, st.totalAyahsInSurah, st.reciterId)
            }
            st.repeatMode == 2 && st.surahNumber > 0 -> {
                if (st.activeAyahNumber > 0) playAyah(st.surahNumber, 1, st.totalAyahsInSurah, st.reciterId)
                else playFullSurah(st.surahNumber, st.totalAyahsInSurah, st.reciterId)
            }
            else -> _state.value = st.copy(isPlaying = false)
        }
    }

    fun playFullSurah(surahNumber: Int, totalAyahs: Int, reciterId: String) {
        runOnMain {
            val reciter = QuranReciter.byId(reciterId)
            val localFile = getOfflineSurahFile(reciterId, surahNumber)
            val uri: Uri? = when {
                localFile.exists() && localFile.length() > 1024 -> Uri.fromFile(localFile)
                !reciter.surahBaseUrl.isNullOrBlank() -> {
                    val padded = surahNumber.toString().padStart(3, '0')
                    Uri.parse("${reciter.surahBaseUrl}$padded.mp3")
                }
                else -> null
            }

            if (uri == null) {
                _state.value = _state.value.copy(
                    isPlaying = false,
                    statusText = "ملفات ${reciter.arabicName} غير مدمجة — استورد ملف السورة الصوتي من جهازك لتشغيله دون إنترنت."
                )
                return@runOnMain
            }

            runCatching {
                val exo = ensurePlayer()
                exo.setMediaItem(MediaItem.fromUri(uri))
                exo.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
                exo.prepare()
                exo.play()
                _state.value = _state.value.copy(
                    isPlaying = true,
                    surahNumber = surahNumber,
                    activeAyahNumber = 0,
                    totalAyahsInSurah = totalAyahs,
                    reciterId = reciterId,
                    statusText = if (localFile.exists()) "تشغيل محلي (Offline) — ${reciter.arabicName}" else "تشغيل السورة — ${reciter.arabicName}"
                )
            }
        }
    }

    fun playAyah(surahNumber: Int, ayahNumber: Int, totalAyahs: Int, reciterId: String) {
        runOnMain {
            val reciter = QuranReciter.byId(reciterId)
            if (reciter.ayahFolder.isNullOrBlank()) {
                playFullSurah(surahNumber, totalAyahs, reciterId)
                return@runOnMain
            }
            val sPad = surahNumber.toString().padStart(3, '0')
            val aPad = ayahNumber.toString().padStart(3, '0')
            val url = "https://everyayah.com/data/${reciter.ayahFolder}/$sPad$aPad.mp3"
            runCatching {
                val exo = ensurePlayer()
                exo.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
                exo.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
                exo.prepare()
                exo.play()
                _state.value = _state.value.copy(
                    isPlaying = true,
                    surahNumber = surahNumber,
                    activeAyahNumber = ayahNumber,
                    totalAyahsInSurah = totalAyahs,
                    reciterId = reciterId,
                    statusText = "الآية $ayahNumber — ${reciter.arabicName}"
                )
            }
        }
    }

    suspend fun importLocalSurahAudio(surahNumber: Int, reciterId: String, sourceUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = getOfflineSurahFile(reciterId, surahNumber)
                target.parentFile?.mkdirs()
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: error("تعذر قراءة الملف الصوتي")
                _state.value = _state.value.copy(
                    downloadedStorageMb = computeStorageMb(),
                    statusText = "تم حفظ ملف السورة محلياً بنجاح"
                )
            }
        }

    fun nextAyah() {
        val st = _state.value
        if (st.surahNumber > 0 && st.activeAyahNumber < st.totalAyahsInSurah) {
            playAyah(st.surahNumber, (st.activeAyahNumber + 1).coerceAtLeast(1), st.totalAyahsInSurah, st.reciterId)
        }
    }

    fun previousAyah() {
        val st = _state.value
        if (st.surahNumber > 0 && st.activeAyahNumber > 1) {
            playAyah(st.surahNumber, st.activeAyahNumber - 1, st.totalAyahsInSurah, st.reciterId)
        }
    }

    fun togglePlayPause() {
        runOnMain {
            val exo = player ?: return@runOnMain
            if (exo.isPlaying) exo.pause() else exo.play()
        }
    }

    fun cycleRepeatMode() {
        _state.value = _state.value.copy(repeatMode = (_state.value.repeatMode + 1) % 3)
    }

    fun cycleSpeed() {
        runOnMain {
            val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
            val idx = speeds.indexOfFirst { it == _state.value.playbackSpeed }.coerceAtLeast(0)
            val next = speeds[(idx + 1) % speeds.size]
            player?.playbackParameters = PlaybackParameters(next)
            _state.value = _state.value.copy(playbackSpeed = next)
        }
    }

    fun isSurahDownloaded(reciterId: String, surahNumber: Int): Boolean {
        val f = getOfflineSurahFile(reciterId, surahNumber)
        return f.exists() && f.length() > 1024
    }

    suspend fun downloadSurahOffline(surahNumber: Int, reciterId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val reciter = QuranReciter.byId(reciterId)
        if (reciter.surahBaseUrl.isNullOrBlank()) {
            _state.value = _state.value.copy(statusText = "استخدم زر استيراد ملف السورة لهذا القارئ.")
            return@withContext Result.failure(IllegalStateException("Local import required"))
        }
        _state.value = _state.value.copy(isDownloading = true, statusText = "جاري تنزيل السورة للاستماع دون إنترنت...")
        runCatching {
            val padded = surahNumber.toString().padStart(3, '0')
            val url = URL("${reciter.surahBaseUrl}$padded.mp3")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 20000
            }
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            val target = getOfflineSurahFile(reciterId, surahNumber)
            target.parentFile?.mkdirs()
            conn.inputStream.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            _state.value = _state.value.copy(
                isDownloading = false,
                downloadedStorageMb = computeStorageMb(),
                statusText = "تم تنزيل السورة بنجاح للاستماع دون إنترنت"
            )
        }.onFailure {
            _state.value = _state.value.copy(isDownloading = false, statusText = "تعذر التنزيل — تحقق من اتصال الإنترنت")
        }
    }

    fun deleteAllDownloadedAudio() {
        val rootDir = File(context.filesDir, "quran_audio")
        if (rootDir.exists()) rootDir.deleteRecursively()
        _state.value = _state.value.copy(
            downloadedStorageMb = 0.0,
            statusText = "تم حذف جميع الملفات الصوتية المنزّلة وتحرير المساحة"
        )
    }

    private fun computeStorageMb(): Double {
        val rootDir = File(context.filesDir, "quran_audio")
        if (!rootDir.exists()) return 0.0
        val bytes = rootDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return bytes / (1024.0 * 1024.0)
    }

    fun stop() {
        runOnMain {
            runCatching {
                player?.stop()
                player?.release()
            }
            player = null
            _state.value = _state.value.copy(isPlaying = false)
        }
    }

    private fun getOfflineSurahFile(reciterId: String, surahNumber: Int): File {
        val dir = File(context.filesDir, "quran_audio/$reciterId")
        return File(dir, "${surahNumber.toString().padStart(3, '0')}.mp3")
    }
}
