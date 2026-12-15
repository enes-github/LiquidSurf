package com.example.liquidsurf.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.theme.AppTheme

/** One gesture the app has that isn't obvious: a looping demo, a title and a sentence. */
class GestureTip(val kind: Int, val title: String, val text: String)

val GestureTips = listOf(
    GestureTip(0, "Swipe the address bar", "Slide the address bar left or right to flip between your tabs. A quick flick is enough — the page follows your finger."),
    GestureTip(1, "Pull up the news", "On the Start Page, pull the news feed up from the bottom. It resists a slow pull and gives way to a fast one. Drag its header to move it exactly with your finger."),
    GestureTip(2, "Hold the Tabs button", "Press and hold the Tabs button to open a new tab. A ring fills while you hold, and a ripple confirms it."),
    GestureTip(3, "Rearrange your tabs", "In the tab switcher, hold a tab and drag it between the others: they slide aside to make room, and the list scrolls when you near the top or bottom. Let go without moving to open its menu."),
    GestureTip(4, "Swipe a tab away", "Swipe a tab sideways to close it. It turns red as you reach the point of no return, and a harder throw sends it off faster."),
    GestureTip(5, "Drag tabs together", "Hold a tab and drag it onto another one. Hold still for half a second and release to make a group."),
    GestureTip(6, "Rearrange favorites", "On the Start Page, hold a favorite and drag it anywhere in the grid. Whoever is in the way slides over to make room."),
    GestureTip(7, "Scroll to focus", "Scroll down and the toolbar tucks away so the page gets the room. Scroll back up, or reach the top, and it returns. Small movements leave it where it is."),
    GestureTip(8, "Swipe away the undo", "After closing a tab, swipe the Undo pill sideways to dismiss it. It follows your finger and gives up the undo."),
    GestureTip(9, "Hold reload", "Press and hold the reload button to reload the page ignoring the cache — handy when a page looks stale."),
    GestureTip(10, "Swipe back", "Swipe in from the left edge to go back: the page you are going back to is already there under your finger. From the right edge you go forward. Let go early to cancel."),
    GestureTip(9, "Hold Back or Forward", "Press and hold Back or Forward to see the pages before or after this one, and jump straight to any of them."),
    GestureTip(11, "Pull down to refresh", "At the very top of a page, pull down to reload it."),
    GestureTip(13, "Swipe up for your tabs", "Slide the address bar up (down when it is at the top): the page shrinks into its card under your finger and your other tabs come in. Let go early and it springs back."),
    GestureTip(15, "Highlight what matters", "Select text on a page, then tap one of the four colours that appear under it, or Note to write something. Tap a highlight later to change it."),
    GestureTip(16, "Hold to unlock", "When the browser is locked to one tab, hold the bar at the bottom until it fills, then use your fingerprint or screen lock."),
    GestureTip(14, "Move tabs in the tab bar", "With the tab bar on, swipe it sideways to see more tabs. Hold a tab and drag it along the row to move it; near either end the row scrolls with you."),
    GestureTip(14, "Fold a group", "In the tab bar, tap a group's name to fold its tabs into one chip that shows how many it holds, and tap it again to open it. Drag a tab onto a folded group to put it in."),
    GestureTip(12, "Slide the address bar down", "Drag the address bar downward to tuck the whole navbar away for a full-screen page. Tap or swipe up on the little handle at the bottom to bring it back."),
)

private fun ease(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }
/** 0 → 1 while [t] moves through the window [a]..[b]. */
private fun seg(t: Float, a: Float, b: Float): Float = ease((t - a) / (b - a))
private fun lerp(a: Float, b: Float, f: Float): Float = a + (b - a) * f

/** A looping animated demonstration of one gesture, drawn on a tiny phone. */
@Composable
fun GestureDemo(kind: Int, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val transition = rememberInfiniteTransition(label = "gestureDemo")
    val t = transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    val accent = c.accent
    val ink = c.label
    Canvas(modifier) { drawDemo(kind, t.value, accent, ink) }
}

private fun DrawScope.drawDemo(kind: Int, t: Float, accent: Color, ink: Color) {
    val ph = size.height * 0.94f
    val pw = ph * 0.52f
    val left = (size.width - pw) / 2f
    val top = (size.height - ph) / 2f
    val r = 16.dp.toPx()
    val sw = 2.dp.toPx()
    val sl = left + 5.dp.toPx(); val st = top + 9.dp.toPx(); val sr = left + pw - 5.dp.toPx(); val sb = top + ph - 9.dp.toPx()
    val sw2 = sr - sl; val sh = sb - st

    fun px(fx: Float) = sl + sw2 * fx
    fun py(fy: Float) = st + sh * fy
    fun rr(color: Color, x: Float, y: Float, w: Float, h: Float, rad: Float = 8.dp.toPx()) =
        drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(rad))
    fun finger(x: Float, y: Float, down: Boolean) {
        drawCircle(accent.copy(alpha = if (down) 0.30f else 0.12f), radius = if (down) 15.dp.toPx() else 11.dp.toPx(), center = Offset(x, y))
        drawCircle(accent.copy(alpha = 0.95f), radius = 5.5.dp.toPx(), center = Offset(x, y))
    }

    // the phone
    drawRoundRect(ink.copy(alpha = 0.05f), Offset(left, top), Size(pw, ph), CornerRadius(r))
    drawRoundRect(ink.copy(alpha = 0.35f), Offset(left, top), Size(pw, ph), CornerRadius(r), style = Stroke(sw))
    val faint = ink.copy(alpha = 0.10f)
    val mid = ink.copy(alpha = 0.18f)
    val glass = accent.copy(alpha = 0.28f)
    val loop = if (t < 0.88f) 1f else 1f - seg(t, 0.88f, 0.99f)       // fade out at the end of each loop

    when (kind) {
        0 -> { // swipe the address bar
            val dx = -sw2 * 0.95f * seg(t, 0.15f, 0.55f)
            rr(faint.copy(alpha = 0.10f * loop), sl + dx, st, sw2, sh * 0.78f)
            rr(accent.copy(alpha = 0.16f * loop), sl + dx + sw2 + 4.dp.toPx(), st, sw2, sh * 0.78f)
            rr(glass.copy(alpha = 0.28f * loop), px(0.08f), py(0.86f), sw2 * 0.84f, sh * 0.1f, 20.dp.toPx())
            finger(px(0.5f) + dx * 0.4f, py(0.91f), t > 0.1f && t < 0.62f)
        }
        1 -> { // news feed resists, then gives way
            for (i in 0..3) rr(mid.copy(alpha = 0.13f * loop), px(0.08f + (i % 4) * 0.22f), py(0.08f), sw2 * 0.18f, sw2 * 0.18f, 6.dp.toPx())
            val f = seg(t, 0.15f, 0.7f)
            val s = if (f < 0.6f) f * 0.45f else 0.27f + (f - 0.6f) / 0.4f * 0.73f
            val y0 = py(0.78f); val y1 = py(0.2f)
            val sheetTop = lerp(y0, y1, s)
            rr(glass.copy(alpha = 0.34f * loop), sl + 3.dp.toPx(), sheetTop, sw2 - 6.dp.toPx(), sb - sheetTop, 14.dp.toPx())
            rr(ink.copy(alpha = 0.3f * loop), px(0.4f), sheetTop + 5.dp.toPx(), sw2 * 0.2f, 3.dp.toPx(), 2.dp.toPx())
            for (i in 0..2) rr(faint.copy(alpha = 0.16f * loop), px(0.1f), sheetTop + 18.dp.toPx() + i * 16.dp.toPx(), sw2 * 0.8f, 9.dp.toPx(), 4.dp.toPx())
            finger(px(0.5f), lerp(py(0.83f), py(0.36f), f), t in 0.1f..0.75f)
        }
        2 -> { // hold the tabs button
            val cx = px(0.86f); val cy = py(0.9f); val rad = 11.dp.toPx()
            drawCircle(glass.copy(alpha = 0.32f), rad, Offset(cx, cy))
            rr(glass.copy(alpha = 0.22f), px(0.08f), py(0.85f), sw2 * 0.62f, sh * 0.1f, 18.dp.toPx())
            val fill = seg(t, 0.12f, 0.5f)
            if (fill > 0.01f && t < 0.9f) drawArc(accent, -90f, 360f * fill, false, Offset(cx - rad, cy - rad), Size(rad * 2, rad * 2), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            val burst = seg(t, 0.5f, 0.85f)
            if (burst > 0f && burst < 1f) drawCircle(accent.copy(alpha = 0.4f * (1 - burst)), rad * (1f + 1.6f * burst), Offset(cx, cy))
            if (t in 0.5f..0.88f) { // the new tab appearing
                rr(accent.copy(alpha = 0.18f * (1 - seg(t, 0.8f, 0.9f))), px(0.1f), py(0.1f), sw2 * 0.8f, sh * 0.55f)
            }
            finger(cx, cy, t in 0.08f..0.55f)
        }
        3 -> { // hold a tab: lift and menu
            for (i in 0..3) {
                val col = i % 2; val row = i / 2
                var x = px(0.07f + col * 0.47f); var y = py(0.08f + row * 0.4f); var w = sw2 * 0.42f; var h = sh * 0.34f
                if (i == 0) {
                    val press = seg(t, 0.1f, 0.4f)
                    val sc = 1f - 0.06f * press + 0.12f * seg(t, 0.4f, 0.5f)
                    x += (w - w * sc) / 2; y += (h - h * sc) / 2 - 4.dp.toPx() * seg(t, 0.4f, 0.5f); w *= sc; h *= sc
                    rr(accent.copy(alpha = 0.30f * loop), x, y, w, h)
                    if (press in 0.01f..0.99f) drawRoundRect(accent.copy(alpha = 0.9f), Offset(x, y), Size(w, h), CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx() * press))
                } else rr(faint.copy(alpha = 0.14f * loop), x, y, w, h)
            }
            if (t > 0.58f) rr(ink.copy(alpha = 0.16f * loop * seg(t, 0.58f, 0.68f)), px(0.3f), py(0.18f), sw2 * 0.6f, sh * 0.3f, 10.dp.toPx())
            finger(px(0.28f), py(0.25f), t in 0.08f..0.6f)
        }
        4 -> { // swipe a tab away
            val d = sw2 * 1.05f * seg(t, 0.2f, 0.62f)
            for (i in 0..1) rr(faint.copy(alpha = 0.14f * loop), px(0.07f), py(0.1f + i * 0.4f), sw2 * 0.86f, sh * 0.34f)
            val red = seg(t, 0.2f, 0.55f)
            rr(lerpColor(accent.copy(alpha = 0.3f), Color(0xFFFF453A).copy(alpha = 0.55f), red).copy(alpha = (1f - seg(t, 0.55f, 0.65f)) * loop), px(0.07f) + d, py(0.1f), sw2 * 0.86f, sh * 0.34f)
            finger(px(0.3f) + d, py(0.27f), t in 0.12f..0.66f)
        }
        5 -> { // drag a tab onto another to group
            val m = seg(t, 0.12f, 0.45f)
            val ax = lerp(px(0.07f), px(0.52f), m); val ay = lerp(py(0.08f), py(0.12f), m)
            rr(faint.copy(alpha = 0.14f * loop), px(0.07f), py(0.08f), sw2 * 0.42f, sh * 0.34f)
            rr(faint.copy(alpha = 0.14f * loop), px(0.52f), py(0.08f), sw2 * 0.42f, sh * 0.34f)
            val dwell = seg(t, 0.45f, 0.72f)
            if (t > 0.45f) drawRoundRect(accent.copy(alpha = 0.9f * loop), Offset(px(0.52f), py(0.08f)), Size(sw2 * 0.42f, sh * 0.34f), CornerRadius(8.dp.toPx()), style = Stroke(1.5.dp.toPx() + 1.5.dp.toPx() * dwell))
            if (t < 0.8f) rr(accent.copy(alpha = 0.34f * loop), ax, ay, sw2 * 0.42f, sh * 0.34f)
            if (t > 0.74f) rr(accent.copy(alpha = 0.22f * loop * seg(t, 0.74f, 0.84f)), px(0.52f), py(0.08f), sw2 * 0.42f, sh * 0.34f)
            finger(ax + sw2 * 0.21f, ay + sh * 0.17f, t in 0.1f..0.76f)
        }
        6 -> { // rearrange favorites
            val m = seg(t, 0.25f, 0.6f)
            val tile = sw2 * 0.19f; val gap = sw2 * 0.03f
            fun tx(i: Float) = px(0.04f) + i * (tile + gap)
            // tile 1 hops to slot 3; tiles 2 and 3 slide left to fill in
            val pos = floatArrayOf(0f, 1f + 2f * m, 2f - m, 3f - m)
            for (i in 0..3) {
                val lifted = i == 1
                val sc = if (lifted) 1f + 0.14f * seg(t, 0.12f, 0.25f) * (1f - seg(t, 0.6f, 0.7f)) else 1f
                val x = tx(pos[i]) - tile * (sc - 1f) / 2f
                val y = py(0.3f) - tile * (sc - 1f) / 2f - (if (lifted) 5.dp.toPx() * seg(t, 0.12f, 0.25f) * (1f - seg(t, 0.6f, 0.7f)) else 0f)
                rr((if (lifted) accent.copy(alpha = 0.34f) else mid).copy(alpha = (if (lifted) 0.34f else 0.20f) * loop), x, y, tile * sc, tile * sc, 8.dp.toPx())
            }
            rr(faint.copy(alpha = 0.12f * loop), px(0.04f), py(0.58f), sw2 * 0.92f, sh * 0.14f)
            finger(tx(pos[1]) + tile / 2f, py(0.3f) + tile / 2f, t in 0.08f..0.66f)
        }
        7 -> { // scroll: the toolbar tucks away
            val s = seg(t, 0.2f, 0.6f)
            for (i in 0..6) {
                val y = py(0.06f + i * 0.13f) - sh * 0.3f * s
                if (y > st - 6.dp.toPx() && y < sb) rr(faint.copy(alpha = 0.16f * loop), px(0.08f), y, sw2 * 0.84f, sh * 0.08f, 4.dp.toPx())
            }
            val barH = lerp(sh * 0.2f, sh * 0.1f, s)
            rr(glass.copy(alpha = 0.34f * loop), px(0.06f), sb - barH - 4.dp.toPx(), sw2 * 0.88f, barH, 14.dp.toPx())
            if (s < 0.6f) for (i in 0..3) drawCircle(ink.copy(alpha = 0.3f * (1 - s / 0.6f) * loop), 2.5.dp.toPx(), Offset(px(0.2f + i * 0.2f), sb - barH * 0.28f - 4.dp.toPx()))
            finger(px(0.5f), lerp(py(0.62f), py(0.3f), s), t in 0.15f..0.64f)
        }
        8 -> { // swipe the undo away
            val d = sw2 * 1.1f * seg(t, 0.3f, 0.65f)
            rr(faint.copy(alpha = 0.12f * loop), px(0.08f), py(0.1f), sw2 * 0.84f, sh * 0.5f)
            val a = (1f - seg(t, 0.45f, 0.68f)) * loop
            rr(glass.copy(alpha = 0.5f * a), px(0.18f) + d, py(0.78f), sw2 * 0.64f, sh * 0.11f, 20.dp.toPx())
            rr(ink.copy(alpha = 0.3f * a), px(0.26f) + d, py(0.805f), sw2 * 0.22f, sh * 0.03f, 3.dp.toPx())
            rr(accent.copy(alpha = 0.9f * a), px(0.62f) + d, py(0.805f), sw2 * 0.14f, sh * 0.03f, 3.dp.toPx())
            finger(px(0.5f) + d, py(0.835f), t in 0.22f..0.68f)
        }
        9 -> { // hold reload
            rr(glass.copy(alpha = 0.3f * loop), px(0.08f), py(0.82f), sw2 * 0.84f, sh * 0.12f, 20.dp.toPx())
            val cx = px(0.84f); val cy = py(0.88f); val rad = 8.dp.toPx()
            drawArc(ink.copy(alpha = 0.6f * loop), 40f, 280f, false, Offset(cx - rad * 0.6f, cy - rad * 0.6f), Size(rad * 1.2f, rad * 1.2f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            val fill = seg(t, 0.12f, 0.5f)
            if (fill > 0.01f && t < 0.8f) drawArc(accent, -90f, 360f * fill, false, Offset(cx - rad, cy - rad), Size(rad * 2, rad * 2), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            val flash = seg(t, 0.5f, 0.62f) * (1f - seg(t, 0.62f, 0.8f))
            rr(accent.copy(alpha = 0.22f * flash), px(0.08f), py(0.08f), sw2 * 0.84f, sh * 0.66f)
            finger(cx, cy, t in 0.08f..0.55f)
        }
        10 -> { // swipe back from the edge
            val p = seg(t, 0.2f, 0.65f)
            rr(accent.copy(alpha = 0.14f * loop), sl, st, sw2, sh)                                   // what's behind
            val s = 1f - 0.12f * p
            val w = sw2 * s; val h = sh * s
            rr(faint.copy(alpha = 0.22f * loop), sl + sw2 * 0.06f * p + (sw2 - w) / 2f * 0.2f, st + (sh - h) / 2f, w, h, 8.dp.toPx() + 14.dp.toPx() * p)
            finger(sl + 3.dp.toPx() + sw2 * 0.45f * p, py(0.5f), t in 0.12f..0.68f)
        }
        12 -> { // slide the address bar down: the navbar tucks away, a handle stays
            val f = seg(t, 0.2f, 0.5f)
            val barY = py(0.86f) + (sb - py(0.86f) + 24.dp.toPx()) * f
            rr(faint.copy(alpha = 0.12f * loop), sl, st, sw2, sh * 0.8f)
            rr(glass.copy(alpha = 0.34f * loop * (1f - f)), px(0.06f), barY, sw2 * 0.88f, sh * 0.11f, 20.dp.toPx())
            if (f > 0.7f) rr(ink.copy(alpha = 0.35f * loop * seg(f, 0.7f, 1f)), px(0.34f), py(0.96f), sw2 * 0.32f, 3.dp.toPx(), 2.dp.toPx())
            finger(px(0.5f), py(0.9f) + (py(0.99f) - py(0.9f)) * f, t in 0.12f..0.55f)
        }
        13 -> { // swipe up on the address bar: the page shrinks into its card, the other tabs come in
            val f = seg(t, 0.2f, 0.6f)
            val k = 1f - 0.45f * f
            val w = sw2 * 0.9f * k; val h = sh * 0.72f * k
            for (i in 0..1) rr(faint.copy(alpha = 0.10f * loop * f), px(0.08f + i * 0.46f), py(0.06f), sw2 * 0.38f, sh * 0.3f)
            rr(faint.copy(alpha = 0.18f * loop), px(0.5f) - w / 2f, py(0.08f) + (1f - k) * sh * 0.5f, w, h)
            rr(glass.copy(alpha = 0.34f * loop * (1f - f)), px(0.06f), py(0.86f), sw2 * 0.88f, sh * 0.11f, 20.dp.toPx())
            finger(px(0.5f), py(0.9f) - (py(0.9f) - py(0.55f)) * f, t in 0.12f..0.62f)
        }
        15 -> { // select words, then pick a colour from the pop under them
            for (i in 0..4) rr(faint.copy(alpha = 0.16f * loop), px(0.08f), py(0.1f + i * 0.13f), sw2 * 0.84f, sh * 0.06f, 4.dp.toPx())
            val sel = seg(t, 0.15f, 0.4f)
            rr(accent.copy(alpha = 0.30f * loop), px(0.2f), py(0.36f), sw2 * 0.5f * sel, sh * 0.06f, 4.dp.toPx())
            val pop = seg(t, 0.42f, 0.5f)
            if (pop > 0f) {
                rr(glass.copy(alpha = 0.5f * loop * pop), px(0.18f), py(0.47f), sw2 * 0.56f, sh * 0.1f, 14.dp.toPx())
                listOf(Color(0xFFFFE066), Color(0xFFB2F2BB), Color(0xFFA5D8FF), Color(0xFFFFC9DE)).forEachIndexed { i, col ->
                    drawCircle(col.copy(alpha = loop * pop), sh * 0.03f, Offset(px(0.25f + i * 0.11f), py(0.52f)))
                }
            }
            val marked = seg(t, 0.62f, 0.7f)
            if (marked > 0f) rr(Color(0xFFFFE066).copy(alpha = 0.7f * loop * marked), px(0.2f), py(0.36f), sw2 * 0.5f, sh * 0.06f, 4.dp.toPx())
            finger(if (t < 0.5f) px(0.2f) + sw2 * 0.5f * sel else px(0.25f), if (t < 0.5f) py(0.39f) else py(0.52f), t in 0.12f..0.66f)
        }
        16 -> { // hold the locked bar until it fills
            rr(faint.copy(alpha = 0.12f * loop), sl, st, sw2, sh * 0.8f)
            rr(glass.copy(alpha = 0.4f * loop), px(0.06f), py(0.84f), sw2 * 0.88f, sh * 0.12f, 20.dp.toPx())
            val fill = seg(t, 0.15f, 0.6f)
            rr(accent.copy(alpha = 0.3f * loop), px(0.06f), py(0.84f), sw2 * 0.88f * fill, sh * 0.12f, 20.dp.toPx())
            finger(px(0.5f), py(0.9f), t in 0.12f..0.62f)
        }
        14 -> { // the tab bar: hold a tab and drag it along the row; the others slide aside
            val f = seg(t, 0.25f, 0.65f)
            rr(faint.copy(alpha = 0.12f * loop), sl, st, sw2, sh * 0.7f)
            rr(glass.copy(alpha = 0.34f * loop), px(0.05f), py(0.72f), sw2 * 0.9f, sh * 0.26f, 18.dp.toPx())
            val cw = sw2 * 0.25f; val gap = sw2 * 0.03f; val y = py(0.75f); val ch = sh * 0.08f
            // Chip 0 (accent) travels from slot 0 to slot 2; chips 1 and 2 slide one place back.
            val x0 = px(0.08f)
            for (i in 1..2) {
                val back = if (i == 1) seg(f, 0.2f, 0.5f) else seg(f, 0.55f, 0.85f)
                rr(faint.copy(alpha = 0.28f * loop), x0 + (i - back) * (cw + gap), y, cw, ch, 7.dp.toPx())
            }
            val dragX = x0 + f * 2f * (cw + gap)
            rr(accent.copy(alpha = 0.55f * loop), dragX, y - 2.dp.toPx() * (if (t in 0.2f..0.7f) 1f else 0f), cw, ch, 7.dp.toPx())
            rr(glass.copy(alpha = 0.5f * loop), px(0.08f), py(0.86f), sw2 * 0.84f, sh * 0.09f, 16.dp.toPx())
            finger(dragX + cw / 2f, y + ch / 2f, t in 0.12f..0.7f)
        }
        else -> { // pull down to refresh
            val p = seg(t, 0.2f, 0.55f) * (1f - seg(t, 0.7f, 0.85f))
            val dy = sh * 0.14f * p
            for (i in 0..5) rr(faint.copy(alpha = 0.16f * loop), px(0.08f), py(0.06f + i * 0.14f) + dy, sw2 * 0.84f, sh * 0.08f, 4.dp.toPx())
            if (p > 0.1f) drawArc(accent.copy(alpha = loop), (t * 720f) % 360f, 250f, false, Offset(px(0.5f) - 8.dp.toPx(), py(0.02f) + dy * 0.5f), Size(16.dp.toPx(), 16.dp.toPx()), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            finger(px(0.5f), lerp(py(0.3f), py(0.55f), p), t in 0.12f..0.74f)
        }
    }
}

private fun lerpColor(a: Color, b: Color, f: Float): Color = Color(
    red = lerp(a.red, b.red, f), green = lerp(a.green, b.green, f), blue = lerp(a.blue, b.blue, f), alpha = lerp(a.alpha, b.alpha, f),
)

/** A card in the gesture guide: the looping demo above its explanation. */
@Composable
fun GestureCard(tip: GestureTip) {
    val c = AppTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .then(androidx.compose.ui.Modifier),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(bottom = 4.dp),
        ) {
            GestureDemo(tip.kind, Modifier.fillMaxWidth().height(176.dp).padding(top = 10.dp))
            Text(tip.title, style = AppTheme.type.headline.copy(fontWeight = FontWeight.SemiBold), color = c.label, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp))
            Text(tip.text, style = AppTheme.type.subhead, color = c.secondaryLabel, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp))
        }
    }
}
