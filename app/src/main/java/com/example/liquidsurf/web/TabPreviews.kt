package com.example.liquidsurf.web

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.io.File
import java.security.MessageDigest

/**
 * The last look of each open page, kept on the device so restored tabs aren't blank after the app was
 * closed. Private tabs are never saved.
 */
object TabPreviews {
    /** The Start Page's latest look; every Start Page tab shows it. */
    var startShot by androidx.compose.runtime.mutableStateOf<Bitmap?>(null)
    const val START_KEY = "liquidsurf:start"

    private fun dir(context: Context) = File(context.filesDir, "tab-previews")

    private fun file(context: Context, url: String): File {
        val hash = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir(context), "$hash.jpg")
    }

    fun load(context: Context, url: String): Bitmap? = runCatching {
        file(context, url).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
    }.getOrNull()

    /** Writes the given previews and removes those of pages that are no longer open. */
    @Synchronized
    fun save(context: Context, open: List<Pair<String, Bitmap?>>) {
        runCatching {
            dir(context).mkdirs()
            val keep = HashSet<String>()
            open.forEach { (url, shot) ->
                val f = file(context, url)
                keep.add(f.name)
                if (shot != null && !shot.isRecycled) f.outputStream().use { shot.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            }
            dir(context).listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
        }
    }

    fun clear(context: Context) { runCatching { dir(context).deleteRecursively() } }
}
