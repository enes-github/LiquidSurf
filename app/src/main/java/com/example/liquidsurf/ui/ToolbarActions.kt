package com.example.liquidsurf.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.BarAction
import com.example.liquidsurf.data.QuickAction

/** The icon of a toolbar button ([bookmarked]: the page is a bookmark, so the filled one). */
fun barIcon(a: BarAction, bookmarked: Boolean = false): ImageVector = when (a) {
    BarAction.BACK -> Icons.Rounded.ArrowBackIosNew
    BarAction.FORWARD -> Icons.AutoMirrored.Rounded.ArrowForwardIos
    BarAction.HOME -> Icons.Outlined.Home
    BarAction.NEW_TAB -> Icons.Rounded.Add
    BarAction.BOOKMARK -> if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder
    BarAction.SHARE -> Icons.Rounded.IosShare
    BarAction.READER -> Icons.AutoMirrored.Outlined.ChromeReaderMode
    BarAction.FIND -> Icons.Rounded.FindInPage
    BarAction.TRANSLATE -> Icons.Rounded.Translate
    BarAction.DESKTOP -> Icons.Outlined.DesktopWindows
    BarAction.DOWNLOADS -> Icons.Rounded.Download
    BarAction.HISTORY -> Icons.Rounded.History
    BarAction.PRIVATE -> Icons.Outlined.VisibilityOff
    BarAction.READ_ALOUD -> Icons.AutoMirrored.Outlined.VolumeUp
    BarAction.SITE_PANEL -> Icons.Outlined.Tune
}

fun quickIcon(a: QuickAction, favorite: Boolean = false): ImageVector = when (a) {
    QuickAction.NEW_TAB -> Icons.Rounded.Add
    QuickAction.PRIVATE -> Icons.Outlined.VisibilityOff
    QuickAction.FAVORITE -> if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder
    QuickAction.SHARE -> Icons.Rounded.IosShare
    QuickAction.BOOKMARKS -> Icons.Outlined.Bookmarks
    QuickAction.DOWNLOADS -> Icons.Rounded.Download
    QuickAction.FIND -> Icons.Rounded.FindInPage
    QuickAction.READER -> Icons.AutoMirrored.Outlined.ChromeReaderMode
    QuickAction.TRANSLATE -> Icons.Rounded.Translate
    QuickAction.DESKTOP -> Icons.Outlined.DesktopWindows
    QuickAction.HISTORY -> Icons.Rounded.History
    QuickAction.READ_ALOUD -> Icons.AutoMirrored.Outlined.VolumeUp
}

/** Whether a toolbar button can do anything on this page ([hasPage]: not the Start Page). */
fun barEnabled(a: BarAction, hasPage: Boolean, canGoBack: Boolean, canGoForward: Boolean): Boolean = when (a) {
    BarAction.BACK -> canGoBack
    BarAction.FORWARD -> canGoForward
    BarAction.HOME, BarAction.BOOKMARK, BarAction.SHARE, BarAction.READER, BarAction.FIND, BarAction.TRANSLATE,
    BarAction.DESKTOP, BarAction.READ_ALOUD, BarAction.SITE_PANEL -> hasPage
    BarAction.NEW_TAB, BarAction.DOWNLOADS, BarAction.HISTORY, BarAction.PRIVATE -> true
}

/** The share of an icon's 24-unit box its drawing actually covers (the larger of width and height), from its paths. */
internal fun iconExtent(v: ImageVector): Float {
    var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
    fun walk(g: androidx.compose.ui.graphics.vector.VectorGroup) {
        for (n in g) when (n) {
            is androidx.compose.ui.graphics.vector.VectorGroup -> walk(n)
            is androidx.compose.ui.graphics.vector.VectorPath -> {
                val b = androidx.compose.ui.graphics.vector.PathParser().addPathNodes(n.pathData).toPath().getBounds()
                if (!b.isEmpty) { minX = minOf(minX, b.left); minY = minOf(minY, b.top); maxX = maxOf(maxX, b.right); maxY = maxOf(maxY, b.bottom) }
            }
        }
    }
    runCatching { walk(v.root) }
    if (maxX < minX) return 1f
    return (maxOf(maxX - minX, maxY - minY) / maxOf(v.viewportWidth, v.viewportHeight)).coerceIn(0.1f, 1f)
}

/**
 * How much to scale an icon so its drawing covers [target] of the box whatever its built-in padding: a thin chevron
 * and a wide plus sign end up the same optical size. Kept within a sensible range.
 */
internal fun opticalScale(extent: Float, target: Float = 0.78f): Float = (target / extent.coerceAtLeast(0.1f)).coerceIn(0.75f, 1.35f)

private val extents = java.util.concurrent.ConcurrentHashMap<ImageVector, Float>()

/** A toolbar icon at the one optical size every toolbar button shares (default Back, Forward, Share, Menu included). */
@androidx.compose.runtime.Composable
fun BarIcon(icon: ImageVector, description: String?, tint: androidx.compose.ui.graphics.Color, size: androidx.compose.ui.unit.Dp = 23.dp) {
    val k = opticalScale(extents.getOrPut(icon) { iconExtent(icon) })
    Icon(icon, description, tint = tint, modifier = androidx.compose.ui.Modifier.size(size).graphicsLayer { scaleX = k; scaleY = k })
}
