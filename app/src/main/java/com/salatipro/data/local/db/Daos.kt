package com.salatipro.data.local.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface QuranDao {
    @Query("SELECT * FROM quran_bookmarks ORDER BY createdAtMillis DESC")
    fun observeBookmarks(): Flow<List<QuranBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: QuranBookmarkEntity)

    @Delete
    suspend fun deleteBookmark(bookmark: QuranBookmarkEntity)

    @Query("SELECT * FROM cached_surahs WHERE surahNumber = :surahNumber")
    suspend fun getCachedSurah(surahNumber: Int): CachedSurahEntity?

    @Query("SELECT * FROM cached_surahs")
    suspend fun getAllCachedSurahs(): List<CachedSurahEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheSurah(entity: CachedSurahEntity)

    @Query("SELECT * FROM cached_tafsir WHERE key = :key")
    suspend fun getCachedTafsir(key: String): CachedTafsirEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheTafsir(entity: CachedTafsirEntity)

    @Query("SELECT surahNumber FROM favorite_surahs")
    fun observeFavoriteSurahs(): Flow<List<Int>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteSurah(entity: FavoriteSurahEntity)

    @Query("DELETE FROM favorite_surahs WHERE surahNumber = :surahNumber")
    suspend fun removeFavoriteSurah(surahNumber: Int)
}

@Dao
interface AdhkarDao {
    @Query("SELECT * FROM tasbih_counters ORDER BY id ASC")
    fun observeTasbihCounters(): Flow<List<TasbihCounterEntity>>

    @Query("SELECT COUNT(*) FROM tasbih_counters")
    suspend fun countTasbih(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasbih(counter: TasbihCounterEntity)

    @Update
    suspend fun updateTasbih(counter: TasbihCounterEntity)

    @Delete
    suspend fun deleteTasbih(counter: TasbihCounterEntity)

    @Query("SELECT * FROM tasbih_daily_history ORDER BY dateIso DESC LIMIT 7")
    fun observeWeeklyTasbihHistory(): Flow<List<TasbihHistoryEntity>>

    @Query("SELECT * FROM tasbih_daily_history ORDER BY dateIso DESC LIMIT 30")
    fun observeMonthlyTasbihHistory(): Flow<List<TasbihHistoryEntity>>

    @Query("SELECT * FROM tasbih_daily_history WHERE dateIso = :dateIso")
    suspend fun getTasbihHistoryForDate(dateIso: String): TasbihHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasbihHistory(entity: TasbihHistoryEntity)

    @Query("SELECT dhikrId FROM favorite_adhkar")
    fun observeFavoriteDhikrIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteDhikr(entity: FavoriteDhikrEntity)

    @Query("DELETE FROM favorite_adhkar WHERE dhikrId = :id")
    suspend fun removeFavoriteDhikr(id: String)
}

@Dao
interface PrayerLogDao {
    @Query("SELECT * FROM prayer_logs ORDER BY dateIso DESC LIMIT 30")
    fun observeRecentPrayerLogs(): Flow<List<PrayerLogEntity>>

    @Query("SELECT * FROM prayer_logs WHERE dateIso = :dateIso")
    fun observePrayerLog(dateIso: String): Flow<PrayerLogEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrayerLog(entry: PrayerLogEntity)

    @Query("SELECT * FROM fasting_logs ORDER BY dateIso DESC LIMIT 40")
    fun observeFastingLogs(): Flow<List<FastingLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFastingLog(entry: FastingLogEntity)
}

@Dao
interface CustomAdhanDao {
    @Query("SELECT * FROM custom_adhan_sounds ORDER BY arabicName ASC")
    fun observeCustomSounds(): Flow<List<CustomAdhanSoundEntity>>

    @Query("SELECT * FROM custom_adhan_sounds WHERE id = :id")
    suspend fun getById(id: String): CustomAdhanSoundEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomSound(sound: CustomAdhanSoundEntity)

    @Query("DELETE FROM custom_adhan_sounds WHERE id = :id")
    suspend fun deleteCustomSound(id: String)
}


@Dao
interface AiChatDao {
    @Query("SELECT * FROM ai_chat_messages ORDER BY id ASC")
    fun observeMessages(): Flow<List<AiChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: AiChatMessageEntity)

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAll()
}


@Dao
interface HifzDao {
    @Query("SELECT * FROM hifz_progress ORDER BY surahNumber ASC")
    fun observeAllHifz(): Flow<List<HifzProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHifz(entry: HifzProgressEntity)
}


@Dao
interface AiMemoryDao {
    @Query("SELECT * FROM ai_local_memory ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<AiMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: AiMemoryEntity)

    @Delete
    suspend fun delete(item: AiMemoryEntity)

    @Query("DELETE FROM ai_local_memory")
    suspend fun clearAll()
}
