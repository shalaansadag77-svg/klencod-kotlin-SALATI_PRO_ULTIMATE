package com.salatipro.presentation.quran

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salatipro.domain.model.QuranReciter
import com.salatipro.presentation.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranPlayerScreen(
    surahNumber: Int,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val surahs by viewModel.surahs.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val audioState by viewModel.quranPlaybackState.collectAsState()
    val favorites by viewModel.favoriteSurahs.collectAsState()

    var currentSurahNum by remember(surahNumber) { mutableIntStateOf(surahNumber) }
    var showReciterDialog by remember { mutableStateOf(false) }

    val surah = surahs.find { it.number == currentSurahNum }
    val reciter = QuranReciter.byId(settings.selectedReciterId)
    val isFav = favorites.contains(currentSurahNum)
    val isDownloaded = remember(currentSurahNum, settings.selectedReciterId, audioState.isDownloading) {
        viewModel.isSurahAudioDownloaded(currentSurahNum)
    }

    val localImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importLocalQuranSurahAudio(currentSurahNum, uri)
    }

    Scaffold(
        containerColor = Color(0xFF0B2340),
        topBar = {
            TopAppBar(
                title = { Text("مشغّل القرآن", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0B2340))
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B2340))
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Geometric Islamic Artwork Card (Matches 1000089351.jpg — Native Canvas, Zero Gold)
            Box(
                modifier = Modifier
                    .size(250.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF0E2D52)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val s1 = size.minDimension * 0.72f
                    val tl1 = Offset(c.x - s1 / 2f, c.y - s1 / 2f)
                    drawRect(color = Color(0xFF087F70).copy(alpha = 0.85f), topLeft = tl1, size = Size(s1, s1))
                    rotate(45f, pivot = c) {
                        drawRect(color = Color(0xFF133A66), topLeft = tl1, size = Size(s1, s1))
                        drawRect(color = Color.White.copy(alpha = 0.45f), topLeft = tl1, size = Size(s1, s1), style = Stroke(3f))
                    }
                    drawCircle(color = Color(0xFF0B2340), radius = size.minDimension * 0.28f, center = c)
                    drawCircle(color = Color(0xFF087F70), radius = size.minDimension * 0.28f, center = c, style = Stroke(5f))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("القرآن الكريم", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text("سورة ${surah?.arabicName ?: ""}", color = Color(0xFFA7F3E8), fontSize = 14.sp)
                }
            }

            // Title & Reciter Selector
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "سورة ${surah?.arabicName ?: currentSurahNum}",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { showReciterDialog = true }) {
                    Text("القارئ ${reciter.arabicName}", color = Color(0xFFA7B8CC), fontSize = 15.sp)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = Color(0xFFA7B8CC))
                }
                audioState.statusText?.let {
                    Text(it, color = Color(0xFF14B8A6), style = MaterialTheme.typography.labelMedium)
                }
            }

            // Transport Controls (Matches 1000089351.jpg)
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.cycleQuranRepeat() }) {
                        Icon(
                            when (audioState.repeatMode) {
                                1 -> Icons.Rounded.RepeatOne
                                2 -> Icons.Rounded.RepeatOn
                                else -> Icons.Rounded.Repeat
                            },
                            contentDescription = "تكرار",
                            tint = if (audioState.repeatMode > 0) Color(0xFF14B8A6) else Color.White.copy(alpha = 0.7f)
                        )
                    }
                    IconButton(onClick = {
                        if (currentSurahNum > 1) {
                            currentSurahNum--
                            val cnt = surahs.find { it.number == currentSurahNum }?.ayahCount ?: 7
                            viewModel.playQuranSurah(currentSurahNum, cnt)
                        }
                    }) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "السورة السابقة", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    Surface(
                        onClick = {
                            if (audioState.surahNumber == currentSurahNum && audioState.isPlaying) {
                                viewModel.toggleQuranPlayPause()
                            } else {
                                viewModel.playQuranSurah(currentSurahNum, surah?.ayahCount ?: 7)
                            }
                        },
                        shape = CircleShape,
                        color = Color(0xFF087F70),
                        modifier = Modifier.size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (audioState.surahNumber == currentSurahNum && audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "تشغيل/إيقاف",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    IconButton(onClick = {
                        if (currentSurahNum < 114) {
                            currentSurahNum++
                            val cnt = surahs.find { it.number == currentSurahNum }?.ayahCount ?: 7
                            viewModel.playQuranSurah(currentSurahNum, cnt)
                        }
                    }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "السورة التالية", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    TextButton(onClick = { viewModel.cycleQuranSpeed() }) {
                        Text("${audioState.playbackSpeed}x", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Bottom Utility Row (Favorite, Download/Import, Share)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = { viewModel.toggleFavoriteSurah(currentSurahNum) }) {
                        Icon(
                            if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "مفضلة",
                            tint = if (isFav) Color(0xFF14B8A6) else Color.White.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(onClick = {
                        if (reciter.requiresLocalImport) localImportPicker.launch(arrayOf("audio/*"))
                        else viewModel.downloadSurahAudio(currentSurahNum)
                    }) {
                        Icon(
                            if (isDownloaded) Icons.Rounded.OfflinePin else Icons.Rounded.Download,
                            contentDescription = "تنزيل / استيراد",
                            tint = if (isDownloaded) Color(0xFF14B8A6) else Color.White.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "أستمع الآن إلى سورة ${surah?.arabicName} بصوت ${reciter.arabicName} عبر تطبيق صلاتي برو")
                        }
                        context.startActivity(Intent.createChooser(send, "مشاركة التلاوة"))
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "مشاركة", tint = Color.White.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }

    if (showReciterDialog) {
        AlertDialog(
            onDismissRequest = { showReciterDialog = false },
            title = { Text("اختر القارئ وإدارة المساحة") },
            text = {
                Column {
                    QuranReciter.ALL.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = settings.selectedReciterId == r.id,
                                onClick = {
                                    viewModel.updateSettings { it.copy(selectedReciterId = r.id) }
                                    showReciterDialog = false
                                }
                            )
                            Text(r.arabicName)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("المساحة المستخدمة: ${String.format("%.1f", audioState.downloadedStorageMb)} ميجابايت", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { localImportPicker.launch(arrayOf("audio/*")) }) { Text("استيراد ملف") }
                        TextButton(onClick = { viewModel.deleteAllQuranAudio() }) { Text("حذف المنزّل", color = MaterialTheme.colorScheme.error) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showReciterDialog = false }) { Text("إغلاق") } }
        )
    }
}
