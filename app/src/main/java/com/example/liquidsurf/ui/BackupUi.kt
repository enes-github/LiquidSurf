package com.example.liquidsurf.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.BackupContent
import com.example.liquidsurf.data.BackupManager
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.theme.AppTheme

/** "18 Dec 2026, 21:04" in the app's language. */
internal fun backupDate(at: Long, lang: String): String =
    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, Languages.locale(lang)).format(java.util.Date(at))

internal fun backupSize(bytes: Long, lang: String): String =
    if (bytes >= 1024 * 1024) "%.1f MB".format(Languages.locale(lang), bytes / 1048576.0) else "${(bytes / 1024).coerceAtLeast(1)} KB"

/** Settings → Backup & Restore. */
@Composable
internal fun ColumnScope.BackupPage(onOpenPage: (String) -> Unit) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    val store = LocalStore.current
    val backup = store.backup
    if (!backup.available) {
        Group { PaddedRow { Text("Backups are made from the main profile. Switch to it under Profiles to back up or restore.", style = AppTheme.type.callout, color = c.secondaryLabel) } }
        return
    }
    val signedIn = store.sync.signedIn
    LaunchedEffect(signedIn) { if (signedIn) backup.refresh() }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) backup.saveTo(uri)
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) backup.open(uri) }

    GroupLabel("Online Backup")
    if (signedIn) {
        Group {
            ToggleRow("Back Up Automatically", "About once a day, when something changed", checked = backup.automatic) { backup.updateAutomatic(it) }
            RowDivider()
            ValueRow("Last Backup", when {
                backup.quiet -> I18n.tr("Backing up…", lang)
                backup.lastAt == 0L -> I18n.tr("None from this phone yet", lang)
                else -> relativeTime(backup.lastAt, System.currentTimeMillis(), lang)
            })
            RowDivider()
            ActionRow("Back Up Now", Icons.Rounded.CloudUpload) { backup.backUpNow() }
        }
        if (backup.failed) Note("The last try didn't work. It is tried again by itself.")
        if (backup.waiting) {
            Spacer(Modifier.height(14.dp))
            Group {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text("Your account has older backups", style = AppTheme.type.headline, color = c.label)
                    Spacer(Modifier.height(4.dp))
                    Text("Restore one below, or keep this phone as it is. Automatic backups wait for your choice, so this phone doesn't push the older ones out.",
                        style = AppTheme.type.footnote, color = c.secondaryLabel)
                }
                RowDivider()
                ActionRow("Keep This Phone as It Is", Icons.Rounded.Smartphone) { backup.keepThisPhone() }
            }
        }
        GroupLabel("On Your Account")
        val list = backup.online
        Group {
            when {
                list == null -> PaddedRow { Text(backup.onlineProblem ?: "Loading…", style = AppTheme.type.callout, color = c.secondaryLabel) }
                list.isEmpty() -> PaddedRow { Text("No backups yet", style = AppTheme.type.callout, color = c.secondaryLabel) }
                else -> list.forEachIndexed { i, b ->
                    if (i > 0) RowDivider()
                    Row(Modifier.fillMaxWidth().clickable { backup.open(b) }.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, null, tint = c.accent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            androidx.compose.material3.Text(backupDate(b.at, lang), style = AppTheme.type.callout, color = c.label)
                            androidx.compose.material3.Text(relativeTime(b.at, System.currentTimeMillis(), lang) + " · " + backupSize(b.size, lang), style = AppTheme.type.footnote, color = c.secondaryLabel)
                        }
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).clickable {
                                Confirm.ask("Delete Backup?", I18n.fmt("The backup of {date} is deleted from your account. This can't be undone.", lang, "date" to backupDate(b.at, lang)), "Delete") { backup.remove(b) }
                            },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Close, "Delete Backup", tint = c.secondaryLabel, modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        }
        Note("Tap one to see what is in it and bring it back. The newest 7 are kept.")
    } else {
        Group {
            ActionRow("Sign In to Back Up Online", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenPage("sync") }
        }
        Note("With a YılanSoft account, a backup is made for you about once a day and is there when you sign in on a new phone.")
    }

    GroupLabel("File")
    Group {
        ActionRow("Save to File…", Icons.Rounded.FileUpload) {
            save.launch("liquidsurf-backup-" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date()) + ".json")
        }
        RowDivider()
        ActionRow("Restore from File…", Icons.Rounded.FileDownload) { pick.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }
    }
    Note("Anyone who has the file can read what is in it.")

    GroupLabel("What Is in a Backup")
    Note("All your open tabs, pinned tabs and groups, bookmarks, reading list, history, Start Page, highlights and notes, settings, site permissions, hidden items, watched pages, and extensions with their settings.")
    Note("Never in it: private tabs, cookies and website sign-ins, downloaded files, extra profiles, and passwords. Passwords have their own way to a new phone: password sync, and its recovery code if you lose every device.")
    Spacer(Modifier.height(10.dp))
    Group { ActionRow("Password Sync & Recovery Code", Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onOpenPage("passwords") } }
}

/** What is in a backup, as label and count; only what there is. */
internal fun backupCounts(b: BackupContent): List<Pair<String, Int>> = listOf(
    "Open Tabs" to b.tabs.tabs.size, "Tab Groups" to b.tabs.groups.size, "Bookmarks" to b.bookmarks.size, "Reading List" to b.reading.size,
    "Pages in History" to b.history.size, "Start Page Favorites" to b.favorites.size, "Highlights" to b.highlights.size,
    "Extensions & Scripts" to b.scripts.size + b.extensions.size, "Settings" to b.settings.size + b.own.size,
).filter { it.second > 0 }

/** The backup's questions and its progress card: the offer after signing in, what is about to come back, how it goes. Over every screen. */
@Composable
internal fun BackupDialogs(backup: BackupManager, backdrop: GlassBackdrop, overPage: Boolean, onShowTabs: () -> Unit) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    val signedIn = LocalStore.current.sync.signedIn

    val offer = backup.offer
    if (offer != null && backup.review == null && backup.job.collectAsState().value == null) AppDialog(
        onDismiss = { backup.dismissOffer() }, title = "Restore Your Backup?",
        message = I18n.fmt("Your account has a LiquidSurf backup from {date}. It can bring back your tabs, bookmarks, history, extensions and settings. You see what is in it first.", lang, "date" to backupDate(offer.at, lang)),
        actions = {
            DialogButton("See the Backup", filled = true, tint = c.accent, modifier = Modifier.fillMaxWidth()) { backup.open(offer) }
            DialogButton("Keep This Phone as It Is", filled = false, tint = c.label, modifier = Modifier.fillMaxWidth()) { backup.keepThisPhone() }
            Text("Older ones are under Settings → Backup & Restore.", style = AppTheme.type.caption, color = c.secondaryLabel)
        },
    )

    backup.review?.let { b ->
        AppDialog(
            onDismiss = { backup.cancelReview() }, title = "Restore This Backup?",
            message = if (b.at > 0L) I18n.fmt("Made {date}", lang, "date" to backupDate(b.at, lang)) else null,
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    backupCounts(b).forEach { (label, n) ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(label, style = AppTheme.type.subhead, color = c.label, modifier = Modifier.weight(1f).padding(end = 12.dp))
                            androidx.compose.material3.Text(grouped(n.toLong(), lang), style = AppTheme.type.subhead, color = c.secondaryLabel)
                        }
                    }
                }
                Text("Your settings change to the ones in the backup. Everything else is added to what is here: nothing you have is deleted, and your open tabs stay open.", style = AppTheme.type.footnote, color = c.secondaryLabel)
                if (signedIn) Text("Your other devices get what comes back too.", style = AppTheme.type.footnote, color = c.secondaryLabel)
            },
            actions = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.weight(1f)) { backup.cancelReview() }
                    DialogButton("Restore", filled = true, tint = c.accent, modifier = Modifier.weight(1f)) { backup.restore() }
                }
            },
        )
    }

    JobCard(backup.job.collectAsState().value, backup.result, backdrop, flat = if (overPage) null else if (c.isDark) c.elevated else Color.White, onCancel = backup::cancel, onClose = backup::close, onRetry = backup::tryAgain, onShowTabs = onShowTabs)
}
