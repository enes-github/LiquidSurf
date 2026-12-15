package com.example.liquidsurf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidsurf.ui.theme.AppTheme

/** One line of an [ActionSheet]. [translate] is off for page titles and addresses. */
class SheetAction(val label: String, val icon: ImageVector, val danger: Boolean = false, val translate: Boolean = true, val run: () -> Unit)

/** A card that rises from the bottom with a list of things to do. Used by the touch-and-hold menus. */
@Composable
fun ActionSheet(title: String?, actions: List<SheetAction>, top: androidx.compose.ui.unit.Dp? = null, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    BackHandler(onBack = onDismiss)
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 420f)) }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (c.isDark) 0.4f else 0.22f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        // Held from a bar at the top: the sheet comes down from under that bar instead of up from the bottom.
        contentAlignment = if (top != null) Alignment.TopCenter else Alignment.BottomCenter,
    ) {
        Column(
            (if (top != null) Modifier.padding(top = top) else Modifier.navigationBarsPadding()).padding(horizontal = 12.dp, vertical = 14.dp).fillMaxWidth()
                .graphicsLayer { translationY = (1f - rise.value) * (if (top != null) -120f else 120f); alpha = rise.value.coerceIn(0f, 1f) }
                .clip(RoundedCornerShape(24.dp)).background(c.elevated)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
        ) {
            if (!title.isNullOrBlank()) {
                androidx.compose.material3.Text(title, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp))
                HorizontalDivider(thickness = 0.5.dp, color = c.separator.copy(alpha = 0.5f))
            }
            actions.forEach { action ->
                val tint = if (action.danger) Color(0xFFFF453A) else c.label
                Row(
                    Modifier.fillMaxWidth().clickable { onDismiss(); action.run() }.padding(horizontal = 18.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val line = Modifier.weight(1f)
                    if (action.translate) Text(action.label, style = AppTheme.type.callout, color = tint, modifier = line)
                    else androidx.compose.material3.Text(action.label, style = AppTheme.type.callout, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = line)
                    Spacer(Modifier.width(12.dp))
                    Icon(action.icon, null, tint = tint, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
internal fun SheetField(hint: String, value: String, onChange: (String) -> Unit) {
    val c = AppTheme.colors
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = AppTheme.type.callout.copy(color = c.label), cursorBrush = SolidColor(c.accent),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.05f)).padding(12.dp),
        decorationBox = { inner -> Box { if (value.isEmpty()) Text(hint, style = AppTheme.type.callout, color = c.tertiaryLabel); inner() } },
    )
}

/** A dialog asking for one name. */
@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.elevated,
        title = { Text(title, style = AppTheme.type.headline, color = c.label) },
        text = { SheetField("Name", name) { name = it } },
        confirmButton = {
            Text(confirm, style = AppTheme.type.headline, color = c.accent,
                modifier = Modifier.clickable { if (name.isNotBlank()) { onDone(name.trim()); onDismiss() } }.padding(8.dp))
        },
        dismissButton = { Text("Cancel", style = AppTheme.type.headline, color = c.secondaryLabel, modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp)) },
    )
}

/** A row of choices where one is picked, such as a bookmark's folder. */
@Composable
fun PickRow(options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().edgeFadeScroll(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(Modifier.clip(CircleShape).background(if (on) c.accent else if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.05f))
                .clickable { onPick(value) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                androidx.compose.material3.Text(label, style = AppTheme.type.footnote, color = if (on) Color.White else c.label, maxLines = 1)
            }
        }
    }
}

/**
 * A short translated name in a fixed space. Two words may take two lines; a long single word gets a
 * little smaller. Either way it is never cut off or broken in the middle.
 */
@Composable
fun FitText(text: String, style: androidx.compose.ui.text.TextStyle, color: Color, modifier: Modifier = Modifier, singleLine: Boolean = false) {
    val words = I18n.tr(text, LocalLang.current)
    val look = style.copy(color = color, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    if (singleLine) {
        // Labels side by side stay on one line where they can, so one wrapping label doesn't make the row uneven:
        // measured, and made smaller (to 10sp) until they fit. Where even that is too wide (large text, or "Nueva
        // pestaña" in a narrow menu) a label of several words goes on two lines, sized so its longest word fits;
        // nothing is drawn past its box. (Auto-size never shrank them inside the menu's row.)
        androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val room = constraints.maxWidth
            val fit = androidx.compose.runtime.remember(words, room, look) {
                fun width(t: String, sp: Float) = measurer.measure(t, look.copy(fontSize = sp.sp), maxLines = 1, softWrap = false).size.width
                var sp = look.fontSize.value
                while (sp > 10f && width(words, sp) > room) sp -= 0.5f
                if (width(words, sp) <= room || ' ' !in words.trim()) {
                    while (sp > 8f && width(words, sp) > room) sp -= 0.5f
                    sp to 1
                } else {
                    val longest = words.trim().split(' ').filter { it.isNotEmpty() }
                    var two = look.fontSize.value
                    while (two > 8f && longest.any { width(it, two) > room }) two -= 0.5f
                    two to 2
                }
            }
            androidx.compose.foundation.text.BasicText(
                words, Modifier.fillMaxWidth(), style = look.copy(fontSize = fit.first.sp, lineHeight = (fit.first * 1.2f).sp),
                maxLines = fit.second, softWrap = fit.second > 1,
            )
        }
        return
    }
    val lines = if (' ' in words.trim()) 2 else 1
    androidx.compose.foundation.text.BasicText(
        words,
        modifier = modifier,
        style = look,
        maxLines = lines,
        softWrap = lines > 1,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
    )
}
