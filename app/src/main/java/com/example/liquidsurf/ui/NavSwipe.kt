package com.example.liquidsurf.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.web.NavPlan
import com.example.liquidsurf.web.NavTarget
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * The back / forward swipe: the page slides with the finger over a picture of the page it goes to (taken when you
 * left it), or the page ahead slides in over it. Released far enough, it lands on the real page with that picture
 * laid over it until the page has drawn, so nothing jumps; let go early and it springs back.
 */
class NavSwipeState {
    /** 0 = at rest, 1 = all the way across. */
    val progress = Animatable(0f)
    /** The page ahead slides in from the right (forward) instead of this one sliding away (back). */
    var forward by mutableStateOf(false)
    /** The picture of the page it goes to; null shows the theme's background. */
    var shot by mutableStateOf<ImageBitmap?>(null)
    /** Drawn while a swipe is under way or landing. */
    var active by mutableStateOf(false)
    /** The picture laid over the real page after landing, fading once the page has drawn. */
    val cover = Animatable(0f)

    /** How far the live page is moved, for its graphics layer. */
    fun pageShift(width: Float): Float = navPageShift(progress.value, forward, active, width)
}

/** The live page's sideways shift: with the finger going back; a little the other way under a page coming in. */
fun navPageShift(progress: Float, forward: Boolean, active: Boolean, width: Float): Float {
    if (!active) return 0f
    val p = progress.coerceIn(0f, 1f)
    return if (forward) -0.25f * width * p else width * p
}

/** The picture's shift: under a page going back it starts a little to the left; a page ahead comes in from the right. */
fun navShotShift(progress: Float, forward: Boolean, width: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return if (forward) width * (1f - p) else -0.25f * width * (1f - p)
}

/**
 * Android's back gesture (predictive back on Android 14+, a plain Back press on older phones and the 3-button bar)
 * as a page swipe. [plan] says where it goes, from the edge it started at; [perform] goes there; [awaitDrawn] waits
 * for the real page to be on screen.
 */
@Composable
fun NavSwipeHandler(
    state: NavSwipeState,
    enabled: Boolean,
    plan: (fromRight: Boolean) -> NavTarget,
    shotOf: (NavTarget) -> ImageBitmap?,
    perform: (NavTarget) -> Unit,
    awaitDrawn: suspend () -> Unit,
    /** Whether the tab is really on [NavTarget] yet (the picture stays until it is, and then until it has drawn). */
    arrived: (NavTarget) -> Boolean = { true },
    /** After the first paint: until the page holds still (a couple of frames, its height no longer changing). */
    settle: suspend () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val planNow = rememberUpdatedState(plan)
    val shotNow = rememberUpdatedState(shotOf)
    val doIt = rememberUpdatedState(perform)
    val drawn = rememberUpdatedState(awaitDrawn)
    val there = rememberUpdatedState(arrived)
    val still = rememberUpdatedState(settle)
    val landing = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    PredictiveBackHandler(enabled = enabled) { events ->
        // A new swipe while the last one is still landing: that one is finished at once.
        landing[0]?.cancel()
        state.cover.snapTo(0f)
        var target: NavTarget? = null
        var committed = false
        var navigated = false
        fun begin(fromRight: Boolean) {
            val t = planNow.value(fromRight)
            target = t
            state.forward = t is NavTarget.Page && t.forward
            state.shot = shotNow.value(t)
            state.active = t != NavTarget.Leave
        }
        try {
            events.collect { e ->
                if (target == null) begin(e.swipeEdge == BackEventCompat.EDGE_RIGHT)
                if (state.active) state.progress.snapTo(NavPlan.follow(e.progress))
            }
            if (target == null) begin(false)          // a Back press (no gesture): the same, without the drag
            committed = true
            val t = target!!
            if (t == NavTarget.Leave) { doIt.value(t); navigated = true; return@PredictiveBackHandler }
            state.progress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 380f))
            // Landed: the picture covers the page while the real one loads under it.
            state.cover.snapTo(1f)
            state.progress.snapTo(0f)
            doIt.value(t); navigated = true
            landing[0] = scope.launch {
                try {
                    // At most a moment: a page that never reports itself drawn doesn't keep the picture up.
                    // Never more than 1.5 s, whatever the page does (a slow site, a redirect, a page from the cache).
                    kotlinx.coroutines.withTimeoutOrNull(1500) {
                        while (!there.value(t)) kotlinx.coroutines.delay(16)
                        drawn.value()
                        still.value()
                    }
                    state.cover.animateTo(0f, tween(180))
                } finally {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { state.cover.snapTo(0f) }
                    state.active = false
                }
            }
        } catch (e: CancellationException) {
            val t = target
            if (committed && !navigated && t != null) {
                // Cut short after it was let go (another swipe): it still goes there, at once.
                doIt.value(t)
                scope.launch { state.progress.snapTo(0f); state.cover.snapTo(0f); state.active = false }
            } else if (!committed) {
                scope.launch {
                    state.progress.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = 500f))
                    state.active = false
                }
            }
            throw e
        }
    }
}

/** Under the live page: the picture of the page Back goes to. */
@Composable
fun NavSwipeUnder(state: NavSwipeState, top: Dp, background: Color) {
    if (!state.active || state.forward || state.cover.value > 0f) return
    Box(Modifier.fillMaxSize().background(background)) {
        NavShot(state.shot, top, Modifier.graphicsLayer { translationX = navShotShift(state.progress.value, false, size.width) })
        // The page underneath is a little darker until the one on top is out of the way.
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.18f * (1f - state.progress.value) }.background(Color.Black))
    }
}

/** Over the live page: the page ahead sliding in (forward), and the picture covering a page that has just landed. */
@Composable
fun NavSwipeOver(state: NavSwipeState, top: Dp, background: Color) {
    if (!state.active) return
    val cover = state.cover.value
    if (cover > 0f) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = state.cover.value }.background(background)) { NavShot(state.shot, top, Modifier) }
        return
    }
    if (!state.forward) return
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            translationX = navShotShift(state.progress.value, true, size.width)
            shadowElevation = 24.dp.toPx(); shape = RectangleShape
        }.background(background),
    ) { NavShot(state.shot, top, Modifier) }
}

@Composable
private fun NavShot(shot: ImageBitmap?, top: Dp, modifier: Modifier) {
    if (shot == null) return
    // Its own pixel size when it was taken at this width (1:1); otherwise scaled by width, never stretched, cut at the bottom.
    Image(shot, null, contentScale = ContentScale.FillWidth, alignment = Alignment.TopCenter, filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
        modifier = modifier.fillMaxSize().padding(top = top))
}
