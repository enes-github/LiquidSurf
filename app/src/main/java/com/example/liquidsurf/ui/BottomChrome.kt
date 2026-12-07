package com.example.liquidsurf.ui

import com.example.liquidsurf.ui.glass.colorUnder
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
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

internal val ExpandedBarHeight = 102.dp
internal val BarMargin = 10.dp
internal val TabsCircleSize = 54.dp
internal val IslandGap = 10.dp

@Composable
internal fun BottomChrome(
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
    slim: Boolean = false,
) {
    // The slim folded bar (pages with pinned controls) is lower, but keeps the full width.
    val prefs = LocalStore.current.settings
    val low = (slim || prefs.barCompact) && minimized
    val pillHeight by animateDpAsState(if (low) 36.dp else 44.dp, label = "pillHeight")
    val capsulePad by animateDpAsState(if (low) 3.dp else 7.dp, label = "capsulePad")
    val circle by animateDpAsState(if (low) 42.dp else TabsCircleSize, label = "circle")
    val c = AppTheme.colors
    val corner by animateDpAsState(if (minimized) 26.dp else 30.dp, spring(dampingRatio = 1f, stiffness = 380f), label = "corner")
    val base = chromeGlass(c.isDark)
    // Let the page's own theme-color bleed faintly into the glass, like Safari.
    val style = if (chromeTint != null) base.copy(tint = tintGlass(base.tint, chromeTint)) else base

    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = if (low) 10.dp else 14.dp, vertical = BarMargin),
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
                if (tab.canGoBack && minimized && prefs.barFloatingBack) 1f else 0f,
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
                            .size(circle)
                            .graphicsLayer {
                                shadowElevation = 20.dp.toPx(); shape = CircleShape; clip = false
                                ambientShadowColor = Color.Black.copy(alpha = 0.3f)
                                spotShadowColor = Color.Black.copy(alpha = 0.35f)
                            }
                            .clip(CircleShape)
                            .liquidGlass(backdrop, style)
                            .bounceClick(pressedScale = 0.9f) { tab.goBackSmart() },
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
                    .padding(horizontal = if (low) 4.dp else 8.dp, vertical = capsulePad),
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
                        height = pillHeight,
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
                        ToolbarButton(Icons.Rounded.ArrowBackIosNew, "Back", enabled = tab.canGoBack) { tab.goBackSmart() }
                        ToolbarButton(Icons.AutoMirrored.Rounded.ArrowForwardIos, "Forward", enabled = tab.canGoForward) { tab.webView.goForward() }
                        when (prefs.barMiddleButton) {
                            1 -> ToolbarButton(Icons.Rounded.Add, "New Tab") { onNewTab() }
                            2 -> {
                                val library = LocalStore.current.library
                                val saved = !tab.isBlank && library.isBookmarked(tab.url)
                                ToolbarButton(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "Bookmark", enabled = !tab.isBlank) {
                                    library.toggleBookmark(tab.url, tab.title)
                                }
                            }
                            3 -> ToolbarButton(Icons.Rounded.Refresh, "Reload", enabled = !tab.isBlank) { tab.webView.reload() }
                            else -> ToolbarButton(Icons.Rounded.Home, "Home", enabled = !tab.isBlank) { tab.goHome() }
                        }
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
                size = circle,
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
internal fun HomeSearchBar(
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
internal suspend fun PageSwipeState.animateSwitch(dir: Int, vx: Float, onSwitch: (Int) -> Unit) {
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
internal fun PageSwipePager(state: PageSwipeState, background: Color) {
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
internal fun ShotCell(shot: Bitmap?, background: Color, alpha: () -> Float = { 1f }, translationX: () -> Float) {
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
internal fun tintGlass(base: Color, accent: Color): Color {
    val t = 0.10f
    return Color(
        red = base.red + (accent.red - base.red) * t,
        green = base.green + (accent.green - base.green) * t,
        blue = base.blue + (accent.blue - base.blue) * t,
        alpha = base.alpha,
    )
}

@Composable
internal fun TabsIsland(
    count: Int,
    isPrivate: Boolean,
    backdrop: GlassBackdrop,
    style: GlassStyle,
    size: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val c = AppTheme.colors
    // The counter keeps the accent while it reads well; over a surface where it wouldn't, it turns darker
    // (or lighter on a dark one).
    val surface = remember(backdrop, backdrop.snapshot, backdrop.background, style.tint) { style.tint.compositeOver(backdrop.colorUnder(0.9f)) }
    val ink by androidx.compose.animation.animateColorAsState(readableOn(surface, c.accent), tween(250), label = "tabInk")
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
                    Icon(Icons.Rounded.VisibilityOff, "Tabs", tint = ink, modifier = Modifier.size(22.dp))
                } else {
                    Box(
                        Modifier.size(24.dp).border(2.dp, ink, RoundedCornerShape(7.dp)),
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
                                color = ink,
                            )
                        }
                    }
                }
            }
            Icon(
                Icons.Rounded.Add, "New tab", tint = ink,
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
internal fun AddressPill(
    tab: BrowserTab,
    swipe: PageSwipeState,
    canPrev: Boolean,
    canNext: Boolean,
    onBegin: () -> Unit,
    onSwitch: (Int) -> Unit,
    onClick: () -> Unit,
    onHide: () -> Unit = {},
    height: androidx.compose.ui.unit.Dp = 44.dp,
) {
    val c = AppTheme.colors
    val scope = swipe.scope
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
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
        if (!tab.isBlank && LocalStore.current.settings.barReload) {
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
internal fun ToolbarButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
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

/** [accent] if it has enough contrast on [surface], else a darker or lighter shade of it. */
private fun readableOn(surface: Color, accent: Color): Color {
    fun contrast(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return if (la > lb) la / lb else lb / la
    }
    if (contrast(accent, surface) >= 3.2f) return accent
    val dark = androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.7f)
    val light = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.8f)
    return if (contrast(dark, surface) >= contrast(light, surface)) dark else light
}
