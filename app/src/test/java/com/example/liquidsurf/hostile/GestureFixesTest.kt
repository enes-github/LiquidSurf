package com.example.liquidsurf.hostile

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.liquidsurf.ui.PageSwipeState
import com.example.liquidsurf.ui.THROW_DISTANCE
import com.example.liquidsurf.ui.animateSwitch
import com.example.liquidsurf.ui.cardAlpha
import com.example.liquidsurf.ui.carryOver
import com.example.liquidsurf.ui.landCardAlpha
import com.example.liquidsurf.ui.landPoint
import com.example.liquidsurf.ui.landScale
import com.example.liquidsurf.ui.landSlotAlpha
import com.example.liquidsurf.ui.swipeDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Quick flicks switch (also during a switch), thrown cards are gone when they stop, dropped cards set down. */
@RunWith(RobolectricTestRunner::class)
class GestureFixesTest {
    @get:Rule val rule = createComposeRule()

    @Test fun aShortFastFlickSwitches() {
        val w = 1080f; val vel = 650f * 2.75f       // the trigger at 2.75 px per dp
        assertEquals(1, swipeDecision(-60f, -2600f, w, vel, canPrev = true, canNext = true))
        assertEquals(-1, swipeDecision(60f, 2600f, w, vel, canPrev = true, canNext = true))
        assertEquals(1, swipeDecision(-0.31f * w, 0f, w, vel, canPrev = true, canNext = true))   // or far enough
        assertEquals(0, swipeDecision(-60f, -300f, w, vel, canPrev = true, canNext = true))     // a nudge goes back
        assertEquals(0, swipeDecision(-60f, -2600f, w, vel, canPrev = true, canNext = false))   // nothing that way
    }

    @Test fun aCaughtSwitchCarriesOn() {
        assertEquals(300f, carryOver(-700f, 1, 1000f))
        assertEquals(-300f, carryOver(700f, -1, 1000f))
        assertEquals(0f, carryOver(-1000f, 1, 1000f))
    }

    @Test fun aFlickDuringTheSlideCompletesItAndContinues() {
        val state = PageSwipeState().apply { widthPx = 1000f }
        val switched = mutableListOf<Int>()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            state.scope = rememberCoroutineScope()
            LaunchedEffect(Unit) { state.begin(); state.dragX = -200f; state.animateSwitch(1, -500f) { switched += it } }
        }
        rule.mainClock.advanceTimeBy(48)
        val mid = state.offsetX.value
        assertTrue("still sliding: $mid", mid < -200f && mid > -1000f)
        assertTrue(switched.isEmpty())
        // The second flick lands now.
        state.completeInFlight()
        assertEquals(listOf(1), switched)                         // the first switch is completed, not undone
        assertEquals(mid + 1000f, state.baseX, 0.5f)
        state.begin()
        assertEquals(state.baseX, state.x, 0.5f)                  // the page carries on from where it was
        rule.mainClock.advanceTimeBy(2000)
        assertEquals(listOf(1), switched)                         // the old slide never switches a second time
        assertTrue(state.active)
        // Nothing in flight: nothing to complete, the next drag starts at 0.
        state.completeInFlight()
        assertEquals(0f, state.baseX)
    }

    @Test fun aThrownCardHasFadedOutWhereItStops() {
        assertEquals(1f, cardAlpha(0f, 300f))
        assertEquals(0f, cardAlpha(300f * THROW_DISTANCE, 300f), 1e-4f)
        assertEquals(0f, cardAlpha(-300f * THROW_DISTANCE, 300f), 1e-4f)
        assertTrue(cardAlpha(100f, 300f) in 0.6f..0.75f)
        assertEquals(0f, cardAlpha(5000f, 0f))
    }

    @Test fun aDroppedCardSetsDownOnItsPlace() {
        val from = Offset(500f, 900f); val to = Offset(200f, 300f)
        assertEquals(from, landPoint(from, to, 0f))
        assertEquals(to, landPoint(from, to, 1f))
        assertEquals(Offset(350f, 600f), landPoint(from, to, 0.5f))
        assertEquals(1.14f, landScale(1.14f, 1f, 0f), 1e-6f)
        assertEquals(1f, landScale(1.14f, 1f, 1f), 1e-6f)
        assertEquals(0.35f, landSlotAlpha(0f), 1e-6f); assertEquals(1f, landSlotAlpha(1f), 1e-6f)
        assertEquals(0.96f, landCardAlpha(0.5f), 1e-6f); assertEquals(0f, landCardAlpha(1f), 1e-6f)
        assertFalse(landCardAlpha(0.85f) == 0.96f)
    }
}
