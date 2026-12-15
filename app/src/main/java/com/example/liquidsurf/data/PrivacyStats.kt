package com.example.liquidsurf.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.util.Calendar

/**
 * The Privacy Report's numbers: ads and trackers blocked per day, with the blocked hosts and the sites they were
 * blocked on. Only counts and host names (never addresses or paths), only for normal tabs, kept 30 days on this phone.
 */
object PrivacyStats {
    const val KEEP_DAYS = 30
    private const val KEY = "privacy_stats"
    /** The most hosts and sites kept per day (the rest still count in the day's total). */
    private const val PER_DAY = 150

    class Day(var total: Int = 0, val trackers: HashMap<String, Int> = HashMap(), val sites: HashMap<String, Int> = HashMap())

    private val days = java.util.TreeMap<Int, Day>()
    private var prefs: SharedPreferences? = null
    @Volatile private var dirty = false
    private val saver = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "privacy-stats").apply { isDaemon = true } }

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
        synchronized(days) { days.clear(); days.putAll(decode(prefs?.getString(KEY, null))) }
    }

    /** A day as a number, yyyymmdd in the phone's own time zone (so "today" turns over at local midnight). */
    fun dayOf(millis: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): Int {
        val c = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
    }

    /** The day [n] days before [day] (calendar days, whatever the clock changes in between). */
    fun minusDays(day: Int, n: Int): Int {
        val c = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { clear(); set(day / 10000, (day / 100) % 100 - 1, day % 100) }
        c.add(Calendar.DAY_OF_MONTH, -n)
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
    }

    /** A host as the report keeps it: lowercase, no www., no port, nothing else; null if it isn't a host name. */
    fun cleanHost(h: String?): String? {
        val t = h?.trim()?.lowercase()?.substringBefore('/')?.substringBefore(':')?.trimEnd('.')?.removePrefix("www.") ?: return null
        return t.takeIf { it.length in 3..253 && it.contains('.') && Regex("^[a-z0-9.-]+$").matches(it) }
    }

    /** One blocked request: [tracker] blocked on [site]. Called from the network thread; never for private tabs. */
    fun record(site: String?, tracker: String?, now: Long = System.currentTimeMillis()) {
        val d = dayOf(now)
        synchronized(days) {
            val day = days.getOrPut(d) { Day() }
            day.total++
            cleanHost(tracker)?.let { if (it in day.trackers || day.trackers.size < PER_DAY) day.trackers[it] = (day.trackers[it] ?: 0) + 1 }
            cleanHost(site)?.let { if (it in day.sites || day.sites.size < PER_DAY) day.sites[it] = (day.sites[it] ?: 0) + 1 }
            prune(d)
        }
        if (!dirty) { dirty = true; saver.schedule({ save() }, 5, java.util.concurrent.TimeUnit.SECONDS) }
    }

    private fun prune(today: Int) {
        val oldest = minusDays(today, KEEP_DAYS - 1)
        while (days.isNotEmpty() && days.firstKey() < oldest) days.pollFirstEntry()
        // Days "in the future" (the clock was set ahead, then back) are dropped rather than counted forever.
        val latest = minusDays(today, -2)
        while (days.isNotEmpty() && days.lastKey() > latest) days.pollLastEntry()
    }

    fun save() {
        dirty = false
        val text = synchronized(days) { encode(days) }
        prefs?.edit()?.putString(KEY, text)?.apply()
    }

    fun clear() { synchronized(days) { days.clear() }; save() }

    internal fun encode(d: Map<Int, Day>): String {
        val o = JSONObject()
        d.forEach { (k, v) ->
            o.put(k.toString(), JSONObject().put("n", v.total).put("t", JSONObject(v.trackers as Map<*, *>)).put("s", JSONObject(v.sites as Map<*, *>)))
        }
        return o.toString()
    }

    internal fun decode(raw: String?): Map<Int, Day> = runCatching {
        val o = JSONObject(raw ?: return emptyMap())
        val out = java.util.TreeMap<Int, Day>()
        o.keys().forEach { k ->
            val day = k.toIntOrNull()?.takeIf { it in 20000101..29991231 } ?: return@forEach
            val v = o.optJSONObject(k) ?: return@forEach
            fun map(x: JSONObject?) = HashMap<String, Int>().apply { x?.keys()?.forEach { h -> cleanHost(h)?.let { c -> put(c, x.optInt(h).coerceAtLeast(0)) } } }
            out[day] = Day(v.optInt("n").coerceAtLeast(0), map(v.optJSONObject("t")), map(v.optJSONObject("s")))
        }
        out
    }.getOrDefault(emptyMap())

    /** What the report shows. */
    data class Report(val thisWeek: Int, val lastWeek: Int, val daily: List<Pair<Int, Int>>, val topTrackers: List<Pair<String, Int>>, val topSites: List<Pair<String, Int>>)

    fun report(now: Long = System.currentTimeMillis()): Report = synchronized(days) { reportOf(days, dayOf(now)) }

    /** The report for [today] from [d]: the last 7 days (today included) against the 7 before, and the top hosts of the week. */
    internal fun reportOf(d: Map<Int, Day>, today: Int, top: Int = 5): Report {
        val week = (0 until 7).map { minusDays(today, it) }
        val before = (7 until 14).map { minusDays(today, it) }
        val trackers = HashMap<String, Int>(); val sites = HashMap<String, Int>()
        week.forEach { k -> d[k]?.let { day -> day.trackers.forEach { (h, n) -> trackers[h] = (trackers[h] ?: 0) + n }; day.sites.forEach { (h, n) -> sites[h] = (sites[h] ?: 0) + n } } }
        fun best(m: Map<String, Int>) = m.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(top).map { it.key to it.value }
        return Report(
            thisWeek = week.sumOf { d[it]?.total ?: 0 },
            lastWeek = before.sumOf { d[it]?.total ?: 0 },
            daily = week.reversed().map { it to (d[it]?.total ?: 0) },
            topTrackers = best(trackers),
            topSites = best(sites),
        )
    }

    /** The change from last week as a whole percent (null when there was nothing last week). */
    fun change(thisWeek: Int, lastWeek: Int): Int? = if (lastWeek <= 0) null else Math.round((thisWeek - lastWeek) * 100f / lastWeek)

    /** For tests. */
    internal fun replace(d: Map<Int, Day>) = synchronized(days) { days.clear(); days.putAll(d) }
}
