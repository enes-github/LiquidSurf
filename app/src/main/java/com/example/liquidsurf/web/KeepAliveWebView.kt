package com.example.liquidsurf.web

import android.content.Context
import android.view.View
import android.webkit.WebView

/**
 * The browser's WebView. With [keepAlive] on ("Keep Playing in Background") it doesn't hear that its window went
 * away (home, another app, the screen turned off), so the engine doesn't pause the page and its video or audio
 * plays on; the app's media service keeps the process alive meanwhile.
 */
class KeepAliveWebView(context: Context) : WebView(context) {
    @Volatile var keepAlive = false

    /** A finger is on the page (the bar waits for it to lift before settling). */
    @Volatile var touching = false
    /** Told when a finger goes down (true) and when the last one lifts (false). */
    var onTouchState: ((Boolean) -> Unit)? = null

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { touching = true; onTouchState?.invoke(true) }
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> { touching = false; onTouchState?.invoke(false) }
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(keptVisibility(visibility, keepAlive))
    }

    companion object {
        /** The visibility the engine is told: always visible while kept alive. */
        fun keptVisibility(visibility: Int, keep: Boolean): Int = if (keep) View.VISIBLE else visibility
    }
}
