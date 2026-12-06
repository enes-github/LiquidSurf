package com.example.liquidsurf.data

import android.content.Context
import java.io.File

/** Keeps the last crash on the device (never sent anywhere) so it can be attached to a bug report if the user chooses. */
object CrashLog {
    private fun file(context: Context) = File(context.filesDir, "last-crash.txt")

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val text = buildString {
                    append("Time: ").append(java.util.Date()).append('\n')
                    append("Thread: ").append(thread.name).append('\n')
                    append(android.util.Log.getStackTraceString(error))
                }
                file(app).writeText(text.take(20_000))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun last(context: Context): String? = file(context).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
    fun clear(context: Context) { file(context).delete() }
}
