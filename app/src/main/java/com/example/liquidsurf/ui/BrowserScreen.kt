package com.example.liquidsurf.ui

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
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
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

@Composable
fun BrowserScreen(model: BrowserModel) {
    val syncManager = LocalStore.current.sync
    val sync = rememberSyncController(syncManager)
    // Background sync: on launch and every minute while it's switched on.
    LaunchedEffect(syncManager.enabled) {
        while (syncManager.enabled) {
            sync.syncNow(interactive = false)
            kotlinx.coroutines.delay(60_000)
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalSync provides sync) {
        BrowserScreenContent(model)
    }
}

@Composable
private fun BrowserScreenContent(model: BrowserModel) {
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
    var settingsOpen by remember { mutableStateOf(false) }
    var settingsPage by remember { mutableStateOf<String?>(null) }
    var libraryOpen by remember { mutableStateOf(false) }
    var downloadsOpen by remember { mutableStateOf(false) }
    var siteSettingsOpen by remember { mutableStateOf(false) }
    var recentOpen by remember { mutableStateOf(false) }
    var undoSwiped by remember { mutableStateOf(false) }
    var findOpen by remember { mutableStateOf(false) }
    var minimized by remember { mutableStateOf(false) }
    // Shared horizontal offset driving the tab-switch slide — used by both the across-page
    // swipe and the address-bar swipe so they animate identically.
    val swipe = remember { PageSwipeState() }
    swipe.scope = rememberCoroutineScope()
    val feed = remember { FeedState() }
    val snapper = remember { arrayOfNulls<() -> Unit>(1) }
    val view = LocalView.current

    val store = LocalStore.current
    val tab = model.current
    val linkUrl = tab?.longPressedUrl
    // On the Start Page the address pill leaves the navbar and sits at the bottom of the page itself.
    val homeMode = tab?.isBlank == true && !findOpen
    // Slide the address bar down to tuck the navbar away; a handle at the bottom brings it back.
    var chromeHidden by remember { mutableStateOf(false) }
    val hideP = animateFloatAsState(if (chromeHidden && !homeMode) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 320f), label = "chromeHide")
    LaunchedEffect(homeMode, tab?.id) { if (homeMode || findOpen) chromeHidden = false }
    BackHandler(enabled = chromeHidden && !homeMode) { chromeHidden = false }
    val detach = animateFloatAsState(if (homeMode) 1f else 0f, spring(dampingRatio = 0.82f, stiffness = 240f), label = "searchDetach")
    val sitePrompt = tab?.sitePrompt
    // Tell the sync which tabs are open here (for "Devices" on your other devices).
    val syncCtl = LocalSync.current
    LaunchedEffect(model, syncCtl) {
        syncCtl?.tabsProvider = { model.tabs.filter { !it.incognito && it.url.isNotBlank() }.map { com.example.liquidsurf.data.SavedTab(it.url, it.title) } }
    }
    // Android's predictive back: full-screen layers shrink away as you swipe in from the edge.
    val settingsBack = PredictiveBack(settingsOpen) {
        val up = settingsParent(settingsPage)
        if (settingsPage != null) settingsPage = up else settingsOpen = false
    }
    // Whether the current back swipe began on the Settings home (so the whole screen is leaving). Latched for the
    // swipe: once it commits to a parent page, `settingsPage` becomes null but the screen must NOT shrink away
    // (that is what briefly showed the website).
    var settingsBackLeaves by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        snapshotFlow { (settingsBack.value <= 0.001f) to (settingsPage == null) }.collect { (idle, home) -> if (idle) settingsBackLeaves = home }
    }
    // Signed in to Google from Settings: close that tab and come back to Settings → Sync.
    LaunchedEffect(tab?.id, tab?.url) {
        val t = tab ?: return@LaunchedEffect
        if (t.id == model.signInTabId && t.url.startsWith("https://myaccount.google.com")) {
            model.signInTabId = null
            model.closeTab(t); model.finalizeClose()
            settingsPage = "sync"; settingsOpen = true
        }
    }
    val libraryBack = PredictiveBack(libraryOpen) { libraryOpen = false }
    val downloadsBack = PredictiveBack(downloadsOpen) { downloadsOpen = false }
    val switcherBack = PredictiveBack(model.switcherOpen) { model.switcherOpen = false }
    val overlayActive = omniOpen || menuOpen || settingsOpen || linkUrl != null || sitePrompt != null || siteSettingsOpen || recentOpen

    fun openUrl(u: String) {
        (model.current ?: model.newTab()).load(u)
    }

    // The glass bars refract a snapshot of the page (never the live WebView — recording a
    // hardware WebView is what made pages flash). Refresh it only when the page is at rest:
    // after a load finishes, or once scrolling has stopped.
    val scrollPulse = remember {
        kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
    }
    LaunchedEffect(tab?.id, tab?.url, tab?.loading) {
        kotlinx.coroutines.delay(450)
        if (model.current?.loading == false) snapper[0]?.invoke()
    }
    LaunchedEffect(tab?.id) {
        scrollPulse.collectLatest {
            kotlinx.coroutines.delay(350)
            if (model.current?.loading == false) snapper[0]?.invoke()
        }
    }

    // Real-time refraction: copy the composited window (which contains the live WebView) at low
    // resolution with PixelCopy. The copy stops above the floating chrome so the glass never
    // samples itself. The WebView is only ever drawn once, so nothing flashes. Runs fast while
    // the page is changing, slowly when idle; falls back to the page thumbnail if PixelCopy fails.
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current
    var rootH by remember { mutableIntStateOf(0) }
    val lastActive = remember { longArrayOf(0L) }
    // While a menu / sheet is up, freeze the glass on the last clean copy: the window now contains
    // the menu itself, and sampling it would feed the glass back into itself.
    val frozen = rememberUpdatedState(overlayActive || libraryOpen || downloadsOpen)
    LaunchedEffect(minimized, tab?.id, tab?.canGoBack) { lastActive[0] = SystemClock.uptimeMillis() }
    LaunchedEffect(view, rootH, model.switcherOpen, tab?.id, tab?.isBlank) {
        // The Start Page is plain Compose content: the glass refracts it live from its own recorded
        // layer (including what's right under the bars), so no window copy — and no mirrored strip.
        if (model.current?.isBlank == true) {
            backdrop.prevSnapshot = null; backdrop.blend = 1f
            backdrop.snapshot = null; backdrop.snapshotHeight = 0f
            return@LaunchedEffect
        }
        val window = view.context.findActivityWindow()
        val w = view.width
        val srcH = rootH - with(density) { (navInset + BarMargin * 2 + 112.dp).roundToPx() }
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
            val busy = model.current?.loading == true || swipe.active || SystemClock.uptimeMillis() - lastActive[0] < 700
            if (pixelCopy(window, android.graphics.Rect(0, 0, w, srcH), bufs[i])) {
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

    // Start a tab-switch slide. The CURRENT page stays live (crisp, translated by a layer only
    // for the brief swipe — the page is static then, so no scroll-flicker); only the incoming
    // neighbours are snapshots. No synchronous capture here, so the swipe starts smoothly.
    fun beginSwipe(withinGroup: Boolean) {
        swipe.widthPx = view.width.toFloat().coerceAtLeast(1f)
        // Capture the page we're leaving right now — the most up-to-date version — so it is what
        // you see when you swipe back to it. Then use each neighbour's full-resolution shot.
        snapper[0]?.invoke()
        fun shotOf(t: BrowserTab?): Bitmap? = if (t == null) null else if (t.isBlank) t.pageShot else t.pageShot ?: t.thumbnail
        swipe.prevShot = shotOf(model.neighbor(-1, withinGroup))
        swipe.nextShot = shotOf(model.neighbor(1, withinGroup))
        swipe.active = true
    }

    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = navInset + BarMargin + ExpandedBarHeight + 14.dp

    // Tell the engine how much room the floating bar needs below each page's last line.
    LaunchedEffect(bottomInset) {
        com.example.liquidsurf.web.WebPrefs.bottomInsetDp = bottomInset.value
        model.current?.injectInset()
    }

    // Tab switches normally reset the bar to expanded — except a swipe-switch, which keeps the
    // bar exactly as it was (so swiping through tabs with the bar minimized stays minimized).
    var keepBarOnSwitch by remember { mutableStateOf(false) }
    LaunchedEffect(model.currentIndex) {
        if (!keepBarOnSwitch) minimized = false
        keepBarOnSwitch = false
    }

    // Copy the page area of the screen (above the floating bar) — exact pixels, async, no hitch.
    val blockSnaps = rememberUpdatedState(overlayActive || libraryOpen || downloadsOpen || model.switcherOpen)
    snapper[0] = snap@{
        val t = model.current
        val window = view.context.findActivityWindow()
        val w = view.width
        val top = with(density) { statusInset.roundToPx() }
        // On the Start Page the search bar sits higher, so stop the copy above it.
        val bottom = rootH - with(density) { (navInset + BarMargin * 2 + (if (t?.isBlank == true) 160.dp else 112.dp)).roundToPx() }
        if (t == null || blockSnaps.value || window == null || w <= 0 || bottom - top < 80) return@snap
        val bmp = Bitmap.createBitmap(w, bottom - top, Bitmap.Config.ARGB_8888)
        runCatching {
            android.view.PixelCopy.request(window, android.graphics.Rect(0, top, w, bottom), bmp, { r ->
                if (r == android.view.PixelCopy.SUCCESS) t.adoptScreenShot(bmp)
            }, android.os.Handler(android.os.Looper.getMainLooper()))
        }
    }

    Box(Modifier.fillMaxSize().background(c.background).onGloballyPositioned { rootH = it.size.height }) {
        Box(
            Modifier
                .fillMaxSize(),
        ) {
            // Web content (the Chromium engine). It's the glass backdrop, but painted natively
            // (glassSourceLive) — the bottom bar refracts a throttled snapshot, not a per-frame
            // recording of the live WebView, which is what made pages flicker.
            Box(Modifier.fillMaxSize().glassSourceLive(backdrop, c.background)) {
                // The live page — never wrapped in a graphics layer/offset, so the WebView
                // renders natively and doesn't flicker. The swipe gesture lives here, but the
                // visible sliding is drawn by the snapshot pager below, not by moving this.
                Box(
                    Modifier
                        .fillMaxSize()
                        // Slide the live page only while swiping (page is static → no flicker).
                        .then(
                            if (swipe.active) Modifier.graphicsLayer {
                                translationX = swipe.offsetX.value
                                // A touch of depth: the page eases back and dims a little as it leaves.
                                val p = (kotlin.math.abs(swipe.offsetX.value) / swipe.widthPx).coerceIn(0f, 1f)
                                scaleX = 1f - 0.04f * p; scaleY = 1f - 0.04f * p
                                alpha = 1f - 0.30f * p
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
                                // Reset the accumulator when direction flips.
                                if (dy != 0 && (dy > 0) != (scrollAcc[0] > 0f)) scrollAcc[0] = 0f
                                scrollAcc[0] += dy
                                when {
                                    atTop -> minimized = false
                                    scrollAcc[0] > 48f -> if (store.settings.hideBarOnScroll) minimized = true
                                    scrollAcc[0] < -32f -> minimized = false
                                }
                            },
                            // Start below the status bar so the top of a page is never hidden under it.
                            modifier = Modifier.fillMaxSize().padding(top = statusInset),
                        )
                        // The start page sits over a blank tab.
                        if (tab.isBlank) {
                            StartPage(
                                bottomInset = bottomInset + 40.dp,
                                bookmarks = store.library.bookmarks,
                                onOpen = { tab.load(it) },
                                onSearch = { omniOpen = true },
                                onOpenLibrary = { libraryOpen = true },
                                onOpenNewTab = { model.newTab(url = it, select = true, opener = tab) },
                                feed = feed,
                                backdrop = backdrop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                // The sliding pager covers the live page only while a swipe is in progress.
                if (swipe.active) {
                    Box(Modifier.padding(top = statusInset)) { PageSwipePager(state = swipe, background = c.background) }
                }
            }

            // Scroll-edge wash under the status bar.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(statusInset + 14.dp)
                    .background(Brush.verticalGradient(listOf(c.background, c.background.copy(alpha = 0.7f), Color.Transparent))),
            )
            // Soft wash behind the bottom chrome.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(navInset + 96.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, c.background.copy(alpha = 0.05f), c.background.copy(alpha = 0.14f)))),
            )

            // Bottom Safari-style chrome (hidden while the find bar is up).
            if (tab != null && !findOpen) {
                BottomChrome(
                    tab = tab,
                    model = model,
                    backdrop = backdrop,
                    swipe = swipe,
                    minimized = minimized && !homeMode,
                    detach = detach,
                    chromeTint = tab.themeColor?.let { Color(it) },
                    onOpenOmni = { omniOpen = true },
                    onOpenTabs = {
                        snapper[0]?.invoke()
                        tab.capture()
                        model.switcherOpen = true
                    },
                    onNewTab = { model.newTab(select = true) },
                    onSwipeBegin = { withinGroup -> beginSwipe(withinGroup) },
                    onSwipeTab = { dir -> keepBarOnSwitch = true; model.switchRelative(dir, withinGroup = model.current?.groupId != null) },
                    onMenu = { menuOpen = true },
                    onHide = { chromeHidden = true },
                    modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer {
                        val h = hideP.value
                        translationY = h * (size.height + 40.dp.toPx())
                        alpha = (1f - h * 1.2f).coerceIn(0f, 1f)
                    },
                )
                if (hideP.value > 0.02f || chromeHidden) {
                    ChromeHandle(
                        visible = chromeHidden,
                        backdrop = backdrop,
                        onShow = { chromeHidden = false },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                HomeSearchBar(
                    tab = tab,
                    feed = feed,
                    model = model,
                    swipe = swipe,
                    backdrop = backdrop,
                    detach = detach,
                    onBegin = { withinGroup -> beginSwipe(withinGroup) },
                    onSwipeTab = { dir -> keepBarOnSwitch = true; model.switchRelative(dir, withinGroup = model.current?.groupId != null) },
                    onOpenOmni = { omniOpen = true },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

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
                onFind = { menuOpen = false; findOpen = true },
                onSiteSettings = { menuOpen = false; siteSettingsOpen = true },
                onRecent = { menuOpen = false; recentOpen = true },
            )
        }

        // Site permission prompt (camera / mic / location).
        AnimatedVisibility(sitePrompt != null, enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 460f), initialScale = 0.92f), exit = fadeOut(tween(110))) {
            if (sitePrompt != null) SitePromptDialog(sitePrompt, backdrop) { tab?.sitePrompt = null }
        }
        AnimatedVisibility(recentOpen, enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 460f), initialScale = 0.92f), exit = fadeOut(tween(110))) {
            RecentlyClosedDialog(model.recentlyClosed.toList(), backdrop, onOpen = { model.reopenClosed(it) }) { recentOpen = false }
        }
        AnimatedVisibility(siteSettingsOpen, enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 460f), initialScale = 0.92f), exit = fadeOut(tween(110))) {
            SiteSettingsDialog(host = displayHost(tab?.url ?: ""), backdrop = backdrop) { siteSettingsOpen = false }
        }

        // Downloads — in-app list backed by the system download manager.
        AnimatedVisibility(
            downloadsOpen,
            enter = fadeIn() + androidx.compose.animation.slideInVertically { it / 6 },
            exit = fadeOut() + androidx.compose.animation.slideOutVertically { it / 6 },
        ) {
            Box(Modifier.predictiveBackLook { downloadsBack.value }) { DownloadsSheet(onDismiss = { downloadsOpen = false }) }
        }

        // Settings — a full Chromium-style settings screen.
        AnimatedVisibility(
            settingsOpen,
            enter = fadeIn() + androidx.compose.animation.slideInVertically { it / 6 },
            exit = fadeOut() + androidx.compose.animation.slideOutVertically { it / 6 },
        ) {
            Box(Modifier.predictiveBackLook { if (settingsBackLeaves) settingsBack.value else 0f }) {
                SettingsScreen(
                    backProgress = { settingsBack.value },
                    model = model,
                    page = settingsPage,
                    onPage = { settingsPage = it },
                    onDownloads = { settingsOpen = false; downloadsOpen = true },
                    onDismiss = { settingsOpen = false; settingsPage = null },
                )
            }
        }

        // Library (bookmarks + history) — a full screen.
        AnimatedVisibility(
            libraryOpen,
            enter = fadeIn() + androidx.compose.animation.slideInVertically { it / 6 },
            exit = fadeOut() + androidx.compose.animation.slideOutVertically { it / 6 },
        ) {
            Box(Modifier.predictiveBackLook { libraryBack.value }) {
                LibrarySheet(
                    onOpen = { url ->
                        libraryOpen = false
                        openUrl(url)
                    },
                    onDismiss = { libraryOpen = false },
                )
            }
        }

        // Long-press link menu.
        AnimatedVisibility(
            linkUrl != null,
            enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = 440f), initialScale = 0.9f),
            exit = fadeOut(tween(120)) + scaleOut(tween(130), targetScale = 0.92f),
        ) {
            if (linkUrl != null) {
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
                    onDismiss = { tab?.longPressedUrl = null },
                )
            }
        }

        // Full-screen tab switcher.
        AnimatedVisibility(
            model.switcherOpen,
            enter = fadeIn() + androidx.compose.animation.scaleIn(initialScale = 1.06f),
            exit = fadeOut() + androidx.compose.animation.scaleOut(targetScale = 1.06f),
        ) {
            Box(Modifier.predictiveBackLook { switcherBack.value }) {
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
                    onDone = { model.switcherOpen = false },
                )
            }
        }

        // A page another device sent us.
        val incoming = store.sync.received.firstOrNull()
        AnimatedVisibility(
            visible = incoming != null,
            enter = fadeIn(tween(160)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = 520f)) { -it },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(190)) { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            if (incoming != null) {
                ReceivedBar(
                    page = incoming,
                    onOpen = { model.newTab(url = incoming.url, select = true); store.sync.dismiss(incoming) },
                    onDismiss = { store.sync.dismiss(incoming) },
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
    // A site asking for the camera / microphone / location: Back = "Block".
    BackHandler(enabled = sitePrompt != null) { sitePrompt?.decide?.invoke(false); tab?.sitePrompt = null }
    BackHandler(enabled = siteSettingsOpen) { siteSettingsOpen = false }
    BackHandler(enabled = findOpen) { tab?.clearFind(); findOpen = false }
    BackHandler(enabled = omniOpen) { omniOpen = false }
    BackHandler(enabled = menuOpen) { menuOpen = false }
    // Back: step through the page's real history first (checked live, not from cached state, so
    // redirects and link hops always count); then return to the tab it was opened from; only
    // then leave the app (to the background, like Chrome) — never silently skip history.
    val hostActivity = LocalContext.current.findActivity()
    BackHandler(enabled = !overlayActive && !model.switcherOpen && !libraryOpen && !findOpen && !downloadsOpen) {
        val t = tab
        when {
            t == null -> hostActivity?.moveTaskToBack(true)
            t.webView.canGoBack() -> t.webView.goBack()
            t.openerId != null && model.tabs.any { it.id == t.openerId } -> {
                val opener = model.tabs.first { it.id == t.openerId }
                model.closeTab(t)
                model.selectTab(opener)
            }
            // Opened from the Start Page (e.g. a news story): Back returns to the Start Page.
            t.cameFromHome && !t.isBlank -> t.showStartPage()
            else -> hostActivity?.moveTaskToBack(true)
        }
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
    BackHandler(enabled = feedOpen && tab?.isBlank == true) { feed.closeRequest++ }
    // Editing the Start Page favorites (or its dialog): Back leaves that first.
    val homeEditing by remember { androidx.compose.runtime.derivedStateOf { feed.editing } }
    BackHandler(enabled = homeEditing && tab?.isBlank == true && !feedOpen) { feed.editBackRequest++ }
    // First launch (and "Welcome Tour" in Settings → Help): a walkthrough of the app and its gestures.
    if (!store.settings.onboarded) WelcomeTour { store.settings.updateOnboarded(true) }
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

private suspend fun pixelCopy(window: android.view.Window, src: android.graphics.Rect, dest: Bitmap): Boolean =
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
private fun WebViewHost(
    tab: BrowserTab,
    accentArgb: Int,
    bgArgb: Int,
    onScroll: (dy: Int, atTop: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val applied = remember(tab) { intArrayOf(0, 0, 0) }   // [bg, accent, set?]
    AndroidView(
        modifier = modifier,
        factory = { ctx -> FrameLayout(ctx) },
        update = { container ->
            // Paint the host and WebView in the theme background so pages don't flash white
            // before their first frame. Only touch the views when the colour actually changes —
            // setBackgroundColor invalidates the WebView, and this block runs on every recompose.
            if (applied[2] == 0 || applied[0] != bgArgb) {
                container.setBackgroundColor(bgArgb)
                tab.webView.setBackgroundColor(bgArgb)
                applied[0] = bgArgb
            }
            if (applied[2] == 0 || applied[1] != accentArgb) {
                tab.refreshLayout.setColorSchemeColors(accentArgb)
                applied[1] = accentArgb
            }
            applied[2] = 1
            // Each tab carries its own SwipeRefreshLayout (holding its WebView); we swap the
            // whole layout so the WebView is never re-parented and always stays measured.
            if (container.getChildAt(0) !== tab.refreshLayout) {
                (tab.refreshLayout.parent as? ViewGroup)?.removeView(tab.refreshLayout)
                // Add the new page on top first, then drop the old one — never an empty frame in between.
                container.addView(
                    tab.refreshLayout,
                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
                )
                for (k in container.childCount - 2 downTo 0) container.removeViewAt(k)
            }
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

private val ExpandedBarHeight = 102.dp
private val BarMargin = 10.dp
private val TabsCircleSize = 54.dp
private val IslandGap = 10.dp

@Composable
private fun BottomChrome(
    tab: BrowserTab,
    model: BrowserModel,
    backdrop: GlassBackdrop,
    swipe: PageSwipeState,
    minimized: Boolean,
    detach: State<Float>,
    chromeTint: Color?,
    onOpenOmni: () -> Unit,
    onOpenTabs: () -> Unit,
    onNewTab: () -> Unit,
    onSwipeBegin: (Boolean) -> Unit,
    onSwipeTab: (Int) -> Unit,
    onMenu: () -> Unit,
    onHide: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val corner by animateDpAsState(if (minimized) 26.dp else 30.dp, spring(dampingRatio = 1f, stiffness = 380f), label = "corner")
    val base = chromeGlass(c.isDark)
    // Let the page's own theme-color bleed faintly into the glass, like Safari.
    val style = if (chromeTint != null) base.copy(tint = tintGlass(base.tint, chromeTint)) else base

    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = BarMargin),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            // Back is its own glass circle on the left. Its slot widens/narrows smoothly (no
            // overshoot, no phantom gap when hidden) while the button itself fades and scales.
            val backP = animateFloatAsState(
                // With the bar expanded, Back lives inside it (first toolbar button); the floating
                // circle exists only while the bar is minimized — it slides out from under the pill.
                if (tab.canGoBack && minimized) 1f else 0f,
                spring(dampingRatio = 1f, stiffness = 380f),
                label = "backSlot",
            )
            val backVisible by remember { derivedStateOf { backP.value > 0.02f } }
            if (backVisible) {
                Box(
                    Modifier
                        .layout { measurable, constraints ->
                            val p = measurable.measure(constraints)
                            val gap = IslandGap.roundToPx()
                            val w = ((p.width + gap) * backP.value.coerceIn(0f, 1f)).roundToInt()
                            layout(w, p.height) { p.place(0, 0) }
                        }
                        .graphicsLayer {
                            val v = backP.value.coerceIn(0f, 1f)
                            alpha = (v * 1.6f).coerceAtMost(1f)
                            // Tucks right, underneath the pill, as v -> 0 (and emerges from there).
                            translationX = (1f - v) * (TabsCircleSize.toPx() + IslandGap.toPx())
                            scaleX = 0.6f + 0.4f * v
                            scaleY = 0.6f + 0.4f * v
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        },
                ) {
                    Box(
                        Modifier
                            .size(TabsCircleSize)
                            .graphicsLayer {
                                shadowElevation = 20.dp.toPx(); shape = CircleShape; clip = false
                                ambientShadowColor = Color.Black.copy(alpha = 0.3f)
                                spotShadowColor = Color.Black.copy(alpha = 0.35f)
                            }
                            .clip(CircleShape)
                            .liquidGlass(backdrop, style)
                            .bounceClick(pressedScale = 0.9f) { tab.webView.goBack() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = c.accent, modifier = Modifier.size(22.dp))
                    }
                }
            }

            // The main floating capsule: address pill, with the toolbar row below it when expanded.
            Column(
                Modifier
                    .weight(1f)
                    .graphicsLayer {
                        shadowElevation = 22.dp.toPx()
                        shape = RoundedCornerShape(corner)
                        clip = false
                        ambientShadowColor = Color.Black.copy(alpha = 0.3f)
                        spotShadowColor = Color.Black.copy(alpha = 0.35f)
                    }
                    .clip(RoundedCornerShape(corner))
                    .liquidGlass(backdrop, style, corner = corner)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
            ) {
                // Which neighbours exist for an address-bar swipe (within the group if grouped).
                val swipeList = tab.groupId?.let { gid -> model.tabsInGroup(gid) } ?: model.tabs.toList()
                val swipeIdx = swipeList.indexOf(tab)
                // On the Start Page this pill lifts out of the navbar (it becomes the page's own search bar).
                Box(
                    Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val p = measurable.measure(constraints)
                            val h = (p.height * (1f - detach.value).coerceIn(0f, 1f)).roundToInt()
                            layout(p.width, h) { p.place(0, 0) }
                        }
                        .graphicsLayer { alpha = (1f - detach.value * 2.4f).coerceIn(0f, 1f) },
                ) {
                    AddressPill(
                        tab = tab,
                        swipe = swipe,
                        canPrev = swipeIdx > 0 && LocalStore.current.settings.swipeAddressBar,
                        canNext = swipeIdx in 0 until swipeList.lastIndex && LocalStore.current.settings.swipeAddressBar,
                        onBegin = { onSwipeBegin(tab.groupId != null) },
                        onSwitch = onSwipeTab,
                        onClick = onOpenOmni,
                        onHide = onHide,
                    )
                }

                // The toolbar unfolds out of the address pill. One progress value drives its height
                // (layout only) and fade, so it never overshoots or re-composes per frame.
                val expand = animateFloatAsState(
                    if (minimized) 0f else 1f,
                    spring(dampingRatio = 1f, stiffness = 380f),
                    label = "toolbarExpand",
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val p = measurable.measure(constraints)
                            val h = (p.height * expand.value.coerceIn(0f, 1f)).roundToInt()
                            layout(p.width, h) { p.place(0, 0) }
                        }
                        .graphicsLayer {
                            val e = expand.value.coerceIn(0f, 1f)
                            alpha = e * e
                        },
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 6.dp).height(50.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        ToolbarButton(Icons.Rounded.ArrowBackIosNew, "Back", enabled = tab.canGoBack) { tab.webView.goBack() }
                        ToolbarButton(Icons.AutoMirrored.Rounded.ArrowForwardIos, "Forward", enabled = tab.canGoForward) { tab.webView.goForward() }
                        ToolbarButton(Icons.Rounded.Home, "Home", enabled = !tab.isBlank) { tab.goHome() }
                        ToolbarButton(Icons.Rounded.IosShare, "Share") { shareUrl(tab) }
                        ToolbarButton(Icons.Rounded.MoreHoriz, "Menu") { onMenu() }
                    }
                }
            }

            Spacer(Modifier.width(IslandGap))
            // A separate floating glass circle for Tabs — always on the right, like LiquidTube's
            // round Search button. When the bar collapses to just the URL, this is the tab icon beside it.
            TabsIsland(
                count = model.tabs.size,
                isPrivate = tab.incognito,
                backdrop = backdrop,
                style = style,
                size = TabsCircleSize,
                onClick = onOpenTabs,
                onLongClick = onNewTab,
            )
        }
    }
}

/**
 * The address pill as the Start Page's own search bar. It rises out of the navbar (translating up and
 * widening) as [detach] goes 0 -> 1, and sinks back into it when a page opens. Same pill as the
 * navbar's, so swiping it still switches tabs.
 */
@Composable
private fun HomeSearchBar(
    tab: BrowserTab,
    feed: FeedState,
    model: BrowserModel,
    swipe: PageSwipeState,
    backdrop: GlassBackdrop,
    detach: State<Float>,
    onBegin: (Boolean) -> Unit,
    onSwipeTab: (Int) -> Unit,
    onOpenOmni: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val show by remember { derivedStateOf { detach.value > 0.01f } }
    if (!show) return
    val style = chromeGlass(c.isDark)
    val swipeList = tab.groupId?.let { gid -> model.tabsInGroup(gid) } ?: model.tabs.toList()
    val swipeIdx = swipeList.indexOf(tab)
    val settings = LocalStore.current.settings
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            // Sits just above the navbar's capsule (toolbar row only, while on the Start Page).
            .padding(start = 14.dp, end = 14.dp, bottom = BarMargin + 70.dp + 12.dp)
            .graphicsLayer {
                val d = detach.value
                // While you swipe away from the Start Page the bar travels with the page; the instant the
                // new page takes over it is gone (it then sinks back into the navbar behind it).
                val gone = swipe.settling && !tab.isBlank
                alpha = (d * 1.8f).coerceIn(0f, 1f) * (if (gone) 0f else 1f) * (1f - feed.progress)
                translationX = if (swipe.active && !swipe.settling && tab.isBlank) swipe.offsetX.value else 0f
                // Starts down in the navbar where the pill was, then lifts into place (and steps aside for the news feed).
                translationY = (1f - d) * 62.dp.toPx() + feed.progress * 40.dp.toPx()
                scaleX = 0.84f + 0.16f * d
                scaleY = 0.9f + 0.1f * d
                shadowElevation = 22.dp.toPx(); shape = CircleShape; clip = false
                ambientShadowColor = Color.Black.copy(alpha = 0.3f); spotShadowColor = Color.Black.copy(alpha = 0.35f)
            }
            .clip(CircleShape)
            .liquidGlass(backdrop, style)
            .padding(horizontal = 8.dp, vertical = 7.dp),
    ) {
        AddressPill(
            tab = tab,
            swipe = swipe,
            canPrev = swipeIdx > 0 && settings.swipeAddressBar,
            canNext = swipeIdx in 0 until swipeList.lastIndex && settings.swipeAddressBar,
            onBegin = { onBegin(tab.groupId != null) },
            onSwitch = onSwipeTab,
            onClick = onOpenOmni,
        )
    }
}

/**
 * Shared horizontal slide for switching tabs. Both the across-page swipe and the address-bar
 * swipe drive the same [offsetX], so the page animates identically however you trigger it.
 */
@Stable
class PageSwipeState {
    val offsetX = Animatable(0f)
    /** Scope the swipe animations run in — owned by the screen, so they can never be cancelled mid-way. */
    lateinit var scope: kotlinx.coroutines.CoroutineScope
    /** Page width in px, so a commit can slide a full screen out/in. */
    var widthPx: Float = 1f
    /** True while a swipe (drag or its settle animation) is in progress: the pager shows. */
    var active by mutableStateOf(false)
    /** Snapshots used by the pager so we never transform the live WebView (which flickers). */
    var currentShot by mutableStateOf<Bitmap?>(null)
    var prevShot by mutableStateOf<Bitmap?>(null)
    var nextShot by mutableStateOf<Bitmap?>(null)

    fun clearShots() { currentShot = null; prevShot = null; nextShot = null; settleShot = null }

    /** After a switch, the incoming snapshot stays over the freshly-swapped live page, then fades out. */
    var settling by mutableStateOf(false)
    var settleShot by mutableStateOf<Bitmap?>(null)
    val shotAlpha = Animatable(1f)
    /** Direction of the last swipe (+1 next, -1 previous, 0 none) so the address pill can slide the same way. */
    var lastDir by mutableIntStateOf(0)
}

/**
 * Animate a tab switch: slide the current page out while the neighbour (which is already in the
 * pager strip) slides to centre, flip the model to it, then hand back to the live WebView.
 * [dir] = -1 previous (slide right), +1 next (slide left).
 */
private suspend fun PageSwipeState.animateSwitch(dir: Int, vx: Float, onSwitch: (Int) -> Unit) {
    val w = widthPx.coerceAtLeast(1f)
    val out = if (dir < 0) w else -w
    lastDir = dir
    // Carry the finger's release velocity into the settle, so it continues the motion instead of restarting.
    val v = if ((vx > 0f) == (dir < 0)) vx else 0f
    offsetX.animateTo(out, spring(dampingRatio = 1f, stiffness = 420f, visibilityThreshold = 0.5f), initialVelocity = v)
    // The incoming snapshot is now exactly on screen. Pin it there, bring the live page home underneath
    // and swap tabs — all in one frame, so nothing flashes.
    settleShot = if (dir > 0) nextShot else prevShot
    shotAlpha.snapTo(1f)
    settling = true
    offsetX.snapTo(0f)
    onSwitch(dir)
    kotlinx.coroutines.delay(170)                       // let the destination page paint a few frames
    shotAlpha.animateTo(0f, tween(400, easing = androidx.compose.animation.core.FastOutSlowInEasing))   // then melt the snapshot into the live page
    active = false
    settling = false
    clearShots()
    lastDir = 0
}

/**
 * The sliding pager shown only during a swipe: the current page's snapshot plus the two
 * neighbours' snapshots, positioned as a strip and moved by [state].offsetX. Using snapshots
 * (plain bitmaps) means we can freely transform them in a graphics layer — unlike the live
 * WebView — so the slide is smooth and never black.
 */
@Composable
private fun PageSwipePager(state: PageSwipeState, background: Color) {
    // Only the incoming neighbours are drawn here; the current page is the live (translated)
    // WebView underneath, so what you're looking at stays crisp during the slide.
    Box(Modifier.fillMaxSize()) {
        if (state.settling) {
            ShotCell(state.settleShot, background, alpha = { state.shotAlpha.value }) { 0f }
        } else {
            ShotCell(state.nextShot, background) { state.offsetX.value + state.widthPx }   // enters from the right
            ShotCell(state.prevShot, background) { state.offsetX.value - state.widthPx }   // enters from the left
        }
    }
}

@Composable
private fun ShotCell(shot: Bitmap?, background: Color, alpha: () -> Float = { 1f }, translationX: () -> Float) {
    val c = AppTheme.colors
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val tx = translationX()
                this.translationX = tx
                val d = (kotlin.math.abs(tx) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                scaleX = 1f - 0.04f * d; scaleY = 1f - 0.04f * d
                this.alpha = alpha() * (1f - 0.30f * d)
            }
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (shot != null) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val img = remember(shot) { shot.asImageBitmap() }
                // The screen copy stops above the floating bar; the page continues underneath it.
                val shotH = maxWidth * (shot.height.toFloat() / shot.width.toFloat())
                val stripH = (maxHeight - shotH).coerceAtLeast(0.dp)
                Image(
                    img, null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
                    alignment = Alignment.TopCenter,
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                )
                if (stripH > 0.dp) {
                    // Fill the part under the bar with the page's own bottom edge, mirrored and softly
                    // blurred — real colours instead of a flat (black) bar while the page loads in.
                    Box(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth().height(stripH + 2.dp)
                            .clipToBounds()
                            .graphicsLayer {
                                renderEffect = androidx.compose.ui.graphics.BlurEffect(28f, 28f, androidx.compose.ui.graphics.TileMode.Clamp)
                            },
                    ) {
                        Image(
                            img, null,
                            modifier = Modifier.fillMaxWidth().requiredHeight(shotH).graphicsLayer { scaleY = -1f },
                            contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                            alignment = Alignment.TopStart,
                        )
                    }
                }
            }
        } else {
            // No preview yet (a tab not rendered before) — show a calm placeholder, not a
            // stark black panel, so the slide still reads as "another page".
            Icon(Icons.Rounded.Language, null, tint = c.tertiaryLabel, modifier = Modifier.size(44.dp))
        }
    }
}

/** Blend the glass tint a touch toward a page's theme-color, keeping the glass translucency. */
private fun tintGlass(base: Color, accent: Color): Color {
    val t = 0.10f
    return Color(
        red = base.red + (accent.red - base.red) * t,
        green = base.green + (accent.green - base.green) * t,
        blue = base.blue + (accent.blue - base.blue) * t,
        alpha = base.alpha,
    )
}

@Composable
private fun TabsIsland(
    count: Int,
    isPrivate: Boolean,
    backdrop: GlassBackdrop,
    style: GlassStyle,
    size: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val c = AppTheme.colors
    val scope = rememberCoroutineScope()
    val real = androidx.compose.ui.platform.LocalHapticFeedback.current
    val hapticsOn = LocalStore.current.settings.hapticFeedback
    fun buzz(t: androidx.compose.ui.hapticfeedback.HapticFeedbackType) { if (hapticsOn) real.performHapticFeedback(t) }
    // hold: 0 -> 1 while the finger rests on it (a ring fills, the icon turns into a +).
    // burst: 0 -> 1 once "New Tab" fires (a ripple leaves the button and the button pops).
    val hold = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }

    Box(
        Modifier
            .size(size)
            // The ripple is drawn outside the circle's clip, so it can grow past the edge.
            .drawBehind {
                val b = burst.value
                if (b > 0f && b < 1f) {
                    drawCircle(c.accent.copy(alpha = 0.40f * (1f - b)), radius = this.size.minDimension / 2f * (1f + 0.75f * b))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    val sc = (1f - 0.08f * hold.value) * pop.value
                    scaleX = sc; scaleY = sc
                    shadowElevation = 20.dp.toPx()
                    shape = CircleShape
                    clip = false
                    ambientShadowColor = Color.Black.copy(alpha = 0.3f)
                    spotShadowColor = Color.Black.copy(alpha = 0.35f)
                }
                .clip(CircleShape)
                .liquidGlass(backdrop, style)
                .pointerInput(Unit) {
                    val holdMs = viewConfiguration.longPressTimeoutMillis.toInt()
                    detectTapGestures(
                        onPress = {
                            buzz(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            scope.launch { hold.snapTo(0f); hold.animateTo(1f, tween(holdMs, easing = androidx.compose.animation.core.LinearEasing)) }
                            try { tryAwaitRelease() } finally { scope.launch { hold.animateTo(0f, tween(180)) } }
                        },
                        onTap = { onClick() },
                        onLongPress = {
                            buzz(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(520)) }
                            scope.launch {
                                pop.snapTo(1.14f)
                                pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 380f))
                            }
                            onLongClick()
                        },
                    )
                }
                // The accent ring that fills as you hold.
                .drawWithContent {
                    drawContent()
                    val h = hold.value
                    if (h > 0.02f) {
                        val sw = 3.dp.toPx()
                        drawArc(
                            color = c.accent, startAngle = -90f, sweepAngle = 360f * h, useCenter = false,
                            topLeft = Offset(sw / 2f, sw / 2f),
                            size = androidx.compose.ui.geometry.Size(this.size.width - sw, this.size.height - sw),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // Icon: the tab count/private glyph melts into a + as the hold progresses.
            Box(Modifier.graphicsLayer { alpha = 1f - hold.value; val k = 1f - 0.25f * hold.value; scaleX = k; scaleY = k }, contentAlignment = Alignment.Center) {
                if (isPrivate) {
                    Icon(Icons.Rounded.VisibilityOff, "Tabs", tint = c.accent, modifier = Modifier.size(22.dp))
                } else {
                    Box(
                        Modifier.size(24.dp).border(2.dp, c.accent, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = count,
                            transitionSpec = {
                                if (targetState > initialState) {
                                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                                } else {
                                    (slideInVertically { -it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut())
                                }
                            },
                            label = "tabCount",
                        ) { n ->
                            Text(
                                if (n > 99) ":)" else "$n",
                                style = AppTheme.type.caption2.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                color = c.accent,
                            )
                        }
                    }
                }
            }
            Icon(
                Icons.Rounded.Add, "New tab", tint = c.accent,
                modifier = Modifier.size(28.dp).graphicsLayer {
                    alpha = hold.value
                    rotationZ = (1f - hold.value) * -90f
                    val k = 0.5f + 0.5f * hold.value
                    scaleX = k; scaleY = k
                },
            )
        }

        // "New Tab" hint that rises above the button while you hold.
        Box(
            Modifier
                .wrapContentSize(unbounded = true)
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    val a = ((hold.value - 0.2f) / 0.5f).coerceIn(0f, 1f)
                    alpha = a
                    translationY = -(size.toPx() * 0.0f) - 40.dp.toPx() + (1f - a) * 10.dp.toPx()
                    scaleX = 0.85f + 0.15f * a; scaleY = 0.85f + 0.15f * a
                }
                .clip(CircleShape)
                .background(Color(0xFF2B2B30).copy(alpha = 0.94f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text("New Tab", style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1)
        }
    }
}

@Composable
private fun AddressPill(
    tab: BrowserTab,
    swipe: PageSwipeState,
    canPrev: Boolean,
    canNext: Boolean,
    onBegin: () -> Unit,
    onSwitch: (Int) -> Unit,
    onClick: () -> Unit,
    onHide: () -> Unit = {},
) {
    val c = AppTheme.colors
    val scope = swipe.scope
    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (c.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f))
            // Swipe the address bar sideways to flip between tabs (within a group when grouped).
            // The page slides under the finger and a brisk flick commits even if it was short —
            // velocity-based, so you don't have to drag far. Drives the shared [swipe] offset,
            // so switching from here looks exactly like swiping across the page.
            .pointerInput(tab.id, canPrev, canNext) {
                val slop = viewConfiguration.touchSlop
                val velTrigger = 650.dp.toPx()      // ~px/sec; a deliberate flick
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var dx = 0f
                    var dy = 0f
                    var decided = false
                    var horizontal = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val pc = change.positionChange()
                        dx += pc.x
                        dy += pc.y
                        if (!decided && (abs(dx) > slop || abs(dy) > slop)) {
                            decided = true
                            horizontal = abs(dx) > abs(dy)
                            if (horizontal) onBegin()   // grab snapshots, show the pager
                        }
                        if (decided && !horizontal && dy > 0f) { change.consume(); tracker.addPosition(change.uptimeMillis, change.position) }
                        if (horizontal) {
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val resisted = when {
                                dx > 0f && !canPrev -> dx * 0.22f
                                dx < 0f && !canNext -> dx * 0.22f
                                else -> dx
                            }
                            // Undispatched: the page follows the finger on the very same frame.
                            scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { swipe.offsetX.snapTo(resisted) }
                        }
                    }
                    if (!horizontal) {
                        // Slide the address bar down to tuck the whole bar away.
                        val vy = tracker.calculateVelocity().y
                        if (decided && dy > 36.dp.toPx() || vy > 900.dp.toPx() && dy > slop) onHide()
                        return@awaitEachGesture
                    }
                    val vx = tracker.calculateVelocity().x
                    val distTrigger = swipe.widthPx * 0.30f   // commit once the page is visibly ~1/3 across
                    // Where the finger is heading counts too: a faster swipe needs less distance.
                    val reach = dx + vx * 0.16f
                    val goPrev = (reach > distTrigger || vx > velTrigger) && canPrev
                    val goNext = (reach < -distTrigger || vx < -velTrigger) && canNext
                    when {
                        goPrev -> scope.launch { swipe.animateSwitch(-1, vx, onSwitch) }
                        goNext -> scope.launch { swipe.animateSwitch(1, vx, onSwitch) }
                        else -> scope.launch {
                            swipe.offsetX.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 480f, visibilityThreshold = 0.5f), initialVelocity = vx)
                            swipe.active = false; swipe.clearShots()
                        }
                    }
                }
            }
            .bounceClick(pressedScale = 0.98f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Progress fill behind the label — eases up, then melts away when done.
        val animProgress by animateFloatAsState(
            targetValue = if (tab.loading) tab.progress.coerceIn(0.04f, 1f) else 0f,
            animationSpec = tween(durationMillis = 240),
            label = "progress",
        )
        if (animProgress > 0.01f) {
            Box(
                Modifier
                    .fillMaxWidth(animProgress)
                    .height(44.dp)
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(22.dp))
                    .background(c.accent.copy(alpha = 0.12f)),
            )
        }
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = {
                val d = swipe.lastDir
                (slideInHorizontally(tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { w -> d * w / 6 } + fadeIn(tween(300))) togetherWith
                    (slideOutHorizontally(tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { w -> -d * w / 6 } + fadeOut(tween(200)))
            },
            contentAlignment = Alignment.Center,
            label = "pillLabel",
        ) { tab ->
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .graphicsLayer {
                    // The label rides the drag (damped), so the bar itself visibly responds.
                    if (swipe.active && !swipe.settling) translationX = swipe.offsetX.value * 0.12f
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val secure = tab.url.startsWith("https://")
            if (tab.incognito) {
                Icon(Icons.Rounded.VisibilityOff, null, tint = c.secondaryLabel, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            } else if (!tab.isBlank) {
                Icon(
                    if (secure) Icons.Rounded.Lock else Icons.Rounded.Language,
                    null,
                    tint = c.secondaryLabel,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                when {
                    !tab.isBlank -> if (LocalStore.current.settings.showFullUrl) tab.url.removePrefix("https://").removePrefix("http://").removeSuffix("/") else displayHost(tab.url)
                    tab.incognito -> "Private Browsing"
                    else -> "Search or enter website"
                },
                style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium),
                color = if (tab.isBlank) c.tertiaryLabel else c.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        }
        // Reload / stop on the trailing edge.
        if (!tab.isBlank) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    // Tap: reload / stop. Hold: reload ignoring the cache ("hard reload").
                    .bounceClick(
                        pressedScale = 0.9f,
                        onLongClick = {
                            runCatching { tab.webView.clearCache(true) }
                            tab.webView.reload()
                            android.widget.Toast.makeText(tab.webView.context, "Reloaded without cache", android.widget.Toast.LENGTH_SHORT).show()
                        },
                    ) { tab.reloadOrStop() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (tab.loading) Icons.Rounded.Clear else Icons.Rounded.Refresh,
                    "Reload",
                    tint = c.secondaryLabel,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun ToolbarButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(
        Modifier
            .size(44.dp)
            .bounceClick(pressedScale = 0.84f, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, label,
            tint = if (enabled) c.accent else c.tertiaryLabel,
            modifier = Modifier.size(23.dp),
        )
    }
}

// ---------------------------------------------------------------- menu sheet

@Composable
private fun MenuSheet(
    tab: BrowserTab?,
    model: BrowserModel,
    backdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onSettings: () -> Unit,
    onLibrary: () -> Unit,
    onDownloads: () -> Unit,
    onFind: () -> Unit,
    onSiteSettings: () -> Unit,
    onRecent: () -> Unit,
) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val library = LocalStore.current.library
    val sync = LocalSync.current
    val translateLang = LocalStore.current.settings.translateLang
    val speakLang = com.example.liquidsurf.ui.Languages.effective(LocalStore.current.settings.appLanguage)
    val hasPage = tab?.isBlank == false
    val bookmarked = hasPage && library.isBookmarked(tab!!.url)
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.74f, stiffness = 500f), label = "menuCard")
    Box(
        Modifier
            .fillMaxSize()
            .background(if (c.isDark) Color.Black.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.05f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = ExpandedBarHeight + 20.dp)
                .graphicsLayer {
                    alpha = appear
                    val s = 0.85f + 0.15f * appear
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(1f, 1f)
                }
                .width(252.dp)
                .heightIn(max = 540.dp)
                .clip(RoundedCornerShape(22.dp))
                .liquidGlass(backdrop, com.example.liquidsurf.ui.theme.menuGlass(c.isDark), corner = 22.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
        ) {
            MenuRow("New Tab", Icons.Rounded.Add) {
                onDismiss(); model.newTab(select = true)
            }
            MenuRow("New Private Tab", Icons.Rounded.VisibilityOff) {
                onDismiss(); model.newTab(select = true, incognito = true)
            }
            MenuRow(
                if (bookmarked) "Remove Bookmark" else "Add Bookmark",
                if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                enabled = hasPage,
            ) {
                onDismiss(); tab?.let { library.toggleBookmark(it.url, it.title) }
            }
            MenuRow("Find on Page", Icons.Rounded.FindInPage, enabled = hasPage) {
                onDismiss(); onFind()
            }
            MenuRow(
                if (tab?.readerMode == true) "Hide Reader" else "Show Reader",
                Icons.AutoMirrored.Rounded.ChromeReaderMode,
                enabled = hasPage,
            ) {
                onDismiss(); tab?.toggleReader()
            }
            MenuRow(
                if (tab?.desktopSite == true) "Request Mobile Site" else "Request Desktop Site",
                if (tab?.desktopSite == true) Icons.Rounded.PhoneAndroid else Icons.Rounded.DesktopWindows,
                enabled = hasPage,
            ) {
                onDismiss(); tab?.toggleDesktopSite()
            }
            MenuRow("Translate Page", Icons.Rounded.Translate, enabled = hasPage) {
                onDismiss()
                tab?.let {
                    val lang = translateLang.ifBlank { java.util.Locale.getDefault().language.ifBlank { "en" } }
                    it.load("https://translate.google.com/translate?sl=auto&tl=$lang&u=" + android.net.Uri.encode(it.url))
                }
            }
            val inReading = hasPage && library.isInReadingList(tab!!.url)
            MenuRow(if (inReading) "Remove from Reading List" else "Add to Reading List", Icons.Rounded.Bookmarks, enabled = hasPage) {
                onDismiss(); tab?.let { library.toggleReadingList(it.url, it.title) }
            }
            MenuRow("Site Settings", Icons.Rounded.Tune, enabled = hasPage) { onSiteSettings() }
            MenuRow("Recently Closed Tabs", Icons.Rounded.History, enabled = model.recentlyClosed.isNotEmpty()) { onRecent() }
            MenuRow(
                if (com.example.liquidsurf.web.PageSpeaker.speaking) "Stop Listening" else "Listen to Page",
                Icons.AutoMirrored.Rounded.VolumeUp, enabled = hasPage,
            ) {
                onDismiss()
                tab?.let { com.example.liquidsurf.web.PageSpeaker.toggle(it, context, speakLang) }
            }
            MenuRow("Send to My Devices", Icons.Rounded.Devices, enabled = hasPage && tab?.incognito == false) {
                onDismiss(); tab?.let { LocalSyncSend(sync, it) }
            }
            MenuRow("Print / Save as PDF", Icons.Rounded.Print, enabled = hasPage) {
                onDismiss()
                tab?.let {
                    runCatching {
                        val pm = context.getSystemService(Context.PRINT_SERVICE) as android.print.PrintManager
                        val name = it.title.ifBlank { "page" }
                        pm.print(name, it.webView.createPrintDocumentAdapter(name), android.print.PrintAttributes.Builder().build())
                    }
                }
            }
            MenuRow("Add to Home Screen", Icons.Rounded.AddToHomeScreen, enabled = hasPage) {
                onDismiss(); tab?.let { addToHomeScreen(context, it.url, it.title, it.favicon) }
            }
            MenuRow("Reload", Icons.Rounded.Refresh, enabled = hasPage) {
                onDismiss(); tab?.webView?.reload()
            }
            MenuRow("Copy Link", Icons.Rounded.ContentCopy, enabled = hasPage) {
                onDismiss()
                tab?.let {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("url", com.example.liquidsurf.web.LinkCleaner.cleanIfEnabled(it.url)))
                }
            }
            MenuRow("Share…", Icons.Rounded.IosShare, enabled = hasPage) {
                onDismiss(); tab?.let { shareUrl(it) }
            }
            MenuDivider()
            MenuRow("Bookmarks & History", Icons.Rounded.Bookmarks) {
                onLibrary()
            }
            MenuRow("Downloads", Icons.Rounded.Download) {
                onDownloads()
            }
            MenuRow("Settings", Icons.Rounded.Settings) {
                onSettings()
            }
            MenuDivider()
            MenuRow("Close Tab", Icons.Rounded.Close, destructive = true) {
                onDismiss(); tab?.let { model.closeTab(it) }
            }
        }
    }
}

@Composable
private fun MenuDivider() {
    androidx.compose.material3.HorizontalDivider(
        Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        thickness = 0.5.dp,
        color = AppTheme.colors.separator.copy(alpha = 0.5f),
    )
}

@Composable
private fun MenuRow(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val tint = when {
        !enabled -> c.tertiaryLabel
        destructive -> Color(0xFFFF453A)
        else -> c.label
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AppTheme.type.callout, color = tint, modifier = Modifier.weight(1f))
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ReceivedBar(page: com.example.liquidsurf.data.SentPage, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .statusBarsPadding()
            .padding(top = 10.dp, start = 16.dp, end = 16.dp)
            .graphicsLayer {
                shadowElevation = 18.dp.toPx(); shape = RoundedCornerShape(24.dp); clip = false
                ambientShadowColor = Color.Black.copy(alpha = 0.35f); spotShadowColor = Color.Black.copy(alpha = 0.4f)
            }
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF2B2B30))
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f, fill = false)) {
            Text("From ${page.fromDevice}", style = AppTheme.type.caption, color = Color.White.copy(alpha = 0.6f), maxLines = 1)
            Text(
                page.title.ifBlank { displayHost(page.url) },
                style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium), color = Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.clip(CircleShape).bounceClick(pressedScale = 0.9f, onClick = onOpen).padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text("Open", style = AppTheme.type.headline, color = c.accent)
        }
        Box(Modifier.clip(CircleShape).bounceClick(pressedScale = 0.9f, onClick = onDismiss).padding(8.dp)) {
            Icon(Icons.Rounded.Close, "Dismiss", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun UndoBar(backdrop: GlassBackdrop, closedKey: Any?, onUndo: () -> Unit, onDismiss: () -> Unit) {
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
            remaining.animateTo(0f, tween(4500, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 96.dp),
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
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Tab closed", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium), color = c.label)
            Spacer(Modifier.width(14.dp))
            Box(
                Modifier.clip(CircleShape).bounceClick(pressedScale = 0.9f, onClick = onUndo).padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("Undo", style = AppTheme.type.headline, color = c.accent)
            }
        }
    }
}

private fun LocalSyncSend(sync: SyncController?, tab: BrowserTab) { sync?.sendPage(tab.url, tab.title) }

private fun addToHomeScreen(context: Context, url: String, title: String, favicon: android.graphics.Bitmap?) {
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

private fun shareUrl(tab: BrowserTab) {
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
private fun ChromeHandle(visible: Boolean, backdrop: GlassBackdrop, onShow: () -> Unit, modifier: Modifier = Modifier) {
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
        Box(Modifier.size(width = 64.dp, height = 7.dp).clip(CircleShape).liquidGlass(backdrop, chromeGlass(c.isDark))
            .background(c.label.copy(alpha = 0.28f)))
    }
}
