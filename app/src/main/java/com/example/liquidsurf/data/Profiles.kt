package com.example.liquidsurf.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** An extra set of browsing. The main one has the id "" and is the only one that syncs. */
data class Profile(val id: String, val name: String)

/**
 * Extra profiles keep their own tabs, sign-ins, history, bookmarks and reading list, on this phone
 * only. Settings, favorites, downloads and site rules are shared. The main profile's data stays
 * exactly where it always was.
 */
object Profiles {
    private fun main(context: Context) = context.applicationContext.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)

    fun list(context: Context): List<Profile> = runCatching {
        val a = JSONArray(main(context).getString("profiles", "[]"))
        (0 until a.length()).map { a.getJSONObject(it).let { o -> Profile(o.getString("i"), o.getString("n")) } }
    }.getOrDefault(emptyList())

    private fun save(context: Context, list: List<Profile>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("i", it.id).put("n", it.name)) }
        main(context).edit().putString("profiles", a.toString()).apply()
    }

    fun current(context: Context): String =
        main(context).getString("profile", "").orEmpty().takeIf { id -> id.isNotEmpty() && list(context).any { it.id == id } }.orEmpty()

    /** The current extra profile's name, or null in the main one. */
    fun currentName(context: Context): String? = current(context).let { id -> list(context).firstOrNull { it.id == id }?.name }

    fun add(context: Context, name: String): Profile {
        val profile = Profile(System.currentTimeMillis().toString(36), name.trim())
        save(context, list(context) + profile)
        return profile
    }

    fun rename(context: Context, id: String, name: String) =
        save(context, list(context).map { if (it.id == id) it.copy(name = name.trim()) else it })

    /** Make [id] the one to open; the screen is then rebuilt. */
    fun choose(context: Context, id: String) { main(context).edit().putString("profile", id).commit() }

    fun delete(context: Context, id: String) {
        if (id.isEmpty() || id == current(context)) return
        save(context, list(context).filterNot { it.id == id })
        context.deleteSharedPreferences(file(id))
        runCatching { HistoryDb.of(context, database(id)).replace(emptyList(), wait = true) }
        com.example.liquidsurf.web.TabTrails.clear(context, id)
        // Its sign-ins: the web engine's profile can only be removed before it is used, so at next start.
        val gone = main(context).getStringSet("profiles_gone", emptySet()).orEmpty()
        main(context).edit().putStringSet("profiles_gone", gone + id).apply()
    }

    private fun file(id: String) = "liquidsurf-profile-$id"

    /** Where a profile keeps its tabs, bookmarks and reading list. */
    fun data(context: Context, id: String): SharedPreferences =
        if (id.isEmpty()) main(context) else context.applicationContext.getSharedPreferences(file(id), Context.MODE_PRIVATE)

    fun database(id: String) = if (id.isEmpty()) "history.db" else "history-$id.db"
}
