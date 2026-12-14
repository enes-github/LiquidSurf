package com.example.liquidsurf

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.example.liquidsurf.data.FaviconCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import org.json.JSONArray

/**
 * A search bar for the home screen: tap to search, the microphone to speak, the eye for a private tab.
 * Made taller, it also shows the Start Page's favourites (one row, or two when there's room); tapping one
 * opens the site.
 */
class SearchWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = later(context, manager, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        later(context, manager, intArrayOf(id))

    /** Android may end a widget's work once this returns, so icon downloads keep it alive (at most 9 s). */
    private fun later(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try { kotlinx.coroutines.withTimeoutOrNull(9_000) { push(context, manager, ids)?.join() } } finally { pending.finish() }
        }
    }

    companion object {
        private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        /** Sites whose icon is being fetched, so a refresh doesn't start the same download twice. */
        private val fetching = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        const val SLOTS = 8

        /** Redraws every placed widget: called when the favourites change. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, SearchWidget::class.java))
            if (ids.isNotEmpty()) push(context, manager, ids)
        }

        /** The favourites in Start Page order (its 4-wide grid, row by row). */
        internal fun favorites(context: Context): List<Pair<String, String>> =
            parseFavorites(context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE).getString("favorites", null))

        internal fun parseFavorites(raw: String?): List<Pair<String, String>> {
            if (raw == null) return emptyList()
            return runCatching {
                val a = JSONArray(raw)
                // A damaged entry is left out on its own; only web addresses are opened from the home screen.
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }
                    .filter { com.example.liquidsurf.web.isWebUrl(it.optString("u")) }
                    .sortedBy { it.optInt("s", Int.MAX_VALUE).let { s -> if (s < 0) Int.MAX_VALUE else s } }
                    .map { label(it.optString("n"), it.getString("u")) to it.getString("u") }
            }.getOrDefault(emptyList())
        }

        /** The name the user gave, else the site's own (example.com → Example). */
        internal fun label(name: String, url: String): String {
            if (name.isNotBlank()) return name.trim()
            val host = runCatching { Uri.parse(url).host }.getOrNull()?.removePrefix("www.").orEmpty()
            return host.substringBefore('.').replaceFirstChar { it.uppercase() }.ifEmpty { url }
        }

        private fun push(context: Context, manager: AppWidgetManager, ids: IntArray): kotlinx.coroutines.Job? {
            val favs = favorites(context)
            for (id in ids) {
                // The launcher picks the layout that fits: the bar alone, or the bar with one or two rows.
                val views = RemoteViews(
                    mapOf(
                        SizeF(180f, 56f) to bar(context),
                        SizeF(180f, 130f) to withFavorites(context, favs, rows = 1),
                        SizeF(180f, 210f) to withFavorites(context, favs, rows = 2),
                    ),
                )
                manager.updateAppWidget(id, views)
            }
            // Icons not seen yet are fetched once, then the widgets redraw with them.
            val missing = favs.take(SLOTS).map { it.second }.filter { FaviconCache.load(context, it) == null && fetching.add(it) }
            if (missing.isEmpty()) return null
            return scope.launch {
                // All at once: a slow site doesn't hold up the others.
                val got = missing.map { url ->
                    async {
                        try { runCatching { FaviconCache.ensure(context, url, minWidth = 64) }.getOrNull() != null } finally { fetching.remove(url) }
                    }
                }.awaitAll().any { it }
                if (got) push(context, manager, ids)
            }
        }

        private fun actions(context: Context, views: RemoteViews, bar: Int) {
            views.setOnClickPendingIntent(bar, activity(context, MainActivity.ACTION_SEARCH, 1))
            views.setOnClickPendingIntent(R.id.widget_voice, activity(context, MainActivity.ACTION_VOICE, 3))
            views.setOnClickPendingIntent(R.id.widget_private, activity(context, MainActivity.ACTION_NEW_PRIVATE, 2))
        }

        private fun activity(context: Context, action: String, code: Int) = PendingIntent.getActivity(
            context, code,
            Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun bar(context: Context) = RemoteViews(context.packageName, R.layout.widget_search).also {
            actions(context, it, R.id.widget_root)
        }

        private fun withFavorites(context: Context, favs: List<Pair<String, String>>, rows: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_search_favorites)
            actions(context, views, R.id.widget_bar)
            views.setViewVisibility(R.id.fav_empty, if (favs.isEmpty()) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.fav_grid, if (favs.isEmpty()) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.fav_row_1, if (rows >= 2 && favs.size > 4) View.VISIBLE else View.GONE)
            for (i in 0 until SLOTS) {
                val slot = SLOT_IDS[i]
                val fav = favs.getOrNull(i)
                if (fav == null || i >= rows * 4) {
                    // An empty cell keeps its width, so the icons stay on the Start Page's grid.
                    views.setViewVisibility(slot.first, View.INVISIBLE)
                    continue
                }
                val (name, url) = fav
                views.setViewVisibility(slot.first, View.VISIBLE)
                views.setTextViewText(slot.third, name)
                views.setImageViewBitmap(slot.second, FaviconCache.load(context, url) ?: letter(name))
                views.setContentDescription(slot.first, name)
                views.setOnClickPendingIntent(slot.first, PendingIntent.getActivity(
                    context, 100 + i,
                    Intent(Intent.ACTION_VIEW, Uri.parse(url), context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ))
            }
            return views
        }

        /** A site without a known icon gets its first letter, like the Start Page's tiles. */
        private fun letter(name: String): Bitmap {
            val size = 96
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1796F6.toInt(); textSize = size * 0.62f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
            }
            val text = name.trim().firstOrNull()?.uppercase() ?: "?"
            canvas.drawText(text, size / 2f, size / 2f - (paint.descent() + paint.ascent()) / 2, paint)
            return bitmap
        }

        private val SLOT_IDS = listOf(
            Triple(R.id.fav_0, R.id.fav_icon_0, R.id.fav_name_0), Triple(R.id.fav_1, R.id.fav_icon_1, R.id.fav_name_1),
            Triple(R.id.fav_2, R.id.fav_icon_2, R.id.fav_name_2), Triple(R.id.fav_3, R.id.fav_icon_3, R.id.fav_name_3),
            Triple(R.id.fav_4, R.id.fav_icon_4, R.id.fav_name_4), Triple(R.id.fav_5, R.id.fav_icon_5, R.id.fav_name_5),
            Triple(R.id.fav_6, R.id.fav_icon_6, R.id.fav_name_6), Triple(R.id.fav_7, R.id.fav_icon_7, R.id.fav_name_7),
        )
    }
}
