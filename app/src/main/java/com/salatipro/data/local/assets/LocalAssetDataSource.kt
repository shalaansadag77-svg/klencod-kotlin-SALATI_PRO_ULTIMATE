package com.salatipro.data.local.assets

import android.content.Context
import com.salatipro.domain.model.AsmaAllah
import com.salatipro.domain.model.CityInfo
import com.salatipro.domain.model.DhikrCategory
import com.salatipro.domain.model.DhikrItem
import com.salatipro.domain.model.SurahMeta
import com.salatipro.domain.model.VerifiedSurahText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AdhkarBundle(
    val categories: List<DhikrCategory>,
    val items: List<DhikrItem>
)

class LocalAssetDataSource(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private var cachedCities: List<CityInfo>? = null
    private var cachedSurahs: List<SurahMeta>? = null
    private var cachedVerifiedTexts: Map<Int, VerifiedSurahText>? = null
    private var cachedAdhkar: AdhkarBundle? = null
    private var cachedAsma: List<AsmaAllah>? = null

    suspend fun getCities(): List<CityInfo> = withContext(Dispatchers.IO) {
        cachedCities ?: readAsset("cities_world.json").let {
            json.decodeFromString<List<CityInfo>>(it).also { list -> cachedCities = list }
        }
    }

    suspend fun getSurahList(): List<SurahMeta> = withContext(Dispatchers.IO) {
        cachedSurahs ?: readAsset("quran_surahs.json").let {
            json.decodeFromString<List<SurahMeta>>(it).also { list -> cachedSurahs = list }
        }
    }

    suspend fun getVerifiedSurahText(surahNumber: Int): VerifiedSurahText? = withContext(Dispatchers.IO) {
        val map = cachedVerifiedTexts ?: readAsset("quran_verified_surahs.json").let { raw ->
            json.decodeFromString<List<VerifiedSurahText>>(raw)
                .associateBy { it.surahNumber }
                .also { cachedVerifiedTexts = it }
        }
        map[surahNumber]
    }

    suspend fun getAdhkarBundle(): AdhkarBundle = withContext(Dispatchers.IO) {
        cachedAdhkar ?: readAsset("adhkar_data.json").let {
            json.decodeFromString<AdhkarBundle>(it).also { bundle -> cachedAdhkar = bundle }
        }
    }

    suspend fun getAsmaUlHusna(): List<AsmaAllah> = withContext(Dispatchers.IO) {
        cachedAsma ?: readAsset("asma_ul_husna.json").let {
            json.decodeFromString<List<AsmaAllah>>(it).also { list -> cachedAsma = list }
        }
    }

    private fun readAsset(fileName: String): String {
        return context.assets.open(fileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
