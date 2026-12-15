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
