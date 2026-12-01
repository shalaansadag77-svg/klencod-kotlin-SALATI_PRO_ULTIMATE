package com.salatipro.presentation.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1200L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B2340)),
        contentAlignment = Alignment.Center
    ) {
        // Subtle geometric corner pattern
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 1.5f)
            val patColor = Color.White.copy(alpha = 0.05f)
            for (r in listOf(90f, 150f, 220f)) {
                drawCircle(color = patColor, radius = r, center = Offset(0f, 0f), style = stroke)
                drawCircle(color = patColor, radius = r, center = Offset(size.width, size.height), style = stroke)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // 8-Point Islamic Geometric Star Emblem (#FFFFFF + #087F70)
            Canvas(modifier = Modifier.size(116.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val sq = size.minDimension * 0.62f
                val tl = Offset(c.x - sq / 2f, c.y - sq / 2f)
                drawRect(color = Color(0xFF087F70), topLeft = tl, size = Size(sq, sq))
                drawRect(color = Color.White, topLeft = tl, size = Size(sq, sq), style = Stroke(width = 7f))
                rotate(45f, pivot = c) {
                    drawRect(color = Color(0xFF087F70), topLeft = tl, size = Size(sq, sq))
                    drawRect(color = Color.White, topLeft = tl, size = Size(sq, sq), style = Stroke(width = 7f))
                }
                val inner = sq * 0.5f
                val itl = Offset(c.x - inner / 2f, c.y - inner / 2f)
                drawRect(color = Color(0xFF0B2340), topLeft = itl, size = Size(inner, inner))
                drawRect(color = Color.White, topLeft = itl, size = Size(inner, inner), style = Stroke(width = 4f))
                rotate(45f, pivot = c) {
                    drawRect(color = Color(0xFF0B2340), topLeft = itl, size = Size(inner, inner))
                    drawRect(color = Color.White, topLeft = itl, size = Size(inner, inner), style = Stroke(width = 4f))
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = "صلاتي برو",
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "SALATI PRO",
                color = Color(0xFF087F70),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
        }

        CircularProgressIndicator(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
                .size(28.dp),
            color = Color(0xFF087F70),
            strokeWidth = 3.dp
        )
    }
}
