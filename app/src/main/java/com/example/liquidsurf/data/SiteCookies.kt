package com.example.liquidsurf.data

/**
 * Clearing cookies "from the last hour". Android's web engine can only delete every cookie or one cookie at
 * a time, and cookies carry no creation time, so a time range means: the cookies of the sites you visited in it.
 */
object SiteCookies {
    /** The sites in the history since [since], plus [extra] (the pages open right now). */
    fun hostsSince(history: List<HistoryEntry>, since: Long, extra: Collection<String> = emptyList()): Set<String> {
        val out = LinkedHashSet<String>()
        for (e in history) if (since <= 0L || e.time >= since) hostOf(e.url)?.let(out::add)
        for (u in extra) hostOf(u)?.let(out::add)
        return out
    }

    /** Read as the engine reads it (names with "_", Unicode names as punycode, loose characters in the path). */
    fun hostOf(url: String): String? = if (com.example.liquidsurf.web.isWebUrl(url)) com.example.liquidsurf.web.hostOfUrl(url) else null

    /**
     * For each cookie the engine describes ("name=value; Domain=.x.com; Path=/; Secure; ..."), the line that
     * deletes exactly that cookie: same name, domain and path, expired.
     */
    fun expiries(info: List<String>): List<String> = info.mapNotNull { line ->
        val parts = line.split(';').map { it.trim() }
        val name = parts.firstOrNull()?.substringBefore('=')?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        fun attr(key: String) = parts.drop(1).firstOrNull { it.startsWith("$key=", ignoreCase = true) }?.substringAfter('=')
        val domain = attr("Domain")
        val path = attr("Path") ?: "/"
        val secure = parts.drop(1).any { it.equals("Secure", ignoreCase = true) }
        buildString {
            append(name).append("=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=").append(path)
            // "domain=host" without a leading dot is the engine's way of saying "this host only": no Domain attribute then.
            if (domain != null && domain.startsWith(".")) append("; Domain=").append(domain)
            val partitioned = parts.drop(1).any { it.equals("Partitioned", ignoreCase = true) }
            if (secure || partitioned || name.startsWith("__Secure-") || name.startsWith("__Host-")) append("; Secure")
            // A partitioned cookie is only matched (and so only deleted) by a partitioned line.
            if (partitioned) append("; Partitioned")
        }
    }
}
