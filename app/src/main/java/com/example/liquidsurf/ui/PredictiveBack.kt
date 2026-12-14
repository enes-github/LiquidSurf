package com.example.liquidsurf.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Set for the one frame in which a back swipe swaps a page itself, so no second page animation plays. */
object BackSwipe { var swapping = false }

/**
 * Android's predictive back, as a page pop: the screen follows the finger sideways with the real previous
 * screen underneath. On release it finishes sliding off *before* [onBack] changes anything, so there is
 * never a frame of the wrong thing. [stays] says the layer remains after [onBack] (it only went up a page).
 */
@Composable
fun PredictiveBack(enabled: Boolean, stays: () -> Boolean = { false }, onBack: () -> Unit): State<Float> {
    val progress = remember { mutableFloatStateOf(0f) }
    val back = rememberUpdatedState(onBack)
    val remains = rememberUpdatedState(stays)
    // A cancelled swipe slides back home; the handler's own job is cancelled then, so it runs here.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val returning = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    PredictiveBackHandler(enabled = enabled) { events ->
        var committed = false
        returning[0]?.cancel()               // a new swipe takes the page from wherever it is
        try {
            // The finger drags the page up to most of the way; the rest happens on release.
            events.collect { progress.floatValue = it.progress * 0.85f }
            committed = true
            animate(progress.floatValue, 1f, animationSpec = tween(180, easing = FastOutSlowInEasing)) { v, _ -> progress.floatValue = v }
            if (remains.value()) {
                BackSwipe.swapping = true
                back.value()
                progress.floatValue = 0f          // same frame as the swap
                withFrameNanos { }
                withFrameNanos { }
                BackSwipe.swapping = false
            } else {
                back.value()                      // stays off-screen while the layer is removed
            }
        } catch (e: CancellationException) {
            BackSwipe.swapping = false
            if (!committed) {
                val from = progress.floatValue
                returning[0] = scope.launch {
                    animate(from, 0f, animationSpec = tween(180, easing = FastOutSlowInEasing)) { v, _ -> progress.floatValue = v }
                }
            }
            throw e
        }
    }
    LaunchedEffect(enabled) {
        if (enabled) progress.floatValue = 0f else { delay(450); progress.floatValue = 0f }
    }
    return progress
}

/** The page being swiped away: it slides with the finger, casting a soft shadow on what's underneath. */
fun Modifier.predictiveBackLook(progress: () -> Float): Modifier = graphicsLayer {
    val p = progress()
    if (p > 0.001f) {
        translationX = size.width * p
        shadowElevation = 24.dp.toPx()
        shape = RectangleShape
    }
}
