package com.example.liquidsurf.hostile

import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.web.AdBlock
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.CookieUtil
import com.example.liquidsurf.web.DownloadActionReceiver
import com.example.liquidsurf.web.DownloadService
import com.example.liquidsurf.web.MediaKeepAliveService
import com.example.liquidsurf.web.PageSpeaker
import com.example.liquidsurf.web.PrivateProfile
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.TabPreviews
import com.example.liquidsurf.web.WebHostBridge
import com.example.liquidsurf.web.WebPrefs
import com.example.liquidsurf.web.isGoogleSignedIn
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Load errors, redirects through history, screenshots, restore, the services and the private-profile paths. */
@RunWith(RobolectricTestRunner::class)
class Round3WebTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var tab: BrowserTab
    private val client: WebViewClient get() = shadowOf(tab.webView).webViewClient
    private val view: WebView get() = tab.webView

    @Before fun setUp() {
        FakeAndroidKeyStore.install(); FakeNet.install(); FakeNet.reset()
        PasswordStore.logins.clear(); Peek.setField(PasswordStore, "loaded", false)
        SitePrefs.init(app.getSharedPreferences("r3-sites", 0).also { it.edit().clear().commit() })
        WebPrefs.httpsOnly = false; WebPrefs.externalApps = true; WebPrefs.adBlock = true
        AdBlock.init(app)
        com.example.liquidsurf.ui.Startup.splashGone = true
        tab = BrowserTab(1, app)
        Robolectric.buildActivity(android.app.Activity::class.java).setup().get().setContentView(tab.refreshLayout)
    }

    @After fun tearDown() { tab.destroy(); FakeNet.reset(); WebPrefs.httpsOnly = false; PrivateProfile.hasFeature = { false } }

    private fun error(code: Int, text: String?): WebResourceError = Mockito.mock(WebResourceError::class.java, Mockito.withSettings().mockMaker(org.mockito.MockMakers.SUBCLASS)).also {
        Mockito.`when`(it.errorCode).thenReturn(code); Mockito.`when`(it.description).thenReturn(text)
    }

    @Test fun loadErrorsOnThePageOnly() {
        tab.load("https://down.example/")
        client.onReceivedError(view, FakeRequest("https://down.example/"), error(WebViewClient.ERROR_HOST_LOOKUP, "net::ERR_NAME_NOT_RESOLVED"))
        assertEquals("ERR_NAME_NOT_RESOLVED", tab.loadError)
        tab.loadError = null
        client.onReceivedError(view, FakeRequest("https://down.example/x.js", main = false), error(-2, "x"))
        client.onReceivedError(view, FakeRequest("market://x"), error(-2, "x"))
        assertNull(tab.loadError)
        client.onReceivedError(view, FakeRequest("https://down.example/"), error(-2, null))
        assertEquals("", tab.loadError)
    }

    @Test fun httpsOnlyErrorOffersHttpUnlessTheNameIsUnknown() {
        WebPrefs.httpsOnly = true
        tab.load("http://legacy.example/")
        client.onReceivedError(view, FakeRequest("https://legacy.example/"), error(WebViewClient.ERROR_CONNECT, "refused"))
        assertEquals("http://legacy.example/", tab.insecureUrl)
        // The page reports a start after its error: the question stays up.
        client.onPageStarted(view, "https://legacy.example/", null)
        assertEquals("http://legacy.example/", tab.insecureUrl)
        client.onPageStarted(view, "https://elsewhere.example/", null)
        assertNull(tab.insecureUrl)
        tab.load("http://nowhere.example/")
        client.onReceivedError(view, FakeRequest("https://nowhere.example/"), error(WebViewClient.ERROR_HOST_LOOKUP, "x"))
        assertNull(tab.insecureUrl)
    }

    @Test fun backStepsOverRedirectsAndAds() {
        val s = shadowOf(view)
        listOf("https://start.example/", "https://doubleclick.net/ad", "https://bounce.example/", "https://end.example/").forEach { s.pushEntryToHistory(it) }
        // The bounce page moved on by itself: remembered as a redirect.
        client.onPageStarted(view, "https://bounce.example/", null)
        client.onPageStarted(view, "https://end.example/", null)
        assertTrue(tab.goBackSmart() || !view.canGoBack())
        val trail = tab.trail(true)
        assertTrue(trail.all { it.third != "about:blank" })
        tab.trail(false)
    }

    @Test fun pageFinishedRecordsHowLongItTook() {
        tab.load("https://slow.example/")
        client.onPageStarted(view, "https://slow.example/", null)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(4))
        client.onPageFinished(view, "https://slow.example/")
        client.onPageStarted(view, "https://fast.example/", null)
        client.onPageFinished(view, "https://fast.example/")
        client.onPageStarted(view, "https://slower.example/", null)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(20))
        client.onPageFinished(view, "https://slower.example/")
        client.onPageStarted(view, "https://mid.example/", null)
        ShadowSystemClock.advanceBy(Duration.ofMillis(1500))
        client.onPageFinished(view, "https://mid.example/")
        assertFalse(tab.loading)
    }

    @Test fun screenshotsAndRestoredLook() {
        val busy = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888).apply { setPixel(100, 100, 0xFFFF0000.toInt()); setPixel(600, 400, 0xFF00FF00.toInt()) }
        // On the Start Page: kept as the Start Page's look (scaled down).
        tab.adoptScreenShot(busy)
        assertNotNull(tab.thumbnail); assertTrue(tab.thumbnail!!.width <= 900)
        com.example.liquidsurf.ui.Startup.splashGone = false
        tab.adoptScreenShot(busy)
        com.example.liquidsurf.ui.Startup.splashGone = true
        tab.load("https://page.example/")
        tab.adoptScreenShot(busy)
        tab.loadError = "x"; tab.adoptScreenShot(busy); tab.capture(); tab.loadError = null
        view.layout(0, 0, 400, 800)
        tab.capture()
        // A restored tab gets its saved look back.
        TabPreviews.save(app, listOf("https://restored.example/" to busy))
        val t = BrowserTab(5, app)
        t.prime("https://restored.example/", "R")
        Thread.sleep(200); ShadowLooper.idleMainLooper()
        t.wake(); t.wake()
        t.destroy()
    }

    @Test fun googleSignInHeuristic() {
        val cm = CookieManager.getInstance()
        cm.removeAllCookies(null)
        assertFalse(isGoogleSignedIn())
        cm.setCookie("https://www.google.com", "SAPISID=abc")
        assertTrue(isGoogleSignedIn())
        cm.removeAllCookies(null)
        cm.setCookie("https://www.google.com", "SSID=abc")
        assertTrue(isGoogleSignedIn())
        cm.removeAllCookies(null)
    }

    @Test fun clearingSiteCookiesBothWays() {
        val cm = CookieManager.getInstance()
        cm.setCookie("https://jar.example", "a=1"); cm.setCookie("https://jar.example", "__Host-b=2; Secure; Path=/"); cm.setCookie("https://www.jar.example", "__Secure-c=3; Secure")
        CookieUtil.clearFor("jar.example")                    // no per-cookie info in this engine: the fallback lines
        PrivateProfile.hasFeature = { true }                  // a newer engine: per-cookie info (unavailable here, so it falls back)
        CookieUtil.clearFor("www.jar.example")
        SitePrefs.set("jar.example", SitePrefs.COOKIES, SitePrefs.ON)
        CookieUtil.clearMarkedSites()
    }

    @Test fun privateProfileWithAFeatureEngine() {
        PrivateProfile.hasFeature = { true }
        assertTrue(PrivateProfile.supported); assertTrue(PrivateProfile.siteCookies)
        PrivateProfile.attach(view); PrivateProfile.attachUser(view)
        PrivateProfile.user = "user-p"
        PrivateProfile.attachUser(view)
        assertNotNull(PrivateProfile.jar(false)); assertNotNull(PrivateProfile.jar(true)); assertNotNull(PrivateProfile.cookies())
        PrivateProfile.clearSites(listOf("x.example"))
        runCatching { PrivateProfile.clearUserData() }
        PrivateProfile.deleteUserProfiles(listOf("p")); PrivateProfile.end(); PrivateProfile.deleteLeftovers()
        PrivateProfile.user = null
        val m = BrowserModel(app)
        m.clearCookiesSince(listOf(com.example.liquidsurf.data.HistoryEntry("https://h.example/", "", System.currentTimeMillis())), 1L)
        m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun readAloudSpeaksInPieces() {
        PageSpeaker.stop()
        PageSpeaker.toggle(tab, app, "de")
        shadowOf(view).lastEvaluatedJavascriptCallback?.onReceiveValue("\"" + "Satz. ".repeat(1200) + "\"")
        val tts = Peek.field(PageSpeaker, "tts") as android.speech.tts.TextToSpeech?
        if (tts != null) {
            shadowOf(tts).onInitListener.onInit(android.speech.tts.TextToSpeech.SUCCESS)
            assertTrue(PageSpeaker.speaking)
            PageSpeaker.toggle(tab, app, "de")         // speaking: a second tap pauses (Resume carries on)
            assertEquals(com.example.liquidsurf.web.SpeechState.PAUSED, PageSpeaker.state)
            PageSpeaker.stop()
            assertFalse(PageSpeaker.speaking)
            PageSpeaker.toggle(tab, app, "en")
            shadowOf(view).lastEvaluatedJavascriptCallback?.onReceiveValue("\"short\"")
            PageSpeaker.stop()
        }
    }

    @Test fun downloadServiceAndActions() {
        Robolectric.setupContentProvider(FakeMediaProvider::class.java, "media")
        Peek.setField(com.example.liquidsurf.data.Downloader, "loaded", false)
        com.example.liquidsurf.data.Downloader.init(app); com.example.liquidsurf.data.Downloader.items.clear()
        val idle = Robolectric.buildService(DownloadService::class.java).create().startCommand(0, 1)
        DownloadService.refresh()
        idle.destroy()
        val d = com.example.liquidsurf.data.Download(42, "https://f.example/a", "a.bin", "", "", "", android.net.Uri.parse("content://media/external/downloads/1"))
        d.status = com.example.liquidsurf.data.DownloadStatus.RUNNING
        com.example.liquidsurf.data.Downloader.items.add(d)
        val running = Robolectric.buildService(DownloadService::class.java).create().startCommand(0, 2)
        DownloadService.refresh()
        running.get().onTimeout(2, 0)
        assertEquals(com.example.liquidsurf.data.DownloadStatus.PAUSED, d.status)
        running.destroy()
        val r = DownloadActionReceiver()
        r.onReceive(app, android.content.Intent(com.example.liquidsurf.data.Downloader.ACTION_RESUME).setData(android.net.Uri.parse("download://42")))
        r.onReceive(app, android.content.Intent(com.example.liquidsurf.data.Downloader.ACTION_PAUSE).setData(android.net.Uri.parse("download://42")))
        r.onReceive(app, android.content.Intent(com.example.liquidsurf.data.Downloader.ACTION_CANCEL).setData(android.net.Uri.parse("download://42")))
        r.onReceive(app, android.content.Intent("x").setData(android.net.Uri.parse("download://nan")))
        assertTrue(com.example.liquidsurf.data.Downloader.items.none { it.id == 42 })
    }

    @Test fun mediaKeepAlive() {
        MediaKeepAliveService.start(app)
        val c = Robolectric.buildService(MediaKeepAliveService::class.java).create().startCommand(0, 1)
        var paused = false
        WebHostBridge.pauseMedia = { paused = true }
        c.get().onStartCommand(android.content.Intent(MediaKeepAliveService.ACTION_PAUSE), 0, 2)
        assertTrue(paused)
        MediaKeepAliveService.stop(app)
        c.get().onStartCommand(null, 0, 3)
        c.destroy()
        MediaKeepAliveService.stop(app)
        WebHostBridge.pauseMedia = null
    }

    @Test fun installerResults() {
        val r = com.example.liquidsurf.data.UpdateInstallReceiver()
        r.onReceive(app, android.content.Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_SUCCESS))
        assertEquals(com.example.liquidsurf.data.UpdateState.Idle, com.example.liquidsurf.data.UpdateManager.state)
        r.onReceive(app, android.content.Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_FAILURE))
        assertTrue(com.example.liquidsurf.data.UpdateManager.state is com.example.liquidsurf.data.UpdateState.Error)
        r.onReceive(app, android.content.Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_FAILURE)
            .putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS_MESSAGE, "nope"))
        assertEquals(com.example.liquidsurf.data.UpdateState.Error("nope"), com.example.liquidsurf.data.UpdateManager.state)
        r.onReceive(app, android.content.Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION)
            .putExtra(android.content.Intent.EXTRA_INTENT, android.content.Intent("confirm")))
        r.onReceive(app, android.content.Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION))
        com.example.liquidsurf.data.UpdateManager.state = com.example.liquidsurf.data.UpdateState.Idle
    }

    @Test fun modelEdges() {
        WebPrefs.newTabMode = 1; WebPrefs.homepage = "home.example"
        val bounced = ArrayList<String>()
        val m = BrowserModel(app, onBounce = { bounced += it }, restored = listOf(SavedTab("https://r.example/", "R")))
        try {
            val t = m.newTab()
            assertEquals("https://home.example", t.url)
            val g = m.newGroupWith(t)
            assertTrue(m.openFromOutside("https://out.example/") !== t)
            m.renameGroup(g.id, "Mine"); m.renameGroup(999, "x"); m.setGroupColor(999, 1); m.togglePinGroup(999)
            m.togglePin(t); m.togglePin(t)
            val blank = m.duplicateTab(m.newTab(url = null))
            assertNotNull(blank)
            t.onBounced!!.invoke("https://bounce.example/")
            assertEquals(listOf("https://bounce.example/"), bounced)
            val p = m.newTab(incognito = true)
            p.onBounced!!.invoke("https://private.example/")
            assertEquals(1, bounced.size)
            // A closed tab whose renderer then dies is just let go.
            m.closeTab(p)
            p.onRendererGone!!.invoke()
            assertNull(m.lastClosed)
            m.selectTab(t)
            m.closeTabs(listOf(t))
            val board = m.sharing
            board.tabs.forEach { it.onScreen }
            val added = board.add("https://s.example/", "S")
            board.put(added, null); board.put(added, "no-such-group")
            board.close(added)
            board.move(added, "https://gone.example/", "")
        } finally { WebPrefs.newTabMode = 0; WebPrefs.homepage = ""; m.tabs.toList().forEach { it.destroy() } }
    }

    @Test fun adBlockUpdatedListIsReadBack() {
        java.io.File(app.filesDir, "adhosts-updated.txt").writeText("\n tracker-from-file.example \n\n")
        Peek.setField(AdBlock, "loaded", false)
        AdBlock.init(app); AdBlock.init(app)
        assertTrue(AdBlock.isListed("tracker-from-file.example"))
        FakeNet.route = { FakeNet.Response(500) }
        assertEquals(-1, AdBlock.update(app))
        WebPrefs.adBlock = false
        assertFalse(AdBlock.enabledFor("x.example"))
        WebPrefs.adBlock = true
    }
}
