package com.example.liquidsurf.web

/** Removes tracking parameters (utm_*, fbclid, gclid …) from a link, leaving everything else untouched. */
object LinkCleaner {
    private val EXACT = setOf(
        "fbclid", "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid", "ttclid", "li_fat_id",
        "igshid", "igsh", "mc_eid", "mc_cid", "_hsenc", "_hsmi", "mkt_tok", "oly_enc_id", "oly_anon_id", "vero_id",
        "ref_src", "ref_url", "s_cid", "spm", "scid", "ocid", "cmpid", "_ga", "_gl",
    )

    private fun isTracking(name: String): Boolean {
        val n = name.lowercase()
        return n.startsWith("utm_") || n in EXACT
    }

    /** [clean] when "Remove Tracking from Links" is on. */
    fun cleanIfEnabled(url: String): String = if (WebPrefs.stripTracking) clean(url) else url

    /** The link without tracking parameters; the same string when there is nothing to remove. */
    fun clean(url: String): String {
        val q = url.indexOf('?')
        if (q < 0 || !(url.startsWith("http://") || url.startsWith("https://"))) return url
        val hash = url.indexOf('#', q).let { if (it < 0) url.length else it }
        val query = url.substring(q + 1, hash)
        if (query.isEmpty()) return url
        val kept = query.split('&').filter { part -> part.isNotEmpty() && !isTracking(part.substringBefore('=')) }
        if (kept.size == query.split('&').size) return url
        return url.substring(0, q) + (if (kept.isEmpty()) "" else "?" + kept.joinToString("&")) + url.substring(hash)
    }
}
