package com.example.liquidsurf.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Where a pop-up opened from a bar button goes: from the button, towards the larger free side. A button in the top
 * half (the address bar on top) opens it downward from below the button; one at the bottom, upward from above it.
 * Its side follows the button too (left-hand button: the card's left edge under it; right-hand: its right edge).
 */
data class PopPlacement(
    /** Opens downward (true) from [y] = the card's top, or upward from [y] = the card's bottom. */
    val down: Boolean,
    /** Pinned at its left edge ([x] = the card's left) or its right edge ([x] = the card's right). */
    val fromLeft: Boolean,
    val x: Float,
    val y: Float,
    /** The room the card has in its direction (cap its height to this). */
    val room: Float,
) {
    /** The card's growth origin, for the scale-in (0..1 each way). */
    val originX: Float get() = if (fromLeft) 0f else 1f
    val originY: Float get() = if (down) 0f else 1f

    companion object {
        /**
         * [anchor] the button's bounds in the screen, [w] x [h] the screen, [top] / [bottom] the system bars, [gap]
         * the space between button and card, [margin] the least space to the screen edge. All in pixels.
         */
        fun of(anchor: Rect, w: Float, h: Float, top: Float, bottom: Float, gap: Float, margin: Float): PopPlacement {
            // No known button (never measured): the bottom-right corner, where the toolbar's ••• is by default.
            if (anchor.isEmpty || anchor.width <= 0f) return PopPlacement(false, false, w - margin, h - bottom - margin, (h - bottom - top - margin * 2).coerceAtLeast(0f))
            val down = anchor.center.y < h / 2f
            val fromLeft = anchor.center.x < w / 2f
            val x = if (fromLeft) anchor.left.coerceIn(margin, w - margin) else anchor.right.coerceIn(margin, w - margin)
            val y = if (down) (anchor.bottom + gap).coerceAtLeast(top + margin) else (anchor.top - gap).coerceAtMost(h - bottom - margin)
            val room = if (down) h - bottom - margin - y else y - top - margin
            return PopPlacement(down, fromLeft, x, y, room.coerceAtLeast(0f))
        }
    }
}

/** The bar button a pop-up was last opened from (its bounds when tapped). */
object PopAnchors {
    var menu by mutableStateOf(Rect.Zero)
}

/** Keeps a button's bounds, to hand to [PopAnchors] when it is tapped. */
internal fun Modifier.anchorBounds(into: Array<Rect>): Modifier = onGloballyPositioned { into[0] = it.boundsInRoot() }
