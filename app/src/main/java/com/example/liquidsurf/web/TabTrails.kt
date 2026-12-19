package com.example.liquidsurf.web

import android.content.Context
import android.os.Bundle
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/**
 * A tab's own history (the pages Back and Forward step through, with how far each was scrolled), so it is still there
 * after the app was closed. [state] is what the web engine wrote; [bouncers] are the pages of it that only redirect on,
 * which Back steps over; [at] is when it was saved.
 */
class TabTrail(val state: Map<String, ByteArray>, val bouncers: List<String>, val at: Long = System.currentTimeMillis()) {
    /** Left so long that the kept copy of the page is refreshed once it shows. */
    fun isOld(now: Long = System.currentTimeMillis()) = now - at > 30 * 60_000L || at > now + 60_000L

    fun bundle() = Bundle().also { b -> state.forEach { (k, v) -> b.putByteArray(k, v) } }

    fun bytes(): ByteArray = ByteArrayOutputStream().also { out ->
        DataOutputStream(out).run {
            writeInt(VERSION); writeLong(at)
            writeInt(state.size); state.forEach { (k, v) -> blob(k.toByteArray()); blob(v) }
            writeInt(bouncers.size); bouncers.forEach { blob(it.toByteArray()) }
        }
    }.toByteArray()

    companion object {
        private const val VERSION = 1
        private fun DataOutputStream.blob(b: ByteArray) { writeInt(b.size); write(b) }

        /** What the engine put in [b]; null when there is nothing in it, or so much that it isn't worth keeping. */
        @Suppress("DEPRECATION")
        fun of(b: Bundle, bouncers: List<String>): TabTrail? {
            val state = b.keySet().mapNotNull { k -> (b.get(k) as? ByteArray)?.let { k to it } }.toMap()
            return TabTrail(state, bouncers).takeIf { state.isNotEmpty() && state.values.sumOf { it.size } <= TabTrails.MAX_BYTES }
        }

        /** Null for a damaged file: the tab then simply loads its page. */
        fun from(bytes: ByteArray): TabTrail? = runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).run {
                fun blob(): ByteArray { val n = readInt(); require(n in 0..available()); return ByteArray(n).also { readFully(it) } }
                fun count(): Int = readInt().also { require(it in 0..10_000) }
                require(readInt() == VERSION)
                val at = readLong()
                val state = (0 until count()).associate { String(blob()) to blob() }
                TabTrail(state, (0 until count()).map { String(blob()) }, at).takeIf { state.isNotEmpty() }
            }
        }.getOrNull()
    }
}

/**
 * Where tabs' histories are kept: one file per tab, per profile, in the app's own storage on this phone (never synced,
 * never in a backup). Private tabs are never given to it.
 */
object TabTrails {
    const val MAX_BYTES = 2 * 1024 * 1024
    private val lock = Any()
    /** Not on disk yet: read from here meanwhile. */
    private val pending = HashMap<File, TabTrail>()
    private val writer = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "tab-trails").apply { isDaemon = true } }

    private fun root(context: Context) = File(context.filesDir, "tab-trails")
    private fun dir(context: Context, profile: String) = File(root(context), "p-$profile")
    private fun file(context: Context, profile: String, id: String): File? =
        id.takeIf { it.isNotEmpty() && it.all { c -> c.isLetterOrDigit() } }?.let { File(dir(context, profile), it) }

    fun save(context: Context, profile: String, id: String, trail: TabTrail) {
        val f = file(context, profile, id) ?: return
        synchronized(lock) { pending[f] = trail }
        writer.execute {
            synchronized(lock) {
                // Cleared, or replaced by a newer one, meanwhile.
                if (pending[f] !== trail) return@synchronized
                pending.remove(f)
                runCatching {
                    f.parentFile?.mkdirs()
                    val part = File(f.path + ".part")
                    part.writeBytes(trail.bytes())
                    if (!part.renameTo(f)) part.delete()
                }
            }
        }
    }

    fun load(context: Context, profile: String, id: String): TabTrail? {
        val f = file(context, profile, id) ?: return null
        return synchronized(lock) { pending[f] ?: runCatching { f.takeIf { it.exists() }?.readBytes() }.getOrNull()?.let { TabTrail.from(it) } }
    }

    /** Forgets the tabs of [profile] that are no longer open. */
    fun keepOnly(context: Context, profile: String, ids: Set<String>) = writer.execute {
        synchronized(lock) {
            val d = dir(context, profile)
            pending.keys.removeAll { it.parentFile == d && it.name !in ids }
            runCatching { d.listFiles()?.filter { it.name !in ids }?.forEach { it.delete() } }
        }
    }

    /** Forgets every tab's history (of one [profile], or of all). Done when it returns. */
    fun clear(context: Context, profile: String? = null) = synchronized(lock) {
        val d = if (profile == null) root(context) else dir(context, profile)
        pending.keys.removeAll { profile == null || it.parentFile == d }
        runCatching { d.deleteRecursively() }
        Unit
    }

    /** Waits for what is being written (tests). */
    internal fun settle() { writer.submit {}.get() }
}
