package com.example.liquidsurf.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.FaviconCache
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.softEdge
import com.example.liquidsurf.ui.theme.softFill
import com.example.liquidsurf.web.displayHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A site glyph: the cached favicon if we've seen the page, otherwise a colored monogram
 * tile derived deterministically from the host — always offline, never a network call.
 */
@Composable
fun SiteIcon(url: String, modifier: Modifier = Modifier, corner: Dp = 10.dp, fetch: Boolean = false, iconPadding: Dp = 6.dp, soft: Boolean = false) {
    val context = LocalContext.current
    val host = displayHost(url)
    val icon by produceState<Bitmap?>(initialValue = null, url) {
        value = withContext(Dispatchers.IO) { FaviconCache.load(context, url) }
        // Cached tab favicons are tiny; for tiles, fetch the site's sharper icon once.
        if (fetch && (value?.width ?: 0) < 96) FaviconCache.ensure(context, url, minWidth = 96)?.let { value = it }
    }
    val letter = host.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
    val tint = monogramColor(host)
    // Light logos sit on a dark tile, dark logos on a light one — never white-on-white (or black-on-black).
    val lightIcon = remember(icon) { icon?.let { b -> lightCache.getOrPut(b) { isLightIcon(b) } } ?: false }
    val tile = if (icon == null) tint else if (lightIcon) Color(0xFF2C2C2E) else Color.White
    if (soft) {
        // A round button like the + beside the tabs, with the logo sitting inside it.
        val dark = AppTheme.colors.isDark
        // A black logo with see-through parts would vanish on dark grey, so it gets a white button.
        val inky = remember(icon) { icon?.let { isInkOnClear(it) } ?: false }
        Box(
            modifier.clip(CircleShape)
                .background(if (inky) Color.White else (LocalStartTint.current?.fill ?: softFill(dark)))
                .border(0.75.dp, (LocalStartTint.current?.edge ?: softEdge(dark)), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = icon
            if (bmp != null) {
                Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(0.52f).clip(RoundedCornerShape(7.dp)), filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
            } else {
                Text(letter, style = AppTheme.type.title2.copy(fontWeight = FontWeight.ExtraBold), color = tint)
            }
        }
        return
    }

    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(tile)
            .border(0.5.dp, if (lightIcon) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f), RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = icon
        if (bmp != null) {
            // A big icon fills the tile; a small one is drawn at a modest size instead of being blown up blurry.
            val small = bmp.width < 72
            Image(
                bmp.asImageBitmap(),
                null,
                (if (small) Modifier.fillMaxSize(0.52f) else Modifier.fillMaxSize().padding(iconPadding)),
                filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
            )
        } else {
            Text(
                letter,
                style = AppTheme.type.headline.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = Modifier.graphicsLayer { },
            )
        }
    }
}

private val lightCache = java.util.Collections.synchronizedMap(java.util.WeakHashMap<Bitmap, Boolean>())

/** A dark mark on a transparent ground. */
private fun isInkOnClear(bmp: Bitmap): Boolean = runCatching {
    val s = Bitmap.createScaledBitmap(bmp, 16, 16, true)
    var seen = 0f
    var light = 0f
    var clear = 0
    for (x in 0 until 16) for (y in 0 until 16) {
        val p = s.getPixel(x, y)
        val a = (p ushr 24) / 255f
        if (a < 0.2f) clear++
        seen += a
        light += a * (0.299f * (p shr 16 and 255) + 0.587f * (p shr 8 and 255) + 0.114f * (p and 255)) / 255f
    }
    clear > 24 && seen > 0f && light / seen < 0.3f
}.getOrDefault(false)

/** Is the icon's visible part mostly light? (alpha-weighted average luminance) */
private fun isLightIcon(bmp: Bitmap): Boolean = runCatching {
    val small = Bitmap.createScaledBitmap(bmp, 12, 12, true)
    var sum = 0.0
    var weight = 0.0
    for (y in 0 until 12) for (x in 0 until 12) {
        val p = small.getPixel(x, y)
        val a = (p ushr 24) / 255.0
        val l = (0.299 * ((p shr 16) and 0xFF) + 0.587 * ((p shr 8) and 0xFF) + 0.114 * (p and 0xFF)) / 255.0
        sum += l * a; weight += a
    }
    weight > 0.5 && sum / weight > 0.72
}.getOrDefault(false)

/** A stable, pleasant tile color from a host string. */
private fun monogramColor(host: String): Color {
    if (host.isEmpty()) return Color(0xFF8E8E93)
    val palette = listOf(
        0xFF0A84FF, 0xFFBF5AF2, 0xFFFF375F, 0xFFFF9F0A,
        0xFF30D158, 0xFF40C8E0, 0xFFFF9500, 0xFF5E5CE6,
    )
    var h = 0
    for (ch in host) h = h * 31 + ch.code
    return Color(palette[(h and 0x7fffffff) % palette.size])
}
