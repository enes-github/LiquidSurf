package com.example.liquidsurf.web

import org.json.JSONArray

/** One <video> of the page: its own size, where it is in the page's window (page pixels), and whether it plays. */
data class VideoInfo(
    val videoW: Int, val videoH: Int,
    val left: Float, val top: Float, val width: Float, val height: Float,
    val playing: Boolean, val visible: Boolean,
)

/** What picture-in-picture would show now: the tab, its video's shape and on-screen rectangle (screen pixels). */
/**
 * The page as it was when the picture-in-picture window opened: the WebView's size and the video's place in it
 * (pixels). In the window the page keeps that size (sites such as YouTube pause their video when the page is resized
 * to the small window) and the picture is zoomed onto the video instead.
 */
data class PipFrame(val viewW: Int, val viewH: Int, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val valid: Boolean get() = viewW > 0 && viewH > 0 && right > left && bottom > top

    /** Scale and offset that fit the video into a [w] x [h] window (centred, nothing cut off). */
    fun fit(w: Int, h: Int): Triple<Float, Float, Float> {
        if (!valid || w <= 0 || h <= 0) return Triple(1f, 0f, 0f)
        val vw = (right - left).toFloat(); val vh = (bottom - top).toFloat()
        val s = minOf(w / vw, h / vh)
        return Triple(s, (w - vw * s) / 2f - left * s, (h - vh * s) / 2f - top * s)
    }

    companion object {
        /** From the video's rectangle in the window and the WebView's place in it (both window pixels). */
        fun of(spec: PipSpec, viewX: Int, viewY: Int, viewW: Int, viewH: Int): PipFrame =
            PipFrame(viewW, viewH,
                (spec.rectLeft - viewX).coerceIn(0, viewW), (spec.rectTop - viewY).coerceIn(0, viewH),
                (spec.rectRight - viewX).coerceIn(0, viewW), (spec.rectBottom - viewY).coerceIn(0, viewH))
    }
}

data class PipSpec(
    val tabId: Long, val aspectW: Int, val aspectH: Int, val playing: Boolean,
    val rectLeft: Int, val rectTop: Int, val rectRight: Int, val rectBottom: Int,
)

/**
 * Picture-in-picture for every video: when a video plays in the tab in front and you leave the app, it carries on
 * in a small window showing the video alone. Pure parts here (which video, its shape, when to tell Android); the
 * page side is [STATE], [ENTER] and [EXIT].
 */
object Pip {
    /** Android's limits for a picture-in-picture window's shape. */
    const val MAX_RATIO = 2.39f

    /** The window's shape for a video [w] x [h], kept within Android's limits; 16:9 when unknown. */
    fun aspect(w: Int, h: Int): Pair<Int, Int> {
        if (w <= 0 || h <= 0) return 16 to 9
        val r = w.toFloat() / h
        return when {
            r > MAX_RATIO -> 239 to 100
            r < 1f / MAX_RATIO -> 100 to 239
            else -> {
                // Reduced, and small enough for Android's Rational.
                var a = w; var b = h
                while (a > 10_000 || b > 10_000) { a /= 2; b /= 2 }
                val g = gcd(a, b).coerceAtLeast(1)
                (a / g).coerceAtLeast(1) to (b / g).coerceAtLeast(1)
            }
        }
    }

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    /** The page's main video: the largest one with a picture that is playing and on screen; -1 when none plays. */
    fun choose(videos: List<VideoInfo>): Int {
        var best = -1; var area = 0f
        videos.forEachIndexed { i, v ->
            // Sound alone (no picture: an audio file shown in a <video>) goes through background play instead.
            if (!v.playing || !v.visible || v.videoW <= 0 || v.videoH <= 0) return@forEachIndexed
            val a = v.width * v.height
            if (a > area) { area = a; best = i }
        }
        return best
    }

    /** Whether picture-in-picture is offered for this tab now. */
    fun eligible(settingOn: Boolean, siteOn: Boolean, private: Boolean, privateLocked: Boolean, videoPlaying: Boolean): Boolean =
        settingOn && siteOn && videoPlaying && !(private && privateLocked)

    /** The spec to give Android when it changed (null: nothing to do). Android is only told about real changes. */
    fun update(previous: PipSpec?, now: PipSpec?): PipSpec? = if (now != null && now != previous) now else null

    /**
     * Leaving with a video playing while picture-in-picture is switched off for the app (system settings): a note is
     * due the next time you are back, once. Returns whether to note it.
     */
    fun noticeDue(videoPlaying: Boolean, allowed: Boolean, shownBefore: Boolean): Boolean = videoPlaying && !allowed && !shownBefore

    /** Whether the system lets the app use picture-in-picture (it can be switched off per app in system settings). */
    fun allowed(context: android.content.Context): Boolean = runCatching {
        val ops = context.getSystemService(android.app.AppOpsManager::class.java)
        ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_PICTURE_IN_PICTURE, android.os.Process.myUid(), context.packageName) == android.app.AppOpsManager.MODE_ALLOWED
    }.getOrDefault(true)

    /** The system's picture-in-picture page for this app when there is one, else the app's own details page. */
    fun openSettings(context: android.content.Context) {
        val pkg = android.net.Uri.parse("package:" + context.packageName)
        val pip = android.content.Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS", pkg).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching { if (pip.resolveActivity(context.packageManager) != null) { context.startActivity(pip); true } else false }.getOrDefault(false)
        if (!ok) runCatching {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** The page's videos, as JSON. */
    const val STATE = "(function(){var V=[].slice.call(document.querySelectorAll('video')).slice(0,12);" +
        "return JSON.stringify({vw:window.innerWidth,v:V.map(function(m){var r=m.getBoundingClientRect();" +
        "return {w:m.videoWidth||0,h:m.videoHeight||0,l:r.left,t:r.top,cw:r.width,ch:r.height,p:!m.paused&&!m.ended&&m.readyState>2," +
        "s:r.width>0&&r.height>0&&r.bottom>0&&r.right>0&&r.top<window.innerHeight&&r.left<window.innerWidth};})});})()"

    /** The page's report: its window width (page pixels) and its videos. */
    fun parse(raw: String?): Pair<Float, List<VideoInfo>>? {
        if (raw.isNullOrBlank() || raw == "null") return null
        val inner = runCatching { if (raw.startsWith("\"")) JSONArray("[$raw]").getString(0) else raw }.getOrNull() ?: return null
        val o = runCatching { org.json.JSONObject(inner) }.getOrNull() ?: return null
        val a = o.optJSONArray("v") ?: return null
        val list = (0 until a.length()).mapNotNull { i ->
            val v = a.optJSONObject(i) ?: return@mapNotNull null
            VideoInfo(v.optInt("w"), v.optInt("h"), v.optDouble("l", 0.0).toFloat(), v.optDouble("t", 0.0).toFloat(),
                v.optDouble("cw", 0.0).toFloat(), v.optDouble("ch", 0.0).toFloat(), v.optBoolean("p"), v.optBoolean("s"))
        }
        return o.optDouble("vw", 0.0).toFloat() to list
    }

    /**
     * Into the window: the main video alone on black, filling the page's window (everything else is hidden, not
     * removed, so nothing of the page changes), with the scroll position kept for the way back.
     */
    const val ENTER = "(function(){var V=[].slice.call(document.querySelectorAll('video'));var m=null,a=0;" +
        "V.forEach(function(v){var r=v.getBoundingClientRect();var s=r.width*r.height;if(!v.paused&&s>a){a=s;m=v;}});if(!m)return false;" +
        "window.__lsPipY=window.scrollY;m.classList.add('ls-pip');document.documentElement.classList.add('ls-pip-on');" +
        // A transformed or clipped container would keep a fixed video inside it: its containers are freed for the
        // while (their own styles kept to put back).
        "var A=window.__lsPipAnc=[],p=m.parentElement;while(p&&p!==document.documentElement){A.push([p,p.getAttribute('style')]);" +
        "['transform','filter','contain','perspective','backdrop-filter'].forEach(function(k){p.style.setProperty(k,'none','important');});" +
        "p.style.setProperty('will-change','auto','important');p.style.setProperty('overflow','visible','important');p=p.parentElement;}" +
        "var s=document.getElementById('ls-pip-style');if(!s){s=document.createElement('style');s.id='ls-pip-style';(document.head||document.documentElement).appendChild(s);}" +
        "s.textContent='html.ls-pip-on,html.ls-pip-on body{background:#000!important;overflow:hidden!important}html.ls-pip-on *{visibility:hidden!important}" +
        "html.ls-pip-on video.ls-pip{visibility:visible!important;position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;" +
        "max-width:none!important;max-height:none!important;z-index:2147483647!important;object-fit:contain!important;background:#000!important;transform:none!important;margin:0!important}';return true;})()"

    /** Out of the window: the page exactly as it was, at the same place. */
    const val EXIT = "(function(){document.documentElement.classList.remove('ls-pip-on');" +
        "(window.__lsPipAnc||[]).forEach(function(x){if(x[1]===null)x[0].removeAttribute('style');else x[0].setAttribute('style',x[1]);});window.__lsPipAnc=null;" +
        "[].slice.call(document.querySelectorAll('video.ls-pip')).forEach(function(v){v.classList.remove('ls-pip');});" +
        "var y=window.__lsPipY;if(typeof y==='number'){setTimeout(function(){window.scrollTo(0,y);},60);setTimeout(function(){window.scrollTo(0,y);},400);}})()"

    /** The window was closed (not expanded): the video stops, as Android expects. */
    const val PAUSE = "(function(){[].slice.call(document.querySelectorAll('video')).forEach(function(v){try{v.pause();}catch(e){}});})()"
}
