package com.example.liquidsurf.hostile

import com.example.liquidsurf.web.MediaInfos
import com.example.liquidsurf.web.YouTubeChannel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Next-6: the YouTube notification's second line is the channel, read from a saved m.youtube.com page snippet. */
@RunWith(RobolectricTestRunner::class)
class YouTubeChannelTest {
    private val snippet = javaClass.getResource("/youtube/m-watch-microdata.html")!!.readText()

    @Test fun channel_from_the_saved_page() {
        assertEquals("Rick Astley", YouTubeChannel.read(snippet, "dQw4w9WgXcQ"))
    }

    @Test fun stale_or_missing_details_give_nothing() {
        assertNull(YouTubeChannel.read(snippet, "otherVideo1"))        // the site moved on to another video
        assertNull(YouTubeChannel.read(snippet, ""))
        assertNull(YouTubeChannel.read("", "dQw4w9WgXcQ"))
        assertNull(YouTubeChannel.read("<div>nothing here</div>", "dQw4w9WgXcQ"))
        assertNull(YouTubeChannel.read(snippet.replace("content=\"Rick Astley\"", "content=\"  \""), "dQw4w9WgXcQ"))
        // The video's own name is never taken for the channel.
        assertNull(YouTubeChannel.read(snippet.substringBefore("<span itemprop=\"author\""), "dQw4w9WgXcQ"))
    }

    @Test fun entities_and_length() {
        val s = snippet.replace("content=\"Rick Astley\"", "content=\"Tom &amp; Jerry &quot;Official&quot;\"")
        assertEquals("Tom & Jerry \"Official\"", YouTubeChannel.read(s, "dQw4w9WgXcQ"))
        assertEquals(120, YouTubeChannel.read(snippet.replace("content=\"Rick Astley\"", "content=\"${"x".repeat(500)}\""), "dQw4w9WgXcQ")!!.length)
    }

    @Test fun notification_uses_it_with_youtube_as_fallback() {
        fun page(v: String) = JSONObject().put("og", "Rick Astley - Never Gonna Give You Up").put("site", "YouTube").put("host", "m.youtube.com")
            .put("yt", snippet).put("v", v).toString()
        assertEquals("Rick Astley", MediaInfos.choose(page("dQw4w9WgXcQ"), false)!!.artist)
        assertEquals("YouTube", MediaInfos.choose(page("another"), false)!!.artist)
        // Only on YouTube, and never in a private tab.
        val other = JSONObject().put("dt", "Clip").put("host", "example.com").put("yt", snippet).put("v", "dQw4w9WgXcQ").toString()
        assertEquals("example.com", MediaInfos.choose(other, false)!!.artist)
        assertEquals("", MediaInfos.choose(page("dQw4w9WgXcQ"), true)!!.artist)
    }
}

/** Next-6: links from other apps that only install something open no tab. */
class InstallLinkTest {
    @Test fun which_links_go_straight_to_the_install_card() {
        org.junit.Assert.assertTrue(com.example.liquidsurf.web.UserScripts.isScriptUrl("https://greasyfork.org/scripts/1/code/x.user.js"))
        org.junit.Assert.assertTrue(com.example.liquidsurf.web.ExtLinks.isPackageUrl("https://example.com/dl/ext.crx?x=1"))
        org.junit.Assert.assertTrue(com.example.liquidsurf.web.ExtLinks.isPackageUrl("HTTPS://EXAMPLE.COM/A.CRX#top"))
        org.junit.Assert.assertFalse(com.example.liquidsurf.web.ExtLinks.isPackageUrl("https://example.com/files.zip"))
        org.junit.Assert.assertFalse(com.example.liquidsurf.web.ExtLinks.isPackageUrl("https://example.com/a.crx.html"))
        org.junit.Assert.assertFalse(com.example.liquidsurf.web.ExtLinks.isPackageUrl("file:///sdcard/a.crx"))
        org.junit.Assert.assertFalse(com.example.liquidsurf.web.UserScripts.isScriptUrl("https://example.com/page.html"))
    }
}
