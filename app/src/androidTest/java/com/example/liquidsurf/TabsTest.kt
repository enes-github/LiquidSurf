package com.example.liquidsurf

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.liquidsurf.Harness.instrumentation
import com.example.liquidsurf.Harness.settle
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.WebPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The tab engine, driven directly: opening, closing, undo, groups, private tabs, site rules. */
@RunWith(AndroidJUnit4::class)
class TabsTest {
    private lateinit var server: TestServer
    private var saved: List<SavedTab> = emptyList()
    private lateinit var model: BrowserModel

    private fun <T> main(block: () -> T): T {
        var out: Result<T>? = null
        instrumentation.runOnMainSync { out = runCatching(block) }
        return out!!.getOrThrow()
    }

    private fun newModel(restored: List<SavedTab> = emptyList()) = main {
        BrowserModel(Harness.context, restored = restored, onPersist = { tabs, _ -> saved = tabs })
    }

    private var screen: ActivityScenario<android.app.Activity>? = null

    /** Searching a page and going back need a web view that is really on screen. */
    private fun show(tab: BrowserTab) {
        screen = screen ?: ActivityScenario.launch(androidx.activity.ComponentActivity::class.java).let { @Suppress("UNCHECKED_CAST") (it as ActivityScenario<android.app.Activity>) }
        screen!!.onActivity { it.setContentView(tab.refreshLayout) }
        settle(600)
    }

    @Before fun start() {
        server = TestServer()
        Harness.prepare()
        main {
            SitePrefs.init(Harness.context.getSharedPreferences("t-site", 0).also { it.edit().clear().commit() })
            WebPrefs.javaScript = true
            WebPrefs.httpsOnly = false
        }
        model = newModel()
    }

    @After fun stop() {
        // Web views are heavy: left alive, a long run takes the emulator down.
        main { model.tabs.forEach { it.destroy() }; model.tabs.clear() }
        screen?.close()
        server.close()
    }

    private fun open(path: String, private: Boolean = false): BrowserTab = main { model.newTab(url = server.base + path, incognito = private) }
    private fun waitForTitle(tab: BrowserTab, title: String, seconds: Int = 8): Boolean {
        repeat(seconds * 10) { if (main { tab.title } == title) return true; settle(100) }
        return false
    }

    @Test fun closingATabBeforeTheCurrentOneKeepsYouOnYourTab() {
        val a = main { model.tabs.first() }
        open("/plain")
        val c = open("/article")
        main { model.selectTab(1) }
        val front = main { model.current }
        main { model.closeTab(a) }
        assertTrue("closing another tab must not switch tabs", main { model.current === front })
        assertTrue(main { c in model.tabs })
    }

    @Test fun closingTheCurrentTabShowsANeighbour() {
        open("/plain")
        main { model.closeTab(model.current!!) }
        assertNotNull(main { model.current })
    }

    @Test fun closingTheLastTabOpensAFreshOne() {
        main { model.closeTab(model.current!!) }
        assertEquals(1, main { model.tabs.size })
        assertTrue(main { model.current!!.isBlank })
    }

    @Test fun undoBringsTheTabBack() {
        val a = open("/plain")
        main { model.closeTab(a) }
        main { model.undoClose() }
        assertTrue(main { model.current === a })
    }

    @Test fun undoAfterClosingOneOfTwoGroupedTabsRestoresTheGroup() {
        val a = open("/plain")
        val b = open("/article")
        main { model.createGroup(a, b) }
        main { model.closeTab(b) }
        main { model.undoClose() }
        val groups = main { model.groups.map { it.id } }
        assertTrue("a tab must never point at a group that no longer exists", main { b.groupId == null || b.groupId in groups })
        assertEquals("undo should restore the pair", main { b.groupId }, main { a.groupId })
        assertNotNull(main { a.groupId })
    }

    @Test fun closeAllLeavesNoEmptyGroups() {
        val a = open("/plain")
        val b = open("/article")
        main { model.createGroup(a, b); model.closeAll() }
        assertEquals(0, main { model.groups.size })
    }

    @Test fun groupsCanBeRenamedPinnedAndDissolved() {
        val a = open("/plain")
        val b = open("/article")
        val group = main { model.createGroup(a, b)!! }
        main { model.renameGroup(group.id, "Reading"); model.togglePinGroup(group.id); model.setGroupColor(group.id, 3) }
        assertEquals("Reading", main { group.name })
        assertTrue(main { group.pinned })
        assertEquals(2, main { model.tabsInGroup(group.id).size })
        main { model.removeFromGroup(a) }
        assertEquals(0, main { model.groups.size })
        assertNull(main { b.groupId })
    }

    @Test fun duplicateCloseOthersAndReopen() {
        val a = open("/plain")
        val copy = main { model.duplicateTab(a) }
        assertEquals(main { a.url }, main { copy.url })
        main { model.closeOthers(a) }
        assertEquals(1, main { model.tabs.size })
        val closed = main { model.recentlyClosed.first() }
        main { model.reopenClosed(closed) }
        assertEquals(2, main { model.tabs.size })
    }

    @Test fun privateTabsAreNeverSavedOrRemembered() {
        open("/article", private = true)
        assertTrue(main { saved.none { it.url.endsWith("/article") } })
        main { model.closeTab(model.current!!); model.finalizeClose() }
        assertTrue(main { model.recentlyClosed.none { it.url.endsWith("/article") } })
    }

    @Test fun aRestoredTabKeepsJavaScriptOffForThatSite() {
        main { SitePrefs.set("127.0.0.1", SitePrefs.JS, SitePrefs.OFF) }
        val restored = newModel(listOf(SavedTab(server.base + "/js", "")))
        val tab = main { restored.current!! }
        assertTrue(waitForTitle(tab, "no-js"))
        assertFalse("JavaScript is off for this site", main { tab.webView.settings.javaScriptEnabled })
    }

    @Test fun changingSettingsKeepsJavaScriptOffForABlockedSite() {
        main { SitePrefs.set("127.0.0.1", SitePrefs.JS, SitePrefs.OFF) }
        val tab = open("/js")
        assertTrue(waitForTitle(tab, "no-js"))
        main { model.reapplyPrefs() }
        assertFalse(main { tab.webView.settings.javaScriptEnabled })
    }

    @Test fun pageStateAndBackWork() {
        val tab = open("/article")
        show(tab)
        assertTrue(waitForTitle(tab, "An Article"))
        main { tab.load(server.base + "/plain") }
        assertTrue(waitForTitle(tab, "Plain"))
        assertTrue(main { tab.goBackSmart() })
        assertTrue(waitForTitle(tab, "An Article"))
    }

    @Test fun findCountsMatches() {
        val tab = open("/plain")
        show(tab)
        assertTrue(waitForTitle(tab, "Plain"))
        main { tab.find("fox") }
        repeat(40) { if (main { tab.findMatches } == 3) return@repeat; settle(100) }
        assertEquals(3, main { tab.findMatches })
        main { tab.findNext(true); tab.clearFind() }
        assertEquals(0, main { tab.findMatches })
    }

    @Test fun readerOnlyTurnsOnWhenThereIsAnArticle() {
        val tab = open("/short")
        assertTrue(waitForTitle(tab, "Short"))
        main { tab.toggleReader() }
        settle(1200)
        assertFalse("reader must not claim to be on for a page with no article", main { tab.readerMode })
    }

    @Test fun loadingNothingDoesNothing() {
        val tab = open("/plain")
        assertTrue(waitForTitle(tab, "Plain"))
        main { tab.load("   ") }
        settle(800)
        assertEquals(server.base + "/plain", main { tab.url })
    }

    @Test fun desktopSiteChangesTheUserAgent() {
        val tab = open("/plain")
        val mobile = main { tab.webView.settings.userAgentString }
        main { tab.toggleDesktopSite() }
        assertFalse(main { tab.webView.settings.userAgentString } == mobile)
        main { tab.toggleDesktopSite() }
        assertEquals(mobile, main { tab.webView.settings.userAgentString })
        assertFalse(mobile.contains("; wv"))
    }
}
