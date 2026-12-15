package com.example.liquidsurf.ui

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.VisibilityOff
import com.example.liquidsurf.data.Bookmark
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibrarySheet(
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
    onOpenTab: (String, Boolean) -> Unit = { _, _ -> },
) {
    val c = AppTheme.colors
    val library = LocalStore.current.library
    var tab by remember { mutableIntStateOf(0) } // 0 bookmarks, 1 reading list, 2 history
    var query by remember { mutableStateOf("") }
    fun matches(title: String, url: String) =
        query.isBlank() || title.contains(query, true) || url.contains(query, true)
    // The history rows chosen for deleting several at once.
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    var sheet by remember { mutableStateOf<Pair<String, List<SheetAction>>?>(null) }
    var naming by remember { mutableStateOf<Triple<String, String, (String) -> Unit>?>(null) }
    var editing by remember { mutableStateOf<Bookmark?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    fun copy(url: String) {
        context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("url", url))
        localToast(context, "Link copied", android.widget.Toast.LENGTH_SHORT).show()
    }
    fun pageActions(url: String) = listOf(
        SheetAction("Open in New Tab", Icons.AutoMirrored.Rounded.OpenInNew) { onOpenTab(url, false) },
        SheetAction("Open in Incognito", Icons.Rounded.VisibilityOff) { onOpenTab(url, true) },
        SheetAction("Copy Link", Icons.Rounded.ContentCopy) { copy(url) },
    )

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
            Spacer(Modifier.height(8.dp))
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
                Segment("Highlights", Icons.Rounded.Edit, tab == 4) { tab = 4 }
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
                        if (query.isEmpty()) Text(when (tab) { 0 -> "Search bookmarks"; 1 -> "Search reading list"; 3 -> "Search devices"; 4 -> "Search highlights"; else -> "Search history" }, style = AppTheme.type.callout, color = c.tertiaryLabel, maxLines = 1)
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
                BookmarkList(
                    query = query,
                    onOpen = onOpen,
                    onMenu = { b ->
                        sheet = b.title to (pageActions(b.url) + listOf(
                            SheetAction("Edit", Icons.Rounded.Edit) { editing = b },
                            SheetAction("Remove Bookmark", Icons.Rounded.Close, danger = true) {
                                Confirm.ask("Remove Bookmark?", "It is removed from your bookmarks on every device.", "Remove") { library.removeBookmark(b) }
                            },
                        ))
                    },
                    onFolderMenu = { name, leave ->
                        sheet = name to listOf(
                            SheetAction("Rename", Icons.Rounded.Edit) { naming = Triple("Rename Folder", name) { to -> library.renameFolder(name, to); leave() } },
                            SheetAction("Delete Folder", Icons.Rounded.Close, danger = true) {
                                Confirm.ask("Delete Folder?", "The folder goes; its bookmarks stay, outside any folder.", "Delete") { library.deleteFolder(name); leave() }
                            },
                        )
                    },
                    onNewFolder = { naming = Triple("New Folder", "") { name -> library.addFolder(name) } },
                )
            } else if (tab == 4) {
                // Highlights and notes, by page.
                val pages = com.example.liquidsurf.data.Highlights.byPage().map { (u, l) -> u to l.filter { h -> matches(h.text + " " + h.note, u) } }.filter { it.second.isNotEmpty() }
                if (pages.isEmpty()) {
                    EmptyLibrary(Icons.Rounded.Edit, if (query.isBlank()) "No Highlights" else "No Matches", if (query.isBlank()) "Select text on a page and pick a colour to highlight it." else "Try a different search.")
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        pages.forEach { (page, list) ->
                            item(key = "hp-$page") {
                                val title = library.history.firstOrNull { com.example.liquidsurf.data.Highlights.pageKey(it.url) == page }?.title?.takeIf { it.isNotBlank() }
                                    ?: com.example.liquidsurf.web.displayHost(page)
                                LibraryRow(title = title, url = page, onOpen = { onOpen(page) }, onDelete = null, time = I18n.fmt("{n} highlights", LocalLang.current, "n" to list.size))
                            }
                            items(list.size, key = { "h-" + list[it].id }) { i ->
                                val h = list[i]
                                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().clickable { onOpen(page) }.padding(start = Gutter + 8.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) {
                                    Box(Modifier.size(width = 4.dp, height = 36.dp).clip(RoundedCornerShape(2.dp)).background(Color(com.example.liquidsurf.data.Highlights.COLORS[h.color])))
                                    androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
                                    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                                        androidx.compose.material3.Text("“" + h.text + "”", style = AppTheme.type.subhead, color = c.label, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        if (h.note.isNotBlank()) androidx.compose.material3.Text(h.note, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    }
                                    Box(Modifier.size(36.dp).clip(CircleShape).clickable {
                                        Confirm.ask("Delete Highlight?", h.text.take(80), "Delete") { com.example.liquidsurf.data.Highlights.remove(h.id) }
                                    }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, "Delete", tint = c.tertiaryLabel, modifier = Modifier.size(16.dp)) }
                                }
                            }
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
                            item(key = "h-" + device.id) {
                                androidx.compose.material3.Text(device.name, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = c.secondaryLabel,
                                    modifier = Modifier.padding(start = Gutter, top = 14.dp, bottom = 4.dp))
                            }
                            items(tabs.size, key = { device.id + "-" + it }) { index ->
                                val t = tabs[index]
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
                            LibraryRow(title = b.title, url = b.url, onOpen = { onOpen(b.url) }, onDelete = { Confirm.ask("Remove from Reading List?", "The copy saved for reading offline is deleted too.", "Remove") { library.removeReading(b) } },
                                onHold = { sheet = b.title to (pageActions(b.url) + SheetAction("Remove", Icons.Rounded.Close, danger = true) {
                                Confirm.ask("Remove from Reading List?", "The copy saved for reading offline is deleted too.", "Remove") { library.removeReading(b) }
                            }) })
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
                    val lang = LocalLang.current
                    fun key(h: com.example.liquidsurf.data.HistoryEntry) = h.url + h.time
                    fun toggle(h: com.example.liquidsurf.data.HistoryEntry) { chosen = if (key(h) in chosen) chosen - key(h) else chosen + key(h) }
                    if (chosen.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Cancel", style = AppTheme.type.headline, color = c.secondaryLabel, modifier = Modifier.clip(CircleShape).clickable { chosen = emptySet() }.padding(8.dp))
                            androidx.compose.material3.Text("${chosen.size}", style = AppTheme.type.headline, color = c.label,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f))
                            Text("Delete", style = AppTheme.type.headline, color = Color(0xFFFF453A), modifier = Modifier.clip(CircleShape).clickable {
                                val gone = library.history.filter { key(it) in chosen }
                                Confirm.ask("Delete from History?", I18n.fmt("{n} visits are deleted from your history on every device.", lang, "n" to gone.size), "Delete") {
                                    gone.forEach(library::removeHistory)
                                    chosen = emptySet()
                                }
                            }.padding(8.dp))
                        }
                    }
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
                                    onOpen = { if (chosen.isEmpty()) onOpen(h.url) else toggle(h) },
                                    onDelete = if (chosen.isEmpty()) ({ Confirm.ask("Delete from History?", "This visit is deleted from your history on every device.", "Delete") { library.removeHistory(h) } }) else null,
                                    time = clock.format(java.util.Date(h.time)),
                                    onHold = { toggle(h) },
                                    picked = if (chosen.isEmpty()) null else key(h) in chosen,
                                )
                            }
                        }
                        item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
                    }
                }
            }
        }
        sheet?.let { (title, actions) -> ActionSheet(title, actions) { sheet = null } }
        naming?.let { (title, initial, done) -> NameDialog(title, initial, "Save", done) { naming = null } }
        editing?.let { b -> EditBookmark(b) { editing = null } }
    }
}

/**
 * Folders first, then the bookmarks in the open one. In your own order they can be dragged by the
 * handle; searching looks through every folder.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookmarkList(
    query: String,
    onOpen: (String) -> Unit,
    onMenu: (Bookmark) -> Unit,
    onFolderMenu: (String, () -> Unit) -> Unit,
    onNewFolder: () -> Unit,
) {
    val c = AppTheme.colors
    val library = LocalStore.current.library
    var folder by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var sort by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) } // 0 your order, 1 newest, 2 name
    val folders = library.folders()
    if (folder.isNotEmpty() && folder !in folders) folder = ""
    val searching = query.isNotBlank()
    val shown = library.bookmarks
        .filter { if (searching) it.title.contains(query, true) || it.url.contains(query, true) else (it.folder ?: "") == folder }
        .let { list -> when (sort) { 1 -> list.sortedByDescending { it.time }; 2 -> list.sortedBy { it.title.lowercase() }; else -> list } }
    androidx.activity.compose.BackHandler(enabled = folder.isNotEmpty()) { folder = "" }

    if (!searching) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (folder.isEmpty()) {
                Text("New Folder", style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onNewFolder).padding(vertical = 6.dp, horizontal = 2.dp))
            } else {
                Row(Modifier.clip(CircleShape).clickable { folder = "" }.padding(vertical = 6.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    androidx.compose.material3.Text(folder, style = AppTheme.type.headline, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.weight(1f))
            Text(listOf("My Order", "Newest", "A–Z")[sort], style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
                modifier = Modifier.clip(CircleShape).clickable { sort = (sort + 1) % 3 }.padding(vertical = 6.dp, horizontal = 2.dp))
        }
    }

    if (shown.isEmpty() && (searching || folder.isNotEmpty() || folders.isEmpty())) {
        EmptyLibrary(Icons.Rounded.Bookmarks, if (!searching) "No Bookmarks" else "No Matches", if (!searching) "Add pages from the ••• menu." else "Try a different search.")
        return
    }
    val rowHeight = with(androidx.compose.ui.platform.LocalDensity.current) { 60.dp.toPx() }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    var carried by remember { mutableStateOf<String?>(null) }
    var finger by remember { mutableStateOf(0f) }
    var area by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    // Holding one near the top or bottom keeps moving it, with the list.
    androidx.compose.runtime.LaunchedEffect(carried) {
        val url = carried ?: return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(140)
            val step = when {
                finger > area.bottom - rowHeight * 1.6f -> 1
                finger < area.top + rowHeight -> -1
                else -> 0
            }
            if (step != 0 && library.moveBookmark(url, step)) list.scrollBy(step * rowHeight)
        }
    }
    LazyColumn(Modifier.fillMaxSize().onGloballyPositioned { area = it.boundsInRoot() }, state = list) {
        if (!searching && folder.isEmpty()) {
            items(folders, key = { "folder:$it" }) { name ->
                Row(
                    Modifier.fillMaxWidth().combinedClickable(onClick = { folder = name }, onLongClick = { onFolderMenu(name) { folder = "" } })
                        .padding(start = Gutter, end = 16.dp, top = 11.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)).background(c.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Folder, null, tint = c.accent, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(13.dp))
                    androidx.compose.material3.Text(name, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    androidx.compose.material3.Text("${library.bookmarks.count { it.folder == name }}", style = AppTheme.type.footnote, color = c.secondaryLabel)
                }
            }
        }
        items(shown, key = { it.url }) { b ->
            var dragged by remember { mutableStateOf(0f) }
            var handleTop by remember { mutableStateOf(0f) }
            Box(Modifier.animateItem()) {
                LibraryRow(
                    title = b.title, url = b.url, onOpen = { onOpen(b.url) }, onDelete = null, onHold = { onMenu(b) },
                    handle = if (sort == 0 && !searching) {
                        {
                            Icon(
                                Icons.Rounded.DragHandle, "Reorder", tint = c.tertiaryLabel,
                                modifier = Modifier.padding(start = 6.dp).size(30.dp).padding(4.dp)
                                    .onGloballyPositioned { handleTop = it.positionInRoot().y }
                                    .pointerInput(b.url) {
                                    detectVerticalDragGestures(onDragEnd = { dragged = 0f; carried = null }, onDragCancel = { dragged = 0f; carried = null }) { change, dy ->
                                        change.consume()
                                        carried = b.url
                                        finger = handleTop + change.position.y
                                        dragged += dy
                                        if (dragged > rowHeight * 0.6f && library.moveBookmark(b.url, 1)) dragged -= rowHeight
                                        if (dragged < -rowHeight * 0.6f && library.moveBookmark(b.url, -1)) dragged += rowHeight
                                    }
                                },
                            )
                        }
                    } else null,
                )
            }
        }
        item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
    }
}

@Composable
private fun EditBookmark(bookmark: Bookmark, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val library = LocalStore.current.library
    var title by remember(bookmark) { mutableStateOf(bookmark.title) }
    var url by remember(bookmark) { mutableStateOf(bookmark.url) }
    var folder by remember(bookmark) { mutableStateOf(bookmark.folder ?: "") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val top = I18n.tr("None", LocalLang.current)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.elevated,
        title = { Text("Edit Bookmark", style = AppTheme.type.headline, color = c.label) },
        text = {
            Column {
                SheetField("Name", title) { title = it }
                Spacer(Modifier.height(8.dp))
                SheetField("Address", url) { url = it }
                Spacer(Modifier.height(12.dp))
                Text("Folder", style = AppTheme.type.footnote, color = c.secondaryLabel)
                Spacer(Modifier.height(6.dp))
                PickRow(listOf("" to top) + library.folders().map { it to it }, folder) { folder = it }
            }
        },
        confirmButton = {
            Text("Save", style = AppTheme.type.headline, color = c.accent, modifier = Modifier.clickable {
                // Left where it was: say nothing about folders, as before.
                val place = if (folder.isEmpty() && bookmark.folder == null) null else folder
                if (library.editBookmark(bookmark, title, url, place)) onDismiss()
                else localToast(context, "That address is already bookmarked", android.widget.Toast.LENGTH_SHORT).show()
            }.padding(8.dp))
        },
        dismissButton = { Text("Cancel", style = AppTheme.type.headline, color = c.secondaryLabel, modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp)) },
    )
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryRow(
    title: String, url: String, onOpen: () -> Unit, onDelete: (() -> Unit)?, time: String? = null,
    onHold: (() -> Unit)? = null, picked: Boolean? = null, handle: (@Composable () -> Unit)? = null,
) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = onOpen, onLongClick = onHold)
            .padding(start = Gutter, end = 10.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (picked != null) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (picked) c.accent else c.tertiaryLabel.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                if (picked) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(12.dp))
        }
        SiteIcon(url, Modifier.size(38.dp), corner = 9.dp)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            androidx.compose.material3.Text(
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
        handle?.invoke()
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
