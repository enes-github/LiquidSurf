package com.example.liquidsurf.hostile

import com.example.liquidsurf.ui.BarForm
import com.example.liquidsurf.ui.landedBar
import com.example.liquidsurf.ui.nextPinned
import com.example.liquidsurf.ui.swipeForm
import com.example.liquidsurf.ui.tabBarForm
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Each tab keeps its own bar (expanded, mini, slim ultra-mini, Start Page): a swipe morphs into exactly the
 * incoming tab's bar, and it arrives with that bar, unchanged after landing, however often you swipe back and forth.
 */
@RunWith(RobolectricTestRunner::class)
class BarMemoryTest {
    private val slimOnPinned = true
    private val compact = false

    /** The screen's bar state, as BrowserScreen keeps it: the front tab and its fold / pinned state. */
    private inner class Screen(var front: BrowserTab, var minimized: Boolean, var pinned: Boolean) {
        fun formOf(t: BrowserTab, isFront: Boolean): BarForm =
            if (isFront) tabBarForm(t.isBlank, minimized, pinned, slimOnPinned, compact, false, false)
            else tabBarForm(t.isBlank, t.barFolded ?: minimized, t.pinnedBottom == true, slimOnPinned, compact, false, false)

        /** Remember the bar with the tab in front (what the screen does whenever it changes). */
        fun remember() { if (!front.isBlank) { front.barFolded = minimized; front.pinnedBottom = pinned } }

        /** A swipe to [to]: the forms sampled along it, then the landing (state set in the same frame). */
        fun swipe(to: BrowserTab): List<BarForm> {
            remember()
            val from = formOf(front, true); val target = formOf(to, false)
            val path = (0..20).map { i -> swipeForm(-1000f * i / 20, 1000f, from, null, target) }
            if (!to.isBlank) landedBar(to.barFolded, to.pinnedBottom, minimized).let { (f, p) -> minimized = f; pinned = p }
            front = to
            assertEquals("no change after landing", target, formOf(front, true))
            assertEquals(target, path.last())
            return path
        }
    }

    private val m = BrowserModel(RuntimeEnvironment.getApplication())
    private fun web(pinned: Boolean?, folded: Boolean?) = m.newTab(url = "https://p${m.tabs.size}.example/").also { it.pinnedBottom = pinned; it.barFolded = folded }
    private val ultra = BarForm(0f, 1f, 1f, 0f, solid = 1f)
    private val mini = BarForm(0f, 1f, 0f, 0f)
    private val start = BarForm(1f, 1f, 0f, 1f)
    private val expanded = BarForm(0f, 0f, 0f, 0f)

    @Test fun theFormIsStoredWithTheTab() {
        val t = web(null, null)
        assertNull(t.barFolded)
        val s = Screen(t, minimized = true, pinned = true)
        s.remember()
        assertEquals(true, t.barFolded); assertEquals(true, t.pinnedBottom)
        assertEquals(ultra, s.formOf(t, false))                 // restored for it as a neighbour
    }

    @Test fun ultraMiniToUltraMiniChangesNothing() {
        val a = web(true, true); val b = web(true, true)
        val s = Screen(a, true, true)
        s.swipe(b).forEach { assertEquals(ultra, it) }
    }

    @Test fun ultraMiniAndTheStartPage() {
        val a = web(true, true); val st = m.newTab()
        val s = Screen(a, true, true)
        val there = s.swipe(st)
        assertEquals(ultra, there.first()); assertEquals(start, there.last())
        val back = s.swipe(a)
        assertEquals(start, back.first()); assertEquals("comes back ultra-mini, not mini", ultra, back.last())
    }

    @Test fun ultraMiniAndMiniWithStoredForms() {
        val a = web(true, true); val b = web(false, true)
        val s = Screen(a, true, true)
        assertEquals(mini, s.swipe(b).last())
        assertEquals(ultra, s.swipe(a).last())
    }

    @Test fun backAndForthKeepsEveryTabsBar() {
        val a = web(true, true)       // ultra-mini
        val b = web(false, true)      // mini
        val c = web(false, false)     // expanded
        val st = m.newTab()
        val s = Screen(a, true, true)
        repeat(3) {
            assertEquals(mini, s.swipe(b).last())
            assertEquals(expanded, s.swipe(c).last())
            assertEquals(start, s.swipe(st).last())
            assertEquals(ultra, s.swipe(a).last())
        }
    }

    @Test fun aTabNeverShownTakesTheBarAsItIsAndAnUnknownPinIsNotPinned() {
        val a = web(true, true); val fresh = web(null, null)
        val s = Screen(a, true, true)
        assertEquals(mini, s.swipe(fresh).last())               // deterministic: the current fold, not pinned
        assertEquals(landedBar(null, null, false), false to false)
    }

    @Test fun pinnedDetectionHasPerTabHysteresis() {
        assertEquals(true to 0, nextPinned(null, "\"yes\"", false, 0))                 // pins at once
        assertEquals(null to 0, nextPinned(null, null, false, 0))                       // no answer: unknown stays unknown
        // A pinned tab needs five clear "no"s in a row to drop it.
        var state: Boolean? = true; var misses = 0
        repeat(4) { val r = nextPinned(state, "\"no\"", false, misses); state = r.first; misses = r.second }
        assertEquals(true, state)
        val r5 = nextPinned(state, "\"no\"", false, misses); assertEquals(false to 0, r5)
        // A "yes" in between starts the count again (a page whose own bar hides on scroll doesn't flip the bar).
        assertEquals(true to 0, nextPinned(true, "\"yes\"", false, 3))
        // Nothing counts while the page loads.
        assertEquals(true to 2, nextPinned(true, "\"no\"", true, 2))
        // A tab never pinned is known as unpinned after two.
        assertEquals(null to 1, nextPinned(null, "\"no\"", false, 0))
        assertEquals(false to 0, nextPinned(null, "\"no\"", false, 1))
    }
}
