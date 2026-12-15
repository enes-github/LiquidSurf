package com.example.liquidsurf.web

import org.json.JSONArray
import org.json.JSONObject

/** A search shortcut: "!w istanbul" searches Wikipedia. [template] holds %s where the words go. */
data class Bang(val keyword: String, val name: String, val template: String, val own: Boolean = false)

/** A query that names a shortcut: which one, the words left, and the address to open. */
data class BangMatch(val bang: Bang, val terms: String, val url: String)

/**
 * Search shortcuts ("bangs"): a "!keyword" at the start or the end of what you type searches that site instead of
 * your search engine. Your own shortcuts (Settings → Search) come first, then the built-in ones.
 */
object Bangs {
    /** The app's language (two letters), for the shortcuts that have a language (Wikipedia, Translate). */
    @Volatile var lang: String = "en"
    @Volatile var custom: List<Bang> = emptyList()

    val builtIn: List<Bang> get() = listOf(
        Bang("w", "Wikipedia", "https://$lang.wikipedia.org/w/index.php?search=%s"),
        Bang("yt", "YouTube", "https://www.youtube.com/results?search_query=%s"),
        Bang("m", "Maps", "https://www.google.com/maps/search/%s"),
        Bang("g", "Google", "https://www.google.com/search?q=%s"),
        Bang("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
        Bang("b", "Bing", "https://www.bing.com/search?q=%s"),
        Bang("a", "Amazon", "https://www.amazon.com/s?k=%s"),
        Bang("tr", "Google Translate", "https://translate.google.com/?sl=auto&tl=$lang&op=translate&text=%s"),
        Bang("lt", "LiquidTube", "https://yilansoft.com/liquidtube/webplayer/search?q=%s"),
        Bang("gi", "Google Images", "https://www.google.com/search?tbm=isch&q=%s"),
        Bang("n", "Google News", "https://news.google.com/search?q=%s"),
        Bang("r", "Reddit", "https://www.reddit.com/search/?q=%s"),
        Bang("gh", "GitHub", "https://github.com/search?q=%s"),
        Bang("so", "Stack Overflow", "https://stackoverflow.com/search?q=%s"),
        Bang("imdb", "IMDb", "https://www.imdb.com/find/?q=%s"),
        Bang("wt", "Wiktionary", "https://$lang.wiktionary.org/w/index.php?search=%s"),
        Bang("osm", "OpenStreetMap", "https://www.openstreetmap.org/search?query=%s"),
        Bang("wa", "Wolfram Alpha", "https://www.wolframalpha.com/input?i=%s"),
        Bang("e", "eBay", "https://www.ebay.com/sch/i.html?_nkw=%s"),
        Bang("x", "X", "https://x.com/search?q=%s"),
    )

    val all: List<Bang> get() {
        val mine = custom
        val taken = mine.map { it.keyword }.toSet()
        return mine + builtIn.filter { it.keyword !in taken }
    }

    private val KEYWORD = Regex("^[a-z0-9]{1,12}$")

    fun validKeyword(k: String) = KEYWORD.matches(k)

    /** A shortcut's address: an http(s) address with %s in it (where the search goes). */
    fun validTemplate(t: String): Boolean {
        val s = t.trim()
        if (!s.contains("%s") || s.length > 500) return false
        val probe = s.replace("%s", "x")
        return isWebUrl(probe) && (probe.startsWith("https://") || probe.startsWith("http://"))
    }

    /** "!w istanbul", "istanbul !w", "!W": the shortcut and the words; null when there is none. */
    fun match(query: String, list: List<Bang> = all): BangMatch? {
        val q = query.trim()
        if (q.length < 2 || !q.contains('!')) return null
        val parts = q.split(Regex("\\s+"))
        val (token, rest) = when {
            parts.first().startsWith("!") -> parts.first() to parts.drop(1)
            parts.last().startsWith("!") -> parts.last() to parts.dropLast(1)
            else -> return null
        }
        val key = token.drop(1).lowercase()
        if (!validKeyword(key)) return null
        val bang = list.firstOrNull { it.keyword == key } ?: return null
        val terms = rest.joinToString(" ")
        return BangMatch(bang, terms, url(bang, terms))
    }

    /** The address for [terms]: the words encoded into the template, or the site itself when there are none. */
    fun url(bang: Bang, terms: String): String {
        if (terms.isBlank()) return runCatching {
            val u = java.net.URI(bang.template.replace("%s", ""))
            "${u.scheme}://${u.host}/"
        }.getOrDefault(bang.template.replace("%s", ""))
        val enc = java.net.URLEncoder.encode(terms, "UTF-8").replace("+", "%20")
        return bang.template.replace("%s", enc)
    }

    fun encode(list: List<Bang>): String = JSONArray().apply {
        list.forEach { put(JSONObject().put("k", it.keyword).put("n", it.name).put("u", it.template)) }
    }.toString()

    /** Your shortcuts as stored or synced; anything that isn't a valid keyword and address is left out. */
    fun decode(raw: String?): List<Bang> = runCatching {
        val a = JSONArray(raw?.takeIf { it.isNotBlank() } ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val k = o.optString("k").lowercase()
            val u = o.optString("u").trim()
            val n = o.optString("n").trim().take(40).ifBlank { k }
            if (validKeyword(k) && validTemplate(u)) Bang(k, n, u, own = true) else null
        }.distinctBy { it.keyword }.take(50)
    }.getOrDefault(emptyList())
}
