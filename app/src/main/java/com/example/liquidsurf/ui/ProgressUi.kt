package com.example.liquidsurf.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.data.BackupFile
import com.example.liquidsurf.data.BackupManager
import com.example.liquidsurf.data.JobKind
import com.example.liquidsurf.data.JobPhase
import com.example.liquidsurf.data.JobProgress
import com.example.liquidsurf.data.JobUnit
import com.example.liquidsurf.data.Stage
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.theme.AppTheme

private val Red = Color(0xFFFF453A)
private val Green = Color(0xFF30D158)

/** 1000 as the app's language writes it. */
internal fun grouped(n: Long, lang: String): String = "%,d".format(Languages.locale(lang), n)

/** "240 of 1,000", "1.2 of 3.4 MB", "1,240" while the total isn't known; empty when there is nothing to count. */
internal fun jobCount(j: JobProgress, lang: String): String {
    val locale = Languages.locale(lang)
    fun n(v: Long) = grouped(v, lang)
    if (j.unit == JobUnit.BYTES) {
        val whole = maxOf(j.total, j.done)
        if (whole <= 0L) return ""
        val mega = whole >= 1024 * 1024
        fun size(v: Long) = if (mega) "%.1f".format(locale, v / 1048576.0) else n((v + 1023) / 1024)
        val unit = if (mega) " MB" else " KB"
        return if (j.total > 0L) I18n.fmt("{n} of {m}", lang, "n" to size(j.done), "m" to size(j.total)) + unit else size(j.done) + unit
    }
    return when {
        // One of one says nothing.
        j.total > 1L -> I18n.fmt("{n} of {m}", lang, "n" to n(j.done), "m" to n(j.total))
        j.total == 0L && j.done > 1L -> n(j.done)
        else -> ""
    }
}

/** The bar: filled with what is really done, gliding to each new amount; a travelling light while the size is unknown. */
@Composable
internal fun JobBar(j: JobProgress, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    val to = j.fraction
    // A spring keeps its speed when the target moves; a tween started again with every item and fell far behind the percentage.
    val shown by animateFloatAsState(to, if (Motion.enabled) androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 260f, visibilityThreshold = 0.001f) else androidx.compose.animation.core.snap(), label = "jobBar")
    val fill = if (j.phase == JobPhase.FAILED) Red else c.accent
    val track = if (c.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    val moving = j.unknown && Motion.enabled
    val glide = if (moving) rememberInfiniteTransition(label = "jobGlide").animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "glide") else null
    val step = I18n.tr(j.stage.words, lang)
    Box(
        modifier.fillMaxWidth().height(height)
            .clearAndSetSemantics {
                contentDescription = step
                progressBarRangeInfo = if (j.unknown) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(to, 0f..1f)
            }
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(track, cornerRadius = r)
                val w = size.width * shown.coerceIn(0f, 1f)
                if (w > 0f) drawRoundRect(Brush.horizontalGradient(listOf(lerp(fill, Color.White, 0.22f), fill)), size = Size(maxOf(w, size.height), size.height), cornerRadius = r)
                glide?.value?.let { g ->
                    // Only over the part that isn't done yet, so it never looks like progress.
                    val len = size.width * 0.22f
                    val x = w + (size.width - w + len) * g - len
                    val from = maxOf(x, w); val end = minOf(x + len, size.width)
                    if (end > from) drawRoundRect(
                        Brush.horizontalGradient(0f to fill.copy(alpha = 0f), 0.5f to fill.copy(alpha = 0.5f), 1f to fill.copy(alpha = 0f), startX = x, endX = x + len),
                        topLeft = Offset(from, 0f), size = Size(end - from, size.height), cornerRadius = r,
                    )
                }
            },
    )
}

/** The calm picture at the top: the job's sign breathing on a tinted disc; a tick or a mark once it has ended. */
@Composable
private fun JobSign(j: JobProgress, size: Dp = 64.dp) {
    val c = AppTheme.colors
    val running = j.phase == JobPhase.RUNNING
    val tint = when (j.phase) { JobPhase.RUNNING -> c.accent; JobPhase.DONE -> Green; JobPhase.FAILED -> Red }
    val breath = if (running && Motion.enabled) rememberInfiniteTransition(label = "jobSign").animateFloat(0f, 1f,
        infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath") else null
    var arrived by remember(j.phase) { mutableStateOf(running) }
    LaunchedEffect(j.phase) { arrived = true }
    val pop by animateFloatAsState(if (arrived) 1f else 0.6f, Motion.bouncy(), label = "jobPop")
    Box(
        Modifier.size(size).clearAndSetSemantics {}
            .drawBehind {
                val b = breath?.value ?: 0f
                drawCircle(tint.copy(alpha = 0.10f * (1f - b)), radius = this.size.minDimension / 2 * (1f + 0.16f * b))
                drawCircle(tint.copy(alpha = 0.16f))
            },
        contentAlignment = Alignment.Center,
    ) {
        val sign = when (j.phase) {
            JobPhase.DONE -> Icons.Rounded.Check
            JobPhase.FAILED -> Icons.Rounded.PriorityHigh
            else -> when (j.kind) {
                JobKind.BACKUP -> Icons.Rounded.CloudUpload
                JobKind.READ -> Icons.Rounded.CloudDownload
                JobKind.FIRST_SYNC -> Icons.Rounded.Sync
                JobKind.RESTORE, JobKind.SAVE -> Icons.Rounded.SettingsBackupRestore
            }
        }
        androidx.compose.material3.Icon(sign, null, tint = tint, modifier = Modifier.size(size * 0.5f).graphicsLayer {
            val b = breath?.value ?: 0f
            translationY = (b - 0.5f) * 3.dp.toPx()
            scaleX = pop; scaleY = pop
        })
    }
}

/** One step: a tick when done, a moving dot while under way, an empty ring before. */
@Composable
private fun StepRow(j: JobProgress, i: Int) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    val done = i < j.at || j.phase == JobPhase.DONE
    val now = i == j.at && !done
    val stopped = now && j.phase == JobPhase.FAILED
    val ticked by animateFloatAsState(if (done) 1f else 0f, Motion.bouncy(), label = "tick")
    val pulse = if (now && !stopped && Motion.enabled) rememberInfiniteTransition(label = "step").animateFloat(0.45f, 1f, infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse") else null
    val color = when { stopped -> Red; done || now -> c.label; else -> c.tertiaryLabel }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp).drawBehind {
            val r = this.size.minDimension / 2
            val ring = 1.5.dp.toPx()
            when {
                done -> drawCircle(c.accent, radius = r * ticked.coerceAtLeast(0.2f))
                now -> {
                    drawCircle((if (stopped) Red else c.accent).copy(alpha = 0.35f), radius = r - ring / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(ring))
                    drawCircle(if (stopped) Red else c.accent, radius = r * 0.42f * (pulse?.value ?: 1f))
                }
                else -> drawCircle(c.tertiaryLabel.copy(alpha = 0.6f), radius = r - ring / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(ring))
            }
        }, contentAlignment = Alignment.Center) {
            if (done) Icon(Icons.Rounded.Check, "Done", tint = Color.White, modifier = Modifier.size(12.dp).graphicsLayer { scaleX = ticked; scaleY = ticked })
        }
        Spacer(Modifier.width(10.dp))
        androidx.compose.material3.Text(I18n.tr(j.stages[i].words, lang), style = AppTheme.type.subhead, color = color, modifier = Modifier.weight(1f))
        if (now && !stopped) {
            val count = jobCount(j, lang)
            if (count.isNotEmpty()) androidx.compose.material3.Text(count, style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1)
        }
    }
}

private fun title(j: JobProgress): String = when (j.phase) {
    JobPhase.FAILED -> "That Didn't Work"
    JobPhase.DONE -> when (j.kind) { JobKind.RESTORE -> "Backup Restored"; JobKind.SAVE -> "Backup Saved"; else -> "Backup Made" }
    JobPhase.RUNNING -> when (j.kind) { JobKind.RESTORE -> "Restoring Your Backup"; JobKind.READ -> "Getting the Backup"; else -> "Backing Up" }
}

/**
 * A long job in a glass card over whatever is on screen: what it is doing, how far it is, the steps ticked off, then
 * how it ended. While it runs, only its own button closes it.
 */
@Composable
internal fun JobCard(job: JobProgress?, result: BackupManager.Result, backdrop: GlassBackdrop, flat: Color?, onCancel: () -> Unit, onClose: () -> Unit, onRetry: () -> Unit, onShowTabs: () -> Unit) {
    val j = latestNonNull(job)
    // Taps outside do nothing: neither a restore nor the news of how it went goes by accident.
    PopScrim(job != null, onDismiss = { if (job != null && job.phase != JobPhase.RUNNING) onClose() }) {
        if (j == null) return@PopScrim
        val wide = isLandscape()
        // As dim behind it as behind the app's other questions: this one stays a while.
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.26f)))
        Box(Modifier.align(Alignment.Center).safeDrawingPadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
            Column(
                Modifier.widthIn(max = if (wide) 620.dp else 420.dp).fillMaxWidth().popCard(backdrop, 28.dp, TransformOrigin.Center, flat)
                    .animateContentSize(Motion.standard()).verticalScroll(rememberScrollState()).padding(20.dp),
            ) {
                if (wide && j.phase == JobPhase.RUNNING) Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f)) { Head(j); Spacer(Modifier.height(16.dp)); Foot(j, result, onCancel, onClose, onRetry, onShowTabs) }
                    Column(Modifier.weight(1f)) { j.stages.indices.forEach { StepRow(j, it) } }
                } else {
                    Head(j)
                    Spacer(Modifier.height(14.dp))
                    if (j.phase == JobPhase.DONE) Summary(j, result) else j.stages.indices.forEach { StepRow(j, it) }
                    Spacer(Modifier.height(16.dp))
                    Foot(j, result, onCancel, onClose, onRetry, onShowTabs)
                }
            }
        }
    }
}

@Composable
private fun Head(j: JobProgress) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        JobSign(j)
        Spacer(Modifier.height(12.dp))
        Text(title(j), style = AppTheme.type.title3.copy(textAlign = TextAlign.Center), color = c.label, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (j.phase == JobPhase.FAILED) {
            Spacer(Modifier.height(4.dp))
            androidx.compose.material3.Text(I18n.tr(j.problem.orEmpty(), lang) + ".".takeIf { j.problem?.lastOrNull()?.isLetterOrDigit() == true }.orEmpty(),
                style = AppTheme.type.subhead.copy(textAlign = TextAlign.Center), color = c.label)
            // The reader's own words already say so for a damaged file.
            if (j.changed) Text("Some of it may be back already. Try Again finishes it, and nothing comes back twice.", style = AppTheme.type.footnote.copy(textAlign = TextAlign.Center), color = c.secondaryLabel)
            else if (j.kind == JobKind.READ || j.kind == JobKind.RESTORE) Text("Nothing on this phone was changed.", style = AppTheme.type.footnote.copy(textAlign = TextAlign.Center), color = c.secondaryLabel)
        }
        if (j.phase != JobPhase.DONE) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                JobBar(j, Modifier.weight(1f))
                // Its place is kept while the size isn't known, so the bar doesn't jump.
                androidx.compose.material3.Text(percent(j, lang), style = AppTheme.type.footnote.copy(textAlign = TextAlign.End), color = c.secondaryLabel, maxLines = 1,
                    modifier = Modifier.width(48.dp).clearAndSetSemantics {})
            }
        }
    }
}

internal fun percent(j: JobProgress, lang: String): String {
    val n = (j.fraction * 100).toInt()
    return when (lang) { "tr" -> "%$n"; "de", "es" -> "$n %"; else -> "$n%" }
}

/** What came back, or what is in the backup just made. */
@Composable
private fun Summary(j: JobProgress, r: BackupManager.Result) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        r.content?.let { b ->
            backupCounts(b).forEach { (label, n) ->
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Text(label, style = AppTheme.type.subhead, color = c.label, modifier = Modifier.weight(1f).padding(end = 12.dp))
                    androidx.compose.material3.Text(grouped(n.toLong(), lang), style = AppTheme.type.subhead, color = c.secondaryLabel)
                }
            }
        }
        val note = when {
            j.kind == JobKind.RESTORE && r.tabs > 0 -> "Tabs load when you open them."
            j.kind == JobKind.BACKUP -> "It is on your account, ready for a new phone."
            j.kind == JobKind.SAVE -> "Anyone who has the file can read what is in it."
            else -> null
        }
        if (note != null) Text(note, style = AppTheme.type.footnote, color = c.secondaryLabel, modifier = Modifier.padding(top = 4.dp))
        val missed = r.missed + (if (j.kind != JobKind.RESTORE) r.content?.leftOut?.size ?: 0 else 0)
        if (missed > 0) androidx.compose.material3.Text(
            I18n.trf(if (j.kind == JobKind.RESTORE) "Extensions that couldn't come back: {n}" else "Extensions too big for the backup: {n}", lang, missed),
            style = AppTheme.type.footnote, color = Color(0xFFFF9F0A),
        )
    }
}

@Composable
private fun Foot(j: JobProgress, r: BackupManager.Result, onCancel: () -> Unit, onClose: () -> Unit, onRetry: () -> Unit, onShowTabs: () -> Unit) {
    val c = AppTheme.colors
    val full = Modifier.fillMaxWidth()
    when (j.phase) {
        JobPhase.RUNNING ->
            if (j.canCancel) DialogButton("Cancel", filled = false, tint = c.label, modifier = full, onClick = onCancel)
            else Text("Finishing. This goes on even if you leave LiquidSurf for a moment.", style = AppTheme.type.footnote.copy(textAlign = TextAlign.Center), color = c.secondaryLabel, modifier = full)
        JobPhase.DONE -> Row(full, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (j.kind == JobKind.RESTORE && r.tabs > 0) DialogButton("Show Tabs", filled = false, tint = c.label, modifier = Modifier.weight(1f)) { onClose(); onShowTabs() }
            DialogButton("Done", filled = true, tint = c.accent, modifier = Modifier.weight(1f), onClick = onClose)
        }
        JobPhase.FAILED ->
            // A file that isn't a backup won't be one the second time.
            if (!j.changed && BackupFile.Problem.entries.any { it.words == j.problem }) DialogButton("OK", filled = true, tint = c.accent, modifier = full, onClick = onClose)
            else Row(full, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogButton("Close", filled = false, tint = c.label, modifier = Modifier.weight(1f), onClick = onClose)
                DialogButton("Try Again", filled = true, tint = c.accent, modifier = Modifier.weight(1f), onClick = onRetry)
            }
    }
}

/** The same in a row of the account page: the first sync after signing in. Goes away a moment after it is done. */
@Composable
internal fun FirstSyncCard(job: JobProgress, onSeen: () -> Unit) {
    val c = AppTheme.colors
    val lang = LocalLang.current
    LaunchedEffect(job.phase) { if (job.phase != JobPhase.RUNNING) { kotlinx.coroutines.delay(2500); onSeen() } }
    Group {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            JobSign(job, 40.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Text(when (job.phase) { JobPhase.DONE -> "Everything Is in Step"; JobPhase.FAILED -> job.problem ?: "Sync failed"; else -> job.stage.words },
                        style = AppTheme.type.subhead, color = c.label, modifier = Modifier.weight(1f))
                    if (job.phase == JobPhase.RUNNING) androidx.compose.material3.Text(jobCount(job, lang), style = AppTheme.type.footnote, color = c.secondaryLabel, maxLines = 1)
                }
                Spacer(Modifier.height(8.dp))
                JobBar(job, height = 6.dp)
            }
        }
    }
}

/** A small turning sign beside the sync status, only while a sync takes long enough to notice. */
@Composable
internal fun SyncSpinner(active: Boolean, size: Dp = 16.dp) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(active) { if (active) { kotlinx.coroutines.delay(250); slow = true } else slow = false }
    AnimatedVisibility(slow, enter = fadeIn(Motion.quick()), exit = fadeOut(Motion.standard())) {
        val turn = if (Motion.enabled) rememberInfiniteTransition(label = "syncing").animateFloat(0f, -360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "turn") else null
        Icon(Icons.Rounded.Sync, "Syncing…", tint = AppTheme.colors.accent, modifier = Modifier.size(size).graphicsLayer { rotationZ = turn?.value ?: 0f })
    }
}
