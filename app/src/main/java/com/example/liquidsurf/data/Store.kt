package com.example.liquidsurf.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import org.json.JSONArray
import org.json.JSONObject

/** Provided to the whole UI so any screen can read settings, bookmarks, history and session. */
val LocalStore = staticCompositionLocalOf<BrowserStore> { error("No BrowserStore provided") }

class BrowserStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
    val settings = AppSettings(prefs).also { it.appContext = context.applicationContext }
    /** The profile this screen shows; "" is the main one. */
    val profile = Profiles.current(context)
    private val data = Profiles.data(context, profile)
    val library = Library(context.applicationContext, data, Profiles.database(profile))
    val session = Session(data)
    val favorites = FavoritesStore(prefs).also { f ->
        val app = context.applicationContext
        f.onChange = { runCatching { com.example.liquidsurf.SearchWidget.refresh(app) } }
    }
    // Only the main profile syncs, whichever one is on screen.
    val sync = SyncManager(context.applicationContext, if (profile.isEmpty()) library else Library(context.applicationContext, prefs), favorites, settings, prefs)
    val backup = BackupManager(context.applicationContext, library, favorites, settings, sync, available = profile.isEmpty())
    init {
        com.example.liquidsurf.web.PrivateProfile.user = if (profile.isEmpty()) null else "user-$profile"
        com.example.liquidsurf.web.SitePrefs.init(prefs)
        com.example.liquidsurf.web.HiddenItems.init(prefs)
        Highlights.init(prefs)
        Thread { com.example.liquidsurf.web.AdBlock.init(context.applicationContext) }.apply { isDaemon = true }.start()
    }
}

// ----------------------------------------------------------------- settings

private val SYNCED = setOf(
    "themeMode",
    "accentIndex",
    "glassRefraction",
    "searchEngine",
    "javaScript",
    "blockPopups",
    "acceptCookies",
    "block3pCookies",
    "textZoom",
    "restoreTabs",
    "searchSuggestions",
    "loadImages",
    "autoplay",
    "forceZoom",
    "safeBrowsing",
    "doNotTrack",
    "clearOnExit",
    "adBlock",
    "stripTracking",
    "blocklistUpdates",
    "glassClarity",
    "hapticFeedback",
    "hideBarOnScroll",
    "swipeAddressBar",
    "pullToRefresh",
    "showFullUrl",
    "autoUpdateCheck",
    "autoMinimize",
    "barExpandOnTap",
    "rightEdgeForward",
    "barCompact",
    "barSlimOnPinned",
    "barFloatingBack",
    "barSwipeHide",
    "barReload",
    "autoMinimizeSeconds",
    "barMiddleButton",
    "toolbarSlots",
    "menuQuickRow",
    "holdHistory",
    "holdTabs",
    "holdAddress",
    "swipeUpTabs",
    "barLook",
    "barTop",
    "tabBar",
    "tabBarClose",
    "tabBarBelow",
    "httpsOnly",
    "externalApps",
    "globalPrivacyControl",
    "blockCookieBanners",
    "autoCloseTabs",
    "playInLiquidTube",
    "pipVideos",
    "readerFont", "readerSize", "readerTheme", "readerWidth", "readerSpacing",
    "saveHistory",
    "desktopByDefault",
    "openInBackground",
    "downloadWifiOnly",
    "downloadNotify",
    "devTools",
    "newTabMode",
    "customSearch",
    "searchShortcuts",
    "homepage",
    "translateLang",
    "startGreeting",
    "startDate",
    "startFavorites",
    "startAutoSuggest",
    "startFrequent",
    "startReading",
    "startBookmarks",
    "startNews",
    "startTileNames",
    "startWash",
    "startFavRows",
    "startFrequentCount",
    "startReadingCount",
    "startBookmarkCount",
    "startTileShape",
    "newsHero",
    "newsImages",
    "newsShowSource",
    "appLanguage",
    "newsLanguage",
    "newsCount",
    "newsProvider",
    "newsTopics",
    "startWashStyle",
    "privateSecure",
    "lockPrivate",
    "site_perms",
    "site_defaults",
)

/**
 * What each synced setting must look like: its type ('b', 'i', 's') and, for numbers, the values the app uses.
 * A record from another device that doesn't fit is skipped (a wrong type stored here would crash every start).
 */
private val SYNCED_INTS = mapOf(
    "themeMode" to 0..2, "accentIndex" to 0..63, "searchEngine" to 0..16, "textZoom" to 50..200, "glassClarity" to 0..2,
    "autoMinimizeSeconds" to 0..600, "barMiddleButton" to 0..16, "holdHistory" to 0..1, "holdTabs" to 0..2, "holdAddress" to 0..2, "barLook" to 0..1, "barTop" to 0..1, "tabBarClose" to 0..1, "tabBarBelow" to 0..1, "autoCloseTabs" to 0..3, "readerFont" to 0..2, "readerSize" to 80..160, "readerTheme" to -1..2, "readerWidth" to 0..2, "readerSpacing" to 0..2, "newTabMode" to 0..1, "startFavRows" to 0..16,
    "startFrequentCount" to 0..64, "startReadingCount" to 0..64, "startBookmarkCount" to 0..64, "startTileShape" to 0..2,
    "appLanguage" to 0..4, "newsLanguage" to 0..4, "newsCount" to 1..200, "startWashStyle" to 0..10_000,
)
private val SYNCED_STRINGS = setOf("toolbarSlots", "menuQuickRow", "customSearch", "searchShortcuts", "homepage", "translateLang", "newsProvider", "newsTopics", "site_perms", "site_defaults")

internal fun syncedType(name: String): Char = when (name) { in SYNCED_INTS -> 'i'; in SYNCED_STRINGS -> 's'; else -> 'b' }

/** themeMode: 0 = follow system, 1 = light, 2 = dark. */
class AppSettings(private val prefs: SharedPreferences) {
    // A setting stored with the wrong type (an older version took one from a bad sync record) would make every
    // read below throw at start; such a value is unusable anyway, so it goes back to its default.
    init {
        val all = prefs.all
        val wrong = SYNCED.filter { name ->
            val v = all[name] ?: return@filter false
            when (syncedType(name)) { 'i' -> v !is Int; 's' -> v !is String; else -> v !is Boolean }
        }
        if (wrong.isNotEmpty()) prefs.edit().apply { wrong.forEach { remove(it) } }.commit()
    }

    var themeMode by mutableStateOf(prefs.getInt("themeMode", 0)); private set
    var accentIndex by mutableStateOf(prefs.getInt("accentIndex", 0)); private set
    var glassRefraction by mutableStateOf(prefs.getBoolean("glassRefraction", true)); private set

    var searchEngineIndex by mutableStateOf(prefs.getInt("searchEngine", 0)); private set
    var javaScript by mutableStateOf(prefs.getBoolean("javaScript", true)); private set
    var blockPopups by mutableStateOf(prefs.getBoolean("blockPopups", true)); private set
    var acceptCookies by mutableStateOf(prefs.getBoolean("acceptCookies", true)); private set
    var blockThirdPartyCookies by mutableStateOf(prefs.getBoolean("block3pCookies", true)); private set
    var textZoom by mutableStateOf(prefs.getInt("textZoom", 100)); private set
    var restoreTabs by mutableStateOf(prefs.getBoolean("restoreTabs", true)); private set

    var searchSuggestions by mutableStateOf(prefs.getBoolean("searchSuggestions", true)); private set
    var loadImages by mutableStateOf(prefs.getBoolean("loadImages", true)); private set
    var autoplay by mutableStateOf(prefs.getBoolean("autoplay", true)); private set
    var forceZoom by mutableStateOf(prefs.getBoolean("forceZoom", false)); private set
    var safeBrowsing by mutableStateOf(prefs.getBoolean("safeBrowsing", true)); private set
    var doNotTrack by mutableStateOf(prefs.getBoolean("doNotTrack", false)); private set
    var clearOnExit by mutableStateOf(prefs.getBoolean("clearOnExit", false)); private set
    var adBlock by mutableStateOf(prefs.getBoolean("adBlock", true)); private set
    var stripTracking by mutableStateOf(prefs.getBoolean("stripTracking", true)); private set
    var blocklistUpdates by mutableStateOf(prefs.getBoolean("blocklistUpdates", true)); private set
    var blocklistUpdated by mutableStateOf(prefs.getLong("blocklistUpdated", 0L)); private set
    /** 0 = Clear (more see-through), 1 = Balanced, 2 = Frosted (most readable). */
    var glassClarity by mutableStateOf(prefs.getInt("glassClarity", 1)); private set

    var hapticFeedback by mutableStateOf(prefs.getBoolean("hapticFeedback", true)); private set
    var hideBarOnScroll by mutableStateOf(prefs.getBoolean("hideBarOnScroll", true)); private set
    var swipeAddressBar by mutableStateOf(prefs.getBoolean("swipeAddressBar", true)); private set
    var pullToRefresh by mutableStateOf(prefs.getBoolean("pullToRefresh", true)); private set
    var showFullUrl by mutableStateOf(prefs.getBoolean("showFullUrl", false)); private set
    var autoUpdateCheck by mutableStateOf(prefs.getBoolean("autoUpdateCheck", true)); private set
    var skippedUpdate by mutableStateOf(prefs.getString("skippedUpdate", "") ?: ""); private set
    /** The version whose "What's New" has been seen (this phone only, never synced). */
    var newsSeen by mutableStateOf(prefs.getString("newsSeen", "") ?: ""); private set
    /** The folded bar opens by a tap only, not by scrolling up. */
    /** A swipe in from the right edge goes forward when there is a page ahead; off, both edges go back (as Android does). */
    var rightEdgeForward by mutableStateOf(prefs.getBoolean("rightEdgeForward", false)); private set
    var barExpandOnTap by mutableStateOf(prefs.getBoolean("barExpandOnTap", false)); private set
    var autoMinimize by mutableStateOf(prefs.getBoolean("autoMinimize", true)); private set
    var barCompact by mutableStateOf(prefs.getBoolean("barCompact", false)); private set
    var barSlimOnPinned by mutableStateOf(prefs.getBoolean("barSlimOnPinned", true)); private set
    var barFloatingBack by mutableStateOf(prefs.getBoolean("barFloatingBack", true)); private set
    var barSwipeHide by mutableStateOf(prefs.getBoolean("barSwipeHide", true)); private set
    var barReload by mutableStateOf(prefs.getBoolean("barReload", true)); private set
    var autoMinimizeSeconds by mutableStateOf(prefs.getInt("autoMinimizeSeconds", 1)); private set
    var barMiddleButton by mutableStateOf(prefs.getInt("barMiddleButton", 0)); private set
    /** The toolbar's bottom-row buttons (see [ToolbarConfig]); empty until customised (then from [barMiddleButton]). */
    var toolbarSlots by mutableStateOf(prefs.getString("toolbarSlots", "") ?: ""); private set
    var menuQuickRow by mutableStateOf(prefs.getString("menuQuickRow", "") ?: ""); private set
    var holdHistory by mutableStateOf(prefs.getInt("holdHistory", 0)); private set
    var holdTabs by mutableStateOf(prefs.getInt("holdTabs", 0)); private set
    var holdAddress by mutableStateOf(prefs.getInt("holdAddress", 0)); private set
    /** Swipe up on the address bar opens the tabs. */
    var swipeUpTabs by mutableStateOf(prefs.getBoolean("swipeUpTabs", true)); private set
    /** The bar's look: 0 floating (a glass capsule above the page), 1 docked (edge to edge, square to the screen). */
    var barLook by mutableStateOf(prefs.getInt("barLook", 0)); private set
    /** Where the address bar is: 0 at the bottom, 1 at the top (the buttons stay at the bottom). */
    var barTop by mutableStateOf(prefs.getInt("barTop", 0)); private set
    /** A row of the open tabs in the bar. */
    var tabBar by mutableStateOf(prefs.getBoolean("tabBar", false)); private set
    /** Close buttons on the tab bar's tabs: 0 the current tab only, 1 every tab. */
    var tabBarClose by mutableStateOf(prefs.getInt("tabBarClose", 0)); private set
    /** The tab bar: 0 above the address bar, 1 below it. */
    var tabBarBelow by mutableStateOf(prefs.getInt("tabBarBelow", 0)); private set
    /** The bottom row as buttons: what was customised, or today's row with the old middle-button choice. */
    val barSlots: List<BarAction> get() = ToolbarConfig.slots(toolbarSlots, barMiddleButton)
    val quickRow: List<QuickAction> get() = ToolbarConfig.quick(menuQuickRow)
    var httpsOnly by mutableStateOf(prefs.getBoolean("httpsOnly", false)); private set
    var externalApps by mutableStateOf(prefs.getBoolean("externalApps", true)); private set
    var globalPrivacyControl by mutableStateOf(prefs.getBoolean("globalPrivacyControl", false)); private set
    /** Answer cookie consent pop-ups with "reject" (or hide them) on every site not allowed in its site panel. */
    var blockCookieBanners by mutableStateOf(prefs.getBoolean("blockCookieBanners", true)); private set
    /** Close tabs not opened for a while: 0 never, 1 a day, 2 a week, 3 a month (see autoCloseDays). */
    var autoCloseTabs by mutableStateOf(prefs.getInt("autoCloseTabs", 0)); private set
    /** The tab view sorted into one section per site (its ••• menu). Kept on this device. */
    var tabsBySite by mutableStateOf(prefs.getBoolean("tabsBySite", false)); private set
    /** The Play in LiquidTube button (and the lookups and station list behind it). */
    var playInLiquidTube by mutableStateOf(prefs.getBoolean("playInLiquidTube", true)); private set
    /** Videos carry on in a picture-in-picture window when you leave the app. */
    var pipVideos by mutableStateOf(prefs.getBoolean("pipVideos", true)); private set
    /** Reader's look (its Aa sheet). */
    var readerLook by mutableStateOf(readReaderLook()); private set
    private fun readReaderLook() = com.example.liquidsurf.web.ReaderLook(prefs.getInt("readerFont", 0), prefs.getInt("readerSize", 100), prefs.getInt("readerTheme", -1),
        prefs.getInt("readerWidth", 1), prefs.getInt("readerSpacing", 1)).clamped()
    var saveHistory by mutableStateOf(prefs.getBoolean("saveHistory", true)); private set
    /** Set tabs aside after this many days unused; 0 never. */
    var oldTabsDays by mutableStateOf(prefs.getInt("oldTabsDays", 0)); private set
    fun updateOldTabsDays(v: Int) { oldTabsDays = v; prefs.edit().putInt("oldTabsDays", v).apply() }
    var desktopByDefault by mutableStateOf(prefs.getBoolean("desktopByDefault", false)); private set
    var openInBackground by mutableStateOf(prefs.getBoolean("openInBackground", false)); private set
    var downloadWifiOnly by mutableStateOf(prefs.getBoolean("downloadWifiOnly", false)); private set
    var downloadNotify by mutableStateOf(prefs.getBoolean("downloadNotify", true)); private set
    var devTools by mutableStateOf(prefs.getBoolean("devTools", true)); private set
    var newTabMode by mutableStateOf(prefs.getInt("newTabMode", 0)); private set
    var customSearch by mutableStateOf(prefs.getString("customSearch", "") ?: ""); private set
    /** Your own search shortcuts ("!rec …"), as JSON (see Bangs). */
    var searchShortcuts by mutableStateOf(prefs.getString("searchShortcuts", "") ?: ""); private set
    var homepage by mutableStateOf(prefs.getString("homepage", "") ?: ""); private set
    var translateLang by mutableStateOf(prefs.getString("translateLang", "") ?: ""); private set

    // The calmer Start Page becomes the default once, for existing installs too (each part can be turned back on).
    init {
        if (!prefs.getBoolean("start_calm", false)) {
            prefs.edit().putBoolean("start_calm", true).putInt("startFavRows", 1)
                .putBoolean("startFrequent", false).putBoolean("startReading", false).putBoolean("startBookmarks", false).apply()
        }
    }
    var startGreeting by mutableStateOf(prefs.getBoolean("startGreeting", true)); private set
    var startDate by mutableStateOf(prefs.getBoolean("startDate", true)); private set
    var startFavorites by mutableStateOf(prefs.getBoolean("startFavorites", true)); private set
    var startAutoSuggest by mutableStateOf(prefs.getBoolean("startAutoSuggest", true)); private set
    var startFrequent by mutableStateOf(prefs.getBoolean("startFrequent", false)); private set
    var startReading by mutableStateOf(prefs.getBoolean("startReading", false)); private set
    var startBookmarks by mutableStateOf(prefs.getBoolean("startBookmarks", false)); private set
    var startNews by mutableStateOf(prefs.getBoolean("startNews", true)); private set
    var startTileNames by mutableStateOf(prefs.getBoolean("startTileNames", true)); private set
    var startWash by mutableStateOf(prefs.getBoolean("startWash", true)); private set
    var startFavRows by mutableStateOf(prefs.getInt("startFavRows", 1)); private set
    var startFrequentCount by mutableStateOf(prefs.getInt("startFrequentCount", 4)); private set
    var startReadingCount by mutableStateOf(prefs.getInt("startReadingCount", 3)); private set
    var startBookmarkCount by mutableStateOf(prefs.getInt("startBookmarkCount", 5)); private set
    var startTileShape by mutableStateOf(prefs.getInt("startTileShape", 2)); private set


    var newsHero by mutableStateOf(prefs.getBoolean("newsHero", false)); private set
    var newsImages by mutableStateOf(prefs.getBoolean("newsImages", true)); private set
    var newsShowSource by mutableStateOf(prefs.getBoolean("newsShowSource", true)); private set
    var appLanguage by mutableStateOf(prefs.getInt("appLanguage", 0)); private set
    var newsLanguage by mutableStateOf(prefs.getInt("newsLanguage", 0)); private set
    var newsCount by mutableStateOf(prefs.getInt("newsCount", 20)); private set
    var newsProvider by mutableStateOf(prefs.getString("newsProvider", "google") ?: "google"); private set
    var newsTopics by mutableStateOf(prefs.getString("newsTopics", "TOP") ?: "TOP"); private set

    var startWashStyle by mutableStateOf(prefs.getInt("startWashStyle", 0)); private set

    var privateSecure by mutableStateOf(prefs.getBoolean("privateSecure", true)); private set
    var lockPrivate by mutableStateOf(prefs.getBoolean("lockPrivate", false)); private set
    /** Offer to save and fill passwords (the browser's own manager). This phone only. */
    var savePasswords by mutableStateOf(prefs.getBoolean("savePasswords", true)); private set

    var onboarded by mutableStateOf(prefs.getBoolean("tour2", false)); private set

    /** The settings that follow your account, as they are stored; only ones you have ever set. */
    fun exported(): List<Pair<String, JSONObject>> = exported(values())

    /** The same, as plain values: quick to copy and to compare. */
    fun values(): Map<String, Any> { val all = prefs.all; return SYNCED.mapNotNull { n -> all[n]?.let { n to it } }.toMap() }

    fun applySync(records: List<JSONObject>) {
        if (records.isEmpty()) return
        val edit = prefs.edit()
        for (r in records) {
            val name = r.optString("key")
            if (name !in SYNCED || r.optBoolean("deleted")) continue
            when (val v = accepted(name, r.optJSONObject("value"))) {
                is Boolean -> edit.putBoolean(name, v)
                is Int -> edit.putInt(name, v)
                is String -> edit.putString(name, v)
                else -> android.util.Log.w("LiquidSurf", "Synced setting $name skipped: not a value this app uses")
            }
        }
        edit.apply()
        val language = appLanguage
        reload()
        if (appLanguage != language) updateAppLanguage(appLanguage)
        com.example.liquidsurf.web.SitePrefs.init(prefs)
        com.example.liquidsurf.web.syncWebPrefs(this)
    }

    /** Settings that stay on this phone (never synced) but belong in a backup; only ones you have ever set. */
    fun ownSettings(): Map<String, Any> {
        val all = prefs.all
        return OWN.mapNotNull { name -> all[name]?.let { acceptedOwn(name, it) }?.let { name to it } }.toMap()
    }

    /** Puts [own] (from a backup, already checked) in place. */
    fun restoreOwn(own: Map<String, Any>) {
        (own["oldTabsDays"] as? Int)?.let(::updateOldTabsDays)
        (own["tabsBySite"] as? Boolean)?.let(::updateTabsBySite)
        (own["savePasswords"] as? Boolean)?.let(::updateSavePasswords)
        (own["watchHours"] as? Int)?.let { prefs.edit().putInt("watchHours", it).apply() }
        (own["usageData"] as? Boolean)?.let { prefs.edit().putBoolean("usageData", it).apply() }
    }

    companion object {
        fun exported(values: Map<String, Any>): List<Pair<String, JSONObject>> = values.mapNotNull { (name, value) ->
            val type = when (value) { is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is String -> "s"; else -> return@mapNotNull null }
            name to JSONObject().put("t", type).put("v", value)
        }

        private val OWN = listOf("oldTabsDays", "tabsBySite", "savePasswords", "watchHours", "usageData")

        /**
         * A synced setting's [value] ("t" type, "v" value) as it may be stored here: only the type this setting has, and
         * only a value the app can show. Null for anything else.
         */
        fun accepted(name: String, value: JSONObject?): Any? {
            if (name !in SYNCED) return null
            val v = value?.opt("v")
            return when (value?.optString("t")?.singleOrNull()?.takeIf { it == syncedType(name) }) {
                'b' -> v as? Boolean
                'i' -> (v as? Number)?.takeIf { it.toDouble() == it.toInt().toDouble() && it.toInt() in SYNCED_INTS.getValue(name) }?.toInt()
                // Searches go to the custom address: it must be a web address, never a script.
                's' -> (v as? String)?.takeIf { name != "customSearch" || it.isBlank() || com.example.liquidsurf.web.isWebUrl(it) }
                else -> null
            }
        }

        fun acceptedOwn(name: String, value: Any?): Any? = when (name) {
            "oldTabsDays" -> (value as? Number)?.toInt()?.takeIf { it in 0..365 }
            "watchHours" -> (value as? Number)?.toInt()?.takeIf { it in PageWatch.INTERVALS }
            "tabsBySite", "savePasswords" -> value as? Boolean
            // Only "no": a backup never turns the sharing of usage totals on again.
            "usageData" -> (value as? Boolean)?.takeIf { !it }
            else -> null
        }
    }

    /** Read every setting from storage again. */
    private fun reload() {
        themeMode = prefs.getInt("themeMode", 0)
        accentIndex = prefs.getInt("accentIndex", 0)
        glassRefraction = prefs.getBoolean("glassRefraction", true)
        searchEngineIndex = prefs.getInt("searchEngine", 0)
        javaScript = prefs.getBoolean("javaScript", true)
        blockPopups = prefs.getBoolean("blockPopups", true)
        acceptCookies = prefs.getBoolean("acceptCookies", true)
        blockThirdPartyCookies = prefs.getBoolean("block3pCookies", true)
        textZoom = prefs.getInt("textZoom", 100)
        restoreTabs = prefs.getBoolean("restoreTabs", true)
        searchSuggestions = prefs.getBoolean("searchSuggestions", true)
        loadImages = prefs.getBoolean("loadImages", true)
        autoplay = prefs.getBoolean("autoplay", true)
        forceZoom = prefs.getBoolean("forceZoom", false)
        safeBrowsing = prefs.getBoolean("safeBrowsing", true)
        doNotTrack = prefs.getBoolean("doNotTrack", false)
        clearOnExit = prefs.getBoolean("clearOnExit", false)
        adBlock = prefs.getBoolean("adBlock", true)
        stripTracking = prefs.getBoolean("stripTracking", true)
        blocklistUpdates = prefs.getBoolean("blocklistUpdates", true)
        blocklistUpdated = prefs.getLong("blocklistUpdated", 0L)
        glassClarity = prefs.getInt("glassClarity", 1)
        hapticFeedback = prefs.getBoolean("hapticFeedback", true)
        hideBarOnScroll = prefs.getBoolean("hideBarOnScroll", true)
        swipeAddressBar = prefs.getBoolean("swipeAddressBar", true)
        pullToRefresh = prefs.getBoolean("pullToRefresh", true)
        showFullUrl = prefs.getBoolean("showFullUrl", false)
        autoUpdateCheck = prefs.getBoolean("autoUpdateCheck", true)
        skippedUpdate = prefs.getString("skippedUpdate", "") ?: ""
        barExpandOnTap = prefs.getBoolean("barExpandOnTap", false)
        rightEdgeForward = prefs.getBoolean("rightEdgeForward", false)
        autoMinimize = prefs.getBoolean("autoMinimize", true)
        barCompact = prefs.getBoolean("barCompact", false)
        barSlimOnPinned = prefs.getBoolean("barSlimOnPinned", true)
        barFloatingBack = prefs.getBoolean("barFloatingBack", true)
        barSwipeHide = prefs.getBoolean("barSwipeHide", true)
        barReload = prefs.getBoolean("barReload", true)
        autoMinimizeSeconds = prefs.getInt("autoMinimizeSeconds", 1)
        barMiddleButton = prefs.getInt("barMiddleButton", 0)
        toolbarSlots = prefs.getString("toolbarSlots", "") ?: ""
        menuQuickRow = prefs.getString("menuQuickRow", "") ?: ""
        holdHistory = prefs.getInt("holdHistory", 0)
        holdTabs = prefs.getInt("holdTabs", 0)
        holdAddress = prefs.getInt("holdAddress", 0)
        swipeUpTabs = prefs.getBoolean("swipeUpTabs", true)
        barLook = prefs.getInt("barLook", 0).coerceIn(0, 1)
        barTop = prefs.getInt("barTop", 0).coerceIn(0, 1)
        tabBar = prefs.getBoolean("tabBar", false)
        tabBarClose = prefs.getInt("tabBarClose", 0).coerceIn(0, 1)
        tabBarBelow = prefs.getInt("tabBarBelow", 0).coerceIn(0, 1)
        httpsOnly = prefs.getBoolean("httpsOnly", false)
        externalApps = prefs.getBoolean("externalApps", true)
        globalPrivacyControl = prefs.getBoolean("globalPrivacyControl", false)
        blockCookieBanners = prefs.getBoolean("blockCookieBanners", true)
        autoCloseTabs = prefs.getInt("autoCloseTabs", 0).coerceIn(0, 3)
        tabsBySite = prefs.getBoolean("tabsBySite", false)
        playInLiquidTube = prefs.getBoolean("playInLiquidTube", true)
        pipVideos = prefs.getBoolean("pipVideos", true)
        readerLook = readReaderLook()
        saveHistory = prefs.getBoolean("saveHistory", true)
        desktopByDefault = prefs.getBoolean("desktopByDefault", false)
        openInBackground = prefs.getBoolean("openInBackground", false)
        downloadWifiOnly = prefs.getBoolean("downloadWifiOnly", false)
        downloadNotify = prefs.getBoolean("downloadNotify", true)
        devTools = prefs.getBoolean("devTools", true)
        newTabMode = prefs.getInt("newTabMode", 0)
        customSearch = prefs.getString("customSearch", "") ?: ""
        searchShortcuts = prefs.getString("searchShortcuts", "") ?: ""
        homepage = prefs.getString("homepage", "") ?: ""
        translateLang = prefs.getString("translateLang", "") ?: ""
        startGreeting = prefs.getBoolean("startGreeting", true)
        startDate = prefs.getBoolean("startDate", true)
        startFavorites = prefs.getBoolean("startFavorites", true)
        startAutoSuggest = prefs.getBoolean("startAutoSuggest", true)
        startFrequent = prefs.getBoolean("startFrequent", false)
        startReading = prefs.getBoolean("startReading", false)
        startBookmarks = prefs.getBoolean("startBookmarks", false)
        startNews = prefs.getBoolean("startNews", true)
        startTileNames = prefs.getBoolean("startTileNames", true)
        startWash = prefs.getBoolean("startWash", true)
        startFavRows = prefs.getInt("startFavRows", 1)
        startFrequentCount = prefs.getInt("startFrequentCount", 4)
        startReadingCount = prefs.getInt("startReadingCount", 3)
        startBookmarkCount = prefs.getInt("startBookmarkCount", 5)
        startTileShape = prefs.getInt("startTileShape", 2)
        newsHero = prefs.getBoolean("newsHero", false)
        newsImages = prefs.getBoolean("newsImages", true)
        newsShowSource = prefs.getBoolean("newsShowSource", true)
        appLanguage = prefs.getInt("appLanguage", 0)
        newsLanguage = prefs.getInt("newsLanguage", 0)
        newsCount = prefs.getInt("newsCount", 20)
        newsProvider = prefs.getString("newsProvider", "google") ?: "google"
        newsTopics = prefs.getString("newsTopics", "TOP") ?: "TOP"
        startWashStyle = prefs.getInt("startWashStyle", 0)
        privateSecure = prefs.getBoolean("privateSecure", true)
        lockPrivate = prefs.getBoolean("lockPrivate", false)
        onboarded = prefs.getBoolean("tour2", false)
    }

    private fun putInt(k: String, v: Int) = prefs.edit().putInt(k, v).apply()
    private fun putBool(k: String, v: Boolean) = prefs.edit().putBoolean(k, v).apply()

    fun updateStartGreeting(v: Boolean) { startGreeting = v; putBool("startGreeting", v) }
    fun updateStartDate(v: Boolean) { startDate = v; putBool("startDate", v) }
    fun updateStartFavorites(v: Boolean) { startFavorites = v; putBool("startFavorites", v) }
    fun updateStartAutoSuggest(v: Boolean) { startAutoSuggest = v; putBool("startAutoSuggest", v) }
    fun updateStartFrequent(v: Boolean) { startFrequent = v; putBool("startFrequent", v) }
    fun updateStartReading(v: Boolean) { startReading = v; putBool("startReading", v) }
    fun updateStartBookmarks(v: Boolean) { startBookmarks = v; putBool("startBookmarks", v) }
    fun updateStartNews(v: Boolean) { startNews = v; putBool("startNews", v) }
    fun updateStartTileNames(v: Boolean) { startTileNames = v; putBool("startTileNames", v) }
    fun updateStartWash(v: Boolean) { startWash = v; putBool("startWash", v) }
    fun updateStartFavRows(v: Int) { startFavRows = v; putInt("startFavRows", v) }
    fun updateStartFrequentCount(v: Int) { startFrequentCount = v; putInt("startFrequentCount", v) }
    fun updateStartReadingCount(v: Int) { startReadingCount = v; putInt("startReadingCount", v) }
    fun updateStartBookmarkCount(v: Int) { startBookmarkCount = v; putInt("startBookmarkCount", v) }
    fun updateStartTileShape(v: Int) { startTileShape = v; putInt("startTileShape", v) }
    fun updateNewsHero(v: Boolean) { newsHero = v; putBool("newsHero", v) }
    fun updateNewsImages(v: Boolean) { newsImages = v; putBool("newsImages", v) }
    fun updateNewsShowSource(v: Boolean) { newsShowSource = v; putBool("newsShowSource", v) }
    fun updateAppLanguage(v: Int) {
        appLanguage = v; putInt("appLanguage", v)
        // Also tell Android, so Settings → Apps → LiquidSurf → Language shows (and can change) the same choice.
        if (android.os.Build.VERSION.SDK_INT >= 33) runCatching {
            val lm = appContext?.getSystemService(android.app.LocaleManager::class.java)
            val code = listOf("", "en", "tr", "de", "es").getOrElse(v) { "" }
            lm?.applicationLocales = if (code.isEmpty()) android.os.LocaleList.getEmptyLocaleList() else android.os.LocaleList.forLanguageTags(code)
        }
    }
    var appContext: Context? = null
    fun updateNewsLanguage(v: Int) { newsLanguage = v; putInt("newsLanguage", v) }
    fun updateNewsCount(v: Int) { newsCount = v; putInt("newsCount", v) }
    fun updateNewsProvider(v: String) { newsProvider = v; prefs.edit().putString("newsProvider", v).apply() }
    fun updateNewsTopics(v: String) { newsTopics = v; prefs.edit().putString("newsTopics", v).apply() }
    fun updateStartWashStyle(v: Int) { startWashStyle = v; putInt("startWashStyle", v) }
    fun updatePrivateSecure(v: Boolean) { privateSecure = v; putBool("privateSecure", v) }
    fun updateLockPrivate(v: Boolean) { lockPrivate = v; putBool("lockPrivate", v) }
    fun updateSavePasswords(v: Boolean) { savePasswords = v; prefs.edit().putBoolean("savePasswords", v).apply(); com.example.liquidsurf.web.WebPrefs.savePasswords = v }
    // "tour2": people who saw the first tour get the new one once.
    fun updateOnboarded(v: Boolean) { onboarded = v; putBool("tour2", v) }
    fun updateThemeMode(v: Int) { themeMode = v; putInt("themeMode", v) }
    fun updateAccentIndex(v: Int) { accentIndex = v; putInt("accentIndex", v) }
    fun updateGlassRefraction(v: Boolean) { glassRefraction = v; putBool("glassRefraction", v) }
    fun updateSearchEngine(v: Int) { searchEngineIndex = v; putInt("searchEngine", v) }
    fun updateJavaScript(v: Boolean) { javaScript = v; putBool("javaScript", v) }
    fun updateBlockPopups(v: Boolean) { blockPopups = v; putBool("blockPopups", v) }
    fun updateAcceptCookies(v: Boolean) { acceptCookies = v; putBool("acceptCookies", v) }
    fun updateBlockThirdPartyCookies(v: Boolean) { blockThirdPartyCookies = v; putBool("block3pCookies", v) }
    fun updateTextZoom(v: Int) { textZoom = v; putInt("textZoom", v) }
    fun updateRestoreTabs(v: Boolean) { restoreTabs = v; putBool("restoreTabs", v) }
    fun updateSearchSuggestions(v: Boolean) { searchSuggestions = v; putBool("searchSuggestions", v) }
    fun updateLoadImages(v: Boolean) { loadImages = v; putBool("loadImages", v) }
    fun updateAutoplay(v: Boolean) { autoplay = v; putBool("autoplay", v) }
    fun updateForceZoom(v: Boolean) { forceZoom = v; putBool("forceZoom", v) }
    fun updateSafeBrowsing(v: Boolean) { safeBrowsing = v; putBool("safeBrowsing", v) }
    fun updateDoNotTrack(v: Boolean) { doNotTrack = v; putBool("doNotTrack", v) }
    fun updateClearOnExit(v: Boolean) { clearOnExit = v; putBool("clearOnExit", v) }
    fun updateAdBlock(v: Boolean) { adBlock = v; putBool("adBlock", v) }
    fun updateStripTracking(v: Boolean) { stripTracking = v; putBool("stripTracking", v) }
    fun updateBlocklistUpdates(v: Boolean) { blocklistUpdates = v; putBool("blocklistUpdates", v) }
    fun updateBlocklistUpdated(v: Long) { blocklistUpdated = v; prefs.edit().putLong("blocklistUpdated", v).apply() }
    fun updateGlassClarity(v: Int) { glassClarity = v; putInt("glassClarity", v) }
    fun updateHapticFeedback(v: Boolean) { hapticFeedback = v; putBool("hapticFeedback", v) }
    fun updateHideBarOnScroll(v: Boolean) { hideBarOnScroll = v; putBool("hideBarOnScroll", v) }
    fun updateSwipeAddressBar(v: Boolean) { swipeAddressBar = v; putBool("swipeAddressBar", v) }
    fun updatePullToRefresh(v: Boolean) { pullToRefresh = v; putBool("pullToRefresh", v) }
    fun updateShowFullUrl(v: Boolean) { showFullUrl = v; putBool("showFullUrl", v) }
    fun updateAutoUpdateCheck(v: Boolean) { autoUpdateCheck = v; putBool("autoUpdateCheck", v) }
    fun updateNewsSeen(v: String) { newsSeen = v; prefs.edit().putString("newsSeen", v).apply() }
    fun updateSkippedUpdate(v: String) { skippedUpdate = v; prefs.edit().putString("skippedUpdate", v).apply() }
    fun updateRightEdgeForward(v: Boolean) { rightEdgeForward = v; putBool("rightEdgeForward", v) }
    fun updateBarExpandOnTap(v: Boolean) { barExpandOnTap = v; putBool("barExpandOnTap", v) }
    fun updateAutoMinimize(v: Boolean) { autoMinimize = v; putBool("autoMinimize", v) }
    fun updateBarCompact(v: Boolean) { barCompact = v; putBool("barCompact", v) }
    fun updateBarSlimOnPinned(v: Boolean) { barSlimOnPinned = v; putBool("barSlimOnPinned", v) }
    fun updateBarFloatingBack(v: Boolean) { barFloatingBack = v; putBool("barFloatingBack", v) }
    fun updateBarSwipeHide(v: Boolean) { barSwipeHide = v; putBool("barSwipeHide", v) }
    fun updateBarReload(v: Boolean) { barReload = v; putBool("barReload", v) }
    fun updateAutoMinimizeSeconds(v: Int) { autoMinimizeSeconds = v; putInt("autoMinimizeSeconds", v) }
    fun updateBarMiddleButton(v: Int) { barMiddleButton = v; putInt("barMiddleButton", v) }
    fun updateToolbarSlots(v: List<BarAction>) { toolbarSlots = ToolbarConfig.encodeSlots(v); prefs.edit().putString("toolbarSlots", toolbarSlots).apply() }
    fun updateMenuQuickRow(v: List<QuickAction>) { menuQuickRow = ToolbarConfig.encodeQuick(v); prefs.edit().putString("menuQuickRow", menuQuickRow).apply() }
    fun updateHoldHistory(v: Int) { holdHistory = v; putInt("holdHistory", v) }
    fun updateHoldTabs(v: Int) { holdTabs = v; putInt("holdTabs", v) }
    fun updateHoldAddress(v: Int) { holdAddress = v; putInt("holdAddress", v) }
    fun updateSwipeUpTabs(v: Boolean) { swipeUpTabs = v; putBool("swipeUpTabs", v) }
    fun updateBarLook(v: Int) { barLook = v.coerceIn(0, 1); putInt("barLook", barLook) }
    fun updateBarTop(v: Int) { barTop = v.coerceIn(0, 1); putInt("barTop", barTop) }
    fun updateTabBar(v: Boolean) { tabBar = v; putBool("tabBar", v) }
    fun updateTabBarClose(v: Int) { tabBarClose = v.coerceIn(0, 1); putInt("tabBarClose", tabBarClose) }
    fun updateTabBarBelow(v: Int) { tabBarBelow = v.coerceIn(0, 1); putInt("tabBarBelow", tabBarBelow) }
    /** Customize Toolbar → Reset: today's row, holds and quick row again. */
    fun resetToolbar() {
        toolbarSlots = ""; menuQuickRow = ""; holdHistory = 0; holdTabs = 0; holdAddress = 0; barMiddleButton = 0
        barLook = 0; barTop = 0; tabBar = false; tabBarClose = 0; tabBarBelow = 0
        prefs.edit().putString("toolbarSlots", "").putString("menuQuickRow", "").putInt("holdHistory", 0).putInt("holdTabs", 0)
            .putInt("holdAddress", 0).putInt("barMiddleButton", 0)
            .putInt("barLook", 0).putInt("barTop", 0).putBoolean("tabBar", false).putInt("tabBarClose", 0).putInt("tabBarBelow", 0).apply()
    }
    fun updateHttpsOnly(v: Boolean) { httpsOnly = v; putBool("httpsOnly", v) }
    fun updateExternalApps(v: Boolean) { externalApps = v; putBool("externalApps", v) }
    fun updateGlobalPrivacyControl(v: Boolean) { globalPrivacyControl = v; putBool("globalPrivacyControl", v) }
    fun updateBlockCookieBanners(v: Boolean) { blockCookieBanners = v; putBool("blockCookieBanners", v) }
    fun updateAutoCloseTabs(v: Int) { autoCloseTabs = v.coerceIn(0, 3); putInt("autoCloseTabs", autoCloseTabs) }
    fun updateTabsBySite(v: Boolean) { tabsBySite = v; putBool("tabsBySite", v) }
    fun updatePlayInLiquidTube(v: Boolean) { playInLiquidTube = v; putBool("playInLiquidTube", v) }
    fun updatePipVideos(v: Boolean) { pipVideos = v; putBool("pipVideos", v) }
    fun updateReaderLook(v: com.example.liquidsurf.web.ReaderLook) {
        val l = v.clamped(); readerLook = l
        prefs.edit().putInt("readerFont", l.font).putInt("readerSize", l.size).putInt("readerTheme", l.theme).putInt("readerWidth", l.width).putInt("readerSpacing", l.spacing).apply()
    }
    fun updateSaveHistory(v: Boolean) { saveHistory = v; putBool("saveHistory", v) }
    fun updateDesktopByDefault(v: Boolean) { desktopByDefault = v; putBool("desktopByDefault", v) }
    fun updateOpenInBackground(v: Boolean) { openInBackground = v; putBool("openInBackground", v) }
    fun updateDownloadWifiOnly(v: Boolean) { downloadWifiOnly = v; putBool("downloadWifiOnly", v) }
    fun updateDownloadNotify(v: Boolean) { downloadNotify = v; putBool("downloadNotify", v) }
    fun updateDevTools(v: Boolean) { devTools = v; putBool("devTools", v) }
    fun updateNewTabMode(v: Int) { newTabMode = v; putInt("newTabMode", v) }
    fun updateCustomSearch(v: String) { customSearch = v; prefs.edit().putString("customSearch", v).apply() }
    fun updateSearchShortcuts(v: List<com.example.liquidsurf.web.Bang>) {
        searchShortcuts = com.example.liquidsurf.web.Bangs.encode(v); prefs.edit().putString("searchShortcuts", searchShortcuts).apply()
        com.example.liquidsurf.web.Bangs.custom = com.example.liquidsurf.web.Bangs.decode(searchShortcuts)
    }
    fun updateHomepage(v: String) { homepage = v; prefs.edit().putString("homepage", v).apply() }
    fun updateTranslateLang(v: String) { translateLang = v; prefs.edit().putString("translateLang", v).apply() }

    /** Put every preference back to its default (bookmarks, history and site permissions are untouched). */
    fun resetAll() {
        updateBarExpandOnTap(false); updateAutoMinimize(true); updateAutoMinimizeSeconds(1); updateBarCompact(false); updateBarSlimOnPinned(true)
        updateBarFloatingBack(true); updateBarSwipeHide(true); updateBarReload(true); updateBarMiddleButton(0); updateGlassClarity(1)
        resetToolbar(); updateSwipeUpTabs(true)
        updateThemeMode(0); updateAccentIndex(0); updateGlassRefraction(true)
        updateSearchEngine(0); updateJavaScript(true); updateBlockPopups(true); updateAcceptCookies(true)
        updateBlockThirdPartyCookies(true); updateTextZoom(100); updateRestoreTabs(true); updateSearchSuggestions(true)
        updateLoadImages(true); updateAutoplay(true); updateForceZoom(false); updateSafeBrowsing(true)
        updateDoNotTrack(false); updateClearOnExit(false); updateAdBlock(true)
        updateStartWashStyle(0)
        updatePrivateSecure(true); updateLockPrivate(false)
        updateNewsHero(false)
        updateNewsImages(true)
        updateNewsShowSource(true)
        updateNewsLanguage(0)
        updateNewsCount(20)
        updateNewsProvider("google")
        updateNewsTopics("TOP")
        updateStartGreeting(true)
        updateStartDate(true)
        updateStartFavorites(true)
        updateStartAutoSuggest(true)
        updateStartFrequent(false)
        updateStartReading(false)
        updateStartBookmarks(false)
        updateStartNews(true)
        updateStartTileNames(true)
        updateStartWash(true)
        updateStartFavRows(1)
        updateStartFrequentCount(4)
        updateStartReadingCount(3)
        updateStartBookmarkCount(5)
        updateStartTileShape(2)
        updateHapticFeedback(true)
        updateHideBarOnScroll(true)
        updateSwipeAddressBar(true)
        updatePullToRefresh(true)
        updateShowFullUrl(false)
        updateHttpsOnly(false)
        updateExternalApps(true)
        updateGlobalPrivacyControl(false)
        updateSaveHistory(true); updateOldTabsDays(0)
        updateDesktopByDefault(false)
        updateOpenInBackground(false)
        updateDownloadWifiOnly(false)
        updateDownloadNotify(true)
        updateDevTools(true)
        updateNewTabMode(0)
        updateCustomSearch("")
        updateHomepage("")
        updateTranslateLang("")
    }
}

// --------------------------------------------------------- bookmarks & history

data class HistoryEntry(val url: String, val title: String, val time: Long)
/**
 * [folder] is one level, by name, as in LiquidSurf Desktop. Null: never put anywhere (not sent when
 * syncing, so other devices keep their own); "": moved to the top level on purpose.
 */
data class Bookmark(val url: String, val title: String, val time: Long = 0L, val folder: String? = null)

const val HISTORY_CAP = 3000

class Library(context: Context, private val prefs: SharedPreferences, database: String = "history.db") {
    private val visits = HistoryDb.of(context, database)
    val history: SnapshotStateList<HistoryEntry> = mutableStateListOf()
    val bookmarks: SnapshotStateList<Bookmark> = mutableStateListOf()
    /** Folders made here that may still be empty; the others exist because a bookmark is in them. */
    private val emptyFolders: SnapshotStateList<String> = mutableStateListOf()
    /** url -> when it was deleted. Lets a deletion on one device propagate through sync. */
    val tombstones: MutableMap<String, Long> = HashMap()
    /** "Read later" pages (newest first). */
    val readingList: SnapshotStateList<Bookmark> = mutableStateListOf()

    init {
        runCatching { loadHistory() }
        runCatching {
            val b = JSONArray(prefs.getString("bookmarks", "[]"))
            for (i in 0 until b.length()) {
                val o = b.getJSONObject(i)
                bookmarks.add(Bookmark(o.getString("u"), o.optString("t"), o.optLong("d"), if (o.has("f")) o.optString("f") else null))
            }
            val f = JSONArray(prefs.getString("bm_folders", "[]"))
            for (i in 0 until f.length()) emptyFolders.add(f.getString(i))
            val r = JSONArray(prefs.getString("reading", "[]"))
            for (i in 0 until r.length()) {
                val o = r.getJSONObject(i)
                readingList.add(Bookmark(o.getString("u"), o.optString("t"), o.optLong("d")))
            }
            val t = JSONObject(prefs.getString("bm_tomb", "{}"))
            t.keys().forEach { k -> tombstones[k] = t.optLong(k) }
        }
    }

    private fun loadHistory() {
        // Older versions kept the whole list in the preferences: move it over, once.
        val old = prefs.getString("history", null)
        if (old != null) {
            val h = JSONArray(old)
            val moved = (0 until h.length()).map { h.getJSONObject(it) }
                .map { HistoryEntry(it.getString("u"), it.optString("t"), it.optLong("d")) }
            // The old copy goes only once the new one is safely written.
            if (visits.replace(moved, wait = true)) prefs.edit().remove("history").apply()
        }
        history.addAll(visits.load().filterNot { com.example.liquidsurf.web.SiteNames.isJunk(it.url) })
    }

    fun addHistory(url: String, title: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        if (history.firstOrNull()?.url == url) return
        // A redirect hop can report "about:blank" as the page title — don't keep that as a name.
        val t = if (title.startsWith("about:")) "" else title
        // The engine's own error pages aren't places you've been.
        if (t.trim() in ERROR_TITLES) return
        val now = System.currentTimeMillis()
        // Visiting the same page again soon after replaces the earlier visit instead of listing it twice.
        repeatOf(history, url, t, now)?.let { i -> visits.remove(history.removeAt(i)) }
        val visit = HistoryEntry(url, t, now)
        history.add(0, visit)
        while (history.size > HISTORY_CAP) history.removeAt(history.lastIndex)
        visits.add(visit)
    }

    companion object {
        /** Titles of the web engine's error pages (never kept in history). */
        val ERROR_TITLES = setOf("Can't connect", "Can’t connect", "Webpage not available", "This site can't be reached", "This site can’t be reached", "No internet")

        /**
         * The index of a recent visit that [url] repeats: the same address within 30 minutes, or the same page title on
         * the same site within 2 minutes (one page reached by slightly different addresses). Only the newest 50 are looked at.
         */
        fun repeatOf(history: List<HistoryEntry>, url: String, title: String, now: Long): Int? {
            val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()
            history.take(50).forEachIndexed { i, h ->
                val age = now - h.time
                if (age < 0 || age > 30 * 60_000L) return@forEachIndexed
                if (h.url == url) return i
                if (title.isNotBlank() && h.title == title && age <= 2 * 60_000L && host != null &&
                    runCatching { android.net.Uri.parse(h.url).host }.getOrNull() == host) return i
            }
            return null
        }
    }

    /** Drop the newest visit of an address that turned out to be only a redirect. */
    fun forgetRedirect(url: String) {
        val i = history.indexOfFirst { it.url == url }
        if (i in 0..3) visits.remove(history.removeAt(i))
    }

    fun removeHistory(entry: HistoryEntry) { history.remove(entry); visits.remove(entry) }

    /** Clear history. With [since] > 0, only entries at or after that timestamp. */
    fun clearHistory(since: Long = 0L) {
        if (since <= 0L) history.clear() else history.removeAll { it.time >= since }
        // Waited for: the app may be on its way out.
        visits.replace(history, wait = true)
    }

    fun isBookmarked(url: String): Boolean = bookmarks.any { it.url == url }

    fun toggleBookmark(url: String, title: String): Boolean {
        if (url.isBlank()) return false
        val existing = bookmarks.firstOrNull { it.url == url }
        return if (existing != null) {
            bookmarks.remove(existing); tombstones[url] = System.currentTimeMillis(); saveBookmarks(); false
        } else {
            tombstones.remove(url)
            com.example.liquidsurf.data.Usage.feature("bookmark")
            bookmarks.add(0, Bookmark(url, title.ifBlank { url }, System.currentTimeMillis())); saveBookmarks(); true
        }
    }

    // ------------------------------------------------------------ folders and editing

    fun folders(): List<String> = (emptyFolders + bookmarks.mapNotNull { b -> b.folder?.takeIf { it.isNotEmpty() } })
        .distinct().sortedBy { it.lowercase() }

    fun addFolder(name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty() || folders().any { it.equals(clean, true) }) return false
        emptyFolders.add(clean)
        saveFolders()
        return true
    }

    fun renameFolder(from: String, to: String) {
        val clean = to.trim()
        if (clean.isEmpty() || clean == from) return
        // Onto another folder's name (in any case): the two become one, under the existing spelling.
        val target = folders().firstOrNull { it != from && it.equals(clean, ignoreCase = true) } ?: clean
        for (i in bookmarks.indices) if (bookmarks[i].folder == from) bookmarks[i] = bookmarks[i].copy(folder = target)
        if (emptyFolders.remove(from) && target !in emptyFolders) emptyFolders.add(target)
        saveBookmarks(); saveFolders()
    }

    /** The folder goes; its bookmarks move up to the top level. */
    fun deleteFolder(name: String) {
        for (i in bookmarks.indices) if (bookmarks[i].folder == name) bookmarks[i] = bookmarks[i].copy(folder = "")
        emptyFolders.remove(name)
        saveBookmarks(); saveFolders()
    }

    /** Change a bookmark's name, address or folder. False if the address is empty or already saved. */
    fun editBookmark(old: Bookmark, title: String, url: String, folder: String?): Boolean {
        val i = bookmarks.indexOfFirst { it.url == old.url }
        val address = url.trim()
        if (i < 0 || address.isEmpty() || (address != old.url && isBookmarked(address))) return false
        if (address != old.url) { tombstones[old.url] = System.currentTimeMillis(); tombstones.remove(address) }
        // A folder that loses its last bookmark stays until it is deleted.
        old.folder?.takeIf { it.isNotEmpty() && it != folder && it !in emptyFolders }?.let(emptyFolders::add)
        bookmarks[i] = old.copy(url = address, title = title.trim().ifBlank { address }, folder = folder)
        saveBookmarks(); saveFolders()
        return true
    }

    /** Drag to reorder: swap with the neighbour [step] places away among those in the same folder. */
    fun moveBookmark(url: String, step: Int): Boolean {
        val from = bookmarks.indexOfFirst { it.url == url }
        if (from < 0) return false
        val inside = bookmarks.indices.filter { (bookmarks[it].folder ?: "") == (bookmarks[from].folder ?: "") }
        val to = inside.getOrNull(inside.indexOf(from) + step) ?: return false
        val moved = bookmarks[from]
        bookmarks[from] = bookmarks[to]
        bookmarks[to] = moved
        saveBookmarks()
        return true
    }

    private fun saveFolders() {
        prefs.edit().putString("bm_folders", JSONArray(emptyFolders.toList()).toString()).apply()
    }

    fun isInReadingList(url: String) = readingList.any { it.url == url }

    fun toggleReadingList(url: String, title: String): Boolean {
        if (url.isBlank()) return false
        val ex = readingList.firstOrNull { it.url == url }
        val added = if (ex != null) { readingList.remove(ex); false } else {
            readingList.add(0, Bookmark(url, title.ifBlank { url }, System.currentTimeMillis())); true
        }
        saveReading()
        if (added) com.example.liquidsurf.data.Usage.feature("reading_list")
        return added
    }

    fun removeReading(item: Bookmark) { readingList.remove(item); saveReading() }

    private fun saveReading() {
        val arr = JSONArray()
        readingList.forEach { arr.put(JSONObject().put("u", it.url).put("t", it.title).put("d", it.time)) }
        prefs.edit().putString("reading", arr.toString()).apply()
    }

    fun removeBookmark(bookmark: Bookmark) {
        bookmarks.remove(bookmark); tombstones[bookmark.url] = System.currentTimeMillis(); saveBookmarks()
    }

    /** Add bookmarks that aren't already saved (e.g. from a Chrome export). Returns how many were new. */
    fun importBookmarks(list: List<Bookmark>): Int {
        val have = bookmarks.mapTo(HashSet()) { it.url }
        val now = System.currentTimeMillis()
        val fresh = list.filter { it.url.isNotBlank() && have.add(it.url) }
            .map { it.copy(time = if (it.time > 0) it.time else now) }
        fresh.forEach { tombstones.remove(it.url) }
        bookmarks.addAll(fresh)
        saveBookmarks()
        return fresh.size
    }

    /** The lists as they are now, to work on off the main thread. */
    fun lists() = LibraryLists(bookmarks.toList(), emptyFolders.toList(), readingList.toList(), history.toList())

    /**
     * Swaps in [plan]'s finished lists, unless one of them has changed here since the plan was begun (you bookmarked or
     * opened something meanwhile): then nothing happens and false says to plan again. Main thread; one write per list.
     */
    fun adopt(plan: LibraryPlan): Boolean {
        val (base, next) = plan.base to plan.next
        if ((plan.bookmarksText != null || plan.foldersText != null) && (bookmarks.toList() != base.bookmarks || emptyFolders.toList() != base.folders)) return false
        if (plan.readingText != null && readingList.toList() != base.reading) return false
        if (plan.historyChanged && history.toList() != base.history) return false
        val edit = prefs.edit()
        fun <T> put(list: SnapshotStateList<T>, now: List<T>) { list.clear(); list.addAll(now) }
        plan.foldersText?.let { put(emptyFolders, next.folders); edit.putString("bm_folders", it) }
        plan.bookmarksText?.let {
            put(bookmarks, next.bookmarks)
            edit.putString("bookmarks", it)
            if (plan.back.isNotEmpty()) { plan.back.forEach(tombstones::remove); edit.putString("bm_tomb", tombText()) }
        }
        plan.readingText?.let { put(readingList, next.reading); edit.putString("reading", it) }
        edit.apply()
        if (plan.historyChanged) { put(history, next.history); saveHistory() }
        return true
    }

    /** Waits until everything above is really on the disk. Not on the main thread. */
    fun flush() { prefs.edit().commit(); visits.settle() }

    private fun tombText() = JSONObject().also { o -> tombstones.forEach { (k, v) -> o.put(k, v) } }.toString()

    /** Merge history entries (e.g. from Chrome's Takeout). Returns how many were new. */
    fun importHistory(list: List<HistoryEntry>): Int {
        val have = history.mapTo(HashSet()) { it.url to it.time }
        val fresh = list.filter { it.url.isNotBlank() && have.add(it.url to it.time) }
        if (fresh.isEmpty()) return 0
        val merged = (history + fresh).sortedByDescending { it.time }.take(HISTORY_CAP)
        history.clear(); history.addAll(merged)
        saveHistory()
        return fresh.size
    }

    /** Fold in data from another device (union, honouring deletions). */
    fun mergeRemote(remoteBookmarks: List<Bookmark>, remoteTombs: Map<String, Long>, remoteHistory: List<HistoryEntry>) {
        remoteTombs.forEach { (u, t) -> if (t > (tombstones[u] ?: 0L)) tombstones[u] = t }
        val byUrl = LinkedHashMap<String, Bookmark>()
        (bookmarks + remoteBookmarks).forEach { b ->
            val cur = byUrl[b.url]
            if (cur == null || (cur.time == 0L && b.time > 0L)) byUrl[b.url] = b
        }
        val kept = byUrl.values.filter { b -> (tombstones[b.url] ?: 0L).let { it == 0L || b.time > it } }
            .sortedByDescending { it.time }
        bookmarks.clear(); bookmarks.addAll(kept)
        saveBookmarks()
        importHistory(remoteHistory)
    }

    /** Changes from your other devices. */
    fun applySync(marks: List<JSONObject>, reading: List<JSONObject>, visits: List<JSONObject>) {
        adopt(LibraryMerge.sync(lists(), marks, reading, visits))
    }

    private fun saveHistory() { visits.replace(history) }

    private fun saveBookmarks() {
        prefs.edit().putString("bookmarks", LibraryMerge.marksText(bookmarks)).putString("bm_tomb", tombText()).apply()
    }
}

// ------------------------------------------------------------------- session

/** A tab as persisted between launches (just enough to reopen it). */
data class SavedTab(val url: String, val title: String, val groupId: Long? = null, val pinned: Boolean = false, val shareId: String? = null, val leftGroup: String? = null, val used: Long = 0L,
    /** Its saved history (see TabTrails), whether Back ends at the Start Page, and the tab it was opened from. */
    val trail: String? = null, val fromHome: Boolean = false, val opener: String? = null)
data class SavedGroup(val id: Long, val name: String, val colorIndex: Int, val pinned: Boolean, val shareId: String? = null, val open: Boolean = true)

/** Remembers the open tabs and which one was in front, so a cold start reopens them. */
class Session(private val prefs: SharedPreferences) {
    fun load(): Pair<List<SavedTab>, Int> {
        val list = runCatching {
            val arr = JSONArray(prefs.getString("session_tabs", "[]"))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                SavedTab(o.getString("u"), o.optString("t"), o.optLong("g", -1L).takeIf { id -> id >= 0 }, o.optBoolean("p"),
                    o.optString("s").ifEmpty { null }, o.optString("lg").ifEmpty { null }, o.optLong("a"),
                    o.optString("k").ifEmpty { null }, o.optBoolean("h"), o.optString("o").ifEmpty { null })
            }
        }.getOrDefault(emptyList())
        return list to prefs.getInt("session_index", 0)
    }

    fun loadGroups(): List<SavedGroup> = runCatching {
        val arr = JSONArray(prefs.getString("session_groups", "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            SavedGroup(o.getLong("i"), o.optString("n"), o.optInt("c"), o.optBoolean("p"), o.optString("s").ifEmpty { null }, o.optBoolean("o", true))
        }
    }.getOrDefault(emptyList())

    fun saveGroups(groups: List<SavedGroup>) {
        val arr = JSONArray()
        groups.forEach { arr.put(JSONObject().put("i", it.id).put("n", it.name).put("c", it.colorIndex).put("p", it.pinned).put("s", it.shareId).put("o", it.open)) }
        prefs.edit().putString("session_groups", arr.toString()).apply()
    }

    /** Tabs set aside for not being used: only their address and name are kept. */
    fun loadOlder(): List<SavedTab> = runCatching {
        val arr = JSONArray(prefs.getString("older_tabs", "[]"))
        (0 until arr.length()).map { arr.getJSONObject(it).let { o -> SavedTab(o.getString("u"), o.optString("t"), used = o.optLong("a")) } }
    }.getOrDefault(emptyList())

    fun saveOlder(tabs: List<SavedTab>) {
        val arr = JSONArray()
        tabs.forEach { arr.put(JSONObject().put("u", it.url).put("t", it.title).put("a", it.used)) }
        prefs.edit().putString("older_tabs", arr.toString()).apply()
    }

    fun save(tabs: List<SavedTab>, index: Int) {
        val arr = JSONArray()
        tabs.forEach { arr.put(JSONObject().put("u", it.url).put("t", it.title).put("g", it.groupId ?: -1L).put("p", it.pinned).put("s", it.shareId).put("lg", it.leftGroup).put("a", it.used)
            .put("k", it.trail).put("h", it.fromHome).put("o", it.opener)) }
        prefs.edit().putString("session_tabs", arr.toString()).putInt("session_index", index).apply()
    }
}


// ----------------------------------------------------------------- start-page favorites

data class Favorite(val name: String, val url: String, val slot: Int = -1)

/**
 * The editable tiles on the Start Page. Every favorite lives in a numbered cell of a 4-wide grid
 * ([Favorite.slot], row-major), so tiles can sit anywhere — gaps included. Dropping a tile on an
 * occupied cell pushes the occupant (and anything behind it) forward to make room, like a launcher.
 * Icons are fetched from each site, not stored here.
 */
class FavoritesStore(private val prefs: SharedPreferences) {
    /** Tiles the user chose themselves (or pinned from the suggestions). */
    val items: SnapshotStateList<Favorite> = mutableStateListOf()
    /** Suggested sites (hosts) the user removed; they won't be suggested again. */
    val dismissed: SnapshotStateList<String> = mutableStateListOf()

    private val starter = listOf(
        "https://www.google.com", "https://www.youtube.com", "https://www.wikipedia.org", "https://github.com",
        "https://www.reddit.com", "https://news.google.com", "https://maps.google.com", "https://www.amazon.com",
    )

    init {
        val raw = prefs.getString("favorites", null)
        if (raw != null) runCatching {
            val a = JSONArray(raw)
            // One damaged entry is left out; the others stay.
            for (i in 0 until a.length()) a.optJSONObject(i)?.takeIf { it.optString("u").isNotEmpty() }?.let { items.add(Favorite(it.optString("n"), it.getString("u"), it.optInt("s", -1))) }
        }
        // Earlier versions pre-filled these eight as if the user had picked them. If they're untouched,
        // drop them so the Start Page can suggest what the user actually visits instead.
        if (!prefs.getBoolean("fav_v2", false)) {
            if (items.map { it.url } == starter) items.clear()
            prefs.edit().putBoolean("fav_v2", true).apply()
        }
        // Older saves had no positions: lay them out in order.
        var changed = false
        for (i in items.indices) if (items[i].slot < 0) { items[i] = items[i].copy(slot = firstFree()); changed = true }
        if (changed) save()
        runCatching {
            val d = JSONArray(prefs.getString("fav_dismissed", "[]"))
            for (i in 0 until d.length()) dismissed.add(d.getString(i))
        }
    }

    /** Stop suggesting this site. */
    fun dismiss(host: String) {
        if (host !in dismissed) dismissed.add(host)
        prefs.edit().putString("fav_dismissed", JSONArray(dismissed.toList()).toString()).apply()
    }

    private fun clean(url: String): String {
        val u = url.trim()
        return if (u.startsWith("http://", true) || u.startsWith("https://", true)) u else "https://$u"
    }

    fun firstFree(): Int { var s = 0; while (items.any { it.slot == s }) s++; return s }

    /** Free [slot]: push its occupant — and whatever is behind it — one cell forward. */
    private fun makeRoom(slot: Int) {
        val i = items.indexOfFirst { it.slot == slot }
        if (i < 0) return
        makeRoom(slot + 1)
        items[i] = items[i].copy(slot = slot + 1)
    }

    /** Add a favorite; [slot] < 0 means the first free cell. */
    fun add(name: String, url: String, slot: Int = -1) {
        if (url.isBlank()) return
        if (items.any { it.url == clean(url) && it.name == name.trim() }) return     // no duplicates (they'd share a grid key)
        val s = if (slot < 0) firstFree() else slot.also { makeRoom(it) }
        items.add(Favorite(name.trim(), clean(url), s))
        save()
    }

    fun update(i: Int, name: String, url: String) {
        if (i in items.indices && url.isNotBlank() &&
            items.withIndex().none { (j, f) -> j != i && f.url == clean(url) && f.name == name.trim() }
        ) { items[i] = items[i].copy(name = name.trim(), url = clean(url)); save() }
    }

    fun remove(i: Int) { if (i in items.indices) { items.removeAt(i); save() } }

    /** Move favorite [i] to cell [target]; whoever is there is pushed along. */
    fun moveTo(i: Int, target: Int) {
        if (i !in items.indices || target < 0) return
        val m = items[i]
        if (m.slot == target) return
        items[i] = m.copy(slot = -2)         // lift it out of its cell first
        makeRoom(target)
        items[i] = m.copy(slot = target)
        save()
    }

    /**
     * The tiles that moved in a drag, each with its new cell. A suggestion that moved becomes a favorite.
     */
    fun arrange(tiles: List<Favorite>) {
        val moved = tiles.map { it.copy(url = clean(it.url)) }
        // Lift the moved tiles out first, then put each down: a tile already in the cell is pushed along, as on drop.
        for (t in moved) items.indexOfFirst { it.url == t.url && it.name == t.name }.takeIf { it >= 0 }?.let { items[it] = items[it].copy(slot = -2) }
        for (t in moved) {
            val i = items.indexOfFirst { it.url == t.url && it.name == t.name }
            makeRoom(t.slot)
            if (i >= 0) items[i] = items[i].copy(slot = t.slot) else items.add(t)
        }
        save()
    }

    fun move(i: Int, delta: Int) { if (i in items.indices) moveTo(i, items[i].slot + delta) }

    /** Changes from your other devices. */
    fun applySync(records: List<JSONObject>) {
        if (records.isEmpty()) return
        for (r in records) {
            val key = r.optString("key")
            val value = r.optJSONObject("value")
            if (r.optBoolean("deleted") || value == null) {
                items.removeAll { SyncRules.hash(it.url + "|" + it.name) == key }
                dismissed.removeAll { "x" + SyncRules.hash(it) == key }
            } else if (value.has("x")) {
                if (value.optString("x") !in dismissed) dismissed.add(value.optString("x"))
            } else if (!com.example.liquidsurf.web.isWebUrl(value.optString("u"))) {
                // A tile must open a web page: anything else from another device is left out.
                android.util.Log.w("LiquidSurf", "Synced favourite skipped: no web address")
            } else {
                val next = Favorite(value.optString("n"), value.getString("u"), value.optInt("s", -1))
                items.removeAll { it.url == next.url && it.name == next.name }
                val slot = if (next.slot >= 0 && items.none { it.slot == next.slot }) next.slot else firstFree()
                items.add(next.copy(slot = slot))
            }
        }
        prefs.edit().putString("fav_dismissed", JSONArray(dismissed.toList()).toString()).apply()
        save()
    }

    /** Takes back a backup's tiles and removed suggestions, beside those here: each in its old cell if that is free. */
    fun restoreBackup(tiles: List<Favorite>, gone: List<String>) {
        for (t in tiles) {
            if (items.any { it.name == t.name && (it.url == t.url || BackupFile.address(it.url) == t.url) }) continue
            items.add(t.copy(slot = if (t.slot >= 0 && items.none { it.slot == t.slot }) t.slot else firstFree()))
        }
        gone.forEach { if (it !in dismissed) dismissed.add(it) }
        prefs.edit().putString("fav_dismissed", JSONArray(dismissed.toList()).toString()).apply()
        save()
    }

    /** Told after every change: the home-screen widget redraws its favourites. */
    var onChange: (() -> Unit)? = null

    private fun save() {
        val a = JSONArray()
        items.forEach { a.put(JSONObject().put("n", it.name).put("u", it.url).put("s", it.slot)) }
        prefs.edit().putString("favorites", a.toString()).apply()
        onChange?.invoke()
    }
}
