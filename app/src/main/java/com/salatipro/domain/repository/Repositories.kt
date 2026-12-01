package com.salatipro.domain.repository

import com.salatipro.domain.model.*
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun update(transform: (AppSettings) -> AppSettings)
    suspend fun replace(settings: AppSettings)
    suspend fun getWorldCities(): List<CityInfo>
}

interface QuranRepository {
    suspend fun getAllSurahs(): List<SurahMeta>
    suspend fun getSurahAyahs(surahNumber: Int): Result<List<Ayah>>
    suspend fun getAyahTafsir(surahNumber: Int, ayahNumber: Int): Result<AyahTafsir>
    suspend fun searchAyahs(query: String): List<Ayah>
    val bookmarks: Flow<List<QuranBookmark>>
    val favoriteSurahNumbers: Flow<List<Int>>
    val readingProgress: Flow<ReadingProgress>
    suspend fun addBookmark(bookmark: QuranBookmark)
    suspend fun deleteBookmark(bookmark: QuranBookmark)
    suspend fun toggleFavoriteSurah(surahNumber: Int, isCurrentlyFavorite: Boolean)
    suspend fun saveReadingProgress(progress: ReadingProgress)
}

interface AdhkarRepository {
    suspend fun getCategories(): List<DhikrCategory>
    suspend fun getItemsByCategory(categoryId: String): List<DhikrItem>
    suspend fun getAllItems(): List<DhikrItem>
    suspend fun getAsmaUlHusna(): List<AsmaAllah>
    val favoriteDhikrIds: Flow<List<String>>
    val tasbihCounters: Flow<List<TasbihCounter>>
    val weeklyTasbihTotals: Flow<List<Pair<String, Int>>>
    val monthlyTasbihTotals: Flow<List<Pair<String, Int>>>
    suspend fun ensureDefaultTasbihCounters()
    suspend fun toggleFavoriteDhikr(id: String, isCurrentlyFavorite: Boolean)
    suspend fun incrementTasbih(counter: TasbihCounter)
    suspend fun resetTasbih(counter: TasbihCounter)
    suspend fun addCustomTasbih(title: String, dailyGoal: Int)
    suspend fun deleteTasbih(counter: TasbihCounter)
}

interface PrayerLogRepository {
    fun observeTodayPrayerLog(dateIso: String): Flow<PrayerLogEntry>
    val recentPrayerLogs: Flow<List<PrayerLogEntry>>
    val fastingLogs: Flow<List<FastingLogEntry>>
    suspend fun upsertPrayerLog(entry: PrayerLogEntry)
    suspend fun upsertFastingLog(entry: FastingLogEntry)
}

interface AdhanRepository {
    val allSounds: Flow<List<AdhanSound>>
    suspend fun addUserSound(name: String, uri: String, isFajr: Boolean = false): AdhanSound
    suspend fun removeUserSound(id: String): String?
}
