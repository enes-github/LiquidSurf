package com.example.liquidsurf.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.liquidsurf.data.Library
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.LinkCleaner
import com.example.liquidsurf.web.WebPrefs
import com.example.liquidsurf.web.displayHost

private fun copyText(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("text", text))
    localToast(context, "Link copied", Toast.LENGTH_SHORT).show()
}

/** What the menu on a pressed link or picture offers beyond opening, copying and sharing. */
fun linkActions(tab: BrowserTab?, model: BrowserModel, link: String?, library: Library, onPreview: (String) -> Unit): List<SheetAction> {
    if (tab == null || link == null) return emptyList()
    val context = tab.webView.context
    val image = tab.longPressedImage
    val words = tab.longPressedText
    // A picture that isn't a link has its own address as the "link": only picture actions then.
    val isLink = link != image
    return buildList {
        if (isLink) {
            add(SheetAction("Open in Tab Group", Icons.Rounded.Folder) {
                val fresh = model.newTab(url = link, select = false, incognito = tab.incognito, opener = tab)
                val group = tab.groupId
                if (group != null) model.addToGroup(fresh, group) else model.createGroup(tab, fresh)
                if (!WebPrefs.openInBackground) model.selectTab(fresh)
            })
            add(SheetAction("Preview", Icons.Rounded.Visibility) { onPreview(link) })
            add(SheetAction("Add to Reading List", Icons.Rounded.BookmarkAdd) {
                if (!library.isInReadingList(link)) library.toggleReadingList(link, words.orEmpty())
                localToast(context, "Added to Reading List", Toast.LENGTH_SHORT).show()
            })
            add(SheetAction("Download Link", Icons.Rounded.Download) { tab.save(link) })
            if (words != null) add(SheetAction("Copy Link Text", Icons.Rounded.TextFields) { copyText(context, words) })
        }
        if (image != null) {
            if (isLink && image.startsWith("http")) add(SheetAction("Open Image", Icons.Rounded.Image) { model.newTab(url = image, select = !WebPrefs.openInBackground, incognito = tab.incognito, opener = tab) })
            add(SheetAction("Save Image", Icons.Rounded.Download) { tab.save(image) })
            if (image.startsWith("http")) add(SheetAction("Copy Image Address", Icons.Rounded.ContentCopy) { copyText(context, image) })
        }
    }
}

/** Touch and hold on the address bar, or on Back / Forward. */
@Composable
fun HoldMenu(what: String, tab: BrowserTab, openUrl: (String) -> Unit, top: androidx.compose.ui.unit.Dp? = null, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val actions = remember(what, tab) {
        if (what == "address") {
            // Only whether there is text: reading it now would show Android's "pasted from your clipboard" notice
            // every time the bar is held. It is read when Paste and Go is tapped.
            val cm = context.getSystemService(ClipboardManager::class.java)
            val hasText = cm?.hasPrimaryClip() == true && cm.primaryClipDescription?.let {
                it.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_PLAIN) || it.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_HTML) ||
                    it.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_URILIST)
            } == true
            buildList {
                if (!tab.isBlank) add(SheetAction("Copy Link", Icons.Rounded.ContentCopy) { copyText(context, LinkCleaner.cleanIfEnabled(tab.url)) })
                if (hasText) add(SheetAction("Paste and Go", Icons.Rounded.ContentPaste) {
                    cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(openUrl)
                })
                if (!tab.isBlank) add(SheetAction("Share…", Icons.Rounded.IosShare) {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, LinkCleaner.cleanIfEnabled(tab.url))
                    context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                })
            }
        } else {
            tab.trail(what == "back").map { (steps, title, _) -> SheetAction(title, Icons.Rounded.Language, translate = false) { tab.jump(steps) } }
        }
    }
    if (actions.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
    } else {
        ActionSheet(if (what == "address" && !tab.isBlank) tab.url else null, actions, top = top, onDismiss = onDismiss)
    }
}

/** A look at a link without leaving the page: its own throwaway tab, kept out of history. */
@Composable
fun LinkPreview(url: String, private: Boolean, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val tab = remember(url) { BrowserTab(-1L, context, private).also { it.load(url) } }
    DisposableEffect(tab) { onDispose { tab.destroy() } }
    BackHandler(onBack = onDismiss)
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 300f)) }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.78f)
                .graphicsLayer { translationY = (1f - rise.value) * size.height }
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(c.background)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Close", style = AppTheme.type.headline, color = c.secondaryLabel, modifier = Modifier.clip(CircleShape).clickable(onClick = onDismiss).padding(6.dp))
                androidx.compose.material3.Text(displayHost(tab.url.ifBlank { url }), style = AppTheme.type.subhead, color = c.label, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                Row(Modifier.clip(CircleShape).clickable(onClick = onOpen).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Open", style = AppTheme.type.headline, color = c.accent)
                    Spacer(Modifier.width(4.dp))
                    androidx.compose.material3.Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = c.accent, modifier = Modifier.size(18.dp))
                }
            }
            AndroidView(factory = { tab.refreshLayout }, modifier = Modifier.fillMaxWidth().weight(1f).navigationBarsPadding())
        }
    }
}
