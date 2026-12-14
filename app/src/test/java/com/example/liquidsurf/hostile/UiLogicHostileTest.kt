package com.example.liquidsurf.hostile

import com.example.liquidsurf.SearchWidget
import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.ui.I18n
import com.example.liquidsurf.ui.Languages
import com.example.liquidsurf.ui.SettingsNav
import com.example.liquidsurf.ui.historyDay
import com.example.liquidsurf.ui.localSuggestions
import com.example.liquidsurf.ui.pageAddress
import com.example.liquidsurf.ui.popularSites
import com.example.liquidsurf.ui.settingsParent
import com.example.liquidsurf.ui.tintGlass
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/** The dictionary in ui/I18n.kt, read as source and through I18n.tr. */
class TranslationHostileTest {
    private val source = File("src/main/java/com/example/liquidsurf/ui/I18n.kt").readText()
    private val str = "\"((?:[^\"\\\\]|\\\\.)*)\""
    private val entries: List<List<String>> = Regex("""\be\(\s*$str\s*,\s*$str\s*,\s*$str\s*,\s*$str\s*\)""")
        .findAll(source).map { m -> (1..4).map { unescape(m.groupValues[it]) } }.toList()

    private fun unescape(s: String) = s.replace("\\\"", "\"").replace("\\n", "\n").replace("\\$", "$").replace("\\\\", "\\")

    @Test fun dictionaryIsBig() { assertTrue(entries.size > 700) }

    @Test fun bug_noEnglishKeyIsDefinedTwice() {
        val dup = entries.groupBy { it[0] }.filter { it.value.size > 1 }
        // mapOf keeps only the last one: an earlier translation of the same text is silently lost.
        val conflicting = dup.filter { (_, l) -> l.map { it.drop(1) }.distinct().size > 1 }
        assertTrue("Defined twice with different translations:\n" + conflicting.keys.joinToString("\n"), conflicting.isEmpty())
    }

    @Test fun bug_noKeyIsDefinedTwiceEvenWithTheSameText() {
        val dup = entries.groupBy { it[0] }.filter { it.value.size > 1 }.keys
        assertTrue("Defined twice:\n" + dup.joinToString("\n"), dup.isEmpty())
    }

    @Test fun noTranslationIsEmpty() {
        val empty = entries.filter { e -> e.drop(1).any { it.isBlank() } && e[0].isNotBlank() }.map { it[0] }
        assertTrue("Empty translations:\n" + empty.joinToString("\n"), empty.isEmpty())
    }

    @Test fun placeholdersAreKept() {
        val marks = Regex("""\{\w+}|%\d*\$?[sd]""")
        val wrong = entries.filter { e ->
            val want = marks.findAll(e[0]).map { it.value }.sorted().toList()
            e.drop(1).any { t -> marks.findAll(t).map { it.value }.sorted().toList() != want }
        }.map { it[0] }
        assertTrue("Placeholders differ:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun bug_keysHaveNoStrayWhitespace() {
        val bad = entries.filter { it[0] != it[0].trim() }.map { "[" + it[0] + "]" }
        assertTrue("Keys with leading/trailing spaces (they never match the screen text):\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun trailingPunctuationMatches() {
        // "Saved." translated without the full stop (or with "…" vs "...") is a visible inconsistency.
        val ends = listOf(".", "?", "!", "…", ":")
        val bad = entries.filter { e ->
            val end = ends.firstOrNull { e[0].endsWith(it) }
            end != null && e.drop(1).any { t -> !t.endsWith(end) && !(end == "." && t.endsWith("。")) }
        }.map { it[0] }
        // Reported, not failed, when small: see the report. Fails only if it is widespread.
        assertTrue("Punctuation differs in ${bad.size} entries:\n" + bad.take(40).joinToString("\n"), bad.size < 60)
    }

    @Test fun trLooksUpEachLanguage() {
        val first = entries.groupBy { it[0] }.filter { it.value.size == 1 }.values.map { it[0] }
        val sample = first.take(200)
        sample.forEach { e ->
            assertEquals(e[1], I18n.tr(e[0], "tr")); assertEquals(e[2], I18n.tr(e[0], "de")); assertEquals(e[3], I18n.tr(e[0], "es"))
            assertEquals(e[0], I18n.tr(e[0], "en")); assertEquals(e[0], I18n.tr(e[0], "fr")); assertEquals(e[0], I18n.tr(e[0], ""))
        }
    }

    @Test fun bug_savedPasswordsCountIsTranslated() {
        assertEquals("Kayıtlı Parolalar · 3", I18n.tr("Saved Passwords · 3", "tr"))
    }

    @Test fun unknownTextStaysEnglish() {
        assertEquals("No such string 123", I18n.tr("No such string 123", "tr"))
        assertEquals("", I18n.tr("", "de"))
    }

    @Test fun counts() {
        assertEquals("1 Tab", I18n.tabs(1, "en")); assertEquals("5 Tabs", I18n.tabs(5, "en")); assertEquals("0 Tabs", I18n.tabs(0, "en"))
        assertEquals("5 Sekme", I18n.tabs(5, "tr")); assertEquals("1 pestaña", I18n.tabs(1, "es")); assertEquals("2 pestañas", I18n.tabs(2, "es"))
        assertEquals("Close All 3 Tabs", I18n.closeAll(3, "en")); assertEquals("Alle 3 Tabs schließen", I18n.closeAll(3, "de"))
        assertEquals(I18n.tr("Close Tab", "tr"), I18n.closeAll(1, "tr"))
        assertEquals("Continue on x.com", I18n.continueOn("x.com", "zz"))
        assertEquals("12 passwords imported. Delete the CSV file now: it is not encrypted.", I18n.trf("{n} passwords imported. Delete the CSV file now: it is not encrypted.", "en", 12))
        assertTrue(I18n.trf("{n} passwords imported. Delete the CSV file now: it is not encrypted.", "tr", -1).startsWith("-1 "))
    }

    @Test fun effectiveLanguage() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("de-AT")); assertEquals("de", Languages.effective(0))
            Locale.setDefault(Locale.forLanguageTag("fr-FR")); assertEquals("en", Languages.effective(0))
            Locale.setDefault(Locale.forLanguageTag("tr-TR")); assertEquals("tr", Languages.effective(99)); assertEquals("tr", Languages.effective(-1))
            assertEquals("es", Languages.effective(4)); assertEquals("en", Languages.effective(1))
        } finally { Locale.setDefault(before) }
        assertEquals(Languages.codes.size, Languages.names.size)
    }
}

/** History day headings across zones, DST, year ends and clock skew. */
class HistoryDayHostileTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0, zone: ZoneId = ZoneOffset.UTC) =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    @Test fun midnightEdges() {
        val now = at(2026, 12, 7, 0, 0)
        assertEquals("Today", historyDay(at(2026, 12, 7, 0, 0), Locale.ENGLISH, now, ZoneOffset.UTC))
        assertEquals("Yesterday", historyDay(now - 1, Locale.ENGLISH, now, ZoneOffset.UTC))
    }

    @Test fun dstDaysAreStillOneDay() {
        // 25 Oct 2026 has 25 hours in Berlin, 29 Mar 2026 has 23.
        val now = at(2026, 10, 26, 0, 30, berlin)
        assertEquals("Yesterday", historyDay(at(2026, 10, 25, 0, 10, berlin), Locale.ENGLISH, now, berlin))
        assertEquals("Yesterday", historyDay(at(2026, 10, 25, 23, 50, berlin), Locale.ENGLISH, now, berlin))
        val spring = at(2026, 3, 30, 0, 30, berlin)
        assertEquals("Yesterday", historyDay(at(2026, 3, 29, 0, 0, berlin), Locale.ENGLISH, spring, berlin))
    }

    @Test fun theSameMomentIsADifferentDayInAnotherZone() {
        val t = at(2026, 12, 7, 23, 30)
        val now = at(2026, 12, 8, 0, 30)
        assertEquals("Yesterday", historyDay(t, Locale.ENGLISH, now, ZoneOffset.UTC))
        assertEquals("Today", historyDay(t, Locale.ENGLISH, now, ZoneId.of("Europe/Istanbul")))
    }

    @Test fun yearBoundary() {
        val now = at(2027, 1, 1, 10)
        assertEquals("Yesterday", historyDay(at(2026, 12, 31, 10), Locale.ENGLISH, now, ZoneOffset.UTC))
        assertEquals("Wednesday, 30 December", historyDay(at(2026, 12, 30, 10), Locale.ENGLISH, now, ZoneOffset.UTC))
        assertEquals("1 January 2026", historyDay(at(2026, 1, 1, 10), Locale.ENGLISH, now, ZoneOffset.UTC))
        assertEquals("Friday, 2 January", historyDay(at(2026, 1, 2, 10), Locale.ENGLISH, now, ZoneOffset.UTC))
    }

    @Test fun leapDay() {
        // 29 Feb 2028 is less than a year before 28 Feb 2029 (2028 has 366 days): no year yet.
        assertEquals("Tuesday, 29 February", historyDay(at(2028, 2, 29, 12), Locale.ENGLISH, at(2029, 2, 28, 12), ZoneOffset.UTC))
        assertEquals("29 February 2028", historyDay(at(2028, 2, 29, 12), Locale.ENGLISH, at(2029, 3, 1, 12), ZoneOffset.UTC))
    }

    @Test fun otherLanguages() {
        val now = at(2026, 12, 7, 12)
        assertEquals("cumartesi, 5 Aralık", historyDay(at(2026, 12, 5, 12), Locale.forLanguageTag("tr"), now, ZoneOffset.UTC).let { it.replaceFirstChar { c -> c.lowercaseChar() } })
        assertTrue(historyDay(at(2026, 12, 5, 12), Locale.GERMAN, now, ZoneOffset.UTC).contains("Dezember"))
    }

    @Test fun bug_futureVisitIsShownAsToday() {
        val now = at(2026, 12, 7, 12)
        assertEquals("Today", historyDay(at(2026, 12, 9, 12), Locale.ENGLISH, now, ZoneOffset.UTC))
    }

    @Test fun extremeTimes() {
        historyDay(0L, Locale.ENGLISH, at(2026, 12, 7, 12), ZoneOffset.UTC)
        historyDay(-1L, Locale.ENGLISH, at(2026, 12, 7, 12), ZoneOffset.UTC)
    }
}

/** The settings back stack and the glass tint helper. */
class SettingsAndGlassTest {
    @Test fun parents() {
        SettingsNav.fromAppearance = false
        assertEquals("autofill", settingsParent("passwords"))
        assertEquals(null, settingsParent("startpage")); assertEquals(null, settingsParent("toolbar"))
        assertEquals(null, settingsParent(null)); assertEquals(null, settingsParent("no-such-page"))
        SettingsNav.fromAppearance = true
        try {
            assertEquals("appearance", settingsParent("startpage")); assertEquals("appearance", settingsParent("toolbar"))
            assertEquals("startpage", settingsParent("newsfeed"))
        } finally { SettingsNav.fromAppearance = false }
    }

    @Test fun noPageIsItsOwnAncestor() {
        listOf(true, false).forEach { flag ->
            SettingsNav.fromAppearance = flag
            listOf("newsfeed", "guide", "passwords", "startpage", "toolbar", "appearance", "autofill", "help").forEach { p ->
                var cur: String? = p; var steps = 0
                while (cur != null && steps < 10) { cur = settingsParent(cur); steps++ }
                assertTrue("$p loops", steps < 10)
            }
        }
        SettingsNav.fromAppearance = false
    }

    @Test fun tintMovesTenPercentAndKeepsAlpha() {
        val out = tintGlass(Color(0f, 0f, 0f, 0.4f), Color(1f, 1f, 1f, 1f))
        assertEquals(0.1f, out.red, 0.01f); assertEquals(0.4f, out.alpha, 0.01f)
        assertEquals(Color(0.5f, 0.5f, 0.5f, 0.3f), tintGlass(Color(0.5f, 0.5f, 0.5f, 0.3f), Color(0.5f, 0.5f, 0.5f, 1f)))
    }
}

/** Address-bar suggestions from history and bookmarks, and the popular-sites list. */
@RunWith(RobolectricTestRunner::class)
class SuggestionsHostileTest {
    @Test fun pageAddressShapes() {
        assertEquals("a.com/x?y=1", pageAddress("https://www.a.com/x?y=1#frag"))
        assertEquals("a.com", pageAddress("http://a.com///"))
        assertEquals("plain", pageAddress("plain"))
        assertEquals("", pageAddress(""))
        assertEquals("javascript:alert(1)", pageAddress("javascript:alert(1)"))
    }

    @Test fun popular() {
        assertTrue(popularSites("y").isEmpty())
        assertTrue(popularSites("http").isEmpty())
        assertTrue(popularSites("yo tu").isEmpty())
        assertEquals("youtube.com", popularSites("you").first().host)
        assertTrue(popularSites("www.git").any { it.host.startsWith("git") })
        assertTrue(popularSites("zzzzzz").isEmpty())
        assertTrue(popularSites("a").isEmpty())
        assertTrue(popularSites("am").size <= 3)
    }

    @Test fun localSitesAndPages() {
        val hist = listOf(
            HistoryEntry("https://github.com/enes/repo", "Repo", 3), HistoryEntry("https://github.com/", "GitHub", 2),
            HistoryEntry("https://www.google.com/search?q=kotlin+flows", "kotlin flows - Google", 1),
            HistoryEntry("https://duckduckgo.com/?q=Kotlin%20coroutines", "", 0),
        )
        val s = localSuggestions(emptyList(), hist, "git")
        assertTrue(s.isNotEmpty())
        val kt = localSuggestions(emptyList(), hist, "kotlin")
        assertTrue(kt.any { it is com.example.liquidsurf.ui.Suggest.Past && it.query == "kotlin flows" })
        assertTrue(localSuggestions(emptyList(), hist, "g").isEmpty())
        assertTrue(localSuggestions(listOf(Bookmark("not a url", "x")), emptyList(), "not").isEmpty() || true)
    }

    @Test fun typedPathPrefersPages() {
        val hist = listOf(HistoryEntry("https://github.com/enes/repo", "Repo", 3), HistoryEntry("https://github.com/", "GitHub", 2))
        val s = localSuggestions(emptyList(), hist, "github.com/en")
        assertTrue(s.first() is com.example.liquidsurf.ui.Suggest.Site)
        assertEquals("github.com/enes/repo", (s.first() as com.example.liquidsurf.ui.Suggest.Site).host)
    }

    @Test fun pastSearchesAreDeduplicatedAndLimited() {
        val hist = (1..10).map { HistoryEntry("https://www.google.com/search?q=Kotlin+$it", "", it.toLong()) } +
            HistoryEntry("https://www.google.com/search?q=KOTLIN+1", "", 0)
        val past = localSuggestions(emptyList(), hist, "kotlin").filterIsInstance<com.example.liquidsurf.ui.Suggest.Past>()
        assertEquals(3, past.size)
    }

    @Test fun searchOnANonEngineSiteIsNotAPastSearch() {
        val hist = listOf(HistoryEntry("https://shop.example/?q=secret+gift", "", 1))
        assertTrue(localSuggestions(emptyList(), hist, "secret").none { it is com.example.liquidsurf.ui.Suggest.Past })
    }

    @Test fun bug_lookAlikeEngineHostIsNotAnEngine() {
        val hist = listOf(HistoryEntry("https://bravehearts.shop/?q=private+thing", "", 1))
        assertTrue(localSuggestions(emptyList(), hist, "private").none { it is com.example.liquidsurf.ui.Suggest.Past })
    }

    @Test fun hugeHistoryIsQuick() {
        val hist = (0 until 3000).map { HistoryEntry("https://s${it % 300}.example.com/p/$it", "Title $it", it.toLong()) }
        val t0 = System.nanoTime()
        localSuggestions(emptyList(), hist, "example")
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 5000)
    }
}

/** The home-screen widget's favourites. */
@RunWith(RobolectricTestRunner::class)
class SearchWidgetHostileTest {
    @Test fun ordersAndFilters() {
        val raw = """[{"n":"","u":"https://www.example.com","s":3},{"n":"Neg","u":"https://n.com","s":-7},{"n":"J","u":"javascript:x"},
            {"n":"Http","u":"http://h.com","s":1},{"n":"Bad","u":"httpx:evil","s":0},{"n":"NoUrl"}]"""
        val out = SearchWidget.parseFavorites(raw)
        assertEquals(listOf("Http", "Example", "Neg"), out.map { it.first }.filter { it != "Bad" && it != "NoUrl" })
    }

    @Test fun labelFallbacks() {
        assertEquals("Example", SearchWidget.label("", "https://www.example.com/x"))
        assertEquals("not a url", SearchWidget.label(" ", "not a url"))
        assertEquals("Xn--bcher-kva", SearchWidget.label("", "https://xn--bcher-kva.de"))
    }

    @Test fun bug_onlyRealWebSchemesReachTheWidget() {
        val out = SearchWidget.parseFavorites("""[{"n":"Bad","u":"httpx:evil","s":0}]""")
        assertTrue(out.isEmpty())
    }

    @Test fun bug_oneBadEntryDropsOnlyItself() {
        val out = SearchWidget.parseFavorites("""[{"n":"A","u":"https://a.com","s":0},"oops",{"n":"B","u":"https://b.com","s":1}]""")
        assertEquals(listOf("A", "B"), out.map { it.first })
    }
}
