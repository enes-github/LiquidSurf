package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.Extensions
import com.example.liquidsurf.web.ScriptMeta
import com.example.liquidsurf.web.StoreApi
import com.example.liquidsurf.web.StoreClient
import com.example.liquidsurf.web.StoreScript
import com.example.liquidsurf.web.StoreSort
import com.example.liquidsurf.web.UserScripts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Extension Store's state: what was loaded (and cached), the search, the script being looked at. */
object StoreModel {
    /** Rows of the landing page by key: null = loading, empty = not available (left out). */
    val rows = mutableStateMapOf<String, List<StoreScript>?>()
    var results by mutableStateOf<List<StoreScript>?>(emptyList())
    var query by mutableStateOf("")
    var site by mutableStateOf<String?>(null)
    /** null: most relevant first (Greasy Fork refuses sorted lists to apps, so the pills are optional). */
    var sort by mutableStateOf<StoreSort?>(null)
    /** Sorted listings were refused this session: their rows and pills stay hidden. */
    var sortedRefused by mutableStateOf(false)
    /** Greasy Fork's search was refused (it is not open to apps): a site's listing or the scripts loaded here instead. */
    var searchRefused by mutableStateOf(false)
    /** The results' page (one more is asked for only when you scroll to the end) and whether there may be more. */
    private var page = 1
    var more by mutableStateOf(false)
    private var loadingMore = false
    var detail by mutableStateOf<StoreScript?>(null)
    var detailMeta by mutableStateOf<ScriptMeta?>(null)
    var offline by mutableStateOf(false)
    /** The site whose panel the store was opened from ("Works on this site"). */
    var openedFor by mutableStateOf<String?>(null)
    /** The script page was opened from the results (Back returns there) or from the landing page. */
    var fromResults = false
    private var client: StoreClient? = null

    fun client(context: android.content.Context): StoreClient = client ?: run {
        val ua = runCatching { android.webkit.WebSettings.getDefaultUserAgent(context) }.getOrDefault("Mozilla/5.0 (Linux; Android)")
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1"
        StoreClient(java.io.File(context.cacheDir, "store"), StoreApi.userAgent(ua, version.orEmpty())).also { client = it }
    }

    const val POPULAR = "popular"; const val TOP = "top"; const val NEW = "new"; const val UPDATED = "updated"; const val HERE = "here"

    /** The landing rows, one request at a time (each cached for hours); a row that can't be had is left out. */
    suspend fun loadLanding(context: android.content.Context) {
        val c = client(context)
        // The site in front, then a row per popular site (Greasy Fork's per-site listings). Its sorted lists
        // (popular, top rated, new, updated) are refused to apps, so they are not asked for.
        val plan = buildList {
            openedFor?.let { add(HERE to StoreApi.siteUrl(StoreApi.siteKey(it))) }
            StoreApi.ROW_SITES.forEach { add("site:$it" to StoreApi.siteUrl(it)) }
        }
        plan.forEach { (k, _) -> if (rows[k] == null) rows[k] = null }
        var anything = false
        for ((key, url) in plan) {
            val list = withContext(Dispatchers.IO) { StoreApi.parseList(c.get(url)) }
            rows[key] = list.orEmpty()
            if (list != null) anything = true
            kotlinx.coroutines.delay(600)      // spaced, never a burst
        }
        offline = !anything
    }

    fun featured(): List<StoreScript> = StoreApi.featured(rows.values.filterNotNull().flatten())

    suspend fun search(context: android.content.Context) {
        val c = client(context)
        results = null; page = 1; more = false
        // Without Greasy Fork's search: a site's name or address opens its listing; other words look through the
        // scripts loaded here.
        if (site == null && searchRefused) {
            val asSite = StoreApi.siteFor(query)
            if (asSite != null) site = asSite
            else { results = StoreApi.localSearch(rows.values.filterNotNull().flatten(), query); return }
        }
        val url = site?.let { StoreApi.siteUrl(it, sort) } ?: StoreApi.searchUrl(query, sort)
        val got = withContext(Dispatchers.IO) { StoreApi.parseList(c.get(url)) }
        // A sorted list refused: back to most relevant, and no more sort pills this session.
        if (got == null && sort != null && c.lastStatus[url] == 403) { sortedRefused = true; sort = null; search(context); return }
        if (got == null && site == null && c.lastStatus[url] == 403) { searchRefused = true; search(context); return }
        results = got ?: emptyList()
        more = got != null && got.size >= 20 && (site != null || !searchRefused)
    }

    /** The next page of a site's (or a search's) scripts, one at a time. */
    suspend fun loadMore(context: android.content.Context) {
        if (!more || loadingMore) return
        loadingMore = true
        try {
            val next = page + 1
            val url = site?.let { StoreApi.siteUrl(it, sort, next) } ?: StoreApi.searchUrl(query, sort, next)
            val got = withContext(Dispatchers.IO) { StoreApi.parseList(client(context).get(url)) }
            if (got == null || got.isEmpty()) { more = false; return }
            page = next
            results = (results.orEmpty() + got).distinctBy { it.id }
            more = got.size >= 20
        } finally { loadingMore = false }
    }

    suspend fun loadDetail(context: android.content.Context, s: StoreScript) {
        detail = s; detailMeta = null
        if (s.codeUrl.isBlank()) return
        val code = withContext(Dispatchers.IO) { client(context).get(s.codeUrl) }
        detailMeta = code?.let { UserScripts.parse(it) }
    }

    /** Whether a store script is installed here (its address, else its name and author). */
    fun installed(s: StoreScript): Boolean = Extensions.scripts.any {
        it.sourceUrl.contains("/scripts/${s.id}") || (it.meta.name == s.name && (s.author.isBlank() || it.meta.author.isBlank() || it.meta.author == s.author))
    }
}

private val Wash = listOf(0xFF5E5CE6, 0xFF0A84FF, 0xFF30D158, 0xFFFF9F0A, 0xFFFF375F, 0xFFBF5AF2, 0xFF64D2FF)
private fun washOf(id: Long) = Color(Wash[((id % Wash.size) + Wash.size).toInt() % Wash.size])

@Composable
private fun ScriptIcon(s: StoreScript, size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(washOf(s.id)), contentAlignment = Alignment.Center) {
        androidx.compose.material3.Text(s.name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?", style = AppTheme.type.headline, color = Color.White)
    }
}

@Composable
private fun StoreSearch(initial: String, onSubmit: (String) -> Unit) {
    val c = AppTheme.colors
    var q by remember { mutableStateOf(initial) }
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().height(46.dp).clip(CircleShape)
            .background(if (c.isDark) Color.White.copy(0.10f) else Color.Black.copy(0.06f)).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(Icons.Rounded.Search, null, tint = c.secondaryLabel, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(q, { q = it.take(100) }, singleLine = true, modifier = Modifier.weight(1f),
            textStyle = AppTheme.type.callout.copy(color = c.label), cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (q.isNotBlank()) onSubmit(q.trim()) }),
            decorationBox = { inner -> if (q.isEmpty()) Text("Search user scripts", style = AppTheme.type.callout, color = c.tertiaryLabel); inner() })
    }
}

@Composable
private fun Skeleton(w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp) {
    val c = AppTheme.colors
    Box(Modifier.width(w).height(h).clip(RoundedCornerShape(8.dp)).background(if (c.isDark) Color.White.copy(0.10f) else Color.Black.copy(0.07f)))
}

/** Settings → Extensions → Extension Store: featured scripts, rows, sites, search. */
@Composable
internal fun ColumnScope.ExtensionStorePage(onOpenPage: (String) -> Unit, onOpenUrl: (String) -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { StoreModel.loadLanding(context) }
    StoreSearch("") { q -> StoreModel.query = q; StoreModel.site = null; scope.launch { StoreModel.search(context) }; onOpenPage("storeresults") }

    // Featured: big glass cards from the best-liked scripts loaded (never downloaders or anything filtered out).
    val featured = StoreModel.featured()
    val loading = StoreModel.rows.values.any { it == null }
    if (featured.isNotEmpty()) {
        val pager = rememberPagerState { featured.size }
        HorizontalPager(pager, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().height(184.dp).padding(top = 6.dp)) { i ->
            val s = featured[i]
            val wash = washOf(s.id)
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp))
                    .background(Brush.radialGradient(listOf(wash, wash.copy(alpha = 0.35f).compositeOver(Color(0xFF101018))), radius = 900f, center = androidx.compose.ui.geometry.Offset.Zero))
                    .background(Brush.verticalGradient(listOf(Color.White.copy(0.16f), Color.Transparent), endY = 220f))
                    .border(1.dp, Color.White.copy(0.22f), RoundedCornerShape(26.dp))
                    .clickable { StoreModel.fromResults = false; scope.launch { StoreModel.loadDetail(context, s) }; onOpenPage("storescript") }
                    .padding(16.dp),
            ) {
                Column {
                    Text("Featured", style = AppTheme.type.caption2.copy(fontWeight = FontWeight.Bold), color = Color.White.copy(0.85f))
                    androidx.compose.material3.Text(s.name, style = AppTheme.type.title3.copy(fontWeight = FontWeight.ExtraBold), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    androidx.compose.material3.Text(s.description, style = AppTheme.type.subhead, color = Color.White.copy(0.9f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                androidx.compose.material3.Text("★ ${s.good} · ${StoreApi.short(s.totalInstalls)}", style = AppTheme.type.caption, color = Color.White.copy(0.9f), modifier = Modifier.align(Alignment.BottomStart))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
            featured.indices.forEach { i ->
                val on = i == pager.currentPage
                Box(Modifier.padding(horizontal = 3.dp).size(width = if (on) 16.dp else 6.dp, height = 6.dp).clip(CircleShape).background(if (on) c.accent else c.tertiaryLabel))
            }
        }
    } else if (loading) {
        Box(Modifier.padding(16.dp)) { Skeleton(358.dp, 168.dp) }
    }

    // Yours, with their versions.
    val mine = Extensions.items().filter { it.script }
    if (mine.isNotEmpty()) {
        StoreSection("Your Extensions", "Manage") { onOpenPage("extensions") }
        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(mine, key = { it.id }) { i ->
                Row(Modifier.clip(RoundedCornerShape(18.dp)).background(if (c.isDark) Color.White.copy(0.08f) else Color.White)
                    .clickable { ExtNav.selected = i.id; onOpenPage("extension") }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(washOf(i.id.hashCode().toLong())), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.Text(i.name.take(1).uppercase(), color = Color.White, style = AppTheme.type.callout.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        androidx.compose.material3.Text(i.name, style = AppTheme.type.callout.copy(fontWeight = FontWeight.SemiBold), color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(130.dp))
                        androidx.compose.material3.Text(i.version, style = AppTheme.type.caption, color = c.secondaryLabel)
                    }
                }
            }
        }
    }

    StoreModel.openedFor?.let { site -> StoreRow(StoreModel.HERE, "Works on This Site", StoreApi.siteKey(site), onOpenPage) }
    StoreApi.ROW_SITES.forEach { site -> StoreRow("site:$site", I18n.fmt("For {site}", LocalLang.current, "site" to StoreApi.siteName(site)), null, onOpenPage, translate = false) }

    StoreSection("Made For", null) {}
    androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StoreApi.SITES.forEach { site ->
            StoreChip(StoreApi.siteName(site), false, translate = false) {
                StoreModel.site = site; StoreModel.query = ""; scope.launch { StoreModel.search(context) }; onOpenPage("storeresults")
            }
        }
    }

    if (StoreModel.offline && !loading && featured.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("You're offline", style = AppTheme.type.headline, color = c.label)
            Text("Showing what was saved earlier.", style = AppTheme.type.subhead, color = c.secondaryLabel)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.clip(CircleShape).background(c.accent).clickable { scope.launch { StoreModel.loadLanding(context) } }.padding(horizontal = 18.dp, vertical = 8.dp)) {
                Text("Try Again", style = AppTheme.type.headline, color = Color.White)
            }
        }
    }
    // Rows that couldn't be had (the site refuses lists to apps, or no connection): the site itself, in a tab.
    if (StoreModel.offline || StoreModel.rows.values.any { it != null && it.isEmpty() }) ExploreOnGreasyFork(onOpenUrl)
    Note("Scripts from Greasy Fork, written by its community. LiquidSurf checks each one before you install it.")
}

/** Greasy Fork itself, in a normal tab: for whatever the store can't list here. Its install links open our card. */
@Composable
private fun ExploreOnGreasyFork(onOpenUrl: (String) -> Unit) {
    Group { ActionRow("Explore on Greasy Fork", null) { onOpenUrl("https://greasyfork.org/") } }
}

@Composable
private fun StoreSection(title: String, action: String?, translate: Boolean = true, onAction: () -> Unit) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (translate) Text(title, style = AppTheme.type.title3.copy(fontWeight = FontWeight.ExtraBold), color = c.label, modifier = Modifier.weight(1f))
        else androidx.compose.material3.Text(title, style = AppTheme.type.title3.copy(fontWeight = FontWeight.ExtraBold), color = c.label, modifier = Modifier.weight(1f))
        if (action != null) androidx.compose.material3.Text(I18n.tr(action, LocalLang.current), style = AppTheme.type.subhead, color = c.accent,
            modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 6.dp, vertical = 4.dp))
    }
}

/** A sideways row; left out when its listing isn't available (a site that refuses sorted lists, say). */
@Composable
private fun StoreRow(key: String, title: String, subtitle: String?, onOpenPage: (String) -> Unit, translate: Boolean = true) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = StoreModel.rows[key]
    if (list != null && list.isEmpty()) return
    if (key !in StoreModel.rows) return
    StoreSection(title, subtitle, translate = translate) {}
    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (list == null) items(3) { Column(Modifier.width(150.dp)) { Skeleton(40.dp, 40.dp); Spacer(Modifier.height(10.dp)); Skeleton(120.dp, 12.dp); Spacer(Modifier.height(6.dp)); Skeleton(70.dp, 10.dp) } }
        else items(list.take(12), key = { it.id }) { s ->
            Column(
                Modifier.width(150.dp).clip(RoundedCornerShape(20.dp)).background(if (c.isDark) Color.White.copy(0.08f) else Color.White)
                    .clickable { StoreModel.fromResults = false; scope.launch { StoreModel.loadDetail(context, s) }; onOpenPage("storescript") }.padding(12.dp),
            ) {
                ScriptIcon(s, 40.dp)
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.Text(s.name, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.Bold), color = c.label, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
                androidx.compose.material3.Text(s.author, style = AppTheme.type.caption, color = c.secondaryLabel, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                androidx.compose.material3.Text(
                    when (key) {
                        StoreModel.POPULAR -> I18n.fmt("{n} today", LocalLang.current, "n" to StoreApi.short(s.dailyInstalls))
                        StoreModel.NEW -> s.created
                        StoreModel.UPDATED -> s.updated
                        else -> "★ ${s.good} · ${StoreApi.short(s.totalInstalls)}"
                    }, style = AppTheme.type.caption, color = c.secondaryLabel,
                )
            }
        }
    }
}

@Composable
private fun StoreChip(label: String, on: Boolean, translate: Boolean = true, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(
        Modifier.height(34.dp).clip(CircleShape).background(if (on) c.accent else if (c.isDark) Color.White.copy(0.10f) else Color.White)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (translate) Text(label, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = if (on) Color.White else c.label)
        else androidx.compose.material3.Text(label, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = if (on) Color.White else c.label)
    }
}

/** Search results (or a site's scripts), with the sort pills. */
@Composable
internal fun ColumnScope.StoreResultsPage(onOpenPage: (String) -> Unit, onOpenUrl: (String) -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    StoreSearch(StoreModel.site ?: StoreModel.query) { q -> StoreModel.query = q; StoreModel.site = null; scope.launch { StoreModel.search(context) } }
    // Sort pills only while the site answers sorted lists (it refuses them to apps for now): tapping one again goes back
    // to most relevant.
    if (!StoreModel.sortedRefused) androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(StoreSort.POPULAR to "Most Popular", StoreSort.NEW to "New", StoreSort.TOP to "Top Rated", StoreSort.UPDATED to "Updated").forEach { (s, label) ->
            StoreChip(label, StoreModel.sort == s) { StoreModel.sort = if (StoreModel.sort == s) null else s; scope.launch { StoreModel.search(context) } }
        }
    }
    val list = StoreModel.results
    if (StoreModel.searchRefused || StoreModel.offline) ExploreOnGreasyFork(onOpenUrl)
    if (StoreModel.searchRefused && StoreModel.site == null)
        Note("Greasy Fork's search isn't open to apps, so this looks through the scripts loaded here. Type a site (like youtube.com) to see all of its scripts.")
    Spacer(Modifier.height(6.dp))
    Group {
        when {
            list == null -> repeat(4) { i ->
                if (i > 0) RowDivider()
                Column(Modifier.padding(14.dp)) { Skeleton(220.dp, 14.dp); Spacer(Modifier.height(8.dp)); Skeleton(300.dp, 11.dp); Spacer(Modifier.height(6.dp)); Skeleton(160.dp, 11.dp) }
            }
            list.isEmpty() -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No scripts found", style = AppTheme.type.headline, color = c.label)
                Text("Try other words, or a site's name.", style = AppTheme.type.subhead, color = c.secondaryLabel)
            }
            else -> list.forEachIndexed { i, s ->
                // Reaching the end asks for the next page (once each).
                if (i == list.lastIndex && StoreModel.more) LaunchedEffect(list.size) { StoreModel.loadMore(context) }
                if (i > 0) RowDivider()
                Row(Modifier.fillMaxWidth().clickable { StoreModel.fromResults = true; scope.launch { StoreModel.loadDetail(context, s) }; onOpenPage("storescript") }.padding(12.dp)) {
                    ScriptIcon(s, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        androidx.compose.material3.Text(s.name, style = AppTheme.type.callout.copy(fontWeight = FontWeight.Bold), color = c.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (s.description.isNotBlank()) androidx.compose.material3.Text(s.description, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        androidx.compose.material3.Text(listOf(s.author, I18n.fmt("{n} installs", LocalLang.current, "n" to StoreApi.short(s.totalInstalls)), "★ ${s.good}", s.updated)
                            .filter { it.isNotBlank() }.joinToString(" · "), style = AppTheme.type.caption, color = c.secondaryLabel, maxLines = 1)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (StoreModel.installed(s)) Text("Installed", style = AppTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = Color(0xFF30D158),
                        modifier = Modifier.clip(CircleShape).background(Color(0xFF30D158).copy(0.16f)).padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
        }
    }
}

/** One script: numbers, description, where it runs and what it asks for, Install (the install card), its page. */
@Composable
internal fun ColumnScope.StoreScriptPage(onOpenUrl: (String) -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lang = LocalLang.current
    val s = StoreModel.detail ?: return
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        ScriptIcon(s, 64.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            androidx.compose.material3.Text(s.name, style = AppTheme.type.title3.copy(fontWeight = FontWeight.ExtraBold), color = c.label, maxLines = 3, overflow = TextOverflow.Ellipsis)
            androidx.compose.material3.Text(listOf(s.author, I18n.tr("User script", lang)).filter { it.isNotBlank() }.joinToString(" · "), style = AppTheme.type.footnote, color = c.secondaryLabel)
        }
    }
    Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (c.isDark) Color.White.copy(0.08f) else Color.White)) {
        listOf("★ ${s.good}" to I18n.tr("good ratings", lang), StoreApi.short(s.totalInstalls) to I18n.tr("installs", lang),
            s.updated to I18n.tr("updated", lang), s.created.take(4) to I18n.tr("created", lang)).forEach { (v, l) ->
            Column(Modifier.weight(1f).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.material3.Text(v, style = AppTheme.type.callout.copy(fontWeight = FontWeight.Bold), color = c.label, maxLines = 1)
                androidx.compose.material3.Text(l, style = AppTheme.type.caption2, color = c.secondaryLabel)
            }
        }
    }
    if (s.description.isNotBlank()) androidx.compose.material3.Text(s.description, style = AppTheme.type.callout, color = c.label, modifier = Modifier.padding(horizontal = 16.dp))
    val meta = StoreModel.detailMeta
    GroupLabel("Runs On")
    Group {
        Column(Modifier.padding(14.dp)) {
            if (meta == null) Skeleton(200.dp, 12.dp)
            else (meta.matches + meta.includes).ifEmpty { listOf(I18n.tr("All sites", lang)) }.take(12).forEach {
                androidx.compose.material3.Text(it, style = AppTheme.type.subhead, color = c.label)
            }
        }
    }
    GroupLabel("What It Asks For")
    Group {
        Column(Modifier.padding(14.dp)) {
            val grants = meta?.supportedGrants?.filter { it != "none" }.orEmpty()
            if (meta == null) Skeleton(160.dp, 12.dp)
            else if (grants.isEmpty() && meta.connects.isEmpty()) Text("Nothing beyond the page", style = AppTheme.type.subhead, color = c.label)
            else {
                if (grants.isNotEmpty()) androidx.compose.material3.Text(grants.map { grantLabel(it, lang) }.distinct().joinToString(" · "), style = AppTheme.type.subhead, color = c.label)
                if (meta.connects.isNotEmpty()) androidx.compose.material3.Text(I18n.tr("Connects To", lang) + ": " + meta.connects.joinToString(", "), style = AppTheme.type.footnote, color = c.secondaryLabel)
            }
        }
    }
    Group { ActionRow("View on Greasy Fork", null) { onOpenUrl(s.pageUrl) } }
    Spacer(Modifier.height(10.dp))
    val installed = StoreModel.installed(s)
    Box(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(52.dp).clip(CircleShape)
            .background(if (installed || s.codeUrl.isBlank()) c.fill else c.accent)
            .clickable(enabled = !installed && s.codeUrl.isNotBlank()) { scope.launch { ExtInstall.fromAddress(context, s.codeUrl) } },
        contentAlignment = Alignment.Center,
    ) { Text(if (installed) "Installed" else "Install…", style = AppTheme.type.headline, color = if (installed) c.secondaryLabel else Color.White) }
    Note("Scripts from Greasy Fork, written by its community. LiquidSurf checks each one before you install it.")
}

private fun Color.compositeOver(bg: Color): Color {
    val a = alpha
    return Color(red * a + bg.red * (1 - a), green * a + bg.green * (1 - a), blue * a + bg.blue * (1 - a), 1f)
}
