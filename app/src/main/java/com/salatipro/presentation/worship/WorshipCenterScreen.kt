package com.salatipro.presentation.worship

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salatipro.domain.model.PrayerType
import com.salatipro.presentation.MainViewModel
import com.salatipro.presentation.components.SalatiCard
import com.salatipro.presentation.components.SalatiSectionHeader

@Composable
fun WorshipCenterScreen(
    viewModel: MainViewModel,
    onNavigate: (String) -> Unit
) {
    val todayLog by viewModel.todayPrayerLog.collectAsState()
    val recentLogs by viewModel.recentPrayerLogs.collectAsState()
    val weeklyTasbih by viewModel.weeklyTasbihTotals.collectAsState()
    val readingProgress by viewModel.readingProgress.collectAsState()
    val hifzList by viewModel.hifzProgress.collectAsState()

    val memorizedSurahs = hifzList.count { it.totalAyahs > 0 && it.memorizedAyahs >= it.totalAyahs }
    val weeklyTasbihSum = weeklyTasbih.sumOf { it.second }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("مركز العبادات الذكي", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text("متابعة هادئة ومشجّعة لعباداتك اليومية — كل خطوة تُحسب بإذن الله", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Quick Worship Modules Row (Adhkar, Tasbih, Hifz Center)
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple("الأذكار", Icons.Rounded.AutoStories, "adhkar"),
                    Triple("التسبيح", Icons.Rounded.TouchApp, "tasbih"),
                    Triple("مركز الحفظ", Icons.Rounded.School, "hifz_center")
                ).forEach { (lbl, icon, route) ->
                    Surface(
                        onClick = { onNavigate(route) },
                        modifier = Modifier.weight(1f).height(84.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(icon, contentDescription = lbl, tint = Color(0xFF087F70), modifier = Modifier.size(26.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(lbl, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Daily 5 Prayers Interactive Tracker
        item {
            SalatiCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("صلوات اليوم (${todayLog.completedCount()} / 5)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { onNavigate("prayer_log") }) { Text("السجل الكامل") }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PrayerType.obligatoryPrayers.forEach { p ->
                        val checked = when (p) {
                            PrayerType.FAJR -> todayLog.fajr
                            PrayerType.DHUHR -> todayLog.dhuhr
                            PrayerType.ASR -> todayLog.asr
                            PrayerType.MAGHRIB -> todayLog.maghrib
                            PrayerType.ISHA -> todayLog.isha
                            else -> false
                        }
                        FilterChip(
                            selected = checked,
                            onClick = { viewModel.togglePrayerLogged(p) },
                            label = { Text(p.arabicName, maxLines = 1) }
                        )
                    }
                }
            }
        }

        // Weekly Prayers Bar Chart (Native Compose Canvas)
        item {
            SalatiCard {
                Text("إحصائيات الأسبوع (الصلوات المسجلة)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                val last7 = recentLogs.take(7).reversed()
                val bars = if (last7.isEmpty()) listOf(todayLog.completedCount()) else last7.map { it.completedCount() }
                Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                    val count = bars.size.coerceAtLeast(1)
                    val barW = (size.width / (count * 2f)).coerceAtMost(36f)
                    val step = size.width / count
                    bars.forEachIndexed { idx, value ->
                        val hFrac = (value / 5f).coerceIn(0.08f, 1f)
                        val bh = size.height * hFrac
                        val x = idx * step + (step - barW) / 2f
                        drawRoundRect(
                            color = if (value == 5) Color(0xFF12A58B) else Color(0xFF087F70),
                            topLeft = Offset(x, size.height - bh),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("تسبيحات الأسبوع: $weeklyTasbihSum • السور المحفوظة: $memorizedSurahs سورة", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        // Quran & Hifz Progress Summary
        item {
            SalatiCard(onClick = { onNavigate("hifz_center") }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("القرآن الكريم ومركز الحفظ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("آخر قراءة: سورة ${readingProgress.lastSurahName} (آية ${readingProgress.lastAyahNumber})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("السور المنجزة في سجل الحفظ: $memorizedSurahs / 114", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                }
            }
        }
    }
}
