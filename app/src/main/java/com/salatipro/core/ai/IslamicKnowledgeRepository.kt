package com.salatipro.core.ai

import com.salatipro.data.local.assets.LocalAssetDataSource

data class VerifiedIslamicReference(
    val title: String,
    val content: String,
    val source: String
)

/**
 * Dedicated repository for verified local Islamic knowledge retrieval (Quran, Adhkar, Worship guides, App help).
 * Supplies verified source grounding to CloudAiEngine and LocalLlmInferenceEngine without fabricating religious text.
 */
class IslamicKnowledgeRepository(
    private val localEngine: SalatiAiEngine,
    private val assets: LocalAssetDataSource
) {
    suspend fun retrieveForPrompt(query: String): List<VerifiedIslamicReference> {
        val refs = mutableListOf<VerifiedIslamicReference>()
        val kbRes = localEngine.answer(query)
        if (!kbRes.sourceNote.contains("محدود المعرفة")) {
            refs.add(
                VerifiedIslamicReference(
                    title = "مرجع محلي موثّق",
                    content = kbRes.text,
                    source = kbRes.sourceNote
                )
            )
        }
        // Match authentic Adhkar if user asks about dua/dhikr/morning/evening/sleep
        val adhkar = assets.getAdhkarBundle().items
        val qTrim = query.trim()
        if (qTrim.length >= 3) {
            adhkar.filter { it.arabicText.contains(qTrim) || it.virtue.contains(qTrim) }
                .take(2)
                .forEach { d ->
                    refs.add(
                        VerifiedIslamicReference(
                            title = "ذكر مأثور",
                            content = d.arabicText,
                            source = d.reference
                        )
                    )
                }
        }
        return refs
    }
}
