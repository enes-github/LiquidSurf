package com.example.liquidsurf.hostile

import com.example.liquidsurf.ui.navPageShift
import com.example.liquidsurf.ui.navShotShift
import com.example.liquidsurf.web.BoundedLru
import com.example.liquidsurf.web.HistoryShots
import com.example.liquidsurf.web.NavPlan
import com.example.liquidsurf.web.NavTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Next-6: the back / forward swipe preview. */
@RunWith(RobolectricTestRunner::class)
class NavSwipeTest {
    private val urls = listOf("https://a.test/", "https://bounce.test/", "https://b.test/", "https://c.test/")
    private val bounce = { u: String -> u.contains("bounce") }

    @Test fun targets() {
        assertEquals(NavTarget.Page(2, urls[2], false), NavPlan.target(urls, 3, false, bounce, null, false, false))
        // A page that only redirected on is skipped.
        assertEquals(NavTarget.Page(0, urls[0], false), NavPlan.target(urls, 2, false, bounce, null, false, false))
        // From the right edge with a page ahead: forward; without one: still back.
        assertEquals(NavTarget.Page(3, urls[3], true), NavPlan.target(urls, 2, true, bounce, null, false, false))
        assertEquals(NavTarget.Page(2, urls[2], false), NavPlan.target(urls, 3, true, bounce, null, false, false))
        // Nothing behind: the opener, then the Start Page it came from, then out of the app.
        assertEquals(NavTarget.Opener(7L), NavPlan.target(urls, 0, false, bounce, 7L, true, false))
        assertEquals(NavTarget.Home, NavPlan.target(urls, 0, false, bounce, null, true, false))
        assertEquals(NavTarget.Leave, NavPlan.target(urls, 0, false, bounce, null, true, true))
        assertEquals(NavTarget.Leave, NavPlan.target(emptyList(), -1, true, bounce, null, false, false))
        // Only bounces behind: as if nothing were.
        assertEquals(NavTarget.Leave, NavPlan.target(listOf("https://bounce.test/", "https://x.test/"), 1, false, bounce, null, false, false))
        assertEquals(-1, NavPlan.backIndex(urls, 0, bounce)); assertEquals(-1, NavPlan.forwardIndex(urls, 3))
        assertEquals(3, NavPlan.backIndex(urls, 99, bounce))                     // an index past the end is safe
    }

    @Test fun follow_and_shifts() {
        assertEquals(0f, NavPlan.follow(-1f), 0f); assertEquals(0.9f, NavPlan.follow(2f), 1e-6f)
        val w = 1000f
        assertEquals(0f, navPageShift(0.5f, false, false, w), 0f)                  // nothing moves when not active
        assertEquals(500f, navPageShift(0.5f, false, true, w), 0f)                  // back: the page goes right with the finger
        assertEquals(-125f, navPageShift(0.5f, true, true, w), 0f)                  // forward: it moves a little aside
        assertEquals(-250f, navShotShift(0f, false, w), 0f); assertEquals(0f, navShotShift(1f, false, w), 0f)
        assertEquals(1000f, navShotShift(0f, true, w), 0f); assertEquals(0f, navShotShift(1f, true, w), 0f)
        // Continuous: no jump anywhere along the way.
        for (fw in listOf(false, true)) for (i in 1..100) {
            assertTrue(kotlin.math.abs(navPageShift(i / 100f, fw, true, w) - navPageShift((i - 1) / 100f, fw, true, w)) <= 10.01f)
            assertTrue(kotlin.math.abs(navShotShift(i / 100f, fw, w) - navShotShift((i - 1) / 100f, fw, w)) <= 10.01f)
        }
    }

    @Test fun memory_is_bounded() {
        val lru = BoundedLru<Int, String>(3)
        (1..3).forEach { lru.put(it, "v$it") }
        lru[1]                                   // used: kept
        assertEquals(listOf("v2"), lru.put(4, "v4"))
        assertEquals(listOf(1, 3, 4).toSet(), lru.keys().toSet())
        lru.removeIf { it > 2 }; assertEquals(listOf(1), lru.keys())
    }

    @Test fun pictures_full_near_small_far_within_budget() {
        val big = android.graphics.Bitmap.createBitmap(1080, 2000, android.graphics.Bitmap.Config.ARGB_8888)
        HistoryShots.forget(1L)
        // On entry 5: the page just behind (4) keeps its full picture, untouched; an older one (2) becomes small.
        HistoryShots.keep(HistoryShots.key(1L, 2, "https://a.test/"), 1L, 2, big)
        HistoryShots.keep(HistoryShots.key(1L, 4, "https://b.test/"), 1L, 4, big)
        HistoryShots.at(1L, 5)
        val near = HistoryShots.get(HistoryShots.key(1L, 4, "https://b.test/"))!!
        assertTrue(near === big)                                                     // the very same picture: 1:1, sharp
        val far = HistoryShots.get(HistoryShots.key(1L, 2, "https://a.test/"))!!
        assertEquals(HistoryShots.SMALL_WIDTH, far.width); assertEquals(android.graphics.Bitmap.Config.RGB_565, far.config)
        // Going back to 3: entry 2 is near again, but its picture stays as kept (small); 4 is still near.
        HistoryShots.at(1L, 3)
        assertTrue(HistoryShots.get(HistoryShots.key(1L, 4, "https://b.test/")) === big)
        // A different page at the same place in the history is not confused with it.
        assertNull(HistoryShots.get(HistoryShots.key(1L, 4, "https://other.test/")))
        HistoryShots.keep(HistoryShots.homeKey(2L), 2L, HistoryShots.HOME, big)
        HistoryShots.forget(1L)
        assertNull(HistoryShots.get(HistoryShots.key(1L, 4, "https://b.test/")))
        assertTrue(HistoryShots.get(HistoryShots.homeKey(2L)) != null)
        HistoryShots.forget(2L)
    }

    @Test fun budget_plan() {
        val mb = 1024L * 1024
        fun s(k: String, tab: Long, idx: Int, mbs: Long, full: Boolean, t: Long) = com.example.liquidsurf.web.ShotInfo(k, tab, idx, mbs * mb, full, t)
        val cur = mapOf(1L to 5, 2L to 1)
        val infos = listOf(
            s("a", 1, 4, 9, true, 10), s("b", 1, 6, 9, true, 11), s("c", 1, 2, 9, true, 1),
            s("d", 2, 0, 9, true, 2), s("e", 2, -1, 9, true, 3), s("f", 2, 7, 1, false, 0),
        )
        val p = HistoryShots.plan(infos, cur, 64 * mb)
        assertEquals(setOf("c"), p.shrink)                      // only the far full one shrinks
        assertTrue(p.drop.isEmpty())
        // Tight budget: the least recently used go, small ones first, then full ones.
        val tight = HistoryShots.plan(infos, cur, 30 * mb)
        assertEquals("f", tight.drop.first())
        assertTrue(infos.filter { it.key !in tight.drop }.sumOf { if (it.key in tight.shrink) it.bytes / 8 else it.bytes } <= 30 * mb)
        assertTrue(HistoryShots.near(s("x", 9, -1, 1, true, 0), emptyMap()))     // a Start Page picture is always near
        assertTrue(!HistoryShots.near(s("y", 9, 3, 1, true, 0), emptyMap()))     // unknown tab position: not near
        assertTrue(HistoryShots.plan(emptyList(), cur, 0).drop.isEmpty())
    }
}

/** Next-6: the current card's ring fades with the flight instead of blinking under a settling picture. */
class MorphRingTest {
    @Test fun ring_fades_smoothly_and_lands_full() {
        val f = { t: Float -> com.example.liquidsurf.ui.morphRingAlpha(t) }
        assertEquals(0f, f(0f), 0f); assertEquals(0f, f(0.3f), 0f); assertEquals(1f, f(1f), 0f)
        assertEquals(1f, f(1.04f), 0f)                         // a spring's overshoot past the card keeps it full
        var last = 0f
        for (i in 0..1000) { val v = f(i / 1000f); assertTrue(v >= last - 1e-6f); assertTrue(v - last < 0.01f); last = v }
    }
}

/** Next-8: about:blank entries (from the Start Page, Home, a new tab) are never a back or forward target. */
@RunWith(RobolectricTestRunner::class)
class HistoryTargetTest {
    private val none = { _: String -> false }
    private val bounce = { u: String -> u.contains("redirect") }

    @Test fun back_skips_blank_entries() {
        // Start Page between two pages: [A, about:blank, B] on B → back is A, not the black about:blank.
        val h = listOf("https://a.test/", "about:blank", "https://b.test/")
        assertEquals(0, NavPlan.backIndex(h, 2, none))
        assertEquals(NavTarget.Page(0, "https://a.test/", false), NavPlan.target(h, 2, false, none, null, true, false))
        // A new tab that started on about:blank: [about:blank, A] on A → nothing to go back to in the tab → its Start Page.
        val n = listOf("about:blank", "https://a.test/")
        assertEquals(-1, NavPlan.backIndex(n, 1, none))
        assertEquals(NavTarget.Home, NavPlan.target(n, 1, false, none, null, true, false))
        assertEquals(NavTarget.Leave, NavPlan.target(n, 1, false, none, null, false, false))
        assertEquals(NavTarget.Opener(3L), NavPlan.target(n, 1, false, none, 3L, true, false))
        // Several blanks and a redirect in a row: still the real page before them.
        val m = listOf("https://a.test/", "about:blank", "https://redirect.test/", "about:blank", "", "https://c.test/")
        assertEquals(0, NavPlan.backIndex(m, 5, bounce))
        // Other about: pages and upper case too.
        assertTrue(NavPlan.notAPage("ABOUT:BLANK")); assertTrue(NavPlan.notAPage("about:srcdoc")); assertTrue(NavPlan.notAPage("  "))
        assertTrue(!NavPlan.notAPage("https://about.test/")); assertTrue(!NavPlan.notAPage("https://a.test/about:blank"))
    }

    @Test fun forward_skips_blank_entries() {
        val h = listOf("https://a.test/", "about:blank", "https://b.test/")
        assertEquals(2, NavPlan.forwardIndex(h, 0))
        assertEquals(NavTarget.Page(2, "https://b.test/", true), NavPlan.target(h, 0, true, none, null, false, false))
        // Only blanks ahead: no forward; from the right edge that is a normal back.
        val t = listOf("https://a.test/", "https://b.test/", "about:blank")
        assertEquals(-1, NavPlan.forwardIndex(t, 1))
        assertEquals(NavTarget.Page(0, "https://a.test/", false), NavPlan.target(t, 1, true, none, null, false, false))
        assertEquals(-1, NavPlan.forwardIndex(t, -1)); assertEquals(-1, NavPlan.forwardIndex(emptyList(), 0))
    }

    @Test fun right_edge_goes_back_unless_asked_for() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getSharedPreferences("edge", 0)
        val s = com.example.liquidsurf.data.AppSettings(ctx)
        assertTrue(!s.rightEdgeForward)
        s.updateRightEdgeForward(true); assertTrue(com.example.liquidsurf.data.AppSettings(ctx).rightEdgeForward)
        s.updateRightEdgeForward(false)
        // Apps, updates, update page: back twice reaches the apps, never the update page again.
        val h = listOf("https://m.test/apps", "https://m.test/apps/a", "https://m.test/apps/a/1")
        val first = NavPlan.target(h, 2, false, none, null, false, false) as NavTarget.Page
        assertEquals(1, first.index)
        assertEquals(NavTarget.Page(0, h[0], false), NavPlan.target(h, first.index, false, none, null, false, false))
    }

    @Test fun on_the_start_page_back_reaches_the_page_before() {
        // On the about:blank Start Page entry itself: back goes to the real page before it.
        val h = listOf("https://a.test/", "https://b.test/", "about:blank")
        assertEquals(NavTarget.Page(1, "https://b.test/", false), NavPlan.target(h, 2, false, none, null, false, true))
    }
}
