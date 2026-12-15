package com.example.liquidsurf.web

import org.json.JSONArray
import org.json.JSONObject

/** When a script runs in the page: before the page's own scripts, once it is parsed (default), or once loaded. */
enum class RunAt(val key: String) { START("document-start"), END("document-end"), IDLE("document-idle") }

/** A user script's ==UserScript== block (the same keys LiquidSurf Desktop reads). */
data class ScriptMeta(
    val name: String,
    val namespace: String = "",
    val version: String = "",
    val description: String = "",
    val author: String = "",
    val icon: String = "",
    val matches: List<String> = emptyList(),
    val includes: List<String> = emptyList(),
    val excludes: List<String> = emptyList(),
    val excludeMatches: List<String> = emptyList(),
    val runAt: RunAt = RunAt.END,
    val noframes: Boolean = false,
    val grants: List<String> = emptyList(),
    val connects: List<String> = emptyList(),
    val requires: List<String> = emptyList(),
    val updateURL: String = "",
    val downloadURL: String = "",
) {
    val rules: ExtPatterns.Rules get() = ExtPatterns.Rules(matches, includes, excludes, excludeMatches)

    /** The GM functions it asks for that LiquidSurf offers, and those it doesn't. */
    val supportedGrants: List<String> get() = grants.filter { it in UserScripts.SUPPORTED_GRANTS || it == "none" }
    val unsupportedGrants: List<String> get() = grants.filter { it !in UserScripts.SUPPORTED_GRANTS && it != "none" }
}

/**
 * One installed user script: its text, the @require files fetched and pinned at install, where it came from, whether
 * it is on, the sites it is turned off on, and whether it may run in private tabs. Kept on this phone; the same shape
 * could later be synced (as "ls.userscript": id, source address, enabled, off-sites), but isn't.
 */
data class UserScript(
    val id: String,
    val meta: ScriptMeta,
    val source: String,
    val requires: Map<String, String> = emptyMap(),
    val sourceUrl: String = "",
    val enabled: Boolean = true,
    val offSites: Set<String> = emptySet(),
    val allowPrivate: Boolean = false,
    val installedAt: Long = 0L,
    val checkedAt: Long = 0L,
)

object UserScripts {
    const val MAX_SCRIPT = 2_000_000
    const val MAX_REQUIRE = 2_000_000
    const val MAX_REQUIRES = 10
    const val MAX_VALUES = 1_000_000

    /** The GM API LiquidSurf offers (and Desktop the same). Anything else is listed on install as not available. */
    val SUPPORTED_GRANTS = setOf(
        "GM_getValue", "GM_setValue", "GM_deleteValue", "GM_listValues", "GM_addStyle", "GM_info", "GM_setClipboard",
        "GM_openInTab", "unsafeWindow", "GM_xmlhttpRequest",
        "GM.getValue", "GM.setValue", "GM.deleteValue", "GM.listValues", "GM.addStyle", "GM.setClipboard", "GM.openInTab",
        "GM.info", "GM.xmlHttpRequest", "window.close", "window.focus",
    )

    /** Whether an address is a user script to offer for installing (Greasy Fork, OpenUserJS, GitHub raw, anywhere). */
    fun isScriptUrl(url: String): Boolean {
        val u = url.substringBefore('#').substringBefore('?').lowercase()
        return (u.startsWith("https://") || u.startsWith("http://")) && u.endsWith(".user.js")
    }

    /** The ==UserScript== block of [source], or null when there is none or it has no name. */
    fun parse(source: String): ScriptMeta? {
        if (source.length > MAX_SCRIPT) return null
        val start = source.indexOf("// ==UserScript==")
        val end = source.indexOf("// ==/UserScript==", start + 1)
        if (start < 0 || end < 0) return null
        val block = source.substring(start, end)
        val values = LinkedHashMap<String, MutableList<String>>()
        for (line in block.lines()) {
            val m = Regex("^\\s*//\\s*@([A-Za-z][\\w:.-]*)(?:\\s+(.*?))?\\s*$").matchEntire(line) ?: continue
            val key = m.groupValues[1].lowercase()
            values.getOrPut(key) { mutableListOf() } += m.groupValues[2]
        }
        fun one(k: String) = values[k]?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        fun all(k: String) = values[k].orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
        val name = one("name").ifBlank { return null }
        val runAt = when (one("run-at").lowercase()) {
            "document-start" -> RunAt.START
            "document-idle" -> RunAt.IDLE
            else -> RunAt.END
        }
        return ScriptMeta(
            name = name.take(120), namespace = one("namespace").take(300), version = one("version").take(40),
            description = one("description").take(1000), author = one("author").take(120), icon = one("icon").ifBlank { one("iconurl") }.take(2000),
            matches = all("match"), includes = all("include"), excludes = all("exclude"), excludeMatches = all("exclude-match"),
            runAt = runAt, noframes = values.containsKey("noframes"), grants = all("grant").flatMap { it.split(Regex("\\s+")) }.distinct(),
            connects = all("connect"), requires = all("require").filter { isFetchable(it) }.take(MAX_REQUIRES),
            updateURL = one("updateurl").takeIf { isFetchable(it) }.orEmpty(), downloadURL = one("downloadurl").takeIf { isFetchable(it) }.orEmpty(),
        )
    }

    /**
     * A @require address may end in "#sha256=…", "#sha384=…" or "#sha512=…" (also "sha256-…" forms, several
     * separated by commas): the file must match one of them. No hash: anything is accepted (and pinned).
     */
    fun integrityOk(url: String, body: String): Boolean {
        val frag = url.substringAfter('#', "")
        if (frag.isEmpty()) return true
        val wanted = frag.split(',', ';').mapNotNull { part ->
            val m = Regex("^(sha256|sha384|sha512)[=-](.+)$", RegexOption.IGNORE_CASE).matchEntire(part.trim()) ?: return@mapNotNull null
            m.groupValues[1].lowercase() to m.groupValues[2]
        }
        if (wanted.isEmpty()) return true
        val bytes = body.toByteArray()
        return wanted.any { (alg, v) ->
            val d = java.security.MessageDigest.getInstance(alg.replace("sha", "SHA-")).digest(bytes)
            val b64 = java.util.Base64.getEncoder().encodeToString(d)
            val hex = d.joinToString("") { "%02x".format(it) }
            v == b64 || v.equals(hex, ignoreCase = true) || v == b64.trimEnd('=')
        }
    }

    /** Only https (or http) files are fetched: never file:, data: or javascript: "requires". */
    fun isFetchable(url: String): Boolean = url.startsWith("https://") || url.startsWith("http://")

    /** A stable id for a script: its namespace and name (the same script reinstalled replaces itself). */
    fun idOf(meta: ScriptMeta): String =
        "us-" + java.security.MessageDigest.getInstance("SHA-256").digest((meta.namespace + "\n" + meta.name).toByteArray())
            .take(8).joinToString("") { "%02x".format(it) }

    /** Is [b] a newer version than [a] ("1.10" > "1.9", "2.0.1" > "2.0", anything > "")? */
    fun newer(a: String, b: String): Boolean {
        val x = a.split('.', '-', '+').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.', '-', '+').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val p = x.getOrElse(i) { 0 }; val q = y.getOrElse(i) { 0 }
            if (q != p) return q > p
        }
        return false
    }

    fun toJson(s: UserScript): JSONObject = JSONObject()
        .put("id", s.id).put("source", s.source).put("url", s.sourceUrl).put("on", s.enabled).put("priv", s.allowPrivate)
        .put("off", JSONArray(s.offSites.toList())).put("at", s.installedAt).put("chk", s.checkedAt)
        .put("req", JSONObject().apply { s.requires.forEach { (k, v) -> put(k, v) } })

    fun fromJson(o: JSONObject): UserScript? {
        val src = o.optString("source")
        val meta = parse(src) ?: return null
        val req = o.optJSONObject("req")
        val off = o.optJSONArray("off")
        return UserScript(
            id = o.optString("id").ifBlank { idOf(meta) }, meta = meta, source = src,
            requires = req?.keys()?.asSequence()?.associateWith { req.optString(it) }.orEmpty(),
            sourceUrl = o.optString("url"), enabled = o.optBoolean("on", true),
            offSites = (0 until (off?.length() ?: 0)).map { off!!.optString(it) }.filter { it.isNotBlank() }.toSet(),
            allowPrivate = o.optBoolean("priv"), installedAt = o.optLong("at"), checkedAt = o.optLong("chk"),
        )
    }

    /** Whether [s] runs on [url] in a tab ([private] or not), at the top or in a frame. */
    fun runsHere(s: UserScript, url: String, private: Boolean, topFrame: Boolean = true): Boolean {
        if (!s.enabled || (private && !s.allowPrivate) || (!topFrame && s.meta.noframes)) return false
        if (!ExtPatterns.injectable(url)) return false
        val host = runCatching { java.net.URI(url).host?.lowercase()?.removePrefix("www.") }.getOrNull() ?: return false
        if (host in s.offSites) return false
        return s.meta.rules.runsOn(url)
    }
}
