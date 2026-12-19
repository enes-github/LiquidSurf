package com.example.liquidsurf.data

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** One saved sign-in. [host] is what it is matched on; [url] is only for opening the site. */
data class SavedLogin(
    val id: String,
    val host: String,
    val url: String,
    val name: String,
    val username: String,
    val password: String,
    val note: String = "",
    val saved: Long = System.currentTimeMillis(),
    val used: Long = 0L,
)

/** What an import did. */
data class PasswordImport(val added: Int, val updated: Int, val skipped: Int) {
    val count: Int get() = added + updated
}

/**
 * The browser's own password manager. Everything is kept in one file, sealed with a key that lives in
 * the Android Keystore and never leaves it: copying the file off the phone gives nothing readable.
 * It leaves the phone only sealed, when password sync is on (SyncManager); nothing but this app reads it.
 */
object PasswordStore {
    private const val ALIAS = "liquidsurf-passwords"
    private const val FILE = "passwords.sealed"

    /** What the screens show; changes when anything is saved, deleted or imported. */
    val logins = mutableStateListOf<SavedLogin>()
    private var loaded = false

    /** Counts changes made on this phone (saved, updated, deleted, imported; not what sync brought): the screen syncs after one. */
    val edits = kotlinx.coroutines.flow.MutableStateFlow(0)
    private fun edited() = edits.update { it + 1 }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE)

    @Synchronized
    fun ensure(context: Context) {
        if (loaded) return
        loaded = true
        val f = file(context)
        if (!f.exists()) return
        runCatching {
            val raw = f.readBytes()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
            val array = JSONArray(String(cipher.doFinal(raw, 12, raw.size - 12)))
            logins.clear()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                logins += SavedLogin(
                    o.getString("id"), o.getString("host"), o.optString("url"), o.optString("name"),
                    o.optString("username"), o.getString("password"), o.optString("note"), o.optLong("saved"), o.optLong("used"),
                )
            }
        }
    }

    @Synchronized
    private fun write(context: Context) {
        // Never over a file that was not read first: the list in memory would be empty, not the real one.
        if (!loaded) { android.util.Log.w("LiquidSurf", "Passwords not written: the file was not read first"); return }
        val array = JSONArray()
        logins.forEach {
            array.put(
                JSONObject().put("id", it.id).put("host", it.host).put("url", it.url).put("name", it.name).put("username", it.username)
                    .put("password", it.password).put("note", it.note).put("saved", it.saved).put("used", it.used),
            )
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.iv + cipher.doFinal(array.toString().toByteArray())
        val f = file(context)
        val tmp = File(f.parentFile, "$FILE.tmp")
        tmp.writeBytes(sealed)
        tmp.renameTo(f)
    }

    /** Tests only: lets plain-http pages count, which no real page should. */
    @Volatile var plainHttpToo = false

    /**
     * The exact site of a secure (https) address, without "www.": what logins are matched on, as on the desktop.
     * A page that isn't https, or another sub-domain, gets nothing filled.
     */
    fun hostOf(url: String): String? {
        val text = url.trim()
        val secure = text.startsWith("https://", true) || "://" !in text || (plainHttpToo && text.startsWith("http://", true))
        if (!secure) return null
        // Without "://", something like "javascript:…" is a scheme, not a site ("example.com:8443" is a site).
        if ("://" !in text && Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:(?!\\d)").containsMatchIn(text)) return null
        // Read as the engine reads it: user info and port dropped, punycode, no trailing dot.
        val host = com.example.liquidsurf.web.hostOfUrl(if ("://" in text) text else "https://$text") ?: return null
        return siteKey(host).takeIf { it.isNotEmpty() && "." in it }
    }

    /** What logins are filed and looked up under: the host without "www.", as [hostOf] gives it. */
    private fun siteKey(host: String) = (com.example.liquidsurf.web.normalizeHost(host) ?: host.lowercase()).removePrefix("www.")

    /** Logins for a page, the one used last first (that is the one filled in by itself). */
    fun forHost(context: Context, pageHost: String?): List<SavedLogin> {
        ensure(context)
        val host = pageHost?.let(::siteKey)?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return ordered(logins.filter { it.host == host })
    }

    /**
     * Several logins for one site: the one used last first, then the others by when they were saved.
     * Filling a login marks it used (on this phone only: "used" is not synced), so it moves to the top.
     */
    fun ordered(list: List<SavedLogin>): List<SavedLogin> =
        list.sortedWith(compareByDescending<SavedLogin> { it.used }.thenByDescending { it.saved })

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("passwords", Context.MODE_PRIVATE)

    /** Sites the visitor said never to offer saving for. */
    fun isNever(context: Context, host: String) = host in neverSites(context)
    fun neverSites(context: Context): Set<String> = prefs(context).getStringSet("never", emptySet()) ?: emptySet()
    fun never(context: Context, host: String) { prefs(context).edit().putStringSet("never", neverSites(context) + host).apply() }
    fun offerEverywhereAgain(context: Context) { prefs(context).edit().remove("never").apply() }

    /** A new password that is long and mixed, with the look-alike characters left out. */
    fun generate(): String {
        val sets = listOf("ABCDEFGHJKLMNPQRSTUVWXYZ", "abcdefghijkmnopqrstuvwxyz", "23456789", "-_!@#$%")
        val random = java.security.SecureRandom()
        val all = sets.joinToString("")
        val out = sets.map { it[random.nextInt(it.length)] }.toMutableList()
        repeat(14) { out += all[random.nextInt(all.length)] }
        out.shuffle(random)
        return out.joinToString("")
    }

    /** What is wrong with a saved password, if anything: too easy, or used on more than one site. */
    fun warning(login: SavedLogin, all: List<SavedLogin> = logins): String? {
        val weak = login.password.length < 8 || listOf("password", "12345678", "qwertyui", "11111111", "letmein1").any { login.password.lowercase().contains(it) }
        val reused = all.any { it.host != login.host && it.password == login.password }
        return if (weak) "Weak" else if (reused) "Reused" else null
    }

    /** Saves, or changes the password of the login this site and user name already have. True when something changed. */
    fun save(context: Context, host: String, url: String, username: String, password: String, name: String = "", note: String = ""): Boolean {
        ensure(context)
        if (password.isEmpty()) return false
        val at = logins.indexOfFirst { it.host == host && it.username == username }
        if (at >= 0) {
            if (logins[at].password == password) return false
            logins[at] = logins[at].copy(password = password, saved = System.currentTimeMillis())
        } else {
            logins += SavedLogin(java.util.UUID.randomUUID().toString(), host, url, name.ifBlank { host }, username, password, note)
        }
        write(context)
        edited()
        return true
    }

    /**
     * From password sync: adds or updates by site and user name. The password changed last ([SavedLogin.saved]) wins:
     * filling an old password later must not make it "newer" than a change made on another device.
     */
    fun applySync(context: Context, incoming: List<SavedLogin>) {
        ensure(context)
        var changed = false
        for (arrived in incoming) {
            // Another device may file a site with "www." or capitals: here it is looked up without them.
            val l = arrived.copy(host = siteKey(arrived.host))
            val at = logins.indexOfFirst { it.host == l.host && it.username == l.username }
            if (at < 0) { logins += l; changed = true }
            else if (l.saved > logins[at].saved) { logins[at] = l.copy(id = logins[at].id, used = maxOf(l.used, logins[at].used)); changed = true }
        }
        if (changed) write(context)
    }

    /** From password sync: another device deleted these. */
    fun removeSync(context: Context, gone: (SavedLogin) -> Boolean) {
        ensure(context)
        if (logins.removeAll { gone(it) }) write(context)
    }

    fun used(context: Context, id: String) {
        ensure(context)
        val at = logins.indexOfFirst { it.id == id }
        if (at >= 0) { logins[at] = logins[at].copy(used = System.currentTimeMillis()); write(context) }
    }

    // Both read the file first: as the first password action after a start they would otherwise save an empty list.
    fun delete(context: Context, id: String) {
        ensure(context)
        if (logins.removeAll { it.id == id }) { write(context); edited() }
    }

    fun deleteAll(context: Context) {
        ensure(context)
        logins.clear()
        write(context)
        edited()
    }

    // ------------------------------------------------------------------------------------ CSV

    /** Rows of a CSV file: quotes, doubled quotes and line breaks inside quotes are honoured. */
    fun parseCsv(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        val source = text.removePrefix("﻿")
        while (i < source.length) {
            val ch = source[i]
            when {
                quoted && ch == '"' && i + 1 < source.length && source[i + 1] == '"' -> { cell.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                !quoted && ch == ',' -> { row.add(cell.toString()); cell.clear() }
                !quoted && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && i + 1 < source.length && source[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.clear()
                    if (row.any { it.isNotEmpty() }) rows.add(row)
                    row = ArrayList()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); if (row.any { it.isNotEmpty() }) rows.add(row) }
        return rows
    }

    private val urlNames = listOf("url", "login_uri", "website", "web site", "origin", "uri", "hostname", "login url", "site")
    private val userNames = listOf("username", "login_username", "user name", "user", "login", "email", "login name")
    private val passwordNames = listOf("password", "login_password", "pass")
    private val titleNames = listOf("name", "title", "account", "item name")
    private val noteNames = listOf("note", "notes", "comment", "extra")

    /**
     * Passwords from a CSV exported by Google Password Manager or Chrome (name, url, username, password, note),
     * and the same columns under other names, as Firefox, Edge, Bitwarden and 1Password write them.
     * Apps (android://…) and rows without a site or password are skipped.
     */
    fun importCsv(context: Context, text: String): PasswordImport {
        ensure(context)
        val rows = parseCsv(text)
        if (rows.size < 2) return PasswordImport(0, 0, 0)
        val head = rows[0].map { it.trim().lowercase() }
        fun column(names: List<String>) = names.firstNotNullOfOrNull { n -> head.indexOf(n).takeIf { it >= 0 } } ?: -1
        val url = column(urlNames); val user = column(userNames); val pass = column(passwordNames)
        val title = column(titleNames); val note = column(noteNames)
        if (url < 0 || pass < 0) return PasswordImport(0, 0, 0)
        var added = 0; var updated = 0; var skipped = 0
        for (row in rows.drop(1)) {
            // Text cells lose surrounding spaces and the formula guard [exportCsv] adds; a password is taken exactly as written.
            fun cell(i: Int) = if (i in row.indices) unguard(row[i].trim()) else ""
            val address = cell(url)
            val password = if (pass in row.indices) row[pass] else ""
            val host = hostOf(address)
            if (host == null || address.startsWith("android://") || password.isEmpty()) { skipped++; continue }
            val before = logins.size
            val changed = save(context, host, address, if (user >= 0) cell(user) else "", password, cell(title), cell(note))
            when { logins.size > before -> added++; changed -> updated++; else -> skipped++ }
        }
        return PasswordImport(added, updated, skipped)
    }

    private fun quote(v: String) = if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    private val formulaStart = setOf('=', '+', '-', '@', '\t', '\r')

    /** A spreadsheet runs a cell that starts like a formula: such text gets a leading apostrophe, as Excel itself writes it. */
    private fun guard(v: String) = if (v.firstOrNull() in formulaStart) "'$v" else v
    private fun unguard(v: String) = if (v.length > 1 && v[0] == '\'' && v[1] in formulaStart) v.substring(1) else v

    /**
     * The same five columns Google writes, so the file opens anywhere. It holds every password in plain text.
     * Names, addresses, user names and notes (which websites can choose) are guarded against formulas; the password
     * is written exactly, since another password manager would otherwise import it with the apostrophe.
     */
    fun exportCsv(): String = buildString {
        append("name,url,username,password,note\n")
        logins.forEach {
            append(listOf(guard(it.name), guard(it.url.ifBlank { "https://${it.host}/" }), guard(it.username), it.password, guard(it.note))
                .joinToString(",") { v -> quote(v) }).append('\n')
        }
    }
}
