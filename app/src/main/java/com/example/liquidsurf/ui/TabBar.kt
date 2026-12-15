package com.example.liquidsurf.ui

import androidx.compose.animation.animateContentSize

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.TabGroup
import com.example.liquidsurf.web.displayHost
import kotlinx.coroutines.launch

/** What the tab bar shows, in order: tabs, groups (one chip, opened to show their tabs when tapped), then ＋. */
sealed interface BarItem<out T, out G> {
    data class Tab<T>(val tab: T, val inGroup: Long? = null) : BarItem<T, Nothing>
    data class Group<G>(val group: G, val id: Long, val open: Boolean) : BarItem<Nothing, G>
    data object New : BarItem<Nothing, Nothing>
}

/**
 * The tab bar's items from the shared order [slots]: a group is one chip, followed by its tabs while it is [open]
 * (a set of group ids); ＋ at the end.
 */
fun <T, G> barItems(slots: List<TabSlot<T, G>>, groupId: (G) -> Long, members: (G) -> List<T>, open: Set<Long>): List<BarItem<T, G>> {
    val out = ArrayList<BarItem<T, G>>()
    for (s in slots) when (s) {
        is TabSlot.One -> out += BarItem.Tab(s.tab)
        is TabSlot.Many -> {
            val id = groupId(s.group)
            val isOpen = id in open
            out += BarItem.Group(s.group, id, isOpen)
            if (isOpen) members(s.group).forEach { out += BarItem.Tab(it, id) }
        }
    }
    out += BarItem.New
    return out
}

private const val CHIP_W = 148
private const val CHIP_H = 34
private const val GAP = 6

/**
 * The optional tab bar (Customize Toolbar → Tab Bar), a row inside the bar: tap a tab to switch, ✕ to close (with the
 * usual Undo), hold and drag to move it (the tab view shows the same order), ＋ for a new tab. It scrolls sideways with
 * momentum, its ends fade while there is more, and the tab in front is kept in view. Its outer ends take the bar's
 * corners on the side where the row is the bar's edge, so the bar keeps one smooth outline.
 */
@Composable
internal fun TabBarRow(
    model: BrowserModel,
    front: BrowserTab,
    plan: BarPlan,
    /** The bar's corner and the gap between its edge and the tabs: the outer ends' radius follows them. */
    corner: Dp,
    pad: Dp,
    closeAll: Boolean,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val density = LocalDensity.current
    val haptic = rememberHaptics()
    val state = rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Only the tabs of the mode you are in (private or not).
    val mode = front.incognito
    // Which groups are expanded: each group's own saved choice (tapping its chip toggles it). A group being dragged
    // travels collapsed. The tab in front may be inside a collapsed group: its chip is then marked instead.
    var travelling by remember { mutableStateOf<Long?>(null) }
    val frontGroup = front.groupId
    val openNow = model.groups.filter { it.barOpen && it.id != travelling }.map { it.id }.toSet()
    // Start Page tabs aren't chips: ＋ stands for them (and lights up while one is in front).
    val modeTabs = model.tabs.filter { it.incognito == mode && !it.isBlank }
    val slots = tabSlots(modeTabs, { it.groupId }, { id -> model.groups.firstOrNull { it.id == id } }, { it.pinned }, { it.pinned })
    val items = barItems(slots, { it.id }, { g -> modeTabs.filter { it.groupId == g.id } }, openNow)
    val itemsNow by rememberUpdatedState(items)
    val slotsNow by rememberUpdatedState(slots)

    // Drag to reorder: which chip, and where the finger is along the row (px from the row's start).
    var dragKey by remember { mutableStateOf<Any?>(null) }
    // When a drag last ended: the finger lifting at its end must not count as a tap on a tab.
    val dragEndedAt = remember { longArrayOf(0L) }
    var fingerX by remember { mutableFloatStateOf(0f) }
    var rowWidth by remember { mutableFloatStateOf(0f) }
    var target by remember { mutableStateOf<Int?>(null) }
    var moved by remember { mutableStateOf(false) }
    // A tab held over a collapsed group's chip joins it when let go (the chip bumps).
    var joinGroup by remember { mutableStateOf<Long?>(null) }
    val bump = remember { androidx.compose.animation.core.Animatable(1f) }
    var bumpId by remember { mutableStateOf<Long?>(null) }

    fun keyOf(i: BarItem<BrowserTab, TabGroup>): Any = when (i) {
        is BarItem.Tab -> i.tab.id
        is BarItem.Group -> "g${i.id}"
        BarItem.New -> "new"
    }
    // The places a dragged chip can go: the top-level chips (a group moves as one), or the tabs of its own group.
    fun places(key: Any): Pair<List<Any>, Long?> {
        val list = itemsNow
        val dragged = list.firstOrNull { keyOf(it) == key }
        val group = (dragged as? BarItem.Tab)?.inGroup
        val keys = if (group != null) list.filter { it is BarItem.Tab && it.inGroup == group }.map { keyOf(it) }
        else list.filter { (it is BarItem.Tab && it.inGroup == null) || it is BarItem.Group }.map { keyOf(it) }
        return keys to group
    }
    fun computeTarget() {
        val key = dragKey ?: return
        // A loose tab over the middle of a collapsed group's chip: it would join that group (no reordering then).
        val draggedItem = itemsNow.firstOrNull { keyOf(it) == key }
        joinGroup = if (draggedItem is BarItem.Tab && draggedItem.inGroup == null) {
            state.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                val g = itemsNow.firstOrNull { keyOf(it) == info.key } as? BarItem.Group
                g != null && !g.open && fingerX in (info.offset + info.size * 0.2f)..(info.offset + info.size * 0.8f)
            }?.let { info -> (itemsNow.first { keyOf(it) == info.key } as BarItem.Group).id }
        } else null
        if (joinGroup != null) { target = null; return }
        val (keys, group) = places(key)
        val from = keys.indexOf(key)
        if (from < 0) { target = null; return }
        val info = state.layoutInfo.visibleItemsInfo.associateBy { it.key }
        val rects = keys.map { k -> info[k]?.let { Rect(it.offset.toFloat(), 0f, (it.offset + it.size).toFloat(), 1f) } }
        val pinned = keys.map { k ->
            when (val it = itemsNow.firstOrNull { i -> keyOf(i) == k }) {
                is BarItem.Tab -> it.tab.pinned
                is BarItem.Group -> it.group.pinned
                else -> false
            }
        }
        val section = if (group != null) keys.indices else reorderSection(pinned, from)
        target = reorderIndex(Offset(fingerX, 0.5f), rects, from, section, groups = false)
    }
    // The move itself, once the finger has been over a new place a moment; the others slide aside.
    LaunchedEffect(target) {
        val to = target ?: return@LaunchedEffect
        kotlinx.coroutines.delay(90)
        val key = dragKey ?: return@LaunchedEffect
        val (keys, group) = places(key)
        val from = keys.indexOf(key)
        if (from < 0 || to !in keys.indices) return@LaunchedEffect
        if (group != null) {
            val members = modeTabs.filter { it.groupId == group }
            model.arrange(reorderedWithin(model.tabs.toList(), moved(members, from, to)) { it.groupId == group && it.incognito == mode }, save = false)
        } else {
            val top = slotsNow
            val entries = top.map { s -> if (s is TabSlot.One) listOf(s.tab) else modeTabs.filter { it.groupId == (s as TabSlot.Many).group.id } }
            val order = movedEntries(entries, from, to)
            model.arrange(reorderedWithin(model.tabs.toList(), order) { it.incognito == mode }, save = false)
        }
        moved = true
        haptic(HapticFeedbackType.TextHandleMove)
        target = null
        withFrameNanos { }; withFrameNanos { }
        computeTarget()
    }
    // Near either faded end the row scrolls by itself, so a tab can travel the whole row.
    LaunchedEffect(dragKey) {
        if (dragKey == null) return@LaunchedEffect
        val edge = with(density) { 44.dp.toPx() }
        val step = with(density) { 9.dp.toPx() }
        while (true) {
            val speed = edgeScrollSpeed(fingerX, 0f, rowWidth, edge)
            if (speed != 0f) { state.scrollBy(speed * step); computeTarget() }
            withFrameNanos { }
        }
    }
    // The tab in front is kept in view (after a switch, a swipe on the address bar, a new tab).
    LaunchedEffect(front.id, items.size) {
        // The tab in front, or the chip of the collapsed group it is in.
        val i = items.indexOfFirst { it is BarItem.Tab && it.tab === front }.takeIf { it >= 0 }
            ?: items.indexOfFirst { it is BarItem.Group && it.id == frontGroup }
        if (i < 0 || dragKey != null) return@LaunchedEffect
        val seen = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }
        val vpEnd = state.layoutInfo.viewportEndOffset
        // Just far enough that the chip sits whole at the strip's edge: no sliver of the chip before it (which,
        // its text faded by the edge fade, looked like an empty slot). The fade itself says there is more.
        when {
            seen == null -> state.animateScrollToItem(i)
            seen.offset < 0 -> state.animateScrollBy(seen.offset.toFloat())
            seen.offset + seen.size > vpEnd -> state.animateScrollBy((seen.offset + seen.size - vpEnd).toFloat())
        }
    }

    val outer = with(density) { tabOuterRadius(corner.toPx(), pad.toPx(), CHIP_H.dp.toPx(), plan.docked).toDp() }
    val inner = if (plan.docked) 8.dp else 10.dp
    // The rounded window the tabs slide under: shaped like the bar's edge it sits on.
    val window = RoundedCornerShape(
        topStart = if (plan.tabsOuterTop) outer else inner, topEnd = if (plan.tabsOuterTop) outer else inner,
        bottomEnd = if (plan.tabsOuterBottom) outer else inner, bottomStart = if (plan.tabsOuterBottom) outer else inner,
    )
    LazyRow(
        state = state,
        userScrollEnabled = dragKey == null,
        // It comes to rest with a whole chip at its left edge, never a sliver of one (an "empty slot").
        flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state, androidx.compose.foundation.gestures.snapping.SnapPosition.Start),
        modifier = modifier.fillMaxWidth().height(CHIP_H.dp).clip(window).edgeFade(state, 22.dp)
            .onGloballyPositioned { rowWidth = it.size.width.toFloat() },
        horizontalArrangement = Arrangement.spacedBy(GAP.dp),
        contentPadding = PaddingValues(0.dp),
    ) {
        items(items, key = { keyOf(it) }) { item ->
            val index = items.indexOf(item)
            val cc = with(density) {
                chipCorners(index, items.size, plan.tabsOuterTop, plan.tabsOuterBottom, outer.toPx(), inner.toPx())
            }
            val shape = with(density) { RoundedCornerShape(cc.topStart.toDp(), cc.topEnd.toDp(), cc.bottomEnd.toDp(), cc.bottomStart.toDp()) }
            val key = keyOf(item)
            val dragging = dragKey == key
            val lift by animateFloatAsState(if (dragging) 1.06f else 1f, Motion.quick(), label = "chipLift")
            Box(
                // Chips appear and go with a fade while the others slide to make room (a group expanding or collapsing,
                // a tab joining or leaving).
                (if (dragging) Modifier else Modifier.animateItem(
                    fadeInSpec = androidx.compose.animation.core.tween(200),
                    placementSpec = androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 420f),
                    fadeOutSpec = androidx.compose.animation.core.tween(150),
                ))
                    .zIndex(if (dragging) 3f else 0f)
                    .graphicsLayer {
                        if (dragging) {
                            val now = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
                            if (now != null) translationX = fingerX - (now.offset + now.size / 2f)
                        }
                        scaleX = lift; scaleY = lift
                        shadowElevation = if (dragging) 10.dp.toPx() else 0f
                        this.shape = shape; clip = false
                    }
                    .then(
                        if (item is BarItem.New) Modifier else Modifier.pointerInput(key) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { at ->
                                    val now = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
                                    // A group's chip moves as one: collapsed while it travels (its saved choice is kept).
                                    if (item is BarItem.Group) travelling = item.id
                                    dragKey = key; moved = false
                                    fingerX = (now?.offset ?: 0) + at.x
                                    haptic(HapticFeedbackType.LongPress)
                                },
                                onDrag = { change, amount -> change.consume(); fingerX += amount.x; computeTarget() },
                                onDragEnd = {
                                    dragEndedAt[0] = SystemClockNow()
                                    val join = joinGroup
                                    val tab = (item as? BarItem.Tab)?.tab
                                    if (join != null && tab != null) {
                                        // Into the collapsed group: its count goes up and its chip bumps.
                                        model.addToGroup(tab, join)
                                        haptic(HapticFeedbackType.LongPress)
                                        bumpId = join
                                        scope.launch { bump.snapTo(1.12f); bump.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 420f)) }
                                    } else if (moved) { model.saveOrder(); haptic(HapticFeedbackType.LongPress) }
                                    dragKey = null; target = null; moved = false; joinGroup = null; travelling = null
                                },
                                onDragCancel = {
                                    dragEndedAt[0] = SystemClockNow()
                                    if (moved) model.saveOrder()
                                    dragKey = null; target = null; moved = false; joinGroup = null; travelling = null
                                },
                            )
                        },
                    ),
            ) {
                when (item) {
                    is BarItem.Tab -> TabChip(
                        tab = item.tab, current = item.tab === front, closable = closeAll || item.tab === front,
                        groupColor = item.inGroup?.let { id -> model.groups.firstOrNull { it.id == id }?.let { groupColor(it.colorIndex) } },
                        shape = shape,
                        // Never after a hold or a drag: lifting the finger then is not a tap on the tab.
                        onClick = { if (dragKey == null && SystemClockNow() - dragEndedAt[0] > 250 && item.tab !== front) model.selectTab(item.tab) },
                        onClose = { model.closeTab(item.tab) },
                    )
                    is BarItem.Group -> GroupChip(
                        item.group, model.tabsInGroup(item.id).count { it.incognito == mode && !it.isBlank }, item.open, shape,
                        active = groupChipActive(frontGroup, item.id, item.open),
                        target = joinGroup == item.id,
                        scale = if (bumpId == item.id) bump.value else 1f,
                    ) {
                        // Expand or collapse: never a switch of tab or a reload (and not right after a drag).
                        if (dragKey == null && SystemClockNow() - dragEndedAt[0] > 250) model.setGroupBarOpen(item.id, !item.open)
                    }
                    BarItem.New -> Box(
                        Modifier.size(CHIP_H.dp + 6.dp, CHIP_H.dp).clip(shape)
                            .background(if (front.isBlank) c.accent else c.accent.copy(alpha = if (c.isDark) 0.22f else 0.14f))
                            .clickable(onClick = onNewTab),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Add, "New Tab", tint = if (front.isBlank) Color.White else c.accent, modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}

@Composable
private fun TabChip(
    tab: BrowserTab, current: Boolean, closable: Boolean, groupColor: Color?, shape: RoundedCornerShape,
    onClick: () -> Unit, onClose: () -> Unit,
) {
    val c = AppTheme.colors
    val fill by animateColorAsState(
        if (current) c.accent.copy(alpha = if (c.isDark) 0.26f else 0.16f)
        else if (c.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f),
        Motion.quick(), label = "chipFill",
    )
    val edge by animateColorAsState(if (current) c.accent.copy(alpha = 0.8f) else Color.Transparent, Motion.quick(), label = "chipEdge")
    Row(
        Modifier.width(CHIP_W.dp).height(CHIP_H.dp).clip(shape).background(fill).border(1.dp, edge, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(start = 10.dp, end = if (closable) 2.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (groupColor != null) { Box(Modifier.size(width = 3.dp, height = 16.dp).clip(CircleShape).background(groupColor)); Spacer(Modifier.width(6.dp)) }
        if (tab.incognito) Icon(Icons.Rounded.VisibilityOff, null, tint = c.secondaryLabel, modifier = Modifier.size(15.dp))
        else if (tab.isBlank) Icon(androidx.compose.material.icons.Icons.Rounded.Add, null, tint = c.secondaryLabel, modifier = Modifier.size(15.dp))
        else SiteIcon(tab.url, Modifier.size(16.dp), corner = 4.dp, iconPadding = 0.dp)
        Spacer(Modifier.width(7.dp))
        androidx.compose.material3.Text(
            tabLabel(tab, LocalLang.current), style = AppTheme.type.footnote.copy(fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium),
            color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (closable) Box(
            Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Close, "Close Tab", tint = c.secondaryLabel, modifier = Modifier.size(14.dp)) }
    }
}

@Composable
private fun GroupChip(
    group: TabGroup, count: Int, open: Boolean, shape: RoundedCornerShape,
    /** The tab in front is inside this collapsed group: the chip is marked like the tab in front. */
    active: Boolean = false,
    /** A held tab would join this group if let go here. */
    target: Boolean = false,
    scale: Float = 1f,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val col = groupColor(group.colorIndex)
    val edge by animateColorAsState(if (active || target) c.accent.copy(alpha = 0.85f) else Color.Transparent, Motion.quick(), label = "groupEdge")
    Row(
        Modifier.height(CHIP_H.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape).background(col.copy(alpha = if (open || active) 0.30f else 0.20f)).border(1.dp, edge, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .animateContentSize(androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 420f))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(col))
        Spacer(Modifier.width(7.dp))
        // Collapsed, the name carries its count: "Work (4)".
        androidx.compose.material3.Text(groupChipLabel(group.name, count, open), style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold),
            color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A group's chip text: its name, and while collapsed its tab count in parentheses ("Work (4)"). */
fun groupChipLabel(name: String, count: Int, open: Boolean): String = if (open) name else "$name (${count.coerceAtLeast(0)})"

/** Whether a group's chip is marked as where you are: the tab in front is in it and its tabs are hidden. */
fun groupChipActive(frontGroup: Long?, groupId: Long, open: Boolean): Boolean = !open && frontGroup == groupId

/** A tab's name on its chip: its title, else its site, else "Start Page" (in the app's language). */
internal fun tabLabel(tab: BrowserTab, lang: String): String =
    tab.title.takeIf { it.isNotBlank() && !tab.isBlank } ?: displayHost(tab.url).takeIf { it.isNotBlank() && !tab.isBlank } ?: I18n.tr("Start Page", lang)


private fun SystemClockNow(): Long = android.os.SystemClock.uptimeMillis()
