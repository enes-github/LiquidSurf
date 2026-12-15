package com.example.liquidsurf.data

import java.security.MessageDigest

/**
 * How this device decides what to send and what to accept, with no Android in it.
 *
 * The app keeps a "shadow": what each record looked like when it was last in step with the server.
 * Comparing today's data with the shadow shows what changed here, so no screen has to report edits.
 */
object SyncRules {
    /** A record as this device has it now. [time] matters only for history. */
    data class Local(val hash: String, val time: Long = 0L)

    data class Shadow(val hash: String, val time: Long = 0L)

    fun id(kind: String, key: String) = "$kind\n$key"
    fun kindOf(id: String) = id.substringBefore('\n')
    fun keyOf(id: String) = id.substringAfter('\n')

    fun hash(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(16).joinToString("") { "%02x".format(it) }

    /** Kinds where something missing here means the user removed it. */
    private val removable = setOf("ls.bookmark", "ls.reading", "ls.history", "ls.favorite", "ls.pin", "ls.group", "ls.password", "ls.highlight")

    /**
     * Should a record from the server replace what is here? Yes unless this device changed it
     * since the last sync (then ours is newer and goes up). On first contact the server wins,
     * so a fresh install doesn't push its defaults over your settings.
     */
    fun accepts(local: Local?, shadow: Shadow?): Boolean = when {
        shadow == null -> true
        local == null -> false              // removed here, not yet sent
        else -> local.hash == shadow.hash   // untouched here
    }

    data class Changes(val send: List<String>, val remove: List<String>, val forget: List<String>)

    /**
     * What to upload. [historyFloor] is the oldest visit still kept here when the history is full:
     * older entries fell off the end rather than being deleted, so they stay on the server.
     */
    fun changes(local: Map<String, Local>, shadow: Map<String, Shadow>, historyFloor: Long): Changes {
        val send = local.filter { (id, record) -> shadow[id]?.hash != record.hash }.keys.toList()
        val remove = ArrayList<String>()
        val forget = ArrayList<String>()
        for ((id, was) in shadow) {
            if (id in local || kindOf(id) !in removable) continue
            if (kindOf(id) == "ls.history" && was.time < historyFloor) forget += id else remove += id
        }
        return Changes(send, remove, forget)
    }
}
