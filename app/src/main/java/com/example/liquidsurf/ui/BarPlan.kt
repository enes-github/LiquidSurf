package com.example.liquidsurf.ui

/*
 * Where the bar's pieces go for each choice in Customize Toolbar: the look (floating or docked), the address bar at
 * the bottom or the top, and the optional tab bar above or below the address bar. Pure, so every combination can be
 * tested: which rows make up which part, which corners the tab bar's end tabs take, which area answers which gesture,
 * and how the bar folds.
 */

enum class BarRow { TABS, ADDRESS, BUTTONS }

/** Which part of the bar a piece of chrome draws: all of it (address bar at the bottom), or one of the two parts. */
enum class BarPart { ALL, ADDRESS, BUTTONS }

/** The gestures the bar answers. */
enum class BarGesture { TAB_SWIPE, TABS_REVEAL, HIDE, TAB_BAR_SCROLL, TAB_BAR_DRAG, TAP }

/** How the bar gets out of the way when it folds: to a one-line pill (floating), or sliding off screen (docked). */
enum class FoldStyle { ONE_LINE, SLIDE_AWAY }

data class BarPlan(
    val docked: Boolean = false,
    val top: Boolean = false,
    val tabBar: Boolean = false,
    val tabsBelow: Boolean = false,
) {
    /** The part holding the address bar, its rows from the top of the screen down. */
    val addressPart: List<BarRow> get() {
        val core = if (!tabBar) listOf(BarRow.ADDRESS) else if (tabsBelow) listOf(BarRow.ADDRESS, BarRow.TABS) else listOf(BarRow.TABS, BarRow.ADDRESS)
        return if (top) core else core + BarRow.BUTTONS
    }

    /** The separate part at the bottom with the buttons when the address bar is on top; empty otherwise. */
    val buttonPart: List<BarRow> get() = if (top) listOf(BarRow.BUTTONS) else emptyList()

    /** The tab bar's row touches the bar's outer top edge (its end tabs take the bar's top corners). */
    val tabsOuterTop: Boolean get() = tabBar && addressPart.firstOrNull() == BarRow.TABS

    /** The tab bar's row touches the bar's outer bottom edge (its end tabs take the bar's bottom corners). */
    val tabsOuterBottom: Boolean get() = tabBar && addressPart.lastOrNull() == BarRow.TABS

    /** The tabs come in from a swipe towards the middle of the screen: up from a bottom bar, down from a top one. */
    val revealDirection: Int get() = if (top) 1 else -1

    /** Sliding the address bar towards its own screen edge hides the bar: down at the bottom, up at the top. */
    val hideDirection: Int get() = if (top) -1 else 1

    val fold: FoldStyle get() = if (docked) FoldStyle.SLIDE_AWAY else FoldStyle.ONE_LINE

    /** Settings that only make sense for the floating look (greyed out with a note when docked). */
    val floatingOnly: Boolean get() = docked

    /** The Tabs button: a round glass button beside the address pill (floating), or in the button row (docked). */
    val tabsInButtonRow: Boolean get() = docked

    /** Which gestures an area of the bar answers. Only the address pill starts a tab swipe, the tabs or hiding. */
    fun owns(row: BarRow, g: BarGesture): Boolean = when (row) {
        BarRow.ADDRESS -> g == BarGesture.TAB_SWIPE || g == BarGesture.TABS_REVEAL || g == BarGesture.HIDE || g == BarGesture.TAP
        BarRow.TABS -> g == BarGesture.TAB_BAR_SCROLL || g == BarGesture.TAB_BAR_DRAG || g == BarGesture.TAP
        BarRow.BUTTONS -> g == BarGesture.TAP
    }

    /**
     * A vertical drag on the address pill, [dy] px (positive = down the screen): +1 towards the tabs, -1 towards
     * hiding the bar, 0 neither yet.
     */
    fun verticalIntent(dy: Float): Int = when {
        dy == 0f -> 0
        (dy > 0f) == (revealDirection > 0) -> 1
        else -> -1
    }

    /**
     * The room (dp, above the navigation bar) the bar takes at the bottom of the screen when open: the page's last
     * line scrolls clear of it. [home]: on the Start Page, where the floating bar is one line.
     */
    fun bottomRoom(home: Boolean): Float {
        val tabs = if (tabBar) 40f else 0f
        return when {
            top -> if (docked) 62f else if (home) 0f else 68f   // the slim buttons pill (58) and its margin
            docked -> 112f + tabs
            home -> 78f             // floating: no tab row on the Start Page
            else -> 126f + tabs
        }
    }

    companion object {
        fun of(look: Int, top: Int, tabBar: Boolean, below: Int) = BarPlan(look == 1, top == 1, tabBar, below == 1)
    }
}

/**
 * The radius of the tab bar's outer corners: concentric with the bar's own [corner], inset by the [pad] between the
 * bar's edge and the tabs, and never more than half a tab's [height] (a tab can't be rounder than a capsule). Square
 * when docked.
 */
fun tabOuterRadius(corner: Float, pad: Float, height: Float, docked: Boolean): Float =
    if (docked) 0f else (corner - pad).coerceIn(0f, height / 2f)

/** The four corner radii of one tab chip (topStart, topEnd, bottomEnd, bottomStart). */
data class ChipCorners(val topStart: Float, val topEnd: Float, val bottomEnd: Float, val bottomStart: Float)

/**
 * The corners of the chip at [index] of [count]: small inside, the bar's outer radius at the bar's outer corners. The
 * first chip takes the start corners and the last the end corners, on the outer edge ([outerTop] / [outerBottom]).
 */
fun chipCorners(index: Int, count: Int, outerTop: Boolean, outerBottom: Boolean, outer: Float, inner: Float): ChipCorners {
    val first = index == 0
    val last = index == count - 1
    fun r(isEnd: Boolean, onOuter: Boolean) = if (onOuter && isEnd) maxOf(outer, inner) else inner
    return ChipCorners(
        topStart = r(first, outerTop), topEnd = r(last, outerTop),
        bottomEnd = r(last, outerBottom), bottomStart = r(first, outerBottom),
    )
}

/**
 * How a row folds with the bar ([expand] 1 = open, 0 = folded): its height share and where its content sits, so it
 * folds away from the side it is on (a row above the address bar collapses upwards, one below it downwards).
 * Returns (height, contentOffset) in px for a row [h] px tall.
 */
fun foldRow(h: Float, expand: Float, aboveAddress: Boolean): Pair<Float, Float> {
    val e = expand.coerceIn(0f, 1f)
    val shown = h * e
    return shown to (if (aboveAddress) shown - h else 0f)
}

/** The tab bar's scroll position that keeps tab [index] in view (chips [chip] px wide with [gap], viewport [view]). */
fun keepInView(index: Int, chip: Float, gap: Float, view: Float, current: Float, total: Int): Float {
    if (index < 0 || total <= 0 || view <= 0f) return current
    val start = index * (chip + gap)
    val end = start + chip
    val max = maxOf(0f, total * (chip + gap) - gap - view)
    return when {
        start < current -> start
        end > current + view -> end - view
        else -> current
    }.coerceIn(0f, max)
}

/**
 * Docked bars follow the page as you scroll: [current] (0 shown, 1 hidden) moves by the scroll [dy] (px, down
 * positive) over the bar's own height [range], so a slow scroll moves them slowly and a fast one fast. At the top of
 * the page they are always shown.
 */
fun dockFollow(current: Float, dy: Float, range: Float, atTop: Boolean): Float =
    if (atTop) 0f else if (range <= 0f) current.coerceIn(0f, 1f) else (current + dy / range).coerceIn(0f, 1f)

/**
 * Where docked bars settle once the scroll stops: all the way out or back, never half way. They go on the way the
 * page was going unless they had barely started ([lastDy] the last scroll's direction).
 */
fun dockSettle(offset: Float, lastDy: Float): Float = when {
    offset <= 0f -> 0f
    offset >= 1f -> 1f
    lastDy > 0f -> if (offset > 0.2f) 1f else 0f
    lastDy < 0f -> if (offset < 0.8f) 0f else 1f
    else -> if (offset >= 0.5f) 1f else 0f
}

/**
 * Whether slide-to-hide can tuck the bar away here: only the floating look on a web page (docked bars slide with the
 * scroll instead; the Start Page, a locked tab and Find keep their bar).
 */
fun canSlideHide(docked: Boolean, home: Boolean, locked: Boolean, find: Boolean, setting: Boolean): Boolean =
    setting && !docked && !home && !locked && !find

/** The bar is really hidden (and only then the handle pill shows): asked for, and hiding is possible on this page. */
fun barHidden(requested: Boolean, docked: Boolean, home: Boolean, locked: Boolean, find: Boolean): Boolean =
    requested && canSlideHide(docked, home, locked, find, setting = true)

/**
 * How open the tab row is (0..1): floating, it folds with the bar ([folded]) and is gone on the Start Page ([home]);
 * docked ([docked] = 1) it is always there. All three are animated values, so the row grows and shrinks smoothly.
 */
fun tabsShown(folded: Float, home: Float, docked: Float): Float {
    val h = home.coerceIn(0f, 1f); val f = folded.coerceIn(0f, 1f); val d = docked.coerceIn(0f, 1f)
    val floating = (1f - f * (1f - h)) * (1f - h)
    return floating + (1f - floating) * d
}

/**
 * How long the open bar waits before folding by itself, or null when it doesn't fold now: already folded, the
 * setting off, docked, on the Start Page, while a finger is on the bar (a tab-bar drag or scroll, a press on a
 * button, a long press) or anything opened from it is showing (menus, sheets, panels, the tab view, a swipe).
 * After the finger lifts the full wait starts again (the caller restarts it then).
 */
fun collapseDelay(
    minimized: Boolean, autoMinimize: Boolean, seconds: Int, openedByTap: Boolean,
    docked: Boolean, home: Boolean, noTab: Boolean, touching: Boolean, busy: Boolean,
): Long? {
    if (minimized || !autoMinimize || docked || home || noTab || touching || busy) return null
    val wait = seconds.coerceAtLeast(0) * 1000L
    return if (openedByTap) maxOf(3500L, wait) else wait
}

/**
 * What a scroll does to the floating bar: true folds it, false opens it, null leaves it. [passed] is the part of the
 * scroll beyond the dead zone (positive = down). The [slim] bar, and any bar with [tapOnly] set ("Expand Only When
 * Tapped"), opens only by a tap.
 */
fun scrollFold(atTop: Boolean, passed: Float, slim: Boolean, foldOnScroll: Boolean, tapOnly: Boolean): Boolean? = when {
    atTop -> if (tapOnly) null else false
    slim -> if (passed > 0f) true else null
    passed > 0f -> if (foldOnScroll) true else null
    passed < 0f -> if (tapOnly) null else false
    else -> null
}

/**
 * Lets a scroll move the bar only once it has gone [threshold] px one way: tiny moves do nothing, and a short move back
 * (under [jitter] px, a finger's wobble) neither moves the bar nor starts the count again. [feed] returns the part of
 * each scroll step that passes (0 while inside the dead zone).
 */
class ScrollGate(private val threshold: Float, private val jitter: Float) {
    private var dir = 0
    private var acc = 0f
    private var back = 0f

    fun reset() { dir = 0; acc = 0f; back = 0f }

    fun feed(dy: Float): Float {
        if (dy == 0f || dy.isNaN()) return 0f
        val s = if (dy > 0f) 1 else -1
        val step = kotlin.math.abs(dy)
        if (s != dir) {
            back += step
            if (dir != 0 && back < jitter) return 0f
            // A real change of direction: the count starts again with what has gone this way.
            dir = s; val moved = back; back = 0f; acc = 0f
            return s * pass(moved)
        }
        back = 0f
        return s * pass(step)
    }

    private fun pass(step: Float): Float {
        val before = acc
        acc += step
        return maxOf(0f, acc - threshold) - maxOf(0f, before - threshold)
    }
}

/**
 * Where docked bars settle once the finger is up and the page has stopped: the way a quick scroll was going (faster
 * than [fling] px/ms, positive = down, hiding) once the bar has really started to move, else whichever end is nearer. No dependence on the past, so it can't
 * swing back and forth near the middle.
 */
fun dockSettleBy(offset: Float, velocity: Float, fling: Float): Float = when {
    offset <= 0f -> 0f
    offset >= 1f -> 1f
    // Barely moved (a tiny swipe that only just left the dead zone): back to the end it came from, however quick.
    offset < 0.1f -> 0f
    offset > 0.9f -> 1f
    velocity > fling -> 1f
    velocity < -fling -> 0f
    else -> if (offset >= 0.5f) 1f else 0f
}
