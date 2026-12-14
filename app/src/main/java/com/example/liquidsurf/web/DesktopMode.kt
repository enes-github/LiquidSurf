package com.example.liquidsurf.web

import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * "Request Desktop Site", done the way desktop Chrome looks to a site: not only the user-agent string, but the
 * client hints (Sec-CH-UA-Mobile, -Platform; navigator.userAgentData) and a desktop-width layout, which is what
 * Google, YouTube, Wikipedia and most large sites actually decide by.
 */
object DesktopMode {
    const val CHROME_MAJOR = "131"
    const val CHROME_FULL = "131.0.6778.86"

    /** A current desktop Chrome on Windows (the most widely served desktop), matching [desktopMetadata]. */
    const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$CHROME_MAJOR.0.0.0 Safari/537.36"

    /** The layout width a desktop page gets (Chrome's desktop mode uses about this much). */
    const val LAYOUT_WIDTH = 1024

    /** The WebView's own agent made to look like Chrome: no "; wv" or "Version/4.0" (Google refuses to sign in otherwise). */
    fun cleanUa(ua: String): String = ua.replace("; wv", "").replace("Version/4.0 ", "")

    /**
     * The address to load for the desktop version of [url]: a mobile host ("m.", "mobile.", "en.m.") without its
     * mobile part, so a server that redirected to its mobile site is undone; null when the address is fine as it is.
     */
    fun desktopUrl(url: String): String? {
        val uri = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        val desktopHost = when {
            host.startsWith("m.") -> host.removePrefix("m.").let { h -> if (h.split('.').size == 2) "www.$h" else h }
            host.startsWith("mobile.") -> host.removePrefix("mobile.").let { h -> if (h.split('.').size == 2) "www.$h" else h }
            Regex("^[a-z]{2,3}\\.m\\.").containsMatchIn(host) -> host.replaceFirst(".m.", ".")
            else -> return null
        }
        return uri.buildUpon().authority(desktopHost + (if (uri.port > 0) ":${uri.port}" else "")).build().toString()
    }

    /** A site's name without its mobile or www prefix: m.youtube.com, www.youtube.com -> youtube.com; en.m.wikipedia.org -> en.wikipedia.org. */
    fun hostFamily(host: String): String {
        val h = host.lowercase().trimEnd('.')
        return when {
            h.startsWith("www.") -> h.removePrefix("www.")
            h.startsWith("m.") -> h.removePrefix("m.")
            h.startsWith("mobile.") -> h.removePrefix("mobile.")
            Regex("^[a-z]{2,3}\\.m\\.").containsMatchIn(h) -> h.replaceFirst(".m.", ".")
            else -> h
        }
    }

    /** The hosts of one site whose per-site settings count for [host]: itself, its family name, and www., m., mobile. of it. */
    fun familyHosts(host: String): List<String> {
        val f = hostFamily(host)
        val lang = Regex("^([a-z]{2,3})\\.(.+)$").find(f)
        val extra = if (lang != null && f.split('.').size >= 3) listOf("${lang.groupValues[1]}.m.${lang.groupValues[2]}") else emptyList()
        return (listOf(host.lowercase(), f, "www.$f", "m.$f", "mobile.$f") + extra).distinct()
    }

    /** Client hints of desktop Chrome on 64-bit Windows 10/11. */
    fun desktopMetadata(): UserAgentMetadata {
        fun brand(name: String, major: String, full: String) =
            UserAgentMetadata.BrandVersion.Builder().setBrand(name).setMajorVersion(major).setFullVersion(full).build()
        return UserAgentMetadata.Builder()
            .setBrandVersionList(listOf(
                brand("Google Chrome", CHROME_MAJOR, CHROME_FULL),
                brand("Chromium", CHROME_MAJOR, CHROME_FULL),
                brand("Not_A Brand", "24", "24.0.0.0"),
            ))
            .setFullVersion(CHROME_FULL)
            .setPlatform("Windows")
            .setPlatformVersion("10.0.0")
            .setArchitecture("x86")
            .setModel("")
            .setMobile(false)
            .setBitness(64)
            .setWow64(false)
            .build()
    }

    /**
     * Set at the start of every document while desktop mode is on: the page is laid out [LAYOUT_WIDTH] wide even if
     * it asks for "width=device-width" (and stays so if it changes its viewport later), and the few properties sites
     * test in script (touch points, platform) say desktop too.
     */
    val VIEWPORT_JS = """
(function(){try{
 var W=$LAYOUT_WIDTH;
 // Laid out W wide and shown whole (zoomed out to the screen's width), pinch-zoom allowed.
 var S=Math.min(1,((window.screen&&screen.width)||innerWidth)/W).toFixed(3);
 var C='width='+W+',initial-scale='+S+',minimum-scale='+S+',user-scalable=yes';
 function fix(){var h=document.head||document.documentElement;if(!h)return;
  var ms=document.querySelectorAll('meta[name=viewport]');
  if(!ms.length){var m=document.createElement('meta');m.name='viewport';m.content=C;h.appendChild(m);return;}
  for(var i=0;i<ms.length;i++){if(ms[i].content!==C)ms[i].content=C;}}
 fix();
 new MutationObserver(fix).observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['content']});
 try{Object.defineProperty(navigator,'maxTouchPoints',{get:function(){return 0}});}catch(e){}
 try{Object.defineProperty(navigator,'platform',{get:function(){return 'Win32'}});}catch(e){}
}catch(e){}})();
""".trimIndent()

    /** The engine's initial scale (percent) that fits [LAYOUT_WIDTH] CSS px into a view [widthPx] wide at [density]; 0 = unknown. */
    fun initialScalePercent(widthPx: Int, density: Float): Int =
        if (widthPx <= 0 || density <= 0f) 0 else Math.round(100f * widthPx / (LAYOUT_WIDTH * density)).coerceAtLeast(1)

    /** The zoom factor that brings a page shown at [scale] (device px per CSS px) to fit [LAYOUT_WIDTH] into [widthPx]; null if it already fits. */
    fun fitZoom(scale: Float, widthPx: Int): Float? {
        if (scale <= 0f || widthPx <= 0) return null
        val fit = widthPx.toFloat() / LAYOUT_WIDTH
        return if (scale > fit * 1.04f) (fit / scale).coerceIn(0.05f, 1f) else null
    }

    val metadataSupported: Boolean get() = runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA) }.getOrDefault(false)
    val scriptSupported: Boolean get() = runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) }.getOrDefault(false)

    /** What one WebView needs to switch back: its own (mobile) metadata and the desktop script while it is on. */
    class State(val mobileUa: String) {
        var mobileMetadata: UserAgentMetadata? = null
        var script: ScriptHandler? = null
    }

    /** Puts [view] into desktop ([on]) or mobile mode: agent, client hints, layout width. Doesn't reload. */
    fun apply(view: WebView, state: State, on: Boolean) {
        val s = view.settings
        s.userAgentString = if (on) DESKTOP_UA else cleanUa(state.mobileUa)
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.builtInZoomControls = true
        s.displayZoomControls = false
        // Opens showing the whole 1024 px page across the screen (the engine's percent is per CSS pixel, so the
        // screen density counts); 0 = the engine's own choice again for mobile pages.
        runCatching { view.setInitialScale(if (on) initialScalePercent(view.width, view.resources.displayMetrics.density) else 0) }
        if (metadataSupported) runCatching {
            if (on) {
                if (state.mobileMetadata == null) state.mobileMetadata = WebSettingsCompat.getUserAgentMetadata(s)
                WebSettingsCompat.setUserAgentMetadata(s, desktopMetadata())
            } else state.mobileMetadata?.let { WebSettingsCompat.setUserAgentMetadata(s, it) }
        }
        if (scriptSupported) runCatching {
            if (on && state.script == null) state.script = WebViewCompat.addDocumentStartJavaScript(view, VIEWPORT_JS, setOf("*"))
            if (!on) { state.script?.remove(); state.script = null }
        }
    }
}
