package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.menuGlass
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.SitePrompt

@Composable
internal fun DialogScrim(onDismiss: (() -> Unit)?, content: @Composable () -> Unit) {
    val c = AppTheme.colors
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = if (c.isDark) 0.35f else 0.22f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss?.invoke() },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** "example.com wants to use your camera" — Allow / Block, remembered per site. */
@Composable
fun SitePromptDialog(prompt: SitePrompt, backdrop: GlassBackdrop, onDone: () -> Unit) {
    val c = AppTheme.colors
    val what = prompt.kinds.map { SitePrefs.kindNames[it].lowercase() }.joinToString(" and ")
    DialogScrim(null) {
        Column(
            Modifier.padding(horizontal = 32.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .liquidGlass(backdrop, menuGlass(c.isDark), corner = 28.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(prompt.host, style = AppTheme.type.headline, color = c.label, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text("wants to use your $what", style = AppTheme.type.callout, color = c.secondaryLabel, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Block", false, Modifier.weight(1f)) { prompt.decide(false); onDone() }
                PillButton("Allow", true, Modifier.weight(1f)) { prompt.decide(true); onDone() }
            }
        }
    }
}

/** "Open in YouTube?": a link whose app is installed. The answer can be remembered for that app. */
@Composable
internal fun AppOfferDialog(offer: com.example.liquidsurf.web.AppOffer, backdrop: GlassBackdrop) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var always by remember { androidx.compose.runtime.mutableStateOf(false) }
    fun answer(open: Boolean) {
        if (always && offer.canRemember) com.example.liquidsurf.web.AppLinks.remember(context, offer.app.pkg, open)
        offer.answer(open)
    }
    DialogScrim({ offer.answer(null) }) {
        Column(
            Modifier.padding(horizontal = 32.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .liquidGlass(backdrop, menuGlass(c.isDark), corner = 28.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon(offer.app.pkg, Modifier.size(56.dp))
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.Text(I18n.fmt("Open in {app}?", lang, "app" to offer.app.label), style = AppTheme.type.headline, color = c.label, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            androidx.compose.material3.Text(com.example.liquidsurf.web.displayHost(offer.url), style = AppTheme.type.subhead, color = c.secondaryLabel, textAlign = TextAlign.Center, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (!offer.canRemember) {
                Spacer(Modifier.height(6.dp))
                Text("This is a private tab. The app will see the page you open.", style = AppTheme.type.footnote, color = c.secondaryLabel, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(18.dp))
            PillButton("Open App", true, Modifier.fillMaxWidth()) { answer(true) }
            Spacer(Modifier.height(10.dp))
            PillButton("Stay in LiquidSurf", false, Modifier.fillMaxWidth()) { answer(false) }
            if (offer.canRemember) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.clip(CircleShape).toggleable(always, role = androidx.compose.ui.semantics.Role.Checkbox) { always = it }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Icon(
                        if (always) androidx.compose.material.icons.Icons.Rounded.CheckCircle else androidx.compose.material.icons.Icons.Rounded.RadioButtonUnchecked,
                        null, tint = if (always) c.accent else c.secondaryLabel, modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Remember my choice", style = AppTheme.type.subhead, color = c.label)
                }
            }
        }
    }
}

/** An installed app's own icon. */
@Composable
internal fun AppIcon(pkg: String, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val icon = remember(pkg) {
        runCatching {
            val d = context.packageManager.getApplicationIcon(pkg)
            val b = android.graphics.Bitmap.createBitmap(168, 168, android.graphics.Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, 168, 168); d.draw(android.graphics.Canvas(b)); b
        }.getOrNull()
    }
    if (icon != null) androidx.compose.foundation.Image(icon.asImageBitmap(), null, modifier)
}

/** Tabs you closed recently — tap one to bring it back. */
@Composable
fun RecentlyClosedDialog(items: List<com.example.liquidsurf.data.SavedTab>, backdrop: GlassBackdrop, onOpen: (com.example.liquidsurf.data.SavedTab) -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    DialogScrim(onDismiss) {
        Column(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .liquidGlass(backdrop, menuGlass(c.isDark), corner = 28.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(vertical = 14.dp),
        ) {
            Text("Recently Closed Tabs", style = AppTheme.type.headline, color = c.label, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            Spacer(Modifier.height(6.dp))
            if (items.isEmpty()) {
                Text("Tabs you close will appear here.", style = AppTheme.type.subhead, color = c.secondaryLabel, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                Text("Done", style = AppTheme.type.headline, color = c.accent,
                    modifier = Modifier.align(Alignment.End).padding(end = 12.dp).clip(CircleShape).clickable(onClick = onDismiss).padding(horizontal = 12.dp, vertical = 8.dp))
            }
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                items.forEach { t ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(t); onDismiss() }.padding(horizontal = 20.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SiteIcon(t.url, Modifier.size(32.dp), corner = 9.dp, iconPadding = 5.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            androidx.compose.material3.Text(t.title.ifBlank { com.example.liquidsurf.web.displayHost(t.url) }, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(com.example.liquidsurf.web.displayHost(t.url), style = AppTheme.type.caption, color = c.secondaryLabel, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Which device gets the page being sent. */
@Composable
fun SendToDeviceDialog(devices: List<com.example.liquidsurf.data.DeviceTabs>, backdrop: GlassBackdrop, onPick: (com.example.liquidsurf.data.DeviceTabs) -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    DialogScrim(onDismiss) {
        Column(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .liquidGlass(backdrop, menuGlass(c.isDark), corner = 28.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(vertical = 14.dp),
        ) {
            Text("Send to Device", style = AppTheme.type.headline, color = c.label, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            Spacer(Modifier.height(6.dp))
            if (devices.isEmpty()) {
                Text("No other devices yet. Open LiquidSurf on another device signed in to this account.",
                    style = AppTheme.type.subhead, color = c.secondaryLabel, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                devices.forEach { d ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(d) }.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Devices, null, tint = c.accent, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            androidx.compose.material3.Text(d.name, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            // Tells apart two devices with the same name.
                            Text(android.text.format.DateUtils.getRelativeTimeSpanString(d.time).toString(), style = AppTheme.type.caption, color = c.secondaryLabel, maxLines = 1)
                        }
                    }
                }
            }
            Text("Cancel", style = AppTheme.type.headline, color = c.accent,
                modifier = Modifier.align(Alignment.End).padding(end = 12.dp).clip(CircleShape).clickable(onClick = onDismiss).padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}

/** Site Settings for one host: camera / microphone / location → Ask, Allow, Block. */
@Composable
fun SiteSettingsDialog(host: String, backdrop: GlassBackdrop, onCleared: () -> Unit = {}, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    var stored: Long? by remember(host) { androidx.compose.runtime.mutableStateOf<Long?>(null) }
    androidx.compose.runtime.LaunchedEffect(host) { if (host.isNotBlank()) com.example.liquidsurf.web.SiteData.usage(host) { stored = it } }
    DialogScrim(onDismiss) {
        Column(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .liquidGlass(backdrop, menuGlass(c.isDark), corner = 28.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(20.dp),
        ) {
            Text("Site Settings", style = AppTheme.type.headline, color = c.label)
            Text(host, style = AppTheme.type.footnote, color = c.secondaryLabel)
            Spacer(Modifier.height(14.dp))
            SitePrefs.kindNames.forEachIndexed { kind, name ->
                var value by remember(host, kind) { mutableIntStateOf(SitePrefs.get(host, kind)) }
                Text(name, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium), color = c.label)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(11.dp))
                        .background(if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.06f)).padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    listOf("Ask", "Allow", "Block").forEachIndexed { i, label ->
                        val sel = value == i
                        Box(
                            Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(9.dp))
                                .background(if (sel) (if (i == SitePrefs.BLOCK) Color(0xFFFF453A) else c.accent) else Color.Transparent)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    value = i; SitePrefs.set(host, kind, i)
                                },
                            contentAlignment = Alignment.Center,
                        ) { Text(label, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = if (sel) Color.White else c.label) }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            HorizontalRule()
            listOf(SitePrefs.JS to "JavaScript", SitePrefs.DESKTOP to "Desktop Site", SitePrefs.ADS to "Ad & Tracker Blocking", SitePrefs.COOKIES to "Clear Cookies on Exit").forEach { (kind, name) ->
                var value by remember(host, kind) { mutableIntStateOf(SitePrefs.get(host, kind)) }
                Text(name, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium), color = c.label)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(11.dp))
                        .background(if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.06f)).padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    listOf("Default", "On", "Off").forEachIndexed { i, label ->
                        val sel = value == i
                        Box(
                            Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(9.dp))
                                .background(if (sel) (if (i == SitePrefs.OFF) Color(0xFFFF453A) else c.accent) else Color.Transparent)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    value = i; SitePrefs.set(host, kind, i)
                                },
                            contentAlignment = Alignment.Center,
                        ) { Text(label, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = if (sel) Color.White else c.label) }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            run {
                val global = com.example.liquidsurf.web.WebPrefs.textZoom
                var zoom by remember(host) { mutableIntStateOf(SitePrefs.get(host, SitePrefs.ZOOM)) }
                fun set(v: Int) { zoom = v; SitePrefs.set(host, SitePrefs.ZOOM, v) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Text Size", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.Medium), color = c.label, modifier = Modifier.weight(1f))
                    PillButton("−", false, Modifier.width(48.dp)) { set(((if (zoom > 0) zoom else global) - 10).coerceAtLeast(50)) }
                    Text("${if (zoom > 0) zoom else global}%", style = AppTheme.type.subhead, color = if (zoom > 0) c.accent else c.secondaryLabel,
                        modifier = Modifier.clickable { set(0) }.padding(horizontal = 10.dp, vertical = 6.dp))
                    PillButton("+", false, Modifier.width(48.dp)) { set(((if (zoom > 0) zoom else global) + 10).coerceAtMost(200)) }
                }
                Spacer(Modifier.height(10.dp))
            }
            Text("Changes apply the next time the page loads.", style = AppTheme.type.caption, color = c.secondaryLabel)
            Spacer(Modifier.height(12.dp))
            // This site's cookies, storage and caches, after asking; shows the size before and 0 B after.
            if (host.isNotBlank()) {
                Box(
                    Modifier.fillMaxWidth().height(46.dp).clip(CircleShape)
                        .background(Color(0xFFFF453A).copy(alpha = if (c.isDark) 0.18f else 0.12f))
                        .bounceClick(pressedScale = 0.95f) {
                            Confirm.ask(I18n.fmt("Clear Data for {site}?", lang, "site" to host),
                                I18n.tr("Its cookies, storage and saved data on this phone are deleted, and you are signed out of it. Other sites are not touched.", lang), "Clear") {
                                com.example.liquidsurf.web.SiteData.clear(host) { stored = 0L; onCleared() }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Text(
                        I18n.fmt("Clear Data for {site}", lang, "site" to host) + (stored?.let { " · " + dataSize(it) } ?: ""),
                        style = AppTheme.type.headline, color = Color(0xFFFF453A), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            PillButton("Done", true, Modifier.fillMaxWidth()) { onDismiss() }
        }
    }
}

@Composable
private fun HorizontalRule() {
    androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 6.dp), thickness = 0.5.dp, color = AppTheme.colors.separator.copy(alpha = 0.5f))
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun PillButton(label: String, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(
        modifier.height(46.dp).clip(CircleShape)
            .background(if (filled) c.accent else (if (c.isDark) Color.White.copy(0.1f) else Color.Black.copy(0.07f)))
            .bounceClick(pressedScale = 0.95f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AppTheme.type.headline, color = if (filled) Color.White else c.label)
    }
}
