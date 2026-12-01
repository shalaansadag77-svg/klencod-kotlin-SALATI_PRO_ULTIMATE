package com.salatipro.core.ai

import com.salatipro.data.local.db.AiChatDao
import com.salatipro.data.local.db.AiChatMessageEntity
import com.salatipro.data.local.db.AiMemoryDao
import com.salatipro.data.local.db.AiMemoryEntity
import com.salatipro.domain.model.AiRoutingMode
import com.salatipro.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ActiveAiEngineType(val arabicLabel: String) {
    CLOUD("الذكاء السحابي (Cloud AI)"),
    LOCAL_LLM("النموذج العصبي المحلي (MediaPipe LiteRT)"),
    VERIFIED_LOCAL_KB("مرجع إسلامي محلي موثّق (بدون LLM)"),
    UNAVAILABLE("غير متصل / غير مهيّأ")
}

data class RoutedAiResult(
    val text: String,
    val engineUsed: ActiveAiEngineType,
    val sourceSummary: String,
    val verifiedReferences: List<VerifiedIslamicReference> = emptyList(),
    val elapsedMs: Long = 0L
)

class AiConversationManager(private val dao: AiChatDao) {
    val messages: Flow<List<AiChatMessageEntity>> = dao.observeMessages()

    fun searchMessages(query: String): Flow<List<AiChatMessageEntity>> = dao.observeMessages().map { list ->
        val q = query.trim()
        if (q.isEmpty()) list else list.filter { it.text.contains(q, ignoreCase = true) || it.sourceNote.contains(q, ignoreCase = true) }
    }

    suspend fun saveUserMessage(text: String) {
        dao.insertMessage(AiChatMessageEntity(isUser = true, text = text))
    }

    suspend fun saveAssistantMessage(text: String, sourceNote: String) {
        dao.insertMessage(AiChatMessageEntity(isUser = false, text = text, sourceNote = sourceNote))
    }

    suspend fun clearConversation() = dao.clearAll()
}

class AiMemoryManager(private val dao: AiMemoryDao) {
    val memories: Flow<List<AiMemoryEntity>> = dao.observeAll()

    suspend fun saveOrUpdate(id: Long = 0, label: String, value: String) {
        if (label.isBlank() || value.isBlank()) return
        dao.upsert(AiMemoryEntity(id = id, label = label.trim(), value = value.trim(), updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun delete(item: AiMemoryEntity) = dao.delete(item)
    suspend fun clearAll() = dao.clearAll()
}

/**
 * Intelligent Hybrid AI Router:
 * Priority (Automatic mode):
 * 1. CloudAiEngine when online & configured
 * 2. LocalLlmInferenceEngine (MediaPipe LiteRT .task) when offline or cloud fails & model is loaded
 * 3. IslamicKnowledgeRepository verified local lookup when neither LLM is available
 * 4. Honest error state if neither engine nor verified local match exists
 */
class AiEngineRouter(
    private val cloudEngine: CloudAiEngine,
    private val localLlm: LocalLlmInferenceEngine,
    private val knowledgeRepo: IslamicKnowledgeRepository
) {
    fun currentAvailableEngine(settings: AppSettings): ActiveAiEngineType {
        val cloudReady = cloudEngine.isOnline() && cloudEngine.isConfigured(settings.cloudProxyUrl)
        return when (settings.aiRoutingMode) {
            AiRoutingMode.CLOUD_ONLY -> if (cloudReady) ActiveAiEngineType.CLOUD else ActiveAiEngineType.UNAVAILABLE
            AiRoutingMode.LOCAL_ONLY -> if (localLlm.isReady) ActiveAiEngineType.LOCAL_LLM else ActiveAiEngineType.VERIFIED_LOCAL_KB
            AiRoutingMode.AUTOMATIC -> when {
                cloudReady -> ActiveAiEngineType.CLOUD
                localLlm.isReady -> ActiveAiEngineType.LOCAL_LLM
                else -> ActiveAiEngineType.VERIFIED_LOCAL_KB
            }
        }
    }

    fun isOnline(): Boolean = cloudEngine.isOnline()

    fun cancelAll() {
        cloudEngine.cancelActiveRequest()
        localLlm.cancelGeneration()
    }

    suspend fun routeAndGenerate(
        question: String,
        settings: AppSettings,
        recentHistory: List<CloudChatTurn>,
        approvedMemories: List<AiMemoryEntity>,
        onPartialToken: (String, ActiveAiEngineType) -> Unit
    ): RoutedAiResult {
        val startMs = System.currentTimeMillis()
        val refs = knowledgeRepo.retrieveForPrompt(question)
        val systemPrompt = buildSystemPrompt(approvedMemories, refs)

        // 1. Try Cloud AI when allowed and configured
        val allowCloud = settings.aiRoutingMode == AiRoutingMode.AUTOMATIC || settings.aiRoutingMode == AiRoutingMode.CLOUD_ONLY
        if (allowCloud && cloudEngine.isOnline() && cloudEngine.isConfigured(settings.cloudProxyUrl)) {
            val cloudRes = cloudEngine.streamCompletion(
                proxyUrl = settings.cloudProxyUrl,
                appToken = settings.cloudAppToken,
                modelId = settings.cloudModelId,
                systemPrompt = systemPrompt,
                history = recentHistory + CloudChatTurn("user", question),
                onPartialText = { partial -> onPartialToken(partial, ActiveAiEngineType.CLOUD) }
            )
            if (cloudRes.isSuccess) {
                val elapsed = System.currentTimeMillis() - startMs
                val srcNames = refs.map { it.source }.distinct().joinToString(" • ")
                return RoutedAiResult(
                    text = cloudRes.getOrThrow(),
                    engineUsed = ActiveAiEngineType.CLOUD,
                    sourceSummary = "سحابي (${settings.cloudModelId}) • ${elapsed}ms" + if (srcNames.isNotBlank()) " • $srcNames" else "",
                    verifiedReferences = refs,
                    elapsedMs = elapsed
                )
            } else if (settings.aiRoutingMode == AiRoutingMode.CLOUD_ONLY) {
                return RoutedAiResult(
                    text = "تعذر الاتصال بالذكاء السحابي: ${cloudRes.exceptionOrNull()?.localizedMessage ?: "خطأ في الشبكة"}. يمكنك التبديل إلى الوضع التلقائي أو المحلي من إعدادات المساعد.",
                    engineUsed = ActiveAiEngineType.UNAVAILABLE,
                    sourceSummary = "خطأ اتصال سحابي"
                )
            }
        } else if (settings.aiRoutingMode == AiRoutingMode.CLOUD_ONLY) {
            return RoutedAiResult(
                text = if (!cloudEngine.isOnline()) "لا يوجد اتصال بالإنترنت حالياً ووضع «الذكاء السحابي فقط» مفعّل."
                else "يرجى إدخال رابط الخادم الوسيط (Backend Proxy HTTPS) في إعدادات المساعد لتفعيل الذكاء السحابي.",
                engineUsed = ActiveAiEngineType.UNAVAILABLE,
                sourceSummary = "الذكاء السحابي غير مهيّأ"
            )
        }

        // 2. Fallback to Local Neural LLM (MediaPipe LiteRT) if loaded
        if (localLlm.isReady) {
            var localOutput = ""
            var localErr: String? = null
            val fullPrompt = "$systemPrompt\n\nسؤال المستخدم: $question\nالإجابة:"
            val doneLatch = kotlinx.coroutines.CompletableDeferred<Unit>()
            localLlm.generateStreaming(
                prompt = fullPrompt,
                onPartialToken = { acc ->
                    localOutput = acc
                    onPartialToken(acc, ActiveAiEngineType.LOCAL_LLM)
                },
                onCompleted = { finalStr, _ ->
                    localOutput = finalStr
                    doneLatch.complete(Unit)
                },
                onError = { err ->
                    localErr = err
                    doneLatch.complete(Unit)
                }
            )
            doneLatch.await()
            val elapsed = System.currentTimeMillis() - startMs
            if (localErr == null && localOutput.isNotBlank()) {
                val m = localLlm.metrics.value
                return RoutedAiResult(
                    text = localOutput,
                    engineUsed = ActiveAiEngineType.LOCAL_LLM,
                    sourceSummary = "نموذج محلي (${m.loadedModelName ?: "LiteRT"} • ${m.activeBackend}) • ${elapsed}ms",
                    verifiedReferences = refs,
                    elapsedMs = elapsed
                )
            }
        }

        // 3. Verified Local Islamic Knowledge Fallback (Honestly labeled as non-LLM)
        if (refs.isNotEmpty()) {
            val combined = refs.joinToString("\n\n") { "${it.content}\n(${it.source})" }
            return RoutedAiResult(
                text = "$combined\n\n[ملاحظة: هذه نتيجة من المرجع الإسلامي المحلي الموثّق لأن الذكاء السحابي غير مهيّأ/غير متصل والنموذج العصبي المحلي غير محمّل حالياً.]",
                engineUsed = ActiveAiEngineType.VERIFIED_LOCAL_KB,
                sourceSummary = "مرجع محلي موثّق (بدون LLM) • ${refs.first().source}",
                verifiedReferences = refs,
                elapsedMs = System.currentTimeMillis() - startMs
            )
        }

        // 4. Honest Unavailable State
        return RoutedAiResult(
            text = "لا يتوفر حالياً محرك ذكاء اصطناعي نشط ولا مرجع محلي مطابق لهذا السؤال. لتفعيل الذكاء السحابي أضف رابط الخادم الوسيط في إعدادات المساعد، أو حمّل نموذج .task محلياً للاستخدام دون إنترنت.",
            engineUsed = ActiveAiEngineType.UNAVAILABLE,
            sourceSummary = "لا يوجد محرك AI نشط حالياً"
        )
    }

    private fun buildSystemPrompt(memories: List<AiMemoryEntity>, refs: List<VerifiedIslamicReference>): String = buildString {
        appendLine("أنت «مساعد صلاتي الذكي (SALATI AI)»، مساعد إسلامي عربي متقدم داخل تطبيق SALATI PRO.")
        appendLine("قواعد صارمة لا يجوز مخالفتها:")
        appendLine("1. أجب باللغة العربية الفصيحة الواضحة، وافهم اللهجة اليمنية واللهجات العربية بشكل طبيعي ولطيف عند الحاجة.")
        appendLine("2. لا تخترع أبداً آيات قرآنية أو أحاديث أو أسانيد أو فتاوى أو روابط مصادر غير مؤكدة.")
        appendLine("3. اذكر اسم السورة ورقم الآية بدقة عند الاستشهاد بالقرآن، ولا تُعدّل النص القرآني مطلقاً.")
        appendLine("4. ميّز بوضوح بين النص الشرعي الموثّق وبين الشرح أو التنظيم العملي.")
        appendLine("5. لست مفتياً؛ في المسائل الفقهية الخلافية أو الفتاوى الخاصة وجّه المستخدم بلطف إلى أهل العلم الموثوقين.")
        if (memories.isNotEmpty()) {
            appendLine("\nتفضيلات وخطط المستخدم المحفوظة محلياً:")
            memories.forEach { appendLine("- ${it.label}: ${it.value}") }
        }
        if (refs.isNotEmpty()) {
            appendLine("\nمراجع محلية موثّقة مرتبطة بسؤال المستخدم:")
            refs.forEach { appendLine("- [${it.source}]: ${it.content}") }
        }
    }
}
