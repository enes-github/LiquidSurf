package com.example.liquidsurf.hostile

import com.example.liquidsurf.ui.arrangeKeepingFront
import com.example.liquidsurf.ui.isCleanTap
import com.example.liquidsurf.ui.moved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Next-10: a tab opens only on a clean tap, and reordering never changes which tab is current. */
class TabDragTest {
    private val slop = 18f

    @Test fun only_clean_taps_open_a_tab() {
        assertTrue(isCleanTap(travel = 3f, cardMoved = 0f, slop = slop, pressMs = 120, maxTapMs = 500, extraPointer = false, cancelled = false))
        assertFalse(isCleanTap(3f, 240f, slop, 150, 500, false, false))          // the grid scrolled under the finger
        assertFalse(isCleanTap(40f, 0f, slop, 150, 500, false, false))
        assertFalse(isCleanTap(2f, 0f, slop, 900, 500, false, false))            // a hold
        assertFalse(isCleanTap(2f, 0f, slop, 120, 500, true, false))             // a second finger
        assertFalse(isCleanTap(2f, 0f, slop, 120, 500, false, true))             // cancelled
        assertFalse(isCleanTap(2f, 0f, slop, -1, 500, false, false))
        assertTrue(isCleanTap(slop, slop, slop, 500, 500, false, false))
    }

    @Test fun a_drag_keeps_the_selected_tab_and_never_selects_the_ones_passed() {
        // The tab bar: "c" is in front; "a" is dragged right past "b", "c" and "d" step by step, as the live drag does.
        val tabs = listOf("a", "b", "c", "d", "e")
        var list = tabs
        var front = list.indexOf("c")
        var from = 0
        for (to in 1..3) {
            val (next, f) = arrangeKeepingFront(list, moved(list, from, to), list[front])
            list = next; front = f; from = to
            assertEquals("c", list[front])                        // the same tab stays current at every step
        }
        assertEquals(listOf("b", "c", "d", "a", "e"), list)
        // The dragged tab itself being the current one: it stays current wherever it goes.
        val (l2, f2) = arrangeKeepingFront(tabs, moved(tabs, 0, 4), "a")
        assertEquals("a", l2[f2]); assertEquals(4, f2)
        // Tabs not named keep their place at the end; an order naming unknown tabs or duplicates is tolerated.
        val (l3, f3) = arrangeKeepingFront(tabs, listOf("e", "x", "e", "a"), "b")
        assertEquals(listOf("e", "a", "b", "c", "d"), l3); assertEquals("b", l3[f3])
        assertEquals(-1, arrangeKeepingFront(tabs, tabs, null).second)
    }
}
