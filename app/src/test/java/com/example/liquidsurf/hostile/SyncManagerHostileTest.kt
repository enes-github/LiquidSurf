package com.example.liquidsurf.hostile

import android.content.Context
import android.content.SharedPreferences
import com.example.liquidsurf.data.AppSettings
import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.FavoritesStore
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.Library
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.data.SavedLogin
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.data.SharedTabs
import com.example.liquidsurf.data.SyncManager
import com.example.liquidsurf.data.SyncRules
import com.example.liquidsurf.data.VaultCrypto
import com.example.liquidsurf.data.VaultLogins
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
import java.util.concurrent.Executors

/** An empty tab board: sync needs one before it runs. */
class EmptyBoard : SharedTabs.Board {
    override val tabs: List<SharedTabs.Tab> = emptyList()
    override val groups: List<SharedTabs.Group> = emptyList()
    override fun newId() = UUID.randomUUID().toString()
    override fun add(url: String, title: String) = error("not used")
    override fun move(tab: SharedTabs.Tab, url: String, title: String) = tab
    override fun close(tab: SharedTabs.Tab) = Unit
    override fun pin(tab: SharedTabs.Tab, pinned: Boolean) = Unit
    override fun put(tab: SharedTabs.Tab, group: String?) = Unit
    override fun putGroup(group: SharedTabs.Group) = Unit
    override fun removeGroup(id: String) = Unit
}

/**
 * The whole sync loop against an account server held in memory: what goes up, what comes down, deletes,
 * the history floor, sent pages, the Continue card, and password vault pairing between two "phones".
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SyncManagerHostileTest {
    private val mainThread = Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
    private lateinit var server: FakeAccountServer
    private lateinit var context: Context

    /** One phone: its own preferences, history database and sync state file. */
    inner class Phone(val name: String = "p" + UUID.randomUUID().toString().take(8)) {
        val ctx = PhoneContext(context, name)
        val prefs: SharedPreferences = ctx.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
        val library = Library(ctx, prefs, "$name.db")
        val favorites = FavoritesStore(prefs)
        val settings = AppSettings(prefs)
        val sync: SyncManager = onMain { SyncManager(ctx, library, favorites, settings, prefs) }.also { it.board = EmptyBoard() }

        fun signIn() = assertNull(runBlocking { sync.signIn("alice", "password1", create = false) })
        fun run() = runBlocking { sync.run() }
    }

    private fun <T> onMain(block: () -> T): T = mainThread.submit<T> { block() }.get()

    @Before fun setUp() {
        Dispatchers.setMain(mainThread.asCoroutineDispatcher())
        FakeAndroidKeyStore.install()
        FakeNet.install()
        context = RuntimeEnvironment.getApplication()
        server = FakeAccountServer()
        FakeNet.route = { server.handle(it) }
        // The password store is one object for the whole process: start each test empty.
        PasswordStore.logins.clear(); Peek.setField(PasswordStore, "loaded", false)
    }

    @After fun tearDown() {
        FakeNet.reset()
        Dispatchers.resetMain()
        mainThread.shutdownNow()
    }

    @Test fun signInWorksAndWrongLoginIsWords() {
        val p = Phone()
        p.signIn()
        assertTrue(p.sync.signedIn); assertEquals("alice", p.sync.account)
        FakeNet.route = { FakeNet.Response(401, JSONObject().put("error", "wrong_login")) }
        assertEquals("Wrong username or password", runBlocking { p.sync.signIn("alice", "x", false) })
        FakeNet.route = { FakeNet.Response(429, JSONObject()) }
        assertEquals("Too many tries. Wait a minute.", runBlocking { p.sync.signIn("alice", "x", false) })
        FakeNet.route = { null }
        assertEquals("No connection", runBlocking { p.sync.signIn("alice", "x", false) })
        FakeNet.route = { FakeNet.Response(400, JSONObject().put("error", "bad_password")) }
        assertEquals("At least 8 characters", runBlocking { p.sync.signIn("alice", "x", true) })
        FakeNet.route = { FakeNet.Response(409, JSONObject().put("error", "taken")) }
        assertEquals("That username is taken", runBlocking { p.sync.signIn("alice", "x", true) })
        FakeNet.route = { FakeNet.Response(400, "not json") }
        assertEquals("Something went wrong. Try again.", runBlocking { p.sync.signIn("alice", "x", true) })
    }

    @Test fun runWithoutBoardOrTokenDoesNothing() {
        val p = Phone()
        p.sync.board = null
        p.run()
        assertTrue(FakeNet.log.isEmpty())
        p.sync.board = EmptyBoard()
        p.run()
        assertTrue(FakeNet.log.isEmpty())
    }

    @Test fun bookmarksHistoryFavouritesAndSettingsGoUp() {
        val p = Phone()
        p.signIn()
        onMain {
            p.library.toggleBookmark("https://a.com", "A")
            p.library.addHistory("https://h.com", "H")
            p.favorites.add("F", "f.com")
            p.settings.updateTextZoom(140)
        }
        p.run()
        assertEquals("Up to date", p.sync.status)
        assertEquals(1, server.live("ls.bookmark").size)
        assertEquals(1, server.live("ls.history").size)
        assertEquals(1, server.live("ls.favorite").size)
        assertNotNull(server.row("ls.setting", "textZoom"))
        assertNotNull(server.row("ls.tab", Peek.field(p.sync, "deviceId") as String))
    }

    @Test fun secondPhoneReceivesEverything() {
        val a = Phone(); a.signIn()
        onMain { a.library.toggleBookmark("https://a.com", "A"); a.favorites.add("F", "f.com", 3); a.settings.updateTextZoom(140) }
        a.run()
        val b = Phone(); b.signIn()
        b.run()
        assertEquals(listOf("https://a.com"), b.library.bookmarks.map { it.url })
        assertEquals(3, b.favorites.items.single().slot)
        assertEquals(140, b.settings.textZoom)
    }

    @Test fun firstContactLetsTheServerWin() {
        val a = Phone(); a.signIn()
        onMain { a.settings.updateTextZoom(140) }
        a.run()
        val b = Phone()
        onMain { b.settings.updateTextZoom(90) }     // a fresh install's own value
        b.signIn(); b.run()
        assertEquals(140, b.settings.textZoom)
    }

    @Test fun deleteOnOnePhoneDeletesOnTheOther() {
        val a = Phone(); a.signIn()
        val b = Phone(); b.signIn()
        onMain { a.library.toggleBookmark("https://a.com", "A") }
        a.run(); b.run()
        assertEquals(1, b.library.bookmarks.size)
        onMain { a.library.toggleBookmark("https://a.com", "A") }
        a.run(); b.run()
        assertTrue(b.library.bookmarks.isEmpty())
        assertTrue(server.row("ls.bookmark", SyncRules.hash("https://a.com"))!!.deleted)
    }

    @Test fun localEditBeatsAConcurrentRemoteEdit() {
        val a = Phone(); a.signIn()
        val b = Phone(); b.signIn()
        onMain { a.settings.updateTextZoom(110) }
        a.run(); b.run()
        onMain { a.settings.updateTextZoom(120) }
        onMain { b.settings.updateTextZoom(130) }
        a.run(); b.run(); a.run()
        assertEquals(130, b.settings.textZoom)
        assertEquals(130, a.settings.textZoom)
    }

    @Test fun historyThatFellOffTheEndIsNotDeletedFromTheAccount() {
        val a = Phone(); a.signIn()
        onMain { a.library.importHistory((0 until 3000).map { HistoryEntry("https://s$it.com", "", 1000L + it) }) }
        a.run()
        assertEquals(3000, server.live("ls.history").size)
        onMain { a.library.addHistory("https://newest.com", "") }    // pushes the oldest out
        a.run()
        assertEquals(3001, server.live("ls.history").size)
    }

    @Test fun keepOnAccountClearsHereOnly() {
        val a = Phone(); a.signIn()
        onMain { a.library.importHistory(listOf(HistoryEntry("https://x.com", "", 5))) }
        a.run()
        onMain {
            a.sync.keepOnAccount(a.library.history.toList())
            a.library.clearHistory()
        }
        a.run()
        assertEquals(1, server.live("ls.history").size)
    }

    @Test fun clearedHistoryIsDeletedFromTheAccountWithoutKeepOnAccount() {
        val a = Phone(); a.signIn()
        onMain { a.library.importHistory(listOf(HistoryEntry("https://x.com", "", 5))) }
        a.run()
        onMain { a.library.clearHistory() }
        a.run()
        assertEquals(0, server.live("ls.history").size)
    }

    @Test fun sentPagesArriveOnlyAtTheirAddressAndOnlyOnce() {
        val a = Phone(); a.signIn()
        val b = Phone(); b.signIn()
        val c = Phone(); c.signIn()
        val bId = Peek.field(b.sync, "deviceId") as String
        a.sync.queueSend("https://page.com", "Page", bId)
        a.run(); b.run(); c.run()
        assertEquals(listOf("https://page.com"), b.sync.received.map { it.url })
        assertTrue(c.sync.received.isEmpty())
        assertTrue(a.sync.received.isEmpty())
        onMain { b.sync.dismiss(b.sync.received[0]) }
        File(b.ctx.filesDir, "yilan_sync.json").delete()        // read everything again
        b.run()
        assertTrue(b.sync.received.isEmpty())
    }

    @Test fun oldSentPagesAreIgnored() {
        val b = Phone(); b.signIn()
        server.put("ls.send", "old", JSONObject().put("id", "old").put("from", "x").put("url", "https://o.com").put("time", System.currentTimeMillis() - 8L * 86_400_000))
        b.run()
        assertTrue(b.sync.received.isEmpty())
    }

    @Test fun bug_sentPageWithAScriptAddressIsDropped() {
        val b = Phone(); b.signIn()
        server.put("ls.send", "evil", JSONObject().put("id", "evil").put("from", "x").put("url", "javascript:alert(document.cookie)").put("time", System.currentTimeMillis()))
        b.run()
        assertTrue(b.sync.received.none { !it.url.startsWith("http") })
    }

    @Test fun otherDevicesTabsAndTheContinueCard() {
        val a = Phone(); a.signIn()
        val b = Phone(); b.signIn()
        a.sync.localTabs = listOf(SavedTab("https://one.com", "One"), SavedTab("https://pinned.com", "P", pinned = true))
        a.sync.localPage = SavedTab("https://one.com", "One")
        a.run(); b.run()
        val dev = b.sync.devices.single()
        assertEquals(listOf("https://one.com"), dev.tabs.map { it.url })     // pinned tabs are shared separately
        val c = b.sync.continuation()!!
        assertEquals("https://one.com", c.page.url)
        b.sync.localTabs = listOf(SavedTab("https://one.com", ""))
        assertNull(b.sync.continuation())                                   // already open here
        b.sync.localTabs = emptyList()
        b.sync.hideContinuation(c)
        assertNull(b.sync.continuation())
    }

    @Test fun continueCardIgnoresNonWebPages() {
        val b = Phone(); b.signIn()
        server.put("ls.tab", "other", JSONObject().put("name", "X").put("time", System.currentTimeMillis()).put("tabs", org.json.JSONArray())
            .put("now", JSONObject().put("u", "javascript:alert(1)").put("t", "t").put("d", System.currentTimeMillis())))
        b.run()
        assertNull(b.sync.continuation())
    }

    @Test fun bug_continueCardNeedsARealWebScheme() {
        val b = Phone(); b.signIn()
        server.put("ls.tab", "other", JSONObject().put("name", "X").put("time", System.currentTimeMillis()).put("tabs", org.json.JSONArray())
            .put("now", JSONObject().put("u", "httpfoo:evil").put("t", "t").put("d", System.currentTimeMillis())))
        b.run()
        assertNull(b.sync.continuation())
    }

    @Test fun bug_otherDeviceTabsWithScriptAddressesAreDropped() {
        val b = Phone(); b.signIn()
        server.put("ls.tab", "other", JSONObject().put("name", "X").put("time", System.currentTimeMillis())
            .put("tabs", org.json.JSONArray().put(JSONObject().put("u", "javascript:alert(1)").put("t", "x"))))
        b.run()
        assertTrue(b.sync.devices.flatMap { it.tabs }.none { !it.url.startsWith("http") })
    }

    @Test fun continueCardFromTheFutureClock() {
        // Another phone's clock a week ahead: its page time is in the future here.
        val b = Phone(); b.signIn()
        val future = System.currentTimeMillis() + 7L * 86_400_000
        server.put("ls.tab", "other", JSONObject().put("name", "X").put("time", future).put("tabs", org.json.JSONArray())
            .put("now", JSONObject().put("u", "https://f.com").put("t", "t").put("d", future)))
        b.run()
        val c = b.sync.continuation()
        // Hiding it must work even though its time is ahead of ours.
        if (c != null) { b.sync.hideContinuation(c); assertNull(b.sync.continuation()) }
    }

    @Test fun staleDevicesAreHidden() {
        val b = Phone(); b.signIn()
        server.put("ls.tab", "old", JSONObject().put("name", "Old").put("time", System.currentTimeMillis() - 31L * 86_400_000).put("tabs", org.json.JSONArray()))
        b.run()
        assertTrue(b.sync.devices.isEmpty())
    }

    @Test fun unauthorizedSignsOut() {
        val a = Phone(); a.signIn()
        server.token = "rotated"
        a.run()
        assertFalse(a.sync.signedIn)
        assertEquals("Sign in again to keep syncing", a.sync.status)
    }

    @Test fun serverErrorKeepsYouSignedIn() {
        val a = Phone(); a.signIn()
        server.failSyncWith = 500
        a.run()
        assertTrue(a.sync.signedIn); assertEquals("Sync failed", a.sync.status)
        assertFalse(a.sync.busy)
    }

    @Test fun pagingWithHasMore() {
        server = FakeAccountServer(page = 7)
        FakeNet.route = { server.handle(it) }
        val a = Phone(); a.signIn()
        onMain { (0 until 30).forEach { a.library.toggleBookmark("https://s$it.com", "") } }
        a.run()
        val b = Phone(); b.signIn(); b.run()
        assertEquals(30, b.library.bookmarks.size)
    }

    @Test fun largeUploadIsSplitIntoPieces() {
        val a = Phone(); a.signIn()
        onMain { a.library.importHistory((0 until 1000).map { HistoryEntry("https://s$it.com", "", 1L + it) }) }
        a.run()
        assertTrue(server.posted.count { it.getJSONArray("changes").length() > 0 } >= 3)
        assertTrue(server.posted.all { it.getJSONArray("changes").length() <= 400 })
    }

    @Test fun bug_malformedRecordFromTheServerDoesNotWedgeSync() {
        val a = Phone(); a.signIn()
        server.put("ls.bookmark", "bad", JSONObject().put("no", "url"))
        a.run()
        // If the bad record throws, the cursor never moves past it and every later sync fails the same way.
        a.run()
        assertEquals("Up to date", a.sync.status)
    }

    @Test fun signingInToAnotherAccountStartsOver() {
        val a = Phone(); a.signIn()
        onMain { a.library.toggleBookmark("https://a.com", "A") }
        a.run()
        server.username = "bob"
        a.signIn()
        assertEquals("bob", a.sync.account)
        assertFalse(File(a.ctx.filesDir, "yilan_sync.json").exists())
    }

    @Test fun signOutForgetsTheVaultAndOutbox() {
        val a = Phone(); a.signIn()
        a.sync.queueSend("https://x.com", "x", "")
        runBlocking { a.sync.signOut() }
        assertFalse(a.sync.signedIn)
        assertNull(a.prefs.getString("sync_outbox", null))
        assertTrue(server.rows.isEmpty() || server.live("ls.send").isEmpty())
    }

    // ----------------------------------------------------------- password vault

    private fun Phone.saveLogin(host: String, user: String, pass: String) = onMain {
        PasswordStore.save(ctx, host, "https://$host/", user, pass)
    }

    @Test fun vaultCannotStartSignedOutOrTwice() {
        val a = Phone()
        assertEquals("Sign in to your YılanSoft account first", runBlocking { a.sync.enableVault() })
        a.signIn()
        assertNull(runBlocking { a.sync.enableVault() })
        assertTrue(a.sync.vaultOn)
        assertEquals("Your account already has synced passwords: connect this device instead", runBlocking { a.sync.enableVault() })
    }

    @Test fun vaultSendsSealedPasswordsOnly() {
        val a = Phone(); a.signIn()
        a.saveLogin("bank.com", "bob", "TopSecret#1")
        runBlocking { a.sync.enableVault() }
        val rows = server.live("ls.password")
        assertEquals(1, rows.size)
        val text = rows[0].value.toString()
        assertFalse(text.contains("TopSecret")); assertFalse(text.contains("bank.com")); assertFalse(text.contains("bob"))
        assertNotNull(server.row("ls.pair", "vault"))
    }

    @Test fun vaultMarkerChecksTheKeyKeptHere() {
        val a = Phone(); a.signIn()
        runBlocking { a.sync.enableVault() }
        val vaultKey = SecretBoxPeek.get(a.ctx, "vault")!!
        assertEquals(32, vaultKey.size)
        assertEquals(VaultCrypto.check(vaultKey), (server.row("ls.pair", "vault")!!.value as JSONObject).getString("check"))
    }

    @Test fun bug_keyFromAPairingIsCheckedAgainstTheAccountsVault() {
        // A device answering with a stale or different vault key: the new phone takes it without comparing it to the
        // "check" the account's vault marker holds, and then cannot read (and may overwrite) the account's passwords.
        val a = Phone(); a.signIn()
        val accountKey = VaultCrypto.newKey()
        server.put("ls.pair", "vault", JSONObject().put("id", "v").put("check", VaultCrypto.check(accountKey)))
        runBlocking { a.sync.startConnect() }
        val p = a.sync.pairing!!
        val wrongKey = VaultCrypto.newKey()
        server.put("ls.pair", "rep-" + VaultCrypto.pairId(p.code), VaultLogins.json(VaultCrypto.makeReply(p.code, p.request, wrongKey)!!))
        a.run()
        // The key doesn't match the account's vault: not taken, and the user is told what to do.
        assertNull(SecretBoxPeek.get(a.ctx, "vault"))
        assertFalse(a.sync.vaultOn)
        assertTrue(a.sync.pairingRefused)
        assertTrue(a.sync.status.contains("old password key"))
        // The right key is then taken.
        server.put("ls.pair", "rep-" + VaultCrypto.pairId(p.code), VaultLogins.json(VaultCrypto.makeReply(p.code, p.request, accountKey)!!))
        a.run()
        assertTrue(a.sync.vaultOn)
    }

    @Test fun approveWithAWrongCodeIsRefusedInWords() {
        val a = Phone(); a.signIn()
        assertEquals("Turn on password sync on this device first", runBlocking { a.sync.approve("7K3QX9M2VBD5N8RT") })
        runBlocking { a.sync.enableVault() }
        assertEquals("That code isn't right: it has 16 letters and numbers", runBlocking { a.sync.approve("1234") })
        assertEquals("No device is waiting with that code. Check it and try again", runBlocking { a.sync.approve("7K3QX9M2VBD5N8RT") })
    }

    @Test fun approveAnsweresAGenuineRequestAndRefusesAForgedOne() {
        val a = Phone(); a.signIn()
        runBlocking { a.sync.enableVault() }
        val code = "7K3QX9M2VBD5N8RT"
        // A forged request: made with a different secret but the same pairing id.
        val (forged, _) = VaultCrypto.makeRequest("7K3QAAAAAAAAAAAA", "Evil")
        server.put("ls.pair", "req-7K3Q", VaultLogins.json(forged))
        assertEquals("That code doesn't match the one on the other device", runBlocking { a.sync.approve(code) })
        assertNull(server.row("ls.pair", "rep-7K3Q"))
        val (genuine, private) = VaultCrypto.makeRequest(code, "B")
        server.put("ls.pair", "req-7K3Q", VaultLogins.json(genuine))
        // The forged request was already read into memory; the genuine one replaces it on the next pull.
        val answer = runBlocking { a.sync.approve(code) }
        assertNull(answer)
        val reply = VaultLogins.reply(server.row("ls.pair", "rep-7K3Q")!!.value as JSONObject)
        assertNotNull(VaultCrypto.openReply(code, genuine, private, reply))
    }

    @Test fun joinWithCodeQueuesARequest() {
        val a = Phone(); a.signIn()
        assertEquals("That code isn't right: it has 16 letters and numbers", runBlocking { a.sync.joinWithCode("nope") })
        assertNull(runBlocking { a.sync.joinWithCode("liquidsurf-pair:7K3Q-X9M2-VBD5-N8RT") })
        assertNotNull(a.sync.pairing)
        val req = VaultLogins.request(server.row("ls.pair", "req-7K3Q")!!.value as JSONObject)
        assertTrue(VaultCrypto.requestIsGenuine("7K3QX9M2VBD5N8RT", req))
        onMain { a.sync.cancelConnect() }
        assertNull(a.sync.pairing)
        a.run()
        assertTrue(server.row("ls.pair", "req-7K3Q")!!.deleted)
    }

    @Test fun answerToOurRequestUnlocksTheVaultAndReReads() {
        val a = Phone(); a.signIn()
        val vaultKey = VaultCrypto.newKey()
        // Another device already put a sealed password on the account.
        val sealed = VaultLogins.seal(vaultKey, VaultLogins.plain(SavedLogin("x", "bank.com", "https://bank.com/", "bank.com", "bob", "S3cret!", "", 10, 0)))
        server.put("ls.password", VaultCrypto.recordKey(vaultKey, "bank.com", "bob"), sealed)
        server.put("ls.pair", "vault", JSONObject().put("id", "v"))
        a.run()
        assertTrue(a.sync.vaultExists)
        assertTrue(PasswordStore.logins.isEmpty())          // no key yet: nothing readable, nothing deleted
        assertNull(runBlocking { a.sync.startConnect() })
        val p = a.sync.pairing!!
        val reply = VaultCrypto.makeReply(p.code, p.request, vaultKey)!!
        server.put("ls.pair", "rep-" + VaultCrypto.pairId(p.code), VaultLogins.json(reply))
        a.run()          // takes the key
        a.run()          // reads everything again with it
        assertTrue(a.sync.vaultOn)
        assertNull(a.sync.pairing)
        assertEquals("S3cret!", PasswordStore.logins.single().password)
    }

    @Test fun aForgedReplyDoesNotInstallAnAttackerKey() {
        val a = Phone(); a.signIn()
        assertNull(runBlocking { a.sync.startConnect() })
        val p = a.sync.pairing!!
        // The server (or anyone) answers without knowing the code.
        val fakeCode = VaultCrypto.pairId(p.code) + "ZZZZZZZZZZZZ"
        val (r, _) = VaultCrypto.makeRequest(fakeCode, "x")
        val forged = VaultCrypto.makeReply(fakeCode, r, VaultCrypto.newKey())!!
        server.put("ls.pair", "rep-" + VaultCrypto.pairId(p.code), VaultLogins.json(forged))
        a.run()
        assertFalse(a.sync.vaultOn)
        assertNotNull(a.sync.pairing)
    }

    @Test fun withoutTheKeyPasswordsAreNeverReadAsDeleted() {
        val a = Phone(); a.signIn()
        a.saveLogin("bank.com", "bob", "pw-1234567")
        runBlocking { a.sync.enableVault() }
        assertEquals(1, server.live("ls.password").size)
        onMain { a.sync.disableVault() }
        onMain { PasswordStore.deleteAll(a.ctx) }
        a.run()
        assertEquals(1, server.live("ls.password").size)
    }

    @Test fun passwordDeletedHereIsDeletedOnTheAccount() {
        val a = Phone(); a.signIn()
        a.saveLogin("bank.com", "bob", "pw-1234567")
        runBlocking { a.sync.enableVault() }
        onMain { PasswordStore.deleteAll(a.ctx) }
        a.run()
        assertEquals(0, server.live("ls.password").size)
    }

    @Test fun passwordFromTheAccountSealedWithAnotherVaultIsIgnored() {
        val a = Phone(); a.signIn()
        runBlocking { a.sync.enableVault() }
        val other = VaultCrypto.newKey()
        server.put("ls.password", "k", VaultLogins.seal(other, VaultLogins.plain(SavedLogin("x", "evil.com", "", "", "u", "p"))))
        a.run()
        assertTrue(PasswordStore.logins.none { it.host == "evil.com" })
    }

    @Test fun inviteAnswersTheMatchingRequestByItself() {
        val a = Phone(); a.signIn()
        runBlocking { a.sync.enableVault() }
        assertNull(runBlocking { a.sync.startInvite() })
        val code = a.sync.invite!!.code
        val (req, private) = VaultCrypto.makeRequest(code, "New phone")
        server.put("ls.pair", "req-" + VaultCrypto.pairId(code), VaultLogins.json(req))
        a.run()
        assertTrue(a.sync.inviteDone); assertNull(a.sync.invite)
        a.run()
        val reply = VaultLogins.reply(server.row("ls.pair", "rep-" + VaultCrypto.pairId(code))!!.value as JSONObject)
        assertNotNull(VaultCrypto.openReply(code, req, private, reply))
    }

    @Test fun inviteIgnoresARequestMadeWithoutTheCode() {
        val a = Phone(); a.signIn()
        runBlocking { a.sync.enableVault() }
        runBlocking { a.sync.startInvite() }
        val code = a.sync.invite!!.code
        val (req, _) = VaultCrypto.makeRequest(VaultCrypto.pairId(code) + "000000000000", "Evil")
        server.put("ls.pair", "req-" + VaultCrypto.pairId(code), VaultLogins.json(req))
        a.run()
        assertFalse(a.sync.inviteDone); assertNotNull(a.sync.invite)
    }

    @Test fun startInviteNeedsTheKey() {
        val a = Phone(); a.signIn()
        assertEquals("Turn on password sync on this device first", runBlocking { a.sync.startInvite() })
        onMain { a.sync.cancelInvite() }
    }

    @Test fun sessionsListIsSortedAndFailuresGiveEmpty() {
        val a = Phone(); a.signIn()
        FakeNet.route = { r ->
            if (r.url.path.endsWith("/sessions")) FakeNet.Response(200, JSONObject().put("sessions", org.json.JSONArray()
                .put(JSONObject().put("id", "1").put("seen", 5).put("current", false))
                .put(JSONObject().put("id", "2").put("seen", 1).put("current", true))
                .put(JSONObject().put("id", "3").put("seen", 9).put("current", false))))
            else server.handle(r)
        }
        assertEquals(listOf("2", "3", "1"), runBlocking { a.sync.sessions() }.map { it.id })
        FakeNet.route = { null }
        assertTrue(runBlocking { a.sync.sessions() }.isEmpty())
        runBlocking { a.sync.removeSession("x") }
        assertNull(runBlocking { a.sync.browserName("c") })
    }

    @Test fun setEmailKeepsWhatTheServerSays() {
        val a = Phone(); a.signIn()
        FakeNet.route = { r -> if (r.url.path.endsWith("/auth/email")) FakeNet.Response(200, JSONObject().put("account", JSONObject().put("username", "alice").put("email", "a@x.com"))) else server.handle(r) }
        assertNull(runBlocking { a.sync.setEmail(" A@x.com ") })
        assertEquals("a@x.com", a.sync.email)
        FakeNet.route = { r -> if (r.url.path.endsWith("/auth/email")) FakeNet.Response(200, JSONObject()) else server.handle(r) }
        assertNull(runBlocking { a.sync.setEmail(" b@x.com ") })
        assertEquals("b@x.com", a.sync.email)
    }

    @Test fun liveLineCallsBackOnSyncEvents() {
        val a = Phone(); a.signIn()
        var calls = 0
        FakeNet.route = { r ->
            when {
                r.url.path.endsWith("/live") -> FakeNet.Response(200, "event: x\ndata: {\"type\":\"sync\"}\n\ndata: {\"type\":\"other\"}\n")
                else -> server.handle(r)
            }
        }
        runBlocking { a.sync.listen { calls++ } }
        assertEquals(1, calls)
        FakeNet.route = { null }
        runBlocking { a.sync.listen { calls++ } }        // the line can't open: it just returns
        assertEquals(1, calls)
    }

    @Test fun moreErrorWords() {
        val a = Phone()
        FakeNet.route = { FakeNet.Response(400, JSONObject().put("error", "bad_username")) }
        assertEquals("Use 3–32 letters, numbers or underscores", runBlocking { a.sync.signIn("x", "y", true) })
        FakeNet.route = { FakeNet.Response(400, JSONObject().put("error", "username_taken")) }
        assertEquals("That username is taken", runBlocking { a.sync.signIn("x", "y", true) })
        FakeNet.route = { FakeNet.Response(410, JSONObject().put("error", "expired")) }
        assertEquals("That code has expired", runBlocking { a.sync.claim("c") })
    }

    @Test fun recordsWithoutKindOrKeyAreSkippedNotFatal() {
        val a = Phone(); a.signIn()
        server.put("ls.bookmark", SyncRules.hash("https://ok.example/"), JSONObject().put("u", "https://ok.example/").put("t", "OK").put("d", 1))
        val real = FakeNet.route
        FakeNet.route = { r ->
            val resp = real(r)
            if (resp != null && r.url.path.endsWith("/sync") && JSONObject(r.body).getLong("cursor") < 1_000_000_000_000L) {
                val o = JSONObject(resp.body)
                o.getJSONArray("changes").put(JSONObject().put("value", "no kind")).put("not an object")
                FakeNet.Response(200, o)
            } else resp
        }
        a.run()
        assertEquals("Up to date", a.sync.status)
        assertEquals(listOf("https://ok.example/"), a.library.bookmarks.map { it.url })
    }

    @Test fun claimAndApproveBrowser() {
        val a = Phone()
        assertNull(runBlocking { a.sync.claim("ABC") })
        assertTrue(a.sync.signedIn)
        FakeNet.route = { r -> if (r.url.path.endsWith("/pair/approve")) FakeNet.Response(410, JSONObject().put("error", "expired")) else server.handle(r) }
        assertEquals("That code has expired", runBlocking { a.sync.approveBrowser("ABC") })
    }
}

/** A separate "phone": its own files and preferences inside the one test app. */
class PhoneContext(base: Context, private val tag: String) : android.content.ContextWrapper(base) {
    private val dir = File(base.filesDir, tag).apply { mkdirs() }
    override fun getFilesDir(): File = dir
    override fun getNoBackupFilesDir(): File = File(dir, "no-backup").apply { mkdirs() }
    override fun getApplicationContext(): Context = this
    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = super.getSharedPreferences("$tag-$name", mode)
}

/** Reads SecretBox values the way SyncManager stores them. */
object SecretBoxPeek {
    fun get(context: Context, name: String): ByteArray? = com.example.liquidsurf.data.SecretBox(context).get(name)
}
