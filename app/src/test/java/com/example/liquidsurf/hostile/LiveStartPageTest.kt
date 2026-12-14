package com.example.liquidsurf.hostile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.example.liquidsurf.ui.BarForm
import com.example.liquidsurf.ui.FeedState
import com.example.liquidsurf.ui.StartPage
import com.example.liquidsurf.ui.barLayout
import com.example.liquidsurf.ui.chromeMorph
import com.example.liquidsurf.ui.glass.rememberGlassBackdrop
import com.example.liquidsurf.ui.startPageSlots
import com.example.liquidsurf.ui.swipeForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Start Pages are drawn live beside the page in front and become the front page without being rebuilt. */
@RunWith(RobolectricTestRunner::class)
class LiveStartPageTest : ScreenTestBase() {

    @Test fun slotsAreTheStartPagesOfTheFrontTabAndItsNeighbours() {
        val web = model.newTab(url = "https://a.example/")
        val start1 = model.newTab()
        val start2 = model.newTab()
        assertEquals(listOf(start1 to 1), startPageSlots(web, null, start1))
        assertEquals(listOf(start1 to -1, start2 to 0), startPageSlots(start2, start1, null))
        assertEquals(listOf(start1 to 0), startPageSlots(start1, start1, start1))          // never twice
        assertTrue(startPageSlots(web, web, web).isEmpty())
    }

    @Test fun theNeighboursStartPageIsComposedBeforeTheSwipeAndIsTheSameInstanceAfter() {
        val web = model.newTab(url = "https://a.example/")
        val start = model.newTab()
        val feed = FeedState()
        var front by mutableStateOf(web)
        val seen = mutableMapOf<Long, MutableList<Any>>()
        show {
            val backdrop = rememberGlassBackdrop()
            Box(Modifier.fillMaxSize()) {
                val prev = if (front === start) web else null
                val next = if (front === web) start else null
                startPageSlots(front, prev, next).forEach { (t, side) ->
                    key(t.id) {
                        val instance = remember { Any() }
                        seen.getOrPut(t.id) { mutableListOf() }.add(instance)
                        Box(Modifier.fillMaxSize().graphicsLayer { translationX = side * size.width }) {
                            StartPage(androidx.compose.ui.unit.Dp(100f), store.library.bookmarks, onOpen = {}, onSearch = {},
                                onOpenLibrary = {}, onOpenNewTab = {}, feed = feed, backdrop = backdrop, preview = side != 0)
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        // Composed while it is still only the neighbour (so it is fully drawn before and during the swipe).
        val before = seen[start.id]
        assertTrue("the neighbour's Start Page must already be composed", !before.isNullOrEmpty())
        assertEquals("a neighbour leaves the shared feed alone", 0f, feed.progress)
        // The swipe lands: the same instance becomes the front page.
        front = start
        rule.waitForIdle()
        val after = seen[start.id]!!
        assertTrue(after.size >= 2)
        after.forEach { assertSame("rebuilt on landing", before!!.first(), it) }
    }

    @Test fun theStartPageBarIsOneLineAndMorphsWithoutAStep() {
        // The Start Page's bar: one line (folded), the pill, and the round ••• button where Back sits.
        val start = com.example.liquidsurf.ui.tabBarForm(home = true, folded = false, pinned = false, slimOnPinned = true, compact = false, canGoBack = false, floatingBack = true)
        assertEquals(BarForm(1f, 1f, 0f, 1f, 0f), start)
        assertEquals(0f, barLayout(start, 52f).toolbar)                                  // no second row
        val mini = BarForm(0f, 1f, 0f, 0f)                    // a page without Back
        val miniBack = BarForm(0f, 1f, 0f, 1f)                // a page with Back
        val ultra = BarForm(0f, 1f, 1f, 0f, 1f)
        val normal = BarForm(0f, 0f, 0f, 0f)
        for (from in listOf(mini, miniBack, ultra, normal)) for (dir in listOf(-1, 1)) {
            var last: BarForm? = null
            for (i in 0..200) {
                val x = -dir * 1000f * i / 200
                val f = swipeForm(x, 1000f, from, if (dir < 0) start else null, if (dir > 0) start else null)
                val d = chromeMorph(x, 1000f, false, if (dir < 0) true else null, if (dir > 0) true else null)
                assertEquals(f.home, d, 1e-5f)                                    // the ••• icon and the rest agree
                last?.let { l ->
                    for ((a, b) in listOf(l.home to f.home, l.folded to f.folded, l.low to f.low, l.back to f.back, l.solid to f.solid))
                        assertTrue("step from $from at $i", kotlin.math.abs(b - a) <= 0.0051f)
                }
                last = f
            }
            assertEquals(start, last)                                                      // landed exactly
        }
        // From a page with Back the round button stays and only its icon changes (Back <-> •••).
        val mid = swipeForm(-500f, 1000f, miniBack, null, start)
        assertEquals(1f, mid.back, 1e-6f); assertEquals(0.5f, mid.home, 1e-6f)
        // From a page without Back it grows in with the swipe.
        assertEquals(0.5f, swipeForm(-500f, 1000f, mini, null, start).back, 1e-6f)
        // The pill keeps its one-line height from the mini bar to the Start Page.
        assertEquals(44f, barLayout(mid, 52f).pillHeight, 1e-5f)
    }
}
