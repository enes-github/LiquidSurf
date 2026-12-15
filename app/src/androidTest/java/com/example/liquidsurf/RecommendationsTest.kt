package com.example.liquidsurf

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.liquidsurf.Harness.instrumentation
import com.example.liquidsurf.Harness.settle
import com.example.liquidsurf.data.DownloadStatus
import com.example.liquidsurf.data.Downloader
import com.example.liquidsurf.data.HistoryDb
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.Library
import com.example.liquidsurf.data.SyncRules
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.PrivateProfile
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.WebPrefs
import org.json.JSONArray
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

/** One test or more for each of the first test report's recommendations. */
@RunWith(AndroidJUnit4::class)
class RecommendationsTest {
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
            SitePrefs.init(Harness.context.getSharedPreferences("t-rec-site", 0).also { it.edit().clear().commit() })
            WebPrefs.javaScript = true
            WebPrefs.httpsOnly = false
            WebPrefs.downloadWifiOnly = false
            WebPrefs.acceptCookies = true
            Downloader.init(Harness.context)
        }
        model = main { BrowserModel(Harness.context) }
    }

    @After fun stop() {
        main {
            WebPrefs.httpsOnly = false
            model.tabs.forEach { it.destroy() }
            model.tabs.clear()
            Downloader.items.toList().forEach { Downloader.remove(Harness.context, it.id) }
        }
        screen?.close()
        server.close()
    }

    private fun show(tab: BrowserTab) {
        @Suppress("UNCHECKED_CAST")
        screen = screen ?: (ActivityScenario.launch(androidx.activity.ComponentActivity::class.java) as ActivityScenario<android.app.Activity>)
        screen!!.onActivity { it.setContentView(tab.refreshLayout) }
        settle(600)
    }

    private fun until(seconds: Int = 12, check: () -> Boolean): Boolean {
        repeat(seconds * 10) { if (main(check)) return true; settle(100) }
        return false
    }

    @Test fun privateTabsHaveTheirOwnCookies() {
        assertTrue("this WebView supports separate profiles", main { PrivateProfile.supported })
        // Other test classes leave cookies for 127.0.0.1 (cookies ignore the port): start from none.
        main { android.webkit.CookieManager.getInstance().removeAllCookies(null) }
        settle(500)
        val normal = main { model.newTab(url = server.base + "/setcookie") }
        assertTrue(until { normal.title == "Set" })
        val private = main { model.newTab(url = server.base + "/setprivate", incognito = true) }
        assertTrue(until { private.title == "SetPrivate" })
        main { private.load(server.base + "/who-private") }
        assertTrue(until { private.title == "Who" })
        assertEquals("a private tab sends only its own cookies, never yours", "priv=1", server.cookies["/who-private"])
        val again = main { model.newTab(url = server.base + "/who-normal") }
        assertTrue(until { again.title == "Who" })
        assertEquals("a private tab's cookie never reaches a normal tab", "who=normal", server.cookies["/who-normal"])
    }

    @Test fun theNextPrivateSessionStartsEmpty() {
        val first = main { model.newTab(url = server.base + "/setcookie", incognito = true) }
        assertTrue(until { first.title == "Set" })
        main { model.closeTab(first); model.finalizeClose() }
        val second = main { model.newTab(url = server.base + "/who-second", incognito = true) }
        assertTrue(until { second.title == "Who" })
        assertNull(server.cookies["/who-second"])
    }

    @Test fun filesMadeByThePageCanBeDownloaded() {
        val tab = main { model.newTab() }
        show(tab)
        main { tab.load(server.base + "/blob") }
        assertTrue("the blob arrives", until { Downloader.items.any { it.status == DownloadStatus.DONE && it.name == "from-the-page.txt" } })
        assertEquals(1_400_000L, main { Downloader.items.first { it.name == "from-the-page.txt" }.done })
    }

    @Test fun webPagesCannotReadFiles() {
        assertFalse(main { model.current!!.webView.settings.allowFileAccess })
    }

    @Test fun httpsOnlyAsksBeforeOpeningWithoutIt() {   // needs DNS: nip.io points back at this device
        main { WebPrefs.httpsOnly = true }
        val tab = main { model.newTab() }
        show(tab)
        main { tab.load("http://127.0.0.1.nip.io:${server.port}/plain") }
        assertTrue("it must ask, not fall back by itself", until { tab.insecureUrl != null && tab.loadError != null })
        settle(1500)
        assertNotNull(main { tab.insecureUrl })
        main { tab.openInsecure() }
        assertTrue("Open Anyway loads it", until { tab.title == "Plain" })
    }

    @Test fun aChangedFileIsDownloadedAgainNotSpliced() {
        main { Downloader.start(Harness.context, server.base + "/versioned", "t", null, "application/octet-stream", null) }
        assertTrue("the cut-off first try fails", until { Downloader.items.firstOrNull()?.status == DownloadStatus.FAILED })
        server.edition = 2
        main { Downloader.resume(Harness.context, Downloader.items.first().id) }
        assertTrue(until { Downloader.items.first().status == DownloadStatus.DONE })
        assertEquals("\"one\"", server.ifRange)
        val text = Harness.context.contentResolver.openInputStream(main { Downloader.items.first().uri })!!.use { it.readBytes().decodeToString() }
        assertEquals("BBBBBBBB", text)
    }

    @Test fun aLinkFromOutsideReusesTheEmptyTab() {
        assertEquals(1, main { model.tabs.size })
        main { model.openFromOutside(server.base + "/plain") }
        assertEquals(1, main { model.tabs.size })
        main { model.openFromOutside(server.base + "/article") }
        assertEquals("a page in front is left alone", 2, main { model.tabs.size })
    }

    @Test fun historyMovesFromTheOldPlaceAndSurvives() = main {
        val prefs = Harness.context.getSharedPreferences("t-move", 0)
        HistoryDb.of(Harness.context, "t-move.db").replace(emptyList(), wait = true)
        prefs.edit().clear().putString("history", """[{"u":"https://new.example/","t":"N","d":20},{"u":"https://old.example/","t":"O","d":10}]""").commit()
        val library = Library(Harness.context, prefs, "t-move.db")
        assertEquals(listOf("https://new.example/", "https://old.example/"), library.history.map { it.url })
        assertNull(prefs.getString("history", null))
        library.addHistory("https://now.example/", "Now")
        library.removeHistory(HistoryEntry("https://old.example/", "O", 10))
        val again = Library(Harness.context, prefs, "t-move.db")
        assertEquals(listOf("https://now.example/", "https://new.example/"), again.history.map { it.url })
    }

    @Test fun clearingOnThisPhoneIsNotSentAsADeletion() = main {
        val visit = HistoryEntry("https://synced.example/", "S", 5)
        val id = SyncRules.id("ls.history", SyncRules.hash("${visit.url}|${visit.time}"))
        val file = java.io.File(Harness.context.filesDir, "yilan_sync.json")
        val before = file.takeIf { it.exists() }?.readText()
        file.writeText(JSONObject().put("shadow", JSONObject().put(id, JSONArray().put("h").put(5))).toString())
        com.example.liquidsurf.data.BrowserStore(Harness.context).sync.keepOnAccount(listOf(visit))
        val shadow = JSONObject(file.readText()).getJSONObject("shadow")
        if (before != null) file.writeText(before) else file.delete()
        assertFalse(shadow.has(id))
        assertTrue(SyncRules.changes(emptyMap(), emptyMap(), 0).remove.isEmpty())
    }
}
