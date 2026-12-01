package com.salatipro.core.ai

import android.content.Context
import com.salatipro.data.local.assets.LocalAssetDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AiKbEntry(
    val id: String,
    val keywords: List<String>,
    val title: String,
    val answer: String,
    val source: String
)

data class SalatiAiResponse(
    val text: String,
    val sourceNote: String
)

/**
 * 100% Offline-First Islamic Assistant Engine for SALATI PRO.
 * Uses a curated, verified local knowledge base + local Quran index lookup +
 * strict religious safety guardrails (never fabricates verses, hadiths, or fatwas).
 */
class SalatiAiEngine(
    private val context: Context,
    private val assetDataSource: LocalAssetDataSource
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val diacriticsRegex = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
    private var cachedKb: List<AiKbEntry>? = null

    private val fatwaSensitiveTerms = listOf(
        "فتوى", "فتوي", "حلال ام حرام", "هل يجوز", "طلاق", "ميراث", "ربا", "زكاه الاسهم",
        "كفاره", "نذر", "حكم الشرع", "مفتي", "خلافي"
    )

    suspend fun answer(rawQuery: String): SalatiAiResponse = withContext(Dispatchers.IO) {
        val norm = normalize(rawQuery)
        if (norm.length < 2) {
            return@withContext SalatiAiResponse(
                text = "مرحباً بك في مساعد صلاتي الذكي (يعمل محلياً دون إنترنت). اكتب سؤالك حول الصلاة، الوضوء، الأذكار، خطة حفظ القرآن، أو كيفية استخدام التطبيق.",
                sourceNote = "مساعد محلي — SALATI AI"
            )
        }

        // 1. Strict Fatwa / Complex Fiqh Guardrail
        if (fatwaSensitiveTerms.any { norm.contains(normalize(it)) }) {
            return@withContext SalatiAiResponse(
                text = "هذا السؤال يتعلق بحكم شرعي خاص أو مسألة فقهية دقيقة. مساعد صلاتي ليس مفتياً ولا يصدر فتاوى شرعية مستقلة؛ يُنصح بعرض سؤالك على أهل العلم والجهات الإفتائية الموثوقة في بلدك للحصول على إجابة دقيقة تناسب حالتك.",
                sourceNote = "سياسة الموثوقية الشرعية — SALATI AI"
            )
        }

        // 2. Dynamic Khatma / Ward Calculator if user mentions days
        val dayMatch = Regex("(\\d+)").find(rawQuery)
        if (dayMatch != null && (norm.contains("ختم") || norm.contains("ورد") || norm.contains("صفح"))) {
            val days = dayMatch.groupValues[1].toIntOrNull()?.coerceIn(3, 365) ?: 30
            val pagesPerDay = kotlin.math.ceil(604.0 / days).toInt()
            val perPrayer = kotlin.math.ceil(pagesPerDay / 5.0).toInt()
            return@withContext SalatiAiResponse(
                text = "خطة ختم القرآن في $days يوماً:\n• إجمالي صفحات المصحف: 604 صفحات تقريباً.\n• الورد اليومي المطلوب: نحو $pagesPerDay صفحة يومياً.\n• التوزيع المقترح: قرابة $perPrayer صفحات بعد كل صلاة مكتوبة.\n\nيمكنك المتابعة وحفظ آخر موضع قراءة مباشرة من قسم المصحف في التطبيق.",
                sourceNote = "حاسبة ورد القرآن المحلية — SALATI AI"
            )
        }

        // 3. Local Quran Surah lookup
        val surahs = assetDataSource.getSurahList()
        val matchedSurah = surahs.firstOrNull { s ->
            val sNorm = normalize(s.arabicName)
            sNorm.length >= 2 && (norm.contains("سوره $sNorm") || norm == sNorm)
        }
        if (matchedSurah != null && !norm.contains("معني") && !norm.contains("تفسير")) {
            return@withContext SalatiAiResponse(
                text = "سورة ${matchedSurah.arabicName} (${matchedSurah.englishName}):\n• ترتيبها في المصحف: السورة رقم ${matchedSurah.number}.\n• نوعها: ${matchedSurah.revelationType}.\n• عدد آياتها: ${matchedSurah.ayahCount} آية.\n• تبدأ في الجزء رقم ${matchedSurah.juzStart}.\n\nيمكنك فتحها وقراءتها أو الاستماع إليها من قسم «المصحف» في الشريط السفلي.",
                sourceNote = "فهرس المصحف الموثّق المخزن محلياً"
            )
        }

        // 4. Curated Local Verified Knowledge Base Search
        val kb = loadKb()
        var bestEntry: AiKbEntry? = null
        var bestScore = 0
        for (entry in kb) {
            var score = 0
            for (kw in entry.keywords) {
                val nkw = normalize(kw)
                if (norm.contains(nkw)) score += if (nkw.length >= 5) 3 else 2
            }
            if (score > bestScore) {
                bestScore = score
                bestEntry = entry
            }
        }

        if (bestEntry != null && bestScore >= 2) {
            return@withContext SalatiAiResponse(
                text = "${bestEntry.title}\n\n${bestEntry.answer}",
                sourceNote = "المصدر: ${bestEntry.source}"
            )
        }

        // 5. Honest fallback (never hallucinate)
        SalatiAiResponse(
            text = "المعلومات الموثّقة المخزنة محلياً في المساعد لا تكفي للإجابة بدقة عن هذا السؤال حالياً (يعمل هذا المساعد دون اتصال بالإنترنت وبمعرفة محدودة وموثّقة فقط لضمان عدم اختلاق معلومات دينية).\n\nجرّب سؤالي عن: صفة الوضوء، صفة الصلاة، خطة حفظ القرآن، تنظيم ورد الختمة، أذكار اليوم، معلومات أي سورة، أو كيفية استخدام ميزات التطبيق.",
            sourceNote = "مساعد محلي محدود المعرفة — يعمل دون إنترنت"
        )
    }

    private fun loadKb(): List<AiKbEntry> {
        return cachedKb ?: runCatching {
            val raw = context.assets.open("salati_ai_kb.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            json.decodeFromString<List<AiKbEntry>>(raw)
        }.getOrDefault(emptyList()).also { cachedKb = it }
    }

    private fun normalize(input: String): String {
        return input.replace(diacriticsRegex, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .lowercase()
            .trim()
    }
}
