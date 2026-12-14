package com.example.liquidsurf.hostile

import android.graphics.Bitmap
import com.example.liquidsurf.ui.BarForm
import com.example.liquidsurf.ui.barLayout
import com.example.liquidsurf.ui.lerpForm
import com.example.liquidsurf.ui.pillHandover
import com.example.liquidsurf.ui.searchHandover
import com.example.liquidsurf.ui.steadyGlass
import com.example.liquidsurf.ui.swipeForm
import com.example.liquidsurf.ui.swipeLerp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The whole bottom bar follows a tab swipe between any two bar forms, both ways, and lands exactly. */
@RunWith(RobolectricTestRunner::class)
class BarFormTest {
    private val w = 1000f
    private val circle = 52f
    private val expanded = BarForm(home = 0f, folded = 0f, low = 0f, back = 0f)
    private val mini = BarForm(home = 0f, folded = 1f, low = 0f, back = 1f)
    private val fullMini = BarForm(home = 0f, folded = 1f, low = 1f, back = 0f)
    private val start = BarForm(home = 1f, folded = 0f, low = 0f, back = 0f)
    private val forms = mapOf("expanded" to expanded, "mini" to mini, "fullMini" to fullMini, "start" to start)

    private fun close(a: BarForm, b: BarForm) {
        assertEquals(a.home, b.home, 1e-5f); assertEquals(a.folded, b.folded, 1e-5f)
        assertEquals(a.low, b.low, 1e-5f); assertEquals(a.back, b.back, 1e-5f)
    }

    @Test fun everyPairBothWaysFollowsTheSwipeAndLandsExactly() {
        for ((fromName, from) in forms) for ((toName, to) in forms) {
            for (dir in listOf(-1, 1)) {
                // dir +1: the next tab (page moves left, x < 0); -1: the previous (x > 0).
                val prev = if (dir < 0) to else null
                val next = if (dir > 0) to else null
                fun at(p: Float) = swipeForm(-dir * p * w, w, from, prev, next)
                close(from, at(0f))
                close(lerpForm(from, to, 0.5f), at(0.5f))
                close(to, at(1f))                                     // landing: exactly the incoming form
                // Continuous all the way (no step larger than the share of one percent).
                var last = at(0f)
                for (i in 1..100) {
                    val f = at(i / 100f)
                    for ((a, b) in listOf(last.home to f.home, last.folded to f.folded, last.low to f.low, last.back to f.back))
                        assertTrue("$fromName->$toName jump", kotlin.math.abs(b - a) <= 0.0101f)
                    last = f
                }
                // Cancelled: the page comes back, and so does the bar.
                close(from, swipeForm(0f, w, from, prev, next))
                // Moving the other way (no tab there) changes nothing.
                close(from, swipeForm(dir * 0.5f * w, w, from, prev, next))
            }
        }
    }

    @Test fun layoutAtEachForm() {
        val e = barLayout(expanded, circle)
        assertEquals(44f, e.pillHeight); assertEquals(1f, e.toolbar); assertEquals(30f, e.corner); assertEquals(circle, e.circle)
        val m = barLayout(mini, circle)
        assertEquals(44f, m.pillHeight); assertEquals(0f, m.toolbar); assertEquals(26f, m.corner)
        val l = barLayout(fullMini, circle)
        assertEquals(36f, l.pillHeight); assertEquals(3f, l.capsulePad); assertEquals(42f, l.circle); assertEquals(10f, l.sidePad)
        val s = barLayout(start, circle)
        assertEquals(1f, s.toolbar); assertEquals(62f, s.searchDrop)
        // Half way from the Start Page to the slim mini bar: every size half way.
        val h = barLayout(lerpForm(start, fullMini, 0.5f), circle)
        assertEquals(40f, h.pillHeight, 1e-5f); assertEquals(0.5f, h.toolbar, 1e-5f); assertEquals(28f, h.corner, 1e-5f)
        assertEquals((circle + 42f) / 2, h.circle, 1e-5f)
        // The search bar rises from wherever the pill is: lower when the pill has no toolbar row under it.
        assertEquals(118f, barLayout(mini, circle).searchDrop, 1e-5f)
        assertEquals(90f, h.searchDrop, 1e-5f)
    }

    @Test fun pillAndSearchBarHandOverWithoutAnEmptyMoment() {
        for (i in 0..100) {
            val d = i / 100f
            val shown = pillHandover(d) + searchHandover(d)
            assertTrue("d=$d: $shown", shown >= 0.999f)
        }
        assertEquals(1f, pillHandover(0f)); assertEquals(0f, searchHandover(0f))
        assertEquals(0f, pillHandover(1f)); assertEquals(1f, searchHandover(1f))
        assertEquals(0.4f, swipeLerp(-400f, w, 0f, null, 1f), 1e-6f)
    }

    @Test fun steadyGlassCopyCoversTheScreenWidth() {
        val shot = Bitmap.createBitmap(1080, 1600, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF336699.toInt()) }
        val g = steadyGlass(shot, 100, 1080)
        assertNotNull(g)
        assertEquals(270, g!!.width)
        assertEquals(425, g.height)                              // (100 + 1600) / 4
        assertEquals(0xFF336699.toInt(), g.getPixel(100, 300))
        assertNull(steadyGlass(shot, 0, 0))
    }
}
