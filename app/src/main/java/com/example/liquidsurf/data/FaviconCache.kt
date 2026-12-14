package com.example.liquidsurf.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * A tiny on-disk cache of site favicons, keyed by host, so bookmarks, history and the
 * start page can show the real icon offline. Icons are captured from live tabs as pages load;
 * for a tile that needs a sharper one, [ensure] asks the site itself (its declared icons and the
 * usual locations) and, if those are small or missing, Google's favicon service (s2) with the host.
 */
object FaviconCache {
    private val mem = ConcurrentHashMap<String, Bitmap>()

    private fun dir(context: Context): File =
        File(context.filesDir, "favicons").apply { mkdirs() }

    private fun hostOf(url: String): String? =
        runCatching { Uri.parse(url).host?.removePrefix("www.") }
            .getOrNull()?.takeIf { it.isNotBlank() }

    /** Store a favicon for a page. Cheap bitmaps, written off the main thread. */
    fun save(context: Context, url: String, bitmap: Bitmap?) {
        if (bitmap == null || bitmap.width <= 1) return
        val host = hostOf(url) ?: return
        if (mem[host] === bitmap) return
        // Never replace a sharper icon we already have with a tiny tab favicon.
        if ((mem[host]?.width ?: 0) >= bitmap.width) return
        mem[host] = bitmap
        val appContext = context.applicationContext
        Thread {
            runCatching {
                File(dir(appContext), "$host.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }.apply { isDaemon = true }.start()
    }

    /** Load a cached favicon for a URL's host, or null if none has been seen. */
    fun load(context: Context, url: String): Bitmap? {
        val host = hostOf(url) ?: return null
        mem[host]?.let { return it }
        val f = File(dir(context), "$host.png")
        if (!f.exists()) return null
        return runCatching { BitmapFactory.decodeFile(f.absolutePath) }
            .getOrNull()?.also { mem[host] = it }
    }

    private val failed = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val upgradeTried = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * The cached icon if it's at least [minWidth] px wide; otherwise (or if we've never seen the site)
     * fetch the best icon the site itself offers and cache it. Tab favicons are tiny (16–32px), so
     * tiles ask for a sharper one once.
     */
    suspend fun ensure(context: Context, url: String, minWidth: Int = 1): Bitmap? = withContext(Dispatchers.IO) {
        val cached = load(context, url)
        if (cached != null && cached.width >= minWidth) return@withContext cached
        val host = hostOf(url) ?: return@withContext cached
        if (cached == null && host in failed) return@withContext null
        if (!upgradeTried.add(host)) return@withContext cached
        val bmp = runCatching { download(url) }.getOrNull()
        if (bmp != null && (cached == null || bmp.width > cached.width)) {
            save(context, url, bmp)
            bmp
        } else {
            if (cached == null) failed.add(host)
            cached
        }
    }

    private fun open(u: String): HttpURLConnection = (URL(u).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5000; readTimeout = 5000; instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
    }

    private fun bitmapAt(u: String): Bitmap? = runCatching {
        val c = open(u)
        if (c.responseCode !in 200..299) return null
        c.inputStream.use { BitmapFactory.decodeStream(it) }?.takeIf { it.width >= 16 && it.height >= 16 }
    }.getOrNull()

    private fun download(pageUrl: String): Bitmap? {
        val uri = Uri.parse(pageUrl)
        val host = uri.host ?: return null
        val origin = "${uri.scheme ?: "https"}://$host"
        val candidates = ArrayList<String>()
        // 1. The icons the page itself declares (prefer the largest / apple-touch-icon).
        runCatching {
            val c = open(origin)
            val html = c.inputStream.use { ins ->
                val buf = ByteArray(80_000); var n = 0
                while (n < buf.size) { val r = ins.read(buf, n, buf.size - n); if (r < 0) break; n += r }
                String(buf, 0, n, Charsets.UTF_8)
            }
            val base = URL(c.url.toString())
            val found = Regex("<link\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(html).mapNotNull { m ->
                val tag = m.value
                val rel = Regex("rel\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)?.lowercase() ?: return@mapNotNull null
                if (!rel.contains("icon")) return@mapNotNull null
                val href = Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1) ?: return@mapNotNull null
                if (href.startsWith("data:")) return@mapNotNull null
                val size = Regex("sizes\\s*=\\s*[\"'](\\d+)x", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val score = (if (rel.contains("apple-touch")) 1000 else 0) + size
                score to runCatching { URL(base, href).toString() }.getOrNull()
            }.filter { it.second != null }.sortedByDescending { it.first }.map { it.second!! }.toList()
            candidates.addAll(found)
        }
        // 2. The conventional locations.
        candidates.add("$origin/apple-touch-icon.png")
        candidates.add("$origin/favicon.ico")
        candidates.add("$origin/apple-touch-icon-precomposed.png")
        var best: Bitmap? = null
        for (u in candidates.distinct().take(8)) {
            val b = bitmapAt(u) ?: continue
            if (best == null || b.width > best.width) best = b
            if (b.width >= 120) break            // sharp enough, stop looking
        }
        // 3. Still small (or nothing)? Ask a favicon service for a larger one.
        if (best == null || best.width < 96) {
            bitmapAt("https://www.google.com/s2/favicons?domain=$host&sz=256")?.let { if (best == null || it.width > best!!.width) best = it }
        }
        return best
    }

    fun clear(context: Context) {
        mem.clear()
        runCatching { dir(context).listFiles()?.forEach { it.delete() } }
    }
}
