package com.example.liquidsurf.web

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Something LiquidTube can play on this page, and the /play link that opens it. */
data class MediaMatch(val kind: String, val id: String, val title: String?, val subtitle: String?, val open: String)

/**
 * "Play in LiquidTube" (docs/PLAY_IN_LIQUIDTUBE.md in the LiquidTube web project). Privacy rule: only YouTube and
 * YouTube Music addresses are ever sent to the server's lookup; radio station websites are recognised on the phone
 * against a list downloaded at most once a day. Private tabs never take part; the off switch stops both.
 */
object MediaLookup {
    const val LOOKUP = "https://yilansoft.com/liquidtube/webplayer/api/v1/media/lookup?url="
    const val SITES = "https://yilansoft.com/liquidtube/webplayer/api/v1/media/station-sites"
    const val PLAY = "https://yilansoft.com/liquidtube/webplayer/play/"
    private val KINDS = setOf("song", "episode", "podcast", "album", "playlist", "artist", "station")
    private val ID = Regex("^[A-Za-z0-9_-]{1,200}$")
    private val YOUTUBE = setOf("youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be")

    @Volatile var enabled = true

    /** The host as the server compares it: lowercase, no trailing dot, leading www./www2./m. dropped (repeatedly). */
    fun normalHost(host: String): String {
        var h = host.lowercase().trimEnd('.')
        while (true) {
            val next = h.replaceFirst(Regex("^(www\\d?|m)\\."), "")
            if (next == h) return h
            h = next
        }
    }

    /** The path as the server compares it: lowercase, no trailing slashes, no final /index.html|htm|php|asp|aspx. */
    fun normalPath(path: String): String =
        path.lowercase().replace(Regex("/+$"), "").replace(Regex("/index\\.(html?|php|aspx?)$"), "")

    /** Whether an address may be sent to the lookup at all: a plain web address on YouTube / YouTube Music. */
    fun mayAsk(url: String): Boolean {
        val u = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        if (u.scheme?.lowercase() !in setOf("http", "https")) return false
        if (u.rawUserInfo != null) return false
        if (u.port != -1 && u.port != 80 && u.port != 443) return false
        val host = u.host?.lowercase()?.trimEnd('.') ?: return false
        val h = host.removePrefix("www.")
        return h in YOUTUBE && url.length <= 2048
    }

    /** The lookup's answer, or null for "none", an unknown kind, or anything not shaped as the contract says. */
    fun parseLookup(json: String?): MediaMatch? = runCatching {
        val o = JSONObject(json ?: return null)
        val kind = o.optString("kind").takeIf { it in KINDS } ?: return null
        val id = o.optString("id").takeIf { ID.matches(it) } ?: return null
        val open = o.optString("open")
        if (!open.startsWith(PLAY + kind + "/")) return null
        MediaMatch(kind, id, o.optString("title").takeIf { it.isNotBlank() && it != "null" }, o.optString("subtitle").takeIf { it.isNotBlank() && it != "null" }, open)
    }.getOrNull()

    /** One station website entry: host, path, station id. */
    data class Site(val host: String, val path: String, val id: String)

    fun parseSites(json: String?): List<Site> = runCatching {
        val a = JSONObject(json ?: return emptyList()).optJSONArray("sites") ?: return emptyList()
        (0 until a.length()).mapNotNull { i ->
            val e = a.optJSONArray(i) ?: return@mapNotNull null
            val host = e.optString(0); val path = e.optString(1); val id = e.optString(2)
            if (host.isBlank() || !host.contains('.') || !ID.matches(id)) null else Site(normalHost(host), normalPath(path), id)
        }
    }.getOrDefault(emptyList())

    /** The station whose website [url] is on: the longest path that is the page's path or a folder above it. */
    fun stationFor(sites: Map<String, List<Site>>, url: String): Site? {
        val u = runCatching { java.net.URI(url) }.getOrNull() ?: return null
        if (u.scheme?.lowercase() !in setOf("http", "https")) return null
        val host = normalHost(u.host ?: return null)
        val list = sites[host] ?: return null
        val path = normalPath(u.rawPath ?: "")
        return list.filter { it.path.isEmpty() || path == it.path || path.startsWith(it.path + "/") }.maxByOrNull { it.path.length }
    }

    fun index(list: List<Site>): Map<String, List<Site>> = list.groupBy { it.host }

    fun stationMatch(s: Site): MediaMatch = MediaMatch("station", s.id, null, null, PLAY + "station/" + s.id)

    // ---- the phone's copy of the station list ----

    @Volatile private var sites: Map<String, List<Site>> = emptyMap()
    @Volatile private var loaded = false
    private const val DAY = 24 * 60 * 60 * 1000L

    private fun file(context: Context) = java.io.File(context.filesDir, "station-sites.json")

    /** The list from disk, and a fresh copy when the last is over a day old. Never while switched off. */
    fun refreshSites(context: Context, now: Long = System.currentTimeMillis(), fetch: (String) -> String? = ::get) {
        if (!enabled) return
        val f = file(context)
        if (!loaded) { loaded = true; if (f.exists()) sites = index(parseSites(runCatching { f.readText() }.getOrNull())) }
        if (f.exists() && now - f.lastModified() < DAY) return
        val body = fetch(SITES) ?: return
        val list = parseSites(body)
        if (list.isEmpty()) return
        runCatching { f.writeText(body) }
        sites = index(list)
    }

    private val cache = object : LinkedHashMap<String, MediaMatch?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MediaMatch?>?) = size > 200
    }

    /**
     * What LiquidTube can play on [url]: YouTube addresses asked of the server (answers kept per address), others
     * matched against the phone's station list. Nothing for private tabs or when switched off. Call off the main thread.
     */
    fun find(context: Context, url: String, private: Boolean, fetch: (String) -> String? = ::get): MediaMatch? {
        if (!enabled || private) return null
        if (mayAsk(url)) {
            synchronized(cache) { if (cache.containsKey(url)) return cache[url] }
            val body = fetch(LOOKUP + java.net.URLEncoder.encode(url, "UTF-8")) ?: return null
            val m = parseLookup(body)
            // A "none" may have been YouTube failing: not remembered, so the next load asks again.
            if (m != null) synchronized(cache) { cache[url] = m }
            return m
        }
        runCatching { refreshSites(context, fetch = fetch) }
        return stationFor(sites, url)?.let { stationMatch(it) }
    }

    /** For tests: use this list instead of the downloaded one. */
    internal fun useSites(list: List<Site>) { sites = index(list); loaded = true }
    internal fun clearCache() = synchronized(cache) { cache.clear() }

    private fun get(url: String): String? = runCatching {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 10000
        c.setRequestProperty("Accept", "application/json")
        // The LiquidTube API answers only its own clients.
        c.setRequestProperty("X-LiquidTube", "1")
        try { if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null } finally { c.disconnect() }
    }.getOrNull()
}
