package com.example.liquidsurf.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.example.liquidsurf.web.BrowserTab

/**
 * Holds the live pages of the tab in front and of its loaded neighbours, side by side: the strip is three
 * screens wide, the front page in the middle, the previous one to its left and the next one to its right. A tab
 * swipe moves the whole strip, so the page coming in is the real, running page, not a picture of it.
 *
 * Pages are only ever moved, never resized or taken out while they stay in the strip: each keeps its own width
 * and height (its own room for a pinned bottom bar), so switching never makes a site lay itself out again
 * (collapsing headers, responsive layouts, scroll position) and the engine never sees it hidden and shown.
 */
class TabStrip(context: Context) : ViewGroup(context) {
    /** Where each held page sits: -1 left, 0 middle, +1 right. */
    private val sides = HashMap<View, Int>()
    /** The room at the bottom of each page (a pinned bar), in pixels. */
    private val bottoms = HashMap<View, Int>()

    init { clipChildren = true }

    /** The width of one page: a third of the strip. */
    val pageWidth: Int get() = width / 3

    /**
     * Shows [wanted] (page view to side and bottom room). Views already held are moved, not re-added; views no
     * longer wanted leave; a view held elsewhere (a preview sheet borrowed it) is only taken for the middle.
     */
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var latest: List<Placement> = emptyList()
    private val addLater = Runnable { hold(latest, deferNewSides = false) }

    /**
     * [deferNewSides]: a neighbour not yet in the strip is added on the next frame, not this one, so the frame a
     * switch lands on only moves pages (attaching a page costs a few milliseconds).
     */
    fun hold(wanted: List<Placement>, deferNewSides: Boolean = true) {
        latest = wanted
        main.removeCallbacks(addLater)
        val keep = wanted.map { it.view }.toSet()
        for (i in childCount - 1 downTo 0) {
            val v = getChildAt(i)
            if (v !in keep) { removeViewAt(i); sides.remove(v); bottoms.remove(v) }
        }
        var changed = false
        for (p in wanted) {
            val parent = p.view.parent
            if (parent !== this) {
                if (parent != null && p.side != 0) continue           // in use elsewhere: not borrowed for a side
                if (p.side != 0 && deferNewSides) { main.post(addLater); continue }
                (parent as? ViewGroup)?.removeView(p.view)
                // All in one pass before the next frame is drawn: never an empty frame.
                addView(p.view)
                changed = true
            }
            if (sides[p.view] != p.side || bottoms[p.view] != p.bottom) changed = true
            // Only the page in front may take the focus: a running page beside it (YouTube focusing its search box,
            // a page's autofocus) took it from the address field while you typed, so keystrokes stopped arriving.
            setFocusable(p.view, p.side == 0)
            sides[p.view] = p.side
            bottoms[p.view] = p.bottom
        }
        if (changed) requestLayout()
    }

    fun sideOf(v: View): Int? = sides[v]

    private fun setFocusable(v: View, front: Boolean) {
        val g = v as? ViewGroup ?: return
        val want = if (front) ViewGroup.FOCUS_AFTER_DESCENDANTS else ViewGroup.FOCUS_BLOCK_DESCENDANTS
        if (g.descendantFocusability != want) {
            if (!front && g.hasFocus()) g.clearFocus()
            g.descendantFocusability = want
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        val pw = w / 3
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            val ch = (h - (bottoms[v] ?: 0)).coerceAtLeast(0)
            v.measure(MeasureSpec.makeMeasureSpec(pw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY))
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val pw = (r - l) / 3
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            val left = pageLeft(sides[v] ?: 0, pw)
            v.layout(left, 0, left + v.measuredWidth, v.measuredHeight)
        }
    }

    override fun shouldDelayChildPressedState() = false

    data class Placement(val view: View, val side: Int, val bottom: Int)

    companion object {
        /** Where a page on [side] starts, in a strip of pages [pageWidth] wide. */
        fun pageLeft(side: Int, pageWidth: Int): Int = (side.coerceIn(-1, 1) + 1) * pageWidth

        /**
         * The pages to hold: the front tab in the middle, and each neighbour that is a running page (loaded, not
         * the Start Page, not failed, not waiting to load) on its side. Others are shown by their picture.
         */
        fun placements(current: BrowserTab, prev: BrowserTab?, next: BrowserTab?, bottomOf: (BrowserTab) -> Int): List<Placement> =
            buildList {
                add(Placement(current.refreshLayout, 0, bottomOf(current)))
                prev?.takeIf { isLive(it) && it !== current }?.let { add(Placement(it.refreshLayout, -1, bottomOf(it))) }
                next?.takeIf { isLive(it) && it !== current && it !== prev }?.let { add(Placement(it.refreshLayout, 1, bottomOf(it))) }
            }

        /** A tab whose own page can slide in: loaded, a web page, not failed. */
        fun isLive(t: BrowserTab): Boolean = t.pendingUrl == null && !t.isBlank && t.loadError == null && t.restoredShot == null
    }
}
