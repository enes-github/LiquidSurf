package com.example.liquidsurf.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.mutableStateListOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.liquidsurf.ui.Languages
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** One page being watched: its address and title, the fingerprint of its text last time, and what happened. */
data class WatchedPage(
    val url: String,
    val title: String,
    val fingerprint: String? = null,
    val checkedAt: Long = 0L,
    val changedAt: Long = 0L,
    /** Last look needed a sign-in (or was refused): skipped until it doesn't. */
    val needsSignIn: Boolean = false,
)

/**
 * "Tell Me When This Page Changes" (menu): up to [LIMIT] pages are looked at every few hours in the background, the
 * page's readable text compared with last time, and a notification that opens the page when it is different. Pages
 * that need a sign-in are skipped (the check is a plain fetch, with no cookies). Kept on this phone only.
 */
object PageWatch {
    const val LIMIT = 10
    private const val KEY = "watched_pages"
    private const val WORK = "page-watch"
    private const val CHANNEL = "page_changes"
    /** How often to look, in hours (Settings → Watched Pages). */
    val INTERVALS = listOf(3, 6, 12, 24)

    val pages = mutableStateListOf<WatchedPage>()
    private var prefs: SharedPreferences? = null

    private fun prefsOf(context: Context) = prefs ?: context.applicationContext.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE).also { prefs = it }

    fun load(context: Context) {
        val p = prefsOf(context)
        pages.clear()
        pages.addAll(decode(p.getString(KEY, null)))
    }

    fun isWatched(url: String): Boolean = pages.any { same(it.url, url) }

    /** Starts watching [url]; false when the list is full, the page is already watched, or it isn't a web page. */
    fun add(context: Context, url: String, title: String): Boolean {
        if (!com.example.liquidsurf.web.isWebUrl(url) || isWatched(url) || pages.size >= LIMIT) return false
        pages.add(WatchedPage(url, title.ifBlank { url }))
        save(context)
        schedule(context)
        return true
    }

    fun remove(context: Context, url: String) {
        pages.removeAll { same(it.url, url) }
        save(context)
        if (pages.isEmpty()) runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK) }
    }

    fun hours(context: Context): Int = prefsOf(context).getInt("watchHours", 6).takeIf { it in INTERVALS } ?: 6

    fun setHours(context: Context, h: Int) {
        prefsOf(context).edit().putInt("watchHours", h.takeIf { it in INTERVALS } ?: 6).apply()
        schedule(context, replace = true)
    }

    fun schedule(context: Context, replace: Boolean = false) {
        if (pages.isEmpty()) return
        val request = PeriodicWorkRequestBuilder<PageWatchWorker>(hours(context).toLong(), TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(hours(context).toLong(), TimeUnit.HOURS)
            .build()
        runCatching { WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP, request) }
    }

    private fun save(context: Context) { prefsOf(context).edit().putString(KEY, encode(pages)).apply() }

    /** The same page whatever its fragment or trailing slash. */
    fun same(a: String, b: String): Boolean = key(a) == key(b)
    private fun key(u: String) = u.substringBefore('#').trimEnd('/').lowercase()

    internal fun encode(list: List<WatchedPage>): String = JSONArray().apply {
        list.forEach { put(JSONObject().put("u", it.url).put("t", it.title).put("f", it.fingerprint ?: "").put("c", it.checkedAt).put("d", it.changedAt).put("s", it.needsSignIn)) }
    }.toString()

    internal fun decode(raw: String?): List<WatchedPage> = runCatching {
        val a = JSONArray(raw ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val u = o.optString("u")
            if (!com.example.liquidsurf.web.isWebUrl(u)) null
            else WatchedPage(u, o.optString("t").ifBlank { u }, o.optString("f").ifBlank { null }, o.optLong("c"), o.optLong("d"), o.optBoolean("s"))
        }.distinctBy { key(it.url) }.take(LIMIT)
    }.getOrDefault(emptyList())

    /**
     * The words of a page as a reader sees them: scripts, styles, comments and tags gone, entities turned into
     * spaces, times and long numbers taken out (clocks and counters change on every visit), spaces collapsed.
     */
    fun pageText(html: String): String = html
        .replace(Regex("(?is)<!--.*?-->"), " ")
        .replace(Regex("(?is)<(script|style|noscript|template|svg|head)\\b.*?</\\1\\s*>"), " ")
        .replace(Regex("(?s)<[^>]*>"), " ")
        .replace(Regex("&#?[A-Za-z0-9]{1,8};"), " ")
        .replace(Regex("\\b\\d{1,2}:\\d{2}(:\\d{2})?\\b"), " ")
        .replace(Regex("\\b\\d{5,}\\b"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun fingerprint(text: String): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        return md.digest(text.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
    }

    /** A sign-in page or a refusal rather than the page itself. */
    fun looksLikeSignIn(code: Int, finalUrl: String, original: String): Boolean {
        if (code == 401 || code == 403 || code == 407) return true
        if (same(finalUrl, original)) return false
        val u = finalUrl.lowercase()
        return Regex("(login|signin|sign-in|sign_in|auth|accounts\\.|sso|oauth)").containsMatchIn(u)
    }

    /** What one look found: the page's new state, and whether to tell you. */
    fun next(page: WatchedPage, code: Int, finalUrl: String, html: String?, now: Long): Pair<WatchedPage, Boolean> {
        if (looksLikeSignIn(code, finalUrl, page.url)) return page.copy(checkedAt = now, needsSignIn = true) to false
        if (code !in 200..299 || html == null) return page.copy(checkedAt = now) to false
        val text = pageText(html)
        if (text.length < 20) return page.copy(checkedAt = now, needsSignIn = false) to false
        val f = fingerprint(text)
        val changed = page.fingerprint != null && page.fingerprint != f
        return page.copy(fingerprint = f, checkedAt = now, changedAt = if (changed) now else page.changedAt, needsSignIn = false) to changed
    }

    /** Looks at every watched page once (the background job; also "Check Now"). Returns how many changed. */
    suspend fun checkAll(context: Context): Int = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (pages.isEmpty()) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { load(context) }
        val list = pages.toList()
        var changes = 0
        val updated = list.map { page ->
            val (code, finalUrl, html) = fetch(page.url)
            val (after, tell) = next(page, code, finalUrl, html, System.currentTimeMillis())
            if (tell) { changes++; notify(context, after) }
            after
        }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            // Keep any change made meanwhile (a page removed while this ran stays removed).
            val byKey = updated.associateBy { key(it.url) }
            for (i in pages.indices) byKey[key(pages[i].url)]?.let { pages[i] = it }
            save(context)
        }
        changes
    }

    private fun fetch(url: String): Triple<Int, String, String?> = runCatching {
        var target = url
        var hops = 0
        while (true) {
            val c = java.net.URL(target).openConnection() as java.net.HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000; c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36")
            c.setRequestProperty("Accept", "text/html,application/xhtml+xml")
            val code = c.responseCode
            if (code in 300..399 && hops < 5) {
                val loc = c.getHeaderField("Location") ?: return@runCatching Triple(code, target, null)
                target = java.net.URL(java.net.URL(target), loc).toString(); hops++; c.disconnect(); continue
            }
            val body = if (code in 200..299) c.inputStream.use { s -> readCapped(s, 2_000_000) } else null
            c.disconnect()
            return@runCatching Triple(code, target, body)
        }
        @Suppress("UNREACHABLE_CODE") Triple(0, url, null)
    }.getOrDefault(Triple(0, url, null))

    /** At most [cap] bytes of a page (a huge page is compared by its start). */
    private fun readCapped(s: java.io.InputStream, cap: Int): String {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (out.size() < cap) {
            val n = s.read(buf, 0, minOf(buf.size, cap - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun notify(context: Context, page: WatchedPage) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val lang = Languages.effective(prefsOf(context).getInt("appLanguage", 0))
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, when (lang) { "tr" -> "Sayfa değişiklikleri"; "de" -> "Seitenänderungen"; "es" -> "Cambios en páginas"; else -> "Page changes" }, NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(page.url)).setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val id = 7100 + (key(page.url).hashCode() and 0x3ff)
        val pi = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(com.example.liquidsurf.R.drawable.ic_launcher_monochrome)
            .setContentTitle(when (lang) { "tr" -> "Sayfa değişti"; "de" -> "Seite hat sich geändert"; "es" -> "La página ha cambiado"; else -> "Page changed" })
            .setContentText(page.title)
            .setContentIntent(pi)
            .setAutoCancel(true)
        runCatching { NotificationManagerCompat.from(context).notify(id, builder.build()) }
    }
}

class PageWatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { PageWatch.checkAll(applicationContext) }
        return Result.success()
    }
}
