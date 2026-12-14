package com.example.liquidsurf.hostile

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.liquidsurf.ui.PageSwipeState
import com.example.liquidsurf.ui.animateSwitch
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** After a swipe the snapshot stays over the page until the page has drawn, then fades; a new swipe takes over. */
@RunWith(RobolectricTestRunner::class)
class SwipeSettleTest {
    @get:Rule val rule = createComposeRule()

    @Test fun snapshotStaysUntilThePageHasDrawn() {
        val state = PageSwipeState().apply { widthPx = 1000f }
        val drawn = CompletableDeferred<Unit>()
        var switched = 0
        state.awaitDrawn = { drawn.await() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            state.scope = rememberCoroutineScope()
            LaunchedEffect(Unit) { state.begin(); state.animateSwitch(1, -2000f) { switched = it } }
        }
        rule.mainClock.advanceTimeBy(2000)
        assertEquals(1, switched)
        assertTrue("snapshot must stay while the page hasn't drawn", state.settling)
        assertTrue(state.active)
        drawn.complete(Unit)
        rule.mainClock.advanceTimeBy(1000)
        assertFalse(state.settling); assertFalse(state.active)
    }

    @Test fun aNewSwipeEndsTheSettleAtOnce() {
        val state = PageSwipeState().apply { widthPx = 1000f }
        val drawn = CompletableDeferred<Unit>()
        state.awaitDrawn = { drawn.await() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            state.scope = rememberCoroutineScope()
            LaunchedEffect(Unit) { state.begin(); state.animateSwitch(-1, 2000f) { } }
        }
        rule.mainClock.advanceTimeBy(2000)
        assertTrue(state.settling)
        val before = state.generation
        rule.runOnUiThread { state.begin() }
        assertFalse(state.settling); assertTrue(state.active); assertEquals(before + 1, state.generation)
        drawn.complete(Unit)
        rule.mainClock.advanceTimeBy(1000)
        assertTrue("the old switch must not end the new swipe", state.active)
    }
}
