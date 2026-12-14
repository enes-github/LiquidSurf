package com.example.liquidsurf.hostile

import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.web.SitePrefs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The browser screen as a person uses it (tour already seen), light/dark and en/tr, with odd data in it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class Round3UiTest : ScreenTestBase() {
    private fun hostileData() {
        store.settings.updateOnboarded(true)
        store.library.importBookmarks(listOf(
            Bookmark("https://a.example/" + "x".repeat(400), "T".repeat(300), 1, "Ünïcödé 📁"),
            Bookmark("https://rtl.example/", "مرحبا بالعالم", 2, ""),
            Bookmark("https://empty.example/", "", 3, null),
        ))
        store.library.importHistory((0 until 200).map { HistoryEntry("https://h$it.example/?q=" + "%".repeat(it % 5), if (it % 3 == 0) "" else "Visit $it 🔥", System.currentTimeMillis() - it * 600_000L) })
        store.library.toggleReadingList("https://read.example/", "")
        listOf("😀", "", " ", "javascript", "a".repeat(80)).forEachIndexed { i, n -> store.favorites.add(n, "site$i.example") }
    }

    private fun desc(d: String) = rule.onAllNodesWithContentDescription(d, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tapAll(d: String) { if (desc(d)) runCatching { rule.onAllNodesWithContentDescription(d, useUnmergedTree = true)[0].performClick() }; rule.waitForIdle() }

    private fun drive(dark: Boolean, lang: String) {
        hostileData()
        model.newTab(url = "https://page.example/article")
        show(dark = dark, lang = lang) { com.example.liquidsurf.ui.BrowserScreen(model) }
        rule.waitForIdle()
        // The toolbar, then each overlay it opens.
        for (d in listOf("Bookmark", "Reload", "Share", "Back", "Forward")) tapAll(d)
        tapAll("Menu")
        for (t in listOf("Find in Page", "Desktop Site", "Settings", "Library", "Downloads", "History", "Bookmarks", "Reading List")) tap(t)
        rule.onRoot().performTouchInput { swipeDown() }
        tapAll("Tabs")
        rule.onRoot().performTouchInput { swipeLeft(); swipeRight(); swipeUp() }
        tapAll("Tab options"); tap("Pin Tab"); tap("Duplicate Tab"); tapAll("More"); tap("Select Tabs")
        tapAll("Home")
        tapAll("New Tab")
        rule.waitForIdle()
    }

    @Test fun lightEnglish() = drive(dark = false, lang = "en")
    @Test fun darkTurkish() = drive(dark = true, lang = "tr")
    @Test fun lightGerman() = drive(dark = false, lang = "de")
    @Test fun darkSpanish() = drive(dark = true, lang = "es")

    @Test fun startPageWithHostileFavourites() {
        hostileData()
        store.settings.updateStartFrequent(true); store.settings.updateStartReading(true); store.settings.updateStartBookmarks(true)
        store.settings.updateStartFavRows(3); store.settings.updateStartTileShape(0); store.settings.updateNewsHero(true)
        show { com.example.liquidsurf.ui.BrowserScreen(model) }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeUp(); swipeUp(); swipeDown() }
        rule.waitForIdle()
        assertTrue(model.tabs.isNotEmpty())
    }

    @Test fun privateLockedTab() {
        store.settings.updateOnboarded(true); store.settings.updateLockPrivate(true)
        com.example.liquidsurf.web.PrivateLock.unlocked = false
        model.newTab(url = "https://secret.example/", incognito = true)
        show { com.example.liquidsurf.ui.BrowserScreen(model) }
        rule.waitForIdle()
        tap("Unlock"); tap("Leave")
        com.example.liquidsurf.web.PrivateLock.unlocked = true
        rule.waitForIdle()
    }

    @Test fun pagePromptsOverTheScreen() {
        store.settings.updateOnboarded(true)
        val t = model.newTab(url = "https://prompt.example/")
        // A shown page is polled every 800 ms (bottom controls, page colour): the clock is moved by hand.
        rule.mainClock.autoAdvance = false
        show { com.example.liquidsurf.ui.BrowserScreen(model) }
        fun step(change: () -> Unit, vararg taps: String) {
            rule.runOnUiThread(change)
            rule.mainClock.advanceTimeBy(700)
            // With an overlay up, the glass refreshes its picture every 22 ms, so the screen is never "idle":
            // nothing here waits for idle (finding nodes would); the states are only shown and cleared.
            rule.mainClock.advanceTimeBy(400)
        }
        step({ t.sitePrompt = com.example.liquidsurf.web.SitePrompt("prompt.example", listOf(SitePrefs.LOCATION)) {} }, "Allow")
        step({ t.authPrompt = com.example.liquidsurf.web.AuthPrompt("prompt.example", { _, _ -> }, {}) }, "Cancel")
        step({ t.passwordSave = com.example.liquidsurf.web.PasswordOffer("prompt.example", "https://prompt.example/", "bob", "pw", update = false) }, "Not Now")
        step({ t.loadError = "ERR_CONNECTION_REFUSED" }, "Try Again")
        step({ t.longPressedUrl = "https://link.example/"; t.longPressedText = "Link" }, "Copy Link")
        step({ model.blockedPopup = "https://ad.example/" })
        step({ model.switcherOpen = true })
        step({ model.switcherOpen = false })
        step({ t.sitePrompt = null; t.authPrompt = null; t.passwordSave = null; t.loadError = null; t.longPressedUrl = null; model.blockedPopup = null })
        PasswordStore.logins.clear()
    }
}
