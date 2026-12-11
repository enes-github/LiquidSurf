package com.example.liquidsurf

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.liquidsurf.data.BrowserStore
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.LibrarySheet
import com.example.liquidsurf.ui.LinkContextMenu
import com.example.liquidsurf.ui.LocalLang
import com.example.liquidsurf.ui.MenuSheet
import com.example.liquidsurf.ui.SettingsScreen
import com.example.liquidsurf.ui.WelcomeTour
import com.example.liquidsurf.ui.glass.rememberGlassBackdrop
import com.example.liquidsurf.ui.theme.AccentPalette
import com.example.liquidsurf.ui.theme.LiquidSurfTheme
import com.example.liquidsurf.web.BrowserModel
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Is every label readable? Drawn in the longer languages, with slightly large text. */
@RunWith(AndroidJUnit4::class)
class LayoutTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private lateinit var store: BrowserStore
    private lateinit var model: BrowserModel
    private var language by mutableStateOf("tr")
    private var screen by mutableStateOf<@Composable () -> Unit>({})
    private val cut = LinkedHashSet<String>()

    @Before fun prepare() {
        Harness.prepare()
        ui.mainClock.autoAdvance = false
        ui.runOnUiThread {
            store = BrowserStore(ui.activity.applicationContext)
            model = BrowserModel(ui.activity)
        }
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalStore provides store, LocalLang provides language, LocalDensity provides Density(density.density, 1.15f)) {
                LiquidSurfTheme(darkTheme = true, accent = AccentPalette[0].second, glassRefraction = true) {
                    androidx.compose.runtime.key(screen, language) { screen() }
                }
            }
        }
    }

    @org.junit.After fun tidy() { ui.runOnUiThread { model.tabs.forEach { it.destroy() } } }

    private fun settle() { ui.mainClock.advanceTimeBy(1500); ui.waitForIdle() }

    private fun check(name: String, content: @Composable () -> Unit) {
        for (lang in listOf("tr", "de", "es")) {
            ui.runOnUiThread { language = lang; screen = content }
            settle()
            val texts = ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
            for (node in texts) {
                val layouts = ArrayList<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                val r = layouts.firstOrNull() ?: continue
                val words = r.layoutInput.text.text
                // Addresses and the like are meant to be shortened; they aren't labels.
                if (words.startsWith("http")) continue
                val lines = 0 until r.lineCount
                val shortened = lines.any { r.isLineEllipsized(it) }
                // Drawn past its own box, or lines that never made it onto the screen.
                val clipped = r.didOverflowHeight || lines.any { r.getLineRight(it) - r.getLineLeft(it) > r.size.width + 2f }
                val lost = r.lineCount > 0 && r.getLineEnd(r.lineCount - 1, true) < words.trimEnd().length
                // A word split over two lines because it doesn't fit on one.
                val broken = (0 until r.lineCount - 1).any { val end = r.getLineEnd(it); end in 1 until words.length && words[end - 1].isLetter() && words[end].isLetter() }
                if (shortened || clipped || lost || broken) cut += "$name [$lang]: $words   {dots=$shortened clipped=$clipped lost=$lost broken=$broken}"
            }
        }
    }

    private fun report() = assertTrue("cut off labels:\n" + cut.joinToString("\n"), cut.isEmpty())

    @Test fun theMenuAndItsLinkMenu() {
        check("menu") { MenuSheet(tab = model.current, model = model, backdrop = rememberGlassBackdrop(), onDismiss = {}, onSettings = {}, onLibrary = {}, onDownloads = {}, onFind = {}, onSiteSettings = {}, onRecent = {}) }
        Harness.shot("layout-menu")
        check("link menu") { LinkContextMenu("https://example.com/", rememberGlassBackdrop(), {}, {}, {}, {}, {}) }
        report()
    }

    @Test fun theSettingsPages() {
        for (page in listOf(null, "sync", "autofill", "safety", "privacy", "sites", "downloads", "appearance", "toolbar", "access", "search", "home", "start", "news", "help", "gestures", "tabs", "language", "data", "advanced", "about")) {
            check("settings ${page ?: "home"}") { SettingsScreen(backProgress = { 0f }, model = model, page = page, onPage = {}, onDownloads = {}, onDismiss = {}) }
        }
        report()
    }

    @Test fun theLibraryAndTheTour() {
        check("library") { LibrarySheet(onOpen = {}, onDismiss = {}) }
        check("welcome") { WelcomeTour {} }
        report()
    }
}
