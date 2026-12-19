package com.example.liquidsurf.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The YılanSoft account server. Calls block: use them from a background thread. */
object YilanApi {
    const val BASE = "https://yilansoft.com/yilansoft/api/v1"
    /** What the web player's sign-in QR codes start with. */
    const val QR_PREFIX = "https://yilansoft.com/liquidtube/webplayer/link#"

    class Failure(val status: Int, val code: String) : Exception("$status $code")

    /** This device's id on the live line: the server doesn't tell it about its own changes. */
    @Volatile var device: String? = null

    fun call(path: String, token: String? = null, body: JSONObject? = null, method: String = if (body != null) "POST" else "GET"): JSONObject {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 10_000
            c.readTimeout = 30_000
            c.setRequestProperty("X-Yilansoft", "1")
            device?.let { c.setRequestProperty("X-Device", it) }
            token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = c.responseCode
            val text = (if (status < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
            if (status >= 400) throw Failure(status, json.optString("error"))
            return json
        } finally {
            c.disconnect()
        }
    }
}

/** Whole files to and from the account (backups). Calls block. */
object YilanFiles {
    private fun open(path: String, token: String?, method: String): HttpURLConnection = (URL(YilanApi.BASE + path).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 10_000
        readTimeout = 60_000
        setRequestProperty("X-Yilansoft", "1")
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
    }

    private fun failure(c: HttpURLConnection): YilanApi.Failure {
        val text = runCatching { c.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
        return YilanApi.Failure(c.responseCode, runCatching { JSONObject(text).optString("error") }.getOrDefault(""))
    }

    private const val PIECE = 32 * 1024

    /** [sent] hears how many bytes have gone out. */
    fun put(path: String, token: String?, bytes: ByteArray, sent: (Long) -> Unit): JSONObject {
        val c = open(path, token, "PUT")
        try {
            c.doOutput = true
            c.setFixedLengthStreamingMode(bytes.size)
            c.setRequestProperty("Content-Type", "application/octet-stream")
            c.outputStream.use { out ->
                var at = 0
                while (at < bytes.size) {
                    val n = minOf(PIECE, bytes.size - at)
                    out.write(bytes, at, n); at += n
                    sent(at.toLong())
                }
            }
            if (c.responseCode >= 400) throw failure(c)
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally { c.disconnect() }
    }

    /** Into [out], at most [max] bytes. [got] hears how many have come, of how many (0: the server didn't say). */
    fun get(path: String, token: String?, out: java.io.OutputStream, max: Int, got: (Long, Long) -> Unit) {
        val c = open(path, token, "GET")
        try {
            if (c.responseCode >= 400) throw failure(c)
            val total = c.contentLengthLong.coerceAtLeast(0L)
            if (total > max) throw BackupFile.Bad(BackupFile.Problem.TOO_BIG)
            c.inputStream.use { from ->
                val buf = ByteArray(PIECE)
                var at = 0L
                while (true) {
                    val n = from.read(buf)
                    if (n < 0) break
                    at += n
                    if (at > max) throw BackupFile.Bad(BackupFile.Problem.TOO_BIG)
                    out.write(buf, 0, n)
                    got(at, total)
                }
                // A line that dropped early can look like the end.
                if (total in 1..Long.MAX_VALUE && at < total) throw java.io.IOException("cut short")
            }
        } finally { c.disconnect() }
    }
}

/**
 * Small secrets (the session token, the logins key) encrypted with a key that never leaves this
 * phone's keystore. A copy restored onto another phone cannot be read, so it just signs out.
 */
class SecretBox(context: Context) {
    private val prefs = context.getSharedPreferences("yilan_secrets", Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
            )
            generateKey()
        }
    }

    fun put(name: String, value: ByteArray?) {
        if (value == null) { prefs.edit().remove(name).apply(); return }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val stored = cipher.iv + cipher.doFinal(value)
        prefs.edit().putString(name, Base64.encodeToString(stored, Base64.NO_WRAP)).apply()
    }

    fun get(name: String): ByteArray? = runCatching {
        val stored = Base64.decode(prefs.getString(name, null) ?: return null, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, stored, 0, 12)) }
        cipher.doFinal(stored, 12, stored.size - 12)
    }.getOrNull()

    private companion object { const val ALIAS = "yilan_account" }
}
