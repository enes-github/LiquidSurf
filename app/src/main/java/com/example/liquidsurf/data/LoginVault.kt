package com.example.liquidsurf.data

import android.util.Base64
import android.webkit.CookieManager
import androidx.webkit.CookieManagerCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Website sign-ins (cookies), end-to-end encrypted: the key comes from a passphrase that is never
 * sent anywhere, so the server only holds unreadable blobs. Android can't list all cookies, only
 * those of a given site, so the caller says which sites.
 */
object LoginVault {
    /** Older WebViews can't tell a cookie's expiry or flags, so syncing them would be wrong. */
    fun supported(): Boolean = runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO) }.getOrDefault(false)

    fun key(passphrase: String, username: String): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), "liquidsurf-logins:${username.lowercase()}".toByteArray(), 210_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    fun seal(key: ByteArray, plain: String): JSONObject {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return JSONObject()
            .put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(cipher.doFinal(plain.toByteArray()), Base64.NO_WRAP))
    }

    /** Null when the passphrase is not the one this was sealed with. */
    fun open(key: ByteArray, sealed: JSONObject): String? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, Base64.decode(sealed.getString("iv"), Base64.NO_WRAP)))
        String(cipher.doFinal(Base64.decode(sealed.getString("data"), Base64.NO_WRAP)))
    }.getOrNull()

    /** The site's cookies as one stable string, or null if it has none. */
    fun read(host: String): String? = runCatching {
        if (!supported()) return null
        val lines = CookieManagerCompat.getCookieInfo(CookieManager.getInstance(), "https://$host/").sorted()
        if (lines.isEmpty()) null else JSONObject().put("host", host).put("cookies", JSONArray(lines)).toString()
    }.getOrNull()

    fun write(plain: String) {
        val o = JSONObject(plain)
        val url = "https://${o.getString("host")}/"
        val cookies = o.getJSONArray("cookies")
        val manager = CookieManager.getInstance()
        for (i in 0 until cookies.length()) manager.setCookie(url, cookies.getString(i))
        manager.flush()
    }
}
