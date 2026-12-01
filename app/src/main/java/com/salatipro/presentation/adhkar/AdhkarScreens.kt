package com.salatipro.presentation.adhkar

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salatipro.domain.model.DhikrAlertStyle
import com.salatipro.presentation.MainViewModel
import com.salatipro.presentation.components.SalatiCard
import com.salatipro.presentation.components.StatusPill

@Composable
fun AdhkarScreen(
    viewModel: MainViewModel,
    onOpenTasbih: () -> Unit
) {
    val context = LocalContext.current
    val categories by viewModel.dhikrCategories.collectAsState()
    val allItems by viewModel.allAdhkar.collectAsState()
    val favIds by viewModel.favoriteDhikrIds.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var selectedCatId by remember { mutableStateOf("morning") }
    var showReminderDialog by remember { mutableStateOf(false) }
    val sessionCounts = remember { mutableStateMapOf<String, Int>() }

    val displayed = remember(allItems, selectedCatId, favIds) {
        if (selectedCatId == "favorites") allItems.filter { favIds.contains(it.id) }
        else allItems.filter { it.categoryId == selectedCatId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Header matching 1000089355.jpg
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("الأذكار", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    text = settings.selectedCity.arabicName,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    icon = Icons.Rounded.LocationOn
                )
                IconButton(onClick = { showReminderDialog = true }) {
                    Icon(
                        if (settings.dhikrReminders.enabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        contentDescription = "تذكيرات الأذكار",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                FilledTonalButton(onClick = onOpenTasbih) {
                    Text("التسبيح")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Category Pill Tabs matching 1000089355.jpg
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                val active = selectedCatId == cat.id
                Surface(
                    onClick = { selectedCatId = cat.id },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) Color(0xFF087F70) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = cat.arabicTitle,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            item {
                val active = selectedCatId == "favorites"
                Surface(
                    onClick = { selectedCatId = "favorites" },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) Color(0xFF087F70) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "المفضلة",
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Dhikr Cards matching 1000089355.jpg (Count pill + Copy + Share + Source)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(displayed, key = { it.id }) { item ->
                val count = sessionCounts[item.id] ?: 0
                val isDone = count >= item.targetCount
                val isFav = favIds.contains(item.id)
                SalatiCard(
                    onClick = { if (!isDone) sessionCounts[item.id] = count + 1 },
                    containerColor = if (isDone) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (item.targetCount == 1) "يُقال (مرة واحدة)" else "يُقال (${item.targetCount} مرات)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = { viewModel.toggleFavoriteDhikr(item.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "مفضلة",
                                tint = if (isFav) Color(0xFF087F70) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.arabicText,
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(item.reference, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TextButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Dhikr", item.arabicText))
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نسخ")
                            }
                            TextButton(onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "${item.arabicText}\n(${item.reference})")
                                }
                                context.startActivity(Intent.createChooser(send, "مشاركة الذكر"))
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مشاركة")
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF087F70)
                        ) {
                            Text(
                                text = "$count / ${item.targetCount}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showReminderDialog) {
        val rem = settings.dhikrReminders
        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            title = { Text("تذكيرات ذكر الله اليومية") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تفعيل التذكير اليومي")
                        Switch(checked = rem.enabled, onCheckedChange = { v ->
                            viewModel.updateSettings { it.copy(dhikrReminders = it.dhikrReminders.copy(enabled = v)) }
                        })
                    }
                    Text("التكرار: كل ${rem.intervalHours} ساعات • ${rem.dailyCount} مرات يومياً")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3, 4).forEach { h ->
                            FilterChip(
                                selected = rem.intervalHours == h,
                                onClick = { viewModel.updateSettings { it.copy(dhikrReminders = it.dhikrReminders.copy(intervalHours = h)) } },
                                label = { Text("${h}س") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DhikrAlertStyle.entries.forEach { st ->
                            FilterChip(
                                selected = rem.alertStyle == st,
                                onClick = { viewModel.updateSettings { it.copy(dhikrReminders = it.dhikrReminders.copy(alertStyle = st)) } },
                                label = { Text(st.arabicName) }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showReminderDialog = false }) { Text("حفظ") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasbihScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val counters by viewModel.tasbihCounters.collectAsState()
    val weeklyStats by viewModel.weeklyTasbihTotals.collectAsState()
    val monthlyStats by viewModel.monthlyTasbihTotals.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val view = LocalView.current

    var selectedIndex by remember { mutableIntStateOf(0) }
    var targetPreset by remember { mutableIntStateOf(100) } // 33, 100, or 0 (free)
    var showSelectorDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newGoal by remember { mutableStateOf("33") }

    val active = counters.getOrNull(selectedIndex.coerceIn(0, (counters.size - 1).coerceAtLeast(0)))
    val weeklySum = remember(weeklyStats) { weeklyStats.sumOf { it.second } }
    val monthlySum = remember(monthlyStats) { monthlyStats.sumOf { it.second } }
    val toneGenerator = remember { runCatching { ToneGenerator(AudioManager.STREAM_SYSTEM, 40) }.getOrNull() }
    DisposableEffect(Unit) {
        onDispose { runCatching { toneGenerator?.release() } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("التسبيح", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع", tint = Color.White) } },
                actions = {
                    TextButton(onClick = { showHistoryDialog = true }) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("السجل", color = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0B2340))
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Dhikr Selector Card matching 1000089358.jpg
            SalatiCard(onClick = { showSelectorDialog = true }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("الذكر الحالي", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(active?.title ?: "سبحان الله وبحمده", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "تغيير الذكر")
                }
            }

            if (active != null) {
                val effectiveGoal = if (targetPreset > 0) targetPreset else active.dailyGoal
                val sweepAngle = if (targetPreset == 0) 360f else ((active.count.toFloat() / effectiveGoal.coerceAtLeast(1)).coerceIn(0f, 1f) * 360f)

                // Exact 3D Deep Navy Center Sphere + Emerald Progress Ring (Matches 1000089358.jpg)
                Box(modifier = Modifier.size(256.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val ringPad = 18f
                        val arcSize = Size(size.width - ringPad * 2, size.height - ringPad * 2)
                        drawArc(
                            color = Color(0xFF087F70).copy(alpha = 0.22f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(ringPad, ringPad),
                            size = arcSize,
                            style = Stroke(width = 24f)
                        )
                        drawArc(
                            color = Color(0xFF087F70),
                            startAngle = -90f,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            topLeft = Offset(ringPad, ringPad),
                            size = arcSize,
                            style = Stroke(width = 24f, cap = StrokeCap.Round)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(182.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color(0xFF153860), Color(0xFF0B2340), Color(0xFF061528))))
                            .clickable {
                                if (settings.vibrationEnabled) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                }
                                if (settings.tasbihSoundEnabled) {
                                    runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 35) }
                                }
                                viewModel.incrementTasbih(active)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${active.count}", fontSize = 54.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Text(
                                text = if (targetPreset == 0) "تسبيح حر" else "${active.count} / $effectiveGoal",
                                color = Color(0xFF14B8A6),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // 3 Circular Control Buttons matching 1000089358.jpg (Vibration | Reset [Red] | Sound)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TasbihCircleControl(
                        label = "الاهتزاز",
                        icon = Icons.Rounded.Vibration,
                        tint = if (settings.vibrationEnabled) Color(0xFF087F70) else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { viewModel.updateSettings { it.copy(vibrationEnabled = !it.vibrationEnabled) } }
                    )
                    TasbihCircleControl(
                        label = "إعادة ضبط",
                        icon = Icons.Rounded.Refresh,
                        tint = Color(0xFFD83B45),
                        onClick = { showResetConfirm = true }
                    )
                    TasbihCircleControl(
                        label = "الصوت",
                        icon = if (settings.tasbihSoundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        tint = if (settings.tasbihSoundEnabled) Color(0xFF087F70) else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { viewModel.updateSettings { it.copy(tasbihSoundEnabled = !it.tasbihSoundEnabled) } }
                    )
                }

                // Bottom Total & Presets Card matching 1000089358.jpg (33 | 100 | أحرار)
                SalatiCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إجمالي التسبيح", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${active.totalAllTime}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(33 to "33", 100 to "100", 0 to "أحرار").forEach { (valNum, lbl) ->
                            val selected = targetPreset == valNum
                            Surface(
                                onClick = { targetPreset = valNum },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(50),
                                color = if (selected) Color(0xFF087F70) else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSelectorDialog) {
        AlertDialog(
            onDismissRequest = { showSelectorDialog = false },
            title = { Text("اختر الذكر أو أضف ذكراً مخصصاً") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(counters.indices.toList()) { idx ->
                        TextButton(
                            onClick = { selectedIndex = idx; showSelectorDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(counters[idx].title, modifier = Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSelectorDialog = false; showAddDialog = true }) { Text("إضافة ذكر مخصص") } },
            dismissButton = { TextButton(onClick = { showSelectorDialog = false }) { Text("إغلاق") } }
        )
    }

    if (showResetConfirm && active != null) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("تأكيد إعادة الضبط") },
            text = { Text("هل تريد تصفير العداد الحالي لـ «${active.title}»؟ (سيبقى الإجمالي التراكمي محفوظاً)") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetTasbih(active)
                    showResetConfirm = false
                }) { Text("تصفير", color = Color(0xFFD83B45)) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("إلغاء") } }
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("إحصائيات التسبيح") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("إجمالي آخر 7 أيام: $weeklySum تسبيحة", fontWeight = FontWeight.Bold)
                    Text("إجمالي آخر 30 يوماً: $monthlySum تسبيحة", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = { TextButton(onClick = { showHistoryDialog = false }) { Text("حسناً") } }
        )
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("إضافة ذكر مخصص") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("نص الذكر") })
                    OutlinedTextField(value = newGoal, onValueChange = { newGoal = it }, label = { Text("الهدف") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addCustomTasbih(newTitle, newGoal.toIntOrNull() ?: 33)
                    newTitle = ""
                    showAddDialog = false
                }) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun TasbihCircleControl(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
