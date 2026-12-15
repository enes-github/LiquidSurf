package com.example.liquidsurf.hostile

import com.example.liquidsurf.ui.ScrollGate
import com.example.liquidsurf.ui.dockSettleBy
import org.junit.Assert.assertEquals
import org.junit.Test

/** Next-10: tiny swipes don't move the bar; a stop half way settles to the nearer end, or the way a quick scroll went. */
class ScrollGateTest {
    @Test fun tiny_moves_do_nothing() {
        val g = ScrollGate(threshold = 30f, jitter = 15f)
        assertEquals(0f, g.feed(10f), 0f); assertEquals(0f, g.feed(10f), 0f)
        assertEquals(5f, g.feed(15f), 0f)                 // 35 gone: 5 past the dead zone
        assertEquals(20f, g.feed(20f), 0f)
    }

    @Test fun a_wobble_back_neither_moves_the_bar_nor_restarts_the_count() {
        val g = ScrollGate(30f, 15f)
        g.feed(40f)
        assertEquals(0f, g.feed(-5f), 0f); assertEquals(0f, g.feed(-5f), 0f)   // 10 back: a wobble
        assertEquals(8f, g.feed(8f), 0f)                                       // on down: passes at once
    }

    @Test fun a_real_turn_starts_a_fresh_dead_zone() {
        val g = ScrollGate(30f, 15f)
        g.feed(100f)
        assertEquals(0f, g.feed(-20f), 0f)                // turned (20 > jitter), still in the dead zone
        assertEquals(-10f, g.feed(-20f), 0f)              // 40 up: 10 past
        g.reset(); assertEquals(0f, g.feed(29f), 0f)      // a new touch: dead zone again
        assertEquals(0f, g.feed(0f), 0f); assertEquals(0f, g.feed(Float.NaN), 0f)
    }

    @Test fun settle_goes_to_the_nearer_end_unless_flung() {
        assertEquals(0f, dockSettleBy(0.3f, 0f, 1f), 0f)
        assertEquals(1f, dockSettleBy(0.6f, 0f, 1f), 0f)
        assertEquals(1f, dockSettleBy(0.2f, 2f, 1f), 0f)     // quick scroll down: hides
        assertEquals(0f, dockSettleBy(0.9f, -2f, 1f), 0f)    // quick scroll up: shows
        assertEquals(1f, dockSettleBy(0.5f, 0.5f, 1f), 0f)
        // A quick but tiny swipe (bar moved 3%): back where it was, no jump to the other end.
        assertEquals(0f, dockSettleBy(0.03f, 9f, 1f), 0f); assertEquals(1f, dockSettleBy(0.97f, -9f, 1f), 0f)
        assertEquals(0f, dockSettleBy(-0.1f, 5f, 1f), 0f); assertEquals(1f, dockSettleBy(1.2f, -5f, 1f), 0f)
        // Same inputs, same answer: nothing remembered that could make it swing back and forth.
        repeat(5) { assertEquals(1f, dockSettleBy(0.51f, 0f, 1f), 0f) }
    }
}
