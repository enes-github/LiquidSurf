package com.example.liquidsurf.web

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.example.liquidsurf.MainActivity
import com.example.liquidsurf.R

/**
 * Keeps the app alive (with a "playing media" notification and a Pause button) while audio or video is
 * playing and you've left the app, so a podcast or a song doesn't die with the screen.
 */
class MediaKeepAliveService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.media_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val pause = PendingIntent.getService(
            this, 1, Intent(this, MediaKeepAliveService::class.java).setAction(ACTION_PAUSE), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_shortcut_private)
            .setContentTitle(getString(R.string.media_playing))
            .setContentText(getString(R.string.media_tap))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.media_pause), pause).build())
            .build()
        // Always go to the foreground first: Android closes the app if a started service never does.
        runCatching {
            startForeground(NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            running = true
        }.onFailure { stopSelf() }
        if (intent?.action == ACTION_PAUSE) WebHostBridge.pauseMedia?.invoke()
        if (intent?.action == ACTION_PAUSE || !wanted) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    companion object {
        private var wanted = false
        private var running = false

        fun start(context: Context) {
            wanted = true
            runCatching { context.startForegroundService(Intent(context, MediaKeepAliveService::class.java)) }
        }

        /** Stopping one that hasn't reached the foreground yet would crash; it stops itself instead. */
        fun stop(context: Context) {
            wanted = false
            if (running) runCatching { context.stopService(Intent(context, MediaKeepAliveService::class.java)) }
        }

        const val ACTION_PAUSE = "com.example.liquidsurf.PAUSE_MEDIA"
        private const val CHANNEL = "media"
        private const val NOTE_ID = 7
    }
}
