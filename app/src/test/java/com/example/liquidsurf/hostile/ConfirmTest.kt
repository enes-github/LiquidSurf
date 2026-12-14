package com.example.liquidsurf.hostile

import com.example.liquidsurf.ui.Confirm
import com.example.liquidsurf.ui.ConfirmHost
import com.example.liquidsurf.ui.headerCollapse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Destructive actions ask first; Cancel does nothing, the red button does it once. */
@RunWith(RobolectricTestRunner::class)
class ConfirmTest : ScreenTestBase() {

    @Test fun askThenAcceptRunsOnceAndCancelRunsNothing() {
        var runs = 0
        Confirm.ask("Delete Folder?", "x", "Delete") { runs++ }
        assertEquals(0, runs)                                  // nothing happens before the answer
        Confirm.accept(); Confirm.accept()
        assertEquals(1, runs)
        assertNull(Confirm.pending)
        Confirm.ask("Sign Out?", "x", "Sign Out") { runs++ }
        Confirm.cancel(); Confirm.accept()
        assertEquals(1, runs)
        // A newer question replaces an older one; only the newer one can run.
        var which = ""
        Confirm.ask("A?", "x", "A") { which = "a" }
        Confirm.ask("B?", "x", "B") { which = "b" }
        Confirm.accept()
        assertEquals("b", which)
    }

    @Test fun theDialogShowsTitleExplanationAndBothButtons() {
        var removed = false
        show { ConfirmHost() }
        Confirm.ask("Remove Bookmark?", "It is removed from your bookmarks on every device.", "Remove") { removed = true }
        rule.waitForIdle()
        assertTrue(exists("Remove Bookmark?")); assertTrue(exists("on every device")); assertTrue(exists("Cancel"))
        tap("Cancel")
        assertFalse(removed); assertNull(Confirm.pending)
        Confirm.ask("Remove Bookmark?", "It is removed from your bookmarks on every device.", "Remove") { removed = true }
        rule.waitForIdle()
        tap("Remove")
        assertTrue(removed)
    }

    @Test fun theDialogIsInTheAppLanguage() {
        show(lang = "tr") { ConfirmHost() }
        Confirm.ask("Sign Out?", "This phone stops syncing. Your bookmarks, history, tabs and passwords stay on it.", "Sign Out") {}
        rule.waitForIdle()
        assertTrue(exists("Çıkış Yapılsın mı?")); assertTrue(exists("İptal")); assertTrue(exists("Çıkış Yap", substring = false))
        Confirm.cancel()
    }

    @Test fun theTitleShrinksAsThePageScrolls() {
        assertEquals(0f, headerCollapse(0f, 200f)); assertEquals(0.5f, headerCollapse(100f, 200f)); assertEquals(1f, headerCollapse(900f, 200f))
        assertEquals(1f, headerCollapse(5f, 0f))
    }
}
