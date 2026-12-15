package com.example.liquidsurf.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidsurf.data.PrivacyStats
import com.example.liquidsurf.ui.theme.AppTheme

/** Settings → Privacy → Privacy Report (also from the site panel): what was blocked this week and where. */
@Composable
internal fun ColumnScope.PrivacyReportPage() {
    val c = AppTheme.colors
    val lang = LocalLang.current
    val r = remember { PrivacyStats.report() }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(c.fill).padding(14.dp)) {
            androidx.compose.material3.Text(grouped(r.thisWeek), style = AppTheme.type.title1.copy(fontWeight = FontWeight.Bold), color = c.label)
            Text("blocked this week", style = AppTheme.type.caption, color = c.secondaryLabel)
        }
        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(c.fill).padding(14.dp)) {
            val ch = PrivacyStats.change(r.thisWeek, r.lastWeek)
            androidx.compose.material3.Text(
                ch?.let { (if (it > 0) "+" else if (it < 0) "−" else "") + kotlin.math.abs(it) + "%" } ?: "—",
                style = AppTheme.type.title1.copy(fontWeight = FontWeight.Bold),
                color = when { ch == null -> c.label; ch <= 0 -> Color(0xFF30D158); else -> Color(0xFFFF9F0A) },
            )
            androidx.compose.material3.Text(I18n.fmt("vs {n} last week", lang, "n" to grouped(r.lastWeek)), style = AppTheme.type.caption, color = c.secondaryLabel)
        }
    }
    GroupLabel("Last 7 Days")
    Group {
        val grow = remember { Animatable(0f) }
        LaunchedEffect(Unit) { grow.animateTo(1f, Motion.soft()) }
        val most = (r.daily.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
        val accent = c.accent
        val names = r.daily.map { (day, _) -> weekdayLetter(day, lang) }
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                val n = r.daily.size.coerceAtLeast(1)
                val gap = 8.dp.toPx()
                val w = (size.width - gap * (n - 1)) / n
                r.daily.forEachIndexed { i, (_, v) ->
                    val h = (size.height * v / most * grow.value).coerceAtLeast(if (v > 0) 3.dp.toPx() else 1.dp.toPx())
                    drawRoundRect(if (i == n - 1) accent else accent.copy(alpha = 0.55f), Offset(i * (w + gap), size.height - h), Size(w, h), CornerRadius(6.dp.toPx()))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                names.forEach { androidx.compose.material3.Text(it, fontSize = 11.sp, color = c.secondaryLabel, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            }
        }
    }
    GroupLabel("Top Trackers")
    HostList(r.topTrackers, "Nothing blocked yet")
    GroupLabel("Sites With the Most Blocked")
    HostList(r.topSites, "Nothing blocked yet")
    Note("Only counts and site names are kept, for 30 days, on this phone. Private tabs are not counted.")
    Spacer(Modifier.height(10.dp))
    Group {
        ActionRow("Clear Report", null, destructive = true) {
            Confirm.ask("Clear the Privacy Report?", "The counts of the last 30 days are deleted. Blocking goes on as before.", "Clear") { PrivacyStats.clear() }
        }
    }
}

@Composable
private fun HostList(list: List<Pair<String, Int>>, empty: String) {
    val c = AppTheme.colors
    Group {
        if (list.isEmpty()) Text(empty, style = AppTheme.type.subhead, color = c.secondaryLabel, modifier = Modifier.padding(16.dp))
        list.forEachIndexed { i, (h, n) ->
            if (i > 0) RowDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp)) {
                androidx.compose.material3.Text(h, style = AppTheme.type.callout, color = c.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                androidx.compose.material3.Text(grouped(n), style = AppTheme.type.callout, color = c.secondaryLabel)
            }
        }
    }
}

/** The weekday's first letter in the app's language, for a day written yyyymmdd. */
internal fun weekdayLetter(day: Int, lang: String): String {
    val cal = java.util.Calendar.getInstance().apply { clear(); set(day / 10000, (day / 100) % 100 - 1, day % 100) }
    val name = java.text.SimpleDateFormat("EEE", Languages.locale(lang)).format(cal.time)
    return name.take(if (lang == "tr" || lang == "de") 2 else 1).replaceFirstChar { it.uppercase(Languages.locale(lang)) }
}

/** A count with thousands separators. */
internal fun grouped(n: Int): String = String.format(java.util.Locale.getDefault(), GROUPED, n)

private const val GROUPED = "%,d"
