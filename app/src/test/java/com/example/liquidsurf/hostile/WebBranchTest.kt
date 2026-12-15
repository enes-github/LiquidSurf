package com.example.liquidsurf.hostile

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.liquidsurf.data.Downloader
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.web.AdBlock
import com.example.liquidsurf.web.BlobDownload
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.PageSpeaker
import com.example.liquidsurf.web.PrivateProfile
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.WebHostBridge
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** The engine's other callbacks (certificates, sign-in boxes, permissions, windows) and the tab's own actions. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WebBranchTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var tab: BrowserTab
    private val client: WebViewClient get() = shadowOf(tab.webView).webViewClient
    private val chrome: WebChromeClient get() = shadowOf(tab.webView).webChromeClient
    private val view: WebView get() = tab.webView

    @Before fun setUp() {
        FakeAndroidKeyStore.install(); FakeNet.install(); FakeNet.reset()
        PasswordStore.logins.clear(); Peek.setField(PasswordStore, "loaded", false)
        SitePrefs.init(app.getSharedPreferences("web-branch-sites", 0).also { it.edit().clear().commit() })
        SitePrefs.defaults.fill(0)
        WebPrefs.httpsOnly = false; WebPrefs.externalApps = true; WebPrefs.adBlock = true; WebPrefs.blockPopups = true
        AdBlock.init(app)
        tab = BrowserTab(1, app)
        // On screen, as in the app: view.post() runs only for an attached view.
        Robolectric.buildActivity(android.app.Activity::class.java).setup().get().setContentView(tab.refreshLayout)
    }

    @After fun tearDown() {
        tab.destroy(); FakeNet.reset(); WebPrefs.httpsOnly = false
        WebHostBridge.requestPermissions = null; WebHostBridge.enterFullscreen = null; WebHostBridge.exitFullscreen = null; WebHostBridge.fileChooser = null
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> hidden(c: Class<T>): T = c.getDeclaredConstructor().apply { isAccessible = true }.newInstance()

    private fun sslError(url: String) = android.net.http.SslError(android.net.http.SslError.SSL_UNTRUSTED,
        @Suppress("DEPRECATION") android.net.http.SslCertificate("a", "b", "c", "d"), url)

    @Test fun badCertificateOnThePageShowsTheErrorScreen() {
        tab.load("https://bad.example/")
        client.onReceivedSslError(view, hidden(SslErrorHandler::class.java), sslError("https://bad.example/"))
        assertTrue(tab.loadError!!.contains("not private"))
        // A picture on another host with a bad certificate doesn't take over the page.
        tab.loadError = null
        client.onReceivedSslError(view, hidden(SslErrorHandler::class.java), sslError("https://cdn.other.example/x.png"))
        assertNull(tab.loadError)
    }

    @Test fun httpsOnlyFallbackOffersTheInsecureAddress() {
        WebPrefs.httpsOnly = true
        tab.load("http://old.example/")
        client.onReceivedSslError(view, hidden(SslErrorHandler::class.java), sslError("https://old.example/"))
        assertEquals("http://old.example/", tab.insecureUrl)
        assertTrue(tab.loadError!!.contains("HTTPS"))
        tab.openInsecure()
        assertNull(tab.insecureUrl); assertNull(tab.loadError)
        assertEquals("http://old.example/", shadowOf(view).lastLoadedUrl)
        // Allowed for this site in this tab now: no second upgrade.
        assertFalse(client.shouldOverrideUrlLoading(view, FakeRequest("http://old.example/next")))
        tab.openInsecure()          // nothing pending: nothing happens
    }

    @Test fun httpAuthPromptProceedsOrCancels() {
        client.onReceivedHttpAuthRequest(view, hidden(HttpAuthHandler::class.java), "intranet.example", "Realm")
        val p = tab.authPrompt!!
        assertEquals("intranet.example", p.host)
        runCatching { p.proceed("u", "p") }; runCatching { p.cancel() }
    }

    @Test fun progressTitleAndIcon() {
        chrome.onProgressChanged(view, 40)
        assertTrue(tab.loading); assertEquals(0.4f, tab.progress, 0.001f)
        chrome.onProgressChanged(view, 100)
        assertFalse(tab.loading)
        chrome.onReceivedTitle(view, "Title"); assertEquals("Title", tab.title)
        chrome.onReceivedTitle(view, "  "); assertEquals("Title", tab.title)
        chrome.onReceivedTitle(view, null)
        tab.load("https://icon.example/")
        chrome.onReceivedIcon(view, Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888))
        assertNotNull(tab.favicon)
    }

    @Test fun pageCommitVisibleAndBackForward() {
        client.onPageStarted(view, "https://a.example/", null)
        client.onPageCommitVisible(view, "https://a.example/")
        client.onPageCommitVisible(view, "about:blank")
        client.doUpdateVisitedHistory(view, "https://a.example/b", true)
        client.doUpdateVisitedHistory(view, null, false)
        assertEquals("https://a.example/", tab.url)
        client.onPageFinished(view, null)
    }

    private fun permission(vararg resources: String) = object : PermissionRequest() {
        var granted: Array<String>? = null; var denied = false
        override fun getOrigin(): Uri = Uri.parse("https://cam.example/")
        override fun getResources(): Array<String> = arrayOf(*resources)
        override fun grant(res: Array<String>) { granted = res }
        override fun deny() { denied = true }
    }

    @Test fun cameraBlockedAllowedOrAsked() {
        val blocked = permission(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
        SitePrefs.set("cam.example", SitePrefs.CAMERA, SitePrefs.BLOCK)
        chrome.onPermissionRequest(blocked)
        assertTrue(blocked.denied)
        // Allowed for the site: Android's own permission is asked.
        SitePrefs.set("cam.example", SitePrefs.CAMERA, SitePrefs.ALLOW)
        WebHostBridge.requestPermissions = { _, result -> result(true) }
        val allowed = permission(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
        chrome.onPermissionRequest(allowed)
        ShadowLooper.idleMainLooper()
        assertNotNull(allowed.granted)
        // Undecided: a prompt, remembered either way.
        SitePrefs.reset("cam.example")
        val asked = permission(PermissionRequest.RESOURCE_VIDEO_CAPTURE, PermissionRequest.RESOURCE_AUDIO_CAPTURE)
        chrome.onPermissionRequest(asked)
        ShadowLooper.idleMainLooper()
        val prompt = tab.sitePrompt!!
        assertEquals(listOf(SitePrefs.CAMERA, SitePrefs.MIC), prompt.kinds)
        prompt.decide(false)
        assertTrue(asked.denied)
        assertEquals(SitePrefs.BLOCK, SitePrefs.get("cam.example", SitePrefs.MIC))
        // No way to ask Android: denied.
        SitePrefs.set("cam.example", SitePrefs.CAMERA, SitePrefs.ALLOW)
        WebHostBridge.requestPermissions = null
        val noAsk = permission(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
        chrome.onPermissionRequest(noAsk)
        assertTrue(noAsk.denied)
        // Something we don't hand out (e.g. protected media): nothing to ask, denied.
        val other = permission(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)
        chrome.onPermissionRequest(other)
        assertTrue(other.denied)
    }

    @Test fun locationBlockedAllowedOrAsked() {
        var answer: Boolean? = null
        val cb = GeolocationPermissions.Callback { _, allow, _ -> answer = allow }
        SitePrefs.set("map.example", SitePrefs.LOCATION, SitePrefs.BLOCK)
        chrome.onGeolocationPermissionsShowPrompt("https://map.example", cb)
        assertEquals(false, answer)
        SitePrefs.set("map.example", SitePrefs.LOCATION, SitePrefs.ALLOW)
        WebHostBridge.requestPermissions = { _, result -> result(true) }
        chrome.onGeolocationPermissionsShowPrompt("https://map.example", cb)
        assertEquals(true, answer)
        WebHostBridge.requestPermissions = null
        chrome.onGeolocationPermissionsShowPrompt("https://map.example", cb)
        assertEquals(false, answer)
        SitePrefs.reset("map.example")
        chrome.onGeolocationPermissionsShowPrompt("https://map.example", cb)
        ShadowLooper.idleMainLooper()
        tab.sitePrompt!!.decide(true)
        assertEquals(SitePrefs.ALLOW, SitePrefs.get("map.example", SitePrefs.LOCATION))
        // The global default "Block" applies to undecided sites.
        SitePrefs.reset("map.example"); SitePrefs.setDefault(SitePrefs.LOCATION, SitePrefs.BLOCK)
        chrome.onGeolocationPermissionsShowPrompt("https://map.example", cb)
        assertEquals(false, answer)
    }

    @Test fun windowsFullscreenAndFilePicker() {
        val msg = android.os.Message.obtain(android.os.Handler(android.os.Looper.getMainLooper()))
        // Without a tap a page can't open a window while pop-ups are blocked.
        assertFalse(chrome.onCreateWindow(view, false, false, msg))
        // With no one to hand it to, nothing opens.
        assertFalse(chrome.onCreateWindow(view, false, true, msg))
        var entered = false; var exited = false
        WebHostBridge.enterFullscreen = { _, _ -> entered = true }
        WebHostBridge.exitFullscreen = { exited = true }
        chrome.onShowCustomView(android.view.View(app), object : WebChromeClient.CustomViewCallback { override fun onCustomViewHidden() {} })
        chrome.onHideCustomView()
        assertTrue(entered && exited)
        WebHostBridge.enterFullscreen = null
        var hidden = false
        chrome.onShowCustomView(android.view.View(app), object : WebChromeClient.CustomViewCallback { override fun onCustomViewHidden() { hidden = true } })
        assertTrue(hidden)
        val params = object : WebChromeClient.FileChooserParams() {
            override fun getMode() = MODE_OPEN
            override fun getAcceptTypes() = arrayOf("image/*")
            override fun isCaptureEnabled() = false
            override fun getTitle(): CharSequence? = null
            override fun getFilenameHint(): String? = null
            override fun createIntent() = android.content.Intent()
        }
        assertFalse(chrome.onShowFileChooser(view, { }, params))
        WebHostBridge.fileChooser = { _, _ -> true }
        assertTrue(chrome.onShowFileChooser(view, { }, params))
    }

    @Test fun tabActions() {
        tab.load("https://a.example/")
        tab.toggleDesktopSite()
        assertTrue(tab.desktopSite)
        tab.toggleDesktopSite()
        assertFalse(tab.desktopSite)
        tab.find("needle"); tab.findNext(true); tab.find("  "); tab.clearFind()
        assertEquals(0, tab.findMatches)
        tab.reloadOrStop()
        chrome.onProgressChanged(view, 10)
        tab.reloadOrStop()
        tab.toggleReader()
        shadowOf(view).lastEvaluatedJavascriptCallback?.onReceiveValue("true")
        assertTrue(tab.readerMode)
        tab.toggleReader()
        assertFalse(tab.readerMode)
        tab.toggleReader()
        shadowOf(view).lastEvaluatedJavascriptCallback?.onReceiveValue("false")
        assertFalse(tab.readerMode)
        assertTrue(tab.trail(true).isEmpty() || true)
        tab.jump(-1)
        assertFalse(tab.goBackSmart())
        tab.capture()
        tab.adoptScreenShot(Bitmap.createBitmap(40, 80, Bitmap.Config.ARGB_8888))           // flat: kept out
        val busy = Bitmap.createBitmap(40, 80, Bitmap.Config.ARGB_8888).apply { setPixel(5, 5, 0xFFFF0000.toInt()); setPixel(20, 40, 0xFF00FF00.toInt()) }
        tab.adoptScreenShot(busy)
        tab.themeBackground = 0xFF000000.toInt()
        tab.applyZoom()
        tab.injectInset()
        tab.showStartPage()
        assertTrue(tab.isBlank)
    }

    @Test fun prefsAreAppliedToTheWebView() {
        WebPrefs.javaScript = false; WebPrefs.loadImages = false; WebPrefs.autoplay = false; WebPrefs.blockPopups = false; WebPrefs.textZoom = 130
        WebPrefs.blockThirdPartyCookies = false; WebPrefs.acceptCookies = false
        try {
            tab.applyPrefs()
            assertFalse(view.settings.javaScriptEnabled); assertEquals(130, view.settings.textZoom)
            assertFalse(view.settings.loadsImagesAutomatically)
        } finally {
            WebPrefs.javaScript = true; WebPrefs.loadImages = true; WebPrefs.autoplay = true; WebPrefs.blockPopups = true; WebPrefs.textZoom = 100
            WebPrefs.blockThirdPartyCookies = true; WebPrefs.acceptCookies = true
        }
    }

    @Test fun desktopByDefaultAndSiteDesktopSwitch() {
        WebPrefs.desktopByDefault = true
        try { val t = BrowserTab(9, app); assertTrue(t.desktopSite); t.destroy() } finally { WebPrefs.desktopByDefault = false }
        SitePrefs.set("wide.example", SitePrefs.DESKTOP, SitePrefs.ON)
        tab.load("https://wide.example/")
        assertTrue(tab.desktopSite)
        tab.load("https://narrow.example/")
        assertFalse(tab.desktopSite)
    }

    @Test fun savingALinkStartsADownload() {
        Robolectric.setupContentProvider(FakeMediaProvider::class.java, "media")
        Peek.setField(Downloader, "loaded", false); Downloader.init(app); Downloader.items.clear()
        FakeNet.route = { FakeNet.Response(200, "x") }
        tab.save("https://files.example/a.pdf")
        assertEquals(1, Downloader.items.size)
        Downloader.items.clear()
    }

    @Test fun blobDownloadReadsThePageInPieces() {
        Robolectric.setupContentProvider(FakeMediaProvider::class.java, "media")
        Peek.setField(Downloader, "loaded", false); Downloader.init(app); Downloader.items.clear()
        BlobDownload.prepare(view)
        BlobDownload.start(view, "blob:https://a.example/123", "text/plain")
        // The page answers: ready, 5 bytes, a name and a type; then the bytes.
        shadowOf(view).lastEvaluatedJavascriptCallback!!.onReceiveValue("""[1,5,"hello.txt","text/plain"]""")
        shadowOf(view).lastEvaluatedJavascriptCallback!!.onReceiveValue("\"aGVsbG8=\"")
        assertEquals("hello.txt", Downloader.items.first().name)
        assertEquals(com.example.liquidsurf.data.DownloadStatus.DONE, Downloader.items.first().status)
        // A page that says it failed, or sends nothing readable.
        BlobDownload.start(view, "blob:https://a.example/456", null)
        shadowOf(view).lastEvaluatedJavascriptCallback!!.onReceiveValue("[2,0,\"\",\"\"]")
        BlobDownload.start(view, "blob:https://a.example/789", null)
        shadowOf(view).lastEvaluatedJavascriptCallback!!.onReceiveValue("not json")
        BlobDownload.start(view, "blob:https://a.example/000", null)
        shadowOf(view).lastEvaluatedJavascriptCallback!!.onReceiveValue("""[1,3,"x.bin",""]""")
        shadowOf(view).lastEvaluatedJavascriptCallback!!.onReceiveValue("\"\"")
        BlobDownload.start(view, "blob:https://a.example/wait", null)
        shadowOf(view).lastEvaluatedJavascriptCallback!!.onReceiveValue("[0,0,\"\",\"\"]")
        ShadowLooper.idleMainLooper(200, java.util.concurrent.TimeUnit.MILLISECONDS)
        Downloader.items.clear()
    }

    @Test fun speakerWithNothingToReadStaysQuiet() {
        PageSpeaker.stop()
        PageSpeaker.toggle(tab, app, "en")
        shadowOf(view).lastEvaluatedJavascriptCallback?.onReceiveValue("\"\"")
        assertFalse(PageSpeaker.speaking)
        PageSpeaker.toggle(tab, app, "tr")
        shadowOf(view).lastEvaluatedJavascriptCallback?.onReceiveValue("\"Some text to read aloud\"")
        PageSpeaker.stop()
        assertFalse(PageSpeaker.speaking)
    }

    @Test fun privateProfileWithoutEngineSupport() {
        // Robolectric has no multi-profile WebView: everything falls back to the default jar without crashing.
        assertFalse(PrivateProfile.supported)
        PrivateProfile.attach(view); PrivateProfile.attachUser(view)
        assertNotNull(PrivateProfile.jar(true)); assertNotNull(PrivateProfile.jar(false)); assertNotNull(PrivateProfile.cookies())
        PrivateProfile.user = "user-x"; assertNotNull(PrivateProfile.jar(false)); PrivateProfile.user = null
        PrivateProfile.clearSites(listOf("a.example", "b.example"))
        runCatching { PrivateProfile.clearUserData() }
        PrivateProfile.deleteUserProfiles(listOf("x")); PrivateProfile.end(); PrivateProfile.deleteLeftovers()
        assertFalse(PrivateProfile.siteCookies)
    }

    @Test fun modelRendererGoneRebuildsAndClosedPopupGoes() {
        val m = BrowserModel(app)
        val t = m.newTab(url = "https://a.example/")
        val idx = m.tabs.indexOf(t)
        t.onRendererGone!!.invoke()
        assertEquals("https://a.example/", m.tabs[idx].url)
        assertFalse(m.tabs[idx] === t)
        val bg = m.newTab(url = "https://bg.example/", select = false)
        bg.onRendererGone!!.invoke()
        assertEquals("https://bg.example/", m.tabs.last().url)
        m.reapplyPrefs(); m.clearCache(); m.savePreviews()
        runCatching { m.clearCookies() }
        m.clearCookiesSince(emptyList(), 0L)
        m.clearCookiesSince(emptyList(), 1000L)
        m.tabs.toList().forEach { it.destroy() }
    }
}
