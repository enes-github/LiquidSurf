package com.example.liquidsurf.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

/** The tabs open on one of your other devices. */
data class DeviceTabs(val name: String, val time: Long, val tabs: List<SavedTab>)

/** A page sent from another LiquidSurf device. */
data class SentPage(val id: String, val fromDevice: String, val url: String, val title: String, val time: Long)

/**
 * Syncs bookmarks, history and "send page to device" between your own LiquidSurf installs through a
 * private file in the user's Google Drive app-data folder (invisible in the Drive UI, owned by this
 * app). Chrome's own sync service is closed to third-party apps, so this is an app-to-app sync.
 *
 * The OAuth access token is obtained by the UI (it needs an Activity); [run] does the network work.
 */
class SyncManager(private val context: Context, private val library: Library, private val prefs: SharedPreferences) {
    var enabled by mutableStateOf(prefs.getBoolean("sync_on", false)); private set
    var busy by mutableStateOf(false); private set
    var status by mutableStateOf(if (prefs.getBoolean("sync_on", false)) "Waiting to sync" else "Off")
    var lastSync by mutableStateOf(prefs.getLong("sync_last", 0L)); private set
    /** Pages other devices sent us that haven't been opened or dismissed yet. */
    val received = mutableStateListOf<SentPage>()
    /** Tabs open on your other devices (as of their last sync). */
    val devices = mutableStateListOf<DeviceTabs>()
    /** This device's open tabs; filled in by the UI thread just before each sync. */
    @Volatile var localTabs: List<SavedTab> = emptyList()

    private val deviceId: String = prefs.getString("sync_device", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("sync_device", it).apply() }
    private val deviceName: String = (Build.MODEL ?: "Android").take(24)

    fun turn(v: Boolean) {
        enabled = v; prefs.edit().putBoolean("sync_on", v).apply()
        status = if (v) "Waiting to sync" else "Off"
    }

    /** Queue a page for the user's other devices; it is uploaded on the next sync. */
    fun queueSend(url: String, title: String) {
        val box = JSONArray(prefs.getString("sync_outbox", "[]"))
        box.put(JSONObject().put("id", UUID.randomUUID().toString()).put("from", deviceId).put("name", deviceName)
            .put("url", url).put("title", title).put("time", System.currentTimeMillis()))
        prefs.edit().putString("sync_outbox", box.toString()).apply()
    }

    fun dismiss(page: SentPage) {
        received.remove(page)
        val handled = handledIds().apply { add(page.id) }
        prefs.edit().putString("sync_handled", JSONArray(handled.toList().takeLast(300)).toString()).apply()
    }

    private fun handledIds(): MutableSet<String> = runCatching {
        val a = JSONArray(prefs.getString("sync_handled", "[]")); (0 until a.length()).mapTo(HashSet()) { a.getString(it) }
    }.getOrDefault(HashSet())

    /** Do one full pull → merge → push cycle. */
    suspend fun run(token: String) {
        if (busy) return
        busy = true
        status = "Syncing…"
        try {
            withContext(Dispatchers.IO) { syncOnce(token) }
            lastSync = System.currentTimeMillis()
            prefs.edit().putLong("sync_last", lastSync).apply()
            status = "Up to date"
        } catch (e: AuthExpired) {
            status = "Sign in again to keep syncing"
        } catch (e: Exception) {
            status = "Sync failed: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            busy = false
        }
    }

    private class AuthExpired : Exception()

    private fun syncOnce(token: String) {
        val fileId = findFile(token)
        val remote = if (fileId != null) JSONObject(download(token, fileId)) else JSONObject()

        // --- pull & merge
        val rb = remote.optJSONArray("bookmarks") ?: JSONArray()
        val rbList = (0 until rb.length()).map { rb.getJSONObject(it).let { o -> Bookmark(o.getString("u"), o.optString("t"), o.optLong("d")) } }
        val rt = remote.optJSONObject("tomb") ?: JSONObject()
        val rtMap = HashMap<String, Long>().also { m -> rt.keys().forEach { k -> m[k] = rt.optLong(k) } }
        val rh = remote.optJSONArray("history") ?: JSONArray()
        val rhList = (0 until rh.length()).map { rh.getJSONObject(it).let { o -> HistoryEntry(o.getString("u"), o.optString("t"), o.optLong("d")) } }
        library.mergeRemote(rbList, rtMap, rhList)

        // --- sent pages: keep a week, add our outbox, deliver other devices' items we haven't seen
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        val sent = JSONArray()
        val seen = HashSet<String>()
        fun addSent(o: JSONObject) { if (o.optLong("time") >= weekAgo && seen.add(o.getString("id"))) sent.put(o) }
        remote.optJSONArray("sent")?.let { a -> for (i in 0 until a.length()) addSent(a.getJSONObject(i)) }
        JSONArray(prefs.getString("sync_outbox", "[]")).let { a -> for (i in 0 until a.length()) addSent(a.getJSONObject(i)) }
        val handled = handledIds()
        val incoming = (0 until sent.length()).map { sent.getJSONObject(it) }
            .filter { it.optString("from") != deviceId && it.getString("id") !in handled }
            .map { SentPage(it.getString("id"), it.optString("name", "another device"), it.getString("url"), it.optString("title"), it.optLong("time")) }

        // --- every device's open tabs (this one refreshed, others kept as they last wrote them)
        val devs = remote.optJSONObject("devices") ?: JSONObject()
        val monthAgo = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
        devs.keys().asSequence().toList().forEach { k -> if (devs.optJSONObject(k)?.optLong("time", 0L) ?: 0L < monthAgo) devs.remove(k) }
        devs.put(deviceId, JSONObject().put("name", deviceName).put("time", System.currentTimeMillis())
            .put("tabs", JSONArray().also { a -> localTabs.take(40).forEach { a.put(JSONObject().put("u", it.url).put("t", it.title)) } }))
        val others = devs.keys().asSequence().filter { it != deviceId }.mapNotNull { k ->
            val o = devs.optJSONObject(k) ?: return@mapNotNull null
            val ta = o.optJSONArray("tabs") ?: JSONArray()
            DeviceTabs(o.optString("name", "Device"), o.optLong("time"), (0 until ta.length()).mapNotNull { i ->
                ta.optJSONObject(i)?.let { SavedTab(it.optString("u"), it.optString("t")) }?.takeIf { it.url.isNotBlank() }
            })
        }.sortedByDescending { it.time }.toList()

        // --- push
        val out = JSONObject()
        out.put("devices", devs)
        out.put("v", 1)
        out.put("bookmarks", JSONArray().also { a -> library.bookmarks.forEach { a.put(JSONObject().put("u", it.url).put("t", it.title).put("d", it.time)) } })
        out.put("tomb", JSONObject().also { o -> library.tombstones.forEach { (k, v) -> o.put(k, v) } })
        out.put("history", JSONArray().also { a -> library.history.take(1500).forEach { a.put(JSONObject().put("u", it.url).put("t", it.title).put("d", it.time)) } })
        out.put("sent", sent)
        upload(token, fileId, out.toString())
        prefs.edit().putString("sync_outbox", "[]").apply()

        devices.clear(); devices.addAll(others)
        // Deliver on the main thread's snapshot-safe state list (SnapshotStateList is thread-safe to write).
        incoming.forEach { p -> if (received.none { it.id == p.id }) received.add(p) }
    }

    // ----------------------------------------------------------- Drive REST (appDataFolder)

    private val fileName = "liquidsurf-sync.json"

    private fun open(token: String, url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = 15000; readTimeout = 20000
        }

    private fun check(c: HttpURLConnection) {
        val code = c.responseCode
        if (code == 401) throw AuthExpired()
        if (code !in 200..299) throw IllegalStateException("Drive error $code")
    }

    private fun findFile(token: String): String? {
        val q = URLEncoder.encode("name='$fileName'", "UTF-8")
        val c = open(token, "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=$q&fields=files(id)", "GET")
        check(c)
        val files = JSONObject(c.inputStream.bufferedReader().readText()).optJSONArray("files") ?: return null
        return if (files.length() > 0) files.getJSONObject(0).getString("id") else null
    }

    private fun download(token: String, id: String): String {
        val c = open(token, "https://www.googleapis.com/drive/v3/files/$id?alt=media", "GET")
        check(c)
        return c.inputStream.bufferedReader().readText()
    }

    private fun upload(token: String, id: String?, body: String) {
        if (id != null) {
            val c = open(token, "https://www.googleapis.com/upload/drive/v3/files/$id?uploadType=media", "PATCH")
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray()) }
            check(c)
        } else {
            val boundary = "ls" + UUID.randomUUID().toString().replace("-", "")
            val meta = JSONObject().put("name", fileName).put("parents", JSONArray().put("appDataFolder")).toString()
            val payload = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
                "--$boundary\r\nContent-Type: application/json\r\n\r\n$body\r\n--$boundary--"
            val c = open(token, "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart", "POST")
            c.doOutput = true
            c.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            c.outputStream.use { it.write(payload.toByteArray()) }
            check(c)
        }
    }
}
