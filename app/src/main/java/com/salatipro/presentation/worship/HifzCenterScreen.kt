package com.salatipro.presentation.worship

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salatipro.presentation.MainViewModel
import com.salatipro.presentation.components.SalatiCard
import com.salatipro.presentation.components.SalatiSectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HifzCenterScreen(
    viewModel: MainViewModel,
    onOpenPlayer: (Int) -> Unit,
    onBack: () -> Unit
) {
    val surahs by viewModel.surahs.collectAsState()
    val hifzList by viewModel.hifzProgress.collectAsState()
    var dailyPlanIndex by remember { mutableIntStateOf(1) } // 0: 0.5 page, 1: 1 page, 2: 2 pages

    val hifzMap = remember(hifzList) { hifzList.associateBy { it.surahNumber } }
    val memorizedCount = hifzList.count { it.totalAyahs > 0 && it.memorizedAyahs >= it.totalAyahs }
    val plans = listOf("نصف صفحة يومياً (حفظ هادئ)", "صفحة واحدة يومياً (متوازن)", "صفحتان يومياً (مكثف)")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("مركز حفظ القرآن", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع", tint = Color.White) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0B2340))
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SalatiCard(containerColor = Color(0xFF0B2340)) {
                    Text("تقدمك في الحفظ", color = Color(0xFF12A58B), style = MaterialTheme.typography.labelLarge)
                    Text("$memorizedCount من 114 سورة", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text("الخطة المختارة: ${plans[dailyPlanIndex]} • مراجعة أسبوعية كل جمعة", color = Color(0xFFD5E1ED), style = MaterialTheme.typography.bodyMedium)
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("نصف صفحة", "صفحة/يوم", "صفحتان").forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = dailyPlanIndex == idx,
                            onClick = { dailyPlanIndex = idx },
                            label = { Text(lbl) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { SalatiSectionHeader("سجل حفظ السور (ابدأ من جزء عمّ أو أي سورة)") }

            items(surahs.reversed(), key = { it.number }) { surah ->
                val done = (hifzMap[surah.number]?.memorizedAyahs ?: 0) >= surah.ayahCount
                SalatiCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Checkbox(
                                checked = done,
                                onCheckedChange = { viewModel.toggleSurahMemorized(surah.number, surah.ayahCount) }
                            )
                            Column {
                                Text("سورة ${surah.arabicName}", fontWeight = FontWeight.Bold)
                                Text("${surah.ayahCount} آية • الجزء ${surah.juzStart}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { onOpenPlayer(surah.number) }) {
                            Icon(Icons.Rounded.PlayCircle, contentDescription = "استماع وتكرار", tint = Color(0xFF087F70))
                        }
                    }
                }
            }
        }
    }
}
