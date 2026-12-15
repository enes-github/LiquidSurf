package com.example.liquidsurf.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/*
 * Dragging tabs in the tab view: the pure maths behind it, kept apart so it can be tested.
 *
 * Hold a card and it lifts. Then where the finger is decides what a drop does:
 *  - over the middle of another card (its "core"), held still half a second: they make a group;
 *  - over the edge of a card or the gap between cards: the card moves there, the others sliding aside.
 * A sideways swipe before the hold completes closes the tab instead; an up/down one scrolls.
 */

/** What a press on a card turned into, before or when the hold completes. */
enum class PressKind { TAP, LIFT, SWIPE_CLOSE, SCROLL }

/**
 * A press that moved [dx], [dy] since touching down. Past [slop] it is a swipe (sideways, closes) or a scroll
 * (up or down) whatever the time; still inside it when the hold ran out ([heldOut]), it lifts the card; released
 * inside it before that ([released]) it is a tap.
 */
fun pressKind(dx: Float, dy: Float, slop: Float, heldOut: Boolean, released: Boolean): PressKind? = when {
    kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop ->
        if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) PressKind.SWIPE_CLOSE else PressKind.SCROLL
    released -> PressKind.TAP
    heldOut -> PressKind.LIFT
    else -> null
}

/** The middle of a card: dropping there (after holding still) groups; anywhere else on the card reorders. */
fun cardCore(r: Rect, inset: Float = 0.24f): Rect =
    Rect(r.left + r.width * inset, r.top + r.height * inset, r.right - r.width * inset, r.bottom - r.height * inset)

enum class DragZone { NONE, GROUP, REORDER }

/** Over [card] (the card under the finger, other than the one dragged; null over a gap): which kind of drop. */
fun dragZone(point: Offset, card: Rect?): DragZone =
    if (card != null && cardCore(card).contains(point)) DragZone.GROUP else DragZone.REORDER

/**
 * Where the dragged entry at [from] should move to, as its new index, with the finger at [point]; null to stay.
 * [rects] are the entries' slots in order (null for one off screen). Only indices in [allowed] are places it can go
 * (pinned tabs keep to the pinned ones and the rest to the rest). Over the core of another card it is a group target,
 * not a move. Over its left half the card goes before it, over the right half after it; in a gap, the nearest card
 * decides the same way. Where there are no groups to make ([groups] false, inside a group) the whole card counts.
 */
fun reorderIndex(point: Offset, rects: List<Rect?>, from: Int, allowed: IntRange = rects.indices, groups: Boolean = true): Int? {
    if (from !in rects.indices || from !in allowed) return null
    val own = rects[from]
    if (own != null && own.contains(point)) return null
    var hit = -1
    for (i in allowed) {
        if (i == from || i !in rects.indices) continue
        val r = rects[i] ?: continue
        if (r.contains(point)) { hit = i; break }
    }
    if (groups && hit >= 0 && cardCore(rects[hit]!!).contains(point)) return null
    if (hit < 0) {
        // In a gap: the nearest slot, the dragged card's own included (near its own place it stays).
        var best = Float.MAX_VALUE
        for (i in allowed) {
            if (i !in rects.indices) continue
            val r = rects[i] ?: continue
            val d = distanceTo(r, point)
            if (d < best) { best = d; hit = i }
        }
        if (hit < 0 || hit == from) return null
    }
    val r = rects[hit]!!
    val before = point.x < r.center.x
    val to = when {
        before && hit > from -> hit - 1
        before -> hit
        hit > from -> hit
        else -> hit + 1
    }.coerceIn(maxOf(allowed.first, 0), minOf(allowed.last, rects.lastIndex))
    return to.takeIf { it != from }
}

private fun distanceTo(r: Rect, p: Offset): Float {
    val dx = maxOf(r.left - p.x, 0f, p.x - r.right)
    val dy = maxOf(r.top - p.y, 0f, p.y - r.bottom)
    return kotlin.math.sqrt(dx * dx + dy * dy)
}

/** The indices a dragged entry may move among: the pinned entries for a pinned one, the others for the rest. */
fun reorderSection(pinned: List<Boolean>, from: Int): IntRange {
    if (from !in pinned.indices) return IntRange.EMPTY
    val p = pinned[from]
    var lo = from; var hi = from
    while (lo > 0 && pinned[lo - 1] == p) lo--
    while (hi < pinned.lastIndex && pinned[hi + 1] == p) hi++
    return lo..hi
}

/** [list] with the item at [from] moved to [to] (both clamped). */
fun <T> moved(list: List<T>, from: Int, to: Int): List<T> {
    if (from !in list.indices) return list
    val out = list.toMutableList()
    val item = out.removeAt(from)
    out.add(to.coerceIn(0, out.size), item)
    return out
}

/** The tabs in order after moving entry [from] to [to], each entry being one tab or a group's tabs. */
fun <T> movedEntries(entries: List<List<T>>, from: Int, to: Int): List<T> = moved(entries, from, to).flatten()

/** [all] with the members of a group in [order]; everyone else keeps their place, and the group its positions. */
fun <T> reorderedWithin(all: List<T>, order: List<T>, isMember: (T) -> Boolean): List<T> {
    val queue = ArrayDeque(order.filter { isMember(it) && it in all })
    val left = all.filter { isMember(it) && it !in queue }
    val fill = ArrayDeque(queue + left)
    return all.map { if (isMember(it)) fill.removeFirst() else it }
}

/**
 * How fast to scroll while a card is held near the top or bottom of the grid: -1..1 of the top speed,
 * strongest at the very edge, nothing further in than [edge].
 */
fun edgeScrollSpeed(y: Float, top: Float, bottom: Float, edge: Float): Float = when {
    bottom - top <= 0f || edge <= 0f -> 0f
    y < top + edge -> -(1f - ((y - top) / edge)).coerceIn(0f, 1f)
    y > bottom - edge -> (1f - ((bottom - y) / edge)).coerceIn(0f, 1f)
    else -> 0f
}

/** One place in the tab view or the tab bar: a single tab, or a whole group shown as one card or chip. */
sealed interface TabSlot<out T, out G> {
    data class One<T>(val tab: T) : TabSlot<T, Nothing>
    data class Many<G>(val group: G) : TabSlot<Nothing, G>
}

/**
 * The one order both the tab view and the tab bar show: tabs in their order, each group once (where its first tab
 * is), a tab whose group is gone on its own; then pinned ones moved to the front, keeping their order.
 */
fun <T, G> tabSlots(
    tabs: List<T>, groupOf: (T) -> Long?, group: (Long) -> G?, tabPinned: (T) -> Boolean, groupPinned: (G) -> Boolean,
): List<TabSlot<T, G>> {
    val seen = HashSet<Long>()
    val out = ArrayList<TabSlot<T, G>>()
    for (t in tabs) {
        val gid = groupOf(t)
        if (gid == null) out += TabSlot.One(t)
        else if (seen.add(gid)) {
            val g = group(gid)
            out += if (g != null) TabSlot.Many(g) else TabSlot.One(t)
        } else if (group(gid) == null) out += TabSlot.One(t)
    }
    return out.sortedByDescending { s -> when (s) { is TabSlot.One -> tabPinned(s.tab); is TabSlot.Many -> groupPinned(s.group) } }
}

/** Close Tabs Automatically: how many days unused for the setting's choice (0 never, 1 a day, 2 a week, 3 a month). */
fun autoCloseDays(choice: Int): Int? = when (choice) { 1 -> 1; 2 -> 7; 3 -> 30; else -> null }

/**
 * Group by Site: the tabs in one section per site ([siteOf] gives a tab's site, "" for the Start Page), the biggest
 * sections first, then by name; tabs keep their order inside a section.
 */
fun <T> sitesOf(tabs: List<T>, siteOf: (T) -> String): List<Pair<String, List<T>>> =
    tabs.groupBy(siteOf).toList().sortedWith(compareByDescending<Pair<String, List<T>>> { it.second.size }.thenBy { it.first.isEmpty() }.thenBy { it.first })

/**
 * Whether a press on a tab was a clean tap (and may open the tab). Never once it moved past [slop] (the finger's
 * own travel, or the card under it moving because the grid scrolled), took longer than [maxTapMs] (a hold), had a
 * second finger, or was cancelled or taken over by a drag, swipe or scroll.
 */
fun isCleanTap(travel: Float, cardMoved: Float, slop: Float, pressMs: Long, maxTapMs: Long, extraPointer: Boolean, cancelled: Boolean): Boolean =
    !cancelled && !extraPointer && travel <= slop && cardMoved <= slop && pressMs in 0..maxTapMs

/** What a dragged tab does when it is let go (nothing changes before then). */
sealed class DropAction {
    /** Back to where it was: no change. */
    object Cancel : DropAction()
    /** To place [to] in the list (from [from]). */
    data class Move(val from: Int, val to: Int) : DropAction()
    /** Into a new group with the tab it was held over. */
    data class GroupWithTab(val tabId: Long) : DropAction()
    /** Into the group it was held over. */
    data class GroupInto(val groupId: Long) : DropAction()
}

/** The one change a drop makes: a confirmed group target first, else a move to another place, else nothing. */
fun dropAction(from: Int, to: Int?, confirmTab: Long?, confirmGroup: Long?): DropAction = when {
    confirmTab != null -> DropAction.GroupWithTab(confirmTab)
    confirmGroup != null -> DropAction.GroupInto(confirmGroup)
    to != null && from >= 0 && to >= 0 && to != from -> DropAction.Move(from, to)
    else -> DropAction.Cancel
}
