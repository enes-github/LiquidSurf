package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.Highlight
import com.example.liquidsurf.data.Highlights
import com.example.liquidsurf.data.PrivacyStats
import com.example.liquidsurf.ui.popPlace
import com.example.liquidsurf.web.Bang
import com.example.liquidsurf.web.Bangs
import com.example.liquidsurf.web.HighlightJs
import com.example.liquidsurf.web.MediaControls
import com.example.liquidsurf.web.MediaLookup
import com.example.liquidsurf.web.ReaderLook
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Batch 3: Play in LiquidTube (privacy rule), video controls, Privacy Report, search shortcuts, Reader, highlights. */
@RunWith(RobolectricTestRunner::class)
class BatchThreeTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @After fun reset() { MediaLookup.enabled = true; MediaLookup.clearCache(); Bangs.custom = emptyList(); Bangs.lang = "en" }

    // ---- Play in LiquidTube: what may leave the phone ----

    @Test fun host_normalising_matches_the_server() {
        assertEquals("radio.example", MediaLookup.normalHost("WWW.Radio.Example."))
        assertEquals("radio.example", MediaLookup.normalHost("www2.m.www.radio.example"))
        assertEquals("radio.example", MediaLookup.normalHost("m.radio.example"))
        assertEquals("mobile.radio.example", MediaLookup.normalHost("mobile.radio.example"))   // only www, wwwN and m. go
        assertEquals("wwwx.radio.example", MediaLookup.normalHost("wwwx.radio.example"))
        assertEquals("", MediaLookup.normalPath("/"))
        assertEquals("/rock", MediaLookup.normalPath("/Rock//"))
        assertEquals("/rock", MediaLookup.normalPath("/rock/index.HTML"))
        assertEquals("/rock", MediaLookup.normalPath("/rock/index.aspx"))
        assertEquals("/rock/indexes", MediaLookup.normalPath("/rock/indexes"))
    }

    private val fixture = """{"normalise":"…","sites":[
        ["radio.example","","st-front"],["radio.example","/rock","st-rock"],["radio.example","/rock/live","st-live"],
        ["other.example","/station","st-other"],["bad.example","","has space"],["nodot","","st-x"],[1,2]]}"""

    @Test fun station_list_parsing_drops_junk() {
        val list = MediaLookup.parseSites(fixture)
        assertEquals(4, list.size)
        assertTrue(MediaLookup.parseSites("garbage").isEmpty())
        assertTrue(MediaLookup.parseSites(null).isEmpty())
        assertTrue(MediaLookup.parseSites("""{"sites":null}""").isEmpty())
    }

    @Test fun longest_path_prefix_ending_at_a_slash_wins() {
        val idx = MediaLookup.index(MediaLookup.parseSites(fixture))
        fun st(u: String) = MediaLookup.stationFor(idx, u)?.id
        assertEquals("st-front", st("https://www.radio.example/"))
        assertEquals("st-front", st("https://radio.example/news/today"))
        assertEquals("st-rock", st("https://radio.example/rock"))
        assertEquals("st-rock", st("https://m.radio.example/ROCK/index.php"))
        assertEquals("st-live", st("https://radio.example/rock/live/now"))
        assertEquals("st-front", st("https://radio.example/rockabilly"))      // not at a / boundary: not /rock
        assertEquals("st-other", st("http://other.example/station/"))
        assertNull(st("https://other.example/"))                             // no front-page entry there
        assertNull(st("https://radio.example.evil.test/rock"))
        assertNull(st("https://notradio.example/"))
        assertNull(st("javascript:alert(1)"))
        assertNull(st("file:///radio.example/rock"))
        assertEquals("https://yilansoft.com/liquidtube/webplayer/play/station/st-live",
            MediaLookup.stationMatch(MediaLookup.stationFor(idx, "https://radio.example/rock/live")!!).open)
    }

    @Test fun only_youtube_addresses_may_be_asked() {
        for (u in listOf("https://www.youtube.com/watch?v=abc", "https://youtube.com/watch?v=abc", "https://m.youtube.com/watch?v=a",
            "https://music.youtube.com/playlist?list=x", "https://youtu.be/abc", "http://www.youtube.com/"))
            assertTrue(u, MediaLookup.mayAsk(u))
        for (u in listOf("https://example.com/", "https://youtube.com.evil.test/watch?v=a", "https://notyoutube.com/", "https://www.youtube.co/",
            "https://youtube.com:8443/watch", "https://user:pw@youtube.com/", "javascript:alert(1)", "data:text/html,x", "https://gaming.youtube.com/",
            "https://radio.example/rock", "https://youtube.com/" + "a".repeat(3000)))
            assertFalse(u, MediaLookup.mayAsk(u))
    }

    @Test fun a_non_youtube_address_is_never_sent() {
        val asked = ArrayList<String>()
        MediaLookup.useSites(MediaLookup.parseSites(fixture))
        val m = MediaLookup.find(app, "https://radio.example/rock?secret=1", private = false) { asked += it; null }
        assertEquals("st-rock", m?.id)
        assertTrue("sent: $asked", asked.none { it.startsWith(MediaLookup.LOOKUP) })
        assertTrue(asked.none { it.contains("radio.example") || it.contains("secret") })
        MediaLookup.find(app, "https://bank.example/account/42", private = false) { asked += it; null }
        assertTrue(asked.none { it.contains("bank.example") })
    }

    @Test fun youtube_lookup_and_its_answer() {
        val asked = ArrayList<String>()
        val answer = """{"kind":"song","id":"3YgtjHZyCIQ","title":"Anti-Hero","subtitle":"Taylor Swift","thumbnailUrl":null,"open":"https://yilansoft.com/liquidtube/webplayer/play/song/3YgtjHZyCIQ"}"""
        val m = MediaLookup.find(app, "https://music.youtube.com/watch?v=3YgtjHZyCIQ", private = false) { asked += it; answer }
        assertEquals("song", m?.kind); assertEquals("Anti-Hero", m?.title)
        assertEquals(1, asked.size)
        assertTrue(asked[0].startsWith(MediaLookup.LOOKUP + "https%3A%2F%2Fmusic.youtube.com"))
        // Kept for the address: not asked again.
        MediaLookup.find(app, "https://music.youtube.com/watch?v=3YgtjHZyCIQ", private = false) { asked += it; answer }
        assertEquals(1, asked.size)
    }

    @Test fun private_tabs_and_the_off_switch_send_nothing() {
        val asked = ArrayList<String>()
        assertNull(MediaLookup.find(app, "https://www.youtube.com/watch?v=x", private = true) { asked += it; "{}" })
        MediaLookup.enabled = false
        assertNull(MediaLookup.find(app, "https://www.youtube.com/watch?v=x", private = false) { asked += it; "{}" })
        MediaLookup.refreshSites(app, fetch = { asked += it; fixture })     // the daily list isn't fetched either
        assertTrue(asked.isEmpty())
    }

    @Test fun lookup_answers_are_checked() {
        assertNull(MediaLookup.parseLookup("""{"kind":"none","id":null,"open":null}"""))
        assertNull(MediaLookup.parseLookup("""{"kind":"video","id":"x","open":"https://yilansoft.com/liquidtube/webplayer/play/video/x"}"""))
        assertNull(MediaLookup.parseLookup("""{"kind":"song","id":"a b","open":"https://yilansoft.com/liquidtube/webplayer/play/song/a b"}"""))
        assertNull(MediaLookup.parseLookup("""{"kind":"song","id":"abc","open":"https://evil.test/play/song/abc"}"""))
        assertNull(MediaLookup.parseLookup("""{"kind":"song","id":"abc","open":"https://yilansoft.com/liquidtube/webplayer/play/album/abc"}"""))
        assertNull(MediaLookup.parseLookup("not json")); assertNull(MediaLookup.parseLookup(null))
        assertNotNull(MediaLookup.parseLookup("""{"kind":"station","id":"9617a958-0601-11e8","open":"https://yilansoft.com/liquidtube/webplayer/play/station/9617a958-0601-11e8"}"""))
    }

    @Test fun daily_list_is_fetched_at_most_once_a_day_and_kept_offline() {
        val f = java.io.File(app.filesDir, "station-sites.json"); f.delete()
        var calls = 0
        MediaLookup.refreshSites(app, fetch = { calls++; fixture })
        assertEquals(1, calls)
        MediaLookup.refreshSites(app, fetch = { calls++; fixture })
        assertEquals(1, calls)                                               // fresh copy on disk
        f.setLastModified(System.currentTimeMillis() - 25L * 3600 * 1000)
        MediaLookup.refreshSites(app, fetch = { calls++; null })              // offline: the old copy stays
        assertEquals(2, calls)
        assertTrue(f.exists())
    }

    // ---- video controls ----

    @Test fun media_state_and_speeds() {
        val m = MediaControls.parse("\"{\\\"v\\\":true,\\\"p\\\":true,\\\"r\\\":1.25,\\\"t\\\":12.5,\\\"d\\\":300}\"")
        assertEquals(true, m?.video); assertEquals(1.25f, m?.rate)
        assertNull(MediaControls.parse("null")); assertNull(MediaControls.parse("x"))
        assertEquals(2f, MediaControls.nearestSpeed(3f)); assertEquals(0.5f, MediaControls.nearestSpeed(0.1f)); assertEquals(1.25f, MediaControls.nearestSpeed(1.3f))
        assertTrue(MediaControls.setRate(9f).contains("playbackRate=2.0"))
        assertTrue(MediaControls.setRate(0f).contains("playbackRate=0.5"))
        assertEquals(1.5f, MediaControls.rateOf(150)); assertNull(MediaControls.rateOf(0)); assertNull(MediaControls.rateOf(500))
        assertEquals("1.25×", MediaControls.label(1.25f)); assertEquals("2×", MediaControls.label(2f)); assertEquals("0.5×", MediaControls.label(0.5f))
        assertTrue(MediaControls.skip(-10).contains("+(-10)"))
    }

    // ---- Privacy Report ----

    private fun day(y: Int, m: Int, d: Int) = y * 10000 + m * 100 + d

    @Test fun week_against_week_with_month_and_year_edges() {
        assertEquals(day(2026, 2, 28), PrivacyStats.minusDays(day(2026, 3, 1), 1))
        assertEquals(day(2024, 2, 29), PrivacyStats.minusDays(day(2024, 3, 1), 1))
        assertEquals(day(2025, 12, 31), PrivacyStats.minusDays(day(2026, 1, 1), 1))
        assertEquals(day(2026, 1, 2), PrivacyStats.minusDays(day(2025, 12, 31), -2))
        val d = HashMap<Int, PrivacyStats.Day>()
        val today = day(2026, 1, 3)
        for (i in 0 until 14) d[PrivacyStats.minusDays(today, i)] = PrivacyStats.Day(total = i + 1).apply { trackers["t$i.example"] = i + 1; sites["s.example"] = i + 1 }
        val r = PrivacyStats.reportOf(d, today)
        assertEquals((1..7).sum(), r.thisWeek)
        assertEquals((8..14).sum(), r.lastWeek)
        assertEquals(7, r.daily.size)
        assertEquals(today, r.daily.last().first)                          // oldest first, today last
        assertEquals("t6.example", r.topTrackers.first().first)
        assertEquals(listOf("s.example" to 28), r.topSites)
        assertEquals(-64, PrivacyStats.change(r.thisWeek, r.lastWeek))
        assertNull(PrivacyStats.change(5, 0))
    }

    @Test fun day_turns_over_at_local_midnight_across_dst() {
        val berlin = java.util.TimeZone.getTimeZone("Europe/Berlin")
        val c = java.util.Calendar.getInstance(berlin).apply { clear(); set(2026, 2, 29, 23, 59, 0) }   // the night clocks go forward
        assertEquals(day(2026, 3, 29), PrivacyStats.dayOf(c.timeInMillis, berlin))
        c.add(java.util.Calendar.MINUTE, 2)
        assertEquals(day(2026, 3, 30), PrivacyStats.dayOf(c.timeInMillis, berlin))
    }

    @Test fun only_hosts_are_kept() {
        assertEquals("tracker.example", PrivacyStats.cleanHost("WWW.Tracker.Example:443/path?id=1"))
        assertNull(PrivacyStats.cleanHost("localhost")); assertNull(PrivacyStats.cleanHost(null)); assertNull(PrivacyStats.cleanHost("a b.example"))
        assertNull(PrivacyStats.cleanHost("<script>.example"))
    }

    @Test fun thirty_days_kept_and_garbage_ignored() {
        PrivacyStats.init(app); PrivacyStats.clear()
        val now = System.currentTimeMillis()
        PrivacyStats.record("site.example", "ads.example", now + 10 * 86_400_000L)   // a clock far ahead: dropped once it is back
        for (i in 40 downTo 0) PrivacyStats.record("site.example", "ads.example", now - i * 86_400_000L)
        PrivacyStats.record(null, "x y", now)
        val all = PrivacyStats.decode(PrivacyStats.encode(PrivacyStats.decode("""{"20260101":{"n":3,"t":{"a.example":3,"bad host":1}},"bogus":{},"19990101":{"n":1}}""")))
        assertEquals(setOf(day(2026, 1, 1)), all.keys)
        assertEquals(mapOf("a.example" to 3), all[day(2026, 1, 1)]!!.trackers)
        val r = PrivacyStats.report(now)
        assertTrue(r.thisWeek in 7..8)
        PrivacyStats.clear()
        assertEquals(0, PrivacyStats.report(now).thisWeek)
    }

    // ---- search shortcuts ----

    @Test fun shortcuts_at_either_end() {
        assertEquals("https://en.wikipedia.org/w/index.php?search=istanbul", Bangs.match("!w istanbul")?.url)
        assertEquals("https://en.wikipedia.org/w/index.php?search=istanbul", Bangs.match("istanbul !w")?.url)
        assertEquals("https://www.youtube.com/results?search_query=lo-fi%20beats", Bangs.match("!YT lo-fi beats")?.url)
        assertEquals("https://en.wikipedia.org/", Bangs.match("!w")?.url)                         // no words: the site
        assertNull(Bangs.match("hello world"))
        assertNull(Bangs.match("hello !nope"))
        assertNull(Bangs.match("!"))
        assertNull(Bangs.match("why ! is it"))
        assertNull(Bangs.match("C# vs !important css"))                                           // "!important" isn't a shortcut
        assertEquals("C%23%20%26%20%C3%A7%2Bx", Bangs.match("!g C# & ç+x")!!.url.substringAfter("q="))
        Bangs.lang = "tr"
        assertTrue(Bangs.match("!w ankara")!!.url.startsWith("https://tr.wikipedia.org/"))
        assertTrue(Bangs.match("!lt tarkan")!!.url.startsWith("https://yilansoft.com/liquidtube/webplayer/search?q="))
    }

    @Test fun your_own_shortcuts() {
        val raw = Bangs.encode(listOf(Bang("rec", "Recipes", "https://recipes.example/s?q=%s"), Bang("w", "Mine", "https://mine.example/?q=%s")))
        Bangs.custom = Bangs.decode(raw)
        assertEquals("https://recipes.example/s?q=simit", Bangs.match("!rec simit")?.url)
        assertEquals("https://mine.example/?q=x", Bangs.match("!w x")?.url)                       // yours win
        val bad = """[{"k":"js","u":"javascript:alert('%s')"},{"k":"no s","u":"https://a.example/%s"},{"k":"nos","u":"https://a.example/"},
            {"k":"data","u":"data:text/html,%s"},{"k":"ok","u":"https://ok.example/?q=%s"},{"k":"ok","u":"https://dup.example/?q=%s"},"x",null]"""
        assertEquals(listOf("ok"), Bangs.decode(bad).map { it.keyword })
        assertEquals("https://ok.example/?q=%s", Bangs.decode(bad).single().template)
        assertTrue(Bangs.decode("garbage").isEmpty())
        assertFalse(Bangs.validTemplate("ftp://x.example/%s")); assertFalse(Bangs.validKeyword("toolongkeyword1"))
    }

    @Test fun shortcut_runs_from_the_address_bar() {
        assertEquals("https://duckduckgo.com/?q=privacy", com.example.liquidsurf.web.normalizeToUrl("!ddg privacy"))
        assertEquals("https://example.com/a!w", com.example.liquidsurf.web.normalizeToUrl("https://example.com/a!w"))
    }

    // ---- Reader ----

    @Test fun reader_look_is_clamped_and_written_safely() {
        val l = ReaderLook(font = 9, size = 999, theme = 7, width = -3, spacing = 5).clamped()
        assertEquals(ReaderLook(2, 160, 2, 0, 2), l)
        assertEquals(160, ReaderLook.step(160, 1))                                                   // 160 is the top
        assertEquals(80, ReaderLook.step(80, -1))
        val css = ReaderLook(theme = 1).css(darkApp = true)
        assertTrue(css.contains("#f4ecd8")); assertTrue(css.contains("font-size:17.0px"))
        assertTrue(ReaderLook().css(darkApp = true).contains("#121212"))                          // follows the app when unset
        assertTrue(ReaderLook().css(darkApp = false).contains("#ffffff"))
        assertTrue(ReaderLook(size = 120).css(false).contains("20.4px"))
        assertFalse(ReaderLook().applyJs(false).contains("</"))
    }

    // ---- highlights ----

    private fun h(text: String, pre: String = "", suf: String = "", url: String = "https://a.example/p") =
        Highlight("id1", url, text, pre, suf, 0, "", 1L)

    @Test fun anchoring_finds_the_right_one_of_many() {
        val page = "The cat sat. Later the cat ran away. Then the cat slept."
        assertEquals(page.indexOf("cat ran") until page.indexOf("cat ran") + 3, Highlights.anchor(page, h("cat", "Later the ", " ran away")))
        assertEquals(page.lastIndexOf("cat") until page.lastIndexOf("cat") + 3, Highlights.anchor(page, h("cat", "Then the ", " slept")))
        assertEquals(4 until 7, Highlights.anchor(page, h("cat")))                                   // no context: the first
        assertNull(Highlights.anchor(page, h("dog")))
        assertNull(Highlights.anchor(page, h("   ")))
    }

    @Test fun anchoring_survives_white_space_and_small_edits() {
        val saved = h("straddling the\n Bosphorus", "largest city in Turkey, ", " strait between")
        val page = "Istanbul is the largest   city in Turkey,\nstraddling  the Bosphorus strait between Europe and Asia."
        assertNotNull(Highlights.anchor(page, saved))
        val edited = "Istanbul, the biggest city, straddling the Bosphorus strait between Europe and Asia."
        assertNotNull(Highlights.anchor(edited, saved))                                              // context changed, words still there
    }

    @Test fun highlight_records_are_checked() {
        assertNull(Highlights.clean(h("x")))                                                          // too short
        assertNull(Highlights.clean(h("ok text", url = "javascript:alert(1)")))
        assertNull(Highlights.clean(h("a".repeat(1001))))
        val c = Highlights.clean(Highlight("id", "https://A.example/p/#frag", " words ", "p".repeat(100), "s".repeat(100), 9, "n".repeat(3000), 5))!!
        assertEquals("https://a.example/p", c.url); assertEquals("words", c.text)
        assertEquals(32, c.prefix.length); assertEquals(32, c.suffix.length); assertEquals(3, c.color); assertEquals(2000, c.note.length)
        assertEquals("https://a.example:8080/x", Highlights.pageKey("https://a.example:8080/x/#y"))
        assertEquals("https://a.example", Highlights.pageKey("https://A.EXAMPLE/"))
    }

    @Test fun highlights_sync_both_ways_and_survive_a_dropped_kind() {
        com.example.liquidsurf.data.BrowserStore(app)
        Highlights.all.clear()
        val v = Highlights.value(Highlight("k1", "https://a.example/p", "some words", "", "", 2, "note", 9))
        assertEquals(setOf("u", "x", "p", "s", "c", "n", "t"), v.keys().asSequence().toSet())
        Highlights.applySync(listOf(JSONObject().put("kind", Highlights.KIND).put("key", "k1").put("value", v)))
        assertEquals(1, Highlights.all.size)
        Highlights.applySync(listOf(JSONObject().put("kind", Highlights.KIND).put("key", "k2").put("value", JSONObject().put("u", "javascript:x").put("x", "words"))))
        assertEquals(1, Highlights.all.size)                                                          // a bad record is skipped
        Highlights.applySync(listOf(JSONObject().put("kind", Highlights.KIND).put("key", "k1").put("deleted", true)))
        assertTrue(Highlights.all.isEmpty())
        // Nothing from the server (it dropped the kind): what is here stays.
        Highlights.add(Highlight("k3", "https://a.example/p", "kept here", "", "", 0, "", 1))
        Highlights.applySync(emptyList())
        assertEquals(1, Highlights.all.size)
        Highlights.all.clear()
    }

    @Test fun page_messages() {
        assertEquals(HighlightJs.Message.Nothing, HighlightJs.parse("""{"t":"none"}"""))
        assertEquals(HighlightJs.Message.Tapped("abc"), HighlightJs.parse("""{"t":"tap","id":"abc"}"""))
        assertNull(HighlightJs.parse("""{"t":"tap","id":""}"""))
        val s = HighlightJs.parse("""{"t":"sel","x":"hello world","p":"${"a".repeat(50)}","s":"b","l":10,"top":20,"w":30,"h":10,"vw":400}""") as HighlightJs.Message.Selected
        assertEquals(32, s.s.prefix.length)
        assertNull(HighlightJs.parse("""{"t":"sel","x":"a"}"""))
        assertNull(HighlightJs.parse("not json")); assertNull(HighlightJs.parse(null))
        assertFalse(HighlightJs.apply(listOf(Highlight("i", "https://a.example", "it's \"quoted\" </script>", "", "", 1, "", 1))).contains("</script>"))
    }

    @Test fun pop_goes_under_the_selection_or_above_it() {
        val s = HighlightJs.Selection("x", "", "", left = 100f, top = 100f, width = 50f, height = 20f, viewport = 400f)
        val (x, y) = popPlace(s, scale = 2.5f, pageTop = 80f, screenW = 1000f, limitY = 2000f, popW = 300f, popH = 100f, gap = 10f)
        assertEquals(80f + 120f * 2.5f + 10f, y)
        assertEquals(125f * 2.5f - 150f, x)
        val low = s.copy(top = 760f)
        val (_, y2) = popPlace(low, 2.5f, 80f, 1000f, 2000f, 300f, 100f, 10f)
        assertEquals(80f + 760f * 2.5f - 10f - 100f, y2)                                              // above when no room below
        val edge = s.copy(left = 0f, width = 4f)
        assertEquals(10f, popPlace(edge, 2.5f, 80f, 1000f, 2000f, 300f, 100f, 10f).first)              // kept on screen
    }
}
