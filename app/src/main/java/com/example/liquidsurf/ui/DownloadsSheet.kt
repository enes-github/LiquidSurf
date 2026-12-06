package com.example.liquidsurf.ui

import android.app.DownloadManager
import android.content.Context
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
import androidx.compose.material3.Icon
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

private data class DownloadItem(
    val id: Long, val title: String, val status: Int,
    val total: Long, val done: Long, val mime: String?, val uri: String,
)

@Composable
fun DownloadsSheet(onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<DownloadItem>>(emptyList()) }
    // Live: refresh quickly while something is downloading, slowly otherwise.
    LaunchedEffect(Unit) {
        while (true) {
            items = queryDownloads(context)
            val active = items.any { it.status == DownloadManager.STATUS_RUNNING || it.status == DownloadManager.STATUS_PENDING || it.status == DownloadManager.STATUS_PAUSED }
            kotlinx.coroutines.delay(if (active) 600L else 2500L)
        }
    }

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
            if (items.isEmpty()) {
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
                    items(items, key = { it.id }) { d ->
                        DownloadRow(
                            d,
                            onOpen = { openDownload(context, d.id, d.mime) },
                            onShare = { shareDownload(context, d.id, d.mime) },
                            onRemove = { removeDownload(context, d.id); items = items.filter { it.id != d.id } },
                            onRetry = { retryDownload(context, d.uri, d.title); items = queryDownloads(context) },
                        )
                    }
                    item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(d: DownloadItem, onOpen: () -> Unit, onShare: () -> Unit, onRemove: () -> Unit, onRetry: () -> Unit) {
    val c = AppTheme.colors
    val (icon, tint) = when (d.status) {
        DownloadManager.STATUS_SUCCESSFUL -> Icons.Rounded.CheckCircle to Color(0xFF34C759)
        DownloadManager.STATUS_FAILED -> Icons.Rounded.ErrorOutline to Color(0xFFFF453A)
        else -> Icons.Rounded.Downloading to c.accent
    }
    val sub = when (d.status) {
        DownloadManager.STATUS_SUCCESSFUL -> formatSize(d.total.coerceAtLeast(d.done))
        DownloadManager.STATUS_FAILED -> "Failed"
        DownloadManager.STATUS_PAUSED -> "Paused"
        else -> if (d.total > 0) "${formatSize(d.done)} / ${formatSize(d.total)}" else "Downloading…"
    }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = d.status == DownloadManager.STATUS_SUCCESSFUL, onClick = onOpen)
            .padding(start = Gutter, end = Gutter, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)).background(if (c.isDark) Color.White.copy(0.07f) else Color.Black.copy(0.04f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(d.title.ifBlank { "File" }, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = c.secondaryLabel)
            if (d.status == DownloadManager.STATUS_RUNNING || d.status == DownloadManager.STATUS_PENDING || d.status == DownloadManager.STATUS_PAUSED) {
                Spacer(Modifier.height(6.dp))
                if (d.total > 0) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { (d.done.toFloat() / d.total).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                        color = c.accent, trackColor = c.accent.copy(alpha = 0.18f),
                    )
                } else {
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                        color = c.accent, trackColor = c.accent.copy(alpha = 0.18f),
                    )
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        if (d.status == DownloadManager.STATUS_SUCCESSFUL) RowButton(Icons.Rounded.IosShare, "Share", onShare)
        if (d.status == DownloadManager.STATUS_FAILED) RowButton(Icons.Rounded.Refresh, "Retry", onRetry)
        RowButton(Icons.Rounded.Close, if (d.status == DownloadManager.STATUS_SUCCESSFUL) "Delete" else "Cancel", onRemove)
    }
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

private fun queryDownloads(context: Context): List<DownloadItem> = runCatching {
    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val out = ArrayList<DownloadItem>()
    dm.query(DownloadManager.Query()).use { cur ->
        val iId = cur.getColumnIndex(DownloadManager.COLUMN_ID)
        val iTitle = cur.getColumnIndex(DownloadManager.COLUMN_TITLE)
        val iStatus = cur.getColumnIndex(DownloadManager.COLUMN_STATUS)
        val iTotal = cur.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
        val iDone = cur.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
        val iMime = cur.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
        val iUri = cur.getColumnIndex(DownloadManager.COLUMN_URI)
        while (cur.moveToNext()) {
            out.add(
                DownloadItem(
                    id = cur.getLong(iId),
                    title = cur.getString(iTitle) ?: "",
                    status = cur.getInt(iStatus),
                    total = if (iTotal >= 0) cur.getLong(iTotal) else 0,
                    done = if (iDone >= 0) cur.getLong(iDone) else 0,
                    mime = if (iMime >= 0) cur.getString(iMime) else null,
                    uri = if (iUri >= 0) cur.getString(iUri) ?: "" else "",
                ),
            )
        }
    }
    out.reversed()   // most recent first
}.getOrDefault(emptyList())

private fun openDownload(context: Context, id: Long, mime: String?) {
    runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val uri = dm.getUriForDownloadedFile(id) ?: return
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, mime ?: "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}


private fun shareDownload(context: Context, id: Long, mime: String?) {
    runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val uri = dm.getUriForDownloadedFile(id) ?: return
        val send = Intent(Intent.ACTION_SEND).setType(mime ?: "*/*").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Cancels a running download or deletes a finished one (and its file). */
private fun removeDownload(context: Context, id: Long) {
    runCatching { (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(id) }
}

private fun retryDownload(context: Context, uri: String, title: String) {
    if (uri.isBlank()) return
    runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(
            DownloadManager.Request(android.net.Uri.parse(uri)).setTitle(title)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, title.ifBlank { "download" }),
        )
    }
}
