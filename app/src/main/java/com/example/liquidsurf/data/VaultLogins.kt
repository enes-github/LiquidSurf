package com.example.liquidsurf.data

import org.json.JSONObject
import java.security.PrivateKey

/** A pairing this phone started as the new device: the code on its screen, and what it needs to read the answer. */
class Pairing(val code: String, val request: VaultCrypto.Request, val private: PrivateKey, val started: Long = System.currentTimeMillis(),
              /** The code came from the other device (scanned or typed), so there is nothing to show: just wait. */ val scanned: Boolean = false)

/** A code this device shows so another one can join: the other way round from [Pairing]. */
class Invite(val code: String, val started: Long = System.currentTimeMillis())

/** Saved logins as sealed `ls.password` values: the format of `docs/PASSWORD_SYNC.md`. */
object VaultLogins {
    /**
     * "used" stays in the format (0 = not said) but is not sent: a fill on one phone is not a change to the login,
     * so it neither uploads the login again nor makes an old password look newer elsewhere.
     */
    fun plain(l: SavedLogin): JSONObject = JSONObject()
        .put("host", l.host).put("url", l.url).put("name", l.name).put("username", l.username)
        .put("password", l.password).put("note", l.note).put("saved", l.saved).put("used", 0L)

    fun fromPlain(o: JSONObject) = SavedLogin(
        id = java.util.UUID.randomUUID().toString(), host = o.getString("host"), url = o.optString("url"), name = o.optString("name", o.getString("host")),
        username = o.optString("username"), password = o.getString("password"), note = o.optString("note"), saved = o.optLong("saved"), used = o.optLong("used"),
    )

    fun seal(vaultKey: ByteArray, plain: JSONObject): JSONObject {
        val sealed = VaultCrypto.seal(vaultKey, plain.toString().toByteArray(), VaultCrypto.AAD_PASSWORD)
        return JSONObject().put("v", 1).put("iv", sealed.iv).put("data", sealed.data)
    }

    /** Null when it was sealed with another vault key (or damaged). */
    fun open(vaultKey: ByteArray, value: JSONObject): SavedLogin? = runCatching {
        val plain = VaultCrypto.open(vaultKey, value.getString("iv"), value.getString("data"), VaultCrypto.AAD_PASSWORD) ?: return null
        fromPlain(JSONObject(String(plain)))
    }.getOrNull()

    fun request(o: JSONObject) = VaultCrypto.Request(o.getString("pub"), o.optString("name"), o.getString("mac"))
    fun reply(o: JSONObject) = VaultCrypto.Reply(o.getString("pub"), o.getString("iv"), o.getString("data"), o.getString("mac"))
    fun json(r: VaultCrypto.Request): JSONObject = JSONObject().put("pub", r.pub).put("name", r.name).put("mac", r.mac)
    fun json(r: VaultCrypto.Reply): JSONObject = JSONObject().put("pub", r.pub).put("iv", r.iv).put("data", r.data).put("mac", r.mac)
}
