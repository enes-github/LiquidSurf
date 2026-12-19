package com.example.liquidsurf.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.data.SavedLogin
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.WebHostBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun say(context: Context, message: String) = localToast(context, message, android.widget.Toast.LENGTH_LONG).show()

internal fun copy(context: Context, label: String, text: String, secret: Boolean) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, text)
    // Keeps the text out of the clipboard preview the system shows.
    if (secret && Build.VERSION.SDK_INT >= 33) clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    manager.setPrimaryClip(clip)
}

/** Asks for the fingerprint or screen lock before something secret is shown. */
internal fun unlocked(title: String? = null, then: () -> Unit) {
    val ask = WebHostBridge.authenticate
    WebHostBridge.authTitle = title
    if (ask == null) then() else ask { ok -> if (ok) then() }
    WebHostBridge.authTitle = null
}

/**
 * Picks a CSV (Google Password Manager, Chrome, Firefox, Bitwarden, 1Password…) and saves what is in it.
 * Not tied to the screen, so leaving Settings doesn't abandon an import.
 */
@Composable
internal fun rememberPasswordImport(): () -> Unit {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            say(context, "Importing…")
            MainScope().launch {
                val text = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull() }
                if (text == null) { say(context, "Couldn't read that file"); return@launch }
                val done = PasswordStore.importCsv(context, text)
                val lang = Languages.effective(context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE).getInt("appLanguage", 0))
                android.widget.Toast.makeText(
                    context,
                    if (done.count == 0) I18n.tr("No passwords found in that file", lang) else I18n.trf("{n} passwords imported. Delete the CSV file now: it is not encrypted.", lang, done.count),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
    }
    return { picker.launch(arrayOf("text/csv", "text/comma-separated-values", "application/vnd.ms-excel", "text/plain", "*/*")) }
}

@Composable
internal fun ColumnScope.PasswordsPage() {
    val c = AppTheme.colors
    val context = LocalContext.current
    PasswordStore.ensure(context)
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<SavedLogin?>(null) }
    var confirmExport by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    val importCsv = rememberPasswordImport()
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) say(context, if (com.example.liquidsurf.data.writeText(context, uri, PasswordStore.exportCsv())) "Passwords exported" else "Export failed")
    }

    val all = PasswordStore.logins
    val q = query.trim()
    val shown = all.filter { q.isEmpty() || it.host.contains(q, true) || it.username.contains(q, true) || it.name.contains(q, true) }.sortedBy { it.host }

    if (all.isNotEmpty()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(12.dp)).background(c.fill).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = c.secondaryLabel, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Search passwords", style = AppTheme.type.body, color = c.tertiaryLabel)
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = AppTheme.type.body.copy(color = c.label), cursorBrush = SolidColor(c.accent),
                )
            }
        }
    }

    GroupLabel(if (all.isEmpty()) "Saved Passwords" else "Saved Passwords · ${all.size}")
    if (shown.isEmpty()) {
        Group {
            Text(
                if (all.isEmpty()) "Nothing saved yet. Sign in to a site and LiquidSurf offers to keep it, or import a file below." else "No matches",
                style = AppTheme.type.subhead, color = c.secondaryLabel, modifier = Modifier.padding(16.dp),
            )
        }
    } else {
        Group {
            shown.forEachIndexed { i, login ->
                if (i > 0) RowDivider()
                Row(
                    Modifier.fillMaxWidth().clickable { open = login }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // the site's own icon, fetched when it is not already known
                    SiteIcon("https://${login.host}/", Modifier.size(34.dp), corner = 9.dp, fetch = true)
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        androidx.compose.material3.Text(login.host, style = AppTheme.type.callout, color = c.label, maxLines = 1)
                        androidx.compose.material3.Text(login.username.ifBlank { "No user name" }, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1)
                    }
                    PasswordStore.warning(login, all)?.let { Text(it, style = AppTheme.type.footnote, color = Color(0xFFFF9F0A)) }
                }
            }
        }
    }
    Note(if (LocalStore.current.sync.vaultOn) "Locked with a key that stays on your devices, and synced between them. Showing or exporting a password asks for your fingerprint or screen lock." else "Kept on this phone only, locked with a key that never leaves it. Showing or exporting a password asks for your fingerprint or screen lock.")

    PasswordSyncSection()

    GroupLabel("Import & Export")
    Group {
        ActionRow("Import Passwords (CSV)…", Icons.Rounded.FileDownload) { importCsv() }
        RowDivider()
        ActionRow("Export Passwords (CSV)…", Icons.Rounded.FileUpload) { if (all.isNotEmpty()) confirmExport = true else say(context, "Nothing to export") }
    }
    Note("Import the file from Google Password Manager (passwords.google.com → Settings → Export) or from Chrome, Firefox, Edge, Bitwarden or 1Password.")
    GroupLabel("Tools")
    Group {
        ActionRow("Copy a Strong Password", Icons.Rounded.Key) { copy(context, "Password", PasswordStore.generate(), true); say(context, "Copied") }
        if (PasswordStore.neverSites(context).isNotEmpty()) {
            RowDivider()
            ActionRow("Offer to Save on Every Site Again", Icons.Rounded.Key) { PasswordStore.offerEverywhereAgain(context); say(context, "Done") }
        }
    }
    if (all.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        Group { ActionRow("Delete All Passwords…", null, destructive = true) { confirmDeleteAll = true } }
    }

    open?.let { login ->
        var reveal by remember(login.id) { mutableStateOf(false) }
        AppDialog(
            onDismiss = { open = null }, title = login.host,
            content = {
                Text("User name", style = AppTheme.type.footnote, color = c.secondaryLabel)
                androidx.compose.material3.Text(login.username.ifBlank { "—" }, style = AppTheme.type.callout, color = c.label)
                Text("Password", style = AppTheme.type.footnote, color = c.secondaryLabel)
                androidx.compose.material3.Text(if (reveal) login.password else "••••••••••", style = AppTheme.type.callout, color = c.label)
                if (login.note.isNotBlank()) {
                    Text("Note", style = AppTheme.type.footnote, color = c.secondaryLabel)
                    androidx.compose.material3.Text(login.note, style = AppTheme.type.callout, color = c.label)
                }
            },
            actions = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (login.username.isNotBlank()) DialogButton("Copy User Name", filled = false, tint = c.label, modifier = Modifier.weight(1f)) { copy(context, "User name", login.username, false); say(context, "Copied") }
                    DialogButton("Copy Password", filled = true, tint = c.accent, modifier = Modifier.weight(1f)) { unlocked { copy(context, "Password", login.password, true); say(context, "Copied") } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogButton(if (reveal) "Hide" else "Show", filled = false, tint = c.label, modifier = Modifier.weight(1f)) { if (reveal) reveal = false else unlocked { reveal = true } }
                    DialogButton("Delete", filled = true, tint = Color(0xFFFF453A), modifier = Modifier.weight(1f)) {
                        open = null
                        Confirm.ask("Delete Password?", "It is removed from this phone and, with password sync on, from your other devices.", "Delete") { PasswordStore.delete(context, login.id) }
                    }
                }
                DialogButton("Close", filled = false, tint = c.label, modifier = Modifier.fillMaxWidth()) { open = null }
            },
        )
    }
    if (confirmExport) {
        AppDialog(
            onDismiss = { confirmExport = false }, title = "Export Passwords?",
            message = "The file holds every password as plain text, readable by anyone who gets it. Delete it when you are done.",
            actions = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.weight(1f)) { confirmExport = false }
                    DialogButton("Export", filled = true, tint = c.accent, modifier = Modifier.weight(1f)) { confirmExport = false; unlocked { exportCsv.launch("liquidsurf-passwords.csv") } }
                }
            },
        )
    }
    if (confirmDeleteAll) {
        AppDialog(
            onDismiss = { confirmDeleteAll = false }, title = "Delete All Passwords?",
            message = "Every saved password is removed from this phone. This can't be undone.",
            actions = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.weight(1f)) { confirmDeleteAll = false }
                    DialogButton("Delete", filled = true, tint = Color(0xFFFF453A), modifier = Modifier.weight(1f)) { confirmDeleteAll = false; unlocked { PasswordStore.deleteAll(context) } }
                }
            },
        )
    }
}
