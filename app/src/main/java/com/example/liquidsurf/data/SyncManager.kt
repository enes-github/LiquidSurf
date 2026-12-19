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
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.update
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

    // Saved passwords, end-to-end encrypted (docs/PASSWORD_SYNC.md): a random vault key lives only on devices.
    var vaultOn by mutableStateOf(secrets.get("vault") != null); private set
    /** An account that already has a vault: this device can join it instead of starting another. */
    var vaultExists by mutableStateOf(prefs.getBoolean("vault_exists", false)); private set
    /** Set while this phone waits to be let into the vault. */
    var pairing by mutableStateOf<Pairing?>(null); private set
    /** Set while this device, which has the key, shows a code for another device to join with. */
    var invite by mutableStateOf<Invite?>(null); private set
    var inviteDone by mutableStateOf(false); private set
    /** The answer to this phone's pairing carried a key that doesn't match the account's vault. */
    @Volatile var pairingRefused = false; private set
    private val pairRequests = HashMap<String, VaultCrypto.Request>()
    private val pairReplies = HashMap<String, VaultCrypto.Reply>()
    /** The account has a recovery code for its passwords (the code itself is never stored anywhere). */
    var recoveryExists by mutableStateOf(prefs.getBoolean("recovery_exists", false)); private set

    /** The first sync after signing in, step by step (it can take a while); null at any other time. */
    val firstSync = kotlinx.coroutines.flow.MutableStateFlow<JobProgress?>(null)
    /** Hears what a sync is doing while a backup is being restored. */
    @Volatile private var watcher: ((Stage, Long, Long) -> Unit)? = null
    private fun report(stage: Stage, done: Long, total: Long = 0L) {
        firstSync.update { it?.on(stage, done, total) }
        watcher?.invoke(stage, done, total)
    }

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
    /** This phone's name, as other devices show it. */
    val deviceLabel: String get() = deviceName
    private val lock = Mutex()

    // ----------------------------------------------------------- what was last in step

    private class State {
        var cursor = 0L
        // Read and written by the sync's thread, and by the main one when history is cleared here only.
        val shadow = java.util.concurrent.ConcurrentHashMap<String, SyncRules.Shadow>()
        val tabs = HashMap<String, JSONObject>()
    }

    private val file = File(appContext.filesDir, "yilan_sync.json")
    private var state = load()

    private fun load(): State = State().also { s ->
        runCatching {
            val o = JSONObject(file.readText())
            s.cursor = o.optLong("cursor")
            o.optJSONObject("shadow")?.let { m -> m.keys().forEach { k -> val a = m.getJSONArray(k); s.shadow[k] = SyncRules.Shadow(a.getString(0), a.optLong(1)) } }
            o.optJSONObject("tabs")?.let { m -> m.keys().forEach { k -> s.tabs[k] = m.getJSONObject(k) } }
        }
    }

    @Synchronized
    private fun save() {
        val o = JSONObject().put("cursor", state.cursor)
        o.put("shadow", JSONObject().also { m -> state.shadow.forEach { (k, v) -> m.put(k, JSONArray().put(v.hash).put(v.time)) } })
        o.put("tabs", JSONObject().also { m -> state.tabs.forEach { (k, v) -> m.put(k, v) } })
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
            secrets.put("logins", null)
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
        val ids = visits.map { SyncRules.id("ls.history", SyncRules.hash("${it.url}|${it.time}")) }
        // A sync under way has already read the list: it must not note them as in step again, or the next one would
        // take their absence for a deletion.
        if (lock.isLocked) leftAlone += ids
        clearedHere += ids
        ids.forEach(state.shadow::remove)
        save()
    }

    /** Records cleared here only while a sync was running (see [keepOnAccount]). */
    private val leftAlone: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    /** Visits cleared on this phone only: the account's echo of having received them doesn't bring them back. */
    private val clearedHere: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private fun forget() {
        token = null
        secrets.put("token", null)
        secrets.put("logins", null)
        secrets.put("vault", null)
        vaultOn = false; vaultExists = false; recoveryExists = false; pairing = null; invite = null
        pairRequests.clear(); pairReplies.clear()
        signedIn = false
        devices.clear(); received.clear()
        prefs.edit().remove("sync_outbox").remove("vault_outbox").remove("vault_exists").remove("recovery_exists").remove("recovery_read").remove("now_url").remove("now_title").remove("sync_shared").apply()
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
        YilanApi.device = deviceId.take(36)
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

    // ----------------------------------------------------------- saved passwords

    // Outboxes are read, changed and written back from the main and the sync thread: one at a time.
    @Synchronized
    private fun queueRecord(kind: String, key: String, value: JSONObject?, deleted: Boolean = false) {
        val box = JSONArray(prefs.getString("vault_outbox", "[]"))
        box.put(JSONObject().put("kind", kind).put("key", key).put("value", value ?: JSONObject.NULL).put("deleted", deleted))
        prefs.edit().putString("vault_outbox", box.toString()).apply()
    }

    private fun forgetPasswordShadows() { state.shadow.keys.removeAll { SyncRules.kindOf(it) == "ls.password" }; save() }

    /** The first device: makes the vault key and sends everything saved here, sealed. */
    suspend fun enableVault(): String? {
        if (!signedIn) return "Sign in to your YılanSoft account first"
        if (vaultExists) return "Your account already has synced passwords: connect this device instead"
        withContext(Dispatchers.IO) {
            val key = VaultCrypto.newKey()
            secrets.put("vault", key)
            val id = ByteArray(8).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
            queueRecord("ls.pair", "vault", JSONObject().put("id", id).put("created", System.currentTimeMillis()).put("check", VaultCrypto.check(key)))
            forgetPasswordShadows()
        }
        withContext(Dispatchers.Main) { vaultOn = true; vaultExists = true }
        prefs.edit().putBoolean("vault_exists", true).apply()
        run()
        return null
    }

    /** Stops syncing passwords on this device. What is on the account stays there; the other devices go on. */
    fun disableVault() {
        secrets.put("vault", null)
        vaultOn = false
        pairing = null
        forgetPasswordShadows()
    }

    /** The new device: shows a code and waits for a device that has the key to answer it. */
    suspend fun startConnect(): String? {
        if (!signedIn) return "Sign in to your YılanSoft account first"
        val code = VaultCrypto.newCode()
        val (request, private) = VaultCrypto.makeRequest(code, deviceName)
        withContext(Dispatchers.Main) { pairing = Pairing(code, request, private); pairingRefused = false }
        queueRecord("ls.pair", "req-" + VaultCrypto.pairId(code), VaultLogins.json(request))
        run()
        return null
    }

    /** The new device has the other device's code (scanned or typed): ask to join with it and wait for the answer. */
    suspend fun joinWithCode(typed: String): String? {
        if (!signedIn) return "Sign in to your YılanSoft account first"
        val code = VaultCrypto.cleanCode(typed.removePrefix("liquidsurf-pair:")) ?: return "That code isn't right: it has 16 letters and numbers"
        val (request, private) = VaultCrypto.makeRequest(code, deviceName)
        withContext(Dispatchers.Main) { pairing = Pairing(code, request, private, scanned = true); pairingRefused = false }
        queueRecord("ls.pair", "req-" + VaultCrypto.pairId(code), VaultLogins.json(request))
        run()
        return null
    }

    /** The device with the key shows a code; whoever enters it is let in as soon as their request arrives. */
    suspend fun startInvite(): String? {
        if (secrets.get("vault") == null) return "Turn on password sync on this device first"
        withContext(Dispatchers.Main) { invite = Invite(VaultCrypto.newCode()); inviteDone = false }
        run()
        return null
    }

    fun cancelInvite() { invite = null; inviteDone = false }

    fun cancelConnect() {
        val p = pairing ?: return
        pairing = null
        queueRecord("ls.pair", "req-" + VaultCrypto.pairId(p.code), null, deleted = true)
    }

    /** The device with the key: lets the one showing [typed] (or scanned) join. Returns what went wrong, or null. */
    suspend fun approve(typed: String): String? {
        val vault = secrets.get("vault") ?: return "Turn on password sync on this device first"
        val code = VaultCrypto.cleanCode(typed) ?: return "That code isn't right: it has 16 letters and numbers"
        val pid = VaultCrypto.pairId(code)
        run()   // picks up a request made a moment ago
        val request = pairRequests[pid] ?: withContext(Dispatchers.IO) {
            runCatching {
                pull(0).first.lastOrNull { it.getString("kind") == "ls.pair" && it.getString("key") == "req-$pid" && !it.optBoolean("deleted") }
                    ?.getJSONObject("value")?.let(VaultLogins::request)
            }.getOrNull()
        } ?: return "No device is waiting with that code. Check it and try again"
        val reply = VaultCrypto.makeReply(code, request, vault) ?: return "That code doesn't match the one on the other device"
        queueRecord("ls.pair", "rep-$pid", VaultLogins.json(reply))
        run()
        return null
    }

    // ----- the recovery code (for when every device with the key is gone)

    private fun lastPair(records: List<JSONObject>, key: String): JSONObject? =
        records.lastOrNull { it.getString("kind") == "ls.pair" && it.getString("key") == key }?.takeIf { !it.optBoolean("deleted") }?.optJSONObject("value")

    /** A new recovery code, or what went wrong. The code before it stops working. */
    class Recovery(val code: String?, val problem: String?)

    /**
     * A device with the key: makes a recovery code and puts the key on the account, sealed with it. The code is only
     * handed out once the account has the record, and is kept nowhere.
     */
    suspend fun createRecovery(): Recovery {
        val vault = secrets.get("vault") ?: return Recovery(null, "Turn on password sync on this device first")
        runWhenFree()      // a vault just made is on the account first
        val check = prefs.getString("vault_check", "").orEmpty()
        if (check.isNotEmpty() && VaultCrypto.check(vault) != check) return Recovery(null, "This device has an old password key. Turn password sync off and on, then try again")
        val code = VaultCrypto.newRecoveryCode()
        val sealed = VaultCrypto.sealRecovery(vault, code)
        val now = System.currentTimeMillis()
        val record = JSONObject().put("kind", "ls.pair").put("key", "recovery").put("updatedAt", now).put("deleted", false)
            .put("value", JSONObject().put("v", 1).put("created", now).put("iv", sealed.iv).put("data", sealed.data))
        val sent = withContext(Dispatchers.IO) {
            runCatching { YilanApi.call("/sync?app=liquidsurf", token, JSONObject().put("cursor", 1_000_000_000_000L).put("changes", JSONArray().put(record))) }.isSuccess
        }
        if (!sent) return Recovery(null, "The code couldn't be saved to your account. Check your connection and make one again")
        withContext(Dispatchers.Main) { recoveryExists = true }
        prefs.edit().putBoolean("recovery_exists", true).apply()
        return Recovery(code, null)
    }

    /** A device without the key: gets it with the recovery code [typed]. Returns what went wrong, or null. */
    suspend fun useRecovery(typed: String): String? {
        if (!signedIn) return "Sign in to your YılanSoft account first"
        val code = VaultCrypto.cleanRecoveryCode(typed) ?: return "That isn't a recovery code: it has 24 letters and numbers"
        val records = withContext(Dispatchers.IO) { runCatching { pull(0).first }.getOrNull() } ?: return "No connection"
        val vault = lastPair(records, "vault") ?: return "This account has no synced passwords"
        val sealed = lastPair(records, "recovery") ?: return "No recovery code was made for this account. Connect with a device that has your passwords instead"
        val key = VaultCrypto.openRecovery(code, sealed.optString("iv"), sealed.optString("data"))
            ?: return "That code doesn't open your passwords. Check it, and use the newest one you made"
        if (VaultCrypto.check(key) != vault.optString("check")) return "That code is for passwords this account no longer has"
        lock.withLock {
            secrets.put("vault", key)
            prefs.edit().putBoolean("vault_exists", true).putString("vault_check", vault.optString("check")).apply()
            // Everything again, so the passwords sealed with the key arrive before this phone's own are sent.
            state.cursor = 0L
            forgetPasswordShadows()
            withContext(Dispatchers.Main) { vaultOn = true; vaultExists = true; pairing = null }
        }
        runWhenFree()
        return null
    }

    /** Pairing records from the server: what is waiting for us, and the answer to our own request. */
    private suspend fun takePairing(incoming: List<JSONObject>) {
        for (r in incoming) {
            if (r.getString("kind") != "ls.pair") continue
            val key = r.getString("key")
            val value = r.optJSONObject("value")?.takeIf { !r.optBoolean("deleted") }
            when {
                key == "vault" -> {
                    val exists = value != null
                    withContext(Dispatchers.Main) { vaultExists = exists }
                    // The account vault's check value: a key offered in a pairing must match it.
                    prefs.edit().putBoolean("vault_exists", exists).putString("vault_check", value?.optString("check").orEmpty()).apply()
                }
                key == "recovery" -> {
                    val exists = value != null
                    withContext(Dispatchers.Main) { recoveryExists = exists }
                    prefs.edit().putBoolean("recovery_exists", exists).apply()
                }
                key.startsWith("req-") -> if (value == null) pairRequests.remove(key.removePrefix("req-")) else runCatching { pairRequests[key.removePrefix("req-")] = VaultLogins.request(value) }
                key.startsWith("rep-") -> if (value == null) pairReplies.remove(key.removePrefix("rep-")) else runCatching { pairReplies[key.removePrefix("rep-")] = VaultLogins.reply(value) }
            }
        }
        // A code shown here: the request made with it gets its answer without anyone pressing anything.
        val shown = invite
        val vault = secrets.get("vault")
        if (shown != null && vault != null) {
            val pid = VaultCrypto.pairId(shown.code)
            val request = pairRequests[pid]
            val answer = request?.let { VaultCrypto.makeReply(shown.code, it, vault) }
            if (answer != null) {
                queueRecord("ls.pair", "rep-$pid", VaultLogins.json(answer))
                withContext(Dispatchers.Main) { invite = null; inviteDone = true }
            }
        }
        val mine = pairing ?: return
        val pid = VaultCrypto.pairId(mine.code)
        val reply = pairReplies[pid] ?: return
        val key = VaultCrypto.openReply(mine.code, mine.request, mine.private, reply) ?: return
        // A device with an old or different vault key must not be let in: its key couldn't open the account's passwords.
        val check = prefs.getString("vault_check", "").orEmpty()
        if (check.isNotEmpty() && VaultCrypto.check(key) != check) {
            pairingRefused = true
            return
        }
        // Kept before the key is: if this sync is cut off here, the next one reads everything, with the key.
        state.cursor = 0L
        forgetPasswordShadows()
        secrets.put("vault", key)
        queueRecord("ls.pair", "req-$pid", null, deleted = true)
        queueRecord("ls.pair", "rep-$pid", null, deleted = true)
        withContext(Dispatchers.Main) { vaultOn = true; pairing = null }
    }

    private class OpenedLogins(val incoming: List<SavedLogin>, val gone: Set<String>)

    /** Unseals arrived logins: not on the main thread. */
    private fun openLogins(records: List<JSONObject>, vault: ByteArray): OpenedLogins {
        val incoming = ArrayList<SavedLogin>()
        val gone = HashSet<String>()
        for (r in records) {
            if (r.optBoolean("deleted")) gone += r.getString("key")
            else r.optJSONObject("value")?.let { VaultLogins.open(vault, it) }?.let(incoming::add)
        }
        return OpenedLogins(incoming, gone)
    }

    private fun applyPasswords(o: OpenedLogins, vault: ByteArray) {
        if (o.gone.isNotEmpty()) PasswordStore.removeSync(appContext) { VaultCrypto.recordKey(vault, it.host, it.username) in o.gone }
        if (o.incoming.isNotEmpty()) PasswordStore.applySync(appContext, o.incoming)
    }

    // ----------------------------------------------------------- sync

    /** Queue a page for one of the user's other devices; it is uploaded on the next sync. */
    @Synchronized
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

    /** One sync of its own, after any that is under way: what changed a moment ago is sure to be in it. */
    suspend fun runWhenFree() {
        while (token != null && board != null) {
            if (tryRun()) return
            delay(150)
        }
    }

    suspend fun run() { tryRun() }

    /** False when a sync was already under way. */
    private suspend fun tryRun(): Boolean {
        if (token == null || board == null) return true
        if (!lock.tryLock()) return false
        try {
            withContext(Dispatchers.Main) { busy = true; status = "Syncing…" }
            try {
                val account = account.lowercase()
                // Seen before: synced in an earlier version, or in an earlier run.
                val first = prefs.getString("first_sync", "") != account && state.cursor == 0L
                if (first) firstSync.value = JobProgress.of(JobKind.FIRST_SYNC, Stage.RECEIVE to 45f, Stage.TAKE_IN to 15f, Stage.SEND to 40f).committed()
                withContext(Dispatchers.IO) { syncOnce() }
                prefs.edit().putString("first_sync", account).apply()
                firstSync.update { it?.finished() }
                withContext(Dispatchers.Main) {
                    lastSync = System.currentTimeMillis()
                    prefs.edit().putLong("sync_last", lastSync).apply()
                    status = if (pairingRefused) "The other device has an old password key. Turn password sync off and on there, then try again" else "Up to date"
                }
            } catch (e: YilanApi.Failure) {
                firstSync.update { it?.failed("Sync failed", changed = true) }
                withContext(Dispatchers.Main) {
                    if (e.status == 401) { forget(); status = "Sign in again to keep syncing" } else status = "Sync failed"
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                firstSync.value = null
                throw e
            } catch (e: Exception) {
                firstSync.update { it?.failed("Sync failed", changed = true) }
                android.util.Log.w("LiquidSurf", "Sync failed", e)
                Usage.add("sync_error")
                withContext(Dispatchers.Main) { status = "Sync failed" }
            } finally {
                // Also when the screen that asked went away: "busy" must never be left standing.
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) { busy = false; if (status == "Syncing…") status = "" }
            }
        } finally { lock.unlock() }
        return true
    }

    // ----------------------------------------------------------- restoring a backup

    /**
     * What a restore brought back and the account hasn't been sent yet: record id -> when. Until it is, a record of the
     * account that says it was deleted once (before the backup was restored) doesn't take it away again.
     */
    private val restored: HashMap<String, Long> = HashMap<String, Long>().also { m ->
        runCatching { JSONObject(prefs.getString("restore_pending", "{}").orEmpty()).let { o -> o.keys().forEach { k -> m[k] = o.optLong(k) } } }
    }

    private fun saveRestored(now: Boolean = false) {
        val text = synchronized(restored) { JSONObject().also { o -> restored.forEach { (k, v) -> o.put(k, v) } }.toString() }
        prefs.edit().putString("restore_pending", text).let { if (now) it.commit() else it.apply() }
    }

    /** Takes in what the account has before a backup is restored. Its own sync, so giving up waiting breaks nothing. */
    suspend fun settle(watch: (Stage, Long, Long) -> Unit) {
        watcher = watch
        try { kotlinx.coroutines.CoroutineScope(Dispatchers.Main + kotlinx.coroutines.SupervisorJob()).launch { runWhenFree() }.join() } finally { watcher = null }
    }

    /** Notes, before anything is put in place, what a backup brings back (written to the disk at once). */
    fun expect(ids: Collection<String>) {
        val now = System.currentTimeMillis()
        synchronized(restored) { ids.forEach { restored[it] = now } }
        saveRestored(now = true)
    }

    /** Runs [change] with no sync in between; what came back goes up with the next one ([send]). */
    suspend fun <T> undisturbed(change: suspend () -> T): T = lock.withLock { change() }

    suspend fun send(watch: (Stage, Long, Long) -> Unit) {
        watcher = watch
        try { runWhenFree() } finally { watcher = null }
    }

    /** A group that came back from a backup and is also on the account: the account's, with the tabs only the backup had. */
    private fun joined(r: JSONObject, here: JSONObject): JSONObject {
        val value = r.optJSONObject("value") ?: return r
        val tabs = value.optJSONArray("tabs") ?: return r
        val listed = (0 until tabs.length()).mapNotNull { tabs.optJSONObject(it) }
        val ids = listed.mapTo(HashSet()) { it.optString("id") }
        val urls = listed.mapTo(HashSet()) { it.optString("u") }
        val mine = here.optJSONArray("tabs") ?: return r
        val all = JSONArray().also { a -> listed.forEach { a.put(it) } }
        for (i in 0 until mine.length()) mine.optJSONObject(i)?.let { if (it.optString("id") !in ids && it.optString("u") !in urls) all.put(it) }
        return JSONObject(r.toString()).put("value", JSONObject(value.toString()).put("tabs", all))
    }

    // ----------------------------------------------------------- backups kept on the account

    /** A backup kept on the account: when it was made, and its size in bytes. */
    data class OnlineBackup(val at: Long, val size: Long)

    /** Newest first. Throws when the account can't be reached. */
    suspend fun backups(): List<OnlineBackup> = withContext(Dispatchers.IO) {
        val a = YilanApi.call("/backups?app=liquidsurf", token ?: throw YilanApi.Failure(401, "signed_out")).getJSONArray("backups")
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { OnlineBackup(it.getLong("at"), it.optLong("size")) }.sortedByDescending { it.at }
    }

    /** Returns when the account says it was made. */
    suspend fun uploadBackup(bytes: ByteArray, watch: (Long) -> Unit = {}): Long = withContext(Dispatchers.IO) {
        YilanFiles.put("/backup?app=liquidsurf", token ?: throw YilanApi.Failure(401, "signed_out"), bytes) { ensureActive(); watch(it) }.getLong("at")
    }

    /** Into [out]; [watch] hears how many bytes have come, of how many (0: not said). */
    suspend fun downloadBackup(at: Long, out: java.io.OutputStream, watch: (Long, Long) -> Unit) = withContext(Dispatchers.IO) {
        YilanFiles.get("/backup?app=liquidsurf&at=$at", token ?: throw YilanApi.Failure(401, "signed_out"), out, BackupFile.MAX_BYTES) { done, total -> ensureActive(); watch(done, total) }
    }

    suspend fun removeBackup(at: Long) = withContext(Dispatchers.IO) {
        YilanApi.call("/backup/remove?app=liquidsurf", token ?: throw YilanApi.Failure(401, "signed_out"), JSONObject().put("at", at)); Unit
    }

    /** The first sync's result has been seen. */
    fun firstSyncSeen() { firstSync.update { if (it?.phase == JobPhase.RUNNING) it else null } }

    /** Everything the server has after [cursor], and the cursor to continue from. */
    private fun pull(cursor: Long): Pair<List<JSONObject>, Long> {
        var at = cursor
        val out = ArrayList<JSONObject>()
        do {
            val reply = YilanApi.call("/sync?app=liquidsurf", token, JSONObject().put("cursor", at).put("changes", JSONArray()))
            val changes = reply.getJSONArray("changes")
            for (i in 0 until changes.length()) {
                // A record this app can't read is left out (logged); it must not stop the records after it.
                val r = changes.optJSONObject(i)
                if (r != null && r.opt("kind") is String && r.opt("key") is String) out += r
                else android.util.Log.w("LiquidSurf", "Sync record skipped: no kind or key")
            }
            report(Stage.RECEIVE, out.size.toLong())
            at = reply.getLong("cursor")
        } while (reply.optBoolean("hasMore"))
        return out to at
    }

    private class Record(val local: SyncRules.Local, val value: () -> JSONObject)

    /** This phone's data at one moment: quick to copy, so the main thread is hardly held. */
    private class Here(
        val library: LibraryLists, val favorites: List<Favorite>, val dismissed: List<String>, val board: List<SharedTabs.Record>,
        val settings: Map<String, Any>, val highlights: List<Highlight>, val logins: List<SavedLogin>,
    )

    /** Main thread. */
    private fun look(vault: ByteArray?): Here {
        if (vault != null) PasswordStore.ensure(appContext)
        return Here(library.lists(), favorites.items.toList(), favorites.dismissed.toList(), board?.let { SharedTabs.records(it) }.orEmpty(),
            settings.values(), Highlights.all.toList(), if (vault != null) PasswordStore.logins.toList() else emptyList())
    }

    /** [here] as records. Thousands of entries are hashed: not on the main thread. */
    private fun records(here: Here, vault: ByteArray?): Map<String, Record> {
        val out = HashMap<String, Record>()
        fun add(kind: String, name: String, value: JSONObject, time: Long = 0L) {
            out[SyncRules.id(kind, name)] = Record(SyncRules.Local(SyncRules.hash(canonical(value)), time)) { value }
        }
        here.library.bookmarks.forEach { add("ls.bookmark", SyncRules.hash(it.url), page(it.url, it.title, it.time).apply { it.folder?.let { f -> put("f", f) } }) }
        here.library.reading.forEach { add("ls.reading", SyncRules.hash(it.url), page(it.url, it.title, it.time)) }
        here.library.history.forEach { add("ls.history", SyncRules.hash("${it.url}|${it.time}"), page(it.url, it.title, it.time), it.time) }
        here.favorites.forEach { add("ls.favorite", SyncRules.hash(it.url + "|" + it.name), JSONObject().put("n", it.name).put("u", it.url).put("s", it.slot)) }
        here.dismissed.forEach { add("ls.favorite", "x" + SyncRules.hash(it), JSONObject().put("x", it)) }
        here.board.forEach { r -> out[SyncRules.id(r.kind, r.key)] = Record(SyncRules.Local(SyncRules.hash(r.mark))) { json(r.value) } }
        AppSettings.exported(here.settings).forEach { (name, value) -> add("ls.setting", name, value) }
        here.highlights.forEach { add(Highlights.KIND, it.id, Highlights.value(it)) }
        if (vault != null) here.logins.forEach { l ->
            val plain = VaultLogins.plain(l)
            // Compared by the plain fields: the sealed form is different every time.
            out[SyncRules.id("ls.password", VaultCrypto.recordKey(vault, l.host, l.username))] = Record(SyncRules.Local(SyncRules.hash(canonical(plain)))) { VaultLogins.seal(vault, plain) }
        }
        return out
    }

    /** Whether what [kinds] are about is still as it was in [then]. Main thread. */
    private fun unchanged(then: Here, kinds: Set<String>): Boolean {
        fun about(vararg k: String) = k.any { it in kinds }
        // (Bookmarks, reading list and history are compared by Library.adopt itself.)
        return (!about("ls.favorite") || (favorites.items.toList() == then.favorites && favorites.dismissed.toList() == then.dismissed)) &&
            (!about("ls.setting") || settings.values() == then.settings) &&
            (!about(Highlights.KIND) || Highlights.all.toList() == then.highlights) &&
            (!about("ls.password") || PasswordStore.logins.toList() == then.logins) &&
            (!about(SharedTabs.PIN, SharedTabs.GROUP) || board?.let { SharedTabs.records(it).map { r -> r.key to r.mark } }.orEmpty() == then.board.map { r -> r.key to r.mark })
    }

    private fun page(url: String, title: String, time: Long) = JSONObject().put("u", url).put("t", title).put("d", time)

    /** The same content always gives the same text, whatever order the keys came in. */
    private fun canonical(o: JSONObject): String = o.keys().asSequence().sorted().joinToString("|") { "$it=${o.get(it)}" }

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
        // Website sign-ins are not synced any more (websites refuse a session that moved to another device).
        // What an earlier version stored here is dropped; the records it sent are deleted from the account below.
        if (secrets.get("logins") != null) secrets.put("logins", null)
        var vault = secrets.get("vault")
        val (news, cursor) = pull(state.cursor)
        var incoming = news
        // 2.0.1 read past a recovery code made elsewhere: asked for once, without reading anything else again.
        if (!prefs.getBoolean("recovery_read", false)) {
            if (vault != null && state.cursor > 0) takePairing(pull(0).first.filter { it.getString("kind") == "ls.pair" && it.getString("key") == "recovery" })
            prefs.edit().putBoolean("recovery_read", true).apply()
        }
        takePairing(incoming)
        // Just let into the vault: the passwords sealed with its key come now, in this same sync. Only they are missing
        // here, so nothing else is read again.
        if (vault == null) secrets.get("vault")?.let { key ->
            vault = key
            incoming = news.filter { it.getString("kind") != "ls.password" } + pull(0).first.filter { it.getString("kind") == "ls.password" }
        }
        val vaultKey = vault
        val back = synchronized(restored) { HashMap(restored) }

        // --- take in what other devices changed
        for (r in incoming) if (r.getString("kind") == "ls.tab") {
            val tabs = r.optJSONObject("value")
            if (r.optBoolean("deleted") || tabs == null) state.tabs.remove(r.getString("key")) else state.tabs[r.getString("key")] = tabs
        }
        /** The records to take in, given what is here. */
        fun choose(before: Map<String, Record>): List<JSONObject> {
            val out = ArrayList<JSONObject>()
            for (r in incoming) {
                val kind = r.getString("kind")
                if (kind == "ls.tab" || kind == "ls.send" || kind == "ls.pair" || kind == "ls.cookie" || (kind == "ls.password" && vaultKey == null)) continue
                val id = SyncRules.id(kind, r.getString("key"))
                val here = before[id]
                if (here == null && id in clearedHere && id !in back) continue
                if (here != null && id in back) {
                    // Restored from a backup and not sent yet: an older deletion doesn't undo that, nor (for a day) an older
                    // setting. Forgetting what was last in step makes sure ours goes up.
                    val gone = r.optBoolean("deleted") || r.optJSONObject("value")?.optBoolean("loose") == true
                    if (gone || (kind == "ls.setting" && System.currentTimeMillis() - back.getValue(id) < 24 * 3600_000L)) { state.shadow.remove(id); continue }
                    if (kind == SharedTabs.GROUP) { out += joined(r, here.value()); continue }
                }
                if (SyncRules.accepts(here?.local, state.shadow[id])) out += r
            }
            return out
        }
        // Compared and joined off the main thread; then, in one go there, what is here is checked to be still the same,
        // changed, and copied again. If you changed something meanwhile it is done over, and the last time in one piece.
        var applied: List<JSONObject> = emptyList()
        var round = 0
        var found: Here? = null
        while (found == null) {
            val here = withContext(Dispatchers.Main) { look(vaultKey) }
            applied = choose(records(here, vaultKey))
            if (applied.isEmpty()) { found = here; break }
            report(Stage.TAKE_IN, 0L, applied.size.toLong())
            if (++round > 4) {
                found = withContext(Dispatchers.Main) {
                    applied = choose(records(look(vaultKey), vaultKey))
                    apply(applied, null, vaultKey?.let { openLogins(applied.filter { r -> r.getString("kind") == "ls.password" }, it) }, vaultKey)
                    look(vaultKey)
                }
                break
            }
            fun of(kind: String) = applied.filter { it.getString("kind") == kind }
            val plan = LibraryMerge.sync(here.library, of("ls.bookmark"), of("ls.reading"), of("ls.history"))
            val logins = vaultKey?.let { openLogins(of("ls.password"), it) }
            val kinds = applied.mapTo(HashSet()) { it.getString("kind") }
            found = withContext(Dispatchers.Main) { if (unchanged(here, kinds) && library.adopt(plan)) { apply(applied, plan, logins, vaultKey); look(vaultKey) } else null }
        }
        val now = found!!
        val local = records(now, vaultKey)
        for (r in applied) {
            val id = SyncRules.id(r.getString("kind"), r.getString("key"))
            val here = local[id]
            // A group joined with a backup's tabs is not what the account has yet.
            if (r.optBoolean("deleted") || (id in back && r.getString("kind") == SharedTabs.GROUP)) state.shadow.remove(id)
            else if (here != null) state.shadow[id] = SyncRules.Shadow(here.local.hash, here.local.time)
            // "No longer shared": nothing left here to remember, and nothing to delete later.
            else if (r.getString("kind") == SharedTabs.PIN || r.getString("kind") == SharedTabs.GROUP) state.shadow.remove(id)
        }
        report(Stage.TAKE_IN, applied.size.toLong(), applied.size.toLong())
        deliver(incoming)

        // --- send what changed here
        val floor = if (now.library.history.size >= HISTORY_CAP) now.library.history.last().time else 0L
        val changes = SyncRules.changes(local.mapValues { it.value.local }, state.shadow, floor)
        changes.forget.forEach(state.shadow::remove)

        val time = System.currentTimeMillis()
        fun record(kind: String, name: String, value: Any, deleted: Boolean = false) =
            JSONObject().put("kind", kind).put("key", name).put("value", value).put("updatedAt", time).put("deleted", deleted)
        val outgoing = ArrayList<Pair<JSONObject, () -> Unit>>()
        for (id in changes.send) {
            val r = local.getValue(id)
            outgoing += record(SyncRules.kindOf(id), SyncRules.keyOf(id), r.value()) to { state.shadow[id] = SyncRules.Shadow(r.local.hash, r.local.time) }
        }
        // Without the key a device must never read "no passwords here" as "they were all deleted".
        for (id in changes.remove.filter { (vaultKey != null || SyncRules.kindOf(it) != "ls.password") && it !in leftAlone }) {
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
            prefs.edit().putString("now_url", page.url).putString("now_title", page.title).putLong("now_at", time).apply()
        }
        val front = prefs.getString("now_url", "").orEmpty()
        val tabsHash = SyncRules.hash(tabs.toString() + front + time / 86_400_000L)
        if (tabsHash != prefs.getString("sync_tabs", "")) {
            val value = JSONObject().put("name", deviceName).put("time", time).put("tabs", tabs)
            if (front.isNotEmpty()) value.put("now", JSONObject().put("u", front).put("t", page?.takeIf { it.url == front }?.title ?: prefs.getString("now_title", "")).put("d", prefs.getLong("now_at", time)))
            outgoing += record("ls.tab", deviceId, value) to { prefs.edit().putString("sync_tabs", tabsHash).apply() }
        }
        val box = JSONArray(prefs.getString("sync_outbox", "[]"))
        for (i in 0 until box.length()) {
            val sent = box.getJSONObject(i)
            // Only this one leaves the box: another may have been added while we were sending.
            outgoing += record("ls.send", sent.getString("id"), sent) to { synchronized(this) {
                val now2 = JSONArray(prefs.getString("sync_outbox", "[]"))
                val left = JSONArray()
                for (j in 0 until now2.length()) now2.getJSONObject(j).let { if (it.getString("id") != sent.getString("id")) left.put(it) }
                prefs.edit().putString("sync_outbox", left.toString()).apply()
            } }
        }

        // Vault marker and pairing answers wait here until they are sent.
        val vaultBox = JSONArray(prefs.getString("vault_outbox", "[]"))
        for (i in 0 until vaultBox.length()) {
            val item = vaultBox.getJSONObject(i)
            val sentText = item.toString()
            outgoing += record(item.getString("kind"), item.getString("key"), item.opt("value") ?: JSONObject.NULL, item.optBoolean("deleted")) to { synchronized(this) {
                // Only this exact entry leaves: a newer one for the same key, queued meanwhile, waits for the next sync.
                val left = JSONArray(prefs.getString("vault_outbox", "[]"))
                val rest = JSONArray()
                var removed = false
                for (j in 0 until left.length()) left.getJSONObject(j).let { if (!removed && it.toString() == sentText) removed = true else rest.put(it) }
                prefs.edit().putString("vault_outbox", rest.toString()).apply()
            } }
        }

        // In pieces the server accepts. The far-off cursor asks it to send nothing back.
        var start = 0
        report(Stage.SEND, 0L, outgoing.size.toLong())
        while (start < outgoing.size) {
            var end = start
            var size = 0
            while (end < outgoing.size && end - start < 400 && (end == start || size < 3_000_000)) size += outgoing[end++].first.toString().length
            val part = outgoing.subList(start, end)
            val body = JSONObject().put("cursor", 1_000_000_000_000L).put("changes", JSONArray().also { a -> part.forEach { a.put(it.first) } })
            YilanApi.call("/sync?app=liquidsurf", token, body)
            part.forEach { it.second() }
            leftAlone.forEach(state.shadow::remove)
            save()
            start = end
            report(Stage.SEND, end.toLong(), outgoing.size.toLong())
        }
        leftAlone.forEach(state.shadow::remove)
        leftAlone.clear()
        state.cursor = cursor
        save()
        if (back.isNotEmpty()) { synchronized(restored) { back.forEach { (id, at) -> restored.remove(id, at) } }; saveRestored() }
        showDevices()
    }

    /** Main thread. [plan]: the library's part, already put in place. */
    private fun apply(records: List<JSONObject>, plan: LibraryPlan?, logins: OpenedLogins?, vault: ByteArray?) {
        if (records.isEmpty()) return
        fun of(kind: String) = records.filter { it.getString("kind") == kind }
        if (plan == null) library.applySync(of("ls.bookmark"), of("ls.reading"), of("ls.history"))
        favorites.applySync(of("ls.favorite"))
        settings.applySync(of("ls.setting"))
        Highlights.applySync(of(Highlights.KIND))
        if (vault != null && logins != null) applyPasswords(logins, vault)
        val shared = records.filter { it.getString("kind") == SharedTabs.PIN || it.getString("kind") == SharedTabs.GROUP }
        if (shared.isNotEmpty()) board?.let { b ->
            SharedTabs.apply(b, shared.map(::incomingTabs), state.shadow.keys.mapTo(HashSet()) { SyncRules.keyOf(it) })
        }
    }

    private suspend fun deliver(incoming: List<JSONObject>) {
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        val handled = handledIds()
        val pages = incoming.filter { it.getString("kind") == "ls.send" && !it.optBoolean("deleted") }.mapNotNull { it.optJSONObject("value") }
            .filter { it.optString("from") != deviceId && it.optString("id") !in handled && it.optLong("time") >= weekAgo }
            // Only web pages can be offered and opened (the notification hands the address to Android).
            .filter { it.optString("id").isNotEmpty() && com.example.liquidsurf.web.isWebUrl(it.optString("url")) }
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
                a.optJSONObject(i)?.takeIf { it.optInt("s") != 1 }?.let { SavedTab(it.optString("u"), it.optString("t")) }?.takeIf { com.example.liquidsurf.web.isWebUrl(it.url) }
            }, o.optJSONObject("now")?.let { n -> LastPage(n.optString("u"), n.optString("t"), n.optLong("d")) }?.takeIf { com.example.liquidsurf.web.isWebUrl(it.url) })
        }.sortedByDescending { it.time }
        withContext(Dispatchers.Main) { devices.clear(); devices.addAll(others) }
    }
}
