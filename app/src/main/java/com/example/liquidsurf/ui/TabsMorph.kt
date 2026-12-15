package com.example.liquidsurf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/*
 * The page becoming its card in the tab view and back: the swipe up on the bar, the Tabs button, and picking a card.
 * The tab view is there from the first pixel (fading in behind); the page's picture travels between where the page is
 * and where its card is, with size, place and corners following the finger, and hands over to the card at the end.
 */

/** [a] to [b] by [t] (not clamped: a spring's overshoot carries on a little past the card and comes back). */
fun lerpRect(a: Rect, b: Rect, t: Float): Rect = Rect(
    a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t,
    a.right + (b.right - a.right) * t, a.bottom + (b.bottom - a.bottom) * t,
)

/** Corners: square as the page, the card's own radius at the card. */
fun morphCorner(t: Float, card: Float): Float = card * t.coerceIn(0f, 1f)

/** The tab view comes in quicker than the page shrinks, so the page beneath is soon covered. */
fun switcherAlpha(v: Float): Float = (v * 2.2f).coerceIn(0f, 1f)

/** And settles from slightly larger to its own size. */
fun switcherScale(v: Float): Float = 1.04f - 0.04f * v.coerceIn(0f, 1f)

/** A point of the tab view (laid out unscaled) where it is drawn at [scale] around its centre [c]. */
fun scaledAbout(r: Rect, c: Offset, scale: Float): Rect = Rect(
    c.x + (r.left - c.x) * scale, c.y + (r.top - c.y) * scale, c.x + (r.right - c.x) * scale, c.y + (r.bottom - c.y) * scale,
)

/** Where the page goes when its card can't be found (in a group, off the list): a card-sized spot in the middle. */
/** A reported place, if it is a real one (an empty rect means "not laid out / not shown"). */
fun flightSpot(r: Rect?): Rect? = r?.takeIf { !it.isEmpty && it.width > 1f && it.height > 1f }

/** The flying picture's opacity: full with a known place; without one, fading out over the second half of the flight. */
fun flightAlpha(known: Boolean, progress: Float): Float =
    if (known) 1f else (1f - ((progress.coerceIn(0f, 1f) - 0.5f) * 2f).coerceIn(0f, 1f))

fun fallbackCard(screen: Size, aspect: Float = 0.74f): Rect {
    val w = screen.width * 0.44f
    val h = w / aspect
    return Rect(Offset((screen.width - w) / 2f, (screen.height - h) / 2f), Size(w, h))
}

/** The page's picture: full width at the top of the page area, as tall as its own proportions make it. */
fun pageRect(width: Float, top: Float, bottom: Float): Rect = Rect(0f, top, width, bottom.coerceAtLeast(top + 1f))

/**
 * Draws [shot] into the travelling rectangle the way the card does (full width, from the top, cut at the bottom),
 * so it lines up with the page at 0 and with the card's picture at 1.
 */
@Composable
fun TabMorphLayer(
    shot: ImageBitmap?, from: Rect, to: Rect, t: Float, cardCorner: Float, fill: Color, modifier: Modifier = Modifier,
    /** The current card's ring: drawn on the flying picture, fading in with the flight, so it never blinks. */
    ring: Color = Color.Transparent, ringWidth: Float = 0f,
) {
    Canvas(modifier.fillMaxSize()) {
        val r = lerpRect(from, to, t)
        if (r.width <= 1f || r.height <= 1f) return@Canvas
        val corner = morphCorner(t, cardCorner)
        val path = Path().apply { addRoundRect(RoundRect(r, CornerRadius(corner, corner))) }
        clipPath(path) {
            drawRect(fill, r.topLeft, r.size)
            if (shot != null && shot.width > 0) {
                val k = r.width / shot.width
                val srcH = (r.height / k).coerceAtMost(shot.height.toFloat()).toInt().coerceAtLeast(1)
                drawImage(
                    shot, srcOffset = IntOffset.Zero, srcSize = IntSize(shot.width, srcH),
                    dstOffset = IntOffset(r.left.toInt(), r.top.toInt()),
                    dstSize = IntSize(r.width.toInt().coerceAtLeast(1), (srcH * k).toInt().coerceAtLeast(1)),
                )
            }
        }
        val a = morphRingAlpha(t)
        if (ringWidth > 0f && a > 0f && ring.alpha > 0f) {
            val h = ringWidth / 2f
            drawRoundRect(
                ring.copy(alpha = ring.alpha * a), topLeft = androidx.compose.ui.geometry.Offset(r.left + h, r.top + h),
                size = androidx.compose.ui.geometry.Size(r.width - ringWidth, r.height - ringWidth),
                cornerRadius = CornerRadius((corner - h).coerceAtLeast(0f)), style = androidx.compose.ui.graphics.drawscope.Stroke(ringWidth),
            )
        }
    }
}

/** The ring fades in over the last part of the flight into the card (and out the same way back), smoothly. */
fun morphRingAlpha(t: Float): Float {
    val x = ((t - 0.35f) / 0.65f).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}
