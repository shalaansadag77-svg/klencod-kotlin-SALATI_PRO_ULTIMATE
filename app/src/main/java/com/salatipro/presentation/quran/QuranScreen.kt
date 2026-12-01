package com.salatipro.presentation.quran

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salatipro.core.util.DateTimeUtils
import com.salatipro.domain.model.Ayah
import com.salatipro.domain.model.AyahTafsir
import com.salatipro.domain.model.JuzEntry
import com.salatipro.domain.model.QuranReciter
import com.salatipro.presentation.MainViewModel
import com.salatipro.presentation.components.SalatiCard
import com.salatipro.presentation.components.SalatiPrimaryButton
import com.salatipro.presentation.components.StatusPill
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranScreen(
    viewModel: MainViewModel,
    onOpenSurah: (Int) -> Unit,
    onOpenPlayer: (Int) -> Unit = {}
) {
    val home by viewModel.homeState.collectAsState()
    val surahs by viewModel.surahs.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val favorites by viewModel.favoriteSurahs.collectAsState()
    val progress by viewModel.readingProgress.collectAsState()

    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: السور, 1: الأجزاء, 2: الأحزاب, 3: العلامات
    var ayahSearchResults by remember { mutableStateOf<List<Ayah>>(emptyList()) }

    LaunchedEffect(query) {
        ayahSearchResults = if (query.trim().length >= 2) viewModel.searchQuranAyahs(query) else emptyList()
    }

    val filteredSurahs = remember(surahs, query) {
        if (query.isBlank()) surahs
        else surahs.filter {
            it.arabicName.contains(query, ignoreCase = true) ||
                it.englishName.contains(query, ignoreCase = true) ||
                it.number.toString() == query.trim()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Header matching 1000089357.jpg
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column {
                Text("القرآن الكريم", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Text(home.hijriDate.formattedArabic(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(DateTimeUtils.formatGregorianArabic(home.gregorianDate), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusPill(
                text = home.settings.selectedCity.arabicName,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                icon = Icons.Rounded.LocationOn
            )
        }

        Spacer(Modifier.height(10.dp))

        // Search Row matching 1000089357.jpg
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("ابحث في القرآن (سورة أو كلمة)...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = { selectedTab = 3 }) {
                    Icon(Icons.Rounded.BookmarkBorder, contentDescription = "العلامات")
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )

        Spacer(Modifier.height(12.dp))

        // Deep Navy "آخر قراءة" Hero Card matching 1000089357.jpg
        Card(
            onClick = { onOpenSurah(progress.lastSurahNumber) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0B2340)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val p = Color.White.copy(alpha = 0.06f)
                    drawCircle(color = p, radius = 95f, center = Offset(size.width * 0.15f, size.height * 0.3f), style = Stroke(2f))
                    drawCircle(color = p, radius = 65f, center = Offset(size.width * 0.15f, size.height * 0.3f), style = Stroke(2f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("آخر قراءة", color = Color(0xFFA7B8CC), style = MaterialTheme.typography.labelLarge)
                        Text(progress.lastSurahName, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onOpenSurah(progress.lastSurahNumber) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF087F70), contentColor = Color.White)
                        ) {
                            Text("متابعة القراءة", fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("الآية: ${progress.lastAyahNumber}", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val jz = surahs.find { it.number == progress.lastSurahNumber }?.juzStart ?: 1
                        Text("الجزء $jz", color = Color(0xFFA7F3E8), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (progress.lastSurahNumber / 114f).coerceIn(0.05f, 1f) },
                            modifier = Modifier.width(100.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = Color(0xFF087F70),
                            trackColor = Color.White.copy(alpha = 0.2f)
                        )
                    }
                }
            }
        }

        if (ayahSearchResults.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 150.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ayahSearchResults) { a ->
                    val sName = surahs.find { it.number == a.surahNumber }?.arabicName ?: "${a.surahNumber}"
                    SalatiCard(onClick = { onOpenSurah(a.surahNumber) }) {
                        Text(a.text, maxLines = 2, style = MaterialTheme.typography.bodyMedium)
                        Text("سورة $sName — آية ${a.ayahNumber}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 4-Tab Pill Bar matching 1000089357.jpg (السور | الأجزاء | الأحزاب | العلامات)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("السور", "الأجزاء", "الأحزاب", "العلامات").forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    Surface(
                        onClick = { selectedTab = idx },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) Color(0xFF087F70) else Color.Transparent
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            1 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(JuzEntry.ALL_30, key = { it.juzNumber }) { juz ->
                        SalatiCard(onClick = { onOpenSurah(juz.startSurahNumber) }) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(juz.arabicLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("الحزب ${juz.hizbStart} و ${juz.hizbStart + 1}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill("جزء ${juz.juzNumber}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            2 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items((1..60).toList()) { hizb ->
                        val juzIndex = ((hizb - 1) / 2).coerceIn(0, 29)
                        val juz = JuzEntry.ALL_30[juzIndex]
                        SalatiCard(onClick = { onOpenSurah(juz.startSurahNumber) }) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("الحزب رقم $hizb (ضمن الجزء ${juz.juzNumber})", fontWeight = FontWeight.Bold)
                                Text("سورة ${surahs.find { it.number == juz.startSurahNumber }?.arabicName ?: ""}", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            3 -> {
                if (bookmarks.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("لا توجد علامات مرجعية محفوظة بعد", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bookmarks) { bm ->
                            SalatiCard(onClick = { onOpenSurah(bm.surahNumber) }) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("سورة ${bm.surahName}", fontWeight = FontWeight.Bold)
                                        Text("الآية رقم ${bm.ayahNumber}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { viewModel.deleteQuranBookmark(bm) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredSurahs, key = { it.number }) { surah ->
                        val isFav = favorites.contains(surah.number)
                        SalatiCard(onClick = { onOpenSurah(surah.number) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // 8-Point Emerald Islamic Star Badge matching 1000089357.jpg
                                    Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val c = Offset(size.width / 2f, size.height / 2f)
                                            val s = size.minDimension * 0.68f
                                            val tl = Offset(c.x - s / 2f, c.y - s / 2f)
                                            drawRect(color = Color(0xFF087F70), topLeft = tl, size = Size(s, s))
                                            rotate(45f, pivot = c) {
                                                drawRect(color = Color(0xFF087F70), topLeft = tl, size = Size(s, s))
                                            }
                                        }
                                        Text("${surah.number}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("سورة ${surah.arabicName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${surah.ayahCount} آية • ${surah.revelationType}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onOpenPlayer(surah.number) }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "تشغيل التلاوة", tint = Color(0xFF087F70))
                                    }
                                    IconButton(onClick = { viewModel.toggleFavoriteSurah(surah.number) }) {
                                        Icon(
                                            if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = "مفضلة",
                                            tint = if (isFav) Color(0xFF087F70) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahReaderScreen(
    surahNumber: Int,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNavigateSurah: (Int) -> Unit = {},
    onOpenPlayer: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val surahs by viewModel.surahs.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val audioState by viewModel.quranPlaybackState.collectAsState()
    val surah = surahs.find { it.number == surahNumber }
    val listState = rememberLazyListState()

    var ayahs by remember(surahNumber) { mutableStateOf<List<Ayah>>(emptyList()) }
    var isLoading by remember(surahNumber) { mutableStateOf(true) }
    var errorMessage by remember(surahNumber) { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var distractionFree by remember { mutableStateOf(false) }
    var activeTafsir by remember { mutableStateOf<AyahTafsir?>(null) }
    var tafsirError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(surahNumber, reloadTrigger) {
        isLoading = true
        errorMessage = null
        val res = viewModel.loadSurahAyahs(surahNumber)
        res.onSuccess { list ->
            ayahs = list
            surah?.let { viewModel.saveReadingProgress(it.number, 1, it.arabicName) }
        }.onFailure {
            errorMessage = "تتطلب هذه السورة اتصالاً بالإنترنت في المرة الأولى فقط لجلب النص العثماني الموثّق وحفظه محلياً."
        }
        isLoading = false
    }

    LaunchedEffect(audioState.activeAyahNumber, audioState.surahNumber) {
        if (audioState.surahNumber == surahNumber && audioState.activeAyahNumber > 0) {
            val idx = ayahs.indexOfFirst { it.ayahNumber == audioState.activeAyahNumber }
            if (idx >= 0) listState.animateScrollToItem(idx)
        }
    }

    val bgColor = if (settings.quranNightMode) Color(0xFF06111F) else Color(0xFFFFFFFF)
    val textColor = if (settings.quranNightMode) Color(0xFFF3F6FA) else Color(0xFF0B2340)

    Scaffold(
        containerColor = bgColor,
        topBar = {
            if (!distractionFree) {
                TopAppBar(
                    title = {
                        Column {
                            Text("سورة ${surah?.arabicName ?: surahNumber}", fontWeight = FontWeight.ExtraBold)
                            Text("الجزء ${surah?.juzStart ?: 1} • ${surah?.ayahCount ?: ayahs.size} آية", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع") } },
                    actions = {
                        IconButton(onClick = { viewModel.addQuranBookmark(surahNumber, 1, surah?.arabicName ?: "") }) {
                            Icon(Icons.Rounded.BookmarkBorder, contentDescription = "علامة")
                        }
                        IconButton(onClick = { viewModel.updateSettings { it.copy(quranNightMode = !it.quranNightMode) } }) {
                            Icon(Icons.Rounded.Contrast, contentDescription = "الوضع الليلي")
                        }
                        IconButton(onClick = { distractionFree = true }) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = "بدون تشتيت")
                        }
                    }
                )
            }
        },
        bottomBar = {
            // Floating Pill Reading & Audio Bar matching 1000089356.jpg
            if (!distractionFree && ayahs.isNotEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp,
                        tonalElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                // Tafsir Pill Button
                                Surface(
                                    onClick = {
                                        val targetAyah = audioState.activeAyahNumber.takeIf { it > 0 } ?: 1
                                        scope.launch {
                                            val res = viewModel.loadAyahTafsir(surahNumber, targetAyah)
                                            res.onSuccess { activeTafsir = it; tafsirError = null }
                                                .onFailure { tafsirError = "يتطلب التفسير الميسر اتصالاً بالإنترنت في المرة الأولى." }
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF087F70)
                                ) {
                                    Text("تفسير", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                                }

                                IconButton(onClick = { viewModel.prevQuranAyah() }) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "السابق", tint = Color(0xFF087F70))
                                }

                                Surface(
                                    onClick = {
                                        if (audioState.surahNumber == surahNumber && audioState.isPlaying) {
                                            viewModel.toggleQuranPlayPause()
                                        } else {
                                            viewModel.playQuranSurah(surahNumber, ayahs.size)
                                        }
                                    },
                                    shape = CircleShape,
                                    color = Color(0xFF087F70),
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            if (audioState.surahNumber == surahNumber && audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "تشغيل",
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }

                                IconButton(onClick = { viewModel.nextQuranAyah() }) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "التالي", tint = Color(0xFF0B2340))
                                }

                                IconButton(onClick = { onOpenPlayer(surahNumber) }) {
                                    Icon(Icons.Rounded.QueueMusic, contentDescription = "مشغل القرآن الكامل", tint = Color(0xFF087F70))
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().background(bgColor).padding(padding).padding(horizontal = 16.dp)) {
            if (distractionFree) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { distractionFree = false }) { Text("إظهار الأدوات") }
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { if (surahNumber > 1) onNavigateSurah(surahNumber - 1) }, enabled = surahNumber > 1) { Text("السورة السابقة") }
                        TextButton(onClick = { if (surahNumber < 114) onNavigateSurah(surahNumber + 1) }, enabled = surahNumber < 114) { Text("السورة التالية") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.updateSettings { it.copy(quranFontSizeSp = (it.quranFontSizeSp - 2f).coerceAtLeast(18f)) } }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "تصغير", tint = textColor)
                        }
                        IconButton(onClick = { viewModel.updateSettings { it.copy(quranFontSizeSp = (it.quranFontSizeSp + 2f).coerceAtMost(38f)) } }) {
                            Icon(Icons.Rounded.Add, contentDescription = "تكبير", tint = textColor)
                        }
                    }
                }
            }

            when {
                isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                errorMessage != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text(errorMessage!!, textAlign = TextAlign.Center, color = textColor)
                        Spacer(Modifier.height(12.dp))
                        SalatiPrimaryButton(text = "إعادة المحاولة", onClick = { reloadTrigger++ })
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 28.dp)
                    ) {
                        if (surahNumber != 1 && surahNumber != 9) {
                            item {
                                Text(
                                    text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    textAlign = TextAlign.Center,
                                    fontSize = (settings.quranFontSizeSp + 2).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF087F70)
                                )
                            }
                        }
                        items(ayahs, key = { it.ayahNumber }) { ayah ->
                            val isReciting = audioState.surahNumber == surahNumber && audioState.activeAyahNumber == ayah.ayahNumber
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isReciting) Color(0xFF087F70).copy(alpha = 0.14f) else Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${ayah.text}  ﴿${ayah.ayahNumber}﴾",
                                        fontSize = settings.quranFontSizeSp.sp,
                                        lineHeight = (settings.quranFontSizeSp * 1.85f).sp,
                                        color = textColor,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (!distractionFree) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            IconButton(onClick = { viewModel.playQuranAyah(surahNumber, ayah.ayahNumber, ayahs.size) }) {
                                                Icon(Icons.Rounded.VolumeUp, contentDescription = "استماع", tint = Color(0xFF087F70), modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = {
                                                scope.launch {
                                                    val res = viewModel.loadAyahTafsir(surahNumber, ayah.ayahNumber)
                                                    res.onSuccess { activeTafsir = it; tafsirError = null }
                                                        .onFailure { tafsirError = "يتطلب التفسير اتصالاً بالإنترنت في المرة الأولى." }
                                                }
                                            }) {
                                                Icon(Icons.Rounded.MenuBook, contentDescription = "تفسير", tint = Color(0xFF087F70), modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("Ayah", "${ayah.text} [${surah?.arabicName}: ${ayah.ayahNumber}]"))
                                            }) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = {
                                                val send = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, "${ayah.text}\n[سورة ${surah?.arabicName} - آية ${ayah.ayahNumber}]")
                                                }
                                                context.startActivity(Intent.createChooser(send, "مشاركة الآية"))
                                            }) {
                                                Icon(Icons.Rounded.Share, contentDescription = "مشاركة", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = {
                                                viewModel.saveReadingProgress(surahNumber, ayah.ayahNumber, surah?.arabicName ?: "")
                                                viewModel.addQuranBookmark(surahNumber, ayah.ayahNumber, surah?.arabicName ?: "")
                                            }) {
                                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = "علامة", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        }
                    }
                }
            }
        }
    }

    if (activeTafsir != null || tafsirError != null) {
        AlertDialog(
            onDismissRequest = { activeTafsir = null; tafsirError = null },
            title = { Text("التفسير الميسر — آية ${activeTafsir?.ayahNumber ?: ""}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(activeTafsir?.text ?: tafsirError ?: "")
                    activeTafsir?.let {
                        Text("المصدر: ${it.sourceArabic}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { activeTafsir = null; tafsirError = null }) { Text("إغلاق") } }
        )
    }
}
