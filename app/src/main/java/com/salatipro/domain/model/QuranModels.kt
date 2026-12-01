package com.salatipro.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class SurahMeta(
    val number: Int,
    val arabicName: String,
    val englishName: String,
    val revelationType: String,
    val ayahCount: Int,
    val juzStart: Int,
    val hasLocalVerifiedText: Boolean = false
)

@Serializable
data class Ayah(
    val surahNumber: Int,
    val ayahNumber: Int,
    val text: String
)

@Serializable
data class VerifiedSurahText(
    val surahNumber: Int,
    val ayahs: List<Ayah>
)

@Serializable
data class QuranBookmark(
    val id: Long = 0,
    val surahNumber: Int,
    val ayahNumber: Int,
    val surahName: String,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class ReadingProgress(
    val lastSurahNumber: Int = 1,
    val lastAyahNumber: Int = 1,
    val lastSurahName: String = "الفاتحة",
    val lastListenedSurah: Int = 1,
    val updatedAtMillis: Long = 0L
)

data class QuranReciter(
    val id: String,
    val arabicName: String,
    val surahBaseUrl: String?,
    val ayahFolder: String?,
    val requiresLocalImport: Boolean = false
) {
    companion object {
        val ALL = listOf(
            QuranReciter("ar.badralturki", "الشيخ بدر التركي (استيراد محلي موثّق)", null, null, requiresLocalImport = true),
            QuranReciter("ar.alafasy", "مشاري راشد العفاسي", "https://server8.mp3quran.net/afs/", "Alafasy_128kbps"),
            QuranReciter("ar.abdulbasit", "عبدالباسط عبدالصمد (مرتل)", "https://server7.mp3quran.net/basit/", "Abdul_Basit_Murattal_192kbps"),
            QuranReciter("ar.husary", "محمود خليل الحصري", "https://server13.mp3quran.net/husr/", "Husary_128kbps"),
            QuranReciter("ar.mahermuaiqly", "ماهر المعيقلي", "https://server12.mp3quran.net/maher/", "MaherAlMuaiqly128kbps")
        )
        fun byId(id: String): QuranReciter = ALL.find { it.id == id } ?: ALL[1]
    }
}

data class JuzEntry(
    val juzNumber: Int,
    val hizbStart: Int,
    val startSurahNumber: Int,
    val startAyah: Int,
    val arabicLabel: String
) {
    companion object {
        val ALL_30 = listOf(
            JuzEntry(1, 1, 1, 1, "الجزء 1 — الفاتحة 1"),
            JuzEntry(2, 3, 2, 142, "الجزء 2 — البقرة 142"),
            JuzEntry(3, 5, 2, 253, "الجزء 3 — البقرة 253"),
            JuzEntry(4, 7, 3, 93, "الجزء 4 — آل عمران 93"),
            JuzEntry(5, 9, 4, 24, "الجزء 5 — النساء 24"),
            JuzEntry(6, 11, 4, 148, "الجزء 6 — النساء 148"),
            JuzEntry(7, 13, 5, 82, "الجزء 7 — المائدة 82"),
            JuzEntry(8, 15, 6, 111, "الجزء 8 — الأنعام 111"),
            JuzEntry(9, 17, 7, 88, "الجزء 9 — الأعراف 88"),
            JuzEntry(10, 19, 8, 41, "الجزء 10 — الأنفال 41"),
            JuzEntry(11, 21, 9, 93, "الجزء 11 — التوبة 93"),
            JuzEntry(12, 23, 11, 6, "الجزء 12 — هود 6"),
            JuzEntry(13, 25, 12, 53, "الجزء 13 — يوسف 53"),
            JuzEntry(14, 27, 15, 1, "الجزء 14 — الحجر 1"),
            JuzEntry(15, 29, 17, 1, "الجزء 15 — الإسراء 1"),
            JuzEntry(16, 31, 18, 75, "الجزء 16 — الكهف 75"),
            JuzEntry(17, 33, 21, 1, "الجزء 17 — الأنبياء 1"),
            JuzEntry(18, 35, 23, 1, "الجزء 18 — المؤمنون 1"),
            JuzEntry(19, 37, 25, 21, "الجزء 19 — الفرقان 21"),
            JuzEntry(20, 39, 27, 56, "الجزء 20 — النمل 56"),
            JuzEntry(21, 41, 29, 46, "الجزء 21 — العنكبوت 46"),
            JuzEntry(22, 43, 33, 31, "الجزء 22 — الأحزاب 31"),
            JuzEntry(23, 45, 36, 28, "الجزء 23 — يس 28"),
            JuzEntry(24, 47, 39, 32, "الجزء 24 — الزمر 32"),
            JuzEntry(25, 49, 41, 47, "الجزء 25 — فصلت 47"),
            JuzEntry(26, 51, 46, 1, "الجزء 26 — الأحقاف 1"),
            JuzEntry(27, 53, 51, 31, "الجزء 27 — الذاريات 31"),
            JuzEntry(28, 55, 58, 1, "الجزء 28 — المجادلة 1"),
            JuzEntry(29, 57, 67, 1, "الجزء 29 — الملك 1"),
            JuzEntry(30, 59, 78, 1, "الجزء 30 — النبأ 1")
        )
    }
}

data class AyahTafsir(
    val surahNumber: Int,
    val ayahNumber: Int,
    val text: String,
    val sourceArabic: String = "التفسير الميسر — مجمع الملك فهد لطباعة المصحف الشريف"
)
