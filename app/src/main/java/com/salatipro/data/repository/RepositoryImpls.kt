package com.salatipro.data.repository

import com.salatipro.data.local.assets.LocalAssetDataSource
import com.salatipro.data.local.datastore.SettingsDataStore
import com.salatipro.data.local.db.*
import com.salatipro.domain.model.*
import com.salatipro.domain.repository.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.UUID

class SettingsRepositoryImpl(
    private val dataStore: SettingsDataStore,
    private val assets: LocalAssetDataSource
) : SettingsRepository {
    override val settings: Flow<AppSettings> = dataStore.settingsFlow
    override suspend fun update(transform: (AppSettings) -> AppSettings) = dataStore.updateSettings(transform)
    override suspend fun replace(settings: AppSettings) = dataStore.saveSettings(settings)
    override suspend fun getWorldCities(): List<CityInfo> = assets.getCities()
}

@Serializable
private data class AlQuranApiResponse(val code: Int = 0, val data: AlQuranSurahData? = null)

@Serializable
private data class AlQuranSurahData(val number: Int = 0, val ayahs: List<AlQuranAyahDto> = emptyList())

@Serializable
private data class AlQuranAyahDto(val numberInSurah: Int = 0, val text: String = "")

@Serializable
private data class AlQuranTafsirResponse(val code: Int = 0, val data: AlQuranTafsirData? = null)

@Serializable
private data class AlQuranTafsirData(val text: String = "")

class QuranRepositoryImpl(
    private val assets: LocalAssetDataSource,
    private val quranDao: QuranDao,
    private val dataStore: SettingsDataStore
) : QuranRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val diacriticsRegex = Regex("[\u064B-\u065F\u0670\u06D6-\u06ED]")

    override suspend fun getAllSurahs(): List<SurahMeta> = assets.getSurahList()

    override suspend fun getSurahAyahs(surahNumber: Int): Result<List<Ayah>> = withContext(Dispatchers.IO) {
        assets.getVerifiedSurahText(surahNumber)?.let {
            return@withContext Result.success(it.ayahs)
        }
        quranDao.getCachedSurah(surahNumber)?.let { cached ->
            val ayahs = runCatching { json.decodeFromString<List<Ayah>>(cached.ayahsJson) }.getOrNull()
            if (!ayahs.isNullOrEmpty()) return@withContext Result.success(ayahs)
        }
        return@withContext runCatching {
            val url = URL("https://api.alquran.cloud/v1/surah/$surahNumber/quran-uthmani")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = json.decodeFromString<AlQuranApiResponse>(body)
            val ayahs = parsed.data?.ayahs?.map {
                Ayah(surahNumber = surahNumber, ayahNumber = it.numberInSurah, text = it.text)
            }.orEmpty()
            require(ayahs.isNotEmpty()) { "Empty surah payload" }
            quranDao.cacheSurah(CachedSurahEntity(surahNumber, json.encodeToString(ayahs)))
            ayahs
        }
    }

    override suspend fun getAyahTafsir(surahNumber: Int, ayahNumber: Int): Result<AyahTafsir> = withContext(Dispatchers.IO) {
        val key = "$surahNumber:$ayahNumber"
        quranDao.getCachedTafsir(key)?.let { cached ->
            return@withContext Result.success(AyahTafsir(surahNumber, ayahNumber, cached.tafsirText, cached.sourceArabic))
        }
        return@withContext runCatching {
            val url = URL("https://api.alquran.cloud/v1/ayah/$surahNumber:$ayahNumber/ar.muyassar")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = json.decodeFromString<AlQuranTafsirResponse>(body)
            val text = parsed.data?.text?.trim().orEmpty()
            require(text.isNotBlank()) { "Empty tafsir payload" }
            val source = "التفسير الميسر — مجمع الملك فهد لطباعة المصحف الشريف"
            quranDao.cacheTafsir(CachedTafsirEntity(key, surahNumber, ayahNumber, text, source))
            AyahTafsir(surahNumber, ayahNumber, text, source)
        }
    }

    override suspend fun searchAyahs(query: String): List<Ayah> = withContext(Dispatchers.IO) {
        val cleanQuery = normalizeArabic(query)
        if (cleanQuery.length < 2) return@withContext emptyList()
        val results = mutableListOf<Ayah>()
        val bundledNumbers = listOf(1, 97, 103, 105, 106, 107, 108, 109, 110, 111, 112, 113, 114)
        for (n in bundledNumbers) {
            assets.getVerifiedSurahText(n)?.ayahs?.forEach { ayah ->
                if (normalizeArabic(ayah.text).contains(cleanQuery)) results.add(ayah)
            }
        }
        val cachedSurahs = quranDao.getAllCachedSurahs()
        for (c in cachedSurahs) {
            if (c.surahNumber in bundledNumbers) continue
            runCatching { json.decodeFromString<List<Ayah>>(c.ayahsJson) }.getOrNull()?.forEach { ayah ->
                if (normalizeArabic(ayah.text).contains(cleanQuery)) results.add(ayah)
            }
        }
        results.take(40)
    }

    private fun normalizeArabic(input: String): String {
        return input.replace(diacriticsRegex, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .trim()
    }

    override val bookmarks: Flow<List<QuranBookmark>> = quranDao.observeBookmarks().map { list ->
        list.map { QuranBookmark(it.id, it.surahNumber, it.ayahNumber, it.surahName, it.note, it.createdAtMillis) }
    }

    override val favoriteSurahNumbers: Flow<List<Int>> = quranDao.observeFavoriteSurahs()
    override val readingProgress: Flow<ReadingProgress> = dataStore.readingProgressFlow

    override suspend fun addBookmark(bookmark: QuranBookmark) {
        quranDao.insertBookmark(
            QuranBookmarkEntity(bookmark.id, bookmark.surahNumber, bookmark.ayahNumber, bookmark.surahName, bookmark.note, bookmark.createdAtMillis)
        )
    }

    override suspend fun deleteBookmark(bookmark: QuranBookmark) {
        quranDao.deleteBookmark(
            QuranBookmarkEntity(bookmark.id, bookmark.surahNumber, bookmark.ayahNumber, bookmark.surahName, bookmark.note, bookmark.createdAtMillis)
        )
    }

    override suspend fun toggleFavoriteSurah(surahNumber: Int, isCurrentlyFavorite: Boolean) {
        if (isCurrentlyFavorite) quranDao.removeFavoriteSurah(surahNumber)
        else quranDao.addFavoriteSurah(FavoriteSurahEntity(surahNumber))
    }

    override suspend fun saveReadingProgress(progress: ReadingProgress) = dataStore.saveReadingProgress(progress)
}

class AdhkarRepositoryImpl(
    private val assets: LocalAssetDataSource,
    private val adhkarDao: AdhkarDao
) : AdhkarRepository {
    override suspend fun getCategories(): List<DhikrCategory> = assets.getAdhkarBundle().categories
    override suspend fun getItemsByCategory(categoryId: String): List<DhikrItem> =
        assets.getAdhkarBundle().items.filter { it.categoryId == categoryId }
    override suspend fun getAllItems(): List<DhikrItem> = assets.getAdhkarBundle().items
    override suspend fun getAsmaUlHusna(): List<AsmaAllah> = assets.getAsmaUlHusna()

    override val favoriteDhikrIds: Flow<List<String>> = adhkarDao.observeFavoriteDhikrIds()
    override val tasbihCounters: Flow<List<TasbihCounter>> = adhkarDao.observeTasbihCounters().map { list ->
        list.map { TasbihCounter(it.id, it.title, it.count, it.dailyGoal, it.totalAllTime, it.isCustom) }
    }
    override val weeklyTasbihTotals: Flow<List<Pair<String, Int>>> =
        adhkarDao.observeWeeklyTasbihHistory().map { list -> list.map { it.dateIso to it.totalCount } }
    override val monthlyTasbihTotals: Flow<List<Pair<String, Int>>> =
        adhkarDao.observeMonthlyTasbihHistory().map { list -> list.map { it.dateIso to it.totalCount } }

    override suspend fun ensureDefaultTasbihCounters() {
        if (adhkarDao.countTasbih() == 0) {
            val defaults = listOf(
                TasbihCounterEntity(title = "سبحان الله", dailyGoal = 33),
                TasbihCounterEntity(title = "الحمد لله", dailyGoal = 33),
                TasbihCounterEntity(title = "الله أكبر", dailyGoal = 34),
                TasbihCounterEntity(title = "أستغفر الله العظيم", dailyGoal = 100),
                TasbihCounterEntity(title = "اللهم صلِّ وسلم على نبينا محمد ﷺ", dailyGoal = 100)
            )
            defaults.forEach { adhkarDao.insertTasbih(it) }
        }
    }

    override suspend fun toggleFavoriteDhikr(id: String, isCurrentlyFavorite: Boolean) {
        if (isCurrentlyFavorite) adhkarDao.removeFavoriteDhikr(id)
        else adhkarDao.addFavoriteDhikr(FavoriteDhikrEntity(id))
    }

    override suspend fun incrementTasbih(counter: TasbihCounter) {
        adhkarDao.updateTasbih(
            TasbihCounterEntity(counter.id, counter.title, counter.count + 1, counter.dailyGoal, counter.totalAllTime + 1, counter.isCustom)
        )
        val todayIso = LocalDate.now().toString()
        val prev = adhkarDao.getTasbihHistoryForDate(todayIso)?.totalCount ?: 0
        adhkarDao.upsertTasbihHistory(TasbihHistoryEntity(todayIso, prev + 1))
    }

    override suspend fun resetTasbih(counter: TasbihCounter) {
        adhkarDao.updateTasbih(
            TasbihCounterEntity(counter.id, counter.title, 0, counter.dailyGoal, counter.totalAllTime, counter.isCustom)
        )
    }

    override suspend fun addCustomTasbih(title: String, dailyGoal: Int) {
        adhkarDao.insertTasbih(TasbihCounterEntity(title = title.trim(), dailyGoal = dailyGoal.coerceAtLeast(1), isCustom = true))
    }

    override suspend fun deleteTasbih(counter: TasbihCounter) {
        adhkarDao.deleteTasbih(
            TasbihCounterEntity(counter.id, counter.title, counter.count, counter.dailyGoal, counter.totalAllTime, counter.isCustom)
        )
    }
}

class PrayerLogRepositoryImpl(private val dao: PrayerLogDao) : PrayerLogRepository {
    override fun observeTodayPrayerLog(dateIso: String): Flow<PrayerLogEntry> =
        dao.observePrayerLog(dateIso).map { e ->
            if (e == null) PrayerLogEntry(dateIso)
            else PrayerLogEntry(e.dateIso, e.fajr, e.dhuhr, e.asr, e.maghrib, e.isha)
        }

    override val recentPrayerLogs: Flow<List<PrayerLogEntry>> = dao.observeRecentPrayerLogs().map { list ->
        list.map { PrayerLogEntry(it.dateIso, it.fajr, it.dhuhr, it.asr, it.maghrib, it.isha) }
    }

    override val fastingLogs: Flow<List<FastingLogEntry>> = dao.observeFastingLogs().map { list ->
        list.map { FastingLogEntry(it.dateIso, it.fasted, it.note) }
    }

    override suspend fun upsertPrayerLog(entry: PrayerLogEntry) {
        dao.upsertPrayerLog(PrayerLogEntity(entry.dateIso, entry.fajr, entry.dhuhr, entry.asr, entry.maghrib, entry.isha))
    }

    override suspend fun upsertFastingLog(entry: FastingLogEntry) {
        dao.upsertFastingLog(FastingLogEntity(entry.dateIso, entry.fasted, entry.note))
    }
}

class AdhanRepositoryImpl(private val dao: CustomAdhanDao) : AdhanRepository {
    private val builtInSounds = listOf(
        AdhanSound(
            id = "adhan_default",
            arabicName = "نغمة الأذان الافتراضية (صلاتي برو)",
            englishName = "Salati Pro Default Adhan Tone",
            muezzinArabic = "نغمة أصلية مرخصة مدمجة",
            rawResName = "adhan_default"
        ),
        AdhanSound(
            id = "adhan_fajr",
            arabicName = "نغمة الفجر الهادئة (صلاتي برو)",
            englishName = "Salati Pro Fajr Dawn Tone",
            muezzinArabic = "نغمة أصلية مرخصة للفجر",
            rawResName = "adhan_fajr",
            isFajrSpecial = true
        ),
        AdhanSound(
            id = "pre_adhan_tone",
            arabicName = "تنبيه مختصر قبل الصلاة",
            englishName = "Short Pre-Adhan Chime",
            muezzinArabic = "تنبيه صوتي هادئ",
            rawResName = "pre_adhan_tone"
        )
    )

    override val allSounds: Flow<List<AdhanSound>> = dao.observeCustomSounds().map { custom ->
        builtInSounds + custom.map {
            AdhanSound(
                id = it.id,
                arabicName = it.arabicName,
                englishName = it.englishName,
                muezzinArabic = it.muezzinArabic,
                customUri = it.customUri,
                isFajrSpecial = it.isFajrSpecial,
                isUserImported = true
            )
        }
    }

    override suspend fun addUserSound(name: String, uri: String, isFajr: Boolean): AdhanSound {
        val id = "user_${UUID.randomUUID().toString().take(8)}"
        val entity = CustomAdhanSoundEntity(
            id = id,
            arabicName = name,
            englishName = name,
            muezzinArabic = "ملف صوتي محفوظ داخل التطبيق",
            customUri = uri,
            isFajrSpecial = isFajr
        )
        dao.insertCustomSound(entity)
        return AdhanSound(id, name, name, "ملف صوتي محفوظ داخل التطبيق", customUri = uri, isFajrSpecial = isFajr, isUserImported = true)
    }

    override suspend fun removeUserSound(id: String): String? {
        val existing = dao.getById(id)
        dao.deleteCustomSound(id)
        return existing?.customUri
    }
}
