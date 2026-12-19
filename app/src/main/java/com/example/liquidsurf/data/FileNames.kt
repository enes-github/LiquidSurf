package com.example.liquidsurf.data

import android.net.Uri
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * The name and type of a download. Many servers send an app as "application/octet-stream" (just bytes) behind an
 * address that doesn't end in its name, which Android's own guess turns into "something.bin": a file it then can't open.
 */
object FileNames {
    const val APK = "application/vnd.android.package-archive"
    private const val BYTES = "application/octet-stream"
    private val VAGUE = setOf(
        "", BYTES, "binary/octet-stream", "application/binary", "application/x-binary", "application/unknown", "unknown/unknown",
        "application/force-download", "application/x-force-download", "application/download", "application/x-download", "application/save",
    )
    /** Types Android's table doesn't have on every version. */
    private val KNOWN = mapOf("apk" to APK, "apks" to BYTES, "xapk" to BYTES, "apkm" to BYTES)

    fun isVague(mime: String?): Boolean = mime.orEmpty().substringBefore(';').trim().lowercase() in VAGUE

    fun typeOf(name: String): String? = name.substringAfterLast('.', "").lowercase().takeIf { it.isNotEmpty() }
        ?.let { KNOWN[it] ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }

    /** The site's own script (download.php), not the name of what it sends. */
    private val SCRIPTS = setOf("php", "asp", "aspx", "jsp", "cgi", "do", "action")
    private fun ending(name: String) = name.substringAfterLast('.', "").lowercase()
    private fun saysNothing(name: String) = ending(name).let { it.isEmpty() || it == "bin" || it in SCRIPTS }
    private fun knownExtension(name: String) = !saysNothing(name) && typeOf(name) != null

    /** The type to store: what the server said, unless that says nothing (or calls an app a zip) and the name says more. */
    fun mime(name: String, given: String?): String {
        val said = given.orEmpty().substringBefore(';').trim()
        if (name.endsWith(".apk", true)) return APK
        return if (isVague(said)) typeOf(name) ?: BYTES else said
    }

    fun clean(name: String): String = name.substringAfterLast('/').substringAfterLast('\\')
        .replace(Regex("[\\u0000-\\u001f:*?\"<>|\\u202a-\\u202e\\u2066-\\u2069]"), "_").trim().trim('.').let {
            // Shortened in the middle of the name, never at its ending.
            if (it.length <= 120) it else { val ext = it.substringAfterLast('.', "").take(10); it.take(119 - ext.length) + if (ext.isEmpty()) "" else ".$ext" }
        }

    /** The file name in a Content-Disposition header: filename* (any alphabet) before filename. */
    fun fromDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        Regex("""filename\*\s*=\s*"?([\w!#$%&+^`{}~-]*)'[^']*'([^;"]+)""", RegexOption.IGNORE_CASE).find(header)?.let { m ->
            runCatching { java.net.URLDecoder.decode(m.groupValues[2].trim().replace("+", "%2B"), m.groupValues[1].ifBlank { "UTF-8" }) }
                .getOrNull()?.let(::clean)?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        val m = Regex("""(?:^|[;\s])filename\s*=\s*(?:"((?:\\.|[^"\\])*)"|([^;]+))""", RegexOption.IGNORE_CASE).find(header) ?: return null
        val raw = if (m.groupValues[1].isNotEmpty()) m.groupValues[1].replace(Regex("""\\(.)"""), "$1") else m.groupValues[2].trim()
        val name = if (Regex("%[0-9a-fA-F]{2}").containsMatchIn(raw)) Uri.decode(raw) else raw
        return clean(name).takeIf { it.isNotEmpty() }
    }

    /** A name with a known ending in the address: its last part, else one of its parameters (…/get?file=app.apk). */
    private fun fromAddress(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        uri.lastPathSegment?.let(::clean)?.takeIf(::knownExtension)?.let { return it }
        if (!uri.isHierarchical) return null
        return runCatching {
            uri.queryParameterNames.asSequence().mapNotNull { uri.getQueryParameter(it) }.filter { it.length < 400 }.mapNotNull {
                // Storage links carry the whole header in a parameter (response-content-disposition).
                fromDisposition(it) ?: clean(it.substringBefore('?'))
            }.firstOrNull { knownExtension(it) && !it.substringAfterLast('.').equals("com", true) }
        }.getOrNull()
    }

    fun guess(url: String, disposition: String?, mime: String?): String {
        fromDisposition(disposition)?.let { return if (it.contains('.')) it else withType(it, mime) }
        // A page script's name (download.php) isn't the file's when the server says what it sends.
        val found = fromAddress(url)
        if (found != null && (isVague(mime) || typeOf(found).equals(mime!!.substringBefore(';').trim(), true) || mime(found, mime) == APK)) return found
        return clean(URLUtil.guessFileName(url, null, mime)).ifEmpty { "download.bin" }
    }

    private fun withType(name: String, mime: String?): String {
        val ext = if (isVague(mime)) null else extensionFor(mime!!.substringBefore(';').trim())
        return if (ext == null) name else "$name.$ext"
    }

    private fun extensionFor(mime: String) = if (mime.equals(APK, true)) "apk" else MimeTypeMap.getSingleton().getExtensionFromMimeType(mime.lowercase())

    /** A better name once the file is here, when its ending says nothing (".bin", or none); null to keep [name]. */
    fun better(name: String, content: String?): String? {
        if (content == null || knownExtension(name)) return null
        // An ending we don't know is still the sender's.
        if (!saysNothing(name) && ending(name).length <= 5 && ending(name).any { it.isLetter() }) return null
        return (if (saysNothing(name)) name.substringBeforeLast('.') else name).ifBlank { "download" } + "." + content
    }

    /** What the file really is, from its own bytes: its usual ending, or null when it isn't one of the common kinds. */
    fun sniff(file: FileChannel): String? = runCatching {
        val head = read(file, 0, 16) ?: return null
        fun at(i: Int, s: String) = head.size >= i + s.length && s.indices.all { head[i + it] == s[it].code.toByte() }
        when {
            at(0, "PK\u0003\u0004") -> if (hasManifest(file)) "apk" else "zip"
            at(0, "%PDF-") -> "pdf"
            at(1, "PNG\r\n") -> "png"
            head.size > 2 && head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte() && head[2] == 0xFF.toByte() -> "jpg"
            at(0, "GIF8") -> "gif"
            at(0, "RIFF") && at(8, "WEBP") -> "webp"
            at(4, "ftyp") -> "mp4"
            at(0, "ID3") -> "mp3"
            else -> null
        }
    }.getOrNull()

    /** An app package: a zip whose list of files (at its end) has AndroidManifest.xml at the top level. */
    private fun hasManifest(file: FileChannel): Boolean {
        val size = file.size()
        val tail = read(file, (size - 65_557).coerceAtLeast(0), 65_557) ?: return false
        val end = (tail.size - 22 downTo 0).firstOrNull { tail[it] == 0x50.toByte() && tail[it + 1] == 0x4B.toByte() && tail[it + 2] == 5.toByte() && tail[it + 3] == 6.toByte() } ?: return false
        val b = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN)
        val length = b.getInt(end + 12).toLong() and 0xFFFFFFFFL
        val start = b.getInt(end + 16).toLong() and 0xFFFFFFFFL
        if (length > 32L * 1024 * 1024 || start + length > size) return false
        val list = read(file, start, length.toInt()) ?: return false
        val l = ByteBuffer.wrap(list).order(ByteOrder.LITTLE_ENDIAN)
        var i = 0
        while (i + 46 <= list.size && l.getInt(i) == 0x02014b50) {
            val n = l.getShort(i + 28).toInt() and 0xFFFF
            if (n == 19 && i + 65 <= list.size && String(list, i + 46, 19, Charsets.US_ASCII) == "AndroidManifest.xml") return true
            i += 46 + n + (l.getShort(i + 30).toInt() and 0xFFFF) + (l.getShort(i + 32).toInt() and 0xFFFF)
        }
        return false
    }

    private fun read(file: FileChannel, from: Long, most: Int): ByteArray? {
        val n = minOf(most.toLong(), file.size() - from).toInt()
        if (n <= 0) return null
        val b = ByteBuffer.allocate(n)
        while (b.hasRemaining()) if (file.read(b, from + b.position()) < 0) break
        return b.array().copyOf(b.position())
    }
}
