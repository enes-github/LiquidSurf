package com.example.liquidsurf.hostile

import android.graphics.Bitmap
import com.example.liquidsurf.data.FaviconCache
import com.example.liquidsurf.data.UpdateManager
import com.example.liquidsurf.data.UpdateState
import com.example.liquidsurf.data.Usage
import com.example.liquidsurf.web.TabPreviews
import kotlinx.coroutines.runBlocking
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
class SmallPiecesHostileTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() { FakeNet.install(); FakeNet.reset() }
    @After fun tearDown() = FakeNet.reset()

    // ------------------------------------------------------------- usage counters

    @Test fun usageCountsOnlyWhenOnAndNeverSendsAddresses() {
        val store = app.getSharedPreferences("usage", 0)
        var enabled = true
        Usage.init(app, isEnabled = { enabled }, isSignedIn = { false })
        Usage.add("pages"); Usage.add("pages", 2); Usage.add("pages", 0); Usage.add("pages", -5); Usage.feature("pin")
        // The first Application wins inside Usage; read through whichever it bound to.
        val bound = (Peek.field(Usage, "app") as android.app.Application).getSharedPreferences("usage", 0)
        assertTrue(bound.getLong("m:pages", 0) >= 3)
        assertTrue(bound.getLong("m:f.pin", 0) >= 1)
        enabled = false
        val before = bound.getLong("m:pages", 0)
        Usage.add("pages")
        assertEquals(before, bound.getLong("m:pages", 0))
        enabled = true
        // A day of use: activity start and stop send the totals.
        val bodies = java.util.Collections.synchronizedList(ArrayList<String>())
        FakeNet.route = { r -> if (r.url.path.endsWith("/telemetry")) { bodies += r.body; FakeNet.Response(200, "{}") } else null }
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        Robolectric.buildActivity(android.app.Activity::class.java) // a second, unused
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(90))
        activity.finish()
        Robolectric.buildActivity(android.app.Activity::class.java).setup().stop()
        repeat(20) { if (bodies.isEmpty()) Thread.sleep(50) }
        ShadowLooper.idleMainLooper()
        bodies.forEach { b ->
            val counts = JSONObject(b).getJSONObject("counts")
            assertFalse(b, b.contains("http") || b.contains("example"))
            counts.keys().forEach { k -> assertTrue(k, k.matches(Regex("[a-z0-9_.]+"))) }
        }
        store.edit().clear().commit()
    }

    // ------------------------------------------------------------- tab previews

    @Test fun previewsAreKeptOnlyForOpenPages() {
        val a = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        TabPreviews.save(app, listOf("https://a.com" to a, "https://b.com" to a))
        assertEquals(2, File(app.filesDir, "tab-previews").listFiles()!!.size)
        TabPreviews.save(app, listOf("https://a.com" to null))
        assertEquals(1, File(app.filesDir, "tab-previews").listFiles()!!.size)
        assertNull(TabPreviews.load(app, "https://never.com"))
        TabPreviews.clear(app)
        assertFalse(File(app.filesDir, "tab-previews").exists())
    }

    @Test fun recycledShotIsSkipped() {
        val a = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).also { it.recycle() }
        TabPreviews.save(app, listOf("https://a.com" to a))
        assertTrue(File(app.filesDir, "tab-previews").listFiles().orEmpty().isEmpty())
    }

    // ------------------------------------------------------------- favicons

    @Test fun faviconsByHostSharperOnesWin() {
        FaviconCache.clear(app)
        val small = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val big = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        FaviconCache.save(app, "https://www.a.com/x", small)
        assertEquals(16, FaviconCache.load(app, "https://a.com/other")!!.width)
        FaviconCache.save(app, "https://a.com/", big)
        FaviconCache.save(app, "https://a.com/", small)        // never replaced by a smaller one
        assertEquals(64, FaviconCache.load(app, "https://a.com")!!.width)
        FaviconCache.save(app, "https://a.com/", null)
        FaviconCache.save(app, "not a url", big)
        FaviconCache.save(app, "https://b.com", Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888))
        assertNull(FaviconCache.load(app, "https://b.com"))
        assertNull(FaviconCache.load(app, "javascript:alert(1)"))
    }

    @Test fun faviconEnsureGivesUpQuietlyOffline() {
        FaviconCache.clear(app)
        FakeNet.route = { null }
        assertNull(runBlocking { FaviconCache.ensure(app, "https://offline.example/") })
        assertNull(runBlocking { FaviconCache.ensure(app, "https://offline.example/") })     // remembered as failed
    }

    @Test fun faviconEnsureAsksAThirdPartyServiceForSmallIcons() {
        // The doc of FaviconCache says "no network favicon service"; ensure() still asks Google's s2 service
        // with the site's host when the site's own icons are small or missing. Recorded for the report.
        FaviconCache.clear(app)
        val hosts = java.util.Collections.synchronizedList(ArrayList<String>())
        FakeNet.route = { r -> hosts += r.url.host; FakeNet.Response(404) }
        runBlocking { FaviconCache.ensure(app, "https://private-site.example/") }
        assertTrue(hosts.toString(), hosts.contains("www.google.com"))
    }

    // ------------------------------------------------------------- installing an update

    @Test fun installWithoutPermissionAsksForIt() {
        UpdateManager.state = UpdateState.Available("9.9.9", "", "https://dl/x.apk", 10)
        org.robolectric.Shadows.shadowOf(app.packageManager).setCanRequestPackageInstalls(false)
        runBlocking { UpdateManager.downloadAndInstall(app) }
        assertEquals(UpdateState.NeedsPermission, UpdateManager.state)
        UpdateManager.state = UpdateState.Idle
        runBlocking { UpdateManager.downloadAndInstall(app) }          // nothing available: nothing happens
        assertEquals(UpdateState.Idle, UpdateManager.state)
    }

    @Test fun failedUpdateDownloadSaysSo() {
        UpdateManager.state = UpdateState.Available("9.9.9", "", "https://dl.example/x.apk", 10)
        org.robolectric.Shadows.shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
        FakeNet.route = { null }
        runBlocking { UpdateManager.downloadAndInstall(app) }
        assertTrue(UpdateManager.state is UpdateState.Error)
        UpdateManager.state = UpdateState.Idle
    }

    @Test fun updateDownloadReportsProgressAndInstalls() {
        UpdateManager.state = UpdateState.Available("9.9.9", "", "https://dl.example/x.apk", 10)
        org.robolectric.Shadows.shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
        FakeNet.route = { FakeNet.Response(200, "x".repeat(300_000)) }
        runBlocking { UpdateManager.downloadAndInstall(app) }
        val s = UpdateManager.state
        assertTrue(s.toString(), s == UpdateState.Installing || s is UpdateState.Error)
        assertNotNull(File(app.cacheDir, "updates/update.apk").takeIf { it.length() == 300_000L })
        UpdateManager.state = UpdateState.Idle
    }
}
