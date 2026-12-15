package com.example.liquidsurf.web

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import com.example.liquidsurf.MainActivity
import com.example.liquidsurf.R

/**
 * Keeps the app alive while audio or video plays and you've left the app (home, another app, the screen off), so
 * a podcast or a song doesn't die with the screen. A media notification with Play / Pause, and a media session, so
 * the lock screen and headphones can pause and resume it.
 */
class MediaKeepAliveService : Service() {
    private var session: MediaSession? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> { WebHostBridge.pauseMedia?.invoke(); playing = false }
            ACTION_PLAY -> { WebHostBridge.resumeMedia?.invoke(); playing = true }
        }
        val s = session ?: MediaSession(this, "LiquidSurf").also { ms ->
            ms.setCallback(object : MediaSession.Callback() {
                override fun onPlay() { startService(Intent(this@MediaKeepAliveService, MediaKeepAliveService::class.java).setAction(ACTION_PLAY)) }
                override fun onPause() { startService(Intent(this@MediaKeepAliveService, MediaKeepAliveService::class.java).setAction(ACTION_PAUSE)) }
            })
            ms.isActive = true
            session = ms
        }
        s.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build(),
        )
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.media_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val toggle = PendingIntent.getService(
            this, 1, Intent(this, MediaKeepAliveService::class.java).setAction(if (playing) ACTION_PAUSE else ACTION_PLAY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_shortcut_private)
            .setContentTitle(title ?: getString(R.string.media_playing))
            .setContentText(getString(R.string.media_tap))
            .setContentIntent(open)
            .setOngoing(playing)
            .setStyle(Notification.MediaStyle().setMediaSession(s.sessionToken).setShowActionsInCompactView(0))
            .addAction(Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this, if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play),
                getString(if (playing) R.string.media_pause else R.string.media_play), toggle,
            ).build())
            .build()
        // Always go to the foreground first: Android closes the app if a started service never does.
        runCatching {
            startForeground(NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            running = true
        }.onFailure { stopSelf() }
        if (!wanted) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        runCatching { session?.isActive = false; session?.release() }
        session = null
        super.onDestroy()
    }

    companion object {
        private var wanted = false
        private var running = false
        @Volatile private var playing = true
        @Volatile private var title: String? = null

        fun start(context: Context, pageTitle: String? = null) {
            wanted = true; playing = true; title = pageTitle?.takeIf { it.isNotBlank() }
            runCatching { context.startForegroundService(Intent(context, MediaKeepAliveService::class.java)) }
        }

        /** Stopping one that hasn't reached the foreground yet would crash; it stops itself instead. */
        fun stop(context: Context) {
            wanted = false
            if (running) runCatching { context.stopService(Intent(context, MediaKeepAliveService::class.java)) }
        }

        const val ACTION_PAUSE = "com.example.liquidsurf.PAUSE_MEDIA"
        const val ACTION_PLAY = "com.example.liquidsurf.PLAY_MEDIA"
        private const val CHANNEL = "media"
        private const val NOTE_ID = 7
    }
}
