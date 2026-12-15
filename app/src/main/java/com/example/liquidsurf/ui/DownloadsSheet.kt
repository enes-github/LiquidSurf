package com.example.liquidsurf.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.data.Download
import com.example.liquidsurf.data.DownloadStatus
import com.example.liquidsurf.data.Downloader
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.PlayArrow

@Composable
fun DownloadsSheet(onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    LaunchedEffect(Unit) { Downloader.init(context) }
    var query by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<Download?>(null) }
    androidx.activity.compose.BackHandler(enabled = renaming != null) { renaming = null }
    val items = Downloader.items
    val shown = if (query.isBlank()) items.toList() else items.filter { it.name.contains(query.trim(), ignoreCase = true) }

    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = Gutter, end = Gutter, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Downloads", style = AppTheme.type.largeTitle, color = c.label, modifier = Modifier.weight(1f))
                Text(
                    "Done", style = AppTheme.type.headline, color = c.accent,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onDismiss).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            if (items.isNotEmpty()) SearchField(query) { query = it }
            if (items.isNotEmpty() && shown.isEmpty()) {
                Text("No matching downloads", style = AppTheme.type.subhead, color = c.secondaryLabel, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 20.dp))
            } else if (items.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Download, null, tint = c.tertiaryLabel, modifier = Modifier.size(54.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("No Downloads", style = AppTheme.type.title3, color = c.label)
                    Spacer(Modifier.height(6.dp))
                    Text("Files you download will show up here.", style = AppTheme.type.subhead, color = c.secondaryLabel)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(shown, key = { it.id }) { d -> DownloadRow(d, onRename = { renaming = d }) }
                    item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
                }
            }
        }
        renaming?.let { d -> RenameDialog(d) { renaming = null } }
    }
}

@Composable
private fun DownloadRow(d: Download, onRename: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val (icon, tint) = when (d.status) {
        DownloadStatus.DONE -> Icons.Rounded.CheckCircle to Color(0xFF34C759)
        DownloadStatus.FAILED -> Icons.Rounded.ErrorOutline to Color(0xFFFF453A)
        else -> Icons.Rounded.Downloading to c.accent
    }
    val sub = when (d.status) {
        DownloadStatus.DONE -> formatSize(d.total.coerceAtLeast(d.done))
        DownloadStatus.FAILED -> "Failed"
        DownloadStatus.PAUSED -> "Paused"
        else -> if (d.total > 0) "${formatSize(d.done)} / ${formatSize(d.total)} · ${d.percent}%" else "Downloading…"
    }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = d.status == DownloadStatus.DONE) { runCatching { context.startActivity(Downloader.openIntent(d)) } }
            .padding(start = Gutter, end = Gutter, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)).background(if (c.isDark) Color.White.copy(0.07f) else Color.Black.copy(0.04f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            androidx.compose.material3.Text(d.name.ifBlank { "File" }, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = c.secondaryLabel)
            if (d.status == DownloadStatus.RUNNING || d.status == DownloadStatus.PAUSED) {
                Spacer(Modifier.height(6.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { d.percent / 100f },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                    color = c.accent, trackColor = c.accent.copy(alpha = 0.18f),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        if (d.status == DownloadStatus.DONE) {
            CompletedMenu(d, onRename)
        } else {
            when (d.status) {
                DownloadStatus.RUNNING -> RowButton(Icons.Rounded.Pause, "Pause") { Downloader.pause(context, d.id) }
                DownloadStatus.PAUSED -> RowButton(Icons.Rounded.PlayArrow, "Resume") { Downloader.resume(context, d.id) }
                else -> RowButton(Icons.Rounded.Refresh, "Retry") { Downloader.resume(context, d.id) }
            }
            RowButton(Icons.Rounded.Close, "Cancel") { Downloader.remove(context, d.id) }
        }
    }
}

/** ••• for a finished download: Share, Rename, Delete. */
@Composable
private fun CompletedMenu(d: Download, onRename: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box {
        RowButton(Icons.Rounded.MoreVert, "More") { open = true }
        androidx.compose.material3.DropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            shape = RoundedCornerShape(18.dp), containerColor = c.elevated,
        ) {
            MenuEntry("Share…", Icons.Rounded.IosShare, c.label) {
                open = false
                runCatching {
                    val send = Intent(Intent.ACTION_SEND).setType(d.mime).putExtra(Intent.EXTRA_STREAM, d.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            MenuEntry("Rename", Icons.Rounded.Edit, c.label) { open = false; onRename() }
            MenuEntry("Delete", Icons.Rounded.Delete, Color(0xFFFF453A)) {
                open = false
                Confirm.ask("Delete Download?", "The file is deleted from this phone.", "Delete") { Downloader.remove(context, d.id) }
            }
        }
    }
}

@Composable
private fun MenuEntry(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    androidx.compose.material3.DropdownMenuItem(
        text = { Text(label, style = AppTheme.type.callout, color = tint) },
        trailingIcon = { Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp)) },
        onClick = onClick,
    )
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.padding(horizontal = Gutter, vertical = 4.dp).fillMaxWidth().height(42.dp).clip(CircleShape)
            .background(if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.05f)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = c.tertiaryLabel, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = query, onValueChange = onChange, singleLine = true, modifier = Modifier.weight(1f),
            textStyle = AppTheme.type.callout.copy(color = c.label), cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
            decorationBox = { inner ->
                if (query.isEmpty()) Text("Search downloads", style = AppTheme.type.callout, color = c.tertiaryLabel, maxLines = 1)
                inner()
            },
        )
        if (query.isNotEmpty()) {
            Icon(Icons.Rounded.Close, "Clear", tint = c.tertiaryLabel, modifier = Modifier.size(19.dp).clickable { onChange("") })
        }
    }
}

@Composable
private fun RenameDialog(d: Download, onDone: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    var name by remember(d.id) { mutableStateOf(d.name) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDone,
        containerColor = c.elevated,
        title = { Text("Rename", style = AppTheme.type.headline, color = c.label) },
        text = {
            androidx.compose.foundation.text.BasicTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                textStyle = AppTheme.type.callout.copy(color = c.label), cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.05f)).padding(12.dp),
            )
        },
        confirmButton = {
            Text("Save", style = AppTheme.type.headline, color = c.accent, modifier = Modifier.clickable {
                if (Downloader.rename(context, d.id, name)) onDone()
                else com.example.liquidsurf.ui.localToast(context, "Couldn't rename the file", android.widget.Toast.LENGTH_SHORT).show()
            }.padding(8.dp))
        },
        dismissButton = { Text("Cancel", style = AppTheme.type.headline, color = c.secondaryLabel, modifier = Modifier.clickable(onClick = onDone).padding(8.dp)) },
    )
}

@Composable
private fun RowButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = c.secondaryLabel, modifier = Modifier.size(20.dp))
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val units = arrayOf("B", "KB", "MB", "GB")
    var v = bytes.toDouble(); var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return (if (v >= 100 || i == 0) "%.0f".format(v) else "%.1f".format(v)) + " " + units[i]
}
