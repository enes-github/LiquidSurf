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

/**
 * Pictures of pages a tab has left, for the back and forward swipe: the page you go to is shown under your finger
 * before it is loaded again. Downscaled, in memory only (never written anywhere, private tabs included), and only
 * the most recent few for all tabs together.
 */
object HistoryShots {
    const val MAX = 12
    const val WIDTH = 540

    private val shots = BoundedLru<String, Bitmap>(MAX)

    fun key(tabId: Long, index: Int, url: String): String = "$tabId|$index|$url"
    fun homeKey(tabId: Long): String = "$tabId|home"

    /** Keeps a downscaled copy of [page] (the tab's picture of the page it is leaving). */
    fun keep(key: String, page: Bitmap) {
        runCatching {
            val k = (WIDTH.toFloat() / page.width).coerceAtMost(1f)
            val w = (page.width * k).toInt().coerceAtLeast(1); val h = (page.height * k).toInt().coerceAtLeast(1)
            val small = Bitmap.createScaledBitmap(page, w, h, true).copy(Bitmap.Config.RGB_565, false)
            shots.put(key, small.also { it.prepareToDraw() })
        }
    }

    fun get(key: String): Bitmap? = shots[key]

    /** A closed tab's pictures go with it. */
    fun forget(tabId: Long) = shots.removeIf { it.startsWith("$tabId|") }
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
        while (i >= 0) { if (!skip(urls[i])) return i; i-- }
        return -1
    }

    /** The entry Forward lands on, or -1. */
    fun forwardIndex(urls: List<String>, current: Int): Int = if (current >= 0 && current + 1 < urls.size) current + 1 else -1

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
