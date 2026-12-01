package com.salatipro.di

import android.content.Context
import com.salatipro.core.ai.AiConversationManager
import com.salatipro.core.ai.AiEngineRouter
import com.salatipro.core.ai.AiMemoryManager
import com.salatipro.core.ai.CloudAiEngine
import com.salatipro.core.ai.IslamicKnowledgeRepository
import com.salatipro.core.ai.LocalLlmInferenceEngine
import com.salatipro.core.ai.OnDeviceModelManager
import com.salatipro.core.ai.SalatiAiEngine
import com.salatipro.core.audio.AdhanAudioPlayer
import com.salatipro.core.audio.QuranAudioController
import com.salatipro.core.location.LocationManagerHelper
import com.salatipro.core.scheduling.AdhanAlarmScheduler
import com.salatipro.core.scheduling.DhikrReminderScheduler
import com.salatipro.core.sensors.CompassSensorManager
import com.salatipro.data.local.assets.LocalAssetDataSource
import com.salatipro.data.local.datastore.SettingsDataStore
import com.salatipro.data.local.db.SalatiDatabase
import com.salatipro.data.repository.*
import com.salatipro.domain.repository.*
import com.salatipro.domain.usecase.CalculatePrayerTimesUseCase
import com.salatipro.domain.usecase.GetNextPrayerUseCase

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database = SalatiDatabase.getInstance(appContext)
    private val dataStore = SettingsDataStore(appContext)
    val assetDataSource = LocalAssetDataSource(appContext)

    val settingsRepository: SettingsRepository = SettingsRepositoryImpl(dataStore, assetDataSource)
    val quranRepository: QuranRepository = QuranRepositoryImpl(assetDataSource, database.quranDao(), dataStore)
    val adhkarRepository: AdhkarRepository = AdhkarRepositoryImpl(assetDataSource, database.adhkarDao())
    val prayerLogRepository: PrayerLogRepository = PrayerLogRepositoryImpl(database.prayerLogDao())
    val adhanRepository: AdhanRepository = AdhanRepositoryImpl(database.customAdhanDao())

    val aiChatDao = database.aiChatDao()
    val aiMemoryDao = database.aiMemoryDao()
    val salatiAiEngine = SalatiAiEngine(appContext, assetDataSource)
    val modelManager = OnDeviceModelManager(appContext)
    val llmEngine = LocalLlmInferenceEngine(appContext)
    val cloudAiEngine = CloudAiEngine(appContext)
    val islamicKnowledgeRepo = IslamicKnowledgeRepository(salatiAiEngine, assetDataSource)
    val aiConversationManager = AiConversationManager(aiChatDao)
    val aiMemoryManager = AiMemoryManager(aiMemoryDao)
    val aiEngineRouter = AiEngineRouter(cloudAiEngine, llmEngine, islamicKnowledgeRepo)
    val hifzDao = database.hifzDao()

    val calculatePrayerTimesUseCase = CalculatePrayerTimesUseCase()
    val getNextPrayerUseCase = GetNextPrayerUseCase(calculatePrayerTimesUseCase)

    val alarmScheduler = AdhanAlarmScheduler(appContext)
    val dhikrReminderScheduler = DhikrReminderScheduler(appContext)
    val audioPlayer = AdhanAudioPlayer(appContext)
    val quranAudio = QuranAudioController(appContext)
    val locationHelper = LocationManagerHelper(appContext)
    val compassManager = CompassSensorManager(appContext)
}
