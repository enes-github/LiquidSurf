package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.AuthPrompt
import com.example.liquidsurf.web.displayHost

/** Shown instead of the engine's plain error page. */
@Composable
fun ErrorPage(address: String, reason: String, onRetry: () -> Unit, modifier: Modifier = Modifier, onInsecure: (() -> Unit)? = null) {
    val c = AppTheme.colors
    Column(
        modifier.fillMaxSize().background(c.background)
            // swallow touches meant for the broken page underneath
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.CloudOff, null, tint = c.tertiaryLabel, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(16.dp))
        Text("This page can't be reached", style = AppTheme.type.title3, color = c.label, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(displayHost(address), style = AppTheme.type.subhead, color = c.secondaryLabel, textAlign = TextAlign.Center)
        Text(reason, style = AppTheme.type.footnote, color = c.tertiaryLabel, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        Box(Modifier.clip(CircleShape).background(c.accent).clickable(onClick = onRetry).padding(horizontal = 30.dp, vertical = 12.dp)) {
            Text("Try Again", style = AppTheme.type.headline, color = Color.White)
        }
        if (onInsecure != null) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.clip(CircleShape).clickable(onClick = onInsecure).padding(horizontal = 24.dp, vertical = 10.dp)) {
                Text("Open Anyway", style = AppTheme.type.subhead, color = c.secondaryLabel)
            }
        }
    }
}

/** Username / password asked for by a site or router (HTTP authentication). */
@Composable
fun AuthDialog(prompt: AuthPrompt, onDone: () -> Unit) {
    val c = AppTheme.colors
    var user by remember(prompt) { mutableStateOf("") }
    var password by remember(prompt) { mutableStateOf("") }
    fun cancel() { prompt.cancel(); onDone() }
    AlertDialog(
        onDismissRequest = ::cancel,
        containerColor = c.elevated,
        title = { Text("Sign in", style = AppTheme.type.headline, color = c.label) },
        text = {
            Column {
                Text(prompt.host, style = AppTheme.type.footnote, color = c.secondaryLabel)
                Spacer(Modifier.height(10.dp))
                AuthField("Username", user, false) { user = it }
                Spacer(Modifier.height(8.dp))
                AuthField("Password", password, true) { password = it }
            }
        },
        confirmButton = {
            Text("Sign in", style = AppTheme.type.headline, color = c.accent,
                modifier = Modifier.clickable { prompt.proceed(user, password); onDone() }.padding(8.dp))
        },
        dismissButton = { Text("Cancel", style = AppTheme.type.headline, color = c.secondaryLabel, modifier = Modifier.clickable { cancel() }.padding(8.dp)) },
    )
}

@Composable
private fun AuthField(hint: String, value: String, secret: Boolean, onChange: (String) -> Unit) {
    val c = AppTheme.colors
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = AppTheme.type.callout.copy(color = c.label), cursorBrush = SolidColor(c.accent),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (c.isDark) Color.White.copy(0.08f) else Color.Black.copy(0.05f)).padding(12.dp),
        decorationBox = { inner -> Box { if (value.isEmpty()) Text(hint, style = AppTheme.type.callout, color = c.tertiaryLabel); inner() } },
    )
}
