package com.example.liquidsurf.hostile

import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.liquidsurf.ui.PageSwipeState
import com.example.liquidsurf.ui.TabStrip
import com.example.liquidsurf.ui.animateSwitch
import com.example.liquidsurf.ui.labelOffset
import com.example.liquidsurf.web.BrowserModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Live pages side by side: moved, never resized or re-added; the address slides with its page. */
@RunWith(RobolectricTestRunner::class)
class TabStripTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()

    private fun TabStrip.lay(w: Int, h: Int) {
        measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
        layout(0, 0, w, h)
    }

    /** Counts how often a page is attached and how often it is given a new size. */
    private class Page : View(RuntimeEnvironment.getApplication()) {
        var attaches = 0; var resizes = 0
        override fun onAttachedToWindow() { super.onAttachedToWindow(); attaches++ }
        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); resizes++ }
    }

    @Test fun pagesSitSideBySideEachWithItsOwnHeight() {
        val strip = TabStrip(app)
        val a = Page(); val b = Page(); val c = Page()
        strip.hold(listOf(TabStrip.Placement(a, 0, 0), TabStrip.Placement(b, -1, 100), TabStrip.Placement(c, 1, 0)))
        // The sides join on the next frame, not the one a switch lands on.
        assertSame(strip, a.parent); assertNull(b.parent); assertNull(c.parent)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        strip.lay(3000, 2000)
        assertEquals(1000, strip.pageWidth)
        assertEquals(1000, a.left); assertEquals(0, b.left); assertEquals(2000, c.left)
        assertEquals(2000, a.height); assertEquals(1900, b.height)          // b keeps room for its pinned bar
        assertEquals(1000, a.width); assertEquals(1000, c.width)
    }

    @Test fun switchingMovesPagesWithoutReAddingOrResizing() {
        val activity = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val strip = TabStrip(activity)
        activity.setContentView(FrameLayout(activity).apply { addView(strip, FrameLayout.LayoutParams(3000, 2000)) })
        val a = Page(); val b = Page(); val c = Page()
        strip.hold(listOf(TabStrip.Placement(a, 0, 0), TabStrip.Placement(b, -1, 0), TabStrip.Placement(c, 1, 0)), deferNewSides = false)
        strip.lay(3000, 2000)
        val attachA = a.attaches; val attachC = c.attaches; val sizeA = a.resizes; val sizeC = c.resizes
        // Swipe to the next tab: c comes to the middle, a goes left, b (no longer a neighbour) leaves.
        strip.hold(listOf(TabStrip.Placement(c, 0, 0), TabStrip.Placement(a, -1, 0)))
        strip.lay(3000, 2000)
        assertEquals(1000, c.left); assertEquals(0, a.left)
        assertNull(b.parent)
        assertEquals("pages kept in the strip are never re-attached", attachA, a.attaches)
        assertEquals(attachC, c.attaches)
        assertEquals("nor resized", sizeA, a.resizes)
        assertEquals(sizeC, c.resizes)
    }

    @Test fun aPageBorrowedElsewhereIsOnlyTakenForTheMiddle() {
        val strip = TabStrip(app)
        val other = FrameLayout(app)
        val side = Page(); val mid = Page()
        other.addView(side)
        strip.hold(listOf(TabStrip.Placement(side, 1, 0)))
        assertSame(other, side.parent)                    // left where it is
        other.addView(mid)
        strip.hold(listOf(TabStrip.Placement(mid, 0, 0)))
        assertSame(strip, mid.parent)                     // the front page is taken back
        assertEquals(0, TabStrip.pageLeft(-5, 100)); assertEquals(200, TabStrip.pageLeft(7, 100))
    }

    @Test fun onlyRunningPagesAreHeldBeside() {
        val m = BrowserModel(app)
        val a = m.newTab(url = "https://a.example/")
        val blank = m.newTab()
        val failed = m.newTab(url = "https://c.example/").apply { loadError = "x" }
        val ok = m.newTab(url = "https://d.example/")
        val p = TabStrip.placements(a, blank, ok) { 7 }
        assertEquals(listOf(0, 1), p.map { it.side })
        assertEquals(7, p[1].bottom)
        assertFalse(TabStrip.isLive(failed)); assertFalse(TabStrip.isLive(blank)); assertTrue(TabStrip.isLive(ok))
        assertEquals(1, TabStrip.placements(a, a, a) { 0 }.size)       // never the front page twice
        m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun addressesMoveInStepWithTheirPages() {
        val sp = com.example.liquidsurf.ui.labelSpacing(800f, 24f)
        assertEquals(824f, sp)
        assertEquals(-247.2f, labelOffset(0, -300f, 1000f, sp), 0.01f)
        assertEquals(576.8f, labelOffset(1, -300f, 1000f, sp), 0.01f)     // next already coming in from the right
        assertEquals(0f, labelOffset(1, -1000f, 1000f, sp), 0.01f)       // fully switched: centred
        assertEquals(0f, labelOffset(-1, 1000f, 1000f, sp), 0.01f)
        // Never an empty pill: at every point of the swipe some address centre is within the pill.
        for (i in 0..100) {
            val x = -1000f * i / 100
            val nearest = minOf(kotlin.math.abs(labelOffset(0, x, 1000f, sp)), kotlin.math.abs(labelOffset(1, x, 1000f, sp)))
            assertTrue("x=$x", nearest <= sp / 2 + 0.01f)
        }
        assertEquals(1f, com.example.liquidsurf.ui.labelSpacing(-50f, 0f))
    }

    @Test fun aRunningNeighbourSwitchesWithoutPictureOrFade() {
        val state = PageSwipeState().apply { widthPx = 1000f }
        var switched = 0
        var waited = false
        state.awaitDrawn = { waited = true }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            state.scope = rememberCoroutineScope()
            LaunchedEffect(Unit) { state.begin(); state.nextLive = true; state.animateSwitch(1, -2000f) { switched = it } }
        }
        rule.mainClock.advanceTimeBy(2000)
        assertEquals(1, switched)
        assertFalse(state.settling); assertFalse(state.active)
        assertFalse("no waiting for a page that is already drawn", waited)
        assertEquals(0f, state.x)
        assertFalse(state.nextLive)
    }
}
