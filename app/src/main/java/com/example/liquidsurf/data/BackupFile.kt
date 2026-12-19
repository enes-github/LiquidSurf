package com.example.liquidsurf.data

import com.example.liquidsurf.web.ChromeExtensions
import com.example.liquidsurf.web.HiddenItems
import com.example.liquidsurf.web.UserScript
import com.example.liquidsurf.web.UserScripts
import com.example.liquidsurf.web.isWebUrl
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

/** The open tabs a backup holds: ordinary, pinned and grouped ones in their order, and which was in front. */
data class BackupTabs(
    val tabs: List<SavedTab> = emptyList(), val groups: List<SavedGroup> = emptyList(), val selected: Int = 0,
    /** Tabs set aside for not being used ("older tabs"). */
    val older: List<SavedTab> = emptyList(),
)

/** A Chrome extension in a backup: its files as a zip, its switches and what it stored. */
class BackupExtension(
    val url: String, val enabled: Boolean, val allowPrivate: Boolean, val offSites: Set<String>,
    val files: Map<String, ByteArray>, val values: JSONObject,
)

/** A user script in a backup, with the values it stored. */
class BackupScript(val script: UserScript, val values: JSONObject)

/**
 * Everything a backup brings back. What is never in one: private tabs, cookies and website sign-ins, saved passwords,
 * the password sync key and the account's own token.
 */
class BackupContent(
    val at: Long = 0L,
    val settings: Map<String, JSONObject> = emptyMap(),
    /** Settings of this app that don't sync (see [AppSettings.ownSettings]). */
    val own: Map<String, Any> = emptyMap(),
    val bookmarks: List<Bookmark> = emptyList(),
    val folders: List<String> = emptyList(),
    val reading: List<Bookmark> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val favorites: List<Favorite> = emptyList(),
    val dismissed: List<String> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    val hidden: Map<String, List<String>> = emptyMap(),
    /** Watched pages: address and title. */
    val watched: List<Pair<String, String>> = emptyList(),
    val scripts: List<BackupScript> = emptyList(),
    val extensions: List<BackupExtension> = emptyList(),
    val tabs: BackupTabs = BackupTabs(),
    /** Names of extensions too big to fit. */
    val leftOut: List<String> = emptyList(),
) {
    fun madeAt(time: Long) = BackupContent(time, settings, own, bookmarks, folders, reading, history, favorites, dismissed, highlights, hidden, watched, scripts, extensions, tabs, leftOut)

    /** Nothing of the user's own in it: not worth a place among the kept backups. */
    val isEmpty: Boolean get() = bookmarks.isEmpty() && reading.isEmpty() && history.isEmpty() && favorites.isEmpty() && highlights.isEmpty() &&
        hidden.isEmpty() && watched.isEmpty() && scripts.isEmpty() && extensions.isEmpty() && tabs.tabs.isEmpty() && tabs.older.isEmpty()
}

/**
 * The backup file: JSON, the same online and on the phone. Reading one treats it as a stranger's file: everything is
 * checked into a [BackupContent] before anything here changes, so a damaged or foreign file changes nothing.
 * Only web addresses, only values the settings accept, no file paths of its own choosing.
 */
object BackupFile {
    const val APP = "LiquidSurf"
    const val VERSION = 1
    const val MAX_BYTES = 40 * 1024 * 1024
    /** Extension packages take at most this much of the file (as text). */
    private const val MAX_EXTENSIONS = 24 * 1024 * 1024
    private const val MAX_URL = 16_000
    private const val MAX_TITLE = 2_000
    private const val MAX_LIST = 50_000
    /** More tabs than this come back as older tabs (a web view each is too much for a phone). */
    const val MAX_TABS = 500

    enum class Problem(val words: String) {
        FOREIGN("This isn't a LiquidSurf backup"),
        NEWER("This backup was made by a newer LiquidSurf. Update the app, then try again"),
        DAMAGED("This backup is damaged"),
        TOO_BIG("This file is too big to be a LiquidSurf backup"),
    }
    class Bad(val problem: Problem) : Exception(problem.name)

    // ----------------------------------------------------------------------- writing

    /** [url] if it may be in a backup: a web address, without a user name and password in it. */
    fun address(url: String): String? {
        val u = url.trim()
        if (!isWebUrl(u) || u.length > MAX_URL) return null
        val start = u.indexOf("://") + 3
        val end = u.indexOfAny(charArrayOf('/', '?', '#', '\\'), start).let { if (it < 0) u.length else it }
        val at = u.substring(start, end).lastIndexOf('@')
        val clean = if (at < 0) u else u.substring(0, start) + u.substring(start + at + 1)
        return clean.takeIf(::isWebUrl)
    }

    fun write(c: BackupContent, version: String = "", device: String = ""): ByteArray {
        val o = JSONObject().put("app", APP).put("version", VERSION).put("createdAt", c.at).put("appVersion", version).put("device", device)
        val body = body(c)
        body.keys().forEach { k -> o.put(k, body.get(k)) }
        return o.toString().toByteArray()
    }

    /** What is in it, whatever the time: the same for two backups with nothing changed between them. */
    fun fingerprint(c: BackupContent): String = SyncRules.hash(body(c).toString())

    private fun body(c: BackupContent): JSONObject {
        val o = JSONObject()
        fun page(b: Bookmark) = address(b.url)?.let { u -> JSONObject().put("u", u).put("t", b.title).put("d", b.time).apply { b.folder?.let { put("f", it) } } }
        fun <T> list(items: List<T>, f: (T) -> Any?) = JSONArray().also { a -> items.forEach { x -> f(x)?.let { a.put(it) } } }
        o.put("settings", JSONObject().also { s -> c.settings.forEach { (k, v) -> s.put(k, v) } })
        o.put("own", JSONObject().also { s -> c.own.forEach { (k, v) -> s.put(k, v) } })
        o.put("bookmarks", list(c.bookmarks, ::page)).put("folders", JSONArray(c.folders)).put("reading", list(c.reading, ::page))
        o.put("history", list(c.history) { h -> address(h.url)?.let { JSONObject().put("u", it).put("t", h.title).put("d", h.time) } })
        o.put("favorites", list(c.favorites) { f -> address(f.url)?.let { JSONObject().put("n", f.name).put("u", it).put("s", f.slot) } })
        o.put("dismissed", JSONArray(c.dismissed))
        o.put("highlights", list(c.highlights) { Highlights.value(it).put("id", it.id) })
        o.put("hidden", JSONObject().also { h -> c.hidden.toSortedMap().forEach { (site, l) -> h.put(site, JSONArray(l)) } })
        o.put("watched", list(c.watched) { (u, t) -> address(u)?.let { JSONObject().put("u", it).put("t", t) } })
        o.put("scripts", list(c.scripts) { s ->
            // When it was last checked for updates says nothing about it.
            UserScripts.toJson(s.script.copy(checkedAt = 0L)).put("values", s.values)
        })
        o.put("extensions", list(c.extensions) { e ->
            JSONObject().put("url", e.url).put("on", e.enabled).put("priv", e.allowPrivate).put("off", JSONArray(e.offSites.sorted()))
                .put("zip", Base64.getEncoder().encodeToString(zip(e.files))).put("values", e.values)
        })
        // Only tabs that can come back; the selected one is followed to its new place.
        val open = c.tabs.tabs.mapIndexedNotNull { i, t -> address(t.url)?.let { i to t.copy(url = it) } }
        fun tab(t: SavedTab) = JSONObject().put("u", t.url).put("t", t.title).apply {
            if (t.pinned) put("p", true)
            t.groupId?.let { put("g", it) }
            if (t.pinned || t.groupId != null) t.shareId?.let { put("s", it) }
        }
        o.put("tabs", list(open) { tab(it.second) })
        o.put("selected", open.indexOfFirst { it.first == c.tabs.selected }.coerceAtLeast(0))
        o.put("groups", list(c.tabs.groups.filter { g -> open.any { it.second.groupId == g.id } }) {
            JSONObject().put("i", it.id).put("n", it.name).put("c", it.colorIndex).put("p", it.pinned).put("s", it.shareId).put("o", it.open)
        })
        o.put("older", list(c.tabs.older) { t -> address(t.url)?.let { JSONObject().put("u", it).put("t", t.title) } })
        return o
    }

    /** The same files always give the same zip (no times in it). */
    private fun zip(files: Map<String, ByteArray>): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z ->
            files.toSortedMap().forEach { (path, data) ->
                z.putNextEntry(java.util.zip.ZipEntry(path).apply { time = 978_300_000_000L })
                z.write(data)
                z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    /** The extensions that fit, smallest first, and the names of those that don't. */
    fun fitting(all: List<Pair<String, BackupExtension>>): Pair<List<BackupExtension>, List<String>> {
        var room = MAX_EXTENSIONS.toLong()
        val out = ArrayList<String>()
        val sized = all.map { Triple(it.first, it.second, zip(it.second.files).size * 4L / 3 + 4) }.sortedBy { it.third }
        val kept = sized.filter { (name, _, size) -> (size <= room).also { if (it) room -= size else out += name } }.map { it.second }
        return all.map { it.second }.filter { e -> kept.any { it === e } } to out
    }

    // ----------------------------------------------------------------------- reading

    fun read(file: java.io.File, tick: (Int, Int) -> Unit = { _, _ -> }): BackupContent {
        if (file.length() > MAX_BYTES) throw Bad(Problem.TOO_BIG)
        val bytes = try { file.readBytes() } catch (e: java.io.IOException) { throw Bad(Problem.DAMAGED) } catch (e: OutOfMemoryError) { throw Bad(Problem.TOO_BIG) }
        return read(bytes, tick = tick)
    }

    /** Checks all of [bytes]. Throws [Bad]; single entries that can't be used are left out. [tick]: entries gone through, of how many. */
    fun read(bytes: ByteArray, now: Long = System.currentTimeMillis(), tick: (Int, Int) -> Unit = { _, _ -> }): BackupContent {
        if (bytes.size > MAX_BYTES) throw Bad(Problem.TOO_BIG)
        // Anything can be in a stranger's file, so anything can go wrong (nesting deep enough to overflow the stack too).
        val root = try { JSONObject(String(bytes)) } catch (e: Exception) { throw Bad(Problem.FOREIGN) } catch (e: StackOverflowError) { throw Bad(Problem.DAMAGED) } catch (e: OutOfMemoryError) { throw Bad(Problem.TOO_BIG) }
        if (root.opt("app") != APP) throw Bad(Problem.FOREIGN)
        val version = (root.opt("version") as? Number)?.toInt() ?: throw Bad(Problem.DAMAGED)
        if (version > VERSION) throw Bad(Problem.NEWER)
        if (version < 1) throw Bad(Problem.DAMAGED)
        val counted = LISTS.sumOf { (root.optJSONArray(it)?.length() ?: 0) }
        var seen = 0
        return try { content(root, now) { if (++seen % 25 == 0 || seen == counted) tick(seen, counted) } } catch (e: Bad) { throw e } catch (e: java.util.concurrent.CancellationException) { throw e } catch (e: Exception) { throw Bad(Problem.DAMAGED) } catch (e: StackOverflowError) { throw Bad(Problem.DAMAGED) } catch (e: OutOfMemoryError) { throw Bad(Problem.TOO_BIG) }
    }

    private val LISTS = listOf("bookmarks", "reading", "history", "favorites", "highlights", "watched", "scripts", "extensions", "groups", "older", "tabs")

    private fun array(o: JSONObject, name: String): JSONArray = when (val v = o.opt(name)) {
        null, JSONObject.NULL -> JSONArray()
        is JSONArray -> if (v.length() > MAX_LIST) throw Bad(Problem.DAMAGED) else v
        else -> throw Bad(Problem.DAMAGED)
    }
    private fun obj(o: JSONObject, name: String): JSONObject = when (val v = o.opt(name)) {
        null, JSONObject.NULL -> JSONObject()
        is JSONObject -> v
        else -> throw Bad(Problem.DAMAGED)
    }
    private fun objects(o: JSONObject, name: String, seen: () -> Unit): List<JSONObject> { val a = array(o, name); return (0 until a.length()).mapNotNull { seen(); a.optJSONObject(it) } }
    private fun strings(a: JSONArray?, max: Int): List<String> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { (a.opt(it) as? String)?.trim()?.takeIf { s -> s.isNotEmpty() && s.length <= max } }.distinct()
    private fun text(o: JSONObject, name: String, max: Int = MAX_TITLE): String = (o.opt(name) as? String).orEmpty().take(max)
    private fun url(o: JSONObject): String? = (o.opt("u") as? String)?.let(::address)
    private val SHARE_ID = Regex("^[A-Za-z0-9-]{8,64}$")
    private fun shareId(o: JSONObject): String? = (o.opt("s") as? String)?.takeIf { SHARE_ID.matches(it) }

    private fun content(o: JSONObject, now: Long, seen: () -> Unit): BackupContent {
        // One entry at a time, so the count goes with the work.
        fun <T : Any> each(name: String, f: (JSONObject) -> T?): List<T> {
            val a = array(o, name)
            val out = ArrayList<T>()
            for (i in 0 until a.length()) { a.optJSONObject(i)?.let(f)?.let(out::add); seen() }
            return out
        }
        fun time(x: JSONObject) = x.optLong("d").coerceIn(0L, now)
        fun pages(name: String) = each(name) { b ->
            url(b)?.let { Bookmark(it, text(b, "t").ifBlank { it }, time(b), (b.opt("f") as? String)?.take(200)) }
        }.distinctBy { it.url }

        val settings = obj(o, "settings").let { s -> s.keys().asSequence().toList().mapNotNull { k -> s.optJSONObject(k)?.takeIf { AppSettings.accepted(k, it) != null }?.let { k to it } }.toMap() }
        val own = obj(o, "own").let { s -> s.keys().asSequence().toList().mapNotNull { k -> AppSettings.acceptedOwn(k, s.opt(k))?.let { k to it } }.toMap() }

        val hidden = obj(o, "hidden").let { h ->
            h.keys().asSequence().toList().filter { it.isNotBlank() && it.length <= 255 }.associateWith { site -> strings(h.optJSONArray(site), 300).mapNotNull(HiddenItems::cleanSelector) }
        }.filterValues { it.isNotEmpty() }

        val scripts = each("scripts") { s ->
            val read = UserScripts.fromJson(s) ?: return@each null
            // Its @require files must be the ones it names, unchanged where it gives their hash.
            val needs = read.meta.requires.associateWith { read.requires[it] }
            if (needs.any { (u, body) -> body == null || body.length > UserScripts.MAX_REQUIRE || !UserScripts.integrityOk(u, body) }) return@each null
            BackupScript(
                // The id is made from its name, as on install: it becomes a file name.
                read.copy(id = UserScripts.idOf(read.meta), requires = needs.mapValues { it.value!! }, sourceUrl = read.sourceUrl.takeIf(::isWebUrl).orEmpty()),
                values(s),
            )
        }.distinctBy { it.script.id }

        val extensions = each("extensions") { e ->
            val raw = (e.opt("zip") as? String)?.let { z -> runCatching { Base64.getDecoder().decode(z) }.getOrNull() } ?: return@each null
            val (manifest, files) = com.example.liquidsurf.web.Extensions.inspect(raw) ?: return@each null
            if (ChromeExtensions.assess(manifest).refuse) return@each null
            BackupExtension(text(e, "url", MAX_URL).takeIf(::isWebUrl).orEmpty(), e.optBoolean("on", true), e.optBoolean("priv"), strings(e.optJSONArray("off"), 255).toSet(), files, values(e))
        }

        return BackupContent(
            at = o.optLong("createdAt").coerceIn(0L, now), settings = settings, own = own,
            bookmarks = pages("bookmarks"), folders = strings(array(o, "folders"), 200), reading = pages("reading").map { it.copy(folder = null) },
            history = each("history") { h -> url(h)?.let { HistoryEntry(it, text(h, "t"), time(h)) } }.distinctBy { it.url to it.time }
                .sortedByDescending { it.time }.take(HISTORY_CAP),
            favorites = each("favorites") { f -> url(f)?.let { Favorite(text(f, "n", 200), it, f.optInt("s", -1).takeIf { s -> s in 0..999 } ?: -1) } }
                .distinctBy { it.url to it.name }.take(500),
            dismissed = strings(array(o, "dismissed"), 255), highlights = each("highlights") { Highlights.fromValue(text(it, "id", 65), it) }.distinctBy { it.id },
            hidden = hidden, watched = each("watched") { w -> url(w)?.let { it to text(w, "t") } }.take(PageWatch.LIMIT),
            scripts = scripts, extensions = extensions, tabs = tabs(o, seen),
        )
    }

    /** What a script or extension stored: at most what one may store here. */
    private fun values(o: JSONObject): JSONObject = (o.optJSONObject("values") ?: JSONObject()).takeIf { it.toString().length <= UserScripts.MAX_VALUES } ?: JSONObject()

    private fun tabs(o: JSONObject, seen: () -> Unit): BackupTabs {
        val ids = HashSet<String>()
        val groups = objects(o, "groups", seen).mapNotNull { g ->
            val id = (g.opt("i") as? Number)?.toLong() ?: return@mapNotNull null
            SavedGroup(id, text(g, "n", 200).ifBlank { "Group" }, g.optInt("c").coerceIn(0, 1000), g.optBoolean("p"), shareId(g)?.takeIf(ids::add), g.optBoolean("o", true))
        }.distinctBy { it.id }
        val known = groups.mapTo(HashSet()) { it.id }
        val raw = array(o, "tabs")
        val all = (0 until raw.length()).mapNotNull { i ->
            seen()
            val t = raw.optJSONObject(i) ?: return@mapNotNull null
            val u = url(t) ?: return@mapNotNull null
            // A private tab has no business in a backup, whoever wrote it.
            if (t.optBoolean("private") || t.optBoolean("incognito")) return@mapNotNull null
            val group = (t.opt("g") as? Number)?.toLong()?.takeIf { it in known }
            val pinned = t.optBoolean("p")
            i to SavedTab(u, text(t, "t"), group, pinned, if (pinned || group != null) shareId(t)?.takeIf(ids::add) else null)
        }
        val wanted = o.optInt("selected")
        // Pinned, grouped and the one in front first, then as many of the others as a phone can hold open.
        var room = MAX_TABS - all.count { (i, t) -> t.pinned || t.groupId != null || i == wanted }
        val (open, rest) = all.partition { (i, t) -> t.pinned || t.groupId != null || i == wanted || room-- > 0 }
        if (open.size > MAX_TABS * 2) throw Bad(Problem.DAMAGED)
        val older = objects(o, "older", seen).mapNotNull { t -> url(t)?.let { SavedTab(it, text(t, "t")) } }
        return BackupTabs(open.map { it.second }, groups.filter { g -> open.any { it.second.groupId == g.id } }, open.indexOfFirst { it.first == wanted }.coerceAtLeast(0),
            (rest.map { SavedTab(it.second.url, it.second.title) } + older).distinctBy { it.url }.take(MAX_LIST))
    }
}
