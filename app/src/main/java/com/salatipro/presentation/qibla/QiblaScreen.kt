package com.salatipro.presentation.qibla

import android.Manifest
import android.graphics.Paint
import android.hardware.SensorManager
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salatipro.core.permissions.PermissionHelper
import com.salatipro.presentation.MainViewModel
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun arabicDirectionLabel(deg: Double): String {
    val d = ((deg % 360.0) + 360.0) % 360.0
    return when {
        d < 22.5 || d >= 337.5 -> "الشمال"
        d < 67.5 -> "الشمال الشرقي"
        d < 112.5 -> "الشرق"
        d < 157.5 -> "الجنوب الشرقي"
        d < 202.5 -> "الجنوب"
        d < 247.5 -> "الجنوب الغربي"
        d < 292.5 -> "الغرب"
        else -> "الشمال الغربي"
    }
}

@Composable
fun QiblaScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val reading by viewModel.compassReading.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val cities by viewModel.worldCities.collectAsState()
    val view = LocalView.current

    var showCalibrationDialog by remember { mutableStateOf(false) }
    var showCityDialog by remember { mutableStateOf(false) }
    var permissionNotice by remember { mutableStateOf<String?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            permissionNotice = null
            viewModel.detectCurrentLocation()
        } else {
            permissionNotice = "لم يتم منح إذن الموقع؛ يمكنك اختيار المدينة يدوياً."
        }
    }

    val requestGpsUpdate = {
        if (PermissionHelper.checkReadiness(context).hasLocationPermission) {
            viewModel.detectCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    val qiblaBearing = remember(settings.selectedCity) { viewModel.qiblaBearing() }
    val distanceKm = remember(settings.selectedCity) { viewModel.distanceToKaabaKm() }
    val relativeAngle = ((qiblaBearing - reading.trueAzimuthDegrees + 360.0) % 360.0).toFloat()
    val angularError = abs(((relativeAngle + 180f) % 360f) - 180f)
    val isAligned = reading.sensorAvailable && angularError <= 4f

    LaunchedEffect(isAligned) {
        if (isAligned && settings.vibrationEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    val animatedDial by animateFloatAsState(targetValue = -reading.trueAzimuthDegrees, animationSpec = tween(120), label = "dial")
    val animatedNeedle by animateFloatAsState(targetValue = relativeAngle, animationSpec = tween(120), label = "needle")

    val accuracyLabel = when (reading.accuracy) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "دقة المستشعر: عالية"
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "دقة المستشعر: متوسطة"
        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "دقة منخفضة — يُنصح بالمعايرة"
        else -> "المستشعر يحتاج معايرة"
    }

    val degPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            textSize = 20f
            color = android.graphics.Color.argb(210, 220, 232, 245)
            isFakeBoldText = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B2340))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header matching 1000089352.jpg
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Text("صلاتي برو", color = Color(0xFFA7F3E8), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("اتجاه القبلة", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = { showCityDialog = true },
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.1f)
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color(0xFF14B8A6), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(settings.selectedCity.arabicName, color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
                IconButton(onClick = requestGpsUpdate) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = "تحديث GPS", tint = Color(0xFF14B8A6))
                }
                IconButton(onClick = { showCalibrationDialog = true }) {
                    Icon(Icons.Rounded.Tune, contentDescription = "معايرة", tint = Color.White)
                }
            }
        }

        permissionNotice?.let {
            Text(it, color = Color(0xFFD83B45), style = MaterialTheme.typography.labelMedium)
        }

        if (reading.sensorAvailable && reading.hasMagneticInterference) {
            Spacer(Modifier.height(6.dp))
            Surface(
                onClick = { showCalibrationDialog = true },
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFD83B45).copy(alpha = 0.2f),
                border = BorderStroke(1.dp, Color(0xFFD83B45))
            ) {
                Text(
                    "تنبيه تداخل مغناطيسي (${reading.magneticFieldMicroTesla.roundToInt()} µT) — اضغط للمعايرة",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        if (!reading.sensorAvailable) {
            Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.08f)) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, tint = Color(0xFF14B8A6), modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("مستشعر البوصلة غير متوفر في هذا الجهاز", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("زاوية القبلة المحسوبة: ${qiblaBearing.roundToInt()}° (${arabicDirectionLabel(qiblaBearing)})", color = Color(0xFFA7B8CC))
                }
            }
        } else {
            val tiltX = (reading.pitchDegrees * 0.35f).coerceIn(-16f, 16f)
            val tiltY = (-reading.rollDegrees * 0.35f).coerceIn(-16f, 16f)

            Box(
                modifier = Modifier
                    .size(306.dp)
                    .graphicsLayer {
                        rotationX = tiltX
                        rotationY = tiltY
                        cameraDistance = 16f * density
                        shadowElevation = 22f
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f - 12f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    // Outer Deep Metallic Navy 3D Ring
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF1A3E68), Color(0xFF0B2340), Color(0xFF051120)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        ),
                        radius = radius,
                        center = center
                    )
                    drawCircle(
                        color = if (isAligned) Color(0xFF087F70) else Color(0xFF284F78),
                        radius = radius,
                        center = center,
                        style = Stroke(width = if (isAligned) 6f else 3f)
                    )

                    // Rotating Degree Ring (0..330 step 30 + fine ticks)
                    rotate(degrees = animatedDial, pivot = center) {
                        for (deg in 0 until 360 step 5) {
                            val rad = Math.toRadians(deg.toDouble() - 90.0)
                            val isMajor = deg % 30 == 0
                            val startR = radius - 34f
                            val endR = startR - (if (isMajor) 14f else 7f)
                            drawLine(
                                color = if (deg == 0) Color(0xFFD83B45) else Color.White.copy(alpha = if (isMajor) 0.85f else 0.3f),
                                start = Offset(center.x + (startR * cos(rad)).toFloat(), center.y + (startR * sin(rad)).toFloat()),
                                end = Offset(center.x + (endR * cos(rad)).toFloat(), center.y + (endR * sin(rad)).toFloat()),
                                strokeWidth = if (isMajor) 3.5f else 1.5f
                            )
                            if (isMajor) {
                                val lr = radius - 17f
                                val lx = center.x + (lr * cos(rad)).toFloat()
                                val ly = center.y + (lr * sin(rad)).toFloat() + 7f
                                drawContext.canvas.nativeCanvas.drawText("$deg", lx, ly, degPaint)
                            }
                        }
                    }

                    // Inner Recessed 3D Metallic Bezel
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF15385E), Color(0xFF081B33)),
                            center = center,
                            radius = radius - 52f
                        ),
                        radius = radius - 52f,
                        center = center
                    )
                    drawCircle(
                        color = Color(0xFF087F70).copy(alpha = 0.65f),
                        radius = radius - 52f,
                        center = center,
                        style = Stroke(width = 8f)
                    )

                    // 3D Faceted Emerald Qibla Needle (Matches 1000089352.jpg)
                    rotate(degrees = animatedNeedle, pivot = center) {
                        val tipY = center.y - radius + 68f
                        val tailY = center.y + radius - 115f
                        val leftWing = Path().apply {
                            moveTo(center.x, tipY)
                            lineTo(center.x - 18f, center.y)
                            lineTo(center.x, tailY)
                            close()
                        }
                        val rightWing = Path().apply {
                            moveTo(center.x, tipY)
                            lineTo(center.x + 18f, center.y)
                            lineTo(center.x, tailY)
                            close()
                        }
                        drawPath(leftWing, color = Color(0xFF087F70))
                        drawPath(rightWing, color = Color(0xFF14B8A6))
                    }

                    // Center Pivot Cap
                    drawCircle(color = Color(0xFF0B2340), radius = 14f, center = center)
                    drawCircle(color = Color(0xFF087F70), radius = 14f, center = center, style = Stroke(3f))

                    // Top Crown Kaaba Emblem Anchor
                    drawCircle(color = Color(0xFF0B2340), radius = 18f, center = Offset(center.x, center.y - radius))
                    drawCircle(color = Color(0xFF087F70), radius = 18f, center = Offset(center.x, center.y - radius), style = Stroke(3f))
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(center.x - 7f, center.y - radius - 7f),
                        size = Size(14f, 14f),
                        style = Stroke(2.5f)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "${qiblaBearing.roundToInt()}°",
                color = Color.White,
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = arabicDirectionLabel(qiblaBearing),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "المسافة إلى الكعبة: ${distanceKm.roundToInt()} كم • اتجاهك: ${reading.trueAzimuthDegrees.roundToInt()}°",
                color = Color(0xFFA7B8CC),
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF087F70).copy(alpha = 0.25f),
                border = BorderStroke(1.dp, Color(0xFF087F70))
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF14B8A6), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isAligned) "متطابق مع اتجاه الكعبة" else accuracyLabel, color = Color(0xFFA7F3E8), fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.08f)) {
                Text(
                    text = if (!reading.isPhoneFlat) "أبقِ الهاتف مستوياً أفقياً لأعلى دقة"
                    else "قم بتدوير الهاتف حتى يتطابق السهم مع الكعبة",
                    color = Color(0xFFD5E1ED),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                )
            }
        }
    }

    if (showCalibrationDialog) {
        AlertDialog(
            onDismissRequest = { showCalibrationDialog = false },
            title = { Text("معايرة البوصلة (حركة رقم 8)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("∞", fontSize = 44.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary)
                    Text("1. أمسك الهاتف أفقياً بعيداً عن المعادن والأغطية المغناطيسية.")
                    Text("2. حرّك الهاتف على شكل رقم (8) ببطء لمدة 5–10 ثوانٍ.")
                    Text("3. المعدل المغناطيسي الطبيعي للأرض بين 25 و 65 µT.")
                }
            },
            confirmButton = { TextButton(onClick = { showCalibrationDialog = false }) { Text("تم") } }
        )
    }

    if (showCityDialog) {
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text("اختيار المدينة يدوياً") },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(cities) { city ->
                        TextButton(
                            onClick = {
                                viewModel.selectManualCity(city)
                                showCityDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("${city.arabicName} — ${city.countryArabic}", modifier = Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCityDialog = false }) { Text("إغلاق") } }
        )
    }
}
