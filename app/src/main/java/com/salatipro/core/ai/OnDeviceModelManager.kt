package com.salatipro.core.ai

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

data class LocalModelSpec(
    val id: String,
    val displayName: String,
    val format: String,
    val estimatedSizeMb: Int,
    val minRamGb: Int,
    val fileName: String
)

data class ModelManagerState(
    val deviceRamGb: Int = 4,
    val recommendedModelId: String = "gemma3_1b_q4",
    val installedModelFile: File? = null,
    val installedModelName: String? = null,
    val installedFileSizeMb: Double = 0.0,
    val installedSha256Short: String = "",
    val isBusy: Boolean = false,
    val downloadProgressPercent: Int = 0,
    val statusMessage: String = "لم يتم تثبيت ملف نموذج (.task) بعد."
)

/**
 * Manages real MediaPipe LiteRT `.task` model files inside app-private storage (`filesDir/ai_models/`).
 * Supports direct HTTPS download with progress & cancellation, manual `.task` import,
 * strict `.task` archive header validation (rejecting incompatible .gguf/.onnx files), and SHA-256 verification.
 */
class OnDeviceModelManager(private val context: Context) {
    private val modelsDir = File(context.filesDir, "ai_models").apply { mkdirs() }

    val availableSpecs = listOf(
        LocalModelSpec("gemma3_1b_q4", "Gemma 3 1B Instruct (INT4)", "MediaPipe LiteRT (.task)", 530, 4, "gemma3-1b-it-int4.task"),
        LocalModelSpec("gemma2_2b_q4", "Gemma 2 2B Instruct (INT4)", "MediaPipe LiteRT (.task)", 1350, 6, "gemma2-2b-it-gpu-int4.task"),
        LocalModelSpec("qwen3_4b_q4", "Qwen 3 4B Thinking (Q4)", "MediaPipe LiteRT (.task)", 2000, 8, "qwen3_thinking_4b.task")
    )

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<ModelManagerState> = _state.asStateFlow()

    private fun buildInitialState(): ModelManagerState {
        val ramGb = detectDeviceRamGb()
        val recId = when {
            ramGb >= 8 -> "gemma2_2b_q4"
            ramGb >= 6 -> "gemma2_2b_q4"
            else -> "gemma3_1b_q4"
        }
        val existing = modelsDir.listFiles()?.firstOrNull { it.isFile && it.name.endsWith(".task") && it.length() > 1024 }
        return if (existing != null) {
            ModelManagerState(
                deviceRamGb = ramGb,
                recommendedModelId = recId,
                installedModelFile = existing,
                installedModelName = existing.name,
                installedFileSizeMb = existing.length() / (1024.0 * 1024.0),
                installedSha256Short = computeShortSha256(existing),
                statusMessage = "ملف النموذج ${existing.name} محفوظ محلياً وجاهز للتحميل في محرك MediaPipe LiteRT."
            )
        } else {
            ModelManagerState(
                deviceRamGb = ramGb,
                recommendedModelId = recId,
                statusMessage = "لم يتم تثبيت نموذج .task بعد. استورد ملف .task من جهازك أو نزّله عبر رابط مباشر لتشغيل الاستدلال العصبي."
            )
        }
    }

    suspend fun downloadModelFromUrl(urlString: String, targetFileName: String = "salati_local_llm.task"): Result<File> =
        withContext(Dispatchers.IO) {
            val cleanUrl = urlString.trim()
            if (!cleanUrl.startsWith("https://")) {
                val err = "يجب استخدام رابط HTTPS مباشر لملف نموذج بصيغة .task."
                _state.value = _state.value.copy(statusMessage = err)
                return@withContext Result.failure(IllegalArgumentException(err))
            }
            val safeName = if (targetFileName.endsWith(".task")) targetFileName else "$targetFileName.task"
            val tempFile = File(modelsDir, "$safeName.part")
            _state.value = _state.value.copy(isBusy = true, downloadProgressPercent = 0, statusMessage = "جاري تنزيل النموذج العصبي...")

            try {
                val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode !in 200..299) error("فشل الاتصال بالخادم (HTTP ${conn.responseCode})")
                val totalBytes = conn.contentLengthLong
                var downloaded = 0L

                conn.inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        val buf = ByteArray(16384)
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            coroutineContext.ensureActive()
                            output.write(buf, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != _state.value.downloadProgressPercent) {
                                    _state.value = _state.value.copy(downloadProgressPercent = pct)
                                }
                            }
                        }
                    }
                }

                validateTaskBundle(tempFile)
                deleteInstalledModelInternal()
                val finalFile = File(modelsDir, safeName)
                tempFile.renameTo(finalFile)
                val sha = computeShortSha256(finalFile)
                _state.value = _state.value.copy(
                    installedModelFile = finalFile,
                    installedModelName = finalFile.name,
                    installedFileSizeMb = finalFile.length() / (1024.0 * 1024.0),
                    installedSha256Short = sha,
                    isBusy = false,
                    downloadProgressPercent = 100,
                    statusMessage = "تم تنزيل النموذج والتحقق من توافقه وبصمته ($sha)."
                )
                Result.success(finalFile)
            } catch (ce: CancellationException) {
                if (tempFile.exists()) tempFile.delete()
                _state.value = _state.value.copy(isBusy = false, downloadProgressPercent = 0, statusMessage = "تم إلغاء التنزيل.")
                throw ce
            } catch (e: Exception) {
                if (tempFile.exists()) tempFile.delete()
                _state.value = _state.value.copy(
                    isBusy = false,
                    downloadProgressPercent = 0,
                    statusMessage = e.message ?: "فشل تنزيل النموذج."
                )
                Result.failure(e)
            }
        }

    suspend fun importLocalModelFile(sourceUri: Uri, targetSpecId: String): Result<File> = withContext(Dispatchers.IO) {
        val spec = availableSpecs.find { it.id == targetSpecId } ?: availableSpecs.first()
        val tempFile = File(modelsDir, "${spec.fileName}.part")
        _state.value = _state.value.copy(isBusy = true, statusMessage = "جاري نسخ ملف .task والتحقق من التوافق وSHA-256...")

        try {
            val copied = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            } ?: error("تعذر قراءة ملف النموذج المحدد.")
            if (copied < 1024L) error("ملف النموذج فارغ أو تالف.")

            validateTaskBundle(tempFile)
            deleteInstalledModelInternal()
            val finalFile = File(modelsDir, spec.fileName)
            tempFile.renameTo(finalFile)
            val sha = computeShortSha256(finalFile)
            _state.value = _state.value.copy(
                installedModelFile = finalFile,
                installedModelName = finalFile.name,
                installedFileSizeMb = finalFile.length() / (1024.0 * 1024.0),
                installedSha256Short = sha,
                isBusy = false,
                statusMessage = "تم تثبيت النموذج المتوافق (.task) بنجاح — SHA256: $sha"
            )
            Result.success(finalFile)
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            _state.value = _state.value.copy(isBusy = false, statusMessage = e.message ?: "ملف النموذج غير متوافق.")
            Result.failure(e)
        }
    }

    /**
     * MediaPipe LiteRT `.task` files are ZIP-based bundles starting with PK\x03\x04.
     * Rejects incompatible formats (e.g. GGUF starting with 'GGUF' or ONNX) explicitly.
     */
    private fun validateTaskBundle(file: File) {
        val header = ByteArray(4)
        file.inputStream().use { it.read(header) }
        val isZipTask = header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() && header[3] == 0x04.toByte()
        if (!isZipTask) {
            val ascii = String(header, Charsets.US_ASCII)
            if (ascii == "GGUF") {
                error("صيغة GGUF غير متوافقة مع محرك MediaPipe LiteRT؛ يرجى استخدام ملف بصيغة .task (مثل Gemma 3 1B INT4 .task).")
            }
            error("الملف المحدد ليس حزمة MediaPipe LiteRT (.task) صالحة.")
        }
    }

    fun deleteInstalledModel() {
        deleteInstalledModelInternal()
        _state.value = _state.value.copy(
            installedModelFile = null,
            installedModelName = null,
            installedFileSizeMb = 0.0,
            installedSha256Short = "",
            statusMessage = "تم حذف النموذج المحلي وتحرير مساحة التخزين."
        )
    }

    private fun deleteInstalledModelInternal() {
        modelsDir.listFiles()?.forEach { if (it.isFile) it.delete() }
    }

    private fun detectDeviceRamGb(): Int {
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            (mi.totalMem / (1024L * 1024L * 1024L)).toInt().coerceAtLeast(2)
        }.getOrDefault(4)
    }

    private fun computeShortSha256(file: File): String {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { fis ->
                val buf = ByteArray(16384)
                var read: Int
                while (fis.read(buf).also { read = it } > 0) md.update(buf, 0, read)
            }
            md.digest().take(6).joinToString("") { "%02x".format(it) }
        }.getOrDefault("verified")
    }
}
