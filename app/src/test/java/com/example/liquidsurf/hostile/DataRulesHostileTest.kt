package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.ReleaseNotes
import com.example.liquidsurf.data.SiteCookies
import com.example.liquidsurf.data.SyncRules
import com.example.liquidsurf.data.UpdateManager
import com.example.liquidsurf.data.exportBookmarksHtml
import com.example.liquidsurf.data.exportHistoryJson
import com.example.liquidsurf.data.parseBookmarksHtml
import com.example.liquidsurf.data.parseHistoryJson
import com.example.liquidsurf.data.readImport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** What the sync rules send, accept, delete and forget. */
class SyncRulesHostileTest {
    private fun L(h: String, t: Long = 0) = SyncRules.Local(h, t)
    private fun S(h: String, t: Long = 0) = SyncRules.Shadow(h, t)

    @Test fun idsRoundTripEvenWithNewlinesInTheKey() {
        val id = SyncRules.id("ls.bookmark", "a\nb")
        assertEquals("ls.bookmark", SyncRules.kindOf(id))
        assertEquals("a\nb", SyncRules.keyOf(id))
        assertEquals("", SyncRules.kindOf(SyncRules.id("", "k")))
        assertEquals("plain", SyncRules.kindOf("plain")); assertEquals("plain", SyncRules.keyOf("plain"))
    }

    @Test fun hashIsStableAndShort() {
        assertEquals(32, SyncRules.hash("").length)
        assertEquals(SyncRules.hash("ä"), SyncRules.hash("ä"))
        assertFalse(SyncRules.hash("a") == SyncRules.hash("A"))
        assertTrue(SyncRules.hash("x".repeat(1_000_000)).matches(Regex("[0-9a-f]{32}")))
    }


    @Test fun acceptsMatrix() {
        assertTrue(SyncRules.accepts(null, null))
        assertTrue(SyncRules.accepts(L("a"), null))
        assertFalse(SyncRules.accepts(null, S("a")))
        assertTrue(SyncRules.accepts(L("a"), S("a")))
        assertFalse(SyncRules.accepts(L("b"), S("a")))
    }

    @Test fun changesSendsNewAndEdited() {
        val c = SyncRules.changes(mapOf("ls.bookmark\nx" to L("1"), "ls.bookmark\ny" to L("2")), mapOf("ls.bookmark\nx" to S("1"), "ls.bookmark\ny" to S("old")), 0)
        assertEquals(listOf("ls.bookmark\ny"), c.send)
        assertTrue(c.remove.isEmpty() && c.forget.isEmpty())
    }

    @Test fun changesRemovesOnlyRemovableKinds() {
        val shadow = listOf("ls.bookmark", "ls.reading", "ls.history", "ls.favorite", "ls.pin", "ls.group", "ls.password", "ls.setting", "ls.tab", "ls.send", "ls.pair", "other")
            .associate { "$it\nk" to S("h", 10) }
        val c = SyncRules.changes(emptyMap(), shadow, 0)
        assertEquals(setOf("ls.bookmark", "ls.reading", "ls.history", "ls.favorite", "ls.pin", "ls.group", "ls.password"), c.remove.map(SyncRules::kindOf).toSet())
    }

    @Test fun historyBelowTheFloorIsForgottenNotDeleted() {
        val shadow = mapOf("ls.history\nold" to S("h", 5), "ls.history\nedge" to S("h", 10), "ls.history\nnew" to S("h", 15))
        val c = SyncRules.changes(emptyMap(), shadow, historyFloor = 10)
        assertEquals(listOf("ls.history\nold"), c.forget)
        assertEquals(setOf("ls.history\nedge", "ls.history\nnew"), c.remove.toSet())
    }

    @Test fun floorDoesNotAffectOtherKinds() {
        val c = SyncRules.changes(emptyMap(), mapOf("ls.bookmark\nb" to S("h", 1)), historyFloor = Long.MAX_VALUE)
        assertEquals(listOf("ls.bookmark\nb"), c.remove)
    }

    @Test fun nothingToDoGivesEmpty() {
        val c = SyncRules.changes(emptyMap(), emptyMap(), 0)
        assertTrue(c.send.isEmpty() && c.remove.isEmpty() && c.forget.isEmpty())
    }

    @Test fun hugeInputs() {
        val local = (0 until 50_000).associate { "ls.history\n$it" to L("h$it", it.toLong()) }
        val shadow = (25_000 until 75_000).associate { "ls.history\n$it" to S("h$it", it.toLong()) }
        val c = SyncRules.changes(local, shadow, historyFloor = 60_000)
        assertEquals(25_000, c.send.size)
        assertEquals(25_000, c.remove.size + c.forget.size)
        assertEquals(10_000, c.forget.size)
    }
}

/** Which sites' cookies a "clear the last hour" touches, and the deleting lines. */
class SiteCookiesHostileTest {
    private fun h(url: String, t: Long) = HistoryEntry(url, "", t)

    @Test fun hostsInRangePlusOpenPages() {
        val hist = listOf(h("https://A.com/x", 100), h("https://b.com", 50), h("https://a.com/y", 120), h("about:blank", 130), h("not a url", 130))
        assertEquals(linkedSetOf("a.com", "open.com"), SiteCookies.hostsSince(hist, 100, listOf("https://open.com/z", "", "garbage")))
        assertEquals(setOf("a.com", "b.com"), SiteCookies.hostsSince(hist, 0))
        assertEquals(setOf("a.com", "b.com"), SiteCookies.hostsSince(hist, -1))
    }

    @Test fun visitsFromTheFutureCountAsInRange() {
        assertEquals(setOf("f.com"), SiteCookies.hostsSince(listOf(h("https://f.com", Long.MAX_VALUE)), 1000))
    }

    @Test fun hostOfVarious() {
        assertEquals("a.com", SiteCookies.hostOf("https://user:pw@A.COM:8080/x?y#z"))
        assertNull(SiteCookies.hostOf("mailto:x@y.com"))
        assertNull(SiteCookies.hostOf("https://"))
        assertNull(SiteCookies.hostOf(""))
        assertNull(SiteCookies.hostOf("https://bad host/"))
    }

    @Test fun bug_underscoreHostIsCleared() {
        assertEquals("my_site.example.com", SiteCookies.hostOf("https://my_site.example.com/"))
    }

    @Test fun bug_unicodeHostIsCleared() {
        assertEquals("xn--bcher-kva.de", SiteCookies.hostOf("https://bücher.de/"))   // as the engine files its cookies
    }

    @Test fun bug_looseAddressStillGivesItsHost() {
        assertEquals("a.com", SiteCookies.hostOf("https://a.com/search?q=a|b"))
        assertEquals("a.com", SiteCookies.hostOf("https://a.com/100%"))
    }

    @Test fun expiryLines() {
        val out = SiteCookies.expiries(listOf(
            "sid=abc; domain=.example.com; path=/; secure; httponly",
            "pref=1; Domain=www.example.com; Path=/app",
            "__Host-id=9; path=/",
            "__Secure-x=1",
            "=nameless; path=/",
            "",
            "   ",
            "eq=a=b=c",
        ))
        assertEquals(listOf(
            "sid=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Domain=.example.com; Secure",
            "pref=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/app",
            "__Host-id=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Secure",
            "__Secure-x=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Secure",
            "eq=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/",
        ), out)
    }

    @Test fun attributeNamesThatOnlyStartLikeOthersAreNotMistaken() {
        val out = SiteCookies.expiries(listOf("a=1; Pathological=x; Domainy=.bad.com"))
        assertEquals(listOf("a=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/"), out)
    }


}

/** Version strings from GitHub releases. */
class VersionHostileTest {
    @Test fun ordering() {
        assertTrue(UpdateManager.isNewer("1.5.10", "1.5.9"))
        assertFalse(UpdateManager.isNewer("1.5.9", "1.5.10"))
        assertTrue(UpdateManager.isNewer("v2", "1.99.99"))
        assertFalse(UpdateManager.isNewer("1.5", "1.5.0"))
        assertFalse(UpdateManager.isNewer("1.5.0", "1.5"))
        assertTrue(UpdateManager.isNewer("1.5.0.1", "1.5"))
        assertFalse(UpdateManager.isNewer("", ""))
        assertFalse(UpdateManager.isNewer("garbage", "1.0"))
        assertTrue(UpdateManager.isNewer("1.0", "garbage"))
        assertFalse(UpdateManager.isNewer("v01.05.02", "1.5.2"))
        assertTrue(UpdateManager.isNewer("release-1.6.0", "1.5.2"))
    }

    @Test fun bug_preReleaseIsOlderThanTheRelease() {
        assertFalse(UpdateManager.isNewer("1.6.0-beta.1", "1.6.0"))
        assertTrue(UpdateManager.isNewer("1.6.0", "1.6.0-rc2"))
    }

    @Test fun bug_longNumbersDoNotThrow() {
        assertTrue(UpdateManager.isNewer("v20261213000000", "1.5.2"))
    }

    @Test fun nonAsciiDigitsAreNotNumbers() {
        // "\d" in Kotlin's regex is ASCII only by default, and toInt() refuses other digits anyway.
        assertFalse(UpdateManager.isNewer("١.٩", "1.5"))
    }
}

/** Picking the language part of release notes. */
class ReleaseNotesHostileTest {
    @Test fun markersInAnyCaseAndSpacing() {
        val body = "<!--lang:EN-->Hello<!--   lang:tr   -->Merhaba"
        assertEquals("Merhaba", ReleaseNotes.forLanguage(body, "TR-tr"))
        assertEquals("Hello", ReleaseNotes.forLanguage(body, "en"))
        assertEquals("Hello", ReleaseNotes.forLanguage(body, "fr"))
    }

    @Test fun textBeforeTheFirstMarkerIsDropped() {
        assertEquals("Hi", ReleaseNotes.forLanguage("preamble\n<!-- lang:en -->Hi", "en"))
    }

    @Test fun noEnglishFallsBackToTheFirstPart() {
        assertEquals("Hallo", ReleaseNotes.forLanguage("<!-- lang:de -->Hallo<!-- lang:es -->Hola", "tr"))
    }

    @Test fun emptyAndBlankBodies() {
        assertEquals("", ReleaseNotes.forLanguage("", "en"))
        assertEquals("", ReleaseNotes.forLanguage("   \n\n", "tr"))
        assertEquals("", ReleaseNotes.forLanguage("<!-- lang:en -->", "en"))
    }

    @Test fun markdownIsFlattened() {
        val out = ReleaseNotes.forLanguage("## Title\n- **Bold** item\n* [link](https://x)\n\n\n\n**Full Changelog**: https://x", "en")
        assertEquals("Title\n• Bold item\n• link", out)
    }

    @Test fun duplicateLanguageMarkerKeepsTheLast() {
        assertEquals("second", ReleaseNotes.forLanguage("<!-- lang:en -->first<!-- lang:en -->second", "en"))
    }

    @Test fun oldStyleSections() {
        val body = "## What's new\n- A\n## Yenilikler\n- B\n## Neuigkeiten\n- C\n## Novedades\n- D"
        assertEquals("• B", ReleaseNotes.forLanguage(body, "tr"))
        assertEquals("• C", ReleaseNotes.forLanguage(body, "de"))
        assertEquals("• D", ReleaseNotes.forLanguage(body, "es"))
        assertEquals("• A", ReleaseNotes.forLanguage(body, "en"))
    }

    @Test fun bug_englishHeadingWithNeuIsNotGerman() {
        val body = "## Neural search\n- English text\n## Neuigkeiten\n- Deutscher Text"
        assertEquals("• Deutscher Text", ReleaseNotes.forLanguage(body, "de"))
    }

    @Test fun languageCodeShorterThanTwo() {
        assertEquals("Hi", ReleaseNotes.forLanguage("<!-- lang:en -->Hi", ""))
        assertEquals("Hi", ReleaseNotes.forLanguage("<!-- lang:en -->Hi", "e"))
    }

    @Test fun hugeBody() {
        val body = "<!-- lang:en -->" + "- line\n".repeat(50_000)
        assertTrue(ReleaseNotes.forLanguage(body, "en").startsWith("• line"))
    }
}

/** Chrome bookmarks HTML and Takeout history JSON, including archives. */
class TransferHostileTest {
    @Test fun nestedFoldersCollapseToTheOuterOne() {
        val html = """<!DOCTYPE NETSCAPE-Bookmark-file-1><DL><p>
            <DT><H3>Bookmarks bar</H3><DL><p>
              <DT><H3>Work</H3><DL><p>
                <DT><H3>Deep</H3><DL><p><DT><A HREF="https://deep.com" ADD_DATE="10">Deep</A></DL><p>
                <DT><A HREF="https://work.com">Work site</A>
              </DL><p>
              <DT><A HREF="https://top.com">Top</A>
            </DL><p></DL>"""
        val b = parseBookmarksHtml(html)
        assertEquals(listOf("https://deep.com" to "Work", "https://work.com" to "Work", "https://top.com" to null), b.map { it.url to it.folder })
        assertEquals(10_000L, b[0].time)
    }

    @Test fun onlyWebLinksAreTaken() {
        val html = """<DL><DT><A HREF="javascript:alert(1)">JS</A><DT><A HREF="file:///x">F</A><DT><A HREF="place:sort=8">P</A>
            <DT><A HREF="data:text/html,x">D</A><DT><A HREF="https://ok.com">OK</A><DT><A HREF="chrome://settings">C</A></DL>"""
        assertEquals(listOf("https://ok.com"), parseBookmarksHtml(html).map { it.url })
    }

    @Test fun entitiesAndTagsInTitles() {
        val b = parseBookmarksHtml("""<DL><DT><A HREF="https://a.com/?x=1&amp;y=2" ADD_DATE="abc">Tom &amp; <b>Jerry</b> &quot;&lt;3&gt;&quot; &#39;s</A></DL>""")
        assertEquals("https://a.com/?x=1&y=2", b[0].url)
        assertEquals("Tom & Jerry \"<3>\" 's", b[0].title)
        assertEquals(0L, b[0].time)
    }

    @Test fun emptyTitleUsesTheAddress() {
        assertEquals("https://a.com", parseBookmarksHtml("""<A HREF="https://a.com"></A>""")[0].title)
    }

    @Test fun unbalancedListsDoNotCrash() {
        parseBookmarksHtml("</DL></DL><DL><H3>x</H3>")
        parseBookmarksHtml("<A HREF=\"https://a.com\">unterminated")
        assertTrue(parseBookmarksHtml("").isEmpty())
    }

    @Test fun bug_singleQuotedHref() {
        assertEquals(1, parseBookmarksHtml("<DL><DT><A HREF='https://a.com'>A</A></DL>").size)
    }

    @Test fun bug_upperCaseSchemeIsAWebLink() {
        assertEquals(1, parseBookmarksHtml("<DL><DT><A HREF=\"HTTPS://A.COM\">A</A></DL>").size)
    }

    @Test fun bug_numericEntitiesAreDecoded() {
        assertEquals("A & B's", parseBookmarksHtml("<A HREF=\"https://a.com\">A &#38; B&#x27;s</A>")[0].title)
    }

    @Test fun exportThenImportKeepsEverything() {
        val list = listOf(Bookmark("https://a.com/?q=1&r=\"2\"", "A <b> & \"c\"", 5000, null), Bookmark("https://b.com", "B", 6000, "Work & Play"),
            Bookmark("https://c.com", "C", 7000, ""))
        val back = parseBookmarksHtml(exportBookmarksHtml(list)).associateBy { it.url }
        assertEquals(list.map { it.url }.toSet(), back.keys)
        list.forEach { b ->
            assertEquals(b.title, back.getValue(b.url).title)
            assertEquals(b.time, back.getValue(b.url).time)
            assertEquals(b.folder?.takeIf { it.isNotEmpty() }, back.getValue(b.url).folder)
        }
    }

    @Test fun bug_folderNamedBookmarksSurvivesARoundTrip() {
        val back = parseBookmarksHtml(exportBookmarksHtml(listOf(Bookmark("https://a.com", "A", 1000, "Bookmarks"))))
        assertEquals("Bookmarks", back.single().folder)
    }

    @Test fun historyFormats() {
        assertEquals(listOf(HistoryEntry("https://a.com", "A", 1_700_000_000_000L)),
            parseHistoryJson("""{"Browser History":[{"title":"A","url":"https://a.com","time_usec":1700000000000000}]}"""))
        assertEquals(listOf(HistoryEntry("https://b.com", "B", 5L)), parseHistoryJson("""[{"u":"https://b.com","t":"B","d":5}]"""))
        assertEquals(listOf(HistoryEntry("https://c.com", "", 9L)), parseHistoryJson("""{"history":[{"url":"https://c.com","time":9}]}"""))
        assertTrue(parseHistoryJson("""{"other":1}""").isEmpty())
        assertTrue(parseHistoryJson("nope").isEmpty())
        assertTrue(parseHistoryJson("[1,2,null,{},{\"url\":\"\"}]").isEmpty())
    }

    @Test fun historyExportRoundTrip() {
        val list = listOf(HistoryEntry("https://a.com", "A \"q\"", 1234L), HistoryEntry("https://b.com", "", 0L))
        assertEquals(list, parseHistoryJson(exportHistoryJson(list)))
    }

    @Test fun bug_historyImportSkipsNonWebAddresses() {
        val out = parseHistoryJson("""[{"url":"javascript:alert(1)","title":"x","time":1},{"url":"https://ok.com","time":2}]""")
        assertEquals(listOf("https://ok.com"), out.map { it.url })
    }

    @Test fun negativeAndHugeTimes() {
        val out = parseHistoryJson("""[{"url":"https://a.com","time_usec":-5000},{"url":"https://b.com","time_usec":9223372036854775807}]""")
        assertEquals(2, out.size)
    }

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { z -> files.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        return bytes.toByteArray()
    }

    @Test fun takeoutArchive() {
        val data = zip(
            "Takeout/Chrome/Bookmarks.html" to "<!DOCTYPE NETSCAPE-Bookmark-file-1><DL><DT><A HREF=\"https://a.com\">A</A></DL>",
            "Takeout/Chrome/History.json" to """{"Browser History":[{"url":"https://h.com","title":"H","time_usec":1000}]}""",
            "Takeout/Chrome/Reading List.html" to "<!DOCTYPE NETSCAPE-Bookmark-file-1><A HREF=\"https://r.com\">R</A>",
            "Takeout/Chrome/Okuma Listesi.html" to "<!DOCTYPE NETSCAPE-Bookmark-file-1><A HREF=\"https://r2.com\">R</A>",
            "Takeout/Chrome/Settings.json" to """{"urls":["https://not-history.com"]}""",
            "Takeout/Chrome/Autofill.json" to """[{"url":"https://also-not.com"}]""",
            "Takeout/Chrome/" to "",
            "Takeout/archive_browser.html" to "<html><a href=\"https://index.com\">x</a></html>",
        )
        val parsed = readImport(data.inputStream())
        assertEquals(listOf("https://a.com"), parsed.bookmarks.map { it.url })
        assertEquals(listOf("https://h.com"), parsed.history.map { it.url })
    }

    @Test fun plainFilesByContentNotName() {
        assertEquals(1, readImport("""[{"url":"https://x.com","time":1}]""".byteInputStream()).history.size)
        assertEquals(1, readImport("<DL><A HREF=\"https://x.com\">x</A></DL>".byteInputStream()).bookmarks.size)
        val empty = readImport(ByteArray(0).inputStream())
        assertTrue(empty.bookmarks.isEmpty() && empty.history.isEmpty())
        val one = readImport("P".byteInputStream())
        assertTrue(one.bookmarks.isEmpty())
    }

    @Test fun notReallyAZip() {
        val r = runCatching { readImport("PK this is not a zip".byteInputStream()) }
        assertTrue(r.isSuccess || r.exceptionOrNull() is java.io.IOException)
    }

    @Test fun bug_utf8BomJson() {
        val r = readImport(("﻿" + """[{"url":"https://x.com","time":1}]""").byteInputStream())
        // A BOM is common in files saved on Windows.
        assertEquals(1, r.history.size)
    }
}
