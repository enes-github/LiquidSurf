package com.example.liquidsurf.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** Standard horizontal margin, the same as iOS's readable content inset. */
val Gutter = 20.dp

/** True when the screen is wider than tall. */
/**
 * The last non-null [value]. Content inside an AnimatedVisibility whose condition is that same value turning
 * null shows what it showed until its exit animation ends, instead of vanishing on the first frame.
 */
@Composable
internal fun <T : Any> latestNonNull(value: T?): T? {
    val held = remember { arrayOfNulls<Any>(1) }
    if (value != null) held[0] = value
    @Suppress("UNCHECKED_CAST")
    return held[0] as T?
}

/** While [block], taps don't reach what is inside (something fading away shouldn't act a second time). */
internal fun Modifier.blockTouches(block: Boolean): Modifier = if (!block) this else pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

@Composable
fun isLandscape(): Boolean {
    val config = LocalConfiguration.current
    return config.screenWidthDp > config.screenHeightDp
}

/** True on tablets: the shortest screen edge is at least 600dp. */
@Composable
fun isTablet(): Boolean {
    val config = LocalConfiguration.current
    return config.smallestScreenWidthDp >= 600
}

/** Press-to-shrink feedback instead of Material ripples, like UIKit buttons. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bounceClick(
    pressedScale: Float = 0.96f,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) pressedScale else 1f, label = "press")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

/**
 * Fades the ends of a sideways-scrolling row where there is more to see (the start once scrolled, the end until the
 * last item), a hint that it scrolls. Drawn once into the row's own layer; nothing is drawn when nothing is hidden.
 */
fun Modifier.edgeFade(state: androidx.compose.foundation.lazy.LazyListState, fade: androidx.compose.ui.unit.Dp = 28.dp): Modifier =
    edgeFade({ state.canScrollBackward }, { state.canScrollForward }, fade)

/** [edgeFade] for a row scrolled with a [androidx.compose.foundation.ScrollState]. */
fun Modifier.edgeFade(state: androidx.compose.foundation.ScrollState, fade: androidx.compose.ui.unit.Dp = 28.dp): Modifier =
    edgeFade({ state.canScrollBackward }, { state.canScrollForward }, fade)

fun Modifier.edgeFade(back: () -> Boolean, forward: () -> Boolean, fade: androidx.compose.ui.unit.Dp = 28.dp): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val f = fade.toPx().coerceAtMost(size.width / 3f)
        if (back()) drawRect(
            androidx.compose.ui.graphics.Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = 0f, endX = f),
            size = androidx.compose.ui.geometry.Size(f, size.height), blendMode = androidx.compose.ui.graphics.BlendMode.DstOut,
        )
        if (forward()) drawRect(
            androidx.compose.ui.graphics.Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = size.width - f, endX = size.width),
            topLeft = androidx.compose.ui.geometry.Offset(size.width - f, 0f),
            size = androidx.compose.ui.geometry.Size(f, size.height), blendMode = androidx.compose.ui.graphics.BlendMode.DstOut,
        )
    }

/** A sideways-scrolling row whose ends fade where there is more (see [edgeFade]). */
@androidx.compose.runtime.Composable
fun Modifier.edgeFadeScroll(): Modifier {
    val state = androidx.compose.foundation.rememberScrollState()
    return this.edgeFade(state).horizontalScroll(state)
}

