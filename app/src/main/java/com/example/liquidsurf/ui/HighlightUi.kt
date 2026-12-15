package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.Highlight
import com.example.liquidsurf.data.Highlights
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.menuGlass
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.HighlightJs

/**
 * Where the highlight pop goes for a selection: under it, or above it when there is no room below; centred on it and
 * kept on screen. All in screen pixels; [scale] turns page pixels into screen pixels, [pageTop] is where the page starts.
 */
fun popPlace(s: HighlightJs.Selection, scale: Float, pageTop: Float, screenW: Float, limitY: Float, popW: Float, popH: Float, gap: Float): Pair<Float, Float> {
    val top = pageTop + s.top * scale
    val bottom = pageTop + (s.top + s.height) * scale
    val y = if (bottom + gap + popH <= limitY) bottom + gap else (top - gap - popH).coerceAtLeast(pageTop + gap)
    val cx = (s.left + s.width / 2f) * scale
    val x = (cx - popW / 2f).coerceIn(gap, (screenW - popW - gap).coerceAtLeast(gap))
    return x to y
}

/** The colours and Note, by selected text; or, for a highlight that was tapped, colours, its note and Delete. */
@Composable
internal fun HighlightPop(
    backdrop: GlassBackdrop, x: Float, y: Float, chosen: Int?, editing: Boolean,
    onColor: (Int) -> Unit, onNote: () -> Unit, onDelete: (() -> Unit)?, onSize: (Float, Float) -> Unit,
) {
    val c = AppTheme.colors
    Row(
        Modifier.offset { IntOffset(x.toInt(), y.toInt()) }.onSizeChanged { onSize(it.width.toFloat(), it.height.toFloat()) }
            .clip(CircleShape).liquidGlass(backdrop, menuGlass(c.isDark)).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Highlights.COLORS.forEachIndexed { i, col ->
            Box(
                Modifier.padding(horizontal = 4.dp).size(28.dp).clip(CircleShape).background(Color(col))
                    .border(if (chosen == i) 3.dp else 0.dp, if (chosen == i) c.accent else Color.Transparent, CircleShape)
                    .bounceClick(pressedScale = 0.85f) { onColor(i) },
            )
        }
        Spacer(Modifier.width(6.dp))
        Row(Modifier.clip(CircleShape).clickable(onClick = onNote).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Edit, null, tint = c.label, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Note", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = c.label)
        }
        if (editing && onDelete != null) {
            Box(Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Delete, "Delete Highlight", tint = Color(0xFFFF453A), modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Writing a highlight's note. */
@Composable
internal fun NoteDialog(backdrop: GlassBackdrop, quote: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val c = AppTheme.colors
    var text by remember { mutableStateOf(initial) }
    DialogScrim(onDismiss) {
        Column(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .liquidGlass(backdrop, menuGlass(c.isDark), corner = 28.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp),
        ) {
            Text("Note", style = AppTheme.type.headline, color = c.label)
            androidx.compose.material3.Text("“" + quote.take(160) + "”", style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 3,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
            Box(
                Modifier.fillMaxWidth().heightIn(min = 96.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (c.isDark) Color.White.copy(0.07f) else Color.Black.copy(0.05f)).padding(12.dp),
            ) {
                BasicTextField(text, { text = it.take(Highlights.MAX_NOTE) }, Modifier.fillMaxWidth(),
                    textStyle = AppTheme.type.callout.copy(color = c.label), cursorBrush = SolidColor(c.accent))
                if (text.isEmpty()) Text("Write a note…", style = AppTheme.type.callout, color = c.tertiaryLabel)
            }
            Spacer(Modifier.height(14.dp))
            Row {
                Box(Modifier.weight(1f).height(46.dp).clip(CircleShape).background(if (c.isDark) Color.White.copy(0.1f) else Color.Black.copy(0.07f)).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center) { Text("Cancel", style = AppTheme.type.headline, color = c.label) }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f).height(46.dp).clip(CircleShape).background(c.accent).clickable { onSave(text.trim()) },
                    contentAlignment = Alignment.Center) { Text("Save", style = AppTheme.type.headline, color = Color.White) }
            }
        }
    }
}

/** A new highlight from what the page reported as selected. */
internal fun newHighlight(tab: BrowserTab, s: HighlightJs.Selection, color: Int, note: String = ""): Highlight =
    Highlight(java.util.UUID.randomUUID().toString().replace("-", "").take(24), tab.url, s.text, s.prefix, s.suffix, color, note, System.currentTimeMillis())
