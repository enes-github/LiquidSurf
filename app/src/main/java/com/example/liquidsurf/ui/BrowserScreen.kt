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
            syncManager.listen { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { sync.syncNow() } }
            kotlinx.coroutines.delay(5_000)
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
        // The Start Page again once the launch screen and its entrance have finished.
        if (model.current?.isBlank == true) { kotlinx.coroutines.delay(2800); if (model.current?.isBlank == true) snapper[0]?.invoke() }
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

    // The bar folds into a single line a second after it opens (longer when you opened it yourself).
    var openedByTap by remember { mutableStateOf(false) }
    LaunchedEffect(minimized, tab?.id, homeMode, overlayActive, model.switcherOpen, store.settings.autoMinimize, store.settings.autoMinimizeSeconds) {
        if (minimized) { openedByTap = false; return@LaunchedEffect }
        if (homeMode || overlayActive || model.switcherOpen || tab == null || !store.settings.autoMinimize) return@LaunchedEffect
        val wait = store.settings.autoMinimizeSeconds * 1000L
        kotlinx.coroutines.delay(if (openedByTap) maxOf(3500L, wait) else wait)
        minimized = true
    }

    // Pages with controls pinned to the bottom (video players, web apps) can't be scrolled out from under the
    // bar. Like Safari: the page ends just above a slimmer folded pill, the margin behind it takes the page's own
    // bottom colour so it reads as part of the site, and opening the bar floats over the page without resizing it.
    // What the bar is doing. Each tab remembers its own answer, so switching to one that needs the slim
    // bar is slim at once; a tab not looked at yet carries on as the bar was until it is.
    var pinnedBottom by remember { mutableStateOf(false) }
    androidx.compose.runtime.remember(tab?.id) { tab?.pinnedBottom?.let { pinnedBottom = it } }
    LaunchedEffect(tab?.id, tab?.url) {
        val t = tab ?: return@LaunchedEffect
        if (t.isBlank) return@LaunchedEffect
        // Checked again and again, both ways. Going back to the full bar takes several clear "no"s in a
        // row (a few seconds), so a page that is loading or changing screens doesn't make it flip.
        var misses = 0
        while (true) {
            t.webView.evaluateJavascript(PINNED_BOTTOM_JS) { r ->
                when {
                    r == null -> {}
                    r.contains("yes") -> { misses = 0; pinnedBottom = true; t.pinnedBottom = true }
                    r.contains("no") && !t.loading -> if (++misses >= (if (pinnedBottom) 5 else 2)) { pinnedBottom = false; t.pinnedBottom = false }
                }
            }
            // The margin behind the slim bar takes the site's own background: steady, unlike the screen's pixels.
            if (pinnedBottom) t.webView.evaluateJavascript(PAGE_COLOR_JS) { r ->
                com.example.liquidsurf.web.parseCssColor(r)?.let { t.pageColor = it }
            }
            kotlinx.coroutines.delay(800L)
        }
    }
    val slim = pinnedBottom && !homeMode && store.settings.barSlimOnPinned
    // Read by the scroll callback, which can outlive this pass.
    val slimNow = androidx.compose.runtime.rememberUpdatedState(slim)
    val pageBottom = if (slim && !chromeHidden) navInset + BarMargin + 48.dp else 0.dp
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
    LaunchedEffect(model.currentIndex) {
        // A tab that needs the slim bar arrives slim; the others open the bar as before.
        if (!keepBarOnSwitch) minimized = store.settings.barSlimOnPinned && model.current?.pinnedBottom == true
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
                                    // The slim bar opens only when tapped; scrolling down folds it again.
                                    slimNow.value -> if (scrollAcc[0] > 48f) minimized = true
                                    atTop -> minimized = false
                                    scrollAcc[0] > 48f -> if (store.settings.hideBarOnScroll) minimized = true
                                    scrollAcc[0] < -32f -> minimized = false
                                }
                            },
                            // Start below the status bar so the top of a page is never hidden under it.
                            modifier = Modifier.fillMaxSize().padding(top = statusInset, bottom = pageBottom),
                        )
                        tab.restoredShot?.let { shot ->
                            androidx.compose.foundation.Image(
                                shot.asImageBitmap(), null,
                                contentScale = androidx.compose.ui.layout.ContentScale.FillWidth, alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize().padding(top = statusInset),
                            )
                        }
                        // Offline with a remembered page: keep showing it, with a way to retry.
                        if (tab.restoredShot != null && tab.loadError != null) {
                            Box(Modifier.fillMaxSize().padding(top = statusInset + 10.dp), contentAlignment = Alignment.TopCenter) {
                                Text(
                                    "Offline · Try Again", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = Color.White,
                                    modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.7f))
                                        .clickable { tab.loadError = null; tab.webView.reload() }.padding(horizontal = 18.dp, vertical = 10.dp),
                                )
                            }
                        }
                        val failure = tab.loadError?.takeIf { tab.restoredShot == null }
                        if (failure != null && !tab.isBlank) {
                            ErrorPage(tab.url, failure, onRetry = { tab.loadError = null; tab.webView.reload() }, modifier = Modifier.padding(top = statusInset),
                                onInsecure = if (tab.insecureUrl != null) ({ tab.openInsecure() }) else null)
                        }
                        tab.authPrompt?.let { AuthDialog(it) { tab.authPrompt = null } }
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
            if (pageBottom > 0.dp) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(pageBottom).background(pinnedColor))
            } else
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
                    backdrop = if (slim) solid else backdrop,
                    slim = slim,
                    swipe = swipe,
                    minimized = minimized && !homeMode,
                    detach = detach,
                    chromeTint = tab.themeColor?.let { Color(it) },
                    // Tapping the single-line bar opens it up; tapping the open bar's address starts typing.
                    onOpenOmni = { if (minimized && !homeMode) { openedByTap = true; minimized = false } else omniOpen = true },
                    onOpenTabs = {
                        snapper[0]?.invoke()
                        tab.capture()
                        model.switcherOpen = true
                    },
                    onNewTab = { model.newTab(select = true) },
                    onHold = { held = it },
                    onSwipeBegin = { withinGroup -> beginSwipe(withinGroup) },
                    onSwipeTab = { dir -> keepBarOnSwitch = true; model.switchRelative(dir, withinGroup = model.current?.groupId != null) },
                    onMenu = { menuOpen = true },
                    onHide = { if (store.settings.barSwipeHide) chromeHidden = true },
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
                    // The menu is glass: left in place, this bar would show through it.
                    modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = underMenu },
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
                onFind = { menuOpen = false; findOpen = true; com.example.liquidsurf.data.Usage.feature("find") },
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
            val siteHost = displayHost(tab?.url ?: "")
            val adsBefore = remember { com.example.liquidsurf.web.SitePrefs.get(siteHost, com.example.liquidsurf.web.SitePrefs.ADS) }
            SiteSettingsDialog(host = siteHost, backdrop = backdrop) {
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
            if (page == null) held = null else HoldMenu(what, page, openUrl = ::openUrl) { held = null }
        }
        preview?.let { (address, private) ->
            LinkPreview(address, private, onOpen = { preview = null; model.newTab(url = address, select = true, incognito = private) }) { preview = null }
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
                    devices = syncCtl?.manager?.devices?.toList() ?: emptyList(),
                    onOpenRemote = { url -> model.newTab(url = url, select = true) },
                )
            }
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
                    onUndo = { model.newTab(url = page.url, select = true); model.switcherOpen = false; store.sync.dismiss(page) },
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
            t.goBackSmart() -> Unit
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
    // A page opened from Settings (help, accounts, issues…): Back from its first page returns to Settings.
    var openedFromSettings by remember { mutableStateOf<Pair<Long, String?>?>(null) }
    var tabsInSettings by remember { mutableStateOf(emptySet<Long>()) }
    var lastSettingsPage by remember { mutableStateOf<String?>(null) }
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
    var pickLogin by remember { mutableStateOf<List<com.example.liquidsurf.data.SavedLogin>?>(null) }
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
    if (pwTab?.passwordSave == null) pwTab?.passwordFill?.let { found ->
        UndoBar(
            backdrop = backdrop, closedKey = found.first().id,
            onUndo = { pickLogin = found },
            onDismiss = { pwTab.passwordFill = null },
            message = "Saved logins",
            detail = if (found.size == 1) listOf(found.first().username, found.first().host).filter { it.isNotBlank() }.joinToString(" · ") else "${found.size} accounts for this site",
            action = "Choose", millis = 8_000, atTop = true, closable = true,
        )
    }
    pickLogin?.let { options ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pickLogin = null },
            title = { androidx.compose.material3.Text("Fill with") },
            text = {
                androidx.compose.foundation.layout.Column {
                    options.forEach { login ->
                        androidx.compose.material3.Text(
                            login.username.ifBlank { login.host }, color = c.label,
                            modifier = Modifier.fillMaxWidth().clickable { pickLogin = null; pwTab?.fillPassword(login) }.padding(vertical = 12.dp),
                        )
                    }
                    androidx.compose.material3.Text(
                        "Suggest a Strong Password", color = c.accent,
                        modifier = Modifier.fillMaxWidth().clickable { pickLogin = null; pwTab?.suggestPassword(com.example.liquidsurf.data.PasswordStore.generate()) }.padding(vertical = 12.dp),
                    )
                }
            },
            confirmButton = { androidx.compose.material3.TextButton({ pickLogin = null }) { androidx.compose.material3.Text("Cancel", color = c.secondaryLabel) } },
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
                applied[0] = bgArgb
            }
            if (tab.themeBackground != bgArgb) tab.themeBackground = bgArgb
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
   if(getComputedStyle(e).position==='fixed'){
    var f=e.getBoundingClientRect(),atBottom=f.bottom>h-8,wide=f.width>w*0.8;
    if(atBottom&&wide&&f.height>28&&f.height<h*0.4)return 'yes';
    if(atBottom&&wide&&f.height>h*0.9&&!scrolls)return 'yes';
   }
   e=e.parentElement;
  }
 }
 return 'no';
}catch(e){return 'no'}})()
"""

