package com.example.liquidsurf.web

import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Per-site permission decisions (camera, microphone, location), like Chrome's Site Settings.
 * Value per kind: [ASK] (prompt), [ALLOW] or [BLOCK]. Keyed by host.
 */
object SitePrefs {
    const val CAMERA = 0
    const val MIC = 1
    const val LOCATION = 2
    const val ASK = 0
    const val ALLOW = 1
    const val BLOCK = 2

    // Per-site switches beyond permissions. Values: 0 = follow the global setting, [ON], or [OFF].
    const val JS = 3
    const val DESKTOP = 4
    const val ADS = 5
    const val ON = 1
    const val OFF = 2
    const val COOKIES = 6      // clear this site's cookies when the app is closed
    const val ZOOM = 7         // text size in percent for this site; 0 = the global setting
    const val BANNERS = 8      // [ON] = this site keeps its cookie banners (not blocked); older versions ignore it
    const val SPEED = 9        // video speed for this site in percent (50..200); 0 = normal
    const val PIP = 10         // [OFF] = no picture-in-picture for this site's videos
    private const val SLOTS = 11

    val kindNames = listOf("Camera", "Microphone", "Location")

    private var prefs: SharedPreferences? = null
    // Read from the network thread (ad blocking) while the screen writes.
    private val map = java.util.concurrent.ConcurrentHashMap<String, IntArray>()

    fun init(p: SharedPreferences) {
        prefs = p
        map.clear()
        defaults.fill(ASK)          // no saved defaults (or fewer of them) means Ask
        p.getString("site_defaults", null)?.split(",")?.forEachIndexed { i, v -> if (i < 3) defaults[i] = v.toIntOrNull() ?: 0 }
        runCatching {
            val o = JSONObject(p.getString("site_perms", "{}"))
            o.keys().forEach { host ->
                val a = o.getJSONArray(host)
                map[key(host)] = IntArray(SLOTS) { a.optInt(it) }
            }
        }
    }

    /** What happens for sites with no decision of their own: [ASK] or [BLOCK]. Set in Site Settings. */
    val defaults = IntArray(3)

    /** One entry per site: "www.example.com" and "example.com" share their settings. */
    private fun key(host: String) = host.lowercase().removePrefix("www.")

    fun get(host: String, kind: Int): Int = map[key(host)]?.getOrNull(kind) ?: ASK

    /** The decision that actually applies: the site's own, else the global default. */
    fun effective(host: String, kind: Int): Int = get(host, kind).let { if (it == ASK) defaults.getOrElse(kind) { ASK } else it }

    fun setDefault(kind: Int, value: Int) {
        defaults[kind] = value
        prefs?.edit()?.putString("site_defaults", defaults.joinToString(","))?.apply()
    }

    fun reset(host: String) { map.remove(key(host)); save() }
    fun resetAll() { map.clear(); save() }

    fun set(host: String, kind: Int, value: Int) {
        if (host.isBlank() || kind !in 0 until SLOTS) return
        val arr = map.getOrPut(key(host)) { IntArray(SLOTS) }
        arr[kind] = value
        if (arr.all { it == ASK }) map.remove(key(host))
        save()
    }

    /** Every site that has a saved (non-default) decision. */
    fun savedHosts(): List<String> = map.keys.sorted()

    private fun save() {
        val o = JSONObject()
        map.forEach { (h, a) -> o.put(h, org.json.JSONArray(a.toList())) }
        prefs?.edit()?.putString("site_perms", o.toString())?.apply()
    }
}
