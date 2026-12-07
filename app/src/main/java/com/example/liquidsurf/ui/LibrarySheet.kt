package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.displayHost
import androidx.compose.material.icons.rounded.Devices

@Composable
fun LibrarySheet(
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = AppTheme.colors
    val library = LocalStore.current.library
    var tab by remember { mutableIntStateOf(0) } // 0 bookmarks, 1 reading list, 2 history
    var query by remember { mutableStateOf("") }
    fun matches(title: String, url: String) =
        query.isBlank() || title.contains(query, true) || url.contains(query, true)

    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize()) {
            // Header.
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = Gutter, end = Gutter, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Library", style = AppTheme.type.largeTitle, color = c.label, modifier = Modifier.weight(1f))
                Text(
                    "Done",
                    style = AppTheme.type.headline,
                    color = c.accent,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onDismiss).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            // Segmented.
            Row(
                Modifier
                    .padding(horizontal = Gutter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (c.isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Segment("Bookmarks", Icons.Rounded.Bookmarks, tab == 0) { tab = 0 }
                Segment("Reading", Icons.AutoMirrored.Rounded.MenuBook, tab == 1) { tab = 1 }
                Segment("History", Icons.Rounded.History, tab == 2) { tab = 2 }
                Segment("Devices", Icons.Rounded.Devices, tab == 3) { tab = 3 }
            }
            Spacer(Modifier.height(10.dp))

            // Search field — filters the list below by title or address.
            Row(
                Modifier
                    .padding(horizontal = Gutter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (c.isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = c.secondaryLabel, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = AppTheme.type.callout.copy(color = c.label),
                    cursorBrush = SolidColor(c.accent),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text(when (tab) { 0 -> "Search bookmarks"; 1 -> "Search reading list"; else -> "Search history" }, style = AppTheme.type.callout, color = c.tertiaryLabel, maxLines = 1)
                        inner()
                    },
                )
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Cancel, "Clear",
                        tint = c.tertiaryLabel,
                        modifier = Modifier.size(18.dp).clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null,
                        ) { query = "" },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (tab == 0) {
                val shown = library.bookmarks.filter { matches(it.title, it.url) }
                if (shown.isEmpty()) {
                    EmptyLibrary(Icons.Rounded.Bookmarks, if (query.isBlank()) "No Bookmarks" else "No Matches", if (query.isBlank()) "Add pages from the ••• menu." else "Try a different search.")
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(shown, key = { it.url }) { b ->
                            LibraryRow(
                                title = b.title,
                                url = b.url,
                                onOpen = { onOpen(b.url) },
                                onDelete = { library.removeBookmark(b) },
                            )
                        }
                        item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
                    }
                }
            } else if (tab == 3) {
                val sync = LocalStore.current.sync
                val groups = sync.devices.map { d -> d to d.tabs.filter { matches(it.title, it.url) } }.filter { it.second.isNotEmpty() }
                if (!sync.enabled) {
                    EmptyLibrary(Icons.Rounded.Devices, "Not Signed In", "Sign in under Settings to see tabs from your other devices.")
                } else if (groups.isEmpty()) {
                    EmptyLibrary(Icons.Rounded.Devices, "No Other Devices", "Open LiquidSurf on another device with the same account, and its tabs appear here.")
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        groups.forEach { (device, tabs) ->
                            item(key = "h-" + device.name) {
                                Text(device.name, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = c.secondaryLabel,
                                    modifier = Modifier.padding(start = Gutter, top = 14.dp, bottom = 4.dp))
                            }
                            items(tabs, key = { device.name + it.url }) { t ->
                                LibraryRow(title = t.title, url = t.url, onOpen = { onOpen(t.url) }, onDelete = null)
                            }
                        }
                        item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
                    }
                }
            } else if (tab == 1) {
                val shown = library.readingList.filter { matches(it.title, it.url) }
                if (shown.isEmpty()) {
                    EmptyLibrary(Icons.AutoMirrored.Rounded.MenuBook, if (query.isBlank()) "Reading List Is Empty" else "No Matches", if (query.isBlank()) "Save pages for later from the ••• menu." else "Try a different search.")
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(shown, key = { it.url }) { b ->
                            LibraryRow(title = b.title, url = b.url, onOpen = { onOpen(b.url) }, onDelete = { library.removeReading(b) })
                        }
                        item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
                    }
                }
            } else {
                val shown = library.history.filter { matches(it.title, it.url) }
                if (shown.isEmpty()) {
                    EmptyLibrary(Icons.Rounded.History, if (query.isBlank()) "No History" else "No Matches", if (query.isBlank()) "Pages you visit will show up here." else "Try a different search.")
                } else {
                    // Grouped by day (search results too, so you can see when each visit happened).
                    val locale = java.util.Locale.forLanguageTag(LocalLang.current)
                    val clock = android.text.format.DateFormat.getTimeFormat(androidx.compose.ui.platform.LocalContext.current)
                    val days = shown.groupBy { historyDay(it.time, locale) }
                    LazyColumn(Modifier.fillMaxSize()) {
                        days.forEach { (day, visits) ->
                            item(key = "day-" + day) {
                                Text(day, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = c.secondaryLabel,
                                    modifier = Modifier.padding(start = Gutter, top = 14.dp, bottom = 4.dp))
                            }
                            items(visits, key = { it.url + it.time }) { h ->
                                LibraryRow(
                                    title = h.title,
                                    url = h.url,
                                    onOpen = { onOpen(h.url) },
                                    onDelete = { library.removeHistory(h) },
                                    time = clock.format(java.util.Date(h.time)),
                                )
                            }
                        }
                        item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
                    }
                }
            }
        }
    }
}

/** An icon-only segment; the selected one widens and slides its name out. */
@Composable
private fun RowScope.Segment(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val spring = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.8f, stiffness = 380f)
    val weight by androidx.compose.animation.core.animateFloatAsState(if (selected) 2.6f else 1f, spring, label = "segmentWidth")
    val fill by androidx.compose.animation.animateColorAsState(if (selected) c.accent else c.accent.copy(alpha = 0f), label = "segmentFill")
    Row(
        Modifier
            .weight(weight)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(fill)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The description keeps the unselected icons readable for screen readers.
        Icon(icon, if (selected) null else label, tint = if (selected) Color.White else c.label, modifier = Modifier.size(19.dp))
        androidx.compose.animation.AnimatedVisibility(
            visible = selected,
            enter = androidx.compose.animation.expandHorizontally() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.fadeOut(),
        ) {
            Text(label, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = Color.White,
                maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun LibraryRow(title: String, url: String, onOpen: () -> Unit, onDelete: (() -> Unit)?, time: String? = null) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = Gutter, end = 10.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteIcon(url, Modifier.size(38.dp), corner = 9.dp)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title.ifBlank { displayHost(url) },
                style = AppTheme.type.callout,
                color = c.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(if (time == null) displayHost(url) else "$time · ${displayHost(url)}", style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onDelete != null) {
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(28.dp).clip(CircleShape).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDelete,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Close, "Remove", tint = c.tertiaryLabel, modifier = Modifier.size(18.dp))
        }
        }
    }
}

@Composable
private fun EmptyLibrary(icon: ImageVector, title: String, message: String) {
    val c = AppTheme.colors
    Column(
        Modifier.fillMaxSize().padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = c.tertiaryLabel, modifier = Modifier.size(54.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, style = AppTheme.type.title3, color = c.label)
        Spacer(Modifier.height(6.dp))
        Text(message, style = AppTheme.type.subhead, color = c.secondaryLabel)
    }
}
