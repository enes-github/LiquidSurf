package com.example.liquidsurf.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException

/**
 * Android's predictive back gesture for a full-screen layer (Settings, Library, Tabs…): while the user
 * drags in from the edge, the returned progress runs 0 → 1 so the screen can shrink and slide to show
 * what's behind. Letting go past the threshold calls [onBack]; letting go early cancels and it springs back.
 *
 * If [onBack] leaves the layer on screen (e.g. it only went up one Settings page) the screen eases back to
 * full size; if the layer is leaving, it keeps its shrunken look while it animates out (no snap back).
 */
@Composable
fun PredictiveBack(enabled: Boolean, onBack: () -> Unit): State<Float> {
    val progress = remember { mutableFloatStateOf(0f) }
    val current = rememberUpdatedState(onBack)
    val stillEnabled = rememberUpdatedState(enabled)
    PredictiveBackHandler(enabled = enabled) { events ->
        var committed = false
        try {
            events.collect { progress.floatValue = it.progress }
            committed = true
            current.value()
            runCatching { withFrameNanos { } }          // let the state change land
            if (stillEnabled.value) {
                animate(progress.floatValue, 0f, animationSpec = tween(220)) { v, _ -> progress.floatValue = v }
            }
        } catch (e: CancellationException) {
            if (!committed) progress.floatValue = 0f    // cancelled by the user: spring back
            throw e
        }
    }
    // Once the layer has really left, return to normal so it's ready next time.
    LaunchedEffect(enabled) { if (!enabled) { delay(450); progress.floatValue = 0f } }
    return progress
}

/** The look of a screen being swiped back: it shrinks, rounds off, slides a little and dims. */
fun Modifier.predictiveBackLook(progress: () -> Float): Modifier = graphicsLayer {
    val p = progress()
    if (p > 0.001f) {
        val s = 1f - 0.12f * p
        scaleX = s; scaleY = s
        translationX = 28.dp.toPx() * p
        alpha = 1f - 0.2f * p
        shape = RoundedCornerShape((36f * p).dp)
        clip = true
    }
}
