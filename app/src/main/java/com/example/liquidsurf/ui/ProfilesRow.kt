package com.example.liquidsurf.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.Profile
import com.example.liquidsurf.data.Profiles
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.web.PrivateProfile

private tailrec fun Context.activity(): Activity? = this as? Activity ?: (this as? ContextWrapper)?.baseContext?.activity()

/** Settings → Profiles: switch, add, rename and delete. */
@Composable
internal fun ProfilesRow() {
    // Needs a web engine that can keep sign-ins apart.
    if (!PrivateProfile.supported) return
    val context = LocalContext.current
    val c = AppTheme.colors
    var open by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf<Profile?>(null) } // id "new" for a new one
    var removing by remember { mutableStateOf<Profile?>(null) }
    var profiles by remember { mutableStateOf(Profiles.list(context)) }
    val current = Profiles.current(context)
    val main = I18n.tr("Main Profile", LocalLang.current)

    fun switch(id: String) {
        open = false
        if (id == current) return
        Profiles.choose(context, id)
        localToast(context, "Profile switched", Toast.LENGTH_SHORT).show()
        context.activity()?.recreate()
    }

    Group { ActionRow("Profiles", Icons.Rounded.People) { open = true } }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = c.elevated,
            title = { Text("Profiles", style = AppTheme.type.headline, color = c.label) },
            text = {
                Column {
                    (listOf(Profile("", main)) + profiles).forEach { p ->
                        Row(Modifier.fillMaxWidth().clickable { switch(p.id) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(24.dp)) { if (p.id == current) Icon(Icons.Rounded.Check, null, tint = c.accent) }
                            Spacer(Modifier.width(10.dp))
                            androidx.compose.material3.Text(p.name, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (p.id.isNotEmpty()) {
                                Icon(Icons.Rounded.Edit, "Rename", tint = c.secondaryLabel, modifier = Modifier.size(32.dp).clickable { naming = p }.padding(6.dp))
                                if (p.id != current) Icon(Icons.Rounded.Close, "Delete", tint = c.secondaryLabel, modifier = Modifier.size(32.dp).clickable { removing = p }.padding(6.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Extra profiles have their own tabs, sign-ins, history and bookmarks, kept only on this phone. Only the main profile syncs.",
                        style = AppTheme.type.footnote, color = c.secondaryLabel)
                }
            },
            confirmButton = { Text("Add Profile", style = AppTheme.type.headline, color = c.accent, modifier = Modifier.clickable { naming = Profile("new", "") }.padding(8.dp)) },
            dismissButton = { Text("Done", style = AppTheme.type.headline, color = c.secondaryLabel, modifier = Modifier.clickable { open = false }.padding(8.dp)) },
        )
    }
    naming?.let { p ->
        NameDialog(if (p.id == "new") "Add Profile" else "Rename", p.name, "Save", onDone = { name ->
            if (p.id == "new") Profiles.add(context, name) else Profiles.rename(context, p.id, name)
            profiles = Profiles.list(context)
        }) { naming = null }
    }
    removing?.let { p ->
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = c.elevated,
            title = { androidx.compose.material3.Text(p.name, style = AppTheme.type.headline, color = c.label) },
            text = { Text("Its tabs, history, bookmarks and sign-ins are deleted from this phone.", style = AppTheme.type.callout, color = c.label) },
            confirmButton = {
                Text("Delete", style = AppTheme.type.headline, color = androidx.compose.ui.graphics.Color(0xFFFF453A),
                    modifier = Modifier.clickable { Profiles.delete(context, p.id); profiles = Profiles.list(context); removing = null }.padding(8.dp))
            },
            dismissButton = { Text("Cancel", style = AppTheme.type.headline, color = c.secondaryLabel, modifier = Modifier.clickable { removing = null }.padding(8.dp)) },
        )
    }
}
