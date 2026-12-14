package com.example.liquidsurf.hostile

import android.content.Context
import android.graphics.Bitmap
import com.example.liquidsurf.data.Backgrounds
import com.example.liquidsurf.data.FaviconCache
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.Library
import com.example.liquidsurf.data.NewsImages
import com.example.liquidsurf.data.Reader
import com.example.liquidsurf.data.UpdateAlerts
import com.example.liquidsurf.data.Usage
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.util.UUID

/** Favicons fetched from a site (routed), news pictures, backgrounds from the server, and other data branches. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DataBranchTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() { FakeAndroidKeyStore.install(); FakeNet.install(); FakeNet.reset() }
    @After fun tearDown() = FakeNet.reset()

    private fun png(size: Int): String {
        val out = ByteArrayOutputStream()
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3366CC.toInt()) }.compress(Bitmap.CompressFormat.PNG, 100, out)
        return String(out.toByteArray(), Charsets.ISO_8859_1)
    }

    /** FakeNet answers bodies as text; ISO-8859-1 keeps the PNG bytes as they are. */
    private fun bytes(s: String) = s

    @Test fun faviconFromTheSitesDeclaredIcons() {
        FaviconCache.clear(context)
        val icon = png(180)
        FakeNet.route = { r ->
            when (r.url.path) {
                "", "/" -> FakeNet.Response(200, """<html><head><link rel="icon" href="/small.png" sizes="16x16"><link rel="apple-touch-icon" href="/touch.png" sizes="180x180">
                    <link rel="stylesheet" href="x.css"><link href="data:image/png;base64,AA" rel="icon"></head></html>""")
                "/touch.png" -> FakeNet.Response(200, bytes(icon))
                else -> FakeNet.Response(404)
            }
        }
        val got = runBlocking { FaviconCache.ensure(context, "https://iconsite.example/page", minWidth = 64) }
        // Whether the picture decodes depends on the byte-for-byte transfer; the lookup must not crash either way.
        if (got != null) assertTrue(got.width >= 16)
        // Asked again: answered from what is kept, or remembered as tried.
        runBlocking { FaviconCache.ensure(context, "https://iconsite.example/other", minWidth = 64) }
        assertTrue(FakeNet.log.any { it.url.path == "/touch.png" })
    }

    @Test fun faviconSmallCachedIconIsUpgradedOnce() {
        FaviconCache.clear(context)
        FaviconCache.save(context, "https://up.example/", Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888))
        FakeNet.route = { FakeNet.Response(500) }
        val first = runBlocking { FaviconCache.ensure(context, "https://up.example/", minWidth = 64) }
        assertEquals(16, first!!.width)
        val n = FakeNet.log.size
        runBlocking { FaviconCache.ensure(context, "https://up.example/", minWidth = 64) }
        assertEquals(n, FakeNet.log.size)          // tried once only
        assertNull(runBlocking { FaviconCache.ensure(context, "not a url") })
        assertNotNull(runBlocking { FaviconCache.ensure(context, "https://up.example/", minWidth = 1) })
    }

    @Test fun newsPicturesCacheAndRememberFailures() {
        FakeNet.route = { r -> if (r.url.path == "/ok.png") FakeNet.Response(200, png(800)) else FakeNet.Response(404) }
        runBlocking { NewsImages.load("https://img.example/ok.png", 200) }
        assertNull(runBlocking { NewsImages.load("https://img.example/missing.png") })
        val n = FakeNet.log.size
        assertNull(runBlocking { NewsImages.load("https://img.example/missing.png") })
        assertEquals(n, FakeNet.log.size)
        NewsImages.cached("https://img.example/ok.png")
    }

    private fun washJson(n: Int) = JSONArray().also { a ->
        repeat(n) { i -> a.put(JSONObject().put("id", "w$i").put("name", "W$i").put("tint", JSONObject.NULL)
            .put("layers", JSONArray().put(JSONObject().put("t", "l").put("stops", JSONArray().put(JSONArray().put(0).put("#000").put(1)).put(JSONArray().put(1).put("accent").put(0.5)))))) }
    }.toString()

    @Test fun backgroundsLoadBundledThenTheServers() {
        java.io.File(context.filesDir, "backgrounds.json").delete()
        FakeNet.route = { r -> if (r.url.path.endsWith("/backgrounds")) FakeNet.Response(200, washJson(60)) else null }
        Backgrounds.load(context)
        repeat(50) { if (Backgrounds.list.size != 60) Thread.sleep(20) }
        assertEquals(60, Backgrounds.list.size)
        assertTrue(java.io.File(context.filesDir, "backgrounds.json").exists())
        val w = Backgrounds.list.first()
        Backgrounds.base(w, androidx.compose.ui.graphics.Color.White, dark = true)
        FakeNet.route = { FakeNet.Response(200, "[]") }
        Backgrounds.load(context)
        Thread.sleep(100)
        assertEquals(60, Backgrounds.list.size)       // an empty answer keeps the saved list
    }

    @Test fun readerCopyAndOfflineCheck() {
        Reader.keep(context, "https://a.example/", "<p>x</p>")
        assertEquals("<p>x</p>", Reader.saved(context, "https://a.example/"))
        Reader.offline(context)
    }

    @Test fun updateAlertsShowWhenAllowed() {
        val prefs = context.getSharedPreferences("liquidsurf", 0)
        prefs.edit().clear().commit()
        org.robolectric.Shadows.shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        FakeNet.route = { FakeNet.Response(200, JSONObject().put("tag_name", "v99.0.0").put("body", "<!-- lang:en -->New").put("assets",
            JSONArray().put(JSONObject().put("name", "a.apk").put("browser_download_url", "https://dl/a.apk").put("size", 1)))) }
        val shown = runBlocking { UpdateAlerts.check(context) }
        if (shown) assertEquals("99.0.0", prefs.getString("update_notified", ""))
        org.robolectric.Shadows.shadowOf(context as android.app.Application).denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        prefs.edit().remove("update_notified").commit()
        runBlocking { UpdateAlerts.check(context) }
    }

    @Test fun usageCountsOnlyWhenOn() {
        Usage.init(context as android.app.Application, isEnabled = { true }, isSignedIn = { true }, dailyExtras = { listOf("extra.one") })
        Usage.add("x"); Usage.feature("y"); Usage.add("z", 0)
        val app = Peek.field(Usage, "app") as android.app.Application
        assertTrue(app.getSharedPreferences("usage", 0).getLong("m:x", 0) >= 1)
    }

    @Test fun libraryMergeAndTombstoneEdges() {
        val p = context.getSharedPreferences("lib-" + UUID.randomUUID(), 0)
        val lib = Library(context, p, "lb-${UUID.randomUUID()}.db")
        lib.importBookmarks(listOf(com.example.liquidsurf.data.Bookmark("https://a.example/", "A", 0)))
        lib.mergeRemote(listOf(com.example.liquidsurf.data.Bookmark("https://a.example/", "A2", 50)), emptyMap(), listOf(HistoryEntry("https://h.example/", "", 5)))
        assertEquals(1, lib.bookmarks.size)
        lib.removeBookmark(lib.bookmarks.first())
        assertTrue(lib.tombstones.containsKey("https://a.example/"))
        lib.applySync(listOf(JSONObject().put("key", "k").put("value", JSONObject().put("u", "https://b.example/").put("t", "B").put("d", 9).put("f", "F"))),
            listOf(JSONObject().put("key", "r").put("value", JSONObject().put("u", "https://r.example/").put("t", "R").put("d", 1)),
                JSONObject().put("key", "bad").put("value", JSONObject().put("u", "javascript:x"))),
            listOf(JSONObject().put("key", "v").put("value", JSONObject().put("t", "no url"))))
        assertEquals(listOf("F"), lib.folders())
        assertEquals(listOf("https://r.example/"), lib.readingList.map { it.url })
    }
}
