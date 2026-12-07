package com.example.liquidsurf.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.example.liquidsurf.data.SyncManager
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val LocalSync = compositionLocalOf<SyncController?> { null }

/**
 * Bridges Google's authorization flow (needs an Activity) to [SyncManager]. Asks for the single
 * `drive.appdata` scope — access to this app's own hidden folder only, never the user's files.
 */
class SyncController(
    private val context: Context,
    val manager: SyncManager,
    private val scope: CoroutineScope,
) {
    internal var launch: ((IntentSenderRequest) -> Unit)? = null
    /** Supplies this device's open (non-private) tabs for "Tabs from other devices". */
    var tabsProvider: (() -> List<com.example.liquidsurf.data.SavedTab>)? = null
    private var pending: ((String) -> Unit)? = null

    private fun activity(): Activity? {
        var c: Context? = context
        while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
        return null
    }

    private fun authorize(interactive: Boolean, onToken: (String) -> Unit) {
        val act = activity() ?: run { manager.status = "No activity"; return }
        val req = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata")))
            .build()
        Identity.getAuthorizationClient(act).authorize(req)
            .addOnSuccessListener { r ->
                val intent = r.pendingIntent
                if (r.hasResolution() && intent != null) {
                    if (interactive) {
                        pending = onToken
                        launch?.invoke(IntentSenderRequest.Builder(intent.intentSender).build())
                    } else manager.status = "Sign in to Google to sync"
                } else r.accessToken?.let(onToken) ?: run { manager.status = "Google gave no access token" }
            }
            .addOnFailureListener { manager.status = explain(it, 0) }
    }

    internal fun onAuthResult(resultCode: Int, data: android.content.Intent?) {
        val cb = pending; pending = null
        val act = activity() ?: return
        runCatching { Identity.getAuthorizationClient(act).getAuthorizationResultFromIntent(data) }
            .onSuccess { r -> r.accessToken?.let { t -> cb?.invoke(t) } ?: run { manager.status = explain(null, resultCode) } }
            .onFailure { manager.status = explain(it, resultCode) }
    }

    /** Turn Google's error into something that says what to fix. */
    private fun explain(e: Throwable?, resultCode: Int): String {
        val code = (e as? com.google.android.gms.common.api.ApiException)?.statusCode
        return when {
            code == 10 -> "Google rejected this build: the OAuth client for this package and this app's SHA-1 isn't set up (see the README's Drive sync setup)."
            code == 7 -> "No network connection."
            code == 12501 || code == 16 || resultCode == android.app.Activity.RESULT_CANCELED ->
                "Sign-in didn't complete. If you didn't cancel it, Google blocked it: add your account as a test user on the OAuth consent screen and check the Android OAuth client (package + SHA-1)."
            code != null -> "Google sign-in failed (code $code): ${e?.message}"
            else -> "Google sign-in failed: ${e?.message ?: "no access token returned"}"
        }
    }

    /** First-time sign-in + first sync. */
    fun enable() {
        manager.turn(true)
        syncNow(interactive = true)
    }

    fun disable() = manager.turn(false)

    fun syncNow(interactive: Boolean = false) {
        if (!manager.enabled || manager.busy) return
        manager.localTabs = tabsProvider?.invoke() ?: emptyList()
        authorize(interactive) { token -> scope.launch { manager.run(token) } }
    }

    /** Send a page to the user's other devices. */
    fun sendPage(url: String, title: String) {
        if (!manager.enabled) {
            com.example.liquidsurf.ui.localToast(context, "Turn on Sync in Settings first", Toast.LENGTH_SHORT).show()
            return
        }
        manager.queueSend(url, title)
        com.example.liquidsurf.ui.localToast(context, "Sending to your other devices…", Toast.LENGTH_SHORT).show()
        syncNow(interactive = true)
    }
}

@Composable
fun rememberSyncController(manager: SyncManager): SyncController {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember(manager) { SyncController(context, manager, scope) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        controller.onAuthResult(res.resultCode, res.data)
    }
    controller.launch = { launcher.launch(it) }
    return controller
}
