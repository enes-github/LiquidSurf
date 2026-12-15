package com.example.liquidsurf.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.chromeGlass
import com.example.liquidsurf.ui.theme.menuGlass
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.DesktopMode
import com.example.liquidsurf.web.MediaControls
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.displayHost

/** The small chip by the bar while a page plays video or audio: its speed; a tap opens the controls. */
@Composable
internal fun MediaChip(tab: BrowserTab, backdrop: GlassBackdrop, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val c = AppTheme.colors
    val m = tab.pageMedia ?: return
    Row(
        modifier.height(32.dp).clip(CircleShape).liquidGlass(backdrop, chromeGlass(c.isDark)).bounceClick(pressedScale = 0.92f, onClick = onOpen)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (m.playing) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null, tint = c.accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        androidx.compose.material3.Text(
            MediaControls.label(m.rate) + " · " + I18n.tr(if (m.video) "Video" else "Audio", LocalLang.current),
            style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.label, maxLines = 1,
        )
    }
}

/**
 * Video controls (from the chip or the site panel): speed 0.5–2× (remembered for the site), back and forward ten
 * seconds, play / pause, and keep playing in the background.
 */
@Composable
internal fun MediaPanel(tab: BrowserTab, backdrop: GlassBackdrop, bottom: Dp, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val m = tab.pageMedia
    val host = DesktopMode.hostFamily(displayHost(tab.url))
    val haptic = rememberHaptics()
    androidx.activity.compose.BackHandler { onDismiss() }
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)) {
        Column(
            Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 14.dp, bottom = bottom).fillMaxWidth()
                .clip(RoundedCornerShape(26.dp)).liquidGlass(backdrop, menuGlass(c.isDark), corner = 26.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(14.dp),
        ) {
            Text("Speed", style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.secondaryLabel)
            Spacer(Modifier.height(8.dp))
            val now = MediaControls.nearestSpeed(m?.rate ?: 1f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MediaControls.SPEEDS.forEach { s ->
                    val on = s == now
                    Box(
                        Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (on) c.accent else if (c.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                            .clickable {
                                tab.webView.evaluateJavascript(MediaControls.setRate(s), null)
                                SitePrefs.set(host, SitePrefs.SPEED, if (s == 1f) 0 else MediaControls.storedOf(s))
                                tab.pageMedia = tab.pageMedia?.copy(rate = s)
                                haptic(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Text(MediaControls.label(s), style = AppTheme.type.footnote.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                            color = if (on) Color.White else c.label, maxLines = 1)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(CircleShape).bounceClick(pressedScale = 0.88f) { tab.webView.evaluateJavascript(MediaControls.skip(-10), null) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Replay10, "Back 10 Seconds", tint = c.label, modifier = Modifier.size(30.dp))
                }
                Box(Modifier.size(60.dp).clip(CircleShape).background(c.accent).bounceClick(pressedScale = 0.88f) {
                    tab.webView.evaluateJavascript(MediaControls.TOGGLE, null)
                    tab.pageMedia = tab.pageMedia?.let { it.copy(playing = !it.playing) }
                }, contentAlignment = Alignment.Center) {
                    Icon(if (m?.playing == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (m?.playing == true) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Box(Modifier.size(52.dp).clip(CircleShape).bounceClick(pressedScale = 0.88f) { tab.webView.evaluateJavascript(MediaControls.skip(10), null) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Forward10, "Forward 10 Seconds", tint = c.label, modifier = Modifier.size(30.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Keep Playing in Background", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
                Switch(
                    checked = tab.keepPlaying,
                    onCheckedChange = { on ->
                        tab.keepPlaying = on
                        if (on) tab.webView.evaluateJavascript(MediaControls.KEEP_ALIVE, null)
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = Color.White, checkedBorderColor = c.accent,
                        uncheckedThumbColor = Color.White, uncheckedTrackColor = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f), uncheckedBorderColor = Color.Transparent),
                )
            }
        }
    }
}
