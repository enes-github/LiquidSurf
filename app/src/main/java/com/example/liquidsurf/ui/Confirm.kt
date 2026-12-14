package com.example.liquidsurf.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.theme.AppTheme

/**
 * "Are you sure?" for every action that loses data or affects other devices: a title, a short explanation, Cancel
 * and a red button that does it. One at a time, shown by [ConfirmHost] (placed once at the root of the app).
 * Actions with a visible Undo (closing one tab) don't ask.
 */
object Confirm {
    class Ask(val title: String, val message: String, val action: String, val run: () -> Unit)

    var pending by mutableStateOf<Ask?>(null)
        private set

    /** Asks before [run]; [action] is the red button's label (Delete, Remove, Sign Out…). */
    fun ask(title: String, message: String, action: String, run: () -> Unit) { pending = Ask(title, message, action, run) }

    /** The red button: does it, then closes. */
    fun accept() { val a = pending ?: return; pending = null; a.run() }

    /** Cancel, Back or a tap outside: nothing happens. */
    fun cancel() { pending = null }
}

/** Shows the pending question, if any, in the app's dialog style. */
@Composable
fun ConfirmHost() {
    val a = Confirm.pending ?: return
    val c = AppTheme.colors
    AppDialog(
        onDismiss = { Confirm.cancel() },
        title = a.title,
        message = a.message,
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.weight(1f)) { Confirm.cancel() }
                DialogButton(a.action, filled = true, tint = Color(0xFFFF453A), modifier = Modifier.weight(1f)) { Confirm.accept() }
            }
        },
    )
}
