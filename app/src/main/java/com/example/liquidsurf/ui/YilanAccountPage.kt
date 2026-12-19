package com.example.liquidsurf.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.data.YilanApi
import com.example.liquidsurf.ui.theme.AppTheme
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch

/** The card at the top of Settings. */
@Composable
internal fun AccountCard(onClick: () -> Unit) {
    val c = AppTheme.colors
    val sync = LocalStore.current.sync
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        // Signed in: "YılanSoft Account" with your avatar and name; signed out: the way in (as in LiquidTube).
        Monogram(if (sync.signedIn) sync.account else "Y", 46, personal = sync.signedIn)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(if (sync.signedIn) "YılanSoft Account" else "Sign in to YılanSoft", style = AppTheme.type.headline, color = c.label, maxLines = 1)
            if (sync.signedIn) androidx.compose.material3.Text(sync.account, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1)
            else Text("Sign in to sync your browser", style = AppTheme.type.footnote, color = c.secondaryLabel)
        }
        if (sync.signedIn) { SyncSpinner(sync.busy); Spacer(Modifier.width(8.dp)) }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.tertiaryLabel, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Monogram(name: String, size: Int, personal: Boolean = true) {
    // A person's avatar: their first letter on a gradient that is always the same for that name (LiquidTube's
    // colours and sizes); the signed-out "Y" keeps the accent colour.
    val brush = if (personal) Brush.linearGradient(avatarColors(name)) else androidx.compose.ui.graphics.SolidColor(AppTheme.colors.accent)
    Box(Modifier.size(size.dp).clip(CircleShape).background(brush), contentAlignment = Alignment.Center) {
        androidx.compose.material3.Text(name.trim().take(1).uppercase(Languages.locale(LocalLang.current)), color = Color.White, fontSize = (size * 0.46f).sp, fontWeight = FontWeight.Bold)
    }
}

/** The avatar gradient for a name: the same set, and the same pick, as LiquidTube's. */
internal fun avatarColors(name: String): List<Color> {
    val sets = listOf(
        listOf(Color(0xFFFF5E62), Color(0xFFD7263D)), listOf(Color(0xFF4FACFE), Color(0xFF2B5BD7)),
        listOf(Color(0xFFFF6CAB), Color(0xFFB33AA8)), listOf(Color(0xFF43E97B), Color(0xFF1E9E63)),
        listOf(Color(0xFFB27CFF), Color(0xFF5B3CC4)), listOf(Color(0xFFFFB347), Color(0xFFE5532D)),
        listOf(Color(0xFF38D5E8), Color(0xFF1B8FA8)), listOf(Color(0xFF7F7FD5), Color(0xFF5B6CC4)),
    )
    return sets[(name.lowercase().hashCode() and 0x7fffffff) % sets.size]
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, secret: Boolean = false, email: Boolean = false) {
    val c = AppTheme.colors
    var shown by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).padding(vertical = 15.dp)) {
            if (value.isEmpty()) Text(hint, style = AppTheme.type.callout, color = c.tertiaryLabel)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = AppTheme.type.callout.copy(color = c.label),
                cursorBrush = SolidColor(c.accent),
                visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = when { secret -> KeyboardType.Password; email -> KeyboardType.Email; else -> KeyboardType.Ascii },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (secret) {
            Icon(
                if (shown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                I18n.tr(if (shown) "Hide password" else "Show password", LocalLang.current),
                tint = if (shown) c.accent else c.secondaryLabel,
                modifier = Modifier.clip(CircleShape).clickable { shown = !shown }.padding(10.dp).size(20.dp),
            )
        }
    }
}

@Composable
private fun BigButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(horizontal = Gutter, vertical = 14.dp).fillMaxWidth().height(50.dp).alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(14.dp)).background(AppTheme.colors.accent).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = AppTheme.type.headline, color = Color.White) }
}

@Composable
private fun Segments(create: Boolean, onChange: (Boolean) -> Unit) {
    // The app's one segmented control (sliding accent pill).
    Box(Modifier.padding(horizontal = Gutter, vertical = 8.dp)) {
        SegmentedControl(listOf("Sign In", "Create Account"), if (create) 1 else 0) { onChange(it == 1) }
    }
}

private class Ask(val title: String, val body: String, val yes: () -> Unit)

@Composable
internal fun ColumnScope.AccountSyncPage(onOpenUrl: (String) -> Unit, onOpenPage: ((String) -> Unit)? = null) {
    val sync = LocalStore.current.sync
    val controller = LocalSync.current
    val context = LocalContext.current
    val lang = LocalLang.current
    val c = AppTheme.colors
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf<Ask?>(null) }

    fun work(action: suspend () -> String?, then: () -> Unit = {}) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            error = action()
            busy = false
            if (error == null) then()
        }
    }

    fun scanned(text: String) {
        val part = text.removePrefix(YilanApi.QR_PREFIX)
        val code = part.drop(2)
        when {
            !text.startsWith(YilanApi.QR_PREFIX) -> error = "That isn't a YılanSoft code"
            part.startsWith("r=") && sync.signedIn -> scope.launch {
                val name = sync.browserName(code)
                if (name == null) error = "That code has expired"
                else ask = Ask("Sign in this browser?", name + "\n\n" + I18n.tr("Only say yes if this code is on a screen in front of you. It gets full access to your account.", lang)) {
                    work({ sync.approveBrowser(code) })
                }
            }
            part.startsWith("r=") -> error = "Sign in here first, then scan"
            part.startsWith("o=") && !sync.signedIn -> ask = Ask("Sign this phone in?", I18n.tr("Your browser will sync to that account. Only continue if it is yours.", lang)) {
                work({ sync.claim(code) }) { controller?.syncNow() }
            }
            else -> error = "This phone is already signed in"
        }
    }

    fun scan() {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { it.rawValue?.let(::scanned) }
            .addOnFailureListener { error = "The scanner isn't ready yet. Try again in a moment." }
    }

    @Composable
    fun Problem() {
        error?.let { Text(it, style = AppTheme.type.footnote, color = Color(0xFFFF453A), modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 8.dp)) }
    }

    if (!sync.signedIn) {
        var create by remember { mutableStateOf(false) }
        var name by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var again by remember { mutableStateOf("") }
        Segments(create) { create = it; error = null }
        // Creating an account adds "Repeat password": the card grows (and the button below moves down with it)
        // as the field slides in; signing in folds it away the same way. One animation drives both.
        Group {
            Field(name, { name = it }, "Username")
            RowDivider()
            Field(password, { password = it }, "Password", secret = true)
            androidx.compose.animation.AnimatedVisibility(
                create,
                enter = androidx.compose.animation.expandVertically(Motion.standard(), expandFrom = Alignment.Top) +
                    androidx.compose.animation.fadeIn(Motion.standard()) + androidx.compose.animation.slideInVertically(Motion.standard()) { -it / 4 },
                exit = androidx.compose.animation.shrinkVertically(Motion.standard(), shrinkTowards = Alignment.Top) +
                    androidx.compose.animation.fadeOut(Motion.quick()),
            ) {
                Column {
                    RowDivider()
                    Field(again, { again = it }, "Repeat password", secret = true)
                }
            }
        }
        if (sync.status.isNotEmpty()) Note(sync.status)
        Problem()
        BigButton(if (busy) "One moment…" else if (create) "Create Account" else "Sign In", !busy) {
            when {
                name.isBlank() || password.isEmpty() -> error = "Fill in both fields"
                create && password.length < 8 -> error = "At least 8 characters"
                create && password != again -> error = "The passwords don't match"
                else -> work({ sync.signIn(name, password, create) }) { controller?.syncNow() }
            }
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { ManageAccountPill { onOpenUrl(ACCOUNTS) } }
        Group { ActionRow("Scan a QR Code Instead", Icons.Rounded.QrCodeScanner) { scan() } }
        Note("Forgotten passwords are reset on yilansoft.com/accounts. The email can land in your spam folder.")
        Note("One account for all YılanSoft apps. In a computer browser, open yilansoft.com/liquidtube/webplayer, sign in and choose \"Sign in a phone\" to get a code.")
    } else {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Monogram(sync.account, 76)
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.Text(sync.account, style = AppTheme.type.title2, color = c.label)
            Text("YılanSoft Account", style = AppTheme.type.footnote, color = c.secondaryLabel)
            Spacer(Modifier.height(12.dp))
            ManageAccountPill { onOpenUrl(ACCOUNTS) }
        }

        GroupLabel("Sync")
        // The first one can take a while: what it is doing, and how far it is.
        val first = sync.firstSync.collectAsState().value
        androidx.compose.animation.AnimatedVisibility(first != null, enter = androidx.compose.animation.expandVertically(Motion.standard()) + androidx.compose.animation.fadeIn(Motion.standard()),
            exit = androidx.compose.animation.shrinkVertically(Motion.standard()) + androidx.compose.animation.fadeOut(Motion.quick())) {
            latestNonNull(first)?.let { Column { FirstSyncCard(it, sync::firstSyncSeen); Spacer(Modifier.height(14.dp)) } }
        }
        Group {
            PaddedRow {
                Text("Status", style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
                SyncSpinner(sync.busy)
                Spacer(Modifier.width(8.dp))
                Text(sync.status.ifEmpty { "Up to date" }, style = AppTheme.type.subhead, color = c.secondaryLabel)
            }
            RowDivider()
            ActionRow(if (sync.busy) "Syncing…" else "Sync Now", Icons.Rounded.CloudSync) { controller?.syncNow() }
        }
        Note("Bookmarks, reading list, history, Start Page favorites, settings, open tabs and pages you send.")
        if (onOpenPage != null) {
            Spacer(Modifier.height(14.dp))
            Group { NavRow(CatBackup) { onOpenPage("backup") } }
        }

        Problem()

        GroupLabel("Account")
        Column(Modifier.animateContentSize()) {
            Group {
                ActionRow("Sign In a Browser (Scan QR)", Icons.Rounded.QrCodeScanner, chip = c.accent) { scan() }
            }
        }
        if (sync.email.isNotEmpty()) Note(sync.email)
        GroupLabel("Signed-in Devices")
        var sessions by remember { mutableStateOf(emptyList<com.example.liquidsurf.data.AccountSession>()) }
        androidx.compose.runtime.LaunchedEffect(Unit) { sessions = sync.sessions() }
        Group {
            sessions.forEachIndexed { i, s ->
                if (i > 0) RowDivider()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        androidx.compose.material3.Text(s.name.ifBlank { if (s.kind == "phone") "App" else "Browser" }, style = AppTheme.type.callout, color = c.label)
                        Text(if (s.current) "This phone" else android.text.format.DateUtils.getRelativeTimeSpanString(s.seen).toString(),
                            style = AppTheme.type.footnote, color = if (s.current) c.accent else c.secondaryLabel)
                    }
                    if (!s.current) Text("Sign Out", style = AppTheme.type.subhead, color = Color(0xFFFF453A),
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                            Confirm.ask("Sign Out This Device?", "It stops syncing with your account until it signs in again.", "Sign Out") {
                                scope.launch { sync.removeSession(s.id); sessions = sync.sessions() }
                            }
                        }.padding(8.dp))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Group {
            ActionRow("Sign Out", Icons.AutoMirrored.Rounded.Logout, destructive = true) {
                Confirm.ask("Sign Out?", "This phone stops syncing. Your bookmarks, history, tabs and passwords stay on it.", "Sign Out") { work({ sync.signOut(); null }) }
            }
        }
        Note("Signing out keeps everything on this phone.")
    }

    ask?.let { q ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(q.title) },
            text = { androidx.compose.material3.Text(q.body) },
            confirmButton = { TextButton({ ask = null; q.yes() }) { Text("Sign In", color = c.accent) } },
            dismissButton = { TextButton({ ask = null }) { Text("Cancel", color = c.secondaryLabel) } },
        )
    }
}

/** Email, confirmation and forgotten passwords are on the website; opened in this browser. */
private const val ACCOUNTS = "https://yilansoft.com/accounts"

/** The same pill as LiquidTube's account page. */
@Composable
private fun ManageAccountPill(onClick: () -> Unit) {
    val c = AppTheme.colors
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(c.accent.copy(alpha = 0.16f)).clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text("Manage Account", style = AppTheme.type.headline, color = c.accent) }
}
