package com.example.liquidsurf.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.example.liquidsurf.data.SyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val LocalSync = compositionLocalOf<SyncController?> { null }

/** Hands the open tabs to [SyncManager] and runs it from the screen. */
class SyncController(
    private val context: Context,
    val manager: SyncManager,
    private val scope: CoroutineScope,
) {
    /** Supplies this device's open (non-private) tabs for "Tabs from other devices". */
    var tabsProvider: (() -> List<com.example.liquidsurf.data.SavedTab>)? = null

    fun syncNow() {
        if (!manager.enabled || manager.busy) return
        manager.localTabs = tabsProvider?.invoke() ?: emptyList()
        scope.launch { manager.run() }
    }

    /** Send a page to the user's other devices. */
    fun sendPage(url: String, title: String) {
        if (!manager.enabled) {
            localToast(context, "Sign in under Settings → Account & Sync first", Toast.LENGTH_SHORT).show()
            return
        }
        manager.queueSend(url, title)
        localToast(context, "Sending to your other devices…", Toast.LENGTH_SHORT).show()
        syncNow()
    }
}

@Composable
fun rememberSyncController(manager: SyncManager): SyncController {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(manager) { SyncController(context, manager, scope) }
}
