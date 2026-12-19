package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.BackupContent
import com.example.liquidsurf.data.BackupExtension
import com.example.liquidsurf.data.BackupFile
import com.example.liquidsurf.data.BackupRules
import com.example.liquidsurf.data.BackupScript
import com.example.liquidsurf.data.BackupTabs
import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.Favorite
import com.example.liquidsurf.data.Highlight
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.JobKind
import com.example.liquidsurf.data.JobPhase
import com.example.liquidsurf.data.JobProgress
import com.example.liquidsurf.data.SavedGroup
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.data.Stage
import com.example.liquidsurf.data.VaultCrypto
import com.example.liquidsurf.ui.jobCount
import com.example.liquidsurf.web.ChromeExtensions
import com.example.liquidsurf.web.UserScript
import com.example.liquidsurf.web.UserScripts
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.Locale
import java.util.Random
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal const val SCRIPT = "// ==UserScript==\n// @name Dim\n// @namespace t\n// @version 1.2\n// @match https://a.example/*\n// @grant GM_setValue\n// ==/UserScript==\nGM_setValue('a',1)"
internal fun script(source: String = SCRIPT, on: Boolean = true) = UserScripts.parse(source)!!.let { UserScript(UserScripts.idOf(it), it, source, enabled = on, offSites = setOf("b.example")) }
internal const val MANIFEST = """{"manifest_version":3,"name":"Tiny","version":"1.0","content_scripts":[{"matches":["https://a.example/*"],"js":["c.js"]}]}"""
internal fun extension(vararg more: Pair<String, String>) = BackupExtension("https://store.example/tiny.crx", false, true, setOf("c.example"),
    mapOf("manifest.json" to MANIFEST.toByteArray(), "c.js" to "1".toByteArray()) + more.associate { it.first to it.second.toByteArray() }, JSONObject().put("k", "v"))

/** The backup file: what goes in, what comes out, and what a stranger's file can't do. */
@RunWith(RobolectricTestRunner::class)
class BackupFileTest {
    private val full = BackupContent(
        at = 1_700_000_000_000L,
        settings = mapOf("textZoom" to JSONObject().put("t", "i").put("v", 140), "adBlock" to JSONObject().put("t", "b").put("v", false)),
        own = mapOf("oldTabsDays" to 21, "usageData" to false),
        bookmarks = listOf(Bookmark("https://a.example/", "A", 5, "Work"), Bookmark("https://b.example/", "B", 6)), folders = listOf("Empty"),
        reading = listOf(Bookmark("https://r.example/", "R", 7)), history = listOf(HistoryEntry("https://h.example/", "H", 9)),
        favorites = listOf(Favorite("F", "https://f.example", 3)), dismissed = listOf("d.example"),
        highlights = listOf(Highlight("h1", "https://a.example", "some words", "", "", 2, "my note", 4)),
        hidden = mapOf("a.example" to listOf("#ad-box")), watched = listOf("https://w.example/" to "W"),
        scripts = listOf(BackupScript(script(on = false), JSONObject().put("a", 1))), extensions = listOf(extension()),
        tabs = BackupTabs(
            listOf(SavedTab("https://1.example/", "1"), SavedTab("https://2.example/", "2", 7L, shareId = "aaaaaaaaaaaa"), SavedTab("https://3.example/", "3", pinned = true, shareId = "bbbbbbbbbbbb"), SavedTab("https://4.example/", "4")),
            listOf(SavedGroup(7L, "Trip", 2, true, "cccccccccccc", false)), 3, listOf(SavedTab("https://old.example/", "Old")),
        ),
    )

    private fun bad(bytes: ByteArray, problem: BackupFile.Problem) {
        try { BackupFile.read(bytes); fail("read: ${String(bytes.take(80).toByteArray())}") } catch (e: BackupFile.Bad) { assertEquals(problem, e.problem) }
    }
    private fun file(more: JSONObject.() -> Unit) = JSONObject().put("app", "LiquidSurf").put("version", 1).apply(more).toString().toByteArray()

    @Test fun everythingComesBackAsItWas() {
        val b = BackupFile.read(BackupFile.write(full, "2.0.2", "Pixel"))
        assertEquals(full.at, b.at)
        assertEquals(140, b.settings.getValue("textZoom").getInt("v")); assertEquals(full.own, b.own)
        assertEquals(full.bookmarks, b.bookmarks); assertEquals(full.folders, b.folders); assertEquals(full.reading, b.reading); assertEquals(full.history, b.history)
        assertEquals(full.favorites, b.favorites); assertEquals(full.dismissed, b.dismissed); assertEquals(full.highlights, b.highlights)
        assertEquals(full.hidden, b.hidden); assertEquals(full.watched, b.watched)
        val s = b.scripts.single()
        assertEquals(SCRIPT, s.script.source); assertFalse(s.script.enabled); assertEquals(setOf("b.example"), s.script.offSites); assertEquals(1, s.values.getInt("a"))
        val e = b.extensions.single()
        assertFalse(e.enabled); assertTrue(e.allowPrivate); assertEquals(setOf("c.example"), e.offSites); assertEquals("v", e.values.getString("k"))
        assertArrayEquals("1".toByteArray(), e.files["c.js"])
        assertEquals(full.tabs.tabs, b.tabs.tabs); assertEquals(full.tabs.groups, b.tabs.groups); assertEquals(3, b.tabs.selected); assertEquals(listOf("https://old.example/"), b.tabs.older.map { it.url })
    }

    @Test fun theSameDataHasTheSameFingerprintWheneverItIsMade() {
        assertEquals(BackupFile.fingerprint(full), BackupFile.fingerprint(full.madeAt(99)))
        assertNotEquals(BackupFile.fingerprint(full), BackupFile.fingerprint(BackupContent(bookmarks = full.bookmarks)))
    }

    @Test fun foreignDamagedNewerAndHugeFilesAreRefused() {
        bad(ByteArray(0), BackupFile.Problem.FOREIGN)
        bad("hello".toByteArray(), BackupFile.Problem.FOREIGN)
        bad("""{"app":"LiquidTube","version":1,"stores":{}}""".toByteArray(), BackupFile.Problem.FOREIGN)
        bad("""{"app":{"x":1},"version":1}""".toByteArray(), BackupFile.Problem.FOREIGN)
        bad("""{"app":"LiquidSurf"}""".toByteArray(), BackupFile.Problem.DAMAGED)
        bad("""{"app":"LiquidSurf","version":0}""".toByteArray(), BackupFile.Problem.DAMAGED)
        bad("""{"app":"LiquidSurf","version":2}""".toByteArray(), BackupFile.Problem.NEWER)
        bad(ByteArray(BackupFile.MAX_BYTES + 1), BackupFile.Problem.TOO_BIG)
        val good = BackupFile.write(full)
        bad(good.copyOf(good.size / 2), BackupFile.Problem.FOREIGN)             // cut off half way
        for (name in listOf("bookmarks", "history", "tabs", "scripts", "extensions")) bad(file { put(name, "text") }, BackupFile.Problem.DAMAGED)
        for (name in listOf("settings", "own", "hidden")) bad(file { put(name, JSONArray()) }, BackupFile.Problem.DAMAGED)
        // Nested deep enough to overflow a careless reader: refused, not a crash.
        val deep = """{"app":"LiquidSurf","version":1,"bookmarks":""" + "[".repeat(200_000)
        try { BackupFile.read(deep.toByteArray()); fail("read") } catch (_: BackupFile.Bad) { }
    }

    @Test fun nothingBrokenAtRandomEverEscapesAsAnotherError() {
        val good = BackupFile.write(full)
        val r = Random(7)
        repeat(400) {
            val b = good.copyOf()
            repeat(1 + r.nextInt(6)) { b[r.nextInt(b.size)] = r.nextInt(256).toByte() }
            try { BackupFile.read(b) } catch (_: BackupFile.Bad) { }
        }
    }

    @Test fun onlyWebAddressesAndNeverAPasswordInOne() {
        val evil = listOf("javascript:alert(1)", "file:///data/data/x", "content://x/y", "intent://x#Intent;end", "data:text/html,x", "about:blank", "https://", "", "   ")
        for (u in evil) assertNull(u, BackupFile.address(u))
        assertEquals("https://host.example/p@q", BackupFile.address("https://me:secret@host.example/p@q"))
        assertEquals("https://host.example?x=a@b", BackupFile.address("https://me:secret@host.example?x=a@b"))
        val list = JSONArray().also { a -> (evil + "https://ok.example/").forEach { a.put(JSONObject().put("u", it).put("t", "t")) }; a.put(5).put(JSONObject.NULL).put(JSONObject().put("u", 5)) }
        val b = BackupFile.read(file { for (n in listOf("bookmarks", "reading", "history", "favorites", "watched", "tabs", "older")) put(n, list) })
        assertEquals(listOf("https://ok.example/"), b.bookmarks.map { it.url }); assertEquals(1, b.reading.size); assertEquals(1, b.history.size)
        assertEquals(1, b.favorites.size); assertEquals(1, b.watched.size); assertEquals(1, b.tabs.tabs.size); assertEquals(1, b.tabs.older.size)
        val out = String(BackupFile.write(BackupContent(history = listOf(HistoryEntry("https://me:secret@x.example/", "", 1)), tabs = BackupTabs(listOf(SavedTab("file:///etc/hosts", ""), SavedTab("https://u:secret@x.example/", "")), selected = 1))))
        assertFalse("secret" in out); assertFalse("file:" in out)
        assertEquals(0, BackupFile.read(out.toByteArray()).tabs.selected)
    }

    @Test fun settingsOfTheWrongKindAreLeftOut() {
        fun v(t: String, x: Any) = JSONObject().put("t", t).put("v", x)
        val b = BackupFile.read(file {
            put("settings", JSONObject().put("textZoom", v("i", 9000)).put("themeMode", v("s", "dark")).put("adBlock", v("b", "yes")).put("ys_name", v("s", "bob"))
                .put("restore_pending", v("s", "{}")).put("customSearch", v("s", "javascript:alert(1)")).put("httpsOnly", v("b", true)).put("homepage", 5))
            put("own", JSONObject().put("oldTabsDays", -1).put("usageData", true).put("token", "x").put("savePasswords", false).put("watchHours", 5))
        })
        assertEquals(setOf("httpsOnly"), b.settings.keys)
        assertEquals(mapOf<String, Any>("savePasswords" to false), b.own)          // usage sharing is never turned on by a file
    }

    @Test fun privateTabsAndForgedIdsAreNotBelieved() {
        val b = BackupFile.read(file {
            put("groups", JSONArray().put(JSONObject().put("i", 1).put("n", "G").put("c", Int.MAX_VALUE).put("s", "../../evil")))
            put("tabs", JSONArray().put(JSONObject().put("u", "https://p.example/").put("private", true)).put(JSONObject().put("u", "https://a.example/").put("g", 1).put("s", "sameidsameid"))
                .put(JSONObject().put("u", "https://b.example/").put("g", 1).put("s", "sameidsameid")).put(JSONObject().put("u", "https://c.example/").put("g", 99)))
            put("selected", Int.MAX_VALUE)
        })
        assertEquals(listOf("https://a.example/", "https://b.example/", "https://c.example/"), b.tabs.tabs.map { it.url })
        assertEquals(listOf("sameidsameid", null, null), b.tabs.tabs.map { it.shareId })
        assertNull(b.tabs.groups.single().shareId); assertEquals(1000, b.tabs.groups.single().colorIndex); assertNull(b.tabs.tabs[2].groupId); assertEquals(0, b.tabs.selected)
    }

    @Test fun moreTabsThanAPhoneCanHoldComeBackAsOlderOnes() {
        val many = (0 until 700).map { SavedTab("https://t$it.example/", "$it", pinned = it == 650) }
        val b = BackupFile.read(BackupFile.write(BackupContent(tabs = BackupTabs(many, selected = 690))))
        assertEquals(BackupFile.MAX_TABS, b.tabs.tabs.size); assertEquals(200, b.tabs.older.size)
        assertEquals("https://t690.example/", b.tabs.tabs[b.tabs.selected].url); assertTrue(b.tabs.tabs.any { it.pinned })
    }

    private fun zip(vararg files: Pair<String, ByteArray>): String = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> files.forEach { (n, d) -> z.putNextEntry(ZipEntry(n)); z.write(d); z.closeEntry() } } }
        .toByteArray().let { Base64.getEncoder().encodeToString(it) }

    @Test fun extensionsCantClimbOutBombOrTakeAnothersId() {
        val m = "manifest.json" to MANIFEST.toByteArray()
        val c = "c.js" to "1".toByteArray()
        fun read(z: String) = BackupFile.read(file { put("extensions", JSONArray().put(JSONObject().put("zip", z).put("url", "https://x.example/"))) }).extensions
        assertEquals(1, read(zip(m, c)).size)
        assertTrue(read(zip(m, c, "../../shared_prefs/liquidsurf.xml" to ByteArray(3))).isEmpty())
        assertTrue(read(zip(m, c, "a\\..\\..\\b" to ByteArray(3))).isEmpty())
        assertTrue(read(zip(m, c, "big" to ByteArray(ChromeExtensions.MAX_PACKAGE + 1000))).isEmpty())       // a few KB that unpack to 20 MB
        assertTrue(read(zip(c)).isEmpty()); assertTrue(read("not base64!").isEmpty()); assertTrue(read("").isEmpty())
        // A script's id is a file name: the one written in the file isn't used.
        val s = BackupFile.read(file { put("scripts", JSONArray().put(UserScripts.toJson(script()).put("id", "../../evil")).put(JSONObject().put("source", "no header"))) }).scripts.single()
        assertEquals(UserScripts.idOf(UserScripts.parse(SCRIPT)!!), s.script.id)
        // A @require that isn't the pinned one, or is missing: the script is left out.
        val needs = SCRIPT.replace("// @match", "// @require https://cdn.example/x.js#sha256-AAAA\n// @match")
        assertTrue(BackupFile.read(file { put("scripts", JSONArray().put(UserScripts.toJson(script(needs))).put(UserScripts.toJson(script(needs).copy(requires = mapOf("https://cdn.example/x.js#sha256-AAAA" to "evil"))))) }).scripts.isEmpty())
    }

    // ------------------------------------------------------------------------------------ when to back up

    @Test fun aNewPhoneDoesNotPushTheOldBackupsOut() {
        assertTrue(BackupRules.mayAdd(emptyList(), emptySet(), decided = false))
        assertFalse(BackupRules.mayAdd(listOf(5, 4), emptySet(), decided = false))
        assertFalse(BackupRules.mayAdd(listOf(5, 4), setOf(5), decided = false))
        assertTrue(BackupRules.mayAdd(listOf(5, 4), setOf(4, 5), decided = false))
        assertTrue(BackupRules.mayAdd(listOf(5, 4), emptySet(), decided = true))
        val h = 3600_000L
        assertTrue(BackupRules.due(100 * h, 0, 0)); assertFalse(BackupRules.due(100 * h, 90 * h, 0)); assertFalse(BackupRules.due(100 * h, 10 * h, 100 * h - 1000))
        assertTrue(BackupRules.due(100 * h, 500 * h, 500 * h))        // the clock was set back
    }

    // ------------------------------------------------------------------------------------ progress

    @Test fun progressOnlyGoesForwardAndIsWholeOnlyWhenDone() {
        val all = listOf(Stage.SYNC, Stage.EXTENSIONS, Stage.BOOKMARKS, Stage.HISTORY, Stage.TABS, Stage.SEND)
        val r = Random(3)
        repeat(200) {
            var j = JobProgress.of(JobKind.RESTORE, *all.map { it to r.nextInt(50).toFloat() }.toTypedArray())
            var last = 0f
            repeat(60) {
                j = j.on(all[r.nextInt(all.size)], r.nextInt(120).toLong(), r.nextInt(100).toLong())       // late, early, more than there is
                assertTrue(j.fraction >= last); assertTrue(j.fraction < 1f); assertTrue(j.total == 0L || j.done <= j.total)
                last = j.fraction
            }
            j = j.on(Stage.SEND, 10, 10); assertTrue(j.fraction < 1f)
            assertEquals(1f, j.finished().fraction, 0f); assertEquals(JobPhase.DONE, j.finished().phase)
        }
    }

    @Test fun anEndedJobStaysEndedAndKnowsWhatItChanged() {
        val j = JobProgress.of(JobKind.RESTORE, Stage.BOOKMARKS to 1f, Stage.TABS to 1f).on(Stage.BOOKMARKS, 5, 10)
        assertFalse(j.unknown); assertTrue(j.canCancel); assertFalse(j.committed().canCancel); assertEquals(0.25f, j.fraction, 0.001f)
        val f = j.failed("No connection", changed = false)
        assertEquals(f, f.on(Stage.TABS, 1, 1)); assertEquals(JobPhase.FAILED, f.finished().phase); assertFalse(f.changed); assertTrue(f.fraction < 1f)
        assertEquals(JobPhase.DONE, j.finished().failed("late", true).phase)
        assertTrue(j.on(Stage.TABS).unknown)
        assertEquals(listOf(Stage.TABS), JobProgress.of(JobKind.RESTORE, listOf(Stage.BOOKMARKS to 0f, Stage.TABS to 2f)).stages)
    }

    @Test fun countsReadWellInEachLanguage() {
        val j = JobProgress.of(JobKind.RESTORE, Stage.BOOKMARKS to 1f).on(Stage.BOOKMARKS, 240, 1000)
        assertEquals("240 of 1,000", jobCount(j, "en")); assertEquals("240 / 1.000", jobCount(j, "tr")); assertEquals("240 von 1.000", jobCount(j, "de"))
        val d = JobProgress.of(JobKind.READ, Stage.DOWNLOAD to 1f)
        assertEquals("1.0 of 2.0 MB", jobCount(d.on(Stage.DOWNLOAD, 1 shl 20, 2 shl 20), "en")); assertEquals("3 KB", jobCount(d.on(Stage.DOWNLOAD, 3000), "en")); assertEquals("", jobCount(d, "en"))
    }

    // ------------------------------------------------------------------------------------ recovery code

    private val key = ByteArray(32) { it.toByte() }

    @Test fun recoveryMatchesTheSpecsOwnVector() {
        // Made with Node's crypto following docs/PASSWORD_SYNC.md, not with this app's code.
        val opened = VaultCrypto.openRecovery("7K3QX9M2VBD5N8RT0AZYWGH4", "AAECAwQFBgcICQoL", "SPOhtyO6oLNmEZ0khFLPD3jK5SH9cr/iEX1+s4OEY8yzph8qAkb+cRvY2LwMhiYK")
        assertArrayEquals(key, opened)
    }

    @Test fun recoveryRoundTripWrongCodeAndDamage() {
        val codes = (1..50).map { VaultCrypto.newRecoveryCode() }
        assertEquals(50, codes.toSet().size)
        for (c in codes) { assertEquals(24, c.length); assertEquals(c, VaultCrypto.cleanRecoveryCode(VaultCrypto.pretty(c).lowercase())) }
        val s = VaultCrypto.sealRecovery(key, codes[0])
        assertArrayEquals(key, VaultCrypto.openRecovery(codes[0], s.iv, s.data))
        assertNull(VaultCrypto.openRecovery(codes[1], s.iv, s.data))
        assertNull(VaultCrypto.openRecovery(codes[0], s.iv, "AAAA" + s.data.drop(4))); assertNull(VaultCrypto.openRecovery(codes[0], "", "")); assertNull(VaultCrypto.openRecovery(codes[0], "!!", "??"))
    }

    @Test fun typedRecoveryCodesAreCleanedAlsoInTurkish() {
        val was = Locale.getDefault()
        try {
            for (l in listOf(Locale.US, Locale("tr"))) {
                Locale.setDefault(l)
                assertEquals("7K3QX9M2VBD5N8RT0AZYWG11", VaultCrypto.cleanRecoveryCode(" 7k3q-x9m2 vbd5–n8rt-oazy-wgil\n"))
            }
        } finally { Locale.setDefault(was) }
        assertNull(VaultCrypto.cleanRecoveryCode("7K3Q-X9M2-VBD5-N8RT")); assertNull(VaultCrypto.cleanRecoveryCode("")); assertNull(VaultCrypto.cleanRecoveryCode("U".repeat(24)))
    }
}

/**
 * Files made by builds people have used: every later build must read them. Never change or replace one; add the next
 * release's beside it. (Made on a demo account; the recovery code opens nothing of anyone's.)
 */
@RunWith(RobolectricTestRunner::class)
class BackupFormatTest {
    private fun resource(name: String) = javaClass.classLoader!!.getResourceAsStream("backups/$name")!!.use { it.readBytes() }

    @Test fun aBackupMadeBy202Test1IsStillRead() {
        val b = BackupFile.read(java.util.zip.GZIPInputStream(resource("2.0.2-test-1.json.gz").inputStream()).use { it.readBytes() })
        assertEquals(100, b.tabs.tabs.size); assertEquals(20, b.tabs.groups.size); assertEquals(70, b.tabs.selected)
        assertEquals(60, b.tabs.tabs.count { it.groupId != null && it.shareId != null }); assertEquals(5, b.tabs.tabs.count { it.pinned })
        assertEquals(1000, b.bookmarks.size); assertEquals("Folder 0", b.bookmarks.first().folder); assertEquals(listOf("Empty folder"), b.folders)
        assertEquals(20, b.reading.size); assertEquals(3000, b.history.size); assertEquals(3, b.favorites.size)
        assertEquals(60, b.highlights.size); assertEquals(mapOf("example.com" to listOf("#ad-box")), b.hidden)
        assertEquals(5, b.scripts.size); assertEquals(1, b.scripts.count { !it.script.enabled }); assertEquals(0, b.scripts[0].values.getInt("n"))
        assertEquals(110, b.settings.getValue("textZoom").getInt("v"))
    }

    @Test fun aRecoveryCodeMadeBy202Test1StillOpens() {
        val o = JSONObject(String(resource("2.0.2-test-1-recovery.json")))
        val r = o.getJSONObject("recovery")
        val key = VaultCrypto.openRecovery(VaultCrypto.cleanRecoveryCode(o.getString("code"))!!, r.getString("iv"), r.getString("data"))!!
        assertEquals(o.getString("check"), VaultCrypto.check(key))
    }
}
