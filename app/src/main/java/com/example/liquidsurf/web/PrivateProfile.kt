package com.example.liquidsurf.web

import android.webkit.CookieManager
import android.webkit.WebView
import androidx.webkit.CookieManagerCompat
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Private tabs live in a WebView profile of their own: their cookies, storage and cache are never
 * seen by normal tabs. Each private session gets a new profile, and it is emptied when the last
 * private tab goes. Needs a reasonably current Android System WebView; without one they share, as before.
 */
object PrivateProfile {
    private const val PREFIX = "private-"
    private var name: String? = null

    /** Asks the engine whether it has a feature; tests put their own answer here (there is no engine in them). */
    internal var hasFeature: (String) -> Boolean = { WebViewFeature.isFeatureSupported(it) }

    val supported: Boolean get() = runCatching { hasFeature(WebViewFeature.MULTI_PROFILE) }.getOrDefault(false)

    /** Must be the first thing done to a new private WebView. */
    fun attach(webView: WebView) {
        if (!supported) return
        runCatching {
            val session = name ?: (PREFIX + System.currentTimeMillis()).also { name = it }
            ProfileStore.getInstance().getOrCreateProfile(session)
            WebViewCompat.setProfile(webView, session)
        }
    }

    /** The web engine profile of the extra browsing profile in use; null in the main one. */
    var user: String? = null

    /** Normal tabs of an extra profile have their own sign-ins too. First thing done to the WebView. */
    fun attachUser(webView: WebView) {
        val name = user?.takeIf { supported } ?: return
        runCatching {
            ProfileStore.getInstance().getOrCreateProfile(name)
            WebViewCompat.setProfile(webView, name)
        }
    }

    /** The cookie jar of a normal or private tab. */
    fun jar(private: Boolean): CookieManager {
        if (private) return cookies()
        val own = user?.takeIf { supported }?.let { n -> runCatching { ProfileStore.getInstance().getOrCreateProfile(n).cookieManager }.getOrNull() }
        return own ?: CookieManager.getInstance()
    }

    /** Cookies can be removed site by site (needs a current Android System WebView). */
    val siteCookies: Boolean get() = runCatching { hasFeature(WebViewFeature.GET_COOKIE_INFO) }.getOrDefault(false)

    /** Removes the cookies of these sites from the current normal profile, and nothing else. */
    fun clearSites(hosts: Collection<String>) {
        val jar = jar(false)
        for (host in hosts) {
            val url = "https://$host/"
            val info = runCatching { CookieManagerCompat.getCookieInfo(jar, url) }.getOrDefault(emptyList())
            com.example.liquidsurf.data.SiteCookies.expiries(info).forEach { jar.setCookie(url, it) }
        }
        jar.flush()
    }

    /** Everything the current normal profile stored in the engine. */
    fun clearUserData() {
        jar(false).apply { removeAllCookies(null); flush() }
        val own = user?.takeIf { supported }?.let { n -> runCatching { ProfileStore.getInstance().getOrCreateProfile(n) }.getOrNull() }
        (own?.webStorage ?: android.webkit.WebStorage.getInstance()).deleteAllData()
    }

    fun deleteUserProfiles(ids: Collection<String>) {
        if (!supported) return
        ids.forEach { id -> runCatching { ProfileStore.getInstance().deleteProfile("user-$id") } }
    }

    /** The cookie jar private tabs use. */
    fun cookies(): CookieManager {
        val own = name?.takeIf { supported }?.let { n -> runCatching { ProfileStore.getInstance().getProfile(n)?.cookieManager }.getOrNull() }
        return own ?: CookieManager.getInstance()
    }

    /** The last private tab is gone: forget everything it did. */
    fun end() {
        val session = name ?: return
        name = null
        runCatching {
            val profile = ProfileStore.getInstance().getProfile(session) ?: return
            profile.cookieManager.removeAllCookies(null)
            profile.webStorage.deleteAllData()
            profile.geolocationPermissions.clearAll()
        }
    }

    /** Profiles left from earlier runs. Only works before they are used, so call it at startup. */
    fun deleteLeftovers() {
        if (!supported) return
        runCatching {
            val store = ProfileStore.getInstance()
            store.allProfileNames.filter { it.startsWith(PREFIX) && it != name }.forEach { runCatching { store.deleteProfile(it) } }
        }
    }
}
