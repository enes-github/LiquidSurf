package com.example.liquidsurf.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import com.example.liquidsurf.web.displayHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A site glyph: the cached favicon if we've seen the page, otherwise a colored monogram
 * tile derived deterministically from the host — always offline, never a network call.
 */
@Composable
fun SiteIcon(url: String, modifier: Modifier = Modifier, corner: Dp = 10.dp, fetch: Boolean = false, iconPadding: Dp = 6.dp) {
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
