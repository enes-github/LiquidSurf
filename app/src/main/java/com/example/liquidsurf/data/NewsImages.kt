package com.example.liquidsurf.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Small in-memory cache + downloader for news pictures, decoded at card size (never full-size). */
object NewsImages {
    private val mem = LruCache<String, Bitmap>(28)
    private val failed = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun cached(url: String): Bitmap? = mem.get(url)

    suspend fun load(url: String, maxPx: Int = 720): Bitmap? = withContext(Dispatchers.IO) {
        mem.get(url)?.let { return@withContext it }
        if (url in failed) return@withContext null
        val bmp = runCatching {
            val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 6000; readTimeout = 8000 }
            val bytes = c.inputStream.use { it.readBytes() }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxPx) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
        if (bmp != null) mem.put(url, bmp) else failed.add(url)
        bmp
    }
}
