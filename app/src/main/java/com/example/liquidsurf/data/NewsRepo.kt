package com.example.liquidsurf.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

/** One headline from the news feed. [image] is a picture URL when the provider supplies one. */
data class NewsItem(
    val title: String, val link: String, val source: String, val sourceUrl: String, val time: Long,
    val image: String = "",
)

/** A news source. [feeds] maps a language code (en/tr/de/es) to that edition's RSS address. */
class NewsProvider(val id: String, val name: String, val home: String, val feeds: Map<String, String>)

/** What to fetch: which provider, in which language, which topics, how many stories. */
data class NewsConfig(
    val lang: String, val provider: String, val topics: List<String>, val count: Int,
    /** Keywords from the user's own browsing (computed on-device) for the "For You" topic. */
    val interests: List<String> = emptyList(),
)

object NewsProviders {
    val all = listOf(
        NewsProvider("google", "Google News", "https://news.google.com", mapOf("en" to "", "tr" to "", "de" to "", "es" to "")),
        NewsProvider("bbc", "BBC", "https://www.bbc.com", mapOf(
            "en" to "https://feeds.bbci.co.uk/news/rss.xml",
            "tr" to "https://feeds.bbci.co.uk/turkce/rss.xml",
            "es" to "https://feeds.bbci.co.uk/mundo/rss.xml",
        )),
        NewsProvider("dw", "Deutsche Welle", "https://www.dw.com", mapOf(
            "de" to "https://rss.dw.com/rdf/rss-de-all",
            "en" to "https://rss.dw.com/rdf/rss-en-all",
            "es" to "https://rss.dw.com/rdf/rss-sp-all",
        )),
        NewsProvider("tagesschau", "Tagesschau", "https://www.tagesschau.de", mapOf("de" to "https://www.tagesschau.de/index~rss2.xml")),
        NewsProvider("elpais", "EL PAÍS", "https://elpais.com", mapOf("es" to "https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/portada")),
        NewsProvider("hurriyet", "Hürriyet", "https://www.hurriyet.com.tr", mapOf("tr" to "https://www.hurriyet.com.tr/rss/anasayfa")),
        NewsProvider("sabah", "Sabah", "https://www.sabah.com.tr", mapOf("tr" to "https://www.sabah.com.tr/rss/anasayfa.xml")),
    )

    fun forLanguage(lang: String) = all.filter { lang in it.feeds }
    fun byId(id: String) = all.firstOrNull { it.id == id }

    /** Google News topic ids offered in settings (in this order). */
    val topics = listOf("FORYOU", "TOP", "WORLD", "NATION", "BUSINESS", "TECHNOLOGY", "ENTERTAINMENT", "SPORTS", "SCIENCE", "HEALTH")
}

/**
 * Top stories for the Start Page — from the chosen provider, in the chosen language, cached ten
 * minutes per configuration. No account or key needed.
 */
object NewsRepo {
    private val cache = HashMap<NewsConfig, Pair<Long, List<NewsItem>>>()

    suspend fun load(cfg: NewsConfig, force: Boolean = false): List<NewsItem> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cache[cfg]?.let { (at, items) -> if (!force && now - at < 10 * 60_000L) return@withContext items }
        val provider = NewsProviders.byId(cfg.provider)?.takeIf { cfg.lang in it.feeds } ?: NewsProviders.all.first()
        val items = runCatching {
            if (provider.id == "google") loadGoogle(cfg) else fetch(provider, provider.feeds.getValue(cfg.lang))
        }.getOrDefault(emptyList()).distinctBy { it.link }.distinctBy { it.title }.take(cfg.count)
        if (items.isNotEmpty()) cache[cfg] = now to items
        items.ifEmpty { cache[cfg]?.second ?: emptyList() }
    }

    private suspend fun loadGoogle(cfg: NewsConfig): List<NewsItem> = coroutineScope {
        val (hl, gl) = when (cfg.lang) {
            "tr" -> "tr" to "TR"
            "de" -> "de" to "DE"
            "es" -> "es" to "ES"
            else -> "en-US" to "US"
        }
        val ceid = "$gl:${cfg.lang}"
        val topics = cfg.topics.ifEmpty { listOf("TOP") }.take(6)
        val urls = ArrayList<String>()
        for (t in topics) when (t) {
            "TOP" -> urls.add("https://news.google.com/rss?hl=$hl&gl=$gl&ceid=$ceid")
            // "For You": news searches for the topics the user actually reads about (from their own history).
            "FORYOU" -> cfg.interests.take(3).forEach { q ->
                urls.add("https://news.google.com/rss/search?q=${java.net.URLEncoder.encode(q, "UTF-8")}&hl=$hl&gl=$gl&ceid=$ceid")
            }
            else -> urls.add("https://news.google.com/rss/headlines/section/topic/$t?hl=$hl&gl=$gl&ceid=$ceid")
        }
        if (urls.isEmpty()) urls.add("https://news.google.com/rss?hl=$hl&gl=$gl&ceid=$ceid")
        val lists = urls.map { url ->
            async { runCatching { fetch(NewsProviders.all.first(), url) }.getOrDefault(emptyList()) }
        }.awaitAll()
        // Interleave topics so every chosen topic shows up near the top.
        val out = ArrayList<NewsItem>()
        var i = 0
        while (lists.any { i < it.size }) { lists.forEach { l -> l.getOrNull(i)?.let(out::add) }; i++ }
        out
    }

    private fun fetch(provider: NewsProvider, url: String): List<NewsItem> {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000; readTimeout = 10000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
        }
        return c.inputStream.use { parse(it, provider) }
    }

    private val rfc822 = ThreadLocal.withInitial { SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US) }
    private val iso = ThreadLocal.withInitial { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US) }

    private fun parseDate(s: String): Long =
        runCatching { rfc822.get()!!.parse(s)?.time }.getOrNull()
            ?: runCatching { iso.get()!!.parse(s)?.time }.getOrNull() ?: 0L

    private fun parse(input: java.io.InputStream, provider: NewsProvider): List<NewsItem> {
        val parser = android.util.Xml.newPullParser()
        parser.setInput(input, null)
        val out = ArrayList<NewsItem>()
        var inItem = false
        var title = ""; var link = ""; var source = ""; var sourceUrl = ""; var date = 0L; var image = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "item" -> { inItem = true; title = ""; link = ""; source = ""; sourceUrl = ""; date = 0L; image = "" }
                    "title" -> if (inItem) title = parser.nextText().trim()
                    "link" -> if (inItem) link = parser.nextText().trim()
                    "pubDate", "dc:date" -> if (inItem) date = parseDate(parser.nextText().trim())
                    "source" -> if (inItem) { sourceUrl = parser.getAttributeValue(null, "url") ?: ""; source = parser.nextText().trim() }
                    "media:thumbnail", "media:content", "enclosure" -> if (inItem && image.isEmpty()) {
                        val u = parser.getAttributeValue(null, "url") ?: ""
                        val type = (parser.getAttributeValue(null, "type") ?: parser.getAttributeValue(null, "medium") ?: "image").lowercase()
                        if (u.startsWith("http") && type.startsWith("image")) image = u
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == "item" && inItem) {
                    inItem = false
                    val clean = if (source.isNotEmpty()) title.removeSuffix(" - $source") else title
                    if (clean.isNotBlank() && link.isNotBlank()) {
                        out.add(
                            NewsItem(
                                clean, link,
                                source.ifBlank { provider.name }, sourceUrl.ifBlank { provider.home },
                                date, image,
                            ),
                        )
                    }
                }
            }
            event = parser.next()
        }
        return out
    }
}
