package com.salatipro.presentation.more

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salatipro.core.calculation.HijriCalendarEngine
import com.salatipro.core.permissions.PermissionHelper
import com.salatipro.core.util.DateTimeUtils
import com.salatipro.domain.model.*
import com.salatipro.presentation.MainViewModel
import com.salatipro.presentation.components.*
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

@Composable
fun MoreScreen(onNavigate: (String) -> Unit) {
    val menu = listOf(
        Triple("مركز حفظ القرآن", "خطط الحفظ والمراجعة وسجل السور المحفوظة", "hifz_center" to Icons.Rounded.School),
        Triple("البحث الموحد (القرآن والأذكار)", "بحث سريع محلي داخل السور والآيات والأذكار", "unified_search" to Icons.Rounded.Search),
        Triple("مساعد صلاتي الذكي (SALATI AI)", "مساعد إسلامي محلي يعمل دون إنترنت للعبادات والقرآن", "salati_ai" to Icons.Rounded.AutoAwesome),
        Triple("إدارة الأذان والأصوات", "المؤذنون، ملفات الهاتف، الصلاحيات، واختبار الأذان", "adhan_manager" to Icons.Rounded.VolumeUp),
        Triple("التقويم الهجري والمناسبات", "تحويل التاريخ، فرق اليوم الهجري، والمناسبات الإسلامية", "calendar" to Icons.Rounded.CalendarMonth),
        Triple("الوضع الرمضاني", "الإمساك، الإفطار، عداد الإفطار، وتنبيهات السحور", "ramadan" to Icons.Rounded.NightsStay),
        Triple("المسبحة الإلكترونية", "عداد تسبيح تفاعلي مع أهداف يومية وأذكار مخصصة", "tasbih" to Icons.Rounded.TouchApp),
        Triple("أسماء الله الحسنى", "الأسماء التسعة والتسعون مع معانيها والبحث", "asma" to Icons.Rounded.AutoAwesome),
        Triple("سجل الصلوات اليومي", "متابعة اختيارية للصلوات الخمس اليومية", "prayer_log" to Icons.Rounded.CheckCircle),
        Triple("الإعدادات والنسخ الاحتياطي", "الموقع، طريقة الحساب، المذهب، الثيم، وتصدير الإعدادات", "settings" to Icons.Rounded.Settings)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("المزيد والأدوات الإسلامية", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
        }
        items(menu) { (title, subtitle, routeIcon) ->
            val (route, icon) = routeIcon
            SalatiCard(onClick = { onNavigate(route) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsState()
    val today = LocalDate.now()
    val hijriToday = HijriCalendarEngine.gregorianToHijri(today, settings.hijriDayOffset)
    val occasions = remember(today, settings.hijriDayOffset) {
        HijriCalendarEngine.getUpcomingOccasions(today, settings.hijriDayOffset)
    }

    var convertYear by remember { mutableStateOf(today.year.toString()) }
    var convertMonth by remember { mutableStateOf(today.monthValue.toString()) }
    var convertDay by remember { mutableStateOf(today.dayOfMonth.toString()) }
    var convertedResult by remember { mutableStateOf(hijriToday.formattedArabic()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("التقويم الهجري والمناسبات", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SalatiCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)) {
                    Text(hijriToday.formattedArabic(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(DateTimeUtils.formatGregorianArabic(today), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تعديل فرق اليوم الهجري: ${settings.hijriDayOffset}")
                        Row {
                            OutlinedButton(onClick = { viewModel.updateSettings { it.copy(hijriDayOffset = (it.hijriDayOffset - 1).coerceAtLeast(-2)) } }) { Text("-1") }
                            Spacer(Modifier.width(6.dp))
                            OutlinedButton(onClick = { viewModel.updateSettings { it.copy(hijriDayOffset = (it.hijriDayOffset + 1).coerceAtMost(2)) } }) { Text("+1") }
                        }
                    }
                }
            }
            item {
                SalatiCard {
                    Text("محوّل التاريخ (ميلادي ← هجري)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = convertYear, onValueChange = { convertYear = it }, label = { Text("السنة") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = convertMonth, onValueChange = { convertMonth = it }, label = { Text("الشهر") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = convertDay, onValueChange = { convertDay = it }, label = { Text("اليوم") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    SalatiPrimaryButton(text = "تحويل التاريخ", modifier = Modifier.fillMaxWidth(), onClick = {
                        runCatching {
                            val d = LocalDate.of(convertYear.toInt(), convertMonth.toInt(), convertDay.toInt())
                            convertedResult = HijriCalendarEngine.gregorianToHijri(d, settings.hijriDayOffset).formattedArabic()
                        }.onFailure { convertedResult = "تاريخ غير صالح" }
                    })
                    Spacer(Modifier.height(8.dp))
                    Text("النتيجة: $convertedResult", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
            item {
                val monthGrid = remember(today, settings.hijriDayOffset) {
                    HijriCalendarEngine.getCurrentHijriMonthGrid(today, settings.hijriDayOffset)
                }
                SalatiCard {
                    Text("التقويم الشهري: ${hijriToday.monthArabicName} ${hijriToday.year} هـ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("ملاحظة: قد يختلف التاريخ الهجري يوماً واحداً بحسب الرؤية المحلية للهلال. الأيام المميّزة (13–15) هي الأيام البيض.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    monthGrid.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            week.forEach { cell ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        cell.isToday -> MaterialTheme.colorScheme.primary
                                        cell.isWhiteDay -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    modifier = Modifier.weight(1f).padding(2.dp)
                                ) {
                                    Text(
                                        text = "${cell.hijriDay}",
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        color = if (cell.isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (cell.isToday || cell.isWhiteDay) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            item { SalatiSectionHeader("المناسبات الإسلامية القادمة") }
            items(occasions) { occ ->
                SalatiCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(occ.arabicTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(occ.descriptionArabic, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            text = if (occ.daysRemaining == 0L) "اليوم" else "بعد ${occ.daysRemaining} يوم",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RamadanScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val home by viewModel.homeState.collectAsState()
    val preview by viewModel.adhanPreviewState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val fastingLogs by viewModel.fastingLogs.collectAsState()
    val todayTimes = home.todayTimes
    val todayIso = LocalDate.now().toString()
    val fastedToday = fastingLogs.any { it.dateIso == todayIso && it.fasted }

    val iftarRemaining = remember(todayTimes) {
        todayTimes?.let {
            val now = ZonedDateTime.now(it.maghrib.zone)
            if (it.maghrib.isAfter(now)) Duration.between(now, it.maghrib).toMillis() else 0L
        } ?: 0L
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الوضع الرمضاني", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SalatiCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)) {
                    Text("مواقيت الصيام — ${settings.selectedCity.arabicName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("الإمساك", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(todayTimes?.let { DateTimeUtils.formatTime(it.imsak) } ?: "--", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("الإفطار (المغرب)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(todayTimes?.let { DateTimeUtils.formatTime(it.maghrib) } ?: "--", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (iftarRemaining > 0) "المتبقي على الإفطار: ${DateTimeUtils.formatCountdown(iftarRemaining)}" else "أفطاراً هنيئاً وتقبل الله صيامكم",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            item {
                SalatiCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تنبيه السحور (قبل الإمساك بـ 30 دقيقة)")
                        Switch(checked = settings.suhoorAlertEnabled, onCheckedChange = { v -> viewModel.updateSettings { it.copy(suhoorAlertEnabled = v) } })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تنبيه الإفطار (عند أذان المغرب)")
                        Switch(checked = settings.iftarAlertEnabled, onCheckedChange = { v -> viewModel.updateSettings { it.copy(iftarAlertEnabled = v) } })
                    }
                }
            }
            item {
                SalatiCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("متابعة الصيام اليومي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("إجمالي الأيام المسجلة: ${fastingLogs.count { it.fasted }} يوم", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FilledTonalButton(onClick = { viewModel.toggleFastingToday() }) {
                            Text(if (fastedToday) "تم تسجيل صيام اليوم ✓" else "تسجيل صيام اليوم")
                        }
                    }
                }
            }
            item {
                SalatiCard {
                    Text("دعاء الإفطار الثابت", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text("ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ، وَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ.", style = MaterialTheme.typography.bodyLarge)
                    Text("سنن أبي داود (2357)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AsmaUlHusnaScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val names by viewModel.asmaUlHusna.collectAsState()
    var query by remember { mutableStateOf("") }
    val filtered = remember(names, query) {
        if (query.isBlank()) names else names.filter { it.arabicName.contains(query) || it.meaningArabic.contains(query) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("أسماء الله الحسنى", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث في أسماء الله الحسنى...") },
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.number }) { item ->
                    SalatiCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill("${item.number}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(item.arabicName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(item.meaningArabic, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun PrayerLogScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val todayLog by viewModel.todayPrayerLog.collectAsState()
    val recent by viewModel.recentPrayerLogs.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("سجل الصلوات الاختياري", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SalatiCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)) {
                    Text("إنجاز اليوم: ${todayLog.completedCount()} / 5 صلوات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    PrayerType.obligatoryPrayers.forEach { prayer ->
                        val checked = when (prayer) {
                            PrayerType.FAJR -> todayLog.fajr
                            PrayerType.DHUHR -> todayLog.dhuhr
                            PrayerType.ASR -> todayLog.asr
                            PrayerType.MAGHRIB -> todayLog.maghrib
                            PrayerType.ISHA -> todayLog.isha
                            else -> false
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("صلاة ${prayer.arabicName}", style = MaterialTheme.typography.titleMedium)
                            Checkbox(checked = checked, onCheckedChange = { viewModel.togglePrayerLogged(prayer) })
                        }
                    }
                }
            }
            item { SalatiSectionHeader("السجل السابق") }
            items(recent) { log ->
                SalatiCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.dateIso, fontWeight = FontWeight.Bold)
                        Text("${log.completedCount()} / 5 صلوات", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdhanManagerScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val sounds by viewModel.allSounds.collectAsState()
    val home by viewModel.homeState.collectAsState()
    val preview by viewModel.adhanPreviewState.collectAsState()

    var selectingSoundForPrayer by remember { mutableStateOf<PrayerType?>(null) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importUserAdhanFromUri(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("إعدادات الأذان", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع", tint = androidx.compose.ui.graphics.Color.White) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color(0xFF0B2340))
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SalatiCard {
                    Text("صلاحيات الأذان والعمل عند إغلاق الشاشة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "يعمل الأذان عبر AlarmManager وForegroundService. لضمان التشغيل عند إغلاق الشاشة، امنح إذن المنبهات الدقيقة واستثناء البطارية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { context.startActivity(PermissionHelper.exactAlarmSettingsIntent(context)) }) {
                            Text(if (home.readiness.hasExactAlarmPermission) "المنبه الدقيق ✓" else "تفعيل المنبه الدقيق")
                        }
                        OutlinedButton(onClick = { context.startActivity(PermissionHelper.batteryOptimizationSettingsIntent(context)) }) {
                            Text(if (home.readiness.isIgnoringBatteryOptimizations) "البطارية ✓" else "استثناء البطارية")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SalatiPrimaryButton(
                        text = "اختبار شاشة الأذان والصوت والاهتزاز الآن",
                        icon = Icons.Rounded.NotificationsActive,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.testAdhanForegroundService() }
                    )
                }
            }


            // Built-in Crash-Proof Audio Preview Player (Play/Pause/Stop + Progress Bar + Duration)
            if (preview.activeSoundId != null || preview.errorMessage != null) {
                item {
                    SalatiCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)) {
                        if (!preview.errorMessage.isNullOrBlank()) {
                            Text(preview.errorMessage!!, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("المشغّل الداخلي", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(preview.title, fontWeight = FontWeight.Bold)
                                }
                                Row {
                                    IconButton(onClick = { viewModel.toggleAdhanPreviewPause() }) {
                                        Icon(
                                            if (preview.isPlaying) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,
                                            contentDescription = "تشغيل/إيقاف مؤقت",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.stopPreview() }) {
                                        Icon(Icons.Rounded.StopCircle, contentDescription = "إيقاف", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(32.dp))
                                    }
                                }
                            }
                            val maxDur = preview.durationMs.coerceAtLeast(1L).toFloat()
                            Slider(
                                value = preview.positionMs.toFloat().coerceIn(0f, maxDur),
                                onValueChange = { viewModel.seekAdhanPreview(it.toLong()) },
                                valueRange = 0f..maxDur
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(DateTimeUtils.formatMediaTime(preview.positionMs), style = MaterialTheme.typography.labelMedium)
                                Text(DateTimeUtils.formatMediaTime(preview.durationMs), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Volume, Vibration Pattern, Silent & DND Respect
            item {
                SalatiCard {
                    Text("مستوى صوت الأذان: ${settings.adhanVolumePercent}%", fontWeight = FontWeight.Bold)
                    Slider(
                        value = settings.adhanVolumePercent.toFloat(),
                        onValueChange = { v -> viewModel.updateSettings { it.copy(adhanVolumePercent = v.toInt()) } },
                        valueRange = 10f..100f
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("الاهتزاز مع الأذان")
                        Switch(checked = settings.vibrationEnabled, onCheckedChange = { v -> viewModel.updateSettings { it.copy(vibrationEnabled = v) } })
                    }
                    if (settings.vibrationEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VibrationPattern.entries.forEach { pat ->
                                FilterChip(
                                    selected = settings.vibrationPattern == pat,
                                    onClick = { viewModel.updateSettings { it.copy(vibrationPattern = pat) } },
                                    label = { Text(pat.arabicName) }
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("احترام الوضع الصامت للهاتف")
                        Switch(checked = settings.respectSilentMode, onCheckedChange = { v -> viewModel.updateSettings { it.copy(respectSilentMode = v) } })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("احترام وضع عدم الإزعاج (DND)")
                        Switch(checked = settings.respectDndMode, onCheckedChange = { v -> viewModel.updateSettings { it.copy(respectDndMode = v) } })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إظهار حركة المؤذن عند الأذان")
                        Switch(checked = settings.showMuezzinAnimation, onCheckedChange = { v -> viewModel.updateSettings { it.copy(showMuezzinAnimation = v) } })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تقليل الحركة (Reduced Motion)")
                        Switch(checked = settings.reducedMotion, onCheckedChange = { v -> viewModel.updateSettings { it.copy(reducedMotion = v) } })
                    }
                }
            }

            // Per-prayer sound & mode assignment
            item { SalatiSectionHeader("تخصيص صوت وتنبيه كل صلاة") }
            items(PrayerType.obligatoryPrayers) { prayer ->
                val cfg = settings.prayerAlerts[prayer] ?: PrayerAlertConfig(prayer)
                val assignedSoundName = sounds.find { it.id == cfg.soundId }?.arabicName ?: "الأذان الافتراضي"
                SalatiCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("صلاة ${prayer.arabicName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = {
                            val modes = AlertMode.entries
                            val nextMode = modes[(modes.indexOf(cfg.mode) + 1) % modes.size]
                            viewModel.updateSettings {
                                it.copy(prayerAlerts = it.prayerAlerts + (prayer to cfg.copy(mode = nextMode)))
                            }
                        }) {
                            Text(cfg.mode.arabicName, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("الصوت: $assignedSoundName", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        Row {
                            TextButton(onClick = { selectingSoundForPrayer = prayer }) { Text("تغيير") }
                            TextButton(onClick = {
                                val s = sounds.find { it.id == cfg.soundId }
                                viewModel.testAdhanForegroundService(s)
                            }) { Text("اختبار") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تنبيه قبل الصلاة (${cfg.preAdhanMinutes} دقيقة)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = cfg.preAdhanEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings {
                                    it.copy(prayerAlerts = it.prayerAlerts + (prayer to cfg.copy(preAdhanEnabled = enabled)))
                                }
                            }
                        )
                    }
                }
            }

            // Library + Local Copy Import
            item {
                SalatiSectionHeader(
                    title = "مكتبة أصوات الأذان (محفوظة محلياً)",
                    trailing = {
                        TextButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("استيراد من الهاتف")
                        }
                    }
                )
            }
            items(sounds, key = { it.id }) { sound ->
                SalatiCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(sound.arabicName, fontWeight = FontWeight.Bold)
                                Text(sound.muezzinArabic, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row {
                                IconButton(onClick = { viewModel.previewSound(sound) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "معاينة")
                                }
                                IconButton(onClick = { viewModel.stopPreview() }) {
                                    Icon(Icons.Rounded.Stop, contentDescription = "إيقاف")
                                }
                                if (sound.isUserImported) {
                                    IconButton(onClick = { viewModel.deleteUserAdhanSound(sound.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف")
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.assignSoundToAllPrayers(sound.id) }) {
                                Text("تعيين لجميع الصلوات")
                            }
                            TextButton(onClick = { viewModel.testAdhanForegroundService(sound) }) {
                                Text("تجربة كاملة")
                            }
                        }
                    }
                }
            }
        }
    }

    selectingSoundForPrayer?.let { targetPrayer ->
        AlertDialog(
            onDismissRequest = { selectingSoundForPrayer = null },
            title = { Text("اختر صوت أذان ${targetPrayer.arabicName}") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(sounds) { s ->
                        TextButton(
                            onClick = {
                                viewModel.assignSoundToPrayer(targetPrayer, s.id)
                                selectingSoundForPrayer = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.arabicName, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectingSoundForPrayer = null }) { Text("إغلاق") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsState()
    val cities by viewModel.worldCities.collectAsState()
    var showCityDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var backupText by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            viewModel.detectCurrentLocation()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات والتحكم", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Location & City
            item {
                SalatiCard {
                    Text("الموقع والمدينة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("المدينة الحالية: ${settings.selectedCity.arabicName} (${settings.selectedCity.countryArabic})")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            if (PermissionHelper.checkReadiness(ctx).hasLocationPermission) viewModel.detectCurrentLocation()
                            else locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        }) { Text("تحديث عبر GPS") }
                        OutlinedButton(onClick = { showCityDialog = true }) { Text("اختيار مدينة يدوياً") }
                    }
                }
            }

            // Calculation Method & Madhab
            item {
                SalatiCard {
                    Text("طريقة حساب المواقيت والمذهب", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    CalculationMethod.entries.forEach { method ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = settings.calculationMethod == method,
                                onClick = { viewModel.updateSettings { it.copy(calculationMethod = method) } }
                            )
                            Text(method.arabicName)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    AsrJuristicMethod.entries.forEach { asr ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = settings.asrMethod == asr,
                                onClick = { viewModel.updateSettings { it.copy(asrMethod = asr) } }
                            )
                            Text("العصر: ${asr.arabicName}")
                        }
                    }
                }
            }

            // Appearance: Theme & Accent Color & Language
            item {
                SalatiCard {
                    Text("المظهر واللغة والألوان", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.updateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.arabicName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppColorAccent.entries.forEach { accent ->
                            FilterChip(
                                selected = settings.colorAccent == accent,
                                onClick = { viewModel.updateSettings { it.copy(colorAccent = accent) } },
                                label = { Text(accent.arabicName.take(12)) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = { viewModel.updateSettings { it.copy(language = lang) } },
                                label = { Text(lang.arabicName) }
                            )
                        }
                    }
                }
            }

            // Manual Offsets
            item {
                SalatiCard {
                    Text("التعديل اليدوي للمواقيت (بالدقائق)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    val off = settings.manualOffsets
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("الفجر: ${off.fajr} د • المغرب: ${off.maghrib} د")
                        Row {
                            TextButton(onClick = { viewModel.updateSettings { it.copy(manualOffsets = it.manualOffsets.copy(fajr = it.manualOffsets.fajr - 1)) } }) { Text("فجر -1") }
                            TextButton(onClick = { viewModel.updateSettings { it.copy(manualOffsets = it.manualOffsets.copy(fajr = it.manualOffsets.fajr + 1)) } }) { Text("فجر +1") }
                        }
                    }
                }
            }

            // Backup & Privacy & App Info
            item {
                SalatiCard {
                    Text("النسخ الاحتياطي والخصوصية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "جميع حسابات المواقيت وإعداداتك محفوظة محلياً على جهازك فقط دون إرسال موقعك لأي خادم خارجي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        backupText = viewModel.exportBackupJson()
                        showBackupDialog = true
                    }) { Text("تصدير / استعادة الإعدادات (JSON)") }
                    Spacer(Modifier.height(8.dp))
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { viewModel.clearAllLocalData() }) {
                        Text("مسح جميع البيانات المحلية وإعادة الضبط", color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("SALATI PRO — صلاتي برو (ULTRA PRO)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (showCityDialog) {
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text("اختر مدينتك") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(cities) { city ->
                        TextButton(
                            onClick = {
                                viewModel.selectManualCity(city)
                                showCityDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${city.arabicName} — ${city.countryArabic}", modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCityDialog = false }) { Text("إغلاق") } }
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("النسخ الاحتياطي للإعدادات") },
            text = {
                OutlinedTextField(
                    value = backupText,
                    onValueChange = { backupText = it },
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    label = { Text("JSON الإعدادات") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.importBackupJson(backupText)
                    showBackupDialog = false
                }) { Text("استعادة") }
            },
            dismissButton = { TextButton(onClick = { showBackupDialog = false }) { Text("إغلاق") } }
        )
    }
}
