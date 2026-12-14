package com.example.liquidsurf.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** A site (or a page on a site) offered while adding a favorite. */
class SiteHint(val url: String, val title: String, val sub: String)

/**
 * "<site> <name>" shortcuts: typing `github enes-github` offers github.com/enes-github, `youtube linus`
 * offers the channels people search for, `reddit android` offers r/android … Each candidate is checked on
 * the web first, so only pages that really exist are shown.
 */
private class Template(val names: List<String>, val label: String, val build: (String) -> List<String>)

private fun slug(s: String) = s.trim().lowercase().replace(Regex("\\s+"), "")
private fun dash(s: String) = s.trim().lowercase().replace(Regex("\\s+"), "-")

private val TEMPLATES = listOf(
    Template(listOf("github", "gh"), "GitHub") { n -> listOf("https://github.com/${dash(n)}", "https://github.com/${slug(n)}").distinct() },
    Template(listOf("youtube", "yt"), "YouTube") { n -> listOf("https://www.youtube.com/@${slug(n)}") },
    Template(listOf("twitter", "x"), "X") { n -> listOf("https://x.com/${slug(n)}") },
    Template(listOf("instagram", "insta", "ig"), "Instagram") { n -> listOf("https://www.instagram.com/${slug(n)}/") },
    Template(listOf("tiktok"), "TikTok") { n -> listOf("https://www.tiktok.com/@${slug(n)}") },
    Template(listOf("twitch"), "Twitch") { n -> listOf("https://www.twitch.tv/${slug(n)}") },
    Template(listOf("reddit"), "Reddit") { n -> listOf("https://www.reddit.com/r/${slug(n)}/", "https://www.reddit.com/user/${slug(n)}/") },
    Template(listOf("linkedin"), "LinkedIn") { n -> listOf("https://www.linkedin.com/in/${dash(n)}/", "https://www.linkedin.com/company/${dash(n)}/") },
    Template(listOf("medium"), "Medium") { n -> listOf("https://medium.com/@${slug(n)}") },
    Template(listOf("facebook", "fb"), "Facebook") { n -> listOf("https://www.facebook.com/${slug(n)}") },
    Template(listOf("telegram", "tg"), "Telegram") { n -> listOf("https://t.me/${slug(n)}") },
    Template(listOf("pinterest"), "Pinterest") { n -> listOf("https://www.pinterest.com/${slug(n)}/") },
    Template(listOf("wikipedia", "wiki"), "Wikipedia") { n -> listOf("https://en.wikipedia.org/wiki/" + n.trim().replace(Regex("\\s+"), "_").replaceFirstChar { it.uppercase() }) },
    Template(listOf("npm"), "npm") { n -> listOf("https://www.npmjs.com/package/${slug(n)}") },
    Template(listOf("pypi"), "PyPI") { n -> listOf("https://pypi.org/project/${slug(n)}/") },
    Template(listOf("stackoverflow", "so"), "Stack Overflow") { n -> listOf("https://stackoverflow.com/search?q=" + java.net.URLEncoder.encode(n.trim(), "UTF-8")) },
)

private fun exists(url: String): Boolean = runCatching {
    val c = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 2500; readTimeout = 2500; instanceFollowRedirects = true; requestMethod = "GET"
        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
        setRequestProperty("Cookie", "CONSENT=YES+1; SOCS=CAI")
    }
    val code = c.responseCode
    c.disconnect()
    code < 400 || code == 403 || code == 429       // some sites turn bots away but the page is there
}.getOrDefault(false)

/** Suggestions for what's typed in the favorite's Address field. */
suspend fun favSuggestions(q: String, lib: com.example.liquidsurf.data.Library): List<SiteHint> = coroutineScope {
    val text = q.trim()
    if (text.length < 2 || text.contains("://") && text.length > 12 && text.substringAfter("://").contains("/")) return@coroutineScope emptyList()
    val out = ArrayList<SiteHint>()

    // 1) "<site> <name>" → a page on that site (checked first, listed first).
    val parts = text.split(Regex("\\s+"), limit = 2)
    val tpl = if (parts.size == 2 && parts[1].isNotBlank()) TEMPLATES.firstOrNull { parts[0].lowercase() in it.names } else null
    if (tpl != null) {
        val rest = parts[1]
        // The names people search for: what you typed, plus what Google completes it to ("linus" → "linus tech tips").
        val names = LinkedHashSet<String>().apply {
            add(rest)
            if (tpl.label in listOf("YouTube", "Instagram", "TikTok", "X", "Twitch", "GitHub", "Reddit", "LinkedIn", "Medium", "Facebook")) {
                fetchSuggestions("${tpl.label.lowercase()} $rest").first.forEach { s ->
                    val n = s.lowercase().removePrefix(tpl.label.lowercase()).trim()
                    if (n.isNotBlank() && n.length <= 40) add(n)
                }
            }
        }.take(5)
        val checks = names.flatMap { n -> tpl.build(n).map { u -> n to u } }.distinctBy { it.second }.take(8).map { (n, u) ->
            async(Dispatchers.IO) { if (exists(u)) SiteHint(u, "${n.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }} · ${tpl.label}", u.removePrefix("https://").removePrefix("www.")) else null }
        }.awaitAll().filterNotNull()
        out.addAll(checks.take(4))
    }

    // 2) Sites: yours, popular ones, and Google's website suggestions.
    val first = text.substringBefore(' ')
    val local = localSuggestions(lib.bookmarks, lib.history, first).filterIsInstance<Suggest.Site>()
    val popular = popularSites(first)
    val nav = if (first.length >= 2) fetchSuggestions(first).second.map { Suggest.Site("https://$it", it, "") } else emptyList()
    val seen = HashSet(out.map { runCatching { java.net.URI(it.url).host.removePrefix("www.") }.getOrDefault("") })
    (popular + local + nav).forEach {
        if (out.size < 6 && it.host !in seen) { seen.add(it.host); out.add(SiteHint(it.url, if (it.title.isNotBlank()) it.title else it.host, it.host)) }
    }
    out.take(6)
}

/** The helper under the Address field: tap a row to fill in the address (and the name, if it's empty). */
@Composable
fun FavSuggestions(typed: String, onPick: (SiteHint) -> Unit) {
    val c = AppTheme.colors
    val lib = LocalStore.current.library
    var hints by remember { mutableStateOf<List<SiteHint>>(emptyList()) }
    LaunchedEffect(typed) {
        if (typed.isBlank()) { hints = emptyList(); return@LaunchedEffect }
        delay(260)
        hints = runCatching { favSuggestions(typed, lib) }.getOrDefault(emptyList())
    }
    val shown = hints.filter { it.url.removePrefix("https://").removePrefix("www.").trimEnd('/') != typed.trim().removePrefix("https://").removePrefix("www.").trimEnd('/') }
    if (shown.isEmpty()) return
    Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))) {
        shown.forEach { h ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(h) }.padding(horizontal = 4.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SiteIcon(h.url, Modifier.size(28.dp), corner = 8.dp, iconPadding = 4.dp)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    androidx.compose.material3.Text(h.title, style = AppTheme.type.callout.copy(fontWeight = FontWeight.Medium), color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(h.sub, style = AppTheme.type.footnote, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
