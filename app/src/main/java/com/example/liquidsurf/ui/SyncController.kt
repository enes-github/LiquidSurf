package com.example.liquidsurf.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    var pageProvider: (() -> com.example.liquidsurf.data.SavedTab?)? = null

    fun syncNow() {
        // An extra profile is only on this phone: its tabs are never sent.
        if (!manager.enabled || manager.busy || com.example.liquidsurf.data.Profiles.current(context).isNotEmpty()) return
        manager.localTabs = tabsProvider?.invoke() ?: emptyList()
        manager.localPage = pageProvider?.invoke()
        scope.launch { manager.run() }
    }

    /** The page waiting for a device to be picked. */
    var picking by mutableStateOf<com.example.liquidsurf.data.SavedTab?>(null)

    /** Asks which of the user's devices should get a page. */
    fun sendPage(url: String, title: String) {
        if (!manager.enabled) {
            localToast(context, "Sign in from your account at the top of Settings first", Toast.LENGTH_SHORT).show()
            return
        }
        picking = com.example.liquidsurf.data.SavedTab(url, title)
        // The list fills in while it is open.
        syncNow()
    }

    fun sendTo(page: com.example.liquidsurf.data.SavedTab, device: com.example.liquidsurf.data.DeviceTabs) {
        picking = null
        manager.queueSend(page.url, page.title, device.id)
        localToast(context, "Sending…", Toast.LENGTH_SHORT).show()
        // A sync already under way would not take the new page with it.
        scope.launch {
            while (manager.busy) kotlinx.coroutines.delay(200)
            syncNow()
        }
    }
}

@Composable
fun rememberSyncController(manager: SyncManager): SyncController {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(manager) { SyncController(context, manager, scope) }
}
