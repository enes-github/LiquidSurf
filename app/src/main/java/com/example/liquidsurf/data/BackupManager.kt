package com.example.liquidsurf.data

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.liquidsurf.web.Extensions
import com.example.liquidsurf.web.HiddenItems
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** The open tabs, as a backup takes and returns them; the browser's tab model is it. Main thread only. */
interface BackupTabStore {
    fun snapshot(): BackupTabs
    /** Only an empty tab (and tabs that are in [from]) is open: a new phone. */
    fun nothingElseOpen(from: BackupTabs): Boolean
    /** Returns how many tabs were opened. [inFront]: the backup's order and tab in front too. [tick]: how many are through. */
    suspend fun restore(from: BackupTabs, inFront: Boolean, tick: suspend (Int) -> Unit): Int
    /** Settings may have changed: the open pages take them on. */
    fun settingsChanged()
}

/** When a backup goes up by itself, and when an older one is offered. No Android in it. */
object BackupRules {
    const val EVERY = 22 * 3600_000L
    const val RETRY = 3600_000L

    /**
     * A new phone has next to nothing yet, and only the last few backups are kept: until its owner has restored one or
     * said no, it adds none to an account that holds backups made elsewhere ([kept], of which [mine] were made here).
     */
    fun mayAdd(kept: List<Long>, mine: Set<Long>, decided: Boolean): Boolean = decided || kept.all { it in mine }

    fun due(now: Long, last: Long, tried: Long): Boolean = (now - last >= EVERY || last > now) && (now - tried >= RETRY || tried > now)
}

/**
 * Backups: the whole browser in one file ([BackupFile]), kept on the account (a few, made about daily) or saved on the
 * phone, and bringing one back. Sync mirrors, so a deletion goes everywhere; a backup is what there was that day.
 * Extra profiles stay on the phone, so backups are of the main one ([available]).
 *
 * The work is off the main thread; only finished pieces are put into the screen's state there, a few at a time. A restore
 * that has begun is written down first ([journal]): killed half way, it is finished on the next start.
 */
class BackupManager(
    private val context: Context,
    private val library: Library,
    private val favorites: FavoritesStore,
    private val settings: AppSettings,
    private val sync: SyncManager,
    val available: Boolean = true,
) {
    // Not in Android's own backup (backup_rules.xml names what is): a new phone starts undecided.
    private val prefs = context.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }

    /** The open tabs; set by the screen that owns them. */
    var tabs: BackupTabStore? = null

    var automatic by mutableStateOf(prefs.getBoolean("auto", true)); private set
    var lastAt by mutableStateOf(prefs.getLong("last", 0L)); private set
    var failed by mutableStateOf(prefs.getBoolean("failed", false)); private set
    /** An automatic backup is going up (quietly: only said on the page). */
    var quiet by mutableStateOf(false); private set
    /** The backups on the account, newest first; null until they have been read. */
    var online by mutableStateOf<List<SyncManager.OnlineBackup>?>(null); private set
    var onlineProblem by mutableStateOf<String?>(null); private set
    /** What is going on, for the progress card; null when nothing is. Stays, done or failed, until it is closed. */
    val job = MutableStateFlow<JobProgress?>(null)
    /** An older backup to bring back, offered once after signing in on a new phone. */
    var offer by mutableStateOf<SyncManager.OnlineBackup?>(null); private set
    /** A backup that has been read and checked, waiting for "Restore". */
    var review by mutableStateOf<BackupContent?>(null); private set
    /** What the last restore did. */
    var result by mutableStateOf(Result()); private set
    /** Counts finished restores. */
    var restores by mutableIntStateOf(0); private set

    class Result(val content: BackupContent? = null, /** Tabs opened. */ val tabs: Int = 0, /** Extensions that couldn't come back. */ val missed: Int = 0)

    private var decided by mutableStateOf(prefs.getBoolean("decided", false))
    private var working: Job? = null
    private var again: (() -> Unit)? = null

    private val folder = File(context.noBackupFilesDir, "restore")
    /** A backup that was read, until it is restored or not wanted. */
    private val incoming = File(folder, "incoming.json")
    /** The backup being restored: there from before the first change until everything is in place and on the disk. */
    private val journal = File(folder, "restoring.json")
    private val journalNotes = File(folder, "restoring.txt")

    init {
        // Signed in before there were backups: this phone isn't new, its data is the account's.
        if (!prefs.contains("account")) {
            if (sync.signedIn) { decided = true; prefs.edit().putString("account", sync.account.lowercase()).putBoolean("decided", true).apply() }
            else prefs.edit().putString("account", "").apply()
        }
    }

    private var made: Set<Long>
        get() = runCatching { JSONArray(prefs.getString("made", "[]")).let { a -> (0 until a.length()).mapTo(LinkedHashSet<Long>()) { a.getLong(it) } } }.getOrDefault(emptySet())
        set(v) = prefs.edit().putString("made", JSONArray(v.toList().takeLast(30)).toString()).apply()

    /** The account holds backups from before this phone, and nobody has said yet what to do with them. */
    val waiting: Boolean get() = sync.signedIn && !decided && online.orEmpty().any { it.at !in made }

    fun updateAutomatic(on: Boolean) {
        automatic = on
        prefs.edit().putBoolean("auto", on).apply()
        if (on) tick()
    }

    private fun decide() { decided = true; offer = null; prefs.edit().putBoolean("decided", true).apply() }

    /** "Keep this phone as it is": automatic backups start. */
    fun keepThisPhone() { decide(); tick() }

    /** Closed without an answer: not asked again, and still nothing is added until it is answered in Settings. */
    fun dismissOffer() { offer = null }

    // ----------------------------------------------------------------------- one job at a time

    private val running: Boolean get() = working?.isActive == true || job.value?.phase == JobPhase.RUNNING

    private fun progress(stage: Stage, done: Long = 0L, total: Long = 0L) { job.update { it?.on(stage, done, total) } }

    /**
     * Runs [work], shown by [start]. It ends as done (or gone, when it has something else to show), or as failed, with
     * Try Again doing [retry].
     */
    private fun begin(start: JobProgress, retry: () -> Unit, work: suspend () -> Unit) {
        if (job.value?.phase == JobPhase.RUNNING) return
        again = retry
        job.value = start
        val before = working
        working = scope.launch {
            // One that was cancelled may still be letting go of the network; a quiet backup finishes first.
            before?.join()
            while (quiet) delay(100)
            try { work() } catch (e: CancellationException) { throw e } catch (e: Throwable) {
                android.util.Log.w("LiquidSurf", "Backup job failed at ${job.value?.stage}", e)
                // Once a restore has begun, some of it may be there already.
                job.update { it?.failed(words(e), changed = it.kind == JobKind.RESTORE && !it.canCancel) }
            }
        }
    }

    /** Only while nothing has been changed yet ([JobProgress.canCancel]). */
    fun cancel() {
        if (job.value?.canCancel != true) return
        working?.cancel()
        job.value = null
        incoming.delete()
        dropJournal()
    }

    fun tryAgain() { val r = again ?: return; job.value = null; r() }

    /** Closes the card of a finished job. */
    fun close() {
        if (job.value?.phase == JobPhase.RUNNING) return
        job.value = null
        result = Result()
    }

    private fun words(e: Throwable): String = when {
        e is BackupFile.Bad -> e.problem.words
        e is YilanApi.Failure && e.status == 401 -> "Sign in again to use online backups"
        e is YilanApi.Failure && e.status == 404 -> "That backup is gone"
        e is YilanApi.Failure && e.status == 429 -> "Too many tries. Wait a minute."
        e is YilanApi.Failure -> "Something went wrong. Try again."
        e is OutOfMemoryError -> "There isn't enough memory for this. Close some apps and try again"
        job.value?.stage == Stage.WRITE -> "The file couldn't be written"
        job.value?.stage == Stage.READ -> "The file couldn't be read"
        e is java.io.IOException -> "The connection was lost"
        else -> "Something went wrong. Try again."
    }

    // ----------------------------------------------------------------------- making one

    /** Everything, as it is now: lists copied on the main thread, the rest done off it. */
    internal suspend fun content(): BackupContent {
        check(available)
        val c = withContext(Dispatchers.Main) {
            val open = checkNotNull(tabs).snapshot()
            val l = library.lists()
            BackupContent(
                at = System.currentTimeMillis(), own = settings.ownSettings(), bookmarks = l.bookmarks, folders = l.folders, reading = l.reading, history = l.history,
                favorites = favorites.items.toList(), dismissed = favorites.dismissed.toList(), highlights = Highlights.all.toList(),
                watched = PageWatch.pages.map { it.url to it.title }, tabs = open,
            ) to settings.values()
        }
        return withContext(Dispatchers.IO) {
            val (scripts, extensions) = Extensions.forBackup()
            val (fit, left) = BackupFile.fitting(extensions)
            val b = c.first
            BackupContent(b.at, AppSettings.exported(c.second).toMap(), b.own, b.bookmarks, b.folders, b.reading, b.history, b.favorites, b.dismissed, b.highlights,
                HiddenItems.sites(), b.watched, scripts, fit, b.tabs, left)
        }
    }

    private suspend fun bytes(c: BackupContent): ByteArray = withContext(Dispatchers.IO) {
        BackupFile.write(c, UpdateManager.currentVersion(context), sync.deviceLabel).also { if (it.size > BackupFile.MAX_BYTES) throw BackupFile.Bad(BackupFile.Problem.TOO_BIG) }
    }

    private suspend fun upload(c: BackupContent, bytes: ByteArray, watch: (Long) -> Unit = {}) {
        val at = sync.uploadBackup(bytes, watch)
        made = made + at
        lastAt = System.currentTimeMillis(); failed = false
        prefs.edit().putLong("last", lastAt).putBoolean("failed", false).putString("hash", withContext(Dispatchers.IO) { BackupFile.fingerprint(c) }).apply()
    }

    fun backUpNow(): Unit = begin(JobProgress.of(JobKind.BACKUP, Stage.GATHER to 10f, Stage.PACK to 15f, Stage.UPLOAD to 75f), { backUpNow() }) {
        val c = content()
        progress(Stage.PACK)
        val b = bytes(c)
        progress(Stage.UPLOAD, 0L, b.size.toLong())
        upload(c, b) { progress(Stage.UPLOAD, it, b.size.toLong()) }
        load()
        result = Result(c)
        job.update { it?.finished() }
    }

    fun saveTo(file: Uri): Unit = begin(JobProgress.of(JobKind.SAVE, Stage.GATHER to 20f, Stage.PACK to 30f, Stage.WRITE to 50f), { saveTo(file) }) {
        val c = content()
        progress(Stage.PACK)
        val b = bytes(c)
        withContext(Dispatchers.IO) {
            (context.contentResolver.openOutputStream(file, "wt") ?: throw java.io.IOException("no file")).use { out ->
                var at = 0
                while (at < b.size) {
                    ensureActive()
                    val n = minOf(CHUNK, b.size - at)
                    out.write(b, at, n); at += n
                    progress(Stage.WRITE, at.toLong(), b.size.toLong())
                }
            }
        }
        result = Result(c)
        job.update { it?.finished() }
    }

    /**
     * About once a day while the browser is open, when something changed: a backup goes to the account. Quiet: what
     * goes wrong is only noted on the page.
     */
    suspend fun autoIfDue(now: Long = System.currentTimeMillis()) {
        if (!available || !automatic || !sync.signedIn || tabs == null || quiet || running || review != null || journal.exists()) return
        // Once the account's things have arrived here, not before.
        if (prefs.getString("account", "") != sync.account.lowercase() || sync.lastSync <= prefs.getLong("since", 0L)) return
        if (!BackupRules.due(now, maxOf(lastAt, prefs.getLong("checked", 0L)), prefs.getLong("tried", 0L))) return
        prefs.edit().putLong("tried", now).apply()
        quiet = true
        try {
            val kept = sync.backups()
            online = kept; onlineProblem = null
            if (!BackupRules.mayAdd(kept.map { it.at }, made, decided)) return
            val c = content()
            if (c.isEmpty) return
            val hash = withContext(Dispatchers.IO) { BackupFile.fingerprint(c) }
            // Nothing new since the last one, which is still there: looked at again tomorrow.
            if (hash == prefs.getString("hash", "") && kept.any { it.at in made }) { prefs.edit().putLong("checked", now).putBoolean("failed", false).apply(); failed = false; return }
            upload(c, bytes(c))
            runCatching { online = sync.backups() }
        } catch (e: Throwable) {
            android.util.Log.w("LiquidSurf", "Automatic backup failed", e)
            failed = true
            prefs.edit().putBoolean("failed", true).apply()
        } finally { quiet = false }
    }

    // ----------------------------------------------------------------------- the account's

    private suspend fun load() {
        if (!sync.signedIn) { online = null; return }
        try { online = sync.backups(); onlineProblem = null } catch (e: CancellationException) { throw e } catch (e: Exception) { onlineProblem = words(e) }
    }

    fun refresh() { scope.launch { load() } }

    /** Someone is signed in (at start, or just now): a different account than last time starts undecided. */
    suspend fun signedIn() {
        if (!available || !sync.signedIn) return
        val account = sync.account.lowercase()
        if (prefs.getString("account", "") != account) {
            decided = false; lastAt = 0L; failed = false; online = null; offer = null
            prefs.edit().putString("account", account).putBoolean("decided", false).putBoolean("offered", false).putLong("since", System.currentTimeMillis())
                .remove("made").remove("hash").remove("last").remove("failed").remove("checked").remove("tried").apply()
        }
        load()
        val newest = online?.firstOrNull { it.at !in made } ?: return
        if (decided || running || review != null || prefs.getBoolean("offered", false)) return
        prefs.edit().putBoolean("offered", true).apply()
        offer = newest
    }

    // In this class's own scope: leaving the screen half way doesn't count as a failed backup.
    fun onSignedIn() { scope.launch { signedIn() } }
    fun tick() { scope.launch { autoIfDue() } }

    fun signedOut() { online = null; onlineProblem = null; offer = null }

    fun remove(b: SyncManager.OnlineBackup) {
        scope.launch {
            try { sync.removeBackup(b.at) } catch (e: Exception) { onlineProblem = words(e) }
            load()
        }
    }

    // ----------------------------------------------------------------------- reading one

    /** Fetches and checks a backup from the account; [review] then shows what is in it. */
    fun open(b: SyncManager.OnlineBackup) {
        offer = null
        begin(JobProgress.of(JobKind.READ, Stage.DOWNLOAD to 70f, Stage.CHECK to 30f), { open(b) }) {
            progress(Stage.DOWNLOAD, 0L, b.size)
            receive { out -> sync.downloadBackup(b.at, out) { done, total -> progress(Stage.DOWNLOAD, done, if (total > 0) total else b.size) } }
            review = verify().let { c -> if (c.at > 0L) c else c.madeAt(b.at) }
            job.value = null
        }
    }

    fun open(file: Uri): Unit = begin(JobProgress.of(JobKind.READ, Stage.READ to 30f, Stage.CHECK to 70f), { open(file) }) {
        val size = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openAssetFileDescriptor(file, "r")?.use { it.length } }.getOrNull() ?: 0L }
        progress(Stage.READ, 0L, size)
        receive { out ->
            val input = context.contentResolver.openInputStream(file) ?: throw BackupFile.Bad(BackupFile.Problem.DAMAGED)
            input.use { from ->
                val buf = ByteArray(CHUNK)
                var n = from.read(buf); var at = 0L
                while (n >= 0) {
                    at += n
                    if (at > BackupFile.MAX_BYTES) throw BackupFile.Bad(BackupFile.Problem.TOO_BIG)
                    out.write(buf, 0, n)
                    progress(Stage.READ, at, size)
                    n = from.read(buf)
                }
            }
        }
        review = verify()
        job.value = null
    }

    private suspend fun receive(fill: suspend (java.io.OutputStream) -> Unit) = withContext(Dispatchers.IO) {
        folder.mkdirs()
        incoming.outputStream().use { fill(CancelableOutput(it) { ensureActive() }) }
    }

    /** Stops a copy at its next piece once the job is cancelled. */
    private class CancelableOutput(private val out: java.io.OutputStream, private val check: () -> Unit) : java.io.OutputStream() {
        override fun write(b: Int) { check(); out.write(b) }
        override fun write(b: ByteArray, off: Int, len: Int) { check(); out.write(b, off, len) }
    }

    private suspend fun verify(): BackupContent = withContext(Dispatchers.Default) {
        progress(Stage.CHECK)
        BackupFile.read(incoming) { done, total -> ensureActive(); progress(Stage.CHECK, done.toLong(), total.toLong()) }
    }

    fun cancelReview() { review = null; incoming.delete() }

    // ----------------------------------------------------------------------- bringing it back

    /** "Restore" on what [review] showed. */
    fun restore() {
        val c = review ?: return
        review = null
        restore(c)
    }

    private fun restore(c: BackupContent): Unit = begin(stages(c), { if (journal.exists()) resume() else restore(c) }) {
        claim()
        current = currentCoroutineContext()[Job]
        val inFront = tabs?.nothingElseOpen(c.tabs) ?: throw IllegalStateException("no tabs")
        // Written down first: from here on it is finished, also after the app was closed, unless it is cancelled in time.
        withContext(Dispatchers.IO) {
            if (!journal.exists()) {
                journalNotes.writeText("0 $inFront")
                if (!incoming.renameTo(journal)) throw java.io.IOException("journal")
            }
        }
        // What the account has first: it must not arrive in the middle, nor undo what comes back.
        if (sync.signedIn) sync.settle { stage, done, total -> if (stage == Stage.RECEIVE || stage == Stage.TAKE_IN) progress(Stage.SYNC, done, total) }
        mine()
        // Cancelling stops being possible just before the first change.
        currentCoroutineContext().ensureActive()
        job.update { it?.committed() }
        finish(c, inFront)
    }

    private fun stages(c: BackupContent): JobProgress {
        val signedIn = sync.signedIn
        val marks = c.bookmarks.size + c.reading.size
        val more = c.favorites.size + c.highlights.size + c.hidden.size + c.watched.size
        val items = marks + c.history.size + more + c.tabs.tabs.size
        return JobProgress.of(JobKind.RESTORE, listOf(
            Stage.SYNC to if (signedIn) items * 0.15f + 20f else 0f,
            Stage.EXTENSIONS to (c.scripts.size + c.extensions.size) * 20f,
            Stage.BOOKMARKS to marks.toFloat(), Stage.HISTORY to c.history.size * 0.5f, Stage.REST to more.toFloat(),
            Stage.TABS to c.tabs.tabs.size * 5f, Stage.SETTINGS to 10f,
            Stage.SEND to if (signedIn) items * 0.5f + 20f else 0f,
        ))
    }

    /** A restore the app was closed in the middle of: begun again, which ends the same (nothing is added twice). */
    fun resume() {
        claim()
        incoming.delete()
        if (!available || !journal.exists() || running) return
        scope.launch {
            // The same process, a new screen: the old one's work stops first.
            current?.takeIf { it.isActive }?.join()
            val notes = runCatching { journalNotes.readText().split(' ') }.getOrDefault(emptyList())
            val tries = notes.getOrNull(0)?.toIntOrNull() ?: 0
            val inFront = notes.getOrNull(1) == "true"
            val c = if (tries >= 3) null else withContext(Dispatchers.IO) {
                runCatching { journalNotes.writeText("${tries + 1} $inFront"); BackupFile.read(journal) }.getOrNull()
            }
            // It can't be read, or closed the app again and again: let go of it, what is here is whole either way.
            if (c == null) { dropJournal(); return@launch }
            begin(stages(c).committed(), ::resume) { finish(c, inFront) }
        }
    }

    private fun dropJournal() { journal.delete(); journalNotes.delete() }

    private suspend fun finish(c: BackupContent, inFront: Boolean) {
        current = currentCoroutineContext()[Job]
        withContext(NonCancellable) {
            val done = putInPlace(c, inFront)
            withContext(Dispatchers.IO) { library.flush(); dropJournal() }
            decide()
            result = done
            restores++
            // Put in place and kept; if the account can't be reached now, the next sync sends it.
            if (sync.signedIn) sync.send { stage, n, total -> if (stage == Stage.SEND) progress(Stage.SEND, n, total) }
            job.update { it?.finished() }
        }
    }

    /**
     * Puts [c] in place. Already checked; lists are joined with what is here, settings become the backup's, tabs open
     * beside the open ones. Doing it twice is the same as doing it once.
     */
    internal suspend fun putInPlace(c: BackupContent, inFront: Boolean): Result {
        val store = checkNotNull(tabs)
        // An older deletion on the account must not take these away again.
        withContext(Dispatchers.Default) { sync.expect(recordIds(c)) }

        // Extensions: their files are written off the main thread, the pages hear of them once.
        var missed = 0
        val all = c.scripts.size + c.extensions.size
        if (all > 0) {
            progress(Stage.EXTENSIONS, 0L, all.toLong())
            val (scripts, extensions) = withContext(Dispatchers.IO) {
                var n = 0L
                c.scripts.mapNotNull { runCatching { Extensions.restoreScript(it) }.getOrNull().also { progress(Stage.EXTENSIONS, ++n, all.toLong()) } } to
                    c.extensions.mapNotNull { runCatching { Extensions.restoreExtension(it) }.getOrNull().also { progress(Stage.EXTENSIONS, ++n, all.toLong()) } }
            }
            missed = all - scripts.size - extensions.size
            withContext(Dispatchers.Main) { Extensions.restored(scripts, extensions) }
        }
        mine()
        val opened = sync.undisturbed {
            // Bookmarks and history: joined off the main thread, then swapped in (again, if you changed something meanwhile).
            val marks = (c.bookmarks.size + c.reading.size).toLong()
            var tries = 0
            while (true) {
                val base = withContext(Dispatchers.Main) { library.lists() }
                val plan = withContext(Dispatchers.Default) {
                    LibraryMerge.backup(base, c) { stage, n -> progress(stage, n.toLong(), if (stage == Stage.BOOKMARKS) marks else c.history.size.toLong()) }
                }
                if (withContext(Dispatchers.Main) { library.adopt(plan) }) break
                if (++tries > 10) { withContext(Dispatchers.Main) { library.adopt(LibraryMerge.backup(library.lists(), c)) }; break }
            }
            mine()
            val more = (c.favorites.size + c.highlights.size + c.hidden.size + c.watched.size).toLong()
            withContext(Dispatchers.Main) {
                progress(Stage.REST, 0L, more)
                favorites.restoreBackup(c.favorites, c.dismissed)
                yield()
                Highlights.restoreBackup(c.highlights)
                progress(Stage.REST, (c.favorites.size + c.highlights.size).toLong(), more)
                yield()
                HiddenItems.restoreBackup(c.hidden)
                settings.restoreOwn(c.own)
                c.watched.forEach { (u, t) -> PageWatch.add(context, u, t) }
                progress(Stage.REST, more, more)
                yield()
                val total = c.tabs.tabs.size.toLong()
                progress(Stage.TABS, 0L, total)
                val n = store.restore(c.tabs, inFront) { progress(Stage.TABS, it.toLong(), total); yield(); mine() }
                // Last: the language and colours change under the card only once the rest is there.
                progress(Stage.SETTINGS, 0L, 1L)
                settings.applySync(c.settings.map { (k, v) -> JSONObject().put("key", k).put("value", v) })
                store.settingsChanged()
                progress(Stage.SETTINGS, 1L, 1L)
                n
            }
        }
        return Result(c, opened, missed)
    }

    /** This screen's manager does the restoring from now on. */
    internal fun claim() { owner = this }
    private fun mine() { if (owner !== this) throw CancellationException("another screen finishes this") }

    /** What [c] holds, as the account files it. */
    private fun recordIds(c: BackupContent): List<String> = buildList {
        c.bookmarks.forEach { add(SyncRules.id("ls.bookmark", SyncRules.hash(it.url))) }
        c.reading.forEach { add(SyncRules.id("ls.reading", SyncRules.hash(it.url))) }
        c.history.forEach { add(SyncRules.id("ls.history", SyncRules.hash("${it.url}|${it.time}"))) }
        c.favorites.forEach { add(SyncRules.id("ls.favorite", SyncRules.hash(it.url + "|" + it.name))) }
        c.dismissed.forEach { add(SyncRules.id("ls.favorite", "x" + SyncRules.hash(it))) }
        c.highlights.forEach { add(SyncRules.id(Highlights.KIND, it.id)) }
        c.settings.keys.forEach { add(SyncRules.id("ls.setting", it)) }
        c.tabs.groups.forEach { g -> g.shareId?.let { add(SyncRules.id(SharedTabs.GROUP, it)) } }
        c.tabs.tabs.forEach { t -> if (t.pinned && t.groupId == null) t.shareId?.let { add(SyncRules.id(SharedTabs.PIN, it)) } }
    }

    private companion object {
        const val CHUNK = 64 * 1024
        /** Who restores in this process: after the screen was rebuilt, only the new one. */
        @Volatile var owner: BackupManager? = null
        @Volatile var current: Job? = null
    }
}
