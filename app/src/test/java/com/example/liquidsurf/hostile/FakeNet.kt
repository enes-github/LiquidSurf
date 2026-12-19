package com.example.liquidsurf.hostile

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler

/**
 * No real network in tests: every http(s) connection the app opens is answered here, by [route].
 * Anything not routed fails like an unreachable host.
 */
object FakeNet {
    class Request(val method: String, val url: URL, val headers: Map<String, String>, val body: String)
    class Response(val code: Int, val body: String = "", val headers: Map<String, String> = emptyMap(), val raw: ByteArray? = null) {
        constructor(code: Int, json: JSONObject) : this(code, json.toString())
        val bytes: ByteArray get() = raw ?: body.toByteArray()
    }

    @Volatile var route: (Request) -> Response? = { null }
    val log = java.util.Collections.synchronizedList(ArrayList<Request>())

    private class Conn(url: URL) : HttpURLConnection(url) {
        private val headers = LinkedHashMap<String, String>()
        private val out = ByteArrayOutputStream()
        private var response: Response? = null

        override fun setRequestProperty(key: String, value: String) { headers[key] = value }
        override fun getRequestProperty(key: String): String? = headers[key]
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun getOutputStream(): OutputStream = out

        private fun answer(): Response = response ?: run {
            val req = Request(method, url, headers.toMap(), out.toString("UTF-8"))
            log += req
            (route(req) ?: throw IOException("FakeNet: no route for ${url.host}${url.path}")).also { response = it }
        }

        override fun getResponseCode(): Int = answer().code
        override fun getInputStream(): InputStream {
            val r = answer()
            if (r.code >= 400) throw IOException("HTTP ${r.code}")
            return ByteArrayInputStream(r.bytes)
        }
        override fun getErrorStream(): InputStream? = answer().takeIf { it.code >= 400 }?.let { ByteArrayInputStream(it.bytes) }
        override fun getHeaderField(name: String): String? = answer().headers.entries.firstOrNull { it.key.equals(name, true) }?.value
        override fun getContentLengthLong(): Long = answer().bytes.size.toLong()
        override fun getContentLength(): Int = getContentLengthLong().toInt()
    }

    private class Handler : URLStreamHandler() {
        override fun openConnection(u: URL): URLConnection = Conn(u)
    }

    private var installed = false

    @Synchronized fun install() {
        if (installed) return
        installed = true
        runCatching { URL.setURLStreamHandlerFactory { p -> if (p == "http" || p == "https") Handler() else null } }
    }

    fun reset() { route = { null }; log.clear() }
}

/**
 * A YılanSoft account server in memory, following server/store.ts: records keyed by kind and key, a
 * sequence number per change, newer-wins by updatedAt, paging with hasMore.
 */
class FakeAccountServer(private val page: Int = 1000) {
    class Row(val kind: String, val key: String, val value: Any?, val updatedAt: Long, val deleted: Boolean, val seq: Long)

    val rows = LinkedHashMap<String, Row>()
    private var seq = 0L
    var token = "tok-1"
    var username = "alice"
    var failSyncWith: Int? = null
    val posted = ArrayList<JSONObject>()
    /** Kept backups (server/backup.ts): when made -> the file. Newest 7. */
    val backups = java.util.TreeMap<Long, ByteArray>()
    private var clock = 1_000L
    var backupFails: Int? = null

    @Synchronized fun put(kind: String, key: String, value: Any?, updatedAt: Long = System.currentTimeMillis(), deleted: Boolean = false) {
        val id = "$kind\n$key"
        val old = rows[id]
        if (old != null && old.updatedAt > updatedAt) return
        rows[id] = Row(kind, key, value, updatedAt, deleted, ++seq)
    }

    fun live(kind: String) = rows.values.filter { it.kind == kind && !it.deleted }
    fun row(kind: String, key: String) = rows["$kind\n$key"]

    @Synchronized fun handle(r: FakeNet.Request): FakeNet.Response? {
        if (r.url.host != "yilansoft.com") return null
        val path = r.url.path.removePrefix("/yilansoft/api/v1")
        return when {
            path == "/auth/login" || path == "/auth/register" || path == "/pair/claim" ->
                FakeNet.Response(200, JSONObject().put("token", token).put("account", JSONObject().put("username", username).put("email", JSONObject.NULL)))
            path == "/auth/logout" -> FakeNet.Response(200, JSONObject())
            path == "/sync" -> {
                failSyncWith?.let { return FakeNet.Response(it, JSONObject().put("error", "nope")) }
                if (r.headers["Authorization"] != "Bearer $token") return FakeNet.Response(401, JSONObject().put("error", "unauthorized"))
                val body = JSONObject(r.body)
                posted += body
                val changes = body.getJSONArray("changes")
                for (i in 0 until changes.length()) changes.getJSONObject(i).let {
                    put(it.getString("kind"), it.getString("key"), it.opt("value"), it.optLong("updatedAt"), it.optBoolean("deleted"))
                }
                val cursor = body.getLong("cursor")
                val newer = rows.values.filter { it.seq > cursor }.sortedBy { it.seq }
                val out = newer.take(page)
                FakeNet.Response(200, JSONObject()
                    .put("cursor", out.lastOrNull()?.seq ?: cursor)
                    .put("hasMore", newer.size > out.size)
                    .put("changes", JSONArray().also { a ->
                        out.forEach { a.put(JSONObject().put("kind", it.kind).put("key", it.key).put("value", it.value ?: JSONObject.NULL).put("updatedAt", it.updatedAt).put("deleted", it.deleted)) }
                    }))
            }
            path == "/backups" || path == "/backup" || path == "/backup/remove" -> {
                if (r.headers["Authorization"] != "Bearer $token") return FakeNet.Response(401, JSONObject().put("error", "unauthorized"))
                check("app=liquidsurf" in r.url.query.orEmpty()) { "without app= it would be LiquidTube's" }
                backupFails?.let { return FakeNet.Response(it, JSONObject().put("error", "server")) }
                when {
                    path == "/backups" -> FakeNet.Response(200, JSONObject().put("backups", JSONArray().also { a -> backups.descendingMap().forEach { (at, b) -> a.put(JSONObject().put("at", at).put("size", b.size)) } }))
                    path == "/backup/remove" -> { backups.remove(JSONObject(r.body).getLong("at")); FakeNet.Response(200, JSONObject().put("ok", true)) }
                    r.method == "PUT" -> {
                        if (runCatching { JSONObject(r.body).getString("app") }.getOrNull() != "LiquidSurf") return FakeNet.Response(400, JSONObject().put("error", "not_a_backup"))
                        val at = ++clock
                        backups[at] = r.body.toByteArray()
                        while (backups.size > 7) backups.pollFirstEntry()
                        FakeNet.Response(200, JSONObject().put("ok", true).put("at", at))
                    }
                    else -> backups[r.url.query.substringAfter("at=").toLongOrNull() ?: backups.lastKey()]?.let { FakeNet.Response(200, raw = it) } ?: FakeNet.Response(404, JSONObject().put("error", "no_backup"))
                }
            }
            path.startsWith("/sessions") -> FakeNet.Response(200, JSONObject().put("sessions", JSONArray()))
            else -> FakeNet.Response(404, JSONObject().put("error", "not_found"))
        }
    }
}
