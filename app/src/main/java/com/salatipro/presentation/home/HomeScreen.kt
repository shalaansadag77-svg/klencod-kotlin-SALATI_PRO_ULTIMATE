package com.salatipro.presentation.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salatipro.core.util.DateTimeUtils
import com.salatipro.domain.model.AlertMode
import com.salatipro.domain.model.PrayerAlertConfig
import com.salatipro.presentation.MainViewModel
import com.salatipro.presentation.components.*

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigate: (String) -> Unit
) {
    val state by viewModel.homeState.collectAsState()
    val todayLog by viewModel.todayPrayerLog.collectAsState()
    val readingProgress by viewModel.readingProgress.collectAsState()
    val todayTimes = state.todayTimes
    val nextPrayer = state.nextPrayer

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header matching 1000089354.jpg
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "صلاتي برو",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = state.hijriDate.formattedArabic(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = DateTimeUtils.formatGregorianArabic(state.gregorianDate),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = state.settings.selectedCity.arabicName,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    icon = Icons.Rounded.LocationOn
                )
            }
        }

        // Hero Deep Navy Next Prayer Card (Matches 1000089354.jpg & 1000089359.jpg)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(timeOfDayHeroBrush())
                    .padding(20.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (nextPrayer?.isTomorrow == true) "الصلاة القادمة (غداً)" else "الباقي للأذان",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFA7F3E8)
                        )
                        StatusPill(
                            text = if (state.readiness.hasExactAlarmPermission && state.readiness.hasNotificationPermission)
                                "الأذان مفعّل" else "يتطلب إذن التنبيهات",
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White,
                            icon = Icons.Rounded.VolumeUp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = nextPrayer?.prayerType?.arabicName ?: "—",
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "المتبقي للأذان",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFD83B45)))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = nextPrayer?.let { DateTimeUtils.formatCountdown(it.remainingMillis) } ?: "00:00:00",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        nextPrayer?.let {
                            Text(
                                text = DateTimeUtils.formatTime(it.targetTime),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFA7F3E8),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Bento Quick Services Grid matching 1000089359.jpg (Tall SALATI AI card + 2x2 grid)
        item {
            SalatiSectionHeader(title = "الخدمات السريعة")
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Tall SALATI AI Featured Card
                Surface(
                    onClick = { onNavigate("salati_ai") },
                    modifier = Modifier.weight(1f).height(176.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0B2340),
                    tonalElevation = 3.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF087F70).copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFA7F3E8), modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("مساعد AI", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("صلاتي الذكي", color = Color(0xFFA7F3E8), style = MaterialTheme.typography.labelMedium)
                    }
                }

                // 2x2 Grid (Qibla 3D, Quran, Tasbih, Adhkar)
                Column(modifier = Modifier.weight(1.65f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickBentoTile("القبلة 3D", Icons.Rounded.Explore, Modifier.weight(1f)) { onNavigate("qibla") }
                        QuickBentoTile("القرآن الكريم", Icons.Rounded.MenuBook, Modifier.weight(1f)) { onNavigate("quran") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickBentoTile("التسبيح", Icons.Rounded.TouchApp, Modifier.weight(1f)) { onNavigate("tasbih") }
                        QuickBentoTile("الأذكار", Icons.Rounded.AutoStories, Modifier.weight(1f)) { onNavigate("adhkar") }
                    }
                }
            }
        }

        // Daily Worship Progress Card matching 1000089359.jpg
        item {
            val done = todayLog.completedCount()
            val progressFraction = done / 5f
            SalatiCard(onClick = { onNavigate("prayer_log") }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("تقدمك اليومي — يومي مع الله", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text("$done من 5 صلوات مكتوبة", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        Text("آخر قراءة: سورة ${readingProgress.lastSurahName} (آية ${readingProgress.lastAyahNumber})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(62.dp)) {
                        CircularProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeWidth = 6.dp
                        )
                        Text("${(progressFraction * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Prayer Times Cards matching 1000089354.jpg (Individual Crisp Cards + Highlighted Active Prayer Pill)
        item {
            SalatiSectionHeader(
                title = "مواقيت الصلاة",
                subtitle = state.settings.calculationMethod.arabicName,
                trailing = {
                    TextButton(onClick = { onNavigate("adhan_manager") }) { Text("إعدادات الأذان") }
                }
            )
        }
        todayTimes?.allOrdered()?.forEach { (type, zdt) ->
            item(key = type.name) {
                val isNext = nextPrayer?.prayerType == type && !nextPrayer.isTomorrow
                val alertMode = state.settings.prayerAlerts[type]?.mode ?: AlertMode.OFF
                Card(
                    onClick = { if (type.isObligatory) onNavigate("adhan_manager") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (isNext) 2.dp else 1.dp,
                        color = if (isNext) Color(0xFF087F70) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isNext) 3.dp else 1.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isNext) {
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF087F70)) {
                                    Text(
                                        text = type.arabicName,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = type.arabicName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = DateTimeUtils.formatTime(zdt),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (type.isObligatory) {
                            Switch(
                                checked = alertMode != AlertMode.OFF,
                                onCheckedChange = { enabled ->
                                    val cur = state.settings.prayerAlerts[type] ?: PrayerAlertConfig(type)
                                    val nextMode = if (enabled) AlertMode.FULL_ADHAN else AlertMode.OFF
                                    viewModel.updateSettings { s ->
                                        s.copy(prayerAlerts = s.prayerAlerts + (type to cur.copy(mode = nextMode)))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Ayah of the Day
        state.ayahOfTheDay?.let { (ayahText, ayahRef) ->
            item {
                SalatiCard(onClick = { onNavigate("quran") }) {
                    Text("آية اليوم", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(ayahText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(ayahRef, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun QuickBentoTile(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(83.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
