package com.example.liquidsurf.web

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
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

    override fun onCreate() { super.onCreate(); instance = this }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> act("pause")
            ACTION_PLAY -> act("play")
            ACTION_PREV -> act(if (info?.hasPrev == true) "previoustrack" else "seekbackward")
            ACTION_NEXT -> act(if (info?.hasNext == true) "nexttrack" else "seekforward")
        }
        // Always go to the foreground first: Android closes the app if a started service never does.
        runCatching {
            startForeground(NOTE_ID, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            running = true
        }.onFailure { stopSelf() }
        if (!wanted) stopSelf()
        return START_NOT_STICKY
    }

    private fun act(action: String, seek: Float = 0f) {
        when (action) {
            "pause" -> playing = false
            "play" -> playing = true
        }
        WebHostBridge.mediaAction?.invoke(action, seek) ?: when (action) {
            "pause" -> WebHostBridge.pauseMedia?.invoke()
            "play" -> WebHostBridge.resumeMedia?.invoke()
            else -> {}
        }
        refresh()
    }

    /** The session (lock screen, Bluetooth, picture-in-picture) and the notification, from [info]. */
    private fun build(): Notification {
        val i = info
        val s = session ?: MediaSession(this, "LiquidSurf").also { ms ->
            ms.setCallback(object : MediaSession.Callback() {
                override fun onPlay() = act("play")
                override fun onPause() = act("pause")
                override fun onSkipToPrevious() = act(if (info?.hasPrev == true) "previoustrack" else "seekbackward")
                override fun onSkipToNext() = act(if (info?.hasNext == true) "nexttrack" else "seekforward")
                override fun onRewind() = act("seekbackward")
                override fun onFastForward() = act("seekforward")
                override fun onSeekTo(pos: Long) = act("seekto", pos / 1000f)
            })
            ms.isActive = true
            session = ms
        }
        val title = if (i?.private == true) getString(R.string.media_private) else i?.title?.takeIf { it.isNotBlank() } ?: Companion.title ?: getString(R.string.media_playing)
        val artist = i?.artist.orEmpty()
        val art = if (i == null || i.private) null else artBitmap
        s.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, i?.album.orEmpty())
            .putLong(MediaMetadata.METADATA_KEY_DURATION, ((i?.duration ?: 0f) * 1000).toLong().takeIf { it > 0 } ?: -1L)
            .apply { if (art != null) putBitmap(MediaMetadata.METADATA_KEY_ART, art) }
            .build())
        s.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_REWIND or
                    PlaybackState.ACTION_FAST_FORWARD or (if ((i?.duration ?: 0f) > 0f) PlaybackState.ACTION_SEEK_TO else 0L))
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    i?.let { (it.position * 1000).toLong() } ?: PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (playing) 1f else 0f)
                .build(),
        )
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.media_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        fun pi(code: Int, action: String) = PendingIntent.getService(
            this, code, Intent(this, MediaKeepAliveService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun button(icon: Int, label: String, intent: PendingIntent) =
            Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, icon), label, intent).build()
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(artist.ifBlank { getString(R.string.media_tap) })
            .setContentIntent(open)
            .setOngoing(playing)
            .setVisibility(if (i?.private == true) Notification.VISIBILITY_PRIVATE else Notification.VISIBILITY_PUBLIC)
            .apply { if (art != null) setLargeIcon(art) }
            .setStyle(Notification.MediaStyle().setMediaSession(s.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .addAction(button(if (i?.hasPrev == true) android.R.drawable.ic_media_previous else android.R.drawable.ic_media_rew, getString(R.string.pip_back), pi(2, ACTION_PREV)))
            .addAction(button(if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                getString(if (playing) R.string.media_pause else R.string.media_play), pi(1, if (playing) ACTION_PAUSE else ACTION_PLAY)))
            .addAction(button(if (i?.hasNext == true) android.R.drawable.ic_media_next else android.R.drawable.ic_media_ff, getString(R.string.pip_forward), pi(3, ACTION_NEXT)))
            .build()
    }

    /** Shows [info] again (a new track, a pause, the position). */
    fun refresh() {
        if (!running) return
        runCatching { (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTE_ID, build()) }
    }

    override fun onDestroy() {
        running = false
        instance = null
        runCatching { session?.isActive = false; session?.release() }
        session = null
        super.onDestroy()
    }

    companion object {
        private var wanted = false
        private var running = false
        @Volatile private var playing = true
        @Volatile private var title: String? = null
        @Volatile private var info: MediaInfo? = null
        @Volatile private var artUrl = ""
        @Volatile private var artBitmap: android.graphics.Bitmap? = null
        @Volatile private var instance: MediaKeepAliveService? = null

        fun start(context: Context, pageTitle: String? = null) {
            wanted = true; playing = info?.playing ?: true; title = pageTitle?.takeIf { it.isNotBlank() }
            runCatching { context.startForegroundService(Intent(context, MediaKeepAliveService::class.java)) }
        }

        /** What is playing now (from the page); the notification follows when it is showing. */
        fun update(next: MediaInfo?) {
            val old = info
            info = next
            if (next != null) playing = next.playing
            val url = next?.takeIf { !it.private }?.artwork.orEmpty()
            if (url != artUrl) {
                artUrl = url; artBitmap = null
                if (url.isNotEmpty()) Thread { loadArt(url)?.let { b -> if (artUrl == url) { artBitmap = b; main { instance?.refresh() } } } }.start()
            }
            if (old != next) main { instance?.refresh() }
        }

        private fun main(f: () -> Unit) = android.os.Handler(android.os.Looper.getMainLooper()).post(f)

        /** The picture, without cookies, at most 4 MB, scaled to at most 512 px. */
        private fun loadArt(url: String): android.graphics.Bitmap? = runCatching {
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 15_000; c.instanceFollowRedirects = true
            // Some image hosts refuse the plain Java client.
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 (KHTML, like Gecko) Mobile LiquidSurf")
            val bytes = try { if (c.responseCode == 200) c.inputStream.use { it.readNBytes(4_000_000) } else null } finally { c.disconnect() }
            bytes?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }?.let { b ->
                val k = 512f / maxOf(b.width, b.height)
                if (k < 1f) android.graphics.Bitmap.createScaledBitmap(b, (b.width * k).toInt().coerceAtLeast(1), (b.height * k).toInt().coerceAtLeast(1), true) else b
            }
        }.getOrNull()

        /** Stopping one that hasn't reached the foreground yet would crash; it stops itself instead. */
        fun stop(context: Context) {
            wanted = false
            if (running) runCatching { context.stopService(Intent(context, MediaKeepAliveService::class.java)) }
        }

        const val ACTION_PAUSE = "com.example.liquidsurf.PAUSE_MEDIA"
        const val ACTION_PLAY = "com.example.liquidsurf.PLAY_MEDIA"
        const val ACTION_PREV = "com.example.liquidsurf.PREV_MEDIA"
        const val ACTION_NEXT = "com.example.liquidsurf.NEXT_MEDIA"
        private const val CHANNEL = "media"
        private const val NOTE_ID = 7
    }
}
