package com.example.liquidsurf.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.blurredBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.menuGlass
import com.example.liquidsurf.ui.theme.quiet
import com.example.liquidsurf.web.WebPrefs
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.History
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.web.normalizeToUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

@Composable
fun OmniBar(
    initialText: String,
    backdrop: GlassBackdrop,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = AppTheme.colors
    var field by remember {
        mutableStateOf(TextFieldValue(initialText, TextRange(0, initialText.length)))
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var navHosts by remember { mutableStateOf<List<String>>(emptyList()) }
    val library = LocalStore.current.library
    // Your own history first: sites to jump straight to, and searches you've made before.
    val local = remember(field.text, library.history.size, library.bookmarks.size) { localSuggestions(library, field.text.trim()) }
    val sites = local.filterIsInstance<Suggest.Site>()
    val past = local.filterIsInstance<Suggest.Past>()
    // Sites for ANY name, not just ones you've visited: popular sites we know, plus the websites Google's
    // own suggestions point at (so typing "you" offers youtube.com, not only a search for it).
    val known = remember(field.text) { popularSites(field.text.trim()) }
    val rows = remember(sites, past, suggestions, navHosts, known) {
        val seen = HashSet<String>()
        buildList<Suggest> {
            val hosts = HashSet<String>()
            val all = ArrayList<Suggest.Site>()
            // Closest match first: a site you already use, else the most popular site that starts with the text.
            (sites.filter { it.host.startsWith(field.text.trim().lowercase().removePrefix("www.")) } + known + sites + navHosts.map {
                Suggest.Site("https://$it", it, "")
            }).forEach { if (hosts.add(it.host)) all.add(it) }
            all.take(3).forEach { add(it) }
            past.take(2).forEach { if (seen.add(it.query.lowercase())) add(it) }
            suggestions.forEach { if (size < 7 && seen.add(it.lowercase())) add(Suggest.Web(it)) }
        }
    }

    // Live Google suggestions, debounced.
    LaunchedEffect(field.text) {
        val q = field.text.trim()
        if (!WebPrefs.searchSuggestions || q.isEmpty() || q.startsWith("http")) {
            suggestions = emptyList(); navHosts = emptyList()
            return@LaunchedEffect
        }
        delay(140)
        val r = fetchSuggestions(q)
        suggestions = r.first; navHosts = r.second
    }

    val hostView = androidx.compose.ui.platform.LocalView.current
    fun go(text: String) {
        hostView.context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.hideSoftInputFromWindow(hostView.windowToken, 0)
        focusManager.clearFocus()
        keyboard?.hide()
        onSubmit(text)
    }

    // Voice search uses the phone's speech recogniser (no microphone permission of our own).
    val context = androidx.compose.ui.platform.LocalContext.current
    val voice = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { go(it) }
    }
    fun listen() {
        runCatching {
            voice.launch(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM))
        }.onFailure { com.example.liquidsurf.ui.localToast(context, "Voice search isn't available on this device", android.widget.Toast.LENGTH_SHORT).show() }
    }
    LaunchedEffect(Unit) {
        if (com.example.liquidsurf.web.WebHostBridge.voiceRequest) { com.example.liquidsurf.web.WebHostBridge.voiceRequest = false; listen() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .blurredBackdrop(backdrop, 28.dp)
            .background(if (c.isDark) Color.Black.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Nothing typed yet: your most visited and recent sites (they give way to results as you type).
            val untouched = field.text.isBlank() || field.text == initialText
            val visited = remember(library.history.size) { visitedSites(library) }
            AnimatedVisibility(
                visible = untouched && (visited.first.isNotEmpty() || visited.second.isNotEmpty()),
                enter = fadeIn() + slideInVertically { it / 4 },
                exit = fadeOut(),
            ) {
                ZeroSuggestions(visited.first, visited.second, backdrop) { go(it) }
            }

            // Suggestions, closest to the field at the bottom.
            AnimatedVisibility(
                visible = !untouched && rows.isNotEmpty(),
                enter = fadeIn() + slideInVertically { it / 4 },
                exit = fadeOut() + slideOutVertically { it / 4 },
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .liquidGlass(backdrop, menuGlass(c.isDark).quiet(), corner = 24.dp)
                        .padding(vertical = 6.dp),
                ) {
                    rows.forEach { r ->
                        val text = when (r) { is Suggest.Site -> r.host; is Suggest.Past -> r.query; is Suggest.Web -> r.query }
                        SuggestionRow(
                            text = if (r is Suggest.Site && r.title.isNotBlank()) r.title else text,
                            sub = if (r is Suggest.Site && r.title.isNotBlank()) r.host else null,
                            icon = r,
                            onClick = { go(if (r is Suggest.Site) r.url else text) },
                            onFill = { field = TextFieldValue(text, TextRange(text.length)) },
                        )
                    }
                }
            }

            // The editable address field.
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .liquidGlass(backdrop, menuGlass(c.isDark).quiet(), corner = 26.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (field.text.looksLikeUrl()) Icons.Rounded.Language else Icons.Rounded.Search,
                    null,
                    tint = c.secondaryLabel,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                AddressField(
                    value = field,
                    onValueChange = { field = it },
                    onGo = { go(field.text) },
                    modifier = Modifier.weight(1f),
                )
                if (field.text.isEmpty() || field.text == initialText) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Mic, "Voice search", tint = c.accent, modifier = Modifier.size(22.dp).clickable { listen() })
                }
                if (field.text.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Rounded.Cancel, "Clear",
                        tint = c.tertiaryLabel,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { field = TextFieldValue("") },
                    )
                }
            }
        }
    }
}

/**
 * Android's own one-line field. Dragging its cursor handle moves smoothly and scrolls at the
 * edges, which Compose's text field does not do for a long address.
 */
@Composable
private fun AddressField(value: TextFieldValue, onValueChange: (TextFieldValue) -> Unit, onGo: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val style = AppTheme.type.body
    val typeface = androidx.compose.ui.platform.LocalFontFamilyResolver.current
        .resolve(style.fontFamily, style.fontWeight ?: androidx.compose.ui.text.font.FontWeight.Normal).value as? android.graphics.Typeface
    val hint = I18n.tr("Search or enter website", LocalLang.current)
    val changed by androidx.compose.runtime.rememberUpdatedState(onValueChange)
    val go by androidx.compose.runtime.rememberUpdatedState(onGo)
    val accent = c.accent.toArgb()

    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { context ->
            android.widget.EditText(context).apply {
                background = null
                setPadding(0, 0, 0, 0)
                isSingleLine = true
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
                imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO
                setText(value.text)
                selectAll()
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(t: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(t: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(t: android.text.Editable?) {
                        val now = t?.toString().orEmpty()
                        changed(TextFieldValue(now, TextRange(selectionEnd.coerceIn(0, now.length))))
                    }
                })
                setOnEditorActionListener { _, _, _ -> go(); true }
                post {
                    requestFocus()
                    context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.showSoftInput(this, 0)
                }
            }
        },
        update = { view ->
            view.typeface = typeface
            view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, style.fontSize.value)
            view.setTextColor(c.label.toArgb())
            view.setHintTextColor(c.tertiaryLabel.toArgb())
            view.hint = hint
            view.highlightColor = c.accent.copy(alpha = 0.32f).toArgb()
            val density = view.resources.displayMetrics.density
            view.textCursorDrawable = android.graphics.drawable.GradientDrawable().apply {
                setSize((2 * density).toInt(), 0)
                setColor(accent)
            }
            view.textSelectHandle?.mutate()?.let { it.setTint(accent); view.setTextSelectHandle(it) }
            view.textSelectHandleLeft?.mutate()?.let { it.setTint(accent); view.setTextSelectHandleLeft(it) }
            view.textSelectHandleRight?.mutate()?.let { it.setTint(accent); view.setTextSelectHandleRight(it) }
            // Set from outside (a suggestion's fill arrow, the clear button): show it, cursor at the end.
            if (view.text.toString() != value.text) {
                view.setText(value.text)
                view.setSelection(view.text.length)
            }
        },
    )
}

@Composable
private fun SuggestionRow(text: String, sub: String?, icon: Suggest, onClick: () -> Unit, onFill: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (icon) {
            is Suggest.Site -> SiteIcon(icon.url, Modifier.size(24.dp), corner = 7.dp, iconPadding = 3.dp)
            is Suggest.Past -> Icon(Icons.Rounded.History, null, tint = c.secondaryLabel, modifier = Modifier.size(22.dp))
            is Suggest.Web -> Icon(
                if (icon.query.contains(".") && !icon.query.contains(" ")) Icons.Rounded.Language else Icons.Rounded.Search,
                null, tint = c.secondaryLabel, modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, style = AppTheme.type.footnote, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        Icon(
            Icons.Rounded.ArrowOutward, "Fill",
            tint = c.tertiaryLabel,
            modifier = Modifier
                .size(18.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFill,
                ),
        )
    }
}

private fun String.looksLikeUrl(): Boolean =
    startsWith("http") || (contains(".") && !contains(" "))

/** Firefox-style Google suggest endpoint returns ["q", ["s1","s2",...]]. Best-effort. */
internal suspend fun fetchSuggestions(query: String): Pair<List<String>, List<String>> = withContext(Dispatchers.IO) {
    runCatching {
        val url = URL(
            "https://suggestqueries.google.com/complete/search?client=chrome&q=" +
                URLEncoder.encode(query, "UTF-8")
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 2500
            readTimeout = 2500
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        val root = JSONArray(body)
        val arr = root.getJSONArray(1)
        // client=chrome also says which entries are websites ("NAVIGATION") rather than searches.
        val types = runCatching { root.getJSONObject(4).getJSONArray("google:suggesttype") }.getOrNull()
        val queries = ArrayList<String>(); val sites = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val v = arr.getString(i)
            if (types != null && i < types.length() && types.getString(i) == "NAVIGATION") {
                val host = runCatching { android.net.Uri.parse(if (v.contains("://")) v else "https://$v").host }.getOrNull()
                if (host != null) sites.add(host.removePrefix("www."))
            } else queries.add(v)
        }
        queries to sites
    }.getOrDefault(emptyList<String>() to emptyList())
}

private val POPULAR = ("google.com youtube.com facebook.com instagram.com twitter.com x.com whatsapp.com wikipedia.org amazon.com reddit.com " +
    "netflix.com linkedin.com microsoft.com apple.com bing.com yahoo.com twitch.tv tiktok.com pinterest.com github.com stackoverflow.com " +
    "spotify.com discord.com telegram.org gmail.com outlook.com office.com live.com paypal.com ebay.com aliexpress.com temu.com shein.com " +
    "booking.com tripadvisor.com airbnb.com uber.com cnn.com bbc.com bbc.co.uk nytimes.com theguardian.com washingtonpost.com reuters.com " +
    "bloomberg.com forbes.com medium.com quora.com imdb.com tumblr.com snapchat.com zoom.us dropbox.com drive.google.com docs.google.com " +
    "maps.google.com translate.google.com news.google.com chatgpt.com openai.com claude.ai anthropic.com gemini.google.com duckduckgo.com " +
    "adobe.com canva.com figma.com notion.so slack.com trello.com atlassian.com cloudflare.com wordpress.com blogspot.com " +
    "steampowered.com epicgames.com roblox.com minecraft.net ea.com playstation.com xbox.com nintendo.com ign.com twitch.com " +
    "hepsiburada.com trendyol.com sahibinden.com n11.com gittigidiyor.com yemeksepeti.com getir.com technopat.net donanimhaber.com " +
    "sozcu.com.tr hurriyet.com.tr milliyet.com.tr sabah.com.tr ntv.com.tr cnnturk.com haberturk.com eksisozluk.com bloomberght.com " +
    "turkcell.com.tr vodafone.com.tr turktelekom.com.tr isbank.com.tr ziraatbank.com.tr garantibbva.com.tr akbank.com tcdd.gov.tr e-devlet.gov.tr turkiye.gov.tr " +
    "mynet.com onedio.com trt.net.tr trthaber.com beinsports.com.tr mackolik.com fotomac.com.tr " +
    "spiegel.de bild.de zeit.de tagesschau.de dw.com amazon.de ebay.de otto.de elpais.com elmundo.es marca.com as.com mercadolibre.com " +
    "lemonde.fr lefigaro.fr orange.fr amazon.fr amazon.co.uk amazon.es amazon.it").split(" ")

/** Well-known sites whose name starts with [q] (most popular first), so any common site is one tap away. */
internal fun popularSites(q: String): List<Suggest.Site> {
    val n = q.lowercase().removePrefix("www.").trim()
    if (n.length < 2 || n.contains(" ") || n.startsWith("http")) return emptyList()
    return POPULAR.filter { d -> d.startsWith(n) || d.substringBefore('.').startsWith(n) }
        .sortedBy { d -> if (d.substringBefore('.') == n || d.startsWith("$n.")) 0 else 1 }   // exact name first, order kept otherwise
        .take(3).map { Suggest.Site("https://$it", it, "") }
}

// normalizeToUrl is reused on submit by the caller.
internal fun submitText(text: String): String = normalizeToUrl(text)

/** What can show in the address-bar list: a site from your history, a past search, or a web suggestion. */
internal sealed class Suggest {
    data class Site(val url: String, val host: String, val title: String) : Suggest()
    data class Past(val query: String) : Suggest()
    data class Web(val query: String) : Suggest()
}

private val SEARCH_PARAMS = listOf("q", "query", "text", "p", "search_query", "k")

internal fun localSuggestions(lib: com.example.liquidsurf.data.Library, q: String): List<Suggest> {
    val n = q.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.")
    if (n.length < 2) return emptyList()
    // Sites: group history + bookmarks by host; prefer hosts that start with what you typed, then by visits.
    val byHost = LinkedHashMap<String, MutableList<Pair<String, String>>>()
    (lib.bookmarks.map { it.url to it.title } + lib.history.map { it.url to it.title }).forEach { (u, t) ->
        val host = runCatching { android.net.Uri.parse(u).host }.getOrNull()?.removePrefix("www.") ?: return@forEach
        byHost.getOrPut(host) { mutableListOf() }.add(u to t)
    }
    val sites = byHost.entries
        .filter { (h, l) -> h.contains(n) || (n.length >= 3 && l.any { it.second.lowercase().contains(n) }) }
        .sortedWith(compareByDescending<Map.Entry<String, MutableList<Pair<String, String>>>> { it.key.startsWith(n) || it.key.substringBefore('.') == n }
            .thenByDescending { it.value.size })
        .take(2)
        .map { (h, l) ->
            val title = l.firstOrNull { android.net.Uri.parse(it.first).path.orEmpty().length <= 1 }?.second?.takeIf { it.isNotBlank() }
                ?: l.first().second
            Suggest.Site("https://$h", h, title.take(60))
        }
    // Pages deeper inside sites, with their whole address, so one profile or article can be told apart.
    val pages = byHost.values.flatten()
        .filter { (u, _) -> u.startsWith("http") && pageAddress(u).contains('/') && !isSearchPage(u) }
        .groupBy { (u, _) -> pageAddress(u) }.entries
        .filter { (address, l) -> address.lowercase().contains(n) || (n.length >= 3 && l.any { it.second.lowercase().contains(n) }) }
        .sortedWith(compareByDescending<Map.Entry<String, List<Pair<String, String>>>> { it.key.lowercase().startsWith(n) }.thenByDescending { it.value.size })
        .take(3)
        .map { (address, l) -> Suggest.Site(l.first().first, address, l.first().second.take(60)) }
    // Past searches: the query of search-engine pages you visited.
    val seen = HashSet<String>()
    val past = ArrayList<Suggest.Past>()
    for (e in lib.history) {
        val uri = runCatching { android.net.Uri.parse(e.url) }.getOrNull() ?: continue
        val term = SEARCH_PARAMS.firstNotNullOfOrNull { k -> uri.getQueryParameter(k) }?.trim() ?: continue
        if (term.length < 2 || !term.lowercase().contains(n) || !seen.add(term.lowercase())) continue
        if (!isSearchPage(e.url)) continue
        past.add(Suggest.Past(term)); if (past.size >= 3) break
    }
    // A typed path ("github.com/some…") means a page, so those come first.
    return (if (n.contains('/')) pages + sites else sites + pages) + past
}

private fun isSearchPage(url: String): Boolean {
    val uri = android.net.Uri.parse(url)
    val engine = uri.host?.let { h -> listOf("google", "bing", "duckduckgo", "yahoo", "yandex", "ecosia", "brave", "startpage").any { h.contains(it) } } == true
    return engine && SEARCH_PARAMS.any { uri.getQueryParameter(it) != null }
}

/** The address as people read it: no "https://", no "www.", no trailing slash. */
internal fun pageAddress(url: String): String =
    url.substringAfter("://").removePrefix("www.").substringBefore('#').trimEnd('/')

/** (most visited sites, recently visited pages) from the history. */
private fun visitedSites(lib: com.example.liquidsurf.data.Library): Pair<List<Suggest.Site>, List<Suggest.Site>> {
    fun host(u: String) = runCatching { android.net.Uri.parse(u).host }.getOrNull()?.removePrefix("www.")
    val history = lib.history.filter { it.url.startsWith("http") }
    val most = history.groupBy { host(it.url) }.entries
        .filter { it.key != null }
        .sortedByDescending { it.value.size }
        .take(5)
        .map { (h, visits) -> Suggest.Site("https://" + android.net.Uri.parse(visits.first().url).host, h!!, com.example.liquidsurf.web.SiteNames.name(h)) }
    val recent = history.distinctBy { it.url }.take(4)
        .map { Suggest.Site(it.url, pageAddress(it.url), it.title.ifBlank { host(it.url).orEmpty() }) }
    return most to recent
}

@Composable
private fun ZeroSuggestions(most: List<Suggest.Site>, recent: List<Suggest.Site>, backdrop: GlassBackdrop, onOpen: (String) -> Unit) {
    val c = AppTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .liquidGlass(backdrop, menuGlass(c.isDark).quiet(), corner = 24.dp)
            // Scrolls if the keyboard leaves little room.
            .heightIn(max = 380.dp).verticalScroll(rememberScrollState(), reverseScrolling = true)
            .padding(vertical = 8.dp),
    ) {
        if (recent.isNotEmpty()) {
            ZeroHeader("Recently Visited")
            recent.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(r.url) }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SiteIcon(r.url, Modifier.size(26.dp), corner = 7.dp, iconPadding = 3.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.title, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(r.host, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (most.isNotEmpty()) {
            ZeroHeader("Most Visited")
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                most.forEach { m ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onOpen(m.url) }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SiteIcon(m.url, Modifier.size(48.dp), corner = 24.dp, fetch = true, soft = true)
                        Spacer(Modifier.height(5.dp))
                        Text(m.title, style = AppTheme.type.caption, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(5 - most.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ZeroHeader(text: String) {
    Text(text, style = AppTheme.type.caption, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 2.dp))
}
