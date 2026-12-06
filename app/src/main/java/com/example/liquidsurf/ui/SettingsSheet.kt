package com.example.liquidsurf.ui

import android.content.Intent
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
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tab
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
import androidx.compose.material3.Icon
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
import com.example.liquidsurf.web.isGoogleSignedIn
import com.example.liquidsurf.web.syncWebPrefs

// ---------------------------------------------------------------- navigation

private class Cat(val id: String, val title: String, val subtitle: String, val icon: ImageVector, val tint: Color)

private val CatSync = Cat("sync", "Sync & Google", "Account, Drive sync, sending pages", Icons.Rounded.CloudSync, Color(0xFF4285F4))
private val CatAutofill = Cat("autofill", "Autofill & Passwords", "Password manager, autofill service", Icons.Rounded.Key, Color(0xFF8E8E93))
private val CatSafety = Cat("safety", "Safety Check", "Review your protections", Icons.Rounded.VerifiedUser, Color(0xFF30D158))
private val CatPrivacy = Cat("privacy", "Privacy & Security", "Cookies, HTTPS, tracking, history", Icons.Rounded.Security, Color(0xFF0A84FF))
private val CatSites = Cat("sites", "Site Settings", "Permissions and content per site", Icons.Rounded.Tune, Color(0xFFFF9F0A))
private val CatDownloads = Cat("downloads", "Downloads", "Network, notifications", Icons.Rounded.Download, Color(0xFF64D2FF))
private val CatAppearance = Cat("appearance", "Appearance", "Theme, accent, glass, dark pages", Icons.Rounded.Palette, Color(0xFFBF5AF2))
private val CatToolbar = Cat("toolbar", "Toolbar & Gestures", "Address bar, scrolling, swipes", Icons.Rounded.TouchApp, Color(0xFFFF375F))
private val CatAccess = Cat("access", "Accessibility", "Text size, zoom, haptics", Icons.Rounded.Accessibility, Color(0xFF0A84FF))
private val CatSearch = Cat("search", "Search Engine", "Default search & suggestions", Icons.Rounded.Search, Color(0xFF5E5CE6))
private val CatStart = Cat("startpage", "Start Page", "Favorites, news, layout and look", Icons.Rounded.GridView, Color(0xFF5AC8FA))
private val CatHome = Cat("home", "Homepage & New Tab", "What opens first", Icons.Rounded.Home, Color(0xFFFF9500))
private val CatTabs = Cat("tabs", "Tabs & Links", "Restore, background tabs, app links", Icons.Rounded.Tab, Color(0xFF30B0C7))
private val CatLang = Cat("lang", "Languages", "App language & translation", Icons.Rounded.Translate, Color(0xFF34C759))
private val CatNews = Cat("newsfeed", "News Feed", "News language, source, topics and layout", Icons.Rounded.RssFeed, Color(0xFFFF6B35))
private val CatData = Cat("data", "Import, Export & Data", "Chrome import, bookmarks, clear data", Icons.Rounded.ImportExport, Color(0xFF8E8E93))
private val CatAdvanced = Cat("advanced", "Advanced", "Developer options, reset", Icons.Rounded.Build, Color(0xFF8E8E93))
private val CatHelp = Cat("help", "Help & Feedback", "Gesture guide, report a problem", Icons.Rounded.HelpOutline, Color(0xFF5E5CE6))
private val CatGuide = Cat("guide", "Gesture Guide", "", Icons.Rounded.TouchApp, Color(0xFF5E5CE6))
private val CatAbout = Cat("about", "About LiquidSurf", "Version, engine, app info", Icons.Rounded.Info, Color(0xFF8E8E93))

private val AllCats = listOf(CatSync, CatAutofill, CatSafety, CatPrivacy, CatSites, CatDownloads, CatAppearance, CatToolbar, CatAccess,
    CatSearch, CatStart, CatNews, CatHome, CatTabs, CatLang, CatData, CatAdvanced, CatHelp, CatGuide, CatAbout).associateBy { it.id }

/** The page a sub-page returns to (null = the Settings list). */
fun settingsParent(p: String?): String? = when (p) {
    "newsfeed" -> "startpage"
    "guide" -> "help"
    "startpage" -> if (SettingsNav.fromAppearance) "appearance" else null
    else -> null
}

/** Remembers that the Start Page settings were opened from Appearance, so Back returns there. */
object SettingsNav {
    var fromAppearance = false
    private val scrolls = HashMap<String, androidx.compose.foundation.ScrollState>()
    /** One scroll state per settings page, kept for the life of the app so each page reopens where you left it. */
    fun scroll(key: String) = scrolls.getOrPut(key) { androidx.compose.foundation.ScrollState(0) }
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
    var signedIn by remember { mutableStateOf(isGoogleSignedIn()) }

    val pageBody: @Composable (String?) -> Unit = { p ->
            if (p == null) {
                SettingsHome(signedIn = signedIn, onOpen = { SettingsNav.fromAppearance = false; onPage(it) }, onDismiss = onDismiss)
            } else {
                val cat = AllCats[p]
                SettingsPage(title = cat?.title ?: "Settings", onBack = { onPage(settingsParent(p)) }, onDone = onDismiss) {
                    when (p) {
                        "sync" -> SyncPage(model, signedIn, onSignedIn = { signedIn = it }, onDismiss)
                        "autofill" -> AutofillPage(model, onDismiss)
                        "safety" -> SafetyPage()
                        "privacy" -> PrivacyPage(model, onClear = { clearOpen = true })
                        "sites" -> SitesPage(model)
                        "downloads" -> DownloadsPage(onDownloads)
                        "appearance" -> AppearancePage(model, onOpenPage = { SettingsNav.fromAppearance = true; onPage(it) })
                        "toolbar" -> ToolbarPage()
                        "access" -> AccessibilityPage(model)
                        "search" -> SearchPage(model)
                        "home" -> HomePage(model)
                        "startpage" -> StartPageSettings(onOpenPage = onPage)
                        "newsfeed" -> NewsFeedPage()
                        "help" -> HelpPage(model, onDismiss, onOpenPage = onPage)
                        "guide" -> GuidePage()
                        "tabs" -> TabsPage(model)
                        "lang" -> LanguagePage()
                        "data" -> DataPage(onClear = { clearOpen = true })
                        "advanced" -> AdvancedPage(model)
                        "about" -> AboutPage()
                    }
                }
            }
        
    }
    Box(Modifier.fillMaxSize().background(screenBg)) {
        // Predictive back inside a sub-page: the page shrinks away and the PARENT settings page shows through
        // (not the website behind Settings).
        val sub = page != null
        if (sub && backProgress() > 0.001f) Box(Modifier.fillMaxSize()) { pageBody(settingsParent(page)) }
        Box(Modifier.fillMaxSize().then(if (sub) Modifier.predictiveBackLook(backProgress).background(screenBg) else Modifier)) {
        AnimatedContent(
                targetState = page,
                transitionSpec = {
                    // Forward = going deeper (Settings → page → sub-page); anything else slides back.
                    fun depth(p: String?) = when (p) {
                    null -> 0
                    "newsfeed" -> if (SettingsNav.fromAppearance) 3 else 2
                    "guide" -> 2
                    "startpage" -> if (SettingsNav.fromAppearance) 2 else 1
                    else -> 1
                }
                    if (depth(targetState) > depth(initialState)) {
                        (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(260)) { -it / 4 } + fadeOut(tween(160)))
                    } else {
                        (slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(160)))
                    }
                },
                label = "settingsPage",
            ) { p ->
                pageBody(p)
            }
    
        }

        AnimatedVisibility(clearOpen, enter = fadeIn() + scaleIn(initialScale = 0.92f), exit = fadeOut() + scaleOut(targetScale = 0.92f)) {
            ClearDataDialog(
                onDismiss = { clearOpen = false },
                onClear = { history, cookies, cache, since ->
                    if (history) store.library.clearHistory(since)
                    if (cookies) { model.clearCookies(); signedIn = false }
                    if (cache) model.clearCache()
                    clearOpen = false
                },
            )
        }
    }
}

@Composable
private fun SettingsHome(signedIn: Boolean, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(SettingsNav.scroll("home"))) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = Gutter, end = Gutter, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Settings", style = AppTheme.type.largeTitle, color = c.label, modifier = Modifier.weight(1f))
            Text("Done", style = AppTheme.type.headline, color = c.accent,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onDismiss).padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Group { AccountCard(signedIn = signedIn, onClick = { onOpen("sync") }) }
        Spacer(Modifier.height(18.dp))
        NavGroup(listOf(CatSync, CatAutofill, CatSafety), onOpen)
        Spacer(Modifier.height(18.dp))
        NavGroup(listOf(CatPrivacy, CatSites, CatDownloads), onOpen)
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
        NavGroup(listOf(CatData, CatAdvanced, CatHelp, CatAbout), onOpen)
        Spacer(Modifier.height(16.dp))
        Text("LiquidSurf · A Liquid Glass web browser", style = AppTheme.type.footnote, color = c.tertiaryLabel,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter))
        Spacer(Modifier.navigationBarsPadding().height(40.dp))
    }
}

@Composable
private fun NavGroup(cats: List<Cat>, onOpen: (String) -> Unit) {
    Group {
        cats.forEachIndexed { i, cat ->
            if (i > 0) RowDivider()
            NavRow(cat) { onOpen(cat.id) }
        }
    }
}

@Composable
private fun NavRow(cat: Cat, onClick: () -> Unit) {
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
            Text(cat.subtitle, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.tertiaryLabel, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SettingsPage(title: String, onBack: () -> Unit, onDone: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxSize().verticalScroll(SettingsNav.scroll(title))) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, end = Gutter, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Back", tint = c.accent, modifier = Modifier.size(30.dp))
            }
            Text("Settings", style = AppTheme.type.callout, color = c.accent, modifier = Modifier.weight(1f).clickable(onClick = onBack))
            Text("Done", style = AppTheme.type.headline, color = c.accent,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onDone).padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Text(title, style = AppTheme.type.title1, color = c.label, modifier = Modifier.padding(start = Gutter + 4.dp, end = Gutter, bottom = 4.dp))
        content()
        Spacer(Modifier.navigationBarsPadding().height(48.dp))
    }
}

// ---------------------------------------------------------------- shared bits

@Composable
private fun Note(text: String) {
    Text(text, style = AppTheme.type.footnote, color = AppTheme.colors.secondaryLabel,
        modifier = Modifier.padding(start = Gutter + 4.dp, end = Gutter + 4.dp, top = 8.dp))
}

@Composable
private fun TextFieldRow(label: String, value: String, placeholder: String, onChange: (String) -> Unit) {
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
private fun ValueRow(title: String, value: String) {
    val c = AppTheme.colors
    PaddedRow {
        Text(title, style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, style = AppTheme.type.subhead, color = c.secondaryLabel, maxLines = 2, modifier = Modifier.weight(1.3f, fill = false),
            textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

private fun applyAll(model: BrowserModel, settings: com.example.liquidsurf.data.AppSettings) { syncWebPrefs(settings); model.reapplyPrefs() }

// ---------------------------------------------------------------- pages

@Composable
private fun ColumnScope.SyncPage(model: BrowserModel, signedIn: Boolean, onSignedIn: (Boolean) -> Unit, onDismiss: () -> Unit) {
    val store = LocalStore.current
    val sync = LocalSync.current
    val syncState = store.sync
    GroupLabel("Google Account")
    Group {
        AccountCard(signedIn = signedIn, onClick = {
            onDismiss()
            if (signedIn) model.newTab(url = "https://myaccount.google.com/", select = true)
            else model.signInTabId = model.newTab(url = "https://accounts.google.com/ServiceLogin?continue=" + Uri.encode("https://myaccount.google.com/"), select = true).id
        })
        if (signedIn) {
            RowDivider()
            ActionRow("Sign Out of Google", Icons.AutoMirrored.Rounded.Logout, destructive = true) { model.clearCookies(); onSignedIn(false) }
        }
    }
    GroupLabel("Sync")
    Group {
        if (!syncState.enabled) {
            ActionRow("Turn On Sync with Google Drive", Icons.Rounded.CloudSync) { sync?.enable() }
        } else {
            ValueRow("Status", syncState.status)
            RowDivider()
            ActionRow(if (syncState.busy) "Syncing…" else "Sync Now", Icons.Rounded.CloudSync) { sync?.syncNow(interactive = true) }
            RowDivider()
            ActionRow("Turn Off Sync", null, destructive = true) { sync?.disable() }
        }
    }
    Note("Bookmarks, history and pages you send sync between your LiquidSurf devices through a private, hidden Google Drive folder. Chrome's own sync service can't be used by other apps, so Chrome devices aren't part of it — use Import & Export for those.")
    // What Google needs to recognise this build (the OAuth client is made from these two values).
    val ctx = LocalContext.current
    val sha1 = remember { signingSha1(ctx) }
    fun copy(label: String, text: String) {
        (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
            .setPrimaryClip(android.content.ClipData.newPlainText(label, text))
        android.widget.Toast.makeText(ctx, "Copied", android.widget.Toast.LENGTH_SHORT).show()
    }
    GroupLabel("Sign-in Setup")
    Group {
        ValueRow("Package", ctx.packageName)
        RowDivider()
        ValueRow("SHA-1", sha1)
        RowDivider()
        ActionRow("Copy SHA-1", Icons.Rounded.ContentCopy) { copy("SHA-1", sha1) }
        RowDivider()
        ActionRow("Open Google Cloud Credentials", Icons.AutoMirrored.Rounded.OpenInNew) { onDismiss(); model.newTab(url = "https://console.cloud.google.com/apis/credentials", select = true) }
    }
    Note("If sign-in says Google blocked it: create an OAuth client of type Android with this package and SHA-1, enable the Drive API, and add your account as a test user. Details are in the README.")
}

@Composable
private fun ColumnScope.AutofillPage(model: BrowserModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    GroupLabel("Passwords")
    Group {
        // The in-app Drive sign-in is separate from the website session, so go via Google's sign-in if needed.
        ActionRow("Google Password Manager", Icons.AutoMirrored.Rounded.OpenInNew) {
            onDismiss()
            model.newTab(
                url = if (isGoogleSignedIn()) "https://passwords.google.com"
                else "https://accounts.google.com/ServiceLogin?continue=" + Uri.encode("https://passwords.google.com"),
                select = true,
            )
        }
        RowDivider()
        ActionRow("Autofill Service", Icons.AutoMirrored.Rounded.OpenInNew) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).setData(Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
    }
    Note("LiquidSurf uses Android's autofill framework. Pick your password manager (Google, 1Password, Bitwarden…) as the Autofill Service and it will offer to save and fill logins on any page.")
}

@Composable
private fun ColumnScope.SafetyPage() {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    val items: List<Triple<String, Boolean, () -> Unit>> = listOf(
        Triple("Safe Browsing", st.safeBrowsing) { st.updateSafeBrowsing(true) },
        Triple("HTTPS-only mode", st.httpsOnly) { st.updateHttpsOnly(true) },
        Triple("Cross-site cookies blocked", st.blockThirdPartyCookies) { st.updateBlockThirdPartyCookies(true) },
        Triple("Ads & trackers blocked", st.adBlock) { st.updateAdBlock(true) },
        Triple("Pop-ups blocked", st.blockPopups) { st.updateBlockPopups(true) },
        Triple("Tracking opt-out signals", st.doNotTrack && st.globalPrivacyControl) { st.updateDoNotTrack(true); st.updateGlobalPrivacyControl(true) },
    )
    val on = items.count { it.second }
    GroupLabel("Protections")
    Group {
        PaddedRow {
            Icon(if (on == items.size) Icons.Rounded.VerifiedUser else Icons.Rounded.Security, null,
                tint = if (on == items.size) Color(0xFF30D158) else Color(0xFFFF9F0A), modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(if (on == items.size) "You're well protected" else "$on of ${items.size} protections on", style = AppTheme.type.headline, color = c.label)
                Text("Based on your current settings", style = AppTheme.type.footnote, color = c.secondaryLabel)
            }
        }
        items.forEach { (label, ok, fix) ->
            RowDivider()
            Row(
                Modifier.fillMaxWidth().then(if (!ok) Modifier.clickable { fix(); syncWebPrefs(st) } else Modifier).padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null,
                    tint = if (ok) Color(0xFF30D158) else Color(0xFFFF9F0A), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(label, style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
                if (!ok) Text("Turn on", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = c.accent)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Group {
        ActionRow("Turn On All Recommended", Icons.Rounded.VerifiedUser) { items.forEach { if (!it.second) it.third() }; syncWebPrefs(st) }
    }
}

@Composable
private fun ColumnScope.PrivacyPage(model: BrowserModel, onClear: () -> Unit) {
    val st = LocalStore.current.settings
    fun apply() = applyAll(model, st)
    GroupLabel("Security")
    Group {
        ToggleRow("Safe Browsing", "Warn about dangerous sites", st.safeBrowsing) { st.updateSafeBrowsing(it); apply() }
        RowDivider()
        ToggleRow("Always Use Secure Connections", "Upgrade http:// pages to https:// when possible", st.httpsOnly) { st.updateHttpsOnly(it); apply() }
    }
    GroupLabel("Cookies")
    Group {
        ToggleRow("Accept Cookies", "Allow sites to store cookies", st.acceptCookies) { st.updateAcceptCookies(it); apply() }
        RowDivider()
        ToggleRow("Block Cross-Site Cookies", "Prevent third-party tracking cookies", st.blockThirdPartyCookies, enabled = st.acceptCookies) { st.updateBlockThirdPartyCookies(it); apply() }
    }
    GroupLabel("Tracking")
    Group {
        ToggleRow("Block Ads & Trackers", "Hide banner ads and block tracking networks", st.adBlock) { st.updateAdBlock(it); apply() }
        RowDivider()
        ToggleRow("Remove Tracking from Links", "Strip utm_, fbclid, gclid… when you open or copy a link", st.stripTracking) { st.updateStripTracking(it); apply() }
        RowDivider()
        ToggleRow("Keep Blocklists Updated", "Refresh the ad and tracker lists weekly", st.blocklistUpdates, enabled = st.adBlock) { st.updateBlocklistUpdates(it) }
        RowDivider()
        BlocklistRow()
        RowDivider()
        ToggleRow("Send \"Do Not Track\"", "Ask sites not to track you", st.doNotTrack) { st.updateDoNotTrack(it); apply() }
        RowDivider()
        ToggleRow("Global Privacy Control", "Tell sites not to sell or share your data", st.globalPrivacyControl) { st.updateGlobalPrivacyControl(it); apply() }
    }
    GroupLabel("Private Tabs")
    Group {
        ToggleRow("Hide Private Tabs in Recent Apps", "Blocks screenshots and blanks the app preview", st.privateSecure) { st.updatePrivateSecure(it) }
        RowDivider()
        ToggleRow("Lock Private Tabs", "Ask for your fingerprint or screen lock to open them", st.lockPrivate) { st.updateLockPrivate(it) }
    }
    GroupLabel("History")
    Group {
        ToggleRow("Save Browsing History", "Remember the pages you visit", st.saveHistory) { st.updateSaveHistory(it); apply() }
        RowDivider()
        ToggleRow("Clear Data on Exit", "Wipe history & cookies when you quit", st.clearOnExit) { st.updateClearOnExit(it) }
        RowDivider()
        ActionRow("Clear Browsing Data…", null, destructive = true, onClick = onClear)
    }
}

@Composable
private fun ColumnScope.SitesPage(model: BrowserModel) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    fun apply() = applyAll(model, st)
    var version by remember { mutableIntStateOf(0) }
    GroupLabel("Permissions (default for all sites)")
    Group {
        SitePrefs.kindNames.forEachIndexed { kind, name ->
            var v by remember(version, kind) { mutableIntStateOf(SitePrefs.defaults[kind]) }
            PaddedRow { Text(name, style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f)) }
            Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                SegmentedControl(listOf("Ask", "Block"), if (v == SitePrefs.BLOCK) 1 else 0) { i ->
                    v = if (i == 1) SitePrefs.BLOCK else SitePrefs.ASK; SitePrefs.setDefault(kind, v)
                }
            }
            if (kind < 2) RowDivider()
        }
    }
    GroupLabel("Content")
    Group {
        ToggleRow("JavaScript", "Let sites run scripts", st.javaScript) { st.updateJavaScript(it); apply() }
        RowDivider()
        ToggleRow("Block Pop-ups", "Stop sites opening extra windows", st.blockPopups) { st.updateBlockPopups(it); apply() }
        RowDivider()
        ToggleRow("Load Images", "Show pictures on pages", st.loadImages) { st.updateLoadImages(it); apply() }
        RowDivider()
        ToggleRow("Autoplay Media", "Allow video & audio to start on their own", st.autoplay) { st.updateAutoplay(it); apply() }
        RowDivider()
        ToggleRow("Desktop Site by Default", "Request the desktop version in new tabs", st.desktopByDefault) { st.updateDesktopByDefault(it); apply() }
    }
    val hosts = remember(version) { SitePrefs.savedHosts() }
    GroupLabel("All Sites")
    Group {
        if (hosts.isEmpty()) {
            PaddedRow { Text("No saved site permissions yet", style = AppTheme.type.callout, color = c.secondaryLabel) }
        } else {
            hosts.forEachIndexed { i, h ->
                if (i > 0) RowDivider()
                val summary = SitePrefs.kindNames.mapIndexedNotNull { k, n ->
                    when (SitePrefs.get(h, k)) { SitePrefs.ALLOW -> "$n ✓"; SitePrefs.BLOCK -> "$n ✕"; else -> null }
                }.joinToString("  ")
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(h, style = AppTheme.type.callout, color = c.label, maxLines = 1)
                        Text(summary, style = AppTheme.type.footnote, color = c.secondaryLabel)
                    }
                    Text("Reset", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
                        modifier = Modifier.clip(CircleShape).clickable { SitePrefs.reset(h); version++ }.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            RowDivider()
            ActionRow("Reset All Site Permissions", null, destructive = true) { SitePrefs.resetAll(); version++ }
        }
    }
}

@Composable
private fun ColumnScope.DownloadsPage(onDownloads: () -> Unit) {
    val st = LocalStore.current.settings
    GroupLabel("Downloads")
    Group {
        ActionRow("View Downloads", Icons.Rounded.Download, onClick = onDownloads)
        RowDivider()
        ToggleRow("Wi-Fi Only", "Don't download over mobile data", st.downloadWifiOnly) { st.updateDownloadWifiOnly(it); syncWebPrefs(st) }
        RowDivider()
        ToggleRow("Completion Notifications", "Notify when a download finishes", st.downloadNotify) { st.updateDownloadNotify(it); syncWebPrefs(st) }
    }
    Note("Files are saved to your device's Downloads folder.")
}

@Composable
private fun ColumnScope.AppearancePage(model: BrowserModel, onOpenPage: (String) -> Unit) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    GroupLabel("Theme")
    Group {
        PaddedRow { Text("Theme", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("System", "Light", "Dark"), st.themeMode) { st.updateThemeMode(it) }
        }
        RowDivider()
        PaddedRow { Text("Accent Color", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f)) }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AccentPalette.forEachIndexed { i, (_, color) ->
                val selected = i == st.accentIndex
                Box(Modifier.size(30.dp).bounceClick(pressedScale = 0.88f) { st.updateAccentIndex(i) }, contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(if (selected) 30.dp else 26.dp).clip(CircleShape).background(color)
                            .then(if (selected) Modifier.border(2.5.dp, c.background, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                }
            }
        }
    }
    GroupLabel("Start Page")
    Group {
        ActionRow("Customize Start Page", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenPage("startpage") }
    }
    Note("Favorites, news, sections, icon shape and background colours.")
    GroupLabel("Liquid Glass")
    Group {
        ToggleRow("Glass Refraction", "Bend light at the edges of glass", st.glassRefraction) { st.updateGlassRefraction(it) }
        RowDivider()
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Glass Clarity", style = AppTheme.type.callout, color = AppTheme.colors.label)
            Spacer(Modifier.height(8.dp))
            SegmentedControl(listOf("Clear", "Balanced", "Frosted"), st.glassClarity.coerceIn(0, 2)) { st.updateGlassClarity(it) }
        }
    }
    Note("Frosted is the easiest to read; Clear shows more of the page behind the bars.")
    GroupLabel("Web Content")
    Group {
        ToggleRow("Dark Mode for Pages", "Darken light websites (works when the device is in dark mode)", st.forceDarkPages) { st.updateForceDarkPages(it); applyAll(model, st) }
    }
}

@Composable
private fun ColumnScope.ToolbarPage() {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    GroupLabel("Address Bar")
    Group {
        PaddedRow { Text("Show in Address Bar", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("Site Name", "Full Address"), if (st.showFullUrl) 1 else 0) { st.updateShowFullUrl(it == 1) }
        }
    }
    GroupLabel("Gestures")
    Group {
        ToggleRow("Collapse Toolbar When Scrolling", "Tuck the toolbar away as you read", st.hideBarOnScroll) { st.updateHideBarOnScroll(it) }
        RowDivider()
        ToggleRow("Swipe Address Bar to Switch Tabs", "Slide the address bar left or right", st.swipeAddressBar) { st.updateSwipeAddressBar(it) }
        RowDivider()
        ToggleRow("Pull Down to Refresh", "Reload by pulling from the top of a page", st.pullToRefresh) { st.updatePullToRefresh(it); syncWebPrefs(st) }
    }
}

@Composable
private fun ColumnScope.AccessibilityPage(model: BrowserModel) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    GroupLabel("Text")
    Group {
        PaddedRow {
            Text("Text Size", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
            Text("${st.textZoom}%", style = AppTheme.type.subhead, color = c.secondaryLabel)
        }
        Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp)) {
            Slider(
                value = st.textZoom.toFloat(),
                onValueChange = { st.updateTextZoom((it / 10).toInt() * 10); applyAll(model, st) },
                valueRange = 50f..200f,
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent,
                    inactiveTrackColor = if (c.isDark) Color.White.copy(0.14f) else Color.Black.copy(0.1f)),
            )
        }
        RowDivider()
        ToggleRow("Force Enable Zoom", "Pinch-zoom even where sites block it", st.forceZoom) { st.updateForceZoom(it); applyAll(model, st) }
    }
    GroupLabel("Feedback")
    Group {
        ToggleRow("Haptic Feedback", "Vibrate on drags, holds and swipes", st.hapticFeedback) { st.updateHapticFeedback(it) }
    }
}

@Composable
private fun ColumnScope.SearchPage(model: BrowserModel) {
    val st = LocalStore.current.settings
    fun apply() = applyAll(model, st)
    GroupLabel("Search Engine")
    Group {
        SearchEngines.forEachIndexed { i, engine ->
            RadioRow(engine.name, engine.host, i == st.searchEngineIndex) { st.updateSearchEngine(i); apply() }
            RowDivider()
        }
        RadioRow("Custom", "Your own search URL", st.searchEngineIndex == CustomSearchIndex) { st.updateSearchEngine(CustomSearchIndex); apply() }
        if (st.searchEngineIndex == CustomSearchIndex) {
            RowDivider()
            TextFieldRow("Search URL", st.customSearch, "https://example.com/search?q=") { st.updateCustomSearch(it); apply() }
        }
    }
    if (st.searchEngineIndex == CustomSearchIndex) Note("Your search words are added to the end of this address.")
    GroupLabel("Suggestions")
    Group {
        ToggleRow("Search Suggestions", "Show suggestions as you type", st.searchSuggestions) { st.updateSearchSuggestions(it); apply() }
    }
}

/** A row that opens a sub-page when tapped, with its own switch on the right. */
@Composable
private fun NavToggleRow(title: String, subtitle: String, checked: Boolean, onToggle: (Boolean) -> Unit, onOpen: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpen).padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = AppTheme.type.callout, color = c.label)
                Text(subtitle, style = AppTheme.type.footnote, color = c.secondaryLabel)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.tertiaryLabel, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedTrackColor = SwitchGreen, checkedThumbColor = Color.White, checkedBorderColor = SwitchGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun ColumnScope.StartPageSettings(onOpenPage: (String) -> Unit) {
    val st = LocalStore.current.settings
    GroupLabel("Header")
    Group {
        ToggleRow("Greeting", "\"Good evening\" at the top", st.startGreeting) { st.updateStartGreeting(it) }
        RowDivider()
        ToggleRow("Date", "Today's date above the greeting", st.startDate) { st.updateStartDate(it) }
    }
    GroupLabel("Favorites")
    Group {
        ToggleRow("Show Favorites", "Your tiles and suggestions", st.startFavorites) { st.updateStartFavorites(it) }
        RowDivider()
        PaddedRow { Text("Rows", style = AppTheme.type.callout, color = if (st.startFavorites) AppTheme.colors.label else AppTheme.colors.tertiaryLabel, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("1 row", "2 rows", "3 rows"), st.startFavRows.coerceIn(1, 3) - 1) { st.updateStartFavRows(it + 1) }
        }
        RowDivider()
        ToggleRow("Suggest Most Visited", "Fill empty spots with sites you open often (pinnable)", st.startAutoSuggest, enabled = st.startFavorites) { st.updateStartAutoSuggest(it) }
        RowDivider()
        ToggleRow("Show Names", "Labels under each tile", st.startTileNames, enabled = st.startFavorites) { st.updateStartTileNames(it) }
        RowDivider()
        PaddedRow { Text("Icon Shape", style = AppTheme.type.callout, color = if (st.startFavorites) AppTheme.colors.label else AppTheme.colors.tertiaryLabel, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("Square", "Rounded", "Circle"), st.startTileShape.coerceIn(0, 2)) { st.updateStartTileShape(it) }
        }
    }
    GroupLabel("Sections")
    Group {
        ToggleRow("Frequently Visited", "Big cards for the sites you open most", st.startFrequent) { st.updateStartFrequent(it) }
        PaddedRow { Text("Cards", style = AppTheme.type.callout, color = if (st.startFrequent) AppTheme.colors.label else AppTheme.colors.tertiaryLabel, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("2", "4", "6"), listOf(2, 4, 6).indexOf(st.startFrequentCount).coerceAtLeast(0)) { st.updateStartFrequentCount(listOf(2, 4, 6)[it]) }
        }
        RowDivider()
        ToggleRow("Reading List", "Pages you saved for later", st.startReading) { st.updateStartReading(it) }
        PaddedRow { Text("Items", style = AppTheme.type.callout, color = if (st.startReading) AppTheme.colors.label else AppTheme.colors.tertiaryLabel, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("1", "3", "5"), listOf(1, 3, 5).indexOf(st.startReadingCount).coerceAtLeast(0)) { st.updateStartReadingCount(listOf(1, 3, 5)[it]) }
        }
        RowDivider()
        ToggleRow("Bookmarks", "Your latest bookmarks", st.startBookmarks) { st.updateStartBookmarks(it) }
        PaddedRow { Text("Items", style = AppTheme.type.callout, color = if (st.startBookmarks) AppTheme.colors.label else AppTheme.colors.tertiaryLabel, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("3", "5", "8"), listOf(3, 5, 8).indexOf(st.startBookmarkCount).coerceAtLeast(0)) { st.updateStartBookmarkCount(listOf(3, 5, 8)[it]) }
        }
        RowDivider()
        NavToggleRow("News Feed", "Top stories you pull up from the bottom", st.startNews, { st.updateStartNews(it) }) { onOpenPage("newsfeed") }
    }
    GroupLabel("Look")
    Group {
        ToggleRow("Background Colors", "The soft colour wash behind the page", st.startWash) { st.updateStartWash(it) }
        RowDivider()
        PaddedRow { Text("Color Style", style = AppTheme.type.callout, color = if (st.startWash) AppTheme.colors.label else AppTheme.colors.tertiaryLabel, modifier = Modifier.weight(1f)) }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            WashPalettes.names.forEachIndexed { i, name ->
                val (c1, c2, c3) = WashPalettes.colors(i, AppTheme.colors.accent)
                val selected = st.startWashStyle == i
                Column(
                    Modifier.clip(RoundedCornerShape(14.dp)).bounceClick(pressedScale = 0.92f, enabled = st.startWash) { st.updateStartWashStyle(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(46.dp).clip(CircleShape)
                            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c1, c2, c3)))
                            .then(if (selected) Modifier.border(3.dp, AppTheme.colors.label.copy(alpha = 0.85f), CircleShape) else Modifier.border(0.5.dp, AppTheme.colors.separator, CircleShape)),
                        contentAlignment = Alignment.Center,
                    ) { if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.height(5.dp))
                    Text(name, style = AppTheme.type.caption, color = if (selected) AppTheme.colors.label else AppTheme.colors.secondaryLabel)
                }
            }
        }
    }
    Note("Turn a section off and it disappears from the Start Page. Pinned favorites are kept either way.")
}

@Composable
private fun ColumnScope.NewsFeedPage() {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    val appLang = Languages.effective(st.appLanguage)
    val newsLang = if (st.newsLanguage == 0) appLang else Languages.codes.getOrElse(st.newsLanguage) { appLang }.ifEmpty { appLang }
    val providers = com.example.liquidsurf.data.NewsProviders.forLanguage(newsLang)
    val chosen = providers.firstOrNull { it.id == st.newsProvider }?.id ?: "google"

    GroupLabel("News Language")
    Group {
        RadioRow("Follow App Language", Languages.names.getOrElse(Languages.codes.indexOf(appLang)) { "" }, st.newsLanguage == 0) { st.updateNewsLanguage(0) }
        for (i in 1..4) {
            RowDivider()
            RadioRow(Languages.names[i], "", st.newsLanguage == i) { st.updateNewsLanguage(i) }
        }
    }
    GroupLabel("Provider")
    Group {
        providers.forEachIndexed { i, p ->
            if (i > 0) RowDivider()
            RadioRow(p.name, p.home.removePrefix("https://"), chosen == p.id) { st.updateNewsProvider(p.id) }
        }
    }
    Note("Only providers that publish in the chosen language are listed.")

    if (chosen == "google") {
        val selected = st.newsTopics.split(',').filter { it.isNotBlank() }.toSet()
        GroupLabel("Topics")
        Group {
            com.example.liquidsurf.data.NewsProviders.topics.forEachIndexed { i, t ->
                if (i > 0) RowDivider()
                val name = when (t) {
                    "FORYOU" -> "For You"; "TOP" -> "Top"; "WORLD" -> "World"; "NATION" -> "Nation"; "BUSINESS" -> "Business"
                    "TECHNOLOGY" -> "Technology"; "ENTERTAINMENT" -> "Entertainment"; "SPORTS" -> "Sports"; "SCIENCE" -> "Science"; else -> "Health"
                }
                ToggleRow(
                    name,
                    if (t == "FORYOU") "Based on what you read in this browser (stays on this device)" else null,
                    t in selected,
                ) { on ->
                    val next = if (on) selected + t else selected - t
                    st.updateNewsTopics((if (next.isEmpty()) setOf("TOP") else next).joinToString(","))
                }
            }
        }
        Note("Choose which topics to follow (Google News).")
    }

    GroupLabel("Layout")
    Group {
        PaddedRow { Text("Number of Stories", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("10", "20", "30"), listOf(10, 20, 30).indexOf(st.newsCount).coerceAtLeast(0)) { st.updateNewsCount(listOf(10, 20, 30)[it]) }
        }
        RowDivider()
        ToggleRow("Large First Card", "The newest story gets a big picture card", st.newsHero) { st.updateNewsHero(it) }
        RowDivider()
        ToggleRow("Show Pictures", "Photos from the provider (when it has them)", st.newsImages) { st.updateNewsImages(it) }
        RowDivider()
        ToggleRow("Show Source & Time", null, st.newsShowSource) { st.updateNewsShowSource(it) }
    }
}

@Composable
private fun ColumnScope.HomePage(model: BrowserModel) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    fun apply() = applyAll(model, st)
    GroupLabel("New Tabs")
    Group {
        PaddedRow { Text("Open New Tabs With", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("Start Page", "Homepage"), st.newTabMode) { st.updateNewTabMode(it); apply() }
        }
    }
    GroupLabel("Homepage")
    Group {
        TextFieldRow("Homepage Address", st.homepage, "Leave empty for the Start Page") { st.updateHomepage(it.trim()); apply() }
    }
    Note("The Home button in the toolbar opens this page. With no homepage it shows the Start Page.")
}

@Composable
private fun ColumnScope.TabsPage(model: BrowserModel) {
    val st = LocalStore.current.settings
    GroupLabel("Tabs")
    Group {
        ToggleRow("Reopen Tabs on Launch", "Restore your tabs after closing", st.restoreTabs) { st.updateRestoreTabs(it) }
        RowDivider()
        ToggleRow("Open Links in Background", "New tabs open behind the current one", st.openInBackground) { st.updateOpenInBackground(it); applyAll(model, st) }
    }
    GroupLabel("Links")
    Group {
        ToggleRow("Open Links in Other Apps", "Hand mailto:, tel: and app links to the matching app", st.externalApps) { st.updateExternalApps(it); applyAll(model, st) }
    }
}

private val TranslateLanguages = listOf(
    "" to "Device language", "en" to "English", "es" to "Español", "fr" to "Français", "de" to "Deutsch", "it" to "Italiano",
    "pt" to "Português", "tr" to "Türkçe", "ru" to "Русский", "ja" to "日本語", "ko" to "한국어", "zh-CN" to "中文 (简体)",
    "ar" to "العربية", "hi" to "हिन्दी", "nl" to "Nederlands", "pl" to "Polski", "uk" to "Українська",
)

@Composable
private fun ColumnScope.LanguagePage() {
    val st = LocalStore.current.settings
    GroupLabel("App Language")
    Group {
        Languages.names.forEachIndexed { i, name ->
            if (i > 0) RowDivider()
            RadioRow(
                name,
                if (i == 0) java.util.Locale.getDefault().displayLanguage else "",
                st.appLanguage == i,
            ) { st.updateAppLanguage(i) }
        }
    }
    Note("Choose the language of the app. News follows it unless you pick another.")
    GroupLabel("Translate Pages Into")
    Group {
        TranslateLanguages.forEachIndexed { i, (code, name) ->
            if (i > 0) RowDivider()
            RadioRow(name, if (code.isEmpty()) java.util.Locale.getDefault().displayLanguage else code, st.translateLang == code) { st.updateTranslateLang(code) }
        }
    }
    Note("Used by Translate Page in the ••• menu.")
}

@Composable
private fun ColumnScope.DataPage(onClear: () -> Unit) {
    val store = LocalStore.current
    val context = LocalContext.current
    fun toast(m: String) = android.widget.Toast.makeText(context, m, android.widget.Toast.LENGTH_LONG).show()
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) toast(com.example.liquidsurf.data.importFromUri(context, uri, store.library).message) }
    val exportBookmarks = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/html"),
    ) { uri -> if (uri != null) toast(if (com.example.liquidsurf.data.writeText(context, uri, com.example.liquidsurf.data.exportBookmarksHtml(store.library.bookmarks.toList()))) "Bookmarks exported" else "Export failed") }
    val exportHistory = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) toast(if (com.example.liquidsurf.data.writeText(context, uri, com.example.liquidsurf.data.exportHistoryJson(store.library.history.toList()))) "History exported" else "Export failed") }
    GroupLabel("Import from Chrome")
    Group {
        ActionRow("Import Bookmarks & History…", Icons.Rounded.FileDownload) { importLauncher.launch(arrayOf("*/*")) }
    }
    Note("Pick a Chrome bookmarks .html, a history .json, or the whole Google Takeout .zip (takeout.google.com → Chrome).")
    GroupLabel("Export")
    Group {
        ActionRow("Export Bookmarks (HTML)", Icons.Rounded.FileUpload) { exportBookmarks.launch("liquidsurf-bookmarks.html") }
        RowDivider()
        ActionRow("Export History (JSON)", Icons.Rounded.FileUpload) { exportHistory.launch("liquidsurf-history.json") }
    }
    GroupLabel("Data")
    Group { ActionRow("Clear Browsing Data…", null, destructive = true, onClick = onClear) }
}

@Composable
private fun ColumnScope.AdvancedPage(model: BrowserModel) {
    val st = LocalStore.current.settings
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    GroupLabel("Developer")
    Group {
        ToggleRow("Remote Debugging", "Inspect pages from desktop Chrome (chrome://inspect)", st.devTools) {
            st.updateDevTools(it); android.webkit.WebView.setWebContentsDebuggingEnabled(it)
        }
    }
    GroupLabel("Reset")
    Group {
        ActionRow(if (confirmReset) "Tap again to reset all settings" else "Reset All Settings", null, destructive = true) {
            if (confirmReset) { st.resetAll(); applyAll(model, st); confirmReset = false } else confirmReset = true
        }
        RowDivider()
        ActionRow("Reset Site Permissions", null, destructive = true) { SitePrefs.resetAll() }
    }
    Note("Resetting settings keeps your bookmarks, history and open tabs.")
    GroupLabel("System")
    Group {
        ActionRow("App Info (Android Settings)", Icons.AutoMirrored.Rounded.OpenInNew) {
            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

/** SHA-1 of the key this build is signed with (what Google's Android OAuth client needs). */
private fun signingSha1(context: android.content.Context): String = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
    val sig = info.signingInfo?.apkContentsSigners?.firstOrNull() ?: return "unknown"
    java.security.MessageDigest.getInstance("SHA-1").digest(sig.toByteArray()).joinToString(":") { "%02X".format(it) }
}.getOrDefault("unknown")

private val FeedbackBody = """
**What happened?**


**What did you expect to happen?**


**Steps to reproduce**
1.
2.

---
"""

/** "Update Now" for the ad / tracker lists, with when they were last refreshed. */
@Composable
private fun BlocklistRow() {
    val context = LocalContext.current
    val settings = LocalStore.current.settings
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val last = settings.blocklistUpdated
    val sub = result ?: if (last == 0L) "Using the built-in list" else "Updated " + android.text.format.DateUtils.getRelativeTimeSpanString(last).toString()
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !busy) {
            busy = true; result = "Updating…"
            scope.launch {
                val n = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.example.liquidsurf.web.AdBlock.update(context) }
                if (n > 0) { settings.updateBlocklistUpdated(System.currentTimeMillis()); result = "Updated — %,d hosts".format(n) } else result = "Couldn't download the lists"
                busy = false
            }
        }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Update Blocklists Now", style = AppTheme.type.callout, color = AppTheme.colors.accent)
            Text(sub, style = AppTheme.type.footnote, color = AppTheme.colors.secondaryLabel)
        }
    }
}

@Composable
private fun ColumnScope.HelpPage(model: BrowserModel, onDismiss: () -> Unit, onOpenPage: (String) -> Unit) {
    val context = LocalContext.current
    val settings = LocalStore.current.settings
    val version = remember { UpdateManager.currentVersion(context) }
    val webView = remember { runCatching { android.webkit.WebView.getCurrentWebViewPackage()?.versionName }.getOrNull() ?: "unknown" }
    fun issue(title: String, label: String): String {
        val body = FeedbackBody + "App: LiquidSurf $version\nAndroid: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}) · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\nEngine: Chromium WebView $webView\n"
        return UpdateManager.ISSUES_URL + "/new?title=" + Uri.encode(title) + "&labels=" + Uri.encode(label) + "&body=" + Uri.encode(body)
    }
    fun open(url: String) { onDismiss(); model.newTab(url = url, select = true) }
    GroupLabel("Learn")
    Group {
        ActionRow("Gesture Guide", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenPage("guide") }
        RowDivider()
        ActionRow("Welcome Tour", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { settings.updateOnboarded(false); onDismiss() }
    }
    Note("Short looping demos of every swipe, hold and drag in LiquidSurf.")
    val crash = remember { com.example.liquidsurf.data.CrashLog.last(context) }
    var crashShown by remember { mutableStateOf(crash) }
    if (crashShown != null) {
        GroupLabel("Last Crash")
        Group {
            ActionRow("Report This Crash", Icons.AutoMirrored.Rounded.OpenInNew) {
                val trace = crashShown!!.take(2500)
                val url = UpdateManager.ISSUES_URL + "/new?title=" + Uri.encode("Crash: ") + "&labels=bug&body=" +
                    Uri.encode(FeedbackBody + "App: LiquidSurf $version\nAndroid: ${android.os.Build.VERSION.RELEASE}\n\n```\n$trace\n```\n")
                open(url)
            }
            RowDivider()
            ActionRow("Clear Crash Log", Icons.Rounded.Close, destructive = true) { com.example.liquidsurf.data.CrashLog.clear(context); crashShown = null }
        }
        Note("LiquidSurf kept a note of its last crash on this device. It is only shared if you tap Report — you see the text before you submit.")
    }
    GroupLabel("Feedback")
    Group {
        ActionRow("Report a Problem", Icons.AutoMirrored.Rounded.OpenInNew) { open(issue("Bug: ", "bug")) }
        RowDivider()
        ActionRow("Suggest a Feature", Icons.AutoMirrored.Rounded.OpenInNew) { open(issue("Idea: ", "enhancement")) }
        RowDivider()
        ActionRow("Browse Open Issues", Icons.AutoMirrored.Rounded.OpenInNew) { open(UpdateManager.ISSUES_URL) }
    }
    Note("Opens a new GitHub issue in a tab, already filled in with your app and Android version. You need a GitHub account to submit it.")
    GroupLabel("Project")
    Group {
        ActionRow("LiquidSurf on GitHub", Icons.AutoMirrored.Rounded.OpenInNew) { open("https://github.com/" + UpdateManager.REPO) }
    }
}

@Composable
private fun ColumnScope.GuidePage() {
    GroupLabel("Swipes, Holds & Drags")
    Group {
        GestureTips.forEachIndexed { i, tip ->
            if (i > 0) RowDivider()
            GestureCard(tip)
        }
    }
}

@Composable
private fun ColumnScope.AboutPage() {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val update = UpdateManager.state
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0" }
    val webView = remember { runCatching { android.webkit.WebView.getCurrentWebViewPackage()?.versionName }.getOrNull() ?: "unknown" }
    GroupLabel("About")
    Group {
        ValueRow("LiquidSurf", version)
        RowDivider()
        ValueRow("Engine", "Chromium WebView $webView")
        RowDivider()
        ValueRow("Android", "${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
    }
    GroupLabel("Updates")
    Group {
        when (val u = update) {
            is UpdateState.Checking -> PaddedRow { Text("Checking for updates…", style = AppTheme.type.callout, color = AppTheme.colors.secondaryLabel) }
            is UpdateState.Available -> {
                ValueRow("Update Available", u.version)
                RowDivider()
                ActionRow("Download & Install", Icons.Rounded.Download) { scope.launch { UpdateManager.downloadAndInstall(context) } }
            }
            is UpdateState.Downloading -> {
                PaddedRow { Text("Downloading…", style = AppTheme.type.callout, color = AppTheme.colors.label, modifier = Modifier.weight(1f)); Text("${(u.progress * 100).toInt()}%", style = AppTheme.type.subhead, color = AppTheme.colors.secondaryLabel) }
                Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                    androidx.compose.material3.LinearProgressIndicator(progress = { u.progress }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color = AppTheme.colors.accent, trackColor = AppTheme.colors.accent.copy(alpha = 0.18f))
                }
            }
            is UpdateState.Installing -> PaddedRow { Text("Installing… follow Android's prompt.", style = AppTheme.type.callout, color = AppTheme.colors.secondaryLabel) }
            is UpdateState.NeedsPermission -> {
                PaddedRow { Text("Allow LiquidSurf to install apps, come back, and tap again.", style = AppTheme.type.callout, color = AppTheme.colors.secondaryLabel) }
                RowDivider()
                ActionRow("Download & Install", Icons.Rounded.Download) { scope.launch { UpdateManager.downloadAndInstall(context) } }
            }
            else -> {
                ActionRow("Check for Updates", Icons.Rounded.SystemUpdate) { scope.launch { UpdateManager.check(context) } }
                if (u is UpdateState.UpToDate) { RowDivider(); PaddedRow { Text("You have the latest version.", style = AppTheme.type.callout, color = AppTheme.colors.secondaryLabel) } }
                if (u is UpdateState.Error) { RowDivider(); PaddedRow { Text(u.message, style = AppTheme.type.callout, color = Color(0xFFFF453A)) } }
            }
        }
    }
    val available = update as? UpdateState.Available
    if (available != null && available.notes.isNotBlank()) Note(available.notes.lines().take(8).joinToString("\n"))
    Note("Updates come from GitHub Releases (" + UpdateManager.REPO + ") and install in place.")
}

// ---------------------------------------------------------------- account card

@Composable
private fun AccountCard(signedIn: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.04f))
                .border(1.dp, c.separator.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("G", style = AppTheme.type.title3.copy(fontWeight = FontWeight.Bold), color = Color(0xFF4285F4))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (signedIn) "Signed in to Google" else "Sign in to Google",
                style = AppTheme.type.headline,
                color = c.label,
            )
            Text(
                if (signedIn) "Gmail, YouTube & other Google sites stay signed in here"
                else "Signs you into Google web services (Gmail, YouTube…)",
                style = AppTheme.type.footnote,
                color = c.secondaryLabel,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.tertiaryLabel, modifier = Modifier.size(22.dp))
    }
}

// ---------------------------------------------------------------- clear dialog

private val ClearRanges = listOf(
    "Last Hour" to 3_600_000L,
    "24 Hours" to 86_400_000L,
    "7 Days" to 604_800_000L,
    "4 Weeks" to 2_419_200_000L,
    "All Time" to 0L,
)

@Composable
private fun ClearDataDialog(
    onDismiss: () -> Unit,
    onClear: (history: Boolean, cookies: Boolean, cache: Boolean, since: Long) -> Unit,
) {
    val c = AppTheme.colors
    val store = LocalStore.current
    var history by remember { mutableStateOf(true) }
    var cookies by remember { mutableStateOf(true) }
    var cache by remember { mutableStateOf(true) }
    var rangeIdx by remember { mutableStateOf(0) }
    val any = history || cookies || cache

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 30.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(if (c.isDark) c.elevated else c.background)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp),
        ) {
            Text("Clear Browsing Data", style = AppTheme.type.title3, color = c.label)
            Spacer(Modifier.height(4.dp))
            Text("Choose a time range and what to remove.", style = AppTheme.type.footnote, color = c.secondaryLabel)
            Spacer(Modifier.height(14.dp))

            // Time range chips.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClearRanges.forEachIndexed { i, (label, _) ->
                    val sel = i == rangeIdx
                    Box(
                        Modifier.clip(CircleShape)
                            .background(if (sel) c.accent else if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.05f))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { rangeIdx = i }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(label, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = if (sel) Color.White else c.label)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            CheckRow("History", "${store.library.history.size} entries", history) { history = !history }
            CheckRow("Cookies & Site Data", "Signs you out of sites", cookies) { cookies = !cookies }
            CheckRow("Cached Files", "Images and files saved for speed", cache) { cache = !cache }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.weight(1f), onClick = onDismiss)
                DialogButton("Clear", filled = true, tint = Color(0xFFFF453A), enabled = any, modifier = Modifier.weight(1f)) {
                    val millis = ClearRanges[rangeIdx].second
                    val since = if (millis == 0L) 0L else System.currentTimeMillis() - millis
                    onClear(history, cookies, cache, since)
                }
            }
        }
    }
}

@Composable
private fun CheckRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggle).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (checked) c.accent else Color.Transparent)
                .border(1.5.dp, if (checked) c.accent else c.separator, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.callout, color = c.label)
            Text(subtitle, style = AppTheme.type.footnote, color = c.secondaryLabel)
        }
    }
}

@Composable
private fun DialogButton(label: String, filled: Boolean, tint: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(
        modifier.height(46.dp).clip(RoundedCornerShape(14.dp)).background(
            when {
                !enabled -> if (c.isDark) Color.White.copy(0.06f) else Color.Black.copy(0.05f)
                filled -> tint.copy(alpha = 0.16f)
                else -> if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.05f)
            }
        ).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AppTheme.type.headline, color = if (enabled) tint else c.tertiaryLabel)
    }
}

// ---------------------------------------------------------------- building blocks

@Composable
private fun GroupLabel(text: String) {
    Text(
        text.uppercase(),
        style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
        color = AppTheme.colors.secondaryLabel,
        modifier = Modifier.padding(start = Gutter + 4.dp, end = Gutter, top = 22.dp, bottom = 7.dp),
    )
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    val c = AppTheme.colors
    Column(
        Modifier.padding(horizontal = Gutter).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (c.isDark) c.elevated else c.background),
    ) { content() }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = AppTheme.colors.separator.copy(alpha = 0.5f))
}

@Composable
private fun PaddedRow(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
private fun ActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val tint = if (destructive) Color(0xFFFF453A) else c.label
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AppTheme.type.callout, color = tint, modifier = Modifier.weight(1f))
        if (icon != null) Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String? = null, checked: Boolean, enabled: Boolean = true, onToggle: (Boolean) -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.callout, color = if (enabled) c.label else c.tertiaryLabel)
            if (subtitle != null) Text(subtitle, style = AppTheme.type.footnote, color = c.secondaryLabel)
        }
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            enabled = enabled,
            // iOS-style toggle (matching LiquidTube): green track, bright white dot in both states.
            colors = SwitchDefaults.colors(
                checkedTrackColor = SwitchGreen,
                checkedThumbColor = Color.White,
                checkedBorderColor = SwitchGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

/** iOS system green, used for switches (ported from LiquidTube's toggle style). */
private val SwitchGreen = Color(0xFF34C759)

@Composable
private fun RadioRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.callout, color = c.label)
            Text(subtitle, style = AppTheme.type.footnote, color = c.secondaryLabel)
        }
        if (selected) Icon(Icons.Rounded.Check, null, tint = c.accent, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp))
            .background(if (c.isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val isSel = i == selected
            Box(
                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(10.dp))
                    .background(if (isSel) c.accent else Color.Transparent)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = if (isSel) Color.White else c.label)
            }
        }
    }
}
