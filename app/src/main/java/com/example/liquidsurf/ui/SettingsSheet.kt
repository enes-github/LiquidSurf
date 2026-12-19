package com.example.liquidsurf.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import android.content.Intent
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.ContentCopy
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Close
import com.example.liquidsurf.data.UpdateState
import com.example.liquidsurf.data.UpdateManager
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.HelpOutline
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.liquidsurf.web.CustomSearchIndex
import com.example.liquidsurf.web.SitePrefs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.theme.AccentPalette
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.SearchEngines
import com.example.liquidsurf.web.syncWebPrefs

// ---------------------------------------------------------------- navigation

internal class Cat(val id: String, val title: String, val subtitle: String, val icon: ImageVector, val tint: Color)

internal val CatSync = Cat("sync", "YılanSoft Account", "Account, sync, sending pages", Icons.Rounded.CloudSync, Color(0xFF1796F6))
internal val CatAutofill = Cat("autofill", "Autofill & Passwords", "Password manager, autofill service", Icons.Rounded.Key, Color(0xFF8E8E93))
internal val CatPasswords = Cat("passwords", "Saved Passwords", "", Icons.Rounded.Key, Color(0xFF8E8E93))
internal val CatSafety = Cat("safety", "Safety Check", "Review your protections", Icons.Rounded.VerifiedUser, Color(0xFF30D158))
internal val CatPrivacy = Cat("privacy", "Privacy & Security", "Cookies, HTTPS, tracking, history", Icons.Rounded.Security, Color(0xFF0A84FF))
internal val CatSites = Cat("sites", "Site Settings", "Permissions and content per site", Icons.Rounded.Tune, Color(0xFFFF9F0A))
internal val CatDownloads = Cat("downloads", "Downloads", "Network, notifications", Icons.Rounded.Download, Color(0xFF64D2FF))
internal val CatAppearance = Cat("appearance", "Appearance", "Theme, accent, background", Icons.Rounded.Palette, Color(0xFFBF5AF2))
internal val CatToolbar = Cat("toolbar", "Toolbar & Gestures", "Address bar, scrolling, swipes", Icons.Rounded.TouchApp, Color(0xFFFF375F))
internal val CatAccess = Cat("access", "Accessibility", "Text size, zoom, haptics", Icons.Rounded.Accessibility, Color(0xFF0A84FF))
internal val CatSearch = Cat("search", "Search Engine", "Default search & suggestions", Icons.Rounded.Search, Color(0xFF5E5CE6))
internal val CatStart = Cat("startpage", "Start Page", "Favorites, news, layout and look", Icons.Rounded.GridView, Color(0xFF5AC8FA))
internal val CatHome = Cat("home", "Homepage & New Tab", "What opens first", Icons.Rounded.Home, Color(0xFFFF9500))
internal val CatTabs = Cat("tabs", "Tabs & Links", "Restore, background tabs, app links", Icons.Rounded.Tab, Color(0xFF30B0C7))
internal val CatLang = Cat("lang", "Language", "App language & translation", Icons.Rounded.Translate, Color(0xFF34C759))
internal val CatNews = Cat("newsfeed", "News Feed", "News language, source, topics and layout", Icons.Rounded.RssFeed, Color(0xFFFF6B35))
internal val CatData = Cat("data", "Import, Export & Data", "Chrome import, bookmarks, clear data", Icons.Rounded.ImportExport, Color(0xFF8E8E93))
internal val CatBackup = Cat("backup", "Backup & Restore", "On your account or in a file", Icons.Rounded.SettingsBackupRestore, Color(0xFF30B0C7))
internal val CatAdvanced = Cat("advanced", "Advanced", "Developer options, reset", Icons.Rounded.Build, Color(0xFF8E8E93))
internal val CatHelp = Cat("help", "Help & Feedback", "Gesture guide, report a problem", Icons.Rounded.HelpOutline, Color(0xFF5E5CE6))
internal val CatCustomize = Cat("customize", "Customize Toolbar", "Buttons, holds, the menu's quick row", Icons.Rounded.TouchApp, Color(0xFF0A84FF))
internal val CatWatched = Cat("watched", "Watched Pages", "Told when a page changes", Icons.Rounded.Notifications, Color(0xFFFF9500))
internal val CatReport = Cat("report", "Privacy Report", "What was blocked this week", Icons.Rounded.Shield, Color(0xFF30D158))
internal val CatBangs = Cat("bangs", "Search Shortcuts", "!w, !yt, !m and your own", Icons.Rounded.Search, Color(0xFF5E5CE6))
internal val CatExtensions = Cat("extensions", "Extensions", "User scripts and simple Chrome extensions", Icons.Rounded.Extension, Color(0xFF5E5CE6))
internal val CatStore = Cat("store", "Extension Store", "", Icons.Rounded.Extension, Color(0xFF0A84FF))
internal val CatStoreResults = Cat("storeresults", "Results", "", Icons.Rounded.Extension, Color(0xFF0A84FF))
internal val CatStoreScript = Cat("storescript", "Script", "", Icons.Rounded.Extension, Color(0xFF0A84FF))
internal val CatExtension = Cat("extension", "Extension", "", Icons.Rounded.Extension, Color(0xFF5E5CE6))
internal val CatGuide = Cat("guide", "Gesture Guide", "", Icons.Rounded.TouchApp, Color(0xFF5E5CE6))
internal val CatAbout = Cat("about", "About LiquidSurf", "Version, engine, app info", Icons.Rounded.Info, Color(0xFF8E8E93))

internal val AllCats = listOf(CatSync, CatAutofill, CatPasswords, CatSafety, CatPrivacy, CatSites, CatDownloads, CatAppearance, CatToolbar, CatAccess,
    CatSearch, CatStart, CatNews, CatHome, CatTabs, CatLang, CatBackup, CatData, CatAdvanced, CatHelp, CatGuide, CatAbout, CatCustomize, CatWatched, CatReport, CatBangs, CatExtensions, CatExtension, CatStore, CatStoreResults, CatStoreScript).associateBy { it.id }

/** The page a sub-page returns to (null = the Settings list). */
fun settingsParent(p: String?): String? = when (p) {
    "newsfeed" -> "startpage"
    "guide" -> "help"
    "passwords" -> "autofill"
    "customize" -> "toolbar"
    "watched" -> "tabs"
    "report" -> "privacy"
    "bangs" -> "search"
    "extension" -> "extensions"
    "store" -> "extensions"
    "storeresults" -> "store"
    "storescript" -> if (StoreModel.fromResults) "storeresults" else "store"
    "startpage", "toolbar" -> if (SettingsNav.fromAppearance) "appearance" else null
    else -> null
}

/** Settings home, then each page down to [page]. */
private fun settingsChain(page: String?): List<String?> =
    listOf<String?>(null) + generateSequence(page) { settingsParent(it) }.toList().reversed()

/** Remembers that the Start Page settings were opened from Appearance, so Back returns there. */
object SettingsNav {
    var fromAppearance = false
}

@Composable
fun SettingsScreen(
    model: BrowserModel,
    page: String?,
    onPage: (String?) -> Unit,
    onDownloads: () -> Unit,
    onDismiss: () -> Unit,
    backProgress: () -> Float = { 0f },
) {
    val c = AppTheme.colors
    val store = LocalStore.current
    val screenBg = if (c.isDark) c.background else c.elevated
    var clearOpen by remember { mutableStateOf(false) }

    // Every link in Settings goes through here: Settings closes, so the page it opened is what you see.
    fun openPage(url: String) { onDismiss(); model.newTab(url = url, select = true) }

    val pageBody: @Composable (String?) -> Unit = { p ->
            if (p == null) {
                SettingsHome(onOpen = { SettingsNav.fromAppearance = false; onPage(it) }, onDismiss = onDismiss)
            } else {
                val cat = AllCats[p]
                // Back is named after the page it goes back to (Autofill & Passwords, not always Settings).
                val parentTitle = settingsParent(p)?.let { AllCats[it]?.title } ?: "Settings"
                SettingsPage(title = (if (p == "extension") ExtNav.selected?.let { com.example.liquidsurf.web.Extensions.item(it)?.name } else null) ?: cat?.title ?: "Settings", onBack = { onPage(settingsParent(p)) }, onDone = onDismiss, backLabel = parentTitle) {
                    when (p) {
                        "sync" -> AccountSyncPage(onOpenUrl = ::openPage, onOpenPage = onPage)
                        "backup" -> BackupPage(onOpenPage = onPage)
                        "autofill" -> AutofillPage(onOpenPage = onPage, onOpenUrl = ::openPage)
                        "passwords" -> PasswordsPage()
                        "safety" -> SafetyPage()
                        "privacy" -> PrivacyPage(model, onClear = { clearOpen = true }, onOpenPage = onPage)
                        "report" -> PrivacyReportPage()
                        "sites" -> SitesPage(model)
                        "downloads" -> DownloadsPage(onDownloads)
                        "appearance" -> AppearancePage(model, onOpenPage = { SettingsNav.fromAppearance = true; onPage(it) })
                        "toolbar" -> ToolbarPage(onOpenPage = onPage)
                        "customize" -> CustomizeToolbarPage()
                        "access" -> AccessibilityPage(model)
                        "search" -> SearchPage(model, onOpenPage = onPage)
                        "bangs" -> SearchShortcutsPage()
                        "extensions" -> ExtensionsPage(onOpenPage = { pg ->
                            // The store opened from here knows the site in front ("Works on this site"); never from a private tab.
                            if (pg == "store") StoreModel.openedFor = model.current?.takeIf { !it.isBlank && !it.incognito }?.let { com.example.liquidsurf.web.Extensions.siteOf(it.url) }?.ifBlank { null }
                            onPage(pg)
                        }, onOpenUrl = ::openPage, privateNow = model.current?.incognito == true)
                        "extension" -> ExtensionDetailPage(onBack = { onPage("extensions") })
                        "store" -> ExtensionStorePage(onOpenPage = onPage, onOpenUrl = ::openPage)
                        "storeresults" -> StoreResultsPage(onOpenPage = onPage, onOpenUrl = ::openPage)
                        "storescript" -> StoreScriptPage(onOpenUrl = ::openPage)
                        "home" -> HomePage(model)
                        "startpage" -> StartPageSettings(onOpenPage = onPage)
                        "newsfeed" -> NewsFeedPage()
                        "help" -> HelpPage(onDismiss, onOpenPage = onPage, onOpenUrl = ::openPage)
                        "guide" -> GuidePage()
                        "tabs" -> TabsPage(model, onOpenPage = onPage)
                        "watched" -> WatchedPagesPage()
                        "lang" -> LanguagePage()
                        "data" -> DataPage(onClear = { clearOpen = true })
                        "advanced" -> AdvancedPage(model)
                        "about" -> AboutPage(onOpenUrl = ::openPage)
                    }
                }
            }
        
    }
    var shown by remember { mutableStateOf(settingsChain(page)) }
    val slide = remember { androidx.compose.animation.core.Animatable(0f) }      // how far off-screen the top page is
    androidx.compose.runtime.LaunchedEffect(page) {
        val target = settingsChain(page)
        when {
            BackSwipe.swapping || target == shown -> { shown = target; slide.snapTo(0f) }
            target.size > shown.size -> { slide.snapTo(1f); shown = target; slide.animateTo(0f, tween(280)) }
            else -> { slide.animateTo(1f, tween(240)); shown = target; slide.snapTo(0f) }
        }
    }

    Box(Modifier.fillMaxSize().background(screenBg)) {
        // The pages form a stack that stays composed: going back only removes the top one, so the page
        // underneath (what the back swipe shows) is the very same one you land on — nothing is rebuilt.
        val layers = if (BackSwipe.swapping) settingsChain(page) else shown
        layers.forEachIndexed { i, p ->
            androidx.compose.runtime.key(p) {
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer {
                            val top = layers.lastIndex
                            val off = if (top > 0) maxOf(slide.value, backProgress()) else 0f
                            when {
                                i == top -> { translationX = size.width * off; if (off > 0.001f) shadowElevation = 24.dp.toPx() }
                                i == top - 1 -> { translationX = -size.width * 0.25f * (1f - off); alpha = if (off > 0.001f) 1f else 0f }
                                else -> alpha = 0f
                            }
                        }
                        .background(screenBg)
                        .pointerInput(Unit) {},          // touches never fall through to a covered page
                ) { pageBody(p) }
            }
        }

        AnimatedVisibility(clearOpen, enter = fadeIn() + scaleIn(initialScale = 0.92f), exit = fadeOut() + scaleOut(targetScale = 0.92f)) {
            ClearDataDialog(
                onDismiss = { clearOpen = false },
                onClear = { history, cookies, cache, since, everywhere ->
                    // Before the history goes: the sites you visited in the range are what the cookies are cleared by.
                    if (cookies) model.clearCookiesSince(store.library.history.toList(), since)
                    if (history) {
                        // "This Phone": tell sync these were not deleted by you, so other devices keep them.
                        if (!everywhere) store.sync.keepOnAccount(store.library.history.filter { since <= 0L || it.time >= since })
                        store.library.clearHistory(since)
                        model.clearTrails()
                    }
                    if (cache) model.clearCache()
                    clearOpen = false
                },
            )
        }
    }
}

@Composable
internal fun SettingsHome(onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = Gutter, end = Gutter, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Settings", style = AppTheme.type.largeTitle, color = c.label, modifier = Modifier.weight(1f))
            Text("Done", style = AppTheme.type.headline, color = c.accent,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onDismiss).padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(18.dp))
        Group { AccountCard(onClick = { onOpen("sync") }) }
        Spacer(Modifier.height(18.dp))
        if (com.example.liquidsurf.web.PrivateProfile.supported) {
            ProfilesRow()
            Spacer(Modifier.height(18.dp))
        }
        NavGroup(listOf(CatAutofill, CatSafety), onOpen)
        Spacer(Modifier.height(18.dp))
        NavGroup(listOf(CatPrivacy, CatSites, CatExtensions, CatDownloads), onOpen)
        Spacer(Modifier.height(18.dp))
        NavGroup(listOf(CatAppearance, CatToolbar, CatAccess), onOpen)
        Spacer(Modifier.height(18.dp))
        NavGroup(listOf(CatSearch, CatStart, CatHome, CatTabs, CatLang), onOpen)
        Spacer(Modifier.height(18.dp))
        Group {
            ActionRow("Make LiquidSurf the Default Browser", Icons.AutoMirrored.Rounded.OpenInNew) {
                runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
        Spacer(Modifier.height(18.dp))
        NavGroup(listOf(CatBackup, CatData, CatAdvanced, CatHelp, CatAbout), onOpen)
        Spacer(Modifier.height(16.dp))
        Text("LiquidSurf · A Liquid Glass web browser", style = AppTheme.type.footnote, color = c.tertiaryLabel,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter))
        Spacer(Modifier.navigationBarsPadding().height(40.dp))
    }
    StatusScrim()
    }
}

/**
 * The fade under the status bar on scrolling pages (as on the browser screen): content scrolling up melts into
 * the page colour instead of running into the clock.
 */
@Composable
internal fun StatusScrim() {
    val c = AppTheme.colors
    val bg = if (c.isDark) c.background else c.elevated
    val inset = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        Modifier.fillMaxWidth().height(inset + 16.dp)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to bg, 0.62f to bg.copy(alpha = 0.92f), 1f to bg.copy(alpha = 0f))),
    )
}

@Composable
internal fun NavGroup(cats: List<Cat>, onOpen: (String) -> Unit) {
    Group {
        cats.forEachIndexed { i, cat ->
            if (i > 0) RowDivider()
            NavRow(cat) { onOpen(cat.id) }
        }
    }
}

@Composable
internal fun NavRow(cat: Cat, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(cat.tint), contentAlignment = Alignment.Center) {
            Icon(cat.icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(cat.title, style = AppTheme.type.callout, color = c.label)
            Text(cat.subtitle, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.tertiaryLabel, modifier = Modifier.size(22.dp))
    }
}

@Composable
internal fun SettingsPage(title: String, onBack: () -> Unit, onDone: () -> Unit, backLabel: String = "Settings", content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    val scroll = rememberScrollState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        // The round back button and the page's large title share one row (as in LiquidTube); it stays at the top,
        // and the title shrinks to a compact one as the page scrolls. "Done" is only on the top level.
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = Gutter - 4.dp, end = Gutter, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp)
                    .graphicsLayer { shadowElevation = 6.dp.toPx(); shape = CircleShape; clip = true }
                    .background(if (c.isDark) Color.White.copy(alpha = 0.12f) else Color.White)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, I18n.fmt("Back to {page}", LocalLang.current, "page" to I18n.tr(backLabel, LocalLang.current)), tint = c.accent, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(12.dp))
            // Long titles (Turkish, German, Spanish) never end in "…": one line, shrinking to 24sp if it must; if even that
            // doesn't fit, two lines (whole words).
            val words = I18n.tr(title, LocalLang.current)
            var twoLines by remember(words) { mutableStateOf(false) }
            val big = AppTheme.type.largeTitle
            androidx.compose.foundation.text.BasicText(
                words, style = big.copy(color = c.label), maxLines = if (twoLines) 2 else 1, softWrap = true,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                    minFontSize = if (twoLines) 20.sp else 24.sp, maxFontSize = big.fontSize, stepSize = 1.sp,
                ),
                onTextLayout = { if (!twoLines && it.hasVisualOverflow) twoLines = true },
                modifier = Modifier.weight(1f).graphicsLayer {
                    val k = headerCollapse(scroll.value.toFloat(), with(density) { 80.dp.toPx() })
                    val sc = 1f - 0.4f * k
                    scaleX = sc; scaleY = sc
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                },
            )
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll)) {
            // Clear room under the title row before the first card (more than between sections); it scrolls with the
            // page, and the title only shrinks in its graphics layer, so nothing jumps.
            Spacer(Modifier.height(22.dp))
            content()
            Spacer(Modifier.navigationBarsPadding().height(48.dp))
        }
    }
    StatusScrim()
    }
}

/** How far a page's large title has shrunk (0 = full size, 1 = compact) after scrolling [scrolled] of [over] pixels. */
internal fun headerCollapse(scrolled: Float, over: Float): Float = (scrolled / over.coerceAtLeast(1f)).coerceIn(0f, 1f)

// ---------------------------------------------------------------- shared bits

@Composable
internal fun Note(text: String) {
    Text(text, style = AppTheme.type.footnote, color = AppTheme.colors.secondaryLabel,
        modifier = Modifier.padding(start = Gutter + 4.dp, end = Gutter + 4.dp, top = 8.dp))
}

@Composable
internal fun TextFieldRow(label: String, value: String, placeholder: String, onChange: (String) -> Unit) {
    val c = AppTheme.colors
    var text by remember { mutableStateOf(value) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, style = AppTheme.type.callout, color = c.label)
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(if (c.isDark) Color.White.copy(0.07f) else Color.Black.copy(0.05f))
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            BasicTextField(
                value = text, onValueChange = { text = it; onChange(it) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                textStyle = AppTheme.type.callout.copy(color = c.label),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                decorationBox = { inner ->
                    if (text.isEmpty()) Text(placeholder, style = AppTheme.type.callout, color = c.tertiaryLabel, maxLines = 1)
                    inner()
                },
            )
        }
    }
}

@Composable
internal fun ValueRow(title: String, value: String) {
    val c = AppTheme.colors
    PaddedRow {
        if (value.length <= 18) {
            Text(title, style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(value, style = AppTheme.type.subhead, color = c.secondaryLabel, maxLines = 1)
        } else {
            // A long value sits under its title and reads from the left.
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(title, style = AppTheme.type.callout, color = c.label)
                Text(value, style = AppTheme.type.subhead, color = c.secondaryLabel)
            }
        }
    }
}

internal fun applyAll(model: BrowserModel, settings: com.example.liquidsurf.data.AppSettings) { syncWebPrefs(settings); model.reapplyPrefs() }

// ---------------------------------------------------------------- pages
