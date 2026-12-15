package com.example.liquidsurf.web

/**
 * How Reader shows an article (its Aa sheet): font, text size, page colour, line width and line spacing. Remembered
 * (and synced) as settings; laid over the reader page as one style sheet, so a change shows at once.
 */
data class ReaderLook(
    /** 0 serif, 1 sans, 2 mono. */
    val font: Int = 0,
    /** Text size in percent, 80..160. */
    val size: Int = 100,
    /** -1 like the app (light or dark), 0 light, 1 sepia, 2 dark. */
    val theme: Int = -1,
    /** 0 narrow, 1 medium, 2 wide. */
    val width: Int = 1,
    /** 0 tight, 1 normal, 2 loose. */
    val spacing: Int = 1,
) {
    fun clamped() = ReaderLook(font.coerceIn(0, 2), size.coerceIn(80, 160), theme.coerceIn(-1, 2), width.coerceIn(0, 2), spacing.coerceIn(0, 2))

    companion object {
        val FONTS = listOf("Georgia, 'Noto Serif', 'Droid Serif', serif", "-apple-system, system-ui, Roboto, sans-serif", "'Roboto Mono', 'Droid Sans Mono', monospace")
        /** Page, text and quiet text colours of light, sepia and dark. */
        val THEMES = listOf(Triple("#ffffff", "#1a1a1a", "#666666"), Triple("#f4ecd8", "#3b2f1e", "#7a6a52"), Triple("#121212", "#e6e6e6", "#9a9a9a"))
        val WIDTHS = listOf("32rem", "40rem", "48rem")
        val SPACINGS = listOf("1.45", "1.65", "1.9")
        const val MIN_SIZE = 80
        const val MAX_SIZE = 160

        fun step(size: Int, dir: Int): Int = (size + 10 * dir).coerceIn(MIN_SIZE, MAX_SIZE)
    }

    /** The colours to use: the chosen ones, or light/dark like the app. */
    fun colours(darkApp: Boolean): Triple<String, String, String> = THEMES[if (theme in 0..2) theme else if (darkApp) 2 else 0]

    /** The style sheet laid over the reader page. */
    fun css(darkApp: Boolean): String {
        val l = clamped()
        val (bg, fg, muted) = l.colours(darkApp)
        val px = 17 * l.size / 100.0
        return "html,body{background:$bg!important}" +
            "#ls-reader{max-width:${WIDTHS[l.width]}!important;background:$bg!important;color:$fg!important;" +
            "font-family:${FONTS[l.font]}!important;font-size:${"%.1f".format(java.util.Locale.US, px)}px!important;line-height:${SPACINGS[l.spacing]}!important}" +
            "#ls-reader h1{font-family:${FONTS[l.font]}!important;color:$fg!important}" +
            "#ls-reader .ls-body *{color:inherit;font-family:inherit!important;line-height:inherit!important}" +
            "#ls-reader a{color:${if (l.theme == 1) "#8a5a12" else "#0a84ff"}!important}" +
            "#ls-reader > div:nth-child(2){color:$muted!important}"
    }

    /** The script that puts [css] on the reader page (replacing the last one). */
    fun applyJs(darkApp: Boolean): String {
        val q = org.json.JSONObject.quote(css(darkApp))
        return "(function(){if(!document.getElementById('ls-reader'))return false;var s=document.getElementById('ls-rstyle');" +
            "if(!s){s=document.createElement('style');s.id='ls-rstyle';(document.head||document.documentElement).appendChild(s);}s.textContent=$q;return true;})()"
    }
}
