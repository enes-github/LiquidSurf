package com.example.liquidsurf

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/** A tiny web server inside the test, so pages and downloads are the same on every run. */
class TestServer : AutoCloseable {
    private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val port = socket.localPort
    val base = "http://127.0.0.1:$port"
    /** The Cookie header each path was last asked with. */
    val cookies = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Which edition of /versioned is being served; the first one is cut off half way. */
    @Volatile var edition = 1
    /** The If-Range header last sent for /versioned. */
    @Volatile var ifRange: String? = null

    private val article = "<html><head><title>An Article</title><meta name='theme-color' content='#336699'></head><body><article><h1>Heading &lt;b&gt;</h1>" +
        (1..8).joinToString("") { "<p>Paragraph $it. The quick brown fox jumps over the lazy dog, again and again, to make a readable article.</p>" } +
        "<a id='next' href='/plain'>next page</a></article></body></html>"

    private val thread = thread(isDaemon = true) {
        while (!socket.isClosed) {
            val client = runCatching { socket.accept() }.getOrNull() ?: break
            thread(isDaemon = true) { runCatching { serve(client) } }
        }
    }

    private fun serve(client: Socket) = client.use { c ->
        val input = java.io.PushbackInputStream(c.getInputStream())
        val first = input.read()
        if (first == 0x16 || first < 0) return@use   // an https:// attempt: this server has none, so hang up
        input.unread(first)
        val reader = BufferedReader(InputStreamReader(input))
        val path = reader.readLine()?.split(' ')?.getOrNull(1) ?: return
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            if (line.startsWith("Cookie:", true)) cookies[path] = line.substringAfter(':').trim()
            if (line.startsWith("If-Range:", true) && path == "/versioned") ifRange = line.substringAfter(':').trim()
        }
        val out = c.getOutputStream()
        fun reply(body: ByteArray, type: String = "text/html; charset=utf-8", status: String = "200 OK", extra: String = "") {
            out.write("HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\nConnection: close\r\n$extra\r\n".toByteArray())
            out.write(body)
            out.flush()
        }
        when {
            path == "/article" -> reply(article.toByteArray())
            path == "/dock1" || path == "/dock2" -> {
                // A web app with a player pinned to the bottom, on its own background colour.
                val bg = if (path == "/dock1") "#5a1030" else "#0b3d2e"
                reply(("<html><head><title>" + path.drop(1) + "</title><meta name=viewport content='width=device-width,initial-scale=1'></head>" +
                    "<body style='margin:0;background:$bg;color:#fff;height:2000px'>page" +
                    "<div style='position:fixed;left:0;right:0;bottom:0;height:64px;background:#222'>player</div></body></html>").toByteArray())
            }
            path == "/login" -> reply(("<html><head><title>login</title><meta name=viewport content='width=device-width,initial-scale=1'></head><body>" +
                "<form id=f onsubmit='return false'><input id=u type=text name=user><input id=p type=password name=pw><button type=submit>Sign in</button></form></body></html>").toByteArray())
            path == "/plain" -> reply("<html><head><title>Plain</title></head><body>fox fox fox</body></html>".toByteArray())
            path == "/short" -> reply("<html><head><title>Short</title></head><body>too little to read</body></html>".toByteArray())
            path == "/js" -> reply("<html><head><title>no-js</title><script>document.title='js-ran'</script></head><body>x</body></html>".toByteArray())
            path == "/tiny.bin" -> reply(byteArrayOf(1, 2, 3), "application/octet-stream", extra = "Content-Disposition: attachment; filename=tiny.bin\r\n")
            path == "/away" -> reply(ByteArray(0), status = "302 Found", extra = "Location: http://localhost:$port/landed\r\n")
            path == "/landed" -> reply(byteArrayOf(9), "application/octet-stream")
            path == "/setprivate" -> reply("<html><head><title>SetPrivate</title></head><body>x</body></html>".toByteArray(), extra = "Set-Cookie: priv=1; Path=/\r\n")
            path == "/setcookie" -> reply("<html><head><title>Set</title></head><body>x</body></html>".toByteArray(), extra = "Set-Cookie: who=normal; Path=/\r\n")
            path.startsWith("/who") -> reply("<html><head><title>Who</title></head><body>x</body></html>".toByteArray())
            path == "/blob" -> reply(("<html><head><title>Blob</title></head><body><script>setTimeout(function(){" +
                "var a=document.createElement('a');var u=URL.createObjectURL(new Blob([new Array(700001).join('ab')],{type:'text/plain'}));" +
                "a.href=u;a.download='from-the-page.txt';a.click();URL.revokeObjectURL(u);},400)</script></body></html>").toByteArray())
            path == "/versioned" -> if (edition == 1) {
                out.write("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nETag: \"one\"\r\nContent-Length: 8\r\nConnection: close\r\n\r\nAAAA".toByteArray())
                out.flush()
            } else reply("BBBBBBBB".toByteArray(), "application/octet-stream", extra = "ETag: \"two\"\r\n")
            path == "/dot.svg" -> reply("<svg xmlns='http://www.w3.org/2000/svg' width='200' height='200'><rect width='200' height='200' fill='red'/></svg>".toByteArray(), "image/svg+xml")
            path == "/pictured" -> reply(("<html><head><title>Pictured</title><meta name='viewport' content='width=device-width'></head><body style='margin:0'>" +
                "<a href='/plain'><img src='/dot.svg' style='width:100vw;height:50vh'></a></body></html>").toByteArray())
            else -> reply("not found".toByteArray(), status = "404 Not Found")
        }
    }

    override fun close() = socket.close()
}
