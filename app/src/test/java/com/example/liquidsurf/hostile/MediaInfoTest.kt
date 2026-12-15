package com.example.liquidsurf.hostile

import com.example.liquidsurf.web.Artwork
import com.example.liquidsurf.web.MediaInfos
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Next-5: what the media notification, lock screen and picture-in-picture show, and its fallbacks. */
@RunWith(RobolectricTestRunner::class)
class MediaInfoTest {

    private fun page(vararg kv: Pair<String, Any>): String = JSONObject().apply { kv.forEach { (k, v) -> put(k, v) } }.toString()
    private fun arts(vararg a: Pair<String, String>) = JSONArray().apply { a.forEach { (s, z) -> put(JSONObject().put("s", s).put("z", z)) } }

    @Test fun site_metadata_comes_first() {
        val raw = page("t" to "Anti-Hero", "a" to "Taylor Swift", "al" to "Midnights",
            "art" to arts("https://i.yt/96.jpg" to "96x96", "https://i.yt/512.jpg" to "512x512", "https://i.yt/256.jpg" to "256x256"),
            "mt" to "element title", "og" to "OG", "dt" to "Doc - YouTube", "ogi" to "https://og/x.jpg", "host" to "m.youtube.com",
            "p" to true, "pos" to 12.5, "d" to 200.0, "h" to JSONArray(listOf("play", "pause", "nexttrack")))
        val i = MediaInfos.choose(raw, private = false)!!
        assertEquals("Anti-Hero", i.title); assertEquals("Taylor Swift", i.artist); assertEquals("Midnights", i.album)
        assertEquals("https://i.yt/512.jpg", i.artwork)
        assertEquals(12.5f, i.position, 0f); assertEquals(200f, i.duration, 0f); assertTrue(i.playing)
        assertTrue(i.hasNext); assertFalse(i.hasPrev)
    }

    @Test fun fallbacks_in_order() {
        // No metadata: the element's title, then og:title, then the page title, then the host; site name as artist.
        assertEquals("Clip", MediaInfos.choose(page("mt" to "Clip", "og" to "OG", "dt" to "Doc", "host" to "www.ex.com"), false)!!.title)
        assertEquals("OG", MediaInfos.choose(page("og" to "OG", "dt" to "Doc", "host" to "ex.com"), false)!!.title)
        val d = MediaInfos.choose(page("dt" to "Doc", "host" to "www.ex.com"), false)!!
        assertEquals("Doc", d.title); assertEquals("ex.com", d.artist)
        assertEquals("ex.com", MediaInfos.choose(page("host" to "ex.com"), false)!!.title)
        assertEquals("Example Radio", MediaInfos.choose(page("dt" to "Doc", "site" to "Example Radio", "host" to "ex.com"), false)!!.artist)
        // Metadata with a title but no artist: the site's name.
        assertEquals("ex.com", MediaInfos.choose(page("t" to "Ep 1", "host" to "ex.com"), false)!!.artist)
        // Album only with the site's own metadata.
        assertEquals("", MediaInfos.choose(page("al" to "A", "dt" to "Doc", "host" to "ex.com"), false)!!.album)
    }

    @Test fun artwork_fallbacks() {
        fun art(vararg kv: Pair<String, Any>) = MediaInfos.choose(page("host" to "ex.com", *kv), false)!!.artwork
        assertEquals("https://og/i.jpg", art("ogi" to "https://og/i.jpg", "poster" to "https://p.jpg"))
        assertEquals("https://p.jpg", art("poster" to "https://p.jpg", "icons" to arts("https://ex.com/192.png" to "192x192")))
        assertEquals("https://ex.com/192.png", art("icons" to arts("https://ex.com/16.png" to "16x16", "https://ex.com/192.png" to "192x192")))
        assertEquals("", art("icons" to arts("https://ex.com/16.png" to "16x16", "https://ex.com/32.png" to "32x32")))   // too small: our icon
        assertEquals("", art("ogi" to "data:image/png;base64,xx"))       // never data: or javascript: pictures
        assertEquals("", art("ogi" to "javascript:alert(1)"))
        assertEquals("https://ok.jpg", art("art" to arts("javascript:x" to "999x999", "https://ok.jpg" to "")))
    }

    @Test fun private_tabs_say_nothing() {
        val i = MediaInfos.choose(page("t" to "Secret song", "a" to "Who", "art" to arts("https://x/1.jpg" to "512x512"), "host" to "ex.com", "p" to true), true)!!
        assertEquals(MediaInfos.PRIVATE_TITLE, i.title); assertEquals("", i.artist); assertEquals("", i.artwork); assertEquals("", i.album)
        assertTrue(i.private); assertTrue(i.playing)
    }

    @Test fun hostile_input() {
        assertNull(MediaInfos.choose(null, false)); assertNull(MediaInfos.choose("null", false)); assertNull(MediaInfos.choose("junk", false))
        val quoted = JSONArray(listOf(page("t" to "Q", "host" to "ex.com"))).toString().removePrefix("[").removeSuffix("]")
        assertEquals("Q", MediaInfos.choose(quoted, false)!!.title)       // evaluateJavascript returns a quoted string
        val i = MediaInfos.choose(page("t" to "x".repeat(5000), "pos" to -3, "d" to "NaN", "host" to "ex.com"), false)!!
        assertEquals(300, i.title.length); assertEquals(0f, i.position, 0f); assertEquals(0f, i.duration, 0f)
    }

    @Test fun sizes_and_actions() {
        assertEquals(512, MediaInfos.sizeOf("512x512")); assertEquals(128, MediaInfos.sizeOf("96x96 128X128")); assertEquals(4096, MediaInfos.sizeOf("any"))
        assertEquals(1, MediaInfos.sizeOf("")); assertEquals(100, MediaInfos.sizeOf("100x300"))
        assertEquals("", MediaInfos.bestArtwork(emptyList()))
        assertEquals("https://b", MediaInfos.bestArtwork(listOf(Artwork("https://a", "64x64"), Artwork("https://b", "any"))))
        val js = MediaInfos.actionJs("nexttrack")
        assertTrue(js.contains("H['nexttrack']")); assertTrue(js.contains("+10"))
        assertTrue(MediaInfos.actionJs("seekto", 42f).contains("currentTime=42.0"))
        assertTrue(MediaInfos.actionJs("seekto", Float.NaN).contains("currentTime=0.0"))
        // An odd action name can't break out of the script.
        val evil = MediaInfos.actionJs("play'];alert(1);//")
        assertFalse(evil.contains("alert(1)")); assertTrue(evil.contains("H['playalert']"))
    }
}

class MediaHookTest {
    @org.junit.Test fun hook_stands_in_for_the_missing_api() {
        val h = com.example.liquidsurf.web.MediaInfos.HOOK
        // WebView has no navigator.mediaSession / MediaMetadata: both are provided, then the handlers are remembered.
        org.junit.Assert.assertTrue(h.contains("window.MediaMetadata=function"))
        org.junit.Assert.assertTrue(h.contains("Navigator.prototype,'mediaSession'"))
        org.junit.Assert.assertTrue(h.indexOf("Navigator.prototype") < h.indexOf("var ms=navigator.mediaSession"))
        org.junit.Assert.assertTrue(h.contains("H[a]=f"))
        // Never twice in one page.
        org.junit.Assert.assertTrue(h.contains("ms.__lsHooked)return"))
    }
}
