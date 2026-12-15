package com.example.liquidsurf.hostile

import com.example.liquidsurf.web.Pip
import com.example.liquidsurf.web.PipSpec
import com.example.liquidsurf.web.VideoInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Picture-in-picture for every video: the window's shape, which video, when Android is told, the permission note. */
class PipTest {
    private fun ratio(p: Pair<Int, Int>) = p.first.toFloat() / p.second

    @Test fun aspect_is_kept_within_androids_limits() {
        assertEquals(16 to 9, Pip.aspect(1920, 1080))
        assertEquals(4 to 3, Pip.aspect(640, 480))
        assertEquals(9 to 16, Pip.aspect(1080, 1920))                   // portrait (Shorts)
        assertEquals(239 to 100, Pip.aspect(3000, 1000))                // too wide: 2.39:1
        assertEquals(100 to 239, Pip.aspect(100, 1000))                 // too tall: 1:2.39
        assertEquals(16 to 9, Pip.aspect(0, 0)); assertEquals(16 to 9, Pip.aspect(-5, 10)); assertEquals(16 to 9, Pip.aspect(10, 0))
        for ((w, h) in listOf(1 to 1, 7 to 3, 1_000_003 to 999_983, 65_535 to 1, 1 to 65_535, 12_345 to 6_789)) {
            val a = Pip.aspect(w, h)
            assertTrue("$w x $h -> $a", ratio(a) <= 2.39f + 1e-4f && ratio(a) >= 1f / 2.39f - 1e-4f)
            assertTrue(a.first in 1..10_000 && a.second in 1..10_000)
        }
    }

    private fun v(w: Float, h: Float, playing: Boolean = true, visible: Boolean = true) = VideoInfo(1280, 720, 0f, 0f, w, h, playing, visible)

    @Test fun the_largest_playing_visible_video_is_chosen() {
        assertEquals(1, Pip.choose(listOf(v(100f, 50f), v(400f, 200f), v(300f, 150f))))
        assertEquals(0, Pip.choose(listOf(v(100f, 50f), v(400f, 200f, playing = false))))   // a bigger paused one doesn't count
        assertEquals(0, Pip.choose(listOf(v(100f, 50f), v(400f, 200f, visible = false))))   // nor one off screen
        assertEquals(-1, Pip.choose(listOf(v(400f, 200f, playing = false))))
        assertEquals(-1, Pip.choose(emptyList()))
        assertEquals(-1, Pip.choose(listOf(v(0f, 0f))))                                         // a zero-size player
        assertEquals(0, Pip.choose(listOf(v(200f, 100f), v(100f, 200f))))                      // a tie: the first
        assertEquals(-1, Pip.choose(listOf(VideoInfo(0, 0, 0f, 0f, 400f, 200f, true, true))))  // sound only: background play
    }

    @Test fun when_it_is_offered() {
        assertTrue(Pip.eligible(settingOn = true, siteOn = true, private = false, privateLocked = false, videoPlaying = true))
        assertFalse(Pip.eligible(false, true, false, false, true))          // switched off
        assertFalse(Pip.eligible(true, false, false, false, true))          // off for this site
        assertFalse(Pip.eligible(true, true, false, false, false))          // nothing playing (audio goes through background play)
        assertFalse(Pip.eligible(true, true, private = true, privateLocked = true, videoPlaying = true))
        assertTrue(Pip.eligible(true, true, private = true, privateLocked = false, videoPlaying = true))
    }

    @Test fun android_is_told_only_about_changes() {
        val a = PipSpec(1, 16, 9, true, 0, 100, 1080, 700)
        assertEquals(a, Pip.update(null, a))
        assertNull(Pip.update(a, a.copy()))                                  // the same again: nothing
        assertEquals(a.copy(playing = false), Pip.update(a, a.copy(playing = false)))   // play/pause icon follows
        assertEquals(a.copy(aspectW = 4, aspectH = 3), Pip.update(a, a.copy(aspectW = 4, aspectH = 3)))
        assertNull(Pip.update(a, null))                                      // gone: handled as "turn auto-enter off"
    }

    @Test fun permission_note_once() {
        assertTrue(Pip.noticeDue(videoPlaying = true, allowed = false, shownBefore = false))
        assertFalse(Pip.noticeDue(true, false, shownBefore = true))
        assertFalse(Pip.noticeDue(true, allowed = true, shownBefore = false))
        assertFalse(Pip.noticeDue(videoPlaying = false, allowed = false, shownBefore = false))
    }

    @Test fun page_reports() {
        val p = Pip.parse("\"{\\\"vw\\\":400,\\\"v\\\":[{\\\"w\\\":1280,\\\"h\\\":720,\\\"l\\\":0,\\\"t\\\":60,\\\"cw\\\":400,\\\"ch\\\":225,\\\"p\\\":true,\\\"s\\\":true}]}\"")!!
        assertEquals(400f, p.first)
        assertEquals(VideoInfo(1280, 720, 0f, 60f, 400f, 225f, true, true), p.second.single())
        assertNull(Pip.parse(null)); assertNull(Pip.parse("null")); assertNull(Pip.parse("{}")); assertNull(Pip.parse("junk"))
        assertTrue(Pip.ENTER.contains("visibility:visible") && Pip.EXIT.contains("scrollTo"))
    }
}
