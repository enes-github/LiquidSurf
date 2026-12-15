package com.example.liquidsurf.hostile

import com.example.liquidsurf.ui.DropAction
import com.example.liquidsurf.ui.dropAction
import com.example.liquidsurf.ui.isCleanTap
import com.example.liquidsurf.ui.moved
import com.example.liquidsurf.ui.movedEntries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Next-9: a tab opens only on a clean tap; a drag changes the order once, when it is let go. */
class TabDragTest {
    private val slop = 18f

    @Test fun only_clean_taps_open_a_tab() {
        assertTrue(isCleanTap(travel = 3f, cardMoved = 0f, slop = slop, pressMs = 120, maxTapMs = 500, extraPointer = false, cancelled = false))
        // The grid scrolled under the finger: the finger hardly moved on the card, but the card moved a lot.
        assertFalse(isCleanTap(3f, 240f, slop, 150, 500, false, false))
        // Moved past the slop (a swipe or scroll that came back), held too long, a second finger, a cancel.
        assertFalse(isCleanTap(40f, 0f, slop, 150, 500, false, false))
        assertFalse(isCleanTap(2f, 0f, slop, 900, 500, false, false))
        assertFalse(isCleanTap(2f, 0f, slop, 120, 500, true, false))
        assertFalse(isCleanTap(2f, 0f, slop, 120, 500, false, true))
        assertFalse(isCleanTap(2f, 0f, slop, -1, 500, false, false))          // no release seen
        assertTrue(isCleanTap(slop, slop, slop, 500, 500, false, false))     // exactly at the limits still counts
    }

    @Test fun a_drop_makes_exactly_one_change() {
        assertEquals(DropAction.Move(2, 5), dropAction(2, 5, null, null))
        assertEquals(DropAction.Cancel, dropAction(2, 2, null, null))          // back where it started
        assertEquals(DropAction.Cancel, dropAction(2, null, null, null))       // let go outside any place
        assertEquals(DropAction.Cancel, dropAction(-1, 3, null, null))         // the card is gone
        assertEquals(DropAction.GroupWithTab(9L), dropAction(2, 5, 9L, null))  // a confirmed group wins over a move
        assertEquals(DropAction.GroupInto(4L), dropAction(2, 5, null, 4L))
        assertEquals(DropAction.GroupWithTab(9L), dropAction(2, null, 9L, 4L))
    }

    @Test fun order_changes_only_when_let_go() {
        // While dragging, targets come and go (3, then 1, then 4); nothing is applied until the drop, and the drop
        // applies only the last one: the order is the original until then and moved once after.
        val order = listOf("a", "b", "c", "d", "e")
        var current = order
        val targets = listOf(3, 1, 4)
        var pending: Int? = null
        for (t in targets) { pending = t; assertEquals(order, current) }
        val action = dropAction(order.indexOf("b"), pending, null, null)
        if (action is DropAction.Move) current = moved(current, action.from, action.to)
        assertEquals(listOf("a", "c", "d", "e", "b"), current)
        // Groups move as one block of tabs.
        assertEquals(listOf("c", "a", "b"), movedEntries(listOf(listOf("a", "b"), listOf("c")), 0, 1))
    }
}
