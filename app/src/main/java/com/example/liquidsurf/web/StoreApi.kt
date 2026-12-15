package com.example.liquidsurf.web

import org.json.JSONArray
import org.json.JSONObject

/** One user script as Greasy Fork lists it (only what its JSON gives; anything missing stays empty or 0). */
data class StoreScript(
    val id: Long, val name: String, val description: String, val author: String,
    val dailyInstalls: Int, val totalInstalls: Int, val good: Int, val ok: Int, val bad: Int,
    val created: String, val updated: String, val codeUrl: String, val pageUrl: String,
    val version: String = "", val license: String = "", val sensitive: Boolean = false,
)

/** The listings the store shows. Sorted lists may be refused by the site; then they are simply left out. */
enum class StoreSort(val key: String) { POPULAR("daily_installs"), TOP("ratings"), NEW("created"), UPDATED("updated"), TOTAL("total_installs") }

/**
 * The Extension Store's source: Greasy Fork's read-only JSON (scripts.json, per-site listings, script pages). Asked
 * straight from the phone (never through our server, never from private tabs), with an honest name, and kept for a
 * few hours so the store opens at once and asks little.
 */
object StoreApi {
    const val BASE = "https://greasyfork.org/en"
    const val CACHE_HOURS = 4L
    /** Sites with a "Made for" row (Greasy Fork's per-site listings). */
    val SITES = listOf("youtube.com", "reddit.com", "wikipedia.org", "x.com", "github.com", "google.com")
    /** The landing page's rows, one per site (each a single cached request). */
    val ROW_SITES = listOf("youtube.com", "github.com", "wikipedia.org", "reddit.com")

    private val TWO_PART = setOf("co.uk", "org.uk", "ac.uk", "com.tr", "org.tr", "gov.tr", "com.au", "co.jp", "co.nz", "com.br", "co.in", "com.mx", "co.za")

    /** The site Greasy Fork lists scripts by: "en.wikipedia.org" → "wikipedia.org", "www.bbc.co.uk" → "bbc.co.uk". */
    fun siteKey(host: String): String {
        val parts = host.lowercase().trim('.').removePrefix("www.").split('.').filter { it.isNotEmpty() }
        if (parts.size <= 2) return parts.joinToString(".")
        val last2 = parts.takeLast(2).joinToString(".")
        return if (last2 in TWO_PART) parts.takeLast(3).joinToString(".") else last2
    }

    /** A search that names a site ("youtube", "en.wikipedia.org", "https://github.com/x") → its listing key, else null. */
    fun siteFor(query: String): String? {
        val q = query.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore('/')
        SITES.firstOrNull { it.substringBefore('.') == q }?.let { return it }
        if (q == "twitter") return "x.com"
        if (!Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+$").matches(q)) return null
        return siteKey(q)
    }

    /** Scripts already loaded whose name or description has every word of [query]. */
    fun localSearch(pool: List<StoreScript>, query: String): List<StoreScript> {
        val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return pool.distinctBy { it.id }.filter { s -> val t = (s.name + " " + s.description).lowercase(); words.all { it in t } }
            .sortedByDescending { it.totalInstalls }
    }

    /** How a site is named on its chip and row ("YouTube", "GitHub", "X"). */
    fun siteName(site: String): String = when (site) {
        "youtube.com" -> "YouTube"; "github.com" -> "GitHub"; "x.com" -> "X"; "reddit.com" -> "Reddit"
        "wikipedia.org" -> "Wikipedia"; "google.com" -> "Google"
        else -> site.substringBefore('.').replaceFirstChar { it.uppercase() }
    }

    fun searchUrl(query: String, sort: StoreSort?, page: Int = 1): String =
        "$BASE/scripts.json?q=" + java.net.URLEncoder.encode(query.trim().take(100), "UTF-8") +
            (sort?.let { "&sort=${it.key}" } ?: "") + (if (page > 1) "&page=$page" else "")

    fun sortedUrl(sort: StoreSort, page: Int = 1): String = "$BASE/scripts.json?sort=${sort.key}" + (if (page > 1) "&page=$page" else "")

    fun siteUrl(site: String, sort: StoreSort? = null, page: Int = 1): String {
        val s = site.lowercase().removePrefix("www.").filter { it.isLetterOrDigit() || it == '.' || it == '-' }.replace(Regex("\\.{2,}"), ".")
        val q = listOfNotNull(sort?.let { "sort=${it.key}" }, if (page > 1) "page=$page" else null)
        return "$BASE/scripts/by-site/$s.json" + (if (q.isEmpty()) "" else "?" + q.joinToString("&"))
    }

    fun scriptUrl(id: Long): String = "$BASE/scripts/$id.json"

    /** The store sends exactly what a LiquidSurf tab sends to greasyfork.org (owner's decision, 2026-12-15):
     *  the WebView's agent cleaned like the tabs' (DesktopMode.cleanUa), with no app name added. */
    fun userAgent(webViewUa: String): String = DesktopMode.cleanUa(webViewUa.trim()).trim()

    /** A listing (a JSON array of scripts), with the ones the store never shows removed. */
    fun parseList(json: String?): List<StoreScript>? {
        val a = runCatching { JSONArray(json ?: return null) }.getOrNull() ?: return null
        return (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::parse) }.filter { allowed(it) }
    }

    fun parse(o: JSONObject): StoreScript? {
        val id = o.optLong("id", 0L).takeIf { it > 0 } ?: return null
        val name = o.optString("name").trim().take(200).ifBlank { return null }
        val users = o.optJSONArray("users")
        val author = (0 until (users?.length() ?: 0)).mapNotNull { users!!.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
            .firstOrNull().orEmpty()
        val code = o.optString("code_url").takeIf { it.startsWith("https://") }.orEmpty()
        val page = o.optString("url").takeIf { it.startsWith("https://") } ?: "$BASE/scripts/$id"
        return StoreScript(
            id, name, o.optString("description").trim().take(500), author.take(80),
            o.optInt("daily_installs"), o.optInt("total_installs"), o.optInt("good_ratings"), o.optInt("ok_ratings"), o.optInt("bad_ratings"),
            o.optString("created_at").take(10), o.optString("code_updated_at").ifBlank { o.optString("updated_at") }.take(10),
            code, page, o.optString("version").take(40), o.optString("license").take(80), o.optBoolean("sensitive"),
        )
    }

    private val ADULT = Regex("(?i)\\b(nsfw|porn\\w*|hentai|xxx|sex|nude|nudity|onlyfans|18\\+|adult|mature|erotic|r34|rule ?34|sleazy)\\b")
    private val BYPASS = Regex("(?i)(bypass|skip|remove|avoid|without)\\W+(the\\W+)?(login|log-in|sign[ -]?in|paywall|age (gate|verification))|(login|paywall|age[ -]?gate)\\W+(bypass|remover|skip)")
    /** Media downloaders (video, music), not tools that only speed up a site's own downloads. */
    private val DOWNLOADER = Regex("(?i)\\bdownloader\\b|\\b(video|audio|music|mp3|mp4|youtube|tiktok|instagram|spotify)\\b.{0,40}\\bdownload|\\bdownload\\b.{0,40}\\b(video|audio|music|mp3|mp4)")

    /** Never in the store: adult content, and scripts that get around logins, paywalls or age checks. */
    fun allowed(s: StoreScript): Boolean {
        if (s.sensitive) return false
        val text = s.name + " " + s.description
        return !ADULT.containsMatchIn(text) && !BYPASS.containsMatchIn(text)
    }

    /** May be featured: allowed, not a downloader, liked by more people than not, and installed by some. */
    fun featurable(s: StoreScript): Boolean =
        allowed(s) && !DOWNLOADER.containsMatchIn(s.name + " " + s.description) && s.good >= 10 && s.good > s.bad * 3 && s.totalInstalls >= 1000

    /** A few standout scripts for the carousel, from what was loaded (best liked first, one per author). */
    fun featured(pool: List<StoreScript>, count: Int = 4): List<StoreScript> =
        pool.filter { featurable(it) }.distinctBy { it.id }.sortedByDescending { it.good }.distinctBy { it.author.ifBlank { it.id.toString() } }.take(count)

    /** Whether something cached at [savedAt] is still fresh at [now]. */
    fun fresh(savedAt: Long, now: Long, hours: Long = CACHE_HOURS): Boolean = savedAt in 1..now && now - savedAt < hours * 3600_000L

    /** "1.2M", "45K", "903": installs as the cards show them. */
    fun short(n: Int): String = when {
        n >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", n / 1_000_000.0).replace(".0M", "M")
        n >= 10_000 -> "${n / 1000}K"
        n >= 1000 -> String.format(java.util.Locale.US, "%.1fK", n / 1000.0).replace(".0K", "K")
        else -> n.coerceAtLeast(0).toString()
    }
}

/** Fetching and keeping listings (files in the app's cache folder, a few hours). */
class StoreClient(private val cacheDir: java.io.File, private val userAgent: String) {
    /** Last answer per address: the HTTP status, or -1 for no connection. */
    val lastStatus = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private fun cacheFile(url: String) = java.io.File(cacheDir.apply { mkdirs() },
        java.security.MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) } + ".json")

    /** The cached copy, if any (fresh or not), and when it was saved. */
    fun cached(url: String): Pair<String, Long>? = cacheFile(url).takeIf { it.exists() }?.let { it.readText() to it.lastModified() }

    /** A fresh cached copy, else the network (blocking: call off the main thread); the stale copy if offline. */
    fun get(url: String, now: Long = System.currentTimeMillis()): String? {
        cached(url)?.let { (text, at) -> if (StoreApi.fresh(at, now)) return text }
        val got = runCatching {
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", userAgent)
            c.setRequestProperty("Accept", "application/json")
            try {
                lastStatus[url] = c.responseCode
                android.util.Log.i("LiquidSurfStore", "${c.responseCode} $url")
                if (c.responseCode == 200) c.inputStream.use { it.readNBytes(2_000_000) }.toString(Charsets.UTF_8) else null
            } finally { c.disconnect() }
        }.onFailure { lastStatus[url] = -1 }.getOrNull()
        if (got != null) { runCatching { cacheFile(url).writeText(got) }; return got }
        return cached(url)?.first
    }
}
