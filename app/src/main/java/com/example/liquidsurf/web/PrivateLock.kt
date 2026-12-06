package com.example.liquidsurf.web

import android.webkit.CookieManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether private tabs have been unlocked since the app was last in the background. */
object PrivateLock {
    var unlocked by mutableStateOf(false)
}

object CookieUtil {
    /** Expire every cookie we can see for [host] (and its www. variant). */
    fun clearFor(host: String) {
        runCatching {
            val cm = CookieManager.getInstance()
            for (h in listOf(host, "www.$host", host.removePrefix("www."))) {
                for (scheme in listOf("https", "http")) {
                    val url = "$scheme://$h"
                    cm.getCookie(url)?.split(';')?.forEach { c ->
                        val name = c.substringBefore('=').trim()
                        if (name.isNotEmpty()) {
                            cm.setCookie(url, "$name=; Max-Age=0; Path=/")
                            cm.setCookie(url, "$name=; Max-Age=0; Path=/; Domain=.${h.removePrefix("www.")}")
                        }
                    }
                }
            }
            cm.flush()
        }
    }

    /** Called when the app is closing: wipe cookies for every site marked "Clear cookies on exit". */
    fun clearMarkedSites() {
        SitePrefs.savedHosts().filter { SitePrefs.get(it, SitePrefs.COOKIES) == SitePrefs.ON }.forEach(::clearFor)
    }
}
