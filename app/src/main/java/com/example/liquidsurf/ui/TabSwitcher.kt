package com.example.liquidsurf.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.layout
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.glassSource
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.chromeGlass
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.TabGroup
import com.example.liquidsurf.web.displayHost
import kotlin.math.abs
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private val GroupColors = listOf(
    Color(0xFF0A84FF), Color(0xFFBF5AF2), Color(0xFFFF375F), Color(0xFFFF9F0A),
    Color(0xFF30D158), Color(0xFF40C8E0), Color(0xFFFFD60A),
)

internal fun groupColor(i: Int): Color = GroupColors[((i % GroupColors.size) + GroupColors.size) % GroupColors.size]

// ---- Swiping a card away, as plain functions (tested on their own).

/** How far a card follows a sideways drag: all of it, or a sixth when pinned (pinned tabs don't close by swiping). */
internal fun cardOffset(dx: Float, pinned: Boolean): Float = if (pinned) dx * 0.16f else dx

/** A released card closes when it is past [dismissPx], counting where the throw is heading; pinned cards never. */
internal fun closesCard(dx: Float, vx: Float, dismissPx: Float, pinned: Boolean): Boolean = !pinned && abs(dx + vx * 0.14f) > dismissPx

/** How long a thrown card takes to leave: a harder throw is quicker. */
internal fun throwMillis(vx: Float): Int = (220 - (abs(vx) / 40f)).toInt().coerceIn(110, 220)

/** How far a thrown card travels: just far enough to have faded out completely (see [cardAlpha]). */
internal const val THROW_DISTANCE = 1.1f

/** A card's opacity at sideways offset [x] for a card [width] wide: fading as it goes, gone where a throw ends. */
internal fun cardAlpha(x: Float, width: Float): Float = (1f - abs(x) / (width.coerceAtLeast(1f) * THROW_DISTANCE)).coerceIn(0f, 1f)

/** The point a dropped card travels along, [t] = 0 at the finger to 1 at its place. */
internal fun landPoint(from: Offset, to: Offset, t: Float): Offset = from + (to - from) * t

/** The place of a card setting down: dim as while dragging (0.35) at the start, fully there when it lands. */
internal fun landSlotAlpha(t: Float): Float = 0.35f + 0.65f * t.coerceIn(0f, 1f)

/** The setting-down card itself: solid most of the way, then melting into its place over the last 30%. */
internal fun landCardAlpha(t: Float): Float = 0.96f * (1f - ((t - 0.7f) / 0.3f).coerceIn(0f, 1f))

/** The dropped card's scale on its way down: from its lifted [lifted] scale to [end] (1 = its slot, smaller into a group). */
internal fun landScale(lifted: Float, end: Float, t: Float): Float = lifted + (end - lifted) * t

private sealed interface Entry {
    data class Single(val tab: BrowserTab) : Entry
    data class Group(val group: TabGroup) : Entry
}

/** The tab view's cards in the one shared order (see [tabSlots]); the tab bar shows the same. */
private fun switcherEntries(model: BrowserModel): List<Entry> =
    tabSlots(model.tabs, { it.groupId }, { id -> model.groups.firstOrNull { it.id == id } }, { it.pinned }, { it.pinned })
        .map { if (it is TabSlot.One) Entry.Single(it.tab) else Entry.Group((it as TabSlot.Many).group) }

private fun entryKey(e: Entry): Long = if (e is Entry.Single) e.tab.id else -(e as Entry.Group).group.id - 1
private fun entryPinned(e: Entry): Boolean = when (e) { is Entry.Single -> e.tab.pinned; is Entry.Group -> e.group.pinned }

@Composable
fun TabSwitcher(
    model: BrowserModel,
    backdrop: GlassBackdrop,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onDone: () -> Unit,
    /** The other devices signed in to the account, and what to do with a tab picked from one. */
    devices: List<com.example.liquidsurf.data.DeviceTabs> = emptyList(),
    onOpenRemote: (String) -> Unit = {},
    /** The tab whose card picture is hidden while the page flies to or from it. */
    hiddenCard: Long? = null,
    /** Where each tab's card picture is, in the tab view's own (unscaled) coordinates, read live as it moves. */
    onCardSpot: ((Long, Rect) -> Unit)? = null,
) {
    val c = AppTheme.colors
    val switcherSettings = com.example.liquidsurf.data.LocalStore.current.settings
    var viewCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    var openGroupId by remember { mutableStateOf<Long?>(null) }

    // Drag-a-tab-onto-another state (all in root coordinates).
    val density = LocalDensity.current
    val tabBounds = remember { mutableStateMapOf<Long, Rect>() }
    val groupBounds = remember { mutableStateMapOf<Long, Rect>() }
    var gridBounds by remember { mutableStateOf(Rect.Zero) }
    var dragId by remember { mutableStateOf<Long?>(null) }
    var dragPoint by remember { mutableStateOf(Offset.Zero) }
    var dropTab by remember { mutableStateOf<Long?>(null) }
    var dropGroup by remember { mutableStateOf<Long?>(null) }
    // The hovered target becomes "confirmed" only after the finger dwells on it (>0.5s);
    // the folder preview then shows, and releasing there is what actually groups.
    var confirmTab by remember { mutableStateOf<Long?>(null) }
    var confirmGroup by remember { mutableStateOf<Long?>(null) }
    // Where the held card should move (an entry index), and whether this drag moved anything yet.
    var reorderTo by remember { mutableStateOf<Int?>(null) }
    var reordered by remember { mutableStateOf(false) }
    fun clearDrag() { dragId = null; dropTab = null; dropGroup = null; confirmTab = null; confirmGroup = null; reorderTo = null; reordered = false }
    // A dropped card on its way down to its place (or into a group).
    var landingId by remember { mutableStateOf<Long?>(null) }
    var landFrom by remember { mutableStateOf(Offset.Zero) }
    var landTo by remember { mutableStateOf(Offset.Zero) }
    var landInto by remember { mutableStateOf(false) }
    var landLifted by remember { mutableFloatStateOf(1.06f) }
    val land = remember { Animatable(0f) }
    val landScope = rememberCoroutineScope()
    // Kept here (not inside the grid) so the scroll survives opening a group, and the swipe up can find a card.
    val gridState = rememberLazyGridState()
    // The entries on show and whether they may be reordered (not while searching, filtering or selecting).
    var shownEntries by remember { mutableStateOf<List<Entry>>(emptyList()) }
    var canReorder by remember { mutableStateOf(false) }
    fun entryTabs(e: Entry): List<BrowserTab> = when (e) {
        is Entry.Single -> listOf(e.tab)
        is Entry.Group -> model.tabsInGroup(e.group.id)
    }
    fun reorderTarget(id: Long): Int? {
        if (!canReorder) return null
        val list = shownEntries
        val from = list.indexOfFirst { it is Entry.Single && it.tab.id == id }
        if (from < 0) return null
        // The slots where the cards are going (not where they are mid-slide), so the target holds still.
        val info = gridState.layoutInfo.visibleItemsInfo.associateBy { it.key }
        val rects = list.map { e ->
            info[entryKey(e)]?.let { Rect(Offset(gridBounds.left + it.offset.x, gridBounds.top + it.offset.y), Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        }
        return reorderIndex(dragPoint, rects, from, reorderSection(list.map { entryPinned(it) }, from))
    }
    // Which tab / group does the floating card currently hover over? Over the middle of a card it is a group target
    // (after holding still); over an edge or a gap the card moves there.
    fun updateDrops() {
        val id = dragId ?: return
        dropTab = tabBounds.entries.firstOrNull { it.key != id && dragZone(dragPoint, it.value) == DragZone.GROUP }?.key
        dropGroup = if (dropTab == null) groupBounds.entries.firstOrNull { dragZone(dragPoint, it.value) == DragZone.GROUP }?.key else null
        reorderTo = if (dropTab == null && dropGroup == null) reorderTarget(id) else null
    }
    // Dwell timer: once the hovered target holds steady for 0.5s, confirm it (show the preview).
    val haptic = rememberHaptics()
    var query by remember { mutableStateOf("") }
    // The tabs just closed by "Close Tabs Older Than a Week", while their Undo shows.
    var undoBatch by remember { mutableStateOf<List<com.example.liquidsurf.web.BrowserModel.ClosedForUndo>?>(null) }
    var searching by remember { mutableStateOf(false) }
    val lang = LocalLang.current
    var menuState by remember { mutableStateOf<SwitcherMenu?>(null) }
    // 0 = all tabs, 1 = private tabs only, 2 = tab groups only
    var filter by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // Whose tabs: 0 this device, 1 all devices, then each other device in order.
    var deviceChoice by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val deviceFilter = if (devices.isEmpty()) 0 else deviceChoice.coerceAtMost(1 + devices.size)
    var pillOpen by remember { mutableStateOf(false) }
    // Multi-select (••• → Select Tabs).
    var selecting by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(emptySet<Long>()) }
    fun endSelect() { selecting = false; picked = emptySet() }
    androidx.activity.compose.BackHandler(enabled = selecting) { endSelect() }
    var olderOpen by remember { mutableStateOf(false) }
    var recentOpen by remember { mutableStateOf(false) }
    val linkContext = androidx.compose.ui.platform.LocalContext.current
    androidx.activity.compose.BackHandler(enabled = recentOpen) { recentOpen = false }
    androidx.activity.compose.BackHandler(enabled = pillOpen) { pillOpen = false }
    var renameTarget by remember { mutableStateOf<TabGroup?>(null) }
    // Back peels off one layer at a time: a menu or dialog, then search, then an open group — and only then
    // the switcher itself (handled by the screen). Later registrations win, so the topmost layer is last.
    androidx.activity.compose.BackHandler(enabled = openGroupId != null) { openGroupId = null }
    androidx.activity.compose.BackHandler(enabled = searching || query.isNotEmpty()) { searching = false; query = "" }
    androidx.activity.compose.BackHandler(enabled = renameTarget != null) { renameTarget = null }
    androidx.activity.compose.BackHandler(enabled = menuState != null) { menuState = null }
    var closeAllAnchor by remember { mutableStateOf(Rect.Zero) }
    val dwell = remember { Animatable(0f) }
    var tilt by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(dragId, dropTab, dropGroup) {
        confirmTab = null
        confirmGroup = null
        dwell.snapTo(0f)
        if (dragId == null || (dropTab == null && dropGroup == null)) return@LaunchedEffect
        haptic(HapticFeedbackType.TextHandleMove)   // a light tick: "hovering a target"
        dwell.animateTo(1f, tween(500, easing = LinearEasing))
        confirmTab = dropTab
        confirmGroup = dropGroup
        haptic(HapticFeedbackType.LongPress)         // firm tick: "release to group"
    }
    // The held card moves to its new place once the finger has been over it a moment; the others slide aside.
    LaunchedEffect(reorderTo) {
        val to = reorderTo ?: return@LaunchedEffect
        kotlinx.coroutines.delay(110)
        val id = dragId ?: return@LaunchedEffect
        val list = shownEntries
        val from = list.indexOfFirst { it is Entry.Single && it.tab.id == id }
        if (from < 0 || to !in list.indices) return@LaunchedEffect
        model.arrange(movedEntries(list.map { entryTabs(it) }, from, to), save = false)
        reordered = true
        haptic(HapticFeedbackType.TextHandleMove)
        reorderTo = null
        // Look again once the grid has laid out the new order (the finger may already be over a further place).
        withFrameNanos { }; withFrameNanos { }
        updateDrops()
    }
    // The floating card tilts with sideways motion and settles when the finger pauses.
    LaunchedEffect(dragPoint) {
        kotlinx.coroutines.delay(90)
        tilt = 0f
    }

    // Opening: the current tab's card is brought into view first, so the page has a real place to fly to.
    LaunchedEffect(Unit) {
        val cur = model.current ?: return@LaunchedEffect
        withFrameNanos { }
        val i = shownEntries.indexOfFirst { e -> e is Entry.Single && e.tab === cur || e is Entry.Group && e.group.id == cur.groupId }
        if (i < 0) return@LaunchedEffect
        val item = i + 1   // the header comes first
        val visible = gridState.layoutInfo.visibleItemsInfo
        val seen = visible.firstOrNull { it.index == item }
        val vpEnd = gridState.layoutInfo.viewportEndOffset
        if (seen == null || seen.offset.y < 0 || seen.offset.y + seen.size.height > vpEnd) {
            gridState.scrollToItem(item, -(vpEnd / 4))
        }
    }

    // Switching between the grid and an open group: the places reported by the other one no longer hold.
    LaunchedEffect(openGroupId) { onCardSpot?.let { report -> model.tabs.forEach { report(it.id, Rect.Zero) } } }
    // Reports where a tab's picture is, in this view's coordinates (the page flies to or from there).
    val spotReporter: ((Long, androidx.compose.ui.layout.LayoutCoordinates) -> Unit)? = onCardSpot?.let { report ->
        { id, lc -> viewCoords?.takeIf { it.isAttached && lc.isAttached }?.let { report(id, it.localBoundingBoxOf(lc, false)) } }
    }
    Box(Modifier.fillMaxSize().background(c.elevated).onGloballyPositioned { viewCoords = it }) {
        // Opening a group grows its tabs out of the group's tile; going back shrinks them into it. A crossfade with a
        // scale about the tile, so neither way snaps.
        val tileOrigin = openGroupId?.let { groupBounds[it] }?.let { r ->
            val vc = viewCoords
            val w = vc?.size?.width?.toFloat() ?: 1f; val h = vc?.size?.height?.toFloat() ?: 1f
            androidx.compose.ui.graphics.TransformOrigin((r.center.x / w).coerceIn(0f, 1f), (r.center.y / h).coerceIn(0f, 1f))
        } ?: androidx.compose.ui.graphics.TransformOrigin.Center
        androidx.compose.animation.AnimatedContent(
            targetState = openGroupId,
            transitionSpec = {
                if (targetState != null) {
                    (androidx.compose.animation.fadeIn(tween(220)) + androidx.compose.animation.scaleIn(spring(dampingRatio = 0.86f, stiffness = 420f), initialScale = 0.88f, transformOrigin = tileOrigin)) togetherWith
                        androidx.compose.animation.fadeOut(tween(160))
                } else {
                    androidx.compose.animation.fadeIn(tween(220)) togetherWith
                        (androidx.compose.animation.fadeOut(tween(160)) + androidx.compose.animation.scaleOut(tween(200), targetScale = 0.9f, transformOrigin = tileOrigin))
                }
            },
            label = "groupOpen",
        ) { shownGroup ->
        // Its own box, so the views' bottom controls keep their places (align needs this box, not the one outside).
        Box(Modifier.fillMaxSize()) {
        if (shownGroup != null) {
            GroupDetail(
                model = model,
                groupId = shownGroup,
                backdrop = backdrop,
                onBack = { openGroupId = null },
                onDone = onDone,
                onTabMenu = { t, r -> menuState = SwitcherMenu(r) { dismiss -> TabMenuContent(model, t, dismiss, onDone) } },
                onGroupMenu = { g, r -> menuState = SwitcherMenu(r) { dismiss -> GroupMenuContent(model, g, dismiss, onDone, onRename = { renameTarget = g }) } },
                hiddenCard = hiddenCard,
                onSpot = spotReporter,
            )
        } else {
            // Build the ordered list of top-level entries (ungrouped tabs + group folders).
            val q = query.trim()
            val allEntries = if (q.isNotEmpty()) {
                // Searching: show matching tabs flat (grouped or not), Chrome-style.
                matchTabs(model.tabs.map { it.title to it.url }, q).map { Entry.Single(model.tabs[it]) as Entry }
            } else switcherEntries(model)
            val entries: List<Entry> = when (filter) {
                1 -> model.tabs.filter { it.incognito && (q.isEmpty() || it.title.contains(q, true) || it.url.contains(q, true)) }
                    .map { Entry.Single(it) }
                2 -> model.groups.filter { g -> model.tabsInGroup(g.id).isNotEmpty() && (q.isEmpty() || g.name.contains(q, true)) }
                    .sortedByDescending { it.pinned }.map { Entry.Group(it) }
                else -> if (deviceFilter >= 2) emptyList() else allEntries
            }
            // Group by Site (••• menu): one section per site instead of your own order.
            val bySite = com.example.liquidsurf.data.LocalStore.current.settings.tabsBySite && filter == 0 && q.isEmpty() && deviceFilter < 2
            SideEffect {
                shownEntries = if (bySite) emptyList() else entries
                canReorder = !bySite && filter == 0 && q.isEmpty() && deviceFilter < 2 && !selecting
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = gridState,
                modifier = Modifier.fillMaxSize().glassSource(backdrop, c.elevated)
                    .onGloballyPositioned { gridBounds = it.boundsInRoot() },
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 6.dp, top = 12.dp + 60.dp, bottom = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // The title names the view: Tabs, Private Tabs or Tab Groups (it fades between them).
                            androidx.compose.animation.Crossfade(filter, label = "switcherTitle", modifier = Modifier.weight(1f)) { f ->
                                Text(when (f) { 1 -> "Private Tabs"; 2 -> "Tab Groups"; else -> "Tabs" }, style = AppTheme.type.title1, color = c.label)
                            }
                        }
                        // The search field is always there at the top: titles and addresses, as you type.
                        Column {
                            val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                            LaunchedEffect(searching) { if (searching) runCatching { focus.requestFocus() } }
                            Row(
                                Modifier.padding(top = 8.dp, end = 6.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp))
                                    .background(if (c.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f))
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Search, null, tint = c.secondaryLabel, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                BasicTextField(
                                    value = query, onValueChange = { query = it },
                                    modifier = Modifier.weight(1f).focusRequester(focus),
                                    singleLine = true,
                                    textStyle = AppTheme.type.callout.copy(color = c.label),
                                    cursorBrush = SolidColor(c.accent),
                                    decorationBox = { inner ->
                                        if (query.isEmpty()) Text("Search tabs", style = AppTheme.type.callout, color = c.tertiaryLabel)
                                        inner()
                                    },
                                )
                                if (query.isNotEmpty()) Icon(Icons.Rounded.Close, "Clear", tint = c.tertiaryLabel,
                                    modifier = Modifier.size(18.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { query = "" })
                            }
                            // "3 of 24 tabs" while searching.
                            androidx.compose.animation.AnimatedVisibility(query.isNotBlank()) {
                                Text(I18n.fmt("{n} of {m} tabs", LocalLang.current, "n" to matchTabs(model.tabs.map { it.title to it.url }, query).size, "m" to model.tabs.size),
                                    style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.secondaryLabel,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                            }
                        }
                    }
                }
                if (devices.isNotEmpty() && filter == 0) item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 6.dp, bottom = 4.dp).edgeFadeScroll(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val names = listOf("This device", "All devices") + devices.map { it.name }
                        names.forEachIndexed { i, name ->
                            val on = deviceFilter == i
                            Text(
                                name,
                                style = AppTheme.type.caption.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                                color = if (on) c.accent else c.secondaryLabel,
                                maxLines = 1,
                                modifier = Modifier.clip(CircleShape)
                                    .background(if (on) c.accent.copy(alpha = 0.16f) else c.fill)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { deviceChoice = i }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                if (entries.isEmpty() && (deviceFilter == 0 || filter != 0 || devices.isEmpty())) item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(top = 70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            when (filter) { 1 -> Icons.Rounded.VisibilityOff; 2 -> Icons.Rounded.Folder; else -> Icons.Rounded.GridView },
                            null, tint = c.tertiaryLabel, modifier = Modifier.size(46.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            when (filter) { 1 -> "No private tabs"; 2 -> "No tab groups"; else -> "No tabs" },
                            style = AppTheme.type.headline, color = c.secondaryLabel,
                        )
                    }
                }
                if (bySite) {
                    val sections = sitesOf(model.tabs.toList()) { t -> if (t.isBlank) "" else com.example.liquidsurf.web.DesktopMode.hostFamily(com.example.liquidsurf.web.displayHost(t.url)) }
                    sections.forEach { (site, list) ->
                        item(key = "site:$site", span = { GridItemSpan(maxLineSpan) }) {
                            SiteSectionHeader(site, list, Modifier.animateItem()) {
                                Confirm.ask(
                                    I18n.fmt("Close All {n} Tabs from {site}?", lang, "n" to list.size, "site" to site.ifEmpty { I18n.tr("Start Page", lang) }),
                                    "You can undo it right after, and they stay in Recently Closed Tabs.", "Close",
                                ) { undoBatch = model.closeForUndo(list) }
                            }
                        }
                        items(list, key = { it.id }) { tab ->
                            Box(Modifier.animateItem(fadeOutSpec = null)) {
                                TabCard(
                                    tab = tab, selected = tab === model.current, pinned = tab.pinned,
                                    onTogglePin = { model.togglePin(tab) },
                                    onMenu = { r -> menuState = SwitcherMenu(r) { dismiss -> TabMenuContent(model, tab, dismiss, onDone) } },
                                    hidePicture = hiddenCard == tab.id,
                                    onPicture = onCardSpot?.let { report -> { lc -> viewCoords?.takeIf { it.isAttached && lc.isAttached }?.let { report(tab.id, it.localBoundingBoxOf(lc, false)) } } },
                                    onClick = { model.selectTab(tab); onDone() },
                                    onClose = { model.closeTab(tab) },
                                )
                            }
                        }
                    }
                }
                items(if (bySite) emptyList() else entries, key = { e -> entryKey(e) }) { entry ->
                    when (entry) {
                        is Entry.Single -> {
                            val tab = entry.tab
                            // The held card's own item stays composed while it is dragged (auto-scroll may carry it
                            // off screen), so its gesture is never cut off mid-drag.
                            val pinnable = androidx.compose.ui.layout.LocalPinnableContainer.current
                            androidx.compose.runtime.DisposableEffect(dragId == tab.id) {
                                val handle = if (dragId == tab.id) pinnable?.pin() else null
                                onDispose { handle?.release() }
                            }
                            // A closed card has already faded out on its way: it leaves at once (no fade-out
                            // of its own), and the others slide into its place.
                            Box(
                                Modifier.animateItem(fadeOutSpec = null).zIndex(if (dragId == tab.id || landingId == tab.id) 2f else 0f)
                                    // While the dropped card sets down, its place brightens back up under it.
                                    .then(if (landingId == tab.id && !landInto) Modifier.graphicsLayer { alpha = landSlotAlpha(land.value) } else Modifier),
                            ) {
                            TabCard(
                                highlight = query.trim(),
                                tab = tab,
                                selected = tab === model.current,
                                dimmed = dragId == tab.id || (landingId == tab.id && landInto),
                                dropHighlight = dropTab == tab.id,
                                dropProgress = if (dropTab == tab.id && confirmTab != tab.id) dwell.value else 0f,
                                confirmHighlight = confirmTab == tab.id,
                                pinned = tab.pinned,
                                onTogglePin = { model.togglePin(tab) },
                                onMenu = { r -> menuState = SwitcherMenu(r) { dismiss -> TabMenuContent(model, tab, dismiss, onDone) } },
                                modifier = Modifier
                                    .onGloballyPositioned { tabBounds[tab.id] = it.boundsInRoot() },
                                hidePicture = hiddenCard == tab.id,
                                onPicture = onCardSpot?.let { report -> { lc -> viewCoords?.takeIf { it.isAttached && lc.isAttached }?.let { report(tab.id, it.localBoundingBoxOf(lc, false)) } } },
                                onGroupStart = { root ->
                                    dragId = tab.id
                                    dragPoint = root
                                    updateDrops()
                                },
                                onGroupDrag = { amount ->
                                    tilt = (amount.x * 1.1f).coerceIn(-9f, 9f)
                                    dragPoint += amount
                                    updateDrops()
                                },
                                onGroupEnd = {
                                    // Only group if the finger dwelled long enough to confirm a target.
                                    val src = model.tabs.firstOrNull { it.id == dragId }
                                    val ct = confirmTab
                                    val cg = confirmGroup
                                    // A drag that moved the card saves the new order; either way a tick says it is down.
                                    if (reordered) model.saveOrder()
                                    if (src != null && (reordered || ct != null || cg != null)) haptic(HapticFeedbackType.LongPress)
                                    // The card sets down gradually: from under the finger to its own place (or into
                                    // the group it joins), easing its lift away; the grouping happens as it lands.
                                    val into = ct?.let { tabBounds[it] } ?: cg?.let { groupBounds[it] }
                                    val home = src?.let { tabBounds[it.id] }
                                    val to = (into ?: home)?.center
                                    if (src != null && to != null) {
                                        landingId = src.id
                                        landFrom = dragPoint
                                        landTo = to
                                        landInto = into != null
                                        landLifted = if (confirmTab != null || confirmGroup != null) 1.14f else 1.06f
                                        val id = src.id
                                        landScope.launch {
                                            land.snapTo(0f)
                                            land.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 380f, visibilityThreshold = 0.002f))
                                            if (landingId == id) {
                                                if (ct != null) model.tabs.firstOrNull { it.id == ct }?.let { model.createGroup(src, it) }
                                                else if (cg != null) model.addToGroup(src, cg)
                                                landingId = null
                                            }
                                        }
                                    } else if (src != null) {
                                        if (ct != null) model.tabs.firstOrNull { it.id == ct }?.let { model.createGroup(src, it) }
                                        else if (cg != null) model.addToGroup(src, cg)
                                    }
                                    clearDrag()
                                },
                                onClick = { model.selectTab(tab); onDone() },
                                onClose = { model.closeTab(tab) },
                            )
                            if (selecting) PickOverlay(tab.id in picked, Modifier.matchParentSize()) {
                                picked = if (tab.id in picked) picked - tab.id else picked + tab.id
                            }
                            }
                        }
                        is Entry.Group -> {
                            val g = entry.group
                            Box(Modifier.animateItem()) {
                            GroupCard(
                                group = g,
                                tabs = model.tabsInGroup(g.id),
                                dropHighlight = dropGroup == g.id || confirmGroup == g.id,
                                onMenu = { r -> menuState = SwitcherMenu(r) { dismiss -> GroupMenuContent(model, g, dismiss, onDone, onRename = { renameTarget = g }) } },
                                modifier = Modifier
                                    .onGloballyPositioned { groupBounds[g.id] = it.boundsInRoot() },
                                hidden = hiddenCard,
                                onSpot = spotReporter,
                                onClick = { openGroupId = g.id },
                            )
                            if (selecting) {
                                // A group is picked or unpicked as a whole.
                                val members = model.tabsInGroup(g.id).map { it.id }.toSet()
                                val all = members.isNotEmpty() && picked.containsAll(members)
                                PickOverlay(all, Modifier.matchParentSize()) { picked = if (all) picked - members else picked + members }
                            }
                            }
                        }
                    }
                }
                // Tabs open on the account's other devices, kept apart from this device's own.
                if (filter == 0 && deviceFilter >= 1) {
                    val remote = devices.filterIndexed { i, _ -> deviceFilter == 1 || deviceFilter - 2 == i }
                        .flatMap { d -> d.tabs.filter { it.url.isNotBlank() }.map { d.name to it } }
                        .filter { q.isEmpty() || it.second.title.contains(q, true) || it.second.url.contains(q, true) }
                    items(remote.size, key = { i -> "remote-$i-" + remote[i].second.url }) { i ->
                        val (device, page) = remote[i]
                        RemoteTabCard(device, page, onClick = { onOpenRemote(page.url); onDone() })
                    }
                }
            }

            // Filter: All · Private · Groups — a liquid-glass pill of icons.
            FilterPill(
                selected = filter,
                backdrop = backdrop,
                privateCount = model.tabs.count { it.incognito },
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 10.dp),
                onSelect = { filter = it },
            )

            // While selecting, the bottom bar becomes the actions for the picked tabs.
            if (selecting) {
                val chosen = model.tabs.filter { it.id in picked }
                val library = com.example.liquidsurf.data.LocalStore.current.library
                SelectionBar(
                    backdrop = backdrop,
                    count = chosen.size,
                    allPinned = chosen.isNotEmpty() && chosen.all { it.pinned },
                    modifier = Modifier.align(Alignment.BottomCenter),
                    onAll = { picked = if (chosen.size == model.tabs.size) emptySet() else model.tabs.map { it.id }.toSet() },
                    onDone = { endSelect() },
                    onGroup = {
                        val group = model.newGroupWith(chosen.first())
                        chosen.drop(1).forEach { model.addToGroup(it, group.id) }
                        endSelect()
                    },
                    onBookmark = {
                        val fresh = chosen.filter { !it.isBlank && !library.isBookmarked(it.url) }
                        fresh.forEach { library.toggleBookmark(it.url, it.title) }
                        com.example.liquidsurf.ui.localToast(linkContext, "Bookmarked", android.widget.Toast.LENGTH_SHORT).show()
                        endSelect()
                    },
                    onCopy = {
                        // Private tabs are left out on purpose.
                        val text = tabLinks(chosen)
                        if (text.isNotEmpty()) {
                            (linkContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                                .setPrimaryClip(android.content.ClipData.newPlainText("links", text))
                        }
                        endSelect()
                    },
                    onShare = {
                        val text = tabLinks(chosen)
                        if (text.isNotEmpty()) linkContext.startActivity(android.content.Intent.createChooser(
                            android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), "Share",
                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    onPin = {
                        val pin = !chosen.all { it.pinned }
                        chosen.filter { it.pinned != pin }.forEach { model.togglePin(it) }
                        endSelect()
                    },
                    onClose = {
                        Confirm.ask(I18n.closeAll(chosen.size, lang) + "?", "They can be reopened from Recently Closed Tabs.", "Close") { model.closeTabs(chosen); endSelect() }
                    },
                )
            }
            // Bottom glass toolbar.
            if (!selecting) Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // One "+" that opens into New tab · New private tab · New group.
                ActionPill(
                    backdrop = backdrop,
                    expanded = pillOpen,
                    onToggle = { pillOpen = !pillOpen },
                    onNewTab = { pillOpen = false; onNewTab() },
                    onPrivate = { pillOpen = false; onNewPrivateTab() },
                    onGroup = { pillOpen = false; openGroupId = model.newGroup().id },
                )
                Spacer(Modifier.weight(1f))
                val countAlpha by animateFloatAsState(if (pillOpen) 0f else 1f, tween(160), label = "countAlpha")
                Row(
                    // Its own backing, so it stays readable over whatever tab card is behind it.
                    Modifier.graphicsLayer { alpha = countAlpha }.height(44.dp).clip(CircleShape)
                        .liquidGlass(backdrop, chromeGlass(c.isDark))
                        .background(c.background.copy(alpha = 0.55f))
                        .onGloballyPositioned { closeAllAnchor = it.boundsInRoot() }
                        .clickable(enabled = !pillOpen, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            menuState = SwitcherMenu(closeAllAnchor) { dismiss ->
                                SwitcherMenuRow("Select Tabs", Icons.Rounded.CheckCircle) { dismiss(); selecting = true }
                                SwitcherMenuRow("Recently Closed Tabs", Icons.Rounded.History) { dismiss(); recentOpen = true }
                                val bySiteOn = switcherSettings.tabsBySite
                                SwitcherMenuRow(if (bySiteOn) "Your Own Order" else "Group by Site", Icons.Rounded.Public) {
                                    dismiss(); switcherSettings.updateTabsBySite(!bySiteOn)
                                }
                                // Asks first; afterwards an Undo puts them back.
                                SwitcherMenuRow("Close Tabs Older Than a Week…", Icons.Rounded.Close, model.staleTabs().isNotEmpty(), danger = true) {
                                    dismiss()
                                    val stale = model.staleTabs()
                                    Confirm.ask(I18n.fmt("Close {n} Tabs Older Than a Week?", lang, "n" to stale.size),
                                        "Tabs you haven't opened for seven days close. Pinned tabs and the one in front stay.", "Close") {
                                        undoBatch = model.closeForUndo(stale)
                                    }
                                }
                                if (model.older.isNotEmpty()) SwitcherMenuRow("Older Tabs", Icons.Rounded.History) { dismiss(); olderOpen = true }
                                val closable = model.closableByCloseAll().size
                                if (closable > 0) SwitcherMenuRow(I18n.closeAll(closable, lang), Icons.Rounded.Close, danger = true) {
                                    dismiss()
                                    Confirm.ask(I18n.closeAll(closable, lang) + "?", "They can be reopened from Recently Closed Tabs.", "Close") { model.closeAll() }
                                }
                            }
                        }
                        .padding(start = 16.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Counts what the view shows; the number rolls up or down when it changes.
                    val counted = when (filter) {
                        1 -> model.tabs.count { it.incognito }
                        2 -> model.groups.size
                        else -> model.tabs.size
                    }
                    androidx.compose.animation.AnimatedContent(
                        targetState = filter to counted,
                        transitionSpec = {
                            val up = targetState.second >= initialState.second
                            (androidx.compose.animation.slideInVertically(Motion.standard()) { if (up) it else -it } + androidx.compose.animation.fadeIn(Motion.quick())) togetherWith
                                (androidx.compose.animation.slideOutVertically(Motion.standard()) { if (up) -it else it } + androidx.compose.animation.fadeOut(Motion.quick()))
                        },
                        label = "tabCounter",
                    ) { (f, n) ->
                        Text(
                            if (f == 2) I18n.groups(n, LocalLang.current) else I18n.tabs(n, LocalLang.current),
                            style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = c.label,
                        )
                    }
                    Icon(Icons.Rounded.MoreVert, "More", tint = c.label, modifier = Modifier.size(18.dp))
                }
            }

            // While a tab is being dragged to group it, auto-scroll the grid when the
            // finger nears the top or bottom edge, so you can reach any tab on the page.
            LaunchedEffect(dragId) {
                if (dragId == null) return@LaunchedEffect
                val edge = with(density) { 96.dp.toPx() }
                val maxStep = with(density) { 15.dp.toPx() }
                while (true) {
                    val vp = gridBounds
                    if (vp.height > 0f) {
                        val speed = edgeScrollSpeed(dragPoint.y, vp.top, vp.bottom, edge)
                        if (speed != 0f) {
                            gridState.scrollBy(speed * maxStep)
                            updateDrops()
                        }
                    }
                    withFrameNanos { }
                }
            }
        }
        }

        // Tab menus: the same glass card as the navbar's ••• menu.
        val openMenu = menuState
        // The card stays (showing what it showed, not answering taps) while it fades out.
        val shownMenu = latestNonNull(openMenu)
        androidx.compose.animation.AnimatedVisibility(
            visible = openMenu != null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.zIndex(20f).blockTouches(openMenu == null),
        ) {
            // Undo for "Close Tabs Older Than a Week".
            undoBatch?.let { batch ->
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)) {
                    UndoBar(
                        backdrop = backdrop, closedKey = batch,
                        onUndo = { model.undoClose(batch); undoBatch = null },
                        onDismiss = { undoBatch = null },
                        message = I18n.fmt("{n} tabs closed", lang, "n" to batch.size),
                    )
                }
            }
            if (shownMenu != null) SwitcherMenuCard(shownMenu, backdrop) { menuState = null }
        }

        renameTarget?.let { g -> RenameGroupDialog(g, backdrop) { renameTarget = null } }
        androidx.activity.compose.BackHandler(enabled = olderOpen) { olderOpen = false }
        if (olderOpen) {
            Box(Modifier.fillMaxSize().zIndex(30f)) {
                ActionSheet(null, model.older.map { old ->
                    SheetAction(old.title.ifBlank { old.url }, Icons.Rounded.History, translate = false) { model.openOlder(old); olderOpen = false; onDone() }
                } + SheetAction("Close All Older Tabs", Icons.Rounded.Close, danger = true) {
                    Confirm.ask("Close All Older Tabs?", "The tabs kept from earlier are closed.", "Close") { model.clearOlder() }
                }) { olderOpen = false }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            recentOpen, enter = fadeIn(tween(140)), exit = fadeOut(tween(110)), modifier = Modifier.zIndex(30f),
        ) {
            RecentlyClosedDialog(model.recentlyClosed.toList(), backdrop, onOpen = { model.reopenClosed(it); recentOpen = false; onDone() }) { recentOpen = false }
        }

        val dragged = model.tabs.firstOrNull { it.id == dragId }
        val landing = if (dragged == null) model.tabs.firstOrNull { it.id == landingId } else null

        // Folder-forming preview over the confirmed target: appears once the finger has
        // dwelled there for 0.5s, telling you a release will group them.
        val confirmRect = confirmTab?.let { id -> tabBounds[id] } ?: confirmGroup?.let { id -> groupBounds[id] }
        if (dragged != null && confirmRect != null) {
            val density = LocalDensity.current
            val shape = RoundedCornerShape(18.dp)
            val confirmPop = remember(confirmTab, confirmGroup) { Animatable(0.88f) }
            LaunchedEffect(confirmPop) { confirmPop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 420f)) }
            Box(
                Modifier
                    .zIndex(9f)
                    // Placed first, then scaled: it pops around its own centre, over the card.
                    .offset { IntOffset(confirmRect.left.toInt(), confirmRect.top.toInt()) }
                    .size(with(density) { confirmRect.width.toDp() }, with(density) { confirmRect.height.toDp() })
                    .graphicsLayer { scaleX = confirmPop.value; scaleY = confirmPop.value; alpha = ((confirmPop.value - 0.88f) / 0.12f).coerceIn(0f, 1f) }
                    .clip(shape)
                    .background(c.accent.copy(alpha = 0.16f))
                    .border(2.5.dp, c.accent, shape),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.CreateNewFolder, null, tint = c.accent, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (confirmGroup != null) "Add to Group" else "New Group",
                        style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accent,
                    )
                }
            }
        }

        // The dropped card setting down: it travels from the finger to its place with the spring, its lift, shadow
        // and outline easing away, so it lands exactly where the card in the grid is (or shrinks into the group).
        if (landing != null) {
            val rect = tabBounds[landing.id]
            val density = LocalDensity.current
            val wPx = rect?.width ?: with(density) { 160.dp.toPx() }
            val hPx = rect?.height ?: with(density) { 220.dp.toPx() }
            Box(
                Modifier
                    .zIndex(10f)
                    .offset {
                        val p = landPoint(landFrom, landTo, land.value)
                        IntOffset((p.x - wPx / 2).toInt(), (p.y - hPx / 2).toInt())
                    }
                    .size(with(density) { wPx.toDp() }, with(density) { hPx.toDp() })
                    .graphicsLayer {
                        val t = land.value
                        val sc = landScale(landLifted, if (landInto) 0.55f else 1f, t)
                        scaleX = sc; scaleY = sc
                        // Into a group it fades as it shrinks; home, it melts into the card it lands on over the last stretch.
                        alpha = if (landInto) 0.96f * (1f - t * t) else landCardAlpha(t)
                        shadowElevation = (14f * (1f - t)).dp.toPx()
                        shape = RoundedCornerShape(18.dp)
                        clip = false
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.background)
                    .border(2.dp, c.accent.copy(alpha = 1f - land.value.coerceIn(0f, 1f)), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val thumb = landing.thumbnail
                if (thumb != null) Image(remember(thumb) { thumb.asImageBitmap() }, null, Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                else Icon(Icons.Rounded.Public, null, tint = c.tertiaryLabel, modifier = Modifier.size(36.dp))
            }
        }

        // Floating card that detaches and follows the finger while grouping. It lifts (scales
        // up with a shadow) when a dwell is confirmed, as a tactile "ready to drop" cue.
        if (dragged != null) {
            val rect = tabBounds[dragged.id]
            val density = LocalDensity.current
            val wPx = rect?.width ?: with(density) { 160.dp.toPx() }
            val hPx = rect?.height ?: with(density) { 220.dp.toPx() }
            val lifted = confirmTab != null || confirmGroup != null
            val scale by animateFloatAsState(if (lifted) 1.14f else 1.06f, spring(dampingRatio = 0.6f, stiffness = 420f), label = "lift")
            val tiltA by animateFloatAsState(tilt, spring(dampingRatio = 0.55f, stiffness = 260f), label = "tilt")
            // Pop: the card "unsticks" from the grid with a springy overshoot.
            val pop = remember(dragged.id) { Animatable(0.9f) }
            LaunchedEffect(dragged.id) { pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 380f)) }
            Box(
                Modifier
                    .zIndex(10f)
                    .offset { IntOffset((dragPoint.x - wPx / 2).toInt(), (dragPoint.y - hPx / 2).toInt()) }
                    .size(with(density) { wPx.toDp() }, with(density) { hPx.toDp() })
                    .graphicsLayer {
                        scaleX = scale * pop.value; scaleY = scale * pop.value; alpha = 0.96f
                        rotationZ = tiltA
                        shadowElevation = (14f + 140f * (pop.value - 0.9f).coerceIn(0f, 0.2f)).dp.toPx()
                        shape = RoundedCornerShape(18.dp)
                        clip = false
                        ambientShadowColor = Color.Black.copy(alpha = 0.4f)
                        spotShadowColor = Color.Black.copy(alpha = 0.45f)
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.background)
                    .border(2.dp, c.accent, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val thumb = dragged.thumbnail
                if (thumb != null) Image(remember(thumb) { thumb.asImageBitmap() }, null, Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                else Icon(Icons.Rounded.Public, null, tint = c.tertiaryLabel, modifier = Modifier.size(36.dp))
            }
        }
    }
        }
}

@Composable
private fun GroupDetail(
    model: BrowserModel,
    groupId: Long,
    backdrop: GlassBackdrop,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onTabMenu: (BrowserTab, Rect) -> Unit,
    onGroupMenu: (TabGroup, Rect) -> Unit,
    hiddenCard: Long? = null,
    onSpot: ((Long, androidx.compose.ui.layout.LayoutCoordinates) -> Unit)? = null,
) {
    val c = AppTheme.colors
    val group = model.groups.firstOrNull { it.id == groupId }
    if (group == null) { onBack(); return }
    val members = model.tabsInGroup(groupId)
    val color = groupColor(group.colorIndex)
    val focusManager = LocalFocusManager.current
    var name by remember(group.id) { mutableStateOf(group.name) }
    // Dragging a card to put the group's tabs in another order (they stay in the group).
    val haptic = rememberHaptics()
    val density = LocalDensity.current
    val gridState = rememberLazyGridState()
    var gridBounds by remember { mutableStateOf(Rect.Zero) }
    val cardBounds = remember { mutableStateMapOf<Long, Rect>() }
    var dragId by remember { mutableStateOf<Long?>(null) }
    var dragPoint by remember { mutableStateOf(Offset.Zero) }
    var reorderTo by remember { mutableStateOf<Int?>(null) }
    var reordered by remember { mutableStateOf(false) }
    var landingId by remember { mutableStateOf<Long?>(null) }
    val landAt = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    fun target(): Int? {
        val id = dragId ?: return null
        val list = model.tabsInGroup(groupId)
        val from = list.indexOfFirst { it.id == id }
        if (from < 0) return null
        val info = gridState.layoutInfo.visibleItemsInfo.associateBy { it.key }
        val rects = list.map { t -> info[t.id]?.let { Rect(Offset(gridBounds.left + it.offset.x, gridBounds.top + it.offset.y), Size(it.size.width.toFloat(), it.size.height.toFloat())) } }
        // No groups inside a group: the whole card is a place to move to.
        return reorderIndex(dragPoint, rects, from, reorderSection(list.map { it.pinned }, from), groups = false)
    }
    LaunchedEffect(reorderTo) {
        val to = reorderTo ?: return@LaunchedEffect
        kotlinx.coroutines.delay(110)
        val id = dragId ?: return@LaunchedEffect
        val list = model.tabsInGroup(groupId)
        val from = list.indexOfFirst { it.id == id }
        if (from < 0 || to !in list.indices) return@LaunchedEffect
        model.arrange(reorderedWithin(model.tabs.toList(), moved(list, from, to)) { it.groupId == groupId }, save = false)
        reordered = true
        haptic(HapticFeedbackType.TextHandleMove)
        reorderTo = null
        withFrameNanos { }; withFrameNanos { }
        reorderTo = target()
    }
    LaunchedEffect(dragId) {
        if (dragId == null) return@LaunchedEffect
        val edge = with(density) { 96.dp.toPx() }
        val maxStep = with(density) { 15.dp.toPx() }
        while (true) {
            val speed = edgeScrollSpeed(dragPoint.y, gridBounds.top, gridBounds.bottom, edge)
            if (speed != 0f) { gridState.scrollBy(speed * maxStep); reorderTo = target() }
            withFrameNanos { }
        }
    }

    Box(Modifier.fillMaxSize().background(c.elevated)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = Modifier.fillMaxSize().glassSource(backdrop, c.elevated).onGloballyPositioned { gridBounds = it.boundsInRoot() },
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Back",
                        tint = c.accent,
                        modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onBack),
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(8.dp))
                    // Tap the name to rename the group.
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it; model.renameGroup(groupId, it) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = AppTheme.type.title2.copy(color = c.label),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        decorationBox = { inner ->
                            if (name.isEmpty()) Text("Group name", style = AppTheme.type.title2, color = c.tertiaryLabel, maxLines = 1)
                            inner()
                        },
                    )
                    if (group.pinned) {
                        Icon(Icons.Rounded.PushPin, "Pinned", tint = c.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    var headerAnchor by remember { mutableStateOf(Rect.Zero) }
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .onGloballyPositioned { headerAnchor = it.boundsInRoot() }
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onGroupMenu(group, headerAnchor) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.MoreVert, "Group options", tint = c.accent, modifier = Modifier.size(24.dp)) }
                }
            }
            items(members, key = { it.id }) { tab ->
                val pinnable = androidx.compose.ui.layout.LocalPinnableContainer.current
                androidx.compose.runtime.DisposableEffect(dragId == tab.id) {
                    val handle = if (dragId == tab.id) pinnable?.pin() else null
                    onDispose { handle?.release() }
                }
                TabCard(
                    tab = tab,
                    selected = tab === model.current,
                    pinned = tab.pinned,
                    dimmed = dragId == tab.id || landingId == tab.id,
                    onMenu = { r -> onTabMenu(tab, r) },
                    // Its real place, for the page flying from it when tapped (and hidden while it flies).
                    hidePicture = hiddenCard == tab.id,
                    onPicture = onSpot?.let { report -> { lc -> report(tab.id, lc) } },
                    modifier = Modifier.animateItem(fadeOutSpec = null).onGloballyPositioned { cardBounds[tab.id] = it.boundsInRoot() },
                    onGroupStart = { root -> dragId = tab.id; dragPoint = root; reordered = false },
                    onGroupDrag = { amount -> dragPoint += amount; reorderTo = target() },
                    onGroupEnd = {
                        val id = dragId
                        if (reordered) { model.saveOrder(); haptic(HapticFeedbackType.LongPress) }
                        val home = id?.let { cardBounds[it] }?.center
                        if (id != null && home != null) {
                            // The card sets down from under the finger onto its (new) place.
                            landingId = id
                            val from = dragPoint
                            scope.launch {
                                landAt.snapTo(from)
                                landAt.animateTo(cardBounds[id]?.center ?: home, spring(dampingRatio = 0.82f, stiffness = 380f))
                                if (landingId == id) landingId = null
                            }
                        }
                        dragId = null; reorderTo = null; reordered = false
                    },
                    onClick = { model.selectTab(tab); onDone() },
                    onClose = { model.closeTab(tab) },
                )
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleGlassButton(backdrop, Icons.Rounded.Add, "Add tab to group") {
                val t = model.newTab(select = true)
                model.addToGroup(t, groupId)
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.height(44.dp).clip(CircleShape).liquidGlass(backdrop, chromeGlass(c.isDark))
                    .background(c.background.copy(alpha = 0.55f)).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    I18n.tabs(members.size, LocalLang.current),
                    style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = c.label,
                )
            }
        }
        // The held card, following the finger (or setting down after the drop).
        val held = members.firstOrNull { it.id == (dragId ?: landingId) }
        val rect = held?.let { cardBounds[it.id] }
        if (held != null && rect != null) {
            val p = if (dragId != null) dragPoint else landAt.value
            val lifted by animateFloatAsState(if (dragId != null) 1.06f else 1f, spring(dampingRatio = 0.7f, stiffness = 420f), label = "groupLift")
            FloatingTabCard(held, rect.width, rect.height, p, lifted)
        }
    }
}

/** A tab's card lifted off the grid under the finger: its picture, a shadow and an accent outline. */
@Composable
private fun FloatingTabCard(tab: BrowserTab, wPx: Float, hPx: Float, center: Offset, scale: Float) {
    val c = AppTheme.colors
    val density = LocalDensity.current
    Box(
        Modifier
            .zIndex(10f)
            .offset { IntOffset((center.x - wPx / 2).toInt(), (center.y - hPx / 2).toInt()) }
            .size(with(density) { wPx.toDp() }, with(density) { hPx.toDp() })
            .graphicsLayer {
                scaleX = scale; scaleY = scale; alpha = 0.96f
                shadowElevation = (14f * ((scale - 1f) / 0.06f).coerceIn(0f, 1f)).dp.toPx()
                shape = RoundedCornerShape(18.dp)
                clip = false
            }
            .clip(RoundedCornerShape(18.dp))
            .background(c.background)
            .border(2.dp, c.accent.copy(alpha = ((scale - 1f) / 0.06f).coerceIn(0f, 1f)), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val thumb = tab.thumbnail
        if (thumb != null) Image(remember(thumb) { thumb.asImageBitmap() }, null, Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        else Icon(Icons.Rounded.Public, null, tint = c.tertiaryLabel, modifier = Modifier.size(36.dp))
    }
}

/** A glass capsule: a "+" that opens sideways into New tab, New private tab and New group. */
@Composable
private fun ActionPill(
    backdrop: GlassBackdrop,
    expanded: Boolean,
    onToggle: () -> Unit,
    onNewTab: () -> Unit,
    onPrivate: () -> Unit,
    onGroup: () -> Unit,
) {
    val c = AppTheme.colors
    // The "+" turns into a "×" (a quarter of a half turn) as the actions open, and back.
    val turn by animateFloatAsState(if (expanded) 45f else 0f, spring(dampingRatio = 0.7f, stiffness = 420f), label = "pillTurn")
    Row(
        Modifier.height(52.dp).clip(CircleShape).liquidGlass(backdrop, chromeGlass(c.isDark)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).bounceClick(pressedScale = 0.88f, onClick = onToggle), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, if (expanded) "Close" else "New", tint = c.accent, modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = turn })
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = expanded,
            enter = androidx.compose.animation.expandHorizontally(spring(dampingRatio = 0.85f, stiffness = 380f)) + fadeIn(tween(160)),
            exit = androidx.compose.animation.shrinkHorizontally(spring(dampingRatio = 1f, stiffness = 480f)) + fadeOut(tween(100)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillAction(Icons.Rounded.Add, "New tab", onNewTab)
                PillAction(Icons.Rounded.VisibilityOff, "New private tab", onPrivate)
                PillAction(Icons.Rounded.CreateNewFolder, "New group", onGroup)
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}

@Composable
private fun PillAction(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(Modifier.size(width = 46.dp, height = 52.dp).bounceClick(pressedScale = 0.86f, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = c.accent, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun CircleGlassButton(
    backdrop: GlassBackdrop,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    Box(
        Modifier.size(52.dp).clip(CircleShape).liquidGlass(backdrop, chromeGlass(c.isDark))
            .bounceClick(pressedScale = 0.88f, onLongClick = onLongClick, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = c.accent, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun PinButton(pinned: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(
        Modifier.size(22.dp).clip(CircleShape)
            .then(if (pinned) Modifier.background(c.accent.copy(alpha = 0.16f)) else Modifier)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.PushPin,
            if (pinned) "Unpin" else "Pin",
            tint = if (pinned) c.accent else c.tertiaryLabel,
            modifier = Modifier.size(13.dp),
        )
    }
}

@Composable
private fun GroupCard(
    group: TabGroup,
    tabs: List<BrowserTab>,
    dropHighlight: Boolean,
    onMenu: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    /** The tab whose page is flying to or from its place here: its picture is hidden meanwhile. */
    hidden: Long? = null,
    /** Where each member's picture is (its cell; members past the four shown: the whole collage), for the flight. */
    onSpot: ((Long, androidx.compose.ui.layout.LayoutCoordinates) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val color = groupColor(group.colorIndex)
    var menuAnchor by remember { mutableStateOf(Rect.Zero) }
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(11.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            androidx.compose.material3.Text(
                group.name, style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            if (group.pinned) {
                Icon(Icons.Rounded.PushPin, "Pinned", tint = c.accent, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text("${tabs.size}", style = AppTheme.type.caption, color = c.secondaryLabel)
            Box(
                Modifier.size(32.dp).clip(CircleShape)
                    .onGloballyPositioned { menuAnchor = it.boundsInRoot() }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onMenu(menuAnchor) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.MoreVert, "Group options", tint = c.secondaryLabel, modifier = Modifier.size(22.dp)) }
        }
        // A 2x2 collage of member thumbnails over the group color.
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.74f).clip(shape)
                .background(color.copy(alpha = 0.14f))
                .then(if (dropHighlight) Modifier.border(2.5.dp, color, shape) else Modifier.border(1.dp, color.copy(alpha = 0.5f), shape))
                .bounceClick(pressedScale = 0.96f, onLongClick = { onMenu(menuAnchor) }, onClick = onClick)
                .onGloballyPositioned { lc -> if (onSpot != null) tabs.drop(4).forEach { onSpot(it.id, lc) } }
                .padding(8.dp),
        ) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (r in 0 until 2) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (col in 0 until 2) {
                            val idx = r * 2 + col
                            val t = tabs.getOrNull(idx)
                            val cellGray = if (c.isDark) Color(0xFF3A3A3C) else Color(0xFFE6E6EB)
                            Box(
                                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(11.dp)).background(cellGray)
                                    .onGloballyPositioned { lc -> if (t != null) onSpot?.invoke(t.id, lc) },
                                contentAlignment = Alignment.Center,
                            ) {
                                val thumb = if (t?.isBlank == true) com.example.liquidsurf.web.TabPreviews.startShot else t?.thumbnail
                                when {
                                    t != null && t.id == hidden -> {}
                                    thumb != null -> Image(remember(thumb) { thumb.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                                    t != null && t.url.isNotBlank() && !t.isBlank -> SiteIcon(t.url, Modifier.size(22.dp), corner = 6.dp, iconPadding = 2.dp)
                                    t != null -> Icon(Icons.Rounded.Language, null, tint = c.secondaryLabel, modifier = Modifier.size(18.dp))
                                    else -> {}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A tab that is open on another device: no picture, since only its address and title travel. */
@Composable
private fun RemoteTabCard(device: String, page: com.example.liquidsurf.data.SavedTab, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            SiteIcon(page.url, Modifier.size(16.dp), corner = 4.dp, iconPadding = 1.dp)
            Spacer(Modifier.width(6.dp))
            androidx.compose.material3.Text(
                page.title.ifBlank { displayHost(page.url) },
                style = AppTheme.type.caption.copy(fontWeight = FontWeight.Medium),
                color = c.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.74f).clip(shape).background(c.background)
                .border(0.5.dp, c.separator.copy(alpha = 0.4f), shape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SiteIcon(page.url, Modifier.size(48.dp), corner = 12.dp, fetch = true)
                Spacer(Modifier.height(10.dp))
                Text(displayHost(page.url), style = AppTheme.type.caption, color = c.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp))
                Spacer(Modifier.height(4.dp))
                Text(device, style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.accent, maxLines = 1)
            }
        }
    }
}

@Composable
private fun TabCard(
    tab: BrowserTab,
    selected: Boolean,
    modifier: Modifier = Modifier,
    /** What is being searched for: shown highlighted in the title. */
    highlight: String = "",
    dimmed: Boolean = false,
    dropHighlight: Boolean = false,
    dropProgress: Float = 0f,
    confirmHighlight: Boolean = false,
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onGroupStart: ((Offset) -> Unit)? = null,
    onGroupDrag: (Offset) -> Unit = {},
    onGroupEnd: () -> Unit = {},
    /** Items for the ⋮ / press-and-release menu (Chrome-style tab actions). */
    onMenu: ((Rect) -> Unit)? = null,
    /** Where the card's picture is laid out (for the page flying to or from it). */
    onPicture: ((androidx.compose.ui.layout.LayoutCoordinates) -> Unit)? = null,
    /** Its picture is hidden while the page's own picture flies to or from this card (no double). */
    hidePicture: Boolean = false,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val c = AppTheme.colors
    var menuAnchor by remember { mutableStateOf(Rect.Zero) }
    val shape = RoundedCornerShape(18.dp)
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val dismissPx = with(LocalDensity.current) { 110.dp.toPx() }
    var thumbOrigin by remember { mutableStateOf(Offset.Zero) }
    val haptic = rememberHaptics()
    // 0 -> 1 over the hold time while a finger rests on the card: the "about to detach" cue.
    val hold = remember { Animatable(0f) }
    Column(
        modifier.graphicsLayer {
            translationX = offsetX.value
            // Fades as it moves aside and is gone by the end of a throw: the list closes the gap at once, no pause.
            alpha = (if (dimmed) 0.35f else 1f) * cardAlpha(offsetX.value, size.width)
            // Pressing in while holding; a drop target swells as the dwell timer fills.
            val sc = 1f - 0.06f * hold.value + 0.05f * dropProgress
            scaleX = sc; scaleY = sc
        },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val fav = tab.favicon
            if (tab.incognito) {
                // Private tab: a small dark eye-off badge instead of the site icon.
                Box(Modifier.size(17.dp).clip(CircleShape).background(Color(0xFF3A3A3C)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.VisibilityOff, "Private tab", tint = Color.White, modifier = Modifier.size(11.dp))
                }
            } else if (fav != null && !tab.isBlank) {   // (a tab gone back to its Start Page keeps no old site icon)
                Image(fav.asImageBitmap(), null, Modifier.size(15.dp).clip(RoundedCornerShape(3.dp)))
            } else if (!tab.isBlank && tab.url.isNotBlank()) {
                // Restored and background tabs have no live icon yet: the cached one, or a monogram.
                SiteIcon(tab.url, Modifier.size(16.dp), corner = 4.dp, iconPadding = 1.dp)
            } else {
                Icon(Icons.Rounded.Language, null, tint = c.tertiaryLabel, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(6.dp))
            androidx.compose.material3.Text(
                highlighted(tab.title.ifBlank { if (tab.isBlank) I18n.tr("Start Page", LocalLang.current) else displayHost(tab.url) }, highlight, c.accent),
                style = AppTheme.type.caption.copy(fontWeight = FontWeight.Medium),
                color = c.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onMenu != null) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape)
                        .onGloballyPositioned { menuAnchor = it.boundsInRoot() }
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onMenu(menuAnchor) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.MoreVert, "Tab options", tint = c.secondaryLabel, modifier = Modifier.size(22.dp))
                }
            }
            // A pinned tab has no quick way to be closed: that is what pinning is for.
            if (!pinned) {
                Spacer(Modifier.width(2.dp))
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(c.fill)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Close tab", tint = c.secondaryLabel, modifier = Modifier.size(14.dp))
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.74f).clip(shape).background(c.background)
                .then(
                    when {
                        confirmHighlight -> Modifier.border(3.dp, c.accent, shape)
                        dropHighlight -> Modifier.border((1.5f + 1.5f * dropProgress).dp, c.accent.copy(alpha = 0.6f + 0.4f * dropProgress), shape)
                        hold.value > 0.02f -> Modifier.border((1f + 2f * hold.value).dp, c.accent.copy(alpha = 0.9f * hold.value), shape)
                        // While its page flies in or out, the ring is drawn on the flying picture instead (fading
                        // with it): the card's own ring under a picture that settles with a spring would blink.
                        selected && hidePicture -> Modifier
                        selected -> Modifier.border(2.5.dp, c.accent, shape)
                        else -> Modifier.border(0.5.dp, c.separator.copy(alpha = 0.4f), shape)
                    }
                )
                .onGloballyPositioned { thumbOrigin = it.positionInRoot(); onPicture?.invoke(it) }
                .then(
                    if (dimmed) Modifier.drawBehind {
                        // Empty slot left behind by the detached card: a dashed accent outline.
                        drawRoundRect(
                            color = c.accent.copy(alpha = 0.7f),
                            cornerRadius = CornerRadius(18.dp.toPx()),
                            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f))),
                        )
                    } else Modifier
                )
                // Tap selects · hold ~0.3s lifts the card to drag onto another (group) ·
                // quick horizontal flick closes · vertical lets the grid scroll. The gesture
                // lives here (not on the whole card) so it isn't swallowed by a child click,
                // which is why press-and-hold never used to detach.
                .pointerInput(tab.id, onGroupStart != null, onMenu != null, pinned) {
                    val touchSlop = viewConfiguration.touchSlop
                    val liftSlop = 20.dp.toPx()
                    val holdMs = 300L
                    val maxTapMs = viewConfiguration.longPressTimeoutMillis
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Where the card was when touched: if the grid scrolls under the finger, the card moves with it
                        // and the finger hardly moves on the card, so this is how a scroll is told from a tap.
                        val originAtDown = thumbOrigin
                        var travel = 0f
                        var extraPointer = false
                        var cancelled = false
                        var upAt = -1L
                        var ended = false
                        var phase = 0   // 0 tap · 1 lift/group · 2 swipe-close · 3 vertical scroll
                        try {
                        var dx = 0f
                        var dy = 0f
                        var decidedAt = down.uptimeMillis
                        var decidedPos = down.position
                        if (onGroupStart != null || onMenu != null) {
                            scope.launch { hold.snapTo(0f); hold.animateTo(1f, tween(holdMs.toInt(), easing = LinearEasing)) }
                            // Exactly holdMs of stillness = a hold. A real timer, so a perfectly still finger
                            // (no move events) still detaches right when the ring completes.
                            val decided = (
                                withTimeoutOrNull(holdMs) {
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        if (e.changes.any { it.id != down.id && it.pressed }) extraPointer = true
                                        val ch = e.changes.firstOrNull { it.id == down.id }
                                        if (ch == null) { cancelled = true; phase = 0; return@withTimeoutOrNull true }
                                        if (!ch.pressed) { upAt = ch.uptimeMillis; phase = 0; return@withTimeoutOrNull true }
                                        dx = ch.position.x - down.position.x
                                        dy = ch.position.y - down.position.y
                                        travel = maxOf(travel, abs(dx), abs(dy))
                                        if (abs(dx) > liftSlop || abs(dy) > liftSlop) {
                                            decidedAt = ch.uptimeMillis; decidedPos = ch.position
                                            phase = if (abs(dx) > abs(dy)) 2 else 3
                                            return@withTimeoutOrNull true
                                        }
                                    }
                                    @Suppress("UNREACHABLE_CODE")
                                    true
                                }
                            )
                            if (decided == null) phase = 1
                        } else {
                            while (true) {
                                val e = awaitPointerEvent()
                                if (e.changes.any { it.id != down.id && it.pressed }) extraPointer = true
                                val ch = e.changes.firstOrNull { it.id == down.id }
                                if (ch == null) { cancelled = true; phase = 0; break }
                                if (!ch.pressed) { upAt = ch.uptimeMillis; phase = 0; break }
                                dx = ch.position.x - down.position.x
                                dy = ch.position.y - down.position.y
                                travel = maxOf(travel, abs(dx), abs(dy))
                                if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                                    decidedAt = ch.uptimeMillis; decidedPos = ch.position
                                    phase = if (abs(dx) > abs(dy)) 2 else 3
                                    break
                                }
                            }
                        }
                        if (phase != 1) scope.launch { hold.animateTo(0f, tween(140)) }
                        when (phase) {
                            // Only a clean tap opens the tab: not after a scroll, a hold, a second finger or a cancel.
                            0 -> if (isCleanTap(travel, (thumbOrigin - originAtDown).getDistance(), touchSlop,
                                    if (upAt < 0) -1L else upAt - down.uptimeMillis, maxTapMs, extraPointer, cancelled)) onClick()
                            1 -> {
                                // Detach and follow the finger, in root coordinates.
                                haptic(HapticFeedbackType.LongPress)
                                scope.launch { hold.snapTo(0f) }
                                onGroupStart?.invoke(thumbOrigin + down.position)
                                var moved = 0f
                                var aborted = false
                                while (true) {
                                    val e = awaitPointerEvent()
                                    // A second finger ends the drag where it is: a drag is one finger's.
                                    if (e.changes.any { it.id != down.id && it.pressed }) { aborted = true; break }
                                    val ch = e.changes.firstOrNull { it.id == down.id }
                                    if (ch == null) { aborted = true; break }
                                    if (!ch.pressed) break
                                    // Read movement BEFORE consuming — a consumed change reports
                                    // zero, which previously froze the drag.
                                    val move = ch.positionChangeIgnoreConsumed()
                                    ch.consume()
                                    moved += abs(move.x) + abs(move.y)
                                    if (onGroupStart != null) onGroupDrag(move)
                                }
                                ended = true
                                if (onGroupStart != null) onGroupEnd()
                                // Hold and release without dragging = the tab's options menu.
                                if (!aborted && moved < liftSlop * 1.5f && onMenu != null) onMenu(menuAnchor)
                            }
                            2 -> {
                                var crossed = false
                                val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                                // A quick flick may be over after one more event: keep what we already saw.
                                tracker.addPosition(down.uptimeMillis, down.position)
                                tracker.addPosition(decidedAt, decidedPos)
                                scope.launch { offsetX.snapTo(cardOffset(dx, pinned)) }
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                    // The card moves under the finger, so its local position hardly changes: the speed
                                    // is measured from the finger's travel instead.
                                    if (!ch.pressed) { dx += ch.positionChangeIgnoreConsumed().x; tracker.addPosition(ch.uptimeMillis, Offset(down.position.x + dx, down.position.y)); ch.consume(); break }
                                    val move = ch.positionChangeIgnoreConsumed().x
                                    ch.consume()
                                    dx += move
                                    tracker.addPosition(ch.uptimeMillis, Offset(down.position.x + dx, down.position.y))
                                    scope.launch { offsetX.snapTo(cardOffset(dx, pinned)) }
                                    val past = !pinned && abs(dx) > dismissPx
                                    if (past != crossed) { crossed = past; haptic(HapticFeedbackType.TextHandleMove) }
                                }
                                val vx = tracker.calculateVelocity().x
                                if (closesCard(dx, vx, dismissPx, pinned)) {
                                    val target = if (dx + vx * 0.14f > 0) size.width * THROW_DISTANCE else -size.width * THROW_DISTANCE
                                    // a harder throw leaves faster
                                    val ms = throwMillis(vx)
                                    // "finally": once thrown it closes, even if another touch interrupts the animation.
                                    scope.launch { try { offsetX.animateTo(target, tween(ms)) } finally { onClose() } }
                                } else {
                                    // A pinned card only moved a sixth of the drag: it springs back with that share of the speed.
                                    scope.launch { offsetX.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 500f), initialVelocity = cardOffset(vx, pinned)) }
                                }
                            }
                            else -> { /* vertical: do nothing, the grid scrolls */ }
                        }
                        } finally {
                            // However the gesture ends (even cancelled), the hold ring must go back to rest, and a drag
                            // that was cut off (the card scrolled away, the view closed) still ends.
                            scope.launch { hold.animateTo(0f, tween(140)) }
                            if (phase == 1 && !ended && onGroupStart != null) onGroupEnd()
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val thumb = if (tab.isBlank) com.example.liquidsurf.web.TabPreviews.startShot else tab.thumbnail
            val locked = tab.incognito && com.example.liquidsurf.data.LocalStore.current.settings.lockPrivate && !com.example.liquidsurf.web.PrivateLock.unlocked
            when {
                locked -> Icon(Icons.Rounded.Lock, "Locked", tint = c.tertiaryLabel, modifier = Modifier.size(40.dp))
                thumb != null -> Image(remember(thumb) { thumb.asImageBitmap() }, null, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (hidePicture) 0f else if (dimmed) 0.35f else 1f }, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                tab.isBlank -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Public, null, tint = c.tertiaryLabel, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Start Page", style = AppTheme.type.footnote, color = c.tertiaryLabel)
                }
                else -> Column(Modifier.fillMaxSize().background(if (c.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    SiteIcon(tab.url, Modifier.size(46.dp), corner = 12.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(displayHost(tab.url), style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp))
                }
            }
            if (pinned) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(8.dp).size(28.dp).clip(CircleShape).background(c.accent),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.PushPin, "Pinned", tint = Color.White, modifier = Modifier.size(16.dp)) }
            }
            // Swipe-to-close: the card reddens and shows a close mark as you approach the threshold.
            val closeP = (abs(offsetX.value) / dismissPx).coerceIn(0f, 1f)
            if (!pinned && closeP > 0.05f) {
                Box(Modifier.fillMaxSize().background(Color(0xFFFF453A).copy(alpha = 0.30f * closeP)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(44.dp).graphicsLayer { alpha = closeP; scaleX = 0.6f + 0.5f * closeP; scaleY = 0.6f + 0.5f * closeP })
                }
            }
            // Drop target: a ring fills while the dwell timer runs, before "release to group" confirms.
            if (dropProgress > 0.01f) {
                Canvas(Modifier.size(52.dp)) {
                    drawCircle(Color.Black.copy(alpha = 0.25f))
                    drawArc(
                        color = c.accent, startAngle = -90f, sweepAngle = 360f * dropProgress, useCenter = false,
                        topLeft = Offset(5.dp.toPx(), 5.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width - 10.dp.toPx(), size.height - 10.dp.toPx()),
                        style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}


/** Group actions: shared by the group card's ⋮, press-and-hold, and the group page's ⋮. */
@Composable
private fun ColumnScope.GroupMenuContent(model: BrowserModel, group: TabGroup, dismiss: () -> Unit, onDone: () -> Unit, onRename: () -> Unit) {
    val shareContext = androidx.compose.ui.platform.LocalContext.current
    SwitcherMenuRow("Share Links", Icons.Rounded.IosShare, true) {
        dismiss()
        val text = tabLinks(model.tabsInGroup(group.id))
        if (text.isNotEmpty()) shareContext.startActivity(android.content.Intent.createChooser(
            android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), "Share",
        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    val c = AppTheme.colors
    val library = com.example.liquidsurf.data.LocalStore.current.library
    var colorsOpen by remember { mutableStateOf(false) }

    SwitcherMenuRow(if (group.pinned) "Unpin Group" else "Pin Group", Icons.Rounded.PushPin) { dismiss(); model.togglePinGroup(group.id) }
    SwitcherMenuRow("Rename Group", Icons.Rounded.Edit) { dismiss(); onRename() }
    SwitcherMenuRow(if (colorsOpen) "Hide Colors" else "Change Color", Icons.Rounded.Palette) { colorsOpen = !colorsOpen }
    if (colorsOpen) {
        // All colours fit the menu; tap one, or slide a finger along the row.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                .pointerInput(group.id) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val i = (change.position.x / size.width * GroupColors.size).toInt().coerceIn(0, GroupColors.lastIndex)
                        model.setGroupColor(group.id, i)
                    }
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            GroupColors.forEachIndexed { i, col ->
                val selected = i == ((group.colorIndex % GroupColors.size) + GroupColors.size) % GroupColors.size
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(col)
                        .then(if (selected) Modifier.border(2.5.dp, c.label, CircleShape) else Modifier)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { model.setGroupColor(group.id, i) },
                )
            }
        }
    }
    SwitcherMenuDivider()
    SwitcherMenuRow("New Tab in Group", Icons.Rounded.Add) {
        dismiss()
        val t = model.newTab(select = true)
        model.addToGroup(t, group.id)
        onDone()
    }
    SwitcherMenuRow("Bookmark All Tabs", Icons.Rounded.BookmarkBorder) {
        dismiss()
        model.tabsInGroup(group.id).forEach { if (it.url.isNotBlank() && !library.isBookmarked(it.url)) library.toggleBookmark(it.url, it.title) }
    }
    SwitcherMenuDivider()
    SwitcherMenuRow("Ungroup", Icons.Rounded.FolderOff) { dismiss(); model.ungroup(group.id) }
    SwitcherMenuRow("Close Group", Icons.Rounded.Close, danger = true) {
        dismiss()
        Confirm.ask("Close Group?", "The group and all its tabs close, on your other devices too.", "Close") { model.closeGroup(group.id) }
    }
}

@Composable
private fun RenameGroupDialog(group: TabGroup, backdrop: GlassBackdrop, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    var text by remember { mutableStateOf(group.name) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(
        Modifier.fillMaxSize().zIndex(25f)
            .background(Color.Black.copy(alpha = if (c.isDark) 0.35f else 0.22f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 28.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .liquidGlass(backdrop, com.example.liquidsurf.ui.theme.menuGlass(c.isDark), corner = 28.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp),
        ) {
            Text("Rename Group", style = AppTheme.type.headline, color = c.label)
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (c.isDark) Color.White.copy(0.10f) else Color.Black.copy(0.06f))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                BasicTextField(
                    value = text, onValueChange = { text = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = AppTheme.type.callout.copy(color = c.label), cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { model_rename(group, text); onDismiss() }),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(44.dp).clip(CircleShape)
                        .background(if (c.isDark) Color.White.copy(0.10f) else Color.Black.copy(0.07f))
                        .bounceClick(pressedScale = 0.95f, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) { Text("Cancel", style = AppTheme.type.headline, color = c.label) }
                Box(
                    Modifier.weight(1f).height(44.dp).clip(CircleShape).background(c.accent)
                        .bounceClick(pressedScale = 0.95f) { model_rename(group, text); onDismiss() },
                    contentAlignment = Alignment.Center,
                ) { Text("Save", style = AppTheme.type.headline, color = Color.White) }
            }
        }
    }
}

private fun model_rename(group: TabGroup, name: String) { group.name = name.ifBlank { "Group" } }

/** A menu request: where to anchor it and what to show. */
private class SwitcherMenu(val anchor: Rect, val content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit)

@Composable
private fun SwitcherMenuCard(menu: SwitcherMenu, backdrop: GlassBackdrop, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val density = LocalDensity.current
    val edge = with(density) { 12.dp.roundToPx() }
    val gap = with(density) { 6.dp.roundToPx() }
    val topInset = androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(density)
    val bottomInset = androidx.compose.foundation.layout.WindowInsets.navigationBars.getBottom(density)
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.74f, stiffness = 500f), label = "tabMenu")
    Box(
        Modifier.fillMaxSize()
            .background(if (c.isDark) Color.Black.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.05f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
    ) {
        Column(
            Modifier
                .layout { measurable, constraints ->
                    val minY = topInset + edge
                    val maxBottom = constraints.maxHeight - bottomInset - edge
                    // Never taller than the safe area; the card scrolls inside if it has to.
                    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = (maxBottom - minY).coerceAtLeast(0)))
                    val a = menu.anchor
                    val x = (a.right.toInt() - p.width).coerceIn(edge, (constraints.maxWidth - p.width - edge).coerceAtLeast(edge))
                    val below = a.bottom.toInt() + gap
                    val above = a.top.toInt() - gap - p.height
                    val y = when {
                        below + p.height <= maxBottom -> below
                        above >= minY -> above
                        else -> (maxBottom - p.height).coerceAtLeast(minY)
                    }
                    layout(constraints.maxWidth, constraints.maxHeight) { p.place(x, y) }
                }
                .graphicsLayer {
                    alpha = appear
                    val sc = 0.85f + 0.15f * appear
                    scaleX = sc; scaleY = sc
                    transformOrigin = TransformOrigin(1f, 0f)
                }
                .width(252.dp)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(22.dp))
                .liquidGlass(backdrop, com.example.liquidsurf.ui.theme.menuGlass(c.isDark), corner = 22.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
        ) { menu.content(this, onDismiss) }
    }
}

@Composable
private fun SwitcherMenuRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean = true,
    danger: Boolean = false,
    indent: Boolean = false,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val tint = when { !enabled -> c.tertiaryLabel; danger -> Color(0xFFFF453A); else -> c.label }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick)
            .padding(start = if (indent) 30.dp else 16.dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AppTheme.type.callout, color = tint, modifier = Modifier.weight(1f))
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SwitcherMenuDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), thickness = 0.5.dp, color = AppTheme.colors.separator.copy(alpha = 0.5f))
}

/** Chrome-style tab actions, shared by the ⋮ button and press-and-hold. */
@Composable
private fun ColumnScope.TabMenuContent(model: BrowserModel, tab: BrowserTab, dismiss: () -> Unit, onDone: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val library = com.example.liquidsurf.data.LocalStore.current.library
    val sync = LocalSync.current
    var groupsOpen by remember { mutableStateOf(false) }
    val hasPage = tab.url.isNotBlank()

    SwitcherMenuRow(if (tab.pinned) "Unpin Tab" else "Pin Tab", Icons.Rounded.PushPin) { dismiss(); model.togglePin(tab) }
    SwitcherMenuRow("Duplicate Tab", Icons.Rounded.ContentCopy) { dismiss(); model.duplicateTab(tab) }
    SwitcherMenuRow("Reload", Icons.Rounded.Refresh, hasPage) { dismiss(); tab.webView.reload() }
    SwitcherMenuDivider()
    val bookmarked = hasPage && library.isBookmarked(tab.url)
    SwitcherMenuRow(if (bookmarked) "Remove Bookmark" else "Bookmark Tab", if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, hasPage) {
        dismiss(); library.toggleBookmark(tab.url, tab.title)
    }
    SwitcherMenuRow("Copy Link", Icons.Rounded.ContentCopy, hasPage) {
        dismiss()
        val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cb.setPrimaryClip(android.content.ClipData.newPlainText("url", com.example.liquidsurf.web.LinkCleaner.cleanIfEnabled(tab.url)))
    }
    SwitcherMenuRow("Share…", Icons.Rounded.IosShare, hasPage) {
        dismiss()
        val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, com.example.liquidsurf.web.LinkCleaner.cleanIfEnabled(tab.url)) }
        context.startActivity(android.content.Intent.createChooser(i, "Share").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    SwitcherMenuRow("Send to My Devices", Icons.Rounded.Devices, hasPage && !tab.incognito) { dismiss(); sync?.sendPage(tab.url, tab.title) }
    SwitcherMenuDivider()
    if (tab.groupId != null) {
        SwitcherMenuRow("Remove from Group", Icons.Rounded.FolderOff) { dismiss(); model.removeFromGroup(tab) }
    }
    SwitcherMenuRow(if (groupsOpen) "Hide Groups" else "Move to Group…", Icons.Rounded.Folder) { groupsOpen = !groupsOpen }
    if (groupsOpen) {
        model.groups.filter { it.id != tab.groupId }.forEach { g ->
            SwitcherMenuRow(g.name, Icons.Rounded.Folder, indent = true) { dismiss(); model.addToGroup(tab, g.id) }
        }
        SwitcherMenuRow("New Group", Icons.Rounded.CreateNewFolder, indent = true) { dismiss(); model.newGroupWith(tab) }
    }
    SwitcherMenuDivider()
    SwitcherMenuRow("Close Other Tabs", Icons.Rounded.Close, model.tabs.size > 1, danger = true) {
        dismiss()
        Confirm.ask("Close Other Tabs?", "Every tab but this one closes. They can be reopened from Recently Closed Tabs.", "Close") { model.closeOthers(tab) }
    }
    SwitcherMenuRow("Close Tab", Icons.Rounded.Close, danger = true) { dismiss(); model.closeTab(tab) }
}

/** Haptics that respect the "Haptic Feedback" setting. */
@Composable
internal fun rememberHaptics(): (HapticFeedbackType) -> Unit {
    val real = LocalHapticFeedback.current
    val settings = com.example.liquidsurf.data.LocalStore.current.settings
    return { t -> if (settings.hapticFeedback) real.performHapticFeedback(t) }
}


/** Three icon segments in one liquid-glass capsule; the accent highlight glides to the chosen one. */
@Composable
private fun FilterPill(selected: Int, backdrop: GlassBackdrop, privateCount: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val c = AppTheme.colors
    val segW = 58.dp
    val segH = 42.dp
    val x by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.78f, stiffness = 520f), label = "filterX")
    val icons = listOf(Icons.Rounded.GridView, Icons.Rounded.VisibilityOff, Icons.Rounded.Folder)
    val labels = listOf("All tabs", "Private tabs", "Tab groups")
    Box(
        modifier
            .graphicsLayer {
                shadowElevation = 20.dp.toPx(); shape = CircleShape; clip = false
                ambientShadowColor = Color.Black.copy(alpha = 0.25f); spotShadowColor = Color.Black.copy(alpha = 0.3f)
            }
            .clip(CircleShape)
            .liquidGlass(backdrop, chromeGlass(c.isDark))
            .padding(5.dp),
    ) {
        // The sliding highlight.
        Box(
            Modifier.size(segW, segH)
                .graphicsLayer { translationX = x * segW.toPx() }
                .clip(CircleShape)
                .background(c.accent.copy(alpha = if (c.isDark) 0.30f else 0.20f)),
        )
        Row {
            icons.forEachIndexed { i, icon ->
                Box(
                    Modifier.size(segW, segH).clip(CircleShape).bounceClick(pressedScale = 0.9f) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, labels[i], tint = if (selected == i) c.accent else c.secondaryLabel, modifier = Modifier.size(22.dp))
                    // A small dot on the private segment while any private tab is open.
                    if (i == 1 && privateCount > 0) {
                        Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 13.dp).size(7.dp).clip(CircleShape).background(c.accent))
                    }
                }
            }
        }
    }
}

/** The addresses of these tabs, one per line (private tabs and the Start Page are skipped). */
private fun tabLinks(tabs: List<com.example.liquidsurf.web.BrowserTab>): String =
    tabs.filter { !it.incognito && it.url.isNotBlank() }
        .joinToString("\n") { com.example.liquidsurf.web.LinkCleaner.cleanIfEnabled(it.url) }

/** Covers a card while selecting: a tap picks it, and picked cards get a ring and a tick. */
@Composable
private fun PickOverlay(picked: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val c = AppTheme.colors
    Box(
        modifier.clip(RoundedCornerShape(18.dp))
            .background(if (picked) c.accent.copy(alpha = 0.18f) else Color.Transparent)
            .border(if (picked) 3.dp else 0.dp, if (picked) c.accent else Color.Transparent, RoundedCornerShape(18.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onToggle),
    ) {
        Box(
            Modifier.align(Alignment.BottomEnd).padding(10.dp).size(28.dp).clip(CircleShape)
                .background(if (picked) c.accent else Color.Black.copy(alpha = 0.35f))
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (picked) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun SelectionBar(
    backdrop: GlassBackdrop,
    count: Int,
    allPinned: Boolean,
    modifier: Modifier,
    onAll: () -> Unit,
    onDone: () -> Unit,
    onGroup: () -> Unit,
    onBookmark: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onPin: () -> Unit,
    onClose: () -> Unit,
) {
    val c = AppTheme.colors
    Column(
        modifier.navigationBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp).fillMaxWidth()
            .clip(RoundedCornerShape(26.dp)).liquidGlass(backdrop, chromeGlass(c.isDark), corner = 26.dp)
            .background(c.background.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Select All", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAll).padding(horizontal = 8.dp, vertical = 6.dp))
            Spacer(Modifier.weight(1f))
            Text("$count", style = AppTheme.type.headline, color = c.label)
            Spacer(Modifier.weight(1f))
            Text("Done", style = AppTheme.type.headline, color = c.accent,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onDone).padding(horizontal = 8.dp, vertical = 6.dp))
        }
        Row(Modifier.fillMaxWidth()) {
            val on = count > 0
            SelectionAction("Group", Icons.Rounded.CreateNewFolder, on, Modifier.weight(1f), onClick = onGroup)
            SelectionAction("Bookmark", Icons.Rounded.BookmarkBorder, on, Modifier.weight(1f), onClick = onBookmark)
            SelectionAction("Copy", Icons.Rounded.ContentCopy, on, Modifier.weight(1f), onClick = onCopy)
            SelectionAction("Share", Icons.Rounded.IosShare, on, Modifier.weight(1f), onClick = onShare)
            SelectionAction(if (allPinned) "Unpin" else "Pin", Icons.Rounded.PushPin, on, Modifier.weight(1f), onClick = onPin)
            SelectionAction("Close", Icons.Rounded.Close, on, Modifier.weight(1f), tint = Color(0xFFFF453A), onClick = onClose)
        }
    }
}

@Composable
private fun SelectionAction(
    label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, modifier: Modifier,
    tint: Color? = null, onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val color = if (!enabled) c.tertiaryLabel else tint ?: c.label
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled, onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = AppTheme.type.caption, color = color, maxLines = 1)
    }
}

/** The indexes of the tabs ([title] to [address]) whose title or address contains [query] (case ignored); all for a blank query. */
internal fun matchTabs(tabs: List<Pair<String, String>>, query: String): List<Int> {
    val q = query.trim()
    if (q.isEmpty()) return tabs.indices.toList()
    return tabs.indices.filter { tabs[it].first.contains(q, true) || tabs[it].second.contains(q, true) }
}

/** Where [query] occurs in [text] (case ignored), for highlighting. */
internal fun matchRanges(text: String, query: String): List<IntRange> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    val out = ArrayList<IntRange>()
    var from = 0
    while (true) {
        val i = text.indexOf(q, from, ignoreCase = true)
        if (i < 0) break
        out.add(i until i + q.length); from = i + q.length
    }
    return out
}

/** [text] with every match of [query] on an accent background. */
internal fun highlighted(text: String, query: String, accent: Color): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        matchRanges(text, query).forEach { r ->
            addStyle(androidx.compose.ui.text.SpanStyle(background = accent.copy(alpha = 0.30f), color = Color.Unspecified), r.first, r.last + 1)
        }
    }

/** A site's section in Group by Site: its icon, name and number of tabs, and Close All (asks first, then Undo). */
@Composable
private fun SiteSectionHeader(site: String, tabs: List<BrowserTab>, modifier: Modifier = Modifier, onCloseAll: () -> Unit) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    Row(modifier.fillMaxWidth().padding(start = 4.dp, end = 2.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val first = tabs.firstOrNull()
        if (site.isNotEmpty() && first != null) SiteIcon(first.url, Modifier.size(22.dp), corner = 6.dp, iconPadding = 2.dp)
        else Icon(Icons.Rounded.Public, null, tint = c.secondaryLabel, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.Text(site.ifEmpty { I18n.tr("Start Page", lang) }, style = AppTheme.type.headline, color = c.label,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        androidx.compose.material3.Text(" · " + I18n.tabs(tabs.size, lang), style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1)
        Spacer(Modifier.weight(1f))
        Box(Modifier.clip(CircleShape).clickable(onClick = onCloseAll).padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text("Close All", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFFFF453A))
        }
    }
}
