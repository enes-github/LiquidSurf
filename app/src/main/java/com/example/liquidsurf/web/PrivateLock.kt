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
        val hosts = listOf(host, "www.$host", host.removePrefix("www.")).distinct()
        // With a current engine each cookie is described (domain, path, Secure), so __Host-/__Secure- cookies and
        // the ones on a path are deleted exactly. The jar is the one of the profile in use.
        if (PrivateProfile.siteCookies && runCatching { PrivateProfile.clearSites(hosts) }.isSuccess) return
        runCatching {
            val cm = PrivateProfile.jar(false)
            for (h in hosts) {
                for (scheme in listOf("https", "http")) {
                    val url = "$scheme://$h"
                    cm.getCookie(url)?.split(';')?.forEach { c ->
                        val name = c.substringBefore('=').trim()
                        if (name.isNotEmpty()) {
                            // Prefixed cookies can only be overwritten by a Secure line (and __Host- never with a Domain).
                            val secure = if (scheme == "https" && (name.startsWith("__Secure-") || name.startsWith("__Host-"))) "; Secure" else ""
                            cm.setCookie(url, "$name=; Max-Age=0; Path=/$secure")
                            if (!name.startsWith("__Host-")) cm.setCookie(url, "$name=; Max-Age=0; Path=/; Domain=.${h.removePrefix("www.")}$secure")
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
