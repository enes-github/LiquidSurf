package com.example.liquidsurf.ui

import androidx.compose.foundation.verticalScroll

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.chromeGlass
import com.example.liquidsurf.web.AdBlock
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.DesktopMode
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.displayHost

/** The next text size for a site from [current] percent, one step ([dir] -1 smaller, +1 larger): 10 % steps in 50..200. */
internal fun stepZoom(current: Int, dir: Int): Int = ((current / 10) * 10 + 10 * dir.coerceIn(-1, 1)).coerceIn(50, 200)

/** A data size for people: "0 KB", "840 KB", "2.4 MB". */
internal fun dataSize(bytes: Long): String = when {
    bytes <= 0L -> "0 B"
    bytes < 1024L * 1024 -> "${(bytes + 1023) / 1024} KB"
    else -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
}

/**
 * The site panel (Safari's "aA", Brave's Shields): everything about the site in front, from its icon in the address
 * bar. Ads blocked here with the per-site switch, text size, Reader / Desktop / Translate / Find, and its
 * permissions, pop-ups and stored data (each opening the site's settings). Everything is kept per site.
 */
@Composable
fun SitePanel(
    tab: BrowserTab,
    backdrop: GlassBackdrop,
    appear: () -> Float,
    onFind: () -> Unit,
    onSiteSettings: () -> Unit,
    onDismiss: () -> Unit,
    /** "Hide Items": tap things on the page to hide them (remembered for the site). */
    onHideItems: () -> Unit = {},
    /** The video controls, when the page plays video or audio. */
    onMediaControls: () -> Unit = {},
    /** Settings → Privacy Report. */
    onReport: () -> Unit = {},
    /** The address bar is at the top, this far down: the panel opens below it, out of the site icon. */
    top: androidx.compose.ui.unit.Dp? = null,
) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    val host = displayHost(tab.url)
    val lang = LocalLang.current
    // Live count while the panel is open.
    var blocked by remember { mutableIntStateOf(tab.blocked.on(tab.pageHost)) }
    LaunchedEffect(tab) { while (true) { blocked = tab.blocked.on(tab.pageHost); kotlinx.coroutines.delay(500) } }
    var adsOn by remember(host) { mutableStateOf(AdBlock.enabledFor(host)) }
    var zoom by remember(host) { mutableIntStateOf(SitePrefs.get(host, SitePrefs.ZOOM).takeIf { it > 0 } ?: com.example.liquidsurf.web.WebPrefs.textZoom) }
    var stored by remember(host) { mutableStateOf<Long?>(null) }
    LaunchedEffect(host) {
        if (host.isNotBlank()) com.example.liquidsurf.web.SiteData.usage(host) { stored = it }
    }
    val secure = tab.url.startsWith("https://") && tab.loadError == null

    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = if (c.isDark) 0.18f else 0.08f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
    ) {
        Column(
            (if (top != null) Modifier.align(Alignment.TopCenter).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, top = top + 8.dp, bottom = 12.dp)
            else Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = BarMargin + OneLineBarHeight + 14.dp))
                .graphicsLayer {
                    // Grows out of the site icon at the left of the address bar (above it, or below it at the top).
                    val a = appear()
                    alpha = a; val s = 0.88f + 0.12f * a; scaleX = s; scaleY = s
                    transformOrigin = TransformOrigin(0.12f, if (top != null) 0f else 1f)
                }
                .fillMaxWidth().clip(RoundedCornerShape(26.dp))
                .liquidGlass(backdrop, chromeGlass(c.isDark).copy(blur = 16.dp), corner = 26.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                // Scrolls when it is taller than the room it has (small screens, many extensions).
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header: the site and its connection.
            Row(verticalAlignment = Alignment.CenterVertically) {
                SiteIcon(tab.url, Modifier.size(36.dp), corner = 10.dp, fetch = true, iconPadding = 4.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    androidx.compose.material3.Text(host, style = AppTheme.type.headline, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (secure) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, tint = if (secure) c.secondaryLabel else Color(0xFFFF9F0A), modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (secure) "Secure connection" else "Not secure", style = AppTheme.type.caption, color = c.secondaryLabel)
                    }
                }
            }
            // Play in LiquidTube, when LiquidTube can play this page.
            tab.media?.let { m ->
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.fill)
                        .clickable { onDismiss(); playInLiquidTube(ctx, tab, m) }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidTubeIcon(Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    androidx.compose.material3.Text(
                        I18n.tr("Play in LiquidTube", lang) + (m.title?.let { " · $it" } ?: ""),
                        style = AppTheme.type.callout.copy(fontWeight = FontWeight.SemiBold), color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // Ads and trackers blocked here, with the switch for this site.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (adsOn) Color(0xFF30D158).copy(alpha = 0.16f) else c.fill).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Shield, null, tint = if (adsOn) Color(0xFF30D158) else c.secondaryLabel, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    androidx.compose.material3.Text(I18n.fmt("{n} ads and trackers blocked here", lang, "n" to blocked),
                        style = AppTheme.type.callout.copy(fontWeight = FontWeight.SemiBold), color = c.label)
                    Text("Ad blocking for this site", style = AppTheme.type.caption, color = c.secondaryLabel)
                    Text("Privacy Report ›", style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
                        modifier = Modifier.padding(top = 2.dp).clickable { onDismiss(); onReport() })
                }
                Switch(
                    checked = adsOn,
                    onCheckedChange = { on ->
                        adsOn = on
                        SitePrefs.set(host, SitePrefs.ADS, if (on) SitePrefs.ON else SitePrefs.OFF)
                        tab.webView.reload()
                    },
                    enabled = com.example.liquidsurf.web.WebPrefs.adBlock,
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF30D158), checkedThumbColor = Color.White, checkedBorderColor = Color(0xFF30D158),
                        uncheckedThumbColor = Color.White, uncheckedTrackColor = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f), uncheckedBorderColor = Color.Transparent),
                )
            }
            // Text size for this site.
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.fill).height(46.dp), verticalAlignment = Alignment.CenterVertically) {
                fun set(v: Int) { zoom = v; SitePrefs.set(host, SitePrefs.ZOOM, v); tab.applyZoom() }
                Box(Modifier.size(56.dp, 46.dp).clickable(enabled = zoom > 50) { set(stepZoom(zoom, -1)) }, contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Text(LETTER_A, fontSize = 13.sp, color = if (zoom > 50) c.label else c.tertiaryLabel)
                }
                androidx.compose.material3.Text(I18n.fmt("Text {n}%", lang, "n" to zoom), style = AppTheme.type.callout.copy(fontWeight = FontWeight.SemiBold),
                    color = c.label, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Box(Modifier.size(56.dp, 46.dp).clickable(enabled = zoom < 200) { set(stepZoom(zoom, 1)) }, contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Text(LETTER_A, fontSize = 21.sp, color = if (zoom < 200) c.label else c.tertiaryLabel)
                }
            }
            // Reader, Desktop, Translate, Find.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelTile("Reader", Icons.AutoMirrored.Rounded.ChromeReaderMode, tab.readerMode, Modifier.weight(1f)) { onDismiss(); tab.toggleReader() }
                PanelTile("Desktop", Icons.Rounded.DesktopWindows, tab.desktopSite, Modifier.weight(1f)) {
                    // Remembered for the site (its m., www. and mobile hosts), not just this time.
                    val on = !tab.desktopSite
                    SitePrefs.set(DesktopMode.hostFamily(host), SitePrefs.DESKTOP, if (on) SitePrefs.ON else SitePrefs.ASK)
                    onDismiss(); tab.toggleDesktopSite()
                }
                PanelTile("Translate", Icons.Rounded.Translate, false, Modifier.weight(1f)) { onDismiss(); translatePage(tab, st.translateLang) }
                PanelTile("Find", Icons.Rounded.FindInPage, false, Modifier.weight(1f)) { onDismiss(); onFind() }
            }
            // Hide items on this site, and its cookie banners.
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.fill)) {
                var hidden by remember(host) { mutableIntStateOf(com.example.liquidsurf.web.HiddenItems.count(host)) }
                tab.pageMedia?.let { m ->
                    PanelRow("Video Controls", MediaControls_label(m.rate)) { onDismiss(); onMediaControls() }
                    RowDivider()
                }
                PanelRow("Hide Items", if (hidden > 0) I18n.fmt("{n} hidden", lang, "n" to hidden) else "") { onDismiss(); onHideItems() }
                if (hidden > 0) {
                    RowDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            Confirm.ask(I18n.tr("Show Hidden Items?", lang), I18n.fmt("The {n} things you hid on {site} come back.", lang, "n" to hidden, "site" to host), "Show") {
                                com.example.liquidsurf.web.HiddenItems.clear(host); hidden = 0
                                com.example.liquidsurf.web.PageCleaner.refresh(); tab.webView.reload()
                            }
                        }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { Text("Show Hidden Items", style = AppTheme.type.callout, color = c.accent) }
                }
                if (st.pipVideos) {
                    RowDivider()
                    var pip by remember(host) { mutableStateOf(SitePrefs.get(host, SitePrefs.PIP) != SitePrefs.OFF) }
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Picture-in-Picture", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
                        Switch(
                            checked = pip,
                            onCheckedChange = { on -> pip = on; SitePrefs.set(host, SitePrefs.PIP, if (on) SitePrefs.ASK else SitePrefs.OFF) },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = Color.White, checkedBorderColor = c.accent,
                                uncheckedThumbColor = Color.White, uncheckedTrackColor = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f), uncheckedBorderColor = Color.Transparent),
                        )
                    }
                }
                if (st.blockCookieBanners) {
                    RowDivider()
                    var banners by remember(host) { mutableStateOf(SitePrefs.get(host, SitePrefs.BANNERS) != SitePrefs.ON) }
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Block Cookie Banners", style = AppTheme.type.callout, color = c.label)
                            Text(if (banners) "Rejected or hidden for you" else "This site shows its own", style = AppTheme.type.caption, color = c.secondaryLabel)
                        }
                        Switch(
                            checked = banners,
                            onCheckedChange = { on ->
                                banners = on
                                SitePrefs.set(host, SitePrefs.BANNERS, if (on) SitePrefs.ASK else SitePrefs.ON)
                                com.example.liquidsurf.web.PageCleaner.refresh(); tab.webView.reload()
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = Color.White, checkedBorderColor = c.accent,
                                uncheckedThumbColor = Color.White, uncheckedTrackColor = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f), uncheckedBorderColor = Color.Transparent),
                        )
                    }
                }
            }
            // The extensions that run here, each with its own switch for this site.
            if (com.example.liquidsurf.web.Extensions.matching(tab.url).isNotEmpty()) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.fill).padding(vertical = 6.dp)) {
                    SiteExtensions(tab.url, tab.incognito) { onDismiss(); ExtInstall.openPage?.invoke() }
                }
            }
            // Permissions, pop-ups, stored data: the site's settings.
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.fill)) {
                val location = when (SitePrefs.get(host, SitePrefs.LOCATION)) { SitePrefs.ALLOW -> "Allowed"; SitePrefs.BLOCK -> "Blocked"; else -> "Ask" }
                PanelRow("Location", location, onSiteSettings)
                RowDivider()
                PanelRow("Pop-ups", "Blocked", onSiteSettings)
                RowDivider()
                PanelRow("Cookies and Site Data", stored?.let { dataSize(it) } ?: "…", onSiteSettings)
                RowDivider()
                // Clears what this site keeps here (asks first, naming the site and what goes), then reloads it.
                Row(
                    Modifier.fillMaxWidth().clickable {
                        Confirm.ask(I18n.fmt("Clear Data for {site}?", lang, "site" to host),
                            I18n.tr("Its cookies, storage and saved data on this phone are deleted, and you are signed out of it. Other sites are not touched.", lang), "Clear") {
                            com.example.liquidsurf.web.SiteData.clear(host) { stored = 0L; tab.webView.reload() }
                        }
                    }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Text(I18n.fmt("Clear Data for {site}", lang, "site" to host), style = AppTheme.type.callout,
                        color = Color(0xFFFF453A), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun PanelTile(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val fill by animateColorAsState(if (on) c.accent else c.fill, Motion.quick(), label = "tile")
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(fill).clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (on) Color.White else c.label, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        FitText(label, AppTheme.type.caption, if (on) Color.White else c.label, Modifier.fillMaxWidth().padding(horizontal = 2.dp), singleLine = true)
    }
}

@Composable
private fun PanelRow(title: String, value: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
        Text(value, style = AppTheme.type.subhead, color = c.secondaryLabel)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.tertiaryLabel, modifier = Modifier.size(20.dp))
    }
}

/** The small and large "A" of the text-size steppers (a symbol, not a word). */
private const val LETTER_A = "A"

private fun MediaControls_label(r: Float) = com.example.liquidsurf.web.MediaControls.label(r)
