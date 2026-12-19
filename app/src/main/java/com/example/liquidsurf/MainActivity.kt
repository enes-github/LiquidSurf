package com.example.liquidsurf

import com.example.liquidsurf.web.PipSpec

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.liquidsurf.web.WebHostBridge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.toArgb
import com.example.liquidsurf.data.BrowserStore
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.BrowserScreen
import com.example.liquidsurf.ui.theme.AccentPalette
import com.example.liquidsurf.ui.theme.LiquidSurfTheme
import com.example.liquidsurf.web.BrowserModel

class MainActivity : ComponentActivity() {
    companion object {
        /** True once this process has shown the browser: only a truly fresh start clears on-exit data. */
        private var running = false
        const val ACTION_NEW_TAB = "com.example.liquidsurf.NEW_TAB"
        const val ACTION_NEW_PRIVATE = "com.example.liquidsurf.NEW_PRIVATE_TAB"
        const val ACTION_SEARCH = "com.example.liquidsurf.SEARCH"
        const val ACTION_VOICE = "com.example.liquidsurf.VOICE_SEARCH"
    }
    private lateinit var store: BrowserStore
    // A launcher shortcut / widget request (new tab, private tab, search) to carry out once the UI is up.
    private val pendingAction = androidx.compose.runtime.mutableStateOf<String?>(null)
    // A URL to open, from a VIEW intent (home-screen shortcut, "open with…", default browser).
    private val pendingUrl = androidx.compose.runtime.mutableStateOf<String?>(null)

    private fun urlFrom(intent: Intent?): String? {
        // "Share → LiquidSurf": open the link in the shared text, or search for the text itself.
        if (intent?.action == Intent.ACTION_SEND) {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            if (shared.isEmpty()) return null
            return Regex("https?://[^ \\t\\r\\n]+").find(shared)?.value ?: com.example.liquidsurf.web.normalizeToUrl(shared.take(500))
        }
        val u = intent?.dataString ?: intent?.getStringExtra("open_url")
        return if (u != null && (u.startsWith("http://", true) || u.startsWith("https://", true))) u else null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        urlFrom(intent)?.let { pendingUrl.value = it }
        actionFrom(intent)?.let { pendingAction.value = it }
    }

    private fun actionFrom(intent: Intent?): String? = intent?.action?.takeIf { it == ACTION_NEW_TAB || it == ACTION_NEW_PRIVATE || it == ACTION_SEARCH || it == ACTION_VOICE }

    // Leaving the app while a video plays (fullscreen or not): it carries on in a floating picture-in-picture
    // window showing the video alone. Android enters it by itself on the home gesture (auto-enter, kept up to date
    // in pipParams); this covers the other ways out. Switched off for the app in system settings: noted for later.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val spec = WebHostBridge.pip.value ?: if (WebHostBridge.videoFullscreen) PipSpec(0, 16, 9, true, 0, 0, 0, 0) else null
        if (spec == null || isInPictureInPictureMode) return
        if (!pipAllowed()) { notePipOff(); return }
        WebHostBridge.pipEnter?.invoke()
        runCatching { enterPictureInPictureMode(pipParams(spec)) }
    }

    /** Whether the system lets this app use picture-in-picture (users can switch it off per app). */
    fun pipAllowed(): Boolean = com.example.liquidsurf.web.Pip.allowed(this)

    private fun notePipOff() {
        val prefs = getSharedPreferences("liquidsurf", MODE_PRIVATE)
        if (com.example.liquidsurf.web.Pip.noticeDue(true, false, prefs.getBoolean("pipNoticeShown", false))) prefs.edit().putBoolean("pipNoticePending", true).apply()
    }

    private var lastPip: PipSpec? = null

    /** The window's shape, where it grows from, its buttons and auto-enter, for [spec]. */
    private fun pipParams(spec: PipSpec): android.app.PictureInPictureParams {
        fun action(name: String, icon: Int, label: String, code: Int) = android.app.RemoteAction(
            android.graphics.drawable.Icon.createWithResource(this, icon), label, label,
            android.app.PendingIntent.getBroadcast(this, code, Intent(PIP_ACTION).setPackage(packageName).putExtra("a", name),
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT),
        )
        val b = android.app.PictureInPictureParams.Builder()
            .setAspectRatio(android.util.Rational(spec.aspectW, spec.aspectH))
            .setActions(listOf(
                action("back", android.R.drawable.ic_media_rew, getString(R.string.pip_back), 31),
                action("toggle", if (spec.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    getString(if (spec.playing) R.string.media_pause else R.string.media_play), 32),
                action("forward", android.R.drawable.ic_media_ff, getString(R.string.pip_forward), 33),
            ))
            .setAutoEnterEnabled(spec.playing && pipAllowed())
            .setSeamlessResizeEnabled(true)
        if (spec.rectRight > spec.rectLeft && spec.rectBottom > spec.rectTop) b.setSourceRectHint(android.graphics.Rect(spec.rectLeft, spec.rectTop, spec.rectRight, spec.rectBottom))
        return b.build()
    }

    /** Keeps Android's picture-in-picture settings in step with the page's video (only real changes are sent). */
    fun updatePip(spec: PipSpec?) {
        if (spec == null) {
            if (lastPip != null) { lastPip = null; runCatching { setPictureInPictureParams(android.app.PictureInPictureParams.Builder().setAutoEnterEnabled(false).build()) } }
            return
        }
        val next = com.example.liquidsurf.web.Pip.update(lastPip, spec) ?: return
        lastPip = next
        runCatching { setPictureInPictureParams(pipParams(next)) }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (isInPictureInPictureMode) {
            if (!WebHostBridge.inPip.value) WebHostBridge.pipEnter?.invoke()
            WebHostBridge.inPip.value = true
        } else {
            // Closed (the activity is no longer visible) or expanded back to the app.
            val closed = !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
            WebHostBridge.inPip.value = false
            WebHostBridge.pipExit?.invoke(closed)
        }
    }

    private val pipReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            intent?.getStringExtra("a")?.let { WebHostBridge.pipAction?.invoke(it) }
        }
    }

    override fun onStop() {
        super.onStop()
        WebHostBridge.savePreviews?.invoke()
        com.example.liquidsurf.data.PrivacyStats.save()
        com.example.liquidsurf.web.PrivateLock.unlocked = false      // private tabs lock again when you leave
    }

    // Music or a video is playing as you leave: a foreground service keeps it alive (and gives a Pause button).
    override fun onPause() {
        super.onPause()
        val am = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        // A page set to keep playing counts even between two sounds (it is told it is still on screen).
        val keep = WebHostBridge.keepPlayingTitle?.invoke()
        // (In picture-in-picture too: the session gives the window and the lock screen what is playing.)
        if (am.isMusicActive || keep != null) {
            com.example.liquidsurf.web.MediaKeepAliveService.start(this, keep)
        }
    }

    override fun onResume() {
        super.onResume()
        com.example.liquidsurf.web.MediaKeepAliveService.stop(this)
        com.example.liquidsurf.ui.Motion.refresh(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.content.ContextCompat.registerReceiver(this, pipReceiver, android.content.IntentFilter(PIP_ACTION), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        com.example.liquidsurf.data.CrashLog.install(this)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val lm = applicationContext.getSystemService(android.app.LocaleManager::class.java)
            com.example.liquidsurf.ui.Languages.systemLanguage = { lm?.systemLocales?.takeIf { !it.isEmpty }?.get(0)?.language }
        }
        com.example.liquidsurf.data.Downloader.init(this)
        com.example.liquidsurf.ui.Motion.refresh(this)        // the system "Remove animations" switch
        com.example.liquidsurf.ui.FrameStats.install(this)      // debug builds only: frame timings in logcat
        // Keep the system splash (icon on cream) up until our launch screen has drawn: no empty frame between them.
        if (savedInstanceState == null) {
            val decor = window.decorView
            decor.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!com.example.liquidsurf.ui.Startup.overlayDrawn) return false
                    decor.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            })
        }
        store = BrowserStore(applicationContext)
        if (savedInstanceState == null && !running) {
            com.example.liquidsurf.web.PrivateProfile.deleteLeftovers()
            val main = getSharedPreferences("liquidsurf", MODE_PRIVATE)
            main.getStringSet("profiles_gone", null)?.let { com.example.liquidsurf.web.PrivateProfile.deleteUserProfiles(it); main.edit().remove("profiles_gone").apply() }
        }
        // Swiping the app away skips onDestroy, so "Clear Data on Exit" is also done on the next fresh start.
        if (savedInstanceState == null && !running && store.settings.clearOnExit) clearBrowsingData()
        running = true
        com.example.liquidsurf.data.UpdateAlerts.init(this)
        com.example.liquidsurf.data.PageWatch.load(this)
        com.example.liquidsurf.data.PrivacyStats.init(this)
        com.example.liquidsurf.web.Extensions.init(this)
        com.example.liquidsurf.data.PageWatch.schedule(this)
        com.example.liquidsurf.data.Usage.init(
            application,
            isEnabled = { getSharedPreferences("liquidsurf", MODE_PRIVATE).getBoolean("usageData", true) },
            isSignedIn = { store.sync.signedIn },
            dailyExtras = {
                val engine = com.example.liquidsurf.web.currentSearchEngine().name.lowercase()
                val browser = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://example.org"))
                val preferred = packageManager.resolveActivity(browser, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
                listOfNotNull(
                    "engine." + (if (engine == "custom") "other" else engine),
                    if (preferred == packageName) "default.yes" else "default.no",
                    if (store.settings.adBlock) "f.adblock" else null,
                )
            },
        )
        // Refresh the ad / tracker lists in the background once a week.
        val st = store.settings
        if (st.adBlock && st.blocklistUpdates && System.currentTimeMillis() - st.blocklistUpdated > 7L * 24 * 3600 * 1000) {
            Thread {
                if (com.example.liquidsurf.web.AdBlock.update(applicationContext) > 0) {
                    android.os.Handler(mainLooper).post { st.updateBlocklistUpdated(System.currentTimeMillis()) }
                }
            }.start()
        }
        WebView.setWebContentsDebuggingEnabled(store.settings.devTools)
        // Only a new request: a rebuilt screen, or reopening from Recents, still carries the old intent.
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            pendingUrl.value = urlFrom(intent)
            pendingAction.value = actionFrom(intent)
        }

        // Fingerprint / screen-lock check for the private-tab lock (framework BiometricPrompt: no extra library).
        WebHostBridge.authenticate = { result ->
            runCatching {
                val bm = getSystemService(android.hardware.biometrics.BiometricManager::class.java)
                val flags = android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                if (bm.canAuthenticate(flags) != android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS) {
                    result(true)                      // nothing to authenticate with: can't lock
                } else {
                    android.hardware.biometrics.BiometricPrompt.Builder(this)
                        .setTitle(WebHostBridge.authTitle ?: "Unlock private tabs")
                        .setAllowedAuthenticators(flags)
                        .build()
                        .authenticate(
                            android.os.CancellationSignal(), mainExecutor,
                            object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(r: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?) { result(true) }
                                override fun onAuthenticationError(code: Int, msg: CharSequence?) { result(false) }
                            },
                        )
                }
            }.onFailure { result(false) }
        }

        // Let download-complete notifications show on Android 13+.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val launcher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // ---- WebView engine host hooks: file uploads, fullscreen video, runtime permissions ----
        var pendingFiles: ValueCallback<Array<Uri>>? = null
        val fileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val cb = pendingFiles; pendingFiles = null
            cb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res.resultCode, res.data))
        }
        WebHostBridge.fileChooser = { callback, params ->
            pendingFiles?.onReceiveValue(null)   // cancel any previous
            pendingFiles = callback
            runCatching { fileLauncher.launch(params.createIntent()); true }
                .getOrElse { pendingFiles = null; false }
        }

        var pendingPerm: ((Boolean) -> Unit)? = null
        val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val cb = pendingPerm; pendingPerm = null
            cb?.invoke(grants.isNotEmpty() && grants.all { it.value })
        }
        WebHostBridge.requestPermissions = { perms, result ->
            val missing = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            if (missing.isEmpty()) result(true)
            else { pendingPerm = result; permLauncher.launch(missing.toTypedArray()) }
        }

        var customView: View? = null
        var customCb: WebChromeClient.CustomViewCallback? = null
        val decor = window.decorView as ViewGroup
        WebHostBridge.enterFullscreen = { view, onExit ->
            customView?.let { decor.removeView(it) }
            customView = view; customCb = onExit
            WebHostBridge.videoFullscreen = true
            decor.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            WindowInsetsControllerCompat(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        WebHostBridge.exitFullscreen = {
            customView?.let { decor.removeView(it) }
            customView = null
            WebHostBridge.videoFullscreen = false
            runCatching { customCb?.onCustomViewHidden() }; customCb = null
            WindowInsetsControllerCompat(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
        }

        com.example.liquidsurf.data.Backgrounds.load(this)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val store = store
            val settings = store.settings

            val dark = when (settings.themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            // The app's Light / Dark / System choice applies to the whole app as Android sees it, pages included.
            androidx.compose.runtime.LaunchedEffect(settings.themeMode) {
                context.getSystemService(android.app.UiModeManager::class.java)?.setApplicationNightMode(
                    when (settings.themeMode) {
                        1 -> android.app.UiModeManager.MODE_NIGHT_NO
                        2 -> android.app.UiModeManager.MODE_NIGHT_YES
                        else -> android.app.UiModeManager.MODE_NIGHT_AUTO
                    },
                )
            }
            val accent = AccentPalette[settings.accentIndex.coerceIn(0, AccentPalette.lastIndex)].second
            androidx.compose.runtime.SideEffect { com.example.liquidsurf.data.Downloader.updateAccent(accent.toArgb()) }

            CompositionLocalProvider(
                LocalStore provides store,
                com.example.liquidsurf.ui.LocalLang provides com.example.liquidsurf.ui.Languages.effective(settings.appLanguage),
            ) {
                com.example.liquidsurf.ui.theme.GlassTuning.level = settings.glassClarity
                LiquidSurfTheme(
                    darkTheme = dark,
                    accent = accent,
                    glassRefraction = settings.glassRefraction,
                ) {
                    com.example.liquidsurf.ui.ConfirmHost()     // "Are you sure?" before anything that loses data
                    val model = remember {
                        // Mirror stored prefs onto the live engine before any tab is built.
                        com.example.liquidsurf.web.syncWebPrefs(settings)
                        // With "restore tabs" off, a signed-in browser still brings back pinned and grouped
                        // tabs: they are shared, and not restoring them would delete them everywhere.
                        val (restored, index) =
                            if (settings.restoreTabs) store.session.load()
                            else (if (store.sync.enabled) store.session.load().first.filter { it.pinned || it.groupId != null } else emptyList()) to 0
                        BrowserModel(
                            appContext = context,
                            restored = restored,
                            restoredIndex = index,
                            restoredGroups = store.session.loadGroups(),
                            onBounce = { store.library.forgetRedirect(it) },
                            onPersistGroups = { store.session.saveGroups(it) },
                            onHistory = { url, title -> store.library.addHistory(url, title) },
                            onPersist = { tabs, i -> store.session.save(tabs, i) },
                            olderAfterDays = store.settings.oldTabsDays,
                            setAside = store.session.loadOlder(),
                            onPersistOlder = { store.session.saveOlder(it) },
                        ).also { store.backup.tabs = it.forBackup }
                    }
                    // The screen is rebuilt when the profile changes: let go of the old tabs' web views.
                    androidx.compose.runtime.DisposableEffect(model) { onDispose { model.tabs.toList().forEach { it.destroy() } } }
                    // Open a URL handed in by a VIEW intent (shortcut / default browser) as a new tab.
                    androidx.compose.runtime.LaunchedEffect(pendingUrl.value) {
                        pendingUrl.value?.let { u ->
                            model.switcherOpen = false      // a link from outside shows its page, not the tab grid
                            WebHostBridge.uncover?.invoke() // nor Settings or another screen over it
                            // A user script or extension package from another app: only the install card, no tab
                            // (one opened just for it would be left empty behind the card).
                            if (com.example.liquidsurf.web.UserScripts.isScriptUrl(u) || com.example.liquidsurf.web.ExtLinks.isPackageUrl(u)) {
                                WebHostBridge.offerInstall?.invoke(u) ?: run { WebHostBridge.pendingInstall = u }
                            } else model.openFromOutside(u)
                            pendingUrl.value = null
                        }
                    }
                    // A launcher shortcut or the home-screen widget asked for something.
                    androidx.compose.runtime.LaunchedEffect(pendingAction.value) {
                        if (pendingAction.value != null) WebHostBridge.uncover?.invoke()
                        when (pendingAction.value) {
                            ACTION_NEW_TAB -> model.newTab(select = true)
                            ACTION_NEW_PRIVATE -> model.newTab(select = true, incognito = true)
                            ACTION_SEARCH -> { model.newTab(select = true); WebHostBridge.openOmniRequest.value = true }
                            ACTION_VOICE -> { model.newTab(select = true); WebHostBridge.voiceRequest = true; WebHostBridge.openOmniRequest.value = true }
                        }
                        pendingAction.value = null
                    }
                    // Android's picture-in-picture settings follow the page's video.
                    androidx.compose.runtime.LaunchedEffect(Unit) { androidx.compose.runtime.snapshotFlow { WebHostBridge.pip.value }.collect { updatePip(it) } }
                    // The pause button on the media notification.
                    androidx.compose.runtime.DisposableEffect(model) {
                        WebHostBridge.savePreviews = {
                            model.current?.let { if (!it.isBlank && it.thumbnail == null) it.capture() }
                            model.savePreviews()
                        }
                        WebHostBridge.pauseMedia = {
                            model.tabs.filter { it.live }.forEach { t ->
                                t.webView.post { t.webView.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){try{m.pause()}catch(e){}})", null) }
                            }
                        }
                        WebHostBridge.resumeMedia = {
                            model.tabs.filter { it.keepPlaying || it === model.current }.forEach { t ->
                                t.webView.post { t.webView.evaluateJavascript(com.example.liquidsurf.web.MediaControls.TOGGLE_PLAY, null) }
                            }
                        }
                        WebHostBridge.keepPlayingTitle = { model.tabs.firstOrNull { it.keepPlaying }?.let { if (it.incognito) getString(R.string.media_private) else it.title.ifBlank { it.url } } }
                        WebHostBridge.mediaAction = { action, seek ->
                            (model.tabs.firstOrNull { it.keepPlaying } ?: model.current)?.let { t ->
                                t.webView.post { t.webView.evaluateJavascript(com.example.liquidsurf.web.MediaInfos.actionJs(action, seek), null) }
                            }
                        }
                        onDispose { WebHostBridge.mediaAction = null; WebHostBridge.pauseMedia = null; WebHostBridge.resumeMedia = null; WebHostBridge.keepPlayingTitle = null }
                    }
                    // Private tabs: keep them out of screenshots and the recent-apps preview.
                    val secure = settings.privateSecure &&
                        (model.current?.incognito == true || (model.switcherOpen && model.tabs.any { it.incognito }))
                    androidx.compose.runtime.SideEffect {
                        if (secure) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    }
                    var splashDone by remember { androidx.compose.runtime.mutableStateOf(savedInstanceState != null) }
                    if (savedInstanceState != null) com.example.liquidsurf.ui.Startup.splashGone = true
                    Box(Modifier.fillMaxSize()) {
                        BrowserScreen(model)
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            androidx.compose.runtime.withFrameNanos { }
                            com.example.liquidsurf.ui.Startup.browserReady = true
                        }
                        if (!splashDone) com.example.liquidsurf.ui.LaunchOverlay { splashDone = true }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipReceiver) }
        if (isFinishing) {
            WebHostBridge.fileChooser = null
            WebHostBridge.enterFullscreen = null
            WebHostBridge.exitFullscreen = null
            WebHostBridge.requestPermissions = null
        }
        if (isFinishing) com.example.liquidsurf.web.CookieUtil.clearMarkedSites()
        // "Clear Data on Exit": only when the app is actually finishing, not on rotation.
        if (isFinishing && store.settings.clearOnExit) clearBrowsingData()
        if (isFinishing) running = false
        super.onDestroy()
    }

    private fun clearBrowsingData() {
        runCatching {
            store.sync.keepOnAccount(store.library.history.toList())    // only this phone's copy goes
            store.library.clearHistory()
            store.session.save(emptyList(), 0)
            com.example.liquidsurf.web.TabPreviews.clear(applicationContext)
            com.example.liquidsurf.web.TabTrails.clear(applicationContext)
            com.example.liquidsurf.web.PrivateProfile.clearUserData()
        }
    }
}

private const val PIP_ACTION = "com.example.liquidsurf.PIP_ACTION"
