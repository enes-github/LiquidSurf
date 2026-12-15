package com.example.liquidsurf.hostile

import androidx.compose.ui.geometry.Rect
import com.example.liquidsurf.ui.flightAlpha
import com.example.liquidsurf.ui.flightSpot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Next-10: the page flies to its real place in the tab view (a group's cell too), never to the middle. */
class FlightTargetTest {
    @Test fun grouped_tabs_have_a_place_and_unknown_places_never_mean_the_middle() {
        // A grouped tab reports its cell inside the group's tile (members past four: the whole tile), like a card.
        val spots = mapOf(1L to Rect(40f, 300f, 520f, 950f), 2L to Rect(560f, 300f, 760f, 560f), 3L to Rect.Zero)
        assertEquals(spots[2], flightSpot(spots[2]))
        // Cleared when switching between the grid and an open group (Rect.Zero) or never reported: no place yet.
        assertNull(flightSpot(spots[3])); assertNull(flightSpot(spots[9])); assertNull(flightSpot(Rect(5f, 5f, 5.5f, 9f)))
        // With a place the picture stays opaque; without one it holds still, then fades over the second half only.
        assertEquals(1f, flightAlpha(true, 0.9f), 0f)
        assertEquals(1f, flightAlpha(false, 0.3f), 0f)
        assertEquals(0.5f, flightAlpha(false, 0.75f), 1e-6f)
        assertEquals(0f, flightAlpha(false, 1f), 0f)
    }
}
