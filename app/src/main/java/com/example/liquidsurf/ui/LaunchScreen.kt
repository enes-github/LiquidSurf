package com.example.liquidsurf.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidsurf.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** What the launch screen waits for. */
object Startup {
    /** True once the launch screen has drawn: the system splash may hand over to it. */
    @Volatile var overlayDrawn = false
    /** True once the browser UI is on screen behind the launch screen. */
    @Volatile var browserReady = false
    /** True once the launch screen has left (also when it never showed). */
    @Volatile var splashGone = false
}

/**
 * The launch screen: the app icon with a soft line tracing its outline while the browser comes up. When
 * ready, the icon drifts toward you and the app fades in behind it. Never waits more than a moment; a tap skips.
 */
@Composable
fun LaunchOverlay(onFinished: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val bg = if (dark) Color(0xFF000000) else Color(0xFFF3F8FF)
    val line = if (dark) Color(0xFF62CBFF) else Color(0xFF1796F6)
    var progress by remember { mutableFloatStateOf(0f) }
    val shown = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    val trace = remember { Animatable(0f) }
    var skip by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { shown.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
    LaunchedEffect(Unit) { Startup.overlayDrawn = true }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        // Steps: the UI is composed (60%), a minimum beat so the animation reads (100%). Never longer than 2.5 s.
        withTimeoutOrNull(2_500) {
            while (!Startup.browserReady && !skip) delay(30)
            progress = 0.6f
            while (System.currentTimeMillis() - start < 850 && !skip) delay(30)
        }
        progress = 1f
        trace.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        exit.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        Startup.splashGone = true
        onFinished()
    }
    // Between steps the line keeps creeping forward a little, so it never looks frozen.
    LaunchedEffect(progress) {
        if (progress >= 1f) return@LaunchedEffect
        trace.animateTo(progress, tween(500, easing = FastOutSlowInEasing))
        while (trace.value < progress + 0.1f) trace.animateTo(trace.value + 0.015f, tween(400, easing = LinearEasing))
    }
    val glow = rememberInfiniteTransition(label = "glow")
    val pulse by glow.animateFloat(0.92f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = 1f - exit.value }
            .background(bg)
            .pointerInput(Unit) { detectTapGestures { skip = true } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(132.dp)
                    .graphicsLayer {
                        val pop = 0.82f + 0.18f * shown.value
                        val zoom = 1f + exit.value * 2.2f
                        val breathe = if (progress < 1f) pulse else 1f
                        scaleX = pop * zoom * (0.97f + 0.03f * breathe)
                        scaleY = pop * zoom * (0.97f + 0.03f * breathe)
                        alpha = shown.value.coerceIn(0f, 1f)
                    }
                    .drawBehind {
                        val inset = -9.dp.toPx()
                        val path = Path().apply {
                            addRoundRect(RoundRect(inset, inset, size.width - inset, size.height - inset, CornerRadius(34.dp.toPx())))
                        }
                        val length = PathMeasure().apply { setPath(path, false) }.length.coerceAtLeast(1f)
                        val done = length * trace.value.coerceIn(0f, 1f)
                        val reveal = PathEffect.dashPathEffect(floatArrayOf(done.coerceAtLeast(0.01f), length * 2), 0f)
                        val w = 3.dp.toPx()
                        drawPath(path, line.copy(alpha = 0.12f), style = Stroke(w))                       // faint track
                        if (done > 1f) {
                            drawPath(path, line.copy(alpha = 0.28f * pulse), style = Stroke(w * 4, cap = StrokeCap.Round, pathEffect = reveal))
                            drawPath(path, Brush.linearGradient(listOf(line.copy(alpha = 0.7f), line), Offset.Zero, Offset(size.width, size.height)),
                                style = Stroke(w, cap = StrokeCap.Round, pathEffect = reveal))
                        }
                    },
            ) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(30.dp))) {
                    Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f })
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f })
                }
            }
            Spacer(Modifier.height(30.dp))
            androidx.compose.material3.Text(
                "LiquidSurf",
                fontSize = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp,
                color = (if (dark) Color.White else Color(0xFF2B3A47)).copy(alpha = 0.6f * shown.value * (1f - exit.value)),
            )
        }
    }
}
