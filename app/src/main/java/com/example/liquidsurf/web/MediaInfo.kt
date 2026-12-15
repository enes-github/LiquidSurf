package com.example.liquidsurf.web

import org.json.JSONArray
import org.json.JSONObject

/** What the notification, lock screen, Bluetooth and picture-in-picture show for the media a page plays. */
data class MediaInfo(
    val title: String,
    val artist: String,
    val album: String = "",
    /** The picture's address, or "" for LiquidSurf's own icon. */
    val artwork: String = "",
    val position: Float = 0f,
    val duration: Float = 0f,
    val playing: Boolean = false,
    /** The site's own mediaSession handlers (play, pause, previoustrack, nexttrack, seekbackward, seekforward, seekto). */
    val actions: Set<String> = emptySet(),
    val private: Boolean = false,
) {
    val hasPrev: Boolean get() = "previoustrack" in actions
    val hasNext: Boolean get() = "nexttrack" in actions
}

/** One picture a page offers, with its declared sizes ("512x512", "96x96 128x128", "any"). */
data class Artwork(val src: String, val sizes: String = "")

object MediaInfos {
    const val PRIVATE_TITLE = "Private tab"

    /**
     * Put into every page before its own scripts: remembers the site's mediaSession action handlers (and still
     * passes them on), so the notification's buttons can call them.
     */
    const val HOOK = "(function(){try{" +
        // WebView has no Media Session API: pages that use it would fail on their first line. A small stand-in
        // keeps them working and lets the notification show their title, artist, artwork and buttons.
        "if(!('MediaMetadata' in window)){window.MediaMetadata=function(o){o=o||{};this.title=o.title||'';this.artist=o.artist||'';" +
        "this.album=o.album||'';this.artwork=(o.artwork||[]).slice();};}" +
        "if(!navigator.mediaSession){var ms0={metadata:null,playbackState:'none',setActionHandler:function(){},setPositionState:function(){}," +
        "setMicrophoneActive:function(){},setCameraActive:function(){}};" +
        "try{Object.defineProperty(Navigator.prototype,'mediaSession',{configurable:true,get:function(){return ms0;}});}catch(e){}}" +
        "var ms=navigator.mediaSession;if(!ms||ms.__lsHooked)return;" +
        "var H={};Object.defineProperty(window,'__lsMsH',{value:H,enumerable:false});" +
        "var orig=ms.setActionHandler.bind(ms);" +
        "ms.setActionHandler=function(a,f){try{if(f)H[a]=f;else delete H[a];}catch(e){}return orig(a,f);};" +
        "Object.defineProperty(ms,'__lsHooked',{value:true});}catch(e){}})()"

    /**
     * Reads, from the page, its mediaSession metadata (title, artist, album, artwork), the playing element's own
     * title, og:title, the page title, og:image, its icons, the site's name and the handlers it set.
     */
    const val READ = "(function(){var o={};try{var md=navigator.mediaSession&&navigator.mediaSession.metadata;" +
        "if(md){o.t=md.title||'';o.a=md.artist||'';o.al=md.album||'';o.art=(md.artwork||[]).map(function(x){return {s:x.src,z:x.sizes||''};});}" +
        "var M=[].slice.call(document.querySelectorAll('video,audio'));var main=null,best=-1;" +
        "M.forEach(function(m){var a=(m.videoWidth||0)*(m.videoHeight||0);var s=(!m.muted&&m.volume>0?4e9:0)+(!m.paused&&!m.ended?2e9:0)+(m.played&&m.played.length?1e9:0)+a;if(m.duration>0&&s>best){best=s;main=m;}});" +
        "if(main){o.mt=main.title||main.getAttribute('aria-label')||'';o.p=!main.paused&&!main.ended;o.pos=main.currentTime||0;o.d=isFinite(main.duration)?main.duration:0;o.poster=main.poster||'';}" +
        "var meta=function(k){var e=document.querySelector('meta[property=\"'+k+'\"],meta[name=\"'+k+'\"]');return e?e.content||'':'';};" +
        "o.og=meta('og:title');o.ogi=meta('og:image');o.site=meta('og:site_name');o.dt=document.title||'';o.host=location.hostname;" +
        "o.icons=[].slice.call(document.querySelectorAll('link[rel~=\"icon\"],link[rel=\"apple-touch-icon\"],link[rel=\"apple-touch-icon-precomposed\"]')).map(function(l){return {s:l.href,z:l.getAttribute('sizes')||(l.rel.indexOf('apple')>=0?'180x180':'')};});" +
        "o.h=Object.keys(window.__lsMsH||{});o.yt=" + YouTubeChannel.JS + ";o.v=" + YouTubeChannel.VIDEO_JS + ";}catch(e){}return JSON.stringify(o);})()"

    /** The biggest picture (by its largest declared size; "any" counts as big), or "" when none is usable. */
    fun bestArtwork(list: List<Artwork>): String =
        list.filter { it.src.startsWith("https://") || it.src.startsWith("http://") }
            .maxByOrNull { sizeOf(it.sizes) }?.src.orEmpty()

    /** The largest edge of "WxH" entries ("any" = 4096, nothing declared = 1). */
    fun sizeOf(sizes: String): Int {
        if (sizes.contains("any", ignoreCase = true)) return 4096
        return Regex("(\\d+)\\s*[xX]\\s*(\\d+)").findAll(sizes).maxOfOrNull { minOf(it.groupValues[1].toInt(), it.groupValues[2].toInt()) } ?: 1
    }

    /**
     * The info to show, from what [READ] returned: the site's own metadata first; else the media's title, og:title
     * or the page title with the site's name as the artist; artwork from the metadata, else og:image, the video's
     * poster, the largest icon, else none (LiquidSurf's icon). A private tab shows only "Private tab".
     */
    fun choose(raw: String?, private: Boolean): MediaInfo? {
        val inner = runCatching { if (raw != null && raw.startsWith("\"")) JSONArray("[$raw]").getString(0) else raw }.getOrNull() ?: return null
        val o = runCatching { JSONObject(inner) }.getOrNull() ?: return null
        val pos = o.optDouble("pos", 0.0).toFloat().takeIf { it.isFinite() && it >= 0f } ?: 0f
        val dur = o.optDouble("d", 0.0).toFloat().takeIf { it.isFinite() && it >= 0f } ?: 0f
        val handlers = (0 until (o.optJSONArray("h")?.length() ?: 0)).map { o.optJSONArray("h")!!.optString(it) }.toSet()
        if (private) return MediaInfo(PRIVATE_TITLE, "", position = pos, duration = dur, playing = o.optBoolean("p"), actions = handlers, private = true)
        fun s(k: String) = o.optString(k).trim().take(300)
        val host = s("host").removePrefix("www.")
        val site = s("site").ifBlank { host }
        val mdTitle = s("t")
        val title = mdTitle.ifBlank { s("mt") }.ifBlank { s("og") }.ifBlank { s("dt") }.ifBlank { host }
        // YouTube's mobile site gives no media info here: its channel, read from the page, when it is about this video.
        val channel = if (mdTitle.isBlank() && YouTubeChannel.isYouTube(host)) YouTubeChannel.read(o.optString("yt"), o.optString("v")) else null
        val artist = if (mdTitle.isNotBlank()) s("a").ifBlank { site } else channel ?: site
        fun arts(k: String) = (0 until (o.optJSONArray(k)?.length() ?: 0)).mapNotNull { o.optJSONArray(k)!!.optJSONObject(it) }
            .map { Artwork(it.optString("s"), it.optString("z")) }
        val art = bestArtwork(arts("art")).ifBlank { bestArtwork(listOf(Artwork(s("ogi"), "any"))) }
            .ifBlank { bestArtwork(listOf(Artwork(s("poster"), "any"))) }
            .ifBlank { bestArtwork(arts("icons").filter { sizeOf(it.sizes) >= 96 }) }
        return MediaInfo(title, artist, if (mdTitle.isNotBlank()) s("al") else "", art, pos, dur, o.optBoolean("p"), handlers)
    }

    /**
     * A notification or headset button in the page: the site's own handler when it set one; otherwise play/pause the
     * main media, or skip 10 s (previous/next track become -10/+10 s), or go to [seekTo] seconds.
     */
    fun actionJs(action: String, seekTo: Float = 0f): String {
        val a = action.filter { it.isLetter() }
        val t = if (seekTo.isFinite()) seekTo.coerceAtLeast(0f) else 0f
        val fallback = when (a) {
            "play" -> "if(main)main.play();"
            "pause" -> "if(main)main.pause();"
            "previoustrack", "seekbackward" -> "if(main)main.currentTime=Math.max(0,main.currentTime-10);"
            "nexttrack", "seekforward" -> "if(main)main.currentTime=Math.min(isFinite(main.duration)?main.duration-0.25:1e9,main.currentTime+10);"
            "seekto" -> "if(main)main.currentTime=$t;"
            else -> ""
        }
        return "(function(){try{var H=window.__lsMsH||{};var f=H['$a'];" +
            "if(f){f({action:'$a',seekTime:$t,seekOffset:10});return;}" +
            "var M=[].slice.call(document.querySelectorAll('video,audio'));var main=null,best=-1;" +
            "M.forEach(function(m){var s=(!m.muted&&m.volume>0?4e9:0)+(!m.paused&&!m.ended?2e9:0)+(m.played&&m.played.length?1e9:0)+(m.videoWidth||0)*(m.videoHeight||0);if(m.duration>0&&s>best){best=s;main=m;}});" +
            "$fallback}catch(e){}})()"
    }
}
