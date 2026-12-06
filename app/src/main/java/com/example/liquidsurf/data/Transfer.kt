package com.example.liquidsurf.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * Import / export of bookmarks and history in the formats Chrome produces:
 *  - Bookmarks: the Netscape `bookmarks.html` (Chrome → Bookmark manager → Export; also inside a
 *    Google Takeout "Chrome" archive).
 *  - History: Takeout's `History.json` / `BrowserHistory.json` ({"Browser History":[{title,url,time_usec}]}),
 *    or this app's own export.
 * A whole Takeout .zip can be imported directly.
 */
data class ImportResult(val bookmarks: Int, val history: Int, val message: String)

// ------------------------------------------------------------------ bookmarks (HTML)

private val ANCHOR = Regex("""<A\s+([^>]*?)>(.*?)</A>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HREF = Regex("""HREF\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
private val ADD_DATE = Regex("""ADD_DATE\s*=\s*"(\d+)"""", RegexOption.IGNORE_CASE)

fun parseBookmarksHtml(html: String): List<Bookmark> = ANCHOR.findAll(html).mapNotNull { m ->
    val attrs = m.groupValues[1]
    val url = HREF.find(attrs)?.groupValues?.get(1)?.let(::unescapeHtml) ?: return@mapNotNull null
    if (!(url.startsWith("http://") || url.startsWith("https://"))) return@mapNotNull null
    val title = unescapeHtml(m.groupValues[2].replace(Regex("<[^>]*>"), "")).trim().ifBlank { url }
    val added = ADD_DATE.find(attrs)?.groupValues?.get(1)?.toLongOrNull()?.times(1000L) ?: 0L
    Bookmark(url, title, added)
}.toList()

fun exportBookmarksHtml(bookmarks: List<Bookmark>): String = buildString {
    append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n")
    append("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n")
    append("<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n")
    append("    <DT><H3>LiquidSurf</H3>\n    <DL><p>\n")
    bookmarks.forEach { b ->
        val secs = if (b.time > 0) b.time / 1000 else System.currentTimeMillis() / 1000
        append("        <DT><A HREF=\"${escapeHtml(b.url)}\" ADD_DATE=\"$secs\">${escapeHtml(b.title)}</A>\n")
    }
    append("    </DL><p>\n</DL><p>\n")
}

private fun escapeHtml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
private fun unescapeHtml(s: String) = s.replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")
    .replace("&#39;", "'").replace("&amp;", "&")

// ------------------------------------------------------------------ history (JSON)

fun parseHistoryJson(text: String): List<HistoryEntry> = runCatching {
    val root = text.trim()
    val arr: JSONArray = if (root.startsWith("[")) JSONArray(root) else {
        val o = JSONObject(root)
        o.optJSONArray("Browser History") ?: o.optJSONArray("history") ?: JSONArray()
    }
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val url = o.optString("url", o.optString("u"))
        if (url.isBlank()) return@mapNotNull null
        val title = o.optString("title", o.optString("t"))
        val time = when {
            o.has("time_usec") -> o.optLong("time_usec") / 1000L      // Chrome Takeout
            o.has("time") -> o.optLong("time")
            else -> o.optLong("d")
        }
        HistoryEntry(url, title, time)
    }
}.getOrDefault(emptyList())

fun exportHistoryJson(history: List<HistoryEntry>): String {
    val arr = JSONArray()
    history.forEach { arr.put(JSONObject().put("url", it.url).put("title", it.title).put("time_usec", it.time * 1000L)) }
    return JSONObject().put("Browser History", arr).toString(2)
}

// ------------------------------------------------------------------ files

private fun looksLikeBookmarks(name: String, text: String) =
    name.endsWith(".html", true) || name.endsWith(".htm", true) || text.contains("NETSCAPE-Bookmark-file", true)

private fun applyFile(name: String, text: String, library: Library, tally: IntArray) {
    if (looksLikeBookmarks(name, text)) {
        tally[0] += library.importBookmarks(parseBookmarksHtml(text))
    } else if (name.endsWith(".json", true)) {
        tally[1] += library.importHistory(parseHistoryJson(text))
    }
}

/** Import a bookmarks .html, a history .json, or a Takeout .zip chosen by the user. */
fun importFromUri(context: Context, uri: Uri, library: Library): ImportResult {
    val tally = IntArray(2)
    return runCatching {
        val name = (uri.lastPathSegment ?: "").substringAfterLast('/').lowercase()
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Couldn't open the file")
        val isZip = bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        if (isZip) {
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val n = e.name.lowercase()
                    val wanted = !e.isDirectory && (n.endsWith("bookmarks.html") || n.endsWith("history.json") || n.endsWith("browserhistory.json"))
                    if (wanted) {
                        val out = ByteArrayOutputStream()
                        zip.copyTo(out)
                        applyFile(n, out.toString("UTF-8"), library, tally)
                    }
                }
            }
        } else {
            applyFile(name, String(bytes, Charsets.UTF_8), library, tally)
        }
        if (tally[0] == 0 && tally[1] == 0) ImportResult(0, 0, "Nothing new found in that file")
        else ImportResult(tally[0], tally[1], "Imported ${tally[0]} bookmarks and ${tally[1]} history entries")
    }.getOrElse { ImportResult(0, 0, "Import failed: ${it.message}") }
}

fun writeText(context: Context, uri: Uri, text: String): Boolean = runCatching {
    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
}.getOrDefault(false)
