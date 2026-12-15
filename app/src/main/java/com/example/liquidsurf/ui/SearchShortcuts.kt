package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.LocalStore
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.Bang
import com.example.liquidsurf.web.Bangs

/** Settings → Search → Search Shortcuts: the built-in "!" shortcuts and your own (keyword + address with %s). */
@Composable
internal fun ColumnScope.SearchShortcutsPage() {
    val c = AppTheme.colors
    val st = LocalStore.current.settings
    val lang = LocalLang.current
    val mine = remember(st.searchShortcuts) { Bangs.decode(st.searchShortcuts) }
    GroupLabel("Yours")
    Group {
        if (mine.isEmpty()) Text("None yet. Add one below.", style = AppTheme.type.subhead, color = c.secondaryLabel, modifier = Modifier.padding(16.dp))
        mine.forEachIndexed { i, b ->
            if (i > 0) RowDivider()
            ShortcutRow(b, own = true) {
                Confirm.ask(I18n.fmt("Delete !{k}?", lang, "k" to b.keyword), b.name, "Delete") { st.updateSearchShortcuts(mine - b) }
            }
        }
    }
    GroupLabel("Add a Shortcut")
    Group {
        var key by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        val k = key.trim().removePrefix("!").lowercase()
        val ok = Bangs.validKeyword(k) && Bangs.validTemplate(url)
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Field(key, "Keyword, e.g. rec", KeyboardType.Ascii) { key = it.take(13) }
            Spacer(Modifier.height(8.dp))
            Field(name, "Name, e.g. My Recipes", KeyboardType.Text) { name = it.take(40) }
            Spacer(Modifier.height(8.dp))
            Field(url, SAMPLE_TEMPLATE, KeyboardType.Uri) { url = it }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().height(44.dp).clip(CircleShape).background(if (ok) c.accent else c.fill)
                    .clickable(enabled = ok) {
                        val replacing = mine.any { it.keyword == k }
                        val next = mine.filter { it.keyword != k } + Bang(k, name.trim().ifBlank { k }, url.trim(), own = true)
                        if (replacing) Confirm.ask(I18n.fmt("Replace !{k}?", lang, "k" to k), name.trim().ifBlank { k }, "Replace") { st.updateSearchShortcuts(next) }
                        else st.updateSearchShortcuts(next)
                        key = ""; name = ""; url = ""
                    },
                contentAlignment = Alignment.Center,
            ) { Text("Add", style = AppTheme.type.headline, color = if (ok) Color.White else c.tertiaryLabel) }
        }
    }
    Note("Type the keyword with ! at the start or end of a search. The address must have %s where your words go. Yours win over a built-in one with the same keyword.")
    GroupLabel("Built In")
    Group {
        Bangs.builtIn.forEachIndexed { i, b ->
            if (i > 0) RowDivider()
            ShortcutRow(b, own = false, onDelete = null)
        }
    }
}

@Composable
private fun ShortcutRow(b: Bang, own: Boolean, onDelete: (() -> Unit)?) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.clip(RoundedCornerShape(7.dp)).background(if (own) Color(0xFF30D158) else c.accent).padding(horizontal = 7.dp, vertical = 3.dp)) {
            androidx.compose.material3.Text("!" + b.keyword, style = AppTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            androidx.compose.material3.Text(b.name, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            androidx.compose.material3.Text(b.template.substringAfter("://").substringBefore('/'), style = AppTheme.type.caption, color = c.secondaryLabel, maxLines = 1)
        }
        if (onDelete != null) Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Close, "Delete", tint = c.secondaryLabel, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun Field(value: String, hint: String, type: KeyboardType, onChange: (String) -> Unit) {
    val c = AppTheme.colors
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (c.isDark) Color.White.copy(0.07f) else Color.Black.copy(0.05f))
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true, modifier = Modifier.fillMaxWidth(),
            textStyle = AppTheme.type.callout.copy(color = c.label), cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(keyboardType = type),
            decorationBox = { inner -> if (value.isEmpty()) Text(hint, style = AppTheme.type.callout, color = c.tertiaryLabel, maxLines = 1); inner() },
        )
    }
}

/** An example shortcut address (not a word to translate). */
private const val SAMPLE_TEMPLATE = "https://example.com/search?q=%s"
