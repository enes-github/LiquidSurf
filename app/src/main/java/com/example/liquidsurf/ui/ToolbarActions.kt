package com.example.liquidsurf.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.liquidsurf.data.BarAction
import com.example.liquidsurf.data.QuickAction

/** The icon of a toolbar button ([bookmarked]: the page is a bookmark, so the filled one). */
fun barIcon(a: BarAction, bookmarked: Boolean = false): ImageVector = when (a) {
    BarAction.BACK -> Icons.Rounded.ArrowBackIosNew
    BarAction.FORWARD -> Icons.AutoMirrored.Rounded.ArrowForwardIos
    BarAction.HOME -> Icons.Rounded.Home
    BarAction.NEW_TAB -> Icons.Rounded.Add
    BarAction.BOOKMARK -> if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder
    BarAction.SHARE -> Icons.Rounded.IosShare
    BarAction.READER -> Icons.AutoMirrored.Rounded.ChromeReaderMode
    BarAction.FIND -> Icons.Rounded.FindInPage
    BarAction.TRANSLATE -> Icons.Rounded.Translate
    BarAction.DESKTOP -> Icons.Rounded.DesktopWindows
    BarAction.DOWNLOADS -> Icons.Rounded.Download
    BarAction.HISTORY -> Icons.Rounded.History
    BarAction.PRIVATE -> Icons.Rounded.VisibilityOff
    BarAction.READ_ALOUD -> Icons.AutoMirrored.Rounded.VolumeUp
    BarAction.SITE_PANEL -> Icons.Rounded.Tune
}

fun quickIcon(a: QuickAction, favorite: Boolean = false): ImageVector = when (a) {
    QuickAction.NEW_TAB -> Icons.Rounded.Add
    QuickAction.PRIVATE -> Icons.Rounded.VisibilityOff
    QuickAction.FAVORITE -> if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder
    QuickAction.SHARE -> Icons.Rounded.IosShare
    QuickAction.BOOKMARKS -> Icons.Rounded.Bookmarks
    QuickAction.DOWNLOADS -> Icons.Rounded.Download
    QuickAction.FIND -> Icons.Rounded.FindInPage
    QuickAction.READER -> Icons.AutoMirrored.Rounded.ChromeReaderMode
    QuickAction.TRANSLATE -> Icons.Rounded.Translate
    QuickAction.DESKTOP -> Icons.Rounded.DesktopWindows
    QuickAction.HISTORY -> Icons.Rounded.History
    QuickAction.READ_ALOUD -> Icons.AutoMirrored.Rounded.VolumeUp
}

/** Whether a toolbar button can do anything on this page ([hasPage]: not the Start Page). */
fun barEnabled(a: BarAction, hasPage: Boolean, canGoBack: Boolean, canGoForward: Boolean): Boolean = when (a) {
    BarAction.BACK -> canGoBack
    BarAction.FORWARD -> canGoForward
    BarAction.HOME, BarAction.BOOKMARK, BarAction.SHARE, BarAction.READER, BarAction.FIND, BarAction.TRANSLATE,
    BarAction.DESKTOP, BarAction.READ_ALOUD, BarAction.SITE_PANEL -> hasPage
    BarAction.NEW_TAB, BarAction.DOWNLOADS, BarAction.HISTORY, BarAction.PRIVATE -> true
}
