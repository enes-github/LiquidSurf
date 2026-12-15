package com.example.liquidsurf.web

import android.graphics.Bitmap

/** A map that keeps only its [max] most recently used entries. */
class BoundedLru<K, V>(private val max: Int) {
    private val map = LinkedHashMap<K, V>(16, 0.75f, true)
    @Synchronized operator fun get(k: K): V? = map[k]
    @Synchronized fun put(k: K, v: V): List<V> {
        map[k] = v
        val dropped = ArrayList<V>()
        val it = map.entries.iterator()
        while (map.size > max && it.hasNext()) { dropped += it.next().value; it.remove() }
        return dropped
    }
    @Synchronized fun removeIf(test: (K) -> Boolean) { map.keys.filter(test).forEach { map.remove(it) } }
    @Synchronized fun keys(): List<K> = map.keys.toList()
    val size: Int @Synchronized get() = map.size
}

/** One kept picture, as the budget sees it. */
data class ShotInfo(val key: String, val tabId: Long, val index: Int, val bytes: Long, val full: Boolean, val usedAt: Long)

/** What to do to stay within the budget: pictures to keep only small, and pictures to drop. */
data class ShotPlan(val shrink: Set<String>, val drop: Set<String>)

/**
 * Pictures of pages a tab has left, for the back and forward swipe: the page you go to is shown under your finger
 * before it is loaded again. In memory only (never written anywhere, private tabs included). The pages a swipe can
 * show now (each tab's page just behind and just ahead, and its Start Page) keep their full screen-sized picture, so
 * it lines up 1:1 with the live page; older ones are kept small, and the oldest go, within [BUDGET] bytes in all.
 */
object HistoryShots {
    const val BUDGET = 64L * 1024 * 1024
    const val SMALL_WIDTH = 540
    /** The index of a tab's Start Page picture (always one a swipe may show). */
    const val HOME = -1

    private class Entry(val bmp: Bitmap, val tabId: Long, val index: Int, val full: Boolean, var usedAt: Long)
    private val shots = LinkedHashMap<String, Entry>()
    private val current = HashMap<Long, Int>()
    private var clock = 0L

    fun key(tabId: Long, index: Int, url: String): String = "$tabId|$index|$url"
    fun homeKey(tabId: Long): String = "$tabId|home"

    /** Keeps [page] (the tab's full screen-sized picture of the page it is leaving) as it is: no copy, no scaling. */
    @Synchronized fun keep(key: String, tabId: Long, index: Int, page: Bitmap) {
        if (page.isRecycled || page.width <= 0) return
        shots[key] = Entry(page, tabId, index, true, ++clock)
        // The tab reports where it went next (at()), which settles what stays full; a Start Page picture settles now.
        if (index == HOME) rebalance()
    }

    /** The tab is now on history entry [index]: its neighbours keep full pictures, the rest become small. */
    @Synchronized fun at(tabId: Long, index: Int) { current[tabId] = index; rebalance() }

    @Synchronized fun get(key: String): Bitmap? = shots[key]?.also { it.usedAt = ++clock }?.bmp

    /** A closed tab's pictures go with it. */
    @Synchronized fun forget(tabId: Long) { shots.keys.filter { it.startsWith("$tabId|") }.forEach { shots.remove(it) }; current.remove(tabId) }

    /** Bytes kept now (for tests and the budget). */
    @Synchronized fun bytes(): Long = shots.values.sumOf { it.bmp.allocationByteCount.toLong() }

    private fun rebalance() {
        val infos = shots.map { (k, e) -> ShotInfo(k, e.tabId, e.index, e.bmp.allocationByteCount.toLong(), e.full, e.usedAt) }
        val plan = plan(infos, current, BUDGET)
        plan.drop.forEach { shots.remove(it) }
        plan.shrink.forEach { k ->
            val e = shots[k] ?: return@forEach
            runCatching {
                val r = (SMALL_WIDTH.toFloat() / e.bmp.width).coerceAtMost(1f)
                val small = Bitmap.createScaledBitmap(e.bmp, (e.bmp.width * r).toInt().coerceAtLeast(1), (e.bmp.height * r).toInt().coerceAtLeast(1), true)
                    .copy(Bitmap.Config.RGB_565, false).also { it.prepareToDraw() }
                shots[k] = Entry(small, e.tabId, e.index, false, e.usedAt)
            }.onFailure { shots.remove(k) }
        }
    }

    /** Whether a picture is one a swipe on its tab can show now (just behind, just ahead, or the Start Page). */
    fun near(info: ShotInfo, current: Map<Long, Int>): Boolean {
        if (info.index == HOME) return true
        val at = current[info.tabId] ?: return false
        return info.index == at - 1 || info.index == at + 1
    }

    /**
     * Full pictures that are no longer near become small (a small one is about [SMALL_WIDTH]/width squared of the size
     * at half the bytes per pixel). Then, while over [budget], the least recently used go: small ones first, then full.
     */
    fun plan(infos: List<ShotInfo>, current: Map<Long, Int>, budget: Long): ShotPlan {
        val shrink = infos.filter { it.full && !near(it, current) }.map { it.key }.toSet()
        fun sizeAfter(i: ShotInfo): Long = if (i.key in shrink) maxOf(1L, i.bytes / 2 / 4) else i.bytes
        var total = infos.sumOf { sizeAfter(it) }
        val drop = LinkedHashSet<String>()
        val order = infos.sortedWith(compareBy<ShotInfo>({ !(it.key in shrink || !it.full) }, { it.usedAt }))
        for (i in order) {
            if (total <= budget) break
            drop += i.key; total -= sizeAfter(i)
        }
        return ShotPlan(shrink - drop, drop)
    }
}

/** Where a back (or forward) swipe goes, decided when the swipe starts. */
sealed class NavTarget {
    /** An entry of the tab's own history ([index] in its list). */
    data class Page(val index: Int, val url: String, val forward: Boolean) : NavTarget()
    /** The tab that opened this one (this one closes). */
    data class Opener(val tabId: Long) : NavTarget()
    /** The Start Page this page was opened from. */
    object Home : NavTarget()
    /** Nothing to go back to: Android's own back (the app goes to the background). */
    object Leave : NavTarget()
}

object NavPlan {
    /**
     * The entry Back lands on: the nearest earlier one that isn't a page that only bounces on ([skip]); -1 if none.
     */
    fun backIndex(urls: List<String>, current: Int, skip: (String) -> Boolean): Int {
        var i = (current - 1).coerceAtMost(urls.size - 1)
        while (i >= 0) { if (!skip(urls[i]) && !notAPage(urls[i])) return i; i-- }
        return -1
    }

    /**
     * Entries that are never a back or forward target: about:blank (the Start Page and Home put one in the history,
     * and a new tab may start with one), other about: pages, and empty ones. Going "back" to one showed a black page.
     */
    fun notAPage(url: String): Boolean = url.isBlank() || url.startsWith("about:", ignoreCase = true)

    /** The entry Forward lands on, or -1. */
    fun forwardIndex(urls: List<String>, current: Int): Int {
        if (current < 0) return -1
        var i = current + 1
        while (i < urls.size) { if (!notAPage(urls[i])) return i; i++ }
        return -1
    }

    /**
     * What a swipe does. From the right edge with a page ahead, it goes forward (the page ahead slides in over this
     * one); otherwise back: an earlier page, else the tab that opened this one, else the Start Page it came from,
     * else out of the app.
     */
    fun target(
        urls: List<String>, current: Int, fromRight: Boolean, skip: (String) -> Boolean,
        openerAlive: Long?, cameFromHome: Boolean, isBlank: Boolean,
    ): NavTarget {
        if (fromRight) forwardIndex(urls, current).takeIf { it >= 0 }?.let { return NavTarget.Page(it, urls[it], forward = true) }
        backIndex(urls, current, skip).takeIf { it >= 0 }?.let { return NavTarget.Page(it, urls[it], forward = false) }
        if (openerAlive != null) return NavTarget.Opener(openerAlive)
        if (cameFromHome && !isBlank) return NavTarget.Home
        return NavTarget.Leave
    }

    /** How far the page follows the finger (Android reports 0..1 over the whole gesture). */
    fun follow(progress: Float): Float = (progress.coerceIn(0f, 1f) * 0.9f)
}
