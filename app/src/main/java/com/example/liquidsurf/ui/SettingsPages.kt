package com.example.liquidsurf.ui

import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.draw.rotate
import android.content.Intent
import androidx.compose.material.icons.rounded.ContentCopy
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Close
import com.example.liquidsurf.data.UpdateState
import com.example.liquidsurf.data.UpdateManager
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.HelpOutline
import android.net.Uri
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.draw.drawBehind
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

@Composable
internal fun ColumnScope.AutofillPage(onOpenPage: (String) -> Unit, onOpenUrl: (String) -> Unit) {
    val context = LocalContext.current
    val st = LocalStore.current.settings
    com.example.liquidsurf.data.PasswordStore.ensure(context)
    val importPasswords = rememberPasswordImport()
    GroupLabel("LiquidSurf Passwords")
    Group {
        ToggleRow("Save & Fill Passwords", "Offers to keep a sign-in, and to fill it in next time", st.savePasswords) { st.updateSavePasswords(it) }
        RowDivider()
        val saved = com.example.liquidsurf.data.PasswordStore.logins.size
        ActionRow(if (saved == 0) "Saved Passwords" else "Saved Passwords · $saved", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenPage("passwords") }
        RowDivider()
        ActionRow("Import Passwords (CSV)…", Icons.Rounded.FileDownload) { importPasswords() }
    }
    Note(if (LocalStore.current.sync.vaultOn) "Locked with a key that stays on your devices, and synced between them. Private tabs never offer to save." else "Kept on this phone only, locked with a key that never leaves it. Private tabs never offer to save.")
    GroupLabel("Other Password Managers")
    Group {
        // The in-app Drive sign-in is separate from the website session, so go via Google's sign-in if needed.
        ActionRow("Google Password Manager", Icons.AutoMirrored.Rounded.OpenInNew) {
            onOpenUrl(
                if (isGoogleSignedIn()) "https://passwords.google.com"
                else "https://accounts.google.com/ServiceLogin?continue=" + Uri.encode("https://passwords.google.com"),
            )
        }
        RowDivider()
        ActionRow("Autofill Service", Icons.AutoMirrored.Rounded.OpenInNew) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).setData(Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
    }
    Note("Or pick another password manager (Google, 1Password, Bitwarden…) as the Autofill Service and it can offer to save and fill logins too.")
}

@Composable
internal fun ColumnScope.SafetyPage() {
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
                Text(if (on == items.size) "You're well protected" else I18n.fmt("{n} of {m} protections on", LocalLang.current, "n" to on, "m" to items.size), style = AppTheme.type.headline, color = c.label)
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
internal fun ColumnScope.PrivacyPage(model: BrowserModel, onClear: () -> Unit, onOpenPage: (String) -> Unit = {}) {
    val st = LocalStore.current.settings
    fun apply() = applyAll(model, st)
    Group { NavRow(CatReport) { onOpenPage("report") } }
    GroupLabel("Security")
    Group {
        ToggleRow("Safe Browsing", "Warn about dangerous sites", st.safeBrowsing) { st.updateSafeBrowsing(it); apply() }
        RowDivider()
        ToggleRow("Always Use Secure Connections", "Use https:// and ask before opening a page without it", st.httpsOnly) { st.updateHttpsOnly(it); apply() }
    }
    GroupLabel("Cookies")
    Group {
        ToggleRow("Accept Cookies", "Allow sites to store cookies", st.acceptCookies) { st.updateAcceptCookies(it); apply() }
        RowDivider()
        ToggleRow("Block Cross-Site Cookies", "Prevent third-party tracking cookies", st.blockThirdPartyCookies, enabled = st.acceptCookies) { st.updateBlockThirdPartyCookies(it); apply() }
    }
    GroupLabel("Tracking")
    Group {
        ToggleRow("Block Ads & Trackers", "Hide banner ads and block tracking networks", st.adBlock) { st.updateAdBlock(it); apply(); model.current?.webView?.clearCache(false); model.current?.webView?.reload() }
        RowDivider()
        ToggleRow("Remove Tracking from Links", "Strip utm_, fbclid, gclid… when you open or copy a link", st.stripTracking) { st.updateStripTracking(it); apply() }
        RowDivider()
        ToggleRow("Keep Blocklists Updated", "Refresh the ad and tracker lists weekly", st.blocklistUpdates, enabled = st.adBlock) { st.updateBlocklistUpdates(it) }
        RowDivider()
        BlocklistRow()
        RowDivider()
        ToggleRow("Send “Do Not Track”", "Ask sites not to track you", st.doNotTrack) { st.updateDoNotTrack(it); apply() }
        RowDivider()
        ToggleRow("Global Privacy Control", "Tell sites not to sell or share your data", st.globalPrivacyControl) { st.updateGlobalPrivacyControl(it); apply() }
        RowDivider()
        ToggleRow("Block Cookie Banners", "Reject cookie pop-ups for you where the site allows, or hide them", st.blockCookieBanners) { st.updateBlockCookieBanners(it); apply() }
    }
    GroupLabel(LIQUIDTUBE)
    Group {
        ToggleRow("Play in LiquidTube", "A button on songs, podcasts and radio station pages", st.playInLiquidTube) { st.updatePlayInLiquidTube(it); apply() }
    }
    Note("Only YouTube and YouTube Music addresses are asked about on LiquidTube's server, never from private tabs. Radio station websites are recognised on your phone from a list it downloads about once a day, so other addresses never leave it. Turning this off stops both.")
    GroupLabel("Usage")
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("liquidsurf", android.content.Context.MODE_PRIVATE) }
    var usage by remember { androidx.compose.runtime.mutableStateOf(prefs.getBoolean("usageData", true)) }
    Group {
        ToggleRow("Anonymous Usage Data", "Totals such as time used and features. Never addresses or searches.", usage) { usage = it; prefs.edit().putBoolean("usageData", it).apply() }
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
        ToggleRow("Clear Data on Exit", "Wipe history & cookies on this phone when you quit", st.clearOnExit) { st.updateClearOnExit(it) }
        RowDivider()
        ActionRow("Clear Browsing Data…", null, destructive = true, onClick = onClear)
    }
}

@Composable
internal fun ColumnScope.SitesPage(model: BrowserModel) {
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
            ActionRow("Reset All Site Permissions", null, destructive = true) {
                Confirm.ask("Reset Site Permissions?", "Every site asks again for the camera, microphone, location and the other permissions you chose.", "Reset") { SitePrefs.resetAll(); version++ }
            }
        }
    }
}

@Composable
internal fun ColumnScope.DownloadsPage(onDownloads: () -> Unit) {
    val st = LocalStore.current.settings
    GroupLabel("Downloads")
    Group {
        ActionRow("View Downloads", Icons.AutoMirrored.Rounded.KeyboardArrowRight, onClick = onDownloads)
        RowDivider()
        ToggleRow("Wi-Fi Only", "Don't download over mobile data", st.downloadWifiOnly) { st.updateDownloadWifiOnly(it); syncWebPrefs(st) }
        RowDivider()
        ToggleRow("Completion Notifications", "Notify when a download finishes", st.downloadNotify) { st.updateDownloadNotify(it); syncWebPrefs(st) }
    }
    Note("Files are saved to your device's Downloads folder.")
}

/**
 * The account's backgrounds: one swipeable row per category, so the whole choice stays on one screen.
 * Titles match the other rows of the card; "None" leads the first row.
 */
@Composable
internal fun BackgroundPicker() {
    val st = LocalStore.current.settings
    // A style is a position in the server's list; categories only change where it is shown.
    val all = com.example.liquidsurf.data.Backgrounds.list
    // A background the app couldn't read keeps its place in the list but isn't offered.
    val groups = all.filter { it.name.isNotEmpty() }.sortedBy { it.rank }.groupBy { it.group }.toList()
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
    // Four to a row (each row scrolls sideways for more; its ends fade to show there is more).
    val tileW = backgroundTileWidth(maxWidth.value, 13f, 6f, 4).dp
    Column(Modifier.padding(bottom = 6.dp)) {
        groups.forEachIndexed { n, (title, washes) ->
            if (n > 0) RowDivider()
            PaddedRow { Text(title, style = AppTheme.type.callout, color = AppTheme.colors.label, modifier = Modifier.weight(1f)) }
            val choices: List<com.example.liquidsurf.data.Wash?> = if (n == 0) listOf(null) + washes else washes
            val chosen = choices.indexOfFirst { if (it == null) !st.startWash else st.startWash && all.indexOf(it) == st.startWashStyle }
            // A row opens with its chosen background in view.
            val row = androidx.compose.foundation.lazy.rememberLazyListState((chosen - 1).coerceAtLeast(0))
            androidx.compose.foundation.lazy.LazyRow(
                state = row,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 8.dp).edgeFade(row),
            ) {
                items(choices.size) { i -> BackgroundTile(choices[i], i == chosen, all, tileW) }
            }
        }
    }
    }
}

/** The width of a tile so that [count] fit across [width] dp, inside [padding] dp at each end, [gap] dp apart. */
internal fun backgroundTileWidth(width: Float, padding: Float, gap: Float, count: Int): Float =
    ((width - 2 * padding - gap * (count - 1)) / count.coerceAtLeast(1)).coerceAtLeast(40f)

@Composable
private fun BackgroundTile(wash: com.example.liquidsurf.data.Wash?, selected: Boolean, all: List<com.example.liquidsurf.data.Wash>, width: androidx.compose.ui.unit.Dp = 66.dp) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.width(width).bounceClick(pressedScale = 0.94f) {
            if (wash == null) st.updateStartWash(false) else { st.updateStartWash(true); st.updateStartWashStyle(all.indexOf(wash)) }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The chosen one gets an accent ring with a little air inside it, like the accent colour dots.
        Box(
            Modifier.size(width = width - 4.dp, height = (width - 4.dp) * (90f / 62f))
                .border(2.dp, if (selected) c.accent else Color.Transparent, RoundedCornerShape(17.dp))
                .padding(4.dp),
        ) {
            val accent = c.accent
            Box(
                Modifier.fillMaxSize().clip(shape)
                    .background(wash?.let { com.example.liquidsurf.data.Backgrounds.base(it, c.background, c.isDark) } ?: c.background)
                    .drawBehind { if (wash != null) with(com.example.liquidsurf.data.Backgrounds) { paint(wash, accent, c.isDark) } }
                    .border(0.5.dp, c.separator.copy(alpha = 0.5f), shape),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            wash?.name ?: "None",
            style = AppTheme.type.caption.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) c.label else c.secondaryLabel,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ColumnScope.AppearancePage(model: BrowserModel, onOpenPage: (String) -> Unit) {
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
    GroupLabel("Background")
    Group { BackgroundPicker() }
    Note("Used on the Start Page and follows your account to the web.")
    GroupLabel("Start Page")
    Group {
        ActionRow("Customize Start Page", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenPage("startpage") }
    }
    Note("Favorites, news, sections and icon shape.")
    GroupLabel("Toolbar")
    Group {
        ActionRow("Customize Toolbar & Gestures", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenPage("toolbar") }
    }
    Note("Folding, compact bar, buttons and swipes.")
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
}

@Composable
internal fun ColumnScope.ToolbarPage(onOpenPage: (String) -> Unit = {}) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    GroupLabel("Address Bar")
    Group {
        PaddedRow { Text("Show in Address Bar", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f)) }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            SegmentedControl(listOf("Site Name", "Full Address"), if (st.showFullUrl) 1 else 0) { st.updateShowFullUrl(it == 1) }
        }
        RowDivider()
        ToggleRow("Reload Button", "Show reload / stop inside the address bar", st.barReload) { st.updateBarReload(it) }
    }
    GroupLabel("Folding")
    Group {
        ToggleRow("Collapse Toolbar When Scrolling", "Tuck the toolbar away as you read", st.hideBarOnScroll) { st.updateHideBarOnScroll(it) }
        RowDivider()
        val docked = st.barLook == 1
        ToggleRow("Expand Only When Tapped", if (docked) "Floating look only" else "Stay folded when you scroll up, until you tap the bar", st.barExpandOnTap && !docked, enabled = !docked) { st.updateBarExpandOnTap(it) }
        RowDivider()
        ToggleRow("Fold Automatically", if (docked) "Floating look only" else "Shrink to one line after a moment", st.autoMinimize && !docked, enabled = !docked) { st.updateAutoMinimize(it) }
        if (st.autoMinimize && !docked) {
            RowDivider()
            PaddedRow { Text("Fold After", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f)) }
            Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                val times = listOf(1, 3, 5, 10)
                SegmentedControl(listOf("1 s", "3 s", "5 s", "10 s"), times.indexOf(st.autoMinimizeSeconds).coerceAtLeast(0)) { st.updateAutoMinimizeSeconds(times[it]) }
            }
        }
    }
    GroupLabel("Look")
    Group {
        // Folding into a one-line pill is the floating bar's; docked, the bar just slides away.
        val docked = st.barLook == 1
        val bottomFloating = !docked && st.barTop == 0
        ToggleRow("Compact Folded Bar", if (docked) "Floating look only" else "A lower one-line bar on every page", st.barCompact && !docked, enabled = !docked) { st.updateBarCompact(it) }
        RowDivider()
        ToggleRow("Fit Around Page Controls", if (!bottomFloating) "Floating bar at the bottom only" else "Keep video and app controls above a slim bar", st.barSlimOnPinned && bottomFloating, enabled = bottomFloating) { st.updateBarSlimOnPinned(it) }
        RowDivider()
        ToggleRow("Floating Back Button", if (docked) "Floating look only" else "Show Back beside the folded bar", st.barFloatingBack && !docked, enabled = !docked) { st.updateBarFloatingBack(it) }
    }
    // Replaces the old "Middle Button" choice (carried into the middle slot).
    GroupLabel("Buttons")
    Group { NavRow(CatCustomize) { onOpenPage("customize") } }
    GroupLabel("Gestures")
    Group {
        val onTop = st.barTop == 1
        // Docked bars slide away with the scroll instead: hiding by a slide isn't offered there.
        val dockedLook = st.barLook == 1
        val hideNote = if (dockedLook) "The docked toolbar slides away as you scroll" else null
        if (onTop) ToggleRow("Slide Up to Hide", hideNote ?: "Drag the address bar up to hide the toolbar", st.barSwipeHide && !dockedLook, enabled = !dockedLook) { st.updateBarSwipeHide(it) }
        else ToggleRow("Slide Down to Hide", hideNote ?: "Drag the address bar down to hide the toolbar", st.barSwipeHide && !dockedLook, enabled = !dockedLook) { st.updateBarSwipeHide(it) }
        RowDivider()
        ToggleRow("Swipe Address Bar to Switch Tabs", "Slide the address bar left or right", st.swipeAddressBar) { st.updateSwipeAddressBar(it) }
        RowDivider()
        if (onTop) ToggleRow("Swipe Down for Tabs", "Slide the address bar down to see all your tabs", st.swipeUpTabs) { st.updateSwipeUpTabs(it) }
        else ToggleRow("Swipe Up for Tabs", "Slide the address bar up to see all your tabs", st.swipeUpTabs) { st.updateSwipeUpTabs(it) }
        RowDivider()
        ToggleRow("Right Edge Goes Forward", "Swiping in from the right goes forward when there is a page ahead. Off: both edges go back", st.rightEdgeForward) { st.updateRightEdgeForward(it) }
        RowDivider()
        ToggleRow("Pull Down to Refresh", "Reload by pulling from the top of a page", st.pullToRefresh) { st.updatePullToRefresh(it); syncWebPrefs(st) }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun ColumnScope.AccessibilityPage(model: BrowserModel) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    GroupLabel("Text")
    Group {
        PaddedRow {
            Text("Text Size", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
            Text("${st.textZoom}%", style = AppTheme.type.subhead, color = c.secondaryLabel)
        }
        Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp)) {
            // iOS-style: a round white thumb with a soft shadow on a thin track (like the switches), not Material's bar.
            val track = if (c.isDark) Color.White.copy(0.14f) else Color.Black.copy(0.1f)
            Slider(
                value = st.textZoom.toFloat(),
                onValueChange = { st.updateTextZoom((it / 10).toInt() * 10); applyAll(model, st) },
                valueRange = 50f..200f,
                thumb = {
                    Box(Modifier.size(26.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(Color.White))
                },
                track = { state ->
                    val frac = ((state.value - state.valueRange.start) / (state.valueRange.endInclusive - state.valueRange.start)).coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(track)) {
                        Box(Modifier.fillMaxWidth(frac).height(4.dp).clip(CircleShape).background(c.accent))
                    }
                },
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
internal fun ColumnScope.SearchPage(model: BrowserModel, onOpenPage: (String) -> Unit = {}) {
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
    GroupLabel("Shortcuts")
    Group { NavRow(CatBangs) { onOpenPage("bangs") } }
}

/** A row that opens a sub-page when tapped, with its own switch on the right. */
@Composable
internal fun NavToggleRow(title: String, subtitle: String, checked: Boolean, onToggle: (Boolean) -> Unit, onOpen: () -> Unit) {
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
                checkedTrackColor = c.accent, checkedThumbColor = Color.White, checkedBorderColor = c.accent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
internal fun ColumnScope.StartPageSettings(onOpenPage: (String) -> Unit) {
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
        ToggleRow("Most Visited", "The sites you open most", st.startFrequent) { st.updateStartFrequent(it) }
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
        BackgroundPicker()
    }
    Note("Turn a section off and it disappears from the Start Page. Pinned favorites are kept either way.")
}

@Composable
internal fun ColumnScope.NewsFeedPage() {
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
                    "FORYOU" -> "For You"; "TOP" -> "Top Stories"; "WORLD" -> "World"; "NATION" -> "Nation"; "BUSINESS" -> "Business"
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
internal fun ColumnScope.HomePage(model: BrowserModel) {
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
internal fun ColumnScope.TabsPage(model: BrowserModel, onOpenPage: (String) -> Unit = {}) {
    val st = LocalStore.current.settings
    GroupLabel("Tabs")
    Group {
        ToggleRow("Reopen Tabs on Launch", "Restore your tabs after closing", st.restoreTabs) { st.updateRestoreTabs(it) }
        RowDivider()
        ToggleRow("Open Links in Background", "New tabs open behind the current one", st.openInBackground) { st.updateOpenInBackground(it); applyAll(model, st) }
    }
    GroupLabel("Set Aside Unused Tabs")
    Group {
        androidx.compose.foundation.layout.Box(Modifier.padding(12.dp)) {
            val days = listOf(0, 7, 21, 60)
            SegmentedControl(listOf("Never", "7 days", "21 days", "60 days"), days.indexOf(st.oldTabsDays).coerceAtLeast(0)) { st.updateOldTabsDays(days[it]) }
        }
    }
    GroupLabel("Close Tabs Automatically")
    Group {
        androidx.compose.foundation.layout.Box(Modifier.padding(12.dp)) {
            SegmentedControl(listOf("Never", "1 Day", "1 Week", "1 Month"), st.autoCloseTabs) { st.updateAutoCloseTabs(it) }
        }
    }
    Note("Tabs you haven't opened for that long close when you come back to the app; Undo brings them back. Pinned and private tabs and the one in front are never closed.")
    GroupLabel("Videos")
    Group {
        ToggleRow("Picture-in-Picture for Videos", "A playing video carries on in a small window when you leave", st.pipVideos) { st.updatePipVideos(it) }
        RowDivider()
        val ctx = androidx.compose.ui.platform.LocalContext.current
        // The system's own switch for the app (re-read each time the page shows).
        val allowed = remember { com.example.liquidsurf.web.Pip.allowed(ctx) }
        ActionRow(if (allowed) "Allowed by Android" else "Turned Off in Android Settings", null) { com.example.liquidsurf.web.Pip.openSettings(ctx) }
    }
    GroupLabel("Watched Pages")
    Group { NavRow(CatWatched) { onOpenPage("watched") } }
    GroupLabel("Links")
    Group {
        ToggleRow("Open Links in Other Apps", "Ask before opening a link in the app it belongs to", st.externalApps) { st.updateExternalApps(it); applyAll(model, st) }
    }
    val linkContext = androidx.compose.ui.platform.LocalContext.current
    val links = com.example.liquidsurf.web.AppLinks
    androidx.compose.runtime.LaunchedEffect(Unit) { links.load(linkContext) }
    if (st.externalApps && links.choices.isNotEmpty()) {
        GroupLabel("Remembered Apps")
        Group {
            val c = AppTheme.colors
            links.choices.toList().map { (pkg, open) -> Triple(pkg, open, remember(pkg) { links.label(linkContext, pkg) }) }
                .sortedBy { it.third.lowercase() }.forEachIndexed { i, (pkg, open, label) ->
                    if (i > 0) RowDivider()
                    PaddedRow {
                        AppIcon(pkg, Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            androidx.compose.material3.Text(label, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(if (open) "Always opens in the app" else "Always stays in LiquidSurf", style = AppTheme.type.footnote, color = c.secondaryLabel)
                        }
                        Text("Ask Again", style = AppTheme.type.callout, color = c.accent,
                            modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable { links.forget(linkContext, pkg) }.padding(horizontal = 10.dp, vertical = 8.dp))
                    }
                }
        }
    }
}

internal val TranslateLanguages = listOf(
    "" to "System language", "en" to "English", "es" to "Español", "fr" to "Français", "de" to "Deutsch", "it" to "Italiano",
    "pt" to "Português", "tr" to "Türkçe", "ru" to "Русский", "ja" to "日本語", "ko" to "한국어", "zh-CN" to "中文 (简体)",
    "ar" to "العربية", "hi" to "हिन्दी", "nl" to "Nederlands", "pl" to "Polski", "uk" to "Українська",
)

@Composable
internal fun ColumnScope.LanguagePage() {
    val st = LocalStore.current.settings
    GroupLabel("App Language")
    Group {
        Languages.names.forEachIndexed { i, name ->
            if (i > 0) RowDivider()
            RadioRow(
                name,
                if (i == 0) runCatching { android.content.res.Resources.getSystem().configuration.locales[0].displayLanguage }.getOrDefault(java.util.Locale.getDefault().displayLanguage) else "",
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
internal fun ColumnScope.DataPage(onClear: () -> Unit) {
    val store = LocalStore.current
    val context = LocalContext.current
    fun toast(m: String) = com.example.liquidsurf.ui.localToast(context, m, android.widget.Toast.LENGTH_LONG).show()
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            toast("Importing…")
            // Not tied to this screen, so leaving Settings doesn't abandon the import.
            kotlinx.coroutines.MainScope().launch { toast(com.example.liquidsurf.data.importFromUri(context, uri, store.library).message) }
        }
    }
    val exportBookmarks = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/html"),
    ) { uri -> if (uri != null) toast(if (com.example.liquidsurf.data.writeText(context, uri, com.example.liquidsurf.data.exportBookmarksHtml(store.library.bookmarks.toList()))) "Bookmarks exported" else "Export failed") }
    val exportHistory = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) toast(if (com.example.liquidsurf.data.writeText(context, uri, com.example.liquidsurf.data.exportHistoryJson(store.library.history.toList()))) "History exported" else "Export failed") }
    val importPasswords = rememberPasswordImport()
    GroupLabel("Import from Chrome")
    Group {
        ActionRow("Import Bookmarks & History…", Icons.Rounded.FileDownload) { importLauncher.launch(arrayOf("*/*")) }
        RowDivider()
        ActionRow("Import Google Passwords (CSV)…", Icons.Rounded.FileDownload) { importPasswords() }
    }
    Note("Pick a Chrome bookmarks .html, a history .json, or the whole Google Takeout .zip (takeout.google.com → Chrome). Passwords: the .csv from passwords.google.com → Settings → Export.")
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
internal fun ColumnScope.AdvancedPage(model: BrowserModel) {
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
        val resetContext = androidx.compose.ui.platform.LocalContext.current
        ActionRow("Reset All Settings", null, destructive = true) {
            Confirm.ask("Reset All Settings?", "Every setting goes back to how it was when you installed LiquidSurf. Your bookmarks, history, open tabs and passwords stay.", "Reset") {
                st.resetAll(); com.example.liquidsurf.web.AppLinks.forgetAll(resetContext); applyAll(model, st)
            }
        }
        RowDivider()
        ActionRow("Reset Site Permissions", null, destructive = true) {
            Confirm.ask("Reset Site Permissions?", "Every site asks again for the camera, microphone, location and the other permissions you chose.", "Reset") { SitePrefs.resetAll() }
        }
    }
    Note("Resetting settings keeps your bookmarks, history and open tabs.")
    GroupLabel("System")
    Group {
        ActionRow("App Info (Android Settings)", Icons.AutoMirrored.Rounded.OpenInNew) {
            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

private val Faq = listOf(
    "How do I sync with another phone?" to "Open Settings on both and tap your account at the top, then sign in with the same YılanSoft account. Syncing happens by itself while LiquidSurf is open.",
    "How do I move everything to a new phone?" to "Sign in on it and choose your backup when LiquidSurf offers it: your tabs, bookmarks, history, extensions and settings come back. Without an account, use Settings → Backup & Restore → Save to File, and open that file on the new phone.",
    "What is the difference between sync and a backup?" to "Sync keeps your devices the same, so something you delete goes everywhere. A backup is how things were on one day, made about once a day, so you can get back what is gone.",
    "Where are my passwords?" to "Settings → Autofill & Passwords → Saved Passwords. They are locked on this phone, and reach your other devices only if you turn on Sync Passwords. Import a Google or Chrome .csv there too.",
    "Is this the same account as LiquidTube?" to "Yes. One YılanSoft account works in both apps. Each app keeps its own data.",
    "What is synced?" to "Bookmarks, reading list, history, Start Page favorites, settings, open tabs and pages you send.",
    "Can the server read my saved passwords?" to "No. They are encrypted on your phone with a key only your devices have. If you lose every device, only your recovery code brings them back.",
    "What is the recovery code?" to "24 letters and numbers that open your synced passwords when no device of yours has them any more. Make one under Saved Passwords → Create Recovery Code and keep it somewhere safe.",
    "I forgot my password." to "Tap Manage Account, then \"Forgot your password?\". We email you a link, so your account needs a confirmed email. Check your spam folder too.",
    "Where is the menu on the Start Page?" to "Tap ••• on the left of the search field. Back, Forward and Share appear on websites, where there is a page for them.",
    "Why does the bar get small or move out of the way?" to "It folds while you read. On pages with their own buttons at the bottom it stays slim and takes the site's colour. Change this under Settings → Toolbar.",
    "Why is a site still showing ads?" to "Update the block lists under Settings → Privacy. Some ads come from the same address as the page and cannot be separated.",
    "Can it use my Chrome bookmarks?" to "Yes: export them from Chrome and use Settings → Import & Export. Chrome’s own sync is closed to other browsers.",
    "How do I change the buttons on the bar?" to "Settings → Toolbar & Gestures → Customize Toolbar. Choose a floating or docked bar, the address bar at the top or bottom and the tab bar, then drag the buttons you want into place.",
    "How do I fold a tab group?" to "Turn on the tab bar under Settings → Toolbar & Gestures, then tap the group's name in it. Tap it again to open the group.",
    "How do I stop links from opening in an app?" to "When LiquidSurf asks, tick Remember my choice and tap Stay in LiquidSurf. To change an answer, go to Settings → Tabs & Links → Remembered Apps and tap Ask Again.",
    "How do I clear the data of one site?" to "On the site, tap its icon in the address bar, then Clear Data. Only that site's cookies and stored data go.",
    "Can a page be read aloud?" to "Open the Reader, tap Aa, then Listen. Pausing or changing the speed carries on from the same word.",
)

@Composable
private fun FaqRow(question: String, answer: String) {
    val c = AppTheme.colors
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxWidth().clickable { open = !open }.animateContentSize(Motion.standard()).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // The chevron turns over the same time the answer opens.
        val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, Motion.standard(), label = "faqChevron")
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(question, style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f).padding(end = 12.dp))
            androidx.compose.material3.Icon(
                Icons.Rounded.ExpandMore, null, tint = if (open) c.accent else c.tertiaryLabel,
                modifier = Modifier.size(20.dp).rotate(turn),
            )
        }
        if (open) Text(answer, style = AppTheme.type.footnote, color = c.secondaryLabel, modifier = Modifier.padding(top = 8.dp))
    }
}

internal val FeedbackBody = """
**What happened?**


**What did you expect to happen?**


**Steps to reproduce**
1.
2.

---
"""

/** "Update Now" for the ad / tracker lists, with when they were last refreshed. */
@Composable
internal fun BlocklistRow() {
    val context = LocalContext.current
    val settings = LocalStore.current.settings
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val last = settings.blocklistUpdated
    val lang = LocalLang.current
    val sub = result ?: if (last == 0L) "Using the built-in list" else I18n.fmt("Updated {time}", lang, "time" to relativeTime(last, System.currentTimeMillis(), lang))
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !busy) {
            busy = true; result = "Updating…"
            scope.launch {
                val n = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.example.liquidsurf.web.AdBlock.update(context) }
                if (n > 0) { settings.updateBlocklistUpdated(System.currentTimeMillis()); result = I18n.fmt("Updated — {n} hosts", lang, "n" to "%,d".format(Languages.locale(lang), n)) } else result = "Couldn't download the lists"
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
internal fun ColumnScope.HelpPage(onDismiss: () -> Unit, onOpenPage: (String) -> Unit, onOpenUrl: (String) -> Unit) {
    val context = LocalContext.current
    val settings = LocalStore.current.settings
    val version = remember { UpdateManager.currentVersion(context) }
    val webView = remember { runCatching { android.webkit.WebView.getCurrentWebViewPackage()?.versionName }.getOrNull() ?: "unknown" }
    fun issue(title: String, label: String): String {
        val body = FeedbackBody + "App: LiquidSurf $version\nAndroid: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}) · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\nEngine: Chromium WebView $webView\n"
        return UpdateManager.ISSUES_URL + "/new?title=" + Uri.encode(title) + "&labels=" + Uri.encode(label) + "&body=" + Uri.encode(body)
    }
    fun open(url: String) = onOpenUrl(url)
    // What's New first: the page shown once after an update, here again whenever you want it.
    var newsOpen by remember { mutableStateOf(false) }
    GroupLabel("Learn")
    Group {
        ActionRow("What's New", Icons.Rounded.Lightbulb, chip = Color(0xFF30D158)) { newsOpen = true }
        RowDivider()
        ActionRow("Gesture Guide", Icons.Rounded.TouchApp, chip = Color(0xFF5E5CE6)) { onOpenPage("guide") }
        RowDivider()
        ActionRow("Welcome Tour", Icons.Rounded.Explore, chip = Color(0xFF30D158)) { settings.updateOnboarded(false); onDismiss() }
    }
    Note("Short looping demos of every swipe, hold and drag in LiquidSurf.")
    GroupLabel("Questions")
    Group {
        Faq.forEachIndexed { i, (question, answer) ->
            if (i > 0) RowDivider()
            FaqRow(question, answer)
        }
    }
    val crash = remember { com.example.liquidsurf.data.CrashLog.last(context) }
    var crashShown by remember { mutableStateOf(crash) }
    if (crashShown != null) {
        GroupLabel("Last Crash")
        Group {
            ActionRow("Report This Crash", Icons.Rounded.BugReport, chip = Color(0xFFFF9F0A)) {
                val trace = crashShown!!.take(2500)
                val url = UpdateManager.ISSUES_URL + "/new?title=" + Uri.encode("Crash: ") + "&labels=bug&body=" +
                    Uri.encode(FeedbackBody + "App: LiquidSurf $version\nAndroid: ${android.os.Build.VERSION.RELEASE}\n\n```\n$trace\n```\n")
                open(url)
            }
            RowDivider()
            ActionRow("Clear Crash Log", Icons.Rounded.Close, destructive = true) {
                Confirm.ask("Clear Crash Log?", "The note of the last crash is deleted, so it can no longer be reported.", "Clear") { com.example.liquidsurf.data.CrashLog.clear(context); crashShown = null }
            }
        }
        Note("LiquidSurf kept a note of its last crash on this device. It is only shared if you tap Report — you see the text before you submit.")
    }
    if (newsOpen) WhatsNewDialog { newsOpen = false }
    GroupLabel("Feedback")
    Group {
        ActionRow("Report a Problem", Icons.Rounded.BugReport, chip = Color(0xFFFF453A)) { open(issue("Bug: ", "bug")) }
        RowDivider()
        ActionRow("Suggest a Feature", Icons.Rounded.Lightbulb, chip = Color(0xFFFF9F0A)) { open(issue("Idea: ", "enhancement")) }
        RowDivider()
        ActionRow("Browse Open Issues", Icons.Rounded.Forum, chip = Color(0xFF0A84FF)) { open(UpdateManager.ISSUES_URL) }
    }
    Note("Opens a new GitHub issue in a tab, already filled in with your app and Android version. You need a GitHub account to submit it.")
    GroupLabel("Project")
    Group {
        ActionRow("LiquidSurf on GitHub", Icons.Rounded.Code, chip = Color(0xFF8E8E93)) { open("https://github.com/" + UpdateManager.REPO) }
    }
}

@Composable
internal fun ColumnScope.GuidePage() {
    GroupLabel("Swipes, Holds & Drags")
    Group {
        GestureTips.forEachIndexed { i, tip ->
            if (i > 0) RowDivider()
            GestureCard(tip)
        }
    }
}

@Composable
internal fun ColumnScope.AboutPage(onOpenUrl: (String) -> Unit) {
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
    val updatePrefs = LocalStore.current.settings
    GroupLabel("Startup")
    Group {
        ToggleRow("Check for Updates Automatically", "Look for a new version every few hours and when the app starts, and tell me", updatePrefs.autoUpdateCheck) { updatePrefs.updateAutoUpdateCheck(it) }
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
    Note(I18n.fmt("Updates come from GitHub Releases ({repo}) and install in place.", LocalLang.current, "repo" to UpdateManager.REPO))
    GroupLabel("Project")
    Group {
        ActionRow("Source Code", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenUrl("https://github.com/" + UpdateManager.REPO) }
        RowDivider()
        ActionRow("Licence", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenUrl("https://github.com/" + UpdateManager.REPO + "/blob/main/LICENSE") }
        RowDivider()
        ActionRow("Release Notes", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenUrl("https://github.com/" + UpdateManager.REPO + "/releases") }
    }
}

// ---------------------------------------------------------------- account card

/** The app's name as a heading (a name, not a word to translate). */
private const val LIQUIDTUBE = "LiquidTube"
