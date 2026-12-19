package com.example.liquidsurf.data

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * A highlight (and its note) on a page: the exact words, a little of the text just before and after them (to find the
 * right place when the words appear more than once, and again after the page changed a little), a colour 0..3.
 * Synced as kind "ls.highlight", value {u, x, p, s, c, n, t}.
 */
data class Highlight(
    val id: String, val url: String, val text: String, val prefix: String, val suffix: String,
    val color: Int, val note: String, val time: Long,
)

object Highlights {
    const val KIND = "ls.highlight"
    const val CONTEXT = 32
    const val MAX_TEXT = 1000
    const val MAX_NOTE = 2000
    /** Yellow, green, blue, pink. */
    val COLORS = listOf(0xFFFFE066.toInt(), 0xFFB2F2BB.toInt(), 0xFFA5D8FF.toInt(), 0xFFFFC9DE.toInt())

    val all = mutableStateListOf<Highlight>()
    private var prefs: SharedPreferences? = null
    private const val KEY = "highlights"

    fun init(p: SharedPreferences) {
        prefs = p
        all.clear()
        all.addAll(decode(p.getString(KEY, null)))
    }

    /** The page a highlight belongs to: the address without its #fragment or a trailing slash, host in lowercase. */
    fun pageKey(url: String): String {
        val noFrag = url.substringBefore('#')
        val u = runCatching { java.net.URI(noFrag) }.getOrNull() ?: return noFrag.trimEnd('/')
        val host = u.host?.lowercase() ?: return noFrag.trimEnd('/')
        val port = if (u.port != -1) ":${u.port}" else ""
        val rest = noFrag.substringAfter("://").substringAfter('/', "")
        return "${u.scheme?.lowercase()}://$host$port/${rest}".trimEnd('/')
    }

    fun forPage(url: String): List<Highlight> { val k = pageKey(url); return all.filter { it.url == k } }

    /** Highlights grouped by page, newest page first. */
    fun byPage(): List<Pair<String, List<Highlight>>> =
        all.groupBy { it.url }.toList().sortedByDescending { (_, l) -> l.maxOf { it.time } }

    fun add(h: Highlight): Highlight? {
        val c = clean(h) ?: return null
        all.removeAll { it.id == c.id }
        all.add(c)
        save()
        return c
    }

    fun update(id: String, color: Int? = null, note: String? = null) {
        val i = all.indexOfFirst { it.id == id }
        if (i < 0) return
        all[i] = all[i].copy(color = color?.coerceIn(0, 3) ?: all[i].color, note = note?.take(MAX_NOTE) ?: all[i].note, time = System.currentTimeMillis())
        save()
    }

    fun remove(id: String) { if (all.removeAll { it.id == id }) save() }

    private fun save() { prefs?.edit()?.putString(KEY, encode(all))?.apply() }

    /** A highlight fit to keep: a web page, some words, sizes within bounds, a colour 0..3. */
    fun clean(h: Highlight): Highlight? {
        val text = h.text.trim()
        if (text.length < 2 || text.length > MAX_TEXT || h.id.isBlank() || h.id.length > 64) return null
        if (!com.example.liquidsurf.web.isWebUrl(h.url)) return null
        return h.copy(url = pageKey(h.url), text = text, prefix = h.prefix.takeLast(CONTEXT), suffix = h.suffix.take(CONTEXT),
            color = h.color.coerceIn(0, 3), note = h.note.take(MAX_NOTE))
    }

    fun value(h: Highlight): JSONObject = JSONObject().put("u", h.url).put("x", h.text).put("p", h.prefix).put("s", h.suffix)
        .put("c", h.color).put("n", h.note).put("t", h.time)

    fun fromValue(id: String, v: JSONObject?): Highlight? {
        v ?: return null
        return clean(Highlight(id, v.optString("u"), v.optString("x"), v.optString("p"), v.optString("s"), v.optInt("c"), v.optString("n"), v.optLong("t")))
    }

    internal fun encode(list: List<Highlight>): String = JSONArray().apply { list.forEach { put(value(it).put("id", it.id)) } }.toString()

    internal fun decode(raw: String?): List<Highlight> = runCatching {
        val a = JSONArray(raw ?: "[]")
        (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { fromValue(it.optString("id"), it) } }.distinctBy { it.id }
    }.getOrDefault(emptyList())

    /** Takes back a backup's highlights; one that is also here keeps the newer of the two. */
    fun restoreBackup(list: List<Highlight>) {
        for (h in list.mapNotNull(::clean)) {
            val i = all.indexOfFirst { it.id == h.id }
            if (i < 0) all.add(h) else if (h.time > all[i].time) all[i] = h
        }
        save()
    }

    /** Records from other devices: added, changed or deleted here. */
    fun applySync(records: List<JSONObject>) {
        if (records.isEmpty()) return
        for (r in records) {
            val id = r.optString("key")
            if (r.optBoolean("deleted")) { all.removeAll { it.id == id }; continue }
            val h = fromValue(id, r.optJSONObject("value")) ?: continue
            val i = all.indexOfFirst { it.id == id }
            if (i >= 0) all[i] = h else all.add(h)
        }
        save()
    }

    // ---- finding a highlight in a page's text (the page's script does the same) ----

    /** Text with every run of white space as one space, trimmed. */
    fun collapse(s: String): String = s.replace(Regex("\\s+"), " ").trim()

    /**
     * Where [h]'s words are in [page] (both compared with white space collapsed): every place they appear is scored by
     * how much of the text just before and after matches, and the best one wins (the first on a tie). Null when the
     * words are gone from the page.
     */
    fun anchor(page: String, h: Highlight): IntRange? {
        val text = collapse(page)
        val words = collapse(h.text)
        if (words.isEmpty()) return null
        val pre = collapse(h.prefix); val suf = collapse(h.suffix)
        var best: IntRange? = null
        var bestScore = -1
        var at = text.indexOf(words)
        while (at >= 0) {
            val before = text.substring(0, at).trimEnd()
            val after = text.substring(at + words.length).trimStart()
            val score = commonSuffix(before, pre.trimEnd()) + commonPrefix(after, suf.trimStart())
            if (score > bestScore) { bestScore = score; best = at until at + words.length }
            at = text.indexOf(words, at + 1)
        }
        return best
    }

    private fun commonPrefix(a: String, b: String): Int { var i = 0; while (i < a.length && i < b.length && a[i] == b[i]) i++; return i }
    private fun commonSuffix(a: String, b: String): Int { var i = 0; while (i < a.length && i < b.length && a[a.length - 1 - i] == b[b.length - 1 - i]) i++; return i }
}
