package com.example.liquidsurf.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.RemoteViews
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.liquidsurf.R
import com.example.liquidsurf.web.DownloadActionReceiver
import com.example.liquidsurf.web.DownloadService
import com.example.liquidsurf.web.WebPrefs
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

enum class DownloadStatus { RUNNING, PAUSED, DONE, FAILED }

class Download(
    val id: Int, val url: String, name: String, @Volatile var mime: String,
    val userAgent: String, val referer: String, val uri: Uri,
) {
    /** What the server said identifies this version of the file, so a resume can't splice two versions. */
    @Volatile var version: String = ""
    /** Started from a private tab: uses that tab's cookies, and only while the session lasts. */
    @Volatile var private: Boolean = false
    var name by mutableStateOf(name)
    var total by mutableStateOf(0L)
    var done by mutableStateOf(0L)
    var status by mutableStateOf(DownloadStatus.RUNNING)
    val percent: Int get() = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
}

/**
 * The app's downloader: files go to the public Downloads folder, can be paused and resumed (HTTP range
 * requests), and show a notification with an accent-coloured progress bar. All state changes happen on the
 * main thread; each transfer runs on its own thread.
 */
object Downloader {
    const val ACTION_PAUSE = "download.PAUSE"
    const val ACTION_RESUME = "download.RESUME"
    const val ACTION_CANCEL = "download.CANCEL"
    private const val CHANNEL_PROGRESS = "downloads_progress"
    private const val CHANNEL_DONE = "downloads_done"
    private const val ID_BASE = 4000

    val items = mutableStateListOf<Download>()
    /** The app's accent colour, for the notification's progress bar and buttons. */
    @Volatile var accent: Int = 0xFF0A84FF.toInt()

    private val main = Handler(Looper.getMainLooper())
    private val stops = HashMap<Int, AtomicBoolean>()
    private val threads = HashMap<Int, Thread>()
    private lateinit var app: Context
    private var loaded = false

    private fun prefs() = app.getSharedPreferences("downloads", Context.MODE_PRIVATE)
    private fun manager() = app.getSystemService(NotificationManager::class.java)
    fun notificationId(d: Download) = ID_BASE + d.id

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        app = context.applicationContext
        accent = prefs().getInt("accent", accent)
        manager().createNotificationChannel(NotificationChannel(CHANNEL_PROGRESS, "Downloads in progress", NotificationManager.IMPORTANCE_LOW))
        manager().createNotificationChannel(NotificationChannel(CHANNEL_DONE, "Finished downloads", NotificationManager.IMPORTANCE_DEFAULT))
        runCatching {
            val a = JSONArray(prefs().getString("items", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val d = Download(o.getInt("id"), o.getString("url"), o.getString("name"), o.optString("mime"), o.optString("ua"), o.optString("ref"), Uri.parse(o.getString("uri")))
                d.total = o.optLong("total"); d.done = o.optLong("done"); d.version = o.optString("v"); d.private = o.optBoolean("p")
                // Anything still "running" was cut off when the app was closed: offer to resume it.
                d.status = DownloadStatus.valueOf(o.optString("status", "PAUSED")).let { if (it == DownloadStatus.RUNNING) DownloadStatus.PAUSED else it }
                items.add(d)
            }
        }
    }

    fun updateAccent(color: Int) {
        accent = color
        if (loaded) prefs().edit().putInt("accent", color).apply()
    }

    private fun save() {
        val a = JSONArray()
        // A download from a private tab is listed only while the app runs: its address isn't written to storage.
        items.filterNot { it.private }.forEach { d ->
            a.put(JSONObject().put("id", d.id).put("url", d.url).put("name", d.name).put("mime", d.mime).put("ua", d.userAgent)
                .put("ref", d.referer).put("uri", d.uri.toString()).put("total", d.total).put("done", d.done).put("status", d.status.name).put("v", d.version).put("p", d.private))
        }
        prefs().edit().putString("items", a.toString()).apply()
    }

    private fun onWifi(): Boolean = !app.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered

    fun start(context: Context, url: String, userAgent: String?, contentDisposition: String?, mimeType: String?, referer: String?, private: Boolean = false) {
        init(context)
        if (url.startsWith("data:")) { saveData(url, mimeType); return }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            com.example.liquidsurf.ui.localToast(app, "Couldn't start download", Toast.LENGTH_SHORT).show(); return
        }
        runCatching {
            val name = FileNames.guess(url, contentDisposition, mimeType)
            val mime = FileNames.mime(name, mimeType)
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
            val id = (items.maxOfOrNull { it.id } ?: 0) + 1
            val d = Download(id, url, name, mime, userAgent.orEmpty(), referer.orEmpty(), uri)
            d.private = private
            items.add(0, d)
            com.example.liquidsurf.ui.localToast(app, "Downloading $name", Toast.LENGTH_SHORT).show()
            resume(app, id)
        }.onFailure { com.example.liquidsurf.ui.localToast(app, "Couldn't start download", Toast.LENGTH_SHORT).show() }
    }

    /** A file the page made itself and handed over inside the link. */
    private fun saveData(url: String, mimeType: String?) {
        runCatching {
            val head = url.substringAfter("data:").substringBefore(',')
            val body = url.substringAfter(',')
            val mime = mimeType?.takeIf { it.isNotBlank() } ?: head.substringBefore(';').ifBlank { "text/plain" }
            val bytes = if (head.endsWith(";base64", ignoreCase = true)) android.util.Base64.decode(body, android.util.Base64.DEFAULT) else Uri.decode(body).toByteArray()
            val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
            val name = "download.$extension"
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
            app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
            val d = Download((items.maxOfOrNull { it.id } ?: 0) + 1, "data:", name, mime, "", "", uri)
            d.total = bytes.size.toLong(); d.done = d.total; d.status = DownloadStatus.DONE
            items.add(0, d)
            save(); show(d)
            com.example.liquidsurf.ui.localToast(app, "Download complete", Toast.LENGTH_SHORT).show()
        }.onFailure { com.example.liquidsurf.ui.localToast(app, "Couldn't start download", Toast.LENGTH_SHORT).show() }
    }

    fun failed(context: Context) {
        com.example.liquidsurf.ui.localToast(context.applicationContext, "Couldn't start download", Toast.LENGTH_SHORT).show()
    }

    /** A file whose bytes the app writes itself, a piece at a time. */
    class Pieces internal constructor(private val d: Download, private val out: java.io.OutputStream) {
        fun write(bytes: ByteArray): Boolean = runCatching { out.write(bytes); d.done += bytes.size }.isSuccess

        fun finish() {
            runCatching {
                out.close()
                complete(d)
            }
            d.total = d.done; d.status = DownloadStatus.DONE
            save(); show(d)
            com.example.liquidsurf.ui.localToast(app, "Download complete", Toast.LENGTH_SHORT).show()
        }

        fun cancel() {
            runCatching { out.close() }
            remove(app, d.id)
            failed(app)
        }
    }

    fun create(context: Context, suggested: String, mimeType: String): Pieces? {
        init(context)
        return runCatching {
            val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType.ifBlank { "application/octet-stream" }) ?: "bin"
            val name = suggested.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").trim('.').take(120).ifBlank { "download.$extension" }
            val mime = FileNames.mime(name, mimeType)
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
            val d = Download((items.maxOfOrNull { it.id } ?: 0) + 1, "blob:", name, mime, "", "", uri)
            items.add(0, d)
            Pieces(d, app.contentResolver.openOutputStream(uri, "wt")!!)
        }.onFailure { failed(app) }.getOrNull()
    }

    fun resume(context: Context, id: Int) {
        init(context)
        val d = items.firstOrNull { it.id == id } ?: return
        if (WebPrefs.downloadWifiOnly && !onWifi()) {
            com.example.liquidsurf.ui.localToast(app, "Waiting for Wi-Fi — resume when you're connected", Toast.LENGTH_LONG).show()
            d.status = DownloadStatus.PAUSED; save(); show(d); return
        }
        stops[id]?.set(true)
        val previous = threads[id]
        val stop = AtomicBoolean(false)
        stops[id] = stop
        d.status = DownloadStatus.RUNNING
        save(); show(d)
        runCatching { app.startForegroundService(Intent(app, DownloadService::class.java)) }
        threads[id] = Thread {
            previous?.join(15_000)       // never two writers on one file
            transfer(d, stop)
        }.also { it.start() }
    }

    fun pause(context: Context, id: Int) {
        init(context)
        val d = items.firstOrNull { it.id == id } ?: return
        if (d.status != DownloadStatus.RUNNING) return
        stops[id]?.set(true)
        d.status = DownloadStatus.PAUSED
        save(); DownloadService.refresh(); show(d)
    }

    fun pauseAll() { items.filter { it.status == DownloadStatus.RUNNING }.forEach { pause(app, it.id) } }

    /** Stops a download (or forgets a finished one) and deletes its file. */
    fun remove(context: Context, id: Int) {
        init(context)
        val d = items.firstOrNull { it.id == id } ?: return
        stops[id]?.set(true)
        items.remove(d)
        save(); DownloadService.refresh()
        manager().cancel(notificationId(d))
        runCatching { app.contentResolver.delete(d.uri, null, null) }
    }

    /** Rename a finished file. Keeps the extension if the new name leaves it off. */
    fun rename(context: Context, id: Int, newName: String): Boolean {
        init(context)
        val d = items.firstOrNull { it.id == id } ?: return false
        var name = newName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (name.isEmpty()) return false
        val ext = d.name.substringAfterLast('.', "")
        if (ext.isNotEmpty() && !name.contains('.')) name = "$name.$ext"
        return runCatching {
            // A new ending is a new type: "x.bin" renamed to "x.apk" opens as an app.
            val mime = if (name.substringAfterLast('.', "").equals(ext, true)) d.mime else FileNames.typeOf(name) ?: d.mime
            val ok = app.contentResolver.update(d.uri, ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                if (mime != d.mime) put(MediaStore.Downloads.MIME_TYPE, mime)
            }, null, null) > 0
            if (ok) { d.name = name; d.mime = mime; save(); manager().cancel(notificationId(d)) }
            ok
        }.getOrDefault(false)
    }

    /**
     * The whole file is here: it stops being pending, and one whose name says nothing (".bin") gets the name the
     * server's last answer gave it, or the ending its own bytes show.
     */
    private fun complete(d: Download, disposition: String? = null) {
        val named = FileNames.fromDisposition(disposition)?.takeIf { FileNames.better(d.name, "x") != null && FileNames.better(it, "x") == null }
        val name = named ?: FileNames.better(d.name, runCatching {
            app.contentResolver.openFileDescriptor(d.uri, "r")!!.use { p -> java.io.FileInputStream(p.fileDescriptor).channel.use(FileNames::sniff) }
        }.getOrNull())
        if (name != null) {
            val mime = FileNames.typeOf(name) ?: d.mime
            val ok = runCatching {
                app.contentResolver.update(d.uri, ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name); put(MediaStore.Downloads.MIME_TYPE, mime); put(MediaStore.Downloads.IS_PENDING, 0)
                }, null, null) > 0
            }.getOrDefault(false)
            if (ok) {
                d.mime = mime
                val shown = { d.name = name; save() }
                if (Looper.myLooper() == Looper.getMainLooper()) shown() else main.post { shown() }
                return
            }
        }
        app.contentResolver.update(d.uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
    }

    private fun transfer(d: Download, stop: AtomicBoolean) {
        var conn: HttpURLConnection? = null
        try {
            val onDisk = runCatching { app.contentResolver.openFileDescriptor(d.uri, "r")!!.use { it.statSize } }.getOrDefault(0L).coerceAtLeast(0L)
            // Redirects are followed by hand, so each site is only sent its own cookies.
            var address = URL(d.url)
            var code: Int
            var hops = 0
            while (true) {
                val next = (address.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000; readTimeout = 20_000; instanceFollowRedirects = false
                    if (d.userAgent.isNotBlank()) setRequestProperty("User-Agent", d.userAgent)
                    if (d.referer.isNotBlank()) setRequestProperty("Referer", d.referer)
                    val jar = com.example.liquidsurf.web.PrivateProfile.jar(d.private)
                    jar.getCookie(address.toString())?.let { setRequestProperty("Cookie", it) }
                    setRequestProperty("Accept-Encoding", "identity")
                    if (onDisk > 0) {
                        setRequestProperty("Range", "bytes=$onDisk-")
                        // Changed on the server since: send the whole file again instead.
                        if (d.version.isNotBlank()) setRequestProperty("If-Range", d.version)
                    }
                }
                conn = next
                code = next.responseCode
                val location = next.getHeaderField("Location")
                if (code !in 300..399 || location == null) break
                if (++hops > 10) error("Too many redirects")
                val target = URL(address, location)
                // A secure download never goes on over plain http.
                if (address.protocol == "https" && target.protocol != "https") error("Redirect to an insecure address")
                address = target
                next.disconnect()
            }
            val connection = conn!!
            // "Nothing past the end": the file was already whole when it was paused.
            if (code == 416 && onDisk > 0 && connection.getHeaderField("Content-Range")?.substringAfter('/')?.trim()?.toLongOrNull() == onDisk) {
                complete(d)
                main.post { finish(d, stop, DownloadStatus.DONE, onDisk) }
                return
            }
            if (code !in 200..299) error("HTTP $code")
            // A part must start where the file on disk ends, or the two would be spliced into a broken file.
            if (code == 206 && onDisk > 0 && connection.getHeaderField("Content-Range")?.let { Regex("bytes\\s+(\\d+)-").find(it)?.groupValues?.get(1)?.toLongOrNull() } != onDisk)
                error("The server sent a different part")
            val appending = code == 206 && onDisk > 0        // a server without range support starts over
            val start = if (appending) onDisk else 0L
            val length = connection.contentLengthLong
            if (!appending) {
                // A weak tag ("W/…") can't be used to resume; the date can.
                d.version = connection.getHeaderField("ETag")?.takeIf { !it.startsWith("W/") }
                    ?: connection.getHeaderField("Last-Modified").orEmpty()
            }
            main.post { d.done = start; if (length > 0) d.total = start + length }
            var done = start
            var lastReport = 0L
            connection.inputStream.use { input ->
                app.contentResolver.openOutputStream(d.uri, if (appending) "wa" else "wt")!!.use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (!stop.get()) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        val now = System.currentTimeMillis()
                        if (now - lastReport > 600) {
                            lastReport = now
                            val at = done
                            main.post { if (!stop.get() && d in items) { d.done = at; show(d) } }
                            // "Wi-Fi only" also holds when Wi-Fi drops in the middle.
                            if (WebPrefs.downloadWifiOnly && !onWifi()) main.post { pause(app, d.id) }
                        }
                    }
                }
            }
            if (stop.get()) { val at = done; main.post { if (d in items) { d.done = at; save(); if (d.status == DownloadStatus.PAUSED) show(d) } }; return }
            if (length > 0 && done < start + length) error("Connection closed early")
            complete(d, connection.getHeaderField("Content-Disposition"))
            val at = done
            main.post { finish(d, stop, DownloadStatus.DONE, at) }
        } catch (e: Exception) {
            main.post { finish(d, stop, DownloadStatus.FAILED, d.done) }
        } finally {
            conn?.disconnect()
        }
    }

    private fun finish(d: Download, stop: AtomicBoolean, status: DownloadStatus, done: Long) {
        if (stop.get() || d !in items) return
        d.done = done
        if (status == DownloadStatus.DONE) d.total = done
        d.status = status
        save()
        DownloadService.refresh()        // let go of this notification before replacing it
        show(d)
    }

    fun openIntent(d: Download): Intent = Intent(Intent.ACTION_VIEW).setDataAndType(d.uri, d.mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun action(d: Download, action: String): PendingIntent = PendingIntent.getBroadcast(
        app, notificationId(d), Intent(app, DownloadActionReceiver::class.java).setAction(action).setData(Uri.parse("download://${d.id}")),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        app, 0, app.packageManager.getLaunchIntentForPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun notification(d: Download): Notification {
        if (d.status == DownloadStatus.DONE) {
            return Notification.Builder(app, CHANNEL_DONE)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(d.name).setContentText("Download complete · tap to open")
                .setColor(accent).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(app, notificationId(d), openIntent(d), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .build()
        }
        val running = d.status == DownloadStatus.RUNNING
        val status = when (d.status) {
            DownloadStatus.PAUSED -> "Paused · ${d.percent}%"
            DownloadStatus.FAILED -> "Failed · tap ▶ to retry"
            else -> if (d.total > 0) "Downloading · ${d.percent}%" else "Downloading…"
        }
        val tint = ColorStateList.valueOf(accent)
        val views = RemoteViews(app.packageName, R.layout.notif_download).apply {
            setTextViewText(R.id.title, d.name)
            setTextViewText(R.id.status, status)
            setProgressBar(R.id.progress, 100, d.percent, running && d.total <= 0)
            setColorStateList(R.id.progress, "setProgressTintList", tint)
            setColorStateList(R.id.progress, "setIndeterminateTintList", tint)
            setImageViewResource(R.id.toggle, if (running) R.drawable.ic_dl_pause else R.drawable.ic_dl_play)
            setColorStateList(R.id.toggle, "setImageTintList", tint)
            setColorStateList(R.id.cancel, "setImageTintList", tint)
            setOnClickPendingIntent(R.id.toggle, action(d, if (running) ACTION_PAUSE else ACTION_RESUME))
            setOnClickPendingIntent(R.id.cancel, action(d, ACTION_CANCEL))
        }
        return Notification.Builder(app, CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(views).setCustomBigContentView(views)
            .setColor(accent).setOnlyAlertOnce(true).setOngoing(running)
            .setContentIntent(openApp())
            .build()
    }

    private fun show(d: Download) {
        if (d.status == DownloadStatus.DONE && !WebPrefs.downloadNotify) { manager().cancel(notificationId(d)); return }
        runCatching { manager().notify(notificationId(d), notification(d)) }
    }
}
