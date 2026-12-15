package com.example.liquidsurf.web

/**
 * In dark mode, WebView darkens pages that have no dark design of their own ("algorithmic darkening"); their styles
 * still say light colours. The scripts that read a page's colours mark such pages ("auto:"), and the colour is
 * darkened the same way here, so the bars and margins match what is on screen.
 */
object DarkColors {
    /** Added to a colour script: "auto:" before the colour when the page is being darkened. */
    const val AUTO_JS = "(function(){try{var d=window.matchMedia&&matchMedia('(prefers-color-scheme: dark)').matches;" +
        "if(!d)return false;var m=document.querySelector('meta[name=\"color-scheme\"]');" +
        "var cs=(getComputedStyle(document.documentElement).colorScheme||'')+' '+(m&&m.content||'');" +
        "return !/dark/i.test(cs);}catch(e){return false}})()"

    /** A colour script's answer: the colour, darkened when the page is. */
    fun read(raw: String?): Int? {
        val s = raw?.trim()?.trim('"')?.trim() ?: return null
        val auto = s.startsWith("auto:")
        val c = parseCssColor(s.removePrefix("auto:")) ?: return null
        return if (auto) darken(c) else c
    }

    /** Light colours turned dark with the same hue (lightness mirrored), as the engine's darkening does; dark ones stay. */
    fun darken(argb: Int): Int {
        val a = argb ushr 24 and 0xff
        val r = (argb shr 16 and 0xff) / 255f; val g = (argb shr 8 and 0xff) / 255f; val b = (argb and 0xff) / 255f
        val max = maxOf(r, g, b); val min = minOf(r, g, b)
        val l = (max + min) / 2f
        if (l <= 0.5f) return argb
        val d = max - min
        val s = if (d == 0f) 0f else d / (1f - kotlin.math.abs(2f * l - 1f))
        val h = when {
            d == 0f -> 0f
            max == r -> ((g - b) / d).mod(6f)
            max == g -> (b - r) / d + 2f
            else -> (r - g) / d + 4f
        } * 60f
        val nl = (1f - l).coerceAtLeast(0.1f)
        val cc = (1f - kotlin.math.abs(2f * nl - 1f)) * s
        val x = cc * (1f - kotlin.math.abs((h / 60f).mod(2f) - 1f))
        val m = nl - cc / 2f
        val (rr, gg, bb) = when ((h / 60f).toInt().coerceIn(0, 5)) {
            0 -> Triple(cc, x, 0f); 1 -> Triple(x, cc, 0f); 2 -> Triple(0f, cc, x)
            3 -> Triple(0f, x, cc); 4 -> Triple(x, 0f, cc); else -> Triple(cc, 0f, x)
        }
        fun ch(v: Float) = ((v + m) * 255f).toInt().coerceIn(0, 255)
        return (a shl 24) or (ch(rr) shl 16) or (ch(gg) shl 8) or ch(bb)
    }
}
