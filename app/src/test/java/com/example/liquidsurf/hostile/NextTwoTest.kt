package com.example.liquidsurf.hostile

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.example.liquidsurf.ui.DragZone
import com.example.liquidsurf.ui.PressKind
import com.example.liquidsurf.ui.cardCore
import com.example.liquidsurf.ui.dataSize
import com.example.liquidsurf.ui.dragZone
import com.example.liquidsurf.ui.edgeScrollSpeed
import com.example.liquidsurf.ui.fallbackCard
import com.example.liquidsurf.ui.iconExtent
import com.example.liquidsurf.ui.lerpRect
import com.example.liquidsurf.ui.morphCorner
import com.example.liquidsurf.ui.moved
import com.example.liquidsurf.ui.movedEntries
import com.example.liquidsurf.ui.opticalScale
import com.example.liquidsurf.ui.pressKind
import com.example.liquidsurf.ui.reorderIndex
import com.example.liquidsurf.ui.reorderSection
import com.example.liquidsurf.ui.reorderedWithin
import com.example.liquidsurf.ui.scaledAbout
import com.example.liquidsurf.ui.switcherAlpha
import com.example.liquidsurf.ui.switcherScale
import com.example.liquidsurf.web.SiteData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Next-2: tab reorder maths and gestures, clearing one site's data, the page-to-card flight, toolbar icon sizes. */
@RunWith(RobolectricTestRunner::class)
class NextTwoTest {

    // A two-column grid of 100x140 cards with 14px gaps, like the tab view.
    private fun grid(n: Int): List<Rect?> = List(n) { i ->
        val col = i % 2; val row = i / 2
        Rect(Offset(col * 114f, row * 154f), Size(100f, 140f))
    }
    private fun leftEdge(r: Rect?) = Offset(r!!.left + 5f, r.center.y)
    private fun rightEdge(r: Rect?) = Offset(r!!.right - 5f, r.center.y)

    // ---- press classifier: hold vs swipe vs scroll vs tap ----

    @Test fun press_classifier() {
        val slop = 20f
        assertEquals(PressKind.TAP, pressKind(2f, 3f, slop, heldOut = false, released = true))
        assertEquals(PressKind.LIFT, pressKind(2f, 3f, slop, heldOut = true, released = false))
        assertNull(pressKind(2f, 3f, slop, heldOut = false, released = false))          // still deciding
        assertEquals(PressKind.SWIPE_CLOSE, pressKind(30f, 5f, slop, heldOut = false, released = false))
        assertEquals(PressKind.SWIPE_CLOSE, pressKind(-30f, 29f, slop, heldOut = false, released = false))
        assertEquals(PressKind.SCROLL, pressKind(5f, -30f, slop, heldOut = false, released = false))
        // Movement past the slop wins even when the hold ran out at the same moment: a swipe never lifts.
        assertEquals(PressKind.SWIPE_CLOSE, pressKind(40f, 0f, slop, heldOut = true, released = false))
        // Exactly on the slop is still inside it.
        assertEquals(PressKind.LIFT, pressKind(20f, 20f, slop, heldOut = true, released = false))
        // A diagonal tie counts as a scroll, so a sloppy vertical scroll doesn't close a tab.
        assertEquals(PressKind.SCROLL, pressKind(25f, 25f, slop, heldOut = false, released = false))
    }

    // ---- group vs reorder zones ----

    @Test fun middle_of_a_card_groups_edges_and_gaps_reorder() {
        val r = Rect(0f, 0f, 100f, 140f)
        assertEquals(DragZone.GROUP, dragZone(r.center, r))
        assertEquals(DragZone.REORDER, dragZone(Offset(3f, 70f), r))
        assertEquals(DragZone.REORDER, dragZone(Offset(50f, 2f), r))
        assertEquals(DragZone.REORDER, dragZone(Offset(500f, 500f), null))
        val core = cardCore(r)
        assertTrue(core.width > 0f && core.height > 0f)
        assertTrue(r.contains(core.topLeft) && r.contains(core.bottomRight - Offset(0.01f, 0.01f)))
    }

    @Test fun over_the_core_of_another_card_there_is_no_move() {
        val g = grid(6)
        assertNull(reorderIndex(g[3]!!.center, g, 0))
    }

    @Test fun over_its_own_place_it_stays() {
        val g = grid(6)
        assertNull(reorderIndex(g[2]!!.center, g, 2))
        assertNull(reorderIndex(leftEdge(g[2]), g, 2))
    }

    // ---- reorder index maths ----

    @Test fun first_to_last_and_last_to_first() {
        val g = grid(6)
        assertEquals(5, reorderIndex(rightEdge(g[5]), g, 0))
        assertEquals(0, reorderIndex(leftEdge(g[0]), g, 5))
        // Left half of the last card: just before it.
        assertEquals(4, reorderIndex(leftEdge(g[5]), g, 0))
        // Right half of the first card from the end: just after it.
        assertEquals(1, reorderIndex(rightEdge(g[0]), g, 5))
    }

    @Test fun neighbours_swap_both_ways() {
        val g = grid(4)
        assertEquals(1, reorderIndex(rightEdge(g[1]), g, 0))
        assertNull(reorderIndex(leftEdge(g[1]), g, 0))       // before the next one = where it already is
        assertEquals(0, reorderIndex(leftEdge(g[0]), g, 1))
        assertNull(reorderIndex(rightEdge(g[0]), g, 1))
    }

    @Test fun up_and_down_rows() {
        val g = grid(8)
        assertEquals(5, reorderIndex(leftEdge(g[6]), g, 1))    // down: just before card 6 (which moves back to 5)
        assertEquals(2, reorderIndex(rightEdge(g[1]), g, 6))   // up: just after card 1
    }

    @Test fun in_a_gap_the_nearest_card_decides() {
        val g = grid(6)
        // The vertical gap between cards 2 and 3 (x 100..114), nearer to card 3's left edge.
        val p = Offset(112f, g[3]!!.center.y)
        assertEquals(2, reorderIndex(p, g, 0))
        // Far below the grid: the last card, after it.
        assertEquals(5, reorderIndex(Offset(200f, 5000f), g, 0))
        // Far above, to the left: before the first.
        assertEquals(0, reorderIndex(Offset(-50f, -5000f), g, 4))
    }

    @Test fun pinned_tabs_stay_in_their_section() {
        val pinned = listOf(true, true, false, false, false, false)
        val g = grid(6)
        val sec = reorderSection(pinned, 0)
        assertEquals(0..1, sec)
        // A pinned tab dragged far into the unpinned ones stops at the end of the pinned section.
        val to = reorderIndex(rightEdge(g[5]), g, 0, sec)
        assertTrue(to == null || to in sec)
        assertEquals(1, reorderIndex(rightEdge(g[1]), g, 0, sec))
        // An unpinned tab dragged to the very front stops after the pinned ones.
        val sec2 = reorderSection(pinned, 4)
        assertEquals(2..5, sec2)
        assertEquals(2, reorderIndex(leftEdge(g[0]), g, 4, sec2))
    }

    @Test fun section_edges() {
        assertEquals(IntRange.EMPTY, reorderSection(emptyList(), 0))
        assertEquals(IntRange.EMPTY, reorderSection(listOf(true), 3))
        assertEquals(0..0, reorderSection(listOf(true), 0))
        assertEquals(1..1, reorderSection(listOf(false, true, false), 1))
        assertEquals(0..3, reorderSection(listOf(false, false, false, false), 2))
    }

    @Test fun off_screen_slots_and_bad_indices() {
        val g = grid(6).toMutableList(); g[4] = null; g[5] = null
        assertNull(reorderIndex(Offset(1f, 1f), g, 9))
        assertNull(reorderIndex(Offset(1f, 1f), emptyList(), 0))
        // The dragged card itself scrolled away (null): still finds a target among the visible ones.
        val g2 = grid(6).toMutableList(); g2[0] = null
        assertEquals(3, reorderIndex(rightEdge(g2[3]), g2, 0))
        // Off-screen ones are never targets: far below, the last visible card (3) decides.
        assertEquals(3, reorderIndex(Offset(200f, 5000f), g, 0))
    }

    @Test fun inside_a_group_the_whole_card_is_a_place() {
        val g = grid(4)
        assertNull(reorderIndex(g[3]!!.center, g, 0))                      // tab view: the middle groups
        assertEquals(3, reorderIndex(Offset(g[3]!!.center.x + 1f, g[3]!!.center.y), g, 0, groups = false))
    }

    @Test fun moving_entries_keeps_groups_together() {
        val entries = listOf(listOf("a"), listOf("g1", "g2", "g3"), listOf("b"), listOf("c"))
        assertEquals(listOf("b", "a", "g1", "g2", "g3", "c"), movedEntries(entries, 2, 0))
        assertEquals(listOf("g1", "g2", "g3", "b", "c", "a"), movedEntries(entries, 0, 3))
        assertEquals(listOf("a", "g1", "g2", "g3", "b", "c"), movedEntries(entries, 1, 1))
        assertEquals(listOf("a", "g1", "g2", "g3", "b", "c"), movedEntries(entries, 9, 0))   // a bad index changes nothing
        assertEquals(listOf("c", "a", "g1", "g2", "g3", "b"), movedEntries(entries, 3, -5))  // clamped
        assertEquals(listOf(1, 2, 3), moved(listOf(1, 2, 3), 0, 0))
        assertEquals(listOf(2, 3, 1), moved(listOf(1, 2, 3), 0, 99))
    }

    @Test fun reordering_inside_a_group_stays_in_the_group() {
        // Tabs: a, x1, b, x2, x3 (x = in the group). New group order: x3, x1, x2.
        val all = listOf("a", "x1", "b", "x2", "x3")
        val out = reorderedWithin(all, listOf("x3", "x1", "x2")) { it.startsWith("x") }
        assertEquals(listOf("a", "x3", "b", "x1", "x2"), out)
        // Non-members keep their places exactly.
        assertEquals("a", out[0]); assertEquals("b", out[2])
        // A stale order (a member missing, a stranger present) neither loses nor adds tabs.
        val odd = reorderedWithin(all, listOf("x2", "zz", "a")) { it.startsWith("x") }
        assertEquals(all.toSet(), odd.toSet()); assertEquals(all.size, odd.size)
        assertEquals(listOf("a", "x2", "b", "x1", "x3"), odd)
    }

    @Test fun auto_scroll_near_edges() {
        val top = 100f; val bottom = 1100f; val edge = 96f
        assertEquals(0f, edgeScrollSpeed(600f, top, bottom, edge))
        assertEquals(-1f, edgeScrollSpeed(top, top, bottom, edge), 1e-6f)
        assertEquals(-1f, edgeScrollSpeed(top - 300f, top, bottom, edge), 1e-6f)   // past the edge: full speed, not more
        assertEquals(1f, edgeScrollSpeed(bottom + 300f, top, bottom, edge), 1e-6f)
        assertEquals(0.5f, edgeScrollSpeed(bottom - 48f, top, bottom, edge), 1e-6f)
        assertEquals(0f, edgeScrollSpeed(top + edge, top, bottom, edge), 1e-6f)
        assertEquals(0f, edgeScrollSpeed(500f, 0f, 0f, edge))       // not laid out yet
        assertEquals(0f, edgeScrollSpeed(5f, 0f, 1000f, 0f))        // no edge zone
    }

    @Test fun reorder_follows_the_grid_after_an_auto_scroll() {
        // The same grid scrolled up by 300px: the finger at the same screen point now means a later card.
        val g = grid(10)
        val scrolled = g.map { it?.translate(0f, -300f) }
        val p = Offset(rightEdge(g[3]).x, g[3]!!.center.y)
        assertEquals(3, reorderIndex(p, g, 0))
        val after = reorderIndex(p, scrolled, 0)
        assertTrue("got $after", after != null && after > 3)
    }

    // ---- clearing one site's data ----

    @Test fun clear_site_covers_its_own_hosts() {
        val hs = SiteData.hosts("www.Example.com.")
        assertTrue(hs.containsAll(listOf("www.example.com", "example.com", "m.example.com", "mobile.example.com")))
        assertTrue(SiteData.hosts("en.m.wikipedia.org").containsAll(listOf("en.m.wikipedia.org", "en.wikipedia.org")))
        val origins = SiteData.origins("example.com")
        assertTrue("https://example.com" in origins && "http://example.com" in origins && "https://www.example.com" in origins)
    }

    @Test fun clear_site_never_touches_other_sites() {
        for (h in listOf("example.com", "www.example.com", "m.example.com", "shop.example.com")) {
            for (x in SiteData.hosts(h)) {
                assertTrue("$h -> $x", x == "example.com" || x.endsWith(".example.com"))
            }
        }
        // Look-alikes are other sites.
        val hs = SiteData.hosts("example.com")
        assertFalse(hs.any { it.contains("notexample") || it.contains("example.com.") || it == "com" })
        // A bare ending must never be widened to every site under it.
        assertEquals(listOf("m.com"), SiteData.hosts("m.com"))
        assertEquals(listOf("www.co.uk"), SiteData.hosts("www.co.uk"))
        assertEquals(listOf("m.com.tr"), SiteData.hosts("m.com.tr"))
        assertFalse(SiteData.hosts("m.com").contains("mobile.com"))
        assertEquals(listOf("localhost"), SiteData.hosts("localhost"))
        assertTrue(SiteData.hosts("").isEmpty())
        assertTrue(SiteData.hosts("   ").isEmpty())
        // A real site on a country ending keeps its family.
        assertTrue(SiteData.hosts("www.bbc.co.uk").contains("bbc.co.uk"))
        assertTrue(SiteData.hosts("www.hurriyet.com.tr").contains("hurriyet.com.tr"))
        assertFalse(SiteData.hosts("www.hurriyet.com.tr").contains("com.tr"))
    }

    @Test fun size_shows_zero_after_clearing() {
        assertEquals("0 B", dataSize(0L))
        assertEquals("0 B", dataSize(-5L))
        assertEquals("1 KB", dataSize(1L))
    }

    // ---- page to card flight ----

    @Test fun flight_endpoints() {
        val page = Rect(0f, 80f, 1080f, 2000f)
        val card = Rect(560f, 900f, 1040f, 1550f)
        assertEquals(page, lerpRect(page, card, 0f))
        assertEquals(card, lerpRect(page, card, 1f))
        val mid = lerpRect(page, card, 0.5f)
        assertEquals((page.left + card.left) / 2f, mid.left, 1e-3f)
        assertEquals((page.bottom + card.bottom) / 2f, mid.bottom, 1e-3f)
        // A spring's overshoot carries on a little past the card instead of stopping dead.
        assertTrue(lerpRect(page, card, 1.05f).width < card.width)
        assertEquals(0f, morphCorner(0f, 50f)); assertEquals(50f, morphCorner(1f, 50f)); assertEquals(50f, morphCorner(1.2f, 50f))
        assertEquals(0f, morphCorner(-0.1f, 50f))
    }

    @Test fun tab_view_fades_and_settles_without_a_second_entrance() {
        assertEquals(0f, switcherAlpha(0f)); assertEquals(1f, switcherAlpha(1f)); assertEquals(1f, switcherAlpha(0.5f))
        assertEquals(0f, switcherAlpha(-0.2f)); assertEquals(1f, switcherAlpha(1.3f))
        // At the end of the flight the tab view is at its own size: the card is exactly where it was measured.
        assertEquals(1f, switcherScale(1f), 1e-6f)
        val r = Rect(100f, 200f, 300f, 500f)
        assertEquals(r, scaledAbout(r, Offset(540f, 1000f), 1f))
        val s = scaledAbout(r, Offset(540f, 1000f), 1.04f)
        assertTrue(s.width > r.width)
        val f = fallbackCard(Size(1080f, 2000f))
        assertEquals(540f, f.center.x, 1e-3f); assertEquals(1000f, f.center.y, 1e-3f)
        assertEquals(0.74f, f.width / f.height, 1e-3f)
    }

    // ---- toolbar icons ----

    @Test fun icons_end_up_the_same_optical_size() {
        val back = iconExtent(Icons.Rounded.ArrowBackIosNew)
        val add = iconExtent(Icons.Rounded.Add)
        val share = iconExtent(Icons.Rounded.Share)
        for (e in listOf(back, add, share)) assertTrue("$e", e in 0.1f..1f)
        // Whatever padding each drawing has, the scaled size is the same (unless clamped).
        val drawn = listOf(back, add, share).map { it * opticalScale(it) }
        for (d in drawn) assertEquals(0.78f, d, 0.02f)
        assertEquals(1.35f, opticalScale(0.01f), 1e-6f)
        assertEquals(0.75f, opticalScale(5f), 1e-6f)
    }
}
