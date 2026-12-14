package com.example.liquidsurf.hostile

import com.example.liquidsurf.ui.chromeMorph
import org.junit.Assert.assertEquals
import org.junit.Test

/** The bar morphs between the address pill and the Start Page search bar in step with a tab swipe. */
class ChromeMorphTest {
    private val w = 1000f

    @Test fun followsTheSwipeTowardsTheIncomingTab() {
        // A web page, the next tab on the Start Page: dragging left morphs towards the search bar.
        assertEquals(0f, chromeMorph(0f, w, false, false, true), 1e-6f)
        assertEquals(0.25f, chromeMorph(-250f, w, false, false, true), 1e-6f)
        assertEquals(1f, chromeMorph(-1000f, w, false, false, true), 1e-6f)     // landed: exactly its resting form
        // Dragging right instead (towards a web page) leaves it as it is.
        assertEquals(0f, chromeMorph(300f, w, false, false, true), 1e-6f)
        // From the Start Page to a web page, and back when cancelled (same function, offset returning to 0).
        assertEquals(0.4f, chromeMorph(600f, w, true, false, null), 1e-6f)
        assertEquals(1f, chromeMorph(0f, w, true, false, null), 1e-6f)
        // No tab that way, or both the same kind: no change.
        assertEquals(1f, chromeMorph(-400f, w, true, null, null), 1e-6f)
        assertEquals(0f, chromeMorph(-400f, w, false, false, false), 1e-6f)
        // Past the edge and a zero width stay in range.
        assertEquals(1f, chromeMorph(-5000f, w, false, null, true), 1e-6f)
        assertEquals(1f, chromeMorph(-5f, 0f, false, null, true), 1e-6f)
    }

    @Test fun continuousAcrossTheWholeSwipe() {
        var last = 0f
        for (i in 0..200) {
            val v = chromeMorph(-w * i / 200, w, false, null, true)
            assert(v - last in -1e-6f..0.0051f) { "jump at $i: $last -> $v" }
            last = v
        }
        assertEquals(1f, last, 1e-6f)
    }

    @Test fun theStartPageUsesTheSameGlassAsWebPages() {
        // One material: no quieter Start Page glass to fade to (it made the morph switch between two looks).
        val src = java.io.File("src/main/java/com/example/liquidsurf/ui/BottomChrome.kt").readText()
        assert(!src.contains("chromeGlass(c.isDark).quiet()")) { "the Start Page bar must use the web pages' glass" }
        assert(!src.contains("quietBy(")) { "no stepped fade between two glass looks" }
    }
}
