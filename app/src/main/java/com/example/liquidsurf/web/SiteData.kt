package com.example.liquidsurf.web

/**
 * "Clear Data for <site>": what one site keeps on the phone (cookies, so you are signed out of it; local storage,
 * IndexedDB, service workers, its caches), for the site's own hosts only, never anybody else's.
 */
object SiteData {
    /** The hosts of the site: itself, with and without www., and its mobile hosts (m., en.m., mobile.). */
    fun hosts(host: String): List<String> {
        val h = host.lowercase().trim().trimEnd('.')
        if (h.isBlank()) return emptyList()
        // A family name that is only a public ending ("m.com" -> "com", "www.co.uk" -> "co.uk") would reach other
        // people's sites (mobile.com, m.co.uk): then only the host itself.
        if (!h.contains('.') || isPublicEnding(DesktopMode.hostFamily(h))) return listOf(h)
        return DesktopMode.familyHosts(h).filter { it.isNotBlank() && it.contains('.') }
    }

    private val secondLevels = setOf("co", "com", "net", "org", "gov", "edu", "ac", "or", "ne", "go")

    /** "com", "uk", "co.uk", "com.tr": an ending shared by many sites, not a site. */
    internal fun isPublicEnding(name: String): Boolean {
        val labels = name.split('.').filter { it.isNotEmpty() }
        return labels.size < 2 || (labels.size == 2 && labels[0] in secondLevels && labels[1].length == 2)
    }

    /** The web origins whose storage is deleted: every host of the site, over https and http. */
    fun origins(host: String): List<String> = hosts(host).flatMap { listOf("https://$it", "http://$it") }

    /** Adds up what the site's origins store (local storage, IndexedDB, caches), then [done] with the total. */
    fun usage(host: String, done: (Long) -> Unit) {
        val list = origins(host)
        if (list.isEmpty()) { done(0L); return }
        var left = list.size; var total = 0L
        runCatching {
            val storage = android.webkit.WebStorage.getInstance()
            list.forEach { o -> storage.getUsageForOrigin(o) { total += it ?: 0L; if (--left == 0) done(total) } }
        }.onFailure { done(0L) }
    }

    /** Clears it all, then [done] on the main thread. */
    fun clear(host: String, done: () -> Unit = {}) {
        val hs = hosts(host)
        runCatching { hs.forEach { CookieUtil.clearFor(it) } }
        runCatching {
            val storage = android.webkit.WebStorage.getInstance()
            origins(host).forEach { storage.deleteOrigin(it) }
        }
        android.os.Handler(android.os.Looper.getMainLooper()).post(done)
    }
}
