package com.example.liquidsurf.hostile

import android.content.Context
import android.graphics.Bitmap
import android.webkit.WebView
import com.example.liquidsurf.data.FaviconCache
import com.example.liquidsurf.data.SharedTabs
import com.example.liquidsurf.data.importFromUri
import com.example.liquidsurf.data.writeText
import com.example.liquidsurf.web.longPressTarget
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayOutputStream

/** A tab board in memory, for syncing pinned tabs and groups without web views. */
class MemoryBoard(private val name: String) : SharedTabs.Board {
    class T(override var url: String, override var pinned: Boolean = false, override var group: String? = null,
            override var private: Boolean = false, override var onScreen: Boolean = false) : SharedTabs.Tab {
        override var shareId: String? = null
        override var leftGroup: String? = null
        override val title get() = url
    }
    override val tabs = ArrayList<T>()
    override val groups = ArrayList<SharedTabs.Group>()
    private var ids = 0
    override fun newId() = "$name${++ids}"
    override fun add(url: String, title: String) = T(url).also { tabs.add(it) }
    override fun move(tab: SharedTabs.Tab, url: String, title: String) = (tab as T).also { it.url = url }
    override fun close(tab: SharedTabs.Tab) { tabs.remove(tab as T) }
    override fun pin(tab: SharedTabs.Tab, pinned: Boolean) { (tab as T).pinned = pinned }
    override fun put(tab: SharedTabs.Tab, group: String?) { (tab as T).group = group }
    override fun putGroup(group: SharedTabs.Group) { val i = groups.indexOfFirst { it.id == group.id }; if (i < 0) groups.add(group) else groups[i] = group }
    override fun removeGroup(id: String) { groups.removeAll { it.id == id } }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class Round3MoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() { FakeNet.install(); FakeNet.reset() }
    @After fun tearDown() = FakeNet.reset()

    @Test fun longPressTargets() {
        val A = WebView.HitTestResult.SRC_ANCHOR_TYPE; val I = WebView.HitTestResult.IMAGE_TYPE; val AI = WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
        assertNull(longPressTarget(WebView.HitTestResult.EDIT_TEXT_TYPE, "x", null, null, null))
        assertEquals("https://a.example/", longPressTarget(A, "https://a.example/", null, null, "  Words  ")!!.link)
        assertEquals("Words", longPressTarget(A, "https://a.example/", null, null, "  Words  ")!!.text)
        assertNull(longPressTarget(A, "javascript:alert(1)", null, null, null))           // not a web link
        assertNull(longPressTarget(A, "httpx:evil", "mailto:x", null, null))
        assertEquals("https://page-said.example/", longPressTarget(A, "https://hit.example/", "https://page-said.example/", null, null)!!.link)
        val pic = longPressTarget(I, "https://img.example/a.png", null, null, "")!!
        assertNull(pic.link); assertEquals("https://img.example/a.png", pic.image); assertNull(pic.text)
        assertEquals("https://src.example/b.png", longPressTarget(AI, "https://img.example/a.png", "https://link.example/", "https://src.example/b.png", null)!!.image)
        assertEquals("https://link.example/", longPressTarget(AI, "x", "https://link.example/", " ", null)!!.link)
        assertEquals("x", longPressTarget(AI, "x", null, " ", null)!!.image)
        assertNull(longPressTarget(I, null, null, null, null))
    }

    private fun png(size: Int): ByteArray {
        val out = ByteArrayOutputStream()
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3366CC.toInt()) }.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    @Test fun faviconsWithRealPictures() {
        FaviconCache.clear(context)
        FakeNet.route = { r ->
            when {
                r.url.host == "big.example" && r.url.path in listOf("", "/") ->
                    FakeNet.Response(200, """<link rel="icon" href="/i32.png" sizes="32x32"><link rel="apple-touch-icon" href="/i180.png" sizes="180x180"><link rel="shortcut icon" href="/i64.png">""")
                r.url.host == "big.example" && r.url.path == "/i180.png" -> FakeNet.Response(200, raw = png(180))
                r.url.host == "big.example" && r.url.path == "/i32.png" -> FakeNet.Response(200, raw = png(32))
                r.url.host == "small.example" && r.url.path == "/favicon.ico" -> FakeNet.Response(200, raw = png(48))
                r.url.host == "tiny.example" && r.url.path == "/favicon.ico" -> FakeNet.Response(200, raw = png(8))
                r.url.host == "www.google.com" -> if ("small.example" in r.url.query.orEmpty()) FakeNet.Response(200, raw = png(128)) else FakeNet.Response(404)
                else -> FakeNet.Response(404)
            }
        }
        val big = runBlocking { FaviconCache.ensure(context, "https://big.example/x", minWidth = 64) }
        assertEquals(180, big!!.width)
        assertEquals(180, FaviconCache.load(context, "https://big.example/")!!.width)
        val small = runBlocking { FaviconCache.ensure(context, "https://small.example/", minWidth = 64) }
        assertEquals(128, small!!.width)           // the site's own was small: the larger one from the service
        assertNull(runBlocking { FaviconCache.ensure(context, "https://tiny.example/") })   // 8 px: not an icon
        // Read back from the files after the memory is gone.
        Thread.sleep(200)
        val mem = Peek.field(FaviconCache, "mem") as java.util.concurrent.ConcurrentHashMap<*, *>
        mem.clear()
        assertNotNull(FaviconCache.load(context, "https://big.example/"))
    }

    @Test fun importAndExportThroughContentUris() {
        val media = Robolectric.setupContentProvider(FakeMediaProvider::class.java, "media")
        val uri = context.contentResolver.insert(android.net.Uri.parse("content://media/external/downloads"), android.content.ContentValues())!!
        val html = "<!DOCTYPE NETSCAPE-Bookmark-file-1><DL><DT><A HREF=\"https://imp.example/\">Imp</A></DL>"
        media.file(uri).writeText(html)
        val lib = com.example.liquidsurf.data.Library(context, context.getSharedPreferences("imp-" + java.util.UUID.randomUUID(), 0), "imp-${java.util.UUID.randomUUID()}.db")
        val r = runBlocking { importFromUri(context, uri, lib) }
        assertEquals(1, r.bookmarks)
        val again = runBlocking { importFromUri(context, uri, lib) }
        assertEquals("Nothing new found in that file", again.message)
        val bad = runBlocking { importFromUri(context, android.net.Uri.parse("content://nobody/x"), lib) }
        assertTrue(bad.message.startsWith("Import failed"))
        assertTrue(writeText(context, uri, "hello"))
        assertEquals("hello", media.file(uri).readText())
        assertTrue(!writeText(context, android.net.Uri.parse("content://nobody/x"), "x"))
    }

    @Test fun pinnedTabsAndGroupsSyncBetweenTwoPhones() {
        FakeAndroidKeyStore.install()
        val server = FakeAccountServer()
        FakeNet.route = { server.handle(it) }
        val exec = java.util.concurrent.Executors.newSingleThreadExecutor()
        kotlinx.coroutines.Dispatchers.setMain(exec.asCoroutineDispatcher())
        try {
            fun phone(tag: String): Pair<com.example.liquidsurf.data.SyncManager, MemoryBoard> {
                val ctx = PhoneContext(context, tag + java.util.UUID.randomUUID().toString().take(6))
                val prefs = ctx.getSharedPreferences("liquidsurf", 0)
                val lib = com.example.liquidsurf.data.Library(ctx, prefs, "$tag-${java.util.UUID.randomUUID()}.db")
                val s = exec.submit<com.example.liquidsurf.data.SyncManager> {
                    com.example.liquidsurf.data.SyncManager(ctx, lib, com.example.liquidsurf.data.FavoritesStore(prefs), com.example.liquidsurf.data.AppSettings(prefs), prefs)
                }.get()
                val board = MemoryBoard(tag)
                s.board = board
                runBlocking { s.signIn("alice", "password1", false) }
                return s to board
            }
            val (a, boardA) = phone("a"); val (b, boardB) = phone("b")
            boardA.tabs += MemoryBoard.T("https://pin.example/", pinned = true)
            boardA.groups += SharedTabs.Group("g1", "Work", 2, false)
            boardA.tabs += MemoryBoard.T("https://w1.example/", group = "g1"); boardA.tabs += MemoryBoard.T("https://w2.example/", group = "g1")
            runBlocking { a.run() }; runBlocking { b.run() }
            assertTrue(boardB.tabs.any { it.url == "https://pin.example/" && it.pinned })
            assertEquals(listOf("Work"), boardB.groups.map { it.name })
            // Unpinned on A (still open there): B keeps the tab, as an ordinary one.
            boardA.tabs.first { it.url == "https://pin.example/" }.pinned = false
            boardA.groups.clear(); boardA.tabs.filter { it.group == "g1" }.forEach { it.group = null }
            runBlocking { a.run() }; runBlocking { b.run() }
            assertTrue(boardB.tabs.none { it.pinned })
            assertTrue(boardB.groups.isEmpty())
        } finally {
            kotlinx.coroutines.Dispatchers.resetMain()
            exec.shutdownNow()
        }
    }
}
