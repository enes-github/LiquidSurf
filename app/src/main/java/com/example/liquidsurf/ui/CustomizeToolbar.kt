package com.example.liquidsurf.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.liquidsurf.data.BarAction
import com.example.liquidsurf.data.HoldAddress
import com.example.liquidsurf.data.HoldHistory
import com.example.liquidsurf.data.HoldTabs
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.data.QuickAction
import com.example.liquidsurf.data.ToolbarConfig
import com.example.liquidsurf.ui.theme.AppTheme

/** Which slot a point (root coordinates) is over, or -1. */
internal fun slotAt(point: Offset, slots: Map<Int, Rect>): Int = slots.entries.firstOrNull { it.value.contains(point) }?.key ?: -1

/**
 * Settings → Toolbar & Gestures → Customize Toolbar: a live copy of the bar, its four bottom-row slots filled by
 * dragging buttons from the tray (or tapping a slot, then a button); what holding does; the menu's quick row;
 * reset. Tabs and Menu always stay, and Reload always lives in the address bar.
 */
@Composable
internal fun ColumnScope.CustomizeToolbarPage() {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    val slots = st.barSlots
    val slotRects = remember { mutableStateMapOf<Int, Rect>() }
    var picked by remember { mutableStateOf(-1) }          // a slot chosen by tapping, waiting for a button
    var hover by remember { mutableStateOf(-1) }           // the slot a dragged button is over
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    fun drop(index: Int, a: BarAction) {
        if (index < 0) return
        st.updateToolbarSlots(ToolbarConfig.place(slots, index, a))
        if (st.hapticFeedback) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
    }

    // ---- The bar's look and place: both looks shown live with every other choice, the chosen one outlined.
    val plan = BarPlan.of(st.barLook, st.barTop, st.tabBar, st.tabBarBelow)
    GroupLabel("Look")
    Group {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(0 to "Floating", 1 to "Docked").forEach { (look, name) ->
                val chosen = st.barLook == look
                val ring by animateColorAsState(if (chosen) c.accent else Color.Transparent, Motion.quick(), label = "lookRing")
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable {
                        if (!chosen) { st.updateBarLook(look); if (st.hapticFeedback) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // A fixed height, the width following it: the two never grow into each other whatever the screen.
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        BarSketch(plan.copy(docked = look == 1), Modifier.height(168.dp).border(2.dp, ring, RoundedCornerShape(16.dp)).padding(3.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(name, style = AppTheme.type.footnote.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (chosen) c.accent else c.secondaryLabel)
                }
            }
        }
    }
    GroupLabel("Address Bar")
    Group {
        Box(Modifier.padding(16.dp)) { SegmentedControl(listOf("Bottom", "Top"), st.barTop) { st.updateBarTop(it) } }
    }
    Note(if (st.barTop == 1) "The address bar and tab bar are at the top; the buttons stay at the bottom by your thumb. Swipe the address bar down for your tabs." else "Everything sits at the bottom, by your thumb.")
    GroupLabel("Tab Bar")
    Group {
        ToggleRow("Show Tab Bar", "A row of your open tabs in the bar", st.tabBar) { st.updateTabBar(it) }
        androidx.compose.animation.AnimatedVisibility(st.tabBar, enter = androidx.compose.animation.expandVertically(Motion.soft()) + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkVertically(Motion.soft()) + androidx.compose.animation.fadeOut()) {
            Column {
                RowDivider()
                HoldRow("Position", listOf("Above the Address Bar", "Below the Address Bar"), st.tabBarBelow) { st.updateTabBarBelow(it) }
                RowDivider()
                HoldRow("Close Button on Tabs", listOf("Current Tab Only", "All Tabs"), st.tabBarClose) { st.updateTabBarClose(it) }
            }
        }
    }
    if (st.tabBar) Note("Tap a tab to switch, hold and drag it to move it, and swipe the row to see more.")

    GroupLabel("Your Toolbar · Drag to Change")
    Group {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            // The address pill, as on a page (Reload always inside it).
            Row(
                Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp))
                    .background(if (c.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f)).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Lock, null, tint = c.secondaryLabel, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(6.dp))
                androidx.compose.material3.Text(SAMPLE_ADDRESS, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium), color = c.label)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.forEachIndexed { i, a ->
                    val active = picked == i || hover == i
                    val ring by animateColorAsState(if (active) c.accent else Color.Transparent, Motion.quick(), label = "slotRing")
                    SlotTile(
                        icon = barIcon(a), label = a.label,
                        modifier = Modifier.weight(1f)
                            .onGloballyPositioned { slotRects[i] = it.boundsInRoot() }
                            .border(2.dp, ring, RoundedCornerShape(14.dp))
                            .clickable { picked = if (picked == i) -1 else i },
                    )
                }
                // Menu always stays.
                SlotTile(Icons.Rounded.MoreHoriz, "Menu", Modifier.weight(1f), dim = true)
            }
        }
    }
    Note(if (picked >= 0) "Now tap a button below to put it there." else "Drag a button onto a place, or tap a place and then a button. Tabs and Menu always stay; Reload is always in the address bar.")

    GroupLabel("Buttons")
    Group {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BarAction.entries.chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { a ->
                        var origin by remember { mutableStateOf(Offset.Zero) }
                        var drag by remember { mutableStateOf<Offset?>(null) }
                        val lift by animateFloatAsState(if (drag != null) 1.12f else 1f, Motion.soft(), label = "lift")
                        SlotTile(
                            icon = barIcon(a), label = a.label, dim = a in slots,
                            modifier = Modifier.weight(1f)
                                .zIndex(if (drag != null) 5f else 0f)
                                .onGloballyPositioned { origin = it.boundsInRoot().center }
                                .graphicsLayer {
                                    val d = drag ?: Offset.Zero
                                    translationX = d.x; translationY = d.y
                                    scaleX = lift; scaleY = lift
                                    shadowElevation = if (drag != null) 12.dp.toPx() else 0f
                                    shape = RoundedCornerShape(14.dp); clip = false
                                }
                                .pointerInput(a) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { drag = Offset.Zero; picked = -1 },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            drag = (drag ?: Offset.Zero) + amount
                                            hover = slotAt(origin + (drag ?: Offset.Zero), slotRects)
                                        },
                                        onDragEnd = { drop(hover, a); hover = -1; drag = null },
                                        onDragCancel = { hover = -1; drag = null },
                                    )
                                }
                                .clickable(enabled = picked >= 0) { drop(picked, a); picked = -1 },
                        )
                    }
                    repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    GroupLabel("When You Hold")
    Group {
        HoldRow("Back / Forward", HoldHistory.entries.map { it.label }, st.holdHistory) { st.updateHoldHistory(it) }
        RowDivider()
        HoldRow("Tabs", HoldTabs.entries.map { it.label }, st.holdTabs) { st.updateHoldTabs(it) }
        RowDivider()
        HoldRow("Address Bar", HoldAddress.entries.map { it.label }, st.holdAddress) { st.updateHoldAddress(it) }
    }

    GroupLabel("Menu's Quick Row")
    var quickPicked by remember { mutableStateOf(-1) }
    val quick = st.quickRow
    Group {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                quick.forEachIndexed { i, q ->
                    val ring by animateColorAsState(if (quickPicked == i) c.accent else Color.Transparent, Motion.quick(), label = "quickRing")
                    SlotTile(quickIcon(q), q.label, Modifier.weight(1f).border(2.dp, ring, RoundedCornerShape(14.dp))
                        .clickable { quickPicked = if (quickPicked == i) -1 else i })
                }
            }
            androidx.compose.animation.AnimatedVisibility(quickPicked >= 0) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAction.entries.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { q ->
                                SlotTile(quickIcon(q), q.label, Modifier.weight(1f).clickable {
                                    st.updateMenuQuickRow(ToolbarConfig.placeQuick(quick, quickPicked, q)); quickPicked = -1
                                }, dim = q in quick)
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
    Note("Tap one of the four, then the action to put there.")

    Spacer(Modifier.height(18.dp))
    Group {
        ActionRow("Reset to Default", null, destructive = true) {
            Confirm.ask("Reset the Toolbar?", "The buttons, what holding them does and the menu's quick row go back to how they were.", "Reset") { st.resetToolbar() }
        }
    }
}

@Composable
private fun SlotTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier, dim: Boolean = false) {
    val c = AppTheme.colors
    Column(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(if (c.isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f))
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BarIcon(icon, null, if (dim) c.tertiaryLabel else c.accent, 21.dp)
        Spacer(Modifier.height(4.dp))
        Text(label, style = AppTheme.type.caption2, color = if (dim) c.tertiaryLabel else c.label, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun HoldRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = AppTheme.colors
    PaddedRow { Text(title, style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f)) }
    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
        SegmentedControl(options, selected.coerceIn(0, options.lastIndex), onSelect)
    }
}

/**
 * A small live drawing of the bar on a page for [plan]: floating capsule or docked band, at the bottom or with the
 * address bar on top, with or without the tab bar above or below the address bar. Every change glides into place.
 */
@Composable
internal fun BarSketch(plan: BarPlan, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val topF by animateFloatAsState(if (plan.top) 1f else 0f, Motion.soft(), label = "sketchTop")
    val tabsF by animateFloatAsState(if (plan.tabBar) 1f else 0f, Motion.soft(), label = "sketchTabs")
    val belowF by animateFloatAsState(if (plan.tabsBelow) 1f else 0f, Motion.soft(), label = "sketchBelow")
    val dockF by animateFloatAsState(if (plan.docked) 1f else 0f, Motion.soft(), label = "sketchDock")
    val accent = c.accent
    val glass = if (c.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f)
    val pill = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.9f)
    val ink = if (c.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.14f)
    androidx.compose.foundation.Canvas(
        modifier.aspectRatio(0.62f, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(13.dp)).background(if (c.isDark) Color(0xFF1C1C1E) else Color(0xFFF7F7F9)),
    ) {
        val w = size.width; val h = size.height
        // The page's lines of text.
        for (i in 0 until 9) drawRoundRect(ink, Offset(w * 0.1f, h * (0.12f + i * 0.075f)), androidx.compose.ui.geometry.Size(w * (if (i % 3 == 2) 0.5f else 0.8f), h * 0.022f),
            androidx.compose.ui.geometry.CornerRadius(h * 0.011f))
        val s = sketchParts(w, h, topF, tabsF, belowF, dockF)
        fun unit(r: Rect, rad: Float) = drawRoundRect(glass, r.topLeft, r.size, androidx.compose.ui.geometry.CornerRadius(rad))
        unit(s.addressPart, s.corner)
        if (s.buttonPart.height > 0.5f) unit(s.buttonPart, s.corner)
        drawRoundRect(pill, s.pill.topLeft, s.pill.size, androidx.compose.ui.geometry.CornerRadius(s.pill.height / 2f))
        if (tabsF > 0.01f) {
            val cw = (s.tabs.width - 2 * s.gap) / 3f
            for (i in 0 until 3) drawRoundRect(
                (if (i == 0) accent.copy(alpha = 0.55f) else pill).copy(alpha = (if (i == 0) 0.55f else pill.alpha) * tabsF),
                Offset(s.tabs.left + i * (cw + s.gap), s.tabs.top), androidx.compose.ui.geometry.Size(cw, s.tabs.height),
                androidx.compose.ui.geometry.CornerRadius(s.tabs.height * 0.35f),
            )
        }
        for (i in 0 until 5) drawCircle(accent, s.buttons.height * 0.16f, Offset(s.buttons.left + s.buttons.width * (i + 0.5f) / 5f, s.buttons.center.y))
    }
}

/** Where the sketch's pieces are, as fractions eased between layouts (see [BarSketch]). */
internal data class SketchParts(val addressPart: Rect, val buttonPart: Rect, val pill: Rect, val tabs: Rect, val buttons: Rect, val corner: Float, val gap: Float)

internal fun sketchParts(w: Float, h: Float, topF: Float, tabsF: Float, belowF: Float, dockF: Float): SketchParts {
    fun l(a: Float, b: Float, t: Float) = a + (b - a) * t
    val margin = l(w * 0.05f, 0f, dockF)
    val pad = h * 0.014f
    val gap = h * 0.012f
    val ph = h * 0.07f; val bh = h * 0.07f; val th = h * 0.05f * tabsF
    val corner = l(h * 0.05f, 0f, dockF)
    val left = margin; val right = w - margin
    // Address part: tabs and pill (and, at the bottom, the buttons below them).
    val coreH = ph + (if (th > 0f) th + gap * tabsF else 0f)
    val bottomUnitH = pad * 2 + coreH + gap + bh
    val topUnitH = pad * 2 + coreH
    val addrH = l(bottomUnitH, topUnitH, topF)
    val addrTop = l(h - margin - bottomUnitH, margin, topF)
    val address = Rect(left, addrTop, right, addrTop + addrH)
    val btnUnitH = (pad * 2 + bh) * topF
    val buttonPart = Rect(left, h - margin - btnUnitH, right, h - margin)
    val inner = Rect(left + pad * 1.5f, address.top + pad, right - pad * 1.5f, address.top + pad + coreH)
    val tabsAboveTop = inner.top
    val tabsBelowTop = inner.top + ph + gap * tabsF
    val tabsTop = l(tabsAboveTop, tabsBelowTop, belowF)
    val pillTop = l(inner.top + th + gap * tabsF, inner.top, belowF)
    val pill = Rect(inner.left, pillTop, inner.right, pillTop + ph)
    val tabs = Rect(inner.left, tabsTop, inner.right, tabsTop + th)
    val btnTopInAddr = inner.bottom + gap
    val btnTopInPart = buttonPart.top + pad
    val btnTop = l(btnTopInAddr, btnTopInPart, topF)
    val buttons = Rect(inner.left, btnTop, inner.right, btnTop + bh)
    return SketchParts(address, buttonPart, pill, tabs, buttons, corner, gap)
}

/** The address shown in the toolbar preview (not a word to translate). */
private const val SAMPLE_ADDRESS = "example.com"
