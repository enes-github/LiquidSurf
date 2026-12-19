package com.example.liquidsurf.data

import com.example.liquidsurf.web.isWebUrl
import org.json.JSONArray
import org.json.JSONObject

/** The library's lists at one moment. Copied on the main thread, worked on anywhere. */
class LibraryLists(val bookmarks: List<Bookmark>, val folders: List<String>, val reading: List<Bookmark>, val history: List<HistoryEntry>)

/** New lists made from [base], with their stored form. A list that didn't change is the same object. */
class LibraryPlan(val base: LibraryLists, val next: LibraryLists, /** Addresses that are bookmarks again. */ val back: Collection<String> = emptyList()) {
    val bookmarksText = if (next.bookmarks !== base.bookmarks) LibraryMerge.marksText(next.bookmarks) else null
    val foldersText = if (next.folders !== base.folders) JSONArray(next.folders).toString() else null
    val readingText = if (next.reading !== base.reading) LibraryMerge.marksText(next.reading, folders = false) else null
    val historyChanged = next.history !== base.history
}

/**
 * Joining the library with what another device or a backup has. Nothing here touches the screen's state, so thousands of
 * entries are compared and hashed off the main thread; [Library.adopt] then swaps the finished lists in.
 */
object LibraryMerge {
    fun marksText(list: List<Bookmark>, folders: Boolean = true): String = JSONArray().also { a ->
        list.forEach { b -> a.put(JSONObject().put("u", b.url).put("t", b.title).put("d", b.time).apply { if (folders) b.folder?.let { put("f", it) } }) }
    }.toString()

    private fun merged(list: List<Bookmark>, records: List<JSONObject>): List<Bookmark> {
        // Your own order is kept; what is new here arrives at the top, newest first.
        val byUrl = LinkedHashMap<String, Bookmark>()
        list.forEach { byUrl[it.url] = it }
        val fresh = LinkedHashSet<String>()
        val gone = HashSet<String>()
        for (r in records) {
            if (r.optBoolean("deleted")) { gone += r.optString("key"); continue }
            val v = r.optJSONObject("value")
            val url = v?.optString("u").orEmpty()
            // A record without a web address can't be opened: left out, the rest still arrive.
            if (v == null || !isWebUrl(url)) { android.util.Log.w("LiquidSurf", "Synced page skipped: no web address"); continue }
            val old = byUrl[url]
            if (old == null) fresh += url
            // A device without folders sends none: keep the one it has here.
            byUrl[url] = Bookmark(url, v.optString("t"), v.optLong("d"), if (v.has("f")) v.optString("f") else old?.folder)
        }
        val added = fresh.mapNotNull { byUrl[it] }.sortedByDescending { it.time }
        val all = added + byUrl.values.filter { it.url !in fresh }
        return if (gone.isEmpty()) all else all.filter { SyncRules.hash(it.url) !in gone }
    }

    /** Changes from your other devices. */
    fun sync(base: LibraryLists, marks: List<JSONObject>, reading: List<JSONObject>, visits: List<JSONObject>): LibraryPlan {
        var folders = base.folders
        val bookmarks = if (marks.isEmpty()) base.bookmarks else merged(base.bookmarks, marks).also { next ->
            // Renamed or deleted on another device: don't leave the old folder behind, empty.
            val lost = base.bookmarks.mapNotNull { it.folder }.toSet() - next.mapNotNull { it.folder }.toSet()
            if (base.folders.any { it in lost }) folders = base.folders.filter { it !in lost }
        }
        val history = if (visits.isEmpty()) base.history else {
            val all = LinkedHashMap<String, HistoryEntry>()
            base.history.forEach { all[SyncRules.hash("${it.url}|${it.time}")] = it }
            for (r in visits) {
                if (r.optBoolean("deleted")) { all.remove(r.optString("key")); continue }
                val v = r.optJSONObject("value")
                val url = v?.optString("u").orEmpty()
                if (v == null || !isWebUrl(url)) { android.util.Log.w("LiquidSurf", "Synced visit skipped: no web address"); continue }
                // Filed under the key its content gives, as this device would send it: no duplicate under a foreign key.
                val visit = HistoryEntry(url, v.optString("t"), v.optLong("d"))
                all[SyncRules.hash("${visit.url}|${visit.time}")] = visit
            }
            all.values.sortedByDescending { it.time }.take(HISTORY_CAP)
        }
        return LibraryPlan(base, LibraryLists(bookmarks, folders, if (reading.isEmpty()) base.reading else merged(base.reading, reading), history))
    }

    /**
     * What a backup holds, beside what is here: nothing here goes, and a newer folder or name stays. [tick] hears how many
     * of the backup's bookmarks (and reading list) and visits have been gone through.
     */
    fun backup(base: LibraryLists, b: BackupContent, tick: (Stage, Int) -> Unit = { _, _ -> }): LibraryPlan {
        fun key(u: String) = BackupFile.address(u) ?: u
        val back = ArrayList<String>()
        val here = base.bookmarks.mapTo(HashSet()) { key(it.url) }
        // Never filed here, but in a folder in the backup: it goes back there.
        val filed = b.bookmarks.filter { !it.folder.isNullOrEmpty() }.associateBy { it.url }
        val marks = ArrayList<Bookmark>(base.bookmarks.size + b.bookmarks.size)
        var changed = false
        base.bookmarks.forEach { m ->
            val folder = if (m.folder == null) filed[key(m.url)]?.folder else null
            marks += if (folder != null) { changed = true; m.copy(folder = folder) } else m
        }
        b.bookmarks.forEachIndexed { i, m ->
            if (here.add(m.url)) { marks += m; back += m.url; changed = true }
            if (i % 20 == 19) tick(Stage.BOOKMARKS, i + 1)
        }
        val folders = base.folders.toMutableList()
        val named = (base.folders + marks.mapNotNull { it.folder?.ifEmpty { null } }).mapTo(HashSet()) { it.lowercase() }
        b.folders.forEach { f -> if (f.isNotBlank() && named.add(f.lowercase())) folders += f }

        val read = base.reading.mapTo(HashSet()) { key(it.url) }
        val reading = base.reading + b.reading.filter { read.add(it.url) }
        tick(Stage.BOOKMARKS, b.bookmarks.size + b.reading.size)

        val seen = base.history.mapTo(HashSet()) { key(it.url) to it.time }
        val visits = ArrayList<HistoryEntry>()
        b.history.forEachIndexed { i, h ->
            if (seen.add(h.url to h.time)) visits += h
            if (i % 100 == 99) tick(Stage.HISTORY, i + 1)
        }
        val history = if (visits.isEmpty()) base.history else (base.history + visits).sortedByDescending { it.time }.take(HISTORY_CAP)
        tick(Stage.HISTORY, b.history.size)
        return LibraryPlan(base, LibraryLists(if (changed) marks else base.bookmarks, if (folders.size > base.folders.size) folders else base.folders,
            if (reading.size > base.reading.size) reading else base.reading, history), back)
    }
}
