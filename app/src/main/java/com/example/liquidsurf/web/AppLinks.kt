package com.example.liquidsurf.web

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf

/**
 * Web addresses that belong to an installed app (a YouTube link and the YouTube app). Android is asked which app
 * opens the address; the person is asked whether to use it, and can have the answer remembered for that app. The
 * answers stay on this phone (another one has other apps).
 */
object AppLinks {
    data class Target(val pkg: String, val label: String)

    enum class Step { BROWSER, ASK, APP }

    /** Remembered answers: package to "open in the app" (true) or "stay here" (false). */
    val choices = mutableStateMapOf<String, Boolean>()
    private var loaded = false

    /** Replaced in tests. */
    internal var finder: (Context, String) -> Target? = ::query
    internal var starter: (Context, String, String) -> Boolean = ::start

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("app_links", Context.MODE_PRIVATE)

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        prefs(context).all.forEach { (k, v) -> if (v is Boolean) choices[k] = v }
    }

    fun remember(context: Context, pkg: String, open: Boolean) {
        load(context); choices[pkg] = open
        prefs(context).edit().putBoolean(pkg, open).apply()
    }

    fun forget(context: Context, pkg: String) {
        load(context); choices.remove(pkg)
        prefs(context).edit().remove(pkg).apply()
    }

    fun forgetAll(context: Context) { choices.clear(); prefs(context).edit().clear().apply() }

    /** The app that opens [url], other than a browser or LiquidSurf itself; null when there is none. */
    fun find(context: Context, url: String): Target? =
        if (!isWebUrl(url)) null else runCatching { finder(context, url) }.getOrNull()

    fun open(context: Context, url: String, pkg: String): Boolean = runCatching { starter(context, url, pkg) }.getOrDefault(false)

    fun label(context: Context, pkg: String): String = runCatching {
        context.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() }
    }.getOrDefault(pkg)

    /**
     * What to do with a tapped address that [target] opens. [current] is the app that opens the page being left:
     * moving about inside a site you chose to see here never asks. A redirect is only followed into an app when it
     * leads to another site (a search result does; a sign-in coming back doesn't). In private tabs a remembered
     * "open" still asks, as the app would see the address.
     */
    fun decide(target: Target?, current: Target?, choice: Boolean?, redirect: Boolean, sameSite: Boolean, private: Boolean): Step = when {
        target == null || target.pkg == current?.pkg -> Step.BROWSER
        redirect && sameSite -> Step.BROWSER
        choice == false -> Step.BROWSER
        choice == true && !private -> Step.APP
        else -> Step.ASK
    }

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)

    private fun query(context: Context, url: String): Target? {
        val pm = context.packageManager
        val found = pm.queryIntentActivities(view(url), PackageManager.MATCH_DEFAULT_ONLY or PackageManager.GET_RESOLVED_FILTER)
        val app = found.firstOrNull { r ->
            val f = r.filter
            // Only apps that name this site: a browser's filter takes every address.
            r.activityInfo.packageName != context.packageName && f != null && f.countDataAuthorities() > 0 &&
                (0 until f.countDataAuthorities()).any { f.getDataAuthority(it).let { a -> a.host.isNotBlank() && a.host != "*" && a.match(Uri.parse(url)) >= 0 } }
        } ?: return null
        return Target(app.activityInfo.packageName, app.activityInfo.applicationInfo.loadLabel(pm).toString())
    }

    private fun start(context: Context, url: String, pkg: String): Boolean {
        context.startActivity(view(url).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }
}

/** "Open in YouTube?": the [app] for the [url] just tapped, and what each answer does. */
class AppOffer(
    val app: AppLinks.Target, val url: String, val canRemember: Boolean,
    private val onAnswer: (open: Boolean?) -> Unit,
) {
    private var done = false
    /** true: the app; false: stay here; null: neither (closed). Only the first answer counts. */
    fun answer(open: Boolean?) { if (!done) { done = true; onAnswer(open) } }
}
