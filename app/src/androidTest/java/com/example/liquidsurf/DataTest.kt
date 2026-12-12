package com.example.liquidsurf

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.liquidsurf.Harness.instrumentation
import com.example.liquidsurf.Harness.settle
import com.example.liquidsurf.data.AppSettings
import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.Downloader
import com.example.liquidsurf.data.DownloadStatus
import com.example.liquidsurf.data.FavoritesStore
import com.example.liquidsurf.data.HISTORY_CAP
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.Library
import com.example.liquidsurf.data.LoginVault
import com.example.liquidsurf.data.SecretBox
import com.example.liquidsurf.data.Session
import com.example.liquidsurf.data.UpdateManager
import com.example.liquidsurf.data.exportBookmarksHtml
import com.example.liquidsurf.data.exportHistoryJson
import com.example.liquidsurf.data.parseBookmarksHtml
import com.example.liquidsurf.data.parseHistoryJson
import com.example.liquidsurf.data.readImport
import com.example.liquidsurf.ui.historyDay
import com.example.liquidsurf.web.AdBlock
import com.example.liquidsurf.web.LinkCleaner
import com.example.liquidsurf.web.PopupRules
import com.example.liquidsurf.web.SiteNames
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.WebPrefs
import com.example.liquidsurf.web.displayHost
import com.example.liquidsurf.web.normalizeToUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Storage, address parsing, import/export, blocking rules and downloads. */
@RunWith(AndroidJUnit4::class)
class DataTest {
    private fun prefs(name: String) = Harness.context.getSharedPreferences(name, 0).also { it.edit().clear().commit() }

    private fun <T> main(block: () -> T): T {
        var out: Result<T>? = null
        instrumentation.runOnMainSync { out = runCatching(block) }
        return out!!.getOrThrow()
    }

    @Before fun reset() {
        WebPrefs.searchEngineIndex = 0
        WebPrefs.customSearch = ""
        WebPrefs.adBlock = true
        WebPrefs.stripTracking = true
        WebPrefs.downloadWifiOnly = false
    }

    // ------------------------------------------------------------ addresses

    @Test fun addressesAndSearchesAreToldApart() {
        assertEquals("https://example.com", normalizeToUrl("example.com"))
        assertEquals("https://example.com/a?b=1", normalizeToUrl(" https://example.com/a?b=1 "))
        assertEquals("https://www.google.com/search?q=two%20words", normalizeToUrl("two words"))
        assertEquals("https://www.google.com/search?q=e.g.", normalizeToUrl("e.g."))
        assertEquals("", normalizeToUrl("   "))
        assertEquals("about:blank", normalizeToUrl("about:blank"))
    }

    @Test fun capitalisedSchemesAreStillAddresses() {
        assertEquals("https://Example.com", normalizeToUrl("HTTPS://Example.com"))
        assertEquals("http://example.com", normalizeToUrl("Http://example.com"))
    }

    @Test fun localAddressesAndNumbersAreReadSensibly() {
        assertEquals("http://localhost:3000", normalizeToUrl("localhost:3000"))
        assertEquals("http://192.168.1.1", normalizeToUrl("192.168.1.1"))
        assertEquals("https://www.google.com/search?q=3.14", normalizeToUrl("3.14"))
    }

    @Test fun customSearchAcceptsAPlaceholder() {
        WebPrefs.searchEngineIndex = 4
        WebPrefs.customSearch = "https://find.example/?term=%s&x=1"
        assertEquals("https://find.example/?term=cats&x=1", normalizeToUrl("cats"))
        WebPrefs.customSearch = "https://find.example/?term="
        assertEquals("https://find.example/?term=cats", normalizeToUrl("cats"))
    }

    @Test fun hostsAndSiteNames() {
        assertEquals("example.com", displayHost("https://www.example.com/x"))
        assertEquals("Wikipedia", SiteNames.name("en.wikipedia.org"))
        assertEquals("example.co.uk", SiteNames.site("news.example.co.uk"))
        assertTrue(SiteNames.isJunk("https://consent.youtube.com/x"))
    }

    @Test fun trackingIsRemovedAndNothingElse() {
        assertEquals("https://a.com/p?id=1#x", LinkCleaner.clean("https://a.com/p?utm_source=z&id=1&fbclid=2#x"))
        assertEquals("https://a.com/p", LinkCleaner.clean("https://a.com/p?gclid=9"))
        assertEquals("https://a.com/p?id=1", LinkCleaner.clean("https://a.com/p?id=1"))
        WebPrefs.stripTracking = false
        assertEquals("https://a.com/?gclid=9", LinkCleaner.cleanIfEnabled("https://a.com/?gclid=9"))
    }

    @Test fun popupRules() {
        assertTrue(PopupRules.sameSite("shop.example.com.tr", "www.example.com.tr"))
        assertFalse(PopupRules.sameSite("evil.com", "example.com"))
        assertTrue(PopupRules.isSignIn("https://accounts.google.com/x"))
        assertTrue(PopupRules.isSignIn("https://login.company.com/oauth2/authorize?client_id=1"))
        assertTrue(PopupRules.isSignIn("https://sso.school.edu/saml?SAMLRequest=abc"))
        assertFalse(PopupRules.isSignIn("https://ads.example.com"))
        assertFalse("a sign-in sounding name alone is not enough", PopupRules.isSignIn("https://login.win-a-prize.com/offer"))
        assertFalse(PopupRules.isSignIn("https://id.adnetwork.net/?x=1"))
    }

    @Test fun adBlockingMatchesSubdomainsAndRespectsSiteSwitch() {
        SitePrefs.init(prefs("t-ads"))
        AdBlock.init(Harness.context)
        assertTrue(AdBlock.isListed("stats.g.doubleclick.net"))
        assertTrue(AdBlock.shouldBlock("doubleclick.net"))
        assertFalse(AdBlock.shouldBlock("wikipedia.org"))
        assertFalse(AdBlock.shouldBlock(""))
        assertTrue(AdBlock.enabledFor("news.example"))
        SitePrefs.set("news.example", SitePrefs.ADS, SitePrefs.OFF)
        assertFalse(AdBlock.enabledFor("www.news.example"))
    }

    @Test fun sitePermissionsPersistAndReset() {
        val p = prefs("t-site2")
        SitePrefs.init(p)
        SitePrefs.set("www.a.com", SitePrefs.CAMERA, SitePrefs.ALLOW)
        SitePrefs.init(p)
        assertEquals(SitePrefs.ALLOW, SitePrefs.get("a.com", SitePrefs.CAMERA))
        SitePrefs.setDefault(SitePrefs.MIC, SitePrefs.BLOCK)
        assertEquals(SitePrefs.BLOCK, SitePrefs.effective("b.com", SitePrefs.MIC))
        SitePrefs.resetAll()
        assertTrue(SitePrefs.savedHosts().isEmpty())
    }

    @Test fun sitePermissionsSurviveReadingWhileWriting() {
        SitePrefs.init(prefs("t-site3"))
        var failure: Throwable? = null
        val reader = Thread {
            try { repeat(200_000) { SitePrefs.get("h${it % 50}.com", SitePrefs.ADS) } } catch (t: Throwable) { failure = t }
        }
        reader.start()
        repeat(2000) { SitePrefs.set("h${it % 50}.com", SitePrefs.ADS, it % 3) }
        reader.join()
        assertNull(failure)
    }

    // ------------------------------------------------------------ library

    @Test fun bookmarksReadingListAndHistory() = main {
        val p = prefs("t-lib")
        val lib = Library(Harness.context, p, "t-lib.db")
        lib.clearHistory()
        assertTrue(lib.toggleBookmark("https://a.com", "A"))
        assertTrue(lib.isBookmarked("https://a.com"))
        assertTrue(lib.toggleReadingList("https://b.com", ""))
        lib.addHistory("https://c.com", "C")
        lib.addHistory("https://c.com", "C")
        lib.addHistory("about:blank", "")
        assertEquals(1, lib.history.size)
        val again = Library(Harness.context, p, "t-lib.db")
        assertEquals("https://c.com", again.history.single().url)
        assertEquals(1, again.bookmarks.size)
        assertEquals("https://b.com", again.readingList.single().title)
        assertFalse(again.toggleBookmark("https://a.com", "A"))
        assertNotNull(again.tombstones["https://a.com"])
        again.clearHistory()
        assertTrue(again.history.isEmpty())
    }

    @Test fun historyIsCapped() = main {
        val lib = Library(Harness.context, prefs("t-cap"), "t-cap.db")
        lib.clearHistory()
        lib.importHistory((1..HISTORY_CAP + 50).map { HistoryEntry("https://x.com/$it", "$it", it.toLong()) })
        assertEquals(HISTORY_CAP, lib.history.size)
        lib.clearHistory(since = HISTORY_CAP.toLong())
        assertTrue(lib.history.all { it.time < HISTORY_CAP })
    }

    @Test fun importAndExportRoundTrip() {
        val marks = listOf(Bookmark("https://a.com/?x=1&y=2", "A <b> \"q\"", 5000))
        assertEquals(marks, parseBookmarksHtml(exportBookmarksHtml(marks)))
        val visits = listOf(HistoryEntry("https://a.com", "A", 1234))
        assertEquals(visits, parseHistoryJson(exportHistoryJson(visits)))
        assertEquals(1, readImport(exportBookmarksHtml(marks).byteInputStream()).bookmarks.size)
        assertTrue(parseHistoryJson("not json").isEmpty())
    }

    @Test fun favoritesKeepToTheirCells() = main {
        val favs = FavoritesStore(prefs("t-fav"))
        favs.add("A", "a.com")
        favs.add("B", "b.com")
        favs.add("C", "c.com", slot = 0)
        assertEquals(0, favs.items.single { it.name == "C" }.slot)
        assertEquals(3, favs.items.map { it.slot }.distinct().size)
        favs.move(favs.items.indexOfFirst { it.name == "C" }, 5)
        favs.update(0, "A2", "a2.com")
        favs.add("A2", "a2.com")
        assertEquals(3, favs.items.size)
        favs.remove(0)
        assertEquals(2, favs.items.size)
        favs.dismiss("x.com")
        assertEquals("x.com", favs.dismissed.single())
    }

    @Test fun sessionRoundTrip() {
        val session = Session(prefs("t-session"))
        session.save(listOf(com.example.liquidsurf.data.SavedTab("https://a.com", "A", 2, true, "s1", "g1")), 0)
        session.saveGroups(listOf(com.example.liquidsurf.data.SavedGroup(2, "G", 1, true, "s2")))
        assertEquals("s1", session.load().first.single().shareId)
        assertEquals("G", session.loadGroups().single().name)
    }

    @Test fun resetAllRestoresTheRealDefaults() = main {
        val fresh = AppSettings(prefs("t-defaults"))
        val p = prefs("t-reset")
        val changed = AppSettings(p)
        changed.updateStartFrequent(true); changed.updateStartFavRows(3); changed.updateHttpsOnly(true); changed.updateSearchEngine(2)
        changed.resetAll()
        assertEquals(fresh.startFrequent, changed.startFrequent)
        assertEquals(fresh.startReading, changed.startReading)
        assertEquals(fresh.startBookmarks, changed.startBookmarks)
        assertEquals(fresh.startFavRows, changed.startFavRows)
        assertEquals(fresh.httpsOnly, changed.httpsOnly)
        assertEquals(fresh.searchEngineIndex, changed.searchEngineIndex)
    }

    @Test fun secretsAreSealedAndLoginsNeedTheRightKey() {
        val box = SecretBox(Harness.context)
        box.put("t", "secret".toByteArray())
        assertEquals("secret", String(box.get("t")!!))
        box.put("t", null)
        assertNull(box.get("t"))
        val key = com.example.liquidsurf.data.VaultCrypto.newKey()
        val sealed = LoginVault.seal(key, "cookies")
        assertEquals("cookies", LoginVault.open(key, sealed))
        assertNull(LoginVault.open(com.example.liquidsurf.data.VaultCrypto.newKey(), sealed))
    }

    @Test fun versionsAndDays() {
        assertTrue(UpdateManager.isNewer("v1.10.0", "1.9.9"))
        assertFalse(UpdateManager.isNewer("v1.3.0", "1.3.0"))
        val now = System.currentTimeMillis()
        assertEquals("Today", historyDay(now, java.util.Locale.US, now))
        assertEquals("Yesterday", historyDay(now - 86_400_000, java.util.Locale.US, now))
    }

    // ------------------------------------------------------------ downloads

    private fun waitFor(name: String): DownloadStatus? {
        repeat(100) {
            val d = main { Downloader.items.firstOrNull { it.name.startsWith(name) } }
            if (d != null && main { d.status } != DownloadStatus.RUNNING) return main { d.status }
            settle(100)
        }
        return null
    }

    private fun clearDownloads() = main { Downloader.init(Harness.context); Downloader.items.map { it.id }.forEach { Downloader.remove(Harness.context, it) } }

    @Test fun tinyDownloadsFinishWithoutCrashing() {
        TestServer().use { server ->
            clearDownloads()
            repeat(6) {
                main { Downloader.start(Harness.context, server.base + "/tiny.bin", "t", "attachment; filename=tiny.bin", "application/octet-stream", null) }
                assertEquals(DownloadStatus.DONE, waitFor("tiny"))
                clearDownloads()
            }
            settle(6000) // Android kills an app whose foreground service never showed itself
        }
    }

    @Test fun dataLinksCanBeDownloaded() {
        clearDownloads()
        main { Downloader.start(Harness.context, "data:text/plain;base64,aGVsbG8=", "t", null, "text/plain", null) }
        assertEquals(DownloadStatus.DONE, waitFor("download"))
        clearDownloads()
    }

    @Test fun cookiesDoNotFollowADownloadToAnotherSite() {
        // Other tests leave cookies for this address.
        instrumentation.runOnMainSync { android.webkit.CookieManager.getInstance().removeAllCookies(null) }
        settle(500)
        TestServer().use { server ->
            clearDownloads()
            main {
                android.webkit.CookieManager.getInstance().setCookie(server.base, "secret=1")
                Downloader.start(Harness.context, server.base + "/away", "t", "attachment; filename=moved.bin", "application/octet-stream", null)
            }
            assertEquals(DownloadStatus.DONE, waitFor("moved"))
            assertEquals("secret=1", server.cookies["/away"])
            assertNull("the cookie belongs to 127.0.0.1, not to localhost", server.cookies["/landed"])
            clearDownloads()
        }
    }
}
