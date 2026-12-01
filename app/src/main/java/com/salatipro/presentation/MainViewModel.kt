package com.salatipro.presentation

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.salatipro.core.audio.AdhanForegroundService
import com.salatipro.core.audio.AdhanPreviewState
import com.salatipro.core.audio.AdhanStorageHelper
import com.salatipro.core.audio.QuranPlaybackState
import com.salatipro.core.calculation.HijriCalendarEngine
import com.salatipro.core.calculation.QiblaCalculator
import com.salatipro.core.permissions.PermissionHelper
import com.salatipro.core.permissions.SystemReadinessStatus
import com.salatipro.core.sensors.CompassReading
import com.salatipro.core.util.BackupManager
import com.salatipro.core.util.DateTimeUtils
import com.salatipro.core.widget.PrayerTimesWidgetProvider
import com.salatipro.core.ai.LlmRuntimeMetrics
import com.salatipro.core.ai.ActiveAiEngineType
import com.salatipro.core.ai.CloudChatTurn
import com.salatipro.core.ai.ModelManagerState
import com.salatipro.core.ai.VerifiedIslamicReference
import com.salatipro.data.local.db.AiMemoryEntity
import com.salatipro.data.local.db.AiChatMessageEntity
import com.salatipro.data.local.db.HifzProgressEntity
import kotlinx.coroutines.Job
import com.salatipro.di.AppContainer
import com.salatipro.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

data class HomeUiState(
    val settings: AppSettings = AppSettings(),
    val todayTimes: PrayerTimesDay? = null,
    val nextPrayer: NextPrayerInfo? = null,
    val hijriDate: HijriDate = HijriCalendarEngine.gregorianToHijri(LocalDate.now()),
    val gregorianDate: LocalDate = LocalDate.now(),
    val isRamadan: Boolean = false,
    val duaOfTheDay: DhikrItem? = null,
    val ayahOfTheDay: Pair<String, String>? = null,
    val readiness: SystemReadinessStatus = SystemReadinessStatus(true, true, false, false),
    val locationStatusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val container: AppContainer,
    private val appContext: Context
) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val allSounds: StateFlow<List<AdhanSound>> = container.adhanRepository.allSounds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adhanPreviewState: StateFlow<AdhanPreviewState> = container.audioPlayer.previewState

    val bookmarks: StateFlow<List<QuranBookmark>> = container.quranRepository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteSurahs: StateFlow<List<Int>> = container.quranRepository.favoriteSurahNumbers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val readingProgress: StateFlow<ReadingProgress> = container.quranRepository.readingProgress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReadingProgress())

    val tasbihCounters: StateFlow<List<TasbihCounter>> = container.adhkarRepository.tasbihCounters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weeklyTasbihTotals: StateFlow<List<Pair<String, Int>>> = container.adhkarRepository.weeklyTasbihTotals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyTasbihTotals: StateFlow<List<Pair<String, Int>>> = container.adhkarRepository.monthlyTasbihTotals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteDhikrIds: StateFlow<List<String>> = container.adhkarRepository.favoriteDhikrIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayPrayerLog: StateFlow<PrayerLogEntry> = container.prayerLogRepository
        .observeTodayPrayerLog(LocalDate.now().toString())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrayerLogEntry(LocalDate.now().toString()))

    val recentPrayerLogs: StateFlow<List<PrayerLogEntry>> = container.prayerLogRepository.recentPrayerLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fastingLogs: StateFlow<List<FastingLogEntry>> = container.prayerLogRepository.fastingLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiMessages: StateFlow<List<AiChatMessageEntity>> = container.aiChatDao.observeMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val modelManagerState: StateFlow<ModelManagerState> = container.modelManager.state
    val llmMetrics: StateFlow<LlmRuntimeMetrics> = container.llmEngine.metrics
    val aiMemories: StateFlow<List<AiMemoryEntity>> = container.aiMemoryDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private var modelDownloadJob: Job? = null
    val availableModelSpecs = container.modelManager.availableSpecs

    private val _aiStreamingText = MutableStateFlow<String?>(null)
    val aiStreamingText: StateFlow<String?> = _aiStreamingText.asStateFlow()

    private val _isAiGenerating = MutableStateFlow(false)
    val isAiGenerating: StateFlow<Boolean> = _isAiGenerating.asStateFlow()

    private var aiGenJob: Job? = null

    private val _activeAiEngine = MutableStateFlow(ActiveAiEngineType.VERIFIED_LOCAL_KB)
    val activeAiEngine: StateFlow<ActiveAiEngineType> = _activeAiEngine.asStateFlow()

    private val _lastVerifiedReferences = MutableStateFlow<List<VerifiedIslamicReference>>(emptyList())
    val lastVerifiedReferences: StateFlow<List<VerifiedIslamicReference>> = _lastVerifiedReferences.asStateFlow()

    private val _aiSearchQuery = MutableStateFlow("")
    val aiSearchQuery: StateFlow<String> = _aiSearchQuery.asStateFlow()

    val filteredAiMessages: StateFlow<List<AiChatMessageEntity>> = combine(aiMessages, _aiSearchQuery) { list, q ->
        val trimmed = q.trim()
        if (trimmed.isEmpty()) list
        else list.filter { it.text.contains(trimmed, ignoreCase = true) || it.sourceNote.contains(trimmed, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setAiSearchQuery(query: String) {
        _aiSearchQuery.value = query
    }

    fun isNetworkOnline(): Boolean = container.aiEngineRouter.isOnline()

    fun currentAvailableAiEngine(): ActiveAiEngineType {
        val engine = container.aiEngineRouter.currentAvailableEngine(settings.value)
        _activeAiEngine.value = engine
        return engine
    }

    val hifzProgress: StateFlow<List<HifzProgressEntity>> = container.hifzDao.observeAllHifz()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quranPlaybackState: StateFlow<QuranPlaybackState> = container.quranAudio.state

    val compassReading: StateFlow<CompassReading> = settings
        .map { it.selectedCity.latitude to it.selectedCity.longitude }
        .distinctUntilChanged()
        .flatMapLatest { (lat, lon) -> container.compassManager.observeAzimuth(lat, lon) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CompassReading())

    private val _worldCities = MutableStateFlow<List<CityInfo>>(emptyList())
    val worldCities: StateFlow<List<CityInfo>> = _worldCities.asStateFlow()

    private val _surahs = MutableStateFlow<List<SurahMeta>>(emptyList())
    val surahs: StateFlow<List<SurahMeta>> = _surahs.asStateFlow()

    private val _dhikrCategories = MutableStateFlow<List<DhikrCategory>>(emptyList())
    val dhikrCategories: StateFlow<List<DhikrCategory>> = _dhikrCategories.asStateFlow()

    private val _allAdhkar = MutableStateFlow<List<DhikrItem>>(emptyList())
    val allAdhkar: StateFlow<List<DhikrItem>> = _allAdhkar.asStateFlow()

    private val _asmaUlHusna = MutableStateFlow<List<AsmaAllah>>(emptyList())
    val asmaUlHusna: StateFlow<List<AsmaAllah>> = _asmaUlHusna.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val verifiedDailyAyahs = listOf(
        "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ" to "سورة الفاتحة — آية 6",
        "إِلَّا الَّذِينَ آمَنُوا وَعَمِلُوا الصَّالِحَاتِ وَتَوَاصَوْا بِالْحَقِّ وَتَوَاصَوْا بِالصَّبْرِ" to "سورة العصر — آية 3",
        "فَصَلِّ لِرَبِّكَ وَانْحَرْ" to "سورة الكوثر — آية 2",
        "سَلَامٌ هِيَ حَتَّىٰ مَطْلَعِ الْفَجْرِ" to "سورة القدر — آية 5",
        "قُلْ هُوَ اللَّهُ أَحَدٌ ۝ اللَّهُ الصَّمَدُ" to "سورة الإخلاص — آية 1-2"
    )

    init {
        loadStaticAssets()
        startLiveCountdownTicker()
    }

    private fun loadStaticAssets() {
        viewModelScope.launch {
            _worldCities.value = container.settingsRepository.getWorldCities()
            _surahs.value = container.quranRepository.getAllSurahs()
            _dhikrCategories.value = container.adhkarRepository.getCategories()
            _allAdhkar.value = container.adhkarRepository.getAllItems()
            _asmaUlHusna.value = container.adhkarRepository.getAsmaUlHusna()
            container.adhkarRepository.ensureDefaultTasbihCounters()
        }
    }

    private fun startLiveCountdownTicker() {
        viewModelScope.launch {
            while (true) {
                val currentSettings = settings.value
                val now = ZonedDateTime.now()
                val (today, next) = container.getNextPrayerUseCase(currentSettings, now)
                val todayDate = LocalDate.now()
                val hijri = HijriCalendarEngine.gregorianToHijri(todayDate, currentSettings.hijriDayOffset)
                val adhkar = _allAdhkar.value
                val dua = if (adhkar.isNotEmpty()) adhkar[todayDate.dayOfYear % adhkar.size] else null
                val ayah = verifiedDailyAyahs[todayDate.dayOfYear % verifiedDailyAyahs.size]

                _homeState.value = HomeUiState(
                    settings = currentSettings,
                    todayTimes = today,
                    nextPrayer = next,
                    hijriDate = hijri,
                    gregorianDate = todayDate,
                    isRamadan = hijri.month == 9,
                    duaOfTheDay = dua,
                    ayahOfTheDay = ayah,
                    readiness = PermissionHelper.checkReadiness(appContext),
                    locationStatusMessage = _homeState.value.locationStatusMessage
                )
                delay(1000L)
            }
        }
    }

    fun refreshReadiness() {
        _homeState.update { it.copy(readiness = PermissionHelper.checkReadiness(appContext)) }
    }

    fun clearStatusBanner() { _statusBanner.value = null }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            container.settingsRepository.update(transform)
            val updated = container.settingsRepository.settings.first()
            val sounds = container.adhanRepository.allSounds.first()
            container.audioPlayer.setVolumePercent(updated.adhanVolumePercent)
            container.alarmScheduler.scheduleForSettings(updated, sounds)
            container.dhikrReminderScheduler.schedule(updated.dhikrReminders)
            PrayerTimesWidgetProvider.updateAllWidgets(appContext)
        }
    }

    fun detectCurrentLocation() {
        viewModelScope.launch {
            _homeState.update { it.copy(locationStatusMessage = "جاري تحديد الموقع بدقة GPS...") }
            val result = container.locationHelper.getCurrentCity()
            result.onSuccess { city ->
                updateSettings { it.copy(selectedCity = city, useGpsLocation = true) }
                _homeState.update { it.copy(locationStatusMessage = "تم التحديث عبر GPS: ${city.arabicName}") }
            }.onFailure { err ->
                _homeState.update { it.copy(locationStatusMessage = err.message ?: "تعذر تحديد الموقع") }
            }
        }
    }

    fun selectManualCity(city: CityInfo) {
        updateSettings { it.copy(selectedCity = city, useGpsLocation = false) }
        _homeState.update { it.copy(locationStatusMessage = "مدينة مختارة يدوياً: ${city.arabicName}") }
    }

    fun qiblaBearing(): Double {
        val city = settings.value.selectedCity
        return QiblaCalculator.calculateQiblaDirection(city.latitude, city.longitude)
    }

    fun distanceToKaabaKm(): Double {
        val city = settings.value.selectedCity
        return QiblaCalculator.distanceToKaabaKm(city.latitude, city.longitude)
    }

    // ---- SALATI AI Hybrid Cloud-First Engine + On-Device MediaPipe LiteRT Fallback + Verified Islamic KB ----
    fun sendAiMessage(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        aiGenJob?.cancel()
        aiGenJob = viewModelScope.launch {
            _isAiGenerating.value = true
            _aiStreamingText.value = ""
            _lastVerifiedReferences.value = emptyList()

            val priorHistory = aiMessages.value.takeLast(10).map {
                CloudChatTurn(role = if (it.isUser) "user" else "assistant", content = it.text)
            }
            container.aiConversationManager.saveUserMessage(trimmed)

            val currentSettings = settings.value
            val approvedMemories = if (currentSettings.aiMemoryEnabled) aiMemories.value else emptyList()

            try {
                val result = container.aiEngineRouter.routeAndGenerate(
                    question = trimmed,
                    settings = currentSettings,
                    recentHistory = priorHistory,
                    approvedMemories = approvedMemories,
                    onPartialToken = { partial, engineType ->
                        _activeAiEngine.value = engineType
                        _aiStreamingText.value = partial
                    }
                )
                _activeAiEngine.value = result.engineUsed
                _lastVerifiedReferences.value = result.verifiedReferences
                container.aiConversationManager.saveAssistantMessage(
                    text = result.text.ifBlank { "لم يولّد المحرك نصاً لهذا السؤال." },
                    sourceNote = result.sourceSummary
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                container.aiConversationManager.saveAssistantMessage(
                    text = "حدث خطأ غير متوقع أثناء معالجة السؤال: ${e.localizedMessage ?: "خطأ داخلي"}",
                    sourceNote = "خطأ في المساعد الذكي"
                )
            } finally {
                _aiStreamingText.value = null
                _isAiGenerating.value = false
            }
        }
    }

    fun regenerateLastAiMessage() {
        val lastUser = aiMessages.value.lastOrNull { it.isUser } ?: return
        sendAiMessage(lastUser.text)
    }

    fun startNewAiConversation() {
        stopAiGeneration()
        viewModelScope.launch {
            container.llmEngine.resetConversationSession()
            container.aiConversationManager.clearConversation()
            _lastVerifiedReferences.value = emptyList()
            _aiSearchQuery.value = ""
            _statusBanner.value = "بدأت محادثة جديدة"
        }
    }

    fun stopAiGeneration() {
        container.aiEngineRouter.cancelAll()
        aiGenJob?.cancel()
        val partial = _aiStreamingText.value
        if (!partial.isNullOrBlank()) {
            viewModelScope.launch {
                container.aiConversationManager.saveAssistantMessage(
                    text = partial,
                    sourceNote = "تم إيقاف التوليد"
                )
            }
        }
        _aiStreamingText.value = null
        _isAiGenerating.value = false
    }

    fun loadInstalledLlm() {
        val file = modelManagerState.value.installedModelFile
        if (file == null || !file.exists()) {
            _statusBanner.value = "لا يوجد ملف نموذج .task مثبّت. استورده أو نزّله أولاً."
            return
        }
        viewModelScope.launch {
            val res = container.llmEngine.loadModel(file, preferGpu = settings.value.preferGpuForLlm)
            res.onSuccess {
                currentAvailableAiEngine()
                _statusBanner.value = "تم تحميل النموذج العصبي بنجاح (${container.llmEngine.metrics.value.activeBackend})"
            }.onFailure { _statusBanner.value = it.message ?: "تعذر تحميل النموذج" }
        }
    }

    fun unloadLlm() {
        container.llmEngine.close()
        currentAvailableAiEngine()
        _statusBanner.value = "تم تفريغ النموذج من الذاكرة"
    }

    fun downloadOnDeviceModel(url: String, fileName: String) {
        modelDownloadJob?.cancel()
        modelDownloadJob = viewModelScope.launch {
            container.modelManager.downloadModelFromUrl(url, fileName)
        }
    }

    fun cancelModelDownload() {
        modelDownloadJob?.cancel()
    }

    fun importOnDeviceModel(uri: Uri, specId: String) {
        viewModelScope.launch {
            val res = container.modelManager.importLocalModelFile(uri, specId)
            res.onSuccess { file ->
                container.llmEngine.loadModel(file, preferGpu = settings.value.preferGpuForLlm)
                currentAvailableAiEngine()
            }
        }
    }

    fun deleteOnDeviceModel() {
        container.llmEngine.close()
        container.modelManager.deleteInstalledModel()
        currentAvailableAiEngine()
    }

    fun saveAiMemory(label: String, value: String) {
        if (label.isBlank() || value.isBlank()) return
        viewModelScope.launch {
            container.aiMemoryManager.saveOrUpdate(id = 0, label = label, value = value)
            _statusBanner.value = "تم حفظ المعلومة في الذاكرة المحلية"
        }
    }

    fun updateAiMemory(id: Long, label: String, value: String) {
        if (label.isBlank() || value.isBlank()) return
        viewModelScope.launch {
            container.aiMemoryManager.saveOrUpdate(id = id, label = label, value = value)
            _statusBanner.value = "تم تحديث المعلومة في الذاكرة المحلية"
        }
    }

    fun deleteAiMemory(item: AiMemoryEntity) {
        viewModelScope.launch { container.aiMemoryManager.delete(item) }
    }

    fun clearAllAiMemories() {
        viewModelScope.launch {
            container.aiMemoryManager.clearAll()
            _statusBanner.value = "تم مسح جميع عناصر الذاكرة المحلية"
        }
    }

    fun toggleSurahMemorized(surahNumber: Int, totalAyahs: Int) {
        viewModelScope.launch {
            val existing = hifzProgress.value.find { it.surahNumber == surahNumber }
            val nextCount = if ((existing?.memorizedAyahs ?: 0) >= totalAyahs) 0 else totalAyahs
            container.hifzDao.upsertHifz(
                HifzProgressEntity(
                    surahNumber = surahNumber,
                    memorizedAyahs = nextCount,
                    totalAyahs = totalAyahs,
                    lastReviewedIso = LocalDate.now().toString()
                )
            )
        }
    }

    fun clearAiChat() {
        viewModelScope.launch {
            container.aiChatDao.clearAll()
            _statusBanner.value = "تم مسح سجل المحادثة"
        }
    }

    // ---- Quran Actions ----
    suspend fun loadSurahAyahs(surahNumber: Int): Result<List<Ayah>> = container.quranRepository.getSurahAyahs(surahNumber)
    suspend fun loadAyahTafsir(surahNumber: Int, ayahNumber: Int): Result<AyahTafsir> = container.quranRepository.getAyahTafsir(surahNumber, ayahNumber)
    suspend fun searchQuranAyahs(query: String): List<Ayah> = container.quranRepository.searchAyahs(query)

    fun saveReadingProgress(surahNumber: Int, ayahNumber: Int, surahName: String) {
        viewModelScope.launch {
            val prev = readingProgress.value
            container.quranRepository.saveReadingProgress(
                prev.copy(lastSurahNumber = surahNumber, lastAyahNumber = ayahNumber, lastSurahName = surahName, updatedAtMillis = System.currentTimeMillis())
            )
        }
    }

    fun addQuranBookmark(surahNumber: Int, ayahNumber: Int, surahName: String) {
        viewModelScope.launch {
            container.quranRepository.addBookmark(QuranBookmark(surahNumber = surahNumber, ayahNumber = ayahNumber, surahName = surahName))
            _statusBanner.value = "تمت إضافة علامة مرجعية: $surahName (آية $ayahNumber)"
        }
    }

    fun deleteQuranBookmark(bookmark: QuranBookmark) {
        viewModelScope.launch { container.quranRepository.deleteBookmark(bookmark) }
    }

    fun toggleFavoriteSurah(surahNumber: Int) {
        viewModelScope.launch {
            val isFav = favoriteSurahs.value.contains(surahNumber)
            container.quranRepository.toggleFavoriteSurah(surahNumber, isFav)
        }
    }

    fun playQuranSurah(surahNumber: Int, totalAyahs: Int) {
        container.audioPlayer.stop()
        container.quranAudio.playFullSurah(surahNumber, totalAyahs, settings.value.selectedReciterId)
        viewModelScope.launch {
            val prev = readingProgress.value
            container.quranRepository.saveReadingProgress(prev.copy(lastListenedSurah = surahNumber))
        }
    }

    fun playQuranAyah(surahNumber: Int, ayahNumber: Int, totalAyahs: Int) {
        container.audioPlayer.stop()
        container.quranAudio.playAyah(surahNumber, ayahNumber, totalAyahs, settings.value.selectedReciterId)
    }

    fun nextQuranAyah() = container.quranAudio.nextAyah()
    fun prevQuranAyah() = container.quranAudio.previousAyah()
    fun toggleQuranPlayPause() = container.quranAudio.togglePlayPause()
    fun cycleQuranRepeat() = container.quranAudio.cycleRepeatMode()
    fun cycleQuranSpeed() = container.quranAudio.cycleSpeed()
    fun stopQuranAudio() = container.quranAudio.stop()

    fun isSurahAudioDownloaded(surahNumber: Int): Boolean =
        container.quranAudio.isSurahDownloaded(settings.value.selectedReciterId, surahNumber)

    fun downloadSurahAudio(surahNumber: Int) {
        viewModelScope.launch {
            container.quranAudio.downloadSurahOffline(surahNumber, settings.value.selectedReciterId)
        }
    }

    fun importLocalQuranSurahAudio(surahNumber: Int, uri: Uri) {
        viewModelScope.launch {
            val res = container.quranAudio.importLocalSurahAudio(surahNumber, settings.value.selectedReciterId, uri)
            res.onSuccess { _statusBanner.value = "تم حفظ ملف السورة الصوتي للاستماع دون إنترنت" }
                .onFailure { _statusBanner.value = "تعذر استيراد ملف السورة" }
        }
    }

    fun deleteAllQuranAudio() {
        container.quranAudio.deleteAllDownloadedAudio()
        _statusBanner.value = "تم حذف جميع التلاوات المنزّلة"
    }

    // ---- Adhkar & Tasbih ----
    fun toggleFavoriteDhikr(id: String) {
        viewModelScope.launch {
            val isFav = favoriteDhikrIds.value.contains(id)
            container.adhkarRepository.toggleFavoriteDhikr(id, isFav)
        }
    }

    fun incrementTasbih(counter: TasbihCounter) {
        viewModelScope.launch { container.adhkarRepository.incrementTasbih(counter) }
    }

    fun resetTasbih(counter: TasbihCounter) {
        viewModelScope.launch { container.adhkarRepository.resetTasbih(counter) }
    }

    fun addCustomTasbih(title: String, goal: Int) {
        if (title.isBlank()) return
        viewModelScope.launch { container.adhkarRepository.addCustomTasbih(title, goal) }
    }

    fun deleteTasbih(counter: TasbihCounter) {
        viewModelScope.launch { container.adhkarRepository.deleteTasbih(counter) }
    }

    // ---- Prayer & Fasting Logs ----
    fun togglePrayerLogged(prayer: PrayerType) {
        viewModelScope.launch {
            val cur = todayPrayerLog.value
            val updated = when (prayer) {
                PrayerType.FAJR -> cur.copy(fajr = !cur.fajr)
                PrayerType.DHUHR -> cur.copy(dhuhr = !cur.dhuhr)
                PrayerType.ASR -> cur.copy(asr = !cur.asr)
                PrayerType.MAGHRIB -> cur.copy(maghrib = !cur.maghrib)
                PrayerType.ISHA -> cur.copy(isha = !cur.isha)
                else -> cur
            }
            container.prayerLogRepository.upsertPrayerLog(updated)
        }
    }

    fun toggleFastingToday() {
        viewModelScope.launch {
            val todayIso = LocalDate.now().toString()
            val existing = fastingLogs.value.find { it.dateIso == todayIso }
            val updated = FastingLogEntry(todayIso, fasted = !(existing?.fasted ?: false))
            container.prayerLogRepository.upsertFastingLog(updated)
        }
    }

    // ---- Crash-Proof Internal Adhan Audio Player & Manager ----
    fun previewSound(sound: AdhanSound) {
        container.quranAudio.stop()
        val vol = settings.value.adhanVolumePercent
        if (!sound.customUri.isNullOrBlank()) {
            container.audioPlayer.playUri(Uri.parse(sound.customUri), vol, soundId = sound.id, title = sound.arabicName)
        } else {
            container.audioPlayer.playRawResource(sound.rawResName ?: "adhan_default", vol, soundId = sound.id, title = sound.arabicName)
        }
    }

    fun toggleAdhanPreviewPause() = container.audioPlayer.togglePauseResume()
    fun seekAdhanPreview(positionMs: Long) = container.audioPlayer.seekTo(positionMs)
    fun stopPreview() = container.audioPlayer.stop()

    fun importUserAdhanFromUri(sourceUri: Uri) {
        viewModelScope.launch {
            val copied = AdhanStorageHelper.copyAudioToAppStorage(appContext, sourceUri)
            copied.onSuccess { (name, localFileUri) ->
                container.adhanRepository.addUserSound(name, localFileUri)
                _statusBanner.value = "تم نسخ وحفظ ملف الأذان محلياً: $name"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "تعذر استيراد الملف الصوتي"
            }
        }
    }

    fun deleteUserAdhanSound(id: String) {
        viewModelScope.launch {
            container.audioPlayer.stop()
            val uri = container.adhanRepository.removeUserSound(id)
            AdhanStorageHelper.deleteLocalCopyIfOwned(appContext, uri)
            updateSettings { s ->
                val cleanedAlerts = s.prayerAlerts.mapValues { (_, cfg) ->
                    if (cfg.soundId == id) cfg.copy(soundId = "adhan_default") else cfg
                }
                s.copy(prayerAlerts = cleanedAlerts)
            }
            _statusBanner.value = "تم حذف ملف الأذان المخصص"
        }
    }

    fun assignSoundToAllPrayers(soundId: String) {
        updateSettings { s ->
            val updated = PrayerType.obligatoryPrayers.associateWith { p ->
                val cur = s.prayerAlerts[p] ?: PrayerAlertConfig(p)
                cur.copy(soundId = soundId)
            }
            s.copy(prayerAlerts = updated)
        }
        _statusBanner.value = "تم تعيين الصوت لجميع الصلوات الخمس"
    }

    fun assignSoundToPrayer(prayer: PrayerType, soundId: String) {
        updateSettings { s ->
            val cur = s.prayerAlerts[prayer] ?: PrayerAlertConfig(prayer)
            s.copy(prayerAlerts = s.prayerAlerts + (prayer to cur.copy(soundId = soundId)))
        }
    }

    fun testAdhanForegroundService(sound: AdhanSound? = null) {
        container.audioPlayer.stop()
        container.quranAudio.stop()
        val s = settings.value
        val chosen = sound ?: allSounds.value.find { it.id == s.prayerAlerts[PrayerType.DHUHR]?.soundId }
        val intent = Intent(appContext, AdhanForegroundService::class.java).apply {
            action = AdhanForegroundService.ACTION_PLAY
            putExtra(AdhanForegroundService.EXTRA_TITLE, "اختبار نظام الأذان — صلاتي برو")
            putExtra(AdhanForegroundService.EXTRA_BODY, "نظام الأذان والاهتزاز يعمل بنجاح (${s.selectedCity.arabicName})")
            putExtra(AdhanForegroundService.EXTRA_PRAYER_NAME, "الظهر (اختبار)")
            putExtra(AdhanForegroundService.EXTRA_PRAYER_TIME, DateTimeUtils.formatTime(ZonedDateTime.now()))
            putExtra(AdhanForegroundService.EXTRA_CITY_NAME, s.selectedCity.arabicName)
            putExtra(AdhanForegroundService.EXTRA_RAW_RES, chosen?.rawResName ?: "adhan_default")
            putExtra(AdhanForegroundService.EXTRA_CUSTOM_URI, chosen?.customUri)
            putExtra(AdhanForegroundService.EXTRA_VOLUME, s.adhanVolumePercent)
            putExtra(AdhanForegroundService.EXTRA_VIBRATE, s.vibrationEnabled)
            putExtra(AdhanForegroundService.EXTRA_VIBRATION_PATTERN, s.vibrationPattern.name)
            putExtra(AdhanForegroundService.EXTRA_RESPECT_SILENT, false)
            putExtra(AdhanForegroundService.EXTRA_RESPECT_DND, false)
            putExtra(AdhanForegroundService.EXTRA_LAUNCH_FULL_SCREEN, true)
        }
        runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }.onFailure { err ->
            _statusBanner.value = "تعذر تشغيل خدمة الأذان: ${err.localizedMessage ?: "تحقق من إذن الإشعارات"}"
        }
    }

    // ---- Backup & Privacy Wipe ----
    fun exportBackupJson(): String = BackupManager.exportSettingsJson(settings.value)

    fun importBackupJson(raw: String): Boolean {
        val parsed = BackupManager.importSettingsJson(raw)
        return parsed.fold(
            onSuccess = { restored ->
                viewModelScope.launch { container.settingsRepository.replace(restored) }
                _statusBanner.value = "تمت استعادة الإعدادات بنجاح"
                true
            },
            onFailure = {
                _statusBanner.value = "ملف النسخة الاحتياطية غير صالح"
                false
            }
        )
    }

    fun clearAllLocalData() {
        viewModelScope.launch(Dispatchers.IO) {
            container.aiChatDao.clearAll()
            container.quranAudio.deleteAllDownloadedAudio()
            container.settingsRepository.replace(AppSettings())
            _statusBanner.value = "تم مسح البيانات المحلية وإعادة ضبط الإعدادات"
        }
    }

    override fun onCleared() {
        container.audioPlayer.stop()
        container.quranAudio.stop()
        container.llmEngine.close()
        super.onCleared()
    }
}

class MainViewModelFactory(
    private val container: AppContainer,
    private val appContext: Context
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return MainViewModel(container, appContext) as T
    }
}
