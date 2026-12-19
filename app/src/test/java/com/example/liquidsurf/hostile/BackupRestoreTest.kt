package com.example.liquidsurf.hostile

import android.content.Context
import com.example.liquidsurf.data.*
import com.example.liquidsurf.ui.SyncController
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.Extensions
import com.example.liquidsurf.web.HiddenItems
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Open tabs in memory, for sync and backups at once. */
class MemoryTabs : SharedTabs.Board, BackupTabStore {
    class Tab(override val url: String, override val title: String, var pin: Boolean = false, var g: String? = null, override var shareId: String? = null) : SharedTabs.Tab {
        override var leftGroup: String? = null
        override val pinned get() = pin
        override val group get() = g
        override val private = false
        override val onScreen = false
    }
    override val tabs = ArrayList<Tab>()
    override val groups = ArrayList<SharedTabs.Group>()
    override fun newId() = UUID.randomUUID().toString().replace("-", "")
    override fun add(url: String, title: String) = Tab(url, title).also { tabs += it }
    override fun move(tab: SharedTabs.Tab, url: String, title: String): SharedTabs.Tab {
        val t = tab as Tab
        return Tab(url, title, t.pin, t.g, t.shareId).also { tabs[tabs.indexOf(t)] = it }
    }
    override fun close(tab: SharedTabs.Tab) { tabs.remove(tab) }
    override fun pin(tab: SharedTabs.Tab, pinned: Boolean) { (tab as Tab).pin = pinned }
    override fun put(tab: SharedTabs.Tab, group: String?) { (tab as Tab).g = group }
    override fun putGroup(group: SharedTabs.Group) { groups.removeAll { it.id == group.id }; groups += group }
    override fun removeGroup(id: String) { groups.removeAll { it.id == id } }

    var beforeTab: (Int) -> Unit = {}
    override fun snapshot() = BackupTabs(
        tabs.map { t -> SavedTab(t.url, t.title, t.g?.let { g -> groups.indexOfFirst { it.id == g }.toLong() }, t.pin, t.shareId) },
        groups.mapIndexed { i, g -> SavedGroup(i.toLong(), g.name, g.color, g.pinned, g.id) },
    )
    override fun nothingElseOpen(from: BackupTabs) = tabs.isEmpty()
    override suspend fun restore(from: BackupTabs, inFront: Boolean, tick: suspend (Int) -> Unit): Int {
        val ids = from.groups.associate { g -> g.id to (groups.firstOrNull { it.id == g.shareId } ?: SharedTabs.Group(g.shareId ?: newId(), g.name, g.colorIndex, g.pinned).also { groups += it }).id }
        var n = 0
        from.tabs.forEachIndexed { i, t ->
            beforeTab(i)
            if (tabs.none { (t.shareId != null && it.shareId == t.shareId) || it.url == t.url }) { tabs += Tab(t.url, t.title, t.pinned, t.groupId?.let { ids[it] }, t.shareId); n++ }
            tick(i + 1)
        }
        return n
    }
    override fun settingsChanged() = Unit
}

/** Backing up and restoring between "phones" and an account server in memory, with sync in the middle of it. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BackupRestoreTest {
    private var mains: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
    private lateinit var server: FakeAccountServer
    private lateinit var context: Context
    private val now = System.currentTimeMillis()

    inner class Phone(val name: String = "b" + UUID.randomUUID().toString().take(8), val board: MemoryTabs = MemoryTabs(), extraProfile: Boolean = false) {
        val ctx = PhoneContext(context, name)
        val prefs = ctx.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
        val library = Library(ctx, prefs, "$name.db")
        val favorites = FavoritesStore(prefs)
        val settings = AppSettings(prefs)
        val sync = onMain { SyncManager(ctx, library, favorites, settings, prefs) }.also { it.board = board }
        val backup = BackupManager(ctx, library, favorites, settings, sync, available = !extraProfile).also { it.tabs = board; it.claim() }

        fun signIn() {
            assertNull(runBlocking { sync.signIn("alice", "password1", create = false) })
            run()
            runBlocking { withContext(Dispatchers.Main) { backup.signedIn() } }
        }
        fun run() = runBlocking { sync.run() }
        fun content() = runBlocking { backup.content() }
        fun settle(): JobProgress? { wait { backup.job.value?.phase != JobPhase.RUNNING }; return backup.job.value }
        fun backUp() { onMain { backup.backUpNow() }; assertEquals(JobPhase.DONE, settle()!!.phase); onMain { backup.close() } }
        fun open(at: Long) {
            onMain { backup.open(SyncManager.OnlineBackup(at, 10)) }
            wait { backup.review != null || backup.job.value?.phase == JobPhase.FAILED }
        }
        fun restore(at: Long): JobProgress { open(at); onMain { backup.restore() }; return settle()!! }
        fun due(at: Long) = runBlocking { withContext(Dispatchers.Main) { backup.autoIfDue(at) } }
        fun journal() = File(ctx.noBackupFilesDir, "restore/restoring.json")
    }

    private fun wait(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!what()) { check(System.currentTimeMillis() < end) { "waited too long" }; Thread.sleep(5) }
    }
    private fun <T> onMain(block: () -> T): T = mains.submit<T> { block() }.get()

    @Before fun setUp() {
        Dispatchers.setMain(mains.asCoroutineDispatcher())
        FakeAndroidKeyStore.install(); FakeNet.install()
        context = RuntimeEnvironment.getApplication()
        server = FakeAccountServer()
        FakeNet.route = { server.handle(it) }
        PasswordStore.logins.clear(); Peek.setField(PasswordStore, "loaded", false)
        Peek.setField(Extensions, "dir", null); Extensions.init(context); Extensions.scripts.clear(); Extensions.chrome.clear()
        val p = context.getSharedPreferences("x" + UUID.randomUUID(), Context.MODE_PRIVATE)
        Highlights.init(p); HiddenItems.init(p); PageWatch.pages.clear()
    }

    @After fun tearDown() { FakeNet.reset(); Dispatchers.resetMain(); mains.shutdownNow() }

    private fun fill(p: Phone) = onMain {
        p.library.addFolder("Empty")
        p.library.importBookmarks(listOf(Bookmark("https://a.example/", "A", 5, "Work"), Bookmark("https://b.example/", "B", 6)))
        p.library.toggleReadingList("https://r.example/", "R")
        p.library.importHistory((1..40).map { HistoryEntry("https://h$it.example/", "H$it", now - it * 1000) })
        p.favorites.add("F", "f.example", 3); p.favorites.dismiss("d.example")
        p.settings.updateTextZoom(140); p.settings.updateOldTabsDays(21)
        p.board.groups += SharedTabs.Group("groupgroup1", "Trip", 2, false)
        p.board.tabs += MemoryTabs.Tab("https://g1.example/", "G1", g = "groupgroup1", shareId = "tabtabtab1")
        p.board.tabs += MemoryTabs.Tab("https://g2.example/", "G2", g = "groupgroup1", shareId = "tabtabtab2")
        p.board.tabs += MemoryTabs.Tab("https://pin.example/", "P", pin = true, shareId = "pinpinpin1")
        (1..12).forEach { p.board.tabs += MemoryTabs.Tab("https://t$it.example/", "T$it") }
    }

    private fun filled(): Phone = Phone().also { it.signIn(); fill(it); it.run() }

    // ------------------------------------------------------------------------------------ restoring

    @Test fun aWholePhoneComesBackOnAnother() {
        val a = filled(); a.backUp()
        assertEquals(1, server.backups.size)
        val b = Phone(); b.signIn()
        assertNotNull(b.backup.offer)
        val j = b.restore(server.backups.lastKey())
        assertEquals(JobPhase.DONE, j.phase); assertEquals(1f, j.fraction, 0f)
        assertEquals(setOf("https://a.example/", "https://b.example/"), b.library.bookmarks.map { it.url }.toSet())
        assertEquals("Work", b.library.bookmarks.first { it.url == "https://a.example/" }.folder)
        assertTrue("Empty" in b.library.folders())
        assertEquals(40, b.library.history.size); assertEquals(1, b.library.readingList.size)
        assertEquals(3, b.favorites.items.single().slot); assertTrue("d.example" in b.favorites.dismissed)
        assertEquals(140, b.settings.textZoom); assertEquals(21, b.settings.oldTabsDays)
        assertEquals(15, b.board.tabs.size); assertEquals(1, b.board.groups.size)
        assertFalse(b.journal().exists()); assertNull(b.backup.offer)
        // Nothing doubles on the account, and the other phone sees no change.
        a.run()
        assertEquals(1, server.live("ls.pin").size); assertEquals(1, server.live("ls.group").size)
        assertEquals(15, a.board.tabs.size); assertEquals(2, a.library.bookmarks.size)
    }

    @Test fun aDeletionFromBeforeTheRestoreDoesNotUndoItAndNewerThingsStay() {
        val a = filled(); a.backUp()
        onMain {
            a.library.toggleBookmark("https://a.example/", "A")                  // deleted everywhere, after the backup
            a.library.toggleBookmark("https://newer.example/", "Newer")
            a.board.tabs.removeAll { it.pin || it.g != null }; a.board.groups.clear()
            a.settings.updateTextZoom(90); a.settings.updateHttpsOnly(true)
        }
        a.run()
        assertTrue(server.live("ls.group").isEmpty())
        a.restore(server.backups.lastKey()); repeat(3) { a.run() }
        val b = Phone(); b.signIn(); b.run(); a.run()
        for (p in listOf(a, b)) {
            assertEquals(setOf("https://a.example/", "https://b.example/", "https://newer.example/"), p.library.bookmarks.map { it.url }.toSet())
            assertEquals(140, p.settings.textZoom); assertTrue(p.settings.httpsOnly)           // not in the backup: it stays as it is now
            assertEquals(1, p.board.tabs.count { it.pin }); assertEquals(2, p.board.tabs.count { it.g != null })
        }
    }

    @Test fun restoredWhileSignedOutThenSignedInNothingIsUndoneOrDoubled() {
        val a = filled()
        val file = BackupFile.write(a.content())
        onMain {
            a.library.toggleBookmark("https://a.example/", "A"); a.settings.updateTextZoom(90)
            a.board.tabs.removeAll { it.shareId == "tabtabtab1" || it.pin }
            a.board.tabs += MemoryTabs.Tab("https://g3.example/", "G3", g = "groupgroup1", shareId = "tabtabtab3")
        }
        a.run()
        val b = Phone()
        runBlocking { b.backup.putInPlace(BackupFile.read(file), true) }
        assertEquals(2, b.library.bookmarks.size)
        b.signIn(); repeat(2) { b.run() }; repeat(2) { a.run() }
        for (p in listOf(a, b)) {
            assertEquals(2, p.library.bookmarks.size); assertEquals(140, p.settings.textZoom); assertEquals(40, p.library.history.size)
            // The account's group and the backup's are one, with the tabs of both.
            assertEquals(setOf("https://g1.example/", "https://g2.example/", "https://g3.example/"), p.board.tabs.filter { it.g != null }.map { it.url }.toSet())
            assertEquals(1, p.board.groups.size); assertEquals(1, p.board.tabs.count { it.pin })
        }
        assertEquals("{}", b.prefs.getString("restore_pending", ""))
    }

    @Test fun restoringTwiceIsTheSameAsOnce() {
        val a = Phone(); fill(a)
        val c = BackupFile.read(BackupFile.write(a.content()))
        val b = Phone()
        repeat(2) { runBlocking { b.backup.putInPlace(c, it == 0) } }
        assertEquals(2, b.library.bookmarks.size); assertEquals(40, b.library.history.size); assertEquals(15, b.board.tabs.size)
        assertEquals(1, b.board.groups.size); assertEquals(1, b.favorites.items.size)
    }

    @Test fun whatYouAddDuringARestoreIsKept() {
        val a = Phone()
        onMain { a.library.importHistory((1..2900).map { HistoryEntry("https://h$it.example/", "", now - 10_000 - it) }) }
        val c = BackupFile.read(BackupFile.write(a.content()))
        val b = Phone()
        runBlocking {
            val busy = launch(Dispatchers.Default) {
                repeat(40) { n -> onMain { b.library.toggleBookmark("https://mine$n.example/", "m"); b.library.addHistory("https://visit$n.example/", "v$n") }; Thread.sleep(3) }
            }
            b.backup.putInPlace(c, true)
            busy.join()
        }
        assertEquals(40, b.library.bookmarks.size)
        assertEquals(40, b.library.history.count { "visit" in it.url }); assertEquals(2940, b.library.history.size)
    }

    @Test fun scriptsExtensionsHighlightsAndHiddenItemsComeBack() {
        val c = BackupFile.read(BackupFile.write(BackupContent(
            at = 1, scripts = listOf(BackupScript(script(on = false), JSONObject().put("a", 1))), extensions = listOf(extension()),
            highlights = listOf(Highlight("h1", "https://a.example", "some words", "", "", 2, "note", 4)),
            hidden = mapOf("a.example" to listOf("#ad-box")), watched = listOf("https://w.example/" to "W"),
        )))
        val b = Phone()
        val r = runBlocking { b.backup.putInPlace(c, true) }
        assertEquals(0, r.missed)
        val s = Extensions.scripts.single(); val e = Extensions.chrome.single()
        assertFalse(s.enabled); assertFalse(e.enabled); assertTrue(e.allowPrivate)
        assertEquals("note", Highlights.all.single().note); assertEquals(listOf("#ad-box"), HiddenItems.list("a.example")); assertEquals(1, PageWatch.pages.size)
        val (scripts, extensions) = Extensions.forBackup()
        assertEquals(1, scripts.single().values.getInt("a")); assertEquals("v", extensions.single().second.values.getString("k"))
        // Also on the disk, under names this app chose.
        val dir = Peek.field(Extensions, "dir") as File
        assertTrue(File(dir, s.id + ".script.json").exists()); assertTrue(File(dir, e.id + "/c.js").exists())
        listOf(s.id, e.id).forEach { File(dir, "$it.script.json").delete(); File(dir, "$it.values.json").delete(); File(dir, it).deleteRecursively() }
    }

    // ------------------------------------------------------------------------------------ when it goes wrong

    @Test fun failuresSayNothingChangedAndTryAgainWorks() {
        val a = filled(); a.backUp()
        val b = Phone(); b.signIn()
        server.backupFails = 500
        b.open(server.backups.lastKey())
        val f = b.backup.job.value!!
        assertEquals(JobPhase.FAILED, f.phase); assertFalse(f.changed); assertNull(b.backup.review)
        server.backupFails = null
        onMain { b.backup.tryAgain() }; wait { b.backup.review != null }
        onMain { b.backup.cancelReview() }
        val before = BackupFile.fingerprint(b.content())
        server.backups[999_999] = "{\"app\":\"LiquidTube\"}".toByteArray()
        b.open(999_999)
        assertEquals(BackupFile.Problem.FOREIGN.words, b.backup.job.value!!.problem)
        assertEquals(before, BackupFile.fingerprint(b.content()))
    }

    @Test fun cancelledBeforeItBeginsChangesNothing() {
        server.backups[5] = BackupFile.write(BackupContent(at = 5, bookmarks = listOf(Bookmark("https://a.example/", "A", 1))))
        val b = Phone(); b.signIn()
        b.open(5)
        val hold = CountDownLatch(1)
        FakeNet.route = { r -> if (r.url.path.endsWith("/sync")) hold.await(); server.handle(r) }
        onMain { b.backup.restore() }
        wait { b.backup.job.value?.stage == Stage.SYNC && b.sync.busy }
        assertTrue(b.backup.job.value!!.canCancel)
        onMain { b.backup.cancel() }
        hold.countDown(); wait { !b.sync.busy }; Thread.sleep(100)
        assertNull(b.backup.job.value); assertTrue(b.library.bookmarks.isEmpty()); assertFalse(b.journal().exists())
        assertEquals(JobPhase.DONE, b.restore(5).phase); assertEquals(1, b.library.bookmarks.size)
    }

    @Test fun killedHalfWayItIsFinishedOnTheNextStart() {
        val a = Phone(); fill(a)
        server.backups[5] = BackupFile.write(a.content())
        val b = Phone(); b.signIn()
        b.open(5)
        val reached = CompletableDeferred<Unit>()
        val never = CountDownLatch(1)
        b.board.beforeTab = { if (it == 7) { reached.complete(Unit); never.await() } }        // the process dies here
        onMain { b.backup.restore() }
        runBlocking { reached.await() }
        assertTrue(b.journal().exists()); assertFalse(b.backup.job.value!!.canCancel)
        // A new process: its own main thread, and only what was written down is left.
        val dead = mains
        mains = Executors.newSingleThreadExecutor { r -> Thread(r, "next-main") }
        Dispatchers.setMain(mains.asCoroutineDispatcher())
        BackupManager::class.java.getDeclaredField("current").apply { isAccessible = true }.set(null, null)
        val next = Phone(b.name)
        assertTrue(next.board.tabs.isEmpty())
        onMain { next.backup.resume() }
        wait { next.backup.job.value?.phase == JobPhase.DONE }
        assertEquals(15, next.board.tabs.size); assertEquals(2, next.library.bookmarks.size)
        assertEquals(40, next.library.history.size); assertEquals(140, next.settings.textZoom)
        assertFalse(next.journal().exists())
        next.run(); assertEquals(2, server.live("ls.bookmark").size)
        dead.shutdownNow(); never.countDown()
    }

    @Test fun aRestoreThatKeepsClosingTheAppIsLetGo() {
        val b = Phone()
        b.journal().parentFile!!.mkdirs()
        b.journal().writeBytes(BackupFile.write(BackupContent(at = 1, bookmarks = listOf(Bookmark("https://a.example/", "A", 1)))))
        File(b.journal().parentFile, "restoring.txt").writeText("3 true")
        onMain { b.backup.resume() }; wait { !b.journal().exists() }
        assertTrue(b.library.bookmarks.isEmpty()); assertNull(b.backup.job.value)
        b.journal().writeText("rubbish"); onMain { b.backup.resume() }; wait { !b.journal().exists() }
        assertNull(b.backup.job.value)
    }

    // ------------------------------------------------------------------------------------ by itself

    @Test fun aNewPhoneAddsNoBackupUntilAnswered() {
        val a = filled(); a.backUp()
        val b = Phone(); b.signIn()
        onMain { b.library.toggleBookmark("https://x.example/", "X") }; b.run()
        b.due(now + 2 * 3600_000L); assertEquals(1, server.backups.size); assertTrue(b.backup.waiting)
        onMain { b.backup.dismissOffer() }                                    // closed without an answer
        b.due(now + 4 * 3600_000L); assertEquals(1, server.backups.size); assertTrue(b.backup.waiting)
        b.ctx.getSharedPreferences("backup", 0).edit().remove("tried").commit()
        onMain { b.backup.keepThisPhone() }; wait { server.backups.size == 2 && !b.backup.quiet }
        assertFalse(b.backup.waiting)
        // Signing in again on the same install asks nothing more.
        runBlocking { b.sync.signOut() }; b.signIn(); assertNull(b.backup.offer)
    }

    @Test fun nothingNewMeansNoNewBackupAndAnEmptyPhoneNever() {
        val a = Phone(); a.signIn()
        val h = 3600_000L
        a.due(now + 1); assertEquals(0, server.backups.size)                         // nothing in it
        fill(a); a.run()
        a.due(now + 2 * h); assertEquals(1, server.backups.size); assertFalse(a.backup.failed)
        a.due(now + 30 * h); assertEquals(1, server.backups.size)                    // unchanged
        onMain { a.library.toggleBookmark("https://y.example/", "Y") }
        a.due(now + 40 * h); assertEquals(1, server.backups.size)                    // looked at less than a day ago
        a.due(now + 60 * h); assertEquals(2, server.backups.size)
        onMain { a.backup.updateAutomatic(false); a.library.toggleBookmark("https://z.example/", "Z") }
        a.due(now + 99 * h); assertEquals(2, server.backups.size)
    }

    @Test fun signedInBeforeBackupsExistedIsNotANewPhone() {
        val a = Phone()
        assertNull(runBlocking { a.sync.signIn("alice", "password1", false) }); a.run()
        server.backups[5] = BackupFile.write(BackupContent(at = 5))
        a.ctx.getSharedPreferences("backup", 0).edit().clear().commit()
        val again = Phone(a.name)           // the same phone after the update
        runBlocking { withContext(Dispatchers.Main) { again.backup.signedIn() } }
        assertNull(again.backup.offer); assertFalse(again.backup.waiting)
    }

    @Test fun extraProfilesAreLeftAlone() {
        val a = Phone(extraProfile = true); a.signIn()
        a.due(now + 1); onMain { a.backup.resume() }
        assertTrue(FakeNet.log.none { "backup" in it.url.path })
    }

    // ------------------------------------------------------------------------------------ sync off the main thread

    @Test fun historyClearedHereWhileSyncingStaysOnTheAccount() {
        val a = Phone(); a.signIn()
        onMain { a.library.importHistory((1..50).map { HistoryEntry("https://h$it.example/", "", now - it) }) }
        val reached = CountDownLatch(1); val go = CountDownLatch(1)
        FakeNet.route = { r -> if (r.url.path.endsWith("/sync") && "ls.history" in r.body) { reached.countDown(); go.await() }; server.handle(r) }
        val t = Thread { a.run() }.apply { start() }
        reached.await()
        onMain { a.sync.keepOnAccount(a.library.history.toList()); a.library.clearHistory() }       // "This Phone", mid-upload
        go.countDown(); t.join()
        FakeNet.route = { server.handle(it) }
        repeat(2) { a.run() }
        assertEquals(50, server.live("ls.history").size); assertTrue(a.library.history.isEmpty())
    }

    @Test fun theFirstSyncIsShownAndLaterOnesAreQuiet() {
        filled()
        val b = Phone()
        assertNull(runBlocking { b.sync.signIn("alice", "password1", false) })
        b.run()
        assertEquals(JobPhase.DONE, b.sync.firstSync.value!!.phase); assertEquals(JobKind.FIRST_SYNC, b.sync.firstSync.value!!.kind)
        b.sync.firstSyncSeen()
        onMain { b.library.toggleBookmark("https://q.example/", "Q") }; b.run()
        assertNull(b.sync.firstSync.value)
    }

    // ------------------------------------------------------------------------------------ passwords

    @Test fun theRecoveryCodeBringsPasswordsToANewPhone() {
        val a = Phone(); a.signIn()
        assertNull(runBlocking { a.sync.enableVault() })
        onMain { PasswordStore.save(a.ctx, "site.example", "https://site.example/", "me", "pw-1") }; a.run()
        val first = runBlocking { a.sync.createRecovery() }.code!!
        val second = runBlocking { a.sync.createRecovery() }.code!!
        assertTrue(a.sync.recoveryExists); assertFalse(server.rows.values.any { second in it.value.toString() })
        // The phone is gone; another one has only the account and the code.
        onMain { PasswordStore.logins.clear() }
        val b = Phone(); b.signIn()
        assertTrue(b.sync.vaultExists); assertTrue(b.sync.recoveryExists); assertFalse(b.sync.vaultOn)
        fun use(code: String) = runBlocking { b.sync.useRecovery(code) }
        assertTrue("24" in use("nope")!!)
        assertTrue("newest" in use(first)!!)                        // the old one stopped working
        assertTrue("doesn't open" in use(VaultCrypto.newRecoveryCode())!!)
        assertFalse(b.sync.vaultOn)
        assertNull(use(VaultCrypto.pretty(second).lowercase()))
        assertTrue(b.sync.vaultOn); assertEquals("pw-1", PasswordStore.logins.single().password)
        assertEquals(1, server.live("ls.password").size)
    }

    @Test fun withoutACodeOrAConnectionItSaysSo() {
        val a = Phone(); a.signIn()
        assertTrue("no synced passwords" in runBlocking { a.sync.useRecovery(VaultCrypto.newRecoveryCode()) }!!)
        runBlocking { a.sync.enableVault() }
        val b = Phone(); b.signIn()
        assertTrue("No recovery code was made" in runBlocking { b.sync.useRecovery(VaultCrypto.newRecoveryCode()) }!!)
        FakeNet.route = { null }
        val r = runBlocking { a.sync.createRecovery() }
        assertNull(r.code); assertNotNull(r.problem); assertFalse(a.sync.recoveryExists)
        FakeNet.route = { server.handle(it) }; a.run()
        assertNull(server.row("ls.pair", "recovery"))                // a code nobody saw is never put on the account later
    }

    @Test fun aSavedPasswordGoesUpByItselfAlsoWhenASyncIsRunning() {
        val a = Phone(); a.signIn(); runBlocking { a.sync.enableVault() }
        val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        val controller = SyncController(a.ctx, a.sync, scope)
        scope.launch { controller.followPasswords() }; Thread.sleep(50)
        val hold = CountDownLatch(1); val busy = CountDownLatch(1)
        FakeNet.route = { r -> if (r.url.path.endsWith("/sync") && hold.count > 0) { busy.countDown(); hold.await() }; server.handle(r) }
        val other = Thread { a.run() }.apply { start() }; busy.await()
        val calls = server.posted.size
        onMain { PasswordStore.importCsv(a.ctx, "url,username,password\nhttps://a.example/,u,1\nhttps://b.example/,u,2\nhttps://c.example/,u,3") }
        Thread.sleep(1_800); hold.countDown(); other.join()
        wait { server.live("ls.password").size == 3 }
        assertTrue(server.posted.size - calls <= 6)                  // the whole import in one sync, not one per login
        onMain { PasswordStore.delete(a.ctx, PasswordStore.logins.first { it.host == "a.example" }.id) }
        wait { server.live("ls.password").size == 2 }
        // In an extra profile nothing is sent.
        val p = Profiles.add(a.ctx, "Work"); Profiles.choose(a.ctx, p.id)
        onMain { PasswordStore.save(a.ctx, "d.example", "https://d.example/", "u", "4") }; Thread.sleep(2_000)
        assertEquals(2, server.live("ls.password").size)
        scope.cancel()
    }
}

/** The real tab model giving and taking back a backup's tabs. */
@RunWith(RobolectricTestRunner::class)
class BackupTabsTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private var saved: List<SavedTab> = emptyList()
    private fun model() = BrowserModel(app, onPersist = { t, _ -> saved = t })
    private fun BrowserModel.take(b: BackupTabs) = runBlocking { forBackup.restore(b, forBackup.nothingElseOpen(b)) {} }
    private val backup = BackupTabs(
        listOf(
            SavedTab("https://1.example/", "1"), SavedTab("https://2.example/", "2", 1L, shareId = "sharetab2222"), SavedTab("https://3.example/", "3", 1L, shareId = "sharetab3333"),
            SavedTab("https://4.example/", "4", pinned = true, shareId = "sharetab4444"), SavedTab("https://5.example/", "5"), SavedTab("https://5.example/", "5 again"),
        ),
        listOf(SavedGroup(1L, "Trip", 3, true, "sharegroup11")), selected = 4, older = listOf(SavedTab("https://old.example/", "Old")),
    )

    @Test fun onANewPhoneTheOrderTheGroupsAndTheTabInFrontComeBackUnloaded() {
        val m = model()
        assertEquals(6, m.take(backup))
        assertEquals(backup.tabs.map { it.url }, m.tabs.map { it.url })
        assertEquals("https://5.example/", m.current!!.url); assertNull(m.current!!.pendingUrl)
        assertTrue(m.tabs.filter { it !== m.current }.all { it.pendingUrl != null && !it.live })           // not loaded, no web view yet
        val g = m.groups.single()
        assertEquals("Trip", g.name); assertTrue(g.pinned); assertEquals(2, m.tabsInGroup(g.id).size)
        assertTrue(m.tabs[3].pinned); assertEquals(1, m.older.size); assertEquals(6, saved.size)
        assertEquals(0, m.take(backup)); assertEquals(6, m.tabs.size); assertEquals(1, m.groups.size); assertEquals(1, m.older.size)
    }

    @Test fun openTabsStayAndAreNotDoubled() {
        val m = model()
        val mine = m.newTab(url = "https://mine.example/"); val one = m.newTab(url = "https://1.example/")
        val two = m.newTab(url = "https://2.example/"); val secret = m.newTab(url = "https://5.example/", incognito = true)
        m.selectTab(mine)
        assertEquals(4, m.take(backup))            // 1 and 2 were open; the private 5 isn't one of yours to count
        assertTrue(listOf(mine, one, two, secret).all { it in m.tabs }); assertTrue(m.current === mine)
        assertEquals(m.groups.single().id, two.groupId); assertEquals(1, m.tabs.count { it.url == "https://1.example/" })
    }

    @Test fun aGroupThatIsSharedAlreadyIsTheSameOne() {
        val m = model()
        m.sharing.putGroup(SharedTabs.Group("sharegroup11", "Trip (renamed)", 1, false))
        m.sharing.add("https://2.example/changed", "2").let { it.shareId = "sharetab2222"; m.sharing.put(it, "sharegroup11") }
        m.take(backup)
        assertEquals(1, m.groups.size); assertEquals("Trip (renamed)", m.groups.single().name)
        assertEquals(setOf("https://2.example/changed", "https://3.example/"), m.tabsInGroup(m.groups.single().id).map { it.url }.toSet())
    }

    @Test fun privateTabsAreNeverInABackup() {
        val m = model()
        m.newTab(url = "https://open.example/"); m.newTab(url = "https://secret.example/", incognito = true)
        val s = m.forBackup.snapshot()
        assertEquals(listOf("https://open.example/"), s.tabs.map { it.url }); assertEquals(0, s.selected)
        assertFalse("secret" in String(BackupFile.write(BackupContent(tabs = s))))
    }
}
