package com.example.liquidsurf.hostile

import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.web.AdBlock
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
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** A main-frame or sub-resource request as the engine hands it to the page client. */
class FakeRequest(private val u: String, private val main: Boolean = true, private val gesture: Boolean = false, private val redirect: Boolean = false) : WebResourceRequest {
    override fun getUrl(): Uri = Uri.parse(u)
    override fun isForMainFrame() = main
    override fun isRedirect() = redirect
    override fun hasGesture() = gesture
    override fun getMethod() = "GET"
    override fun getRequestHeaders(): Map<String, String> = emptyMap()
}

/**
 * The page client of a tab, driven the way the engine drives it: navigations (HTTPS-only, tracking removal,
 * other apps, ad take-overs), page start/finish, and the password bridge the page's script talks to.
 */
@RunWith(RobolectricTestRunner::class)
class BrowserTabClientHostileTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var tab: BrowserTab
    private val client: WebViewClient get() = shadowOf(tab.webView).webViewClient
    private val view: WebView get() = tab.webView

    @Before fun setUp() {
        FakeAndroidKeyStore.install()
        PasswordStore.logins.clear(); Peek.setField(PasswordStore, "loaded", false)
        File(app.filesDir, "passwords.sealed").delete(); File(app.filesDir, "passwords.sealed.tmp").delete()
        app.getSharedPreferences("passwords", 0).edit().clear().commit()
        WebPrefs.httpsOnly = false; WebPrefs.stripTracking = true; WebPrefs.externalApps = false; WebPrefs.adBlock = true
        WebPrefs.savePasswords = true; WebPrefs.doNotTrack = false; WebPrefs.globalPrivacyControl = false
        SitePrefs.init(app.getSharedPreferences("tab-client-sites", 0).also { it.edit().clear().commit() })
        AdBlock.init(app)
        tab = BrowserTab(1, app)
    }

    @After fun tearDown() { tab.destroy(); WebPrefs.httpsOnly = false; WebPrefs.externalApps = true }

    private fun lastLoaded() = shadowOf(view).lastLoadedUrl
    private fun lastJs(): String? = shadowOf(view).lastEvaluatedJavascript

    @Test fun plainNavigationIsLeftToTheEngine() {
        assertFalse(client.shouldOverrideUrlLoading(view, FakeRequest("https://example.com/a")))
        assertEquals("example.com", tab.pageHost)
    }

    @Test fun trackingIsRemovedFromTappedLinksOnly() {
        val before = lastLoaded()
        assertTrue(client.shouldOverrideUrlLoading(view, FakeRequest("https://a.com/?utm_source=x&id=1", gesture = true)))
        // Never started inside the engine's callback (WebView aborts on that): it is posted.
        assertEquals(before, lastLoaded())
        ShadowLooper.idleMainLooper()
        assertEquals("https://a.com/?id=1", lastLoaded())
        // A redirect or script navigation is not rewritten (it would loop on some sites).
        assertFalse(client.shouldOverrideUrlLoading(view, FakeRequest("https://a.com/?utm_source=x", gesture = false)))
        WebPrefs.stripTracking = false
        assertFalse(client.shouldOverrideUrlLoading(view, FakeRequest("https://a.com/?utm_source=x", gesture = true)))
    }

    @Test fun httpsOnlyUpgradesExceptLocalAddresses() {
        WebPrefs.httpsOnly = true
        val before = lastLoaded()
        assertTrue(client.shouldOverrideUrlLoading(view, FakeRequest("http://example.com/x")))
        assertEquals(before, lastLoaded())
        ShadowLooper.idleMainLooper()
        assertEquals("https://example.com/x", lastLoaded())
        listOf("http://localhost:8080/", "http://printer.local/", "http://192.168.1.1/").forEach {
            assertFalse(it, client.shouldOverrideUrlLoading(view, FakeRequest(it)))
        }
    }

    @Test fun noLoadStartsInsideTheCallbackAndNoneAfterTheTabIsClosed() {
        WebPrefs.httpsOnly = true
        val loads = ArrayList<String?>()
        client.shouldOverrideUrlLoading(view, FakeRequest("http://late.example/"))
        loads += lastLoaded()
        tab.destroy()
        ShadowLooper.idleMainLooper()
        assertTrue(loads.none { it == "https://late.example/" })
        assertTrue(lastLoaded() != "https://late.example/")
        tab = BrowserTab(1, app)
    }

    @Test fun siteDesktopSwitchReloadsAfterTheCallback() {
        SitePrefs.set("wide.example", SitePrefs.DESKTOP, SitePrefs.ON)
        assertFalse(client.shouldOverrideUrlLoading(view, FakeRequest("https://wide.example/")))
        assertTrue(tab.desktopSite)
        ShadowLooper.idleMainLooper()
    }

    @Test fun httpsOnlyFallbackAfterTheUserAllowsIt() {
        WebPrefs.httpsOnly = true
        tab.load("http://old.example/")
        assertEquals("https://old.example/", lastLoaded())
    }

    @Test fun otherAppsNeedATap() {
        WebPrefs.externalApps = true
        // Without a tap a page may not launch an app; the navigation is swallowed.
        assertTrue(client.shouldOverrideUrlLoading(view, FakeRequest("intent://scan/#Intent;scheme=zxing;end", gesture = false)))
        assertTrue(client.shouldOverrideUrlLoading(view, FakeRequest("market://details?id=x", gesture = false)))
        assertTrue(client.shouldOverrideUrlLoading(view, FakeRequest("tel:123", gesture = true)))
        assertTrue(client.shouldOverrideUrlLoading(view, FakeRequest("javascript:alert(1)", main = false)))
    }

    @Test fun intentToThisAppOrAComponentIsNeutralised() {
        WebPrefs.externalApps = true
        // openExternally clears component and selector: a page can't aim an intent at a private activity.
        client.shouldOverrideUrlLoading(view, FakeRequest("intent:#Intent;component=io.github.enesgithub.liquidsurf/.MainActivity;S.open_url=javascript:alert(1);end", gesture = true))
        val started = shadowOf(app).nextStartedActivity
        if (started != null) {
            assertNull(started.component); assertNull(started.selector)
            assertTrue(started.categories?.contains(android.content.Intent.CATEGORY_BROWSABLE) == true)
        }
    }

    @Test fun adNetworkTakeOverIsStopped() {
        var blocked: String? = null
        tab.onBlockedNavigation = { blocked = it }
        tab.load("https://news.example/")
        assertTrue(client.shouldOverrideUrlLoading(view, FakeRequest("https://doubleclick.net/click")))
        assertEquals("https://doubleclick.net/click", blocked)
    }

    @Test fun adRequestsAreAnsweredEmpty() {
        tab.load("https://news.example/")
        assertNotNull(client.shouldInterceptRequest(view, FakeRequest("https://securepubads.doubleclick.net/x.js", main = false)))
        assertNull(client.shouldInterceptRequest(view, FakeRequest("https://cdn.news.example/app.js", main = false)))
        SitePrefs.set("news.example", SitePrefs.ADS, SitePrefs.OFF)
        assertNull(client.shouldInterceptRequest(view, FakeRequest("https://securepubads.doubleclick.net/x.js", main = false)))
    }

    @Test fun pageLifecycleSetsAddressTitleAndHistory() {
        val committed = ArrayList<String>()
        tab.onPageCommitted = { u, _ -> committed += u }
        client.onPageStarted(view, "https://a.com/", null)
        assertEquals("https://a.com/", tab.url); assertTrue(tab.loading)
        client.doUpdateVisitedHistory(view, "https://a.com/next", false)
        assertEquals("https://a.com/next", tab.url)
        client.onPageFinished(view, "https://a.com/next")
        assertFalse(tab.loading)
        assertEquals(listOf("https://a.com/next"), committed)
        client.onPageStarted(view, "https://consent.google.com/x", null)
        client.onPageFinished(view, "https://consent.google.com/x")
        assertEquals(1, committed.size)            // consent walls are not history
    }

    @Test fun aboutBlankHopKeepsThePage() {
        client.onPageStarted(view, "https://a.com/", null)
        client.onPageStarted(view, "about:blank", null)
        assertEquals("https://a.com/", tab.url)
        tab.showStartPage()
        client.onPageStarted(view, "about:blank", null)
        assertEquals("", tab.url)
    }

    @Test fun quickRedirectsAreRemembered() {
        val bounced = ArrayList<String>()
        tab.onBounced = { bounced += it }
        client.onPageStarted(view, "https://t.co/abc", null)
        client.onPageStarted(view, "https://real.example/", null)
        assertEquals(listOf("https://t.co/abc"), bounced)
    }

    @Test fun headersForPrivacySettings() {
        WebPrefs.doNotTrack = true; WebPrefs.globalPrivacyControl = true
        try {
            tab.load("https://a.com")
            val headers = shadowOf(view).lastAdditionalHttpHeaders
            assertEquals("1", headers["DNT"]); assertEquals("1", headers["Sec-GPC"])
        } finally { WebPrefs.doNotTrack = false; WebPrefs.globalPrivacyControl = false }
    }

    @Test fun siteJavaScriptSwitch() {
        SitePrefs.set("nojs.example", SitePrefs.JS, SitePrefs.OFF)
        tab.load("https://nojs.example/")
        assertFalse(view.settings.javaScriptEnabled)
        client.doUpdateVisitedHistory(view, "https://other.example/", false)
        assertEquals(WebPrefs.javaScript, view.settings.javaScriptEnabled)
    }

    @Test fun siteZoom() {
        SitePrefs.set("big.example", SitePrefs.ZOOM, 175)
        tab.load("https://www.big.example/")
        assertEquals(175, view.settings.textZoom)
    }

    // ------------------------------------------------------------- password bridge

    /** What the page has received back over its message channel. */
    private val answers = ArrayList<org.json.JSONObject>()

    /** A message as the engine delivers it: the origin and frame are the engine's, not the page's words. */
    private fun page(origin: String, t: String, main: Boolean = true, u: String? = null, p: String? = null) {
        val m = org.json.JSONObject().put("t", t)
        if (u != null) m.put("u", u)
        if (p != null) m.put("p", p)
        tab.passwords.onMessage(m.toString(), Uri.parse(origin), main) { answers += org.json.JSONObject(it) }
    }

    @Test fun capturedSignInIsOfferedForTheTabsSite() {
        tab.load("https://bank.example/login")
        page("https://bank.example", "captured", u = "bob", p = "hunter2")
        val offer = tab.passwordSave!!
        assertEquals("bank.example", offer.host); assertEquals("bob", offer.username); assertFalse(offer.update)
    }

    @Test fun framesAndOtherOriginsAreNotHeard() {
        tab.load("https://bank.example/login")
        page("https://ads.example", "captured", u = "x", p = "y")                 // an ad frame's origin
        page("https://bank.example", "captured", main = false, u = "x", p = "y")  // a frame of the same site
        assertNull(tab.passwordSave)
        page("https://bank.example.evil.com", "captured", u = "x", p = "y")
        page("http://bank.example", "captured", u = "x", p = "y")                 // not secure
        assertNull(tab.passwordSave)
    }

    @Test fun nothingIsOfferedOnPlainHttpOrWhenTurnedOff() {
        tab.load("http://insecure.example/")
        page("http://insecure.example", "captured", u = "bob", p = "pw")
        assertNull(tab.passwordSave)
        WebPrefs.savePasswords = false
        tab.load("https://bank.example/")
        page("https://bank.example", "captured", u = "bob", p = "pw")
        assertNull(tab.passwordSave)
    }

    @Test fun privateTabsIgnoreTheBridge() {
        val p = BrowserTab(2, app, incognito = true)
        p.load("https://bank.example/")
        p.passwords.onMessage("""{"t":"captured","u":"a","p":"b"}""", Uri.parse("https://bank.example"), true) { }
        assertNull(p.passwordSave)
        p.destroy()
    }

    @Test fun neverSitesAreNotOffered() {
        PasswordStore.never(app, "bank.example")
        tab.load("https://bank.example/")
        page("https://bank.example", "captured", u = "bob", p = "pw")
        assertNull(tab.passwordSave)
    }

    @Test fun knownLoginIsOnlyMarkedUsed() {
        PasswordStore.save(app, "bank.example", "https://bank.example/", "bob", "pw")
        tab.load("https://bank.example/")
        page("https://bank.example", "captured", u = "bob", p = "pw")
        assertNull(tab.passwordSave)
        assertTrue(PasswordStore.logins.single().used > 0)
        page("https://bank.example", "captured", u = "bob", p = "new-pw")
        assertTrue(tab.passwordSave!!.update)
    }

    @Test fun emptyHugeAndBrokenMessages() {
        tab.load("https://bank.example/")
        page("https://bank.example", "captured", u = "bob", p = "")
        assertNull(tab.passwordSave)
        page("https://bank.example", "captured", u = "u".repeat(10_000), p = "p".repeat(10_000))
        assertEquals(300, tab.passwordSave!!.username.length); assertEquals(500, tab.passwordSave!!.password.length)
        tab.passwords.onMessage("not json", Uri.parse("https://bank.example"), true) { answers += org.json.JSONObject(it) }
        tab.passwords.onMessage("""{"t":"unknown"}""", Uri.parse("https://bank.example"), true) { answers += org.json.JSONObject(it) }
        assertTrue(answers.isEmpty())
    }

    @Test fun formSeenFillsTheLastUsedLoginForThisSiteOnly() {
        PasswordStore.save(app, "bank.example", "https://bank.example/", "bob", "S3cret!")
        tab.load("https://evil.example/")
        page("https://evil.example", "form")
        assertTrue(answers.isEmpty())
        tab.load("https://bank.example/")
        page("https://bank.example", "form")
        assertEquals("auto", answers.single().getString("t")); assertEquals("S3cret!", answers.single().getString("p"))
    }

    @Test fun focusedOffersThePicker() {
        PasswordStore.save(app, "bank.example", "https://bank.example/", "bob", "pw")
        tab.load("https://bank.example/")
        page("https://bank.example", "focus")
        assertEquals(1, tab.passwordFill!!.size)
        client.onPageStarted(view, "https://elsewhere.example/", null)
        assertNull(tab.passwordFill)
    }

    /**
     * evil.example starts loading bank.example (tab.url moves at onPageStarted, while evil.example's document is still
     * the one on screen) and its script asks for a fill. The message's origin is evil.example: nothing is sent.
     */
    @Test fun bug_noFillBeforeTheNewPageCommits() {
        PasswordStore.save(app, "bank.example", "https://bank.example/", "bob", "S3cret!")
        tab.load("https://evil.example/")
        client.onPageFinished(view, "https://evil.example/")
        client.onPageStarted(view, "https://bank.example/login", null)
        page("https://evil.example", "form")
        assertTrue("bank password sent to the leaving page", answers.none { it.optString("p") == "S3cret!" })
    }

    @Test fun bug_noCaptureForASiteThatHasNotCommitted() {
        tab.load("https://evil.example/")
        client.onPageStarted(view, "https://bank.example/login", null)
        page("https://evil.example", "captured", u = "bob", p = "attacker-chosen")
        assertNull(tab.passwordSave)
    }

    @Test fun fillAndSuggestGoBackToTheSamePage() {
        PasswordStore.save(app, "bank.example", "https://bank.example/", "bob", "pw")
        tab.load("https://bank.example/")
        page("https://bank.example", "focus")
        tab.fillPassword(PasswordStore.logins.single())
        assertEquals("fill", answers.last().getString("t")); assertEquals("pw", answers.last().getString("p"))
        assertTrue(PasswordStore.logins.single().used > 0)
        tab.suggestPassword("Gen-123")
        assertEquals("suggest", answers.last().getString("t")); assertEquals("Gen-123", answers.last().getString("p"))
        assertNull(tab.passwordFill)
    }

    @Test fun noFillAfterTheTabMovedOn() {
        PasswordStore.save(app, "bank.example", "https://bank.example/", "bob", "pw")
        tab.load("https://bank.example/")
        page("https://bank.example", "focus")
        client.onPageStarted(view, "https://other.example/", null)
        val before = answers.size
        tab.fillPassword(PasswordStore.logins.single())
        tab.suggestPassword("x")
        assertEquals(before, answers.size)
    }

    @Test fun loginForAnotherSiteIsNeverSentToThisPage() {
        PasswordStore.save(app, "other.example", "https://other.example/", "bob", "other-pw")
        tab.load("https://bank.example/")
        page("https://bank.example", "focus")
        tab.fillPassword(PasswordStore.logins.single())
        assertTrue(answers.none { it.optString("p") == "other-pw" })
    }
}
