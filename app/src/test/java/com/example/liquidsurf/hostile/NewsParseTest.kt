package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.NewsItem
import com.example.liquidsurf.data.NewsProvider
import com.example.liquidsurf.data.NewsProviders
import com.example.liquidsurf.data.NewsRepo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.TimeZone

/** The feed parser, fed the shapes the real providers send (no network: the private parser is called directly). */
@RunWith(RobolectricTestRunner::class)
class NewsParseTest {
    private val bbc = NewsProviders.byId("bbc")!!

    @Suppress("UNCHECKED_CAST")
    private fun parse(xml: String, provider: NewsProvider = bbc): List<NewsItem> {
        val m = NewsRepo::class.java.getDeclaredMethod("parse", java.io.InputStream::class.java, NewsProvider::class.java)
        m.isAccessible = true
        return try { m.invoke(NewsRepo, xml.byteInputStream(), provider) as List<NewsItem> }
        catch (e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
    }

    private fun rss(items: String, extraNs: String = "") = """<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:atom="http://www.w3.org/2005/Atom" $extraNs>
<channel><title>Feed title</title><link>https://feed.example/</link>
<atom:link href="https://feed.example/rss" rel="self" type="application/rss+xml"/>
$items
</channel></rss>"""

    @Test fun plainRssItem() {
        val out = parse(rss("<item><title>Hello world</title><link>https://a.example/1</link><pubDate>Sat, 13 Dec 2026 10:00:00 GMT</pubDate></item>"))
        assertEquals(1, out.size)
        assertEquals("Hello world", out[0].title)
        assertEquals("https://a.example/1", out[0].link)
        assertEquals("BBC", out[0].source)
        assertEquals("https://www.bbc.com", out[0].sourceUrl)
        assertEquals(1797156000000L, out[0].time)
    }

    @Test fun channelTitleIsNotAStory() {
        assertTrue(parse(rss("")).isEmpty())
    }

    @Test fun googleNewsSourceIsCutFromTheTitle() {
        val out = parse(rss("""<item><title>Big news - Example Times</title><link>https://news.google.com/x</link>
            <source url="https://times.example">Example Times</source></item>"""))
        assertEquals("Big news", out[0].title)
        assertEquals("Example Times", out[0].source)
        assertEquals("https://times.example", out[0].sourceUrl)
    }

    @Test fun itemsWithoutTitleOrLinkAreDropped() {
        val out = parse(rss("<item><title>  </title><link>https://x</link></item><item><title>T</title><link></link></item><item><title>Ok</title><link>https://ok</link></item>"))
        assertEquals(listOf("Ok"), out.map { it.title })
    }

    @Test fun enclosurePictureIsKept() {
        val out = parse(rss("""<item><title>T</title><link>https://l</link><enclosure url="https://img.example/a.jpg" type="image/jpeg" length="1"/></item>"""))
        assertEquals("https://img.example/a.jpg", out[0].image)
    }

    @Test fun audioEnclosureIsNotAPicture() {
        val out = parse(rss("""<item><title>T</title><link>https://l</link><enclosure url="https://cdn.example/a.mp3" type="audio/mpeg"/></item>"""))
        assertEquals("", out[0].image)
    }

    @Test fun nonHttpPictureIsIgnored() {
        val out = parse(rss("""<item><title>T</title><link>https://l</link><enclosure url="javascript:alert(1)" type="image/png"/></item>"""))
        assertEquals("", out[0].image)
    }

    @Test fun isoDateWithZone() {
        val out = parse(rss("<item><title>T</title><link>https://l</link><pubDate>2026-12-13T10:00:00+01:00</pubDate></item>"))
        assertEquals(1797152400000L, out[0].time)
    }

    @Test fun unreadableDateIsZeroNotACrash() {
        val out = parse(rss("<item><title>T</title><link>https://l</link><pubDate>yesterday-ish</pubDate></item>"))
        assertEquals(0L, out[0].time)
    }

    @Test fun rfc822NumericZone() {
        val out = parse(rss("<item><title>T</title><link>https://l</link><pubDate>Sat, 13 Dec 2026 13:00:00 +0300</pubDate></item>"))
        assertEquals(1797156000000L, out[0].time)
    }

    @Test fun datesDoNotDependOnThePhoneTimeZone() {
        val before = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
            val a = parse(rss("<item><title>T</title><link>https://l</link><pubDate>Sat, 13 Dec 2026 10:00:00 GMT</pubDate></item>"))[0].time
            TimeZone.setDefault(TimeZone.getTimeZone("America/Adak"))
            val b = parse(rss("<item><title>T</title><link>https://l</link><pubDate>Sat, 13 Dec 2026 10:00:00 GMT</pubDate></item>"))[0].time
            assertEquals(a, b)
        } finally { TimeZone.setDefault(before) }
    }

    @Test fun entitiesAndCdataInTitles() {
        val out = parse(rss("<item><title><![CDATA[Tom & Jerry <3]]></title><link>https://l?a=1&amp;b=2</link></item>"))
        assertEquals("Tom & Jerry <3", out[0].title)
        assertEquals("https://l?a=1&b=2", out[0].link)
    }

    @Test fun manyItemsKeepTheirOrder() {
        val items = (1..300).joinToString("") { "<item><title>N$it</title><link>https://l/$it</link></item>" }
        val out = parse(rss(items))
        assertEquals(300, out.size)
        assertEquals("N1", out.first().title); assertEquals("N300", out.last().title)
    }

    @Test fun truncatedXmlGivesNoHalfStory() {
        // A cut-off download: the unfinished item must not appear (load() also wraps this in runCatching).
        val out = runCatching { parse("<rss><channel><item><title>T</title><link>https://l</link>") }.getOrDefault(emptyList())
        assertTrue(out.isEmpty())
    }

    @Test fun garbageIsAnErrorOrNothing() {
        val out = runCatching { parse("this is not xml <<<>>>") }.getOrDefault(emptyList())
        assertTrue(out.isEmpty())
    }

    // ---------------------------------------------------------------- findings

    /** Android's Xml.newPullParser() processes namespaces, so "dc:date" arrives as "date": DW stories have no time. */
    @Test fun bug_dcDateOfDeutscheWelleIsRead() {
        val out = parse(rss("<item><title>T</title><link>https://l</link><dc:date>2026-12-13T10:00:00Z</dc:date></item>"))
        assertNotEquals(0L, out[0].time)
    }

    @Test fun bug_mediaThumbnailOfBbcIsRead() {
        val out = parse(rss("""<item><title>T</title><link>https://l</link><media:thumbnail width="240" height="135" url="https://ichef.bbci.co.uk/x.jpg"/></item>"""))
        assertEquals("https://ichef.bbci.co.uk/x.jpg", out[0].image)
    }

    @Test fun bug_mediaContentOfElPaisIsRead() {
        val out = parse(rss("""<item><title>T</title><link>https://l</link><media:content url="https://imagenes.elpais.com/x.jpg" medium="image" type="image/jpeg"/></item>"""))
        assertEquals("https://imagenes.elpais.com/x.jpg", out[0].image)
    }

    @Test fun bug_mediaTitleDoesNotReplaceTheHeadline() {
        val out = parse(rss("""<item><title>Real headline</title><link>https://l</link>
            <media:content url="https://i/x.jpg" medium="image"><media:title>Photo: someone</media:title></media:content></item>"""))
        assertEquals("Real headline", out[0].title)
    }

    @Test fun bug_atomLinkInsideItemDoesNotEraseTheLink() {
        val out = parse(rss("""<item><title>T</title><link>https://story</link><atom:link href="https://other" rel="related"/></item>"""))
        assertEquals("https://story", out.single().link)
    }

    @Test fun bug_nonWebLinksAreDropped() {
        val out = parse(rss("<item><title>T</title><link>javascript:alert(document.cookie)</link></item>"))
        assertTrue(out.isEmpty())
    }

    @Test fun bug_isoDateWithMillis() {
        val out = parse(rss("<item><title>T</title><link>https://l</link><pubDate>2026-12-13T10:00:00.000Z</pubDate></item>"))
        assertEquals(1797156000000L, out[0].time)
    }

    @Test fun bug_rfc822ColonZone() {
        val out = parse(rss("<item><title>T</title><link>https://l</link><pubDate>Sat, 13 Dec 2026 13:00:00 +03:00</pubDate></item>"))
        assertEquals(1797156000000L, out[0].time)
    }
}
