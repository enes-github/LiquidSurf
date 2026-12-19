package com.example.liquidsurf.web

import android.net.Uri
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient

/**
 * Activity-level hooks the WebView engine needs but a plain [android.content.Context] can't do:
 * picking files for `<input type=file>`, going fullscreen for video, and asking for runtime
 * Android permissions (camera / mic / location) on behalf of a web page. [MainActivity] fills
 * these in; the per-tab [WebChromeClient] calls them. Null when no Activity is attached.
 */
object WebHostBridge {
    /** Launch a file picker for `<input type=file>`; deliver the chosen URIs to [callback]. */
    var fileChooser: ((callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams) -> Boolean)? = null

    /** Show [view] fullscreen (e.g. a <video> going fullscreen). */
    var enterFullscreen: ((view: View, onExit: WebChromeClient.CustomViewCallback) -> Unit)? = null

    /** Leave fullscreen. */
    var exitFullscreen: (() -> Unit)? = null

    /** Ask for the user's fingerprint / screen lock; [result] gets true on success (or if no lock is set up). */
    var authenticate: ((result: (Boolean) -> Unit) -> Unit)? = null

    /** What the next [authenticate] is for, as its title; null for private tabs. */
    var authTitle: String? = null

    /** Pause every playing <audio>/<video> in all tabs (the media notification's Pause button). */
    var pauseMedia: (() -> Unit)? = null

    /** The video picture-in-picture would show now (set by the screen as videos start and stop), or null. */
    val pip = androidx.compose.runtime.mutableStateOf<PipSpec?>(null)
    /** The app is in its picture-in-picture window. */
    val inPip = androidx.compose.runtime.mutableStateOf(false)
    /** While in the picture-in-picture window: the page's frame as it was (see PipFrame). */
    val pipFrame = androidx.compose.runtime.mutableStateOf<PipFrame?>(null)
    /** Into the window (the video alone) / out of it (closed = the window was dismissed, not expanded). */
    var pipEnter: (() -> Unit)? = null
    var pipExit: ((closed: Boolean) -> Unit)? = null
    /** The window's buttons: "back", "toggle", "forward". */
    var pipAction: ((String) -> Unit)? = null
    /** Play again (the media notification's Play, the lock screen, headphones). */
    var resumeMedia: (() -> Unit)? = null
    /** A media button (notification, lock screen, headset): the site's own handler, else the fallback. */
    var mediaAction: ((String, Float) -> Unit)? = null
    /** A user script address (.user.js) or an extension package was opened: offer to install it (never just load it). */
    var offerInstall: ((String) -> Unit)? = null
    /** A script address opened before the screen was ready (a link from another app on a cold start): offered then. */
    @Volatile var pendingInstall: String? = null
    /** A page wants its media kept playing when the app is left, and its title for the notification. */
    var keepPlayingTitle: (() -> String?)? = null

    /** Opens an address in a new tab in front (Play in LiquidTube without the app: its web player). */
    var openInNewTab: ((String) -> Unit)? = null

    /** A page is about to open from outside the screen (a notification, the widget, another app): closes what would cover it. */
    var uncover: (() -> Unit)? = null

    /** Save the tabs' previews (called as the app leaves the screen). */
    var savePreviews: (() -> Unit)? = null

    /** True while a page video is fullscreen (so leaving the app can drop it into picture-in-picture). */
    @Volatile var videoFullscreen: Boolean = false

    /** Open the omnibar as soon as the UI is up (home-screen widget / shortcut "Search"). */
    var openOmniRequest: androidx.compose.runtime.MutableState<Boolean> = androidx.compose.runtime.mutableStateOf(false)

    /** Start voice search as soon as the omnibar opens (home-screen widget's mic). */
    var voiceRequest: Boolean = false

    /** Request Android runtime permissions; [result] gets true only if all were granted. */
    var requestPermissions: ((permissions: Array<String>, result: (Boolean) -> Unit) -> Unit)? = null
}
