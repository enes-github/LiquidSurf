package com.example.liquidsurf.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.example.liquidsurf.ui.theme.chromeGlass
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
    val library = LocalStore.current.library
    var rows by remember { mutableStateOf<List<Suggest>>(emptyList()) }
    // What Google last said. It stays until the next answer arrives, so the list doesn't shrink and
    // grow again on every letter.
    val web = remember { arrayOf(emptyList<String>(), emptyList<String>()) }

    LaunchedEffect(field.text, library.history.size, library.bookmarks.size) {
        val q = field.text.trim()
        if (q.isEmpty()) {
            web[0] = emptyList(); web[1] = emptyList(); rows = emptyList()
            return@LaunchedEffect
        }
        // Your own history first: sites to jump straight to, and searches you've made before.
        val bookmarks = library.bookmarks.toList()
        val history = library.history.toList()
        val local = withContext(Dispatchers.Default) { localSuggestions(bookmarks, history, q) }
        val ask = WebPrefs.searchSuggestions && !q.startsWith("http")
        if (!ask) { web[0] = emptyList(); web[1] = emptyList() }
        rows = suggestionRows(q, local, web[0], web[1])
        if (!ask) return@LaunchedEffect
        delay(140)
        val answer = fetchSuggestions(q)
        web[0] = answer.first; web[1] = answer.second
        rows = suggestionRows(q, local, web[0], web[1])
    }

    val hostView = androidx.compose.ui.platform.LocalView.current
    val editor = remember { arrayOfNulls<android.widget.EditText>(1) }
    fun hideKeyboard() {
        editor[0]?.clearFocus()
        hostView.context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.hideSoftInputFromWindow(hostView.windowToken, 0)
        focusManager.clearFocus()
        keyboard?.hide()
    }
    fun go(text: String) {
        hideKeyboard()
        onSubmit(text)
    }
    // Back, a new tab from outside, anything else that removes the overlay.
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { hideKeyboard() } }
    val openedAt = remember { android.os.SystemClock.uptimeMillis() }
    fun dismiss() {
        // The field is still rising with the keyboard: a second tap meant for it must not close search.
        if (android.os.SystemClock.uptimeMillis() - openedAt < 400) return
        hideKeyboard()
        onDismiss()
    }
    /** A tap anywhere on the bar belongs to the field. */
    fun focusField() { editor[0]?.let(::raiseKeyboard) }
    // Text put into the field by the app (clear, a suggestion's arrow). Typing never comes this way.
    var replacement by remember { mutableStateOf(0 to initialText) }
    fun replaceText(text: String) {
        field = TextFieldValue(text, TextRange(text.length))
        replacement = replacement.first + 1 to text
    }

    // Voice search uses the phone's speech recogniser (no microphone permission of our own).
    val context = androidx.compose.ui.platform.LocalContext.current
    val omniLang = LocalLang.current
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
                onClick = { dismiss() },
            ),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(top = 10.dp),
        ) {
            // Above the field, in ONE place: your most visited and recent sites while nothing is typed, the
            // suggestions while you type. They cross-fade in place (no sliding cards), and the box changes size
            // smoothly; the rows keep their identity so a new letter doesn't rebuild the list.
            val untouched = field.text.isBlank() || field.text == initialText
            val visited = remember(library.history.size) { visitedSites(library) }
            // The list only grows while you type (fewer matches leave room instead of the box jumping down and up);
            // it starts again when the text is cleared.
            val tallest = remember { intArrayOf(0) }
            if (untouched) tallest[0] = 0 else tallest[0] = maxOf(tallest[0], rows.size)
            val mode = when {
                !untouched && rows.isNotEmpty() -> 2
                untouched && (visited.first.isNotEmpty() || visited.second.isNotEmpty()) -> 1
                else -> 0
            }
            // ONE card above the field: the same place, size behaviour and frosted fill whether it shows your recent and
            // most visited sites (nothing typed) or the suggestions (while you type); only what is inside cross-fades.
            if (mode != 0) {
                Column(
                    Modifier
                        .padding(start = 12.dp, end = 12.dp)
                        .consumeTaps()
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .liquidGlass(backdrop, menuGlass(c.isDark).quiet(), corner = 24.dp)
                        .animateContentSize(Motion.soft()),
                ) {
                    androidx.compose.animation.Crossfade(mode, animationSpec = Motion.standard(), label = "omniCard") { m ->
                        if (m == 1) ZeroContent(visited.first, visited.second) { go(it) }
                        else Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = ROW_HEIGHT * tallest[0].coerceAtMost(MAX_ROWS) + 12.dp, max = ROW_HEIGHT * MAX_ROWS + 12.dp)
                                .padding(vertical = 6.dp),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                        rows.forEach { r ->
                                val text = when (r) { is Suggest.Site -> r.host; is Suggest.Past -> r.query; is Suggest.Web -> r.query; is Suggest.Shortcut -> r.match.url }
                                androidx.compose.runtime.key(r.javaClass.simpleName + text) {
                                    SuggestionRow(
                                        text = if (r is Suggest.Shortcut) shortcutLabel(r.match, omniLang)
                                            else if (r is Suggest.Site && r.title.isNotBlank()) r.title else text,
                                        sub = if (r is Suggest.Site && r.title.isNotBlank()) r.host else null,
                                        icon = r,
                                        onClick = { go(if (r is Suggest.Site) r.url else text) },
                                        onFill = { replaceText(text) },
                                        onHold = {
                                            // Forget where it came from: the visits to that page, or that search.
                                            val mine = library.history.filter { visit ->
                                                when (r) {
                                                    is Suggest.Site -> pageAddress(visit.url) == pageAddress(r.url) ||
                                                        (!r.host.contains('/') && android.net.Uri.parse(visit.url).host?.removePrefix("www.") == r.host)
                                                    is Suggest.Past -> android.net.Uri.parse(visit.url).let { u -> u.isHierarchical && SEARCH_PARAMS.any { k -> u.getQueryParameter(k)?.trim().equals(r.query, true) } }
                                                    is Suggest.Web, is Suggest.Shortcut -> false
                                                }
                                            }
                                            if (mine.isEmpty()) localToast(context, "That one isn't from your history", android.widget.Toast.LENGTH_SHORT).show()
                                            else Confirm.ask("Delete from History?", I18n.fmt("{n} visits are deleted from your history on every device.", omniLang, "n" to mine.size), "Delete") {
                                                mine.forEach(library::removeHistory)
                                                localToast(context, "Removed from history", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // The editable address field. The margin around it is part of the bar, not "outside".
            Box(Modifier.fillMaxWidth().consumeTaps { focusField() }.padding(horizontal = 12.dp).padding(vertical = 10.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    // The same frosted fill as the card above it (not the full liquid glass, which was too much here).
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
                    replacement = replacement,
                    onReady = { editor[0] = it },
                    onValueChange = { field = it },
                    onGo = { go(field.text) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                Spacer(Modifier.width(8.dp))
                // One fixed place for the buttons, so the field never changes width while you type.
                Row(Modifier.width(if (initialText.isEmpty()) 22.dp else 50.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (field.text.isEmpty() || field.text == initialText) {
                        Icon(Icons.Rounded.Mic, "Voice search", tint = c.accent, modifier = Modifier.size(22.dp).clickable { listen() })
                    }
                    if (field.text.isNotEmpty()) {
                        if (field.text == initialText) Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.Rounded.Cancel, "Clear",
                            tint = c.tertiaryLabel,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { replaceText(""); focusField() },
                        )
                    }
                }
            }
            }
        }
    }
}

private val ROW_HEIGHT = 50.dp
private const val MAX_ROWS = 6

/** The list under what is typed: sites to jump to, searches made before, then Google's ideas. */
private fun suggestionRows(q: String, local: List<Suggest>, queries: List<String>, navigations: List<String>): List<Suggest> {
    val sites = local.filterIsInstance<Suggest.Site>()
    val past = local.filterIsInstance<Suggest.Past>()
    // Sites for ANY name, not just ones you've visited: popular sites we know, plus the websites Google's
    // own suggestions point at (so typing "you" offers youtube.com, not only a search for it).
    val all = ArrayList<Suggest.Site>()
    val hosts = HashSet<String>()
    // Closest match first: a site you already use, else the most popular site that starts with the text.
    (sites.filter { it.host.startsWith(q.lowercase().removePrefix("www.")) } + popularSites(q) + sites +
        navigations.map { Suggest.Site("https://$it", it, "") }).forEach { if (hosts.add(it.host)) all.add(it) }
    val seen = HashSet<String>()
    return buildList {
        // A search shortcut runs first: say which one.
        com.example.liquidsurf.web.Bangs.match(q)?.let { add(Suggest.Shortcut(it)) }
        all.take(3).forEach { add(it) }
        past.take(2).forEach { if (seen.add(it.query.lowercase())) add(it) }
        queries.forEach { if (size < MAX_ROWS && seen.add(it.lowercase())) add(Suggest.Web(it)) }
    }
}

/** Keeps a tap from reaching the dimmed page behind, which would close search. */
@Composable
private fun Modifier.consumeTaps(onTap: () -> Unit = {}): Modifier =
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTap)

/**
 * Android's own one-line field. Dragging its cursor handle moves smoothly and scrolls at the
 * edges, which Compose's text field does not do for a long address.
 *
 * The field owns its text and cursor. Writing them back from Compose state while someone types
 * made the cursor fall behind, so text only goes in when [replacement]'s number changes.
 */
@Composable
private fun AddressField(
    replacement: Pair<Int, String>,
    onReady: (android.widget.EditText) -> Unit,
    onValueChange: (TextFieldValue) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val style = AppTheme.type.body
    val typeface = androidx.compose.ui.platform.LocalFontFamilyResolver.current
        .resolve(style.fontFamily, style.fontWeight ?: androidx.compose.ui.text.font.FontWeight.Normal).value as? android.graphics.Typeface
    val hint = I18n.tr("Search or enter website", LocalLang.current)
    val changed by androidx.compose.runtime.rememberUpdatedState(onValueChange)
    val go by androidx.compose.runtime.rememberUpdatedState(onGo)
    val applied = remember { IntArray(1) }
    val styled = remember { arrayOfNulls<Any>(1) }

    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { context ->
            android.widget.EditText(context).apply {
                // A fixed size matters: with "wrap content" every letter asked for a new layout, which Compose
                // runs after the field has already placed the cursor, leaving it drawn behind the text.
                layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                gravity = android.view.Gravity.CENTER_VERTICAL
                background = null
                setPadding(0, 0, 0, 0)
                isSingleLine = true
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
                imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO
                setText(replacement.second)
                applied[0] = replacement.first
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
                onReady(this)
                post { raiseKeyboard(this) }
            }
        },
        update = { view ->
            val look = listOf(typeface, style.fontSize.value, c.label, c.tertiaryLabel, c.accent, hint)
            if (styled[0] != look) {
                styled[0] = look
                val accent = c.accent.toArgb()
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
            }
            // A suggestion's fill arrow or the clear button: show it, cursor at the end.
            if (applied[0] != replacement.first) {
                applied[0] = replacement.first
                view.setText(replacement.second)
                view.setSelection(view.text.length)
            }
        },
    )
}

/**
 * Focus the field and bring up the keyboard. Asking while the app is still opening (the Search
 * shortcut or widget) is silently ignored by Android, so it asks again until the keyboard is there.
 */
private fun raiseKeyboard(field: android.widget.EditText, triesLeft: Int = 8) {
    if (!field.isAttachedToWindow) return
    field.requestFocus()
    if (field.hasWindowFocus()) {
        field.context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.showSoftInput(field, 0)
    }
    field.postDelayed({
        val up = field.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime()) == true
        if (!up && triesLeft > 0 && field.isFocused) raiseKeyboard(field, triesLeft - 1)
    }, 250)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SuggestionRow(text: String, sub: String?, icon: Suggest, onClick: () -> Unit, onFill: () -> Unit, onHold: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .combinedClickable(onClick = onClick, onLongClick = onHold)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (icon) {
            is Suggest.Site -> SiteIcon(icon.url, Modifier.size(24.dp), corner = 7.dp, iconPadding = 3.dp)
            is Suggest.Shortcut -> Box(
                Modifier.height(24.dp).clip(RoundedCornerShape(7.dp)).background(if (icon.match.bang.own) Color(0xFF30D158) else c.accent).padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Text("!" + icon.match.bang.keyword, style = AppTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1) }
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
    data class Shortcut(val match: com.example.liquidsurf.web.BangMatch) : Suggest()
    data class Site(val url: String, val host: String, val title: String) : Suggest()
    data class Past(val query: String) : Suggest()
    data class Web(val query: String) : Suggest()
}

private val SEARCH_PARAMS = listOf("q", "query", "text", "p", "search_query", "k")

internal fun localSuggestions(
    bookmarks: List<com.example.liquidsurf.data.Bookmark>,
    history: List<com.example.liquidsurf.data.HistoryEntry>,
    q: String,
): List<Suggest> {
    val n = q.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.")
    if (n.length < 2) return emptyList()
    // Sites: group history + bookmarks by host; prefer hosts that start with what you typed, then by visits.
    val byHost = LinkedHashMap<String, MutableList<Pair<String, String>>>()
    (bookmarks.map { it.url to it.title } + history.map { it.url to it.title }).forEach { (u, t) ->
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
    for (e in history) {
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
    // The site's own name (google.com.tr -> "google"), so look-alikes such as bravehearts.shop don't count.
    val engine = uri.host?.let { h -> com.example.liquidsurf.web.Domains.registrable(h).substringBefore('.') in
        setOf("google", "bing", "duckduckgo", "yahoo", "yandex", "ecosia", "brave", "startpage") } == true
    return engine && SEARCH_PARAMS.any { uri.getQueryParameter(it) != null }
}

/** The address as people read it: no "https://", no "www.", no trailing slash. */
internal fun pageAddress(url: String): String =
    url.substringAfter("://").removePrefix("www.").substringBefore('#').trimEnd('/')

/** (most visited sites, recently visited pages) from the history. */
private fun visitedSites(lib: com.example.liquidsurf.data.Library): Pair<List<Suggest.Site>, List<Suggest.Site>> {
    fun host(u: String) = runCatching { android.net.Uri.parse(u).host }.getOrNull()?.removePrefix("www.")
    val history = lib.history.filter { it.url.startsWith("http") }
    // One site, one entry: www.huffpost.com and m.huffpost.com count together.
    val most = history.groupBy { host(it.url)?.let { h -> com.example.liquidsurf.web.Domains.registrable(h) } }.entries
        .filter { it.key != null }
        .sortedByDescending { it.value.size }
        .take(5)
        .map { (h, visits) -> Suggest.Site("https://" + android.net.Uri.parse(visits.first().url).host, h!!, com.example.liquidsurf.web.SiteNames.name(h)) }
    val recent = history.distinctBy { it.url }.take(4)
        .map { Suggest.Site(it.url, pageAddress(it.url), it.title.ifBlank { host(it.url).orEmpty() }) }
    return most to recent
}

@Composable
private fun ZeroContent(most: List<Suggest.Site>, recent: List<Suggest.Site>, onOpen: (String) -> Unit) {
    val c = AppTheme.colors
    Column(
        // Inside the shared card (which gives the background). Scrolls if the keyboard leaves little room.
        Modifier.fillMaxWidth()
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
                        androidx.compose.material3.Text(r.title, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        androidx.compose.material3.Text(m.title, style = AppTheme.type.caption, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

/** "Search Wikipedia for “istanbul”", or "Open Wikipedia" when nothing follows the shortcut. */
internal fun shortcutLabel(m: com.example.liquidsurf.web.BangMatch, lang: String): String =
    if (m.terms.isBlank()) I18n.fmt("Open {site}", lang, "site" to m.bang.name)
    else I18n.fmt("Search {site} for “{q}”", lang, "site" to m.bang.name, "q" to m.terms)
