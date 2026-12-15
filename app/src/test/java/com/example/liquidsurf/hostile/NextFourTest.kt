package com.example.liquidsurf.hostile

import android.view.View
import com.example.liquidsurf.ui.BarForm
import com.example.liquidsurf.ui.BarPlan
import com.example.liquidsurf.ui.barLayout
import com.example.liquidsurf.ui.dockFollow
import com.example.liquidsurf.ui.dockSettle
import com.example.liquidsurf.ui.popScale
import com.example.liquidsurf.ui.topFold
import com.example.liquidsurf.web.KeepAliveWebView
import com.example.liquidsurf.web.PageSpeaker
import com.example.liquidsurf.web.SpeechQueue
import com.example.liquidsurf.web.SpeechState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Next-4: docked bars following the scroll, Listen's state, both bars collapsing, the swipe direction table. */
class NextFourTest {

    // ---- docked bars and the scroll ----

    @Test fun docked_bars_move_in_proportion_to_the_scroll() {
        val range = 200f
        var o = 0f
        o = dockFollow(o, 20f, range, atTop = false); assertEquals(0.1f, o, 1e-6f)          // a slow scroll moves a little
        o = dockFollow(o, 30f, range, atTop = false); assertEquals(0.25f, o, 1e-6f)
        o = dockFollow(o, -10f, range, atTop = false); assertEquals(0.2f, o, 1e-6f)         // back up, back in proportion
        o = dockFollow(o, 5000f, range, atTop = false); assertEquals(1f, o)                  // never past hidden
        o = dockFollow(o, -9000f, range, atTop = false); assertEquals(0f, o)                  // nor past shown
        assertEquals(0f, dockFollow(0.7f, 50f, range, atTop = true))                       // at the page's top: shown
        assertEquals(0.4f, dockFollow(0.4f, 50f, 0f, atTop = false), 1e-6f)                // not measured yet: stays
        // Many small steps add up to the same as one big one (no snapping mid-scroll).
        var a = 0f; repeat(40) { a = dockFollow(a, 2.5f, range, false) }
        assertEquals(dockFollow(0f, 100f, range, false), a, 1e-4f)
    }

    @Test fun docked_bars_settle_all_the_way() {
        assertEquals(0f, dockSettle(0f, 10f)); assertEquals(1f, dockSettle(1f, -10f))
        assertEquals(1f, dockSettle(0.3f, 5f))        // going down, past a fifth: out
        assertEquals(0f, dockSettle(0.15f, 5f))       // barely started: back
        assertEquals(0f, dockSettle(0.7f, -5f))       // going up: back in
        assertEquals(1f, dockSettle(0.9f, -5f))       // nearly out and only a nudge up: out
        assertEquals(1f, dockSettle(0.5f, 0f)); assertEquals(0f, dockSettle(0.49f, 0f))
        for (x in listOf(-1f, 0f, 0.33f, 0.5f, 0.99f, 2f)) for (d in listOf(-1f, 0f, 1f)) {
            val t = dockSettle(x, d); assertTrue("$x $d -> $t", t == 0f || t == 1f)
        }
    }

    // ---- both bars collapse together ----

    @Test fun the_top_part_collapses_when_the_bar_folds() {
        val open = BarForm(home = 0f, folded = 0f, low = 0f, back = 0f)
        val folded = open.copy(folded = 1f)
        assertEquals(open, topFold(open, onTop = true))
        assertEquals(1f, topFold(folded, onTop = true).low)                  // slim pill on top
        assertEquals(0f, topFold(folded, onTop = false).low)                 // at the bottom: as before
        assertEquals(0f, topFold(folded.copy(home = 1f), onTop = true).low)  // the Start Page's one line stays
        assertTrue(barLayout(topFold(folded, true), 54f).pillHeight < barLayout(folded, 54f).pillHeight)
        // Part way through folding, part way slimmer: no jump.
        assertEquals(0.5f, topFold(open.copy(folded = 0.5f), true).low, 1e-6f)
    }

    // ---- the swipe direction table ----

    @Test fun swipe_directions_for_every_layout() {
        // (address bar on top?, finger dy) -> +1 tabs, -1 hide
        val table = listOf(
            Triple(false, -60f, 1), Triple(false, 60f, -1),   // bottom: up for tabs, down hides
            Triple(true, 60f, 1), Triple(true, -60f, -1),     // top: down for tabs, up hides
        )
        for ((top, dy, want) in table) for (docked in listOf(false, true)) for (tabs in listOf(false, true)) {
            assertEquals("top=$top dy=$dy", want, BarPlan(docked = docked, top = top, tabBar = tabs).verticalIntent(dy))
        }
    }

    // ---- Listen ----

    @Test fun listen_states_and_resume_point() {
        val q = SpeechQueue(listOf("a", "b", "c"))
        assertEquals(SpeechState.IDLE, q.state)
        assertEquals(-1, q.resume())                       // nothing to resume
        assertEquals(0, q.start()); assertEquals(SpeechState.PLAYING, q.state)
        q.started(1)
        q.pause(); assertEquals(SpeechState.PAUSED, q.state)
        q.started(2)                                       // a late callback after pausing doesn't move it
        assertEquals(1, q.resume()); assertEquals(SpeechState.PLAYING, q.state)
        q.finished(1); assertEquals(SpeechState.PLAYING, q.state)
        q.finished(2); assertEquals(SpeechState.IDLE, q.state)   // the last passage ends it
        q.start(); q.stop(); assertEquals(SpeechState.IDLE, q.state); assertEquals(-1, q.resume())
        assertEquals(SpeechState.IDLE, SpeechQueue(emptyList()).apply { start() }.state)
        q.started(99); q.started(-1)                       // nonsense from the engine is ignored
    }

    @Test fun passages_end_at_sentences() {
        val text = "One. Two is longer! Three? " + "x".repeat(900)
        val parts = SpeechQueue.chunksOf(text, max = 20)
        assertTrue(parts.all { it.length <= 20 })
        assertEquals("One. Two is longer!", parts[0])
        assertEquals(text.replace(Regex("\\s+"), " ").trim().replace(" ", ""), parts.joinToString("").replace(" ", ""))
        assertTrue(SpeechQueue.chunksOf("   ").isEmpty())
    }

    @Test fun speed_steps() {
        assertEquals(1.25f, PageSpeaker.stepRate(1))       // from 1×
        assertEquals(0.75f, PageSpeaker.stepRate(-1))
        assertEquals(listOf(0.75f, 1f, 1.25f, 1.5f, 2f), PageSpeaker.SPEEDS)
    }

    // ---- background play, pops ----

    @Test fun kept_alive_page_is_always_told_it_is_visible() {
        assertEquals(View.VISIBLE, KeepAliveWebView.keptVisibility(View.GONE, keep = true))
        assertEquals(View.VISIBLE, KeepAliveWebView.keptVisibility(View.INVISIBLE, keep = true))
        assertEquals(View.GONE, KeepAliveWebView.keptVisibility(View.GONE, keep = false))
    }

    @Test fun pops_grow_like_the_menus() {
        assertEquals(0.85f, popScale(0f)); assertEquals(1f, popScale(1f))
        assertTrue(popScale(1.05f) > 1f)                   // the spring's settle overshoots a touch
    }
}
