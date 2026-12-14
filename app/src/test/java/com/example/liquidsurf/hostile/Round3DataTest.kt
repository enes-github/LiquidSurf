package com.example.liquidsurf.hostile

import android.content.Context
import android.graphics.Bitmap
import com.example.liquidsurf.data.AppSettings
import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.BrowserStore
import com.example.liquidsurf.data.Download
import com.example.liquidsurf.data.DownloadStatus
import com.example.liquidsurf.data.Downloader
import com.example.liquidsurf.data.FaviconCache
import com.example.liquidsurf.data.Library
import com.example.liquidsurf.data.Profiles
import com.example.liquidsurf.data.Usage
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.WebPrefs
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayOutputStream
import java.util.UUID

/** Settings sync type checks, library edges, downloader notifications, usage sending and favicon page parsing. */
@RunWith(RobolectricTestRunner::class)
class Round3DataTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private fun prefs() = context.getSharedPreferences("r3-" + UUID.randomUUID(), 0)

    @Before fun setUp() { FakeAndroidKeyStore.install(); FakeNet.install(); FakeNet.reset() }
    @After fun tearDown() = FakeNet.reset()

    private fun rec(key: String, t: String?, v: Any?) = JSONObject().put("key", key).put("value",
        JSONObject().apply { if (t != null) put("t", t); if (v != null) put("v", v) })

    @Test fun everyKindOfSettingRecord() {
        val s = AppSettings(prefs())
        s.applySync(listOf(
            rec("javaScript", "b", false), rec("blockPopups", "b", "yes"), rec("loadImages", "i", 1),
            rec("textZoom", "i", 120.0), rec("textZoom", "i", 120.5), rec("accentIndex", "i", 99), rec("newsCount", "i", 0),
            rec("homepage", "s", "https://h.example/"), rec("customSearch", "s", "https://s.example/?q=%s"), rec("customSearch", "s", "javascript:x"),
            rec("customSearch", "s", "  "), rec("translateLang", "s", 5), rec("themeMode", null, 1), rec("themeMode", "ii", 1),
            JSONObject().put("key", "themeMode"), JSONObject().put("value", JSONObject()), rec("site_perms", "s", "{}"),
        ))
        assertFalse(s.javaScript); assertTrue(s.blockPopups); assertEquals(120, s.textZoom); assertEquals(0, s.accentIndex)
        assertEquals("https://h.example/", s.homepage); assertEquals("  ", s.customSearch); assertEquals(20, s.newsCount)
    }

    @Test fun exportedSkipsTypesItCantSend() {
        val p = prefs()
        p.edit().putFloat("textZoom", 1.5f).putLong("themeMode", 2L).putString("homepage", "x").commit()
        val s = AppSettings(p)        // wrong types dropped at start
        assertEquals(100, s.textZoom); assertEquals(0, s.themeMode)
        assertTrue(s.exported().any { it.first == "homepage" })
    }

    @Test fun languageThroughAndroid() {
        val s = AppSettings(prefs()).also { it.appContext = context }
        for (v in listOf(0, 1, 2, 3, 4, 9)) s.updateAppLanguage(v)
        s.appContext = null
        s.updateAppLanguage(2)
    }

    @Test fun libraryEditsAndMerges() {
        val lib = Library(context, prefs(), "r3-${UUID.randomUUID()}.db")
        lib.importBookmarks(listOf(Bookmark("https://a.example/", "A", 10, "F"), Bookmark("https://b.example/", "B", 0, null)))
        lib.addFolder("Empty")
        lib.editBookmark(lib.bookmarks.first { it.url == "https://a.example/" }, "A", "https://a.example/", "Empty")
        lib.editBookmark(lib.bookmarks.first { it.url == "https://a.example/" }, "A", "https://a.example/", null)
        assertTrue("F" in lib.folders() && "Empty" in lib.folders())
        lib.mergeRemote(listOf(Bookmark("https://b.example/", "B2", 20), Bookmark("https://c.example/", "C", 0)),
            mapOf("https://a.example/" to 5L, "https://z.example/" to 1L), emptyList())
        lib.mergeRemote(emptyList(), mapOf("https://z.example/" to 0L), emptyList())
        assertEquals(setOf("https://a.example/", "https://b.example/", "https://c.example/"), lib.bookmarks.map { it.url }.toSet())
        lib.renameFolder("Missing", "Other")
        lib.deleteFolder("Missing")
    }

    @Test fun storeForAnExtraProfile() {
        val main = context.getSharedPreferences("liquidsurf", 0)
        main.edit().clear().commit()
        val p = Profiles.add(context, "Work")
        Profiles.choose(context, p.id)
        val store = BrowserStore(context)
        assertEquals(p.id, store.profile)
        assertEquals("user-${p.id}", com.example.liquidsurf.web.PrivateProfile.user)
        Profiles.choose(context, "")
        com.example.liquidsurf.web.PrivateProfile.user = null
    }

    @Test fun downloaderNotificationsAndControls() {
        Robolectric.setupContentProvider(FakeMediaProvider::class.java, "media")
        Peek.setField(Downloader, "loaded", false); Downloader.init(context); Downloader.items.clear()
        Downloader.updateAccent(0xFF112233.toInt())
        DownloadStatus.values().forEach { st ->
            val d = Download(1, "https://f.example/a", "a.zip", "application/zip", "", "", android.net.Uri.EMPTY).also { it.status = st; it.total = if (st == DownloadStatus.RUNNING) 0 else 100; it.done = 50 }
            Downloader.notification(d)
        }
        WebPrefs.downloadNotify = false
        FakeNet.route = { FakeNet.Response(200, "abc") }
        Downloader.start(context, "https://f.example/b.txt", null, null, "text/plain", null)
        repeat(50) { if (Downloader.items.firstOrNull()?.status == DownloadStatus.RUNNING) { Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper() } }
        WebPrefs.downloadNotify = true
        val id = Downloader.items.first().id
        assertTrue(Downloader.rename(context, id, "renamed"))
        assertTrue(Downloader.items.first().name.endsWith(".txt"))
        Downloader.pauseAll()
        // Wi-Fi only on a metered network: waits.
        WebPrefs.downloadWifiOnly = true
        org.robolectric.Shadows.shadowOf(context.getSystemService(android.net.ConnectivityManager::class.java)).setDefaultNetworkActive(true)
        Downloader.resume(context, id)
        WebPrefs.downloadWifiOnly = false
        Downloader.resume(context, 9999); Downloader.pause(context, 9999); Downloader.remove(context, 9999)
        Downloader.start(context, "data:text/plain,hello", null, null, null, null)
        Downloader.start(context, "data:;base64,!!!", null, null, "", null)
        Downloader.items.clear()
    }

    @Test fun usageDayAndSending() {
        Usage.init(context as android.app.Application, isEnabled = { true }, isSignedIn = { false }, dailyExtras = { listOf("x.y") })
        val app = Peek.field(Usage, "app") as android.app.Application
        val store = app.getSharedPreferences("usage", 0)
        store.edit().clear().commit()
        Peek.setField(Usage, "sending", false)          // a send from another test may still be marked as running
        Peek.call(Usage, "daily")
        val once = store.getLong("m:active", 0)
        Peek.call(Usage, "daily")         // same day: counted once
        assertEquals(once, store.getLong("m:active", 0))
        store.edit().putString("first", "2020-01-01").putString("day", "2020-01-02").commit()
        Peek.call(Usage, "daily")
        var body = ""
        FakeNet.route = { r -> body = r.body; FakeNet.Response(200, "{}") }
        Peek.setField(Usage, "since", 0L)
        Peek.setField(Usage, "sending", false)
        Peek.call(Usage, "left")
        repeat(50) { if (body.isEmpty()) Thread.sleep(20) }
        // Whatever is sent never holds an address.
        assertFalse(body, body.contains("http"))
        Thread.sleep(100)
        FakeNet.route = { FakeNet.Response(500) }
        Usage.add("again")
        Peek.call(Usage, "send")
        Thread.sleep(100)
    }

    private fun png(size: Int): String {
        val out = ByteArrayOutputStream()
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3366CC.toInt()) }.compress(Bitmap.CompressFormat.PNG, 100, out)
        return String(out.toByteArray(), Charsets.ISO_8859_1)
    }

    @Test fun faviconPageVariants() {
        FaviconCache.clear(context)
        FakeNet.route = { r ->
            when (r.url.host) {
                "noicons.example" -> if (r.url.path in listOf("", "/")) FakeNet.Response(200, "<html><link rel=\"stylesheet\" href=\"a.css\"><link rel='icon'></html>")
                    else if (r.url.path == "/favicon.ico") FakeNet.Response(200, png(32)) else FakeNet.Response(404)
                "www.google.com" -> FakeNet.Response(200, png(128))
                "nothing.example" -> FakeNet.Response(404)
                else -> null
            }
        }
        runBlocking { FaviconCache.ensure(context, "https://noicons.example/", minWidth = 96) }
        runBlocking { FaviconCache.ensure(context, "https://nothing.example/") }
        runBlocking { FaviconCache.ensure(context, "https://nothing.example/") }
        assertTrue(FakeNet.log.any { it.url.host == "www.google.com" })
        FaviconCache.load(context, "https://noicons.example/")
    }

    @Test fun sharedPinsAndGroupsMoveBetweenPhones() {
        // Two tab models stand in for two phones' tabs; sync runs on its own thread in other tests, here the
        // shared-tab records are checked through the model's board directly.
        val a = BrowserModel(context); val b = BrowserModel(context)
        val pin = a.newTab(url = "https://pin.example/"); a.togglePin(pin)
        val g1 = a.newTab(url = "https://g1.example/"); val g2 = a.newTab(url = "https://g2.example/"); a.createGroup(g1, g2)
        val records = com.example.liquidsurf.data.SharedTabs.records(a.sharing)
        com.example.liquidsurf.data.SharedTabs.apply(b.sharing, records.map { com.example.liquidsurf.data.SharedTabs.Incoming(it.kind, it.key, it.value) }, emptySet())
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(b.tabs.any { it.url == "https://pin.example/" && it.pinned })
        assertEquals(1, b.groups.size)
        (a.tabs + b.tabs).forEach { it.destroy() }
    }
}
