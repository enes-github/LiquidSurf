package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.SavedGroup
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.data.SharedTabs
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.WebPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper

/** Tab management (groups, pinning, closing, undo, restore, swiping between tabs) on Robolectric's WebView. */
@RunWith(RobolectricTestRunner::class)
class BrowserModelHostileTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private var persisted: Pair<List<SavedTab>, Int>? = null
    private var persistedGroups: List<SavedGroup> = emptyList()
    private val history = ArrayList<Pair<String, String>>()

    @Before fun setUp() { WebPrefs.homepage = ""; WebPrefs.newTabMode = 0; WebPrefs.searchEngineIndex = 0 }
    @After fun tearDown() { WebPrefs.homepage = ""; WebPrefs.newTabMode = 0 }

    private fun model(restored: List<SavedTab> = emptyList(), index: Int = 0, groups: List<SavedGroup> = emptyList(), olderDays: Int = 0) =
        BrowserModel(app, restored, index, groups,
            onPersistGroups = { persistedGroups = it }, onHistory = { u, t -> history += u to t },
            onPersist = { tabs, i -> persisted = tabs to i }, olderAfterDays = olderDays)

    private fun BrowserModel.open(vararg urls: String): List<BrowserTab> = urls.map { newTab(url = it) }

    @Test fun startsWithOneBlankTab() {
        val m = model()
        assertEquals(1, m.tabs.size)
        assertTrue(m.current!!.isBlank)
    }

    @Test fun newTabLoadsAndSelects() {
        val m = model()
        val t = m.newTab(url = "example.com")
        assertSame(t, m.current)
        assertEquals("https://example.com", t.url)
        val bg = m.newTab(url = "b.com", select = false)
        assertSame(t, m.current); assertTrue(bg in m.tabs)
    }

    @Test fun newTabOpensTheHomepageWhenAsked() {
        WebPrefs.newTabMode = 1; WebPrefs.homepage = "home.example"
        val m = model()
        assertEquals("https://home.example", m.newTab().url)
        assertTrue(m.newTab(incognito = true).isBlank)       // never in a private tab
    }

    @Test fun openFromOutsideReusesTheBlankFrontTab() {
        val m = model()
        val front = m.current!!
        assertSame(front, m.openFromOutside("https://a.com"))
        assertEquals(1, m.tabs.size)
        val second = m.openFromOutside("https://b.com")
        assertEquals(2, m.tabs.size); assertSame(second, m.current)
    }

    @Test fun groupsCreateAndDissolve() {
        val m = model()
        val (a, b, c) = m.open("https://a.com", "https://b.com", "https://c.com")
        assertNull(m.createGroup(a, a))
        val g = m.createGroup(a, b)!!
        assertEquals(listOf(a, b), m.tabsInGroup(g.id))
        assertSame(g, m.groupOf(a)); assertNull(m.groupOf(c)); assertNull(m.groupOf(null))
        m.addToGroup(c, g.id)
        m.renameGroup(g.id, "  ")
        assertEquals("Group", g.name)
        m.setGroupColor(g.id, 5); assertEquals(5, g.colorIndex)
        m.removeFromGroup(c)
        assertEquals(1, m.groups.size)
        m.removeFromGroup(b)            // one tab left: the group dissolves
        assertTrue(m.groups.isEmpty()); assertNull(a.groupId)
    }

    @Test fun newGroupTakesTheCurrentTabOrMakesOne() {
        val m = model()
        val first = m.current!!
        val g1 = m.newGroup()
        assertEquals(g1.id, first.groupId)
        val before = m.tabs.size
        val g2 = m.newGroup()              // current is already grouped: a fresh tab goes in
        assertEquals(before + 1, m.tabs.size)
        assertEquals(g2.id, m.current!!.groupId)
    }

    @Test fun ungroupAndCloseGroup() {
        val m = model()
        val (a, b, c) = m.open("https://a.com", "https://b.com", "https://c.com")
        val g = m.createGroup(a, b)!!
        m.ungroup(g.id)
        assertNull(a.groupId); assertTrue(m.groups.isEmpty())
        val g2 = m.createGroup(a, b)!!
        m.selectTab(c)
        m.closeGroup(g2.id)
        assertFalse(a in m.tabs || b in m.tabs)
        assertSame(c, m.current)
        assertTrue(m.recentlyClosed.any { it.url == "https://a.com" })
    }

    @Test fun closingTheOnlyGroupLeavesANewTab() {
        val m = model()
        val (a, b) = m.open("https://a.com", "https://b.com")
        m.tabs.filter { it !== a && it !== b }.forEach { m.closeTab(it); m.finalizeClose() }
        val g = m.createGroup(a, b)!!
        m.closeGroup(g.id)
        assertEquals(1, m.tabs.size); assertTrue(m.current!!.isBlank)
    }

    @Test fun closeAndUndoRestoresPlaceAndGroup() {
        val m = model()
        val (a, b, c) = m.open("https://a.com", "https://b.com", "https://c.com")
        val g = m.createGroup(a, b)!!
        val idx = m.tabs.indexOf(b)
        m.closeTab(b)
        assertTrue(m.groups.isEmpty())             // the group fell to one tab
        assertNull(a.groupId)
        m.undoClose()
        assertEquals(idx, m.tabs.indexOf(b))
        assertEquals(g.id, a.groupId); assertEquals(g.id, b.groupId)
        assertSame(b, m.current)
        m.undoClose()                              // nothing left to undo
        assertTrue(c in m.tabs)
    }

    @Test fun closingTheLastTabMakesABlankOne() {
        val m = model()
        m.closeTab(m.current!!)
        assertEquals(1, m.tabs.size)
        assertTrue(m.current!!.isBlank)
    }

    @Test fun bug_undoAfterClosingTheOnlyTabLeavesNoStrayBlankTab() {
        val m = model()
        val only = m.current!!
        only.load("https://a.com")
        m.closeTab(only)
        m.undoClose()
        assertEquals(1, m.tabs.size)
    }

    @Test fun closeTabNotInTheModelIsIgnored() {
        val m = model()
        val stranger = BrowserTab(999, app)
        m.closeTab(stranger)
        assertEquals(1, m.tabs.size)
        stranger.destroy()
    }

    @Test fun closeOthersKeepsPinned() {
        val m = model()
        val (a, b, c) = m.open("https://a.com", "https://b.com", "https://c.com")
        m.togglePin(a)
        m.closeOthers(c)
        assertTrue(a in m.tabs && c in m.tabs); assertFalse(b in m.tabs)
        assertSame(c, m.current)
    }

    @Test fun closeAllLeavesPinnedAndPinnedGroups() {
        val m = model()
        val (a, b, c, d) = m.open("https://a.com", "https://b.com", "https://c.com", "https://d.com")
        m.togglePin(a)
        val g = m.createGroup(b, c)!!
        m.togglePinGroup(g.id)
        m.closeAll()
        assertTrue(a in m.tabs && b in m.tabs && c in m.tabs); assertFalse(d in m.tabs)
        assertTrue(m.current!!.isBlank)
    }

    @Test fun closeAllWhenSignedInKeepsSharedGroups() {
        val m = model()
        val (a, b, c) = m.open("https://a.com", "https://b.com", "https://c.com")
        m.createGroup(a, b)
        m.keepShared = true
        assertEquals(setOf(c), m.closableByCloseAll().filter { !it.isBlank }.toSet())
    }

    @Test fun closeTabsSeveral() {
        val m = model()
        val (a, b, c) = m.open("https://a.com", "https://b.com", "https://c.com")
        m.selectTab(b)
        m.closeTabs(listOf(a, c))
        assertSame(b, m.current)
        assertEquals(listOf("https://c.com", "https://a.com"), m.recentlyClosed.map { it.url }.take(2))
    }

    @Test fun recentlyClosedIsCappedAndDeduplicated() {
        val m = model()
        repeat(25) { val t = m.newTab(url = "https://s$it.com"); m.closeTab(t) }
        m.finalizeClose()
        assertEquals(20, m.recentlyClosed.size)
        val t = m.newTab(url = "https://s24.com"); m.closeTab(t); m.finalizeClose()
        assertEquals(1, m.recentlyClosed.count { it.url == "https://s24.com" })
        val item = m.recentlyClosed.first()
        m.reopenClosed(item)
        assertEquals("https://s24.com", m.current!!.url)
        assertFalse(item in m.recentlyClosed)
    }

    @Test fun privateTabsAreNeverRemembered() {
        val m = model()
        val p = m.newTab(url = "https://secret.com", incognito = true)
        m.closeTab(p); m.finalizeClose()
        assertTrue(m.recentlyClosed.none { it.url == "https://secret.com" })
        assertTrue(persisted!!.first.none { it.url == "https://secret.com" })
    }

    @Test fun duplicateGoesRightAfterInTheSameGroup() {
        val m = model()
        val (a, b) = m.open("https://a.com", "https://b.com")
        val g = m.createGroup(a, b)!!
        val d = m.duplicateTab(a)
        assertEquals(m.tabs.indexOf(a) + 1, m.tabs.indexOf(d))
        assertEquals(g.id, d.groupId); assertEquals("https://a.com", d.url)
    }

    @Test fun swipingStaysAmongPeersAndClamps() {
        val m = model()
        val first = m.current!!
        val (a, b) = m.open("https://a.com", "https://b.com")
        val p = m.newTab(url = "https://p.com", incognito = true)
        m.selectTab(b)
        assertSame(a, m.neighbor(-1, false)); assertNull(m.neighbor(1, false))
        m.switchRelative(5, false)
        assertSame(b, m.current)                  // the private tab is not a peer
        m.switchRelative(-10, false)
        assertSame(first, m.current)
        m.selectTab(p)
        assertNull(m.neighbor(-1, false))
    }

    @Test fun swipingInsideAGroup() {
        val m = model()
        val (a, b, c) = m.open("https://a.com", "https://b.com", "https://c.com")
        m.createGroup(a, c)
        m.selectTab(a)
        assertSame(c, m.neighbor(1, true))
        m.switchRelative(1, true)
        assertSame(c, m.current)
        assertTrue(b in m.tabs)
    }

    @Test fun bug_withinGroupFalseCrossesGroups() {
        val m = model()
        val (a, b, c) = m.open("https://a.com", "https://b.com", "https://c.com")
        m.createGroup(a, b)
        m.selectTab(b)
        assertSame(c, m.neighbor(1, withinGroup = false))
    }

    @Test fun bug_privateTabsNeverJoinNormalSwipes() {
        val m = model()
        val (a) = m.open("https://a.com")
        val p = m.newTab(url = "https://p.com", incognito = true)
        val g = m.newGroupWith(a)
        m.addToGroup(p, g.id)
        assertFalse(p in m.peers(a))
    }

    @Test fun selectBadIndexIsIgnored() {
        val m = model()
        val before = m.current
        m.selectTab(99); m.selectTab(-1)
        assertSame(before, m.current)
    }

    @Test fun historyComesFromCommittedPagesExceptPrivate() {
        val m = model()
        assertTrue(history.isEmpty())
        val t = m.newTab(url = "https://a.com")
        t.onPageCommitted!!.invoke("https://a.com", "A")
        val p = m.newTab(url = "https://p.com", incognito = true)
        p.onPageCommitted!!.invoke("https://p.com", "P")
        assertEquals(listOf("https://a.com" to "A"), history)
        WebPrefs.saveHistory = false
        try { t.onPageCommitted!!.invoke("https://b.com", "B") } finally { WebPrefs.saveHistory = true }
        assertEquals(1, history.size)
    }

    @Test fun restoreSessionLazily() {
        val saved = listOf(SavedTab("https://a.com", "A", groupId = 7), SavedTab("https://b.com", "B", groupId = 7, pinned = true), SavedTab("https://c.com", "C", groupId = 99))
        val m = model(saved, index = 1, groups = listOf(SavedGroup(7, "G", 2, true, "share")))
        assertEquals(3, m.tabs.size)
        assertEquals("https://b.com", m.current!!.url)
        assertEquals(7L, m.tabs[0].groupId)
        assertNull(m.tabs[2].groupId)                 // its group was not saved
        assertTrue(m.tabs[1].pinned)
        assertEquals("share", m.groups.single().shareId)
        // A new group after restore must not reuse a restored id.
        assertTrue(m.newGroup().id > 7)
    }

    @Test fun restoreWithAnIndexOutOfRange() {
        val m = model(listOf(SavedTab("https://a.com", "A")), index = 5)
        assertEquals("https://a.com", m.current!!.url)
        val m2 = model(listOf(SavedTab("https://a.com", "A")), index = -3)
        assertNotNull(m2.current)
    }

    @Test fun oldTabsAreSetAsideButNotPinnedGroupedOrFront() {
        val old = System.currentTimeMillis() - 30L * 86_400_000
        val saved = listOf(SavedTab("https://old.com", "", used = old), SavedTab("https://pin.com", "", pinned = true, used = old),
            SavedTab("https://front.com", "", used = old), SavedTab("https://fresh.com", "", used = System.currentTimeMillis()),
            SavedTab("https://never.com", "", used = 0))
        val m = model(saved, index = 2, olderDays = 7)
        assertEquals(listOf("https://old.com"), m.older.map { it.url })
        assertEquals("https://front.com", m.current!!.url)
        m.openOlder(m.older.first())
        assertTrue(m.older.isEmpty())
        assertEquals("https://old.com", m.current!!.url)
        m.clearOlder()
    }

    @Test fun persistSkipsPrivateAndBlankTabs() {
        val m = model()
        m.newTab(url = "https://a.com")
        m.newTab(url = "https://p.com", incognito = true)
        m.newTab()
        m.togglePin(m.tabs[1])
        assertEquals(listOf("https://a.com"), persisted!!.first.map { it.url })
    }

    @Test fun bug_frontIndexIsKeptWhenAPrivateTabIsInFront() {
        val m = model()
        m.newTab(url = "https://a.com"); m.newTab(url = "https://b.com")
        m.newTab(url = "https://p.com", incognito = true)
        assertEquals(1, persisted!!.second)
    }

    @Test fun sharingBoardSeesPinsAndGroups() {
        val m = model()
        val (a, b, c) = m.open("https://a.com", "https://b.com", "https://c.com")
        m.togglePin(a)
        val g = m.createGroup(b, c)!!
        val board = m.sharing
        assertEquals(4, board.tabs.size)
        assertEquals(g.shareId, board.groups.single().id)
        val records = SharedTabs.records(board)
        assertTrue(records.any { it.kind == SharedTabs.PIN })
        assertTrue(records.any { it.kind == SharedTabs.GROUP })
    }

    @Test fun sharingBoardEdits() {
        val m = model()
        val board = m.sharing
        val added = board.add("https://x.com", "X")
        assertEquals("https://x.com", added.url)
        board.putGroup(SharedTabs.Group("sg", "Shared", 3, true))
        board.put(added, "sg")
        assertEquals("sg", added.group)
        board.pin(added, true); assertTrue(added.pinned)
        val moved = board.move(added, "https://y.com", "Y")
        assertEquals("https://y.com", moved.url); assertEquals("sg", moved.group)
        board.putGroup(SharedTabs.Group("sg", "Renamed", 1, false))
        assertEquals("Renamed", m.groups.single { it.shareId == "sg" }.name)
        board.close(moved)
        assertFalse(m.tabs.any { it.url == "https://y.com" })
        board.removeGroup("sg")
        assertTrue(m.groups.none { it.shareId == "sg" })
        assertTrue(board.newId().length == 32)
        ShadowLooper.idleMainLooper()
    }

    /** A window the page opened without a tap on a link: the model's judge decides from its first address. */
    private fun popupFrom(opener: BrowserTab, m: BrowserModel, onLink: Boolean = false): BrowserTab {
        val msg = android.os.Message.obtain(android.os.Handler(android.os.Looper.getMainLooper()))
        msg.obj = android.webkit.WebView(app).WebViewTransport()
        opener.onOpenWindow!!.invoke(msg, onLink)
        return m.tabs.last()
    }

    @Test fun popupJudgeDropsStrangersAndKeepsSignInAndSameSite() {
        val before = WebPrefs.blockPopups
        WebPrefs.blockPopups = true
        try {
            val m = model()
            val opener = m.newTab(url = "https://news.example")
            assertTrue(popupFrom(opener, m).judgePopup!!.invoke("https://ads.example/win"))
            assertFalse(popupFrom(opener, m).judgePopup!!.invoke("https://shop.news.example/cart"))
            assertFalse(popupFrom(opener, m).judgePopup!!.invoke("https://accounts.google.com/o/oauth2/auth?client_id=1"))
            assertTrue(popupFrom(opener, m).judgePopup!!.invoke("https://doubleclick.net/x"))
            val tapped = popupFrom(opener, m, onLink = true)
            assertFalse(tapped.judgePopup!!.invoke("https://anything.example/"))
            ShadowLooper.idleMainLooper()
            assertTrue(m.tabs.none { it.url.contains("ads.example") })
            assertNotNull(m.blockedPopup)
        } finally { WebPrefs.blockPopups = before }
    }

    @Test fun bug_popupWithSignInUserInfoIsDropped() {
        val before = WebPrefs.blockPopups
        WebPrefs.blockPopups = true
        try {
            val m = model()
            val opener = m.newTab(url = "https://news.example")
            assertTrue(popupFrom(opener, m).judgePopup!!.invoke("https://github.com:x@ads.example/"))
        } finally { WebPrefs.blockPopups = before }
    }

    @Test fun loadTurnsTextIntoAnAddressOrSearch() {
        val t = model().current!!
        t.load("hello world")
        assertTrue(t.url.startsWith("https://www.google.com/search?q=hello%20world"))
        t.load("   ")
        assertTrue(t.url.startsWith("https://www.google.com/"))
        t.load("javascript:alert(1)")
        assertFalse(t.url.startsWith("javascript:"))
    }

    @Test fun goHomeShowsTheStartPageOrHomepage() {
        val t = model().newTab(url = "https://a.com")
        t.goHome()
        assertTrue(t.isBlank)
        WebPrefs.homepage = "https://home.example"
        t.goHome()
        assertEquals("https://home.example", t.url)
    }
}
