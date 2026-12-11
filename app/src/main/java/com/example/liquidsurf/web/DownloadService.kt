package com.example.liquidsurf.web

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.example.liquidsurf.data.DownloadStatus
import com.example.liquidsurf.data.Downloader

/** Keeps the app alive while files are downloading; its notification is one of the running downloads'. */
class DownloadService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Downloader.init(this)
        instance = this
        appear()
        sync()
        return START_NOT_STICKY
    }

    private fun sync() {
        val d = Downloader.items.firstOrNull { it.status == DownloadStatus.RUNNING }
        if (d != null) {
            runCatching { startForeground(Downloader.notificationId(d), Downloader.notification(d), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) }
        } else {
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        }
    }

    /** Android ends an app that starts this kind of service and never shows it, even if it is already done. */
    private fun appear() {
        val d = Downloader.items.firstOrNull() ?: return
        runCatching {
            startForeground(Downloader.notificationId(d), Downloader.notification(d), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        }
    }

    // Android limits how long this kind of service may run: pause cleanly instead of being killed.
    override fun onTimeout(startId: Int, fgsType: Int) { Downloader.pauseAll() }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        private var instance: DownloadService? = null
        fun refresh() { instance?.sync() }
    }
}

/** The pause / resume / cancel buttons on a download's notification. */
class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.host?.toIntOrNull() ?: return
        syncWebPrefs(com.example.liquidsurf.data.BrowserStore(context.applicationContext).settings)
        when (intent.action) {
            Downloader.ACTION_PAUSE -> Downloader.pause(context, id)
            Downloader.ACTION_RESUME -> Downloader.resume(context, id)
            Downloader.ACTION_CANCEL -> Downloader.remove(context, id)
        }
    }
}
