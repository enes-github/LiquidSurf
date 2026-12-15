package com.example.liquidsurf.hostile

import com.example.liquidsurf.web.DarkColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Next-5 QA: colours read from pages the engine darkens (Wikipedia's light theme-color over its darkened page). */
class DarkColorsTest {
    private fun l(c: Int): Float { val r = (c shr 16 and 255); val g = (c shr 8 and 255); val b = (c and 255); return (maxOf(r, g, b) + minOf(r, g, b)) / 510f }

    @Test fun light_colours_of_darkened_pages_become_dark() {
        val c = DarkColors.read("\"auto:#eaecf0\"")!!
        assertTrue("got ${Integer.toHexString(c)}", l(c) < 0.15f)
        assertEquals(0xFF, c ushr 24)
        // Hue is kept: a light blue stays bluish.
        val blue = DarkColors.read("auto:rgb(200, 220, 255)")!!
        assertTrue((blue and 255) > (blue shr 16 and 255))
    }

    @Test fun others_unchanged() {
        assertEquals(0xFFEAECF0.toInt(), DarkColors.read("#eaecf0"))                 // not darkened: as the page says
        assertEquals(0xFF202122.toInt(), DarkColors.read("auto:#202122"))           // already dark
        assertEquals(0xFF000000.toInt(), DarkColors.darken(0xFF000000.toInt()))
        assertTrue(l(DarkColors.darken(0xFFFFFFFF.toInt())) <= 0.11f)
        assertNull(DarkColors.read("auto:")); assertNull(DarkColors.read(null)); assertNull(DarkColors.read("\"\""))
        // Transparency is kept.
        assertEquals(0x80, DarkColors.darken(0x80FFFFFF.toInt()) ushr 24)
    }
}

/** Next-5 QA: the picture-in-picture window zooms onto the video instead of resizing the page. */
class PipFrameTest {
    @Test fun video_fills_the_window() {
        val spec = com.example.liquidsurf.web.PipSpec(1L, 16, 9, true, 0, 300, 1080, 908)     // a 16:9 video near the top
        val f = com.example.liquidsurf.web.PipFrame.of(spec, 0, 200, 1080, 2000)
        assertEquals(100, f.top); assertEquals(708, f.bottom)
        val (s, dx, dy) = f.fit(480, 270)
        assertEquals(480f / 1080f, s, 0.001f); assertEquals(0f, dx, 0.5f); assertEquals(-100f * s, dy, 0.5f)
    }

    @Test fun odd_inputs_are_safe() {
        val f = com.example.liquidsurf.web.PipFrame(0, 0, 0, 0, 0, 0)
        assertEquals(Triple(1f, 0f, 0f), f.fit(100, 100))
        // A video partly off the page is clamped to it.
        val g = com.example.liquidsurf.web.PipFrame.of(com.example.liquidsurf.web.PipSpec(1, 16, 9, true, -50, -20, 2000, 500), 0, 0, 1080, 2000)
        assertEquals(0, g.left); assertEquals(0, g.top); assertEquals(1080, g.right)
        assertTrue(g.valid)
        assertEquals(Triple(1f, 0f, 0f), g.fit(0, 100))
        // A window of another shape: centred, nothing cut off.
        val (s, _, dy) = com.example.liquidsurf.web.PipFrame(1000, 1000, 0, 0, 1000, 500).fit(400, 400)
        assertEquals(0.4f, s, 0.001f); assertEquals(100f, dy, 0.5f)
    }
}
