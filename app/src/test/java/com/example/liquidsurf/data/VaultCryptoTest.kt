package com.example.liquidsurf.data

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The vectors come from the server project's reference implementation (`test/vault-vectors.json`): the formats must match byte for byte. */
class VaultCryptoTest {
    private val vec = JSONObject(javaClass.getResource("/vault-vectors.json")!!.readText())
    private val key = vec.getString("vaultKey").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun request(o: JSONObject) = VaultCrypto.Request(o.getString("pub"), o.getString("name"), o.getString("mac"))
    private fun reply(o: JSONObject) = VaultCrypto.Reply(o.getString("pub"), o.getString("iv"), o.getString("data"), o.getString("mac"))
    private val login = vec.getJSONObject("login")

    @Test fun `a login sealed by the reference opens here`() {
        val sealed = vec.getJSONObject("sealed")
        val plain = VaultCrypto.open(key, sealed.getString("iv"), sealed.getString("data"), VaultCrypto.AAD_PASSWORD)
        assertNotNull(plain)
        val opened = JSONObject(String(plain!!))
        assertEquals(login.getString("password"), opened.getString("password"))
        assertEquals(login.getString("note"), opened.getString("note"))            // non-ASCII survives
        assertNull(VaultCrypto.open(VaultCrypto.newKey(), sealed.getString("iv"), sealed.getString("data"), VaultCrypto.AAD_PASSWORD))
        assertNull(VaultCrypto.open(key, sealed.getString("iv"), sealed.getString("data"), "something else"))
    }

    @Test fun `record key and check match the reference`() {
        assertEquals(vec.getString("recordKey"), VaultCrypto.recordKey(key, login.getString("host"), login.getString("username")))
        assertEquals(vec.getString("recordKey"), VaultCrypto.recordKey(key, "EXAMPLE.com", login.getString("username")))
        assertEquals(vec.getString("check"), VaultCrypto.check(key))
    }

    @Test fun `a reply made by the reference unwraps here`() {
        val code = vec.getString("code")
        val request = request(vec.getJSONObject("request"))
        assertTrue(VaultCrypto.requestIsGenuine(code, request))
        val private = VaultCrypto.privateFromScalar(vec.getString("receiverPrivate").chunked(2).map { it.toInt(16).toByte() }.toByteArray())
        assertArrayEquals(key, VaultCrypto.openReply(code, request, private, reply(vec.getJSONObject("reply"))))
    }

    @Test fun `a pairing made here works, and refuses a wrong code`() {
        val code = VaultCrypto.newCode()
        val (request, private) = VaultCrypto.makeRequest(code, "Pixel 9")
        val reply = VaultCrypto.makeReply(code, request, key)!!
        assertArrayEquals(key, VaultCrypto.openReply(code, request, private, reply))
        val other = VaultCrypto.newCode()
        assertNull(VaultCrypto.makeReply(other, request, key))
        assertNull(VaultCrypto.openReply(other, request, private, reply))
    }

    @Test fun `a reply made here for the reference's request is written out for the reference to open`() {
        val code = vec.getString("code")
        val reply = VaultCrypto.makeReply(code, request(vec.getJSONObject("request")), key)!!
        File("build").mkdirs()
        File("build/vault-android-reply.json").writeText(JSONObject().put("pub", reply.pub).put("iv", reply.iv).put("data", reply.data).put("mac", reply.mac).toString())
    }

    @Test fun `codes are read loosely`() {
        assertEquals("7K3QX9M2VBD5N8RT", VaultCrypto.cleanCode("7k3q-x9m2 vbd5-n8rt"))
        assertEquals("0000111111111111", VaultCrypto.cleanCode("OOOO-1111-IIII-LLLL"))
        assertNull(VaultCrypto.cleanCode("7K3Q"))
        assertEquals("7K3Q-X9M2-VBD5-N8RT", VaultCrypto.pretty("7K3QX9M2VBD5N8RT"))
        assertTrue(VaultCrypto.newCode().all { it in VaultCrypto.ALPHABET })
    }
}
