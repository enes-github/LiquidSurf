package com.example.liquidsurf.data

/** What a long job is doing, in the words the progress card shows. */
enum class Stage(val words: String) {
    // making a backup
    GATHER("Gathering your data"), PACK("Packing"), UPLOAD("Uploading backup"), WRITE("Writing the file"),
    // reading one
    DOWNLOAD("Downloading backup"), READ("Reading the file"), CHECK("Checking"),
    // bringing one back
    SYNC("Syncing first"), EXTENSIONS("Extensions"), BOOKMARKS("Bookmarks"), HISTORY("History"), REST("Start Page and highlights"),
    TABS("Opening tabs"), SETTINGS("Settings"), SEND("Sending to your account"),
    // the first sync after signing in
    RECEIVE("Getting your data"), TAKE_IN("Putting it in place"),
}

enum class JobKind { BACKUP, SAVE, READ, RESTORE, FIRST_SYNC }

/** Counted in items, or in bytes. */
enum class JobUnit { ITEMS, BYTES }

enum class JobPhase { RUNNING, DONE, FAILED }

/**
 * Where a long job is: its stages, the one under way and how much of it is done. Only made of what really happened
 * (items and bytes); while a stage's size isn't known, [unknown] says so. [fraction] never goes back, and is 1 only
 * when the job is done. No Android in it.
 */
data class JobProgress(
    val kind: JobKind,
    val stages: List<Stage>,
    /** How much of the whole each stage is. */
    private val weights: List<Float>,
    val at: Int = 0,
    val done: Long = 0L,
    val total: Long = 0L,
    val phase: JobPhase = JobPhase.RUNNING,
    val canCancel: Boolean = true,
    /** Failed: what went wrong, and whether anything had been changed by then. */
    val problem: String? = null,
    val changed: Boolean = false,
    private val reached: Float = 0f,
) {
    init { require(stages.isNotEmpty() && stages.size == weights.size) }

    val stage: Stage get() = stages[at]
    val unit: JobUnit get() = if (stage == Stage.UPLOAD || stage == Stage.DOWNLOAD || stage == Stage.READ || stage == Stage.WRITE) JobUnit.BYTES else JobUnit.ITEMS
    val unknown: Boolean get() = phase == JobPhase.RUNNING && total <= 0L
    val fraction: Float get() = if (phase == JobPhase.DONE) 1f else reached

    private fun place(at: Int, done: Long, total: Long): Float {
        val whole = weights.sum().coerceAtLeast(0.0001f)
        val part = if (total > 0L) done.toFloat() / total else 0f
        return ((weights.take(at).sum() + weights[at] * part) / whole).coerceIn(0f, ALMOST)
    }

    /** [stage] is under way with [done] of [total]. News from an earlier stage, or of less than before, is old news. */
    fun on(stage: Stage, done: Long = 0L, total: Long = 0L): JobProgress {
        val i = stages.indexOf(stage)
        if (phase != JobPhase.RUNNING || i < at) return this
        val t = total.coerceAtLeast(0L)
        val d = done.coerceIn(0L, if (t > 0L) t else Long.MAX_VALUE)
        if (i == at && d < this.done && t == this.total) return this
        return copy(at = i, done = d, total = t, reached = maxOf(reached, place(i, d, t)))
    }

    /** From here on it can't be cancelled, only finish. */
    fun committed(): JobProgress = copy(canCancel = false)

    fun finished(): JobProgress = if (phase == JobPhase.RUNNING) copy(phase = JobPhase.DONE, at = stages.lastIndex, canCancel = false) else this

    fun failed(problem: String, changed: Boolean): JobProgress =
        if (phase == JobPhase.RUNNING) copy(phase = JobPhase.FAILED, problem = problem, changed = changed, canCancel = false) else this

    companion object {
        private const val ALMOST = 0.99f
        fun of(kind: JobKind, vararg stages: Pair<Stage, Float>) = JobProgress(kind, stages.map { it.first }, stages.map { it.second.coerceAtLeast(0.01f) })
        /** Only the [stages] with something to do. */
        fun of(kind: JobKind, stages: List<Pair<Stage, Float>>) = stages.filter { it.second > 0f }.let { s -> JobProgress(kind, s.map { it.first }, s.map { it.second }) }
    }
}
