package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.SavedLogin
import com.example.liquidsurf.data.VaultCrypto
import com.example.liquidsurf.data.VaultLogins
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/** Attacks on the password vault's crypto: wrong codes, replays, tampering, swapped fields. */
class VaultHostileTest {
    private val code = "7K3QX9M2VBD5N8RT"
    private val key = VaultCrypto.newKey()

    private fun b64(b: ByteArray) = Base64.getEncoder().encodeToString(b)
    private fun unb64(s: String) = Base64.getDecoder().decode(s)
    private fun flip(s: String, at: Int = 0) = b64(unb64(s).also { it[at] = (it[at].toInt() xor 1).toByte() })

    // ------------------------------------------------------------- sealing

    @Test fun sealedRoundTrip() {
        val s = VaultCrypto.seal(key, "hello".toByteArray(), "ctx")
        assertEquals("hello", String(VaultCrypto.open(key, s.iv, s.data, "ctx")!!))
    }

    @Test fun emptyPlaintextRoundTrips() {
        val s = VaultCrypto.seal(key, ByteArray(0), "ctx")
        assertArrayEquals(ByteArray(0), VaultCrypto.open(key, s.iv, s.data, "ctx"))
    }

    @Test fun largePlaintextRoundTrips() {
        val big = ByteArray(2_000_000) { (it % 251).toByte() }
        val s = VaultCrypto.seal(key, big, "ctx")
        assertArrayEquals(big, VaultCrypto.open(key, s.iv, s.data, "ctx"))
    }

    @Test fun everySealHasAFreshIv() {
        val ivs = (1..500).map { VaultCrypto.seal(key, "x".toByteArray(), "a").iv }.toSet()
        assertEquals(500, ivs.size)
        assertEquals(12, unb64(ivs.first()).size)
    }

    @Test fun wrongKeyWrongAadOrTamperGivesNull() {
        val s = VaultCrypto.seal(key, "secret".toByteArray(), VaultCrypto.AAD_PASSWORD)
        assertNull(VaultCrypto.open(VaultCrypto.newKey(), s.iv, s.data, VaultCrypto.AAD_PASSWORD))
        assertNull(VaultCrypto.open(key, s.iv, s.data, "other"))
        assertNull(VaultCrypto.open(key, flip(s.iv), s.data, VaultCrypto.AAD_PASSWORD))
        for (i in unb64(s.data).indices) assertNull("byte $i", VaultCrypto.open(key, s.iv, flip(s.data, i), VaultCrypto.AAD_PASSWORD))
    }

    @Test fun truncatedOrExtendedCiphertextGivesNull() {
        val s = VaultCrypto.seal(key, "secret".toByteArray(), "a")
        val raw = unb64(s.data)
        assertNull(VaultCrypto.open(key, s.iv, b64(raw.copyOf(raw.size - 1)), "a"))
        assertNull(VaultCrypto.open(key, s.iv, b64(raw + byteArrayOf(0)), "a"))
        assertNull(VaultCrypto.open(key, s.iv, b64(raw.copyOf(15)), "a"))   // shorter than the tag
        assertNull(VaultCrypto.open(key, s.iv, "", "a"))
    }

    @Test fun garbageInputsNeverThrow() {
        listOf("", "!!!", "====", "a", "AAAA", "not base64 at all").forEach { junk ->
            assertNull(VaultCrypto.open(key, junk, junk, "a"))
        }
        assertNull(VaultCrypto.open(ByteArray(7), b64(ByteArray(12)), b64(ByteArray(32)), "a"))   // bad key size
        assertNull(VaultCrypto.open(ByteArray(0), b64(ByteArray(12)), b64(ByteArray(32)), "a"))
    }

    @Test fun zeroLengthIvIsRefused() {
        val s = VaultCrypto.seal(key, "x".toByteArray(), "a")
        assertNull(VaultCrypto.open(key, "", s.data, "a"))
    }

    @Test fun sealWithBadKeySizeThrows() {
        // seal is only ever called with a 32-byte key; anything else is a programming error, not silent.
        assertTrue(runCatching { VaultCrypto.seal(ByteArray(5), "x".toByteArray(), "a") }.isFailure)
    }

    // ------------------------------------------------------------- record keys and check

    @Test fun recordKeyIgnoresHostCaseButNotUserCase() {
        assertEquals(VaultCrypto.recordKey(key, "Example.COM", "bob"), VaultCrypto.recordKey(key, "example.com", "bob"))
        assertNotEquals(VaultCrypto.recordKey(key, "example.com", "Bob"), VaultCrypto.recordKey(key, "example.com", "bob"))
        assertEquals(32, VaultCrypto.recordKey(key, "a", "b").length)
    }


    @Test fun recordKeyDependsOnTheVault() {
        assertNotEquals(VaultCrypto.recordKey(key, "a.com", "u"), VaultCrypto.recordKey(VaultCrypto.newKey(), "a.com", "u"))
    }

    @Test fun recordKeyTurkishHostCase() {
        // lowercase() is locale-free in Kotlin, so a phone in Turkish gives the same key as the desktop.
        val before = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"))
            val tr = VaultCrypto.recordKey(key, "MAIL.ICLOUD.COM", "u")
            java.util.Locale.setDefault(java.util.Locale.US)
            assertEquals(VaultCrypto.recordKey(key, "mail.icloud.com", "u"), tr)
        } finally { java.util.Locale.setDefault(before) }
    }

    @Test fun checkIsStableAndKeyed() {
        assertEquals(VaultCrypto.check(key), VaultCrypto.check(key.copyOf()))
        assertNotEquals(VaultCrypto.check(key), VaultCrypto.check(VaultCrypto.newKey()))
    }

    // ------------------------------------------------------------- codes

    @Test fun newCodesAreWellFormedAndDistinct() {
        val codes = (1..2000).map { VaultCrypto.newCode() }
        assertTrue(codes.all { c -> c.length == 16 && c.all { it in VaultCrypto.ALPHABET } })
        assertEquals(2000, codes.toSet().size)
        assertEquals(32, VaultCrypto.ALPHABET.length)
        assertEquals(32, VaultCrypto.ALPHABET.toSet().size)
    }

    @Test fun codesUseTheWholeAlphabet() {
        val seen = (1..400).flatMap { VaultCrypto.newCode().toList() }.toSet()
        assertEquals(VaultCrypto.ALPHABET.toSet(), seen)
    }

    @Test fun cleanCodeAcceptsWhatPeopleType() {
        assertEquals(code, VaultCrypto.cleanCode("7k3q-x9m2-vbd5-n8rt"))
        assertEquals(code, VaultCrypto.cleanCode("  7K3Q X9M2\tVBD5\nN8RT "))
        assertEquals("0000111100001111", VaultCrypto.cleanCode("OOOOIIIIooooLLLL"))
        assertEquals(code, VaultCrypto.cleanCode(VaultCrypto.pretty(code)))
    }

    @Test fun cleanCodeRefusesWhatCannotBeACode() {
        listOf("", "7K3Q", "7K3QX9M2VBD5N8R", "7K3QX9M2VBD5N8RTX", "UUUUUUUUUUUUUUUU", "7K3QX9M2VBD5N8R!",
            "٣٣٣٣٣٣٣٣٣٣٣٣٣٣٣٣", "ＡＢＣＤＥＦＧＨＪＫＭＮＰＱＲＳ").forEach { assertNull(it, VaultCrypto.cleanCode(it)) }
    }

    @Test fun cleanCodeIgnoresTheQrPrefixOnlyWhenTheCallerStripsIt() {
        // joinWithCode strips "liquidsurf-pair:" itself; the letters of the prefix must not sneak into a valid code.
        assertNull(VaultCrypto.cleanCode("liquidsurf-pair:$code"))
    }

    @Test fun cleanCodeInTurkishLocale() {
        val before = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"))
            // "i" must become "I" -> "1", not the dotted "İ" (which would be refused).
            assertEquals("1111111111111111", VaultCrypto.cleanCode("iiiiiiiiiiiiiiii"))
        } finally { java.util.Locale.setDefault(before) }
    }

    @Test fun prettyGroupsInFours() {
        assertEquals("7K3Q-X9M2-VBD5-N8RT", VaultCrypto.pretty(code))
        assertEquals("", VaultCrypto.pretty(""))
        assertEquals("ABCD-E", VaultCrypto.pretty("ABCDE"))
    }

    @Test fun pairIdIsTheFirstFour() { assertEquals("7K3Q", VaultCrypto.pairId(code)) }

    // ------------------------------------------------------------- pairing

    @Test fun fullPairingGivesTheVaultKey() {
        val (request, private) = VaultCrypto.makeRequest(code, "Pixel 9")
        assertTrue(VaultCrypto.requestIsGenuine(code, request))
        val reply = VaultCrypto.makeReply(code, request, key)!!
        assertArrayEquals(key, VaultCrypto.openReply(code, request, private, reply))
    }

    @Test fun requestWithTheWrongCodeIsRefused() {
        val (request, _) = VaultCrypto.makeRequest(code, "Pixel")
        val other = "7K3QAAAAAAAAAAAA"      // same pairing id, different secret
        assertFalse(VaultCrypto.requestIsGenuine(other, request))
        assertNull(VaultCrypto.makeReply(other, request, key))
    }

    @Test fun renamedRequestIsRefused() {
        val (request, _) = VaultCrypto.makeRequest(code, "Pixel")
        assertFalse(VaultCrypto.requestIsGenuine(code, VaultCrypto.Request(request.pub, "Attacker phone", request.mac)))
    }

    @Test fun requestWithASwappedKeyIsRefused() {
        val (request, _) = VaultCrypto.makeRequest(code, "Pixel")
        val (attacker, _) = VaultCrypto.makeRequest("ZZZZZZZZZZZZZZZZ", "Pixel")
        assertFalse(VaultCrypto.requestIsGenuine(code, VaultCrypto.Request(attacker.pub, request.name, request.mac)))
        assertNull(VaultCrypto.makeReply(code, VaultCrypto.Request(attacker.pub, request.name, request.mac), key))
    }

    @Test fun requestWithJunkFieldsIsRefusedWithoutThrowing() {
        assertFalse(VaultCrypto.requestIsGenuine(code, VaultCrypto.Request("", "", "")))
        assertFalse(VaultCrypto.requestIsGenuine(code, VaultCrypto.Request("@@", "n", "@@")))
        assertNull(VaultCrypto.makeReply(code, VaultCrypto.Request("", "", ""), key))
    }

    @Test fun genuineMacOverAPointNotOnTheCurveGivesNoReply() {
        // Whoever has the code can sign anything; an invalid public key must still not crash the approving phone.
        val badPub = b64(byteArrayOf(4) + ByteArray(64) { 1 })
        val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(code.substring(4).toByteArray(), "HmacSHA256")) }
            .doFinal("liquidsurf-pair-request\n$badPub\nX".toByteArray())
        val req = VaultCrypto.Request(badPub, "X", b64(mac))
        assertTrue(VaultCrypto.requestIsGenuine(code, req))
        assertNull(VaultCrypto.makeReply(code, req, key))
    }

    @Test fun compressedOrShortPublicKeyGivesNoReply() {
        listOf(byteArrayOf(2) + ByteArray(32) { 3 }, ByteArray(65), byteArrayOf(4) + ByteArray(10)).forEach { raw ->
            val pub = b64(raw)
            val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(code.substring(4).toByteArray(), "HmacSHA256")) }
                .doFinal("liquidsurf-pair-request\n$pub\nX".toByteArray())
            assertNull(VaultCrypto.makeReply(code, VaultCrypto.Request(pub, "X", b64(mac)), key))
        }
    }

    @Test fun replyForAnotherRequestIsRefused() {
        val (r1, p1) = VaultCrypto.makeRequest(code, "A")
        val (r2, _) = VaultCrypto.makeRequest(code, "B")
        val reply2 = VaultCrypto.makeReply(code, r2, key)!!
        assertNull(VaultCrypto.openReply(code, r1, p1, reply2))
    }

    @Test fun replayedOldReplyIsRefusedForANewRequest() {
        val (old, _) = VaultCrypto.makeRequest(code, "A")
        val oldReply = VaultCrypto.makeReply(code, old, key)!!
        val (fresh, freshPrivate) = VaultCrypto.makeRequest(code, "A")
        assertNull(VaultCrypto.openReply(code, fresh, freshPrivate, oldReply))
    }

    @Test fun tamperedReplyFieldsAreRefused() {
        val (request, private) = VaultCrypto.makeRequest(code, "A")
        val r = VaultCrypto.makeReply(code, request, key)!!
        assertNull(VaultCrypto.openReply(code, request, private, VaultCrypto.Reply(r.pub, flip(r.iv), r.data, r.mac)))
        assertNull(VaultCrypto.openReply(code, request, private, VaultCrypto.Reply(r.pub, r.iv, flip(r.data), r.mac)))
        assertNull(VaultCrypto.openReply(code, request, private, VaultCrypto.Reply(r.pub, r.iv, r.data, flip(r.mac))))
        assertNull(VaultCrypto.openReply(code, request, private, VaultCrypto.Reply(flip(r.pub, 5), r.iv, r.data, r.mac)))
        assertNull(VaultCrypto.openReply("ZZZZZZZZZZZZZZZZ", request, private, r))
    }

    @Test fun replyOpenedWithAnotherPrivateKeyGivesNull() {
        val (request, _) = VaultCrypto.makeRequest(code, "A")
        val (_, otherPrivate) = VaultCrypto.makeRequest(code, "A")
        assertNull(VaultCrypto.openReply(code, request, otherPrivate, VaultCrypto.makeReply(code, request, key)!!))
    }

    @Test fun maliciousServerSwapsReplyKeyWithoutTheCode() {
        // The server sees request and reply but not the code; re-signing with a guessed code must fail.
        val (request, private) = VaultCrypto.makeRequest(code, "A")
        val attackerReply = VaultCrypto.makeReply("7K3QBBBBBBBBBBBB", VaultCrypto.makeRequest("7K3QBBBBBBBBBBBB", "A").first, VaultCrypto.newKey())!!
        assertNull(VaultCrypto.openReply(code, request, private, attackerReply))
    }

    @Test fun junkReplyNeverThrows() {
        val (request, private) = VaultCrypto.makeRequest(code, "A")
        assertNull(VaultCrypto.openReply(code, request, private, VaultCrypto.Reply("", "", "", "")))
        assertNull(VaultCrypto.openReply(code, request, private, VaultCrypto.Reply("%%", "%%", "%%", "%%")))
    }


    @Test fun scalarRoundTrip() {
        val (_, private) = VaultCrypto.makeRequest(code, "A")
        val s = VaultCrypto.scalarOf(private)
        assertEquals(32, s.size)
        assertArrayEquals(s, VaultCrypto.scalarOf(VaultCrypto.privateFromScalar(s)))
    }

    @Test fun smallScalarIsPaddedTo32Bytes() {
        val s = ByteArray(32).also { it[31] = 5 }
        assertArrayEquals(s, VaultCrypto.scalarOf(VaultCrypto.privateFromScalar(s)))
    }

    // ------------------------------------------------------------- sealed logins

    private fun login(host: String = "example.com", user: String = "bob", pass: String = "pw") =
        SavedLogin("id-1", host, "https://$host/", host, user, pass, "note", 10L, 20L)

    @Test fun loginSealRoundTrip() {
        val sealed = VaultLogins.seal(key, VaultLogins.plain(login()))
        val back = VaultLogins.open(key, sealed)!!
        assertEquals("example.com", back.host); assertEquals("bob", back.username); assertEquals("pw", back.password)
        assertEquals("note", back.note); assertEquals(10L, back.saved)
        assertEquals(0L, back.used)            // a fill is not sent: it is not a change to the login
        assertNotEquals("id-1", back.id)     // ids are per device
    }

    @Test fun loginWithUnicodeAndControlCharacters() {
        val l = login(user = "ŞÜĞ\u0000\n\"'", pass = "пароль🔑\t,=+")
        val back = VaultLogins.open(key, VaultLogins.seal(key, VaultLogins.plain(l)))!!
        assertEquals(l.username, back.username); assertEquals(l.password, back.password)
    }

    @Test fun loginSealedWithAnotherVaultIsNull() {
        assertNull(VaultLogins.open(VaultCrypto.newKey(), VaultLogins.seal(key, VaultLogins.plain(login()))))
    }

    @Test fun loginWithMissingFieldsIsNullNotACrash() {
        assertNull(VaultLogins.open(key, JSONObject()))
        assertNull(VaultLogins.open(key, JSONObject().put("iv", "x")))
        // Sealed fine, but no password inside: not a login.
        val s = VaultCrypto.seal(key, JSONObject().put("host", "a.com").toString().toByteArray(), VaultCrypto.AAD_PASSWORD)
        assertNull(VaultLogins.open(key, JSONObject().put("v", 1).put("iv", s.iv).put("data", s.data)))
        val notJson = VaultCrypto.seal(key, "not json".toByteArray(), VaultCrypto.AAD_PASSWORD)
        assertNull(VaultLogins.open(key, JSONObject().put("iv", notJson.iv).put("data", notJson.data)))
    }

    @Test fun loginSealedForAnotherPurposeIsRefused() {
        // A pairing reply's sealed vault key must not open as a password record (different AAD).
        val s = VaultCrypto.seal(key, JSONObject().put("host", "a.com").put("password", "p").toString().toByteArray(), "liquidsurf-vault-wrap-v1\n7K3Q")
        assertNull(VaultLogins.open(key, JSONObject().put("iv", s.iv).put("data", s.data)))
    }

    @Test fun fromPlainFallsBackToHostForName() {
        val l = VaultLogins.fromPlain(JSONObject().put("host", "h.com").put("password", "p"))
        assertEquals("h.com", l.name); assertEquals("", l.username); assertEquals(0L, l.saved)
    }

    @Test fun requestAndReplyJsonRoundTrip() {
        val (request, private) = VaultCrypto.makeRequest(code, "Ä phone")
        val r2 = VaultLogins.request(JSONObject(VaultLogins.json(request).toString()))
        assertTrue(VaultCrypto.requestIsGenuine(code, r2))
        val reply = VaultCrypto.makeReply(code, r2, key)!!
        val reply2 = VaultLogins.reply(JSONObject(VaultLogins.json(reply).toString()))
        assertArrayEquals(key, VaultCrypto.openReply(code, request, private, reply2))
    }

    @Test fun requestWithoutNameFieldStillParses() {
        val (request, _) = VaultCrypto.makeRequest(code, "")
        val o = JSONObject().put("pub", request.pub).put("mac", request.mac)
        assertTrue(VaultCrypto.requestIsGenuine(code, VaultLogins.request(o)))
    }

    @Test fun replyMissingAFieldThrowsForTheCallerToCatch() {
        assertTrue(runCatching { VaultLogins.reply(JSONObject().put("pub", "a")) }.isFailure)
        assertNotNull(runCatching { VaultLogins.request(JSONObject()) }.exceptionOrNull())
    }
}
