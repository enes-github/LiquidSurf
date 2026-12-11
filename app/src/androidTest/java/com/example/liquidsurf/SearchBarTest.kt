package com.example.liquidsurf

import android.text.TextWatcher
import android.text.Editable
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.liquidsurf.Harness.device
import com.example.liquidsurf.Harness.dp
import com.example.liquidsurf.Harness.instrumentation
import com.example.liquidsurf.Harness.settle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val SEARCH = "com.example.liquidsurf.SEARCH"

/** The search overlay: typing, the cursor, tapping around it and the keyboard. */
@RunWith(AndroidJUnit4::class)
class SearchBarTest {
    private lateinit var app: ActivityScenario<MainActivity>

    @Before fun open() {
        Harness.prepare("searchSuggestions" to false)
        app = Harness.launch(action = SEARCH)
        settle(1200)
        assertTrue("search should open from the Search shortcut", Harness.searchOpen(app))
    }

    @After fun close() = app.close()

    private fun type(text: String) {
        instrumentation.sendStringSync(text)
        settle()
    }

    private fun text() = Harness.onAddressField(app) { it.text.toString() }
    private fun cursor() = Harness.onAddressField(app) { it.selectionStart }

    @Test fun fastTypingKeepsTheCursorAtTheEnd() {
        type("the quick brown fox jumps over the lazy dog 1234567890")
        assertEquals("the quick brown fox jumps over the lazy dog 1234567890", text())
        assertEquals(text()!!.length, cursor())
    }

    @Test fun typingInTheMiddleKeepsTheCursorThere() {
        type("helloworld")
        Harness.onAddressField(app) { it.setSelection(5) }
        type("XY")
        assertEquals("helloXYworld", text())
        assertEquals(7, cursor())
    }

    /** Where the cursor line is actually painted on screen, or null if it never showed. */
    private fun paintedCursor(): Int? {
        val box = Harness.fieldBounds(app)
        repeat(12) {
            val screen = instrumentation.uiAutomation.takeScreenshot()
            val y = box.centerY()
            val x = (box.left - dp(3)..box.right + dp(3)).firstOrNull { x ->
                val p = screen.getPixel(x, y)
                android.graphics.Color.blue(p) > 200 && android.graphics.Color.red(p) < 90
            }
            if (x != null) return x
            settle(170) // it blinks
        }
        return null
    }

    /** Where it should be, from the field itself. */
    private fun expectedCursor(): Int = Harness.onAddressField(app) { field ->
        val at = IntArray(2)
        field.getLocationOnScreen(at)
        (at[0] + field.compoundPaddingLeft + field.layout.getPrimaryHorizontal(field.selectionEnd) - field.scrollX).toInt()
    }!!

    private fun assertCursorPaintedWhereItIs(whenWhat: String) {
        settle(500)
        val painted = paintedCursor()
        val expected = expectedCursor()
        assertTrue("$whenWhat: the cursor is drawn at $painted but belongs at $expected", painted != null && kotlin.math.abs(painted - expected) <= dp(4))
    }

    @Test fun theCursorIsDrawnAtTheEndOfALongLine() {
        for (word in "how to fix a very long search query that goes past the edge of the box".split(" ")) {
            instrumentation.sendStringSync("$word ")
            settle(60)
        }
        assertCursorPaintedWhereItIs("after typing past the edge")
        instrumentation.sendStringSync("and on")
        assertCursorPaintedWhereItIs("after typing more")
        repeat(8) { instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DEL) }
        assertCursorPaintedWhereItIs("after deleting")
    }

    @Test fun typingNeverReplacesTheWholeTextOrTheCursor() {
        type("ab")
        var wholeReplacements = 0
        val cursorBefore = Harness.onAddressField(app) { System.identityHashCode(it.textCursorDrawable) }
        Harness.onAddressField(app) { field ->
            field.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                    if (start == 0 && count == (s?.length ?: 0) && count > 1) wholeReplacements++
                }
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        type("cdefghij")
        assertEquals("the app must not rewrite the field while you type", 0, wholeReplacements)
        assertEquals("the cursor must not be swapped out while you type", cursorBefore, Harness.onAddressField(app) { System.identityHashCode(it.textCursorDrawable) })
    }

    @Test fun tappingTheBarAboveTheTextKeepsSearchOpen() {
        val field = Harness.fieldBounds(app)
        Harness.tapAt(field.centerX(), field.top - dp(9))
        assertTrue(Harness.searchOpen(app))
    }

    @Test fun tappingTheBarBelowTheTextKeepsSearchOpen() {
        val field = Harness.fieldBounds(app)
        Harness.tapAt(field.centerX(), field.bottom + dp(9))
        assertTrue(Harness.searchOpen(app))
    }

    @Test fun tappingTheSearchIconKeepsSearchOpen() {
        val field = Harness.fieldBounds(app)
        Harness.tapAt(field.left - dp(20), field.centerY())
        assertTrue(Harness.searchOpen(app))
    }

    @Test fun tappingOutsideClosesSearchAndTheKeyboard() {
        settle(800)
        assertTrue("keyboard should be up while searching", Harness.keyboardShown(app))
        Harness.tapAt(device.displayWidth / 2, device.displayHeight / 6)
        settle(1200)
        assertFalse("search should close", Harness.searchOpen(app))
        assertFalse("keyboard should go with it", Harness.keyboardShown(app))
        Harness.shot("search-after-outside-tap")
    }

    @Test fun clearButtonEmptiesAndKeepsTyping() {
        type("abc")
        assertTrue(Harness.tap("Clear"))
        assertEquals("", text())
        type("xyz")
        assertEquals("xyz", text())
        assertEquals(3, cursor())
    }

    @Test fun enterOpensTheAddressAndClosesEverything() {
        type("example.com")
        device.pressEnter()
        settle(2500)
        assertFalse(Harness.searchOpen(app))
        assertFalse(Harness.keyboardShown(app))
    }
}
