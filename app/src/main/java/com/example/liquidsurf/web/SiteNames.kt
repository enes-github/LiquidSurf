package com.example.liquidsurf.web

/** Readable names for sites, and which addresses aren't worth remembering. */
object SiteNames {
    private fun isIp(host: String) = host.isNotEmpty() && host.all { it.isDigit() || it == '.' || it == ':' }

    /** The site a host belongs to: en.wikipedia.org and wikipedia.org are the same one. */
    fun site(host: String): String {
        val h = host.lowercase().removePrefix("www.")
        if (isIp(h)) return h
        val p = h.split('.')
        if (p.size <= 2) return h
        // Different products that happen to share a domain stay apart.
        if (p.takeLast(2).joinToString(".") == "google.com") return h
        val n = if (p[p.size - 2] in setOf("co", "com", "net", "org", "gov", "edu") && p.last().length == 2) 3 else 2
        return p.takeLast(n).joinToString(".")
    }

    /** "en.wikipedia.org" → "Wikipedia", "news.google.com" → "News", an IP address stays as it is. */
    fun name(host: String): String {
        val s = site(host)
        if (isIp(s)) return s
        return s.substringBefore('.').replaceFirstChar { it.uppercase() }
    }

    /** Cookie-consent walls and similar stops on the way: not history, not suggestions. */
    fun isJunk(url: String): Boolean {
        val host = url.substringAfter("://", "").substringBefore('/').substringBefore('?').lowercase()
        return host.startsWith("consent.") || host.startsWith("guce.") || url.contains("/sorry/index")
    }
}
