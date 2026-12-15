package com.example.liquidsurf.hostile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.liquidsurf.data.BrowserStore
import com.example.liquidsurf.ui.BarGesture
import com.example.liquidsurf.ui.BarItem
import com.example.liquidsurf.ui.BarPlan
import com.example.liquidsurf.ui.BarRow
import com.example.liquidsurf.ui.FoldStyle
import com.example.liquidsurf.ui.PressKind
import com.example.liquidsurf.ui.TabSlot
import com.example.liquidsurf.ui.barItems
import com.example.liquidsurf.ui.chipCorners
import com.example.liquidsurf.ui.edgeScrollSpeed
import com.example.liquidsurf.ui.foldRow
import com.example.liquidsurf.ui.keepInView
import com.example.liquidsurf.ui.lerpRect
import com.example.liquidsurf.ui.movedEntries
import com.example.liquidsurf.ui.pressKind
import com.example.liquidsurf.ui.reorderIndex
import com.example.liquidsurf.ui.reorderSection
import com.example.liquidsurf.ui.reorderedWithin
import com.example.liquidsurf.ui.sketchParts
import com.example.liquidsurf.ui.tabOuterRadius
import com.example.liquidsurf.ui.tabSlots
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Batch 2 items 1-3: bar look × address bar position × tab bar position, the tab bar's order, corners and gestures. */
@RunWith(RobolectricTestRunner::class)
class BarPlanTest {

    private val all = buildList {
        for (docked in listOf(false, true)) for (top in listOf(false, true)) for (tabBar in listOf(false, true)) for (below in listOf(false, true))
            add(BarPlan(docked, top, tabBar, below))
    }

    @Test fun every_combination_has_each_row_exactly_once() {
        for (p in all) {
            val rows = p.addressPart + p.buttonPart
            assertEquals(p.toString(), 1, rows.count { it == BarRow.ADDRESS })
            assertEquals(p.toString(), 1, rows.count { it == BarRow.BUTTONS })
            assertEquals(p.toString(), if (p.tabBar) 1 else 0, rows.count { it == BarRow.TABS })
            // The tab bar always sits right next to the address bar, on the chosen side.
            if (p.tabBar) {
                val a = p.addressPart.indexOf(BarRow.ADDRESS); val t = p.addressPart.indexOf(BarRow.TABS)
                assertEquals(p.toString(), if (p.tabsBelow) a + 1 else a - 1, t)
            }
            // Top: the buttons are a part of their own at the bottom; bottom: they are the bar's last row.
            if (p.top) { assertEquals(listOf(BarRow.BUTTONS), p.buttonPart); assertFalse(BarRow.BUTTONS in p.addressPart) }
            else { assertTrue(p.buttonPart.isEmpty()); assertEquals(BarRow.BUTTONS, p.addressPart.last()) }
        }
    }

    @Test fun default_is_todays_bar() {
        val p = BarPlan.of(0, 0, false, 0)
        assertEquals(BarPlan(), p)
        assertEquals(listOf(BarRow.ADDRESS, BarRow.BUTTONS), p.addressPart)
        assertEquals(FoldStyle.ONE_LINE, p.fold)
        assertEquals(-1, p.revealDirection)
        assertFalse(p.tabsInButtonRow)
        assertEquals(126f, p.bottomRoom(home = false))
    }

    @Test fun corner_matrix() {
        for (p in all) {
            val first = p.addressPart.first(); val last = p.addressPart.last()
            assertEquals(p.toString(), p.tabBar && first == BarRow.TABS, p.tabsOuterTop)
            assertEquals(p.toString(), p.tabBar && last == BarRow.TABS, p.tabsOuterBottom)
            assertFalse("never both: $p", p.tabsOuterTop && p.tabsOuterBottom)
        }
        // Bottom bar, tabs below the address: buttons are under them, so they touch no outer edge.
        val mid = BarPlan(top = false, tabBar = true, tabsBelow = true)
        assertFalse(mid.tabsOuterTop || mid.tabsOuterBottom)
        // Top bar, tabs below: the tab bar is the top part's bottom row.
        assertTrue(BarPlan(top = true, tabBar = true, tabsBelow = true).tabsOuterBottom)
        // Above the address bar it is the bar's top row, at the bottom and at the top alike.
        assertTrue(BarPlan(top = false, tabBar = true).tabsOuterTop)
        assertTrue(BarPlan(top = true, tabBar = true).tabsOuterTop)
    }

    @Test fun chip_corners_take_the_bar_radius_only_at_outer_ends() {
        val c = chipCorners(0, 5, outerTop = true, outerBottom = false, outer = 17f, inner = 10f)
        assertEquals(17f, c.topStart); assertEquals(10f, c.topEnd); assertEquals(10f, c.bottomStart); assertEquals(10f, c.bottomEnd)
        val l = chipCorners(4, 5, outerTop = true, outerBottom = false, outer = 17f, inner = 10f)
        assertEquals(17f, l.topEnd); assertEquals(10f, l.topStart)
        val b = chipCorners(4, 5, outerTop = false, outerBottom = true, outer = 17f, inner = 10f)
        assertEquals(17f, b.bottomEnd); assertEquals(10f, b.topEnd)
        // One chip alone takes both ends.
        val one = chipCorners(0, 1, true, false, 17f, 10f)
        assertEquals(17f, one.topStart); assertEquals(17f, one.topEnd)
        // A middle chip is small all round; an outer radius smaller than the inner one never shrinks a corner.
        assertEquals(10f, chipCorners(2, 5, true, true, 17f, 10f).topStart)
        assertEquals(10f, chipCorners(0, 5, true, false, 2f, 10f).topStart)
    }

    @Test fun outer_radius_is_concentric_and_capped() {
        assertEquals(17f, tabOuterRadius(30f, 7f, 34f, docked = false))       // 23 capped at half a chip
        assertEquals(13f, tabOuterRadius(20f, 7f, 34f, docked = false))
        assertEquals(0f, tabOuterRadius(30f, 7f, 34f, docked = true))
        assertEquals(0f, tabOuterRadius(5f, 7f, 34f, docked = false))         // never negative
    }

    @Test fun only_the_address_pill_starts_tabs_or_hiding() {
        for (p in all) {
            for (g in listOf(BarGesture.TAB_SWIPE, BarGesture.TABS_REVEAL, BarGesture.HIDE)) {
                assertTrue(p.owns(BarRow.ADDRESS, g))
                assertFalse("tab bar must not $g in $p", p.owns(BarRow.TABS, g))
                assertFalse(p.owns(BarRow.BUTTONS, g))
            }
            assertTrue(p.owns(BarRow.TABS, BarGesture.TAB_BAR_SCROLL)); assertTrue(p.owns(BarRow.TABS, BarGesture.TAB_BAR_DRAG))
            assertFalse(p.owns(BarRow.ADDRESS, BarGesture.TAB_BAR_DRAG))
        }
    }

    @Test fun vertical_intent_follows_the_bar_position() {
        val bottom = BarPlan(top = false); val top = BarPlan(top = true)
        assertEquals(1, bottom.verticalIntent(-40f))   // up from the bottom: tabs
        assertEquals(-1, bottom.verticalIntent(40f))   // down: hide
        assertEquals(1, top.verticalIntent(40f))       // down from the top: tabs
        assertEquals(-1, top.verticalIntent(-40f))     // up: hide
        assertEquals(0, top.verticalIntent(0f))
        assertEquals(-bottom.revealDirection, bottom.hideDirection)
        assertEquals(-top.revealDirection, top.hideDirection)
    }

    @Test fun fold_rows_away_from_their_side() {
        val (h1, o1) = foldRow(40f, 1f, aboveAddress = true)
        assertEquals(40f, h1); assertEquals(0f, o1)
        val (h0, o0) = foldRow(40f, 0f, aboveAddress = true)
        assertEquals(0f, h0); assertEquals(-40f, o0)       // above: slides up out of its shrinking box
        val (hb, ob) = foldRow(40f, 0.5f, aboveAddress = false)
        assertEquals(20f, hb); assertEquals(0f, ob)       // below: cut from the bottom
        assertEquals(0f, foldRow(40f, -2f, true).first)    // a spring past folded stays folded
        assertEquals(40f, foldRow(40f, 3f, false).first)
        // Docked folds by sliding away; floating to one line.
        assertEquals(FoldStyle.SLIDE_AWAY, BarPlan(docked = true).fold)
        assertTrue(BarPlan(docked = true).floatingOnly && BarPlan(docked = true).tabsInButtonRow)
    }

    @Test fun bottom_room_per_layout() {
        for (p in all) for (home in listOf(false, true)) assertTrue("$p $home", p.bottomRoom(home) >= 0f)
        assertEquals(0f, BarPlan(top = true).bottomRoom(home = true))          // floating buttons slide away on the Start Page
        assertTrue(BarPlan(tabBar = true).bottomRoom(false) > BarPlan().bottomRoom(false))
        assertEquals(BarPlan().bottomRoom(true), BarPlan(tabBar = true).bottomRoom(true))   // floating: no tab row on the Start Page (owner, Next-6)
        assertTrue(BarPlan(docked = true, tabBar = true).bottomRoom(true) > BarPlan(docked = true).bottomRoom(true))
    }

    @Test fun keep_in_view_scrolls_only_as_needed() {
        // Chips 100 wide, gap 10, viewport 300, 10 chips (content 1090).
        assertEquals(0f, keepInView(0, 100f, 10f, 300f, 0f, 10))
        assertEquals(0f, keepInView(1, 100f, 10f, 300f, 0f, 10))
        assertEquals(540f - 300f, keepInView(4, 100f, 10f, 300f, 0f, 10))       // its end comes into view
        assertEquals(220f, keepInView(2, 100f, 10f, 300f, 500f, 10))             // scrolled past: back to its start
        assertEquals(790f, keepInView(9, 100f, 10f, 300f, 0f, 10))               // last: never past the end
        assertEquals(123f, keepInView(-1, 100f, 10f, 300f, 123f, 10))
        assertEquals(0f, keepInView(0, 100f, 10f, 300f, 0f, 1))
    }

    // ---- one order for the tab view and the tab bar ----

    private data class T(val id: Long, val group: Long? = null, val pinned: Boolean = false)
    private data class G(val id: Long, val pinned: Boolean = false)

    private fun slots(tabs: List<T>, groups: List<G>) =
        tabSlots(tabs, { it.group }, { id -> groups.firstOrNull { it.id == id } }, { it.pinned }, { it.pinned })

    @Test fun shared_order_groups_once_pinned_first() {
        val g = G(7)
        val tabs = listOf(T(1), T(2, 7), T(3), T(4, 7), T(5, pinned = true))
        val s = slots(tabs, listOf(g))
        assertEquals(listOf<TabSlot<T, G>>(TabSlot.One(T(5, pinned = true)), TabSlot.One(T(1)), TabSlot.Many(g), TabSlot.One(T(3))), s)
    }

    @Test fun tabs_of_a_vanished_group_all_stay_visible() {
        val tabs = listOf(T(1, 99), T(2, 99), T(3))
        val s = slots(tabs, emptyList())
        assertEquals(3, s.size)    // before: only the first tab of a missing group was shown
    }

    @Test fun bar_items_open_a_group_in_place() {
        val g = G(7)
        val tabs = listOf(T(1), T(2, 7), T(3, 7), T(4))
        val s = slots(tabs, listOf(g))
        val closed = barItems(s, { it.id }, { gg -> tabs.filter { it.group == gg.id } }, emptySet())
        assertEquals(4, closed.size)   // 1, group, 4, ＋
        assertEquals(BarItem.New, closed.last())
        val open = barItems(s, { it.id }, { gg -> tabs.filter { it.group == gg.id } }, setOf(7L))
        assertEquals(6, open.size)
        assertEquals(BarItem.Tab(T(2, 7), 7L), open[2]); assertEquals(BarItem.Tab(T(3, 7), 7L), open[3])
    }

    @Test fun reorder_in_the_bar_then_open_the_switcher_lands_on_the_new_slot() {
        val tabs = listOf(T(1), T(2), T(3), T(4))
        val s = slots(tabs, emptyList())
        // In the bar, tab 1 is dragged to the end.
        val moved = movedEntries(s.map { listOf((it as TabSlot.One).tab) }, 0, 3)
        assertEquals(listOf(T(2), T(3), T(4), T(1)), moved)
        // The tab view builds its cards from the same order: tab 1's card is now the 4th.
        val after = slots(moved, emptyList())
        assertEquals(3, after.indexOf(TabSlot.One(T(1))))
    }

    @Test fun bar_reorder_keeps_the_other_modes_tabs_in_place() {
        // Private tabs (p) are not in the normal tab bar: moving normal tabs never moves them.
        val all = listOf("a", "p1", "b", "c", "p2")
        val normalOrder = listOf("c", "a", "b")
        val out = reorderedWithin(all, normalOrder) { !it.startsWith("p") }
        assertEquals(listOf("c", "p1", "a", "b", "p2"), out)
    }

    @Test fun a_group_chip_moves_as_one_unit_and_pinned_stay_first() {
        val pinned = listOf(true, false, false)  // pinned tab, a group, a tab
        assertEquals(1..2, reorderSection(pinned, 1))
        val entries = listOf(listOf("pin"), listOf("g1", "g2"), listOf("x"))
        assertEquals(listOf("pin", "x", "g1", "g2"), movedEntries(entries, 1, 2))
    }

    @Test fun drag_near_the_bar_ends_scrolls_it() {
        val w = 1000f; val edge = 44f
        assertTrue(edgeScrollSpeed(5f, 0f, w, edge) < 0f)
        assertTrue(edgeScrollSpeed(995f, 0f, w, edge) > 0f)
        assertEquals(0f, edgeScrollSpeed(500f, 0f, w, edge))
        // With the row scrolled, the same finger point means a later chip.
        val chips = List(10) { i -> Rect(i * 110f, 0f, i * 110f + 100f, 1f) as Rect? }
        val scrolled = chips.map { it?.translate(-330f, 0f) }
        val at = Offset(950f, 0.5f)
        val before = reorderIndex(at, chips, 0, groups = false)
        val after = reorderIndex(at, scrolled, 0, groups = false)
        assertTrue("$before -> $after", after != null && before != null && after > before)
    }

    @Test fun scroll_versus_drag() {
        // A sideways move before the hold completes is the row's scroll (never a drag); holding still lifts the chip.
        assertEquals(PressKind.SWIPE_CLOSE, pressKind(30f, 0f, 20f, heldOut = false, released = false))
        assertEquals(PressKind.LIFT, pressKind(3f, 2f, 20f, heldOut = true, released = false))
    }

    @Test fun flight_target_moving_mid_animation_never_jumps() {
        val page = Rect(0f, 0f, 1000f, 2000f)
        val oldCard = Rect(100f, 800f, 400f, 1200f)
        val newCard = Rect(600f, 800f, 900f, 1200f)
        // The card slides from its old slot to the new one: the flight's rectangle follows it continuously.
        var prev = lerpRect(page, oldCard, 0.6f)
        for (k in 1..20) {
            val slot = lerpRect(oldCard, newCard, k / 20f)
            val now = lerpRect(page, slot, 0.6f)
            assertTrue(kotlin.math.abs(now.left - prev.left) <= 0.6f * 25f + 0.01f)
            prev = now
        }
        assertEquals(lerpRect(page, newCard, 1f), newCard)
    }

    @Test fun sketch_pieces_stay_on_the_page_in_every_layout() {
        for (top in listOf(0f, 0.5f, 1f)) for (tabs in listOf(0f, 1f)) for (below in listOf(0f, 1f)) for (dock in listOf(0f, 1f)) {
            val s = sketchParts(100f, 160f, top, tabs, below, dock)
            for (r in listOf(s.addressPart, s.pill, s.buttons)) {
                assertTrue("$r", r.left >= -0.01f && r.right <= 100.01f && r.top >= -0.01f && r.bottom <= 160.01f)
            }
            assertTrue(s.pill.top >= s.addressPart.top - 0.01f && s.pill.bottom <= s.addressPart.bottom + 0.01f)
            if (tabs == 1f) assertFalse("tabs overlap the pill", s.tabs.overlaps(s.pill) && s.tabs.intersect(s.pill).height > 0.5f)
        }
    }

    // ---- settings ----

    @Test fun bar_settings_sync_with_range_checks() {
        val store = BrowserStore(RuntimeEnvironment.getApplication())
        val s = store.settings
        s.updateBarLook(1); s.updateBarTop(1); s.updateTabBar(true); s.updateTabBarBelow(1); s.updateTabBarClose(1)
        val out = s.exported().toMap()
        for (k in listOf("barLook", "barTop", "tabBar", "tabBarBelow", "tabBarClose")) assertTrue(k, k in out)
        s.resetToolbar()
        assertEquals(0, s.barLook); assertEquals(0, s.barTop); assertFalse(s.tabBar)
        fun rec(k: String, t: String, v: Any) = JSONObject().put("key", k).put("value", JSONObject().put("t", t).put("v", v))
        s.applySync(listOf(rec("barLook", "i", 7), rec("barTop", "i", -1), rec("tabBar", "i", 1), rec("tabBarBelow", "b", true)))
        assertEquals(0, s.barLook); assertEquals(0, s.barTop); assertFalse(s.tabBar); assertEquals(0, s.tabBarBelow)
        s.applySync(listOf(rec("barLook", "i", 1), rec("barTop", "i", 1), rec("tabBar", "b", true), rec("tabBarBelow", "i", 1), rec("tabBarClose", "i", 1)))
        assertEquals(1, s.barLook); assertEquals(1, s.barTop); assertTrue(s.tabBar); assertEquals(1, s.tabBarBelow); assertEquals(1, s.tabBarClose)
        // An unknown setting from a newer version is ignored.
        s.applySync(listOf(rec("barShape", "i", 3)))
        assertEquals(1, s.barLook)
    }
}
