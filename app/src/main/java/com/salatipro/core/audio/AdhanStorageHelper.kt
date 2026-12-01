package com.salatipro.core.audio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Copies user-selected Adhan audio files into private app storage (filesDir/adhan_sounds)
 * with strict size/integrity validation so corrupted or empty files are rejected cleanly.
 */
object AdhanStorageHelper {
    private const val MAX_AUDIO_BYTES = 50L * 1024L * 1024L // 50 MB safety cap
    private const val MIN_AUDIO_BYTES = 1024L // 1 KB minimum valid audio

    suspend fun copyAudioToAppStorage(context: Context, sourceUri: Uri): Result<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayName = resolveFileName(context, sourceUri)
                val ext = displayName.substringAfterLast('.', "mp3").lowercase().take(6)
                val dir = File(context.filesDir, "adhan_sounds").apply { mkdirs() }
                val destFile = File(dir, "adhan_${UUID.randomUUID().toString().take(8)}.$ext")
                try {
                    val bytesCopied = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        destFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("تعذر قراءة الملف الصوتي المحدد.")

                    if (bytesCopied < MIN_AUDIO_BYTES) {
                        destFile.delete()
                        error("الملف الصوتي فارغ أو تالف (الحجم أقل من 1 كيلوبايت).")
                    }
                    if (bytesCopied > MAX_AUDIO_BYTES) {
                        destFile.delete()
                        error("حجم الملف الصوتي كبير جداً (الحد الأقصى 50 ميجابايت).")
                    }
                } catch (e: Exception) {
                    if (destFile.exists()) destFile.delete()
                    throw e
                }
                displayName.substringBeforeLast('.') to Uri.fromFile(destFile).toString()
            }
        }

    fun deleteLocalCopyIfOwned(context: Context, uriString: String?) {
        if (uriString.isNullOrBlank()) return
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val file = File(uri.path ?: return)
                if (file.absolutePath.startsWith(context.filesDir.absolutePath) && file.exists()) {
                    file.delete()
                }
            }
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "أذان مخصص.mp3"
    }
}
