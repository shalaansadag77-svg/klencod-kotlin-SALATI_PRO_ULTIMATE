package com.salatipro.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class DhikrItem(
    val id: String,
    val categoryId: String,
    val arabicText: String,
    val reference: String,
    val virtue: String = "",
    val targetCount: Int = 1
)

@Serializable
data class DhikrCategory(
    val id: String,
    val arabicTitle: String,
    val englishTitle: String,
    val subtitle: String
)

@Serializable
data class TasbihCounter(
    val id: Long = 0,
    val title: String,
    val count: Int = 0,
    val dailyGoal: Int = 33,
    val totalAllTime: Int = 0,
    val isCustom: Boolean = false
)

@Serializable
data class AsmaAllah(
    val number: Int,
    val arabicName: String,
    val transliteration: String,
    val meaningArabic: String
)
