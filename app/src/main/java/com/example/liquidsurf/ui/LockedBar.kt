package com.example.liquidsurf.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.chromeGlass
import com.example.liquidsurf.web.BrowserTab
import kotlinx.coroutines.launch

/**
 * The bar while the browser is locked to one tab: Back and Forward, and "Locked to this tab · Hold to unlock". Holding
 * it (a fill runs along the bar) asks for your fingerprint or screen lock before everything comes back.
 */
@Composable
internal fun LockedBar(tab: BrowserTab, backdrop: GlassBackdrop, modifier: Modifier = Modifier, onUnlock: () -> Unit) {
    val c = AppTheme.colors
    val haptic = rememberHaptics()
    val hold = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Row(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(28.dp)).liquidGlass(backdrop, chromeGlass(c.isDark), corner = 28.dp)
            .drawBehind { if (hold.value > 0f) drawRect(c.accent.copy(alpha = 0.18f), size = Size(size.width * hold.value, size.height)) }
            .height(58.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolbarButton(Icons.Rounded.ArrowBackIosNew, "Back", enabled = tab.canGoBack) { tab.goBackSmart() }
        Row(
            Modifier.weight(1f).height(58.dp).pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        // The fill runs while you hold; reaching the end asks to unlock. Letting go early cancels.
                        var reached = false
                        val run = scope.launch {
                            hold.snapTo(0f); hold.animateTo(1f, tween(700, easing = LinearEasing))
                            reached = true
                            haptic(HapticFeedbackType.LongPress)
                            onUnlock()
                        }
                        tryAwaitRelease()
                        if (!reached) run.cancel()
                        scope.launch { hold.animateTo(0f, tween(180)) }
                    },
                )
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.Lock, null, tint = c.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Locked to this tab", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = c.label)
                Text("Hold to unlock", style = AppTheme.type.caption, color = c.secondaryLabel)
            }
        }
        ToolbarButton(Icons.AutoMirrored.Rounded.ArrowForwardIos, "Forward", enabled = tab.canGoForward) { tab.webView.goForward() }
    }
}
