package com.example.liquidsurf.web

/**
 * Where user scripts and extension content scripts run: Chrome match patterns (@match, matches), Greasemonkey globs
 * and /regular expressions/ (@include, @exclude). Each pattern becomes one regular expression, used here and handed
 * as text to the page's loader, so the phone and the page decide the same way.
 */
object ExtPatterns {
    /** Only ordinary web pages: never LiquidSurf's own pages, files, data or script addresses. */
    fun injectable(url: String): Boolean {
        val u = url.trim().lowercase()
        return (u.startsWith("http://") || u.startsWith("https://")) && u.length <= 8192
    }

    /**
     * A Chrome match pattern (all_urls, any scheme, a host with or without its subdomains, a path with stars) as a regular expression
     * over the whole address; null for one that isn't valid (it then matches nothing).
     */
    fun matchRegex(pattern: String): String? {
        val p = pattern.trim()
        if (p == "<all_urls>") return "^https?://[^/]+(/.*)?$"
        val m = Regex("^(\\*|https?|file|ftp)://([^/]*)(/.*)$").matchEntire(p) ?: return null
        val (scheme, host, path) = m.destructured
        val s = when (scheme) { "*" -> "https?"; "http", "https" -> scheme; else -> return null }
        val h = when {
            host == "*" -> "[^/:]+"
            host.startsWith("*.") -> {
                val rest = host.drop(2)
                if (rest.isEmpty() || rest.contains('*')) return null
                "(?:[^/:]+\\.)?" + esc(rest)
            }
            host.isEmpty() || host.contains('*') -> return null
            else -> esc(host.substringBefore(':'))
        }
        val port = if (host.contains(':')) "" else "(?::\\d+)?"
        return "^$s://$h$port" + globBody(path) + "$"
    }

    /**
     * A Greasemonkey @include / @exclude: "/regex/" (flags i allowed) as it is, else a glob where * is anything and
     * the rest literal ("*" alone: every page). Null when the regex doesn't compile.
     */
    fun includeRegex(pattern: String): String? {
        val p = pattern.trim()
        if (p.isEmpty()) return null
        if (p.length > 2 && p.startsWith("/") && (p.endsWith("/") || p.endsWith("/i"))) {
            val body = p.substring(1, p.lastIndexOf('/'))
            val ci = p.endsWith("/i")
            return runCatching { Regex(body); (if (ci) "(?i)" else "") + body }.getOrNull()
        }
        if (p == "*") return "^.*$"
        // ".tld" (Tampermonkey): any top-level domain.
        return "^" + globBody(p).replace("\\.tld", "\\.[a-z.]{2,12}") + "$"
    }

    private fun globBody(glob: String): String = glob.split('*').joinToString(".*") { esc(it) }

    /** Every character that means something in a regular expression, escaped (the same in Kotlin and JavaScript). */
    private fun esc(text: String): String = text.map { ch -> if ("\\^$.|?*+()[]{}/".contains(ch)) "\\$ch" else ch.toString() }.joinToString("")

    private val cache = java.util.concurrent.ConcurrentHashMap<String, Regex>()
    private fun rx(r: String): Regex? = runCatching {
        cache.getOrPut(r) {
            if (r.startsWith("(?i)")) Regex(r.removePrefix("(?i)"), RegexOption.IGNORE_CASE) else Regex(r)
        }
    }.getOrNull()

    fun test(regex: String?, url: String): Boolean = regex != null && rx(regex)?.containsMatchIn(url) == true

    /** The rules for one script: runs where a match or include fits and no exclude does. */
    data class Rules(val matches: List<String>, val includes: List<String>, val excludes: List<String>, val excludeMatches: List<String>) {
        val runRegexes: List<String> get() = matches.mapNotNull { matchRegex(it) } + includes.mapNotNull { includeRegex(it) }
        val skipRegexes: List<String> get() = excludes.mapNotNull { includeRegex(it) } + excludeMatches.mapNotNull { matchRegex(it) }

        fun runsOn(url: String): Boolean {
            if (!injectable(url)) return false
            // No @match and no @include at all: every page (as Greasemonkey does).
            val run = if (matches.isEmpty() && includes.isEmpty()) true else runRegexes.any { test(it, url) }
            return run && skipRegexes.none { test(it, url) }
        }
    }

    /**
     * Whether GM_xmlhttpRequest may reach [host] for a script that declared [connect], running on [pageHost]: the hosts
     * it listed and their subdomains, "self" (the page's own site), "localhost" only when listed, "*" for any.
     */
    fun connectAllowed(connect: List<String>, host: String, pageHost: String?): Boolean {
        val h = host.lowercase().trimEnd('.')
        if (h.isEmpty()) return false
        for (raw in connect) {
            val c = raw.trim().lowercase().trimEnd('.')
            when {
                c == "*" -> return true
                c == "self" -> if (pageHost != null && (h == pageHost.lowercase() || h.endsWith("." + pageHost.lowercase()))) return true
                c.isEmpty() -> {}
                h == c || h.endsWith(".$c") -> return true
            }
        }
        return false
    }
}
