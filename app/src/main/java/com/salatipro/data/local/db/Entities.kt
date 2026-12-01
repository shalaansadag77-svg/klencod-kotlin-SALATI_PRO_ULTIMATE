package com.salatipro.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "quran_bookmarks")
data class QuranBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val surahNumber: Int,
    val ayahNumber: Int,
    val surahName: String,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_surahs")
data class CachedSurahEntity(
    @PrimaryKey val surahNumber: Int,
    val ayahsJson: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_tafsir")
data class CachedTafsirEntity(
    @PrimaryKey val key: String, // "surah:ayah"
    val surahNumber: Int,
    val ayahNumber: Int,
    val tafsirText: String,
    val sourceArabic: String
)

@Entity(tableName = "tasbih_counters")
data class TasbihCounterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val count: Int = 0,
    val dailyGoal: Int = 33,
    val totalAllTime: Int = 0,
    val isCustom: Boolean = false
)

@Entity(tableName = "tasbih_daily_history")
data class TasbihHistoryEntity(
    @PrimaryKey val dateIso: String,
    val totalCount: Int = 0
)

@Entity(tableName = "favorite_adhkar")
data class FavoriteDhikrEntity(
    @PrimaryKey val dhikrId: String
)

@Entity(tableName = "favorite_surahs")
data class FavoriteSurahEntity(
    @PrimaryKey val surahNumber: Int
)

@Entity(tableName = "prayer_logs")
data class PrayerLogEntity(
    @PrimaryKey val dateIso: String,
    val fajr: Boolean = false,
    val dhuhr: Boolean = false,
    val asr: Boolean = false,
    val maghrib: Boolean = false,
    val isha: Boolean = false
)

@Entity(tableName = "fasting_logs")
data class FastingLogEntity(
    @PrimaryKey val dateIso: String,
    val fasted: Boolean = false,
    val note: String = ""
)

@Entity(tableName = "custom_adhan_sounds")
data class CustomAdhanSoundEntity(
    @PrimaryKey val id: String,
    val arabicName: String,
    val englishName: String,
    val muezzinArabic: String,
    val customUri: String,
    val isFajrSpecial: Boolean = false
)


@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val sourceNote: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)


@Entity(tableName = "hifz_progress")
data class HifzProgressEntity(
    @PrimaryKey val surahNumber: Int,
    val memorizedAyahs: Int = 0,
    val totalAyahs: Int = 0,
    val lastReviewedIso: String = ""
)


@Entity(tableName = "ai_local_memory")
data class AiMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val value: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
