package com.salatipro.presentation.ai

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salatipro.core.ai.ActiveAiEngineType
import com.salatipro.core.ai.LlmLoadStatus
import com.salatipro.domain.model.AiRoutingMode
import com.salatipro.presentation.MainViewModel
import com.salatipro.presentation.components.SalatiCard
import com.salatipro.presentation.components.StatusPill
import java.util.Locale

private val NavyDeep = Color(0xFF0B2340)
private val EmeraldPrimary = Color(0xFF087F70)
private val EmeraldBright = Color(0xFF12A58B)
private val SoftGrayBg = Color(0xFFF3F6FA)
private val AlertRed = Color(0xFFD83B45)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalatiAiScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val messages by viewModel.filteredAiMessages.collectAsState()
    val allMessages by viewModel.aiMessages.collectAsState()
    val searchQuery by viewModel.aiSearchQuery.collectAsState()
    val streamingText by viewModel.aiStreamingText.collectAsState()
    val isGenerating by viewModel.isAiGenerating.collectAsState()
    val modelState by viewModel.modelManagerState.collectAsState()
    val llmMetrics by viewModel.llmMetrics.collectAsState()
    val memories by viewModel.aiMemories.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val lastRefs by viewModel.lastVerifiedReferences.collectAsState()
    val listState = rememberLazyListState()

    val isOnline = remember(settings, isGenerating) { viewModel.isNetworkOnline() }
    val activeEngine = remember(settings, llmMetrics.status, isOnline) {
        viewModel.currentAvailableAiEngine()
    }

    var input by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var showAiSettings by remember { mutableStateOf(false) }
    var showModelManager by remember { mutableStateOf(false) }
    var showMemoryManager by remember { mutableStateOf(false) }
    var downloadUrlInput by remember { mutableStateOf("") }

    // Memory add/edit state
    var editingMemoryId by remember { mutableStateOf(0L) }
    var memLabelInput by remember { mutableStateOf("") }
    var memValueInput by remember { mutableStateOf("") }

    // AI Settings dialog drafts
    var proxyUrlDraft by remember(settings.cloudProxyUrl) { mutableStateOf(settings.cloudProxyUrl) }
    var appTokenDraft by remember(settings.cloudAppToken) { mutableStateOf(settings.cloudAppToken) }
    var selectedModelDraft by remember(settings.cloudModelId) { mutableStateOf(settings.cloudModelId) }
    var routingModeDraft by remember(settings.aiRoutingMode) { mutableStateOf(settings.aiRoutingMode) }

    val availableCloudModels = listOf(
        "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite (الافتراضي السريع)",
        "gemini-3.8-flash" to "Gemini 3.8 Flash (دقة وتحليل أعلى)",
        "gemini-3.1-flash-lite" to "Gemini 3.1 Flash-Lite (اقتصادي)"
    )

    // Arabic Text-To-Speech with clean lifecycle disposal
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale("ar")
            }
        }
        instance
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    // Arabic Voice Input Launcher
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) input = spoken
        }
    }

    // Local .task Model File Picker
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importOnDeviceModel(uri, modelState.recommendedModelId)
    }

    val quickPrompts = listOf(
        "أنشئ لي خطة حفظ القرآن الكريم",
        "ساعدني على المحافظة على الصلوات الخمس",
        "اشرح لي معنى سورة الإخلاص مع التفسير",
        "أنشئ لي وردًا يوميًا للأذكار",
        "ما فضل صيام الأيام البيض؟",
        "كيف أستفيد من ميزات تطبيق صلاتي برو؟"
    )

    val orbActive = isGenerating || llmMetrics.status == LlmLoadStatus.LOADING
    val infinite = rememberInfiniteTransition(label = "ai_orb")
    val orbPulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    LaunchedEffect(messages.size, streamingText) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val engineShortLabel = when (activeEngine) {
        ActiveAiEngineType.CLOUD -> "سحابي • ${settings.cloudModelId}"
        ActiveAiEngineType.LOCAL_LLM -> "محلي عصبي • ${llmMetrics.activeBackend}"
        ActiveAiEngineType.VERIFIED_LOCAL_KB -> "مرجع محلي موثّق"
        ActiveAiEngineType.UNAVAILABLE -> "غير مهيّأ"
    }

    val engineAccent = when (activeEngine) {
        ActiveAiEngineType.CLOUD -> EmeraldBright
        ActiveAiEngineType.LOCAL_LLM -> EmeraldPrimary
        ActiveAiEngineType.VERIFIED_LOCAL_KB -> Color(0xFF475569)
        ActiveAiEngineType.UNAVAILABLE -> AlertRed
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("مساعد صلاتي الذكي", fontWeight = FontWeight.Bold)
                        Text(
                            engineShortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowForward, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = { showSearchBar = !showSearchBar }) {
                        Icon(Icons.Rounded.Search, contentDescription = "بحث في المحادثة")
                    }
                    IconButton(onClick = { showAiSettings = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "إعدادات الذكاء الهجين")
                    }
                    IconButton(onClick = { showMemoryManager = true }) {
                        Icon(Icons.Rounded.Psychology, contentDescription = "الذاكرة المحلية")
                    }
                    IconButton(onClick = { showModelManager = true }) {
                        Icon(Icons.Rounded.Memory, contentDescription = "النموذج المحلي")
                    }
                    IconButton(onClick = { viewModel.startNewAiConversation() }) {
                        Icon(Icons.Rounded.AddComment, contentDescription = "محادثة جديدة")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(SoftGrayBg)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Collapsible Conversation Search Bar
            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setAiSearchQuery(it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("ابحث داخل سجل المحادثة...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = EmeraldPrimary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setAiSearchQuery("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                            }
                        }
                    }
                )
            }

            // Hybrid AI Status & Mode Hero Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = NavyDeep,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Canvas(modifier = Modifier.size(54.dp)) {
                        val r = (size.minDimension / 2f) * if (orbActive) orbPulse else 0.96f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(engineAccent, EmeraldPrimary, NavyDeep),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = r
                            ),
                            radius = r
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.28f),
                            radius = r * 0.65f,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (isOnline) "متصل بالإنترنت" else "دون إنترنت",
                                containerColor = (if (isOnline) EmeraldBright else Color(0xFF94A3B8)).copy(alpha = 0.22f),
                                contentColor = Color.White
                            )
                            StatusPill(
                                text = when (activeEngine) {
                                    ActiveAiEngineType.CLOUD -> "سحابي"
                                    ActiveAiEngineType.LOCAL_LLM -> "محلي عصبي"
                                    ActiveAiEngineType.VERIFIED_LOCAL_KB -> "مرجع محلي"
                                    ActiveAiEngineType.UNAVAILABLE -> "غير مهيّأ"
                                },
                                containerColor = engineAccent.copy(alpha = 0.25f),
                                contentColor = Color.White
                            )
                        }
                        Text(
                            when (activeEngine) {
                                ActiveAiEngineType.CLOUD -> "الوضع السحابي الأساسي نشط عبر الخادم الوسيط الآمن (${settings.cloudModelId})."
                                ActiveAiEngineType.LOCAL_LLM -> "النموذج العصبي المحلي (${llmMetrics.loadedModelName ?: "LiteRT"}) جاهز للاستدلال دون إنترنت."
                                ActiveAiEngineType.VERIFIED_LOCAL_KB -> "يعمل حالياً بالمرجع الإسلامي المحلي الموثّق. فعّل الخادم السحابي من الإعدادات أو حمّل نموذج .task محلياً."
                                ActiveAiEngineType.UNAVAILABLE -> "الوضع السحابي فقط مفعّل ولا يوجد اتصال أو رابط خادم وسيط."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { showAiSettings = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("إعدادات السحابة والوضع", color = EmeraldBright, style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(
                                onClick = { showModelManager = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("النموذج المحلي", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Quick Prompt Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { prompt ->
                    AssistChip(
                        onClick = { viewModel.sendAiMessage(prompt) },
                        label = { Text(prompt, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            // Chat Message List
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty() && streamingText == null) {
                    item {
                        SalatiCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (searchQuery.isNotBlank()) "لا توجد رسائل مطابقة للبحث «$searchQuery»."
                                else "مرحبًا بك في مساعد صلاتي الذكي (Hybrid AI)",
                                fontWeight = FontWeight.Bold,
                                color = NavyDeep
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "يعتمد المساعد أولاً على الذكاء السحابي المتقدم عبر خادمك الوسيط الآمن عند توفر الإنترنت، ويتحول تلقائياً إلى النموذج العصبي المحلي (MediaPipe LiteRT) أو المرجع الإسلامي الموثّق دون إنترنت، مع احترام المصادر الموثّقة وعدم اختراع الآيات أو الأحاديث.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.isUser
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isUser) 18.dp else 4.dp,
                                bottomEnd = if (isUser) 4.dp else 18.dp
                            ),
                            color = if (isUser) NavyDeep else Color.White,
                            tonalElevation = if (isUser) 0.dp else 1.dp,
                            modifier = Modifier.widthIn(max = 330.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    msg.text,
                                    color = if (isUser) Color.White else NavyDeep,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (!isUser && msg.sourceNote.isNotBlank()) {
                                    Text(
                                        msg.sourceNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary
                                    )
                                }
                                if (!isUser) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("SALATI AI", msg.text))
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, "نسخ", modifier = Modifier.size(16.dp), tint = EmeraldPrimary)
                                        }
                                        IconButton(
                                            onClick = {
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, msg.text)
                                                }
                                                context.startActivity(Intent.createChooser(share, "مشاركة إجابة صلاتي برو"))
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.Share, "مشاركة", modifier = Modifier.size(16.dp), tint = EmeraldPrimary)
                                        }
                                        IconButton(
                                            onClick = { tts.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, "salati_tts_${msg.id}") },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.VolumeUp, "قراءة صوتية", modifier = Modifier.size(16.dp), tint = EmeraldPrimary)
                                        }
                                        IconButton(
                                            onClick = { viewModel.regenerateLastAiMessage() },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.Refresh, "إعادة التوليد", modifier = Modifier.size(16.dp), tint = EmeraldPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Streaming Response Bubble
                if (streamingText != null) {
                    item(key = "streaming_bubble") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            tonalElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = EmeraldPrimary
                                    )
                                    Text(
                                        "جاري التوليد المباشر...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    streamingText.orEmpty().ifBlank { "..." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NavyDeep
                                )
                            }
                        }
                    }
                }

                // Verified Islamic Source Cards (when grounded local references were retrieved)
                if (lastRefs.isNotEmpty() && !isGenerating && searchQuery.isBlank() && allMessages.isNotEmpty()) {
                    item(key = "verified_refs") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = EmeraldPrimary.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Verified, null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                    Text(
                                        "المصادر الموثّقة المستند إليها (${lastRefs.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyDeep
                                    )
                                }
                                lastRefs.forEach { ref ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(ref.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                            Text(
                                                ref.content.take(220) + if (ref.content.length > 220) "..." else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = NavyDeep
                                            )
                                            Text(ref.source, style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Input Row + Voice + Send / Stop
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث الآن لمساعد صلاتي الذكي")
                        }
                        runCatching { voiceLauncher.launch(intent) }
                    }
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "إدخال صوتي", tint = EmeraldPrimary)
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("اسأل مساعد صلاتي الذكي...") },
                    shape = RoundedCornerShape(16.dp),
                    maxLines = 3
                )

                if (isGenerating) {
                    FilledTonalIconButton(
                        onClick = { viewModel.stopAiGeneration() },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = AlertRed.copy(alpha = 0.14f))
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "إيقاف التوليد", tint = AlertRed)
                    }
                } else {
                    FilledIconButton(
                        onClick = {
                            if (input.isNotBlank()) {
                                val q = input
                                input = ""
                                viewModel.sendAiMessage(q)
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = EmeraldPrimary)
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = "إرسال", tint = Color.White)
                    }
                }
            }
        }
    }

    // =========================================================================
    // 1. HYBRID AI & CLOUD PROXY SETTINGS DIALOG
    // =========================================================================
    if (showAiSettings) {
        AlertDialog(
            onDismissRequest = { showAiSettings = false },
            title = { Text("إعدادات الذكاء الهجين والسحابة", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("وضع التشغيل:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NavyDeep)
                    AiRoutingMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { routingModeDraft = mode }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = routingModeDraft == mode,
                                onClick = { routingModeDraft = mode }
                            )
                            Text(mode.arabicName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    HorizontalDivider()

                    Text("إعدادات الخادم الوسيط الآمن (Backend Proxy):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NavyDeep)
                    OutlinedTextField(
                        value = proxyUrlDraft,
                        onValueChange = { proxyUrlDraft = it },
                        label = { Text("رابط الخادم الوسيط (HTTPS)") },
                        placeholder = { Text("https://your-salati-proxy.example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = appTokenDraft,
                        onValueChange = { appTokenDraft = it },
                        label = { Text("رمز التطبيق (App Bearer Token)") },
                        placeholder = { Text("اختياري حسب إعداد الخادم") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("نموذج الذكاء السحابي:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NavyDeep)
                    availableCloudModels.forEach { (modelId, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedModelDraft = modelId }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedModelDraft == modelId,
                                onClick = { selectedModelDraft = modelId }
                            )
                            Text(label, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SoftGrayBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "إشعار الخصوصية والأمان: لا يحتوي التطبيق على أي مفتاح API مدمج. في الوضع السحابي، تُرسل الرسائل عبر HTTPS إلى الخادم الوسيط الذي تديره فقط. وللخصوصية الكاملة دون إرسال أي بيانات خارج الجهاز، اختر «الذكاء المحلي فقط».",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF475569),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateSettings {
                            it.copy(
                                aiRoutingMode = routingModeDraft,
                                cloudProxyUrl = proxyUrlDraft.trim(),
                                cloudAppToken = appTokenDraft.trim(),
                                cloudModelId = selectedModelDraft
                            )
                        }
                        showAiSettings = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("حفظ الإعدادات")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiSettings = false }) { Text("إلغاء") }
            }
        )
    }

    // =========================================================================
    // 2. ON-DEVICE NEURAL LLM MODEL MANAGER DIALOG (MediaPipe LiteRT .task)
    // =========================================================================
    if (showModelManager) {
        AlertDialog(
            onDismissRequest = { showModelManager = false },
            title = { Text("إدارة النموذج العصبي المحلي (.task)", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "الحالة: ${llmMetrics.status.name} • المحرك: ${llmMetrics.activeBackend}",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPrimary
                    )
                    if (modelState.installedModelFile != null) {
                        Text(
                            "الملف المثبّت: ${modelState.installedModelFile!!.name} (${"%.1f".format(modelState.installedFileSizeMb)} MB)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.loadInstalledLlm() },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                            ) { Text("تحميل للذاكرة") }
                            OutlinedButton(onClick = { viewModel.unloadLlm() }) { Text("تفريغ") }
                        }
                        TextButton(onClick = { viewModel.deleteOnDeviceModel() }) {
                            Text("حذف ملف النموذج", color = AlertRed)
                        }
                    } else {
                        Text(
                            "لا يوجد ملف نموذج .task مثبّت محلياً بعد. يُستخدم كبديل ذكي تلقائي عند انقطاع الإنترنت.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تفضيل تسريع GPU (مع بديل CPU)", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = settings.preferGpuForLlm,
                            onCheckedChange = { enabled -> viewModel.updateSettings { it.copy(preferGpuForLlm = enabled) } }
                        )
                    }

                    OutlinedButton(
                        onClick = { modelPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FileOpen, null)
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد ملف .task من الجهاز")
                    }

                    OutlinedTextField(
                        value = downloadUrlInput,
                        onValueChange = { downloadUrlInput = it },
                        label = { Text("رابط HTTPS مباشر لملف .task") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (modelState.isBusy) {
                        LinearProgressIndicator(
                            progress = { (modelState.downloadProgressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = EmeraldPrimary
                        )
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${modelState.downloadProgressPercent}%", style = MaterialTheme.typography.labelSmall)
                            TextButton(onClick = { viewModel.cancelModelDownload() }) {
                                Text("إلغاء التنزيل", color = AlertRed)
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                if (downloadUrlInput.startsWith("https://")) {
                                    viewModel.downloadOnDeviceModel(downloadUrlInput.trim(), "salati_local_model.task")
                                }
                            },
                            enabled = downloadUrlInput.startsWith("https://"),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyDeep)
                        ) {
                            Text("تنزيل النموذج والتحقق منه")
                        }
                    }

                    if (modelState.statusMessage.isNotBlank()) {
                        Text(modelState.statusMessage, style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModelManager = false }) { Text("إغلاق") }
            }
        )
    }

    // =========================================================================
    // 3. LOCAL PERSONALIZED MEMORY MANAGER DIALOG (Add, Edit, Delete, Clear)
    // =========================================================================
    if (showMemoryManager) {
        AlertDialog(
            onDismissRequest = {
                editingMemoryId = 0L
                memLabelInput = ""
                memValueInput = ""
                showMemoryManager = false
            },
            title = { Text("إدارة الذاكرة المحلية للمساعد", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("تفعيل الذاكرة الشخصية", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.aiMemoryEnabled,
                            onCheckedChange = { enabled -> viewModel.updateSettings { it.copy(aiMemoryEnabled = enabled) } }
                        )
                    }

                    OutlinedTextField(
                        value = memLabelInput,
                        onValueChange = { memLabelInput = it },
                        label = { Text("العنوان (مثال: هدف الحفظ، القارئ المفضل)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = memValueInput,
                        onValueChange = { memValueInput = it },
                        label = { Text("التفاصيل") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (editingMemoryId > 0L) {
                                    viewModel.updateAiMemory(editingMemoryId, memLabelInput, memValueInput)
                                } else {
                                    viewModel.saveAiMemory(memLabelInput, memValueInput)
                                }
                                editingMemoryId = 0L
                                memLabelInput = ""
                                memValueInput = ""
                            },
                            enabled = memLabelInput.isNotBlank() && memValueInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text(if (editingMemoryId > 0L) "حفظ التعديل" else "إضافة للذاكرة")
                        }
                        if (editingMemoryId > 0L) {
                            TextButton(onClick = {
                                editingMemoryId = 0L
                                memLabelInput = ""
                                memValueInput = ""
                            }) { Text("إلغاء التعديل") }
                        }
                    }

                    HorizontalDivider()

                    if (memories.isEmpty()) {
                        Text("لا توجد عناصر محفوظة في الذاكرة المحلية حالياً.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        memories.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftGrayBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = NavyDeep)
                                        Text(item.value, style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
                                    }
                                    IconButton(onClick = {
                                        editingMemoryId = item.id
                                        memLabelInput = item.label
                                        memValueInput = item.value
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "تعديل", tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { viewModel.deleteAiMemory(item) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = AlertRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        TextButton(onClick = { viewModel.clearAllAiMemories() }) {
                            Text("مسح الذاكرة بالكامل", color = AlertRed)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMemoryManager = false }) { Text("إغلاق") }
            }
        )
    }
}
