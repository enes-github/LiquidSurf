package com.example.liquidsurf.ui

import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Star
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.liquidsurf.data.LocalStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import android.os.SystemClock
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.Dp
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.GlassStyle
import com.example.liquidsurf.ui.glass.glassSource
import com.example.liquidsurf.ui.glass.glassSourceLive
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.glass.rememberGlassBackdrop
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.chromeGlass
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.displayHost

@Composable
internal fun MenuSheet(
    tab: BrowserTab?,
    model: BrowserModel,
    backdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onSettings: () -> Unit,
    onLibrary: () -> Unit,
    onDownloads: () -> Unit,
    onFind: () -> Unit,
    onSiteSettings: () -> Unit,
    onRecent: () -> Unit,
) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val library = LocalStore.current.library
    val sync = LocalSync.current
    val translateLang = LocalStore.current.settings.translateLang
    val speakLang = com.example.liquidsurf.ui.Languages.effective(LocalStore.current.settings.appLanguage)
    val hasPage = tab?.isBlank == false
    val bookmarked = hasPage && library.isBookmarked(tab!!.url)
    val favorites = LocalStore.current.favorites
    val pinned = if (hasPage) favorites.items.indexOfFirst { it.url.trimEnd('/') == tab!!.url.trimEnd('/') } else -1
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.74f, stiffness = 500f), label = "menuCard")
    Box(
        Modifier
            .fillMaxSize()
            .background(if (c.isDark) Color.Black.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.05f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        // The menu comes out of the ••• it was opened from: downward from a bar at the top, upward from one at the
        // bottom, on that button's side.
        val density = androidx.compose.ui.platform.LocalDensity.current
        val bars = WindowInsets.systemBars
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val place = with(density) {
            PopPlacement.of(PopAnchors.menu, maxWidth.toPx(), maxHeight.toPx(), bars.getTop(this).toFloat(), bars.getBottom(this).toFloat(),
                18.dp.toPx(), 14.dp.toPx())
        }
        val cardW = 252.dp
        Column(
            Modifier
                .offset {
                    val wPx = cardW.roundToPx()
                    androidx.compose.ui.unit.IntOffset(
                        (if (place.fromLeft) place.x else place.x - wPx).toInt(),
                        if (place.down) place.y.toInt() else 0,
                    )
                }
                .then(if (place.down) Modifier else Modifier.align(Alignment.BottomStart).padding(bottom = with(density) { (constraints.maxHeight - place.y).coerceAtLeast(0f).toDp() }))
                .graphicsLayer {
                    alpha = appear
                    val s = 0.85f + 0.15f * appear
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(place.originX, place.originY)
                }
                .width(cardW)
                .heightIn(max = with(density) { place.room.toDp() }.coerceAtMost(540.dp))
                .clip(RoundedCornerShape(22.dp))
                .liquidGlass(backdrop, chromeGlass(c.isDark).copy(blur = 16.dp), corner = 22.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
        ) {
            // The four most used actions, side by side: on a page, the four chosen in Customize Toolbar; on the
            // Start Page (no page to save or share), its places.
            fun toggleFavorite() {
                onDismiss()
                tab?.let {
                    if (pinned >= 0) favorites.remove(pinned) else {
                        // A front page is named after the site; a deeper page after its own title.
                        val uri = android.net.Uri.parse(it.url)
                        val site = uri.host.orEmpty().removePrefix("www.").substringBeforeLast('.').replaceFirstChar { c -> c.uppercase() }
                        favorites.add(if (uri.path.orEmpty().length <= 1 || it.title.isBlank()) site else it.title.take(40), it.url)
                    }
                    com.example.liquidsurf.ui.localToast(context, if (pinned >= 0) "Removed from Favorites" else "Added to Favorites", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)) {
                if (!hasPage) {
                    QuickAction("New Tab", Icons.Rounded.Add, Modifier.weight(1f)) { onDismiss(); model.newTab(select = true) }
                    QuickAction("Private", Icons.Rounded.VisibilityOff, Modifier.weight(1f)) { onDismiss(); model.newTab(select = true, incognito = true) }
                    QuickAction("Downloads", Icons.Rounded.Download, Modifier.weight(1f)) { onDownloads() }
                    QuickAction("Bookmarks", Icons.Rounded.Bookmarks, Modifier.weight(1f)) { onLibrary() }
                } else LocalStore.current.settings.quickRow.forEach { q ->
                    QuickAction(q.label, quickIcon(q, pinned >= 0), Modifier.weight(1f), active = q == com.example.liquidsurf.data.QuickAction.FAVORITE && pinned >= 0) {
                        when (q) {
                            com.example.liquidsurf.data.QuickAction.NEW_TAB -> { onDismiss(); model.newTab(select = true) }
                            com.example.liquidsurf.data.QuickAction.PRIVATE -> { onDismiss(); model.newTab(select = true, incognito = true) }
                            com.example.liquidsurf.data.QuickAction.FAVORITE -> toggleFavorite()
                            com.example.liquidsurf.data.QuickAction.SHARE -> { onDismiss(); tab?.let { shareUrl(it) } }
                            com.example.liquidsurf.data.QuickAction.BOOKMARKS, com.example.liquidsurf.data.QuickAction.HISTORY -> onLibrary()
                            com.example.liquidsurf.data.QuickAction.DOWNLOADS -> onDownloads()
                            com.example.liquidsurf.data.QuickAction.FIND -> { onDismiss(); onFind() }
                            com.example.liquidsurf.data.QuickAction.READER -> { onDismiss(); tab?.toggleReader() }
                            com.example.liquidsurf.data.QuickAction.TRANSLATE -> { onDismiss(); tab?.let { translatePage(it, translateLang) } }
                            com.example.liquidsurf.data.QuickAction.DESKTOP -> { onDismiss(); tab?.toggleDesktopSite() }
                            com.example.liquidsurf.data.QuickAction.READ_ALOUD -> { onDismiss(); tab?.let { com.example.liquidsurf.web.PageSpeaker.toggle(it, context, speakLang) } }
                        }
                    }
                }
            }
            MenuDivider()
            if (hasPage) {
            MenuRow(
                if (bookmarked) "Remove Bookmark" else "Add Bookmark",
                if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                enabled = hasPage,
            ) {
                onDismiss(); tab?.let { library.toggleBookmark(it.url, it.title) }
            }
            val inReading = hasPage && library.isInReadingList(tab!!.url)
            MenuRow(if (inReading) "Remove from Reading List" else "Add to Reading List", Icons.Rounded.Bookmarks, enabled = hasPage) {
                onDismiss()
                tab?.let { t ->
                    val app = t.webView.context.applicationContext
                    val url = t.url
                    if (library.toggleReadingList(url, t.title)) {
                        // Keep a readable copy for when there is no connection.
                        com.example.liquidsurf.data.Reader.extract(t.webView) { html -> if (html != null) com.example.liquidsurf.data.Reader.keep(app, url, html) }
                    } else com.example.liquidsurf.data.Reader.forget(app, url)
                }
            }
            MenuDivider()
            MenuRow("Find on Page", Icons.Rounded.FindInPage, enabled = hasPage) {
                onDismiss(); onFind()
            }
            MenuRow(
                if (tab?.readerMode == true) "Hide Reader" else "Show Reader",
                Icons.AutoMirrored.Rounded.ChromeReaderMode,
                enabled = hasPage,
            ) {
                onDismiss(); tab?.toggleReader()
            }
            MenuRow("Translate Page", Icons.Rounded.Translate, enabled = hasPage) {
                onDismiss()
                tab?.let {
                    val lang = translateLang.ifBlank { java.util.Locale.getDefault().language.ifBlank { "en" } }
                    it.load("https://translate.google.com/translate?sl=auto&tl=$lang&u=" + android.net.Uri.encode(it.url))
                }
            }
            val speech = com.example.liquidsurf.web.PageSpeaker.state
            MenuRow(
                when (speech) {
                    com.example.liquidsurf.web.SpeechState.PLAYING -> "Pause Listening"
                    com.example.liquidsurf.web.SpeechState.PAUSED -> "Resume Listening"
                    else -> "Listen to Page"
                },
                Icons.AutoMirrored.Rounded.VolumeUp, enabled = hasPage || speech != com.example.liquidsurf.web.SpeechState.IDLE,
            ) {
                onDismiss()
                tab?.let { com.example.liquidsurf.web.PageSpeaker.toggle(it, context, speakLang) }
            }
            if (speech != com.example.liquidsurf.web.SpeechState.IDLE) MenuRow("Stop Listening", Icons.Rounded.Close) {
                onDismiss(); com.example.liquidsurf.web.PageSpeaker.stop()
            }
            MenuRow(
                if (tab?.desktopSite == true) "Request Mobile Site" else "Request Desktop Site",
                if (tab?.desktopSite == true) Icons.Rounded.PhoneAndroid else Icons.Rounded.DesktopWindows,
                enabled = hasPage,
            ) {
                onDismiss(); tab?.toggleDesktopSite()
            }
            MenuRow("Site Settings", Icons.Rounded.Tune, enabled = hasPage) { onSiteSettings() }
            MenuDivider()
            MenuRow("Copy Link", Icons.Rounded.ContentCopy, enabled = hasPage) {
                onDismiss()
                tab?.let {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("url", com.example.liquidsurf.web.LinkCleaner.cleanIfEnabled(it.url)))
                }
            }
            MenuRow("Send to My Devices", Icons.Rounded.Devices, enabled = hasPage && tab?.incognito == false) {
                onDismiss(); tab?.let { LocalSyncSend(sync, it) }
            }
            val watched = hasPage && com.example.liquidsurf.data.PageWatch.isWatched(tab!!.url)
            MenuRow(if (watched) "Stop Watching This Page" else "Tell Me When This Page Changes", Icons.Rounded.Notifications, enabled = hasPage && tab?.incognito == false) {
                onDismiss()
                tab?.let { t ->
                    if (watched) com.example.liquidsurf.data.PageWatch.remove(context, t.url)
                    else if (com.example.liquidsurf.data.PageWatch.pages.size >= com.example.liquidsurf.data.PageWatch.LIMIT)
                        localToast(context, "You can watch up to 10 pages", android.widget.Toast.LENGTH_SHORT).show()
                    else if (com.example.liquidsurf.data.PageWatch.add(context, t.url, t.title)) {
                        localToast(context, "You'll be told when this page changes", android.widget.Toast.LENGTH_SHORT).show()
                        // Its text now, to compare with later.
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch { com.example.liquidsurf.data.PageWatch.checkAll(context.applicationContext) }
                    }
                }
            }
            MenuRow("Lock to This Tab", Icons.Rounded.Lock, enabled = hasPage) {
                onDismiss()
                tab?.let { t ->
                    Confirm.ask("Lock to This Tab?", "Only this page works, with Back and Forward: no other tabs, menu or settings, and links stay here. Hold the bar and use your fingerprint or screen lock to unlock.", "Lock") { model.lockTo(t) }
                }
            }
            MenuRow("Add to Home Screen", Icons.Rounded.AddToHomeScreen, enabled = hasPage) {
                onDismiss(); tab?.let { addToHomeScreen(context, it.url, it.title, it.favicon) }
            }
            MenuRow("Print / Save as PDF", Icons.Rounded.Print, enabled = hasPage) {
                onDismiss()
                tab?.let {
                    runCatching {
                        val pm = context.getSystemService(Context.PRINT_SERVICE) as android.print.PrintManager
                        val name = it.title.ifBlank { "page" }
                        pm.print(name, it.webView.createPrintDocumentAdapter(name), android.print.PrintAttributes.Builder().build())
                    }
                }
            }
            MenuDivider()
            }
            // The Start Page has no toolbar row: Forward is here when there is a page to go forward to.
            if (!hasPage && tab?.canGoForward == true) MenuRow("Forward", Icons.AutoMirrored.Rounded.ArrowForwardIos) { onDismiss(); tab.webView.goForward() }
            MenuRow("Bookmarks & History", Icons.Rounded.Bookmarks) {
                onLibrary()
            }
            MenuRow("Downloads", Icons.Rounded.Download) {
                onDownloads()
            }
            MenuRow("Recently Closed Tabs", Icons.Rounded.History, enabled = model.recentlyClosed.isNotEmpty()) { onRecent() }
            MenuRow("Extensions", Icons.Rounded.Extension) { onDismiss(); ExtInstall.openPage?.invoke() }
            MenuRow("Settings", Icons.Rounded.Settings) {
                onSettings()
            }
            // Reload only appears here when it isn't already in the address bar.
            if (hasPage && !LocalStore.current.settings.barReload) {
                MenuRow("Reload", Icons.Rounded.Refresh, enabled = hasPage) { onDismiss(); tab?.webView?.reload() }
            }
            MenuDivider()
            MenuRow("Close Tab", Icons.Rounded.Close, destructive = true) {
                onDismiss(); tab?.let { model.closeTab(it) }
            }
        }
        }
    }
}

/** An icon with a short name underneath, for the row at the top of the menu. */
@Composable
private fun QuickAction(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val tint = if (!enabled) c.tertiaryLabel else if (active) c.accent else c.label
    androidx.compose.foundation.layout.Column(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled, onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(23.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.height(5.dp))
        FitText(label, AppTheme.type.caption, tint, Modifier.fillMaxWidth().padding(horizontal = 2.dp), singleLine = true)
    }
}

@Composable
internal fun MenuDivider() {
    androidx.compose.material3.HorizontalDivider(
        Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        thickness = 0.5.dp,
        color = AppTheme.colors.separator.copy(alpha = 0.5f),
    )
}

@Composable
internal fun MenuRow(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val tint = when {
        !enabled -> c.tertiaryLabel
        destructive -> Color(0xFFFF453A)
        else -> c.label
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AppTheme.type.callout, color = tint, modifier = Modifier.weight(1f))
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}
