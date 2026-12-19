package com.example.liquidsurf.ui

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.FrameMetrics
import android.view.Window

/**
 * Frame timings for debug builds only (adb logcat -s LSFrames): every 240 frames, the 50th/90th/99th percentile
 * frame time and how many frames missed the refresh budget. Uses the platform's FrameMetrics on a background
 * thread; nothing in a release build (not debuggable) registers anything.
 */
object FrameStats {
    private const val TAG = "LSFrames"
    private const val WINDOW = 240

    fun install(activity: Activity) {
        if (activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        watchStalls()
        runCatching {
            val thread = HandlerThread("frame-stats").apply { start() }
            val samples = LongArray(WINDOW)
            var n = 0
            val budgetNs = (1_000_000_000.0 / (activity.display?.refreshRate ?: 60f).coerceAtLeast(30f)).toLong()
            activity.window.addOnFrameMetricsAvailableListener(Window.OnFrameMetricsAvailableListener { _, m, _ ->
                samples[n++] = m.getMetric(FrameMetrics.TOTAL_DURATION)
                if (n == WINDOW) {
                    n = 0
                    Log.i(TAG, summary(samples, budgetNs))
                }
            }, Handler(thread.looper))
        }
    }

    /** Debug builds: whatever holds the main thread longer than two frames (adb logcat -s LSStall). */
    private fun watchStalls() {
        var began = 0L
        android.os.Looper.getMainLooper().setMessageLogging { line ->
            if (line.startsWith(">")) began = System.nanoTime()
            else ((System.nanoTime() - began) / 1_000_000).let { if (it >= 32) Log.i("LSStall", "$it ms ${line.take(160)}") }
        }
    }

    /** "p50 6.1 ms · p90 9.8 ms · p99 27.0 ms · slow 4/240 (budget 8.3 ms)" for frame times in nanoseconds. */
    internal fun summary(frameNs: LongArray, budgetNs: Long): String {
        if (frameNs.isEmpty()) return "no frames"
        val s = frameNs.sortedArray()
        fun p(q: Double) = s[((s.size - 1) * q).toInt()] / 1e6
        val slow = s.count { it > budgetNs }
        return "p50 %.1f ms · p90 %.1f ms · p99 %.1f ms · slow %d/%d (budget %.1f ms)".format(java.util.Locale.ROOT, p(0.5), p(0.9), p(0.99), slow, s.size, budgetNs / 1e6)
    }
}
