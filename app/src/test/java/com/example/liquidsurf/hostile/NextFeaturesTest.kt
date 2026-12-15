package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.BarAction
import com.example.liquidsurf.data.BrowserStore
import com.example.liquidsurf.data.QuickAction
import com.example.liquidsurf.data.ToolbarConfig
import com.example.liquidsurf.ui.dataSize
import com.example.liquidsurf.ui.matchRanges
import com.example.liquidsurf.ui.matchTabs
import com.example.liquidsurf.ui.revealLift
import com.example.liquidsurf.ui.revealOpens
import com.example.liquidsurf.ui.revealProgress
import com.example.liquidsurf.ui.revealScale
import com.example.liquidsurf.ui.slotAt
import com.example.liquidsurf.ui.stepZoom
import com.example.liquidsurf.ui.swipeDecision
import com.example.liquidsurf.web.AdBlock
import com.example.liquidsurf.web.BlockedCounter
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.StaleInfo
import com.example.liquidsurf.web.staleOf
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The four LiquidSurf Next features, attacked: toolbar slots and migration, gestures, per-site prefs, tab age and search. */
@RunWith(RobolectricTestRunner::class)
class NextFeaturesTest {
    private val app get() = RuntimeEnvironment.getApplication()

    // ---- Customize Toolbar

    @Test fun theOldMiddleButtonMovesIntoTheMiddleSlot() {
        assertEquals(listOf(BarAction.BACK, BarAction.FORWARD, BarAction.HOME, BarAction.SHARE), ToolbarConfig.slots("", 0))
        assertEquals(BarAction.NEW_TAB, ToolbarConfig.slots(null, 1)[2])
        assertEquals(BarAction.BOOKMARK, ToolbarConfig.slots("", 2)[2])
        assertEquals("Reload lives in the address bar", BarAction.HOME, ToolbarConfig.slots("", 3)[2])
        assertEquals(BarAction.HOME, ToolbarConfig.slots("", 99)[2])
        // Once customised, the old setting no longer matters.
        assertEquals(BarAction.FIND, ToolbarConfig.slots("back,forward,find,share", 2)[2])
    }

    @Test fun reloadIsNeverAToolbarButton() {
        assertFalse(BarAction.entries.any { it.id == "reload" })
        assertEquals(ToolbarConfig.SLOTS, ToolbarConfig.slots("reload,reload,back", 0).size)
        assertFalse(ToolbarConfig.slots("reload,back,forward,share", 0).any { it.id == "reload" })
    }

    @Test fun aDamagedOrForeignListIsRepaired() {
        for (bad in listOf("back,back,back,back", ",,,", "zzz,share", "share", "back,forward,home,share,find,reader", "Back,FORWARD", "  home , find  ")) {
            val s = ToolbarConfig.slots(bad, 0)
            assertEquals(bad, ToolbarConfig.SLOTS, s.size)
            assertEquals(bad, s.size, s.toSet().size)
        }
        assertEquals(listOf(BarAction.HOME, BarAction.FIND), ToolbarConfig.slots("  home , find  ", 0).take(2))
    }

    @Test fun droppingAButtonNeverDuplicatesIt() {
        val start = ToolbarConfig.DEFAULT_SLOTS
        val a = ToolbarConfig.place(start, 2, BarAction.FIND)
        assertEquals(BarAction.FIND, a[2]); assertEquals(4, a.toSet().size)
        val b = ToolbarConfig.place(a, 0, BarAction.SHARE)          // Share was in slot 3: they swap
        assertEquals(BarAction.SHARE, b[0]); assertEquals(BarAction.BACK, b[3]); assertEquals(4, b.toSet().size)
        assertEquals(b, ToolbarConfig.place(b, 0, BarAction.SHARE)) // same place: unchanged
        assertEquals(b, ToolbarConfig.place(b, -1, BarAction.HOME)) // nowhere: unchanged
        assertEquals(b, ToolbarConfig.place(b, 4, BarAction.HOME))
        assertEquals(b, ToolbarConfig.slots(ToolbarConfig.encodeSlots(b), 0))
    }

    @Test fun theMenusQuickRowKeepsFourDistinct() {
        assertEquals(ToolbarConfig.DEFAULT_QUICK, ToolbarConfig.quick(""))
        val q = ToolbarConfig.placeQuick(ToolbarConfig.DEFAULT_QUICK, 1, QuickAction.FIND)
        assertEquals(QuickAction.FIND, q[1]); assertEquals(4, q.toSet().size)
        val r = ToolbarConfig.placeQuick(q, 3, QuickAction.FIND)    // swap, not duplicate
        assertEquals(4, r.toSet().size); assertEquals(QuickAction.FIND, r[3])
        assertEquals(4, ToolbarConfig.quick("find,find,nonsense").size)
        assertEquals(r, ToolbarConfig.quick(ToolbarConfig.encodeQuick(r)))
    }

    @Test fun toolbarChoicesPersistSyncAndReset() {
        val s = BrowserStore(app).settings
        s.updateBarMiddleButton(1)
        assertEquals(BarAction.NEW_TAB, s.barSlots[2])
        s.updateToolbarSlots(ToolbarConfig.place(s.barSlots, 0, BarAction.READER))
        s.updateHoldTabs(1); s.updateHoldAddress(2); s.updateSwipeUpTabs(false)
        val again = BrowserStore(app).settings
        assertEquals(BarAction.READER, again.barSlots[0]); assertEquals(BarAction.NEW_TAB, again.barSlots[2])
        assertEquals(1, again.holdTabs); assertEquals(2, again.holdAddress); assertFalse(again.swipeUpTabs)
        // Synced: exported, and taken from another device (but only values that fit).
        val names = again.exported().map { it.first }
        assertTrue("toolbarSlots" in names && "holdTabs" in names && "swipeUpTabs" in names)
        again.applySync(listOf(
            JSONObject().put("key", "toolbarSlots").put("value", JSONObject().put("t", "s").put("v", "find,translate,home,share")),
            JSONObject().put("key", "holdTabs").put("value", JSONObject().put("t", "i").put("v", 9)),          // out of range: skipped
        ))
        assertEquals(BarAction.FIND, again.barSlots[0]); assertEquals(1, again.holdTabs)
        again.resetToolbar()
        assertEquals(ToolbarConfig.DEFAULT_SLOTS, again.barSlots); assertEquals(0, again.holdTabs); assertEquals(ToolbarConfig.DEFAULT_QUICK, again.quickRow)
    }

    @Test fun aDropLandsOnTheSlotUnderTheFinger() {
        val rects = mapOf(0 to androidx.compose.ui.geometry.Rect(0f, 0f, 100f, 60f), 1 to androidx.compose.ui.geometry.Rect(110f, 0f, 210f, 60f))
        assertEquals(1, slotAt(androidx.compose.ui.geometry.Offset(150f, 30f), rects))
        assertEquals(-1, slotAt(androidx.compose.ui.geometry.Offset(105f, 30f), rects))    // between slots
        assertEquals(-1, slotAt(androidx.compose.ui.geometry.Offset(50f, 90f), rects))
    }

    // ---- Swipe up for tabs, without breaking the other gestures

    @Test fun swipeUpOpensOnlyOnADeliberateMove() {
        val d = 780f; val fling = 2700f
        assertFalse(revealOpens(20f, 9000f, d, fling))                 // a slip, however fast
        assertFalse(revealOpens(200f, 0f, d, fling))                   // a quarter of the way, slowly: springs back
        assertTrue(revealOpens(280f, 0f, d, fling))                    // past a third
        assertTrue(revealOpens(60f, 3000f, d, fling))                  // a flick
        assertFalse(revealOpens(-100f, 5000f, d, fling))               // downwards is not up
        assertEquals(0f, revealProgress(-50f, d)); assertEquals(1f, revealProgress(5000f, d)); assertEquals(0.5f, revealProgress(390f, d), 1e-6f)
        assertEquals(1f, revealScale(0f)); assertEquals(0.55f, revealScale(1f), 1e-6f); assertEquals(0f, revealLift(-3f))
    }

    @Test fun sidewaysSwipesStillSwitchTabs() {
        // The horizontal decision is untouched by the new vertical one.
        assertEquals(1, swipeDecision(-400f, -100f, 1080f, 1800f, canPrev = true, canNext = true))
        assertEquals(0, swipeDecision(-30f, -100f, 1080f, 1800f, canPrev = true, canNext = true))
    }

    // ---- Site panel

    @Test fun blockedCountsAreKeptPerSite() {
        val b = BlockedCounter()
        repeat(3) { b.count("news.example") }
        assertEquals(3, b.on("news.example")); assertEquals(3, b.on("www.news.example"))
        assertEquals(0, b.on("other.example"))
        b.count("other.example")                                    // the tab moved on: a new count
        assertEquals(1, b.on("other.example")); assertEquals(0, b.on("news.example"))
        assertEquals(0, b.on(null))
        // From many threads at once.
        val t = (1..8).map { Thread { repeat(500) { b.count("other.example") } } }; t.forEach(Thread::start); t.forEach(Thread::join)
        assertEquals(4001, b.on("other.example"))
    }

    @Test fun textSizeStepsStayInRange() {
        assertEquals(110, stepZoom(100, 1)); assertEquals(90, stepZoom(100, -1))
        assertEquals(200, stepZoom(200, 1)); assertEquals(50, stepZoom(50, -1))
        assertEquals(120, stepZoom(115, 1))                          // off-grid values snap to the 10s
        assertEquals(50, stepZoom(10, 5))                           // far below the range: the smallest size
        assertEquals("0 KB", dataSize(0)); assertEquals("1 KB", dataSize(1)); assertEquals("2.4 MB", dataSize((2.4 * 1024 * 1024).toLong()))
    }

    @Test fun adBlockingCanBeSwitchedOffForOneSite() {
        SitePrefs.init(app.getSharedPreferences("sitepanel-test", 0))
        com.example.liquidsurf.web.WebPrefs.adBlock = true
        assertTrue(AdBlock.enabledFor("news.example"))
        SitePrefs.set("news.example", SitePrefs.ADS, SitePrefs.OFF)
        assertFalse(AdBlock.enabledFor("news.example")); assertFalse(AdBlock.enabledFor("www.news.example"))
        assertTrue(AdBlock.enabledFor("other.example"))
        SitePrefs.set("news.example", SitePrefs.ADS, SitePrefs.ON)
        assertTrue(AdBlock.enabledFor("news.example"))
        SitePrefs.set("news.example", SitePrefs.ZOOM, stepZoom(100, 1))
        assertEquals(110, SitePrefs.get("www.news.example", SitePrefs.ZOOM))
    }

    // ---- Tab search and "Close Tabs Older Than a Week"

    @Test fun onlyTabsUnusedForAWeekAreOld() {
        val now = 1_000_000_000_000L; val day = 86_400_000L
        data class T(val name: String, val used: Long, val front: Boolean = false, val pinned: Boolean = false, val private: Boolean = false)
        val tabs = listOf(
            T("old", now - 8 * day), T("week", now - 7 * day + 1), T("exactly", now - 7 * day), T("fresh", now - day),
            T("unknown", 0), T("front", now - 30 * day, front = true), T("pinned", now - 30 * day, pinned = true),
            T("private", now - 30 * day, private = true), T("future", now + day),
        )
        val stale = staleOf(tabs, now, 7) { StaleInfo(it.used, it.front, it.pinned, it.private) }.map { it.name }
        assertEquals(listOf("old"), stale)
        assertEquals(emptyList<T>(), staleOf(emptyList<T>(), now, 7) { StaleInfo(0, false, false, false) })
    }

    @Test fun searchFindsTitlesAndAddressesAndHighlightsEveryMatch() {
        val tabs = listOf("Wikipedia · Istanbul" to "https://en.wikipedia.org/wiki/Istanbul", "Bosphorus" to "https://en.wikipedia.org/wiki/Bosphorus",
            "Fandom wikis" to "https://fandom.com", "News" to "https://news.example", "İstanbul hava" to "https://hava.example")
        assertEquals(listOf(0, 1, 2), matchTabs(tabs, "WIKI"))
        assertEquals(tabs.indices.toList(), matchTabs(tabs, "   "))
        assertEquals(emptyList<Int>(), matchTabs(tabs, "zzz"))
        assertEquals(listOf(4), matchTabs(tabs, "hava"))
        assertEquals(listOf(0..3, 9..12), matchRanges("wikiXXXXXwiki", "wiki"))
        assertEquals(listOf(0..1, 2..3), matchRanges("aaaa", "aa"))                         // no overlaps
        assertEquals(emptyList<IntRange>(), matchRanges("abc", ""))
    }

    @Test fun closingOldTabsCanBeUndoneInPlace() {
        val m = BrowserModel(app)
        val a = m.newTab(url = "https://a.example/"); val b = m.newTab(url = "https://b.example/")
        val c = m.newTab(url = "https://c.example/"); val d = m.newTab(url = "https://d.example/")
        m.selectTab(m.tabs.indexOf(d))
        val week = 8 * 86_400_000L
        a.used = System.currentTimeMillis() - week; c.used = System.currentTimeMillis() - week
        val stale = m.staleTabs()
        assertEquals(setOf(a, c), stale.toSet())
        val before = m.tabs.map { it.url }
        val batch = m.closeForUndo(stale)
        assertEquals(before.size - 2, m.tabs.size)
        assertTrue(m.recentlyClosed.any { it.url == a.url })
        m.undoClose(batch)
        assertEquals(before, m.tabs.map { it.url })                                            // back in their places
        assertEquals("https://d.example/", m.current?.url)                                       // the front tab stays in front
        assertFalse(m.recentlyClosed.any { it.url == a.url })
        assertTrue(m.tabs.first { it.url == a.url }.used < System.currentTimeMillis() - week / 2)  // still old
        m.tabs.toList().forEach { it.destroy() }
    }
}
