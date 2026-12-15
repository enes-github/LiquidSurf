package com.example.liquidsurf.hostile

import com.example.liquidsurf.web.StoreApi
import com.example.liquidsurf.web.StoreSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Extension Store: listing parsing, the content filter, featured picks, addresses, cache freshness. */
@RunWith(RobolectricTestRunner::class)
class StoreApiTest {
    private val json = javaClass.getResource("/store/listing.json")!!.readText()

    @Test fun parses_and_filters() {
        val list = StoreApi.parseList(json)!!
        val names = list.map { it.name }
        // Adult and login-bypass scripts, ones the site flags as sensitive, and broken entries are never shown.
        assertFalse(names.any { it.contains("mature") || it.contains("NSFW") || it == "Hidden one" || it.isBlank() })
        assertTrue("Github Enhancement - High Speed Download" in names && "Sci-hub button" in names)
        val g = list.first { it.id == 412245L }
        assertEquals("X.I.U", g.author); assertEquals(904075, g.totalInstalls); assertEquals(1454, g.good)
        assertEquals("2026-09-05", g.updated); assertEquals("2020-09-30", g.created)
        // Only https code and pages: a javascript: or http address is never used.
        val dl = list.first { it.id == 9L }
        assertEquals("", dl.codeUrl); assertEquals("https://greasyfork.org/en/scripts/9", dl.pageUrl)
        assertNull(StoreApi.parseList("not json")); assertNull(StoreApi.parseList(null))
        assertEquals(emptyList<Any>(), StoreApi.parseList("[]"))
    }

    @Test fun featured_never_downloaders_or_weak() {
        val f = StoreApi.featured(StoreApi.parseList(json)!!)
        val names = f.map { it.name }
        assertEquals(listOf("Github Enhancement - High Speed Download", "GitHub Internationalization", "Sci-hub button"), names)
        // A downloader, however liked, and one with few ratings or more dislikes are not featured.
        assertFalse(names.any { it.contains("Downloader") || it.startsWith("YouTube All-in-One") })
    }

    @Test fun addresses() {
        assertEquals("https://greasyfork.org/en/scripts.json?q=dark+mode&sort=ratings", StoreApi.searchUrl("  dark mode ", StoreSort.TOP))
        assertEquals("https://greasyfork.org/en/scripts.json?q=a%26sort%3Dx&page=2", StoreApi.searchUrl("a&sort=x", null, 2))
        assertEquals("https://greasyfork.org/en/scripts/by-site/youtube.com.json", StoreApi.siteUrl("www.YouTube.com"))
        assertEquals("https://greasyfork.org/en/scripts/by-site/evil.com.script.json?sort=created", StoreApi.siteUrl("evil.com/../<script>", StoreSort.NEW))
        assertEquals("https://greasyfork.org/en/scripts.json?sort=daily_installs", StoreApi.sortedUrl(StoreSort.POPULAR))
        assertEquals("Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130 Mobile Safari/537.36",
            StoreApi.userAgent("Mozilla/5.0 (Linux; Android 14; K; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/130 Mobile Safari/537.36"))
        assertFalse(StoreApi.userAgent("Mozilla/5.0 (Linux; Android 14) Chrome/130").contains("LiquidSurf"))
    }

    @Test fun cache_and_numbers() {
        val now = 10_000_000_000L
        assertTrue(StoreApi.fresh(now - 3600_000L, now)); assertFalse(StoreApi.fresh(now - 5 * 3600_000L, now))
        assertFalse(StoreApi.fresh(0, now)); assertFalse(StoreApi.fresh(now + 1000, now))     // clock moved back: refetch
        assertEquals("904K", StoreApi.short(904075)); assertEquals("1.2M", StoreApi.short(1_204_000)); assertEquals("1.5K", StoreApi.short(1500))
        assertEquals("903", StoreApi.short(903)); assertEquals("0", StoreApi.short(-4)); assertEquals("2M", StoreApi.short(2_000_000))
    }
}

class StoreSiteTest {
    @org.junit.Test fun site_keys_and_names() {
        org.junit.Assert.assertEquals("wikipedia.org", StoreApi.siteKey("en.wikipedia.org"))
        org.junit.Assert.assertEquals("bbc.co.uk", StoreApi.siteKey("www.bbc.co.uk"))
        org.junit.Assert.assertEquals("hurriyet.com.tr", StoreApi.siteKey("m.hurriyet.com.tr"))
        org.junit.Assert.assertEquals("youtube.com", StoreApi.siteKey("WWW.YouTube.com."))
        org.junit.Assert.assertEquals("localhost", StoreApi.siteKey("localhost"))
        org.junit.Assert.assertEquals("", StoreApi.siteKey(""))
        org.junit.Assert.assertEquals("GitHub", StoreApi.siteName("github.com")); org.junit.Assert.assertEquals("X", StoreApi.siteName("x.com"))
        org.junit.Assert.assertEquals("Example", StoreApi.siteName("example.org"))
    }
}

class StoreSearchFallbackTest {
    private val pool = StoreApi.parseList(javaClass.getResource("/store/listing.json")!!.readText())!!

    @org.junit.Test fun sites_and_local_words() {
        org.junit.Assert.assertEquals("youtube.com", StoreApi.siteFor(" YouTube "))
        org.junit.Assert.assertEquals("x.com", StoreApi.siteFor("twitter"))
        org.junit.Assert.assertEquals("wikipedia.org", StoreApi.siteFor("https://en.wikipedia.org/wiki/X"))
        org.junit.Assert.assertEquals(null, StoreApi.siteFor("dark mode"))
        org.junit.Assert.assertEquals(null, StoreApi.siteFor("<script>.x"))
        val r = StoreApi.localSearch(pool, "github DOWNLOAD")
        org.junit.Assert.assertEquals(listOf("Github Enhancement - High Speed Download"), r.map { it.name })
        org.junit.Assert.assertTrue(StoreApi.localSearch(pool, "   ").isEmpty())
        org.junit.Assert.assertTrue(StoreApi.localSearch(pool, "nsfw").isEmpty())      // filtered ones never come back
    }
}
