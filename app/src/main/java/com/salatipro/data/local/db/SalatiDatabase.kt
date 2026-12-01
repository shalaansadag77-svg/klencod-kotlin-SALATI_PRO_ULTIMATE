package com.salatipro.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        QuranBookmarkEntity::class,
        CachedSurahEntity::class,
        CachedTafsirEntity::class,
        TasbihCounterEntity::class,
        TasbihHistoryEntity::class,
        FavoriteDhikrEntity::class,
        FavoriteSurahEntity::class,
        PrayerLogEntity::class,
        FastingLogEntity::class,
        CustomAdhanSoundEntity::class,
        AiChatMessageEntity::class,
        HifzProgressEntity::class,
        AiMemoryEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class SalatiDatabase : RoomDatabase() {
    abstract fun quranDao(): QuranDao
    abstract fun adhkarDao(): AdhkarDao
    abstract fun prayerLogDao(): PrayerLogDao
    abstract fun customAdhanDao(): CustomAdhanDao
    abstract fun aiChatDao(): AiChatDao
    abstract fun hifzDao(): HifzDao
    abstract fun aiMemoryDao(): AiMemoryDao

    companion object {
        @Volatile
        private var INSTANCE: SalatiDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `cached_tafsir` (`key` TEXT NOT NULL, `surahNumber` INTEGER NOT NULL, `ayahNumber` INTEGER NOT NULL, `tafsirText` TEXT NOT NULL, `sourceArabic` TEXT NOT NULL, PRIMARY KEY(`key`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `tasbih_daily_history` (`dateIso` TEXT NOT NULL, `totalCount` INTEGER NOT NULL, PRIMARY KEY(`dateIso`))")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `ai_chat_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `isUser` INTEGER NOT NULL, `text` TEXT NOT NULL, `sourceNote` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `hifz_progress` (`surahNumber` INTEGER NOT NULL, `memorizedAyahs` INTEGER NOT NULL, `totalAyahs` INTEGER NOT NULL, `lastReviewedIso` TEXT NOT NULL, PRIMARY KEY(`surahNumber`))")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `ai_local_memory` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `label` TEXT NOT NULL, `value` TEXT NOT NULL, `updatedAtMillis` INTEGER NOT NULL)")
            }
        }

        fun getInstance(context: Context): SalatiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SalatiDatabase::class.java,
                    "salati_pro_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
