package com.example.liquidsurf.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.PageWatch
import com.example.liquidsurf.ui.theme.AppTheme
import kotlinx.coroutines.launch

/** Settings → Tabs & Links → Watched Pages: the pages you're told about when they change, how often, Check Now. */
@Composable
internal fun ColumnScope.WatchedPagesPage() {
    val c = AppTheme.colors
    val context = LocalContext.current
    val lang = LocalLang.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { PageWatch.load(context) }
    var checking by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    GroupLabel(I18n.fmt("Pages · {n} of {max}", lang, "n" to PageWatch.pages.size, "max" to PageWatch.LIMIT))
    Group {
        if (PageWatch.pages.isEmpty()) {
            Text("No pages yet. Open a page, then choose “Tell Me When This Page Changes” in the menu.", style = AppTheme.type.subhead,
                color = c.secondaryLabel, modifier = Modifier.padding(16.dp))
        }
        PageWatch.pages.forEachIndexed { i, p ->
            if (i > 0) RowDivider()
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                SiteIcon(p.url, Modifier.size(28.dp), corner = 7.dp, iconPadding = 3.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    androidx.compose.material3.Text(p.title, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    androidx.compose.material3.Text(
                        when {
                            p.needsSignIn -> I18n.tr("Needs a sign-in, skipped", lang)
                            p.changedAt > 0 -> I18n.fmt("Changed {time}", lang, "time" to relativeTime(p.changedAt, now, lang))
                            p.checkedAt > 0 -> I18n.fmt("No change · checked {time}", lang, "time" to relativeTime(p.checkedAt, now, lang))
                            else -> I18n.tr("Not checked yet", lang)
                        },
                        style = AppTheme.type.caption, color = c.secondaryLabel, maxLines = 1,
                    )
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape).clickable {
                        Confirm.ask(I18n.tr("Stop Watching?", lang), p.title, "Stop") { PageWatch.remove(context, p.url) }
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, "Stop Watching", tint = c.secondaryLabel, modifier = Modifier.size(18.dp)) }
            }
        }
    }
    GroupLabel("Check Every")
    Group {
        var hours by remember { mutableStateOf(PageWatch.hours(context)) }
        Box(Modifier.padding(12.dp)) {
            SegmentedControl(PageWatch.INTERVALS.map { I18n.fmt("{n} h", lang, "n" to it) }, PageWatch.INTERVALS.indexOf(hours).coerceAtLeast(0)) {
                hours = PageWatch.INTERVALS[it]; PageWatch.setHours(context, hours)
            }
        }
    }
    if (PageWatch.pages.isNotEmpty()) {
        Spacer(Modifier.padding(top = 10.dp))
        Group {
            ActionRow(if (checking) "Checking…" else "Check Now", null) {
                if (!checking) { checking = true; scope.launch { PageWatch.checkAll(context); checking = false } }
            }
        }
    }
    Note("Pages are looked at in the background, without your sign-ins; pages that need one are skipped. You get a notification that opens the page when its text changes.")
}
