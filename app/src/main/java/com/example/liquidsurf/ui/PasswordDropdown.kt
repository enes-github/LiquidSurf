package com.example.liquidsurf.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Password
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.SavedLogin
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.menuGlass
import com.example.liquidsurf.ui.theme.quiet
import com.example.liquidsurf.web.FieldRect

// ---- Where the list goes (plain functions, tested on their own).

/**
 * The field's box in window pixels: the page reported it in visible-viewport CSS pixels ([FieldRect.d] pixels each;
 * [fallbackDensity] if the page gave no usable ratio), and the WebView's top-left is at ([webLeft], [webTop]).
 */
internal fun fieldInWindow(r: FieldRect, webLeft: Float, webTop: Float, fallbackDensity: Float): Rect {
    val k = if (r.d > 0f && r.d.isFinite()) r.d else fallbackDensity
    return Rect(webLeft + r.x * k, webTop + r.y * k, webLeft + (r.x + r.w) * k, webTop + (r.y + r.h) * k)
}

/** Where the list is drawn, in the overlay's pixels, and whether it opens above the field. */
internal data class DropdownPlace(val x: Float, val y: Float, val width: Float, val above: Boolean)

/**
 * Under the field when it fits above the keyboard ([bottomLimit]); otherwise above the field if that fits below
 * the status bar ([topLimit]); otherwise wherever there is more room, kept on screen. The width follows the field,
 * at least [minWidth], at most the screen less [margin] each side. Null when the field is off screen.
 */
internal fun placeDropdown(
    field: Rect, menuHeight: Float, screenWidth: Float, topLimit: Float, bottomLimit: Float,
    minWidth: Float, margin: Float, gap: Float,
): DropdownPlace? {
    if (field.bottom < topLimit || field.top > bottomLimit || field.right < 0f || field.left > screenWidth) return null
    val width = field.width.coerceAtLeast(minWidth).coerceAtMost((screenWidth - 2 * margin).coerceAtLeast(1f))
    val x = field.left.coerceIn(margin, (screenWidth - margin - width).coerceAtLeast(margin))
    val below = field.bottom + gap
    val aboveY = field.top - gap - menuHeight
    return when {
        below + menuHeight <= bottomLimit -> DropdownPlace(x, below, width, above = false)
        aboveY >= topLimit -> DropdownPlace(x, aboveY, width, above = true)
        bottomLimit - field.bottom >= field.top - topLimit -> DropdownPlace(x, below.coerceAtMost((bottomLimit - menuHeight).coerceAtLeast(topLimit)), width, above = false)
        else -> DropdownPlace(x, aboveY.coerceAtLeast(topLimit), width, above = true)
    }
}

/** What the list shows: the matching logins, and whether the "Suggest a strong password" and "Manage" rows are there. */
internal data class DropdownRows(val logins: List<SavedLogin>, val suggest: Boolean, val manage: Boolean)

/**
 * The logins that fit what is typed in the user-name field (case ignored): those starting with it first, then those
 * containing it, each in their usual order. Nothing typed: all of them. "Manage Passwords" comes on the password
 * field; "Suggest a Strong Password" only there and only on a form for a new account ([signUp]), never when signing in.
 * None fit: on the password field only those rows are left; on the user-name field the list goes away (null).
 */
internal fun dropdownRows(all: List<SavedLogin>, typed: String, onPasswordField: Boolean, signUp: Boolean = false): DropdownRows? {
    val t = typed.trim()
    val fit = if (t.isEmpty()) all
    else all.filter { it.username.contains(t, ignoreCase = true) }.sortedBy { if (it.username.startsWith(t, ignoreCase = true)) 0 else 1 }
    val suggest = onPasswordField && signUp
    return when {
        // On the user-name field the list stays small (only the logins), so it covers less of the form.
        fit.isNotEmpty() -> DropdownRows(fit, suggest, manage = onPasswordField)
        onPasswordField && all.isNotEmpty() -> DropdownRows(emptyList(), suggest, manage = true)
        else -> null
    }
}

/** A password as the list shows it: dots, never the text, and never its length. */
internal const val MASKED_PASSWORD = "••••••••"

private val RowHeight = 46.dp
private val SmallRowHeight = 36.dp

/**
 * Saved logins for the focused sign-in field, anchored under it (or above it near the keyboard), like other
 * browsers do. Each row is the site's icon, the user name and the password as dots; a tap fills the form.
 * The last rows suggest a strong password and open the Passwords page.
 */
@Composable
internal fun PasswordDropdown(
    logins: List<SavedLogin>?,
    field: FieldRect?,
    /** The WebView's top-left in window pixels. */
    webOrigin: () -> Offset,
    backdrop: GlassBackdrop,
    onPick: (SavedLogin) -> Unit,
    onSuggest: () -> Unit,
    onManage: () -> Unit,
    /** What is typed in the user-name field, and whether the password field has the focus. */
    typed: String = "",
    onPasswordField: Boolean = false,
    /** The form makes a new account: a strong password may be suggested. */
    signUp: Boolean = false,
    /** The list should close (the keyboard went away). */
    onDismiss: () -> Unit = {},
) {
    val c = AppTheme.colors
    val density = LocalDensity.current
    val rows = if (logins.isNullOrEmpty() || field == null) null else dropdownRows(logins, typed, onPasswordField, signUp)
    val visible = rows != null
    // While it fades out it keeps what it showed (and where), and takes no taps.
    val shownRows = latestNonNull(rows)
    val shownField = latestNonNull(field?.takeIf { visible })
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    // The keyboard closing (Back, or its own button) closes the list too: it would otherwise stay over the page.
    val dismiss = androidx.compose.runtime.rememberUpdatedState(onDismiss)
    val imeShown = imeBottom > 0.dp
    val wasShown = remember { booleanArrayOf(false) }
    androidx.compose.runtime.LaunchedEffect(imeShown) {
        if (wasShown[0] && !imeShown) dismiss.value()
        wasShown[0] = imeShown
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { overlayOrigin = it.positionInWindow() }) {
        val list = shownRows?.logins.orEmpty()
        val suggest = shownRows?.suggest == true
        val manage = shownRows?.manage == true
        val f = shownField
        val place = if (f == null || shownRows == null) null else with(density) {
            val origin = webOrigin()
            val box = fieldInWindow(f, origin.x, origin.y, density.density).translate(-overlayOrigin)
            val menuH = (RowHeight * list.size + SmallRowHeight * ((if (suggest) 1 else 0) + (if (manage) 1 else 0)) + 8.dp).toPx()
            placeDropdown(
                box, menuH, maxWidth.toPx(), topLimit = (statusTop + 8.dp).toPx(),
                bottomLimit = maxHeight.toPx() - imeBottom.toPx() - 8.dp.toPx(),
                minWidth = 220.dp.toPx(), margin = 12.dp.toPx(), gap = 4.dp.toPx(),
            )
        }
        AnimatedVisibility(
            visible = visible && place != null,
            enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 460f), initialScale = 0.92f,
                transformOrigin = TransformOrigin(0.5f, if (place?.above == true) 1f else 0f)),
            exit = fadeOut(tween(110)) + scaleOut(tween(130), targetScale = 0.96f),
            modifier = Modifier
                .offset { IntOffset((place?.x ?: 0f).toInt(), (place?.y ?: 0f).toInt()) }
                .width(with(density) { (place?.width ?: 0f).toDp() })
                .blockTouches(!visible),
        ) {
            // A small hint attached to the field: light glass, slim rows, the dots quiet beside the name.
            Column(
                Modifier.fillMaxWidth().testTag("passwordDropdown")
                    .clip(RoundedCornerShape(14.dp))
                    .liquidGlass(backdrop, menuGlass(c.isDark).quiet(), corner = 14.dp)
                    .padding(vertical = 4.dp),
            ) {
                list.forEach { login ->
                    Row(
                        Modifier.fillMaxWidth().height(RowHeight).clickable { onPick(login) }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SiteIcon(login.url.ifBlank { "https://${login.host}/" }, Modifier.size(24.dp), corner = 6.dp, iconPadding = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(login.username.ifBlank { login.host }, style = AppTheme.type.callout, color = c.label, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text(MASKED_PASSWORD, style = AppTheme.type.caption, color = c.secondaryLabel, maxLines = 1)
                    }
                }
                if (suggest) SmallRow(Icons.Rounded.Password, "Suggest a Strong Password", onSuggest)
                if (manage) SmallRow(Icons.Rounded.Key, "Manage Passwords", onManage)
            }
        }
    }
}

@Composable
private fun SmallRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().height(SmallRowHeight).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { Icon(icon, null, tint = c.secondaryLabel, modifier = Modifier.size(16.dp)) }
        Spacer(Modifier.width(10.dp))
        Text(label, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1)
    }
}
