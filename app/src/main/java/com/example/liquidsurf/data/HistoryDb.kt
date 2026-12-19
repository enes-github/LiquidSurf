package com.example.liquidsurf.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.concurrent.Executors

/**
 * Where history is kept. A visit adds one row instead of rewriting the whole list, and the writing
 * happens off the main thread, in order. Reads go through the same queue, so they see every write.
 */
class HistoryDb private constructor(context: Context, name: String) : SQLiteOpenHelper(context, name, null, 1) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.disableWriteAheadLogging()      // one self-contained file, for Android's backup
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE visits (url TEXT NOT NULL, title TEXT NOT NULL, time INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX visits_time ON visits (time)")
    }

    override fun onUpgrade(db: SQLiteDatabase, from: Int, to: Int) = Unit

    /** Newest first. */
    fun load(): List<HistoryEntry> = queue.submit<List<HistoryEntry>> {
        val out = ArrayList<HistoryEntry>()
        readableDatabase.rawQuery("SELECT url, title, time FROM visits ORDER BY time DESC, rowid DESC LIMIT $HISTORY_CAP", null).use {
            while (it.moveToNext()) out += HistoryEntry(it.getString(0), it.getString(1), it.getLong(2))
        }
        out
    }.get()

    fun add(visit: HistoryEntry) = write {
        insert(it, visit)
        it.execSQL("DELETE FROM visits WHERE rowid NOT IN (SELECT rowid FROM visits ORDER BY time DESC, rowid DESC LIMIT $HISTORY_CAP)")
    }

    fun remove(visit: HistoryEntry) = write {
        it.delete("visits", "url = ? AND time = ?", arrayOf(visit.url, visit.time.toString()))
    }

    /** For changes to many at once. Returns false if it couldn't be written. */
    fun replace(visits: List<HistoryEntry>, wait: Boolean = false): Boolean {
        val copy = ArrayList(visits)
        val job = write { db ->
            db.delete("visits", null, null)
            // Oldest first, so rows with the same time keep their order.
            for (i in copy.indices.reversed()) insert(db, copy[i])
        }
        return !wait || job.get()
    }

    /** Returns once every write asked for so far has been made. */
    fun settle() { queue.submit {}.get() }

    private fun insert(db: SQLiteDatabase, v: HistoryEntry) {
        db.insertOrThrow("visits", null, ContentValues().apply { put("url", v.url); put("title", v.title); put("time", v.time) })
    }

    private fun write(block: (SQLiteDatabase) -> Unit) = queue.submit<Boolean> {
        runCatching {
            val db = writableDatabase
            db.beginTransaction()
            try { block(db); db.setTransactionSuccessful() } finally { db.endTransaction() }
        }.isSuccess
    }

    companion object {
        private val queue = Executors.newSingleThreadExecutor()
        private val open = HashMap<String, HistoryDb>()

        @Synchronized
        fun of(context: Context, name: String = "history.db"): HistoryDb =
            open.getOrPut(name) { HistoryDb(context.applicationContext, name) }
    }
}
