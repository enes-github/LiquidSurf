package com.example.liquidsurf

import android.view.MotionEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.liquidsurf.Harness.instrumentation
import com.example.liquidsurf.Harness.settle
import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.Library
import com.example.liquidsurf.data.Profiles
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.data.SyncRules
import com.example.liquidsurf.data.exportBookmarksHtml
import com.example.liquidsurf.data.parseBookmarksHtml
import com.example.liquidsurf.ui.linkActions
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.PrivateProfile
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.WebPrefs
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The features added from the comparison with Chrome and Safari. */
@RunWith(AndroidJUnit4::class)
class FeatureTest {
    private lateinit var server: TestServer
    private lateinit var model: BrowserModel
    private var screen: ActivityScenario<android.app.Activity>? = null

    private fun <T> main(block: () -> T): T {
        var out: Result<T>? = null
        instrumentation.runOnMainSync { out = runCatching(block) }
        return out!!.getOrThrow()
    }

    @Before fun start() {
        server = TestServer()
        Harness.prepare()
        main {
            SitePrefs.init(Harness.context.getSharedPreferences("t-feat-site", 0).also { it.edit().clear().commit() })
            WebPrefs.javaScript = true
            WebPrefs.httpsOnly = false
            WebPrefs.acceptCookies = true
            PrivateProfile.user = null
        }
        model = main { BrowserModel(Harness.context) }
    }

    @After fun stop() {
        main {
            PrivateProfile.user = null
            model.tabs.forEach { it.destroy() }
            model.tabs.clear()
        }
        screen?.close()
        server.close()
    }

    private fun library(name: String): Library {
        val prefs = Harness.context.getSharedPreferences("t-$name", 0)
        prefs.edit().clear().commit()
        return main { Library(Harness.context, prefs, "t-$name.db") }
    }

    private fun show(tab: BrowserTab) {
        @Suppress("UNCHECKED_CAST")
        screen = screen ?: (ActivityScenario.launch(androidx.activity.ComponentActivity::class.java) as ActivityScenario<android.app.Activity>)
        screen!!.onActivity { it.setContentView(tab.refreshLayout) }
        settle(600)
    }

    private fun until(seconds: Int = 10, check: () -> Boolean): Boolean {
        repeat(seconds * 10) { if (main(check)) return true; settle(100) }
        return false
    }

    @Test fun bookmarkFoldersEditingAndOrder() {
        val lib = library("folders")
        main {
            lib.toggleBookmark("https://a.example/", "A")
            lib.toggleBookmark("https://b.example/", "B")
            assertTrue(lib.addFolder("Work"))
            assertFalse("same name twice", lib.addFolder("work"))
            val a = lib.bookmarks.first { it.title == "A" }
            assertTrue(lib.editBookmark(a, "A renamed", "https://a2.example/", "Work"))
            assertFalse("another bookmark's address", lib.editBookmark(lib.bookmarks.first { it.title == "B" }, "B", "https://a2.example/", null))
            assertEquals(listOf("Work"), lib.folders())
            assertEquals("Work", lib.bookmarks.first { it.title == "A renamed" }.folder)
            lib.toggleBookmark("https://c.example/", "C")
            assertEquals(listOf("C", "B"), lib.bookmarks.filter { it.folder == null }.map { it.title })
            assertTrue(lib.moveBookmark("https://c.example/", 1))
            assertEquals(listOf("B", "C"), lib.bookmarks.filter { it.folder == null }.map { it.title })
            lib.renameFolder("Work", "Office")
            assertEquals(listOf("Office"), lib.folders())
        }
        val again = main { Library(Harness.context, Harness.context.getSharedPreferences("t-folders", 0), "t-folders.db") }
        main {
            assertEquals(listOf("Office"), again.folders())
            again.deleteFolder("Office")
            assertEquals(3, again.bookmarks.size)
            assertTrue(again.folders().isEmpty())
        }
    }

    @Test fun foldersSurviveExportAndImport() {
        val marks = listOf(Bookmark("https://a.com/", "A", 5000), Bookmark("https://b.com/", "B", 6000, "Reading & more"))
        assertEquals(marks, parseBookmarksHtml(exportBookmarksHtml(marks)))
        val chrome = """<DL><p><DT><H3>Bookmarks bar</H3><DL><p><DT><A HREF="https://top.com/">Top</A><DT><H3>News</H3><DL><p>
            <DT><H3>Local</H3><DL><p><DT><A HREF="https://deep.com/">Deep</A></DL><p></DL><p></DL><p></DL>"""
        assertEquals(listOf(null, "News"), parseBookmarksHtml(chrome).map { it.folder })
    }

    @Test fun aDeviceWithoutFoldersDoesNotEmptyThem() {
        val lib = library("sync-folders")
        main {
            lib.toggleBookmark("https://a.example/", "A")
            lib.editBookmark(lib.bookmarks.first(), "A", "https://a.example/", "Work")
            fun record(value: JSONObject) = JSONObject().put("kind", "ls.bookmark").put("key", SyncRules.hash("https://a.example/")).put("value", value)
            lib.applySync(listOf(record(JSONObject().put("u", "https://a.example/").put("t", "Desktop name").put("d", 9))), emptyList(), emptyList())
            assertEquals("Desktop name", lib.bookmarks.single().title)
            assertEquals("Work", lib.bookmarks.single().folder)
            lib.applySync(listOf(record(JSONObject().put("u", "https://a.example/").put("t", "A").put("d", 9).put("f", ""))), emptyList(), emptyList())
            assertEquals("", lib.bookmarks.single().folder)
        }
    }

    @Test fun aFolderRenamedElsewhereDoesNotLingerHere() {
        val lib = library("rename-folders")
        main {
            lib.addFolder("Work")
            lib.addFolder("Still empty")
            lib.toggleBookmark("https://a.example/", "A")
            lib.editBookmark(lib.bookmarks.first(), "A", "https://a.example/", "Work")
            val value = JSONObject().put("u", "https://a.example/").put("t", "A").put("d", 9).put("f", "Office")
            lib.applySync(listOf(JSONObject().put("kind", "ls.bookmark").put("key", SyncRules.hash("https://a.example/")).put("value", value)), emptyList(), emptyList())
            assertEquals(listOf("Office", "Still empty"), lib.folders())
        }
    }

    @Test fun closingManyTabsSparesThePinnedOnes() {
        main {
            val pinned = model.newTab(url = server.base + "/plain")
            model.togglePin(pinned)
            val plain = model.newTab(url = server.base + "/article")
            val front = model.newTab(url = server.base + "/short")
            model.closeOthers(front)
            assertTrue(pinned in model.tabs)
            assertFalse(plain in model.tabs)
            model.closeAll()
            assertTrue(pinned in model.tabs)
            assertFalse(front in model.tabs)
        }
    }

    @Test fun holdingAPictureLinkOffersItsActions() {
        val tab = main { model.newTab() }
        show(tab)
        main { tab.load(server.base + "/pictured") }
        assertTrue(until { tab.title == "Pictured" })
        settle(1200)
        val time = android.os.SystemClock.uptimeMillis()
        fun touch(action: Int, at: Long) = main {
            val event = MotionEvent.obtain(time, at, action, tab.webView.width / 2f, tab.webView.height / 4f, 0)
            tab.webView.dispatchTouchEvent(event)
            event.recycle()
        }
        touch(MotionEvent.ACTION_DOWN, time)
        settle(1100)
        touch(MotionEvent.ACTION_UP, android.os.SystemClock.uptimeMillis())
        assertTrue("the hold is noticed", until { tab.longPressedUrl != null })
        val saved = library("hold")
        main {
            assertTrue(tab.longPressedUrl!!.endsWith("/plain"))
            assertTrue(tab.longPressedImage!!.endsWith("/dot.svg"))
            val labels = linkActions(tab, model, tab.longPressedUrl, saved) {}.map { it.label }
            for (expected in listOf("Open in Tab Group", "Preview", "Add to Reading List", "Download Link", "Save Image", "Copy Image Address")) {
                assertTrue("$expected in $labels", expected in labels)
            }
        }
    }

    @Test fun holdingBackListsWherePagesCameFrom() {
        val tab = main { model.newTab() }
        show(tab)
        main { tab.load(server.base + "/plain") }
        assertTrue(until { tab.title == "Plain" })
        settle(500)
        main { tab.load(server.base + "/article") }
        assertTrue(until { tab.title == "An Article" })
        val trail = main { tab.trail(back = true) }
        assertEquals("Plain", trail.first().second)
        main { tab.jump(trail.first().first) }
        assertTrue(until { tab.title == "Plain" })
        assertEquals("An Article", main { tab.trail(back = false) }.first().second)
    }

    @Test fun unusedTabsAreSetAsideButNotTheImportantOnes() {
        val old = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
        val restored = listOf(
            SavedTab(server.base + "/plain", "Old", used = old),
            SavedTab(server.base + "/article", "Old but pinned", pinned = true, used = old),
            SavedTab(server.base + "/short", "Front", used = old),
        )
        var kept: List<SavedTab> = emptyList()
        val second = main { BrowserModel(Harness.context, restored = restored, restoredIndex = 2, olderAfterDays = 7, onPersistOlder = { kept = it }) }
        main {
            assertEquals(listOf("Old but pinned", "Front"), second.tabs.map { it.title })
            assertEquals("Front", second.current!!.title)
            assertEquals(listOf("Old"), kept.map { it.title })
            second.openOlder(second.older.single())
            assertEquals(3, second.tabs.size)
            assertTrue(second.older.isEmpty())
            second.tabs.forEach { it.destroy() }
        }
        val never = main { BrowserModel(Harness.context, restored = restored, restoredIndex = 2) }
        main { assertEquals(3, never.tabs.size); never.tabs.forEach { it.destroy() } }
    }

    @Test fun anExtraProfileHasItsOwnSignInsAndData() {
        assertTrue(main { PrivateProfile.supported })
        val first = main { model.newTab(url = server.base + "/setcookie") }
        assertTrue(until { first.title == "Set" })
        val profile = main { Profiles.add(Harness.context, "Work") }
        main {
            assertTrue(Profiles.list(Harness.context).any { it.name == "Work" })
            assertEquals("", Profiles.current(Harness.context))
            Profiles.choose(Harness.context, profile.id)
            assertEquals("Work", Profiles.currentName(Harness.context))
            PrivateProfile.user = "user-${profile.id}"
        }
        val other = main { model.newTab(url = server.base + "/who-profile") }
        assertTrue(until { other.title == "Who" })
        assertNull("the other profile must not send your cookies", server.cookies["/who-profile"])
        main {
            val mine = com.example.liquidsurf.data.BrowserStore(Harness.context)
            mine.library.toggleBookmark("https://only-work.example/", "W")
            Profiles.choose(Harness.context, "")
            PrivateProfile.user = null
            assertFalse(com.example.liquidsurf.data.BrowserStore(Harness.context).library.isBookmarked("https://only-work.example/"))
            Profiles.delete(Harness.context, profile.id)
            assertTrue(Profiles.list(Harness.context).none { it.id == profile.id })
        }
    }
}
