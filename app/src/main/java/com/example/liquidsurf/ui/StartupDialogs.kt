package com.example.liquidsurf.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.liquidsurf.data.CrashLog
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.data.UpdateManager
import com.example.liquidsurf.data.UpdateState
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.BrowserModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The prompts shown by themselves at start-up, styled like LiquidTube's: "Update Available" (checked
 * automatically) and, after a crash, an offer to report it.
 */
@Composable
fun StartupDialogs(model: BrowserModel) {
    val context = LocalContext.current
    val settings = LocalStore.current.settings
    var crashPending by remember { mutableStateOf(CrashLog.pending(context)) }
    var offer by remember { mutableStateOf<UpdateState.Available?>(null) }

    LaunchedEffect(Unit) {
        if (!settings.autoUpdateCheck) return@LaunchedEffect
        delay(2500)                                       // let the app settle first
        if (UpdateManager.state != UpdateState.Idle) return@LaunchedEffect
        UpdateManager.check(context)
        val found = UpdateManager.state as? UpdateState.Available
        if (found != null && found.version != settings.skippedUpdate) offer = found
        // A quiet check leaves nothing behind unless there is something to install.
        if (found == null) UpdateManager.state = UpdateState.Idle
    }

    // Once after an update that brought something to tell; a fresh install gets the tour instead.
    var news by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (settings.newsSeen == NEWS_VERSION) return@LaunchedEffect
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        if (info != null && info.firstInstallTime != info.lastUpdateTime) news = true else settings.updateNewsSeen(NEWS_VERSION)
    }

    if (news && !crashPending && offer == null) {
        WhatsNewDialog { settings.updateNewsSeen(NEWS_VERSION); news = false }
    }

    if (crashPending) {
        CrashDialog(
            onReport = {
                val trace = CrashLog.last(context).orEmpty().take(2500)
                val body = "**What were you doing?**\n\n\nApp: LiquidSurf ${UpdateManager.currentVersion(context)}\n" +
                    "Android: ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n\n```\n$trace\n```\n"
                model.newTab(url = UpdateManager.ISSUES_URL + "/new?title=" + Uri.encode("Crash: ") + "&labels=bug&body=" + Uri.encode(body), select = true)
                CrashLog.seen(context); crashPending = false
            },
            onLater = { CrashLog.seen(context); crashPending = false },
        )
    } else {
        offer?.let { info -> UpdateDialog(info, onLater = { settings.updateSkippedUpdate(info.version); offer = null }) }
    }
}

/** Raise this, and rewrite the dialog below, with each update that has something to show. */
internal const val NEWS_VERSION = "2.0.3"

@Composable
private fun NewsPicture(@androidx.annotation.DrawableRes image: Int) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(image), null,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)),
        contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
    )
}

@Composable
internal fun WhatsNewDialog(onClose: () -> Unit) {
    // A full-screen page (as in LiquidTube): the title stays at the top and Continue at the bottom; the sections
    // between them scroll, their lower edge fading out while there is more below.
    val c = AppTheme.colors
    Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(Modifier.fillMaxSize().background(if (c.isDark) c.background else c.elevated).systemBarsPadding().padding(horizontal = 22.dp)) {
            Text("What's New", style = AppTheme.type.largeTitle, color = c.label, modifier = Modifier.padding(top = 18.dp, bottom = 12.dp))
            val scroll = rememberScrollState()
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        if (scroll.canScrollForward) {
                            val f = 48.dp.toPx()
                            drawRect(
                                androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = size.height - f, endY = size.height),
                                topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - f),
                                size = androidx.compose.ui.geometry.Size(size.width, f), blendMode = androidx.compose.ui.graphics.BlendMode.DstOut,
                            )
                        }
                    }
                    .verticalScroll(scroll),
            ) {
                NewsSection(com.example.liquidsurf.R.drawable.news_open_app, "Links can open in their apps",
                    "Tap a link to YouTube, Maps or any site whose app you have, and LiquidSurf asks whether to open it there. It can remember your answer for each app; change it under Settings → Tabs & Links.")
                NewsText("A bar that stays folded",
                    "With Expand Only When Tapped, scrolling up no longer opens the folded bar. Turn it on under Settings → Toolbar & Gestures.")
                NewsText("Back still works after closing the app",
                    "Each tab keeps the pages behind it, so you can go back where you left off after closing and reopening LiquidSurf. Kept on this phone only, never for private tabs, and gone when you clear your history.")
                NewsText("Back goes back from both edges",
                    "Swiping in from the right edge could send you forward again. It now always goes back; Right Edge Goes Forward in Settings brings the old way back.")
                NewsText("Drawing and downloads fixed",
                    "Drawing boards, maps and lists inside a page no longer get pulled into a refresh. Apps and other files keep their real name and type instead of arriving as .bin.")
                Text("New in 2.0.2", style = AppTheme.type.title2, color = c.label, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
                NewsSection(com.example.liquidsurf.R.drawable.news_backup, "Backups that bring everything back",
                    "Settings → Backup & Restore keeps a copy of your tabs, groups, bookmarks, history, extensions and settings on your account, about once a day, or in a file. Sign in on a new phone and it offers to bring it all back.")
                NewsText("A recovery code for your passwords",
                    "If you lose every device, this code opens your synced passwords again. Make one under Settings → Autofill & Passwords → Saved Passwords.")
                NewsText("Smaller things",
                    "A page opened from Settings now closes Settings, so you see it. A password you save, change or delete reaches your other devices within seconds.")
                Text("New in 2.0", style = AppTheme.type.title2, color = c.label, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
                NewsSection(com.example.liquidsurf.R.drawable.news_toolbar, "Your bar, your buttons",
                    "Settings → Toolbar & Gestures → Customize Toolbar: a floating or docked bar, the address bar at the top or bottom, and the buttons you want. Drag a button onto a place.")
                NewsSection(com.example.liquidsurf.R.drawable.news_tab_bar, "A tab bar, with groups that fold",
                    "Turn on the tab bar to have your tabs in a row by the address bar. Drag them to reorder. Tap a group's name to fold it into one chip that shows how many tabs it holds; drag a tab onto it to put it in.")
                NewsSection(com.example.liquidsurf.R.drawable.news_start_tint, "Start Page in your colours",
                    "The cards and buttons on the Start Page take a soft tint from your background, in light and dark.")
                NewsSection(com.example.liquidsurf.R.drawable.news_site_panel, "Everything about a site in one place",
                    "Tap the site's icon in the address bar: blocked ads, text size, Reader, desktop site, translate, permissions, and Clear Data for just that site.")
                NewsSection(com.example.liquidsurf.R.drawable.news_reader, "Reader your way, read aloud",
                    "In the Reader, Aa sets the font, size, colours, width and spacing. Listen reads the page; pause it or change the speed and it carries on from the same word.")
                NewsSection(com.example.liquidsurf.R.drawable.news_extensions, "Extensions and a store",
                    "Add user scripts and simple Chrome extensions, or pick them from the Extension Store under Settings → Extensions.")
                NewsText("Highlights, notes and hidden boxes",
                    "Select text to mark it in a colour or add a note. Hide Items in the menu lets you tap away boxes you never want to see; cookie banners are blocked by themselves.")
                NewsText("Videos and music",
                    "Every video can play in a small window (picture-in-picture) and keep playing in the background. Songs and podcasts can open in LiquidTube with one tap.")
                NewsSection(com.example.liquidsurf.R.drawable.news_back_swipe, "Gestures that show where they go",
                    "Swipe from the edge and the page you are going back to is already there. Hold Back or Forward to jump through the history. Swipe the address bar up for your tabs.")
                NewsText("A calmer bar and many fixes",
                    "Small scrolls no longer make the bar jump, and when you stop half way it eases to the nearer end. Pages end clear of the bar, settings pages have more room under their titles, and many small fixes.")
                Spacer(Modifier.height(12.dp))
            }
            Box(
                Modifier.padding(top = 10.dp, bottom = 16.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(c.accent).bounceClick(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Text("Continue", style = AppTheme.type.headline, color = Color.White) }
        }
    }
}

/** A section of What's New without a picture. */
@Composable
private fun NewsText(title: String, body: String) {
    val c = AppTheme.colors
    Column(Modifier.padding(bottom = 26.dp)) {
        Text(title, style = AppTheme.type.title3.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.label)
        Spacer(Modifier.height(6.dp))
        Text(body, style = AppTheme.type.subhead, color = c.secondaryLabel)
    }
}

/** One section of What's New: a screenshot, a title and a plain explanation. */
@Composable
private fun NewsSection(@androidx.annotation.DrawableRes image: Int, title: String, body: String) {
    val c = AppTheme.colors
    Column(Modifier.padding(bottom = 26.dp)) {
        NewsPicture(image)
        Spacer(Modifier.height(14.dp))
        Text(title, style = AppTheme.type.title3.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.label)
        Spacer(Modifier.height(6.dp))
        Text(body, style = AppTheme.type.subhead, color = c.secondaryLabel)
    }
}

@Composable
private fun PromptCard(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.elevated).padding(22.dp), content = content)
    }
}

@Composable
private fun PromptButtons(confirm: String, onConfirm: () -> Unit, onLater: () -> Unit) {
    val c = AppTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(12.dp))
                .background(if (c.isDark) Color.White.copy(0.1f) else Color.Black.copy(0.06f)).bounceClick(onClick = onLater),
            contentAlignment = Alignment.Center,
        ) { Text("Later", style = AppTheme.type.headline, color = c.label) }
        Box(
            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(12.dp)).background(c.accent).bounceClick(onClick = onConfirm),
            contentAlignment = Alignment.Center,
        ) { Text(confirm, style = AppTheme.type.headline, color = Color.White) }
    }
}

@Composable
private fun UpdateDialog(info: UpdateState.Available, onLater: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = UpdateManager.state
    val busy = state is UpdateState.Downloading || state is UpdateState.Installing
    fun install() { UpdateManager.state = info; scope.launch { UpdateManager.downloadAndInstall(context) } }

    PromptCard(onDismiss = { if (!busy) onLater() }) {
        Text("Update Available", style = AppTheme.type.title2, color = c.label)
        Spacer(Modifier.height(4.dp))
        Text("LiquidSurf ${info.version.removePrefix("v")}" + if (info.size > 0) " · %.1f MB".format(info.size / 1048576.0) else "",
            style = AppTheme.type.subhead, color = c.secondaryLabel)
        val choice = LocalStore.current.settings.appLanguage
        val notes = remember(info.notes, choice) { com.example.liquidsurf.data.ReleaseNotes.forLanguage(info.notes, Languages.effective(choice)) }
        if (notes.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(notes, style = AppTheme.type.subhead, color = c.secondaryLabel,
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()))
        }
        Spacer(Modifier.height(20.dp))
        when (state) {
            is UpdateState.Downloading -> LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = c.accent, trackColor = c.accent.copy(alpha = 0.18f),
            )
            UpdateState.Installing -> Text("Installing… follow Android's prompt.", style = AppTheme.type.footnote, color = c.secondaryLabel)
            UpdateState.NeedsPermission -> {
                Text("Allow LiquidSurf to install apps, come back, and tap again.", style = AppTheme.type.footnote, color = c.accent)
                Spacer(Modifier.height(14.dp))
                PromptButtons("Update", ::install, onLater)
            }
            is UpdateState.Error -> {
                Text(state.message, style = AppTheme.type.footnote, color = c.accent)
                Spacer(Modifier.height(14.dp))
                PromptButtons("Try Again", ::install, onLater)
            }
            else -> PromptButtons("Update", ::install, onLater)
        }
    }
}

@Composable
private fun CrashDialog(onReport: () -> Unit, onLater: () -> Unit) {
    val c = AppTheme.colors
    PromptCard(onDismiss = onLater) {
        Text("LiquidSurf Crashed", style = AppTheme.type.title2, color = c.label)
        Spacer(Modifier.height(8.dp))
        Text("Sorry about that. Send a report so it can be fixed? It opens a GitHub issue you can read and edit first. No browsing data is included.",
            style = AppTheme.type.subhead, color = c.secondaryLabel)
        Spacer(Modifier.height(20.dp))
        PromptButtons("Report", onReport, onLater)
    }
}
