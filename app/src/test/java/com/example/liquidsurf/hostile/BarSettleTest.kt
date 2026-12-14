package com.example.liquidsurf.hostile

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import com.example.liquidsurf.ui.BarForm
import com.example.liquidsurf.ui.BarLayout
import com.example.liquidsurf.ui.barLayout
import com.example.liquidsurf.ui.reloadAlpha
import com.example.liquidsurf.ui.reloadZone
import com.example.liquidsurf.ui.sideButtonAlpha
import com.example.liquidsurf.ui.sideButtonScale
import com.example.liquidsurf.ui.swipeForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bar sampled every frame (60 Hz) across a whole tab swipe: the drag, then the page's own settle spring, for the
 * ultra-mini (slim) bar against every other form, both ways. No jumps, no overshoot, exact landing, easing in.
 */
class BarSettleTest {
    private val w = 1080f
    private val tabs = 52f
    private val expanded = BarForm(0f, 0f, 0f, 0f)
    private val mini = BarForm(0f, 1f, 0f, 1f)
    private val ultraMini = BarForm(0f, 1f, 1f, 0f, solid = 1f)
    private val start = BarForm(1f, 1f, 0f, 1f)

    private fun BarLayout.values() = listOf(pillHeight, capsulePad, circle, sidePad, innerPad, corner, toolbar, searchDrop)

    /** Page offsets for one swipe: a 12-frame drag to 35 % then the settle spring (damping 1, stiffness 420) to the far edge. */
    private fun frames(dir: Int): List<Float> {
        val drag = (0..12).map { -dir * 0.35f * w * it / 12 }
        val settle = TargetBasedAnimation(spring(dampingRatio = 1f, stiffness = 420f, visibilityThreshold = 0.5f), Float.VectorConverter,
            drag.last(), -dir * w, initialVelocity = -dir * 1800f)
        val n = (settle.durationNanos / 16_666_667L).toInt() + 1
        return drag + (1..n).map { settle.getValueFromNanos(it * 16_666_667L) } + listOf(-dir * w)
    }

    private fun check(name: String, from: BarForm, to: BarForm) {
        for (dir in listOf(-1, 1)) {
            val xs = frames(dir)
            // The layout plus the slim bar's flat-colour strength (how much of the page colour the glass shows).
            val layouts = xs.map { x -> swipeForm(x, w, from, if (dir < 0) to else null, if (dir > 0) to else null).let { f -> barLayout(f, tabs).values() + f.solid } }
            val a = barLayout(from, tabs).values() + from.solid; val b = barLayout(to, tabs).values() + to.solid
            assertEquals("$name starts as the front form", a, layouts.first())
            for (k in a.indices) assertEquals("$name lands exactly ($k)", b[k], layouts.last()[k], 1e-3f)
            for (k in a.indices) {
                val lo = minOf(a[k], b[k]) - 1e-3f; val hi = maxOf(a[k], b[k]) + 1e-3f
                layouts.forEachIndexed { i, l -> assertTrue("$name overshoot value $k at frame $i: ${l[k]}", l[k] in lo..hi) }
                // Moves one way only (no back-and-forth), in steps no larger than a tenth of the whole change.
                val span = kotlin.math.abs(b[k] - a[k])
                for (i in 1 until layouts.size) {
                    val d = layouts[i][k] - layouts[i - 1][k]
                    assertTrue("$name reverses value $k at frame $i", d * (b[k] - a[k]) >= -1e-4f)
                    assertTrue("$name jumps value $k at frame $i ($d of $span)", kotlin.math.abs(d) <= span * 0.1f + 1e-3f)
                }
                // Eases in: the last frames move less and less (a decelerating settle, not a hard stop).
                if (span > 0f) {
                    val tail = (layouts.size - 6 until layouts.size).map { i -> kotlin.math.abs(layouts[i][k] - layouts[i - 1][k]) }
                    // (The spring's last sub-pixel step to rest, under 0.05 dp, is not a visible stop.)
                    for (i in 1 until tail.size) assertTrue("$name stops abruptly (value $k): $tail", tail[i] <= tail[i - 1] + 0.05f)
                }
            }
        }
    }

    @Test fun ultraMiniToStartPage() = check("ultra-mini -> start", ultraMini, start)
    @Test fun startPageToUltraMini() = check("start -> ultra-mini", start, ultraMini)
    @Test fun ultraMiniToMini() = check("ultra-mini -> mini", ultraMini, mini)
    @Test fun miniToUltraMini() = check("mini -> ultra-mini", mini, ultraMini)
    @Test fun ultraMiniToExpanded() = check("ultra-mini -> expanded", ultraMini, expanded)
    @Test fun expandedToUltraMini() = check("expanded -> ultra-mini", expanded, ultraMini)
    @Test fun miniToStartPage() = check("mini -> start", mini, start)
    @Test fun expandedToStartPage() = check("expanded -> start", expanded, start)

    @Test fun reloadFadesWithTheMorphAndRestsWhereItLands() {
        assertEquals(1f, reloadAlpha(false, 0f, w, false, null, null))
        assertEquals(0f, reloadAlpha(false, 0f, w, true, null, null))
        assertEquals(1f, reloadAlpha(true, 0f, w, false, null, true))
        assertEquals(0f, reloadAlpha(true, -540f, w, false, null, true), 1e-5f)        // gone by half way
        assertEquals(0.125f, reloadAlpha(true, -270f, w, false, null, true), 1e-4f)   // gone before the placeholder reaches it (~30 %)
        assertEquals(0f, reloadAlpha(true, -w, w, false, null, true), 1e-5f)        // landed on the Start Page: none
        assertEquals(1f, reloadAlpha(true, w, w, true, false, null), 1e-5f)          // landed on a web page: fully there
    }

    @Test fun theSlimBarsPageColourBlendsInWithTheSwipe() {
        // The flat page colour the glass shows: 0 on the mini bar (live glass), 1 on the slim bar, in between by the
        // same progress as the rest of the bar, in small steps, exactly at the ends.
        for ((from, to) in listOf(mini to ultraMini, ultraMini to mini, ultraMini to start, start to ultraMini, ultraMini to expanded)) for (dir in listOf(-1, 1)) {
            val xs = frames(dir)
            val solid = xs.map { swipeForm(it, w, from, if (dir < 0) to else null, if (dir > 0) to else null).solid }
            assertEquals(from.solid, solid.first(), 1e-6f); assertEquals(to.solid, solid.last(), 1e-4f)
            for (i in 1 until solid.size) assertTrue("step at $i", kotlin.math.abs(solid[i] - solid[i - 1]) <= 0.1f + 1e-4f)
        }
        // The colour's alpha follows it: half way, half the page colour over the live glass.
        val col = androidx.compose.ui.graphics.Color(0xFF202020)
        assertEquals(0.5f, col.copy(alpha = col.alpha * swipeForm(-540f, w, mini, null, ultraMini).solid).alpha, 1f / 255f + 1e-4f)   // 8-bit alpha
    }

    @Test fun theSideButtonAppearsFromTheFirstPixelBesideThePill() {
        // Web page without Back -> Start Page: the ••• button's slot opens with the swipe, and the button is visible
        // (fading and growing) from the very start, never hidden under the pill until landing.
        val noBack = BarForm(0f, 1f, 0f, 0f)
        val startPage = BarForm(1f, 1f, 0f, 1f)
        val xs = frames(1)
        val alphas = xs.map { sideButtonAlpha(swipeForm(it, w, noBack, null, startPage).back) }
        assertEquals(0f, alphas.first(), 1e-6f); assertEquals(1f, alphas.last(), 1e-4f)
        assertTrue("visible from the first frames of the drag", alphas[1] > 0f)
        for (i in 1 until alphas.size) assertTrue(alphas[i] >= alphas[i - 1] - 1e-5f)
        assertEquals(0.6f, sideButtonScale(0f), 1e-6f); assertEquals(1f, sideButtonScale(1f), 1e-6f); assertEquals(0.8f, sideButtonScale(0.5f), 1e-6f)
    }

    @Test fun addressesAreCutOffWhereTheReloadButtonIs() {
        assertEquals(0f, reloadZone(0f, 44f)); assertEquals(44f, reloadZone(1f, 44f)); assertEquals(22f, reloadZone(0.5f, 44f))
        assertEquals(44f, reloadZone(3f, 44f))
    }
}
