package com.example.liquidsurf.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Where the update checker currently is. */
sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data object UpToDate : UpdateState()
    data class Available(val version: String, val notes: String, val apkUrl: String, val size: Long) : UpdateState()
    data class Downloading(val progress: Float) : UpdateState()
    data object NeedsPermission : UpdateState()
    data object Installing : UpdateState()
    data class Error(val message: String) : UpdateState()
}

/**
 * Checks GitHub Releases for a newer version and installs it in place (a download, then Android's own
 * install prompt). Releases must be signed with the same key as the installed app.
 */
object UpdateManager {
    const val REPO = "enes-github/LiquidSurf"
    const val RELEASES_URL = "https://github.com/$REPO/releases"
    const val ISSUES_URL = "https://github.com/$REPO/issues"

    var state by mutableStateOf<UpdateState>(UpdateState.Idle)

    /** Tests only: the version to compare releases with, so the alert can be tested whatever the newest release is. */
    @androidx.annotation.VisibleForTesting @Volatile var versionForTests: String? = null

    fun currentVersion(context: Context): String = versionForTests
        ?: runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "0"

    /** True when [remote] (e.g. "v1.2.0") is a higher version than [local] ("1.1.0"). */
    fun isNewer(remote: String, local: String): Boolean {
        // "v1.6.0-beta.2": the numbers before '-' are the version; what follows marks a pre-release of it.
        fun split(v: String): Pair<String, String?> {
            val from = v.indexOfFirst { it in '0'..'9' }.takeIf { it >= 0 } ?: return "" to null
            val rest = v.substring(from)
            val cut = rest.indexOfFirst { it == '-' || it == '+' }
            return if (cut < 0) rest to null else rest.substring(0, cut) to rest.substring(cut + 1)
        }
        // Any length of number (a date tag is longer than an Int).
        fun numbers(v: String) = Regex("[0-9]+").findAll(v).map { it.value.toBigInteger() }.toList()
        fun compare(a: List<java.math.BigInteger>, b: List<java.math.BigInteger>): Int {
            for (i in 0 until maxOf(a.size, b.size)) {
                val c = a.getOrElse(i) { java.math.BigInteger.ZERO }.compareTo(b.getOrElse(i) { java.math.BigInteger.ZERO })
                if (c != 0) return c
            }
            return 0
        }
        val (coreA, preA) = split(remote); val (coreB, preB) = split(local)
        val core = compare(numbers(coreA), numbers(coreB))
        if (core != 0) return core > 0
        return when {
            preA == null -> preB != null              // the release is newer than its betas
            preB == null -> false
            else -> compare(numbers(preA), numbers(preB)) > 0
        }
    }

    suspend fun check(context: Context) {
        state = UpdateState.Checking
        state = fetchLatest(context)
    }

    /** What GitHub's newest release means for this install. Touches no screen state, so a background job can use it. */
    suspend fun fetchLatest(context: Context): UpdateState {
        return withContext(Dispatchers.IO) {
            runCatching {
                val c = (URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000; readTimeout = 15000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "LiquidSurf-updater")
                }
                if (c.responseCode == 404) return@runCatching UpdateState.Error("No release has been published yet.")
                if (c.responseCode !in 200..299) return@runCatching UpdateState.Error("GitHub answered ${c.responseCode}. Try again in a moment.")
                val o = JSONObject(c.inputStream.bufferedReader().readText())
                val tag = o.optString("tag_name")
                val assets = o.optJSONArray("assets")
                var apk = ""; var size = 0L
                if (assets != null) for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) { apk = a.optString("browser_download_url"); size = a.optLong("size"); break }
                }
                when {
                    !isNewer(tag, currentVersion(context)) -> UpdateState.UpToDate
                    apk.isBlank() -> UpdateState.Error("Version $tag has no APK attached.")
                    else -> UpdateState.Available(tag.removePrefix("v"), o.optString("body").trim(), apk, size)
                }
            }.getOrElse { UpdateState.Error("Couldn't reach GitHub: ${it.message ?: it.javaClass.simpleName}") }
        }
    }

    /** Download the APK and hand it to Android's installer. */
    suspend fun downloadAndInstall(context: Context) {
        val a = state as? UpdateState.Available ?: return
        if (!context.packageManager.canRequestPackageInstalls()) {
            state = UpdateState.NeedsPermission
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        state = UpdateState.Downloading(0f)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                val file = File(dir, "update.apk")
                val c = (URL(a.apkUrl).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000; instanceFollowRedirects = true }
                val total = c.contentLengthLong.takeIf { it > 0 } ?: a.size
                c.inputStream.use { ins ->
                    file.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024); var done = 0L; var n: Int
                        while (ins.read(buf).also { n = it } >= 0) {
                            out.write(buf, 0, n); done += n
                            if (total > 0) state = UpdateState.Downloading((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                file
            }
        }
        val file = result.getOrNull()
        if (file == null) { state = UpdateState.Error("Download failed: ${result.exceptionOrNull()?.message}"); return }
        state = UpdateState.Installing
        runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val id = installer.createSession(params)
            installer.openSession(id).use { s ->
                file.inputStream().use { ins -> s.openWrite("update", 0, file.length()).use { out -> ins.copyTo(out); s.fsync(out) } }
                val pi = PendingIntent.getBroadcast(
                    context, id, Intent(context, UpdateInstallReceiver::class.java).setPackage(context.packageName),
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                s.commit(pi.intentSender)
            }
        }.onFailure { state = UpdateState.Error("Couldn't start the install: ${it.message}") }
    }
}
