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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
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
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.zIndex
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
import com.example.liquidsurf.ui.theme.quiet
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.displayHost

internal val ExpandedBarHeight = 102.dp
/** The one-line bar's capsule: the 44 dp pill and its 7 dp glass edge above and below (also the Start Page's bar). */
internal val OneLineBarHeight = 58.dp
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
    /** Touch and hold on "address", "back" or "forward". */
    onHold: (String) -> Unit = {},
    /** A toolbar button other than Back/Forward/Home/New Tab/Bookmark/Share/Menu was tapped (Find, Reader, …). */
    onAction: (com.example.liquidsurf.data.BarAction) -> Unit = {},
    /** The site icon in the address bar: the site panel. */
    onSitePanel: () -> Unit = {},
    /** Swipe up on the bar for the tabs (the page follows it). */
    reveal: TabsReveal? = null,
    /**
     * The bar's form (folded, low, floating Back, Start Page), moving continuously: springing between forms at
     * rest, and following a tab swipe between the two tabs' forms. Null: from [minimized] and [slim] directly.
     */
    form: State<BarForm>? = null,
    /** The page colour the slim bar's glass shows over a page with pinned controls (blended in by the form's solid). */
    flatColor: () -> Color = { Color.Transparent },
    /** Look, address bar position and tab bar (Customize Toolbar). */
    plan: BarPlan = BarPlan(),
    /** Which part this is: the whole bar, or (address bar on top) the top part or the bottom buttons. */
    part: BarPart = BarPart.ALL,
    /** For the top part: a colour laid in its glass (the page's top colour), so it blends with the page's header. */
    topFlat: (() -> Color)? = null,
    /** Docked: how far the bar has slid away with the scroll (0..1), read every frame. */
    dockSlide: (() -> Float)? = null,
) {
    // The slim folded bar (pages with pinned controls) is lower, but keeps the full width.
    val prefs = LocalStore.current.settings
    val formNow = form ?: remember(minimized, slim, prefs.barCompact, tab.canGoBack, prefs.barFloatingBack) {
        androidx.compose.runtime.mutableStateOf(BarForm(
            home = if (tab.isBlank) 1f else 0f,
            folded = if (minimized) 1f else 0f,
            low = if ((slim || prefs.barCompact) && minimized) 1f else 0f,
            back = if (tab.canGoBack && minimized && prefs.barFloatingBack) 1f else 0f,
        ))
    }
    // All sizes come from the one form value, so every pair of forms (expanded, mini, slim mini, Start Page)
    // morphs smoothly, in step with a swipe and exactly at the new form when it lands.
    // With the address bar on top (floating) the top part collapses with the bar too: it folds into the slim,
    // low one-line pill while the buttons below slide away, as the whole bar folds at the bottom.
    val lay = barLayout(topFold(formNow.value, part == BarPart.ADDRESS && !plan.docked), TabsCircleSize.value)
    // Over a page with pinned controls the glass shows the page's own colour instead of the live page; between the
    // two (a swipe, the bar settling) that colour fades in or out with the form, so the look never switches at once.
    val flat: () -> Color = topFlat ?: { flatColor().let { col -> col.copy(alpha = col.alpha * formNow.value.solid.coerceIn(0f, 1f)) } }
    val pillHeight = lay.pillHeight.dp
    val capsulePad = lay.capsulePad.dp
    val circle = lay.circle.dp
    val c = AppTheme.colors
    val corner = lay.corner.dp
    val sidePad = lay.sidePad.dp
    val innerPad = lay.innerPad.dp
    val base = chromeGlass(c.isDark)
    // Let the page's own theme-color bleed faintly into the glass, like Safari.
    val tinted = if (chromeTint != null) base.copy(tint = tintGlass(base.tint, chromeTint)) else base
    // One glass everywhere: the Start Page's bars are the same liquid glass (refraction, sheen, rim, fringe) as
    // over web pages, so a swipe between the two only changes the glass's shape and place, never its material.
    // The Start Page's bar sits over a dark, even wash where the same glass would look flat: there it gets a little
    // more light (sheen, rim) and a thinner tint, so it has the vibrancy it has over a page. Docked, the glass keeps
    // its blur and refraction but has no rim or shine at its edges.
    val homeK = formNow.value.home.coerceIn(0f, 1f)
    val vivid = tinted.copy(
        tint = tinted.tint.copy(alpha = tinted.tint.alpha * (1f - 0.2f * homeK)),
        sheen = tinted.sheen + 0.08f * homeK, rim = tinted.rim + 0.3f * homeK,
    )
    val style = if (plan.docked) vivid.copy(rim = 0f, sheen = 0f, edge = Color.Transparent) else vivid

    val docked = plan.docked
    val circleAt = remember { arrayOf(androidx.compose.ui.geometry.Rect.Zero) }
    // The whole part's bounds: a menu opened from a button in it clears all of the bar (the docked address row too).
    val partAt = remember { arrayOf(androidx.compose.ui.geometry.Rect.Zero) }
    fun anchorOf(button: androidx.compose.ui.geometry.Rect): androidx.compose.ui.geometry.Rect {
        val p = partAt[0]
        return if (p.isEmpty) button else androidx.compose.ui.geometry.Rect(button.left, minOf(button.top, p.top), button.right, maxOf(button.bottom, p.bottom))
    }
    val showAddress = part != BarPart.BUTTONS
    // This part sits at the top of the screen (the address bar on top) or at the bottom.
    val atTop = part == BarPart.ADDRESS
    val rows = if (part == BarPart.BUTTONS) plan.buttonPart else plan.addressPart
    val capsuleCorner = if (docked) 0.dp else corner
    // The buttons on their own (address bar on top): a slim full pill, 50dp of buttons and 4dp above and below.
    val partCorner = if (part == BarPart.BUTTONS) 29.dp else corner
    // Rows fold with the bar's form; docked, nothing folds: the whole bar slides off screen instead (but it stays
    // on the Start Page), and the buttons on their own (address bar on top) slide away when the bar folds.
    val expand = remember(formNow, docked) { derivedStateOf { if (docked) 1f else 1f - formNow.value.folded } }
    // Floating, the Start Page keeps its one-line bar: the tab row folds away with the bar's form (and grows back on
    // a site); docked, the tab row stays on the Start Page. Switching the look eases between the two.
    val dockedK by androidx.compose.animation.core.animateFloatAsState(if (docked) 1f else 0f,
        spring(dampingRatio = 0.86f, stiffness = 380f), label = "tabsDocked")
    val tabsExpand = remember(formNow) { derivedStateOf { tabsShown(formNow.value.folded, formNow.value.home, dockedK) } }
    val slide = remember(formNow, docked, part) {
        derivedStateOf {
            val f = formNow.value
            when {
                docked && dockSlide != null -> if (f.home >= 0.999f) 0f else dockSlide().coerceIn(0f, 1f) * (1f - f.home)
                docked -> (f.folded * (1f - f.home)).coerceIn(0f, 1f)
                part == BarPart.BUTTONS -> f.folded.coerceIn(0f, 1f)
                else -> 0f
            }
        }
    }
    @Composable
    fun buttonRow() {
        Row(
            // Under the address row a small gap; on its own (address bar on top) centred in its pill. Equal slots
            // across the width, each button in the middle of its own.
            Modifier.fillMaxWidth().padding(top = if (part == BarPart.BUTTONS) 0.dp else 6.dp).height(50.dp).padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The four customisable slots (Customize Toolbar), then Menu, which always stays.
            val library = LocalStore.current.library
            val holdHistory = prefs.holdHistory == 0
            prefs.barSlots.forEach { a ->
                val saved = a == com.example.liquidsurf.data.BarAction.BOOKMARK && !tab.isBlank && library.isBookmarked(tab.url)
                val on = barEnabled(a, !tab.isBlank, tab.canGoBack, tab.canGoForward)
                val hold: (() -> Unit)? = when (a) {
                    com.example.liquidsurf.data.BarAction.BACK -> if (holdHistory) ({ onHold("back") }) else null
                    com.example.liquidsurf.data.BarAction.FORWARD -> if (holdHistory) ({ onHold("forward") }) else null
                    else -> null
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ToolbarButton(barIcon(a, saved), a.label, enabled = on, onLongClick = hold) {
                    when (a) {
                        com.example.liquidsurf.data.BarAction.BACK -> tab.goBackOrHome()
                        com.example.liquidsurf.data.BarAction.FORWARD -> tab.goForwardSmart()
                        com.example.liquidsurf.data.BarAction.HOME -> tab.goHome()
                        com.example.liquidsurf.data.BarAction.NEW_TAB -> onNewTab()
                        com.example.liquidsurf.data.BarAction.BOOKMARK -> library.toggleBookmark(tab.url, tab.title)
                        com.example.liquidsurf.data.BarAction.SHARE -> shareUrl(tab)
                        else -> onAction(a)
                    }
                } }
            }
            val menuAt = remember { arrayOf(androidx.compose.ui.geometry.Rect.Zero) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(Modifier.anchorBounds(menuAt)) { ToolbarButton(Icons.Rounded.MoreHoriz, "Menu") { PopAnchors.menu = anchorOf(menuAt[0]); onMenu() } }
            }
            // Docked, Tabs is a button in this row (no round glass button beside the bar).
            if (plan.tabsInButtonRow) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TabsCountButton(model.tabs.size, tab.incognito, onClick = onOpenTabs, onLongClick = when (prefs.holdTabs) {
                    0 -> onNewTab
                    1 -> ({ onAction(com.example.liquidsurf.data.BarAction.PRIVATE) })
                    else -> null
                })
            }
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .anchorBounds(partAt)
            .graphicsLayer {
                val k = slide.value
                if (k > 0f) translationY = k * (size.height + if (docked) 0f else BarMargin.toPx()) * (if (atTop) -1f else 1f)
            }
            .then(
                if (docked) Modifier
                else (if (atTop) Modifier.statusBarsPadding() else Modifier.navigationBarsPadding()).padding(horizontal = sidePad, vertical = BarMargin),
            ),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = if (atTop) Alignment.Top else Alignment.Bottom,
        ) {
            // Back is its own glass circle on the left. Its slot widens/narrows smoothly (no
            // overshoot, no phantom gap when hidden) while the button itself fades and scales.
            // With the bar expanded, Back lives inside it (first toolbar button); the floating
            // circle exists only while the bar is minimized — it slides out from under the pill.
            if (!docked && showAddress) {
                val backP = remember(formNow) { derivedStateOf { formNow.value.back } }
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
                            // Drawn above the pill, never under it: the pill's left edge moves aside as the slot opens,
                            // and the button grows (0.6 -> 1) and fades in (0 -> 1) in that space from the first pixel.
                            .zIndex(1f)
                            .graphicsLayer {
                                val v = backP.value.coerceIn(0f, 1f)
                                alpha = sideButtonAlpha(v)
                                val k = sideButtonScale(v)
                                scaleX = k; scaleY = k
                                transformOrigin = TransformOrigin(0f, 0.5f)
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
                                .liquidGlass(backdrop, style, flat = flat)
                                .anchorBounds(circleAt)
                                // On the Start Page (nothing to go back to) the same button is the menu.
                                .bounceClick(pressedScale = 0.9f) { if (tab.isBlank) { PopAnchors.menu = anchorOf(circleAt[0]); onMenu() } else tab.goBackOrHome() },
                            contentAlignment = Alignment.Center,
                        ) {
                            // Back and ••• cross-fade in place with the bar's form (a swipe between a page and the Start Page).
                            Icon(Icons.Rounded.ArrowBackIosNew, if (tab.isBlank) null else "Back", tint = c.accent,
                                modifier = Modifier.size(22.dp).graphicsLayer { alpha = 1f - menuShare(formNow.value) })
                            Icon(Icons.Rounded.MoreHoriz, if (tab.isBlank) "Menu" else null, tint = c.accent,
                                modifier = Modifier.size(26.dp).graphicsLayer { alpha = menuShare(formNow.value) })
                        }
                    }
                }
            }

            // The bar itself: one floating glass capsule, or docked, a glass band from edge to edge. Its rows come
            // from the plan (tab bar, address bar, buttons) in order from the top of the screen.
            Column(
                Modifier
                    .weight(1f)
                    .then(
                        if (docked) Modifier
                            .liquidGlass(backdrop, style, corner = 0.dp, flat = flat)
                            // A hairline where the band meets the page, like a classic browser's bar.
                            .drawBehind {
                                val y = if (atTop) size.height - 0.5.dp.toPx() else 0f
                                drawRect(c.separator.copy(alpha = 0.5f), Offset(0f, y), androidx.compose.ui.geometry.Size(size.width, 0.5.dp.toPx()))
                            }
                            .then(if (atTop) Modifier.statusBarsPadding() else Modifier.navigationBarsPadding())
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                        else Modifier
                            .graphicsLayer {
                                shadowElevation = 22.dp.toPx()
                                shape = RoundedCornerShape(partCorner)
                                clip = false
                                ambientShadowColor = Color.Black.copy(alpha = 0.3f)
                                spotShadowColor = Color.Black.copy(alpha = 0.35f)
                            }
                            .clip(RoundedCornerShape(partCorner))
                            .liquidGlass(backdrop, style, corner = partCorner, flat = flat)
                            .padding(horizontal = innerPad, vertical = if (part == BarPart.BUTTONS) 4.dp else capsulePad),
                    ),
            ) {
                val addressAt = rows.indexOf(BarRow.ADDRESS)
                rows.forEachIndexed { i, row ->
                    when (row) {
                        BarRow.TABS -> {
                            // The tab bar folds away from the side it is on, with the bar's one-line fold.
                            val above = addressAt < 0 || i < addressAt
                            FoldRow(tabsExpand, above) {
                                TabBarRow(
                                    model = model, front = tab, plan = plan, corner = capsuleCorner, pad = capsulePad,
                                    closeAll = prefs.tabBarClose == 1, onNewTab = onNewTab,
                                    modifier = Modifier.padding(top = if (above) 0.dp else 6.dp, bottom = if (above) 6.dp else 0.dp),
                                )
                            }
                        }
                        BarRow.ADDRESS -> {
                            // Which neighbours exist for an address-bar swipe (within the group if grouped).
                            val swipeList = model.peers(tab)
                            val swipeIdx = swipeList.indexOf(tab)
                            // The same pill on the Start Page (its search field) and on web pages: one line, one glass.
                            Box(Modifier.fillMaxWidth()) {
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
                                    onLongClick = when (prefs.holdAddress) {
                                        0 -> ({ onHold("address") })
                                        1 -> ({ onHold("address-copy") })
                                        else -> null
                                    },
                                    onSiteTap = onSitePanel,
                                    reveal = if (prefs.swipeUpTabs) reveal else null,
                                    onOpenTabs = onOpenTabs,
                                    atTop = plan.top,
                                )
                            }
                        }
                        BarRow.BUTTONS -> {
                            // The toolbar unfolds out of the address pill. One progress value drives its height
                            // (layout only) and fade, so it never overshoots or re-composes per frame.
                            if (part == BarPart.BUTTONS) buttonRow() else FoldRow(expand, above = false) { buttonRow() }
                        }
                    }
                }
            }

            if (!docked && showAddress) {
                Spacer(Modifier.width(IslandGap))
                // A separate floating glass circle for Tabs — always on the right, like LiquidTube's
                // round Search button. When the bar collapses to just the URL, this is the tab icon beside it.
                TabsIsland(
                    flat = flat,
                    count = model.tabs.size,
                    isPrivate = tab.incognito,
                    backdrop = backdrop,
                    style = style,
                    size = circle,
                    onClick = onOpenTabs,
                    // Holding Tabs: a new tab (default), a new private tab, or nothing (Customize Toolbar).
                    onLongClick = when (prefs.holdTabs) {
                        0 -> onNewTab
                        1 -> ({ onAction(com.example.liquidsurf.data.BarAction.PRIVATE) })
                        else -> ({})
                    },
                )
            }
        }
    }
}

/** A row of the bar that folds with it ([expand] 1 open, 0 folded), away from the side it is on (see [foldRow]). */
@Composable
private fun FoldRow(expand: State<Float>, above: Boolean, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                val (h, off) = foldRow(p.height.toFloat(), expand.value, above)
                layout(p.width, h.roundToInt()) { p.place(0, off.roundToInt()) }
            }
            .graphicsLayer {
                val e = expand.value.coerceIn(0f, 1f)
                alpha = e * e
            },
    ) { content() }
}

/** Tabs as a button in the docked bar's row: the number of tabs in a rounded square (an eye-off when private). */
@Composable
private fun TabsCountButton(count: Int, private: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)?) {
    val c = AppTheme.colors
    val said = I18n.tr("Tabs", LocalLang.current)
    Box(Modifier.size(48.dp).bounceClick(pressedScale = 0.84f, onLongClick = onLongClick, onClick = onClick), contentAlignment = Alignment.Center) {
        if (private) Icon(Icons.Rounded.VisibilityOff, "Tabs", tint = c.accent, modifier = Modifier.size(22.dp))
        else Box(
            Modifier.size(22.dp).border(2.dp, c.accent, RoundedCornerShape(6.dp)).semantics { contentDescription = said },
            contentAlignment = Alignment.Center,
        ) {
            Text(if (count > 99) ":)" else "$count", style = AppTheme.type.caption2.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp), color = c.accent)
        }
    }
}

/**
 * Shared horizontal slide for switching tabs. Both the across-page swipe and the address-bar
 * swipe drive the same [offsetX], so the page animates identically however you trigger it.
 */
@Stable
class PageSwipeState {
    val offsetX = Animatable(0f)
    /**
     * While the finger is down the page follows it through this plain value (a state write per move, no coroutine);
     * [offsetX] takes over from it on release for the animation. [x] is what every layer reads.
     */
    var dragX by androidx.compose.runtime.mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)
    val x: Float get() = if (dragging) dragX else offsetX.value

    /**
     * Where a new drag starts from: 0, or, when it caught a switch still sliding, where that page was relative to
     * the tab it was switching to (the switch is completed at once and the finger carries on from there).
     */
    var baseX = 0f
        private set

    /** The switch sliding out right now (its direction and how to complete it), so a new flick can complete it. */
    internal var inFlightDir = 0
    internal var inFlightSwitch: ((Int) -> Unit)? = null

    /**
     * A new swipe caught a switch still sliding: complete it now (the tab in front changes) and remember where its
     * page was, so the new drag continues from there instead of snapping back. Call before reading the neighbours.
     */
    fun completeInFlight() {
        val dir = inFlightDir
        val go = inFlightSwitch
        baseX = 0f
        if (dir == 0 || go == null) return
        inFlightDir = 0; inFlightSwitch = null
        generation++                                     // the old animation stops at its next check
        baseX = carryOver(offsetX.value, dir, widthPx)
        go(dir)
    }

    /** On release: the animation starts exactly where the finger left the page. Call from the coroutine that animates. */
    suspend fun release() { if (dragging) { offsetX.snapTo(dragX); dragging = false } }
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

    fun clearShots() { currentShot = null; prevShot = null; nextShot = null; settleShot = null; prevTab = null; nextTab = null; prevLive = false; nextLive = false }

    /** The bottom-edge colours of those pictures (0 = unknown): what shows below a picture, where the bar sits. */
    var prevEdge = 0
    var nextEdge = 0
    var settleEdge = 0
    /** The picture settling over the page is of a Start Page (drawn at its own scale, never zoomed). */
    var settleStartPage = false

    /** After a switch, the incoming snapshot stays over the freshly-swapped live page, then fades out. */
    var settling by mutableStateOf(false)
    var settleShot by mutableStateOf<Bitmap?>(null)
    val shotAlpha = Animatable(1f)
    /** Direction of the last swipe (+1 next, -1 previous, 0 none) so the address pill can slide the same way. */
    var lastDir by mutableIntStateOf(0)

    /**
     * Waits until the page switched to has drawn itself (set by the screen); the snapshot stays over it until then,
     * so the page is never seen loading or blank. Without a screen, a short pause.
     */
    var awaitDrawn: suspend () -> Unit = { kotlinx.coroutines.delay(170) }

    /** Whether there is a tab to each side of this swipe. */
    var hasPrev by mutableStateOf(true)
    var hasNext by mutableStateOf(true)

    /** The tabs to each side (their addresses slide through the pill with the page). */
    var prevTab by mutableStateOf<com.example.liquidsurf.web.BrowserTab?>(null)
    var nextTab by mutableStateOf<com.example.liquidsurf.web.BrowserTab?>(null)

    /** That side's tab is a running page beside the one in front (it slides in itself; no picture is drawn). */
    var prevLive by mutableStateOf(false)
    var nextLive by mutableStateOf(false)

    /** Counts swipes: the ending of an older one (its fade, its spring back) must not undo a newer one. */
    var generation = 0
        private set

    /** A new swipe starts. A switch still melting its snapshot into the page ends at once, so the new one shows. */
    fun begin() {
        generation++
        dragX = baseX; dragging = true
        if (settling) {
            settling = false
            settleShot = null
            scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { shotAlpha.snapTo(0f) }
        }
        active = true
    }
}

// ---- The tab-swipe decisions, as plain functions (tested on their own).

/** How much the page follows the finger past the first or last tab: it resists. */
internal const val EDGE_RESISTANCE = 0.22f

/** The page offset for a drag of [dx]: the full drag, or a resisted part of it where there is no tab that way. */
internal fun swipeOffset(dx: Float, canPrev: Boolean, canNext: Boolean): Float = when {
    dx > 0f && !canPrev -> dx * EDGE_RESISTANCE
    dx < 0f && !canNext -> dx * EDGE_RESISTANCE
    else -> dx
}

/**
 * Where a released swipe goes: -1 the previous tab, +1 the next, 0 back. It commits once the page is about a
 * third across, or on a deliberate flick; where the finger is heading counts too, so a faster swipe needs less distance.
 */
internal fun swipeDecision(dx: Float, vx: Float, widthPx: Float, velTrigger: Float, canPrev: Boolean, canNext: Boolean): Int {
    val distTrigger = widthPx * 0.30f
    val reach = dx + vx * 0.16f
    return when {
        (reach > distTrigger || vx > velTrigger) && canPrev -> -1
        (reach < -distTrigger || vx < -velTrigger) && canNext -> 1
        else -> 0
    }
}

/** The speed a cancelled swipe springs back with: as fast as the page moved (slower where it was resisted). */
internal fun returnVelocity(dx: Float, vx: Float, canPrev: Boolean, canNext: Boolean): Float =
    if ((dx > 0f && !canPrev) || (dx < 0f && !canNext)) vx * EDGE_RESISTANCE else vx

/** The page slides fully out: right for the previous tab (dir -1), left for the next (dir +1). */
internal fun switchTarget(dir: Int, widthPx: Float): Float = if (dir < 0) widthPx else -widthPx

/**
 * A switch towards [dir] was caught with its page at [offset]: where that page is relative to the tab it was
 * switching to (which becomes the front one), e.g. -700 of a 1000 wide page going next is +300.
 */
internal fun carryOver(offset: Float, dir: Int, widthPx: Float): Float = offset - switchTarget(dir, widthPx)

/** The release speed carried into the switch, only when it points the way the page is going. */
internal fun carriedVelocity(dir: Int, vx: Float): Float = if ((vx > 0f) == (dir < 0)) vx else 0f

/**
 * Animate a tab switch: slide the current page out while the neighbour (which is already in the
 * pager strip) slides to centre, flip the model to it, then hand back to the live WebView.
 * [dir] = -1 previous (slide right), +1 next (slide left).
 */
internal suspend fun PageSwipeState.animateSwitch(dir: Int, vx: Float, onSwitch: (Int) -> Unit) {
    release()
    val g = generation
    val w = widthPx.coerceAtLeast(1f)
    val out = switchTarget(dir, w)
    lastDir = dir
    // Carry the finger's release velocity into the settle, so it continues the motion instead of restarting.
    val v = carriedVelocity(dir, vx)
    inFlightDir = dir; inFlightSwitch = onSwitch
    try {
        offsetX.animateTo(out, spring(dampingRatio = 1f, stiffness = 420f, visibilityThreshold = 0.5f), initialVelocity = v)
    } catch (e: kotlinx.coroutines.CancellationException) {
        if (generation != g) return                     // a new swipe took over (and completed this switch)
        throw e
    } finally {
        if (generation == g) { inFlightDir = 0; inFlightSwitch = null }
    }
    if (generation != g) return                         // a new swipe took over
    if (if (dir > 0) nextLive else prevLive) {
        // The page that came in is the running page itself, now exactly in place. Bring the strip home and make
        // that tab the front one in the same frame: the page doesn't move, change size or redraw. Nothing to fade.
        offsetX.snapTo(0f)
        onSwitch(dir)
        active = false
        clearShots()
        lastDir = 0
        return
    }
    // The incoming snapshot is now exactly on screen. Pin it there, bring the live page home underneath
    // and swap tabs — all in one frame, so nothing flashes.
    settleShot = if (dir > 0) nextShot else prevShot
    settleEdge = if (dir > 0) nextEdge else prevEdge
    settleStartPage = (if (dir > 0) nextTab else prevTab)?.isBlank == true
    shotAlpha.snapTo(1f)
    settling = true
    offsetX.snapTo(0f)
    onSwitch(dir)
    awaitDrawn()                                        // the destination page has drawn its first frame
    shotAlpha.animateTo(0f, tween(400, easing = androidx.compose.animation.core.FastOutSlowInEasing))   // then melt the snapshot into the live page
    if (generation != g) return                         // a new swipe began meanwhile: it owns the pager now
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
            ShotCell(state.settleShot, edgeOr(state.settleEdge, background), alpha = { state.shotAlpha.value }, startPage = state.settleStartPage) { 0f }
        } else {
            // No tab that way (the first or last one): nothing is drawn there, not a placeholder.
            // A side whose page is running beside this one shows that page itself (it moves with the strip).
            if (state.hasNext && !state.nextLive) ShotCell(state.nextShot, edgeOr(state.nextEdge, background), startPage = state.nextTab?.isBlank == true) { state.x + state.widthPx }   // enters from the right
            if (state.hasPrev && !state.prevLive) ShotCell(state.prevShot, edgeOr(state.prevEdge, background), startPage = state.prevTab?.isBlank == true) { state.x - state.widthPx }   // enters from the left
        }
    }
}

/**
 * A page picture [w] x [h]: [upper] (the screen copy, which stops above the floating bar) at the top; below it
 * what [drawPage] draws of the page (the WebView itself, whose top is [pageTop] pixels down), else the colour of
 * the copy's bottom edge, so there is never an empty band.
 */
internal fun composeShot(upper: Bitmap, w: Int, h: Int, drawPage: ((android.graphics.Canvas) -> Unit)?, pageTop: Int): Bitmap {
    val out = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(upper.height).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    val band = upper.height
    canvas.drawColor(com.example.liquidsurf.web.edgeColour(upper).takeIf { it != 0 } ?: android.graphics.Color.BLACK)
    if (drawPage != null && band < out.height) {
        val saved = canvas.save()
        try {
            canvas.clipRect(0, band, out.width, out.height)
            canvas.translate(0f, pageTop.toFloat())
            drawPage(canvas)
        } catch (_: Throwable) {
        } finally { canvas.restoreToCount(saved) }
    }
    canvas.drawBitmap(upper, 0f, 0f, null)
    return out
}

/**
 * How a page picture fills its cell. A web page's picture covers the whole page area, so cropping one of another
 * shape (made before a turn) only trims an edge. The Start Page's picture stops above its search bar: it is drawn
 * at the page's width, exactly as it was on screen, with its own bottom colour below, never zoomed to fill.
 */
internal fun shotScale(startPage: Boolean): androidx.compose.ui.layout.ContentScale =
    if (startPage) androidx.compose.ui.layout.ContentScale.FillWidth else androidx.compose.ui.layout.ContentScale.Crop

/** The page's own bottom colour when known, else the app background. */
internal fun edgeOr(edge: Int, background: Color): Color = if (edge != 0) Color(edge) else background

@Composable
internal fun ShotCell(shot: Bitmap?, background: Color, alpha: () -> Float = { 1f }, startPage: Boolean = false, translationX: () -> Float) {
    val c = AppTheme.colors
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Slides beside the page like the running pages do (no scale or fade: they line up edge to edge).
                this.translationX = translationX()
                this.alpha = alpha()
                // Fading a picture needs no offscreen buffer: the alpha is applied as it draws (cheaper per frame).
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            }
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (shot != null) {
            // The picture covers the whole page area, as the live page does. One of another shape (made before a turn,
            // with the keyboard up) is scaled to cover it, never leaving a band; the page's own bottom colour is behind.
            val img = remember(shot) { shot.asImageBitmap() }
            Image(
                img, null,
                modifier = Modifier.fillMaxSize(),
                contentScale = shotScale(startPage),
                alignment = Alignment.TopCenter,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
            )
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
    flat: (() -> Color)? = null,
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
    val tabsSaid = I18n.tr("Tabs", LocalLang.current)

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
                .liquidGlass(backdrop, style, flat = flat)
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
                        Modifier.size(24.dp).border(2.dp, c.accent, RoundedCornerShape(7.dp)).semantics { contentDescription = tabsSaid },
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
    onLongClick: (() -> Unit)? = null,
    /** The site icon at the left was tapped: the site panel (not on the Start Page). */
    onSiteTap: (() -> Unit)? = null,
    /** A slide up on the bar (see [TabsReveal]); null = off. */
    reveal: TabsReveal? = null,
    onOpenTabs: () -> Unit = {},
    /** The address bar is at the top of the screen: the tabs come with a slide down, and a slide up hides it. */
    atTop: Boolean = false,
) {
    val atTopNow by androidx.compose.runtime.rememberUpdatedState(atTop)
    val openTabs by androidx.compose.runtime.rememberUpdatedState(onOpenTabs)
    val c = AppTheme.colors
    val scope = swipe.scope
    val pillOrigin = remember { floatArrayOf(0f, 0f) }
    val prevOk by androidx.compose.runtime.rememberUpdatedState(canPrev)
    val nextOk by androidx.compose.runtime.rememberUpdatedState(canNext)
    val begin by androidx.compose.runtime.rememberUpdatedState(onBegin)
    val switchTo by androidx.compose.runtime.rememberUpdatedState(onSwitch)
    val hide by androidx.compose.runtime.rememberUpdatedState(onHide)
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
            .onGloballyPositioned { pillOrigin[0] = it.positionInRoot().x; pillOrigin[1] = it.positionInRoot().y }
            // Keyed on nothing: a switch changes the tab, and that must not cancel a flick already under way.
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                val velTrigger = 650.dp.toPx()      // ~px/sec; a deliberate flick
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    // The pill itself changes size and place during the swipe (its slot beside the round button
                    // opens or closes), so the finger is followed in screen coordinates, not in the moving pill's.
                    val downAt = Offset(pillOrigin[0], pillOrigin[1]) + down.position
                    var dx = 0f
                    var dy = 0f
                    var decided = false
                    var horizontal = false
                    var base = 0f
                    var upward = false
                    val revealDistance = 260.dp.toPx()
                    // Towards the screen edge the bar sits on (+1 down for a bottom bar, -1 up for a top one): hiding
                    // that way, the tabs the other way.
                    val edge = if (atTopNow) -1f else 1f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        // The lift itself can carry the last bit of movement: counted, and fed to the speed.
                        val onScreen = Offset(pillOrigin[0], pillOrigin[1]) + change.position
                        dx = onScreen.x - downAt.x
                        dy = onScreen.y - downAt.y
                        val lifted = !change.pressed
                        if (!decided && !lifted && (abs(dx) > slop || abs(dy) > slop)) {
                            decided = true
                            horizontal = abs(dx) > abs(dy)
                            if (horizontal) { begin(); base = swipe.baseX }   // grab snapshots, show the pager
                        }
                        // Speed is measured from the finger's travel, not its position in this bar: on the Start
                        // Page the bar itself moves with the finger, so its local position barely changes.
                        val travelled = down.position + Offset(dx, dy)
                        if (decided && !horizontal && dy * edge > 0f) { change.consume(); tracker.addPosition(change.uptimeMillis, travelled) }
                        // Up: the page shrinks with the finger towards the tab switcher.
                        if (decided && !horizontal && reveal != null && (upward || dy * edge < 0f)) {
                            upward = true
                            change.consume(); tracker.addPosition(change.uptimeMillis, travelled)
                            reveal.follow(revealProgress(-dy * edge, revealDistance))
                        }
                        if (horizontal) {
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, travelled)
                            // The same frame, no coroutine per move.
                            swipe.dragX = swipeOffset(base + dx, prevOk, nextOk)
                        }
                        if (lifted) break
                    }
                    if (!horizontal && upward && reveal != null) {
                        val vy = tracker.calculateVelocity().y
                        // The settle carries on at the finger's speed (in progress per second), either way.
                        val speed = -vy * edge / revealDistance
                        if (revealOpens(-dy * edge, -vy * edge, revealDistance, 900.dp.toPx())) reveal.open(scope, speed.coerceAtLeast(0f)) { openTabs() }
                        else reveal.cancel(scope, speed.coerceAtMost(0f))
                        return@awaitEachGesture
                    }
                    if (!horizontal) {
                        // Slide the address bar down to tuck the whole bar away.
                        val vy = tracker.calculateVelocity().y
                        if (decided && dy * edge > 36.dp.toPx() || vy * edge > 900.dp.toPx() && dy * edge > slop) hide()
                        return@awaitEachGesture
                    }
                    val vx = tracker.calculateVelocity().x
                    val total = base + dx
                    when (val dir = swipeDecision(total, vx, swipe.widthPx, velTrigger, prevOk, nextOk)) {
                        -1, 1 -> scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { swipe.animateSwitch(dir, vx, switchTo) }
                        else -> scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                            swipe.release()
                            val g = swipe.generation
                            // Back home at the speed the page itself moved (resisted at the first or last tab).
                            swipe.offsetX.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 480f, visibilityThreshold = 0.5f),
                                initialVelocity = returnVelocity(total, vx, prevOk, nextOk))
                            if (swipe.generation == g) { swipe.active = false; swipe.clearShots() }
                        }
                    }
                }
            }
            .bounceClick(pressedScale = 0.98f, onLongClick = onLongClick, onClick = onClick),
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
        // The address rides with the page: during a swipe this tab's slides out one way while the next one's
        // slides in from the other side, in step with the pages (one page width apart, moved by the same offset),
        // and on release they settle with the page's own spring. The pill itself never changes size; it clips.
        val pillW = remember { floatArrayOf(0f) }
        val LocalReloadOn = LocalStore.current.settings.barReload
        Box(
            Modifier.fillMaxWidth().height(height).onSizeChanged { pillW[0] = it.width.toFloat() }
                // The sliding addresses never pass under the reload button: they are cut off where it begins (as
                // far as it is shown, so the cut comes and goes with the button).
                .drawWithContent {
                    val showing = if (!LocalReloadOn) 0f else reloadAlpha(swipe.active && !swipe.settling, swipe.x, swipe.widthPx, tab.isBlank, swipe.prevTab?.isBlank, swipe.nextTab?.isBlank)
                    if (showing <= 0.001f) drawContent()
                    else clipRect(right = size.width - reloadZone(showing, 44.dp.toPx())) { this@drawWithContent.drawContent() }
                },
            contentAlignment = Alignment.Center,
        ) {
            val gapPx = with(androidx.compose.ui.platform.LocalDensity.current) { LABEL_GAP.toPx() }
            fun spacing() = labelSpacing(pillW[0], gapPx)
            PillLabel(tab, Modifier.graphicsLayer { translationX = if (swipe.active) labelOffset(0, swipe.x, swipe.widthPx, spacing()) else 0f })
            if (swipe.active) {
                swipe.nextTab?.let { t -> PillLabel(t, Modifier.graphicsLayer { translationX = labelOffset(1, swipe.x, swipe.widthPx, spacing()) }) }
                swipe.prevTab?.let { t -> PillLabel(t, Modifier.graphicsLayer { translationX = labelOffset(-1, swipe.x, swipe.widthPx, spacing()) }) }
            }
        }
        // The site's icon at the left: the site panel ("aA"). Not on the Start Page.
        if (onSiteTap != null && !tab.isBlank) {
            Box(
                Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(34.dp).clip(CircleShape)
                    .bounceClick(pressedScale = 0.88f, onClick = onSiteTap),
                contentAlignment = Alignment.Center,
            ) { SiteIcon(tab.url, Modifier.size(22.dp), corner = 6.dp, fetch = true, iconPadding = 2.dp) }
        }
        // Play in LiquidTube: a small round red button beside reload, only when LiquidTube can play this page.
        val media = tab.media
        androidx.compose.animation.AnimatedVisibility(
            visible = media != null && !tab.isBlank && !swipe.active,
            enter = androidx.compose.animation.fadeIn(Motion.quick()) + androidx.compose.animation.scaleIn(Motion.soft(), initialScale = 0.6f),
            exit = androidx.compose.animation.fadeOut(Motion.quick()) + androidx.compose.animation.scaleOut(Motion.quick(), targetScale = 0.6f),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = if (LocalStore.current.settings.barReload) 42.dp else 6.dp),
        ) {
            val shown = latestNonNull(media)
            val ctx = LocalContext.current
            LiquidTubeIcon(Modifier.size(32.dp).bounceClick(pressedScale = 0.86f) { shown?.let { playInLiquidTube(ctx, tab, it) } })
        }
        // Reload / stop on the trailing edge. During a swipe between a web page and the Start Page (which has none)
        // it fades with the bar's morph instead of popping in or out when the swipe lands.
        val reloadShown = LocalStore.current.settings.barReload &&
            (!tab.isBlank || swipe.active && (swipe.prevTab?.isBlank == false || swipe.nextTab?.isBlank == false))
        if (reloadShown) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .graphicsLayer {
                        alpha = reloadAlpha(swipe.active && !swipe.settling, swipe.x, swipe.widthPx, tab.isBlank, swipe.prevTab?.isBlank, swipe.nextTab?.isBlank)
                    }
                    .size(34.dp)
                    .clip(CircleShape)
                    // Tap: reload / stop. Hold: reload ignoring the cache ("hard reload").
                    .bounceClick(
                        pressedScale = 0.9f,
                        onLongClick = {
                            runCatching { tab.webView.clearCache(true) }
                            tab.webView.reload()
                            com.example.liquidsurf.ui.localToast(tab.webView.context, "Reloaded without cache", android.widget.Toast.LENGTH_SHORT).show()
                        },
                    ) { if (!tab.isBlank) tab.reloadOrStop() },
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

/**
 * The bar's form during a tab swipe, from the page offset [x] of a page [width] wide: 0 the address pill, 1 the
 * Start Page's search bar. It goes from the front tab's form ([currentHome]) towards the form of the tab coming
 * in ([prevHome] when the page moves right, [nextHome] when it moves left; no tab that way: no change), in
 * proportion to how far the page has moved.
 */
internal fun chromeMorph(x: Float, width: Float, currentHome: Boolean, prevHome: Boolean?, nextHome: Boolean?): Float =
    swipeLerp(x, width, if (currentHome) 1f else 0f, prevHome?.let { if (it) 1f else 0f }, nextHome?.let { if (it) 1f else 0f })

/**
 * Any value of the bar during a tab swipe: from the front tab's value [from] towards the incoming tab's ([prev]
 * when the page moves right, [next] when it moves left; null = no tab that way, no change), in proportion to how
 * far the page has moved. At a full page it is exactly the incoming tab's value.
 */
internal fun swipeLerp(x: Float, width: Float, from: Float, prev: Float?, next: Float?): Float {
    val to = (if (x < 0f) next else if (x > 0f) prev else null) ?: from
    val p = (kotlin.math.abs(x) / width.coerceAtLeast(1f)).coerceIn(0f, 1f)
    return from + (to - from) * p
}

/**
 * The bar's form for one tab, as numbers (each 0 or 1 at rest): [home] the Start Page's search bar, [folded] the
 * toolbar row folded away (the "mini" bar), [low] the lower, slimmer folded bar, [back] the floating Back circle.
 */
data class BarForm(val home: Float, val folded: Float, val low: Float, val back: Float, val solid: Float = 0f)

/** The bar's form in between [a] and [b] (t = 0..1). */
internal fun lerpForm(a: BarForm, b: BarForm, t: Float): BarForm {
    fun l(x: Float, y: Float) = x + (y - x) * t
    return BarForm(l(a.home, b.home), l(a.folded, b.folded), l(a.low, b.low), l(a.back, b.back), l(a.solid, b.solid))
}

/** The bar's form during a swipe: the front tab's [from], towards [prev] / [next] as the page moves (see [swipeLerp]). */
internal fun swipeForm(x: Float, width: Float, from: BarForm, prev: BarForm?, next: BarForm?): BarForm {
    val to = (if (x < 0f) next else if (x > 0f) prev else null) ?: from
    return lerpForm(from, to, (kotlin.math.abs(x) / width.coerceAtLeast(1f)).coerceIn(0f, 1f))
}

/** The layout numbers of the bar for a form (all in dp, plus the toolbar's share 0..1). */
data class BarLayout(
    val pillHeight: Float, val capsulePad: Float, val circle: Float, val sidePad: Float, val innerPad: Float,
    val corner: Float, val toolbar: Float, val searchDrop: Float,
)

/**
 * The bar's layout for a form: every size interpolated, so any pair of forms morphs smoothly. [tabsCircle] is the
 * Tabs button's full size. [searchDrop] is how far below its place the Start Page search bar starts when it rises
 * out of the pill: lower when the pill sits low without its toolbar row.
 */
internal fun barLayout(f: BarForm, tabsCircle: Float): BarLayout {
    fun l(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)
    return BarLayout(
        pillHeight = l(44f, 36f, f.low),
        capsulePad = l(7f, 3f, f.low),
        circle = l(tabsCircle, 42f, f.low),
        sidePad = l(14f, 10f, f.low),
        innerPad = l(8f, 4f, f.low),
        corner = l(30f, 26f, f.folded),
        toolbar = (1f - f.folded).coerceIn(0f, 1f),
        searchDrop = 62f + 56f * f.folded.coerceIn(0f, 1f),
    )
}

/**
 * A still, quarter-size copy of a page for the glass to refract while pages slide: [shot] (which starts [top]
 * pixels down the screen) drawn into a picture of the whole screen width [w], its own last rows repeated below.
 */
internal fun steadyGlass(shot: Bitmap, top: Int, w: Int): Bitmap? = runCatching {
    if (w <= 0 || shot.width <= 0 || shot.height <= 0) return null
    val k = 0.25f
    val sx = w.toFloat() / shot.width
    val out = Bitmap.createBitmap((w * k).toInt().coerceAtLeast(1), ((top + shot.height * sx) * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    canvas.drawColor(com.example.liquidsurf.web.edgeColour(shot).takeIf { it != 0 } ?: android.graphics.Color.BLACK)
    canvas.scale(k * sx, k * sx)
    canvas.drawBitmap(shot, 0f, top / sx, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    out
}.getOrNull()

/**
 * How much of the round left button shows ••• rather than Back: the Start Page's share of the button that is there.
 * Coming from a page without Back the button that grows in is all •••; from a page with Back the icon cross-fades.
 */
internal fun menuShare(f: BarForm): Float = if (f.back <= 0.001f) (if (f.home >= 0.5f) 1f else 0f) else (f.home / f.back).coerceIn(0f, 1f)

/** The round button left of the pill (Back, or ••• on the Start Page) as its slot opens ([v] 0..1): opacity. */
internal fun sideButtonAlpha(v: Float): Float = v.coerceIn(0f, 1f)

/** Its scale: from 0.6 to full size, growing from its left edge so it stays in the opening slot. */
internal fun sideButtonScale(v: Float): Float = 0.6f + 0.4f * v.coerceIn(0f, 1f)

/** How much of the pill's right end the labels leave free for the reload button ([zone] px) when it shows [alpha]. */
internal fun reloadZone(alpha: Float, zone: Float): Float = zone * alpha.coerceIn(0f, 1f)

/** The reload button's opacity: shown on web pages, none on the Start Page, and in between during a swipe. */
internal fun reloadAlpha(swiping: Boolean, x: Float, width: Float, currentHome: Boolean, prevHome: Boolean?, nextHome: Boolean?): Float =
    // Over the first half of the way to the Start Page it is gone (and coming from it, it appears over the second
    // half), so it never sits on top of the Start Page's placeholder sliding through the pill.
    if (!swiping) (if (currentHome) 0f else 1f) else (1f - 3.5f * chromeMorph(x, width, currentHome, prevHome, nextHome)).coerceIn(0f, 1f)

/** The navbar pill's opacity as the bar becomes the Start Page search bar ([d] 0..1): gone at half way. */
internal fun pillHandover(d: Float): Float = (1f - 2f * d).coerceIn(0f, 1f)

/** The Start Page search bar's opacity at [d]: the complement of the pill's, fully there from half way. */
internal fun searchHandover(d: Float): Float = (2f * d).coerceIn(0f, 1f)

/** The gap between two addresses sliding through the pill. */
internal val LABEL_GAP = 24.dp

/** How far apart the addresses sit: the pill's width plus a small gap, so one leaves as the other comes in. */
internal fun labelSpacing(pillWidth: Float, gap: Float): Float = (pillWidth + gap).coerceAtLeast(1f)

/**
 * Where the address of the tab on [side] (-1, 0, +1) sits in the pill for a page offset [x]: the page's progress
 * scaled to the address spacing, so the outgoing address and the incoming one move together and both are in view
 * near the middle; at a full page the incoming one is exactly centred.
 */
internal fun labelOffset(side: Int, x: Float, pageWidth: Float, spacing: Float): Float =
    (x / pageWidth.coerceAtLeast(1f) + side) * spacing

/** One tab's address line in the pill: padlock or private mark and the address, centred, one line. */
@Composable
private fun PillLabel(tab: BrowserTab, modifier: Modifier) {
    val c = AppTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            // Room on both sides for the reload button, so a long address ends before it.
            // Room for the reload button on web pages; the Start Page's placeholder uses the whole pill (the reload
            // button is gone before its words slide in under it, see reloadAlpha).
            .padding(start = if (!tab.isBlank) 44.dp else 16.dp, end = mediaRoom(tab)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        // No padlock over a page that failed to load, a bad certificate included.
        val secure = tab.url.startsWith("https://") && tab.loadError == null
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
                else -> com.example.liquidsurf.data.Profiles.currentName(androidx.compose.ui.platform.LocalContext.current) ?: "Search or enter website"
            },
            style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium),
            color = if (tab.isBlank) c.tertiaryLabel else c.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ToolbarButton(icon: ImageVector, label: String, enabled: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(
        Modifier
            .size(48.dp)
            .bounceClick(pressedScale = 0.84f, enabled = enabled, onLongClick = onLongClick, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // One optical size for every toolbar icon, whatever padding each drawing has.
        BarIcon(icon, label, if (enabled) c.accent else c.tertiaryLabel)
    }
}

// ---------------------------------------------------------------- menu sheet

/**
 * Swipe up on the address bar for the tabs: while the finger is down the page follows it ([follow], 0..1); on
 * release it either goes on into the tab switcher ([open]) or springs back ([cancel]).
 */
@androidx.compose.runtime.Stable
class TabsReveal {
    private var dragged by androidx.compose.runtime.mutableFloatStateOf(0f)
    private var dragging by mutableStateOf(false)
    private val settle = Animatable(0f)

    /** How far towards the tab view the page is (0 = the page, 1 = its card in the tab view). */
    val value: Float get() = if (dragging) dragged else settle.value

    /** Something is moving between the page and its card (a drag, a settle, or the way back from a card). */
    val active: Boolean get() = dragging || settle.isRunning || settle.value > 0.0005f

    /** Which tab's picture travels: the page's when opening, the picked card's when closing. */
    var tabId by mutableStateOf<Long?>(null)

    /** Called once as a drag (or a tap) starts, before anything is drawn: a fresh picture of the page. */
    var onStart: (() -> Unit)? = null

    /** Run at the card spot just before the tab view takes over: it shows at full at once, no entrance of its own. */
    var handOver: (suspend () -> Unit)? = null

    /** Waits (briefly) for the picture [onStart] asked for, so a flight from a tap starts from the page as it is. */
    var awaitStart: (suspend () -> Unit)? = null

    private fun spring() = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.86f, stiffness = 340f, visibilityThreshold = 0.0005f)

    fun follow(p: Float) {
        if (!dragging && !settle.isRunning) onStart?.invoke()
        dragging = true; dragged = p.coerceIn(0f, 1f)
    }

    /**
     * Settles into the card spot, carrying on at the finger's speed ([velocity] in progress per second), then hands
     * over: [onOpen] shows the tab view at full (no entrance of its own) before the picture goes.
     */
    fun open(scope: kotlinx.coroutines.CoroutineScope, velocity: Float = 0f, onOpen: suspend () -> Unit) {
        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            if (!dragging && !settle.isRunning && settle.value == 0f) { onStart?.invoke(); awaitStart?.invoke() }
            settle.snapTo(if (dragging) dragged else settle.value); dragging = false
            settle.animateTo(1f, spring(), initialVelocity = velocity)
            handOver?.invoke()
            onOpen()
            settle.snapTo(0f)
        }
    }

    /** Released early: back to the page the same way, at the finger's speed. */
    fun cancel(scope: kotlinx.coroutines.CoroutineScope, velocity: Float = 0f) {
        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            settle.snapTo(if (dragging) dragged else settle.value); dragging = false
            settle.animateTo(0f, spring(), initialVelocity = velocity)
        }
    }

    /** A card was picked: from the card back to the page. [beforeFrame] hides the tab view's own state in the same frame. */
    fun close(scope: kotlinx.coroutines.CoroutineScope, beforeFrame: suspend () -> Unit) {
        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            dragging = false
            settle.snapTo(1f)
            beforeFrame()
            settle.animateTo(0f, spring())
        }
    }
}

/** How far up the page has come for [up] px of finger travel, over [distance] px. */
internal fun revealProgress(up: Float, distance: Float): Float = (up / distance.coerceAtLeast(1f)).coerceIn(0f, 1f)

/** On release: into the tab switcher after a third of the way, or a quick flick up (not for a slip of [up] < 24 px). */
internal fun revealOpens(up: Float, velocityUp: Float, distance: Float, fling: Float): Boolean =
    up > distance * 0.35f || (velocityUp > fling && up > 24f)

/** LiquidTube's red, for its button. */
internal val LiquidTubeRed = Color(0xFFFF2D55)

/** LiquidTube's own app icon in a circle (the adaptive icon's safe area, cropped round). */
@Composable
internal fun LiquidTubeIcon(modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(LiquidTubeRed).semantics { contentDescription = "Play in LiquidTube" }) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(com.example.liquidsurf.R.drawable.ic_liquidtube), null,
            Modifier.matchParentSize().graphicsLayer { scaleX = 1.45f; scaleY = 1.45f },
        )
    }
}

/** Room at the end of the address for reload and, when shown, the LiquidTube button. */
@Composable
private fun mediaRoom(tab: BrowserTab): androidx.compose.ui.unit.Dp {
    val reload = !tab.isBlank && LocalStore.current.settings.barReload
    val base = if (reload) 44.dp else 16.dp
    val extra = if (tab.media != null && !tab.isBlank) (if (reload) 34.dp else 40.dp) else 0.dp
    return androidx.compose.animation.core.animateDpAsState(base + extra, Motion.soft(), label = "mediaRoom").value
}

/**
 * Opens what LiquidTube can play here: the page's own sound stops first; the /play link goes to the LiquidTube app
 * when it is installed, otherwise to a new tab (its web player).
 */
internal fun playInLiquidTube(context: android.content.Context, tab: BrowserTab, m: com.example.liquidsurf.web.MediaMatch, newTab: ((String) -> Unit)? = null) {
    runCatching { tab.webView.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){try{m.pause()}catch(e){}})", null) }
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(m.open))
        .addCategory(android.content.Intent.CATEGORY_BROWSABLE)
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    val app = if (android.os.Build.VERSION.SDK_INT >= 30) runCatching {
        context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER)); true
    }.getOrDefault(false) else runCatching {
        val other = context.packageManager.queryIntentActivities(intent, 0).firstOrNull { it.activityInfo.packageName.startsWith("com.enes.liquidtube") }
        if (other != null) { context.startActivity(intent.setPackage(other.activityInfo.packageName)); true } else false
    }.getOrDefault(false)
    if (!app) (newTab ?: com.example.liquidsurf.web.WebHostBridge.openInNewTab)?.invoke(m.open)
}

/** The form the top part takes: folded on top means the slim, low pill (except on the Start Page, already one line). */
internal fun topFold(f: BarForm, onTop: Boolean): BarForm =
    if (!onTop) f else f.copy(low = maxOf(f.low, (f.folded * (1f - f.home)).coerceIn(0f, 1f)))
