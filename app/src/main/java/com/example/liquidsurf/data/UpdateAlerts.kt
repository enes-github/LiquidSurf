package com.example.liquidsurf.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.liquidsurf.ui.Languages
import java.util.concurrent.TimeUnit

/**
 * Tells you when a new LiquidSurf is out, without opening the app: every few hours a background job looks at
 * GitHub's releases and, for a version it has not told you about, shows a notification in your language. Tapping
 * it opens the app, which then shows the update with its notes. Follows "Check for Updates Automatically".
 */
object UpdateAlerts {
    private const val WORK = "update-alerts"
    private const val CHANNEL = "updates"
    private const val NOTIFICATION_ID = 7001

    fun init(context: Context) {
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(4, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(30, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** One look; returns true when a notification was raised. */
    suspend fun check(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("autoUpdateCheck", true)) return false
        val found = UpdateManager.fetchLatest(context) as? UpdateState.Available ?: return false
        if (found.version == prefs.getString("skippedUpdate", "")) return false
        if (prefs.getString("update_notified", "") == found.version) return false
        if (!show(context, found, Languages.effective(prefs.getInt("appLanguage", 0)))) return false
        prefs.edit().putString("update_notified", found.version).apply()
        return true
    }

    private fun show(context: Context, found: UpdateState.Available, lang: String): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, when (lang) { "tr" -> "Uygulama güncellemeleri"; "de" -> "App-Updates"; "es" -> "Actualizaciones"; else -> "App updates" }, NotificationManager.IMPORTANCE_DEFAULT))
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP) ?: return false
        val pi = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notes = ReleaseNotes.forLanguage(found.notes, lang).take(400)
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(com.example.liquidsurf.R.drawable.ic_launcher_monochrome)
            .setContentTitle(when (lang) { "tr" -> "Güncelleme var"; "de" -> "Update verfügbar"; "es" -> "Actualización disponible"; else -> "Update available" })
            .setContentText(when (lang) {
                "tr" -> "LiquidSurf ${found.version} yüklemeye hazır"
                "de" -> "LiquidSurf ${found.version} ist bereit zur Installation"
                "es" -> "LiquidSurf ${found.version} está lista para instalar"
                else -> "LiquidSurf ${found.version} is ready to install"
            })
            .setContentIntent(pi)
            .setAutoCancel(true)
        if (notes.isNotBlank()) builder.setStyle(NotificationCompat.BigTextStyle().bigText(notes))
        return runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build()) }.isSuccess
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { UpdateAlerts.check(applicationContext) }
        return Result.success()
    }
}
