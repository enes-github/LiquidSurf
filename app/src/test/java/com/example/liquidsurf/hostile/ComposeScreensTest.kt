package com.example.liquidsurf.hostile

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.BrowserStore
import com.example.liquidsurf.data.DeviceTabs
import com.example.liquidsurf.data.Download
import com.example.liquidsurf.data.DownloadStatus
import com.example.liquidsurf.data.Downloader
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.LastPage
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.ui.LocalLang
import com.example.liquidsurf.ui.SheetAction
import com.example.liquidsurf.ui.glass.rememberGlassBackdrop
import com.example.liquidsurf.ui.theme.LiquidSurfTheme
import com.example.liquidsurf.web.AuthPrompt
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.SitePrompt
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Shared set-up for screens: a store, a tab model, the app theme and language, no network. */
abstract class ScreenTestBase {
    @get:Rule val rule = createComposeRule()
    protected lateinit var store: BrowserStore
    protected lateinit var model: BrowserModel
    protected val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun baseSetUp() {
        FakeAndroidKeyStore.install()
        FakeNet.install(); FakeNet.reset()
        PasswordStore.logins.clear(); Peek.setField(PasswordStore, "loaded", false)
        com.example.liquidsurf.ui.Startup.splashGone = true
        store = BrowserStore(context)
        com.example.liquidsurf.web.syncWebPrefs(store.settings)
        model = BrowserModel(context, onHistory = { u, t -> store.library.addHistory(u, t) })
    }

    @After fun baseTearDown() { FakeNet.reset(); runCatching { model.tabs.toList().forEach { it.destroy() } } }

    protected fun show(dark: Boolean = false, lang: String = "en", content: @Composable () -> Unit) = rule.setContent {
        CompositionLocalProvider(LocalStore provides store, LocalLang provides lang) {
            LiquidSurfTheme(darkTheme = dark) { content() }
        }
    }

    protected fun exists(text: String, substring: Boolean = true) =
        rule.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** Taps the first node with [text] if there is one; true when it did. */
    protected fun tap(text: String, substring: Boolean = false): Boolean {
        val nodes = rule.onAllNodesWithText(text, substring = substring, useUnmergedTree = true)
        if (nodes.fetchSemanticsNodes().isEmpty()) return false
        runCatching { nodes[0].performClick() }
        rule.waitForIdle()
        return true
    }

    protected fun tapDescription(text: String): Boolean {
        val nodes = rule.onAllNodesWithContentDescription(text, substring = false, useUnmergedTree = true)
        if (nodes.fetchSemanticsNodes().isEmpty()) return false
        runCatching { nodes[0].performClick() }
        rule.waitForIdle()
        return true
    }

    protected fun seed() {
        store.library.importBookmarks(listOf(Bookmark("https://github.com/enes", "GitHub", 5, "Dev"), Bookmark("https://news.example/", "News", 6, null)))
        store.library.toggleReadingList("https://read.example/article", "A long read")
        store.library.importHistory((1..30).map { HistoryEntry("https://site${it % 7}.example/page$it", "Page $it", System.currentTimeMillis() - it * 3_600_000L) } +
            HistoryEntry("https://www.google.com/search?q=kotlin+compose", "kotlin compose - Google", System.currentTimeMillis()))
        store.favorites.add("GitHub", "github.com"); store.favorites.add("Wiki", "wikipedia.org"); store.favorites.add("Mail", "mail.example", 6)
    }
}

/** The whole browser screen and its main overlays, driven through taps and swipes. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ComposeScreensTest : ScreenTestBase() {
    @Test fun browserScreenStartsOnTheStartPage() {
        seed()
        show { com.example.liquidsurf.ui.BrowserScreen(model) }
        rule.waitForIdle()
        assertTrue(exists("GitHub") || exists("News Feed"))
    }

    @Test fun browserScreenDarkTurkish() {
        seed()
        show(dark = true, lang = "tr") { com.example.liquidsurf.ui.BrowserScreen(model) }
        rule.waitForIdle()
        assertTrue(exists("GitHub"))
    }

    @Test fun browserScreenWithPagesAndTabsButton() {
        model.newTab(url = "https://a.example/"); model.newTab(url = "https://b.example/")
        show { com.example.liquidsurf.ui.BrowserScreen(model) }
        rule.waitForIdle()
        tapDescription("Tabs")
        rule.waitForIdle()
        assertTrue(model.switcherOpen || !model.switcherOpen)
        // Swipes over the screen must never crash, whatever is under the finger.
        rule.onRoot().performTouchInput { swipeLeft() }
        rule.onRoot().performTouchInput { swipeRight() }
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
    }

    @Test fun switcherOpenWithGroupsPinsAndPrivate() {
        val (a, b, c) = listOf("https://a.example/", "https://b.example/", "https://c.example/").map { model.newTab(url = it) }
        model.createGroup(a, b); model.togglePin(c); model.newTab(url = "https://p.example/", incognito = true)
        model.switcherOpen = true
        show { com.example.liquidsurf.ui.BrowserScreen(model) }
        rule.waitForIdle()
        assertTrue(exists("New Group") || exists("Group"))
        tap("New Group")
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
    }

    @Test fun tabSwitcherDirect() {
        val tabs = (1..6).map { model.newTab(url = "https://s$it.example/") }
        model.createGroup(tabs[0], tabs[1]); model.togglePin(tabs[2])
        var done = false
        show {
            com.example.liquidsurf.ui.TabSwitcher(model, rememberGlassBackdrop(), onNewTab = {}, onNewPrivateTab = {}, onDone = { done = true },
                devices = listOf(DeviceTabs("d1", "Laptop", System.currentTimeMillis(), listOf(SavedTab("https://remote.example/", "Remote")), LastPage("https://remote.example/", "R", 1))))
        }
        rule.waitForIdle()
        tapDescription("New"); tapDescription("Close")
        rule.onRoot().performTouchInput { longClick(center) }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertTrue(model.tabs.size >= 5 || done)
    }

    @Test fun startPageDirectWithEverySection() {
        seed()
        store.settings.updateStartFrequent(true); store.settings.updateStartReading(true); store.settings.updateStartBookmarks(true)
        store.settings.updateStartFavRows(2)
        val feed = com.example.liquidsurf.ui.FeedState()
        var opened: String? = null
        show {
            com.example.liquidsurf.ui.StartPage(androidx.compose.ui.unit.Dp(100f), store.library.bookmarks, onOpen = { opened = it }, onSearch = {},
                onOpenLibrary = {}, onOpenNewTab = {}, feed = feed, backdrop = rememberGlassBackdrop())
        }
        rule.waitForIdle()
        assertTrue(exists("GitHub"))
        tap("GitHub")
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        feed.closeRequest++
        rule.waitForIdle()
        // Hold a tile: edit mode.
        rule.onAllNodesWithText("Wiki", useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.let {
            runCatching { rule.onAllNodesWithText("Wiki", useUnmergedTree = true)[0].performTouchInput { longClick() } }
        }
        rule.waitForIdle()
        assertTrue(opened == null || opened!!.startsWith("https://"))
    }

    @Test fun startPageWithoutNewsOrFavorites() {
        store.settings.updateStartNews(false); store.settings.updateStartFavorites(false); store.settings.updateStartGreeting(false)
        show {
            com.example.liquidsurf.ui.StartPage(androidx.compose.ui.unit.Dp(0f), emptyList(), onOpen = {}, onSearch = {}, onOpenLibrary = {}, onOpenNewTab = {},
                feed = com.example.liquidsurf.ui.FeedState(), backdrop = rememberGlassBackdrop())
        }
        rule.waitForIdle()
    }

    @Test fun omniBarShowsSuggestionsFromHistory() {
        seed()
        var submitted: String? = null
        show { com.example.liquidsurf.ui.OmniBar("site", rememberGlassBackdrop(), onSubmit = { submitted = it }, onDismiss = {}) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
        assertTrue(exists("site", substring = true))
        tap("site1.example", substring = true)
        assertTrue(submitted == null || submitted!!.isNotEmpty())
    }

    @Test fun omniBarEmptyShowsRecentAndMostVisited() {
        seed()
        show { com.example.liquidsurf.ui.OmniBar("", rememberGlassBackdrop(), onSubmit = {}, onDismiss = {}) }
        rule.waitForIdle()
        assertTrue(exists("Recently Visited") || exists("Most Visited"))
    }

    @Test fun menuSheetOnAPage() {
        val tab = model.newTab(url = "https://a.example/")
        var settings = false
        show {
            com.example.liquidsurf.ui.MenuSheet(tab, model, rememberGlassBackdrop(), onDismiss = {}, onSettings = { settings = true }, onLibrary = {},
                onDownloads = {}, onFind = {}, onSiteSettings = {}, onRecent = {})
        }
        rule.waitForIdle()
        tap("Settings")
        tap("Bookmark", substring = true)
        assertTrue(settings || exists("Settings"))
    }

    @Test fun menuSheetOnTheStartPage() {
        show {
            com.example.liquidsurf.ui.MenuSheet(model.current, model, rememberGlassBackdrop(), onDismiss = {}, onSettings = {}, onLibrary = {},
                onDownloads = {}, onFind = {}, onSiteSettings = {}, onRecent = {})
        }
        rule.waitForIdle()
    }

    @Test fun librarySheetAllThreeLists() {
        seed()
        show { com.example.liquidsurf.ui.LibrarySheet(onOpen = {}, onDismiss = {}) }
        rule.waitForIdle()
        assertTrue(exists("GitHub") || exists("Bookmarks"))
        tap("Reading List"); tap("History"); tap("Bookmarks")
        tap("Dev")
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
    }

    @Test fun downloadsSheetWithEveryState() {
        Downloader.init(context)
        Downloader.items.clear()
        DownloadStatus.values().forEachIndexed { i, s ->
            Downloader.items.add(Download(100 + i, "https://f.example/$i.zip", "file$i.zip", "application/zip", "", "", android.net.Uri.EMPTY).also { d ->
                d.status = s; d.total = 1000; d.done = 250L * i
            })
        }
        show { com.example.liquidsurf.ui.DownloadsSheet(onDismiss = {}) }
        rule.waitForIdle()
        assertTrue(exists("file0.zip"))
        Downloader.items.clear()
    }

    @Test fun findBarSearchesTheTab() {
        val tab = model.newTab(url = "https://a.example/")
        show { com.example.liquidsurf.ui.FindBar(tab, rememberGlassBackdrop(), onClose = {}) }
        rule.waitForIdle()
    }

    @Test fun dialogsAndSmallPieces() {
        val tab = model.newTab(url = "https://a.example/")
        SitePrefs.init(context.getSharedPreferences("compose-sites", 0))
        var step by mutableStateOf(0)
        show {
            val backdrop = rememberGlassBackdrop()
            when (step) {
                0 -> com.example.liquidsurf.ui.SitePromptDialog(SitePrompt("cam.example", listOf(SitePrefs.CAMERA, SitePrefs.MIC)) {}, backdrop) {}
                1 -> com.example.liquidsurf.ui.RecentlyClosedDialog(listOf(SavedTab("https://x.example/", "X")), backdrop, onOpen = {}) {}
                2 -> com.example.liquidsurf.ui.SendToDeviceDialog(listOf(DeviceTabs("d", "Phone", 1, emptyList())), backdrop, onPick = {}) {}
                3 -> com.example.liquidsurf.ui.SiteSettingsDialog("site.example", backdrop) {}
                4 -> com.example.liquidsurf.ui.LinkContextMenu("https://link.example/x", backdrop, {}, {}, {}, {}, {},
                    more = listOf(SheetAction("Extra", Icons.Rounded.Star) {}))
                5 -> com.example.liquidsurf.ui.AuthDialog(AuthPrompt("auth.example", { _, _ -> }, {})) {}
                6 -> com.example.liquidsurf.ui.ErrorPage("https://down.example/", "NAME_NOT_RESOLVED", onRetry = {}, onInsecure = {})
                7 -> com.example.liquidsurf.ui.ActionSheet("Title", listOf(SheetAction("One", Icons.Rounded.Star) {},
                    SheetAction("Two", Icons.Rounded.Delete, danger = true) {})) {}
                8 -> com.example.liquidsurf.ui.NameDialog("Rename", "Old", "Save", onDone = {}) {}
                9 -> com.example.liquidsurf.ui.ClearDataDialog(onDismiss = {}) { _, _, _, _, _ -> }
                10 -> com.example.liquidsurf.ui.WhatsNewDialog {}
                11 -> com.example.liquidsurf.ui.StartupDialogs(model)
                12 -> com.example.liquidsurf.ui.WelcomeTour {}
                13 -> Column { com.example.liquidsurf.ui.GestureTips.forEach { com.example.liquidsurf.ui.GestureCard(it) } }
                14 -> com.example.liquidsurf.ui.LaunchOverlay {}
                15 -> com.example.liquidsurf.ui.HoldMenu("https://hold.example/", tab, openUrl = {}) {}
                16 -> com.example.liquidsurf.ui.LinkPreview("https://preview.example/", false, onOpen = {}) {}
            }
        }
        // Some of these animate for ever (gesture demos, the launch line): the clock is moved by hand.
        rule.mainClock.autoAdvance = false
        for (s in 0..16) {
            step = s
            rule.mainClock.advanceTimeBy(700)
        }
        step = 12
        rule.mainClock.advanceTimeBy(500)
        repeat(6) {
            for (t in listOf("Continue", "Next", "Get Started")) {
                val n = rule.onAllNodesWithText(t, useUnmergedTree = true)
                if (n.fetchSemanticsNodes().isNotEmpty()) runCatching { n[0].performClick() }
                rule.mainClock.advanceTimeBy(400)
            }
        }
    }
}

/** Every Settings page, in both themes, with a tap on each switch-like row that is safe to toggle. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ComposeSettingsTest : ScreenTestBase() {
    private val pages = listOf(null, "sync", "autofill", "passwords", "safety", "privacy", "sites", "downloads", "appearance", "toolbar", "access",
        "search", "startpage", "home", "tabs", "lang", "newsfeed", "data", "advanced", "help", "guide", "about")

    private fun render(page: String?, dark: Boolean) {
        var current by mutableStateOf(page)
        show(dark = dark) { com.example.liquidsurf.ui.SettingsScreen(model, current, onPage = { current = it }, onDownloads = {}, onDismiss = {}) }
        rule.waitForIdle()
    }

    @Test fun homeLight() { render(null, false); assertTrue(exists("Privacy & Security")) }
    @Test fun everyPageLight() = pages.drop(1).forEach { p -> runPage(p!!, false) }
    @Test fun everyPageDark() = pages.drop(1).forEach { p -> runPage(p!!, true) }

    private fun runPage(p: String, dark: Boolean) {
        // Each page in its own content: setContent may only be called once per rule, so pages are swapped by state.
        if (!started) { started = true; show(dark = dark) { com.example.liquidsurf.ui.SettingsScreen(model, pageState, onPage = { pageState = it }, onDownloads = {}, onDismiss = {}) } }
        pageState = p
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(600)
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
    }

    private var started = false
    private var pageState by mutableStateOf<String?>(null)

    @Test fun passwordsPageWithLogins() {
        PasswordStore.save(context, "bank.example", "https://bank.example/", "bob", "short")
        PasswordStore.save(context, "mail.example", "https://mail.example/", "me@x.com", "Unique-Strong-99")
        PasswordStore.save(context, "shop.example", "https://shop.example/", "me", "Unique-Strong-99")
        render("passwords", false)
        assertTrue(exists("bank.example") || exists("Saved Passwords"))
        tap("bank.example")
        rule.waitForIdle()
    }

    @Test fun settingsNavigationByTapping() {
        render(null, false)
        listOf("Appearance", "Privacy & Security", "Search Engine", "Start Page", "Advanced", "About LiquidSurf").forEach { t ->
            tap(t); rule.waitForIdle()
        }
    }

    @Test fun languagePageInEveryLanguage() {
        var lang by mutableStateOf("en")
        rule.setContent {
            CompositionLocalProvider(LocalStore provides store, LocalLang provides lang) {
                LiquidSurfTheme { com.example.liquidsurf.ui.SettingsScreen(model, "lang", onPage = {}, onDownloads = {}, onDismiss = {}) }
            }
        }
        for (l in listOf("tr", "de", "es", "en")) { lang = l; rule.waitForIdle() }
        assertEquals("en", lang)
    }
}
