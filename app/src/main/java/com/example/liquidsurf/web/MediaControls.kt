package com.example.liquidsurf.web

import org.json.JSONObject

/** What the page in front is playing (its main video or audio), as the video controls see it. */
data class PageMedia(val video: Boolean, val playing: Boolean, val rate: Float, val position: Float, val duration: Float)

/**
 * Video controls for any site: the page's main video (the largest one playing) or audio is found from the app, and
 * its speed, a skip of ten seconds either way, play / pause and "keep playing in the background" are set from a
 * small glass control. The speed is remembered per site. Nothing is added to the page until you use it.
 */
object MediaControls {
    val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

    /** The page's main media: what you can hear first (a muted preview in a feed never outranks it), then what plays, then what played. */
    private const val PICK = "var M=[].slice.call(document.querySelectorAll('video,audio'));" +
        "var main=null,best=-1;M.forEach(function(m){var a=(m.videoWidth||0)*(m.videoHeight||0);var s=(!m.muted&&m.volume>0?4e9:0)+(!m.paused&&!m.ended?2e9:0)+(m.played&&m.played.length?1e9:0)+a;if(m.duration>0&&s>best){best=s;main=m;}});"

    const val STATE = "(function(){$PICK if(!main||!(main.played&&main.played.length))return null;" +
        "return JSON.stringify({v:main.tagName==='VIDEO',p:!main.paused&&!main.ended,r:main.playbackRate,t:main.currentTime,d:isFinite(main.duration)?main.duration:0});})()"

    fun parse(raw: String?): PageMedia? {
        if (raw.isNullOrBlank() || raw == "null") return null
        val inner = runCatching { if (raw.startsWith("\"")) org.json.JSONArray("[$raw]").getString(0) else raw }.getOrNull() ?: return null
        val o = runCatching { JSONObject(inner) }.getOrNull() ?: return null
        return PageMedia(o.optBoolean("v"), o.optBoolean("p"), o.optDouble("r", 1.0).toFloat(), o.optDouble("t", 0.0).toFloat(), o.optDouble("d", 0.0).toFloat())
    }

    /** A speed the controls offer, nearest to [r] (pages can set odd ones). */
    fun nearestSpeed(r: Float): Float = SPEEDS.minByOrNull { kotlin.math.abs(it - r) } ?: 1f

    /** Every media element of the page at [rate] (clamped to 0.5–2). */
    fun setRate(rate: Float): String {
        val r = rate.coerceIn(0.5f, 2f)
        return "(function(){[].slice.call(document.querySelectorAll('video,audio')).forEach(function(m){try{m.playbackRate=$r;m.defaultPlaybackRate=$r;}catch(e){}});})()"
    }

    /** The main media [seconds] forward (or back when negative), kept inside the media. */
    fun skip(seconds: Int): String = "(function(){$PICK if(main){try{var t=main.currentTime+($seconds);main.currentTime=Math.max(0,isFinite(main.duration)?Math.min(main.duration-0.25,t):t);}catch(e){}}})()"

    /** Plays the main media if it is paused (never pauses). */
    const val TOGGLE_PLAY = "(function(){$PICK if(main&&main.paused){try{main.play();}catch(e){}}})()"

    const val TOGGLE = "(function(){$PICK if(main){try{if(main.paused)main.play();else main.pause();}catch(e){}}})()"

    /**
     * Keep playing in the background: the page is told it is still on screen when the app is not, so it doesn't
     * stop its own video (many sites pause when hidden). The app keeps the sound going with its own service.
     */
    const val KEEP_ALIVE = "(function(){if(window.__lsKeep)return;window.__lsKeep=1;try{" +
        "Object.defineProperty(document,'hidden',{configurable:true,get:function(){return false}});" +
        "Object.defineProperty(document,'visibilityState',{configurable:true,get:function(){return 'visible'}});" +
        "document.addEventListener('visibilitychange',function(e){e.stopImmediatePropagation();},true);" +
        "window.addEventListener('blur',function(e){e.stopImmediatePropagation();},true);" +
        "window.addEventListener('pagehide',function(e){e.stopImmediatePropagation();},true);" +
        "document.addEventListener('freeze',function(e){e.stopImmediatePropagation();},true);}catch(e){}})()"

    /** The per-site speed as stored (percent, 0 = not set) to a rate, and back. */
    fun rateOf(stored: Int): Float? = if (stored in 50..200) stored / 100f else null
    fun storedOf(rate: Float): Int = (rate.coerceIn(0.5f, 2f) * 100).toInt()

    /** "1.25×", "2×": the speed as the chip shows it. */
    fun label(rate: Float): String {
        val r = (rate * 100).toInt() / 100f
        val s = if (r == r.toInt().toFloat()) r.toInt().toString() else r.toString().trimEnd('0').trimEnd('.')
        return "$s×"
    }
}
