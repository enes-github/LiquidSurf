package com.example.liquidsurf.web

/**
 * The channel name of the video a YouTube page plays, for the media notification's second line. YouTube's mobile
 * site sets no media info in WebView, but its page carries the video's details as microdata (#watch7-content:
 * identifier, author name). They are trusted only when they are about the video now playing (the site changes
 * video without reloading), otherwise null and the notification says "YouTube".
 */
object YouTubeChannel {
    /** Part of the page script: the microdata block (at most 8000 characters) on YouTube, else nothing. */
    const val JS = "(/(^|\\.)youtube\\.com$/.test(location.hostname)?((document.getElementById('watch7-content')||{}).outerHTML||'').slice(0,8000):'')"

    /** The video id in a YouTube watch address (?v=…), or "". */
    const val VIDEO_JS = "(new URLSearchParams(location.search).get('v')||'')"

    fun isYouTube(host: String): Boolean = host == "youtube.com" || host.endsWith(".youtube.com")

    /** The channel from the microdata [html] when it describes [videoId]; null otherwise. */
    fun read(html: String, videoId: String): String? {
        if (html.isBlank() || videoId.isBlank()) return null
        val id = Regex("<meta\\s+itemprop=\"identifier\"\\s+content=\"([^\"]*)\"").find(html)?.groupValues?.get(1) ?: return null
        if (id != videoId) return null
        val author = Regex("itemprop=\"author\"[^>]*>(.*?)</span>", RegexOption.DOT_MATCHES_ALL).find(html)?.groupValues?.get(1) ?: return null
        val name = Regex("<link\\s+itemprop=\"name\"\\s+content=\"([^\"]*)\"").find(author)?.groupValues?.get(1) ?: return null
        return unescape(name).trim().take(120).ifBlank { null }
    }

    private fun unescape(s: String): String = s.replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<")
        .replace("&gt;", ">").replace("&amp;", "&")
}
