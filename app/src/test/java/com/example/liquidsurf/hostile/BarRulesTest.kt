package com.example.liquidsurf.hostile

import androidx.compose.ui.geometry.Rect
import com.example.liquidsurf.ui.BarPlan
import com.example.liquidsurf.ui.PopPlacement
import com.example.liquidsurf.ui.barHidden
import com.example.liquidsurf.ui.canSlideHide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Next-5: the handle pill only when the bar is really hidden, and pop-ups that come out of their button. */
class BarRulesTest {

    private enum class Page { WEB, START, LOCKED, FIND }

    /** Every look x position x tab bar x page: the pill (= really hidden) only floating, on a web page, when asked. */
    @Test fun pill_only_when_really_hidden() {
        for (look in 0..1) for (top in 0..1) for (tabBar in listOf(false, true)) for (below in 0..1) for (page in Page.values()) for (asked in listOf(false, true)) {
            val plan = BarPlan.of(look, top, tabBar, below)
            val home = page == Page.START; val locked = page == Page.LOCKED; val find = page == Page.FIND
            val hidden = barHidden(asked, plan.docked, home, locked, find)
            val expected = asked && look == 0 && page == Page.WEB
            assertEquals("look=$look top=$top tabBar=$tabBar below=$below page=$page asked=$asked", expected, hidden)
            // The gesture itself is only taken where it can hide, and never with the setting off.
            assertEquals(look == 0 && page == Page.WEB, canSlideHide(plan.docked, home, locked, find, setting = true))
            assertFalse(canSlideHide(plan.docked, home, locked, find, setting = false))
        }
    }

    private val w = 1080f; private val h = 2400f; private val top = 70f; private val bottom = 60f

    private fun place(r: Rect) = PopPlacement.of(r, w, h, top, bottom, gap = 27f, margin = 38f)

    @Test fun menu_from_a_top_left_button_opens_down_on_the_left() {
        val p = place(Rect(40f, 120f, 172f, 252f))     // the Start Page's ••• with the address bar on top
        assertTrue(p.down); assertTrue(p.fromLeft)
        assertEquals(279f, p.y, 0.01f); assertEquals(40f, p.x, 0.01f)
        assertEquals(0f, p.originX, 0f); assertEquals(0f, p.originY, 0f)
        assertEquals(h - bottom - 38f - 279f, p.room, 0.01f)
    }

    @Test fun menu_from_bottom_buttons_opens_up() {
        val left = place(Rect(40f, 2150f, 172f, 2282f))
        assertFalse(left.down); assertTrue(left.fromLeft); assertEquals(2123f, left.y, 0.01f); assertEquals(1f, left.originY, 0f)
        val right = place(Rect(950f, 2200f, 1060f, 2300f))
        assertFalse(right.down); assertFalse(right.fromLeft); assertEquals(1042f, right.x, 0.01f)     // kept off the edge
        assertEquals(1f, right.originX, 0f)
        assertEquals(2173f - top - 38f, right.room, 0.01f)
    }

    @Test fun menu_from_a_top_right_button_opens_down_on_the_right() {
        val p = place(Rect(900f, 100f, 1040f, 220f))
        assertTrue(p.down); assertFalse(p.fromLeft); assertEquals(1040f, p.x, 0.01f)
    }

    @Test fun unknown_or_odd_anchors_stay_on_screen() {
        val none = place(Rect.Zero)
        assertFalse(none.down); assertFalse(none.fromLeft); assertEquals(w - 38f, none.x, 0.01f)
        // A button partly under the status bar: the card still starts below it.
        val under = place(Rect(10f, -40f, 100f, 20f))
        assertTrue(under.down); assertEquals(top + 38f, under.y, 0.01f); assertEquals(38f, under.x, 0.01f)
        // A button below the screen (a bar sliding away): the card ends above the navigation bar.
        val below = place(Rect(500f, 2390f, 580f, 2470f))
        assertFalse(below.down); assertEquals(h - bottom - 38f, below.y, 0.01f)
        for (r in listOf(Rect(0f, 0f, 1f, 1f), Rect(1079f, 2399f, 1080f, 2400f), Rect(0f, 1199f, 1080f, 1201f)))
            assertTrue(place(r).room >= 0f)
    }
}

/** Next-6: the tab row on the Start Page (floating: gone; docked: kept), always moving smoothly. */
class TabRowTest {
    private fun t(f: Float, h: Float, d: Float) = com.example.liquidsurf.ui.tabsShown(f, h, d)

    @Test fun floating_start_page_has_no_tab_row() {
        assertEquals(0f, t(0f, 1f, 0f), 0f); assertEquals(0f, t(1f, 1f, 0f), 0f)
        assertEquals(1f, t(0f, 0f, 0f), 0f)            // a site, open bar
        assertEquals(0f, t(1f, 0f, 0f), 0f)            // a site, folded bar
    }

    @Test fun docked_always_has_it() {
        for (f in listOf(0f, 0.5f, 1f)) for (h in listOf(0f, 0.5f, 1f)) assertEquals(1f, t(f, h, 1f), 1e-6f)
    }

    @Test fun every_path_is_continuous() {
        // Sweeping any one value in small steps never jumps (page ↔ Start Page, folding, switching looks).
        val steps = 200
        for (a in listOf(0f, 0.3f, 1f)) for (b in listOf(0f, 0.7f, 1f)) {
            var last = t(0f, a, b)
            for (i in 1..steps) { val v = t(i / steps.toFloat(), a, b); assertTrue(kotlin.math.abs(v - last) <= 2.5f / steps); last = v }
            last = t(a, 0f, b)
            for (i in 1..steps) { val v = t(a, i / steps.toFloat(), b); assertTrue(kotlin.math.abs(v - last) <= 2.5f / steps); last = v }
            last = t(a, b, 0f)
            for (i in 1..steps) { val v = t(a, b, i / steps.toFloat()); assertTrue(kotlin.math.abs(v - last) <= 2.5f / steps); last = v }
        }
        for (f in listOf(-1f, 2f)) assertTrue(t(f, f, f) in 0f..1f)
    }
}

/** Next-6: the bar never folds by itself while a finger is on it or something opened from it is showing. */
class CollapseTimerTest {
    private fun d(min: Boolean = false, auto: Boolean = true, s: Int = 3, tap: Boolean = false, docked: Boolean = false,
                  home: Boolean = false, noTab: Boolean = false, touching: Boolean = false, busy: Boolean = false) =
        com.example.liquidsurf.ui.collapseDelay(min, auto, s, tap, docked, home, noTab, touching, busy)

    @Test fun waits_its_time() {
        assertEquals(3000L, d()); assertEquals(3500L, d(tap = true)); assertEquals(10_000L, d(s = 10, tap = true))
        assertEquals(0L, d(s = -5))
    }

    @Test fun paused_while_touched_or_busy() {
        // A long slow drag of a tab, a fling, a long press: the finger is down, so no fold, however long it takes.
        assertEquals(null, d(touching = true))
        // A menu, sheet, panel, the tab view or a swipe opened from the bar.
        assertEquals(null, d(busy = true))
        // Lifting the finger gives the full wait again (the caller restarts the timer on each lift).
        assertEquals(d(), d(touching = false))
    }

    @Test fun never_where_it_does_not_fold() {
        for (args in listOf(d(min = true), d(auto = false), d(docked = true), d(home = true), d(noTab = true))) assertEquals(null, args)
    }
}
