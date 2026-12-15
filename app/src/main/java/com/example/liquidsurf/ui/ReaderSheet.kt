package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.chromeGlass
import com.example.liquidsurf.ui.theme.menuGlass
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.ReaderLook

/** The "Aa" chip by the bar while Reader is on. */
@Composable
internal fun ReaderChip(backdrop: GlassBackdrop, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val c = AppTheme.colors
    Box(
        modifier.size(40.dp).clip(CircleShape).liquidGlass(backdrop, chromeGlass(c.isDark)).bounceClick(pressedScale = 0.9f, onClick = onOpen),
        contentAlignment = Alignment.Center,
    ) { androidx.compose.material3.Text(READER_AA, style = AppTheme.type.callout.copy(fontWeight = FontWeight.SemiBold), color = c.accent) }
}

/** Reader's Aa sheet: font, size, page colour, line width and spacing, and Listen. Everything is kept for next time. */
@Composable
internal fun ReaderSheet(visible: Boolean, tab: BrowserTab, backdrop: GlassBackdrop, bottom: Dp, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    val look = st.readerLook
    val lang = LocalLang.current
    PopScrim(visible, onDismiss) {
        Column(
            Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = bottom).fillMaxWidth()
                // Grows out of the Aa button it was opened from (bottom left).
                .popCard(backdrop, 28.dp, androidx.compose.ui.graphics.TransformOrigin(0.1f, 1f))
                .padding(16.dp),
        ) {
            SegmentedControl(listOf("Serif", "Sans", "Mono"), look.font) { st.updateReaderLook(look.copy(font = it)) }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(enabled = look.size > ReaderLook.MIN_SIZE) { st.updateReaderLook(look.copy(size = ReaderLook.step(look.size, -1))) }, contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Text(READER_A, fontSize = 14.sp, color = if (look.size > ReaderLook.MIN_SIZE) c.label else c.tertiaryLabel)
                }
                androidx.compose.material3.Text(I18n.fmt("Size {n}%", lang, "n" to look.size), style = AppTheme.type.subhead, color = c.secondaryLabel,
                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(enabled = look.size < ReaderLook.MAX_SIZE) { st.updateReaderLook(look.copy(size = ReaderLook.step(look.size, 1))) }, contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Text(READER_A, fontSize = 22.sp, color = if (look.size < ReaderLook.MAX_SIZE) c.label else c.tertiaryLabel)
                }
            }
            // Page colour: light, sepia, dark (tap the chosen one again to follow the app).
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
                ReaderLook.THEMES.forEachIndexed { i, (bg, _, _) ->
                    val on = look.theme == i
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(Color(android.graphics.Color.parseColor(bg)))
                            .border(if (on) 3.dp else 1.dp, if (on) c.accent else c.separator, CircleShape)
                            .clickable { st.updateReaderLook(look.copy(theme = if (on) -1 else i)) },
                    )
                }
            }
            Text("Line Width", style = AppTheme.type.caption, color = c.secondaryLabel, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
            Spacer(Modifier.height(6.dp))
            SegmentedControl(listOf("Narrow", "Medium", "Wide"), look.width) { st.updateReaderLook(look.copy(width = it)) }
            Text("Line Spacing", style = AppTheme.type.caption, color = c.secondaryLabel, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            Spacer(Modifier.height(6.dp))
            SegmentedControl(listOf("Tight", "Normal", "Loose"), look.spacing) { st.updateReaderLook(look.copy(spacing = it)) }
            Spacer(Modifier.height(14.dp))
            ListenRow(tab)
        }
    }
}

/**
 * Reading aloud: on the left Listen, then Pause / Resume and Stop while it reads; on the right the speed. The same
 * state as the menu's "Listen to Page" and the toolbar button.
 */
@Composable
internal fun ListenRow(tab: BrowserTab) {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    val speaker = com.example.liquidsurf.web.PageSpeaker
    val state = speaker.state
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.height(44.dp).clip(CircleShape).background(c.accent)
                .bounceClick(pressedScale = 0.94f) {
                    when (state) {
                        com.example.liquidsurf.web.SpeechState.IDLE -> speaker.start(tab, tab.webView.context, Languages.effective(st.appLanguage))
                        com.example.liquidsurf.web.SpeechState.PLAYING -> speaker.pause()
                        com.example.liquidsurf.web.SpeechState.PAUSED -> speaker.resume()
                    }
                }.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                when (state) {
                    com.example.liquidsurf.web.SpeechState.PLAYING -> Icons.Rounded.Pause
                    com.example.liquidsurf.web.SpeechState.PAUSED -> Icons.Rounded.PlayArrow
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                }, null, tint = Color.White, modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(when (state) { com.example.liquidsurf.web.SpeechState.PLAYING -> "Pause"; com.example.liquidsurf.web.SpeechState.PAUSED -> "Resume"; else -> "Listen" },
                style = AppTheme.type.headline, color = Color.White)
        }
        androidx.compose.animation.AnimatedVisibility(state != com.example.liquidsurf.web.SpeechState.IDLE) {
            Box(
                Modifier.padding(start = 8.dp).size(44.dp).clip(CircleShape).background(if (c.isDark) Color.White.copy(0.12f) else Color.Black.copy(0.07f))
                    .bounceClick(pressedScale = 0.9f) { speaker.stop() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Stop, "Stop", tint = c.label, modifier = Modifier.size(22.dp)) }
        }
        Spacer(Modifier.weight(1f))
        // Speed: a stepper through 0.75× … 2×.
        Row(
            Modifier.height(40.dp).clip(CircleShape).background(if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.05f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val r = speaker.rate
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = r > speaker.SPEEDS.first()) { speaker.changeRate(speaker.stepRate(-1)) }, contentAlignment = Alignment.Center) {
                androidx.compose.material3.Text(MINUS, style = AppTheme.type.headline, color = if (r > speaker.SPEEDS.first()) c.label else c.tertiaryLabel)
            }
            androidx.compose.material3.Text(com.example.liquidsurf.web.MediaControls.label(r), style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold),
                color = c.label, modifier = Modifier.width(48.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = r < speaker.SPEEDS.last()) { speaker.changeRate(speaker.stepRate(1)) }, contentAlignment = Alignment.Center) {
                androidx.compose.material3.Text(PLUS, style = AppTheme.type.headline, color = if (r < speaker.SPEEDS.last()) c.label else c.tertiaryLabel)
            }
        }
    }
}

private const val MINUS = "−"
private const val PLUS = "+"

/** The letters of the Aa button and the size steppers (symbols, not words). */
private const val READER_AA = "Aa"
private const val READER_A = "A"
