package com.example.liquidsurf.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.data.VaultCrypto
import com.example.liquidsurf.ui.theme.AppTheme
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the QR code on a connecting device holds. */
private const val PAIR_PREFIX = "liquidsurf-pair:"

private fun qr(text: String, size: Int = 600): Bitmap {
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size, mapOf(com.google.zxing.EncodeHintType.MARGIN to 1))
    val pixels = IntArray(size * size) { i -> if (matrix[i % size, i / size]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}

/** The "Sync" part of the passwords page: one switch, and adding another device when it is on. */
@Composable
internal fun ColumnScope.PasswordSyncSection() {
    val c = AppTheme.colors
    val sync = LocalStore.current.sync
    val controller = LocalSync.current
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    // A device that has just joined reads the passwords right away.
    LaunchedEffect(sync.vaultOn) { if (sync.vaultOn) controller?.syncNow() }

    GroupLabel("Sync")
    Group {
        ToggleRow(
            "Sync Passwords", "End-to-end encrypted, between your devices", checked = sync.vaultOn, enabled = sync.signedIn,
        ) { on ->
            message = null
            when {
                !on -> dialog = "off"
                sync.vaultExists -> dialog = "join"   // joins the vault the account already has
                else -> dialog = "on"
            }
        }
        if (sync.vaultOn) {
            RowDivider()
            ActionRow("Add Another Device", Icons.Rounded.QrCodeScanner) { message = null; dialog = "add" }
        }
    }
    message?.let { Note(it) }
    Note(
        when {
            !sync.signedIn -> "Sign in to your YılanSoft account to sync passwords between your devices."
            sync.vaultOn -> "Synced and locked on every device. To add a device, scan its code or type it."
            sync.vaultExists -> "Your account already syncs passwords. Turn this on, then scan or type the code a device that has them shows."
            else -> "Passwords are locked on this phone first, with a key that stays on your devices. The server only keeps scrambled data it can't read."
        },
    )

    when (dialog) {
        "on" -> AppDialog(
            onDismiss = { dialog = null }, title = "Sync Passwords?",
            message = "Your passwords are locked on this phone with a key that never leaves your devices. The server keeps only scrambled data it can't read, and not even we can recover them. If you lose every device, the passwords are gone.",
            actions = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.weight(1f)) { dialog = null }
                    DialogButton("Turn On", filled = true, tint = c.accent, modifier = Modifier.weight(1f)) { dialog = null; scope.launch { message = sync.enableVault(); controller?.syncNow() } }
                }
            },
        )
        "off" -> AppDialog(
            onDismiss = { dialog = null }, title = "Stop Syncing Passwords Here?",
            message = "This phone keeps its passwords but stops sending and receiving them. Your other devices carry on.",
            actions = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.weight(1f)) { dialog = null }
                    DialogButton("Stop Syncing", filled = true, tint = Color(0xFFFF453A), modifier = Modifier.weight(1f)) { dialog = null; sync.disableVault() }
                }
            },
        )
        // The new device: scan or type the code the other one shows, or show its own.
        "join" -> CodeDialog(
            title = "Connect This Device",
            message = "On a device that already has your passwords, open Passwords → Add Another Device → Show a Code. Then scan it here or type it.",
            go = "Connect", done = { dialog = null }, submit = { code -> sync.joinWithCode(code) },
            other = "Show a Code Here Instead", onOther = { dialog = null; scope.launch { message = sync.startConnect() } }, scanFirst = true,
        )
        // The device with the key: show a code, or take the one the other device shows.
        "add" -> CodeDialog(
            title = "Add Another Device",
            message = "Show a code for the other device to scan or type, or scan or type the code it shows.",
            go = "Approve", done = { dialog = null }, submit = { code -> sync.approve(code) },
            other = "Show a Code", onOther = { dialog = "invite" }, success = "Approved. The other device connects in a moment.",
        )
        "invite" -> InviteDialog(sync, controller, done = { dialog = null })
    }

    sync.pairing?.let { pairing ->
        if (pairing.scanned) WaitingDialog(pairing.started, onCancel = { sync.cancelConnect(); controller?.syncNow() }, poll = { controller?.syncNow() })
        else ConnectDialog(pairing.code, started = pairing.started, onCancel = { sync.cancelConnect(); controller?.syncNow() }, poll = { controller?.syncNow() })
    }
}

/**
 * Scan a QR code or type a code, then [submit] it. [other] is the way round the other direction (show a code here).
 * [success] is what to say when the code was taken (and the dialog then only offers Done).
 */
@Composable
private fun CodeDialog(
    title: String, message: String, go: String, done: () -> Unit, submit: suspend (String) -> String?,
    other: String, onOther: () -> Unit, success: String? = null,
    /** The new device mostly scans (the other one shows the code); the device with the key mostly shows one. */
    scanFirst: Boolean = false,
) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var typed by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var worked by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun send(code: String) {
        if (busy) return
        busy = true
        scope.launch {
            val problem = submit(code.removePrefix(PAIR_PREFIX))
            busy = false
            worked = problem == null
            if (problem != null) result = problem else if (success != null) result = success else done()
        }
    }
    fun scan() {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { it.rawValue?.let(::send) }
            .addOnFailureListener { result = "The scanner isn't ready yet. Try again in a moment, or type the code." }
    }

    AppDialog(
        onDismiss = done, title = title, message = message,
        content = {
            if (!worked && scanFirst) {
                DialogButton("Scan a QR Code", filled = true, tint = c.accent, modifier = Modifier.fillMaxWidth(), onClick = ::scan)
                Text("Or type the code", style = AppTheme.type.footnote, color = c.secondaryLabel)
                SheetField("XXXX-XXXX-XXXX-XXXX", typed) { typed = it.take(24) }
                DialogButton(other, filled = false, tint = c.label, modifier = Modifier.fillMaxWidth(), onClick = onOther)
            } else if (!worked) {
                DialogButton(other, filled = true, tint = c.accent, modifier = Modifier.fillMaxWidth(), onClick = onOther)
                DialogButton("Scan a QR Code", filled = false, tint = c.label, modifier = Modifier.fillMaxWidth(), onClick = ::scan)
                Text("Or type the code", style = AppTheme.type.footnote, color = c.secondaryLabel)
                SheetField("XXXX-XXXX-XXXX-XXXX", typed) { typed = it.take(24) }
            }
            result?.let { Text(it, style = AppTheme.type.footnote, color = if (worked) c.accent else c.secondaryLabel) }
        },
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (worked) DialogButton("Done", filled = true, tint = c.accent, modifier = Modifier.weight(1f), onClick = done)
                else {
                    DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.weight(1f), onClick = done)
                    DialogButton(go, filled = true, tint = c.accent, enabled = !busy && typed.isNotBlank(), modifier = Modifier.weight(1f)) { send(typed) }
                }
            }
        },
    )
}

/** The device with the key shows a code. Whoever enters it is let in by itself. */
@Composable
private fun InviteDialog(sync: com.example.liquidsurf.data.SyncManager, controller: SyncController?, done: () -> Unit) {
    val c = AppTheme.colors
    LaunchedEffect(Unit) { sync.startInvite(); controller?.syncNow() }
    val shown = sync.invite
    val picture = remember(shown?.code) { shown?.let { qr(PAIR_PREFIX + it.code).asImageBitmap() } }
    // Look for the other device every few seconds, for ten minutes at most.
    LaunchedEffect(shown?.code) {
        val mine = shown ?: return@LaunchedEffect
        while (sync.invite === mine && System.currentTimeMillis() - mine.started < 10 * 60_000L) { delay(3_000); controller?.syncNow() }
        if (sync.invite === mine) sync.cancelInvite()
    }
    AppDialog(
        onDismiss = { sync.cancelInvite(); done() },
        title = if (sync.inviteDone) "Device Connected" else "Show a Code",
        message = if (sync.inviteDone) "The other device has your passwords now." else "On the other device, open Passwords and turn on Sync Passwords. Then scan this code or type it.",
        content = {
            if (!sync.inviteDone && shown != null && picture != null) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(10.dp)) { Image(picture, null, Modifier.size(200.dp)) }
                    Text(VaultCrypto.pretty(shown.code), style = AppTheme.type.headline.copy(fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center), color = c.label, modifier = Modifier.fillMaxWidth())
                    Text("Waiting…", style = AppTheme.type.footnote, color = c.secondaryLabel)
                }
            }
        },
        actions = { DialogButton(if (sync.inviteDone) "Done" else "Cancel", filled = sync.inviteDone, tint = if (sync.inviteDone) c.accent else c.label, modifier = Modifier.fillMaxWidth()) { sync.cancelInvite(); done() } },
    )
}

/** The new device with the other one's code: nothing to show, only to wait. */
@Composable
private fun WaitingDialog(started: Long, onCancel: () -> Unit, poll: () -> Unit) {
    val c = AppTheme.colors
    LaunchedEffect(started) {
        while (System.currentTimeMillis() - started < 10 * 60_000L) { delay(2_000); poll() }
        onCancel()
    }
    AppDialog(
        onDismiss = onCancel, title = "Connecting…", message = "Waiting for the other device to approve. Keep Passwords open there.",
        actions = { DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.fillMaxWidth(), onClick = onCancel) },
    )
}

/** The new device shows its own code (and QR) for a device that has the passwords to approve. */
@Composable
private fun ConnectDialog(code: String, started: Long, onCancel: () -> Unit, poll: () -> Unit) {
    val c = AppTheme.colors
    val picture = remember(code) { qr(PAIR_PREFIX + code).asImageBitmap() }
    // Look for the answer every few seconds, for ten minutes at most.
    LaunchedEffect(code) {
        while (System.currentTimeMillis() - started < 10 * 60_000L) { delay(3_000); poll() }
        onCancel()
    }
    AppDialog(
        onDismiss = onCancel, title = "Connect This Device",
        message = "On a device that already has your passwords, open Passwords → Add Another Device, then scan this code or type it.",
        content = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(10.dp)) {
                    Image(picture, null, Modifier.size(200.dp))
                }
                Text(VaultCrypto.pretty(code), style = AppTheme.type.headline.copy(fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center), color = c.label, modifier = Modifier.fillMaxWidth())
                Text("Waiting…", style = AppTheme.type.footnote, color = c.secondaryLabel)
            }
        },
        actions = { DialogButton("Cancel", filled = false, tint = c.label, modifier = Modifier.fillMaxWidth(), onClick = onCancel) },
    )
}
