package com.example.liquidsurf.web

/**
 * Live web-engine preferences, read by every [BrowserTab] when it configures its WebView
 * and re-applied across all open tabs when the user changes a setting.
 *
 * Kept as a plain holder (not Compose state) because it is read from the WebView/engine
 * side; the Settings screen writes here and then asks the model to re-apply.
 */
object WebPrefs {
    @Volatile var javaScript: Boolean = true
    @Volatile var savePasswords: Boolean = true
    @Volatile var textZoom: Int = 100            // percentage, 50..200
    @Volatile var blockPopups: Boolean = true
    @Volatile var acceptCookies: Boolean = true
    @Volatile var blockThirdPartyCookies: Boolean = true
    @Volatile var searchEngineIndex: Int = 0

    @Volatile var searchSuggestions: Boolean = true
    @Volatile var loadImages: Boolean = true
    @Volatile var autoplay: Boolean = true
    @Volatile var forceZoom: Boolean = false
    @Volatile var safeBrowsing: Boolean = true
    @Volatile var doNotTrack: Boolean = false
    @Volatile var adBlock: Boolean = true
    @Volatile var stripTracking: Boolean = true
    @Volatile var httpsOnly: Boolean = false
    @Volatile var externalApps: Boolean = true
    @Volatile var globalPrivacyControl: Boolean = false
    @Volatile var saveHistory: Boolean = true
    @Volatile var pullToRefresh: Boolean = true
    @Volatile var desktopByDefault: Boolean = false
    @Volatile var openInBackground: Boolean = false
    @Volatile var downloadWifiOnly: Boolean = false
    @Volatile var downloadNotify: Boolean = true
    @Volatile var newTabMode: Int = 0            // 0 start page, 1 homepage
    @Volatile var homepage: String = ""
    @Volatile var customSearch: String = ""
    /** Height (dp) of the floating bottom bar, added as scroll room at the end of every page. */
    @Volatile var bottomInsetDp: Float = 0f
}

/** The search engines offered in Settings. [query] is the prefix a typed search is appended to. */
data class SearchEngine(val name: String, val query: String, val host: String)

val SearchEngines = listOf(
    SearchEngine("Google", "https://www.google.com/search?q=", "google.com"),
    SearchEngine("DuckDuckGo", "https://duckduckgo.com/?q=", "duckduckgo.com"),
    SearchEngine("Bing", "https://www.bing.com/search?q=", "bing.com"),
    SearchEngine("Brave", "https://search.brave.com/search?q=", "search.brave.com"),
)

/** Index just past the built-in engines selects the user's own search URL (must contain the query at the end). */
val CustomSearchIndex get() = SearchEngines.size

fun currentSearchEngine(): SearchEngine =
    // A custom address must be a web address: it syncs between devices, and a "javascript:" one would run in the open page.
    if (WebPrefs.searchEngineIndex == CustomSearchIndex && isWebUrl(WebPrefs.customSearch))
        SearchEngine("Custom", WebPrefs.customSearch.trim(), "")
    else SearchEngines.getOrElse(WebPrefs.searchEngineIndex) { SearchEngines[0] }

/** Copy the persisted settings into the live [WebPrefs] holder. */
fun syncWebPrefs(settings: com.example.liquidsurf.data.AppSettings) {
    WebPrefs.javaScript = settings.javaScript
    WebPrefs.savePasswords = settings.savePasswords
    WebPrefs.textZoom = settings.textZoom
    WebPrefs.blockPopups = settings.blockPopups
    WebPrefs.acceptCookies = settings.acceptCookies
    WebPrefs.blockThirdPartyCookies = settings.blockThirdPartyCookies
    WebPrefs.searchEngineIndex = settings.searchEngineIndex
    WebPrefs.searchSuggestions = settings.searchSuggestions
    WebPrefs.loadImages = settings.loadImages
    WebPrefs.autoplay = settings.autoplay
    WebPrefs.forceZoom = settings.forceZoom
    WebPrefs.safeBrowsing = settings.safeBrowsing
    WebPrefs.doNotTrack = settings.doNotTrack
    WebPrefs.adBlock = settings.adBlock
    MediaLookup.enabled = settings.playInLiquidTube
    Bangs.custom = Bangs.decode(settings.searchShortcuts)
    Bangs.lang = com.example.liquidsurf.ui.Languages.effective(settings.appLanguage).take(2).ifBlank { "en" }
    if (PageCleaner.blockBanners != settings.blockCookieBanners) { PageCleaner.blockBanners = settings.blockCookieBanners; PageCleaner.refresh() }
    WebPrefs.stripTracking = settings.stripTracking
    WebPrefs.httpsOnly = settings.httpsOnly
    WebPrefs.externalApps = settings.externalApps
    WebPrefs.globalPrivacyControl = settings.globalPrivacyControl
    WebPrefs.saveHistory = settings.saveHistory
    WebPrefs.pullToRefresh = settings.pullToRefresh
    WebPrefs.desktopByDefault = settings.desktopByDefault
    WebPrefs.openInBackground = settings.openInBackground
    WebPrefs.downloadWifiOnly = settings.downloadWifiOnly
    WebPrefs.downloadNotify = settings.downloadNotify
    WebPrefs.newTabMode = settings.newTabMode
    WebPrefs.homepage = settings.homepage
    WebPrefs.customSearch = settings.customSearch
}
