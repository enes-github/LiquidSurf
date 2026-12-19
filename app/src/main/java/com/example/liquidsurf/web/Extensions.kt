package com.example.liquidsurf.web

import android.content.Context
import android.webkit.WebView
import androidx.compose.runtime.mutableStateListOf
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject

/**
 * Installed user scripts and Chrome extensions: kept on this phone (not synced), put into pages through one loader
 * script before the page's own, and answered through one message channel ("LSGM") that only they can use (each
 * carries a secret made fresh for every page and held where page scripts can't read it).
 */
object Extensions {
    const val CHANNEL = "LSGM"
    /** Where an extension's own files are served from to pages (never a real address). */
    const val FILES_HOST = "lsext.invalid"

    val scripts = mutableStateListOf<UserScript>()
    val chrome = mutableStateListOf<ChromeExtension>()

    private var dir: java.io.File? = null
    private var appContext: Context? = null
    /** GM values per script (and chrome.storage per extension): id -> JSON object, kept in files. */
    private val values = java.util.concurrent.ConcurrentHashMap<String, JSONObject>()
    private val views = java.util.WeakHashMap<WebView, List<ScriptHandler>>()
    /** The secrets the current pages' loaders were given: secret -> extension id. */
    private val secrets = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Opens a new tab (GM_openInTab); set by the screen. */
    @Volatile var openTab: ((String, Boolean) -> Unit)? = null

    fun init(context: Context) {
        if (dir != null) return
        appContext = context.applicationContext
        dir = java.io.File(context.filesDir, "extensions").apply { mkdirs() }
        load()
    }

    private fun load() {
        scripts.clear(); chrome.clear()
        val d = dir ?: return
        d.listFiles { f -> f.name.endsWith(".script.json") }?.sortedBy { it.lastModified() }?.forEach { f ->
            runCatching { UserScripts.fromJson(JSONObject(f.readText())) }.getOrNull()?.let { scripts += it }
        }
        d.listFiles { f -> f.isDirectory && f.name.startsWith("ext-") }?.sortedBy { it.lastModified() }?.forEach { f ->
            runCatching { readExtension(f) }.getOrNull()?.let { chrome += it }
        }
        d.listFiles { f -> f.name.endsWith(".values.json") }?.forEach { f ->
            runCatching { values[f.name.removeSuffix(".values.json")] = JSONObject(f.readText()) }
        }
    }

    // ---- user scripts ----

    /** Installs (or updates) a script: its @require files are fetched now and kept, so nothing else is loaded later. */
    fun installScript(source: String, sourceUrl: String, fetch: (String) -> String? = ::get): Result<UserScript> = runCatching {
        val meta = UserScripts.parse(source) ?: error("Not a user script")
        val reqs = LinkedHashMap<String, String>()
        for (r in meta.requires) {
            val body = fetch(r) ?: error("Couldn't load $r")
            if (body.length > UserScripts.MAX_REQUIRE) error("Too large: $r")
            if (!UserScripts.integrityOk(r, body)) error("Doesn't match its hash: $r")
            reqs[r] = body
        }
        val id = UserScripts.idOf(meta)
        val old = scripts.firstOrNull { it.id == id }
        val s = UserScript(id, meta, source, reqs, sourceUrl, old?.enabled ?: true, old?.offSites ?: emptySet(), old?.allowPrivate ?: false,
            old?.installedAt ?: System.currentTimeMillis(), System.currentTimeMillis())
        saveScript(s)
        s
    }

    /** The lists and the pages' loaders change on the main thread only (installs and updates run in the background). */
    private fun onMain(f: () -> Unit) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) f() else android.os.Handler(android.os.Looper.getMainLooper()).post(f)
    }

    fun saveScript(s: UserScript) = onMain {
        val i = scripts.indexOfFirst { it.id == s.id }
        if (i >= 0) scripts[i] = s else scripts += s
        writeScript(s)
        refresh()
    }

    fun remove(id: String) = onMain {
        scripts.removeAll { it.id == id }
        chrome.removeAll { it.id == id }
        dir?.let { d ->
            java.io.File(d, "$id.script.json").delete()
            java.io.File(d, "$id.values.json").delete()
            java.io.File(d, id).deleteRecursively()
        }
        values.remove(id)
        refresh()
    }

    /** Looks for a newer version of [s] (its @updateURL, else @downloadURL); installs it keeping your switches. */
    fun checkUpdate(s: UserScript, fetch: (String) -> String? = ::get): Boolean {
        val metaUrl = s.meta.updateURL.ifBlank { s.meta.downloadURL }.ifBlank { s.sourceUrl.takeIf { UserScripts.isScriptUrl(it) }.orEmpty() }
        if (metaUrl.isBlank()) return false
        val remote = fetch(metaUrl)?.let { UserScripts.parse(it) } ?: return false
        if (!UserScripts.newer(s.meta.version, remote.version)) { saveScript(s.copy(checkedAt = System.currentTimeMillis())); return false }
        val full = fetch(s.meta.downloadURL.ifBlank { metaUrl.replace(".meta.js", ".user.js") }) ?: return false
        if (UserScripts.idOf(UserScripts.parse(full) ?: return false) != s.id) return false
        return installScript(full, s.sourceUrl, fetch).isSuccess
    }

    /** Daily: every script that hasn't been checked for a day. */
    fun checkUpdatesDue(now: Long = System.currentTimeMillis()) {
        scripts.toList().filter { now - it.checkedAt > 24 * 3600 * 1000L }.forEach { runCatching { checkUpdate(it) } }
    }

    // ---- backup ----

    private fun valuesOf(id: String): JSONObject = values[id]?.let { v -> synchronized(v) { JSONObject(v.toString()) } } ?: JSONObject()

    /** Everything installed, with its switches and what it stored. Extensions come with their names. */
    fun forBackup(): Pair<List<com.example.liquidsurf.data.BackupScript>, List<Pair<String, com.example.liquidsurf.data.BackupExtension>>> =
        scripts.toList().map { com.example.liquidsurf.data.BackupScript(it, valuesOf(it.id)) } to
            chrome.toList().map { it.name to com.example.liquidsurf.data.BackupExtension(it.sourceUrl, it.enabled, it.allowPrivate, it.offSites, it.files, valuesOf(it.id)) }

    /** What the backup stored comes back where nothing is stored here now. */
    private fun restoreValues(id: String, stored: JSONObject) {
        if (stored.length() == 0) return
        val v = values.getOrPut(id) { JSONObject() }
        synchronized(v) {
            val added = ArrayList<String>()
            stored.keys().forEach { k -> if (k.length in 1..200 && !v.has(k)) { v.put(k, stored.get(k)); added += k } }
            if (v.toString().length > UserScripts.MAX_VALUES) added.forEach { v.remove(it) }
            else dir?.let { java.io.File(it, "$id.values.json").writeText(v.toString()) }
        }
    }

    /**
     * Puts a backup's script back (checked by BackupFile). A newer version already here stays; its switches come back.
     * Writes files, so not on the main thread; [restored] then shows it.
     */
    fun restoreScript(b: com.example.liquidsurf.data.BackupScript): UserScript {
        val id = UserScripts.idOf(b.script.meta)
        val here = scripts.firstOrNull { it.id == id }
        restoreValues(id, b.values)
        val s = if (here != null && !UserScripts.newer(here.meta.version, b.script.meta.version))
            here.copy(enabled = b.script.enabled, offSites = b.script.offSites, allowPrivate = b.script.allowPrivate)
        else b.script.copy(id = id)
        writeScript(s)
        return s
    }

    private fun writeScript(s: UserScript) { dir?.let { java.io.File(it, "${s.id}.script.json").writeText(UserScripts.toJson(s).toString()) } }

    /** The scripts and extensions a backup brought back, into the lists and the pages at once. Main thread. */
    fun restored(back: List<UserScript>, extensions: List<ChromeExtension>) {
        back.forEach { s -> val i = scripts.indexOfFirst { it.id == s.id }; if (i >= 0) scripts[i] = s else scripts += s }
        extensions.forEach { e -> val i = chrome.indexOfFirst { it.id == e.id }; if (i >= 0) chrome[i] = e else chrome += e }
        if (back.isNotEmpty() || extensions.isNotEmpty()) refresh()
    }

    /** Puts a backup's extension back, through the same checks as installing it. Null when it can't run here. */
    fun restoreExtension(b: com.example.liquidsurf.data.BackupExtension): ChromeExtension? {
        val manifest = runCatching { JSONObject(String(b.files["manifest.json"] ?: return null)) }.getOrNull() ?: return null
        val here = chrome.firstOrNull { it.id == extensionId(manifest, b.url) }
        val ext = if (here != null && !UserScripts.newer(here.version, manifest.optString("version"))) here
            else unpack(manifest, b.files, b.url) ?: return null
        restoreValues(ext.id, b.values)
        return ext.copy(enabled = b.enabled, allowPrivate = b.allowPrivate, offSites = b.offSites).also(::writeState)
    }

    private fun extensionId(manifest: JSONObject, sourceUrl: String): String =
        "ext-" + java.security.MessageDigest.getInstance("SHA-256").digest((manifest.optString("name") + sourceUrl).toByteArray()).take(8).joinToString("") { "%02x".format(it) }

    // ---- one view of both kinds, for the screens ----

    /** A script or extension as the Extensions page and the site panel show it. */
    data class Item(
        val id: String, val name: String, val version: String, val script: Boolean, val enabled: Boolean,
        val allowPrivate: Boolean, val offSites: Set<String>, val description: String, val sourceUrl: String,
        /** Where it runs (its patterns, as written). */
        val runs: List<String>, val notOn: List<String>,
        val permissions: List<String>, val connects: List<String>, val requires: List<String>, val unsupported: List<String>,
        /** Parts of a Chrome extension that don't work here. */
        val broken: List<String>,
    )

    fun items(): List<Item> = scripts.map { s ->
        Item(s.id, s.meta.name, s.meta.version, true, s.enabled, s.allowPrivate, s.offSites, s.meta.description, s.sourceUrl,
            (s.meta.matches + s.meta.includes).ifEmpty { listOf("*") }, s.meta.excludes + s.meta.excludeMatches,
            s.meta.supportedGrants.filter { it != "none" }, s.meta.connects, s.requires.keys.toList(), s.meta.unsupportedGrants, emptyList())
    } + chrome.map { e ->
        Item(e.id, e.name, e.version, false, e.enabled, e.allowPrivate, e.offSites, e.description, e.sourceUrl,
            e.scripts.flatMap { it.matches }.distinct(), e.scripts.flatMap { it.excludeMatches }.distinct(),
            emptyList(), emptyList(), emptyList(), emptyList(), brokenOf(e))
    }

    private fun brokenOf(e: ChromeExtension): List<String> = runCatching {
        ChromeExtensions.assess(JSONObject(String(e.files["manifest.json"] ?: return emptyList()))).broken
    }.getOrDefault(emptyList())

    fun item(id: String): Item? = items().firstOrNull { it.id == id }

    /** The site key extensions are turned off by (the host without www.). */
    fun siteOf(url: String): String = runCatching { java.net.URI(url).host?.lowercase()?.removePrefix("www.") }.getOrNull().orEmpty()

    /** Extensions whose rules fit [url] (on or off here), for the site panel. */
    fun matching(url: String): List<Item> {
        if (!ExtPatterns.injectable(url)) return emptyList()
        return items().filter { i ->
            scripts.firstOrNull { it.id == i.id }?.meta?.rules?.runsOn(url)
                ?: chrome.firstOrNull { it.id == i.id }?.scripts?.any { it.rules.runsOn(url) } ?: false
        }
    }

    fun setEnabled(id: String, on: Boolean) = change(id, { it.copy(enabled = on) }, { it.copy(enabled = on) })
    fun setAllowPrivate(id: String, on: Boolean) = change(id, { it.copy(allowPrivate = on) }, { it.copy(allowPrivate = on) })
    fun setOffOn(id: String, site: String, off: Boolean) = change(id,
        { it.copy(offSites = if (off) it.offSites + site else it.offSites - site) },
        { it.copy(offSites = if (off) it.offSites + site else it.offSites - site) })

    private fun change(id: String, s: (UserScript) -> UserScript, e: (ChromeExtension) -> ChromeExtension) {
        scripts.firstOrNull { it.id == id }?.let { saveScript(s(it)); return }
        chrome.firstOrNull { it.id == id }?.let { saveExtensionState(e(it)) }
    }

    /** Check now (Check for Updates): true when a newer version was installed. */
    fun checkNow(id: String): Boolean = scripts.firstOrNull { it.id == id }?.let { runCatching { checkUpdate(it) }.getOrDefault(false) } ?: false

    /** Fetches an address as text (a .user.js), off the main thread. */
    fun fetchText(url: String): String? = get(url)

    /** Fetches a package (.crx / .zip) as bytes, at most the package limit. */
    fun fetchBytes(url: String): ByteArray? = runCatching {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 60_000; c.instanceFollowRedirects = true
        try { if (c.responseCode == 200) c.inputStream.use { it.readNBytes(ChromeExtensions.MAX_PACKAGE + 1) }.takeIf { it.size <= ChromeExtensions.MAX_PACKAGE } else null } finally { c.disconnect() }
    }.getOrNull()

    // ---- Chrome extensions ----

    /** Unpacks and checks a .crx / .zip. The assessment says what works; install with [installExtension] after asking. */
    fun inspect(bytes: ByteArray): Pair<JSONObject, Map<String, ByteArray>>? {
        if (bytes.size > ChromeExtensions.MAX_PACKAGE) return null
        val zip = ChromeExtensions.zipOf(bytes) ?: return null
        val files = ChromeExtensions.unzip(zip) ?: return null
        val manifest = files["manifest.json"]?.let { runCatching { JSONObject(String(it)) }.getOrNull() } ?: return null
        return manifest to files
    }

    fun installExtension(manifest: JSONObject, files: Map<String, ByteArray>, sourceUrl: String): ChromeExtension? {
        val ext = unpack(manifest, files, sourceUrl) ?: return null
        chrome.removeAll { it.id == ext.id }; chrome += ext
        refresh()
        return ext
    }

    /** Checks an extension and writes its files; it isn't in the lists yet. */
    private fun unpack(manifest: JSONObject, files: Map<String, ByteArray>, sourceUrl: String): ChromeExtension? {
        val a = ChromeExtensions.assess(manifest)
        if (a.refuse) return null
        val d = dir ?: return null
        val id = extensionId(manifest, sourceUrl)
        val root = java.io.File(d, id).apply { deleteRecursively(); mkdirs() }
        files.forEach { (path, data) ->
            val f = java.io.File(root, path)
            if (!f.canonicalPath.startsWith(root.canonicalPath + java.io.File.separator)) return@forEach
            f.parentFile?.mkdirs(); f.writeBytes(data)
        }
        java.io.File(root, "ls-state.json").writeText(JSONObject().put("on", true).put("url", sourceUrl).toString())
        return readExtension(root)
    }

    private fun readExtension(root: java.io.File): ChromeExtension? {
        val manifest = runCatching { JSONObject(java.io.File(root, "manifest.json").readText()) }.getOrNull() ?: return null
        val files = root.walkTopDown().filter { it.isFile && it.name != "ls-state.json" }
            .associate { it.relativeTo(root).path.replace('\\', '/') to it.readBytes() }
        val state = runCatching { JSONObject(java.io.File(root, "ls-state.json").readText()) }.getOrDefault(JSONObject())
        val locale = manifest.optString("default_locale")
        val msgs = messagesFor(files, locale)
        val off = state.optJSONArray("off")
        return ChromeExtension(
            id = root.name, name = ChromeExtensions.localized(manifest.optString("name"), msgs).take(120),
            version = manifest.optString("version").take(40), description = ChromeExtensions.localized(manifest.optString("description"), msgs).take(1000),
            manifestVersion = manifest.optInt("manifest_version"), scripts = ChromeExtensions.contentScripts(manifest, files.keys),
            webResources = ChromeExtensions.webResources(manifest), files = files, defaultLocale = locale,
            enabled = state.optBoolean("on", true), offSites = (0 until (off?.length() ?: 0)).map { off!!.optString(it) }.toSet(),
            allowPrivate = state.optBoolean("priv"), sourceUrl = state.optString("url"),
        )
    }

    fun saveExtensionState(e: ChromeExtension) {
        writeState(e)
        val i = chrome.indexOfFirst { it.id == e.id }
        if (i >= 0) chrome[i] = e
        refresh()
    }

    private fun writeState(e: ChromeExtension) {
        val root = java.io.File(dir ?: return, e.id)
        java.io.File(root, "ls-state.json").writeText(JSONObject().put("on", e.enabled).put("url", e.sourceUrl).put("priv", e.allowPrivate)
            .put("off", JSONArray(e.offSites.toList())).toString())
    }

    private fun messagesFor(files: Map<String, ByteArray>, defaultLocale: String): Map<String, String> {
        val lang = java.util.Locale.getDefault().language
        val raw = files["_locales/$lang/messages.json"] ?: files["_locales/$defaultLocale/messages.json"]
        return ChromeExtensions.messages(raw?.let { String(it) })
    }

    /** One of an extension's own web-accessible files, for pages that ask for it (chrome.runtime.getURL). */
    fun serve(url: android.net.Uri): android.webkit.WebResourceResponse? {
        if (url.host != FILES_HOST) return null
        val segs = url.pathSegments
        if (segs.size < 2) return null
        val ext = chrome.firstOrNull { it.id == segs[0] && it.enabled } ?: return null
        val path = segs.drop(1).joinToString("/")
        if (!ChromeExtensions.webAccessible(path, ext.webResources)) return null
        val data = ext.files[path] ?: return null
        val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(path.substringAfterLast('.', "")) ?: "application/octet-stream"
        return android.webkit.WebResourceResponse(mime, null, data.inputStream())
    }

    // ---- into pages ----

    /** Registers the loader on a tab's WebView (normal tabs get every extension that is on; private ones only those allowed). */
    fun prepare(webView: WebView, private: Boolean) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
        runCatching {
            WebViewCompat.addWebMessageListener(webView, CHANNEL, setOf("*")) { _, message, origin, _, reply -> onMessage(message.data, origin, reply) }
        }
        webView.setTag(com.example.liquidsurf.R.id.ext_private, private)
        synchronized(views) { views[webView] = register(webView, private) }
    }

    /** After any change: every page gets the new loader for its next load. */
    fun refresh() = onMain {
        synchronized(views) {
            for (v in views.keys.toList()) {
                views[v]?.forEach { runCatching { it.remove() } }
                views[v] = register(v, v.getTag(com.example.liquidsurf.R.id.ext_private) as? Boolean ?: false)
            }
        }
    }

    /** Each extension's code is its own script, so one that doesn't parse can't stop the others. */
    private fun register(webView: WebView, private: Boolean): List<ScriptHandler> =
        programs(private).mapNotNull { runCatching { WebViewCompat.addDocumentStartJavaScript(webView, it, setOf("*")) }.getOrNull() }

    /** One secret per extension and loader, so a page can't pose as an extension on the channel. */
    private fun secretFor(id: String): String {
        val b = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        val s = b.joinToString("") { "%02x".format(it) }
        secrets[s] = id
        if (secrets.size > 4000) secrets.keys.take(1000).forEach { secrets.remove(it) }
        return s
    }

    /**
     * The programs put into every page: one per extension (or content script), with its rules, timing, a fresh secret
     * and its code written in as a function (not evaluated from text, so pages that forbid eval still run it).
     */
    fun programs(private: Boolean): List<String> {
        val items = ArrayList<Pair<JSONObject, String>>()
        scripts.filter { it.enabled && (!private || it.allowPrivate) }.forEach { s ->
            val r = s.meta.rules
            items += JSONObject()
                .put("id", s.id).put("k", secretFor(s.id)).put("kind", "us")
                .put("run", JSONArray(if (s.meta.matches.isEmpty() && s.meta.includes.isEmpty()) listOf("^https?://") else r.runRegexes))
                .put("skip", JSONArray(r.skipRegexes)).put("off", JSONArray(s.offSites.toList()))
                .put("at", s.meta.runAt.key).put("nf", s.meta.noframes)
                .put("vals", values[s.id] ?: JSONObject())
                .put("info", JSONObject().put("name", s.meta.name).put("version", s.meta.version).put("namespace", s.meta.namespace)
                    .put("description", s.meta.description).put("author", s.meta.author)) to
                (s.requires.values.toList() + s.source).joinToString("\n;\n")
        }
        chrome.filter { it.enabled && (!private || it.allowPrivate) }.forEach { e ->
            e.scripts.forEach { cs ->
                items += JSONObject()
                    .put("id", e.id).put("k", secretFor(e.id)).put("kind", "cx")
                    .put("run", JSONArray(cs.rules.runRegexes)).put("skip", JSONArray(cs.rules.skipRegexes)).put("off", JSONArray(e.offSites.toList()))
                    .put("at", cs.runAt.key).put("nf", !cs.allFrames)
                    .put("css", cs.css.joinToString("\n") { String(e.files[it] ?: ByteArray(0)) })
                    .put("vals", values[e.id] ?: JSONObject())
                    .put("msgs", JSONObject(messagesFor(e.files, e.defaultLocale)))
                    .put("info", JSONObject().put("name", e.name).put("version", e.version).put("mv", e.manifestVersion)) to
                    cs.js.joinToString("\n;\n") { String(e.files[it] ?: ByteArray(0)) }
            }
        }
        return items.map { (it, code) -> program(it, code) }
    }

    /** One extension's program: the loader around its code. */
    internal fun program(item: JSONObject, code: String): String =
        LOADER.replace("__ITEM__", item.toString()).replace("__HOST__", FILES_HOST)
            .replace("__CODE__", "function(GM_getValue,GM_setValue,GM_deleteValue,GM_listValues,GM_setClipboard,GM_openInTab,GM_xmlhttpRequest,GM_info,GM_addStyle,GM,unsafeWindow,chrome,browser,LSGM,LSPass,LSMark){\n" + code + "\n}")

    // ---- the channel ----

    private fun onMessage(data: String?, origin: android.net.Uri?, reply: JavaScriptReplyProxy) {
        val o = runCatching { JSONObject(data ?: return) }.getOrNull() ?: return
        val id = secrets[o.optString("k")] ?: return          // not one of ours: ignored
        when (o.optString("op")) {
            "set" -> setValue(id, o.optString("key"), o.opt("value"))
            "del" -> setValue(id, o.optString("key"), null)
            "clip" -> appContext?.let { c ->
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    (c.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                        .setPrimaryClip(android.content.ClipData.newPlainText("text", o.optString("text").take(100_000)))
                }
            }
            "tab" -> o.optString("url").takeIf { isWebUrl(it) }?.let { u -> android.os.Handler(android.os.Looper.getMainLooper()).post { openTab?.invoke(u, o.optBoolean("bg")) } }
            "xhr" -> xhr(id, o, origin?.host, reply)
        }
    }

    private fun setValue(id: String, key: String, value: Any?) {
        if (key.isEmpty() || key.length > 200) return
        val v = values.getOrPut(id) { JSONObject() }
        synchronized(v) {
            if (value == null || value == JSONObject.NULL) v.remove(key) else v.put(key, value)
            if (v.toString().length > UserScripts.MAX_VALUES) { v.remove(key); return }
            dir?.let { java.io.File(it, "$id.values.json").writeText(v.toString()) }
        }
    }

    /** GM_xmlhttpRequest: only to the hosts the script declared (@connect), never with the browser's cookies. */
    private fun xhr(id: String, o: JSONObject, pageHost: String?, reply: JavaScriptReplyProxy) {
        val rid = o.optString("rid")
        val url = o.optString("url")
        val host = runCatching { java.net.URI(url).host }.getOrNull().orEmpty()
        val connects = scripts.firstOrNull { it.id == id }?.meta?.connects ?: emptyList()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        fun answer(j: JSONObject) = main.post { runCatching { reply.postMessage(j.put("rid", rid).toString()) } }
        if (!isWebUrl(url) || !ExtPatterns.connectAllowed(connects, host, pageHost)) {
            answer(JSONObject().put("error", "Not allowed by @connect: $host")); return
        }
        Thread {
            val res = runCatching {
                val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                c.requestMethod = o.optString("method", "GET").uppercase().takeIf { it in setOf("GET", "POST", "HEAD", "PUT", "DELETE", "PATCH") } ?: "GET"
                c.connectTimeout = 15_000; c.readTimeout = 30_000
                o.optJSONObject("headers")?.let { h -> h.keys().forEach { k -> if (!k.equals("cookie", true)) c.setRequestProperty(k, h.optString(k)) } }
                val body = o.optString("data", "")
                if (body.isNotEmpty() && c.requestMethod != "GET") { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray()) } }
                val code = c.responseCode
                val text = (if (code >= 400) c.errorStream else c.inputStream)?.use { s -> s.readBytes().take(5_000_000).toByteArray().toString(Charsets.UTF_8) }.orEmpty()
                val headers = c.headerFields.filterKeys { it != null }.entries.joinToString("\r\n") { (k, v) -> "$k: ${v.joinToString(", ")}" }
                JSONObject().put("status", code).put("statusText", c.responseMessage ?: "").put("responseText", text)
                    .put("responseHeaders", headers).put("finalUrl", c.url.toString())
            }.getOrElse { JSONObject().put("error", it.message ?: "Network error") }
            answer(res)
        }.start()
    }

    private fun get(url: String): String? = runCatching {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 30_000
        try { if (c.responseCode == 200) c.inputStream.use { it.readBytes().take(UserScripts.MAX_SCRIPT + 1).toByteArray().toString(Charsets.UTF_8) } else null } finally { c.disconnect() }
    }.getOrNull()

    /**
     * The page side: for each extension whose rules fit this address (and frame), at its time, its code runs in a
     * function of its own with GM_* / GM.* (user scripts) or a small chrome.* (extensions). LiquidSurf's own channels
     * are hidden from that function's view.
     */
    private const val LOADER = """
(function(){
  var it=__ITEM__, href=location.href, RUN=__CODE__;
  if(!/^https?:/.test(href))return;
  if(document.contentType&&!/html/i.test(document.contentType))return;
  var ch=window.LSGM, top=(window.top===window), host=location.hostname.replace(/^www\./,'');
  var rx=function(r){try{return r.indexOf('(?i)')===0?new RegExp(r.slice(4),'i'):new RegExp(r);}catch(e){return null;}};
  var fits=function(it){ if(it.nf&&!top)return false; if(it.off.indexOf(host)>=0)return false;
    var ok=it.run.some(function(r){var x=rx(r);return x&&x.test(href);}); if(!ok)return false;
    return !it.skip.some(function(r){var x=rx(r);return x&&x.test(href);}); };
  var pending={}, seq=0;
  if(ch&&ch.addEventListener) ch.addEventListener('message',function(ev){ try{var d=JSON.parse(ev.data);var cb=pending[d.rid];if(cb){delete pending[d.rid];cb(d);}}catch(e){} });
  // Bound now, before the page's own scripts run: a page that later replaces these can't read what is sent.
  var J=JSON.stringify, send=ch&&ch.postMessage?Function.prototype.call.bind(ch.postMessage,ch):null;
  var post=function(o){ try{ send&&send(J(o)); }catch(e){} };
  var addStyle=function(css){var s=document.createElement('style');s.textContent=css;(document.head||document.documentElement).appendChild(s);return s;};
  var whenRun=function(at,f){ if(at==='document-start')f(); else if(at==='document-idle'){ if(document.readyState==='complete')setTimeout(f,0); else window.addEventListener('load',function(){setTimeout(f,0);}); }
    else { if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',f); else f(); } };
  (function(){
    if(!fits(it))return;
    var k=it.k, vals=it.vals||{};
    var api={};
    if(it.kind==='us'){
      var GM_getValue=function(n,d){return Object.prototype.hasOwnProperty.call(vals,n)?vals[n]:d;};
      var GM_setValue=function(n,v){vals[n]=v;post({k:k,op:'set',key:String(n),value:v});};
      var GM_deleteValue=function(n){delete vals[n];post({k:k,op:'del',key:String(n)});};
      var GM_listValues=function(){return Object.keys(vals);};
      var GM_setClipboard=function(t){post({k:k,op:'clip',text:String(t)});};
      var GM_openInTab=function(u,o){var bg=(o===true)||(o&&o.active===false);post({k:k,op:'tab',url:new URL(u,href).href,bg:!!bg});return {close:function(){}};};
      var GM_xmlhttpRequest=function(d){var rid='r'+(++seq);var u=new URL(d.url,href).href;
        pending[rid]=function(r){ if(r.error){ d.onerror&&d.onerror({error:r.error,status:0}); return; }
          var resp={status:r.status,statusText:r.statusText,responseText:r.responseText,response:r.responseText,responseHeaders:r.responseHeaders,finalUrl:r.finalUrl,readyState:4};
          if(d.responseType==='json'){try{resp.response=JSON.parse(r.responseText);}catch(e){}}
          d.onload&&d.onload(resp); d.onloadend&&d.onloadend(resp); };
        post({k:k,op:'xhr',rid:rid,url:u,method:d.method||'GET',headers:d.headers||{},data:d.data==null?'':String(d.data)});
        return {abort:function(){delete pending[rid];}}; };
      var GM_info={script:it.info,scriptHandler:'LiquidSurf',version:'1'};
      var GM_addStyle=addStyle;
      var GM={info:GM_info,getValue:function(n,d){return Promise.resolve(GM_getValue(n,d));},setValue:function(n,v){GM_setValue(n,v);return Promise.resolve();},
        deleteValue:function(n){GM_deleteValue(n);return Promise.resolve();},listValues:function(){return Promise.resolve(GM_listValues());},
        addStyle:function(c){return Promise.resolve(addStyle(c));},setClipboard:function(t){GM_setClipboard(t);return Promise.resolve();},
        openInTab:function(u,o){return Promise.resolve(GM_openInTab(u,o));},
        xmlHttpRequest:function(d){return new Promise(function(res,rej){var o=Object.assign({},d,{onload:function(r){d.onload&&d.onload(r);res(r);},onerror:function(e){d.onerror&&d.onerror(e);rej(e);}});GM_xmlhttpRequest(o);});}};
      api={GM_getValue:GM_getValue,GM_setValue:GM_setValue,GM_deleteValue:GM_deleteValue,GM_listValues:GM_listValues,GM_setClipboard:GM_setClipboard,
        GM_openInTab:GM_openInTab,GM_xmlhttpRequest:GM_xmlhttpRequest,GM_info:GM_info,GM_addStyle:GM_addStyle,GM:GM,unsafeWindow:window};
    } else {
      var store=function(){return {get:function(keys,cb){var out={};var ks=keys==null?Object.keys(vals):(typeof keys==='string'?[keys]:(Array.isArray(keys)?keys:Object.keys(keys)));
          ks.forEach(function(x){ if(Object.prototype.hasOwnProperty.call(vals,x))out[x]=vals[x]; else if(keys&&typeof keys==='object'&&!Array.isArray(keys))out[x]=keys[x]; });
          if(cb)cb(out); return Promise.resolve(out);},
        set:function(items,cb){Object.keys(items||{}).forEach(function(x){vals[x]=items[x];post({k:k,op:'set',key:x,value:items[x]});}); if(cb)cb(); return Promise.resolve();},
        remove:function(keys,cb){(Array.isArray(keys)?keys:[keys]).forEach(function(x){delete vals[x];post({k:k,op:'del',key:x});}); if(cb)cb(); return Promise.resolve();},
        clear:function(cb){Object.keys(vals).forEach(function(x){delete vals[x];post({k:k,op:'del',key:x});}); if(cb)cb(); return Promise.resolve();}};};
      var noop=function(){}, ev={addListener:noop,removeListener:noop,hasListener:function(){return false;}};
      var msgs=it.msgs||{};
      var chromeApi={runtime:{id:it.id,getURL:function(p){return 'https://__HOST__/'+it.id+'/'+String(p).replace(/^\//,'');},getManifest:function(){return {name:it.info.name,version:it.info.version,manifest_version:it.info.mv};},
          sendMessage:function(){var cb=arguments[arguments.length-1];if(typeof cb==='function')setTimeout(cb,0);return Promise.resolve();},onMessage:ev,connect:function(){return {postMessage:noop,onMessage:ev,onDisconnect:ev,disconnect:noop};},lastError:undefined},
        storage:{local:store(),sync:store(),onChanged:ev},
        i18n:{getMessage:function(n){return msgs[String(n).toLowerCase()]||'';},getUILanguage:function(){return navigator.language;}}};
      api={chrome:chromeApi,browser:chromeApi};
      if(it.css)whenRun(it.at==='document-start'?'document-start':'document-end',function(){addStyle(it.css);});
    }
    whenRun(it.at,function(){
      try{ RUN.call(window,api.GM_getValue,api.GM_setValue,api.GM_deleteValue,api.GM_listValues,api.GM_setClipboard,api.GM_openInTab,
          api.GM_xmlhttpRequest,api.GM_info,api.GM_addStyle,api.GM,api.unsafeWindow,api.chrome,api.browser,undefined,undefined,undefined);
      }catch(e){ console.error('[LiquidSurf extension] '+it.info.name+': '+e); }
    });
  })();
})();
"""

    /** For tests: the programs for given scripts. */
    internal fun programsFor(list: List<UserScript>, private: Boolean): List<String> {
        val keep = scripts.toList(); val keepC = chrome.toList()
        scripts.clear(); scripts.addAll(list); chrome.clear()
        return try { programs(private) } finally { scripts.clear(); scripts.addAll(keep); chrome.addAll(keepC) }
    }
}
