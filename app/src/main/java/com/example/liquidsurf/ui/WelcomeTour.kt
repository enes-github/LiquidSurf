package com.example.liquidsurf.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.theme.AccentPalette
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.SearchEngines
import com.example.liquidsurf.web.syncWebPrefs
import kotlinx.coroutines.launch

private const val STEPS = 11
private const val TOOLBAR = 2
private const val ACCOUNT = 9

/**
 * First-launch setup, one topic to a page, like the desktop browser's: look, Start Page, search and
 * privacy, the gestures, what's inside, your account. Every choice takes effect as it is made.
 * Skippable; also reachable from Settings → Help & Feedback.
 */
@Composable
fun WelcomeTour(onOpenUrl: (String) -> Unit = {}, onDone: () -> Unit) {
    val c = AppTheme.colors
    var step by rememberSaveable { mutableIntStateOf(0) }
    val signedIn = LocalStore.current.sync.signedIn
    BackHandler { if (step > 0) step-- else onDone() }

    Box(
        Modifier.fillMaxSize().background(c.background).drawBehind {
            drawRect(Brush.radialGradient(listOf(c.accent.copy(alpha = if (c.isDark) 0.30f else 0.18f), Color.Transparent), center = Offset(size.width * 0.12f, 0f), radius = size.width * 1.1f))
            drawRect(Brush.radialGradient(listOf(Color(0xFFBF5AF2).copy(alpha = if (c.isDark) 0.18f else 0.10f), Color.Transparent), center = Offset(size.width, size.height * 0.45f), radius = size.width * 0.9f))
        }.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            // Swipe sideways between the steps too (not on the toolbar step: there a drag moves a button).
            val swipeStep = Modifier.pointerInput(step) {
                if (step == TOOLBAR) return@pointerInput
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onDragEnd = {
                        val far = 72.dp.toPx()
                        if (dx < -far && step < STEPS - 1) step++ else if (dx > far && step > 0) step--
                    },
                ) { _, amount -> dx += amount }
            }
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth().then(swipeStep),
                transitionSpec = {
                    val way = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(320)) { way * it / 5 } + fadeIn(tween(320))) togetherWith
                        (slideOutHorizontally(tween(220)) { -way * it / 5 } + fadeOut(tween(160)))
                },
                label = "step",
            ) { shown ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (shown) {
                        0 -> Welcome()
                        1 -> MakeItYours()
                        TOOLBAR -> {
                            // The same editor as Settings → Toolbar & Gestures → Customize Toolbar; untouched, the bar
                            // stays as it comes.
                            Heading("Your toolbar", "Pick the look and the buttons you want at hand. Drag a button onto a place. Skip this and the usual bar stays.")
                            Column(Modifier.fillMaxWidth()) { CustomizeToolbarPage() }
                        }
                        3 -> YourStartPage()
                        4 -> SearchAndPrivacy()
                        5 -> Gestures()
                        6 -> NewTabsAndSites()
                        7 -> NewReadAndWatch()
                        8 -> Inside()
                        ACCOUNT -> {
                            Heading("Your account", "Sign in to YılanSoft to have bookmarks, history, tabs and colours on every device. You can do this later.")
                            // The account website opens in the browser behind the tour, so the tour ends there.
                            AccountSyncPage(onOpenUrl = { onDone(); onOpenUrl(it) })
                        }
                        else -> AllSet()
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }

            // Back, where you are, onwards.
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                FooterButton(if (step == 0) "Skip" else "Back", strong = false) { if (step == 0) onDone() else step-- }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                    repeat(STEPS) { i ->
                        val width by animateDpAsState(if (i == step) 16.dp else 6.dp, label = "dot")
                        Box(Modifier.padding(horizontal = 2.dp).height(6.dp).width(width).clip(CircleShape).background(if (i == step) c.accent else c.tertiaryLabel.copy(alpha = 0.5f)))
                    }
                }
                val last = step == STEPS - 1
                FooterButton(if (last) "Start Browsing" else if (step == ACCOUNT && !signedIn) "Not Now" else "Next", strong = true) { if (last) onDone() else step++ }
            }
        }
    }
}

@Composable
private fun FooterButton(label: String, strong: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(
        Modifier.height(46.dp).widthIn(min = 84.dp).bounceClick(pressedScale = 0.96f, onClick = onClick).clip(CircleShape)
            .background(if (strong) c.accent else if (c.isDark) Color.White.copy(0.1f) else Color.Black.copy(0.06f)).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = AppTheme.type.headline, color = if (strong) Color.White else c.label, maxLines = 1) }
}

@Composable
private fun Heading(title: String, about: String) {
    val c = AppTheme.colors
    Spacer(Modifier.height(28.dp))
    Text(title, style = AppTheme.type.title1.copy(fontWeight = FontWeight.Bold), color = c.label, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 28.dp))
    Spacer(Modifier.height(8.dp))
    Text(about, style = AppTheme.type.subhead, color = c.secondaryLabel, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun Fact(icon: ImageVector, title: String, text: String) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(c.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.headline, color = c.label)
            Text(text, style = AppTheme.type.footnote, color = c.secondaryLabel)
        }
    }
}

@Composable
private fun Welcome() {
    val float by rememberInfiniteTransition(label = "welcome").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "float",
    )
    Spacer(Modifier.height(72.dp))
    Box(Modifier.size(128.dp).graphicsLayer { translationY = (float - 0.5f) * 18.dp.toPx() }.shadow(24.dp, RoundedCornerShape(34.dp)).clip(RoundedCornerShape(34.dp))) {
        listOf(com.example.liquidsurf.R.drawable.ic_launcher_background, com.example.liquidsurf.R.drawable.ic_launcher_foreground).forEach { layer ->
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(layer), null, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f })
        }
    }
    Heading("Welcome to LiquidSurf", "A fast, private browser with a Liquid Glass look. Let's set it up the way you like; it takes a minute.")
    Fact(Icons.Rounded.Security, "Private by design", "Ads and trackers are blocked from the start")
    Fact(Icons.Rounded.TouchApp, "Made for one hand", "The bar is at the bottom and answers to swipes")
    Fact(Icons.Rounded.Devices, "Everywhere", "Tabs, groups and bookmarks follow you to your computer")
}

@Composable
private fun ColumnScope.MakeItYours() {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    Heading("Make it yours", "Pick a language, a theme, an accent colour and a background. You can change them any time in Settings.")
    // Language first: the rest of the tour then reads in it.
    GroupLabel("Language")
    Group {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            val lang = LocalLang.current
            PickRow(
                Languages.names.mapIndexed { i, n -> i.toString() to (if (i == 0) I18n.tr(n, lang) else n) },
                st.appLanguage.toString(),
            ) { st.updateAppLanguage(it.toInt()) }
        }
    }
    GroupLabel("Theme")
    Group {
        Box(Modifier.padding(16.dp)) { SegmentedControl(listOf("System", "Light", "Dark"), st.themeMode) { st.updateThemeMode(it) } }
        RowDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            AccentPalette.forEachIndexed { i, (name, color) ->
                Box(
                    Modifier.size(34.dp).border(2.dp, if (i == st.accentIndex) c.label else Color.Transparent, CircleShape).padding(4.dp)
                        .clip(CircleShape).background(color).clickable { st.updateAccentIndex(i) },
                    contentAlignment = Alignment.Center,
                ) { if (i == st.accentIndex) Icon(Icons.Rounded.Check, name, tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }
    }
    GroupLabel("Background")
    Group { BackgroundPicker() }
}

@Composable
private fun ColumnScope.YourStartPage() {
    val st = LocalStore.current.settings
    Heading("Your Start Page", "Choose what greets you on a new tab. Favorites can be dragged anywhere you like.")
    Group {
        ToggleRow("Greeting", null, st.startGreeting) { st.updateStartGreeting(it) }
        RowDivider()
        ToggleRow("Date", null, st.startDate) { st.updateStartDate(it) }
        RowDivider()
        ToggleRow("Favorites", "The tiles you pick yourself", st.startFavorites) { st.updateStartFavorites(it) }
        RowDivider()
        ToggleRow("Most Visited", "Big cards for the sites you open most", st.startFrequent) { st.updateStartFrequent(it) }
        RowDivider()
        ToggleRow("Reading List", "Pages you saved for later", st.startReading) { st.updateStartReading(it) }
        RowDivider()
        ToggleRow("Bookmarks", "Your latest bookmarks", st.startBookmarks) { st.updateStartBookmarks(it) }
        RowDivider()
        ToggleRow("News Feed", "Pull it up from the bottom", st.startNews) { st.updateStartNews(it) }
    }
}

@Composable
private fun ColumnScope.SearchAndPrivacy() {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("liquidsurf", android.content.Context.MODE_PRIVATE) }
    var usage by remember { mutableStateOf(prefs.getBoolean("usageData", true)) }
    fun apply() = syncWebPrefs(st)
    Heading("Search and privacy", "Choose where searches go and how strict to be.")
    GroupLabel("Search Engine")
    Group {
        SearchEngines.forEachIndexed { i, engine ->
            if (i > 0) RowDivider()
            Row(Modifier.fillMaxWidth().clickable { st.updateSearchEngine(i); apply() }.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(engine.name, style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
                if (st.searchEngineIndex == i) Icon(Icons.Rounded.Check, null, tint = c.accent, modifier = Modifier.size(20.dp))
            }
        }
    }
    GroupLabel("Privacy")
    Group {
        ToggleRow("Block Ads & Trackers", "Hide banner ads and block tracking networks", st.adBlock) { st.updateAdBlock(it); apply() }
        RowDivider()
        ToggleRow("Always Use Secure Connections", "Use https:// and ask before opening a page without it", st.httpsOnly) { st.updateHttpsOnly(it); apply() }
        RowDivider()
        ToggleRow("Lock Private Tabs", "Ask for your fingerprint or screen lock to open them", st.lockPrivate) { st.updateLockPrivate(it) }
        RowDivider()
        ToggleRow("Anonymous Usage Data", "Totals such as time used and features. Never addresses or searches.", usage) { usage = it; prefs.edit().putBoolean("usageData", it).apply() }
    }
}

@Composable
private fun Gestures() {
    val c = AppTheme.colors
    Heading("Getting around", "The gestures that are easy to miss, moving. Scroll to see them all.")
    GestureTips.forEach { tip ->
        Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).clip(RoundedCornerShape(22.dp)).background(c.elevated)) { GestureCard(tip) }
    }
}

/** New since the last version: tabs and sites. */
@Composable
private fun NewTabsAndSites() {
    Heading("New: tabs and sites", "A few things that are new. Each one is in the menu or in Settings when you want it.")
    FeatureGrid(listOf(
        Icons.Rounded.ViewWeek to ("Tab bar" to "Your tabs in a row by the address bar"),
        Icons.Rounded.UnfoldLess to ("Fold groups" to "Tap a group in the tab bar to fold it"),
        Icons.Rounded.Tune to ("Site panel" to "Tap the site's icon: ads, text size, permissions"),
        Icons.Rounded.CleaningServices to ("Clear a site" to "Forget one site's cookies and data"),
        Icons.Rounded.HideSource to ("Hide items" to "Tap boxes to hide; cookie banners go by themselves"),
        Icons.Rounded.Extension to ("Extensions" to "Scripts and simple Chrome extensions, from a store"),
    ))
}

/** New since the last version: reading, watching and more. */
@Composable
private fun NewReadAndWatch() {
    Heading("New: reading and watching", "Calmer reading, videos that keep playing, and gestures that show where they go.")
    FeatureGrid(listOf(
        Icons.AutoMirrored.Rounded.MenuBook to ("Reader your way" to "Aa for font, size, colours and width"),
        Icons.Rounded.RecordVoiceOver to ("Listen at any speed" to "Pause or change speed without starting over"),
        Icons.Rounded.BorderColor to ("Highlights and notes" to "Select text to mark it or write a note"),
        Icons.Rounded.MusicNote to ("Play in LiquidTube" to "Send music and podcasts to the app"),
        Icons.Rounded.PictureInPictureAlt to ("Picture-in-picture" to "Any video keeps playing in a small window"),
        Icons.Rounded.DeleteSweep to ("Clear by time" to "History and sites' data from the last hour, day or week"),
    ))
}

@Composable
private fun FeatureGrid(items: List<Pair<ImageVector, Pair<String, String>>>) {
    val c = AppTheme.colors
    items.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 20.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { (icon, words) ->
                Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(c.elevated).padding(14.dp)) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(c.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = c.accent, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(words.first, style = AppTheme.type.headline, color = c.label)
                    Text(words.second, style = AppTheme.type.footnote, color = c.secondaryLabel)
                }
            }
        }
    }
}

@Composable
private fun Inside() {
    val c = AppTheme.colors
    Heading("What's inside", "More than a box for addresses.")
    val items = listOf(
        Icons.Rounded.Folder to ("Tab groups" to "Drag one tab onto another"),
        Icons.Rounded.VisibilityOff to ("Private tabs" to "Nothing saved, lockable"),
        Icons.Rounded.Devices to ("Send and continue" to "Move pages between devices"),
        Icons.AutoMirrored.Rounded.MenuBook to ("Reader and offline" to "Calm articles, saved to read later"),
        Icons.Rounded.Translate to ("Translate" to "Any page, in your language"),
        Icons.Rounded.VolumeUp to ("Listen to a page" to "Have it read aloud"),
        Icons.Rounded.FindInPage to ("Find on page" to "Jump from match to match"),
        Icons.Rounded.Download to ("Downloads" to "Pause, resume and rename"),
        Icons.Rounded.Tune to ("Site settings" to "Camera, scripts, text size per site"),
        Icons.Rounded.DesktopWindows to ("Desktop site" to "Ask for the computer version"),
        Icons.Rounded.AddToHomeScreen to ("Home screen" to "Pin sites and a search widget"),
        Icons.Rounded.Print to ("Save as PDF" to "Print or keep any page"),
    )
    items.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 20.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { (icon, words) ->
                Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(c.elevated).padding(14.dp)) {
                    Icon(icon, null, tint = c.accent, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(words.first, style = AppTheme.type.headline, color = c.label)
                    Text(words.second, style = AppTheme.type.footnote, color = c.secondaryLabel)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.AllSet() {
    val c = AppTheme.colors
    val store = LocalStore.current
    val context = LocalContext.current
    fun toast(m: String) = localToast(context, m, android.widget.Toast.LENGTH_LONG).show()
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) kotlinx.coroutines.MainScope().launch { toast(com.example.liquidsurf.data.importFromUri(context, uri, store.library).message) }
    }
    Spacer(Modifier.height(56.dp))
    Box(
        Modifier.size(112.dp).clip(CircleShape).background(Brush.linearGradient(listOf(c.accent, c.accent.copy(alpha = 0.65f)))),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(60.dp)) }
    Heading("You're all set", "Bring your things over from another browser, or just start browsing.")
    Group {
        ActionRow("Import Bookmarks or History", Icons.Rounded.FileDownload) { runCatching { importLauncher.launch(arrayOf("*/*")) } }
        RowDivider()
        ActionRow("Make LiquidSurf the Default Browser", Icons.AutoMirrored.Rounded.OpenInNew) {
            runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    Spacer(Modifier.height(10.dp))
    Fact(Icons.Rounded.Help, "Forgot a gesture?", "Settings → Help & Feedback has them all, and this tour again.")
}
