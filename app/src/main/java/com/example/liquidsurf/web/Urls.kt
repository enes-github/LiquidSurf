package com.example.liquidsurf.web

/**
 * Address rules shared by everything that takes a link from outside (sync, imports, feeds, the widget):
 * only web addresses may be opened, and sites are compared by a normalised host. No Android in it.
 */

/** True for an http(s) address with something after "://": the only links taken from outside. */
fun isWebUrl(url: String?): Boolean {
    val u = url?.trim() ?: return false
    val colon = u.indexOf("://")
    if (colon <= 0) return false
    val scheme = u.substring(0, colon).lowercase()
    return (scheme == "http" || scheme == "https") && u.length > colon + 3
}

/**
 * The host of an address as the browser engine sees it: after any user info, without the port, lower case,
 * no trailing dot, Unicode names in punycode. Null when there is no usable host.
 */
fun hostOfUrl(url: String): String? {
    val rest = url.trim().substringAfter("://", "")
    if (rest.isEmpty()) return null
    // The authority ends at the first '/', '?', '#' (a backslash too, as browsers read it for web addresses).
    val end = rest.indexOfFirst { it == '/' || it == '?' || it == '#' || it == '\\' }.let { if (it < 0) rest.length else it }
    val authority = rest.substring(0, end).substringAfterLast('@')
    val host = if (authority.startsWith("[")) authority.substringBefore(']') + "]" else authority.substringBefore(':')
    return normalizeHost(host)
}

/** Lower case, no trailing dot, punycode; null for anything that can't be a host name or address. */
fun normalizeHost(host: String?): String? {
    var h = host?.trim()?.trimEnd('.')?.lowercase() ?: return null
    if (h.isEmpty()) return null
    if (h.startsWith("[")) return h.takeIf { it.endsWith("]") && it.length > 2 && it.drop(1).dropLast(1).all { c -> c.isLetterOrDigit() || c == ':' || c == '.' } }
    if (h.any { it.code > 127 }) h = runCatching { java.net.IDN.toASCII(h, java.net.IDN.ALLOW_UNASSIGNED) }.getOrNull()?.lowercase() ?: return null
    return h.takeIf { it.all { c -> c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '.' || c == '_' } && !it.startsWith('.') && ".." !in it }
}

/** Sites: the part of a host someone registered (en.wikipedia.org -> wikipedia.org, ox.ac.uk stays). */
object Domains {
    /**
     * Two-level suffixes under which people register names: country second levels and the shared hosting
     * domains where every name is a different owner. A short list, not the whole Public Suffix List.
     */
    private val suffixes = setOf(
        "ac.uk", "co.uk", "gov.uk", "ltd.uk", "me.uk", "net.uk", "nhs.uk", "org.uk", "plc.uk", "police.uk", "sch.uk",
        "ac.jp", "co.jp", "go.jp", "ne.jp", "or.jp", "gr.jp", "ed.jp", "lg.jp",
        "com.tr", "net.tr", "org.tr", "gov.tr", "edu.tr", "bel.tr", "gen.tr", "k12.tr", "av.tr", "bbs.tr", "biz.tr", "info.tr", "web.tr", "pol.tr", "tsk.tr", "name.tr",
        "com.es", "gob.es", "org.es", "nom.es", "edu.es",
        "com.au", "net.au", "org.au", "edu.au", "gov.au", "asn.au", "id.au",
        "co.nz", "org.nz", "govt.nz", "ac.nz", "co.za", "org.za", "gov.za", "ac.za",
        "com.br", "gov.br", "org.br", "net.br", "com.mx", "gob.mx", "org.mx", "com.ar", "gob.ar", "com.co", "gov.co",
        "co.in", "gov.in", "ac.in", "org.in", "net.in", "co.kr", "or.kr", "ac.kr", "go.kr", "com.cn", "gov.cn", "edu.cn", "net.cn", "org.cn",
        "com.hk", "gov.hk", "com.tw", "gov.tw", "com.sg", "gov.sg", "edu.sg", "co.il", "ac.il", "gov.il", "co.id", "go.id", "ac.id",
        "com.my", "gov.my", "co.th", "go.th", "ac.th", "com.ua", "gov.ua", "com.pl", "gov.pl", "co.at", "or.at", "gv.at",
        // Shared hosting: every name below these is its own site.
        "github.io", "gitlab.io", "blogspot.com", "wordpress.com", "herokuapp.com", "appspot.com", "netlify.app", "vercel.app",
        "pages.dev", "workers.dev", "web.app", "firebaseapp.com", "azurewebsites.net", "cloudfront.net", "s3.amazonaws.com",
        "glitch.me", "neocities.org", "tumblr.com", "substack.com", "fly.dev", "onrender.com", "repl.co", "ngrok.io", "ngrok-free.app",
    )

    private fun isIp(host: String) = host.startsWith("[") || (host.isNotEmpty() && host.all { it.isDigit() || it == '.' || it == ':' })

    fun registrable(host: String): String {
        val h = host.lowercase().trimEnd('.')
        if (isIp(h)) return h
        val p = h.split('.')
        if (p.size <= 2) return h
        val last2 = p.takeLast(2).joinToString(".")
        // A country second level not on the list (example.com.xx) still counts as one.
        val twoLevel = last2 in suffixes || (p[p.size - 2] in setOf("co", "com", "net", "org", "gov", "edu", "ac") && p.last().length == 2)
        return p.takeLast(if (twoLevel) 3 else 2).joinToString(".")
    }
}
