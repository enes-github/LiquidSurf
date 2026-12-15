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

    @Test fun pictures_are_small_and_per_tab() {
        val big = android.graphics.Bitmap.createBitmap(1080, 2000, android.graphics.Bitmap.Config.ARGB_8888)
        repeat(HistoryShots.MAX + 5) { HistoryShots.keep(HistoryShots.key(1L, it, "https://p$it.test/"), big) }
        assertNull(HistoryShots.get(HistoryShots.key(1L, 0, "https://p0.test/")))                // oldest dropped
        val last = HistoryShots.get(HistoryShots.key(1L, HistoryShots.MAX + 4, "https://p${HistoryShots.MAX + 4}.test/"))!!
        assertEquals(HistoryShots.WIDTH, last.width); assertEquals(android.graphics.Bitmap.Config.RGB_565, last.config)
        // A different page at the same place in the history is not confused with it.
        assertNull(HistoryShots.get(HistoryShots.key(1L, HistoryShots.MAX + 4, "https://other.test/")))
        HistoryShots.keep(HistoryShots.homeKey(2L), big)
        HistoryShots.forget(1L)
        assertNull(HistoryShots.get(HistoryShots.key(1L, HistoryShots.MAX + 4, "https://p${HistoryShots.MAX + 4}.test/")))
        assertTrue(HistoryShots.get(HistoryShots.homeKey(2L)) != null)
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
