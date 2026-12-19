package com.example.liquidsurf.hostile

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.liquidsurf.data.Download
import com.example.liquidsurf.data.DownloadStatus
import com.example.liquidsurf.data.Downloader
import com.example.liquidsurf.web.WebPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Stands in for MediaStore's Downloads table: rows in memory, files in the test cache. */
class FakeMediaProvider : ContentProvider() {
    val rows = HashMap<Long, ContentValues>()
    private var next = 1L
    private val dir by lazy { File(context!!.cacheDir, "fake-media").apply { mkdirs() } }
    fun file(uri: Uri) = File(dir, ContentUris.parseId(uri).toString())

    override fun onCreate() = true
    override fun insert(uri: Uri, values: ContentValues?): Uri {
        val id = next++
        rows[id] = ContentValues(values ?: ContentValues())
        File(dir, "$id").apply { delete(); createNewFile() }
        return ContentUris.withAppendedId(uri, id)
    }
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int {
        val row = rows[ContentUris.parseId(uri)] ?: return 0
        values?.let { row.putAll(it) }
        return 1
    }
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int {
        file(uri).delete()
        return if (rows.remove(ContentUris.parseId(uri)) != null) 1 else 0
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor = ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.parseMode(mode))
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
}

/** The downloader against routed HTTP answers: whole files, resuming, changed files, redirects, failures. */
@RunWith(RobolectricTestRunner::class)
class DownloaderHostileTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var media: FakeMediaProvider

    @Before fun setUp() {
        FakeNet.install(); FakeNet.reset()
        media = Robolectric.setupContentProvider(FakeMediaProvider::class.java, "media")
        WebPrefs.downloadWifiOnly = false; WebPrefs.downloadNotify = true
        Downloader.items.clear()
        Peek.setField(Downloader, "loaded", false)      // each test has a new Application: bind to it
        Downloader.init(app)
        Downloader.items.clear()
    }

    @After fun tearDown() { FakeNet.reset(); Downloader.items.clear() }

    @Suppress("UNCHECKED_CAST")
    private fun waitForTransfers() {
        repeat(50) {
            val threads = (Peek.field(Downloader, "threads") as HashMap<Int, Thread>).values.toList()
            threads.forEach { it.join(5000) }
            ShadowLooper.idleMainLooper()
            if (threads.none { it.isAlive }) return
        }
    }

    private fun only(): Download = Downloader.items.single()

    @Test fun wholeFile() {
        val body = "x".repeat(200_000)
        FakeNet.route = { r -> if (r.url.host == "files.example") FakeNet.Response(200, body, mapOf("ETag" to "\"v1\"")) else null }
        Downloader.start(app, "https://files.example/report.pdf", "UA", "attachment; filename=\"report.pdf\"", "application/pdf", "https://files.example/")
        waitForTransfers()
        val d = only()
        assertEquals(DownloadStatus.DONE, d.status)
        assertEquals(200_000L, d.done); assertEquals(200_000L, d.total); assertEquals(100, d.percent)
        assertEquals("\"v1\"", d.version)
        assertEquals(200_000L, media.file(d.uri).length())
        assertEquals(0, media.rows.values.single().getAsInteger("is_pending"))
        assertEquals("UA", FakeNet.log.last().headers["User-Agent"]); assertEquals("https://files.example/", FakeNet.log.last().headers["Referer"])
    }

    @Test fun anAppSentAsBytesKeepsItsName() {
        FakeNet.route = { FakeNet.Response(200, "data", mapOf("Content-Disposition" to "attachment; filename=\"InstaPrime.apk\"")) }
        Downloader.start(app, "https://files.example/get/99", null, null, "application/octet-stream", null)
        waitForTransfers()
        assertEquals("InstaPrime.apk", only().name); assertEquals("application/vnd.android.package-archive", only().mime)
        assertEquals("InstaPrime.apk", media.rows.values.single().getAsString("_display_name"))
        assertEquals(0, media.rows.values.single().getAsInteger("is_pending"))
    }

    @Test fun notFoundFails() {
        FakeNet.route = { FakeNet.Response(404, "nope") }
        Downloader.start(app, "https://files.example/missing.zip", null, null, null, null)
        waitForTransfers()
        assertEquals(DownloadStatus.FAILED, only().status)
    }

    @Test fun unreachableFails() {
        FakeNet.route = { null }
        Downloader.start(app, "https://files.example/x.bin", null, null, null, null)
        waitForTransfers()
        assertEquals(DownloadStatus.FAILED, only().status)
    }

    @Test fun nonWebAddressesAreRefused() {
        Downloader.start(app, "ftp://files.example/x", null, null, null, null)
        Downloader.start(app, "file:///etc/hosts", null, null, null, null)
        Downloader.start(app, "content://x/y", null, null, null, null)
        assertTrue(Downloader.items.isEmpty())
    }

    @Test fun redirectsAreFollowedAndLimited() {
        FakeNet.route = { r ->
            when (r.url.host) {
                "short.example" -> FakeNet.Response(302, "", mapOf("Location" to "https://cdn.example/real.bin"))
                "cdn.example" -> FakeNet.Response(200, "data")
                "loop.example" -> FakeNet.Response(301, "", mapOf("Location" to "/again"))
                else -> null
            }
        }
        Downloader.start(app, "https://short.example/f", null, null, null, null)
        waitForTransfers()
        assertEquals(DownloadStatus.DONE, Downloader.items.first().status)
        Downloader.start(app, "https://loop.example/f", null, null, null, null)
        waitForTransfers()
        assertEquals(DownloadStatus.FAILED, Downloader.items.first().status)
        assertTrue(FakeNet.log.count { it.url.host == "loop.example" } in 10..12)
    }

    @Test fun bug_httpsDoesNotRedirectToHttp() {
        FakeNet.route = { r ->
            if (r.url.protocol == "https") FakeNet.Response(302, "", mapOf("Location" to "http://cdn.example/x.apk")) else FakeNet.Response(200, "plain")
        }
        Downloader.start(app, "https://files.example/x.apk", null, null, null, null)
        waitForTransfers()
        assertTrue(FakeNet.log.none { it.url.protocol == "http" })
    }

    @Test fun bodyMatchingItsLengthIsDone() {
        // The server promises more than it sends.
        FakeNet.route = { FakeNet.Response(200, "short", mapOf()) }
        Downloader.start(app, "https://files.example/x.bin", null, null, null, null)
        waitForTransfers()
        assertEquals(DownloadStatus.DONE, only().status)
    }

    @Test fun resumeAsksForTheRestWithTheVersion() {
        val first = "a".repeat(1000)
        FakeNet.route = { FakeNet.Response(200, first, mapOf("ETag" to "\"v1\"")) }
        Downloader.start(app, "https://files.example/big.iso", null, null, null, null)
        waitForTransfers()
        val d = only()
        // Pretend it was cut at 600 bytes, then resume.
        media.file(d.uri).writeBytes(first.substring(0, 600).toByteArray())
        d.status = DownloadStatus.PAUSED
        FakeNet.route = { r ->
            assertEquals("bytes=600-", r.headers["Range"]); assertEquals("\"v1\"", r.headers["If-Range"])
            FakeNet.Response(206, first.substring(600), mapOf("Content-Range" to "bytes 600-999/1000"))
        }
        Downloader.resume(app, d.id)
        waitForTransfers()
        assertEquals(DownloadStatus.DONE, d.status)
        assertEquals(1000L, d.done)
    }

    @Test fun changedFileStartsOver() {
        FakeNet.route = { FakeNet.Response(200, "old-version-content", mapOf("ETag" to "\"v1\"")) }
        Downloader.start(app, "https://files.example/f.bin", null, null, null, null)
        waitForTransfers()
        val d = only()
        media.file(d.uri).writeBytes("old-v".toByteArray())
        FakeNet.route = { FakeNet.Response(200, "NEW", mapOf("ETag" to "\"v2\"")) }     // If-Range failed: whole new file
        Downloader.resume(app, d.id)
        waitForTransfers()
        assertEquals(DownloadStatus.DONE, d.status)
        assertEquals("\"v2\"", d.version)
        assertEquals("NEW", media.file(d.uri).readText())
    }

    @Test fun weakEtagIsNotUsedForResume() {
        FakeNet.route = { FakeNet.Response(200, "abc", mapOf("ETag" to "W/\"weak\"", "Last-Modified" to "Sat, 13 Dec 2026 10:00:00 GMT")) }
        Downloader.start(app, "https://files.example/f.bin", null, null, null, null)
        waitForTransfers()
        assertEquals("Sat, 13 Dec 2026 10:00:00 GMT", only().version)
    }

    @Test fun bug_resumeOfACompleteFileIsDone() {
        FakeNet.route = { FakeNet.Response(200, "12345", mapOf("ETag" to "\"v1\"")) }
        Downloader.start(app, "https://files.example/f.bin", null, null, null, null)
        waitForTransfers()
        val d = only()
        d.status = DownloadStatus.PAUSED
        FakeNet.route = { FakeNet.Response(416, "", mapOf("Content-Range" to "bytes */5")) }
        Downloader.resume(app, d.id)
        waitForTransfers()
        assertEquals(DownloadStatus.DONE, d.status)
    }

    @Test fun bug_wrongPartialRangeIsNotSpliced() {
        FakeNet.route = { FakeNet.Response(200, "0123456789", mapOf("ETag" to "\"v1\"")) }
        Downloader.start(app, "https://files.example/f.bin", null, null, null, null)
        waitForTransfers()
        val d = only()
        media.file(d.uri).writeBytes("01234".toByteArray())
        FakeNet.route = { FakeNet.Response(206, "0123456789", mapOf("Content-Range" to "bytes 0-9/10")) }
        Downloader.resume(app, d.id)
        waitForTransfers()
        assertTrue(d.status != DownloadStatus.DONE || d.done == 10L)
    }

    @Test fun pauseRemoveAndRename() {
        FakeNet.route = { FakeNet.Response(200, "hello", mapOf()) }
        Downloader.start(app, "https://files.example/notes.txt", null, null, "text/plain", null)
        waitForTransfers()
        val d = only()
        Downloader.pause(app, d.id)                      // already done: nothing changes
        assertEquals(DownloadStatus.DONE, d.status)
        assertTrue(Downloader.rename(app, d.id, "my notes"))
        assertEquals("my notes.txt", d.name)
        assertTrue(Downloader.rename(app, d.id, "a/b:c*?.md"))
        assertEquals("a_b_c__.md", d.name)
        assertTrue(!Downloader.rename(app, d.id, "   "))
        assertTrue(!Downloader.rename(app, 999, "x"))
        Downloader.remove(app, d.id)
        assertTrue(Downloader.items.isEmpty())
        assertTrue(media.rows.isEmpty())
    }

    @Test fun dataUrlsAreSavedDirectly() {
        Downloader.start(app, "data:text/plain;base64,SGVsbG8=", null, null, null, null)
        val d = only()
        assertEquals(DownloadStatus.DONE, d.status); assertEquals(5L, d.total)
        assertEquals("Hello", media.file(d.uri).readText())
        Downloader.start(app, "data:,a%20b", null, null, null, null)
        assertEquals("a b", media.file(Downloader.items.first().uri).readText())
    }

    @Test fun bug_upperCaseBase64DataUrl() {
        Downloader.start(app, "data:text/plain;BASE64,SGVsbG8=", null, null, null, null)
        assertEquals("Hello", media.file(only().uri).readText())
    }

    @Test fun piecesWrittenByTheApp() {
        val p = Downloader.create(app, " ../../evil:name?.txt. ", "text/plain")!!
        assertEquals("_.._evil_name_.txt", Downloader.items.first().name)      // no path parts, no leading dots
        assertTrue(p.write("abc".toByteArray()))
        p.finish()
        assertEquals(DownloadStatus.DONE, Downloader.items.first().status)
        val q = Downloader.create(app, "", "")!!
        assertEquals("download.bin", Downloader.items.first().name)
        q.cancel()
    }

    @Test fun percentNeverLeavesTheRange() {
        val d = Download(1, "u", "n", "m", "", "", Uri.EMPTY)
        assertEquals(0, d.percent)
        d.total = 10; d.done = 50
        assertEquals(100, d.percent)
        d.total = Long.MAX_VALUE / 50; d.done = Long.MAX_VALUE / 60
        assertTrue(d.percent in 0..100)
    }

    @Test fun savedListSurvivesARestartAndRunningBecomesPaused() {
        FakeNet.route = { FakeNet.Response(200, "hello", mapOf()) }
        Downloader.start(app, "https://files.example/a.txt", null, null, null, null)
        waitForTransfers()
        val prefs = app.getSharedPreferences("downloads", 0)
        val raw = prefs.getString("items", "[]")!!
        assertTrue(raw, raw.contains("\"DONE\""))
        val edited = raw.replace("\"DONE\"", "\"RUNNING\"")
        prefs.edit().putString("items", edited).commit()
        Downloader.items.clear()
        Peek.setField(Downloader, "loaded", false)
        Downloader.init(app)
        assertEquals(DownloadStatus.PAUSED, Downloader.items.single().status)
    }

    @Test fun corruptSavedListIsIgnored() {
        app.getSharedPreferences("downloads", 0).edit().putString("items", "[{\"id\":1}]").commit()
        Downloader.items.clear(); Peek.setField(Downloader, "loaded", false)
        Downloader.init(app)
        assertTrue(Downloader.items.isEmpty())
        assertNull(Downloader.items.firstOrNull())
    }
}
