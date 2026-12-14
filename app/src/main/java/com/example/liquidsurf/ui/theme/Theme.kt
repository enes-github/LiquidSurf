@file:OptIn(ExperimentalTextApi::class)

package com.example.liquidsurf.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidsurf.R
import com.example.liquidsurf.ui.glass.GlassStyle

// ----------------------------------------------------------------- colors

/** Safari's accent is iOS system blue. */
val SafariBlue = Color(0xFF0A84FF)

val AccentPalette = listOf(
    "Blue" to SafariBlue,
    "Purple" to Color(0xFFBF5AF2),
    "Pink" to Color(0xFFFF375F),
    "Red" to Color(0xFFFA2D48),
    "Orange" to Color(0xFFFF9F0A),
    "Green" to Color(0xFF30D158),
    "Teal" to Color(0xFF40C8E0),
)

/** Whether Liquid Glass bends light at its edges (Settings -> Glass Refraction). */
val LocalGlassRefraction = compositionLocalOf { true }

/** iOS system colors (semantic), so light and dark both read correctly. */
@Immutable
data class AppColors(
    val background: Color,
    val elevated: Color,
    val fill: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val separator: Color,
    val chrome: Color,
    val accent: Color,
    val isDark: Boolean,
)

private val DarkColors = AppColors(
    background = Color(0xFF000000),
    elevated = Color(0xFF1C1C1E),
    fill = Color(0x3D767680),
    label = Color(0xEBFFFFFF),
    secondaryLabel = Color(0x99EBEBF5),
    tertiaryLabel = Color(0x4DEBEBF5),
    separator = Color(0x99545458),
    chrome = Color(0xB3161618),
    accent = SafariBlue,
    isDark = true,
)

private val LightColors = AppColors(
    background = Color(0xFFFFFFFF),
    elevated = Color(0xFFF2F2F7),
    fill = Color(0x1F767680),
    label = Color(0xE6000000),
    secondaryLabel = Color(0x993C3C43),
    tertiaryLabel = Color(0x4D3C3C43),
    separator = Color(0x4A3C3C43),
    chrome = Color(0xBFF9F9F9),
    accent = SafariBlue,
    isDark = false,
)

private val LocalAppColors = staticCompositionLocalOf { DarkColors }

/** The palette part way between light (0) and dark (1). Exactly the light or dark palette at the ends. */
internal fun themeColors(dark: Float): AppColors {
    if (dark <= 0f) return LightColors
    if (dark >= 1f) return DarkColors
    fun m(a: Color, b: Color) = androidx.compose.ui.graphics.lerp(a, b, dark)
    val l = LightColors; val d = DarkColors
    return AppColors(
        background = m(l.background, d.background), elevated = m(l.elevated, d.elevated), fill = m(l.fill, d.fill),
        label = m(l.label, d.label), secondaryLabel = m(l.secondaryLabel, d.secondaryLabel), tertiaryLabel = m(l.tertiaryLabel, d.tertiaryLabel),
        separator = m(l.separator, d.separator), chrome = m(l.chrome, d.chrome), accent = l.accent, isDark = dark >= 0.5f,
    )
}

// ------------------------------------------------------------- typography

// Inter (variable) - the closest freely-licensed match for SF Pro. The opsz axis
// gives tighter "Display" letterforms at large-title sizes, like SF Pro Display.
private fun inter(weight: Int, opticalSize: Float) = Font(
    resId = R.font.inter,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.Setting("opsz", opticalSize),
    ),
)

val InterText = FontFamily(inter(400, 14f), inter(500, 14f), inter(600, 14f), inter(700, 14f))
val InterDisplay = FontFamily(inter(600, 32f), inter(700, 32f), inter(800, 32f))

/** The iOS Dynamic Type scale (default size), tracking tuned for Inter. */
object AppType {
    val largeTitle = TextStyle(fontFamily = InterDisplay, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 41.sp, letterSpacing = (-0.8).sp)
    val title1 = TextStyle(fontFamily = InterDisplay, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp)
    val title2 = TextStyle(fontFamily = InterDisplay, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.45).sp)
    val title3 = TextStyle(fontFamily = InterText, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 25.sp, letterSpacing = (-0.45).sp)
    val headline = TextStyle(fontFamily = InterText, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.4).sp)
    val body = TextStyle(fontFamily = InterText, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.4).sp)
    val callout = TextStyle(fontFamily = InterText, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-0.3).sp)
    val subhead = TextStyle(fontFamily = InterText, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.25).sp)
    val footnote = TextStyle(fontFamily = InterText, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = (-0.1).sp)
    val caption = TextStyle(fontFamily = InterText, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp)
    val caption2 = TextStyle(fontFamily = InterText, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.1.sp)
}

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable
        get() = LocalAppColors.current
    val type = AppType
}

@Composable
fun LiquidSurfTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: Color = SafariBlue,
    glassRefraction: Boolean = true,
    content: @Composable () -> Unit,
) {
    // Switching between light and dark crossfades every colour over 300 ms (instant with animations off).
    val dark by androidx.compose.animation.core.animateFloatAsState(if (darkTheme) 1f else 0f, com.example.liquidsurf.ui.Motion.theme(), label = "theme")
    // A new accent colour blends in over the same time.
    val shownAccent by androidx.compose.animation.animateColorAsState(accent, com.example.liquidsurf.ui.Motion.theme(), label = "accent")
    val c = themeColors(dark).copy(accent = shownAccent)
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = c.accent, background = c.background, surface = c.background,
            onBackground = c.label, onSurface = c.label, surfaceVariant = c.elevated,
            onSurfaceVariant = c.secondaryLabel, outline = c.separator,
        )
    } else {
        lightColorScheme(
            primary = c.accent, background = c.background, surface = c.background,
            onBackground = c.label, onSurface = c.label, surfaceVariant = c.elevated,
            onSurfaceVariant = c.secondaryLabel, outline = c.separator,
        )
    }
    val base = Typography()
    val typography = Typography(
        bodyLarge = base.bodyLarge.copy(fontFamily = InterText),
        bodyMedium = base.bodyMedium.copy(fontFamily = InterText),
        bodySmall = base.bodySmall.copy(fontFamily = InterText),
        labelLarge = base.labelLarge.copy(fontFamily = InterText),
        labelMedium = base.labelMedium.copy(fontFamily = InterText),
        titleMedium = base.titleMedium.copy(fontFamily = InterText),
    )
    CompositionLocalProvider(LocalAppColors provides c, LocalGlassRefraction provides glassRefraction) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}

/** Settings → Glass Clarity, applied to the floating chrome's glass. */
object GlassTuning {
    private val state = androidx.compose.runtime.mutableIntStateOf(1)
    var level: Int
        get() = state.intValue
        set(v) { state.intValue = v }
}

/** Clear: more see-through and crisp; Balanced: the default; Frosted: denser and blurrier, easiest to read. */
private fun GlassStyle.tuned(): GlassStyle = when (GlassTuning.level) {
    0 -> copy(tint = tint.copy(alpha = tint.alpha * 0.6f), blur = 3.dp)
    2 -> copy(tint = tint.copy(alpha = (tint.alpha * 1.25f).coerceAtMost(0.96f)), blur = 22.dp, refraction = refraction * 0.6f)
    else -> this
}

/**
 * The same glass without its shine, for the Start Page and the search screen: no top gloss, no bright
 * rim and no lens highlight, so over a plain wallpaper it reads as soft frosted material.
 */
fun GlassStyle.quiet() = copy(sheen = 0f, rim = 0f, chroma = 0f, refraction = 0.dp)

/** Flat fills of the Start Page: pill-shaped things, and the grouped lists. */
fun softFill(dark: Boolean) = if (dark) Color(0xC738383F) else Color(0xD1FFFFFF)
fun softEdge(dark: Boolean) = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
fun groupFill(dark: Boolean) = if (dark) Color(0xFF1C1C1E) else Color.White

/** Liquid Glass material for floating chrome (tab bar, address bar, buttons). */
fun chromeGlass(dark: Boolean) = chromeGlassBase(dark).tuned()

private fun chromeGlassBase(dark: Boolean) = if (dark) {
    // iOS dark glass is a lifted, luminous grey — translucent, not a dark slab. Keep the
    // tint light and let more of the (brighter) blurred page show through, with a crisper
    // sheen and rim so it still reads as glass over dark pages.
    GlassStyle(
        tint = Color(0xBF38383F), blur = 9.dp, refraction = 34.dp, band = 30.dp, chroma = 0.16f,
        sheen = 0.16f, rim = 0.62f, edge = Color.White.copy(alpha = 0.13f),
    )
} else {
    GlassStyle(
        tint = Color(0xBFFBFBFD), blur = 7.dp, refraction = 34.dp, band = 30.dp, chroma = 0.16f,
        sheen = 0.25f, rim = 1f, edge = Color.Black.copy(alpha = 0.10f),
    )
}

/** Frosted material for context menus and sheets: heavy blur, light lens, soft rim. */
fun menuGlass(dark: Boolean) = if (dark) {
    GlassStyle(
        tint = Color(0xCC222226), blur = 34.dp, refraction = 10.dp, band = 18.dp, chroma = 0.06f,
        sheen = 0.04f, rim = 0.32f, edge = Color.White.copy(alpha = 0.06f),
    )
} else {
    GlassStyle(
        tint = Color(0xC7F6F6F8), blur = 34.dp, refraction = 10.dp, band = 18.dp, chroma = 0.06f,
        sheen = 0.2f, rim = 0.9f, edge = Color.Black.copy(alpha = 0.06f),
    )
}

/** Glass for small buttons that float over page content. */
fun buttonGlass(dark: Boolean) = buttonGlassBase(dark).tuned()

private fun buttonGlassBase(dark: Boolean) = if (dark) {
    GlassStyle(
        tint = Color(0x90262629), blur = 7.dp, refraction = 26.dp, band = 22.dp, chroma = 0.14f,
        sheen = 0.05f, rim = 0.45f, edge = Color.White.copy(alpha = 0.05f),
    )
} else {
    GlassStyle(
        tint = Color(0xB0FFFFFF), blur = 7.dp, refraction = 26.dp, band = 22.dp, chroma = 0.14f,
        sheen = 0.25f, rim = 1f, edge = Color.Black.copy(alpha = 0.08f),
    )
}
