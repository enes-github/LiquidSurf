package com.example.liquidsurf.hostile

import android.content.Context
import com.example.liquidsurf.data.Backgrounds
import com.example.liquidsurf.data.CrashLog
import com.example.liquidsurf.data.HistoryDb
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.NewsConfig
import com.example.liquidsurf.data.NewsProviders
import com.example.liquidsurf.data.NewsRepo
import com.example.liquidsurf.data.Profiles
import com.example.liquidsurf.data.Reader
import com.example.liquidsurf.data.SecretBox
import com.example.liquidsurf.data.UpdateAlerts
import com.example.liquidsurf.data.UpdateManager
import com.example.liquidsurf.data.UpdateState
import com.example.liquidsurf.data.YilanApi
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class AndroidPiecesHostileTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
        FakeAndroidKeyStore.install()
        FakeNet.install()
        FakeNet.reset()
    }

    @After fun tearDown() = FakeNet.reset()

    // ------------------------------------------------------------- profiles

    @Test fun profilesAddRenameChooseDelete() {
        val main = context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
        main.edit().clear().commit()
        assertTrue(Profiles.list(context).isEmpty())
        assertEquals("", Profiles.current(context)); assertNull(Profiles.currentName(context))
        val work = Profiles.add(context, "  Work ")
        assertEquals("Work", work.name)
        Thread.sleep(2)
        val home = Profiles.add(context, "Home")
        Profiles.rename(context, work.id, " Job ")
        assertEquals(listOf("Job", "Home"), Profiles.list(context).map { it.name })
        Profiles.choose(context, work.id)
        assertEquals(work.id, Profiles.current(context)); assertEquals("Job", Profiles.currentName(context))
        Profiles.delete(context, work.id)                  // the one in use can't go
        assertEquals(2, Profiles.list(context).size)
        Profiles.delete(context, "")                        // nor the main one
        Profiles.delete(context, home.id)
        assertEquals(listOf(work.id), Profiles.list(context).map { it.id })
        assertTrue(home.id in main.getStringSet("profiles_gone", emptySet())!!)
        assertEquals("history-${home.id}.db", Profiles.database(home.id)); assertEquals("history.db", Profiles.database(""))
    }

    @Test fun choosingAProfileThatWasDeletedFallsBackToMain() {
        val main = context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
        main.edit().clear().putString("profile", "ghost").commit()
        assertEquals("", Profiles.current(context))
    }

    @Test fun corruptProfileListIsEmpty() {
        val main = context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
        main.edit().clear().putString("profiles", "[{\"i\":1}]").commit()
        assertTrue(Profiles.list(context).isEmpty())
    }

    @Test fun profileDataIsSeparate() {
        val a = Profiles.data(context, "x1"); val b = Profiles.data(context, "")
        a.edit().putString("k", "a").commit()
        assertNull(b.getString("k", null))
    }

    // ------------------------------------------------------------- history database

    @Test fun historyDbAddCapsAndReplaces() {
        val db = HistoryDb.of(context, "hdb-${UUID.randomUUID()}.db")
        repeat(3010) { db.add(HistoryEntry("https://s$it.com", "t", it.toLong())) }
        val all = db.load()
        assertEquals(3000, all.size)
        assertEquals("https://s3009.com", all.first().url)
        db.remove(all.first())
        assertEquals("https://s3008.com", db.load().first().url)
        assertTrue(db.replace(listOf(HistoryEntry("https://only.com", "", 1)), wait = true))
        assertEquals(listOf("https://only.com"), db.load().map { it.url })
        assertTrue(db.replace(emptyList(), wait = true))
        assertTrue(db.load().isEmpty())
    }

    @Test fun historyDbIsSharedPerName() {
        val name = "hdb-${UUID.randomUUID()}.db"
        assertTrue(HistoryDb.of(context, name) === HistoryDb.of(context, name))
    }

    @Test fun historyDbKeepsUnicodeAndQuotes() {
        val db = HistoryDb.of(context, "hdb-${UUID.randomUUID()}.db")
        db.add(HistoryEntry("https://a.com/?q=' OR 1=1 --", "Ünïcødé \"title\" 🌊", 5))
        val e = db.load().single()
        assertEquals("https://a.com/?q=' OR 1=1 --", e.url); assertEquals("Ünïcødé \"title\" 🌊", e.title)
        db.remove(e)
        assertTrue(db.load().isEmpty())
    }

    @Test fun removeDeletesEveryRowWithThatAddressAndTime() {
        val db = HistoryDb.of(context, "hdb-${UUID.randomUUID()}.db")
        db.add(HistoryEntry("https://a.com", "1", 5)); db.add(HistoryEntry("https://a.com", "2", 5)); db.add(HistoryEntry("https://a.com", "3", 6))
        db.remove(HistoryEntry("https://a.com", "whatever", 5))
        assertEquals(listOf("3"), db.load().map { it.title })
    }

    // ------------------------------------------------------------- reader copies

    @Test fun readerKeepsAndForgetsPages() {
        val url = "https://a.com/article?x=1"
        assertNull(Reader.saved(context, url))
        Reader.keep(context, url, "<h1>Hi</h1>")
        assertEquals("<h1>Hi</h1>", Reader.saved(context, url))
        assertNull(Reader.saved(context, "https://a.com/article?x=2"))
        Reader.forget(context, url)
        assertNull(Reader.saved(context, url))
        Reader.forget(context, "https://never-saved.com")
    }

    // ------------------------------------------------------------- crash log

    @Test fun crashLogPendingAndClear() {
        CrashLog.clear(context)
        assertNull(CrashLog.last(context)); assertFalse(CrashLog.pending(context))
        java.io.File(context.filesDir, "last-crash.txt").writeText("boom")
        java.io.File(context.filesDir, "crash-unseen").writeText("new")
        assertTrue(CrashLog.pending(context)); assertEquals("boom", CrashLog.last(context))
        CrashLog.seen(context)
        assertFalse(CrashLog.pending(context)); assertEquals("boom", CrashLog.last(context))
        CrashLog.clear(context)
        assertNull(CrashLog.last(context))
        java.io.File(context.filesDir, "last-crash.txt").writeText("   ")
        assertNull(CrashLog.last(context))
    }

    // ------------------------------------------------------------- backgrounds catalogue

    @Suppress("UNCHECKED_CAST")
    private fun parseWashes(text: String): List<com.example.liquidsurf.data.Wash> {
        val m = Backgrounds::class.java.getDeclaredMethod("parse", String::class.java).apply { isAccessible = true }
        return try { m.invoke(Backgrounds, text) as List<com.example.liquidsurf.data.Wash> } catch (e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
    }

    private fun wash(id: String, tint: Any? = "#112233", layers: JSONArray = JSONArray().put(JSONObject().put("t", "r")
        .put("stops", JSONArray().put(JSONArray().put(0).put("accent").put(0.5)).put(JSONArray().put(1).put("#000000").put(0))))) =
        JSONObject().put("id", id).put("name", id).put("tint", tint ?: JSONObject.NULL).put("layers", layers)

    @Test fun backgroundsParse() {
        val list = parseWashes(JSONArray().put(wash("a")).put(wash("b", tint = null)).toString())
        assertEquals(listOf("a", "b"), list.map { it.id })
        assertEquals(null, list[1].tint)
        assertEquals("More", list[0].group); assertEquals(9, list[0].rank)
        assertTrue(list[0].layers.single().radial)
    }

    @Test fun backgroundLayerWithOneStopIsLeftOut() {
        val layers = JSONArray().put(JSONObject().put("t", "l").put("stops", JSONArray().put(JSONArray().put(0).put("#fff").put(1))))
        assertTrue(parseWashes(JSONArray().put(wash("a", layers = layers)).toString()).single().layers.isEmpty())
    }

    @Test fun bug_oneBadBackgroundDoesNotDropTheCatalogue() {
        val list = parseWashes(JSONArray().put(wash("a")).put(wash("bad", tint = "#12")).put(JSONObject().put("id", "c").put("name", "c")).put(wash("d")).toString())
        assertTrue(list.any { it.id == "a" } && list.any { it.id == "d" })
    }

    // ------------------------------------------------------------- update check

    private fun release(tag: String, apk: Boolean = true) = JSONObject().put("tag_name", tag).put("body", " notes ")
        .put("assets", JSONArray().apply { if (apk) put(JSONObject().put("name", "LiquidSurf.apk").put("browser_download_url", "https://dl/x.apk").put("size", 123)) })

    @Test fun fetchLatestStates() {
        FakeNet.route = { if (it.url.host == "api.github.com") FakeNet.Response(200, release("v99.0.0")) else null }
        val s = runBlocking { UpdateManager.fetchLatest(context) }
        assertEquals(UpdateState.Available("99.0.0", "notes", "https://dl/x.apk", 123), s)
        FakeNet.route = { FakeNet.Response(200, release("v99.0.0", apk = false)) }
        assertTrue(runBlocking { UpdateManager.fetchLatest(context) } is UpdateState.Error)
        FakeNet.route = { FakeNet.Response(200, release("v0")) }
        assertEquals(UpdateState.UpToDate, runBlocking { UpdateManager.fetchLatest(context) })
        FakeNet.route = { FakeNet.Response(404) }
        assertEquals(UpdateState.Error("No release has been published yet."), runBlocking { UpdateManager.fetchLatest(context) })
        FakeNet.route = { FakeNet.Response(503) }
        assertTrue((runBlocking { UpdateManager.fetchLatest(context) } as UpdateState.Error).message.contains("503"))
        FakeNet.route = { FakeNet.Response(200, "<html>captive portal</html>") }
        assertTrue(runBlocking { UpdateManager.fetchLatest(context) } is UpdateState.Error)
        FakeNet.route = { null }
        assertTrue((runBlocking { UpdateManager.fetchLatest(context) } as UpdateState.Error).message.startsWith("Couldn't reach GitHub"))
    }

    @Test fun releaseApkUrlIsTakenAsGiven() {
        // The APK address comes from GitHub's answer. A non-https address would be downloaded as is.
        FakeNet.route = { FakeNet.Response(200, release("v99.0.0").put("assets", JSONArray().put(JSONObject().put("name", "a.apk").put("browser_download_url", "http://insecure/x.apk")))) }
        val s = runBlocking { UpdateManager.fetchLatest(context) } as UpdateState.Available
        assertEquals("http://insecure/x.apk", s.apkUrl)
    }

    @Test fun checkSetsTheState() {
        FakeNet.route = { FakeNet.Response(200, release("v0")) }
        runBlocking { UpdateManager.check(context) }
        assertEquals(UpdateState.UpToDate, UpdateManager.state)
        UpdateManager.state = UpdateState.Idle
    }

    @Test fun updateAlertsRespectSwitchSkipAndAlreadyTold() {
        val prefs = context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
        prefs.edit().clear().putBoolean("autoUpdateCheck", false).commit()
        FakeNet.route = { FakeNet.Response(200, release("v99.0.0")) }
        assertFalse(runBlocking { UpdateAlerts.check(context) })
        prefs.edit().putBoolean("autoUpdateCheck", true).putString("skippedUpdate", "99.0.0").commit()
        assertFalse(runBlocking { UpdateAlerts.check(context) })
        prefs.edit().putString("skippedUpdate", "").putString("update_notified", "99.0.0").commit()
        assertFalse(runBlocking { UpdateAlerts.check(context) })
        prefs.edit().remove("update_notified").commit()
        org.robolectric.Shadows.shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        runBlocking { UpdateAlerts.check(context) }
        FakeNet.route = { FakeNet.Response(200, release("v0")) }
        assertFalse(runBlocking { UpdateAlerts.check(context) })
    }

    // ------------------------------------------------------------- account API

    @Test fun yilanApiSendsJsonAndReadsErrors() {
        FakeNet.route = { r ->
            assertEquals("1", r.headers["X-Yilansoft"])
            when (r.url.path) {
                "/yilansoft/api/v1/ok" -> FakeNet.Response(200, JSONObject().put("echo", JSONObject(r.body).getString("x")).put("auth", r.headers["Authorization"]))
                "/yilansoft/api/v1/empty" -> FakeNet.Response(200, "")
                else -> FakeNet.Response(403, JSONObject().put("error", "forbidden"))
            }
        }
        val ok = YilanApi.call("/ok", "t0k", JSONObject().put("x", "ü"))
        assertEquals("ü", ok.getString("echo")); assertEquals("Bearer t0k", ok.getString("auth"))
        assertEquals(0, YilanApi.call("/empty").length())
        val e = runCatching { YilanApi.call("/nope") }.exceptionOrNull() as YilanApi.Failure
        assertEquals(403, e.status); assertEquals("forbidden", e.code)
        assertTrue(FakeNet.log.first().method == "POST"); assertTrue(FakeNet.log.last().method == "GET")
    }

    @Test fun secretBoxRoundTripAndForgetting() {
        val box = SecretBox(context)
        box.put("t", "hello".toByteArray())
        assertArrayEquals("hello".toByteArray(), box.get("t"))
        box.put("t", null)
        assertNull(box.get("t"))
        assertNull(box.get("never"))
        context.getSharedPreferences("yilan_secrets", Context.MODE_PRIVATE).edit().putString("x", "!!notbase64!!").commit()
        assertNull(box.get("x"))
        box.put("e", ByteArray(0))
        assertArrayEquals(ByteArray(0), box.get("e"))
    }

    // ------------------------------------------------------------- news loading (no network: routed)

    private val rss = """<?xml version="1.0"?><rss version="2.0"><channel>
        <item><title>A - Src</title><link>https://a</link><source url="https://src">Src</source></item>
        <item><title>B</title><link>https://b</link></item>
        <item><title>B</title><link>https://b2</link></item>
        <item><title>C</title><link>https://a</link></item></channel></rss>"""

    @Test fun newsLoadsDedupesCachesAndFallsBack() {
        var calls = 0
        FakeNet.route = { r -> calls++; if (r.url.host == "feeds.bbci.co.uk") FakeNet.Response(200, rss) else null }
        val cfg = NewsConfig("en", "bbc", listOf("TOP"), 10)
        val first = runBlocking { NewsRepo.load(cfg, force = true) }
        assertEquals(listOf("A", "B"), first.map { it.title })
        assertEquals("Src", first[0].source)
        val again = runBlocking { NewsRepo.load(cfg) }
        assertEquals(first, again)
        assertEquals(1, calls)
        FakeNet.route = { null }
        assertEquals(first, runBlocking { NewsRepo.load(cfg, force = true) })     // offline: the last stories stay
    }

    @Test fun newsCountIsRespected() {
        FakeNet.route = { FakeNet.Response(200, rss) }
        assertEquals(1, runBlocking { NewsRepo.load(NewsConfig("en", "bbc", emptyList(), 1), force = true) }.size)
        assertTrue(runBlocking { NewsRepo.load(NewsConfig("en", "bbc", emptyList(), 0), force = true) }.isEmpty())
    }

    @Test fun providerWithoutTheLanguageFallsBackToGoogle() {
        val hosts = java.util.Collections.synchronizedList(ArrayList<String>())
        FakeNet.route = { r -> hosts += r.url.host; FakeNet.Response(200, rss) }
        runBlocking { NewsRepo.load(NewsConfig("tr", "tagesschau", listOf("TOP"), 5), force = true) }
        assertEquals(listOf("news.google.com"), hosts.distinct())
        assertTrue(NewsProviders.forLanguage("de").any { it.id == "tagesschau" })
        assertNull(NewsProviders.byId("nope"))
    }

    @Test fun googleTopicsAreInterleavedAndInterestsEncoded() {
        val urls = java.util.Collections.synchronizedList(ArrayList<String>())
        FakeNet.route = { r -> urls += r.url.toString()
            val topic = r.url.toString().substringAfter("topic/", "TOP").substringBefore("?")
            FakeNet.Response(200, """<rss><channel>${(1..3).joinToString("") { "<item><title>$topic $it</title><link>https://$topic/$it</link></item>" }}</channel></rss>""") }
        val out = runBlocking { NewsRepo.load(NewsConfig("de", "google", listOf("WORLD", "SPORTS", "FORYOU"), 6, interests = listOf("Fußball & mehr", "a", "b", "c")), force = true) }
        assertEquals(listOf("WORLD 1", "SPORTS 1"), out.take(2).map { it.title })
        assertTrue(urls.any { it.contains("q=Fu%C3%9Fball+%26+mehr") })
        assertEquals(5, urls.size)       // 2 topics + 3 interests (the fourth is not used)
        assertTrue(urls.all { it.contains("hl=de&gl=DE&ceid=DE:de") })
    }
}
