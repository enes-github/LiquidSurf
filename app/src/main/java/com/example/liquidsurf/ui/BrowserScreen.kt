package com.example.liquidsurf.ui

import androidx.compose.ui.graphics.luminance
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.liquidsurf.data.LocalStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import android.os.SystemClock
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.Dp
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.GlassStyle
import com.example.liquidsurf.ui.glass.glassSource
import com.example.liquidsurf.ui.glass.glassSourceLive
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.glass.rememberGlassBackdrop
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.chromeGlass
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.displayHost
import androidx.lifecycle.repeatOnLifecycle

@Composable
fun BrowserScreen(model: BrowserModel) {
    val syncManager = LocalStore.current.sync
    val sync = rememberSyncController(syncManager)
    model.keepShared = syncManager.enabled
    // The live line: what another device sends arrives at once, also while the browser is in the
    // background (for as long as Android keeps it running).
    LaunchedEffect(syncManager.enabled) {
        while (syncManager.enabled) {
            syncManager.listen { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { sync.syncSoon() } }
            kotlinx.coroutines.delay(5_000)
        }
    }
    LaunchedEffect(sync) { sync.followPasswords() }
    // Backups: what is on the account when someone signs in, then about daily while the browser is on screen.
    val backup = LocalStore.current.backup
    // A restore the app was closed in the middle of is finished first.
    LaunchedEffect(backup) { backup.resume() }
    LaunchedEffect(syncManager.enabled, syncManager.account) { if (syncManager.enabled) backup.onSignedIn() else backup.signedOut() }
    val backupOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(syncManager.enabled, backupOwner) {
        if (!syncManager.enabled) return@LaunchedEffect
        backupOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) { kotlinx.coroutines.delay(60_000); backup.tick() }
        }
    }
    // While the browser is on screen: sync on return and then every half minute.
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(syncManager.enabled, owner) {
        if (!syncManager.enabled) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            try {
                while (true) {
                    kotlinx.coroutines.delay(800)
                    sync.syncNow()
                    kotlinx.coroutines.delay(30_000)
                }
            } finally {
                // Leaving the app: say where you were, so another device can carry on at once.
                sync.syncNow()
            }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalSync provides sync) {
        BrowserScreenContent(model)
    }
}

@Composable
internal fun BrowserScreenContent(model: BrowserModel) {
    val c = AppTheme.colors
    val backdrop = rememberGlassBackdrop()
    val tabBackdrop = rememberGlassBackdrop()

    var omniOpen by remember { mutableStateOf(false) }
    // "Search" from the launcher shortcut or the home-screen widget opens the omnibar straight away.
    val omniRequest = com.example.liquidsurf.web.WebHostBridge.openOmniRequest.value
    LaunchedEffect(omniRequest) {
        if (omniRequest) { omniOpen = true; com.example.liquidsurf.web.WebHostBridge.openOmniRequest.value = false }
    }
    var menuOpen by remember { mutableStateOf(false) }
    // A finger on the bar (any part of it), and how many times one has lifted: the fold timer waits for them.
    var barTouching by remember { mutableStateOf(false) }
    var barLifts by remember { mutableIntStateOf(0) }
    val underMenu by androidx.compose.animation.core.animateFloatAsState(if (menuOpen) 0f else 1f, tween(140), label = "underMenu")
    var settingsOpen by remember { mutableStateOf(false) }
    var settingsPage by remember { mutableStateOf<String?>(null) }
    var libraryOpen by remember { mutableStateOf(false) }
    // Touch and hold on the address bar or Back/Forward, and a link being previewed.
    var held by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var downloadsOpen by remember { mutableStateOf(false) }
    var siteSettingsOpen by remember { mutableStateOf(false) }
    var recentOpen by remember { mutableStateOf(false) }
    var undoSwiped by remember { mutableStateOf(false) }
    var findOpen by remember { mutableStateOf(false) }
    // The site panel ("aA"): everything about the site in front, from its icon in the address bar.
    var sitePanelOpen by remember { mutableStateOf(false) }
    // Hide Items: tapping things on the page hides them (the bar steps aside for the picker's own bar).
    var hidingOn by remember { mutableStateOf(false) }
    // Lock to This Tab: kept across a restart (by the tab's lasting id); only that page, Back and Forward meanwhile.
    val lockContext = androidx.compose.ui.platform.LocalContext.current
    val lockPrefs = remember { lockContext.getSharedPreferences("tab_lock", android.content.Context.MODE_PRIVATE) }
    LaunchedEffect(Unit) {
        model.onLockChange = { id -> lockPrefs.edit().putString("share", id).apply() }
        val saved = lockPrefs.getString("share", null) ?: return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow { model.tabs.size }.first { it > 0 }
        val t = model.tabs.firstOrNull { it.shareId == saved }
        if (t != null) model.lockTo(t) else lockPrefs.edit().remove("share").apply()
    }
    // Swipe up on the address bar: the page shrinks towards the tab switcher with the finger.
    val reveal = remember { TabsReveal() }
    // Where each card's picture is in the tab view (read live, so a reorder or a scroll is followed), and how far
    // the tab view itself is shown when nothing is flying.
    val cardSpots = remember { androidx.compose.runtime.mutableStateMapOf<Long, androidx.compose.ui.geometry.Rect>() }
    val switcherShown = remember { androidx.compose.animation.core.Animatable(0f) }
    val morphScope = rememberCoroutineScope()
    // The picture of the whole screen for the page's flight to its card (see reveal.onStart).
    var flightShot by remember { mutableStateOf<Bitmap?>(null) }
    var flightReady by remember { mutableStateOf(true) }
    var flightFull by remember { mutableStateOf(false) }
    var flightGate by remember { mutableStateOf<kotlinx.coroutines.CompletableDeferred<Unit>?>(null) }
    LaunchedEffect(reveal.active) { if (!reveal.active) { flightShot = null; flightFull = false } }
    var minimized by remember { mutableStateOf(false) }
    // When the tab in front last changed: the new page's first scroll reports (a restored position, a layout
    // settling) must not fold or open the bar it arrived with; only your own scrolling does.
    val lastSwitch = remember { longArrayOf(0L) }
    // Shared horizontal offset driving the tab-switch slide — used by both the across-page
    // swipe and the address-bar swipe so they animate identically.
    val swipe = remember { PageSwipeState() }
    swipe.scope = rememberCoroutineScope()
    val feed = remember { FeedState() }
    val snapper = remember { arrayOfNulls<() -> Unit>(1) }
    // The same, but the page picture covers the whole page area, the part under the floating bar too (drawn by the
    // WebView itself, which costs a few milliseconds): only when the page is at rest, never as a gesture starts.
    val fullSnapper = remember { arrayOfNulls<() -> Unit>(1) }
    val view = LocalView.current

    val store = LocalStore.current
    // Close Tabs Automatically: at start and each time you come back (never pinned, private or the tab in front).
    var autoClosed by remember { mutableStateOf<List<com.example.liquidsurf.web.BrowserModel.ClosedForUndo>?>(null) }
    val autoChoice = rememberUpdatedState(store.settings.autoCloseTabs)
    val lifeOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(lifeOwner) {
        lifeOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            val days = autoCloseDays(autoChoice.value) ?: return@repeatOnLifecycle
            androidx.compose.runtime.snapshotFlow { model.tabs.size }.first { it > 0 }
            if (model.locked) return@repeatOnLifecycle
            val stale = model.staleTabs(days = days)
            if (stale.isNotEmpty()) autoClosed = model.closeForUndo(stale)
        }
    }
    val tab = model.current
    // Play in LiquidTube: looked up once a page has loaded (YouTube addresses on the server, station websites on the
    // phone; never private tabs), kept on the tab while its address stays.
    val mediaContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { com.example.liquidsurf.web.WebHostBridge.openInNewTab = { u -> model.newTab(url = u, select = true) } }
    // Extensions: installing from an opened address, GM_openInTab, and the Extensions page from the panel or menu.
    val extScope = rememberCoroutineScope()
    val extContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        com.example.liquidsurf.web.WebHostBridge.offerInstall = { u -> extScope.launch { ExtInstall.fromAddress(extContext, u) } }
        com.example.liquidsurf.web.WebHostBridge.pendingInstall?.let { u ->
            com.example.liquidsurf.web.WebHostBridge.pendingInstall = null
            extScope.launch { ExtInstall.fromAddress(extContext, u) }
        }
        com.example.liquidsurf.web.Extensions.openTab = { u, bg -> model.newTab(url = u, select = !bg, incognito = model.current?.incognito == true, opener = model.current) }
        ExtInstall.openPage = { settingsPage = "extensions"; settingsOpen = true }
        // Daily: newer versions of installed scripts (their @updateURL), keeping your switches.
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.example.liquidsurf.web.Extensions.checkUpdatesDue() } }
    }
    // A page opened from a notification, the widget or another app is shown, not left behind Settings or another screen.
    androidx.compose.runtime.DisposableEffect(Unit) {
        val close = {
            settingsOpen = false; settingsPage = null; libraryOpen = false; downloadsOpen = false; menuOpen = false; omniOpen = false
            sitePanelOpen = false; siteSettingsOpen = false; recentOpen = false
        }
        com.example.liquidsurf.web.WebHostBridge.uncover = close
        onDispose { if (com.example.liquidsurf.web.WebHostBridge.uncover === close) com.example.liquidsurf.web.WebHostBridge.uncover = null }
    }
    LaunchedEffect(tab?.id, tab?.url) { tab?.media = null; tab?.pageMedia = null; tab?.keepPlaying = false }
    // Video controls: the page in front is asked what it plays (once a second), and gets the speed kept for its site.
    var mediaOpen by remember { mutableStateOf(false) }
    // Highlights: marked on the page once it has loaded, and again whenever they change.
    val pageMarks = tab?.takeIf { !it.incognito && !it.isBlank }?.let { com.example.liquidsurf.data.Highlights.forPage(it.url) } ?: emptyList()
    LaunchedEffect(tab?.id, tab?.url, tab?.loading, tab?.readerMode, pageMarks) {
        val t = tab ?: return@LaunchedEffect
        if (t.loading || t.incognito || t.isBlank) return@LaunchedEffect
        kotlinx.coroutines.delay(400)
        t.webView.evaluateJavascript(com.example.liquidsurf.web.HighlightJs.apply(pageMarks), null)
    }
    var noteFor by remember { mutableStateOf<Pair<com.example.liquidsurf.web.HighlightJs.Selection?, String?>?>(null) }
    var popSize by remember { mutableStateOf(0f to 0f) }
    LaunchedEffect(tab?.tappedMark) { if (tab?.tappedMark != null) { kotlinx.coroutines.delay(8000); tab.tappedMark = null } }
    // Back closes a tapped highlight's options (it doesn't leave the page).
    BackHandler(enabled = tab?.tappedMark != null) { tab?.tappedMark = null }
    // Reader: its look (Aa sheet) laid over the article whenever it changes.
    var readerSheetOpen by remember { mutableStateOf(false) }
    val readerDark = AppTheme.colors.isDark
    LaunchedEffect(tab?.id, tab?.readerMode, store.settings.readerLook, readerDark) {
        val t = tab ?: return@LaunchedEffect
        if (!t.readerMode) { readerSheetOpen = false; return@LaunchedEffect }
        // Again a moment later: the article may still be settling into the page.
        repeat(2) { t.webView.evaluateJavascript(store.settings.readerLook.applyJs(readerDark), null); kotlinx.coroutines.delay(300) }
    }
    LaunchedEffect(tab?.id, tab?.url) {
        val t = tab ?: return@LaunchedEffect
        if (t.isBlank) return@LaunchedEffect
        val host = com.example.liquidsurf.web.DesktopMode.hostFamily(com.example.liquidsurf.web.displayHost(t.url))
        while (true) {
            kotlinx.coroutines.delay(1000)
            t.webView.evaluateJavascript(com.example.liquidsurf.web.MediaControls.STATE) { raw ->
                val m = com.example.liquidsurf.web.MediaControls.parse(raw)
                val keep = com.example.liquidsurf.web.MediaControls.rateOf(com.example.liquidsurf.web.SitePrefs.get(host, com.example.liquidsurf.web.SitePrefs.SPEED))
                if (m != null && m.playing && keep != null && kotlin.math.abs(m.rate - keep) > 0.01f) {
                    t.webView.evaluateJavascript(com.example.liquidsurf.web.MediaControls.setRate(keep), null)
                    t.pageMedia = m.copy(rate = keep)
                } else if (m != t.pageMedia) t.pageMedia = m
            }
            // What is playing, for the notification, lock screen and picture-in-picture (the site's own info first).
            t.webView.evaluateJavascript(com.example.liquidsurf.web.MediaInfos.READ) { raw ->
                val info = com.example.liquidsurf.web.MediaInfos.choose(raw, t.incognito)
                com.example.liquidsurf.web.MediaKeepAliveService.update(info?.takeIf { it.duration > 0f || it.playing || t.pageMedia != null })
            }
            // Picture-in-picture: the page's main playing video, its shape and where it is on screen.
            if (!WebHostBridge_inPip()) t.webView.evaluateJavascript(com.example.liquidsurf.web.Pip.STATE) { raw ->
                val parsed = com.example.liquidsurf.web.Pip.parse(raw)
                val list = parsed?.second.orEmpty()
                val i = com.example.liquidsurf.web.Pip.choose(list)
                val ok = com.example.liquidsurf.web.Pip.eligible(
                    store.settings.pipVideos, com.example.liquidsurf.web.SitePrefs.get(host, com.example.liquidsurf.web.SitePrefs.PIP) != com.example.liquidsurf.web.SitePrefs.OFF,
                    t.incognito, store.settings.lockPrivate, i >= 0,
                ) && model.current === t
                if (!ok) { com.example.liquidsurf.web.WebHostBridge.pip.value = null; return@evaluateJavascript }
                val v = list[i]
                val (aw, ah) = com.example.liquidsurf.web.Pip.aspect(v.videoW, v.videoH)
                val scale = if ((parsed?.first ?: 0f) > 0f) t.webView.width / parsed!!.first else 1f
                val at = IntArray(2).also { t.webView.getLocationInWindow(it) }
                val top = at[1].toFloat()
                com.example.liquidsurf.web.WebHostBridge.pip.value = com.example.liquidsurf.web.PipSpec(
                    t.id, aw, ah, v.playing,
                    (v.left * scale).toInt(), (top + v.top * scale).toInt(), ((v.left + v.width) * scale).toInt(), (top + (v.top + v.height) * scale).toInt(),
                )
                // The page is kept from pausing its video when the app is left (shared with background play).
                t.webView.evaluateJavascript(com.example.liquidsurf.web.MediaControls.KEEP_ALIVE, null)
            }
        }
    }
    // Into and out of the picture-in-picture window: the video alone in it, the tab exactly as it was after.
    val pipTab = { id: Long -> model.tabs.firstOrNull { it.id == id } }
    androidx.compose.runtime.DisposableEffect(model) {
        com.example.liquidsurf.web.WebHostBridge.pipEnter = {
            val t = com.example.liquidsurf.web.WebHostBridge.pip.value?.let { pipTab(it.tabId) } ?: model.current
            t?.let {
                (it.webView as? com.example.liquidsurf.web.KeepAliveWebView)?.keepAlive = true
                // The page keeps its size (no resize: YouTube and others pause their video when the page shrinks);
                // the window shows the video's part of it, zoomed. Without a known place, the video is laid over
                // the page as before.
                val spec = com.example.liquidsurf.web.WebHostBridge.pip.value
                val at = IntArray(2).also { a -> it.webView.getLocationInWindow(a) }
                val frame = spec?.let { s -> com.example.liquidsurf.web.PipFrame.of(s, at[0], at[1], it.webView.width, it.webView.height) }
                if (frame != null && frame.valid) com.example.liquidsurf.web.WebHostBridge.pipFrame.value = frame
                else it.webView.evaluateJavascript(com.example.liquidsurf.web.Pip.ENTER, null)
            }
        }
        com.example.liquidsurf.web.WebHostBridge.pipExit = { closed ->
            val t = com.example.liquidsurf.web.WebHostBridge.pip.value?.let { pipTab(it.tabId) } ?: model.current
            com.example.liquidsurf.web.WebHostBridge.pipFrame.value = null
            t?.let {
                it.webView.evaluateJavascript(com.example.liquidsurf.web.Pip.EXIT, null)
                if (closed) it.webView.evaluateJavascript(com.example.liquidsurf.web.Pip.PAUSE, null)
                (it.webView as? com.example.liquidsurf.web.KeepAliveWebView)?.keepAlive = it.keepPlaying
            }
        }
        com.example.liquidsurf.web.WebHostBridge.pipAction = { a ->
            val t = com.example.liquidsurf.web.WebHostBridge.pip.value?.let { pipTab(it.tabId) } ?: model.current
            t?.webView?.evaluateJavascript(when (a) {
                "back" -> com.example.liquidsurf.web.MediaControls.skip(-10)
                "forward" -> com.example.liquidsurf.web.MediaControls.skip(10)
                else -> com.example.liquidsurf.web.MediaControls.TOGGLE
            }, null)
            if (a == "toggle") com.example.liquidsurf.web.WebHostBridge.pip.value = com.example.liquidsurf.web.WebHostBridge.pip.value?.let { it.copy(playing = !it.playing) }
        }
        onDispose {
            com.example.liquidsurf.web.WebHostBridge.pipEnter = null
            com.example.liquidsurf.web.WebHostBridge.pipExit = null
            com.example.liquidsurf.web.WebHostBridge.pipAction = null
        }
    }
    // Picture-in-picture switched off for the app while a video played as you left: said once, when you are back.
    val pipContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(lifeOwner) {
        lifeOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            val prefs = pipContext.getSharedPreferences("liquidsurf", android.content.Context.MODE_PRIVATE)
            if (prefs.getBoolean("pipNoticePending", false)) {
                prefs.edit().putBoolean("pipNoticePending", false).putBoolean("pipNoticeShown", true).apply()
                Confirm.ask("Picture-in-picture is turned off for LiquidSurf", "Turn it on in the system settings to keep videos playing in a small window when you leave the app.", "Open Settings") {
                    com.example.liquidsurf.web.Pip.openSettings(pipContext)
                }
            }
        }
    }
    LaunchedEffect(tab?.id, tab?.url, tab?.loading, store.settings.playInLiquidTube) {
        val t = tab ?: return@LaunchedEffect
        if (t.loading || t.isBlank || t.incognito || !store.settings.playInLiquidTube) return@LaunchedEffect
        kotlinx.coroutines.delay(600)
        val url = t.url
        val found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.example.liquidsurf.web.MediaLookup.find(mediaContext.applicationContext, url, t.incognito)
        }
        if (t.url == url) t.media = found
    }
    val linkUrl = tab?.longPressedUrl
    // On the Start Page the address pill leaves the navbar and sits at the bottom of the page itself.
    val homeMode = tab?.isBlank == true && !findOpen
    // Slide the address bar down to tuck the navbar away; a handle at the bottom brings it back.
    var chromeHidden by remember { mutableStateOf(false) }
    // Really hidden only where hiding is possible: never on the Start Page, docked, on a locked tab or in Find.
    val barIsHidden = barHidden(chromeHidden, BarPlan.of(store.settings.barLook, store.settings.barTop, store.settings.tabBar, store.settings.tabBarBelow).docked,
        homeMode, model.locked, findOpen)
    val hideP = animateFloatAsState(if (barIsHidden) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 320f), label = "chromeHide")
    val handleShown = remember { androidx.compose.runtime.derivedStateOf { hideP.value > 0.02f } }
    LaunchedEffect(homeMode, tab?.id, findOpen) { if (homeMode || findOpen) chromeHidden = false }
    LaunchedEffect(barIsHidden) { if (!barIsHidden) chromeHidden = false }
    // (Back while the bar is hidden: registered further down, after the page's own Back, so it is asked first.)
    // How far the bar is in its Start Page form (0 = the address pill in the navbar, 1 = the page's search bar).
    // Outside a swipe it springs to the page in front. During a tab swipe it follows the swipe itself: half way to
    // a Start Page tab, the bar is half way through the morph; cancelling morphs it back. When a switch lands, the
    // resting value is set to where the swipe left it, so nothing jumps.
    val homeNow = androidx.compose.runtime.rememberUpdatedState(homeMode)
    val detachRest = remember { androidx.compose.runtime.mutableFloatStateOf(if (homeMode) 1f else 0f) }
    LaunchedEffect(homeMode) {
        val to = if (homeMode) 1f else 0f
        if (detachRest.floatValue != to) {
            androidx.compose.animation.core.animate(detachRest.floatValue, to, animationSpec = spring(dampingRatio = 0.82f, stiffness = 240f)) { v, _ -> detachRest.floatValue = v }
        }
    }
    val detach = remember {
        object : androidx.compose.runtime.State<Float> {
            override val value: Float
                get() {
                    // All inputs read every time (see barForm below).
                    val active = swipe.active; val settling = swipe.settling; val x = swipe.x
                    val home = homeNow.value; val prev = swipe.prevTab?.isBlank; val next = swipe.nextTab?.isBlank
                    val rest = detachRest.floatValue
                    return if (active && !settling) chromeMorph(x, swipe.widthPx, home, prev, next) else rest
                }
        }
    }
    val sitePrompt = tab?.sitePrompt
    // Tell the sync which tabs are open here (for "Devices" on your other devices).
    val syncCtl = LocalSync.current
    LaunchedEffect(model, syncCtl) {
        syncCtl?.tabsProvider = { model.tabs.filter { !it.incognito && it.url.isNotBlank() }.map { com.example.liquidsurf.data.SavedTab(it.url, it.title, it.groupId, it.pinned) } }
        syncCtl?.pageProvider = { model.current?.takeIf { !it.incognito && it.url.startsWith("http") }?.let { com.example.liquidsurf.data.SavedTab(it.url, it.title) } }
        syncCtl?.manager?.board = model.sharing
    }
    // Android's predictive back: full-screen layers shrink away as you swipe in from the edge.
    val settingsBack = PredictiveBack(settingsOpen, stays = { settingsPage != null }) {
        val up = settingsParent(settingsPage)
        if (settingsPage != null) settingsPage = up else settingsOpen = false
    }
    val libraryBack = PredictiveBack(libraryOpen) { libraryOpen = false }
    val downloadsBack = PredictiveBack(downloadsOpen) { downloadsOpen = false }
    val switcherBack = PredictiveBack(model.switcherOpen) { model.switcherOpen = false }
    val overlayActive = omniOpen || menuOpen || settingsOpen || linkUrl != null || sitePrompt != null || tab?.appOffer != null || siteSettingsOpen || recentOpen
    // Locked to a tab: nothing else opens (tabs, menu, settings, history, typing an address), and the tab in front
    // stays the locked one whatever tries to change it.
    LaunchedEffect(model.locked, model.current?.id, model.switcherOpen, omniOpen, menuOpen, settingsOpen, libraryOpen, downloadsOpen, sitePanelOpen, siteSettingsOpen, recentOpen) {
        if (!model.locked) return@LaunchedEffect
        val t = model.tabs.firstOrNull { it.id == model.lockedId }
        if (t == null) { model.unlockTab(); return@LaunchedEffect }
        if (model.current !== t) model.selectTab(t)
        model.switcherOpen = false; omniOpen = false; menuOpen = false; settingsOpen = false; libraryOpen = false
        downloadsOpen = false; sitePanelOpen = false; siteSettingsOpen = false; recentOpen = false; findOpen = false; hidingOn = false
    }

    fun openUrl(u: String) {
        (model.current ?: model.newTab()).openTapped(u)
    }

    // The glass bars refract a snapshot of the page (never the live WebView — recording a
    // hardware WebView is what made pages flash). Refresh it only when the page is at rest:
    // after a load finishes, or once scrolling has stopped.
    val scrollPulse = remember {
        kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
    }
    LaunchedEffect(tab?.id, tab?.url, tab?.loading) {
        kotlinx.coroutines.delay(450)
        if (model.current?.loading == false) fullSnapper[0]?.invoke()
        // The Start Page again once the launch screen and its entrance have finished.
        if (model.current?.isBlank == true) { kotlinx.coroutines.delay(2800); if (model.current?.isBlank == true) snapper[0]?.invoke() }
    }
    LaunchedEffect(tab?.id) {
        scrollPulse.collectLatest {
            kotlinx.coroutines.delay(350)
            if (model.current?.loading == false) fullSnapper[0]?.invoke()
        }
    }

    // Real-time refraction: copy the composited window (which contains the live WebView) at low
    // resolution with PixelCopy. The copy stops above the floating chrome so the glass never
    // samples itself. The WebView is only ever drawn once, so nothing flashes. Runs fast while
    // the page is changing, slowly when idle; falls back to the page thumbnail if PixelCopy fails.
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current
    var rootH by remember { mutableIntStateOf(0) }
    // The bar's look and place (Customize Toolbar), and where its parts are on screen (measured as laid out).
    val plan = BarPlan.of(store.settings.barLook, store.settings.barTop, store.settings.tabBar, store.settings.tabBarBelow)
    // The slim bar around a page's own bottom controls belongs to the floating bar at the bottom.
    val slimOnPinned = store.settings.barSlimOnPinned && !plan.docked && !plan.top
    var chromeTopPx by remember { mutableIntStateOf(0) }
    // In the picture-in-picture window only the video shows: no bars, washes or chips.
    val inPip = com.example.liquidsurf.web.WebHostBridge.inPip.value
    var chromeBottomTopPx by remember { mutableIntStateOf(0) }
    // Docked bars follow the scroll (0 shown .. 1 hidden), then settle; the page's own room changes only once settled.
    val dock = remember { androidx.compose.animation.core.Animatable(0f) }
    var dockSettled by remember { mutableStateOf(0f) }
    val dockLastDy = remember { floatArrayOf(0f) }
    var dockSettleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val dockScope = rememberCoroutineScope()
    var chromeBottomH by remember { mutableIntStateOf(0) }
    val dockMoving by remember(plan) { androidx.compose.runtime.derivedStateOf { plan.docked && plan.top && kotlin.math.abs(dock.value - dockSettled) > 0.001f } }
    val lastActive = remember { longArrayOf(0L) }
    // While a menu / sheet is up, freeze the glass on the last clean copy: the window now contains
    // the menu itself, and sampling it would feed the glass back into itself.
    val jobShown = store.backup.job.collectAsState().value != null
    val frozen = rememberUpdatedState(overlayActive || libraryOpen || downloadsOpen || reveal.active || jobShown)
    LaunchedEffect(minimized, tab?.id, tab?.canGoBack) { lastActive[0] = SystemClock.uptimeMillis() }
    LaunchedEffect(view, rootH, model.switcherOpen, tab?.id, tab?.isBlank, plan.top, chromeTopPx) {
        // The Start Page is plain Compose content: the glass refracts it live from its own recorded
        // layer (including what's right under the bars), so no window copy — and no mirrored strip.
        if (model.current?.isBlank == true) {
            backdrop.prevSnapshot = null; backdrop.blend = 1f
            backdrop.snapshot = null; backdrop.snapshotHeight = 0f
            return@LaunchedEffect
        }
        val window = view.context.findActivityWindow()
        val w = view.width
        val srcBottom = rootH - with(density) { (navInset + BarMargin * 2 + 112.dp).roundToPx() }
        // With the address bar on top the copy starts below it: copying the bar would feed its glass into itself.
        val srcTop = if (plan.top) chromeTopPx.coerceAtLeast(0) else 0
        val srcH = srcBottom - srcTop
        if (window == null || w <= 0 || srcH <= 0 || model.switcherOpen) return@LaunchedEffect
        val scale = 0.25f
        val bw = (w * scale).toInt().coerceAtLeast(1)
        val bh = (srcH * scale).toInt().coerceAtLeast(1)
        val bufs = Array(2) { Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888) }
        var i = 0
        val oldSnap = backdrop.snapshot
        val oldH = backdrop.snapshotHeight
        backdrop.prevSnapshot = null
        backdrop.blend = 1f
        // Show what this page's glass looked like last time immediately (no wait for a fresh copy),
        // then hold off copying until the page has swapped in and the switcher has faded away —
        // otherwise we'd sample the previous page / the switcher and the bar would flash that colour.
        val owner = model.current
        val cached = owner?.glassShot
        if (cached != null && cached.width == bw && cached.height == bh) {
            backdrop.snapshotHeight = srcH.toFloat()
            backdrop.snapshot = cached.asImageBitmap()
        } else {
            backdrop.snapshotHeight = 0f
            backdrop.snapshot = owner?.thumbnail?.asImageBitmap()
        }
        // Cross-fade from the previous page's glass instead of snapping to the new one.
        val newSnap = backdrop.snapshot
        if (oldSnap != null && newSnap != null && oldSnap !== newSnap && oldH == backdrop.snapshotHeight) {
            backdrop.prevSnapshot = oldSnap
            backdrop.prevHeight = oldH
            backdrop.blend = 0f
            launch {
                androidx.compose.animation.core.animate(0f, 1f, animationSpec = tween(460)) { v, _ -> backdrop.blend = v }
                backdrop.prevSnapshot = null
            }
        }
        kotlinx.coroutines.delay(300)
        var frozenAt = 0L
        while (true) {
            if (frozen.value) { frozenAt = SystemClock.uptimeMillis(); kotlinx.coroutines.delay(50); continue }
            if (SystemClock.uptimeMillis() - frozenAt < 320) { kotlinx.coroutines.delay(30); continue }   // let the menu fade out first
            // During a tab swipe nothing is copied: a window copy every few frames costs the gesture its smoothness
            // (and would only catch the pages mid-slide). The glass keeps the picture it had; copying resumes on release.
            if (swipe.active && !swipe.settling) { kotlinx.coroutines.delay(16); continue }
            val busy = model.current?.loading == true || swipe.active || SystemClock.uptimeMillis() - lastActive[0] < 700
            if (pixelCopy(window, android.graphics.Rect(0, srcTop, w, srcBottom), bufs[i])) {
                backdrop.snapshotHeight = srcH.toFloat()
                backdrop.snapshot = bufs[i].asImageBitmap()
                // Remember it for this tab (when the page is at rest) for instant display later.
                if (!busy && owner != null && owner === model.current) {
                    val dst = owner.glassShot?.takeIf { it.width == bw && it.height == bh }
                        ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { owner.glassShot = it }
                    android.graphics.Canvas(dst).drawBitmap(bufs[i], 0f, 0f, null)
                }
                i = 1 - i
            } else {
                backdrop.snapshotHeight = 0f
                backdrop.snapshot = model.current?.thumbnail?.asImageBitmap()
            }
            kotlinx.coroutines.delay(if (busy) 22 else 350)
        }
    }
    // Scroll direction with hysteresis, so the bar doesn't jitter between states.
    val scrollAcc = remember { floatArrayOf(0f) }
    // Scrolls move the bar only past a small dead zone, and a finger's wobble back doesn't count (both looks).
    val scrollGate = remember(density) { ScrollGate(threshold = with(density) { 12.dp.toPx() }, jitter = with(density) { 6.dp.toPx() }) }
    // The page's recent speed (px/ms, positive = down) and when it last moved: docked bars settle the way a quick scroll went.
    val scrollSpeed = remember { floatArrayOf(0f, 0f) }
    val liftSpeed = remember { floatArrayOf(0f) }
    /** Docked bars go to an end, smoothly: the way a quick scroll went, else the nearer one (see dockSettleBy). */
    suspend fun settleDock() {
        // The finger's speed as it lifted (0 if it had stopped): a fling's slow end says nothing about where it went.
        val target = dockSettleBy(dock.value, liftSpeed[0], fling = with(density) { 0.1.dp.toPx() })
        dock.animateTo(target, spring(dampingRatio = 1f, stiffness = 320f))
        dockSettled = target
        minimized = target >= 1f
    }
    // A finger down starts the dead zone afresh and stops a settle in progress (the finger has the bar); when it
    // lifts, docked bars settle unless a fling carries the page on (its scrolling settles them when it ends).
    val touchTab = model.current
    androidx.compose.runtime.DisposableEffect(touchTab) {
        val wv = touchTab?.webView as? com.example.liquidsurf.web.KeepAliveWebView
        wv?.onTouchState = { down ->
            if (down) { scrollGate.reset(); liftSpeed[0] = 0f; if (plan.docked) dockSettleJob?.cancel() }
            else if (plan.docked && !homeMode) {
                liftSpeed[0] = if (SystemClock.uptimeMillis() - scrollSpeed[1] < 120f) scrollSpeed[0] else 0f
                dockSettleJob?.cancel()
                dockSettleJob = dockScope.launch { kotlinx.coroutines.delay(140); settleDock() }
            }
        }
        onDispose { wv?.onTouchState = null }
    }
    // The back / forward swipe (NavSwipe).
    val navSwipe = remember { NavSwipeState() }
    // The tab's page count and the time when a swipe landed (its picture waits for the next page to show).
    val navCommitBase = remember { longArrayOf(0L, 0L) }

    // Start a tab-switch slide. The CURRENT page stays live (crisp, translated by a layer only
    // for the brief swipe — the page is static then, so no scroll-flicker); only the incoming
    // neighbours are snapshots. No synchronous capture here, so the swipe starts smoothly.
    // After a switch the snapshot stays until the live page has really drawn (at most 1.2 s), then melts away.
    swipe.awaitDrawn = {
        val web = model.current?.webView
        if (web == null) kotlinx.coroutines.delay(170)
        else {
            kotlinx.coroutines.withTimeoutOrNull(1200) {
                kotlinx.coroutines.suspendCancellableCoroutine<Unit> { cont ->
                    runCatching { web.postVisualStateCallback(0L, object : android.webkit.WebView.VisualStateCallback() {
                        override fun onComplete(requestId: Long) { if (cont.isActive) cont.resumeWith(Result.success(Unit)) }
                    }) }.onFailure { if (cont.isActive) cont.resumeWith(Result.success(Unit)) }
                }
            }
            kotlinx.coroutines.delay(32)                // two more frames on screen before the fade starts
        }
    }
    fun beginSwipe(withinGroup: Boolean) {
        swipe.widthPx = view.width.toFloat().coerceAtLeast(1f)
        // A flick during the previous switch's slide completes that switch first; the neighbours below are then
        // those of the tab it switched to, and the page carries on from where it was.
        swipe.completeInFlight()
        // On the Start Page the glass refracts the page live; during a swipe that would blur the sliding pages
        // every frame. It refracts a still copy of the Start Page instead until the swipe is over.
        model.current?.takeIf { it.isBlank }?.pageShot?.let { shot ->
            val top = androidx.core.view.ViewCompat.getRootWindowInsets(view)?.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars())?.top ?: 0
            steadyGlass(shot, top, view.width)?.let { backdrop.snapshotHeight = 0f; backdrop.prevSnapshot = null; backdrop.snapshot = it.asImageBitmap() }
        }
        // Capture the page we're leaving right now — the most up-to-date version — so it is what
        // you see when you swipe back to it. Then use each neighbour's full-resolution shot.
        snapper[0]?.invoke()
        fun shotOf(t: BrowserTab?): Bitmap? = if (t == null) null else if (t.isBlank) t.pageShot else t.pageShot ?: t.thumbnail
        swipe.prevShot = shotOf(model.neighbor(-1, withinGroup))
        swipe.nextShot = shotOf(model.neighbor(1, withinGroup))
        // Below each picture (where the bar sits, which the copy leaves out) its own bottom colour, not a dark band.
        swipe.prevEdge = model.neighbor(-1, withinGroup)?.takeIf { it.pageShot != null }?.shotEdge ?: 0
        swipe.nextEdge = model.neighbor(1, withinGroup)?.takeIf { it.pageShot != null }?.shotEdge ?: 0
        swipe.begin()
        // Neighbours that don't exist get no placeholder cell at the edges.
        swipe.hasPrev = model.neighbor(-1, withinGroup) != null
        swipe.hasNext = model.neighbor(1, withinGroup) != null
        // A neighbour already running beside the page slides in itself; only the others need their picture.
        swipe.prevTab = model.neighbor(-1, withinGroup)
        swipe.nextTab = model.neighbor(1, withinGroup)
        // A Start Page neighbour is always live too (drawn beside the page, see startPageSlots), so no picture of it.
        fun liveBeside(t: BrowserTab?) = t != null && (t.isBlank ||
            TabStrip.isLive(t) && t.refreshLayout.parent != null && t.refreshLayout.parent === model.current?.refreshLayout?.parent)
        swipe.prevLive = liveBeside(swipe.prevTab)
        swipe.nextLive = liveBeside(swipe.nextTab)
    }

    // The still glass copy used during a swipe from the Start Page goes once the swipe is over (if still on it).
    LaunchedEffect(swipe.active) {
        if (!swipe.active && model.current?.isBlank == true) { backdrop.snapshot = null; backdrop.snapshotHeight = 0f }
    }
    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = navInset + plan.bottomRoom(home = false).dp + 14.dp

    // Tell the engine how much room the floating bar needs below each page's last line.
    LaunchedEffect(bottomInset) {
        com.example.liquidsurf.web.WebPrefs.bottomInsetDp = bottomInset.value
        model.current?.injectInset()
    }

    // The bar folds into a single line a second after it opens (longer when you opened it yourself).
    var openedByTap by remember { mutableStateOf(false) }
    // Not while a finger is on the bar (dragging or scrolling the tab bar, a tab swipe, a press or long press), nor
    // while anything opened from it shows, nor during a tab swipe or the page flying to its card; the full wait
    // starts again when the finger lifts (barLifts counts the lifts).
    val barBusy = overlayActive || model.switcherOpen || swipe.active || reveal.active || held != null || sitePanelOpen ||
        mediaOpen || readerSheetOpen || libraryOpen || downloadsOpen || navSwipe.active
    LaunchedEffect(minimized, tab?.id, homeMode, barBusy, store.settings.autoMinimize, store.settings.autoMinimizeSeconds, plan.docked, barTouching, barLifts) {
        if (minimized) { openedByTap = false; return@LaunchedEffect }
        val wait = collapseDelay(minimized, store.settings.autoMinimize, store.settings.autoMinimizeSeconds, openedByTap,
            plan.docked, homeMode, tab == null, barTouching, barBusy) ?: return@LaunchedEffect
        kotlinx.coroutines.delay(wait)
        minimized = true
    }

    // Pages with controls pinned to the bottom (video players, web apps) can't be scrolled out from under the
    // bar. Like Safari: the page ends just above a slimmer folded pill, the margin behind it takes the page's own
    // bottom colour so it reads as part of the site, and opening the bar floats over the page without resizing it.
    // What the bar is doing. Each tab remembers its own answer, so switching to one that needs the slim
    // bar is slim at once; a tab not looked at yet starts without it (as its page was laid out beside this one).
    var pinnedBottom by remember { mutableStateOf(false) }
    // A tab not yet checked counts as having no pinned bar: the same answer its page was laid out with beside
    // this one, so it keeps its size when it comes to the front.
    androidx.compose.runtime.remember(tab?.id) { if (tab != null) pinnedBottom = tab.pinnedBottom ?: false }
    LaunchedEffect(tab?.id, tab?.url) {
        val t = tab ?: return@LaunchedEffect
        if (t.isBlank) return@LaunchedEffect
        // Checked again and again, both ways. Going back to the full bar takes several clear "no"s in a
        // row (a few seconds), so a page that is loading or changing screens doesn't make it flip.
        while (true) {
            t.webView.evaluateJavascript(PINNED_BOTTOM_JS) { r ->
                val (now, misses) = nextPinned(t.pinnedBottom, r, t.loading, t.pinnedMisses)
                t.pinnedMisses = misses
                if (now != null) t.pinnedBottom = now
                // The bar a tab arrived with stays for a moment (and through any swipe): only then does a change
                // in the page show in the bar. Your own scrolling isn't held back.
                val settled = SystemClock.uptimeMillis() - lastSwitch[0] > 1000 && !swipe.active
                if (settled && now != null && now != pinnedBottom) pinnedBottom = now
            }

            // The margin behind the slim bar takes the site's own background: steady, unlike the screen's pixels.
            // With the address bar on top, the area behind it takes the colour of the page's top (its header).
            // (A page the engine darkens says "auto:" before its colour, which is then darkened to match the screen.)
            if (plan.top) t.webView.evaluateJavascript(AUTO_PREFIX + TOP_COLOR_JS) { r ->
                com.example.liquidsurf.web.DarkColors.read(r).let { if (it != t.topColor) t.topColor = it }
            }
            if (pinnedBottom) t.webView.evaluateJavascript(AUTO_PREFIX + PAGE_COLOR_JS) { r ->
                com.example.liquidsurf.web.DarkColors.read(r)?.let { t.pageColor = it }
            }
            kotlinx.coroutines.delay(800L)
        }
    }
    // The loaded tabs beside the one in front (the Start Page included) are checked too, so a swipe to one morphs
    // into its real bar, the slim one included, instead of finding out after landing.
    LaunchedEffect(tab?.id) {
        val t = tab ?: return@LaunchedEffect
        while (true) {
            for (n in listOfNotNull(model.neighbor(-1, t.groupId != null), model.neighbor(1, t.groupId != null))) {
                if (n === t || n.isBlank || n.pendingUrl != null) continue
                n.webView.evaluateJavascript(PINNED_BOTTOM_JS) { r ->
                    val (now, misses) = nextPinned(n.pinnedBottom, r, n.loading, n.pinnedMisses)
                    n.pinnedMisses = misses
                    if (now != null && !swipe.active) n.pinnedBottom = now
                }
            }
            kotlinx.coroutines.delay(800L)
        }
    }
    val slim = pinnedBottom && !homeMode && slimOnPinned
    // Read by the scroll callback, which can outlive this pass.
    val slimNow = androidx.compose.runtime.rememberUpdatedState(slim)
    val pageBottom = if (slim && !chromeHidden && !inPip) navInset + BarMargin + 48.dp else 0.dp
    val slimBottomPx = with(density) { (navInset + BarMargin + 48.dp).roundToPx() }
    val pageBottomPx = if (pageBottom > 0.dp) slimBottomPx else 0
    /** Whether a tab not in front would have the slim bar (and its room below the page) once it is. */
    fun slimBarFor(t: BrowserTab) = t.pinnedBottom == true && slimOnPinned && !chromeHidden && !t.isBlank
    // The neighbours a tab swipe reaches (the same ones the gesture uses): kept running beside the page in front.
    val stripGroup = tab?.groupId != null
    val stripPrev = tab?.let { model.neighbor(-1, stripGroup) }
    val stripNext = tab?.let { model.neighbor(1, stripGroup) }

    // The bar's form (folded, low, floating Back) for a tab: the form it has, or would have, in front. The mini bar
    // stays as it is across a swipe (only the Start Page always shows its toolbar row).
    fun formOf(t: BrowserTab?, front: Boolean): BarForm? {
        if (t == null) return null
        // In front: the bar as it is. Beside it: the bar that tab had last time (or this one's, if never shown).
        // A tab never shown in front: a page with pinned controls arrives slim (as a switch to it would), others as the bar is.
        val folded = if (front) minimized else (t.barFolded ?: (minimized || (t.pinnedBottom == true && slimOnPinned)))
        val pinned = if (front) pinnedBottom else t.pinnedBottom == true
        return tabBarForm(t.isBlank && !findOpen, folded, pinned, slimOnPinned, store.settings.barCompact && !plan.docked,
            t.canGoBack, store.settings.barFloatingBack && !plan.docked)
    }
    val formTarget = formOf(tab, front = true) ?: BarForm(0f, 0f, 0f, 0f)
    val formRest = remember { mutableStateOf(formTarget) }
    LaunchedEffect(formTarget) {
        val from = formRest.value
        if (from != formTarget) {
            androidx.compose.animation.core.animate(0f, 1f, animationSpec = spring(dampingRatio = 1f, stiffness = 380f)) { t, _ ->
                formRest.value = lerpForm(from, formTarget, t)
            }
        }
    }
    // During a tab swipe the whole bar follows it, from this tab's form to the incoming tab's; otherwise it rests.
    // Read through a derived state: the bar recomposes when the form changes, not on every move of a swipe
    // between two tabs with the same form.
    val formNowState = androidx.compose.runtime.rememberUpdatedState(formTarget)
    val prevForm = formOf(swipe.prevTab, front = false)
    val nextForm = formOf(swipe.nextTab, front = false)
    val prevFormState = androidx.compose.runtime.rememberUpdatedState(prevForm)
    val nextFormState = androidx.compose.runtime.rememberUpdatedState(nextForm)
    val barForm = remember {
        androidx.compose.runtime.derivedStateOf {
            // Every input is read every time, not only inside the swipe branch: a reader (the bar) records the inputs
            // it saw, and if the value didn't change when a swipe began (it starts at the same form) it would never
            // hear about the finger moving. That made the bar follow some swipes and not others.
            val active = swipe.active; val settling = swipe.settling; val x = swipe.x
            val rest = formRest.value; val prev = prevFormState.value; val next = nextFormState.value
            if (active && !settling) swipeForm(x, swipe.widthPx, rest, prev, next) else rest
        }
    }
    // Docked: the bar follows a fold made any other way (a tab's own fold, the Start Page) when no scroll is moving it.
    LaunchedEffect(minimized, homeMode, plan.docked) {
        if (!plan.docked || dockSettleJob?.isActive == true) return@LaunchedEffect
        val target = if (minimized && !homeMode) 1f else 0f
        if (dock.value != target) dock.animateTo(target, spring(dampingRatio = 0.9f, stiffness = 420f))
        dockSettled = target
    }
    // With the address bar on top the page starts below it (a site's own fixed header sits under the bar, not behind
    // it), following the bar as it folds, slides away or is hidden.
    val topBarShown = plan.top && tab != null && !findOpen
    val topGone = if (!topBarShown) 1f else maxOf(hideP.value, if (plan.docked) dockSettled else 0f)
    val pageTop = if (inPip) 0.dp else if (!topBarShown || chromeTopPx == 0) statusInset
        else maxOf(statusInset, with(density) { (chromeTopPx * (1f - topGone)).toDp() })
    /** A swipe switched tabs: the bar rests where the swipe took it (the new tab's form). */
    fun landChrome(dir: Int) {
        val t = model.neighbor(dir, model.current?.groupId != null) ?: return
        detachRest.floatValue = if (t.isBlank && !findOpen) 1f else 0f
        formOf(t, front = false)?.let { formRest.value = it.copy(home = detachRest.floatValue) }
        // The tab arrives with exactly the bar the swipe morphed into: its own fold and pinned state, set now (the
        // same frame), not recomputed after landing.
        if (!t.isBlank) landedBar(t.barFolded ?: (if (t.pinnedBottom == true && slimOnPinned) true else null), t.pinnedBottom, minimized)
            .let { (f, p) -> minimized = f; pinnedBottom = p }
        lastSwitch[0] = SystemClock.uptimeMillis()
    }
    // Until the new page says its colour, the last one stays up rather than flashing to another.
    var lastColor by remember { mutableStateOf<Color?>(null) }
    val said = (tab?.pageColor ?: tab?.themeColor)?.let { Color(it) }
    // In dark mode a light site is darkened on screen (see the engine's settings), so don't paint it light.
    val shownColor = said?.let { if (c.isDark && it.luminance() > 0.55f) Color(0xFF121212) else it }
    if (shownColor != null && shownColor != lastColor) lastColor = shownColor
    val pinnedColor by androidx.compose.animation.animateColorAsState(
        lastColor ?: c.background, androidx.compose.animation.core.tween(260), label = "pageColor",
    )
    // Over such a page the bar doesn't sample the page live: it frosts the margin's own colour.
    val solid = com.example.liquidsurf.ui.glass.rememberSolidBackdrop(pinnedColor)

    // Tab switches normally reset the bar to expanded — except a swipe-switch, which keeps the
    // bar exactly as it was (so swiping through tabs with the bar minimized stays minimized).
    var keepBarOnSwitch by remember { mutableStateOf(false) }
    LaunchedEffect(tab?.id) {
        // Each tab comes back with the bar it had (a swipe already set it as it landed); one never shown yet: a tab
        // that needs the slim bar arrives slim, the others open the bar as before.
        if (!keepBarOnSwitch) {
            minimized = model.current?.barFolded ?: (slimOnPinned && model.current?.pinnedBottom == true)
            lastSwitch[0] = SystemClock.uptimeMillis()
        }
        keepBarOnSwitch = false
    }
    // Remember the bar with the tab in front, whenever it changes.
    LaunchedEffect(tab, minimized) { tab?.takeIf { !it.isBlank }?.barFolded = minimized }

    // Copy the page area of the screen (above the floating bar) — exact pixels, async, no hitch.
    // Never while the page flies to its card: the copy would hold the tab view and the flying picture itself.
    val blockSnaps = rememberUpdatedState(overlayActive || libraryOpen || downloadsOpen || model.switcherOpen || reveal.active)
    fun takeShot(full: Boolean, force: Boolean = false) {
        val t = model.current
        val window = view.context.findActivityWindow()
        val w = view.width
        val top = with(density) { pageTop.roundToPx() }
        // The copy of the screen stops above the bar (the bar would be in it otherwise); on the Start Page the bar
        // sits higher. Wherever the bar's bottom part really begins, if that is higher still (a tab bar, docked).
        val legacy = rootH - with(density) { (navInset + BarMargin * 2 + (if (t?.isBlank == true) 160.dp else 112.dp)).roundToPx() }
        val bottom = when {
            chromeBottomTopPx <= 0 -> legacy
            plan.top -> chromeBottomTopPx
            else -> minOf(legacy, chromeBottomTopPx)
        }
        if (t == null || blockSnaps.value || window == null || w <= 0 || bottom - top < 80) return
        if (t.isBlank) {
            val bmp = Bitmap.createBitmap(w, bottom - top, Bitmap.Config.ARGB_8888)
            runCatching {
                android.view.PixelCopy.request(window, android.graphics.Rect(0, top, w, bottom), bmp, { r ->
                    if (r == android.view.PixelCopy.SUCCESS) t.adoptScreenShot(bmp)
                }, android.os.Handler(android.os.Looper.getMainLooper()))
            }
            return
        }
        // A web page: the picture spans the whole page area, the same size and place as the live page, so a swipe
        // lines up with it exactly and nothing jumps when the live page takes over.
        val fullH = rootH - top
        val key = t.shotKeyNow(w, fullH)
        if (!force && t.pageShot != null && t.shotKey == key) return        // nothing changed since the last full picture
        val upper = Bitmap.createBitmap(w, bottom - top, Bitmap.Config.ARGB_8888)
        runCatching {
            android.view.PixelCopy.request(window, android.graphics.Rect(0, top, w, bottom), upper, { r ->
                if (r != android.view.PixelCopy.SUCCESS || model.current !== t) return@request
                val drawBand = full && !swipe.active && !model.switcherOpen && t.webView.isAttachedToWindow
                val loc = IntArray(2).also { t.webView.getLocationInWindow(it) }
                t.adoptScreenShot(composeShot(upper, w, fullH, if (drawBand) { c -> t.webView.draw(c) } else null, loc[1] - top),
                    if (drawBand) key else null)
            }, android.os.Handler(android.os.Looper.getMainLooper()))
        }
    }
    snapper[0] = { takeShot(full = false) }
    fullSnapper[0] = { takeShot(full = true) }
    // A page that keeps drawing in place (video sites, feeds, pages that render late) changes without its address or
    // scroll changing: its picture is refreshed every few seconds while it rests, so a back swipe or the tab view
    // shows it as it last looked, not half-drawn.
    LaunchedEffect(tab?.id) {
        while (true) {
            kotlinx.coroutines.delay(2500)
            val t = model.current ?: continue
            val resting = !t.isBlank && !t.loading && !swipe.active && !navSwipe.active && !reveal.active && !model.switcherOpen &&
                !overlayActive && SystemClock.uptimeMillis() - lastActive[0] > 1200 &&
                lifeOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
            if (resting) takeShot(full = true, force = true)
        }
    }
    // The page's picture is taken as the flight starts (before anything else is drawn), and the tab view takes over
    // at full the moment the picture reaches the card.
    // The picture that flies: the whole screen below the status bar exactly as it is (the bar, the Start Page's
    // feed, everything), copied as the flight starts; nothing of the tab view or the flight shows until it is in,
    // so it never catches them, and nothing under it is seen moving. The card's own picture is taken too.
    reveal.onStart = {
        reveal.tabId = model.current?.id
        flightShot = null; flightReady = false; flightFull = true
        val window = view.context.findActivityWindow()
        val w = view.width
        val top = with(density) { pageTop.roundToPx() }
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>().also { flightGate = it }
        if (window != null && w > 0 && rootH - top > 80) {
            val bmp = Bitmap.createBitmap(w, rootH - top, Bitmap.Config.ARGB_8888)
            runCatching {
                android.view.PixelCopy.request(window, android.graphics.Rect(0, top, w, rootH), bmp, { r ->
                    if (r == android.view.PixelCopy.SUCCESS) {
                        bmp.prepareToDraw(); flightShot = bmp
                        // The card it lands in shows this same picture, so nothing changes at the hand-off.
                        val flyer = model.tabs.firstOrNull { it.id == reveal.tabId }
                        if (flyer != null) {
                            val k = (900f / bmp.width).coerceAtMost(1f)
                            val small = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true) else bmp
                            if (flyer.isBlank) com.example.liquidsurf.web.TabPreviews.startShot = small else flyer.thumbnail = small
                        }
                    }
                    flightReady = true; gate.complete(Unit)
                }, android.os.Handler(android.os.Looper.getMainLooper()))
            }.onFailure { flightReady = true; gate.complete(Unit) }
        } else { flightReady = true; gate.complete(Unit) }
        // Never held up for long: without a copy the page's own picture flies instead.
        morphScope.launch { kotlinx.coroutines.delay(160); flightReady = true; gate.complete(Unit) }
        snapper[0]?.invoke()
    }
    reveal.awaitStart = { flightGate?.await() }
    reveal.handOver = { switcherShown.snapTo(1f) }

    Box(Modifier.fillMaxSize().background(c.background).onGloballyPositioned { rootH = it.size.height }) {
        Box(
            Modifier
                .fillMaxSize(),
        ) {
            // Web content (the Chromium engine). It's the glass backdrop, but painted natively
            // (glassSourceLive) — the bottom bar refracts a throttled snapshot, not a per-frame
            // recording of the live WebView, which is what made pages flicker.
            Box(Modifier.fillMaxSize().glassSourceLive(backdrop, c.background)) {
                // Under the page: the picture of the page a back swipe goes to.
                NavSwipeUnder(navSwipe, pageTop, c.background)
                // The live page — never wrapped in a graphics layer/offset, so the WebView
                // renders natively and doesn't flicker. The swipe gesture lives here, but the
                // visible sliding is drawn by the snapshot pager below, not by moving this.
                Box(
                    Modifier
                        .fillMaxSize()
                        // Slide the live page only while swiping (page is static → no flicker).
                        .then(
                            // Only moved, side by side with its neighbours (live pages beside it in the strip,
                            // pictures for the rest): no scale and no fade, which would need an offscreen buffer.
                            if (swipe.active) Modifier.graphicsLayer { translationX = swipe.x } else Modifier,
                        )
                        // A back swipe moves the page with the finger (a soft shadow on its edge); forward, a little aside.
                        .then(
                            if (navSwipe.active) Modifier.graphicsLayer {
                                translationX = navSwipe.pageShift(size.width)
                                // Only this page moves: the neighbouring tabs laid out beside it stay out of sight.
                                clip = true
                                if (!navSwipe.forward && navSwipe.progress.value > 0.001f) { shadowElevation = 24.dp.toPx(); shape = androidx.compose.ui.graphics.RectangleShape }
                            } else Modifier,
                        )
                        // Docked bar on top sliding with the scroll: the page moves up with it (its room is only
                        // changed once the bar settles, so the page isn't laid out again on every frame).
                        .then(
                            if (dockMoving) Modifier.graphicsLayer {
                                translationY = -(dock.value - dockSettled) * (chromeTopPx - statusInset.toPx()).coerceAtLeast(0f)
                            } else Modifier,
                        ),
                ) {
                    if (tab != null) {
                        WebViewHost(
                            tab = tab,
                            accentArgb = c.accent.toArgb(),
                            bgArgb = c.background.toArgb(),
                            onScroll = { dy, atTop ->
                                scrollPulse.tryEmit(Unit)
                                lastActive[0] = SystemClock.uptimeMillis()
                                if (SystemClock.uptimeMillis() - lastSwitch[0] < 900) return@WebViewHost
                                val nowMs = SystemClock.uptimeMillis().toFloat()
                                val dt = (nowMs - scrollSpeed[1]).coerceAtLeast(1f)
                                scrollSpeed[0] = if (dt > 100f) dy / dt else scrollSpeed[0] * 0.6f + (dy / dt) * 0.4f
                                scrollSpeed[1] = nowMs
                                val passed = if (atTop) 0f else scrollGate.feed(dy.toFloat())
                                // Docked: the bars move with the page, in proportion (past the dead zone), and settle
                                // once the finger is up and the page has stopped.
                                if (plan.docked && !homeMode && store.settings.hideBarOnScroll && !model.locked) {
                                    val range = maxOf(chromeBottomH, if (plan.top) chromeTopPx else 0).toFloat()
                                    dockSettleJob?.cancel()
                                    if (dy != 0) dockLastDy[0] = dy.toFloat()
                                    if (atTop || passed != 0f) {
                                        val next = dockFollow(dock.value, passed, range, atTop)
                                        dockScope.launch { dock.snapTo(next) }
                                    }
                                    dockSettleJob = dockScope.launch {
                                        kotlinx.coroutines.delay(140)
                                        // Still holding the page: it settles when the finger lifts (onTouchState).
                                        if ((tab?.webView as? com.example.liquidsurf.web.KeepAliveWebView)?.touching == true) return@launch
                                        settleDock()
                                    }
                                    return@WebViewHost
                                }
                                scrollFold(atTop, passed, slimNow.value, store.settings.hideBarOnScroll, store.settings.barExpandOnTap)?.let { minimized = it }
                            },
                            // Start below the status bar so the top of a page is never hidden under it. The room for
                            // a pinned bar is each page's own, so the page coming in keeps its size.
                            modifier = Modifier.fillMaxSize().padding(top = pageTop).then(pipFrameLayout(com.example.liquidsurf.web.WebHostBridge.pipFrame.value)),
                            prev = stripPrev,
                            next = stripNext,
                            bottomOf = { t -> if (t === tab) pageBottomPx else if (slimBarFor(t)) slimBottomPx else 0 },
                        )
                        // The remembered picture over a page that is still loading; it fades once the page has drawn.
                        val restored = latestNonNull(tab.restoredShot)
                        AnimatedVisibility(tab.restoredShot != null, enter = androidx.compose.animation.EnterTransition.None, exit = fadeOut(tween(220))) {
                            if (restored != null) androidx.compose.foundation.Image(
                                remember(restored) { restored.asImageBitmap() }, null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize().padding(top = pageTop),
                            )
                        }
                        // Offline with a remembered page: keep showing it, with a way to retry.
                        if (tab.restoredShot != null && tab.loadError != null) {
                            Box(Modifier.fillMaxSize().padding(top = pageTop + 10.dp), contentAlignment = Alignment.TopCenter) {
                                Text(
                                    "Offline · Try Again", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = Color.White,
                                    modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.7f))
                                        .clickable { tab.loadError = null; tab.webView.reload() }.padding(horizontal = 18.dp, vertical = 10.dp),
                                )
                            }
                        }
                        val failure = tab.loadError?.takeIf { tab.restoredShot == null }
                        if (failure != null && !tab.isBlank) {
                            ErrorPage(tab.url, failure, onRetry = { tab.loadError = null; tab.webView.reload() }, modifier = Modifier.padding(top = pageTop),
                                onInsecure = if (tab.insecureUrl != null) ({ tab.openInsecure() }) else null)
                        }
                        tab.authPrompt?.let { AuthDialog(it) { tab.authPrompt = null } }
                        // The start page sits over a blank tab.
                        // The margin under a page whose controls are pinned to the bottom (the slim bar sits on it):
                        // part of that page, so it slides with it in a swipe instead of popping in or out on landing.
                        listOf(stripPrev to -1, tab to 0, stripNext to 1).forEach { (t, side) ->
                            if (t == null || (side != 0 && t === tab)) return@forEach
                            val h = if (side == 0) pageBottom else if (slimBarFor(t)) navInset + BarMargin + 48.dp else 0.dp
                            if (h > 0.dp) Box(
                                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(h)
                                    .graphicsLayer { translationX = side * size.width }
                                    .background(if (side == 0) pinnedColor else (t.pageColor ?: t.themeColor)?.let { Color(it) } ?: c.background),
                            )
                        }
                        // Start Pages are drawn live, like loaded web pages in the strip: the one in front, and the
                        // Start Page of each neighbouring tab beside it (a screen to the left or right, moving with the
                        // page during a swipe). Keyed by tab, so when a swipe lands the neighbour simply becomes the
                        // front page: the same composition, nothing rebuilt or redrawn from scratch.
                        startPageSlots(tab, stripPrev, stripNext).forEach { (t, side) ->
                            androidx.compose.runtime.key(t.id) {
                                Box(Modifier.fillMaxSize().graphicsLayer { translationX = side * size.width }) {
                                    StartPage(
                                        // Room for the one-line bar (its pill and the round buttons) and a little air above it.
                                bottomInset = navInset + plan.bottomRoom(home = true).dp + 16.dp,
                                        topInset = pageTop - statusInset,
                                        bookmarks = store.library.bookmarks,
                                        onOpen = { t.openTapped(it) },
                                        onSearch = { omniOpen = true },
                                        onOpenLibrary = { libraryOpen = true },
                                        onOpenNewTab = { model.newTab(url = it, select = true, opener = t) },
                                        feed = feed,
                                        backdrop = backdrop,
                                        // Clipped: its background wash must not spill over the page beside it.
                                        modifier = Modifier.fillMaxSize().clipToBounds(),
                                        preview = side != 0,
                                    )
                                }
                            }
                        }
                    }
                }

                // Over the page: the page ahead coming in, and the picture over a page that has just landed.
                NavSwipeOver(navSwipe, pageTop, c.background)
                // The sliding pager covers the live page only while a swipe is in progress.
                if (swipe.active) {
                    Box(Modifier.padding(top = pageTop)) { PageSwipePager(state = swipe, background = c.background) }
                }
            }

            // Scroll-edge wash under the status bar.
            if (!inPip) Box(
                Modifier
                    .fillMaxWidth()
                    .height(statusInset + 14.dp)
                    .background(Brush.verticalGradient(listOf(c.background, c.background.copy(alpha = 0.7f), Color.Transparent))),
            )
            // Soft wash behind the bottom chrome.
            // (The margin under a page with pinned controls belongs to that page: drawn with it in the moving box.)
            if (pageBottom == 0.dp && !inPip)
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(navInset + 96.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, c.background.copy(alpha = 0.05f), c.background.copy(alpha = 0.14f)))),
            )

            // Bottom Safari-style chrome (hidden while the find bar is up).
            // Behind an address bar at the top: the page's own top colour, so the bar sits in its header, not on black.
            if (plan.top && tab != null && !tab.isBlank && !inPip) {
                val back by androidx.compose.animation.animateColorAsState(tab.topColor?.let { Color(it) } ?: c.background, Motion.standard(), label = "topBacking")
                Box(Modifier.fillMaxWidth().height(pageTop).background(back))
            }
            AnimatedVisibility(
                tab != null && model.locked,
                enter = fadeIn(Motion.quick()) + slideInVertically(Motion.soft()) { it / 2 },
                exit = fadeOut(Motion.quick()) + slideOutVertically(Motion.quick()) { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                latestNonNull(tab)?.let { t ->
                    LockedBar(t, backdrop) {
                        com.example.liquidsurf.web.WebHostBridge.authenticate?.invoke { ok -> if (ok) model.unlockTab() } ?: model.unlockTab()
                    }
                }
            }
            if (tab != null && !findOpen && !hidingOn && !model.locked && !inPip) {
                // The bar as one piece at the bottom, or (address bar on top) a top part and the buttons at the bottom.
                @Composable
                fun chromePart(part: BarPart, partModifier: Modifier) = BottomChrome(
                    plan = plan,
                    part = part,
                    dockSlide = if (plan.docked) ({ dock.value }) else null,
                    tab = tab,
                    model = model,
                    // Always the live glass; over a page with pinned controls its page colour is laid over it by the
                    // bar's form (see flatColor), so changing between the two blends instead of switching.
                    backdrop = backdrop,
                    flatColor = {
                        if (slim) pinnedColor
                        else (if (swipe.x < 0f) swipe.nextTab else swipe.prevTab)?.let { n -> (n.pageColor ?: n.themeColor)?.let { Color(it) } } ?: pinnedColor
                    },
                    slim = slim,
                    swipe = swipe,
                    minimized = minimized || homeMode,
                    detach = detach,
                    form = barForm,
                    chromeTint = (if (plan.top && part == BarPart.ADDRESS) tab.topColor ?: tab.themeColor else tab.themeColor)?.let { Color(it) },
                    topFlat = if (plan.top && part == BarPart.ADDRESS) ({ topBacking(tab) }) else null,
                    // Tapping the single-line bar opens it up; tapping the open bar's address starts typing.
                    onOpenOmni = { if (minimized && !homeMode) { openedByTap = true; minimized = false } else omniOpen = true },
                    onOpenTabs = {
                        if (!reveal.active && snapper[0] != null) {
                            // The Tabs button: the same flight as the swipe up, the page settling into its card.
                            reveal.open(morphScope) { model.switcherOpen = true }
                        } else {
                            // The screen copy (asynchronous, on the GPU) gives the card its picture. Drawing the page in
                            // software here took a whole frame or two right as the switcher opened: only without a copier.
                            val copy = snapper[0]
                            if (!reveal.active) { if (copy != null) copy() else tab.capture() }
                            model.switcherOpen = true
                        }
                    },
                    onNewTab = { model.newTab(select = true) },
                    onHold = { held = it },
                    onSitePanel = { sitePanelOpen = true },
                    reveal = reveal,
                    onAction = { a ->
                        when (a) {
                            com.example.liquidsurf.data.BarAction.READER -> tab.toggleReader()
                            com.example.liquidsurf.data.BarAction.FIND -> { findOpen = true; com.example.liquidsurf.data.Usage.feature("find") }
                            com.example.liquidsurf.data.BarAction.TRANSLATE -> translatePage(tab, store.settings.translateLang)
                            com.example.liquidsurf.data.BarAction.DESKTOP -> tab.toggleDesktopSite()
                            com.example.liquidsurf.data.BarAction.DOWNLOADS -> downloadsOpen = true
                            com.example.liquidsurf.data.BarAction.HISTORY -> libraryOpen = true
                            com.example.liquidsurf.data.BarAction.PRIVATE -> model.newTab(incognito = true, select = true)
                            com.example.liquidsurf.data.BarAction.READ_ALOUD -> com.example.liquidsurf.web.PageSpeaker.toggle(tab, tab.webView.context, Languages.effective(store.settings.appLanguage))
                            com.example.liquidsurf.data.BarAction.SITE_PANEL -> if (!tab.isBlank) sitePanelOpen = true
                            else -> {}
                        }
                    },
                    onSwipeBegin = { withinGroup -> beginSwipe(withinGroup) },
                    onSwipeTab = { dir -> keepBarOnSwitch = true; landChrome(dir); model.switchRelative(dir, withinGroup = model.current?.groupId != null) },
                    onMenu = { menuOpen = true },
                    onHide = { if (canSlideHide(plan.docked, homeMode, model.locked, findOpen, store.settings.barSwipeHide)) chromeHidden = true },
                    // Watched, never consumed: the tab bar's own drags, scrolls and the buttons work as before.
                    modifier = partModifier.fingerOn { down -> barTouching = down; if (!down) barLifts++ },
                )
                // Slide to hide: each part leaves by its own screen edge.
                fun hideMod(up: Boolean) = Modifier.graphicsLayer {
                    val h = hideP.value
                    translationY = h * (size.height + 40.dp.toPx()) * (if (up) -1f else 1f)
                    alpha = (1f - h * 1.2f).coerceIn(0f, 1f)
                }
                if (plan.top) {
                    chromePart(BarPart.ADDRESS, Modifier.align(Alignment.TopCenter).onGloballyPositioned { chromeTopPx = it.size.height }.then(hideMod(true)))
                    chromePart(BarPart.BUTTONS, Modifier.align(Alignment.BottomCenter).onGloballyPositioned { chromeBottomTopPx = it.positionInRoot().y.roundToInt(); chromeBottomH = it.size.height }.then(hideMod(false)))
                } else {
                    chromePart(BarPart.ALL, Modifier.align(Alignment.BottomCenter).onGloballyPositioned { chromeBottomTopPx = it.positionInRoot().y.roundToInt(); chromeBottomH = it.size.height }.then(hideMod(false)))
                }
                // Read through a derived state: the screen recomposes when the handle comes or goes, not on
                // every frame of the hide spring (the bar's own movement is read in its graphics layer).
                if (handleShown.value || barIsHidden) {
                    ChromeHandle(
                        visible = barIsHidden,
                        backdrop = backdrop,
                        onShow = { chromeHidden = false },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                // (The Start Page has no separate search bar any more: its bar is the same one-line bar, above.)
            }

            // Video controls: a chip above the bar while the page plays something; the controls open from it.
            // Never negative: in the picture-in-picture window the screen is smaller than where the bar was measured.
            val aboveBar = with(density) { (rootH - (if (chromeBottomTopPx > 0) chromeBottomTopPx else rootH)).coerceAtLeast(0).toDp() }
            AnimatedVisibility(
                tab != null && tab.pageMedia != null && !mediaOpen && !model.locked && !hidingOn && !findOpen && !homeMode && !inPip,
                enter = fadeIn(Motion.quick()) + scaleIn(Motion.soft(), initialScale = 0.7f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f)),
                exit = fadeOut(Motion.quick()) + scaleOut(Motion.quick(), targetScale = 0.7f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f)),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = aboveBar + 8.dp),
            ) { latestNonNull(tab)?.let { t -> MediaChip(t, backdrop) { mediaOpen = true } } }
            // Highlights: colours and Note by selected text; a tapped highlight can change colour, take a note or go.
            val selNow = tab?.textSelection
            val tappedNow = tab?.tappedMark?.let { id -> com.example.liquidsurf.data.Highlights.all.firstOrNull { it.id == id } }
            val popShown = tab != null && !tab.incognito && !tab.isBlank && (selNow != null || tappedNow != null) && !model.locked && !hidingOn && noteFor == null && !inPip
            val popAt = if (!popShown) null else {
                val gap = with(density) { 10.dp.toPx() }
                val limit = (if (chromeBottomTopPx > 0) chromeBottomTopPx else rootH).toFloat()
                if (selNow != null) popPlace(selNow, view.width / selNow.viewport, with(density) { pageTop.toPx() }, view.width.toFloat(), limit, popSize.first, popSize.second, gap)
                else ((view.width - popSize.first) / 2f) to (limit - popSize.second - gap * 2)
            }
            val shownAt = latestNonNull(popAt)
            val shownTapped = latestNonNull(tappedNow.takeIf { popShown })
            AnimatedVisibility(popShown, enter = fadeIn(Motion.quick()), exit = fadeOut(tween(130))) {
                val t = latestNonNull(tab)
                if (t != null && shownAt != null) HighlightPop(
                    backdrop, shownAt.first, shownAt.second, chosen = if (selNow == null) shownTapped?.color else null, editing = selNow == null && shownTapped != null,
                    onColor = { i ->
                        if (selNow != null) {
                            com.example.liquidsurf.data.Highlights.add(newHighlight(t, selNow, i))
                            t.webView.evaluateJavascript(com.example.liquidsurf.web.HighlightJs.CLEAR_SELECTION, null); t.textSelection = null
                        } else if (tappedNow != null) { com.example.liquidsurf.data.Highlights.update(tappedNow.id, color = i); t.tappedMark = null }
                    },
                    onNote = { noteFor = selNow to (if (selNow == null) tappedNow?.id else null) },
                    onDelete = tappedNow?.let { h -> {
                        Confirm.ask("Delete Highlight?", h.text.take(80), "Delete") { com.example.liquidsurf.data.Highlights.remove(h.id) }
                        t.tappedMark = null
                    } },
                    onSize = { w, h -> popSize = w to h },
                )
            }
            val shownNote = latestNonNull(noteFor)
            AnimatedVisibility(noteFor != null && tab != null, enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 460f), initialScale = 0.92f), exit = fadeOut(tween(110))) {
                val t = latestNonNull(tab)
                if (shownNote != null && t != null) {
                    val (sel, id) = shownNote
                    val existing = id?.let { i -> com.example.liquidsurf.data.Highlights.all.firstOrNull { it.id == i } }
                    NoteDialog(backdrop, sel?.text ?: existing?.text.orEmpty(), existing?.note.orEmpty(), onDismiss = { noteFor = null }) { note ->
                        if (sel != null) {
                            com.example.liquidsurf.data.Highlights.add(newHighlight(t, sel, 0, note))
                            t.webView.evaluateJavascript(com.example.liquidsurf.web.HighlightJs.CLEAR_SELECTION, null); t.textSelection = null
                        } else if (existing != null) com.example.liquidsurf.data.Highlights.update(existing.id, note = note)
                        t.tappedMark = null
                        noteFor = null
                    }
                }
            }
            AnimatedVisibility(
                tab != null && tab.readerMode && !readerSheetOpen && !model.locked && !hidingOn && !findOpen && !inPip,
                enter = fadeIn(Motion.quick()) + scaleIn(Motion.soft(), initialScale = 0.7f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)),
                exit = fadeOut(Motion.quick()) + scaleOut(Motion.quick(), targetScale = 0.7f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)),
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = aboveBar + 8.dp),
            ) { ReaderChip(backdrop) { readerSheetOpen = true } }
            latestNonNull(tab)?.let { t ->
                ReaderSheet(readerSheetOpen && tab != null, t, backdrop, bottom = aboveBar + 8.dp) { readerSheetOpen = false }
                MediaPanel(mediaOpen && tab != null, t, backdrop, bottom = aboveBar + 8.dp) { mediaOpen = false }
            }
            // Hide Items: the picker's own bar at the bottom while you tap things on the page.
            AnimatedVisibility(
                tab != null && hidingOn,
                enter = fadeIn(Motion.quick()) + slideInVertically(Motion.soft()) { it / 2 },
                exit = fadeOut(Motion.quick()) + slideOutVertically(Motion.quick()) { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) { latestNonNull(tab)?.let { t -> HideItemsBar(t, backdrop) { hidingOn = false } } }
            // Find-on-page bar, at the top.
            if (tab != null && findOpen) {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                    FindBar(
                        tab = tab,
                        backdrop = backdrop,
                        onClose = {
                            tab.clearFind()
                            findOpen = false
                        },
                    )
                }
            }
        }

        // Omnibar overlay.
        AnimatedVisibility(
            omniOpen,
            enter = fadeIn(tween(160)) + slideInVertically(spring(dampingRatio = 0.82f, stiffness = 520f)) { it / 3 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(170)) { it / 3 },
        ) {
            OmniBar(
                initialText = tab?.let { if (it.isBlank) "" else it.url } ?: "",
                backdrop = backdrop,
                onSubmit = { text ->
                    omniOpen = false
                    tab?.load(text)
                },
                onDismiss = { omniOpen = false },
            )
        }

        // The site panel, from the site icon in the address bar.
        val panelAppear by androidx.compose.animation.core.animateFloatAsState(if (sitePanelOpen) 1f else 0f, Motion.soft(), label = "sitePanel")
        if ((sitePanelOpen || panelAppear > 0.01f) && tab != null && !tab.isBlank) {
            Box(Modifier.fillMaxSize().blockTouches(!sitePanelOpen)) {
                SitePanel(
                    tab = tab, backdrop = backdrop, appear = { panelAppear },
                    onFind = { findOpen = true },
                    onSiteSettings = { sitePanelOpen = false; siteSettingsOpen = true },
                    onDismiss = { sitePanelOpen = false },
                    onHideItems = { hidingOn = true },
                    onMediaControls = { mediaOpen = true },
                    onReport = { settingsPage = "report"; settingsOpen = true },
                    top = if (plan.top) with(density) { chromeTopPx.toDp() } else null,
                )
            }
        }
        androidx.activity.compose.BackHandler(enabled = sitePanelOpen) { sitePanelOpen = false }

        // ••• menu sheet. The scrim fades uniformly; the card itself scales from the ••• corner.
        AnimatedVisibility(menuOpen, enter = fadeIn(tween(150)), exit = fadeOut(tween(130))) {
            MenuSheet(
                tab = tab,
                model = model,
                backdrop = backdrop,
                onDismiss = { menuOpen = false },
                onSettings = { menuOpen = false; settingsOpen = true },
                onLibrary = { menuOpen = false; libraryOpen = true },
                onDownloads = { menuOpen = false; downloadsOpen = true },
                onFind = { menuOpen = false; findOpen = true; com.example.liquidsurf.data.Usage.feature("find") },
                onSiteSettings = { menuOpen = false; siteSettingsOpen = true },
                onRecent = { menuOpen = false; recentOpen = true },
            )
        }

        // Site permission prompt (camera / mic / location).
        // While it fades out it keeps showing the question it asked, and takes no second answer.
        val shownPrompt = latestNonNull(sitePrompt)
        AnimatedVisibility(sitePrompt != null, enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 460f), initialScale = 0.92f), exit = fadeOut(tween(110)),
            modifier = Modifier.blockTouches(sitePrompt == null)) {
            if (shownPrompt != null) SitePromptDialog(shownPrompt, backdrop) { tab?.sitePrompt = null }
        }
        // A link whose app is installed: there, or here.
        val shownOffer = latestNonNull(tab?.appOffer)
        AnimatedVisibility(tab?.appOffer != null, enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 460f), initialScale = 0.92f), exit = fadeOut(tween(110)),
            modifier = Modifier.blockTouches(tab?.appOffer == null)) {
            if (shownOffer != null) androidx.compose.runtime.key(shownOffer) { AppOfferDialog(shownOffer, backdrop) }
        }
        AnimatedVisibility(recentOpen, enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 460f), initialScale = 0.92f), exit = fadeOut(tween(110))) {
            RecentlyClosedDialog(model.recentlyClosed.toList(), backdrop, onOpen = { model.reopenClosed(it) }) { recentOpen = false }
        }
        AnimatedVisibility(siteSettingsOpen, enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 460f), initialScale = 0.92f), exit = fadeOut(tween(110))) {
            val siteHost = displayHost(tab?.url ?: "")
            val adsBefore = remember { com.example.liquidsurf.web.SitePrefs.get(siteHost, com.example.liquidsurf.web.SitePrefs.ADS) }
            SiteSettingsDialog(host = siteHost, backdrop = backdrop, onCleared = { tab?.webView?.reload() }) {
                siteSettingsOpen = false; tab?.applyZoom()
                // Ads switched on or off for this site: reload so it shows.
                if (com.example.liquidsurf.web.SitePrefs.get(siteHost, com.example.liquidsurf.web.SitePrefs.ADS) != adsBefore) tab?.webView?.reload()
            }
        }

        // Settings — a full Chromium-style settings screen.
        AnimatedVisibility(
            settingsOpen,
            enter = fadeIn() + androidx.compose.animation.slideInVertically { it / 6 },
            exit = fadeOut() + androidx.compose.animation.slideOutVertically { it / 6 },
        ) {
            Box(Modifier.predictiveBackLook { if (settingsPage == null) settingsBack.value else 0f }) {
                SettingsScreen(
                    backProgress = { settingsBack.value },
                    model = model,
                    page = settingsPage,
                    onPage = { settingsPage = it },
                    onDownloads = { downloadsOpen = true },
                    onDismiss = { settingsOpen = false; settingsPage = null },
                )
            }
        }

        // Downloads — in-app list backed by the system download manager.
        AnimatedVisibility(
            downloadsOpen,
            enter = fadeIn() + androidx.compose.animation.slideInVertically { it / 6 },
            exit = fadeOut() + androidx.compose.animation.slideOutVertically { it / 6 },
        ) {
            Box(Modifier.predictiveBackLook { downloadsBack.value }) { DownloadsSheet(onDismiss = { downloadsOpen = false }) }
        }

        // Library (bookmarks + history) — a full screen.
        AnimatedVisibility(
            libraryOpen,
            enter = fadeIn() + androidx.compose.animation.slideInVertically { it / 6 },
            exit = fadeOut() + androidx.compose.animation.slideOutVertically { it / 6 },
        ) {
            Box(Modifier.predictiveBackLook { libraryBack.value }) {
                LibrarySheet(
                    onOpenTab = { url, private -> libraryOpen = false; model.newTab(url = url, select = true, incognito = private) },
                    onOpen = { url ->
                        libraryOpen = false
                        openUrl(url)
                        // Without a connection, a saved reading-list page is shown instead.
                        val context = model.current?.webView?.context?.applicationContext
                        if (context != null && com.example.liquidsurf.data.Reader.offline(context)) {
                            com.example.liquidsurf.data.Reader.saved(context, url)?.let { html ->
                                model.current?.webView?.let { w -> w.postDelayed({ com.example.liquidsurf.data.Reader.show(w, url, html) }, 600) }
                            }
                        }
                    },
                    onDismiss = { libraryOpen = false },
                )
            }
        }

        // Long-press link menu. It keeps showing its link while it shrinks away (and takes no taps then).
        val shownLink = latestNonNull(linkUrl)
        AnimatedVisibility(
            linkUrl != null,
            enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = 440f), initialScale = 0.9f),
            exit = fadeOut(tween(120)) + scaleOut(tween(130), targetScale = 0.92f),
            modifier = Modifier.blockTouches(linkUrl == null),
        ) {
            if (shownLink != null) {
                val linkUrl = shownLink
                LinkContextMenu(
                    url = linkUrl,
                    backdrop = backdrop,
                    onOpenNewTab = { model.newTab(url = linkUrl, select = !com.example.liquidsurf.web.WebPrefs.openInBackground, opener = tab) },
                    onOpenIncognito = { model.newTab(url = linkUrl, select = !com.example.liquidsurf.web.WebPrefs.openInBackground, incognito = true) },
                    onCopy = {
                        val cb = tab?.webView?.context?.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cb?.setPrimaryClip(android.content.ClipData.newPlainText("url", com.example.liquidsurf.web.LinkCleaner.cleanIfEnabled(linkUrl ?: "")))
                    },
                    onShare = {
                        tab?.webView?.context?.let { ctx ->
                            val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, com.example.liquidsurf.web.LinkCleaner.cleanIfEnabled(linkUrl ?: ""))
                            }
                            ctx.startActivity(android.content.Intent.createChooser(i, "Share").apply {
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        }
                    },
                    more = linkActions(
                        tab = tab, model = model, link = linkUrl, library = store.library,
                        onPreview = { preview = it to (tab?.incognito == true) },
                    ),
                    onDismiss = { tab?.longPressedUrl = null },
                )
            }
        }

        held?.let { what ->
            val page = tab
            if (page == null) held = null
            else if (what == "address-copy") {
                // Holding the address bar set to "Copy Link" (Customize Toolbar): copied straight away.
                LaunchedEffect(what) {
                    if (!page.isBlank) {
                        page.webView.context.getSystemService(android.content.ClipboardManager::class.java)
                            ?.setPrimaryClip(android.content.ClipData.newPlainText("url", com.example.liquidsurf.web.LinkCleaner.cleanIfEnabled(page.url)))
                        localToast(page.webView.context, "Link copied", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    held = null
                }
            } else HoldMenu(what, page, openUrl = ::openUrl,
                // The address bar held at the top: its sheet comes down from under it (Back / Forward stay at the bottom).
                top = if (plan.top && what == "address") with(density) { chromeTopPx.toDp() } else null) { held = null }
        }
        preview?.let { (address, private) ->
            LinkPreview(address, private, onOpen = { preview = null; model.newTab(url = address, select = true, incognito = private) }) { preview = null }
        }

        // Full-screen tab switcher. While the page flies to or from its card the flight drives it (it is there,
        // fading and settling in behind, from the first pixel); otherwise it fades on its own.
        LaunchedEffect(model.switcherOpen) {
            if (model.switcherOpen) { if (switcherShown.value < 1f) switcherShown.animateTo(1f, tween(220)) }
            else if (reveal.active) switcherShown.snapTo(0f) else switcherShown.animateTo(0f, tween(200))
        }
        // Until the flight's picture is in, the tab view stays invisible (composed, so its cards are laid out).
        val switcherV = if (reveal.active) (if (flightReady) reveal.value else 0f) else switcherShown.value
        if (model.switcherOpen || switcherV > 0.001f) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { val v = switcherV; alpha = switcherAlpha(v); val k = switcherScale(v); scaleX = k; scaleY = k }
                    .predictiveBackLook { switcherBack.value },
            ) {
                TabSwitcher(
                    model = model,
                    backdrop = tabBackdrop,
                    onNewTab = {
                        model.newTab(select = true)
                        model.switcherOpen = false
                        omniOpen = true
                    },
                    onNewPrivateTab = {
                        model.newTab(incognito = true, select = true)
                        model.switcherOpen = false
                    },
                    onDone = {
                        // Back to the page in front: its picture grows from its card into the page.
                        val picked = model.current
                        if (picked != null && cardSpots[picked.id]?.isEmpty == false && !reveal.active && (picked.pageShot != null || picked.thumbnail != null)) {
                            reveal.tabId = picked.id
                            flightFull = false; flightShot = null; flightReady = true
                            reveal.close(morphScope) { switcherShown.snapTo(0f); model.switcherOpen = false }
                        } else model.switcherOpen = false
                    },
                    devices = syncCtl?.manager?.devices?.toList() ?: emptyList(),
                    onOpenRemote = { url -> model.newTab(url = url, select = true) },
                    hiddenCard = if (reveal.active) reveal.tabId else null,
                    onCardSpot = { id, r -> cardSpots[id] = r },
                )
            }
        }
        if (!model.switcherOpen && switcherV <= 0.001f && cardSpots.isNotEmpty()) SideEffect { cardSpots.clear() }

        // The page's picture on its way between the page and its card (above the tab view).
        // Drawn last of all, so nothing of the tab view (its ＋, search, bottom bar) is ever over it until the hand-off.
        if (reveal.active && flightReady) {
            val flying = model.tabs.firstOrNull { it.id == reveal.tabId }
            if (flying != null) {
                val p = reveal.value
                val whole = flightShot.takeIf { flightFull }
                val bmp = whole ?: if (flying.isBlank) com.example.liquidsurf.web.TabPreviews.startShot ?: flying.thumbnail else flying.pageShot ?: flying.thumbnail
                val img = remember(bmp) { bmp?.asImageBitmap() }
                val wPx = view.width.toFloat()
                val hPx = rootH.toFloat()
                val topPx = with(density) { pageTop.toPx() }
                // The whole screen below the status bar for the picture of it; else the page area above the bar.
                val barTop = if (whole != null) hPx
                    else if (chromeBottomTopPx > 0) chromeBottomTopPx.toFloat()
                    else hPx - with(density) { (navInset + BarMargin * 2 + (if (flying.isBlank) 160.dp else 112.dp)).toPx() }
                val from = pageRect(wPx, topPx, barTop)
                val k = switcherScale(p)
                val centre = androidx.compose.ui.geometry.Offset(wPx / 2f, hPx / 2f)
                // Its place in the tab view (a card, a group's cell, a card inside an open group). Not known yet (the view is
                // still laying out): the picture waits where it is instead of heading for the middle; still unknown late
                // in the flight, it fades softly.
                val spot = flightSpot(cardSpots[flying.id])
                val to = spot?.let { scaledAbout(it, centre, k) } ?: from
                val fade = flightAlpha(spot != null, p)
                TabMorphLayer(img, from, to, p, with(density) { 18.dp.toPx() }, c.background,
                    modifier = Modifier.graphicsLayer { alpha = fade },
                    ring = if (flying === model.current) c.accent else Color.Transparent, ringWidth = with(density) { 2.5.dp.toPx() } * k)
            }
        }

        // Installing a script or extension: what it is, where it runs, what it may do; or why it can't be. Drawn over
        // Settings too (the Extension Store and the Extensions page open it from there).
        ExtInstallDialog(if (settingsOpen || model.switcherOpen) tabBackdrop else backdrop)

        // Making a backup or bringing one back: its questions, and how far it is.
        if (store.settings.onboarded) BackupDialogs(store.backup, if (settingsOpen || model.switcherOpen) tabBackdrop else backdrop, overPage = !settingsOpen && !model.switcherOpen && !libraryOpen && !downloadsOpen) {
            settingsOpen = false; settingsPage = null; libraryOpen = false; downloadsOpen = false; model.switcherOpen = true
        }

        // "Send to My Devices": pick which one. Drawn after the tab switcher, whose menu offers it too.
        syncCtl?.picking?.let { page ->
            SendToDeviceDialog(syncCtl.manager.devices, if (model.switcherOpen) tabBackdrop else backdrop, onPick = { syncCtl.sendTo(page, it) }) { syncCtl.picking = null }
        }

        // A page another device sent us, announced over whatever page is showing. The start page has
        // its own card for it, which stays until opened or dismissed.
        val announced = remember { androidx.compose.runtime.mutableStateListOf<String>() }
        val incoming = store.sync.received.firstOrNull { it.id !in announced }
            ?.takeIf { (model.current?.isBlank != true || model.switcherOpen) && model.lastClosed == null }
        var lastSent by remember { mutableStateOf<com.example.liquidsurf.data.SentPage?>(null) }
        var sentSwiped by remember { mutableStateOf(false) }
        LaunchedEffect(incoming?.id) {
            if (incoming != null) {
                lastSent = incoming
                sentSwiped = false
                kotlinx.coroutines.delay(8000)
                announced.add(incoming.id)
            }
        }
        AnimatedVisibility(
            visible = incoming != null,
            enter = fadeIn(tween(160)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = 520f)) { it },
            exit = if (sentSwiped) androidx.compose.animation.ExitTransition.None else fadeOut(tween(140)) + slideOutVertically(tween(190)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            lastSent?.let { page ->
                UndoBar(
                    backdrop = if (model.switcherOpen) tabBackdrop else backdrop, closedKey = page.id,
                    onUndo = { com.example.liquidsurf.web.WebHostBridge.uncover?.invoke(); model.newTab(url = page.url, select = true); model.switcherOpen = false; store.sync.dismiss(page) },
                    onDismiss = { sentSwiped = true; store.sync.dismiss(page) },
                    message = "${page.fromDevice} ${I18n.tr("sent you", LocalLang.current)}",
                    detail = page.title.ifBlank { displayHost(page.url) },
                    action = "Open", millis = 8000, closable = true,
                )
            }
        }

        // Undo toast after a tab is closed — kept for a few seconds.
        val closed = model.lastClosed
        LaunchedEffect(closed) { if (closed != null) undoSwiped = false }
        AnimatedVisibility(
            visible = closed != null,
            enter = fadeIn(tween(160)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = 520f)) { it },
            // A swiped-away pill has already left the screen sideways — no second exit animation.
            exit = if (undoSwiped) androidx.compose.animation.ExitTransition.None else fadeOut(tween(140)) + slideOutVertically(tween(190)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            UndoBar(backdrop = if (model.switcherOpen) tabBackdrop else backdrop, closedKey = closed, onUndo = { model.undoClose() }, onDismiss = { undoSwiped = true; model.finalizeClose() })
        }
        LaunchedEffect(closed) {
            if (closed != null) {
                kotlinx.coroutines.delay(4500)
                model.finalizeClose()
            }
        }
    }

    BackHandler(enabled = linkUrl != null) { tab?.longPressedUrl = null }
    BackHandler(enabled = recentOpen) { recentOpen = false }
    BackHandler(enabled = syncCtl?.picking != null) { syncCtl?.picking = null }
    // A site asking for the camera / microphone / location: Back = "Block".
    BackHandler(enabled = sitePrompt != null) { sitePrompt?.decide?.invoke(false); tab?.sitePrompt = null }
    BackHandler(enabled = tab?.appOffer != null) { tab?.appOffer?.answer(null) }
    BackHandler(enabled = siteSettingsOpen) { siteSettingsOpen = false }
    BackHandler(enabled = findOpen) { tab?.clearFind(); findOpen = false }
    BackHandler(enabled = omniOpen) { omniOpen = false }
    // Back in the Reader closes the Reader (it used to leave the app when the page had nothing to go back to).
    BackHandler(enabled = tab?.readerMode == true && !readerSheetOpen && !menuOpen && !omniOpen && !overlayActive &&
        !model.switcherOpen && !libraryOpen && !downloadsOpen && !findOpen && !sitePanelOpen) { tab?.toggleReader() }
    BackHandler(enabled = menuOpen) { menuOpen = false }
    // Back: step through the page's real history first (checked live, not from cached state, so
    // redirects and link hops always count); then return to the tab it was opened from; only
    // then leave the app (to the background, like Chrome) — never silently skip history.
    val hostActivity = LocalContext.current.findActivity()
    // When Back would only leave the app, this steps aside: Android then plays its own back-to-home preview (the app
    // shrinking away as you drag) and moves the app to the background, as moveTaskToBack did.
    val backLeavesApp = tab == null || (!tab.canGoBack && !(tab.openerId != null && model.tabs.any { it.id == tab.openerId }) && !(tab.cameFromHome && !tab.isBlank))
    // Back and forward as a swipe: the page slides over a picture of the page it goes to (see NavSwipe). When Back
    // would only leave the app (and there is no page ahead), it steps aside so Android plays its own back-to-home.
    NavSwipeHandler(
        state = navSwipe,
        enabled = !overlayActive && !model.switcherOpen && !libraryOpen && !findOpen && !downloadsOpen && !model.locked &&
            (!backLeavesApp || (store.settings.rightEdgeForward && tab?.canGoForward == true)),
        plan = { fromRight ->
            val t = model.current
            if (t == null) com.example.liquidsurf.web.NavTarget.Leave
            else t.navTarget(fromRight && store.settings.rightEdgeForward, t.openerId?.takeIf { id -> model.tabs.any { it.id == id } })
        },
        shotOf = { target -> model.current?.shotFor(target)?.asImageBitmap()
            ?: (target as? com.example.liquidsurf.web.NavTarget.Opener)?.let { o -> model.tabs.firstOrNull { it.id == o.tabId }?.pageShot?.asImageBitmap() } },
        perform = { target ->
            val t = model.current
            navCommitBase[0] = (t?.commits ?: 0).toLong(); navCommitBase[1] = SystemClock.uptimeMillis()
            when (target) {
                is com.example.liquidsurf.web.NavTarget.Page -> if (t != null && !t.jumpTo(target.index, target.url)) {
                    if (target.forward) t.goForwardSmart() else t.goBackSmart()
                }
                is com.example.liquidsurf.web.NavTarget.Opener -> {
                    val opener = model.tabs.firstOrNull { it.id == target.tabId }
                    if (t != null && opener != null) { model.closeTab(t); model.selectTab(opener) }
                }
                com.example.liquidsurf.web.NavTarget.Home -> t?.showStartPage()
                com.example.liquidsurf.web.NavTarget.Leave -> hostActivity?.moveTaskToBack(true)
            }
        },
        awaitDrawn = { swipe.awaitDrawn() },
        settle = {
            // Two frames, then until the page's height holds for two frames running (it is laid out).
            androidx.compose.runtime.withFrameNanos { }; androidx.compose.runtime.withFrameNanos { }
            var last = -1; var steady = 0
            kotlinx.coroutines.withTimeoutOrNull(300) {
                while (steady < 2) {
                    val h = model.current?.webView?.contentHeight ?: 0
                    steady = if (h == last && h > 0) steady + 1 else 0
                    last = h
                    androidx.compose.runtime.withFrameNanos { }
                }
            }
            // A moment more: pages coming back from the cache often redraw a logo or header right after.
            kotlinx.coroutines.delay(150)
        },
        arrived = { target ->
            val t = model.current
            when (target) {
                // The page has become visible again (or, restored from the back-forward cache without that, is loaded).
                is com.example.liquidsurf.web.NavTarget.Page -> t != null && t.url == target.url &&
                    (t.commits > navCommitBase[0] || (t.webView.progress >= 100 && SystemClock.uptimeMillis() - navCommitBase[1] > 250))
                is com.example.liquidsurf.web.NavTarget.Opener -> t?.id == target.tabId
                com.example.liquidsurf.web.NavTarget.Home -> t?.isBlank == true
                com.example.liquidsurf.web.NavTarget.Leave -> true
            }
        },
    )
    // A page opened from Settings (help, accounts, issues…): Back from its first page returns to Settings.
    var openedFromSettings by remember { mutableStateOf<Pair<Long, String?>?>(null) }
    var tabsInSettings by remember { mutableStateOf(emptySet<Long>()) }
    var lastSettingsPage by remember { mutableStateOf<String?>(null) }
    // Tabs a restored backup opened were not opened from Settings.
    LaunchedEffect(store.backup.restores) { if (settingsOpen) tabsInSettings = model.tabs.map { it.id }.toSet() }
    LaunchedEffect(settingsOpen, settingsPage) {
        if (settingsOpen) {
            tabsInSettings = model.tabs.map { it.id }.toSet()
            if (settingsPage != null) lastSettingsPage = settingsPage
        } else {
            val opened = model.current
            if (opened != null && tabsInSettings.isNotEmpty() && opened.id !in tabsInSettings) {
                openedFromSettings = opened.id to lastSettingsPage
            }
            tabsInSettings = emptySet()
        }
    }
    val fromSettings = openedFromSettings
    BackHandler(
        enabled = fromSettings != null && tab?.id == fromSettings.first && !tab.canGoBack &&
            !overlayActive && !model.switcherOpen && !libraryOpen && !findOpen && !downloadsOpen,
    ) {
        tab?.let { model.closeTab(it); model.finalizeClose() }
        settingsPage = fromSettings?.second
        settingsOpen = true
        openedFromSettings = null
    }
    StartupDialogs(model)
    // The browser's own password manager: "Save password?" after a sign-in, "Fill" when a saved one fits the form.
    val pwTab = model.current
    pwTab?.passwordSave?.let { offer ->
        val context = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pwTab.passwordSave = null },
            title = { androidx.compose.material3.Text(if (offer.update) "Update saved password?" else "Save password?") },
            text = { androidx.compose.material3.Text(listOf(offer.username, offer.host).filter { it.isNotBlank() }.joinToString(" · "), color = c.secondaryLabel) },
            confirmButton = {
                androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.End) {
                    androidx.compose.material3.TextButton({
                        com.example.liquidsurf.data.PasswordStore.save(context, offer.host, offer.url, offer.username, offer.password)
                        com.example.liquidsurf.data.PasswordStore.used(context, com.example.liquidsurf.data.PasswordStore.forHost(context, offer.host).firstOrNull { it.username == offer.username }?.id ?: "")
                        pwTab.passwordSave = null
                        localToast(context, "Password saved", android.widget.Toast.LENGTH_SHORT).show()
                    }) { androidx.compose.material3.Text(if (offer.update) "Update" else "Save", color = c.accent) }
                    androidx.compose.material3.TextButton({ pwTab.passwordSave = null }) { androidx.compose.material3.Text("Not Now", color = c.secondaryLabel) }
                    androidx.compose.material3.TextButton({
                        com.example.liquidsurf.data.PasswordStore.never(context, offer.host); pwTab.passwordSave = null
                    }) { androidx.compose.material3.Text("Never for This Site", color = c.secondaryLabel) }
                }
            },
        )
    }
    // Saved logins for the focused sign-in field: a list right under it (above it near the keyboard).
    if (pwTab != null) {
        androidx.activity.compose.BackHandler(enabled = pwTab.passwordFill != null && pwTab.passwordField != null) {
            pwTab.closePasswordList()
        }
        PasswordDropdown(
            logins = pwTab.passwordFill.takeIf { pwTab.passwordSave == null && !overlayActive && !model.switcherOpen && !settingsOpen },
            field = pwTab.passwordField,
            webOrigin = {
                val at = IntArray(2).also { pwTab.webView.getLocationInWindow(it) }
                androidx.compose.ui.geometry.Offset(at[0].toFloat(), at[1].toFloat())
            },
            backdrop = backdrop,
            onPick = { login -> pwTab.fillPassword(login) },
            onSuggest = { pwTab.suggestPassword(com.example.liquidsurf.data.PasswordStore.generate()) },
            onManage = { pwTab.passwordFill = null; settingsPage = "passwords"; settingsOpen = true },
            typed = pwTab.passwordTyped,
            onPasswordField = pwTab.passwordFocusIsPassword,
            signUp = pwTab.passwordFormIsSignUp,
            onDismiss = { pwTab.closePasswordList() },
        )
    }
    // Close Tabs Automatically: done quietly when you come back, with a moment to undo it.
    autoClosed?.let { batch ->
        UndoBar(
            backdrop = backdrop, closedKey = batch,
            onUndo = { model.undoClose(batch); autoClosed = null },
            onDismiss = { autoClosed = null },
            message = I18n.fmt("Closed {n} old tabs", LocalLang.current, "n" to batch.size), millis = 6000, atTop = true,
        )
    }
    // A pop-up we held back: say so, with a way to open it anyway.
    model.blockedPopup?.let { address ->
        LaunchedEffect(address) { kotlinx.coroutines.delay(5000); model.blockedPopup = null }
        // Same pill as "Tab closed": glass, a rim that counts down, swipe sideways to dismiss.
        UndoBar(
            backdrop = backdrop, closedKey = address,
            onUndo = { model.blockedPopup = null; model.newTab(url = address, select = true) },
            onDismiss = { model.blockedPopup = null },
            message = "Pop-up blocked", action = "Open", millis = 5000, atTop = true,
        )
    }
    // Private tabs can require your fingerprint / screen lock.
    val privateLocked = store.settings.lockPrivate && tab?.incognito == true && !com.example.liquidsurf.web.PrivateLock.unlocked
    fun requestUnlock() {
        com.example.liquidsurf.web.WebHostBridge.authenticate?.invoke { ok -> if (ok) com.example.liquidsurf.web.PrivateLock.unlocked = true }
    }
    LaunchedEffect(privateLocked, tab?.id) { if (privateLocked) requestUnlock() }
    fun leavePrivate() {
        model.tabs.firstOrNull { !it.incognito }?.let { model.selectTab(it) } ?: model.newTab(select = true)
    }
    if (privateLocked) {
        Box(
            Modifier.fillMaxSize().background(c.background)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Icon(Icons.Rounded.Lock, null, tint = c.accent, modifier = Modifier.size(54.dp))
                Spacer(Modifier.height(14.dp))
                Text("Private tabs are locked", style = AppTheme.type.title3, color = c.label)
                Spacer(Modifier.height(20.dp))
                Box(
                    Modifier.height(46.dp).clip(CircleShape).background(c.accent).bounceClick(pressedScale = 0.95f) { requestUnlock() }.padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Unlock", style = AppTheme.type.headline, color = Color.White) }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Leave Private Tabs", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
                    modifier = Modifier.clip(CircleShape).clickable { leavePrivate() }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        BackHandler(enabled = true) { leavePrivate() }
    }
    // The news feed is open over the Start Page: Back lowers it first.
    // (read through a derived value: the feed moves every frame, the screen must not recompose with it)
    val feedOpen by remember { androidx.compose.runtime.derivedStateOf { feed.progress > 0.5f } }
    BackHandler(enabled = feedOpen && tab?.isBlank == true && !overlayActive && !libraryOpen && !downloadsOpen && !model.switcherOpen) { feed.closeRequest++ }
    // Editing the Start Page favorites (or its dialog): Back leaves that first.
    val homeEditing by remember { androidx.compose.runtime.derivedStateOf { feed.editing } }
    BackHandler(enabled = homeEditing && tab?.isBlank == true && !feedOpen && !overlayActive && !libraryOpen && !downloadsOpen && !model.switcherOpen) { feed.editBackRequest++ }
    // Locked to a tab: Back only goes back in the page; it never leaves it.
    // Back while the bar is slid away brings it back first (it is registered last, so it is asked before going back
    // a page or leaving the app); menus and sheets over it still close first.
    BackHandler(enabled = barIsHidden && !overlayActive && !libraryOpen && !downloadsOpen && !model.switcherOpen) { chromeHidden = false }
    BackHandler(enabled = model.locked) { model.current?.takeIf { it.webView.canGoBack() }?.webView?.goBack() }
    // First launch (and "Welcome Tour" in Settings → Help): a walkthrough of the app and its gestures.
    if (!store.settings.onboarded) WelcomeTour(onOpenUrl = { model.newTab(url = it, select = true) }) { store.settings.updateOnboarded(true) }
}

private tailrec fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

private tailrec fun Context.findActivityWindow(): android.view.Window? = when (this) {
    is android.app.Activity -> window
    is android.content.ContextWrapper -> baseContext.findActivityWindow()
    else -> null
}

internal suspend fun pixelCopy(window: android.view.Window, src: android.graphics.Rect, dest: Bitmap): Boolean =
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        try {
            android.view.PixelCopy.request(window, src, dest, { r ->
                if (cont.isActive) cont.resumeWith(Result.success(r == android.view.PixelCopy.SUCCESS))
            }, android.os.Handler(android.os.Looper.getMainLooper()))
        } catch (e: Exception) {
            if (cont.isActive) cont.resumeWith(Result.success(false))
        }
    }

// ---------------------------------------------------------------- web host

@Composable
internal fun WebViewHost(
    tab: BrowserTab,
    accentArgb: Int,
    bgArgb: Int,
    onScroll: (dy: Int, atTop: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    prev: BrowserTab? = null,
    next: BrowserTab? = null,
    bottomOf: (BrowserTab) -> Int = { 0 },
) {
    val applied = remember(tab) { intArrayOf(0, 0, 0) }   // [bg, accent, set?]
    AndroidView(
        // Three pages wide, the front one in the middle (on screen); the loaded neighbours wait at the sides.
        modifier = modifier.layout { m, cs ->
            val w = cs.maxWidth
            if (w == androidx.compose.ui.unit.Constraints.Infinity) {
                val p = m.measure(cs); return@layout layout(p.width, p.height) { p.place(0, 0) }
            }
            val p = m.measure(cs.copy(minWidth = w * 3, maxWidth = w * 3))
            layout(w, p.height) { p.place(-w, 0) }
        },
        factory = { ctx -> TabStrip(ctx) },
        update = { strip ->
            // Paint the host in the theme background so pages don't flash white before their first frame. Only
            // touch the views when the colour actually changes: this block runs on every recompose.
            if (applied[2] == 0 || applied[0] != bgArgb) {
                strip.setBackgroundColor(bgArgb)
                applied[0] = bgArgb
            }
            if (tab.themeBackground != bgArgb) tab.themeBackground = bgArgb
            if (applied[2] == 0 || applied[1] != accentArgb) {
                tab.refreshLayout.setColorSchemeColors(accentArgb)
                applied[1] = accentArgb
            }
            applied[2] = 1
            // Each tab carries its own SwipeRefreshLayout (holding its WebView). The front one and its loaded
            // neighbours stay in the strip and are only moved: never re-parented, never resized.
            strip.hold(TabStrip.placements(tab, prev, next, bottomOf))
            // Only the page in front reports its scrolling (it moves the bar).
            prev?.takeIf { it !== tab }?.webView?.setOnScrollChangeListener(null)
            next?.takeIf { it !== tab }?.webView?.setOnScrollChangeListener(null)
            if (!tab.loading && tab.refreshLayout.isRefreshing) tab.refreshLayout.isRefreshing = false
        },
    )
    LaunchedEffect(tab) {
        tab.webView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            onScroll(scrollY - oldScrollY, scrollY <= 2)
        }
    }
}

// ---------------------------------------------------------------- bottom chrome

@Composable
internal fun UndoBar(
    backdrop: GlassBackdrop, closedKey: Any?, onUndo: () -> Unit, onDismiss: () -> Unit,
    message: String = "Tab closed", action: String = "Undo", millis: Int = 4500,
    atTop: Boolean = false,                 // the smaller one used for "Pop-up blocked"
    detail: String? = null,                 // a second line under the message
    closable: Boolean = false,              // adds a close button, which does what swiping does
) {
    val c = AppTheme.colors
    val scope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    val style = chromeGlass(c.isDark)
    // Time left in the undo window (matches the 4.5s in BrowserScreen).
    val remaining = remember { Animatable(1f) }
    // Reset only when a NEW tab is closed. (Keying these on closedKey made them snap back to the start
    // the instant the pill was dismissed — the "teleport" before it disappeared.)
    LaunchedEffect(closedKey) {
        if (closedKey != null) {
            dragX.snapTo(0f)
            remaining.snapTo(1f)
            remaining.animateTo(0f, tween(millis, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    Box(
        if (atTop) Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
        else Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 96.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                // Swipe it sideways to dismiss it (this also gives up the undo).
                .pointerInput(closedKey) {
                    val far = 90.dp.toPx()
                    val tracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = { tracker.resetTracking() },
                        onDragEnd = {
                            val v = tracker.calculateVelocity().x
                            if (kotlin.math.abs(dragX.value) > far || kotlin.math.abs(v) > 900.dp.toPx()) {
                                val dir = if (dragX.value != 0f) kotlin.math.sign(dragX.value) else kotlin.math.sign(v)
                                scope.launch {
                                    dragX.animateTo(dir * size.width * 1.2f, tween(180))
                                    onDismiss()
                                }
                            } else scope.launch { dragX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 500f)) }
                        },
                        onDragCancel = { scope.launch { dragX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 500f)) } },
                    ) { change, amount ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        change.consume()
                        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { dragX.snapTo(dragX.value + amount) }
                    }
                }
                .graphicsLayer {
                    translationX = dragX.value
                    alpha = (1f - kotlin.math.abs(dragX.value) / (size.width * 1.2f)).coerceIn(0f, 1f)
                }
                .graphicsLayer {
                    shadowElevation = 22.dp.toPx(); shape = CircleShape; clip = false
                    ambientShadowColor = Color.Black.copy(alpha = 0.3f); spotShadowColor = Color.Black.copy(alpha = 0.35f)
                }
                .clip(CircleShape)
                .liquidGlass(backdrop, style)
                .drawWithContent {
                    drawContent()
                    // The pill's lower rim is the timer: it starts fully accent-coloured and the
                    // colour recedes (handing back to the glass edge) as the time runs out.
                    val sw = 3.dp.toPx()
                    val r = size.height / 2f
                    val left = sw / 2f
                    val right = size.width - sw / 2f
                    val top = sw / 2f
                    val bottom = size.height - sw / 2f
                    val rim = androidx.compose.ui.graphics.Path().apply {
                        arcTo(androidx.compose.ui.geometry.Rect(left, top, left + 2 * (r - sw / 2f), bottom), 180f, -90f, true)
                        lineTo(right - (r - sw / 2f), bottom)
                        arcTo(androidx.compose.ui.geometry.Rect(right - 2 * (r - sw / 2f), top, right, bottom), 90f, -90f, false)
                    }
                    val pm = androidx.compose.ui.graphics.PathMeasure()
                    pm.setPath(rim, false)
                    val seg = androidx.compose.ui.graphics.Path()
                    pm.getSegment(0f, pm.length * remaining.value, seg, true)
                    drawPath(seg, c.accent, style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                .padding(start = if (atTop) 18.dp else 20.dp, end = if (atTop) 6.dp else 8.dp, top = if (atTop) 4.dp else 8.dp, bottom = if (atTop) 4.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (detail == null) {
                Text(message, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium), color = c.label)
            } else {
                Column(Modifier.weight(1f, fill = false)) {
                    Text(message, style = AppTheme.type.caption, color = c.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(detail, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium), color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(14.dp))
            Box(
                Modifier.clip(CircleShape).bounceClick(pressedScale = 0.9f, onClick = onUndo).padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(action, style = AppTheme.type.headline, color = c.accent)
            }
            if (closable) {
                Box(Modifier.clip(CircleShape).bounceClick(pressedScale = 0.9f, onClick = onDismiss).padding(8.dp)) {
                    Icon(Icons.Rounded.Close, "Dismiss", tint = c.secondaryLabel, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

internal fun LocalSyncSend(sync: SyncController?, tab: BrowserTab) { sync?.sendPage(tab.url, tab.title) }

internal fun addToHomeScreen(context: Context, url: String, title: String, favicon: android.graphics.Bitmap?) {
    if (url.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
            .setClassName(context, "com.example.liquidsurf.MainActivity")
        val icon = if (favicon != null) {
            androidx.core.graphics.drawable.IconCompat.createWithBitmap(favicon)
        } else {
            androidx.core.graphics.drawable.IconCompat.createWithResource(context, com.example.liquidsurf.R.mipmap.ic_launcher)
        }
        val shortcut = androidx.core.content.pm.ShortcutInfoCompat.Builder(context, "site_" + url.hashCode())
            .setShortLabel(title.ifBlank { displayHost(url) }.take(24))
            .setIcon(icon)
            .setIntent(intent)
            .build()
        androidx.core.content.pm.ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }
}

internal fun shareUrl(tab: BrowserTab) {
    if (tab.isBlank) return
    val context = tab.webView.context
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, com.example.liquidsurf.web.LinkCleaner.cleanIfEnabled(tab.url))
        putExtra(Intent.EXTRA_SUBJECT, tab.title)
    }
    context.startActivity(Intent.createChooser(intent, "Share").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })
}

/** The small grab-bar left at the bottom while the navbar is tucked away: tap it or swipe up to bring the bar back. */
@Composable
internal fun ChromeHandle(visible: Boolean, backdrop: GlassBackdrop, onShow: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val p by animateFloatAsState(if (visible) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 360f), label = "handle")
    Box(
        modifier
            .navigationBarsPadding()
            .padding(bottom = 6.dp)
            .graphicsLayer { alpha = p; translationY = (1f - p) * 30.dp.toPx() }
            .size(width = 150.dp, height = 30.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dy = 0f
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        dy += ch.positionChange().y
                        if (dy < -14.dp.toPx()) { ch.consume(); onShow(); break }
                    }
                }
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onShow),
        contentAlignment = Alignment.Center,
    ) {
        // A plain, crisp grab bar (glass on something this small turned muddy and misshapen).
        Box(
            Modifier.size(width = 40.dp, height = 5.dp)
                .background(if (c.isDark) Color.White.copy(alpha = 0.75f) else Color.Black.copy(alpha = 0.55f), CircleShape)
                .border(0.5.dp, if (c.isDark) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.6f), CircleShape),
        )
    }
}

/** The site's declared background: body, then the page, then its theme colour, then its main box. */
/** The background colour at the top middle of the page (the first element under it that has one), or the theme-color. */
private const val TOP_COLOR_JS = """
(function(){try{
 var m=document.querySelector('meta[name=theme-color]');
 var e=document.elementFromPoint(window.innerWidth/2,2);
 var ok=function(v){return v&&v!=='transparent'&&!/rgba\([^)]*,\s*0\)$/.test(v);};
 // Up to and including the page itself: dark themes often paint only <html> (Wikipedia), and its theme-color
 // is then still the light one.
 while(e){var v=getComputedStyle(e).backgroundColor; if(ok(v))return v; e=e.parentElement;}
 var b=document.body&&getComputedStyle(document.body).backgroundColor; if(ok(b))return b;
 if(m&&m.content)return m.content;
 return '';
}catch(x){return ''}})()
"""

/** Prefixes a colour script's answer with "auto:" when the engine darkens the page (see DarkColors). */
private const val AUTO_PREFIX = "(" + com.example.liquidsurf.web.DarkColors.AUTO_JS + "?'auto:':'')+"

private const val PAGE_COLOR_JS = """
(function(){try{
 function c(e){if(!e)return '';var v=getComputedStyle(e).backgroundColor;
  return (v&&v!=='transparent'&&!/rgba\([^)]*,\s*0\)$/.test(v))?v:''}
 var m=document.querySelector('meta[name="theme-color"]'),b=document.body;
 return c(b)||c(document.documentElement)||(m&&m.content)||c(b&&b.firstElementChild)||'rgb(255,255,255)';
}catch(e){return ''}})()
"""

/**
 * "yes" when something is pinned where the bar sits: a player filling the screen, a bar fixed to the bottom
 * edge, or a full-screen app that doesn't scroll. Small floating buttons don't count.
 */
private const val PINNED_BOTTOM_JS = """
(function(){try{
 var d=document.documentElement,b=document.body;if(!b)return 'no';var h=window.innerHeight,w=window.innerWidth;
 var big=document.querySelectorAll('video,iframe');
 for(var k=0;k<big.length;k++){var r=big[k].getBoundingClientRect();if(r.height>h*0.6&&r.width>w*0.8&&r.bottom>h-90&&r.top<h*0.4&&getComputedStyle(big[k]).visibility!=='hidden')return 'yes';}
 var scrolls=(d.scrollHeight-h)>250;
 var xs=[0.5,0.15,0.85],ys=[h-4,h-30];
 for(var i=0;i<xs.length;i++)for(var j=0;j<ys.length;j++){
  var e=document.elementFromPoint(w*xs[i],ys[j]);
  while(e&&e!==b&&e!==d){
   if(e.tagName==='VIDEO'){var v=e.getBoundingClientRect();if(v.width>w*0.8&&v.height>h*0.5)return 'yes';}
   var pos=getComputedStyle(e).position;
   if(pos==='fixed'||pos==='sticky'){
    var f=e.getBoundingClientRect(),atBottom=f.bottom>h-8,wide=f.width>w*0.8;
    if(atBottom&&wide&&f.height>28&&f.height<h*0.4)return 'yes';
    if(atBottom&&wide&&f.height>h*0.9&&!scrolls)return 'yes';
   }
   e=e.parentElement;
  }
 }
 // Bottom navigation bars that aren't found by the points above (e.g. YouTube's Home / Shorts / You bar, which
 // can sit in a sticky or fixed container): wide, short, fixed or sticky, touching the bottom.
 var navs=document.querySelectorAll('ytm-pivot-bar-renderer,nav,footer,[role=navigation],[role=tablist]');
 for(var n=0;n<navs.length;n++){var q=navs[n],r2=q.getBoundingClientRect();if(r2.bottom<h-8||r2.width<w*0.8||r2.height<28||r2.height>h*0.4)continue;
  var x=q;while(x&&x!==b&&x!==d){var p=getComputedStyle(x).position;if(p==='fixed'||p==='sticky')return 'yes';x=x.parentElement;}}
 return 'no';
}catch(e){return 'no'}})()
"""

/**
 * The Start Pages to draw live: the front tab's (side 0) when it is on the Start Page, and each neighbour's
 * (side -1 / +1) that is. Web pages are not here: they live in the tab strip.
 */
internal fun startPageSlots(front: BrowserTab, prev: BrowserTab?, next: BrowserTab?): List<Pair<BrowserTab, Int>> = buildList {
    if (prev != null && prev !== front && prev.isBlank) add(prev to -1)
    if (front.isBlank) add(front to 0)
    if (next != null && next !== front && next !== prev && next.isBlank) add(next to 1)
}

/**
 * A tab's bar form: [home] the Start Page; otherwise [folded] (mini), lower and slimmer when its controls are
 * [pinned] to the bottom with [slimOnPinned] on, or with [compact] on (ultra-mini); the floating Back circle when
 * folded, [canGoBack] and [floatingBack].
 */
internal fun tabBarForm(home: Boolean, folded: Boolean, pinned: Boolean, slimOnPinned: Boolean, compact: Boolean, canGoBack: Boolean, floatingBack: Boolean): BarForm {
    // The Start Page's bar is one line, like the folded web bar: its search field in the pill and the round
    // menu button (•••) on the left where a page's Back button is.
    val f = folded || home
    val low = !home && ((pinned && slimOnPinned) || compact) && f
    val back = home || (canGoBack && f && floatingBack)
    // The slim bar's flat page-colour glass, over a page with pinned controls (folded or not, as before).
    val solid = pinned && !home && slimOnPinned
    return BarForm(if (home) 1f else 0f, if (f) 1f else 0f, if (low) 1f else 0f, if (back) 1f else 0f, if (solid) 1f else 0f)
}

/**
 * The bar a tab arrives with when a swipe lands on it: its own remembered fold ([storedFold], or the bar as it is,
 * [current], for a tab never shown) and its pinned state (unknown counts as not pinned, as its form was computed).
 */
internal fun landedBar(storedFold: Boolean?, storedPinned: Boolean?, current: Boolean): Pair<Boolean, Boolean> =
    (storedFold ?: current) to (storedPinned == true)

/**
 * One answer of the pinned-controls check for a tab: "yes" pins at once; going back to unpinned takes several
 * clear "no"s in a row (2 for a tab never pinned, 5 for a pinned one), and none count while the page loads, so a
 * page changing screens doesn't make the bar flip. Returns the new state (null = unchanged/unknown) and the misses.
 */
internal fun nextPinned(current: Boolean?, answer: String?, loading: Boolean, misses: Int): Pair<Boolean?, Int> = when {
    answer == null -> current to misses
    answer.contains("yes") -> true to 0
    answer.contains("no") && !loading -> {
        val m = misses + 1
        if (m >= (if (current == true) 5 else 2)) false to 0 else current to m
    }
    else -> current to misses
}

/** Google's translation of the page in [tab], into [lang] (the device's language when empty). */
internal fun translatePage(tab: BrowserTab, lang: String) {
    val to = lang.ifBlank { java.util.Locale.getDefault().language.ifBlank { "en" } }
    tab.load("https://translate.google.com/translate?sl=auto&tl=$to&u=" + android.net.Uri.encode(tab.url))
}

/** What the glass of a top address bar lays over the page behind it: the page's top colour, mostly opaque. */
private fun topBacking(tab: BrowserTab): Color = tab.topColor?.let { Color(it).copy(alpha = 0.85f) } ?: Color.Transparent

/** Whether the app is in its picture-in-picture window. */
private fun WebHostBridge_inPip(): Boolean = com.example.liquidsurf.web.WebHostBridge.inPip.value


/**
 * In the picture-in-picture window: the page laid out at the size it had (so it is never resized) and zoomed onto
 * its video. Nothing changes outside the window.
 */
private fun pipFrameLayout(frame: com.example.liquidsurf.web.PipFrame?): Modifier {
    if (frame == null || !frame.valid) return Modifier
    return Modifier
        // Outside: the window's size, so the zoom fits the video into it.
        .graphicsLayer {
            val (s, dx, dy) = frame.fit(size.width.toInt(), size.height.toInt())
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
            scaleX = s; scaleY = s; translationX = dx; translationY = dy
        }
        // Inside: the page at the size it had.
        .layout { measurable, constraints ->
            val p = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(frame.viewW, frame.viewH))
            layout(constraints.maxWidth, constraints.maxHeight) { p.place(0, 0) }
        }
}


/** Tells when a finger is down anywhere on this element and when the last one lifts, without taking the touches. */
private fun Modifier.fingerOn(onChange: (Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
        onChange(true)
        try {
            do {
                val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            } while (e.changes.any { it.pressed })
        } finally { onChange(false) }
    }
}
