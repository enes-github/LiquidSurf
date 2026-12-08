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
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
        Monogram(if (sync.signedIn) sync.account else "Y", 46)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(if (sync.signedIn) sync.account else "YılanSoft Account", style = AppTheme.type.headline, color = c.label, maxLines = 1)
            Text(
                if (sync.signedIn) "Syncing your browser across devices" else "Sign in to sync your browser",
                style = AppTheme.type.footnote, color = c.secondaryLabel,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.tertiaryLabel, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Monogram(name: String, size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(AppTheme.colors.accent), contentAlignment = Alignment.Center) {
        androidx.compose.material3.Text(name.take(1).uppercase(), color = Color.White, fontSize = (size * 0.42f).sp, fontWeight = FontWeight.Bold)
    }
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
    val c = AppTheme.colors
    Row(
        Modifier.padding(horizontal = Gutter, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (c.isDark) c.elevated else c.background).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(false to "Sign In", true to "Create Account").forEach { (value, label) ->
            val on = create == value
            val fill by animateColorAsState(if (on) c.accent else Color.Transparent, label = "segment")
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(fill).clickable { onChange(value) }.padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, style = AppTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold), color = if (on) Color.White else c.secondaryLabel) }
        }
    }
}

private class Ask(val title: String, val body: String, val yes: () -> Unit)

@Composable
internal fun ColumnScope.AccountSyncPage() {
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
        Column(Modifier.animateContentSize()) {
            Group {
                Field(name, { name = it }, "Username")
                RowDivider()
                Field(password, { password = it }, "Password", secret = true)
                if (create) {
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
        Group { ActionRow("Scan a QR Code Instead", Icons.Rounded.QrCodeScanner) { scan() } }
        Note("One account for all YılanSoft apps. In a computer browser, open yilansoft.com/liquidtube/webplayer, sign in and choose \"Sign in a phone\" to get a code.")
    } else {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Monogram(sync.account, 76)
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.Text(sync.account, style = AppTheme.type.title2, color = c.label)
            Text("YılanSoft Account", style = AppTheme.type.footnote, color = c.secondaryLabel)
        }

        GroupLabel("Sync")
        Group {
            ValueRow("Status", sync.status.ifEmpty { "Up to date" })
            RowDivider()
            ActionRow(if (sync.busy) "Syncing…" else "Sync Now", Icons.Rounded.CloudSync) { controller?.syncNow() }
        }
        Note("Bookmarks, reading list, history, Start Page favorites, settings, open tabs and pages you send.")

        GroupLabel("Website Sign-ins")
        var setting by remember { mutableStateOf(false) }
        var passphrase by remember { mutableStateOf("") }
        var repeat by remember { mutableStateOf("") }
        Column(Modifier.animateContentSize()) {
            Group {
                ToggleRow("Stay Signed In Everywhere", "Sync website sign-ins, encrypted", sync.loginsOn || setting) { on ->
                    if (on) setting = true else { setting = false; sync.disableLogins() }
                    error = null
                }
                if (setting && !sync.loginsOn) {
                    RowDivider()
                    Field(passphrase, { passphrase = it }, "Passphrase for sign-ins", secret = true)
                    RowDivider()
                    Field(repeat, { repeat = it }, "Repeat passphrase", secret = true)
                    RowDivider()
                    BigButton(if (busy) "One moment…" else "Turn On", !busy) {
                        when {
                            passphrase.length < 8 -> error = "At least 8 characters"
                            passphrase != repeat -> error = "The passwords don't match"
                            else -> work({ sync.enableLogins(passphrase) }) { setting = false; passphrase = ""; repeat = ""; controller?.syncNow() }
                        }
                    }
                }
            }
        }
        Note("Cookies are locked on your phone with this passphrase before they are sent, so the server can't read them. Use the same passphrase on every device. If you forget it, they can't be recovered. Covers sites in your history, bookmarks and open tabs.")
        Problem()

        GroupLabel("Account")
        var emailOpen by remember { mutableStateOf(false) }
        var email by remember(sync.email) { mutableStateOf(sync.email) }
        var passwordOpen by remember { mutableStateOf(false) }
        var password by remember { mutableStateOf("") }
        var again by remember { mutableStateOf("") }
        Column(Modifier.animateContentSize()) {
            Group {
                ActionRow(if (sync.email.isEmpty()) "Add Email" else "Change Email", Icons.Rounded.Email, chip = c.accent) { emailOpen = !emailOpen }
                if (emailOpen) {
                    Field(email, { email = it }, "Email", email = true)
                    BigButton("Save", !busy) { work({ sync.setEmail(email) }) { emailOpen = false } }
                }
                RowDivider()
                ActionRow("Change Password", Icons.Rounded.Key, chip = c.accent) { passwordOpen = !passwordOpen }
                if (passwordOpen) {
                    Field(password, { password = it }, "New password", secret = true)
                    Field(again, { again = it }, "Repeat password", secret = true)
                    BigButton("Save New Password", !busy) {
                        when {
                            password.length < 8 -> error = "At least 8 characters"
                            password != again -> error = "The passwords don't match"
                            else -> work({ sync.changePassword(password) }) { passwordOpen = false; password = ""; again = "" }
                        }
                    }
                }
                RowDivider()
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
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { scope.launch { sync.removeSession(s.id); sessions = sync.sessions() } }.padding(8.dp))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Group { ActionRow("Sign Out", Icons.AutoMirrored.Rounded.Logout, destructive = true) { work({ sync.signOut(); null }) } }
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
