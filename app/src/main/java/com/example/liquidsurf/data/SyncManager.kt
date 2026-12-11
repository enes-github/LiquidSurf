package com.example.liquidsurf.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Somewhere this account is signed in. */
data class AccountSession(val id: String, val name: String, val kind: String, val seen: Long, val current: Boolean)

/** The tabs open on one of your other devices, and the page it was last on. */
data class DeviceTabs(val id: String, val name: String, val time: Long, val tabs: List<SavedTab>, val now: LastPage? = null)

data class LastPage(val url: String, val title: String, val time: Long)

/** What another device was doing recently enough to offer carrying on with it. */
data class Continuation(val device: String, val page: LastPage)

/** A page sent from another LiquidSurf device. */
data class SentPage(val id: String, val fromDevice: String, val url: String, val title: String, val time: Long)

/**
 * Your YılanSoft account and the sync that goes with it: bookmarks, reading list, history, Start
 * Page favorites, settings, open tabs, pages sent between devices and (if you turn it on) website
 * sign-ins, encrypted. [SyncRules] decides what moves which way.
 */
class SyncManager(
    private val appContext: Context,
    private val library: Library,
    private val favorites: FavoritesStore,
    private val settings: AppSettings,
    private val prefs: SharedPreferences,
) {
    private val secrets = SecretBox(appContext)
    private var token: String? = secrets.get("token")?.let { String(it) }

    var signedIn by mutableStateOf(token != null); private set
    var account by mutableStateOf(prefs.getString("ys_name", "") ?: ""); private set
    var email by mutableStateOf(prefs.getString("ys_email", "") ?: ""); private set
    var busy by mutableStateOf(false); private set
    var status by mutableStateOf("")
    var lastSync by mutableStateOf(prefs.getLong("sync_last", 0L)); private set
    var loginsOn by mutableStateOf(secrets.get("logins") != null); private set

    /** Sync runs whenever an account is signed in. */
    val enabled: Boolean get() = signedIn

    /** Pages other devices sent us that haven't been opened or dismissed yet. */
    val received = mutableStateListOf<SentPage>()
    /** Tabs open on your other devices (as of their last sync). */
    val devices = mutableStateListOf<DeviceTabs>()
    /** This device's open tabs; filled in by the UI thread just before each sync. */
    @Volatile var localTabs: List<SavedTab> = emptyList()
    /** The page in front here, filled in with [localTabs]; null on the Start Page or in a private tab. */
    @Volatile var localPage: SavedTab? = null
    /** Pinned tabs and groups here; set by the screen that owns the tabs. */
    var board: SharedTabs.Board? = null

    private var continueHidden by mutableStateOf(prefs.getLong("continue_hidden", 0L))

    /** The latest page of another device from the past day, unless it is already open here or was dismissed. */
    fun continuation(): Continuation? {
        val dayAgo = System.currentTimeMillis() - 24L * 3600 * 1000
        val device = devices.filter { it.now != null }.maxByOrNull { it.now!!.time } ?: return null
        val page = device.now!!
        if (page.time < dayAgo || page.time <= continueHidden || localTabs.any { it.url == page.url }) return null
        return Continuation(device.name, page)
    }

    fun hideContinuation(c: Continuation) {
        continueHidden = c.page.time
        prefs.edit().putLong("continue_hidden", c.page.time).apply()
    }

    private val deviceId: String = prefs.getString("sync_device", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("sync_device", it).apply() }
    // The name you gave the phone in Android's settings, else its maker and model.
    private val deviceName: String = (android.provider.Settings.Global.getString(appContext.contentResolver, "device_name")?.takeIf { it.isNotBlank() }
        ?: "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}").take(60)
    private val lock = Mutex()

    // ----------------------------------------------------------- what was last in step

    private class State {
        var cursor = 0L
        val shadow = HashMap<String, SyncRules.Shadow>()
        val tabs = HashMap<String, JSONObject>()
        val cookieHosts = HashSet<String>()
    }

    private val file = File(appContext.filesDir, "yilan_sync.json")
    private var state = load()

    private fun load(): State = State().also { s ->
        runCatching {
            val o = JSONObject(file.readText())
            s.cursor = o.optLong("cursor")
            o.optJSONObject("shadow")?.let { m -> m.keys().forEach { k -> val a = m.getJSONArray(k); s.shadow[k] = SyncRules.Shadow(a.getString(0), a.optLong(1)) } }
            o.optJSONObject("tabs")?.let { m -> m.keys().forEach { k -> s.tabs[k] = m.getJSONObject(k) } }
            o.optJSONArray("hosts")?.let { a -> for (i in 0 until a.length()) s.cookieHosts += a.getString(i) }
        }
    }

    private fun save() {
        val o = JSONObject().put("cursor", state.cursor)
        o.put("shadow", JSONObject().also { m -> state.shadow.forEach { (k, v) -> m.put(k, JSONArray().put(v.hash).put(v.time)) } })
        o.put("tabs", JSONObject().also { m -> state.tabs.forEach { (k, v) -> m.put(k, v) } })
        o.put("hosts", JSONArray(state.cookieHosts.toList()))
        val temp = File(file.path + ".tmp")
        temp.writeText(o.toString())
        temp.renameTo(file)
    }

    private fun startOver() {
        state = State()
        file.delete()
        prefs.edit().remove("sync_tabs").apply()
    }

    // ----------------------------------------------------------- the account

    /** Returns what went wrong, in words, or null. */
    suspend fun signIn(name: String, password: String, create: Boolean): String? = attempt {
        accept(
            YilanApi.call(
                if (create) "/auth/register" else "/auth/login",
                body = JSONObject().put("username", name.trim()).put("password", password).put("client", "phone").put("device_name", "$deviceName · LiquidSurf"),
            ),
        )
    }

    /** A signed-in browser showed a "sign this phone in" code. */
    suspend fun claim(code: String): String? = attempt {
        accept(YilanApi.call("/pair/claim", body = JSONObject().put("code", code).put("client", "phone").put("device_name", "$deviceName · LiquidSurf")))
    }

    /** The name of a browser that is asking to be signed in. */
    suspend fun browserName(code: String): String? = withContext(Dispatchers.IO) {
        runCatching { YilanApi.call("/pair/info", token, JSONObject().put("code", code)).getString("name") }.getOrNull()
    }

    suspend fun approveBrowser(code: String): String? = attempt {
        YilanApi.call("/pair/approve", token, JSONObject().put("code", code))
    }

    private suspend fun accept(reply: JSONObject) = withContext(Dispatchers.Main) {
        val name = reply.getJSONObject("account").getString("username")
        // A different account starts from nothing: none of the old one's bookkeeping applies.
        if (!name.equals(prefs.getString("ys_name", ""), ignoreCase = true)) {
            startOver()
            secrets.put("logins", null); loginsOn = false
        }
        token = reply.getString("token")
        secrets.put("token", token!!.toByteArray())
        account = name
        rememberEmail(reply)
        prefs.edit().putString("ys_name", name).apply()
        signedIn = true
        status = ""
    }

    private fun rememberEmail(reply: JSONObject) {
        val a = reply.optJSONObject("account") ?: return
        email = if (a.isNull("email")) "" else a.optString("email")
        prefs.edit().putString("ys_email", email).apply()
    }

    suspend fun setEmail(address: String): String? = attempt {
        val reply = YilanApi.call("/auth/email", token, JSONObject().put("email", address.trim()))
        withContext(Dispatchers.Main) {
            if (reply.has("account")) rememberEmail(reply)
            else { email = address.trim(); prefs.edit().putString("ys_email", email).apply() }
        }
    }

    suspend fun signOut() {
        val old = token
        forget()
        withContext(Dispatchers.IO) { runCatching { YilanApi.call("/auth/logout", old, JSONObject()) } }
    }

    /** History about to be cleared on this phone only: your account and other devices keep it. */
    fun keepOnAccount(visits: List<HistoryEntry>) {
        visits.forEach { state.shadow.remove(SyncRules.id("ls.history", SyncRules.hash("${it.url}|${it.time}"))) }
        save()
    }

    private fun forget() {
        token = null
        secrets.put("token", null)
        secrets.put("logins", null)
        loginsOn = false
        signedIn = false
        devices.clear(); received.clear()
        prefs.edit().remove("sync_outbox").remove("now_url").remove("now_title").remove("sync_shared").apply()
        status = ""
    }

    private suspend fun attempt(block: suspend () -> Unit): String? = withContext(Dispatchers.IO) {
        try {
            block(); null
        } catch (e: YilanApi.Failure) {
            when (e.code) {
                "wrong_login" -> "Wrong username or password"
                "taken", "username_taken" -> "That username is taken"
                "bad_username" -> "Use 3–32 letters, numbers or underscores"
                "bad_password" -> "At least 8 characters"
                "expired" -> "That code has expired"
                else -> if (e.status == 429) "Too many tries. Wait a minute." else "Something went wrong. Try again."
            }
        } catch (e: Exception) {
            "No connection"
        }
    }

    // ----------------------------------------------------------- devices and the live line

    suspend fun sessions(): List<AccountSession> = withContext(Dispatchers.IO) {
        runCatching {
            val a = YilanApi.call("/sessions", token).getJSONArray("sessions")
            (0 until a.length()).map { a.getJSONObject(it).let { o -> AccountSession(o.getString("id"), o.optString("name"), o.optString("kind"), o.optLong("seen"), o.optBoolean("current")) } }
                .sortedWith(compareByDescending<AccountSession> { it.current }.thenByDescending { it.seen })
        }.getOrDefault(emptyList())
    }

    suspend fun removeSession(id: String) = withContext(Dispatchers.IO) { runCatching { YilanApi.call("/sessions/$id/remove", token, JSONObject()) }; Unit }

    /**
     * Holds a line open to the server, so a page sent from another device arrives at once.
     * Returns when the line drops; call again to reconnect.
     */
    suspend fun listen(onChange: suspend () -> Unit) {
        val key = token ?: return
        var connection: java.net.HttpURLConnection? = null
        kotlinx.coroutines.coroutineScope {
            val reading = launch(Dispatchers.IO) {
                runCatching {
                    YilanApi.call("/sessions/name", key, JSONObject().put("name", "$deviceName · LiquidSurf"))
                    val query = "?app=liquidsurf&type=phone&device=" + deviceId.take(36) + "&name=" + java.net.URLEncoder.encode(deviceName, "UTF-8")
                    val c = java.net.URL(YilanApi.BASE + "/live" + query).openConnection() as java.net.HttpURLConnection
                    connection = c
                    c.setRequestProperty("Authorization", "Bearer $key")
                    c.connectTimeout = 10_000
                    c.readTimeout = 35_000
                    c.inputStream.bufferedReader().use { lines ->
                        while (isActive) {
                            val line = lines.readLine() ?: break
                            if (line.startsWith("data: ") && line.contains("\"sync\"")) onChange()
                        }
                    }
                }
            }
            // Reading blocks: closing the connection is what lets a cancel through.
            try { reading.join() } finally { connection?.let { c -> Thread { c.disconnect() }.start() } }
        }
    }

    // ----------------------------------------------------------- website sign-ins

    /** Turns login syncing on. Returns what went wrong, or null. */
    suspend fun enableLogins(passphrase: String): String? {
        if (!LoginVault.supported()) return "Update Android System WebView to sync website sign-ins"
        var error: String? = null
        val failed = attempt {
            val key = LoginVault.key(passphrase, account)
            lock.withLock {
                // If another device already stored sign-ins, the passphrase must open them.
                val sample = pull(0).first.firstOrNull { it.getString("kind") == "ls.cookie" && !it.optBoolean("deleted") }
                if (sample != null && LoginVault.open(key, sample.getJSONObject("value")) == null) {
                    error = "That is not the passphrase used on your other device"
                } else {
                    secrets.put("logins", key)
                    // Read everything again, so sign-ins stored earlier arrive now.
                    state.cursor = 0
                    state.shadow.keys.removeAll { SyncRules.kindOf(it) == "ls.cookie" }
                    save()
                    withContext(Dispatchers.Main) { loginsOn = true }
                }
            }
        }
        return failed ?: error
    }

    fun disableLogins() {
        secrets.put("logins", null)
        loginsOn = false
    }

    // ----------------------------------------------------------- sync

    /** Queue a page for one of the user's other devices; it is uploaded on the next sync. */
    fun queueSend(url: String, title: String, to: String) {
        val box = JSONArray(prefs.getString("sync_outbox", "[]"))
        box.put(JSONObject().put("id", UUID.randomUUID().toString()).put("from", deviceId).put("name", deviceName)
            .put("url", url).put("title", title).put("time", System.currentTimeMillis()).put("to", to))
        prefs.edit().putString("sync_outbox", box.toString()).apply()
    }

    fun dismiss(page: SentPage) {
        received.remove(page)
        val handled = handledIds().apply { add(page.id) }
        prefs.edit().putString("sync_handled", JSONArray(handled.toList().takeLast(300)).toString()).apply()
    }

    private fun handledIds(): MutableSet<String> = runCatching {
        val a = JSONArray(prefs.getString("sync_handled", "[]"))
        (0 until a.length()).mapTo(LinkedHashSet<String>()) { a.getString(it) }
    }.getOrDefault(LinkedHashSet())

    suspend fun run() {
        if (token == null || board == null || lock.isLocked) return
        lock.withLock {
            withContext(Dispatchers.Main) { busy = true; status = "Syncing…" }
            try {
                withContext(Dispatchers.IO) { syncOnce() }
                withContext(Dispatchers.Main) {
                    lastSync = System.currentTimeMillis()
                    prefs.edit().putLong("sync_last", lastSync).apply()
                    status = "Up to date"
                }
            } catch (e: YilanApi.Failure) {
                withContext(Dispatchers.Main) {
                    if (e.status == 401) { forget(); status = "Sign in again to keep syncing" } else status = "Sync failed"
                }
            } catch (e: Exception) {
                android.util.Log.w("LiquidSurf", "Sync failed", e)
                Usage.add("sync_error")
                withContext(Dispatchers.Main) { status = "Sync failed" }
            } finally {
                withContext(Dispatchers.Main) { busy = false }
            }
        }
    }

    /** Everything the server has after [cursor], and the cursor to continue from. */
    private fun pull(cursor: Long): Pair<List<JSONObject>, Long> {
        var at = cursor
        val out = ArrayList<JSONObject>()
        do {
            val reply = YilanApi.call("/sync?app=liquidsurf", token, JSONObject().put("cursor", at).put("changes", JSONArray()))
            val changes = reply.getJSONArray("changes")
            for (i in 0 until changes.length()) out += changes.getJSONObject(i)
            at = reply.getLong("cursor")
        } while (reply.optBoolean("hasMore"))
        return out to at
    }

    private class Record(val local: SyncRules.Local, val value: () -> JSONObject)

    /** Everything on this phone, as records. Call on the main thread. */
    private fun collect(cookies: Map<String, String>, key: ByteArray?): Map<String, Record> {
        val out = HashMap<String, Record>()
        fun add(kind: String, name: String, value: JSONObject, time: Long = 0L) {
            out[SyncRules.id(kind, name)] = Record(SyncRules.Local(SyncRules.hash(canonical(value)), time)) { value }
        }
        library.bookmarks.forEach { add("ls.bookmark", SyncRules.hash(it.url), page(it.url, it.title, it.time).apply { it.folder?.let { f -> put("f", f) } }) }
        library.readingList.forEach { add("ls.reading", SyncRules.hash(it.url), page(it.url, it.title, it.time)) }
        library.history.forEach { add("ls.history", SyncRules.hash("${it.url}|${it.time}"), page(it.url, it.title, it.time), it.time) }
        favorites.items.forEach { add("ls.favorite", SyncRules.hash(it.url + "|" + it.name), JSONObject().put("n", it.name).put("u", it.url).put("s", it.slot)) }
        favorites.dismissed.forEach { add("ls.favorite", "x" + SyncRules.hash(it), JSONObject().put("x", it)) }
        board?.let { b -> SharedTabs.records(b).forEach { r -> out[SyncRules.id(r.kind, r.key)] = Record(SyncRules.Local(SyncRules.hash(r.mark))) { json(r.value) } } }
        settings.exported().forEach { (name, value) -> add("ls.setting", name, value) }
        if (key != null) cookies.forEach { (host, plain) ->
            // Compared by the plain text: the sealed form differs every time.
            out[SyncRules.id("ls.cookie", SyncRules.hash(host))] = Record(SyncRules.Local(SyncRules.hash(plain))) { LoginVault.seal(key, plain) }
        }
        return out
    }

    private fun page(url: String, title: String, time: Long) = JSONObject().put("u", url).put("t", title).put("d", time)

    /** The same content always gives the same text, whatever order the keys came in. */
    private fun canonical(o: JSONObject): String = o.keys().asSequence().sorted().joinToString("|") { "$it=${o.get(it)}" }

    /** Sites worth looking at for sign-ins: what you visit, keep and have open. */
    private fun cookieHosts(): Set<String> {
        fun host(url: String) = runCatching { Uri.parse(url).takeIf { it.scheme == "https" }?.host }.getOrNull()
        val out = LinkedHashSet<String>()
        localTabs.forEach { t -> host(t.url)?.let(out::add) }
        library.bookmarks.forEach { b -> host(b.url)?.let(out::add) }
        favorites.items.forEach { f -> host(f.url)?.let(out::add) }
        for (h in library.history) { if (out.size >= 300) break; host(h.url)?.let(out::add) }
        out += state.cookieHosts
        return out
    }

    private fun readCookies(hosts: Set<String>): Map<String, String> =
        hosts.mapNotNull { h -> LoginVault.read(h)?.let { h to it } }.toMap()

    private fun json(value: SharedTabs.Value): JSONObject = when (value) {
        is SharedTabs.Pin -> JSONObject().put("u", value.url).put("t", value.title)
        is SharedTabs.GroupValue -> JSONObject().put("n", value.name).put("c", value.color).put("p", value.pinned)
            .put("tabs", JSONArray().also { a -> value.tabs.forEach { a.put(JSONObject().put("id", it.id).put("u", it.url).put("t", it.title).put("p", it.pinned)) } })
            .put("out", JSONArray(value.out))
        is SharedTabs.Loose -> JSONObject().put("loose", true).put("out", JSONArray(value.out))
    }

    private fun incomingTabs(r: JSONObject): SharedTabs.Incoming {
        val kind = r.getString("kind")
        val o = if (r.optBoolean("deleted")) null else r.optJSONObject("value")
        fun strings(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }
        val value = when {
            o == null -> null
            o.optBoolean("loose") -> SharedTabs.Loose(strings(o.optJSONArray("out")))
            kind == SharedTabs.PIN -> SharedTabs.Pin(o.getString("u"), o.optString("t"))
            else -> {
                val a = o.optJSONArray("tabs") ?: JSONArray()
                val items = (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { SharedTabs.Item(it.optString("u"), it.optString("t"), it.optString("id"), it.optBoolean("p")) } }
                    .filter { it.url.isNotBlank() && it.id.isNotBlank() }
                SharedTabs.GroupValue(o.optString("n", "Group"), o.optInt("c"), o.optBoolean("p"), items, strings(o.optJSONArray("out")))
            }
        }
        return SharedTabs.Incoming(kind, r.getString("key"), value)
    }

    private suspend fun syncOnce() {
        // The first sync after the update that added shared tabs reads everything again: older
        // versions skipped records they didn't know.
        if (!prefs.getBoolean("sync_shared", false)) {
            state.cursor = 0
            save()
            prefs.edit().putBoolean("sync_shared", true).apply()
        }
        val key = secrets.get("logins")
        val (incoming, cursor) = pull(state.cursor)
        val hosts = HashSet(if (key != null) withContext(Dispatchers.Main) { cookieHosts() } else emptySet())

        // --- take in what other devices changed
        var cookies = readCookies(hosts)
        withContext(Dispatchers.Main) {
            val before = collect(cookies, key)
            val applied = ArrayList<JSONObject>()
            for (r in incoming) {
                val kind = r.getString("kind")
                val name = r.getString("key")
                val deleted = r.optBoolean("deleted")
                if (kind == "ls.tab") { if (deleted) state.tabs.remove(name) else state.tabs[name] = r.getJSONObject("value"); continue }
                if (kind == "ls.send" || (kind == "ls.cookie" && key == null)) continue
                val id = SyncRules.id(kind, name)
                if (SyncRules.accepts(before[id]?.local, state.shadow[id])) applied += r
            }
            hosts += apply(applied, key)
            cookies = readCookies(hosts)
            val after = collect(cookies, key)
            for (r in applied) {
                val id = SyncRules.id(r.getString("kind"), r.getString("key"))
                val here = after[id]
                if (r.optBoolean("deleted")) state.shadow.remove(id)
                else if (here != null) state.shadow[id] = SyncRules.Shadow(here.local.hash, here.local.time)
                // "No longer shared": nothing left here to remember, and nothing to delete later.
                else if (r.getString("kind") == SharedTabs.PIN || r.getString("kind") == SharedTabs.GROUP) state.shadow.remove(id)
            }
        }
        deliver(incoming)

        // --- send what changed here
        state.cookieHosts.clear(); state.cookieHosts += cookies.keys
        val (local, changes) = withContext(Dispatchers.Main) {
            val local = collect(cookies, key)
            val floor = if (library.history.size >= HISTORY_CAP) library.history.last().time else 0L
            local to SyncRules.changes(local.mapValues { it.value.local }, state.shadow, floor)
        }
        changes.forget.forEach(state.shadow::remove)

        val now = System.currentTimeMillis()
        fun record(kind: String, name: String, value: Any, deleted: Boolean = false) =
            JSONObject().put("kind", kind).put("key", name).put("value", value).put("updatedAt", now).put("deleted", deleted)
        val outgoing = ArrayList<Pair<JSONObject, () -> Unit>>()
        for (id in changes.send) {
            val r = local.getValue(id)
            outgoing += record(SyncRules.kindOf(id), SyncRules.keyOf(id), r.value()) to { state.shadow[id] = SyncRules.Shadow(r.local.hash, r.local.time) }
        }
        for (id in changes.remove) {
            val kind = SyncRules.kindOf(id)
            // Unpinned or ungrouped rather than closed: the others keep their tabs.
            val loose = if (kind == SharedTabs.PIN || kind == SharedTabs.GROUP) withContext(Dispatchers.Main) { board?.let { SharedTabs.loose(it, kind, SyncRules.keyOf(id)) } } else null
            outgoing += record(kind, SyncRules.keyOf(id), loose?.let { json(it) } ?: JSONObject.NULL, loose == null) to { state.shadow.remove(id); Unit }
        }
        // This device's tabs: when they change, and once a day to say it is still around.
        // "s" marks pinned and grouped tabs: devices already have those, so they aren't listed twice.
        val tabs = JSONArray().also { a ->
            localTabs.take(40).forEach { a.put(JSONObject().put("u", it.url).put("t", it.title).apply { if (it.pinned || it.groupId != null) put("s", 1) }) }
        }
        // The page in front, and since when: what the other devices offer to continue.
        val page = localPage
        if (page != null && page.url != prefs.getString("now_url", "")) {
            prefs.edit().putString("now_url", page.url).putString("now_title", page.title).putLong("now_at", now).apply()
        }
        val front = prefs.getString("now_url", "").orEmpty()
        val tabsHash = SyncRules.hash(tabs.toString() + front + now / 86_400_000L)
        if (tabsHash != prefs.getString("sync_tabs", "")) {
            val value = JSONObject().put("name", deviceName).put("time", now).put("tabs", tabs)
            if (front.isNotEmpty()) value.put("now", JSONObject().put("u", front).put("t", page?.takeIf { it.url == front }?.title ?: prefs.getString("now_title", "")).put("d", prefs.getLong("now_at", now)))
            outgoing += record("ls.tab", deviceId, value) to { prefs.edit().putString("sync_tabs", tabsHash).apply() }
        }
        val box = JSONArray(prefs.getString("sync_outbox", "[]"))
        for (i in 0 until box.length()) {
            val sent = box.getJSONObject(i)
            // Only this one leaves the box: another may have been added while we were sending.
            outgoing += record("ls.send", sent.getString("id"), sent) to {
                val now2 = JSONArray(prefs.getString("sync_outbox", "[]"))
                val left = JSONArray()
                for (j in 0 until now2.length()) now2.getJSONObject(j).let { if (it.getString("id") != sent.getString("id")) left.put(it) }
                prefs.edit().putString("sync_outbox", left.toString()).apply()
            }
        }

        // In pieces the server accepts. The far-off cursor asks it to send nothing back.
        var start = 0
        while (start < outgoing.size) {
            var end = start
            var size = 0
            while (end < outgoing.size && end - start < 400 && (end == start || size < 3_000_000)) size += outgoing[end++].first.toString().length
            val part = outgoing.subList(start, end)
            val body = JSONObject().put("cursor", 1_000_000_000_000L).put("changes", JSONArray().also { a -> part.forEach { a.put(it.first) } })
            YilanApi.call("/sync?app=liquidsurf", token, body)
            part.forEach { it.second() }
            save()
            start = end
        }
        state.cursor = cursor
        save()
        showDevices()
    }

    /** Returns the sites whose sign-ins arrived. */
    private fun apply(records: List<JSONObject>, key: ByteArray?): Set<String> {
        val hosts = HashSet<String>()
        if (records.isEmpty()) return hosts
        fun of(kind: String) = records.filter { it.getString("kind") == kind }
        library.applySync(of("ls.bookmark"), of("ls.reading"), of("ls.history"))
        favorites.applySync(of("ls.favorite"))
        settings.applySync(of("ls.setting"))
        val shared = records.filter { it.getString("kind") == SharedTabs.PIN || it.getString("kind") == SharedTabs.GROUP }
        if (shared.isNotEmpty()) board?.let { b ->
            SharedTabs.apply(b, shared.map(::incomingTabs), state.shadow.keys.mapTo(HashSet()) { SyncRules.keyOf(it) })
        }
        if (key != null) of("ls.cookie").filter { !it.optBoolean("deleted") }.forEach { r ->
            LoginVault.open(key, r.getJSONObject("value"))?.let { plain ->
                LoginVault.write(plain)
                hosts += JSONObject(plain).getString("host")
            }
        }
        return hosts
    }

    private suspend fun deliver(incoming: List<JSONObject>) {
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        val handled = handledIds()
        val pages = incoming.filter { it.getString("kind") == "ls.send" && !it.optBoolean("deleted") }.map { it.getJSONObject("value") }
            .filter { it.optString("from") != deviceId && it.optString("id") !in handled && it.optLong("time") >= weekAgo }
            // Pages are addressed to one device; older versions sent them without an address.
            .filter { it.optString("to").let { to -> to.isEmpty() || to == deviceId } }
            .map { SentPage(it.getString("id"), it.optString("name", "another device"), it.getString("url"), it.optString("title"), it.optLong("time")) }
        withContext(Dispatchers.Main) { pages.forEach { p -> if (received.none { it.id == p.id }) { received.add(p); notifySent(p) } } }
    }

    private fun notifySent(page: SentPage) = runCatching {
        val manager = appContext.getSystemService(android.app.NotificationManager::class.java)
        manager.createNotificationChannel(android.app.NotificationChannel("sent", "Pages from your devices", android.app.NotificationManager.IMPORTANCE_HIGH))
        val open = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(page.url)).setClass(appContext, com.example.liquidsurf.MainActivity::class.java)
        val tap = android.app.PendingIntent.getActivity(appContext, page.id.hashCode(), open, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(
            page.id.hashCode(),
            android.app.Notification.Builder(appContext, "sent").setSmallIcon(android.R.drawable.ic_menu_share)
                .setContentTitle(page.title.ifBlank { page.url }).setContentText(page.fromDevice).setContentIntent(tap).setAutoCancel(true).build(),
        )
    }

    private suspend fun showDevices() {
        val monthAgo = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
        val others = state.tabs.filter { it.key != deviceId && it.value.optLong("time") > monthAgo }.map { (id, o) ->
            val a = o.optJSONArray("tabs") ?: JSONArray()
            DeviceTabs(id, o.optString("name", "Device"), o.optLong("time"), (0 until a.length()).mapNotNull { i ->
                a.optJSONObject(i)?.takeIf { it.optInt("s") != 1 }?.let { SavedTab(it.optString("u"), it.optString("t")) }?.takeIf { it.url.isNotBlank() }
            }, o.optJSONObject("now")?.let { n -> LastPage(n.optString("u"), n.optString("t"), n.optLong("d")) }?.takeIf { it.url.startsWith("http") })
        }.sortedByDescending { it.time }
        withContext(Dispatchers.Main) { devices.clear(); devices.addAll(others) }
    }
}
