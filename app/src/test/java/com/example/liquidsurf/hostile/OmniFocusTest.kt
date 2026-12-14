package com.example.liquidsurf.hostile

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.liquidsurf.data.BrowserStore
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.LocalLang
import com.example.liquidsurf.ui.OmniBar
import com.example.liquidsurf.ui.TabStrip
import com.example.liquidsurf.ui.glass.rememberGlassBackdrop
import com.example.liquidsurf.ui.theme.LiquidSurfTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Typing in the search field, down to empty and back, keeps the same field, its focus and exactly the typed text. */
@RunWith(RobolectricTestRunner::class)
class OmniFocusTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun findEdit(v: View): EditText? = when (v) {
        is EditText -> v
        is ViewGroup -> (0 until v.childCount).asSequence().mapNotNull { findEdit(v.getChildAt(it)) }.firstOrNull()
        else -> null
    }

    @Test fun typingAndDeletingAcrossTheEmptyStateKeepsTheFieldAndItsFocus() {
        com.example.liquidsurf.ui.Startup.splashGone = true
        val store = BrowserStore(RuntimeEnvironment.getApplication())
        rule.setContent {
            CompositionLocalProvider(LocalStore provides store, LocalLang provides "en") {
                LiquidSurfTheme(darkTheme = true) { OmniBar(initialText = "", backdrop = rememberGlassBackdrop(), onSubmit = {}, onDismiss = {}) }
            }
        }
        rule.waitForIdle()
        val edit = findEdit(rule.activity.window.decorView)!!
        rule.runOnUiThread { edit.requestFocus() }
        rule.waitForIdle()
        assertTrue(edit.hasFocus())
        for (step in listOf("y", "yo", "you", "yo", "y", "", "g", "gi", "g", "")) {
            rule.runOnUiThread { edit.setText(step); edit.setSelection(step.length) }
            rule.mainClock.advanceTimeBy(400)
            rule.waitForIdle()
            val now = findEdit(rule.activity.window.decorView)!!
            assertSame("the field was rebuilt at [$step]", edit, now)
            assertTrue("focus lost at [$step]", now.hasFocus())
            assertEquals(step, now.text.toString())
        }
    }

    @Test fun pagesBesideTheFrontOneCannotTakeTheFocus() {
        val ctx = RuntimeEnvironment.getApplication()
        val strip = TabStrip(ctx)
        val front = android.widget.FrameLayout(ctx).apply { addView(View(ctx).apply { isFocusable = true }) }
        val side = android.widget.FrameLayout(ctx).apply { addView(View(ctx).apply { isFocusable = true }) }
        strip.hold(listOf(TabStrip.Placement(front, 0, 0), TabStrip.Placement(side, 1, 0)), deferNewSides = false)
        assertEquals(ViewGroup.FOCUS_BLOCK_DESCENDANTS, side.descendantFocusability)
        assertEquals(ViewGroup.FOCUS_AFTER_DESCENDANTS, front.descendantFocusability)
        // It becomes the front page: focusable again.
        strip.hold(listOf(TabStrip.Placement(side, 0, 0), TabStrip.Placement(front, -1, 0)), deferNewSides = false)
        assertEquals(ViewGroup.FOCUS_AFTER_DESCENDANTS, side.descendantFocusability)
        assertEquals(ViewGroup.FOCUS_BLOCK_DESCENDANTS, front.descendantFocusability)
    }
}
