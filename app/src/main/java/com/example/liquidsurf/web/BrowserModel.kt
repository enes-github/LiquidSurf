package com.example.liquidsurf.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.core.graphics.createBitmap
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.liquidsurf.data.FaviconCache
import java.util.concurrent.atomic.AtomicLong

/** One browser tab: its Chromium WebView plus the observable state the UI draws. */
/** A site asking for a username and password. */
class AuthPrompt(val host: String, val proceed: (String, String) -> Unit, val cancel: () -> Unit)

class BrowserTab(val id: Long, context: Context, val incognito: Boolean = false) {
    private var loadStartedAt = 0L
    var url by mutableStateOf("")
        internal set
    var title by mutableStateOf("")
        internal set
    var progress by mutableStateOf(0f)
        internal set
    var loading by mutableStateOf(false)
        internal set
    var canGoBack by mutableStateOf(false)
        internal set
    var canGoForward by mutableStateOf(false)
        internal set
    var favicon by mutableStateOf<Bitmap?>(null)
        internal set
    /** Whether this tab's page keeps controls where the toolbar sits (null: not looked yet). */
    var pinnedBottom by mutableStateOf<Boolean?>(null)
    /**
     * Whether this tab's bar was folded (mini) when it was last in front; null = never shown yet. Its bar comes
     * back the same (with [pinnedBottom], that is mini or the slim ultra-mini), and a tab swipe morphs into exactly it.
     */
    var barFolded: Boolean? = null

    /** Consecutive "no pinned controls" answers while [pinnedBottom] was true (see the screen's check). */
    internal var pinnedMisses = 0
        internal set
    /** The site's own background colour (ARGB), behind the slim bar. */
    var pageColor by mutableStateOf<Int?>(null)
        internal set
    /** The page's declared theme-color (ARGB), used to tint the chrome. */
    var themeColor by mutableStateOf<Int?>(null)
        internal set
    /** Snapshot of the page for the tab switcher. */
    var thumbnail by mutableStateOf<Bitmap?>(null)
    /** The colour at the top of the page (its header), for the area behind an address bar at the top. */
    var topColor by mutableStateOf<Int?>(null)
    /** What LiquidTube can play on this page (Play in LiquidTube), or null. */
    var media by mutableStateOf<MediaMatch?>(null)
    /** The page's own video or audio, while it has one that played (video controls). */
    var pageMedia by mutableStateOf<PageMedia?>(null)
    /** "Keep playing in background" was turned on for this page: its media goes on when the app is left. */
    private var keepState = mutableStateOf(false)
    var keepPlaying: Boolean
        get() = keepState.value
        set(v) { keepState.value = v; (page as? KeepAliveWebView)?.keepAlive = v }
    /** Text selected on the page (for a highlight), and a highlight just tapped. */
    var textSelection by mutableStateOf<HighlightJs.Selection?>(null)
    var tappedMark by mutableStateOf<String?>(null)
    /** Last low-res copy of what the glass chrome saw over this page, so it can be shown instantly on return. */
    var glassShot: Bitmap? = null
        internal set

    /** The tab group this tab belongs to, or null if it stands alone. */
    var groupId by mutableStateOf<Long?>(null)
    /** When this tab was last in front. */
    var used = System.currentTimeMillis()
    /** This tab's name across devices once it has been pinned or grouped, and the group it was last in. */
    var shareId: String? = null
    var leftGroup: String? = null
    /** The tab this one was opened from (link / pop-up), so Back with no history can return to it. */
    var openerId: Long? = null
    /** This tab started on the Start Page and then loaded a page — so Back (with no history left) returns to the Start Page. */
    var cameFromHome = false
        internal set

    /** Whether the user pinned this tab (pinned tabs/groups sort to the front of the switcher). */
    var pinned by mutableStateOf(false)
        internal set

    /** Long-pressed link/image URL, awaiting a context menu. */
    var longPressedUrl by mutableStateOf<String?>(null)
    /** What else was under the finger: a picture, and the link's own words. */
    var longPressedImage by mutableStateOf<String?>(null)
    var longPressedText by mutableStateOf<String?>(null)
    var sitePrompt by mutableStateOf<SitePrompt?>(null)
    var authPrompt by mutableStateOf<AuthPrompt?>(null)
    /** A sign-in the visitor just made, offered for saving; and saved ones this page's form can take. */
    var passwordSave by mutableStateOf<PasswordOffer?>(null)
    var passwordFill by mutableStateOf<List<com.example.liquidsurf.data.SavedLogin>?>(null)
    /** Where the focused sign-in field is on the page (for the list of saved logins under it); null when none is. */
    var passwordField by mutableStateOf<FieldRect?>(null)
        internal set
    /** What is typed in the form's user-name field (the list shows the matching logins), and whether the focus is on the password. */
    var passwordTyped by mutableStateOf("")
        internal set
    var passwordFocusIsPassword by mutableStateOf(false)
        internal set
    /** The form is for making an account (a new password), not for signing in: only then is a strong password offered. */
    var passwordFormIsSignUp by mutableStateOf(false)
        internal set

    /** Closes the list of saved logins (a tap elsewhere on the page, the keyboard going away, Back). */
    fun closePasswordList() { passwordFill = null; passwordField = null }
    private val appContext = context.applicationContext
    /** Why the page couldn't be loaded (shows our error page), or null. */
    var loadError by mutableStateOf<String?>(null)
    /** HTTPS-only: the http:// address the person may choose to open anyway. */
    var insecureUrl by mutableStateOf<String?>(null)
    private val insecureHosts = HashSet<String>()
    /** The engine's renderer for this tab died (usually out of memory): the model rebuilds the tab. */
    var onRendererGone: (() -> Unit)? = null
    /** Find-on-page: number of matches and the active one (1-based for display). */
    var findMatches by mutableStateOf(0)
        internal set
    var findActive by mutableStateOf(0)
        internal set

    /** Whether this tab is currently requesting the desktop version of sites. */
    var desktopSite by mutableStateOf(false)
        internal set
    /** Whether the simplified reader view is showing. */
    var readerMode by mutableStateOf(false)
        internal set

    /** Called when a page commits, for history + session persistence. Set by the model. */
    var onPageCommitted: ((String, String) -> Unit)? = null

    /** Called when the page opens a new window (target=_blank / window.open). Set by the model. */
    var onOpenWindow: ((android.os.Message, Boolean) -> Unit)? = null

    /** "Lock to This Tab": links stay in this tab, nothing opens another tab or another app. */
    @Volatile var lockedHere = false
    /** "Open in YouTube?", waiting for an answer. */
    var appOffer by mutableStateOf<AppOffer?>(null)
    /** Links here may be offered to the app they belong to (tabs of the browser; not the link preview). */
    internal var offersApps = false
    /** A pop-up from a tapped link: the page it was tapped on. */
    internal var linkFrom: String? = null
    /** A pop-up whose link went to an app, or was dropped: nothing is left to show in it. */
    internal var onLinkTaken: (() -> Unit)? = null
    /** The app turned down for the page being opened: the page's own redirects don't ask again. */
    private var stayedFrom: String? = null
    /** The page now loading came from a tapped link: the engine doesn't say so again for its redirects. */
    private var tappedNavigation = false

    /**
     * Offers [target] to the app it belongs to, or opens it there if that was the remembered answer. True when it has
     * been dealt with (opened in the app, or waiting for the answer); false to open it here. [from] is the page left.
     */
    internal fun offerApp(target: String, from: String, redirect: Boolean = false, stay: () -> Unit): Boolean {
        if (!offersApps || !WebPrefs.externalApps || lockedHere) return false
        val app = AppLinks.find(appContext, target)
        if (redirect && app != null && app.pkg == stayedFrom) return false
        stayedFrom = null
        app ?: return false
        AppLinks.load(appContext)
        val fromHost = Uri.parse(from).host
        val step = AppLinks.decide(app, AppLinks.find(appContext, from), AppLinks.choices[app.pkg], redirect,
            PopupRules.sameSite(Uri.parse(target).host.orEmpty(), fromHost), incognito)
        fun launch(): Boolean = AppLinks.open(appContext, target, app.pkg).also { if (it) afterCallback { onLinkTaken?.invoke() } }
        return when (step) {
            AppLinks.Step.BROWSER -> { if (AppLinks.choices[app.pkg] == false) stayedFrom = app.pkg; false }
            AppLinks.Step.APP -> launch()
            AppLinks.Step.ASK -> {
                afterCallback {
                    appOffer = AppOffer(app, target, canRemember = !incognito) { open ->
                        appOffer = null
                        when (open) {
                            true -> if (!launch()) stay()
                            false -> { stayedFrom = app.pkg; stay() }
                            null -> onLinkTaken?.invoke()
                        }
                    }
                }
                true
            }
        }
    }

    /** Opens an address tapped in LiquidSurf itself (a favourite, a bookmark): in its app if that is wanted. */
    fun openTapped(raw: String) {
        val target = normalizeToUrl(raw)
        if (!offerApp(target, url) { load(raw) }) load(raw)
    }

    /** For a pop-up waiting to be judged: called with the first address it wants. Returns true to drop it. */
    var judgePopup: ((String) -> Boolean)? = null
    /** An address that tried to take over this page and was stopped. */
    var onBlockedNavigation: ((String) -> Unit)? = null
    /** An address that only redirected on (to be dropped from history). */
    var onBounced: ((String) -> Unit)? = null

    // Redirect traps: pages that moved on by themselves, which Back must step over.
    private val bouncers = HashSet<String>()

    /** Names this tab's saved history (see TabTrails); the same after a restart. */
    var trailId: String = java.util.UUID.randomUUID().toString().replace("-", "")
    /** The profile whose tab this is. Set by the model. */
    internal var trailSpace = ""
    /** The tab's history changed and has settled: the model saves it. */
    var onTrailChanged: (() -> Unit)? = null
    private val trailSettled = Runnable { if (!destroyed) onTrailChanged?.invoke() }
    private fun trailMoved() { mainHandler.removeCallbacks(trailSettled); mainHandler.postDelayed(trailSettled, 1200) }

    /** This tab's history as the engine has it now; null when there is none to keep. */
    internal fun readTrail(): TabTrail? {
        if (!live || destroyed || incognito || url.isBlank() || pendingUrl != null) return null
        return runCatching {
            val b = android.os.Bundle()
            val list = webView.saveState(b) ?: return null
            val urls = (0 until list.size).mapTo(HashSet()) { list.getItemAtIndex(it).url.orEmpty() }
            TabTrail.of(b, bouncers.filter { it in urls })
        }.getOrNull()
    }

    /** Saves the tab's history on this phone. Never for private tabs, nor with browsing history switched off. */
    internal fun keepTrail() {
        if (!WebPrefs.saveHistory) return
        TabTrails.save(appContext, trailSpace, trailId, readTrail() ?: return)
    }

    /** Forgets the pages behind and ahead of the one shown. */
    internal fun forgetTrail() {
        if (!live) return
        webView.clearHistory()
        HistoryShots.forget(id)
        refreshNav()
    }

    private var startedUrl: String? = null
    private var startedAt = 0L
    internal var touchedAt = 0L

    private fun noteNavigation(next: String) {
        val now = android.os.SystemClock.uptimeMillis()
        val previous = startedUrl
        if (previous != null && previous != next && now - startedAt < 3500 && touchedAt < startedAt) { bouncers.add(previous); onBounced?.invoke(previous) }
        startedUrl = next
        startedAt = now
    }

    /**
     * Back, stepping over pages that only redirect and over ad pages. Returns false when there is nothing
     * real to go back to (so the caller can close the tab or return to where it came from).
     */
    /** Where a back or forward swipe from [fromRight] would go (see NavPlan). */
    fun navTarget(fromRight: Boolean, openerAlive: Long?): NavTarget {
        val list = runCatching { webView.copyBackForwardList() }.getOrNull()
        val urls = (0 until (list?.size ?: 0)).map { list!!.getItemAtIndex(it).url.orEmpty() }
        return NavPlan.target(urls, list?.currentIndex ?: -1, fromRight, ::skipOnBack, openerAlive, cameFromHome, isBlank)
    }

    /** The picture kept for [t], if there is one (the Start Page's: this tab's, else the last one taken anywhere). */
    fun shotFor(t: NavTarget): Bitmap? = when (t) {
        is NavTarget.Page -> HistoryShots.get(HistoryShots.key(id, t.index, t.url))
        NavTarget.Home -> HistoryShots.get(HistoryShots.homeKey(id)) ?: TabPreviews.startShot
        else -> null
    }

    /** Goes to history entry [index] (a swipe's target), if it is still the page it was. */
    fun jumpTo(index: Int, url: String): Boolean {
        val list = runCatching { webView.copyBackForwardList() }.getOrNull() ?: return false
        if (index !in 0 until list.size || list.getItemAtIndex(index).url != url || index == list.currentIndex) return false
        touchedAt = android.os.SystemClock.uptimeMillis()
        webView.goBackOrForward(index - list.currentIndex)
        return true
    }

    /** The history as addresses, and where the tab is in it. */
    private fun historyNow(): Pair<List<String>, Int>? = runCatching {
        val list = webView.copyBackForwardList()
        (0 until list.size).map { list.getItemAtIndex(it).url.orEmpty() } to list.currentIndex
    }.getOrNull()

    private fun skipOnBack(u: String): Boolean = u in bouncers || (AdBlock.enabledFor(null) && AdBlock.isListed(Uri.parse(u).host))

    /** Back and Forward are offered only towards real pages (never an about:blank entry from the Start Page). */
    fun refreshNav() {
        val h = historyNow()
        canGoBack = webView.canGoBack() && h != null && NavPlan.backIndex(h.first, h.second, ::skipOnBack) >= 0
        canGoForward = webView.canGoForward() && h != null && NavPlan.forwardIndex(h.first, h.second) >= 0
    }

    /** Whether Back has a real page to go to (not only about:blank entries or pages that bounced on). */
    fun hasRealBack(): Boolean = historyNow()?.let { (urls, at) -> NavPlan.backIndex(urls, at, ::skipOnBack) >= 0 } ?: false

    /** Forward to the next real page (never an about:blank entry). */
    fun goForwardSmart(): Boolean {
        val (urls, at) = historyNow() ?: return false
        val i = NavPlan.forwardIndex(urls, at).takeIf { it >= 0 } ?: return false
        touchedAt = android.os.SystemClock.uptimeMillis()
        webView.goBackOrForward(i - at)
        return true
    }

    /** The toolbar's Back, as the system Back: the previous real page, else the Start Page this page came from. */
    fun goBackOrHome(): Boolean {
        if (goBackSmart()) return true
        if (cameFromHome && !isBlank) { showStartPage(); return true }
        return false
    }

    fun goBackSmart(): Boolean {
        if (!webView.canGoBack()) return false
        val (urls, at) = historyNow() ?: return false
        // The nearest earlier real page: never an about:blank entry, nor a page that only bounced on.
        val i = NavPlan.backIndex(urls, at, ::skipOnBack)
        if (i < 0) return false
        touchedAt = android.os.SystemClock.uptimeMillis()
        webView.goBackOrForward(i - at)
        return true
    }

    /** A restored URL not yet loaded (lazy session restore); loaded when the tab is shown. */
    internal var pendingUrl: String? = null

    /** The site's own mobile user-agent, captured so we can restore it after Desktop mode. */
    private lateinit var mobileUa: String
    private lateinit var desktopState: DesktopMode.State

    /** True while the tab has never navigated anywhere: show the start page. */
    /** True only when the user asked for the Start Page (Home / new tab) — not for transient about:blank hops. */
    private var wantsBlank = false
    /** A popup / target=_blank tab whose page hasn't started loading yet: show nothing, not the Start Page. */
    var awaitingPopup by mutableStateOf(false)
    val isBlank: Boolean get() = url.isBlank() && !awaitingPopup

    private val hostContext = context
    private var page: WebView? = null
    private var pageLayout: SwipeRefreshLayout? = null

    /** Its web view exists. A restored tab has none until it is shown (or gets ready beside the one in front). */
    val live: Boolean get() = page != null

    /**
     * The tab's web view, made the first time something needs it: each takes a few dozen milliseconds of the main
     * thread and its own memory, so a hundred restored tabs only cost what is looked at.
     */
    val webView: WebView get() = page ?: newWebView(hostContext).also { v ->
        page = v
        pageLayout = newLayout(hostContext, v)
        setUp()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun newWebView(context: Context): WebView = KeepAliveWebView(context).apply {
        if (incognito) PrivateProfile.attach(this) else PrivateProfile.attachUser(this)   // before anything else touches it
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        settings.apply {
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(true)          // target=_blank / window.open -> new tab
            setGeolocationEnabled(true)
            allowFileAccess = false
            // Passkeys, for whichever site is open. Untested: password managers may only accept
            // browsers on Google's trusted list.
            runCatching {
                if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.WEB_AUTHENTICATION)) {
                    androidx.webkit.WebSettingsCompat.setWebAuthenticationSupport(this, androidx.webkit.WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_BROWSER)
                }
            }
            // Look like Chrome, not an embedded WebView: Google refuses to sign in inside "; wv" / "Version/4.0" agents.
            userAgentString = userAgentString.replace("; wv", "").replace("Version/4.0 ", "")
            if (incognito) cacheMode = WebSettings.LOAD_NO_CACHE
        }
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        // Let the system autofill service (e.g. Google Password Manager) save & fill logins.
        importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_YES
    }

    /** The sign-in page that spoke to the password manager last: its site (as the engine reported it) and its answer line. */
    private class PasswordPage(val host: String, val reply: (String) -> Unit)
    private var passwordPage: PasswordPage? = null

    /**
     * What the page's script can say: "someone signed in with this", "there is a sign-in form here", "a sign-in
     * field was tapped". Messages arrive through the engine's message listener, which reports the sending frame's
     * real origin and whether it is the main frame; the page can't claim either. Only the main frame of the page
     * that is in the tab now is heard, and answers (logins to fill) go back to that same document only.
     */
    internal inner class PasswordBridge {
        fun onMessage(data: String, origin: Uri, mainFrame: Boolean, reply: (String) -> Unit) {
            if (!mainFrame || incognito || !WebPrefs.savePasswords) return
            val site = com.example.liquidsurf.data.PasswordStore.hostOf(origin.toString()) ?: return
            // The page that is leaving, or one not yet in the tab, doesn't speak for the tab's site.
            if (site != com.example.liquidsurf.data.PasswordStore.hostOf(url)) return
            val m = runCatching { org.json.JSONObject(data) }.getOrNull() ?: return
            passwordPage = PasswordPage(site, reply)
            when (m.optString("t")) {
                "captured" -> m.optString("p").take(500).takeIf { it.isNotEmpty() }?.let { passwordCaptured(site, m.optString("u").take(300), it) }
                "form" -> passwordFormSeen(site)
                "focus" -> { noteTyping(m); passwordField = FieldRect.of(m.optJSONObject("r")); passwordFieldFocused(site) }
                // The page scrolled, the keyboard moved it, or something was typed: the list follows.
                "move" -> if (passwordFill != null) { noteTyping(m); FieldRect.of(m.optJSONObject("r"))?.let { passwordField = it } }
                "blur" -> { passwordFill = null; passwordField = null }
            }
        }
    }

    internal val passwords = PasswordBridge()

    private fun noteTyping(m: org.json.JSONObject) {
        passwordTyped = m.optString("v").take(300)
        passwordFocusIsPassword = m.optBoolean("p")
        passwordFormIsSignUp = m.optBoolean("s")
    }

    private fun passwordCaptured(host: String, user: String, pass: String) {
        if (com.example.liquidsurf.data.PasswordStore.isNever(appContext, host)) return
        val known = com.example.liquidsurf.data.PasswordStore.forHost(appContext, host).firstOrNull { it.username == user }
        if (known != null && known.password == pass) { com.example.liquidsurf.data.PasswordStore.used(appContext, known.id); return }
        val current = passwordSave
        if (current != null && current.host == host && current.username == user && current.password == pass) return
        passwordSave = PasswordOffer(host, url, user, pass, update = known != null)
    }

    /** As on the desktop: the login used last on this site goes in by itself, never over anything already typed. */
    private fun passwordFormSeen(host: String) {
        val first = com.example.liquidsurf.data.PasswordStore.forHost(appContext, host).firstOrNull() ?: return
        answerPage(host, org.json.JSONObject().put("t", "auto").put("u", first.username).put("p", first.password))
    }

    private fun passwordFieldFocused(host: String) {
        passwordFill = com.example.liquidsurf.data.PasswordStore.forHost(appContext, host).ifEmpty { null }
    }

    /** Sends to the sign-in page in the tab, if it is still [host]'s. */
    private fun answerPage(host: String, message: org.json.JSONObject): Boolean {
        val page = passwordPage?.takeIf { it.host == host && host == com.example.liquidsurf.data.PasswordStore.hostOf(url) } ?: return false
        runCatching { page.reply(message.toString()) }
        return true
    }

    /** Puts a made-up password into the page's password fields (a repeat field gets the same one). */
    fun suggestPassword(password: String) {
        passwordPage?.let { answerPage(it.host, org.json.JSONObject().put("t", "suggest").put("p", password)) }
        passwordFill = null
    }

    /** Types a saved login into the page's form. */
    fun fillPassword(login: com.example.liquidsurf.data.SavedLogin) {
        if (answerPage(login.host, org.json.JSONObject().put("t", "fill").put("u", login.username).put("p", login.password)))
            com.example.liquidsurf.data.PasswordStore.used(appContext, login.id)
        passwordFill = null
    }

    private fun watchForPasswords() {
        if (incognito || !WebPrefs.savePasswords) return
        webView.evaluateJavascript(PASSWORD_JS, null)
    }

    /**
     * Each tab owns its own SwipeRefreshLayout, with the WebView as its permanent child.
     * (Swapping one WebView through a single shared SwipeRefreshLayout left the newly added
     * child unmeasured, so every tab after the first painted blank.)
     */
    val refreshLayout: SwipeRefreshLayout get() { webView; return pageLayout!! }

    private fun newLayout(context: Context, webView: WebView) = SwipeRefreshLayout(context).apply {
        addView(
            webView,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        setOnRefreshListener { webView.reload() }
        // Only let pull-to-refresh engage at the very top of the page. Otherwise the
        // SwipeRefreshLayout keeps trying to intercept the WebView's own scroll, which
        // makes pages jitter/flash while scrolling. (scrollY > 0 => the page can still
        // scroll up, so don't start the pull gesture.)
        // Nor while the page uses the drag itself (drawing, maps, lists inside it): the gesture may begin at the top,
        // but it only becomes a pull once the engine says this drag went past the page's top.
        setOnChildScrollUpCallback { _, _ ->
            webView.scrollY > 0 || (webView as? KeepAliveWebView)?.let { it.touching && !it.pulledPastTop } == true
        }
    }

    init { if (WebPrefs.desktopByDefault) desktopSite = true }

    /** Everything a new web view needs to know, before its first page. */
    private fun setUp() {
        webView.setOnTouchListener { _, e ->
            touchedAt = android.os.SystemClock.uptimeMillis()
            if (e.pointerCount > 1) userZoomed = true          // a pinch: the page's zoom is yours now
            // A tap on the page (outside the list of saved logins) closes the list and still reaches the page:
            // the field tapped then gets the focus, and its own list if it has one.
            if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN && passwordFill != null) closePasswordList()
            false
        }
        mobileUa = DesktopMode.cleanUa(webView.settings.userAgentString)
        desktopState = DesktopMode.State(mobileUa)
        applyPrefs()
        BlobDownload.prepare(webView)
        PageCleaner.prepare(webView)
        Extensions.prepare(webView, incognito)
        // Remembers the site's media buttons (navigator.mediaSession handlers) for the notification.
        if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT))
            runCatching { androidx.webkit.WebViewCompat.addDocumentStartJavaScript(webView, MediaInfos.HOOK, setOf("*")) }
        // Highlights (never in private tabs): the page says what is selected and which highlight was tapped.
        if (!incognito) runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addWebMessageListener(webView, HighlightJs.CHANNEL, setOf("*")) { _, message, _, isMainFrame, _ ->
                    if (!isMainFrame) return@addWebMessageListener
                    when (val m = HighlightJs.parse(message.data)) {
                        is HighlightJs.Message.Selected -> textSelection = m.s
                        HighlightJs.Message.Nothing -> textSelection = null
                        is HighlightJs.Message.Tapped -> tappedMark = m.id
                        null -> {}
                    }
                }
                WebViewCompat.addDocumentStartJavaScript(webView, HighlightJs.INSTALL, setOf("*"))
            }
        }
        // The browser's own password manager listens for sign-in forms (never in private tabs). The engine tells
        // which frame and origin each message comes from; without this listener (an old System WebView) it stays off.
        if (!incognito) runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(webView, "LSPass", setOf("*")) { _, message, sourceOrigin, isMainFrame, replyProxy ->
                    message.data?.let { passwords.onMessage(it, sourceOrigin, isMainFrame) { text -> replyProxy.postMessage(text) } }
                }
            }
        }
        if (desktopSite) DesktopMode.apply(webView, desktopState, true)
        if (themeBackground != 0) paintBackground()

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val scheme = request.url.scheme ?: return false
                if (request.isForMainFrame) {
                    val target = request.url.toString()
                    if (judgePopup?.invoke(target) == true) return true
                    // A user script: offered for installing (its name, what it may do), not opened as text.
                    if (UserScripts.isScriptUrl(target) && WebHostBridge.offerInstall != null) { WebHostBridge.offerInstall?.invoke(target); return true }
                    // An ad network trying to take over the page: stay where we are.
                    if ((scheme == "http" || scheme == "https") && url.isNotBlank() && AdBlock.enabledFor(pageHost) &&
                        AdBlock.isListed(request.url.host) && request.url.host != pageHost
                    ) { onBlockedNavigation?.invoke(target); return true }
                    // A tapped link to a site whose app is installed: offered to that app.
                    if (!request.isRedirect) tappedNavigation = request.hasGesture() || linkFrom != null
                    if ((scheme == "http" || scheme == "https") && (request.hasGesture() || tappedNavigation) && !(awaitingPopup && WebPrefs.openInBackground)) {
                        val from = linkFrom ?: url
                        if (offerApp(target, from, request.isRedirect) { loadInternal(if (WebPrefs.stripTracking) LinkCleaner.clean(target) else target, from) }) return true
                    }
                    // Pages may not launch other apps unless you tapped.
                    if (scheme != "http" && scheme != "https" && !request.hasGesture() && !request.isRedirect) return true
                }
                // No navigation is started from inside this callback: the engine is still deciding this one, and
                // current WebView versions stop the app (a native CHECK) on a load begun here. They are posted.
                if (request.isForMainFrame && (scheme == "http" || scheme == "https")) { pageHost = request.url.host; applySiteRules(pageHost, insideCallback = true) }
                if (WebPrefs.stripTracking && request.isForMainFrame && (scheme == "http" || scheme == "https") && request.hasGesture()) {
                    val clean = LinkCleaner.clean(request.url.toString())
                    if (clean != request.url.toString()) { afterCallback { view.loadUrl(clean) }; return true }
                }
                if (scheme == "http" && WebPrefs.httpsOnly && request.isForMainFrame) {
                    val up = upgradeToHttps(request.url.toString())
                    if (up != request.url.toString()) { afterCallback { view.loadUrl(up) }; return true }
                }
                if (scheme != "http" && scheme != "https") {
                    if (WebPrefs.externalApps && request.isForMainFrame && !lockedHere) {
                        // "intent:" links say where to go when the app isn't installed.
                        if (!openExternally(view.context, request.url.toString())) intentFallback(request.url.toString())?.let { afterCallback { view.loadUrl(it) } }
                    }
                    return true
                }
                return false
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                // HTTPS-only: if the upgraded page can't load, ask before using the unsecured address.
                val up = upgraded
                if (request.isForMainFrame && up != null && request.url.toString() == up.first && error.errorCode != ERROR_HOST_LOOKUP) {
                    offerInsecure(up.second)
                } else if (request.isForMainFrame && restoring && error.description?.contains("CACHE_MISS") == true) {
                    // A reopened page that was the answer to a form, no longer kept: opened as a plain page, never sent again.
                    val again = request.url.toString()
                    afterCallback { loadInternal(again) }
                } else if (request.isForMainFrame && request.url.scheme?.startsWith("http") == true) {
                    loadError = error.description?.toString()?.removePrefix("net::").orEmpty()
                    if (!incognito) com.example.liquidsurf.data.Usage.add("load_error")
                }
            }

            override fun onReceivedSslError(view: WebView, handler: android.webkit.SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()      // never continue past a bad certificate
                // Also called for pictures and scripts; only the page itself gets the error screen.
                if (Uri.parse(error.url).host == pageHost) {
                    val up = upgraded
                    if (up != null && error.url == up.first) { offerInsecure(up.second); return }
                    loading = false
                    loadError = "This connection is not private. The site's security certificate is not valid."
                    if (!incognito) com.example.liquidsurf.data.Usage.add("load_error")
                }
            }

            override fun onReceivedHttpAuthRequest(view: WebView, handler: android.webkit.HttpAuthHandler, host: String, realm: String) {
                authPrompt = AuthPrompt(host, { u, p -> handler.proceed(u, p) }, { handler.cancel() })
            }

            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                android.os.Handler(android.os.Looper.getMainLooper()).post { onRendererGone?.invoke() }
                return true          // handled: without this the whole app is closed
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
                // An extension's own files (chrome.runtime.getURL), only those it lists as web accessible.
                if (request.url.host == Extensions.FILES_HOST) return Extensions.serve(request.url) ?: android.webkit.WebResourceResponse("text/plain", null, 404, "Not Found", null, null)
                if (AdBlock.enabledFor(pageHost) && AdBlock.shouldBlock(request.url.host)) {
                    blocked.count(pageHost)
                    if (!incognito) com.example.liquidsurf.data.PrivacyStats.record(pageHost, request.url.host)
                    return AdBlock.blockedResponse()
                }
                return null
            }

            override fun onPageStarted(view: WebView, u: String?, favicon: Bitmap?) {
                userZoomed = false
                loadStartedAt = if (u != null && u != "about:blank") android.os.SystemClock.elapsedRealtime() else 0
                if (u != null && upgraded?.first != u) { /* a different navigation: forget any pending HTTPS fallback */ if (upgraded?.second != u) upgraded = null }
                loading = true
                if (passwordFill != null && com.example.liquidsurf.data.PasswordStore.hostOf(u.orEmpty()) != com.example.liquidsurf.data.PasswordStore.hostOf(url)) { passwordFill = null; passwordField = null }
                // A new document answers for itself once its script speaks; the old one's line is closed.
                if (passwordPage?.host != com.example.liquidsurf.data.PasswordStore.hostOf(u.orEmpty())) passwordPage = null
                // A failed https:// attempt may report a start after its error: keep the question up.
                if (u != upgraded?.first || insecureUrl == null) { loadError = null; insecureUrl = null }
                if (u != null && u != "about:blank") { noteNavigation(u); if (judgePopup?.invoke(u) == true) afterCallback { view.stopLoading() } }
                // Treat about:blank as "no page", so the Start Page shows (Home button).
                refreshNav()
                if (u != null) {
                    if (u == "about:blank") { if (wantsBlank) url = "" /* else: a redirect hop — keep showing the page */ }
                    else { wantsBlank = false; awaitingPopup = false; url = u }
                }
                if (u != null && u != "about:blank") { linkFrom = null; onLinkTaken = null }
                themeColor = null
                readerMode = false
            }

            override fun onPageCommitVisible(view: WebView, u: String?) {
                commits++
                tappedNavigation = false
                // Reloading keeps the place on the page, and never sends a form again (the engine asks; the answer is no).
                if (refreshOnceShown) { refreshOnceShown = false; if (restoring && loadError == null) afterCallback { view.reload() } }
                // Not when offline: then the remembered page stays up (the error screen is covered by it).
                if (loadError == null) { restoring = false; dropRestoredShotWhenDrawn(view) }
                if (u != "about:blank") pageShown(true)
                injectInset()
                if (AdBlock.enabledFor(pageHost)) view.evaluateJavascript(AdBlock.COSMETIC_JS, null)
                refreshNav()
            }

            // Fires for every history change — redirects, link hops, pushState — unlike onPageFinished.
            override fun doUpdateVisitedHistory(view: WebView, u: String?, isReload: Boolean) {
                if (u != null && u != "about:blank") {
                    pageHost = Uri.parse(u).host
                    // Back and forward don't pass through shouldOverrideUrlLoading.
                    view.settings.javaScriptEnabled = javaScriptFor(pageHost)
                }
                // Only real pages count (an about:blank entry from the Start Page is never a step back or forward).
                refreshNav()
                if (u != null && u != "about:blank" && !isReload) url = u
                if (!isReload) trailMoved()
                // Leaving a page: keep its picture for the back and forward swipe (in memory only).
                if (u != null && !isReload) runCatching {
                    val idx = view.copyBackForwardList().currentIndex
                    val left = histUrl
                    if (left != null && (left != u || histIndex != idx)) {
                        val shot = pageShot
                        if (shot != null && shotUrl == left) HistoryShots.keep(HistoryShots.key(id, histIndex, left), id, histIndex, shot)
                    }
                    histIndex = idx; histUrl = u
                    HistoryShots.at(id, idx)
                }
            }

            override fun onPageFinished(view: WebView, u: String?) {
                // A desktop page that still opened zoomed in (its own viewport came after the first layout) is
                // zoomed out once to show its whole width; not after you have pinched.
                if (desktopSite && !userZoomed) {
                    @Suppress("DEPRECATION") val sc = view.scale
                    DesktopMode.fitZoom(sc, view.width)?.let { z -> runCatching { view.zoomBy(z) } }
                }
                if (loadStartedAt > 0 && !incognito && loadError == null) {
                    val took = android.os.SystemClock.elapsedRealtime() - loadStartedAt
                    com.example.liquidsurf.data.Usage.add("load." + when { took < 1000 -> "1"; took < 3000 -> "3"; took < 10_000 -> "10"; else -> "more" })
                }
                loadStartedAt = 0
                injectInset()
                watchForPasswords()
                loading = false
                progress = 0f
                refreshLayout.isRefreshing = false
                if (u != null && u != "about:blank") url = u
                title = if (url.isBlank()) "" else view.title ?: title
                refreshNav()
                // Failed loads and consent walls aren't places you've been.
                if (url.isNotBlank() && loadError == null && !SiteNames.isJunk(url)) onPageCommitted?.invoke(url, title)
                readThemeColor(view)
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress = newProgress / 100f
                loading = newProgress < 100
            }

            override fun onReceivedTitle(view: WebView, t: String?) {
                if (!t.isNullOrBlank()) title = t
            }

            override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
                favicon = icon
                if (!incognito) FaviconCache.save(webView.context, url, icon)
            }

            // <input type=file> — hand off to the Activity's document picker.
            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: android.webkit.ValueCallback<Array<android.net.Uri>>,
                fileChooserParams: FileChooserParams,
            ): Boolean = WebHostBridge.fileChooser?.invoke(filePathCallback, fileChooserParams) ?: false

            // Fullscreen <video> etc.
            override fun onShowCustomView(view: android.view.View, callback: CustomViewCallback) {
                val enter = WebHostBridge.enterFullscreen
                if (enter != null) enter(view, callback) else callback.onCustomViewHidden()
            }

            override fun onHideCustomView() {
                WebHostBridge.exitFullscreen?.invoke()
            }

            // Popups / target=_blank -> open as a new tab.
            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message,
            ): Boolean {
                // Windows opened without a tap are always pop-ups.
                if (WebPrefs.blockPopups && !isUserGesture) return false
                // Locked to this tab: a link meant for a new tab opens here instead; anything else stays shut.
                if (lockedHere) {
                    val link = view.hitTestResult.extra?.takeIf { isWebUrl(it) }
                    if (link != null && isUserGesture) view.post { view.loadUrl(link) }
                    return false
                }
                val handler = onOpenWindow ?: return false
                val onLink = view.hitTestResult.type.let {
                    it == WebView.HitTestResult.SRC_ANCHOR_TYPE || it == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                }
                handler(resultMsg, onLink)
                return true
            }

            // Camera / microphone requests from the page (getUserMedia). Per-site decisions first
            // (Site Settings); undecided sites get an Allow / Block prompt that is remembered.
            override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
                val host = request.origin.host ?: ""
                val kinds = buildList {
                    if (request.resources.contains(android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE)) add(SitePrefs.CAMERA)
                    if (request.resources.contains(android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE)) add(SitePrefs.MIC)
                }
                if (kinds.any { SitePrefs.effective(host, it) == SitePrefs.BLOCK }) { request.deny(); return }
                if (kinds.isNotEmpty() && kinds.any { SitePrefs.get(host, it) != SitePrefs.ALLOW }) {
                    webView.post {
                        sitePrompt = SitePrompt(host, kinds) { allow ->
                            if (!incognito) kinds.forEach { SitePrefs.set(host, it, if (allow) SitePrefs.ALLOW else SitePrefs.BLOCK) }
                            if (allow) androidPermissionFlow(request) else request.deny()
                        }
                    }
                    return
                }
                androidPermissionFlow(request)
            }

            private fun androidPermissionFlow(request: android.webkit.PermissionRequest) {
                val wanted = buildList {
                    if (request.resources.contains(android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE)) add(android.Manifest.permission.CAMERA)
                    if (request.resources.contains(android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE)) add(android.Manifest.permission.RECORD_AUDIO)
                }
                val ask = WebHostBridge.requestPermissions
                if (wanted.isEmpty() || ask == null) { request.deny(); return }
                ask(wanted.toTypedArray()) { granted ->
                    webView.post { if (granted) request.grant(request.resources) else request.deny() }
                }
            }

            // HTML5 geolocation.
            override fun onGeolocationPermissionsShowPrompt(origin: String, callback: android.webkit.GeolocationPermissions.Callback) {
                val host = Uri.parse(origin).host ?: origin
                fun proceed() {
                    val ask = WebHostBridge.requestPermissions
                    if (ask == null) { callback.invoke(origin, false, false); return }
                    ask(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)) { granted -> callback.invoke(origin, granted, false) }
                }
                when (SitePrefs.effective(host, SitePrefs.LOCATION)) {
                    SitePrefs.BLOCK -> callback.invoke(origin, false, false)
                    SitePrefs.ALLOW -> proceed()
                    else -> webView.post {
                        sitePrompt = SitePrompt(host, listOf(SitePrefs.LOCATION)) { allow ->
                            if (!incognito) SitePrefs.set(host, SitePrefs.LOCATION, if (allow) SitePrefs.ALLOW else SitePrefs.BLOCK)
                            if (allow) proceed() else callback.invoke(origin, false, false)
                        }
                    }
                }
            }
        }

        webView.setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
            // A Chrome extension package: offered for installing, with what of it works here.
            if ((mimeType == "application/x-chrome-extension" || downloadUrl.substringBefore('?').endsWith(".crx", true)) && WebHostBridge.offerInstall != null) {
                WebHostBridge.offerInstall?.invoke(downloadUrl); return@setDownloadListener
            }
            com.example.liquidsurf.data.Usage.feature("download")
            startDownload(downloadUrl, userAgent, contentDisposition, mimeType)
        }

        webView.setOnLongClickListener {
            val result = webView.hitTestResult
            val type = result.type
            val picture = type == WebView.HitTestResult.IMAGE_TYPE || type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
            if (type != WebView.HitTestResult.SRC_ANCHOR_TYPE && !picture) return@setOnLongClickListener false
            val extra = result.extra
            // The page says where the link goes, what it says and which picture it is.
            val reply = android.os.Handler(android.os.Looper.getMainLooper()) { message ->
                longPressTarget(type, extra, message.data.getString("url"), message.data.getString("src"), message.data.getString("title"))?.let { t ->
                    longPressedText = t.text
                    longPressedImage = t.image
                    longPressedUrl = t.link ?: t.image
                }
                true
            }
            webView.requestFocusNodeHref(reply.obtainMessage())
            true
        }

        webView.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            findMatches = numberOfMatches
            findActive = if (numberOfMatches == 0) 0 else activeMatchOrdinal + 1
        }
    }

    /**
     * The bottom bar floats over the page, so add scroll room after the page's last line (as a
     * trailing block on <html>) — the very bottom of every page can then be scrolled clear of the bar.
     */
    fun injectInset() {
        val px = WebPrefs.bottomInsetDp.toInt()
        if (px <= 0 || url.isBlank()) return
        webView.evaluateJavascript(insetScript(px), null)
    }

    /** Push the current global [WebPrefs] (JS, zoom, images, media, cookies…) onto this WebView. */
    fun applyPrefs() {
        if (!live) return          // taken on when it is made
        webView.settings.apply {
            javaScriptEnabled = javaScriptFor(pageHost)
            textZoom = zoomFor(pageHost)
            javaScriptCanOpenWindowsAutomatically = !WebPrefs.blockPopups
            loadsImagesAutomatically = WebPrefs.loadImages
            blockNetworkImage = !WebPrefs.loadImages
            mediaPlaybackRequiresUserGesture = !WebPrefs.autoplay
            runCatching { safeBrowsingEnabled = WebPrefs.safeBrowsing }
            // In dark mode, sites with a dark design use it and the others are darkened; in light mode
            // this does nothing.
            runCatching {
                if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.ALGORITHMIC_DARKENING)) {
                    androidx.webkit.WebSettingsCompat.setAlgorithmicDarkeningAllowed(this, true)
                }
            }
        }
        refreshLayout.isEnabled = WebPrefs.pullToRefresh
        val thirdParty = !incognito && !WebPrefs.blockThirdPartyCookies
        runCatching {
            val jar = PrivateProfile.jar(incognito)
            jar.setAcceptCookie(WebPrefs.acceptCookies)
            jar.setAcceptThirdPartyCookies(webView, thirdParty)
        }
    }

    private fun readThemeColor(view: WebView) {
        // A page the engine darkens keeps its light theme colour: darkened here to match (see DarkColors).
        view.evaluateJavascript(
            "(function(){try{var m=document.querySelector('meta[name=\"theme-color\"]');" +
                "return m&&m.content?((" + DarkColors.AUTO_JS + ")?'auto:':'')+m.content:'';}catch(e){return '';}})();",
        ) { raw -> themeColor = DarkColors.read(raw) }
        if (WebPrefs.forceZoom) view.evaluateJavascript(FORCE_ZOOM_JS, null)
    }

    /** (https url we tried, original http url) for the HTTPS-only fallback. */
    private var upgraded: Pair<String, String>? = null

    /** Host of the page being shown (read from the network thread for per-site ad blocking). */
    @Volatile var pageHost: String? = null

    /** Ads and trackers blocked on the site this tab shows (counted from requests, on the engine's threads). */
    val blocked = BlockedCounter()
    private var autoDesktop = false
    /** Set when you pinch-zoom a page (cleared on the next page): the automatic fit then leaves the zoom alone. */
    private var userZoomed = false
    private var autoDesktopFamily: String? = null

    /** Apply this site's own switches (JavaScript, Desktop site) before its page loads. */
    /** This site's remembered text size, else the global one. */
    private fun zoomFor(host: String?): Int =
        host?.removePrefix("www.")?.let { SitePrefs.get(it, SitePrefs.ZOOM) }?.takeIf { it > 0 } ?: WebPrefs.textZoom

    fun applyZoom() { if (live) webView.settings.textZoom = zoomFor(pageHost) }

    private fun javaScriptFor(host: String?): Boolean =
        when (host?.let { SitePrefs.get(it, SitePrefs.JS) }) { SitePrefs.ON -> true; SitePrefs.OFF -> false; else -> WebPrefs.javaScript }

    private fun applySiteRules(host: String?, insideCallback: Boolean = false) {
        if (host.isNullOrEmpty()) return
        webView.settings.textZoom = zoomFor(host)
        webView.settings.javaScriptEnabled = javaScriptFor(host)
        // A site's desktop setting covers its mobile and www hosts too (m.youtube.com and www.youtube.com are one
        // site): turning desktop on moves m.youtube.com to www.youtube.com, which must not switch it off again.
        val family = DesktopMode.hostFamily(host)
        val wantsDesktop = DesktopMode.familyHosts(host).any { SitePrefs.get(it, SitePrefs.DESKTOP) == SitePrefs.ON }
        if (wantsDesktop && !desktopSite) { autoDesktop = true; autoDesktopFamily = family; toggleDesktopSite(insideCallback) }
        // Only a site's own automatic rule switches back, and only when you leave that site; your own choice stays.
        else if (!wantsDesktop && autoDesktop && desktopSite && family != autoDesktopFamily) { autoDesktop = false; toggleDesktopSite(insideCallback) }
    }

    /** Set when the tab is closed for good: nothing posted for it runs any more. */
    @Volatile private var destroyed = false
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /** Runs [block] once the engine's current callback has returned (never inside it), unless the tab is gone by then. */
    private fun afterCallback(block: () -> Unit) { mainHandler.post { if (!destroyed) block() } }

    private fun offerInsecure(http: String) {
        loading = false
        insecureUrl = http
        loadError = "This site doesn't support a secure connection (HTTPS). Others may be able to see or change what you send."
    }

    /** "Open Anyway": allowed for this site, in this tab, until it is closed. */
    fun openInsecure() {
        val http = insecureUrl ?: return
        Uri.parse(http).host?.let(insecureHosts::add)
        upgraded = null
        insecureUrl = null
        loadError = null
        loadInternal(http)
    }

    private fun upgradeToHttps(u: String): String {
        if (!u.startsWith("http://")) return u
        val host = Uri.parse(u).host ?: return u
        if (host in insecureHosts) return u
        if (host == "localhost" || host.endsWith(".local") || Regex("""^(\d{1,3}\.){3}\d{1,3}$""").matches(host)) return u
        val up = "https://" + u.removePrefix("http://")
        upgraded = up to u
        return up
    }

    private fun loadInternal(target: String, from: String? = null) {
        val t = if (WebPrefs.httpsOnly) upgradeToHttps(target) else target
        val headers = HashMap<String, String>()
        if (WebPrefs.doNotTrack) headers["DNT"] = "1"
        if (WebPrefs.globalPrivacyControl) headers["Sec-GPC"] = "1"
        // A tapped link that asked first: the site still learns which site it came from, as with any link.
        if (from != null && isWebUrl(from) && !(from.startsWith("https://") && t.startsWith("http://")))
            Uri.parse(from).let { headers["Referer"] = "${it.scheme}://${it.encodedAuthority}/" }
        if (headers.isEmpty()) webView.loadUrl(t) else webView.loadUrl(t, headers)
    }

    private fun startDownload(url: String, userAgent: String?, contentDisposition: String?, mimeType: String?) {
        if (url.startsWith("blob:")) { BlobDownload.start(webView, url, mimeType); return }
        com.example.liquidsurf.data.Downloader.start(webView.context, url, userAgent, contentDisposition, mimeType, webView.url, private = incognito)
    }

    /** Switch between the desktop and mobile user-agent, then reload. */
    fun toggleDesktopSite() {
        autoDesktop = false            // your own choice: it stays (across the site's hosts) until you change it
        toggleDesktopSite(insideCallback = false)
    }

    private fun toggleDesktopSite(insideCallback: Boolean) {
        com.example.liquidsurf.data.Usage.feature("desktop_site")
        desktopSite = !desktopSite
        // The agent, the client hints and the layout width together (the string alone left most sites mobile).
        DesktopMode.apply(webView, desktopState, desktopSite)
        // A site that sent you to its mobile host (m.youtube.com, en.m.wikipedia.org) is opened at its desktop
        // address; otherwise the page is reloaded with the new identity.
        val target = if (desktopSite) webView.url?.let { DesktopMode.desktopUrl(it) } else null
        val go = { if (target != null) webView.loadUrl(target) else webView.reload() }
        if (insideCallback) afterCallback { go() } else go()
    }

    /** Toggle a simplified, readable view of the current article. */
    fun toggleReader() {
        if (readerMode) {
            readerMode = false
            webView.reload()
        } else {
            webView.evaluateJavascript(READER_JS) { result ->
                if (result == "true") {
                    readerMode = true
                    com.example.liquidsurf.data.Usage.feature("reader")
                } else com.example.liquidsurf.ui.localToast(webView.context, "There is no article to read on this page", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Save a file the person picked from a menu (a link or a picture). */
    fun save(address: String) {
        com.example.liquidsurf.data.Usage.feature("download")
        val guess = android.webkit.MimeTypeMap.getFileExtensionFromUrl(address)
            .let { android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
        startDownload(address, webView.settings.userAgentString, null, guess)
    }

    /** The pages Back (or Forward) would step through, nearest first, as (steps, title, address). */
    fun trail(back: Boolean): List<Triple<Int, String, String>> {
        val list = webView.copyBackForwardList()
        val at = list.currentIndex
        val range = if (back) (at - 1 downTo 0) else (at + 1 until list.size)
        return range.map { list.getItemAtIndex(it) to it - at }
            .filter { (item, _) -> item.url != "about:blank" }
            .map { (item, steps) -> Triple(steps, item.title.orEmpty().ifBlank { item.url }, item.url) }
            .take(10)
    }

    fun jump(steps: Int) {
        touchedAt = android.os.SystemClock.uptimeMillis()
        webView.goBackOrForward(steps)
    }

    fun find(query: String) {
        if (query.isBlank()) {
            webView.clearMatches(); findMatches = 0; findActive = 0
        } else {
            webView.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) { webView.findNext(forward) }

    fun clearFind() { webView.clearMatches(); findMatches = 0; findActive = 0 }

    fun load(raw: String) {
        if (raw.isBlank()) return
        tappedNavigation = false
        // You asked for this one (address bar, bookmark…): the page you were on is not a redirect.
        touchedAt = android.os.SystemClock.uptimeMillis()
        restoredShot = null; restoring = false
        if (url.isBlank()) {
            cameFromHome = true
            // The Start Page it leaves: shown under the finger when Back returns to it.
            pageShot?.takeIf { shotUrl == "" }?.let { HistoryShots.keep(HistoryShots.homeKey(id), id, HistoryShots.HOME, it) }
        }
        val target = normalizeToUrl(raw)
        if (UserScripts.isScriptUrl(target)) {
            WebHostBridge.offerInstall?.invoke(target) ?: run { WebHostBridge.pendingInstall = target }
            return
        }
        if (!isWebUrl(target) && !target.startsWith("about:")) {
            // mailto:, tel: … go to the app that handles them, as a tapped link would (never while locked here).
            if (WebPrefs.externalApps && !lockedHere) openExternally(webView.context, target)
            return
        }
        Uri.parse(target).host?.let { pageHost = it; applySiteRules(it) }
        pendingUrl = null
        url = target
        loadInternal(target)
    }

    fun reloadOrStop() {
        if (loading) webView.stopLoading() else webView.reload()
    }

    /** Go to the Start Page in this tab: clear the WebView and show the blank-tab UI. */
    /** Show the Start Page in this tab (without loading the homepage setting). */
    fun showStartPage() {
        cameFromHome = false
        pendingUrl = null
        wantsBlank = true
        url = ""
        title = ""
        webView.loadUrl("about:blank")
    }

    fun goHome() {
        loadError = null
        pageShown(false)
        restoredShot = null; restoring = false
        if (WebPrefs.homepage.isNotBlank()) { load(WebPrefs.homepage); return }
        pendingUrl = null
        wantsBlank = true
        url = ""
        title = ""
        webView.loadUrl("about:blank")
    }

    /** Restore a tab's identity from the saved session without loading it yet. */
    internal fun prime(savedUrl: String, savedTitle: String) {
        url = savedUrl
        title = savedTitle
        pendingUrl = savedUrl
        // Bring back how it looked last time (read off the main thread).
        val app = appContext
        previewReader.execute {
            val shot = TabPreviews.load(app, savedUrl) ?: return@execute
            // Not webView.post: a tab that isn't on screen would hold that back until it was opened.
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                shot.prepareToDraw()
                if (thumbnail == null) { thumbnail = shot; if (restoring || pendingUrl != null) restoredShot = shot }
            }
        }
    }

    /** A restored tab's remembered look, shown until the live page paints. */
    var restoredShot by mutableStateOf<Bitmap?>(null)
    private var restoring = false

    /** Load the pending (restored) URL the first time the tab is shown. */
    internal fun wake() {
        val p = pendingUrl ?: return
        pendingUrl = null
        restoring = true
        val target = normalizeToUrl(p)
        Uri.parse(target).host?.let { pageHost = it; applySiteRules(it) }
        // With the pages behind it, if they were kept; the engine then opens the one it was on by itself.
        val trail = keptTrail ?: if (incognito) null else TabTrails.load(appContext, trailSpace, trailId)
        keptTrail = null
        if (trail != null) {
            val list = runCatching { webView.restoreState(trail.bundle()) }.getOrNull()
            if (list != null && list.size > 0) {
                bouncers += trail.bouncers
                refreshNav()
                // The engine shows its kept copy of the page, however old.
                if (list.currentItem?.url == p) { refreshOnceShown = trail.isOld(); return }
                touchedAt = android.os.SystemClock.uptimeMillis()         // the page it was on is not a redirect
            }
        }
        loadInternal(target)
    }

    /** The history of the tab this one replaces (its renderer died), taken over when it wakes. */
    internal var keptTrail: TabTrail? = null
    private var refreshOnceShown = false

    /**
     * The page at the screen's own pixel size (exactly the WebView's width x height), so the swipe
     * pager can show it 1:1 with no scaling. Only the few most recent tabs keep one (memory).
     */
    var pageShot: Bitmap? = null

    /**
     * A copy of what is actually on screen for this page (taken with PixelCopy, so GPU-composited
     * content like YouTube's thumbnails and video frames is exact). Used by the tab-swipe pager and
     * the tab grid. Never stretched: callers draw it at its own aspect.
     */
    /**
     * The colour of the page's bottom edge in its last screen copy. The copy stops above the floating bar (the bar
     * would be in it otherwise); the swipe fills the rest with this colour instead of leaving a dark band.
     */
    var shotEdge: Int = 0
        private set

    /**
     * What the page looked like (address, scroll position, size) when its full-area picture was last made; null
     * when the stored picture is only partly real. A quick copy for a gesture is skipped when this still matches.
     */
    var shotKey: String? = null
    /** How many times a page has become visible in this tab (the back swipe waits for the next one). */
    @Volatile var commits = 0
    /** The page [pageShot] shows ("" for the Start Page). */
    var shotUrl: String? = null
    /** The history entry the tab was last on, for keeping its picture when it leaves (see HistoryShots). */
    private var histIndex = -1
    private var histUrl: String? = null

    /** The key [shotKey] would have now, for a picture [w] x [h] pixels. */
    fun shotKeyNow(w: Int, h: Int): String = "$url|${webView.scrollX},${webView.scrollY}|$w x $h"

    private var visualRequest = 0L

    /**
     * The remembered picture of a page that is reloading stays over it until the WebView has actually drawn the
     * new page (a visual-state callback, not just "committed"), so the change is never to a blank frame.
     */
    internal fun dropRestoredShotWhenDrawn(view: WebView) {
        if (restoredShot == null) return
        val id = ++visualRequest
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        val drop = Runnable { if (visualRequest == id) restoredShot = null }
        val asked = runCatching {
            view.postVisualStateCallback(id, object : WebView.VisualStateCallback() {
                override fun onComplete(requestId: Long) { if (requestId == id) main.post(drop) }
            })
        }.isSuccess
        // Never stuck: if the engine doesn't answer (or can't be asked), the picture goes anyway.
        main.postDelayed(drop, if (asked) 1200 else 0)
    }

    fun adoptScreenShot(bmp: Bitmap, fullKey: String? = null) {
        shotKey = fullKey
        shotUrl = if (isBlank) "" else url
        pageShot = bmp
        shotEdge = edgeColour(bmp)
        // Sent to the GPU now, off the main thread, not on the first frame that shows it (a swipe, the tab grid).
        bmp.prepareToDraw()
        ShotBudget.touch(this)
        val scale = (900f / bmp.width).coerceAtMost(1f)
        if (isBlank) {
            // An all-one-colour copy was taken mid-switch or behind the launch screen: keep the good one.
            if (isFlat(bmp) || !com.example.liquidsurf.ui.Startup.splashGone) return
            val shot = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true) else bmp
            thumbnail = shot
            TabPreviews.startShot = shot
            return
        }
        if (loadError != null || isFlat(bmp)) return
        thumbnail = (if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true) else bmp)
            .also { it.prepareToDraw() }
    }

    /** Fallback grid thumbnail via a software draw (used when a screen copy isn't possible). */
    /** Behind the page: the app's colour while nothing is shown, then white like every browser, so pages that
     *  set no background of their own keep their black text readable in dark mode. */
    var themeBackground = 0
        set(value) { field = value; paintBackground() }
    private var painted = false
    private fun paintBackground() {
        if (!live) return
        val night = webView.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        val dark = night == android.content.res.Configuration.UI_MODE_NIGHT_YES
        webView.setBackgroundColor(if (painted && !dark) android.graphics.Color.WHITE else themeBackground)
    }
    internal fun pageShown(shown: Boolean) { painted = shown; paintBackground() }

    /** A picture that is all one colour is a view that hadn't drawn yet, not the page. */
    private fun isFlat(bmp: Bitmap): Boolean {
        val first = bmp.getPixel(bmp.width / 2, bmp.height / 2)
        for (x in 1..7) for (y in 1..11) if (bmp.getPixel(bmp.width * x / 8, bmp.height * y / 12) != first) return false
        return true
    }

    fun capture() {
        if (!live) return
        val w = webView.width
        val h = webView.height
        if (w <= 0 || h <= 0 || loadError != null || isBlank) return
        runCatching {
            val scale = (900f / w).coerceAtMost(1f)
            val bmp = createBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            webView.draw(canvas)
            if (!isFlat(bmp)) thumbnail = bmp.also { it.prepareToDraw() }
        }
    }

    fun destroy() {
        destroyed = true
        HistoryShots.forget(id)
        if (live) runCatching {
            (refreshLayout.parent as? ViewGroup)?.removeView(refreshLayout)
            refreshLayout.removeView(webView)
            webView.stopLoading()
            webView.destroy()
        }
    }
}

/** Reads restored tabs' pictures one after another (a hundred tabs aren't a hundred threads). */
private val previewReader = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "tab-previews").apply { isDaemon = true } }

/** A pending "site wants to use your camera/mic/location" question. */
class SitePrompt(val host: String, val kinds: List<Int>, val decide: (Boolean) -> Unit)

/** Keeps full-resolution page shots for only the most recently captured tabs. */
private object ShotBudget {
    private val order = ArrayDeque<BrowserTab>()
    fun touch(tab: BrowserTab) {
        order.remove(tab)
        order.addLast(tab)
        while (order.size > 4) order.removeFirst().let { it.pageShot = null; it.shotKey = null }
    }
}

/** A closed tab held briefly so the user can undo the close. */
class ClosedTab(val tab: BrowserTab, val index: Int, val dissolved: TabGroup? = null, val others: List<BrowserTab> = emptyList()) {
    /** The blank tab made because this was the last one: Undo takes it away again if it is still untouched. */
    var stopGap: BrowserTab? = null
}

/** A named folder of tabs. [colorIndex] indexes the UI's group color palette. */
class TabGroup(val id: Long, name: String, colorIndex: Int, var shareId: String = java.util.UUID.randomUUID().toString().replace("-", "")) {
    var name by mutableStateOf(name)
    var colorIndex by mutableStateOf(colorIndex)
    var pinned by mutableStateOf(false)
    /** Expanded in the tab bar (its tabs shown after its chip), or collapsed into its chip. Kept on this phone. */
    var barOpen by mutableStateOf(true)
}

/** Owns every open tab and which one is in front. */
class BrowserModel(
    private val appContext: Context,
    restored: List<com.example.liquidsurf.data.SavedTab> = emptyList(),
    restoredIndex: Int = 0,
    restoredGroups: List<com.example.liquidsurf.data.SavedGroup> = emptyList(),
    private val onBounce: ((String) -> Unit)? = null,
    private val onPersistGroups: ((List<com.example.liquidsurf.data.SavedGroup>) -> Unit)? = null,
    private val onHistory: ((String, String) -> Unit)? = null,
    private val onPersist: ((List<com.example.liquidsurf.data.SavedTab>, Int) -> Unit)? = null,
    /** Set aside restored tabs unused this many days; 0 never. */
    olderAfterDays: Int = 0,
    setAside: List<com.example.liquidsurf.data.SavedTab> = emptyList(),
    private val onPersistOlder: ((List<com.example.liquidsurf.data.SavedTab>) -> Unit)? = null,
) {
    /** The profile these tabs belong to (the screen gets a new model when it changes). */
    private val trailSpace = com.example.liquidsurf.data.Profiles.current(appContext)

    val older: SnapshotStateList<com.example.liquidsurf.data.SavedTab> = mutableStateListOf()

    fun openOlder(tab: com.example.liquidsurf.data.SavedTab) {
        older.remove(tab)
        onPersistOlder?.invoke(older.toList())
        newTab(url = tab.url, select = true)
    }

    fun clearOlder() {
        older.clear()
        onPersistOlder?.invoke(emptyList())
    }
    val tabs: SnapshotStateList<BrowserTab> = mutableStateListOf()
    var currentIndex by mutableStateOf(0)
        private set
    var switcherOpen by mutableStateOf(false)

    /** The most recently closed tab, kept briefly so it can be undone. */
    var lastClosed by mutableStateOf<ClosedTab?>(null)
        private set

    private val ids = AtomicLong(0)
    private val groupIds = AtomicLong(0)

    /** The last normal page that was in front: what a restart opens. */
    private var lastSavedFront: BrowserTab? = null

    private val warmer = android.os.Handler(android.os.Looper.getMainLooper())
    private val warm = Runnable {
        val cur = current ?: return@Runnable
        // The tabs a swipe reaches next, if they were restored without loading: loaded now, in the background, so
        // swiping to them shows the page itself instead of a reload.
        listOf(neighbor(-1, cur.groupId != null), neighbor(1, cur.groupId != null)).forEach { t -> if (t != null && !t.incognito) t.wake() }
    }

    /** A moment after the tab in front changes (so the switch itself stays smooth), its neighbours get ready. */
    private fun prewarmNeighbours() {
        warmer.removeCallbacks(warm)
        warmer.postDelayed(warm, 1500)
    }

    /** Tab groups (folders). A tab references one by [BrowserTab.groupId]. */
    val groups: SnapshotStateList<TabGroup> = mutableStateListOf()

    val current: BrowserTab? get() = tabs.getOrNull(currentIndex)

    fun groupOf(tab: BrowserTab?): TabGroup? =
        tab?.groupId?.let { id -> groups.firstOrNull { it.id == id } }

    fun tabsInGroup(groupId: Long): List<BrowserTab> = tabs.filter { it.groupId == groupId }

    /** Put two tabs into a brand-new group (used by drag-a-tab-onto-another). */
    fun createGroup(a: BrowserTab, b: BrowserTab): TabGroup? {
        com.example.liquidsurf.data.Usage.feature("tab_group")
        if (a === b) return null
        val g = TabGroup(groupIds.incrementAndGet(), "New Group", groups.size)
        groups.add(g)
        a.groupId = g.id
        b.groupId = g.id
        persist()
        return g
    }

    /** Start a new group holding the current tab (or a fresh tab) and return it. */
    fun newGroup(): TabGroup {
        com.example.liquidsurf.data.Usage.feature("tab_group")
        val g = TabGroup(groupIds.incrementAndGet(), "New Group", groups.size)
        groups.add(g)
        val t = current
        if (t != null && t.groupId == null) t.groupId = g.id
        else newTab(select = true).groupId = g.id
        persist()
        return g
    }

    fun addToGroup(tab: BrowserTab, groupId: Long) {
        tab.groupId = groupId
        persist()
    }

    fun ungroup(groupId: Long) {
        tabs.filter { it.groupId == groupId }.forEach { it.groupId = null }
        groups.removeAll { it.id == groupId }
        persist()
    }

    fun renameGroup(groupId: Long, name: String) {
        groups.firstOrNull { it.id == groupId }?.name = name.ifBlank { "Group" }
        persist()
    }

    /**
     * Puts the tabs in [order] (dragged in the tab view); tabs it leaves out keep their place after them. Moves only
     * what changed, so the cards slide rather than being rebuilt, and saves the order for the next start.
     */
    fun arrange(order: List<BrowserTab>, save: Boolean = true) {
        // The tab in front is kept by identity, not by place: reordering (a drag in the tab bar or the tab view) must
        // never make a different tab current, which would open, reload or switch to the tabs dragged past.
        val front = current
        val (want, _) = com.example.liquidsurf.ui.arrangeKeepingFront(tabs.toList(), order, front)
        if (want.size != tabs.size || want == tabs.toList()) return
        for (k in want.indices) {
            if (tabs[k] === want[k]) continue
            val at = tabs.indexOf(want[k])
            if (at > k) { val t = tabs.removeAt(at); tabs.add(k, t) }
        }
        keepFront(front)
        if (save) persist()
    }

    /** After the list changed order: the same tab stays current. */
    private fun keepFront(front: BrowserTab?) {
        if (front == null) return
        val i = tabs.indexOf(front)
        if (i >= 0 && i != currentIndex) currentIndex = i
    }

    /** Saves the tab order (after a drag that moved tabs without saving each step). */
    fun saveOrder() = persist()

    /** The tab the browser is locked to ("Lock to This Tab"), or null. */
    var lockedId by mutableStateOf<Long?>(null)
        private set
    val locked: Boolean get() = lockedId != null
    /** Told the locked tab's lasting id (null when unlocked), to keep the lock across a restart. */
    var onLockChange: ((String?) -> Unit)? = null

    fun lockTo(tab: BrowserTab) {
        if (tab !in tabs) return
        if (tab.shareId == null && !tab.incognito) tab.shareId = java.util.UUID.randomUUID().toString().replace("-", "")
        lockedId = tab.id
        tabs.forEach { it.lockedHere = it === tab }
        if (current !== tab) selectTab(tab)
        persist()
        onLockChange?.invoke(if (tab.incognito) null else tab.shareId)
    }

    fun unlockTab() {
        lockedId = null
        tabs.forEach { it.lockedHere = false }
        onLockChange?.invoke(null)
    }

    fun togglePin(tab: BrowserTab) { tab.pinned = !tab.pinned; if (tab.pinned) com.example.liquidsurf.data.Usage.feature("pin"); persist() }

    /** Expands or collapses a group in the tab bar. Only that: the tab in front and its page stay as they are. */
    fun setGroupBarOpen(groupId: Long, open: Boolean) {
        val g = groups.firstOrNull { it.id == groupId } ?: return
        if (g.barOpen == open) return
        g.barOpen = open
        persist()
    }

    fun setGroupColor(groupId: Long, colorIndex: Int) { groups.firstOrNull { it.id == groupId }?.colorIndex = colorIndex; persist() }

    /** Close every tab in a group and remove the group. */
    fun closeGroup(groupId: Long) {
        finalizeClose()
        val members = tabs.filter { it.groupId == groupId }
        val wasCurrent = current
        tabs.removeAll(members)
        members.forEach { rememberClosed(it); it.destroy() }
        groups.removeAll { it.id == groupId }
        if (tabs.isEmpty()) newTab(select = true)
        else currentIndex = (if (wasCurrent != null && wasCurrent in tabs) tabs.indexOf(wasCurrent) else currentIndex).coerceIn(0, tabs.lastIndex)
        current?.wake()
        persist()
    }

    /** A copy of [tab] placed right after it (same group), like Chrome's "Duplicate tab". */
    fun duplicateTab(tab: BrowserTab): BrowserTab {
        val t = BrowserTab(ids.incrementAndGet(), appContext, tab.incognito)
        wire(t)
        val front = current
        tabs.add((tabs.indexOf(tab) + 1).coerceAtLeast(0), t)
        keepFront(front)
        t.groupId = tab.groupId
        if (tab.url.isNotBlank()) t.load(tab.url)
        persist()
        return t
    }

    /** Close every tab except [keep]. */
    fun closeOthers(keep: BrowserTab) {
        finalizeClose()
        val others = tabs.filter { it !== keep && !isKept(it) }
        tabs.removeAll(others)
        others.forEach { rememberClosed(it); it.destroy() }
        currentIndex = tabs.indexOf(keep).coerceAtLeast(0)
        cleanupGroups(others.map { it.groupId })
        persist()
    }

    /** Start a new group containing only [tab]. */
    fun newGroupWith(tab: BrowserTab): TabGroup {
        val g = TabGroup(groupIds.incrementAndGet(), "New Group", groups.size)
        groups.add(g)
        tab.groupId = g.id
        persist()
        return g
    }

    fun removeFromGroup(tab: BrowserTab) {
        val old = tab.groupId
        tab.groupId = null
        cleanupGroups(listOf(old))
        persist()
    }

    fun togglePinGroup(groupId: Long) {
        groups.firstOrNull { it.id == groupId }?.let { it.pinned = !it.pinned }
        persist()
    }

    /** Dissolve any group that has fallen to fewer than two tabs. */
    private fun cleanupGroups(lost: Collection<Long?>) {
        val dead = groups.filter { g -> g.id in lost && tabs.count { it.groupId == g.id } < 2 }
        dead.forEach { g -> tabs.filter { it.groupId == g.id }.forEach { it.groupId = null } }
        groups.removeAll(dead)
    }

    /**
     * The tabs an address-bar swipe can reach from [tab]: its own group, or the other ungrouped tabs.
     * Private and normal tabs never mix.
     */
    fun peers(tab: BrowserTab, withinGroup: Boolean = true): List<BrowserTab> =
        if (!withinGroup && tab.groupId != null) tabs.filter { it.incognito == tab.incognito }
        else tabs.filter { it.groupId == tab.groupId && it.incognito == tab.incognito }

    /**
     * Switch to the tab [delta] steps from the current one. When [withinGroup] and the
     * current tab is grouped, moves only among that group's tabs; otherwise across all tabs.
     */
    fun switchRelative(delta: Int, withinGroup: Boolean) {
        val cur = current ?: return
        val list = peers(cur, withinGroup)
        val i = list.indexOf(cur)
        if (i < 0) return
        val ni = (i + delta).coerceIn(0, list.lastIndex)
        if (ni != i) selectTab(tabs.indexOf(list[ni]), snapshot = false)
    }

    /**
     * The tab [delta] steps from the current one, or null if there's none that way.
     * Mirrors [switchRelative]'s ordering so swipe previews line up with what a swipe does.
     */
    fun neighbor(delta: Int, withinGroup: Boolean): BrowserTab? {
        val cur = current ?: return null
        val list = peers(cur, withinGroup)
        val i = list.indexOf(cur)
        if (i < 0) return null
        return list.getOrNull(i + delta)
    }

    init {
        runCatching { CookieManager.getInstance().setAcceptCookie(WebPrefs.acceptCookies) }
        Thread {
            val shot = TabPreviews.load(appContext, TabPreviews.START_KEY) ?: return@Thread
            android.os.Handler(android.os.Looper.getMainLooper()).post { if (TabPreviews.startShot == null) TabPreviews.startShot = shot }
        }.start()
        // Pinned and grouped tabs, and the one you were on, are never set aside.
        val cutoff = System.currentTimeMillis() - olderAfterDays * 24L * 3600 * 1000
        val stale = restored.filterIndexed { i, t -> olderAfterDays > 0 && i != restoredIndex && !t.pinned && t.groupId == null && t.used in 1 until cutoff }
        older.addAll(stale + setAside)
        if (stale.isNotEmpty()) onPersistOlder?.invoke(older.toList())
        val front = restored.getOrNull(restoredIndex)
        @Suppress("NAME_SHADOWING") val restored = restored.filterNot { t -> stale.any { it === t } }
        @Suppress("NAME_SHADOWING") val restoredIndex = restored.indexOfFirst { it === front }.coerceAtLeast(0)
        if (restored.isNotEmpty()) {
            restoredGroups.forEach { g ->
                groups.add(TabGroup(g.id, g.name, g.colorIndex).also { it.pinned = g.pinned; it.barOpen = g.open; g.shareId?.let { id -> it.shareId = id } })
                if (g.id > groupIds.get()) groupIds.set(g.id)
            }
            restored.forEach { saved ->
                val tab = BrowserTab(ids.incrementAndGet(), appContext)
                wire(tab)
                saved.trail?.let { tab.trailId = it }
                tab.cameFromHome = saved.fromHome
                tab.prime(saved.url, saved.title)
                tab.groupId = saved.groupId?.takeIf { id -> groups.any { it.id == id } }
                tab.pinned = saved.pinned
                tab.shareId = saved.shareId
                tab.leftGroup = saved.leftGroup
                if (saved.used > 0) tab.used = saved.used
                tabs.add(tab)
            }
            // Back from a link's own tab returns to the tab it came from, also after a restart.
            restored.forEachIndexed { i, saved -> saved.opener?.let { o -> tabs.firstOrNull { it.trailId == o && it !== tabs[i] }?.let { tabs[i].openerId = it.id } } }
            currentIndex = restoredIndex.coerceIn(0, tabs.lastIndex)
            current?.wake()
            prewarmNeighbours()
        } else {
            newTab(select = true)
        }
    }

    /** Replace a tab whose renderer died with a fresh one in the same place. */
    private fun rebuild(dead: BrowserTab) {
        if (lastClosed?.tab === dead) { lastClosed = null; dead.destroy(); return }
        val i = tabs.indexOf(dead)
        if (i < 0) return
        val fresh = BrowserTab(ids.incrementAndGet(), appContext, dead.incognito)
        wire(fresh)
        fresh.groupId = dead.groupId
        fresh.pinned = dead.pinned
        fresh.shareId = dead.shareId
        fresh.leftGroup = dead.leftGroup
        fresh.openerId = dead.openerId
        fresh.cameFromHome = dead.cameFromHome
        fresh.trailId = dead.trailId
        tabs.forEach { if (it.openerId == dead.id) it.openerId = fresh.id }
        val address = dead.url
        val title = dead.title
        fresh.keptTrail = dead.readTrail()
        tabs[i] = fresh
        dead.destroy()
        if (address.isNotBlank()) { fresh.prime(address, title); if (i == currentIndex) fresh.wake() }
        persist()
    }

    /** The address of the last pop-up or take-over we stopped (shown briefly, with "Open"). */
    var blockedPopup by mutableStateOf<String?>(null)

    private fun discardPopup(popup: BrowserTab) {
        val i = tabs.indexOf(popup)
        if (i < 0) return
        val current = tabs.getOrNull(currentIndex)
        tabs.removeAt(i)
        currentIndex = (if (current != null && current !== popup) tabs.indexOf(current) else i - 1).coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
        popup.destroy()
        persist()
    }

    /** "Clear History": no tab can step back to what was cleared, now or after a restart. */
    fun clearTrails() {
        TabTrails.clear(appContext, trailSpace)
        (tabs + listOfNotNull(lastClosed?.tab)).forEach { it.forgetTrail() }
    }

    private fun wire(tab: BrowserTab) {
        tab.trailSpace = trailSpace
        tab.onTrailChanged = { if (tab in tabs) { tab.keepTrail(); persist() } }
        tab.offersApps = true
        tab.onRendererGone = { rebuild(tab) }
        tab.onBounced = { if (!tab.incognito) onBounce?.invoke(it) }
        tab.onPageCommitted = { u, t ->
            // Counts only: never the address, and nothing from private tabs.
            if (!tab.incognito) {
                com.example.liquidsurf.data.Usage.add("pages")
                val search = currentSearchEngine().query
                if (search.isNotEmpty() && u.startsWith(search)) com.example.liquidsurf.data.Usage.feature("search")
            }
            if (!tab.incognito && WebPrefs.saveHistory) onHistory?.invoke(u, t)
            persist()
        }
        tab.onBlockedNavigation = { blockedPopup = it }
        tab.onOpenWindow = { msg, onLink ->
            // Give the engine a fresh tab's WebView to load the popup into.
            val popup = BrowserTab(ids.incrementAndGet(), appContext, tab.incognito)
            popup.awaitingPopup = true
            popup.openerId = tab.id
            if (onLink) { popup.linkFrom = tab.url; popup.onLinkTaken = { discardPopup(popup); if (tab in tabs && current?.id != tab.id) selectTab(tabs.indexOf(tab)) } }
            wire(popup)
            tabs.add(popup)
            // A tapped link opens straight away. Anything else waits until we see where it goes: sign-in and
            // same-site windows open, ads and other strangers are held back.
            val judge = WebPrefs.blockPopups && !onLink
            if (!judge && !WebPrefs.openInBackground) currentIndex = tabs.lastIndex
            popup.judgePopup = { target ->
                popup.judgePopup = null
                val host = Uri.parse(target).host
                val listed = AdBlock.enabledFor(tab.pageHost) && AdBlock.isListed(host)
                val trusted = host != null && (PopupRules.sameSite(host, tab.pageHost) || PopupRules.isSignIn(target))
                val drop = listed || (judge && !trusted && target.startsWith("http"))
                // Removing a WebView from inside its own callback isn't allowed, so do it just after.
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    if (drop) { discardPopup(popup); blockedPopup = target }
                    else if (judge && !WebPrefs.openInBackground && popup in tabs) { currentIndex = tabs.indexOf(popup); persist() }
                }
                drop
            }
            val transport = msg.obj as WebView.WebViewTransport
            transport.webView = popup.webView
            msg.sendToTarget()
            persist()
        }
    }

    fun newTab(url: String? = null, select: Boolean = true, incognito: Boolean = false, opener: BrowserTab? = null): BrowserTab {
        com.example.liquidsurf.data.Usage.feature(if (incognito) "private_tab" else "new_tab")
        val tab = BrowserTab(ids.incrementAndGet(), appContext, incognito)
        tab.openerId = opener?.id
        wire(tab)
        tabs.add(tab)
        if (select) currentIndex = tabs.lastIndex
        if (!url.isNullOrBlank()) { tab.load(url); tab.cameFromHome = false }   // opened with a page already: nothing to go "home" to
        else if (!incognito && WebPrefs.newTabMode == 1 && WebPrefs.homepage.isNotBlank()) tab.load(WebPrefs.homepage)
        persist()
        return tab
    }

    /** A page that arrived from outside: use the blank tab in front rather than leaving it behind. */
    fun openFromOutside(url: String): BrowserTab {
        val front = current
        if (front != null && !front.incognito && front.url.isBlank() && !front.awaitingPopup && front.groupId == null && !front.pinned && !front.canGoBack) {
            front.load(url)
            front.cameFromHome = false
            persist()
            return front
        }
        return newTab(url = url, select = true)
    }

    fun selectTab(index: Int, snapshot: Boolean = true) {
        if (index in tabs.indices) {
            // Snapshot the tab we're leaving so it has a fresh preview for the swipe pager.
            // (Skipped for swipe switches: drawing the WebView to a bitmap mid-gesture would hitch the frame.)
            if (snapshot && index != currentIndex) current?.capture()
            current?.used = System.currentTimeMillis()
            currentIndex = index
            current?.used = System.currentTimeMillis()
            current?.wake()
            persist()
            prewarmNeighbours()
        }
    }

    fun selectTab(tab: BrowserTab) = selectTab(tabs.indexOf(tab))

    /** The tab opened to sign in to Google from Settings: once it reaches the account page we return to Settings. */

    fun closeTab(tab: BrowserTab) {
        val idx = tabs.indexOf(tab)
        if (idx < 0 || tab.id == lockedId) return
        finalizeClose()                 // commit any earlier pending close first
        val front = current
        val group = groupOf(tab)
        val members = group?.let { g -> tabsInGroup(g.id) }.orEmpty()
        tabs.removeAt(idx)
        cleanupGroups(listOf(tab.groupId))
        // Kept for Undo: if this close dissolved the group, undoing it brings the group back.
        lastClosed = ClosedTab(tab, idx, group?.takeIf { it !in groups }, members.filter { it !== tab })
        if (tabs.isEmpty()) {
            lastClosed?.stopGap = newTab(select = true)
        } else {
            currentIndex = (if (front != null && front !== tab) tabs.indexOf(front) else idx).coerceIn(0, tabs.lastIndex)
            current?.wake()
        }
        persist()
    }

    /** Close several tabs at once (they go to Recently Closed). */
    /**
     * "Close Tabs Older Than a Week": the tabs not used for [days] days (by their last-used time, kept across
     * restarts). Never the tab in front, a pinned tab or a private one.
     */
    fun staleTabs(now: Long = System.currentTimeMillis(), days: Int = 7): List<BrowserTab> =
        staleOf(tabs, now, days) { t -> StaleInfo(t.used, t === current, t.pinned, t.incognito) }

    /** One closed tab, with what Undo needs to put it back where it was. */
    class ClosedForUndo(val index: Int, val url: String, val title: String, val used: Long, val groupId: Long?)

    /** Closes [doomed] (to Recently Closed too) and returns what [undoClose] needs. */
    fun closeForUndo(doomed: List<BrowserTab>): List<ClosedForUndo> {
        val batch = doomed.filter { it in tabs }.map { ClosedForUndo(tabs.indexOf(it), it.url, it.title, it.used, it.groupId) }.sortedBy { it.index }
        closeTabs(doomed)
        return batch
    }

    /** Undo of [closeForUndo]: each tab back at its place (loaded when you open it), out of Recently Closed again. */
    fun undoClose(batch: List<ClosedForUndo>) {
        val front = current
        for (c in batch.sortedBy { it.index }) {
            val t = newTab(url = c.url, select = false)
            tabs.remove(t)
            tabs.add(c.index.coerceIn(0, tabs.size), t)
            t.used = c.used
            if (c.groupId != null && groups.any { it.id == c.groupId }) t.groupId = c.groupId
            recentlyClosed.removeAll { it.url == c.url }
        }
        front?.let { f -> tabs.indexOf(f).takeIf { it >= 0 }?.let { currentIndex = it } }
        persist()
    }

    fun closeTabs(doomed: List<BrowserTab>) {
        finalizeClose()
        val wasCurrent = current
        val gone = tabs.filter { it in doomed }
        tabs.removeAll(gone)
        gone.forEach { rememberClosed(it); it.destroy() }
        cleanupGroups(gone.map { it.groupId })
        if (tabs.isEmpty()) newTab(select = true)
        else currentIndex = (if (wasCurrent != null && wasCurrent in tabs) tabs.indexOf(wasCurrent) else currentIndex).coerceIn(0, tabs.lastIndex)
        current?.wake()
        persist()
    }

    /** Bring back the most recently closed tab (its WebView was kept alive). */
    fun undoClose() {
        val cl = lastClosed ?: return
        lastClosed = null
        // The empty tab that stood in for the closed one goes again, unless it has been used meanwhile.
        cl.stopGap?.takeIf { it in tabs && it.isBlank && !it.canGoBack && tabs.size == 1 }?.let { tabs.remove(it); it.destroy() }
        val i = cl.index.coerceIn(0, tabs.size)
        tabs.add(i, cl.tab)
        cl.dissolved?.let { group ->
            groups.add(group)
            cl.others.filter { it in tabs && it.groupId == null }.forEach { it.groupId = group.id }
        }
        if (cl.tab.groupId != null && groups.none { it.id == cl.tab.groupId }) cl.tab.groupId = null
        currentIndex = i
        cl.tab.wake()
        persist()
    }

    /** Permanently discard the pending closed tab (undo window elapsed). */
    /** The last tabs you closed for good (newest first), so they can be reopened. Private tabs are never kept. */
    val recentlyClosed = mutableStateListOf<com.example.liquidsurf.data.SavedTab>()

    private fun rememberClosed(t: BrowserTab) {
        if (t.incognito || t.url.isBlank()) return
        recentlyClosed.removeAll { it.url == t.url }
        recentlyClosed.add(0, com.example.liquidsurf.data.SavedTab(t.url, t.title))
        while (recentlyClosed.size > 20) recentlyClosed.removeAt(recentlyClosed.lastIndex)
    }

    /** Reopen a recently closed tab in a new tab. */
    fun reopenClosed(item: com.example.liquidsurf.data.SavedTab) {
        recentlyClosed.remove(item)
        newTab(url = item.url, select = true)
    }

    fun finalizeClose() {
        lastClosed?.tab?.let { rememberClosed(it); it.destroy() }
        lastClosed = null
        endPrivateSession()
    }

    /** Signed in: pinned tabs and groups are shared with your other devices, so Close All leaves them. */
    var keepShared = false

    fun closableByCloseAll(): List<BrowserTab> = tabs.filter { !isKept(it) && (!keepShared || it.incognito || it.groupId == null) }

    /** Pinned, or in a pinned group: only closed one at a time, on purpose. */
    private fun isKept(tab: BrowserTab) = tab.pinned || groupOf(tab)?.pinned == true

    fun closeAll() {
        finalizeClose()
        val gone = closableByCloseAll()
        tabs.removeAll(gone)
        gone.forEach { rememberClosed(it); it.destroy() }
        groups.removeAll { g -> tabs.none { it.groupId == g.id } }
        newTab(select = true)
    }

    // ----------------------------------------------------------- pinned tabs and groups, shared

    private inner class Shared(val tab: BrowserTab) : com.example.liquidsurf.data.SharedTabs.Tab {
        override var shareId: String? by tab::shareId
        override var leftGroup: String? by tab::leftGroup
        override val url get() = tab.url
        override val title get() = tab.title
        override val pinned get() = tab.pinned
        override val group get() = groupOf(tab)?.shareId
        override val private get() = tab.incognito
        override val onScreen get() = tab === current
        override fun same(other: com.example.liquidsurf.data.SharedTabs.Tab) = (other as? Shared)?.tab === tab
    }

    /** What sync sees and changes of the tabs here. Main thread only. */
    val sharing = object : com.example.liquidsurf.data.SharedTabs.Board {
        override val tabs get() = this@BrowserModel.tabs.map { Shared(it) }
        override val groups get() = this@BrowserModel.groups.map { com.example.liquidsurf.data.SharedTabs.Group(it.shareId, it.name, it.colorIndex, it.pinned) }
        override fun newId() = java.util.UUID.randomUUID().toString().replace("-", "").also { saveSoon() }

        override fun add(url: String, title: String): com.example.liquidsurf.data.SharedTabs.Tab {
            val tab = BrowserTab(ids.incrementAndGet(), appContext)
            wire(tab)
            tab.prime(url, title)
            this@BrowserModel.tabs.add(tab)
            saveSoon()
            return Shared(tab)
        }

        override fun move(tab: com.example.liquidsurf.data.SharedTabs.Tab, url: String, title: String): com.example.liquidsurf.data.SharedTabs.Tab {
            val old = (tab as Shared).tab
            val i = this@BrowserModel.tabs.indexOf(old)
            if (i < 0) return tab
            val fresh = BrowserTab(ids.incrementAndGet(), appContext)
            wire(fresh)
            fresh.prime(url, title)
            fresh.groupId = old.groupId
            fresh.pinned = old.pinned
            fresh.shareId = old.shareId
            fresh.leftGroup = old.leftGroup
            this@BrowserModel.tabs[i] = fresh
            old.destroy()
            saveSoon()
            return Shared(fresh)
        }

        override fun close(tab: com.example.liquidsurf.data.SharedTabs.Tab) {
            val doomed = (tab as Shared).tab
            val i = this@BrowserModel.tabs.indexOf(doomed)
            if (i < 0) return
            val front = current
            this@BrowserModel.tabs.removeAt(i)
            rememberClosed(doomed)
            doomed.destroy()
            if (this@BrowserModel.tabs.isEmpty()) newTab(select = true)
            else currentIndex = (if (front != null && front in this@BrowserModel.tabs) this@BrowserModel.tabs.indexOf(front) else i).coerceIn(0, this@BrowserModel.tabs.lastIndex)
            saveSoon()
        }

        override fun pin(tab: com.example.liquidsurf.data.SharedTabs.Tab, pinned: Boolean) { (tab as Shared).tab.pinned = pinned; saveSoon() }

        override fun put(tab: com.example.liquidsurf.data.SharedTabs.Tab, group: String?) {
            (tab as Shared).tab.groupId = group?.let { id -> this@BrowserModel.groups.firstOrNull { it.shareId == id }?.id }
            saveSoon()
        }

        override fun putGroup(group: com.example.liquidsurf.data.SharedTabs.Group) {
            val here = this@BrowserModel.groups.firstOrNull { it.shareId == group.id }
                ?: TabGroup(groupIds.incrementAndGet(), group.name, group.color, group.id).also { this@BrowserModel.groups.add(it) }
            here.name = group.name
            here.colorIndex = group.color
            here.pinned = group.pinned
            saveSoon()
        }

        override fun removeGroup(id: String) {
            this@BrowserModel.groups.removeAll { it.shareId == id }
            saveSoon()
        }
    }

    /** The open tabs for a backup, and bringing a backup's tabs back. Main thread only. */
    val forBackup = object : com.example.liquidsurf.data.BackupTabStore {
        override fun snapshot(): com.example.liquidsurf.data.BackupTabs {
            val open = this@BrowserModel.tabs.filter { !it.incognito && it.url.isNotBlank() }
            return com.example.liquidsurf.data.BackupTabs(
                open.map { com.example.liquidsurf.data.SavedTab(it.url, it.title, it.groupId, it.pinned, it.shareId) },
                groups.map { com.example.liquidsurf.data.SavedGroup(it.id, it.name, it.colorIndex, it.pinned, it.shareId, it.barOpen) },
                open.indexOf(current?.takeIf { it in open } ?: lastSavedFront).coerceAtLeast(0), older.toList(),
            )
        }

        override fun nothingElseOpen(from: com.example.liquidsurf.data.BackupTabs) = onlyTabsOf(from)
        override suspend fun restore(from: com.example.liquidsurf.data.BackupTabs, inFront: Boolean, tick: suspend (Int) -> Unit) = restoreTabs(from, inFront, tick)
        override fun settingsChanged() = reapplyPrefs()
    }

    private fun key(t: BrowserTab) = com.example.liquidsurf.data.BackupFile.address(t.url) ?: t.url
    private fun emptyFront() = current?.takeIf { it.isBlank && !it.incognito && !it.pinned && it.groupId == null && !it.awaitingPopup }

    /** A new phone: an empty tab in front, and nothing open that isn't in the backup. */
    private fun onlyTabsOf(from: com.example.liquidsurf.data.BackupTabs): Boolean {
        val blankFront = emptyFront() ?: return false
        val urls = from.tabs.mapTo(HashSet()) { it.url }
        return tabs.all { it === blankFront || (!it.incognito && key(it) in urls) }
    }

    /**
     * Opens a backup's tabs beside the ones here, without loading them (each loads when shown, as after a restart).
     * A tab that is open already isn't opened twice, nothing is closed, and a group or pin this account already shares
     * is the same one. [inFront] (see [onlyTabsOf]): the backup's order and its tab in front come back too. [tick] hears
     * how many have been gone through, a few at a time, with the screen drawing in between.
     */
    private suspend fun restoreTabs(from: com.example.liquidsurf.data.BackupTabs, inFront: Boolean, tick: suspend (Int) -> Unit): Int {
        val blankFront = emptyFront()

        val groupOf = HashMap<Long, TabGroup>()
        for (g in from.groups) {
            val theirs = from.tabs.filter { it.groupId == g.id }.mapTo(HashSet()) { it.url }
            if (theirs.isEmpty()) continue
            groupOf[g.id] = groups.firstOrNull { g.shareId != null && it.shareId == g.shareId }
                ?: groups.firstOrNull { it.name == g.name && it !in groupOf.values && tabs.any { t -> t.groupId == it.id && !t.incognito && key(t) in theirs } }
                ?: TabGroup(groupIds.incrementAndGet(), g.name, g.colorIndex, g.shareId ?: java.util.UUID.randomUUID().toString().replace("-", ""))
                    .also { it.pinned = g.pinned; it.barOpen = g.open; groups.add(it) }
        }

        val placed = ArrayList<BrowserTab>()
        val taken = HashSet<BrowserTab>()
        var opened = 0
        for ((n, saved) in from.tabs.withIndex()) {
            if (n % 5 == 4) tick(n)
            val group = saved.groupId?.let { groupOf[it] }
            val free = tabs.filter { !it.incognito && it !in taken }
            val shared = saved.pinned || group != null
            val here = free.firstOrNull { saved.shareId != null && it.shareId == saved.shareId }
                ?: free.firstOrNull { key(it) == saved.url && it.pinned == saved.pinned && it.groupId == group?.id }
                ?: free.firstOrNull { key(it) == saved.url && !it.pinned && it.groupId == null }
                ?: free.firstOrNull { !shared && key(it) == saved.url }
            if (here != null) {
                // Open as an ordinary tab, but pinned or in a group in the backup: the same tab goes there.
                if (shared && !here.pinned && here.groupId == null) { here.pinned = saved.pinned; here.groupId = group?.id }
                taken += here; placed += here
                continue
            }
            // Opened now, so a limit on unused tabs counts from today.
            val tab = BrowserTab(ids.incrementAndGet(), appContext)
            wire(tab)
            tab.prime(saved.url, saved.title)
            tab.groupId = group?.id
            tab.pinned = saved.pinned
            if (shared && saved.shareId != null && tabs.none { it.shareId == saved.shareId }) tab.shareId = saved.shareId
            tabs.add(tab)
            taken += tab; placed += tab
            opened++
        }
        groups.removeAll { g -> g in groupOf.values && tabs.none { it.groupId == g.id } }

        if (inFront && placed.isNotEmpty()) {
            arrange(placed.filter { it in tabs }, save = false)
            val front = placed.getOrNull(from.selected)?.takeIf { it in tabs } ?: placed.firstOrNull { it in tabs }
            if (front != null) {
                if (blankFront != null && blankFront.isBlank && blankFront in tabs && blankFront !== front) { tabs.remove(blankFront); blankFront.destroy() }
                currentIndex = tabs.indexOf(front).coerceAtLeast(0)
                current?.wake()
                prewarmNeighbours()
            }
        }
        tick(from.tabs.size)
        val known = older.mapTo(HashSet()) { it.url }
        val back = from.older.filter { known.add(it.url) }
        if (back.isNotEmpty()) { older.addAll(back.map { it.copy(used = System.currentTimeMillis()) }); onPersistOlder?.invoke(older.toList()) }
        persist()
        return opened
    }

    private var saveWaiting = false
    /** One write after a batch of changes from sync, however many there were. */
    private fun saveSoon() {
        if (saveWaiting) return
        saveWaiting = true
        android.os.Handler(android.os.Looper.getMainLooper()).post { saveWaiting = false; persist() }
    }

    /** Re-apply the global [WebPrefs] to every open tab, and the cookie policy. */
    fun reapplyPrefs() {
        runCatching { CookieManager.getInstance().setAcceptCookie(WebPrefs.acceptCookies) }
        tabs.forEach { it.applyPrefs() }
    }

    /** Clear the selected kinds of browsing data across the engine. */
    fun clearCookies() {
        TabPreviews.clear(appContext)
        runCatching { PrivateProfile.clearUserData() }
    }

    /** Cookies of the sites visited since [since], and of the pages open now. Every cookie if the engine can't do it by site. */
    fun clearCookiesSince(history: List<com.example.liquidsurf.data.HistoryEntry>, since: Long) {
        if (since <= 0L || !PrivateProfile.siteCookies) return clearCookies()
        val open = tabs.filter { !it.incognito }.map { it.url }
        runCatching { PrivateProfile.clearSites(com.example.liquidsurf.data.SiteCookies.hostsSince(history, since, open)) }
    }

    /** Keep the open pages' last look for the next launch. */
    fun savePreviews() {
        persist()
        tabs.forEach { it.keepTrail() }
        TabTrails.keepOnly(appContext, trailSpace, (tabs + listOfNotNull(lastClosed?.tab)).filter { !it.incognito && WebPrefs.saveHistory }.mapTo(HashSet()) { it.trailId })
        val open = tabs.filter { !it.incognito && it.url.isNotBlank() }.map { it.url to it.thumbnail } +
            (TabPreviews.START_KEY to TabPreviews.startShot)
        Thread { TabPreviews.save(appContext, open) }.start()
    }

    fun clearCache() {
        TabPreviews.clear(appContext)
        // One cache for all of them.
        tabs.filter { it.live }.forEach { runCatching { it.webView.clearCache(true) } }
    }

    private fun endPrivateSession() {
        if (tabs.none { it.incognito } && lastClosed?.tab?.incognito != true) PrivateProfile.end()
    }

    private fun persist() {
        endPrivateSession()
        val saved = tabs.filter { !it.incognito && it.url.isNotBlank() }
            .map { com.example.liquidsurf.data.SavedTab(it.url, it.title, it.groupId, it.pinned, it.shareId, it.leftGroup, it.used,
                it.trailId, it.cameFromHome, tabs.firstOrNull { o -> o.id == it.openerId && !o.incognito }?.trailId) }
        onPersistGroups?.invoke(groups.map { com.example.liquidsurf.data.SavedGroup(it.id, it.name, it.colorIndex, it.pinned, it.shareId, it.barOpen) })
        // With a private or blank tab in front, the normal page you were on last is the one to reopen.
        val savedTabs = tabs.filter { !it.incognito && it.url.isNotBlank() }
        current?.takeIf { it in savedTabs }?.let { lastSavedFront = it }
        val curIdx = savedTabs.indexOf(lastSavedFront).coerceAtLeast(0)
        onPersist?.invoke(saved, curIdx)
    }
}

/**
 * Turn whatever the user typed into either a URL or a web search (via the chosen engine).
 * A single token with a dot (and no spaces) is treated as a domain.
 */
fun normalizeToUrl(raw: String): String {
    val q = raw.trim()
    if (q.isEmpty()) return q
    // A search shortcut ("!w istanbul", "istanbul !w") goes straight to that site's search.
    if (!q.contains("://")) Bangs.match(q)?.let { return it.url }
    // "HTTPS://…" typed with capitals is still an address.
    val scheme = Regex("^(https?|about):", RegexOption.IGNORE_CASE).find(q)
    if (scheme != null) return scheme.value.lowercase() + q.substring(scheme.value.length)
    // Mail, phone and map links typed or pasted: kept as they are, for the app that handles them.
    if (Regex("^(mailto|tel|sms|geo):\\S+$", RegexOption.IGNORE_CASE).matches(q)) return q
    // Things on your own network rarely have certificates.
    if (Regex("""^(localhost|(\d{1,3}\.){3}\d{1,3}|\[[0-9a-fA-F:.]+])(:\d+)?(/\S*)?$""", RegexOption.IGNORE_CASE).matches(q)) return "http://$q"
    val looksLikeDomain = !q.contains(" ") && q.contains(".") &&
        !q.startsWith(".") && !q.endsWith(".") && !Regex("""^[\d.,]+$""").matches(q)
    return if (looksLikeDomain) {
        "https://$q"
    } else {
        val search = currentSearchEngine().query
        val words = Uri.encode(q)
        if (search.contains("%s")) search.replace("%s", words) else search + words
    }
}

/** A short, friendly label for the address bar: the host without the leading www. */
fun displayHost(url: String): String {
    if (url.isBlank()) return ""
    return runCatching {
        val host = Uri.parse(url).host ?: return url
        host.removePrefix("www.")
    }.getOrDefault(url)
}

/** Parse a CSS color (#rgb, #rrggbb or rgb()/rgba()) from an evaluateJavascript result. */
internal fun parseCssColor(raw: String?): Int? {
    if (raw.isNullOrBlank()) return null
    var s = raw.trim().trim('"').trim()
    if (s.isEmpty() || s == "null") return null
    return runCatching {
        when {
            s.startsWith("#") -> {
                s = s.substring(1)
                if (s.length == 3 || s.length == 4) s = s.map { "$it$it" }.joinToString("")
                if (s.length < 6) return null
                // "#rrggbb00": no colour at all.
                if (s.length == 8 && s.substring(6, 8).toInt(16) == 0) return null
                val r = s.substring(0, 2).toInt(16)
                val g = s.substring(2, 4).toInt(16)
                val b = s.substring(4, 6).toInt(16)
                0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
            }
            s.startsWith("rgb") -> {
                val nums = s.substringAfter('(').substringBefore(')')
                    .split(',').map { it.trim().toFloat() }
                if (nums.size < 3) return null
                // A transparent background ("rgba(0, 0, 0, 0)", what pages without a colour report) is no colour.
                if (nums.size >= 4 && nums[3] <= 0f) return null
                val r = nums[0].toInt().coerceIn(0, 255)
                val g = nums[1].toInt().coerceIn(0, 255)
                val b = nums[2].toInt().coerceIn(0, 255)
                0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
            }
            else -> null
        }
    }.getOrNull()
}

/** Heuristic: is there a live Google sign-in cookie? Used for the Settings account card. */
fun isGoogleSignedIn(): Boolean = runCatching {
    val cookie = CookieManager.getInstance().getCookie("https://www.google.com") ?: ""
    cookie.contains("SAPISID=") || cookie.contains("__Secure-1PSID") || cookie.contains("SSID=")
}.getOrDefault(false)

/** Rewrites the viewport meta so pinch-zoom works even where a site disabled it. */
private const val FORCE_ZOOM_JS = """
(function(){try{var m=document.querySelector('meta[name=viewport]');
if(!m){m=document.createElement('meta');m.name='viewport';document.head.appendChild(m);}
m.setAttribute('content','width=device-width, initial-scale=1, maximum-scale=10, user-scalable=yes');}catch(e){}})();
"""

/** A desktop Chrome user-agent for the "Request Desktop Site" option (see [DesktopMode]). */
private val DESKTOP_UA = DesktopMode.DESKTOP_UA

/**
 * A compact reader-view script: find the densest article container, then replace the
 * page with a clean, centered column that respects the system dark mode.
 */
private const val READER_JS = """
(function(){
  try {
    // Score candidates by the length of their *paragraph* text, so link-heavy
    // reference lists and navigation don't win over the actual article body.
    function paraText(el){
      var ps=el.querySelectorAll('p'); var n=0;
      for(var k=0;k<ps.length;k++){ n+=(ps[k].innerText||'').trim().length; }
      return n;
    }
    var nodes=document.querySelectorAll('article, main, [role=main], .mw-parser-output, #mw-content-text, .post, .article, .entry-content, .content, #content, section, div');
    var max=0;
    for(var i=0;i<nodes.length;i++){ var s=paraText(nodes[i]); if(s>max)max=s; }
    if(max<140){ var a=document.querySelector('article'); if(!a){return false;} }
    // Among the containers holding most of the prose, take the tightest one — it holds
    // the article but not the site header, footer or sidebar wrapped around it.
    var best=null, bestLen=1e9;
    for(var j=0;j<nodes.length;j++){
      var el=nodes[j]; var sc=paraText(el);
      if(sc>=max*0.9 && sc>140){
        var len=(el.textContent||'').length;
        if(len<bestLen){bestLen=len;best=el;}
      }
    }
    best=best||document.querySelector('article')||document.body;
    if(!best){return false;}
    var esc=function(s){return s.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');};
    var title=(document.querySelector('h1')||{}).innerText||document.title||'';
    var clone=best.cloneNode(true);
    var strip=clone.querySelectorAll('header, nav, footer, aside, script, style, form, .navbox, .vector-header, .mw-editsection');
    for(var s2=0;s2<strip.length;s2++){ strip[s2].remove(); }
    var html=clone.innerHTML;
    var dark=window.matchMedia&&window.matchMedia('(prefers-color-scheme: dark)').matches;
    var bg=dark?'#000':'#fff', fg=dark?'#e6e6e6':'#1a1a1a', muted=dark?'#9a9a9a':'#666';
    document.documentElement.style.background=bg;
    document.body.innerHTML=
      '<div id="ls-reader" style="max-width:40rem;margin:0 auto;padding:28px 20px 80px;'
      +'font:17px/1.65 -apple-system,system-ui,sans-serif;color:'+fg+';background:'+bg+';">'
      +'<h1 style="font:700 28px/1.25 -apple-system,system-ui,sans-serif;margin:0 0 6px;">'+esc(title)+'</h1>'
      +'<div style="color:'+muted+';font-size:13px;margin-bottom:22px;">'+location.host+'</div>'
      +'<div class="ls-body">'+html+'</div></div>';
    document.body.style.background=bg;
    var imgs=document.querySelectorAll('#ls-reader img');
    for(var j=0;j<imgs.length;j++){imgs[j].style.maxWidth='100%';imgs[j].style.height='auto';imgs[j].style.borderRadius='10px';}
    return true;
  } catch(e){ return false; }
})();
"""


/** Hand a non-web link (mailto:, tel:, intent://, market:, …) to whichever app handles it. */
private fun openExternally(context: Context, url: String): Boolean =
    runCatching {
        val intent = if (url.startsWith("intent:")) android.content.Intent.parseUri(url, android.content.Intent.URI_INTENT_SCHEME)
        else android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))
        intent.addCategory(android.content.Intent.CATEGORY_BROWSABLE)
        intent.component = null
        intent.selector = null
        // Only our own flags: a page's could hand out access to LiquidSurf's files.
        intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
        context.startActivity(intent)
    }.isSuccess

/** The web page an "intent:" link names for phones without its app; null when there is none. */
internal fun intentFallback(url: String): String? = if (!url.startsWith("intent:")) null else runCatching {
    android.content.Intent.parseUri(url, android.content.Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url")
}.getOrNull()?.takeIf { isWebUrl(it) }

/** The average colour of a picture's last row (9 samples across), opaque; 0 for an empty picture. */
internal fun edgeColour(bmp: Bitmap): Int = runCatching {
    if (bmp.width <= 0 || bmp.height <= 0) return 0
    val y = bmp.height - 1
    var r = 0; var g = 0; var b = 0
    for (i in 0 until 9) {
        val c = bmp.getPixel(((bmp.width - 1) * i) / 8, y)
        r += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF
    }
    (0xFF shl 24) or ((r / 9) shl 16) or ((g / 9) shl 8) or (b / 9)
}.getOrDefault(0)

/** What a long press landed on: a web link, a picture, and the link's own words. */
internal data class LongPress(val link: String?, val image: String?, val text: String?)

/**
 * Reads a long press from the engine's hit test ([type], [extra]) and what the page said about the node
 * ([url], [src], [title]). Only web links count as links; null when it is neither a link nor a picture.
 */
internal fun longPressTarget(type: Int, extra: String?, url: String?, src: String?, title: String?): LongPress? {
    val picture = type == WebView.HitTestResult.IMAGE_TYPE || type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
    if (type != WebView.HitTestResult.SRC_ANCHOR_TYPE && !picture) return null
    val link = url?.takeIf { isWebUrl(it) } ?: extra?.takeIf { type == WebView.HitTestResult.SRC_ANCHOR_TYPE && isWebUrl(it) }
    val image = if (picture) src?.takeIf { it.isNotBlank() } ?: extra else null
    if (link == null && image == null) return null
    return LongPress(link, image, title?.trim()?.takeIf { it.isNotEmpty() })
}

/** A sign-in waiting to be saved; [update] when the site and user name are saved already with another password. */
/**
 * A sign-in field's box as the page reported it: in CSS pixels of the visible viewport (pinch zoom applied),
 * and the page's pixels-per-CSS-pixel ratio [d] (see `fieldInWindow` for the screen position).
 */
data class FieldRect(val x: Float, val y: Float, val w: Float, val h: Float, val d: Float) {
    companion object {
        /** Null for anything that isn't a sensible box (missing, not numbers, empty, absurdly large). */
        fun of(o: org.json.JSONObject?): FieldRect? {
            o ?: return null
            val v = listOf("x", "y", "w", "h", "d").map { o.optDouble(it, Double.NaN).toFloat() }
            if (v.any { !it.isFinite() } || v[2] <= 0f || v[3] <= 0f || v.any { kotlin.math.abs(it) > 1_000_000f }) return null
            return FieldRect(v[0], v[1], v[2], v[3], v[4])
        }
    }
}

class PasswordOffer(val host: String, val url: String, val username: String, val password: String, val update: Boolean)

/**
 * Runs in every page: reports a password that was just submitted, says when a sign-in form is on screen,
 * and fills one in, the way a person typing would, so sites that watch the keys still notice. It talks over
 * the `LSPass` message channel; logins come back only as answers to this document, and the fill functions
 * live inside this closure (nothing on `window` to call or replace).
 */
private const val PASSWORD_JS = """
(function(){try{
 var bridge=window.LSPass;
 if(window.__lsPw||!bridge||!bridge.postMessage)return;window.__lsPw=1;
 function post(o){try{bridge.postMessage(JSON.stringify(o))}catch(e){}}
 function vis(e){var r=e.getBoundingClientRect(),s=getComputedStyle(e);return r.width>0&&r.height>0&&s.visibility!=='hidden'&&s.display!=='none'}
 function pws(){return [].slice.call(document.querySelectorAll('input[type=password]')).filter(vis)}
 function userField(p){
  var scope=p.form||document;
  var all=[].slice.call(scope.querySelectorAll('input')).filter(function(i){return i!==p&&vis(i)&&/^(text|email|tel|)${'$'}/i.test(i.type||'')});
  var before=all.filter(function(i){return i.compareDocumentPosition(p)&Node.DOCUMENT_POSITION_FOLLOWING});
  return before.length?before[before.length-1]:(all[0]||null)}
 function send(){var ps=pws();for(var i=0;i<ps.length;i++){if(ps[i].value){var u=userField(ps[i]);post({t:'captured',u:u?u.value:'',p:ps[i].value});return}}}
 document.addEventListener('submit',send,true);
 document.addEventListener('keydown',function(e){if(e.key==='Enter'&&e.target&&e.target.type==='password')send()},true);
 document.addEventListener('click',function(e){
  var t=e.target&&e.target.closest&&e.target.closest('button,input[type=submit],[role=button]');
  if(t&&(t.type==='submit'||/sign|log ?in|continue|next|submit|giri|anmeld|iniciar|entrar|connexion/i.test(t.textContent||t.value||''))&&pws().some(function(p){return p.value}))send()},true);
 function set(el,v){var d=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value');d.set.call(el,v);
  el.dispatchEvent(new Event('input',{bubbles:true}));el.dispatchEvent(new Event('change',{bubbles:true}))}
 function fill(u,p){var ps=pws();if(!ps.length)return;var f=ps[0],ui=userField(f);if(u&&ui)set(ui,u);set(f,p)}
 function auto(u,p){var f=pws().filter(function(e){return e.autocomplete!=='new-password'})[0];if(!f||f.value)return;
  var ui=userField(f);if(ui&&ui.value&&ui.value!==u)return;if(ui&&u)set(ui,u);set(f,p)}
 function suggest(p){pws().forEach(function(e){set(e,p)})}
 bridge.onmessage=function(e){var m;try{m=JSON.parse(e.data)}catch(x){return}
  if(m.t==='auto')auto(m.u,m.p);else if(m.t==='fill')fill(m.u,m.p);else if(m.t==='suggest')suggest(m.p)};
 var seen=false;function look(){if(!seen&&pws().length){seen=true;post({t:'form'})}}
 look();new MutationObserver(look).observe(document.documentElement,{childList:true,subtree:true});
 // A form for a new account: a field asking for a new password, a second password field to confirm it, or one named so.
 function signup(t){var f=t.form||document,ps=[].slice.call(f.querySelectorAll('input[type=password]'));
  if(ps.length>=2)return true;
  return ps.some(function(e){return e.autocomplete==='new-password'||/confirm|repeat|retype|again|verify|new.?pass/i.test((e.name||'')+' '+(e.id||'')+' '+(e.placeholder||'')+' '+(e.getAttribute('aria-label')||''))})}
 function typed(t){var pw=t.type==='password',u=pw?userField(t):t;return {v:u&&u.value?String(u.value).slice(0,300):'',p:pw,s:signup(t)}}
 function login(t){return t&&t.tagName==='INPUT'&&(t.type==='password'||/user|email|login/i.test((t.autocomplete||'')+(t.name||'')+(t.id||'')+(t.type||'')))}
 // The field's box as seen on screen (visual viewport, pinch zoom included), in CSS px, with the pixel ratio.
 function box(el){var b=el.getBoundingClientRect(),v=window.visualViewport,s=v?v.scale:1,ox=v?v.offsetLeft:0,oy=v?v.offsetTop:0;
  return {x:(b.left-ox)*s,y:(b.top-oy)*s,w:b.width*s,h:b.height*s,d:window.devicePixelRatio||1}}
 var active=null,pending=false;
 function follow(){if(active&&!pending){pending=true;requestAnimationFrame(function(){pending=false;if(active){var i=typed(active);post({t:'move',r:box(active),v:i.v,p:i.p,s:i.s})}})}}
 document.addEventListener('focusin',function(e){var t=e.target;if(login(t)){active=t;var i=typed(t);post({t:'focus',r:box(t),v:i.v,p:i.p,s:i.s})}},true);
 document.addEventListener('input',function(e){if(e.target===active)follow()},true);
 document.addEventListener('focusout',function(e){if(e.target!==active)return;
  setTimeout(function(){if(!login(document.activeElement)){active=null;post({t:'blur'})}},150)},true);
 window.addEventListener('scroll',follow,true);window.addEventListener('resize',follow);
 if(window.visualViewport){visualViewport.addEventListener('resize',follow);visualViewport.addEventListener('scroll',follow)}
}catch(e){}})();
"""

/** What decides whether a tab is old enough for "Close Tabs Older Than a Week". */
data class StaleInfo(val used: Long, val front: Boolean, val pinned: Boolean, val private: Boolean)

/** The items of [items] last used more than [days] days before [now] (a used time of 0 = unknown, kept). */
fun <T> staleOf(items: List<T>, now: Long, days: Int, info: (T) -> StaleInfo): List<T> {
    val cutoff = now - days * 24L * 60 * 60 * 1000
    return items.filter { val i = info(it); !i.front && !i.pinned && !i.private && i.used in 1 until cutoff }
}

/**
 * Ads and trackers blocked on one site in one tab: counted per site, starting again when the tab moves to another
 * site. Safe to count from the engine's request threads.
 */
class BlockedCounter {
    private var host: String? = null
    private var n = 0

    @Synchronized fun count(onHost: String?) {
        val h = onHost?.lowercase()?.removePrefix("www.")
        if (h != host) { host = h; n = 0 }
        n++
    }

    /** How many were blocked on [onHost] (0 if the count is for another site). */
    @Synchronized fun on(onHost: String?): Int = if (onHost?.lowercase()?.removePrefix("www.") == host) n else 0
}

/**
 * Room for the floating bar below a page's last line: a blank element at the end of the body, in the flow after the
 * real last line. (A spacer after the html box is not enough: pages that make html and body one screen tall and let
 * the content overflow, as Wikipedia's mobile pages do, would put it in the middle of the content.) Pages whose own
 * box scrolls get the same room at the end of that box. Checked again after the page settles; nothing changes while
 * the bar folds, so the page never reflows during the animation.
 */
internal fun insetScript(px: Int): String =
    "(function(){try{var d=document,s=d.getElementById('ls-inset');if(!s){s=d.createElement('style');s.id='ls-inset';" +
        "(d.head||d.documentElement).appendChild(s);}" +
        "s.textContent='ls-inset{display:block!important;flex:none!important;height:${px}px!important;margin:0!important;padding:0!important;border:0!important;pointer-events:none!important;visibility:hidden!important;grid-column:1/-1}" +
        "[data-ls-inset]::after{content:\"\";display:block;flex:none;height:${px}px;pointer-events:none}';" +
        // The spacer goes where the content really ends: down from the body, into the child whose content reaches the
        // page's end, while the box it is in ends sooner (a one-screen-tall wrapper the content overflows).
        "function bot(c){var r=c.getBoundingClientRect();return r.top+scrollY+Math.max(r.height,c.scrollHeight);}" +
        "function mark(){var b=d.body;if(!b)return;var e=d.querySelector('ls-inset');" +
        "if(!e){e=d.createElement('ls-inset');e.setAttribute('aria-hidden','true');}if(e.parentNode)e.parentNode.removeChild(e);" +
        "var end=(d.scrollingElement||d.documentElement).scrollHeight,n=b;" +
        "for(var k=0;k<30;k++){var nr=n.getBoundingClientRect();if(nr.bottom+scrollY>=end-2)break;var o=getComputedStyle(n).overflowY;if(n!==b&&(o=='auto'||o=='scroll'||o=='hidden'))break;" +
        "var pick=null,pb=0;for(var j=0;j<n.children.length;j++){var c=n.children[j];var p=getComputedStyle(c).position;if(p=='fixed'||p=='sticky')continue;var cb=bot(c);if(cb>pb){pb=cb;pick=c;}}" +
        "if(!pick||pb<end-2)break;n=pick;}" +
        "n.appendChild(e);" +
        "var r=d.scrollingElement||d.documentElement;var best=null;if(r.scrollHeight<=r.clientHeight+2){var area=0,all=b.querySelectorAll('*');" +
        "for(var i=0;i<all.length&&i<4000;i++){var c=all[i];var o=getComputedStyle(c).overflowY;" +
        "if((o=='auto'||o=='scroll')&&c.scrollHeight>c.clientHeight+2&&c.clientHeight>innerHeight*0.6){var a=c.clientWidth*c.clientHeight;if(a>area){area=a;best=c;}}}}" +
        "var old=d.querySelector('[data-ls-inset]');if(old&&old!==best)old.removeAttribute('data-ls-inset');" +
        "if(best)best.setAttribute('data-ls-inset','');}" +
        "mark();if(!window.__lsInset){window.__lsInset=1;setTimeout(mark,1200);setTimeout(mark,4000);addEventListener('load',mark);}" +
        "}catch(e){}})();"
