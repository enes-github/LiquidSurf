package com.example.liquidsurf.hostile

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.liquidsurf.data.StartTints
import com.example.liquidsurf.data.Wash
import com.example.liquidsurf.data.WashLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Next-10: Start Page cards tinted by the wallpaper, like the desktop. */
@RunWith(RobolectricTestRunner::class)
class StartTintTest {
    private val brown = Color(0xFF7A4A2A)

    @Test fun none_keeps_the_grey_cards() {
        assertNull(StartTints.of(null, dark = true)); assertNull(StartTints.colorOf(null))
        assertNull(StartTints.colorOf(Wash("x", "Empty", "g", 0, null, emptyList())))
    }

    @Test fun dark_and_light_versions_keep_text_readable() {
        val d = StartTints.of(brown, dark = true)!!
        val l = StartTints.of(brown, dark = false)!!
        assertTrue(d.fill.copy(alpha = 1f).luminance() < 0.05f)        // white text on it: well over AA
        assertTrue(l.fill.copy(alpha = 1f).luminance() > 0.8f)         // black text on it
        // Warm stays warm (red over blue), and no colour is shouted: saturation capped.
        assertTrue(d.fill.red > d.fill.blue && l.fill.red > l.fill.blue)
        // Very bright and very saturated wallpapers still give readable cards.
        for (base in listOf(Color.White, Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFFFF00FF))) {
            assertTrue(StartTints.of(base, true)!!.fill.copy(alpha = 1f).luminance() < 0.06f)
            assertTrue(StartTints.of(base, false)!!.fill.copy(alpha = 1f).luminance() > 0.8f)
        }
    }

    @Test fun a_wash_without_its_own_tint_averages_its_colours() {
        val w = Wash("w", "Duo", "g", 0, null, listOf(
            WashLayer(true, 0f, 0f, 1f, 1f, 0f, listOf(Triple(0f, "#FF0000", 1f), Triple(1f, "#0000FF", 1f))),
            WashLayer(false, 0f, 0f, 1f, 1f, 0f, listOf(Triple(0f, "#00FF00", 0f))),       // fully transparent: ignored
        ))
        val c = StartTints.colorOf(w)!!
        assertEquals(0.5f, c.red, 0.01f); assertEquals(0f, c.green, 0.01f); assertEquals(0.5f, c.blue, 0.01f)
        assertNotNull(StartTints.of(c, true))
        assertEquals(brown, StartTints.colorOf(Wash("t", "T", "g", 0, brown, emptyList())))
    }
}
