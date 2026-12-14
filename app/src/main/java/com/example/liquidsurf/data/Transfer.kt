package com.example.liquidsurf.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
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

private val TOKEN = Regex("""<H3[^>]*>(.*?)</H3>|<DL[^>]*>|</DL>|<A\s+([^>]*?)>(.*?)</A>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
/** HREF="…", HREF='…' or a bare HREF=…, as different exporters write it. */
private val HREF = Regex("""HREF\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))""", RegexOption.IGNORE_CASE)
private val ADD_DATE = Regex("""ADD_DATE\s*=\s*"(\d+)"""", RegexOption.IGNORE_CASE)
/** The wrappers browsers put around everything: not folders anyone made. */
private val ROOTS = setOf("bookmarks bar", "other bookmarks", "mobile bookmarks", "bookmarks", "liquidsurf", "bookmarks toolbar", "favorites bar")

/** Folders are one level here: whatever is nested deeper stays in the outer folder. */
fun parseBookmarksHtml(html: String): List<Bookmark> {
    val out = ArrayList<Bookmark>()
    val inside = ArrayList<String?>()
    var heading: String? = null
    fun text(raw: String) = unescapeHtml(raw.replace(Regex("<[^>]*>"), "")).trim()
    for (m in TOKEN.findAll(html)) {
        val token = m.value.uppercase()
        when {
            token.startsWith("<H3") -> heading = text(m.groupValues[1])
            // Browser wrappers ("Bookmarks bar", "LiquidSurf") are only the outer lists; deeper down such a name is a real folder.
            token.startsWith("<DL") -> { inside.add(heading?.takeIf { (inside.size > 1 || it.lowercase() !in ROOTS) && it.isNotEmpty() }); heading = null }
            token.startsWith("</DL") -> inside.removeLastOrNull()
            else -> {
                val attrs = m.groupValues[2]
                val url = HREF.find(attrs)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.let(::unescapeHtml) ?: continue
                if (!com.example.liquidsurf.web.isWebUrl(url)) continue
                val added = ADD_DATE.find(attrs)?.groupValues?.get(1)?.toLongOrNull()?.times(1000L) ?: 0L
                out += Bookmark(url, text(m.groupValues[3]).ifBlank { url }, added, inside.firstOrNull { it != null })
            }
        }
    }
    return out
}

fun exportBookmarksHtml(bookmarks: List<Bookmark>): String = buildString {
    append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n")
    append("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n")
    append("<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n")
    append("    <DT><H3>LiquidSurf</H3>\n    <DL><p>\n")
    fun line(b: Bookmark, indent: String) {
        val secs = if (b.time > 0) b.time / 1000 else System.currentTimeMillis() / 1000
        append("$indent<DT><A HREF=\"${escapeHtml(b.url)}\" ADD_DATE=\"$secs\">${escapeHtml(b.title)}</A>\n")
    }
    bookmarks.filter { it.folder.isNullOrEmpty() }.forEach { line(it, "        ") }
    bookmarks.filter { !it.folder.isNullOrEmpty() }.groupBy { it.folder!! }.forEach { (name, list) ->
        append("        <DT><H3>${escapeHtml(name)}</H3>\n        <DL><p>\n")
        list.forEach { line(it, "            ") }
        append("        </DL><p>\n")
    }
    append("    </DL><p>\n</DL><p>\n")
}

private fun escapeHtml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
private val NUMERIC_ENTITY = Regex("&#(?:[xX]([0-9a-fA-F]{1,6})|([0-9]{1,7}));")

private fun unescapeHtml(s: String) = s.replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")
    .replace("&nbsp;", " ")
    .replace(NUMERIC_ENTITY) { m ->
        val code = m.groupValues[1].takeIf { it.isNotEmpty() }?.toIntOrNull(16) ?: m.groupValues[2].toIntOrNull()
        if (code != null && Character.isValidCodePoint(code) && code != 0) String(Character.toChars(code)) else m.value
    }
    .replace("&amp;", "&")      // last, so "&amp;lt;" stays the text "&lt;"

// ------------------------------------------------------------------ history (JSON)

fun parseHistoryJson(text: String): List<HistoryEntry> = runCatching {
    // Files saved on Windows often start with a byte-order mark.
    val root = text.trim().removePrefix("﻿").trim()
    val arr: JSONArray = if (root.startsWith("[")) JSONArray(root) else {
        val o = JSONObject(root)
        o.optJSONArray("Browser History") ?: o.optJSONArray("history") ?: JSONArray()
    }
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val url = o.optString("url", o.optString("u"))
        // History opens what it lists: web pages only.
        if (!com.example.liquidsurf.web.isWebUrl(url)) return@mapNotNull null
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

/** What an import file holds, parsed but not yet added to the library. */
class ParsedImport(val bookmarks: List<Bookmark>, val history: List<HistoryEntry>)

/** Files bigger than this inside an export are not bookmarks or history. */
private const val MAX_FILE = 80 * 1024 * 1024

/** All the bookmark and history files of one archive together. */
private const val MAX_TOTAL = 160L * 1024 * 1024

/** The rest of [input] as text, or null if it is larger than [MAX_FILE]. */
private fun readCapped(input: InputStream): String? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) return out.toString("UTF-8")
        if (out.size() + n > MAX_FILE) return null
        out.write(buffer, 0, n)
    }
}

private fun isReadingList(name: String) =
    listOf("reading", "okuma", "leseliste", "lectura").any { name.substringAfterLast('/').contains(it, ignoreCase = true) }

/**
 * Parse a bookmarks .html, a history .json, or a Takeout .zip. Files are recognised by what is inside them,
 * not by their names (Takeout names them in the account's language), and a zip is read one entry at a
 * time so a large export never has to fit in memory.
 */
fun readImport(source: InputStream): ParsedImport {
    val input = BufferedInputStream(source)
    input.mark(4)
    val isZip = input.read() == 'P'.code && input.read() == 'K'.code
    input.reset()
    val bookmarks = ArrayList<Bookmark>()
    val history = ArrayList<HistoryEntry>()
    fun take(text: String, strict: Boolean) {
        val head = text.take(4096)
        if (head.contains("NETSCAPE-Bookmark-file", ignoreCase = true)) bookmarks.addAll(parseBookmarksHtml(text))
        // Inside a zip only Chrome's history layout counts; other JSON files may also mention addresses.
        else if (!strict || text.contains("\"Browser History\"")) {
            val first = head.removePrefix("﻿").trimStart().firstOrNull()
            if (first == '{' || first == '[') history.addAll(parseHistoryJson(text))
            else if (!strict) bookmarks.addAll(parseBookmarksHtml(text))
        }
    }
    if (isZip) {
        ZipInputStream(input).use { zip ->
            // Each file is capped, and so is what is read in all: a crafted archive can't fill the memory.
            var total = 0L
            while (total < MAX_TOTAL) {
                val e = zip.nextEntry ?: break
                val n = e.name.lowercase()
                if (e.isDirectory || !(n.endsWith(".html") || n.endsWith(".htm") || n.endsWith(".json")) || isReadingList(n)) continue
                readCapped(zip)?.let { total += it.length; take(it, strict = true) }
            }
        }
    } else {
        take(readCapped(input) ?: error("The file is too large"), strict = false)
    }
    return ParsedImport(bookmarks, history)
}

/** Import the chosen file: reading happens in the background, the library is updated on the calling thread. */
suspend fun importFromUri(context: Context, uri: Uri, library: Library): ImportResult = runCatching {
    val parsed = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { readImport(it) } ?: error("Couldn't open the file")
    }
    val b = library.importBookmarks(parsed.bookmarks)
    val h = library.importHistory(parsed.history)
    if (b == 0 && h == 0) ImportResult(0, 0, "Nothing new found in that file")
    else ImportResult(b, h, "Imported $b bookmarks and $h history entries")
}.getOrElse { ImportResult(0, 0, "Import failed: ${it.message}") }

fun writeText(context: Context, uri: Uri, text: String): Boolean = runCatching {
    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
}.getOrDefault(false)
