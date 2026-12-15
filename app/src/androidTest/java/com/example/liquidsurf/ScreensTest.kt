package com.example.liquidsurf

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.liquidsurf.data.BrowserStore
import com.example.liquidsurf.data.DeviceTabs
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.data.SecretBox
import com.example.liquidsurf.ui.*
import com.example.liquidsurf.ui.glass.rememberGlassBackdrop
import com.example.liquidsurf.ui.theme.AccentPalette
import com.example.liquidsurf.ui.theme.LiquidSurfTheme
import com.example.liquidsurf.web.AuthPrompt
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.SitePrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Every screen, sheet and dialog, drawn for real and used. */
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private lateinit var store: BrowserStore
    private lateinit var model: BrowserModel

    @Before fun prepare() {
        Harness.prepare()
        // Moving glass never settles, so time is advanced by hand.
        ui.mainClock.autoAdvance = false
    }

    @org.junit.After fun tidy() {
        if (::model.isInitialized) ui.runOnUiThread { model.tabs.forEach { it.destroy() } }
    }

    private fun host(signedIn: Boolean = false, content: @Composable () -> Unit) {
        if (signedIn) SecretBox(Harness.context).put("token", "test-token".toByteArray()) else SecretBox(Harness.context).put("token", null)
        ui.runOnUiThread {
            store = BrowserStore(ui.activity.applicationContext)
            model = BrowserModel(ui.activity)
        }
        ui.setContent {
            CompositionLocalProvider(LocalStore provides store, LocalLang provides "en") {
                LiquidSurfTheme(darkTheme = true, accent = AccentPalette[0].second, glassRefraction = true) { content() }
            }
        }
        settle()
    }

    private fun settle(ms: Long = 1500) {
        ui.mainClock.advanceTimeBy(ms)
        ui.waitForIdle()
    }

    private fun shows(text: String) = assertTrue("expected to see \"$text\"", ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty())
    private fun click(text: String) {
        ui.onAllNodesWithText(text).onFirst().performClick()
        settle()
    }

    private fun page(id: String?, vararg expected: String) {
        host {
            SettingsScreen(backProgress = { 0f }, model = model, page = id, onPage = {}, onDownloads = {}, onDismiss = {})
        }
        expected.forEach(::shows)
        ui.onRoot().performTouchInput { swipeUp() }
        settle()
        Harness.shot("settings-${id ?: "home"}")
    }

    @Test fun settingsHome() = page(null, "Settings", "Privacy")
    @Test fun settingsAccountSignedOut() = page("sync", "Sign In", "Manage Account", "Scan a QR Code Instead")
    @Test fun settingsAutofill() = page("autofill")
    @Test fun settingsPasswords() = page("passwords")
    @Test fun passwordsTop() {
        host { SettingsScreen(backProgress = { 0f }, model = model, page = "passwords", onPage = {}, onDownloads = {}, onDismiss = {}) }
        Harness.shot("passwords-top")
    }
    @Test fun settingsSafety() = page("safety")
    @Test fun settingsPrivacy() = page("privacy", "Safe Browsing")
    @Test fun settingsSites() = page("sites")
    @Test fun settingsDownloads() = page("downloads")
    @Test fun settingsAppearance() = page("appearance")
    @Test fun settingsToolbar() = page("toolbar")
    @Test fun settingsAccessibility() = page("access")
    @Test fun settingsSearch() = page("search", "Google", "DuckDuckGo")
    @Test fun settingsHomePage() = page("home", "Homepage")
    @Test fun settingsStartPage() = page("startpage")
    @Test fun settingsNewsFeed() = page("newsfeed")
    @Test fun settingsHelp() = page("help")
    @Test fun settingsGestureGuide() = page("guide")
    @Test fun settingsTabs() = page("tabs")
    @Test fun settingsLanguage() = page("lang", "Deutsch", "Türkçe")
    @Test fun settingsData() = page("data")
    @Test fun settingsAdvanced() = page("advanced")
    // The version the app reports, not a number written here (it said 1.5.0 long after 1.6.0 and 2.0.0 came out).
    @Test fun settingsAbout() = page("about", Harness.context.packageManager.getPackageInfo(Harness.context.packageName, 0).versionName!!)

    @Test fun searchEngineCanBeChosen() {
        host { SettingsScreen(backProgress = { 0f }, model = model, page = "search", onPage = {}, onDownloads = {}, onDismiss = {}) }
        click("DuckDuckGo")
        assertEquals(1, store.settings.searchEngineIndex)
        ui.runOnUiThread { store.settings.updateSearchEngine(0) }
    }

    @Test fun menuOffersAndRunsPageActions() {
        var found = false
        var bookmarkedUrl = ""
        host {
            MenuSheet(
                tab = model.current, model = model, backdrop = rememberGlassBackdrop(), onDismiss = {}, onSettings = {},
                onLibrary = {}, onDownloads = {}, onFind = { found = true }, onSiteSettings = {}, onRecent = {},
            )
        }
        // On the Start Page the menu has no page actions (2.0.0): load a page first, then they are offered.
        shows("New Tab"); shows("Settings")
        ui.runOnUiThread { model.current!!.load("https://menu.example/") ; bookmarkedUrl = model.current!!.url }
        settle()
        shows("Find on Page")
        click("Add Bookmark")
        assertTrue(store.library.isBookmarked(bookmarkedUrl))
        click("Find on Page")
        assertTrue(found)
        Harness.shot("menu")
        ui.runOnUiThread { store.library.toggleBookmark(bookmarkedUrl, "") }
    }

    @Test fun libraryShowsAllFourListsAndSearches() {
        host {
            LibrarySheet(onOpen = {}, onDismiss = {})
        }
        ui.runOnUiThread {
            store.library.toggleBookmark("https://book.example/", "My Book")
            store.library.addHistory("https://seen.example/", "Seen Page")
            store.library.toggleReadingList("https://later.example/", "Read Later")
        }
        settle()
        shows("My Book")
        ui.onAllNodesWithContentDescription("Reading").onFirst().performClick(); settle(); shows("Read Later")
        ui.onAllNodesWithContentDescription("History").onFirst().performClick(); settle(); shows("Seen Page")
        ui.onAllNodesWithContentDescription("Devices").onFirst().performClick(); settle(); shows("Not Signed In")
        ui.runOnUiThread {
            store.library.toggleBookmark("https://book.example/", "")
            store.library.clearHistory()
            store.library.toggleReadingList("https://later.example/", "")
        }
    }

    @Test fun otherDevicesWithTheSamePageTwiceDoNotCrash() {
        host(signedIn = true) { LibrarySheet(onOpen = {}, onDismiss = {}) }
        val twice = listOf(SavedTab("https://same.example/", "Same"), SavedTab("https://same.example/", "Same"))
        ui.runOnUiThread {
            store.sync.devices.add(DeviceTabs("1", "Windows PC", System.currentTimeMillis(), twice))
            store.sync.devices.add(DeviceTabs("2", "Windows PC", System.currentTimeMillis(), twice))
        }
        ui.onAllNodesWithContentDescription("Devices").onFirst().performClick()
        settle()
        shows("Windows PC")
        SecretBox(Harness.context).put("token", null)
    }

    @Test fun downloadsEmpty() {
        host { DownloadsSheet(onDismiss = {}) }
        shows("Downloads")
    }

    @Test fun tabSwitcherListsTabs() {
        host {
            TabSwitcher(
                model = model, backdrop = rememberGlassBackdrop(), onNewTab = {}, onNewPrivateTab = {},
                onDone = {}, devices = emptyList(), onOpenRemote = {},
            )
        }
        settle(3000)
        shows("Tabs")
        shows("Start Page")
        Harness.shot("tab-switcher")
    }

    @Test fun findBarSearchesAndCloses() {
        var closed = false
        host { FindBar(tab = model.current!!, backdrop = rememberGlassBackdrop(), onClose = { closed = true }) }
        ui.onAllNodes(hasSetTextAction()).onFirst().performTextInput("fox"); settle()
        click("Done")
        assertTrue(closed)
    }

    @Test fun welcomeTourCanBeSkipped() {
        var done = false
        host { WelcomeTour { done = true } }
        Harness.shot("welcome")
        click("Skip")
        assertTrue(done)
    }

    @Test fun welcomeTourWalksThroughEveryPage() {
        var done = false
        host { WelcomeTour { done = true } }
        val pages = listOf("Make it yours", "Your toolbar", "Your Start Page", "Search and privacy", "Getting around",
            "New: tabs and sites", "New: reading and watching", "What's inside", "Your account", "You're all set")
        pages.forEachIndexed { i, title ->
            click(if (i == pages.lastIndex) "Not Now" else "Next")
            shows(title)
            Harness.shot("tour-${i + 2}")
        }
        click("Back")
        shows("Your account")
        click("Not Now")
        click("Start Browsing")
        assertTrue(done)
    }

    @Test fun clearDataSaysWhatItClearsAndAsksWhereWhenSignedIn() {
        var everywhere: Boolean? = null
        host(signedIn = true) { com.example.liquidsurf.ui.ClearDataDialog(onDismiss = {}, onClear = { _, _, _, _, all -> everywhere = all }) }
        // A time range is chosen by default: cookies go only for the sites visited in it, and it says so.
        shows("Cookies are removed for the sites you visited in this time range")
        shows("Clear history from")
        Harness.shot("clear-data")
        click("Clear")
        assertEquals("this phone only unless you say otherwise", false, everywhere)
        click("All Devices")
        click("Clear")
        assertEquals(true, everywhere)
    }

    @Test fun siteSettingsAreSaved() {
        var closed = false
        host { SiteSettingsDialog(host = "dialog.example", backdrop = rememberGlassBackdrop()) { closed = true } }
        ui.onAllNodesWithText("Block").onFirst().performClick(); settle()
        assertEquals(SitePrefs.BLOCK, SitePrefs.get("dialog.example", SitePrefs.CAMERA))
        ui.onRoot().performTouchInput { swipeUp() }; settle()
        ui.onAllNodesWithText("+").onFirst().performClick(); settle()
        assertEquals(110, SitePrefs.get("dialog.example", SitePrefs.ZOOM))
        ui.onRoot().performTouchInput { swipeUp() }; settle()
        ui.onAllNodesWithText("Done").onLast().performClick(); settle()
        assertTrue(closed)
        ui.runOnUiThread { SitePrefs.reset("dialog.example") }
    }

    @Test fun permissionPromptAnswers() {
        var answer: Boolean? = null
        host { SitePromptDialog(SitePrompt("cam.example", listOf(SitePrefs.CAMERA, SitePrefs.MIC)) { answer = it }, rememberGlassBackdrop()) {} }
        shows("wants to use your camera and microphone")
        click("Allow")
        assertEquals(true, answer)
    }

    @Test fun recentlyClosedAndSendDialogs() {
        var opened = ""
        host {
            RecentlyClosedDialog(listOf(SavedTab("https://gone.example/", "Gone")), rememberGlassBackdrop(), onOpen = { opened = it.url }) {}
        }
        click("Gone")
        assertEquals("https://gone.example/", opened)
    }

    @Test fun sendToDeviceWithNoDevices() {
        host { SendToDeviceDialog(emptyList(), rememberGlassBackdrop(), onPick = {}) {} }
        shows("No other devices yet")
    }

    @Test fun errorAndSignInDialogs() {
        var proceeded = ""
        host { AuthDialog(AuthPrompt("router.local", { u, p -> proceeded = "$u:$p" }, {}), onDone = {}) }
        shows("router.local")
        ui.onAllNodes(hasSetTextAction()).onFirst().performTextInput("me"); settle()
        ui.onAllNodesWithText("Sign in").onLast().performClick(); settle()
        assertEquals("me:", proceeded)
    }

    @Test fun errorPageRetries() {
        var retried = false
        host { ErrorPage("https://down.example/x", "ERR_NAME_NOT_RESOLVED", onRetry = { retried = true }) }
        shows("This page can't be reached")
        click("Try Again")
        assertTrue(retried)
    }

    @Test fun linkMenuActions() {
        var copied = false
        host {
            LinkContextMenu(
                url = "https://link.example/", backdrop = rememberGlassBackdrop(), onOpenNewTab = {}, onOpenIncognito = {},
                onCopy = { copied = true }, onShare = {}, onDismiss = {},
            )
        }
        click("Copy Link")
        assertTrue(copied)
    }
}
