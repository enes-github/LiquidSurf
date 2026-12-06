package com.example.liquidsurf

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** A search bar for the home screen: tap to search, tap the eye for a private tab. */
class SearchWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        fun pending(action: String, code: Int) = PendingIntent.getActivity(
            context, code,
            Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_search)
            views.setOnClickPendingIntent(R.id.widget_root, pending(MainActivity.ACTION_SEARCH, 1))
            views.setOnClickPendingIntent(R.id.widget_voice, pending(MainActivity.ACTION_VOICE, 3))
            views.setOnClickPendingIntent(R.id.widget_private, pending(MainActivity.ACTION_NEW_PRIVATE, 2))
            manager.updateAppWidget(id, views)
        }
    }
}
