package com.example.liquidsurf.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.chromeGlass

/*
 * The one way pop-up cards look and move, the same as the toolbar's ••• and hold menus: the liquid glass of the bar
 * (sheen, rim, refraction), growing from where it came from with a springy settle, and fading away on dismiss
 * behind a light scrim that closes it on a tap outside.
 */

/** The scrim and the fade in and out; [content] is drawn while it shows and while it fades away. */
@Composable
internal fun PopScrim(visible: Boolean, onDismiss: () -> Unit, scrim: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    androidx.activity.compose.BackHandler(enabled = visible) { onDismiss() }
    AnimatedVisibility(visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(130))) {
        val c = AppTheme.colors
        Box(
            Modifier.fillMaxSize()
                .then(if (scrim) Modifier.background(if (c.isDark) Color.Black.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.05f)) else Modifier)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            content = content,
        )
    }
}

/** A card of the pop: the bar's glass, growing out of [origin] (0..1 of the card) with the menus' spring. */
internal fun Modifier.popCard(backdrop: GlassBackdrop, corner: Dp, origin: TransformOrigin, /** What the glass lies on, where nothing behind it is recorded (over Settings). */ flat: Color? = null): Modifier = composed {
    val c = AppTheme.colors
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.74f, stiffness = 500f), label = "popCard")
    this
        .graphicsLayer {
            alpha = appear
            val s = popScale(appear)
            scaleX = s; scaleY = s
            transformOrigin = origin
        }
        .clip(RoundedCornerShape(corner))
        .liquidGlass(backdrop, chromeGlass(c.isDark).copy(blur = 16.dp), corner = corner, flat = flat?.let { f -> { f } })
        // A tap on the card stays on the card (the scrim around it closes).
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
}

/** The menus' grow: 85% to full size as it appears. */
fun popScale(appear: Float): Float = 0.85f + 0.15f * appear

