package com.salatipro.presentation.adhan

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salatipro.SalatiProApplication
import com.salatipro.core.audio.AdhanForegroundService
import com.salatipro.core.audio.AdhanPlaybackState
import com.salatipro.domain.model.AppSettings
import com.salatipro.presentation.theme.SalatiProTheme

class AdhanActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val app = applicationContext as? SalatiProApplication
        setContent {
            val settings by (app?.container?.settingsRepository?.settings
                ?: kotlinx.coroutines.flow.flowOf(AppSettings())).collectAsState(initial = AppSettings())

            SalatiProTheme(themeMode = settings.themeMode, language = settings.language) {
                AdhanOverlayScreen(
                    showMuezzin = settings.showMuezzinAnimation,
                    reducedMotion = settings.reducedMotion,
                    onStop = {
                        startService(Intent(this, AdhanForegroundService::class.java).apply {
                            action = AdhanForegroundService.ACTION_STOP
                        })
                        finish()
                    },
                    onToggleMute = {
                        startService(Intent(this, AdhanForegroundService::class.java).apply {
                            action = AdhanForegroundService.ACTION_TOGGLE_MUTE
                        })
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }
}

@Composable
private fun AdhanOverlayScreen(
    showMuezzin: Boolean,
    reducedMotion: Boolean,
    onStop: () -> Unit,
    onToggleMute: () -> Unit,
    onDismiss: () -> Unit
) {
    val liveState by AdhanPlaybackState.state.collectAsState()
    val isActiveAudio = liveState.isPlaying && !liveState.isMuted
    val animateNow = isActiveAudio && !reducedMotion

    val infinite = rememberInfiniteTransition(label = "muezzin_anim")
    val handLift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hands"
    )
    val waveExpand by infinite.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "wave"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF061528), Color(0xFF0B2340), Color(0xFF087F70))))
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 34.dp)) {
                Text("صلاتي برو — SALATI PRO", color = Color(0xFF12A58B), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (liveState.cityName.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(liveState.cityName, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.titleMedium)
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (showMuezzin) {
                    // Respectful 3D-Inspired Animated Muezzin Emblem with Raised Calling Hands & Sound Waves
                    Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val liftOffset = if (animateNow) handLift * 8f else 0f

                            // Subtle expanding sound-wave rings bound strictly to active audio
                            if (isActiveAudio) {
                                val r1 = 76f + (if (animateNow) waveExpand * 26f else 12f)
                                val r2 = 62f + (if (animateNow) waveExpand * 20f else 6f)
                                drawCircle(color = Color(0xFF12A58B).copy(alpha = if (animateNow) (1f - waveExpand) * 0.45f else 0.25f), radius = r1, center = c, style = Stroke(4f))
                                drawCircle(color = Color.White.copy(alpha = if (animateNow) (1f - waveExpand) * 0.35f else 0.2f), radius = r2, center = c, style = Stroke(3f))
                            }

                            // 3D Medallion Background
                            drawCircle(
                                brush = Brush.radialGradient(listOf(Color(0xFF143C66), Color(0xFF0B2340)), center = c, radius = 78f),
                                radius = 78f,
                                center = c
                            )
                            drawCircle(color = Color(0xFF12A58B), radius = 78f, center = c, style = Stroke(4f))

                            // Shoulders / Thobe (Crisp White + Emerald Collar)
                            drawRoundRect(
                                color = Color(0xFFF3F6FA),
                                topLeft = Offset(c.x - 42f, c.y + 24f),
                                size = Size(84f, 44f),
                                cornerRadius = CornerRadius(24f, 24f)
                            )
                            drawLine(
                                color = Color(0xFF087F70),
                                start = Offset(c.x, c.y + 26f),
                                end = Offset(c.x, c.y + 52f),
                                strokeWidth = 4f,
                                cap = StrokeCap.Round
                            )

                            // Head (3D shaded warm tone)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFF7D5B5), Color(0xFFE0B28A)),
                                    center = Offset(c.x - 8f, c.y - 16f),
                                    radius = 36f
                                ),
                                radius = 29f,
                                center = Offset(c.x, c.y - 8f)
                            )

                            // White Kufi / Taqiyah Cap with Emerald Trim
                            drawArc(
                                color = Color.White,
                                startAngle = 180f,
                                sweepAngle = 180f,
                                useCenter = true,
                                topLeft = Offset(c.x - 28f, c.y - 40f),
                                size = Size(56f, 36f)
                            )
                            drawLine(
                                color = Color(0xFF087F70),
                                start = Offset(c.x - 27f, c.y - 22f),
                                end = Offset(c.x + 27f, c.y - 22f),
                                strokeWidth = 4f
                            )

                            // Calm Expressive Eyes & Calling Expression
                            drawCircle(color = Color(0xFF0B2340), radius = 3.2f, center = Offset(c.x - 10f, c.y - 10f))
                            drawCircle(color = Color(0xFF0B2340), radius = 3.2f, center = Offset(c.x + 10f, c.y - 10f))
                            drawArc(
                                color = Color(0xFF0B2340),
                                startAngle = 15f,
                                sweepAngle = 150f,
                                useCenter = false,
                                topLeft = Offset(c.x - 9f, c.y - 3f),
                                size = Size(18f, if (animateNow) 10f + handLift * 3f else 10f),
                                style = Stroke(3f, cap = StrokeCap.Round)
                            )

                            // Animated Raised Hands Near Ears / Mouth (Calling Adhan Gesture)
                            drawCircle(color = Color(0xFFEBC29B), radius = 11f, center = Offset(c.x - 36f, c.y - 4f - liftOffset))
                            drawCircle(color = Color(0xFFEBC29B), radius = 11f, center = Offset(c.x + 36f, c.y - 4f - liftOffset))
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.size(136.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Mosque, contentDescription = null, tint = Color.White, modifier = Modifier.size(64.dp))
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    text = "حان الآن موعد صلاة ${liveState.prayerName.ifBlank { "الصلاة" }}",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                if (liveState.prayerTimeFormatted.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = liveState.prayerTimeFormatted,
                        color = Color(0xFF12A58B),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD83B45), contentColor = Color.White)
                ) {
                    Icon(Icons.Rounded.StopCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("إيقاف الأذان", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onToggleMute,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(if (liveState.isMuted) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text(if (liveState.isMuted) "إلغاء الكتم" else "كتم الصوت", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("إغلاق الشاشة", color = Color.White)
                    }
                }
            }
        }
    }
}
