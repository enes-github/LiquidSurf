package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.menuGlass
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.HiddenItems
import com.example.liquidsurf.web.PageCleaner
import com.example.liquidsurf.web.displayHost

/**
 * Hide Items (site panel): while this bar is up, an outline follows your finger on the page and a tap hides what it
 * is on. Each one is remembered for the site; Undo brings back the last, Done ends it (so does Back).
 */
@Composable
internal fun HideItemsBar(tab: BrowserTab, backdrop: GlassBackdrop, modifier: Modifier = Modifier, onDone: () -> Unit) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    val host = displayHost(tab.url)
    val haptic = rememberHaptics()
    var count by remember(host) { mutableIntStateOf(HiddenItems.count(host)) }
    fun finish() {
        tab.webView.evaluateJavascript(PageCleaner.PICK_STOP, null)
        PageCleaner.refresh()
        onDone()
    }
    androidx.activity.compose.BackHandler { finish() }
    // Start the picker, then collect what was tapped.
    LaunchedEffect(tab) {
        tab.webView.evaluateJavascript(PageCleaner.PICK_START, null)
        while (true) {
            kotlinx.coroutines.delay(250)
            tab.webView.evaluateJavascript(PageCleaner.PICK_TAKE) { raw ->
                val picked = PageCleaner.parsePicked(raw)
                var added = 0
                picked.forEach { if (HiddenItems.add(host, it)) added++ }
                if (added > 0) { count = HiddenItems.count(host); haptic(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
            }
        }
    }
    // Leaving the page or the screen ends the picker on the page too.
    DisposableEffect(tab) { onDispose { runCatching { tab.webView.evaluateJavascript(PageCleaner.PICK_STOP, null) } } }
    Row(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(26.dp)).liquidGlass(backdrop, com.example.liquidsurf.ui.theme.chromeGlass(c.isDark).copy(blur = 16.dp), corner = 26.dp)
            .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Tap things to hide them", style = AppTheme.type.callout.copy(fontWeight = FontWeight.SemiBold), color = c.label)
            androidx.compose.material3.Text(I18n.fmt("{n} hidden on this site", lang, "n" to count), style = AppTheme.type.caption, color = c.secondaryLabel)
        }
        Box(
            Modifier.height(40.dp).clip(CircleShape).background(if (c.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f))
                .bounceClick(pressedScale = 0.92f, enabled = count > 0) {
                    HiddenItems.removeLast(host)
                    count = HiddenItems.count(host)
                    tab.webView.evaluateJavascript(PageCleaner.PICK_UNDO, null)
                    PageCleaner.refresh(tab.webView)
                    tab.webView.evaluateJavascript(PageCleaner.PICK_START, null)
                }.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Undo", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = if (count > 0) c.label else c.tertiaryLabel) }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.height(40.dp).clip(CircleShape).background(c.accent).bounceClick(pressedScale = 0.92f) { finish() }.padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Done", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = Color.White) }
    }
}
