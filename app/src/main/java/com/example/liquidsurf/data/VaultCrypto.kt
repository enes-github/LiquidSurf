package com.example.liquidsurf.data

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPrivateKeySpec
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * The cryptography of password sync, with no Android in it so it can be tested on a computer.
 * It does exactly what `shared/passwordVault.ts` and `docs/PASSWORD_SYNC.md` say, and `VaultCryptoTest` checks it
 * against that implementation's output.
 */
object VaultCrypto {
    const val AAD_PASSWORD = "liquidsurf-password-v1"
    const val WRAP_INFO = "liquidsurf-vault-wrap-v1"
    private const val REQUEST_MAC = "liquidsurf-pair-request"
    private const val REPLY_MAC = "liquidsurf-pair-reply"
    const val AAD_RECOVERY = "liquidsurf-recovery-v1"
    private const val RECOVERY_SALT = "liquidsurf-recovery"
    private const val RECOVERY_INFO = "liquidsurf-recovery-wrap-v1"
    const val RECOVERY_LENGTH = 24
    private const val CHECK = "liquidsurf-vault-check"
    /** No I, L, O or U: what people read out and type. */
    const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

    private val random = SecureRandom()
    private fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    private fun unb64(text: String): ByteArray = Base64.getDecoder().decode(text)
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
    private fun hmac(key: ByteArray, text: String): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(text.toByteArray())

    fun newKey(): ByteArray = ByteArray(32).also { random.nextBytes(it) }

    /** The same login has the same record key on every device. */
    fun recordKey(vaultKey: ByteArray, host: String, username: String): String =
        hex(hmac(vaultKey, "${host.lowercase()}\n$username").copyOf(16))

    fun check(vaultKey: ByteArray): String = b64(hmac(vaultKey, CHECK))

    // ----------------------------------------------------------------------- sealed values

    class Sealed(val iv: String, val data: String)

    fun seal(key: ByteArray, plain: ByteArray, aad: String): Sealed {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(aad.toByteArray())
        return Sealed(b64(iv), b64(cipher.doFinal(plain)))
    }

    /** Null when the key, the data or the context is not the one it was sealed with. */
    fun open(key: ByteArray, iv: String, data: String, aad: String): ByteArray? = runCatching {
        // Exactly what seal() makes: a 12-byte nonce and a full 128-bit tag.
        val nonce = unb64(iv)
        require(nonce.size == 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(aad.toByteArray())
        cipher.doFinal(unb64(data))
    }.getOrNull()

    // ----------------------------------------------------------------------- pairing codes

    fun newCode(): String = buildString { repeat(16) { append(ALPHABET[random.nextInt(32)]) } }

    /** What was typed or scanned, made into a code; null when it can't be one. */
    fun cleanCode(typed: String): String? = clean(typed, 16)

    private fun clean(typed: String, length: Int): String? {
        // Root locale: in Turkish "i" would become "İ", which no code has.
        val code = typed.uppercase(java.util.Locale.ROOT).filter { it.isLetterOrDigit() }.replace('O', '0').replace('I', '1').replace('L', '1')
        return code.takeIf { it.length == length && it.all { c -> c in ALPHABET } }
    }

    // ----------------------------------------------------------------------- the recovery code

    /** A recovery code: 24 symbols at random (120 bits). Shown once, never kept and never sent. */
    fun newRecoveryCode(): String = buildString { repeat(RECOVERY_LENGTH) { append(ALPHABET[random.nextInt(32)]) } }

    fun cleanRecoveryCode(typed: String): String? = clean(typed, RECOVERY_LENGTH)

    private fun recoveryKey(code: String): ByteArray = hkdf(code.toByteArray(), RECOVERY_SALT, RECOVERY_INFO)

    /** The vault key, sealed so that only the code opens it. */
    fun sealRecovery(vaultKey: ByteArray, code: String): Sealed = seal(recoveryKey(code), vaultKey, AAD_RECOVERY)

    /** Null when the code is not the one it was sealed with. */
    fun openRecovery(code: String, iv: String, data: String): ByteArray? = open(recoveryKey(code), iv, data, AAD_RECOVERY)?.takeIf { it.size == 32 }

    fun pairId(code: String) = code.substring(0, 4)
    private fun secret(code: String) = code.substring(4).toByteArray()

    /** "7K3Q-X9M2-VBD5-N8RT" for reading out. */
    fun pretty(code: String) = code.chunked(4).joinToString("-")

    // ----------------------------------------------------------------------- pairing

    class Request(val pub: String, val name: String, val mac: String)
    class Reply(val pub: String, val iv: String, val data: String, val mac: String)

    private val curve: ECParameterSpec by lazy {
        AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }.getParameterSpec(ECParameterSpec::class.java)
    }

    private fun newPair(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    private fun fixed32(n: BigInteger): ByteArray {
        val raw = n.toByteArray().let { if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }
        return ByteArray(32).also { System.arraycopy(raw, 0, it, 32 - raw.size, raw.size) }
    }

    private fun encodePublic(key: PublicKey): ByteArray {
        val point = (key as ECPublicKey).w
        return byteArrayOf(4) + fixed32(point.affineX) + fixed32(point.affineY)
    }

    private fun decodePublic(raw: ByteArray): PublicKey {
        require(raw.size == 65 && raw[0] == 4.toByte()) { "not an uncompressed point" }
        val point = ECPoint(BigInteger(1, raw.copyOfRange(1, 33)), BigInteger(1, raw.copyOfRange(33, 65)))
        return KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(point, curve))
    }

    fun privateFromScalar(scalar: ByteArray): PrivateKey = KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(BigInteger(1, scalar), curve))
    fun scalarOf(key: PrivateKey): ByteArray = fixed32((key as ECPrivateKey).s)

    private fun hmacBytes(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(data)

    /** HKDF-SHA256, one block (32 bytes). */
    private fun hkdf(secret: ByteArray, salt: String, info: String): ByteArray =
        hmacBytes(hmacBytes(salt.toByteArray(), secret), info.toByteArray() + byteArrayOf(1))

    /** Salt = the pairing id, info = [WRAP_INFO]. */
    private fun wrapKey(shared: ByteArray, pid: String): ByteArray = hkdf(shared, pid, WRAP_INFO)

    private fun agree(private: PrivateKey, otherPublic: String): ByteArray =
        KeyAgreement.getInstance("ECDH").apply { init(private); doPhase(decodePublic(unb64(otherPublic)), true) }.generateSecret()

    /** The new device: a one-time key pair and the request to upload. Keep the private key until the reply comes. */
    fun makeRequest(code: String, name: String): Pair<Request, PrivateKey> {
        val pair = newPair()
        val pub = b64(encodePublic(pair.public))
        return Request(pub, name, b64(hmac(secret(code), "$REQUEST_MAC\n$pub\n$name"))) to pair.private
    }

    private fun same(a: ByteArray, b: ByteArray) = MessageDigest.isEqual(a, b)

    fun requestIsGenuine(code: String, request: Request): Boolean =
        runCatching { same(unb64(request.mac), hmac(secret(code), "$REQUEST_MAC\n${request.pub}\n${request.name}")) }.getOrDefault(false)

    /** The approving device: null when the request was not made by whoever has the code. */
    fun makeReply(code: String, request: Request, vaultKey: ByteArray): Reply? {
        if (!requestIsGenuine(code, request)) return null
        val pair = newPair()
        val shared = runCatching { agree(pair.private, request.pub) }.getOrNull() ?: return null
        val sealed = seal(wrapKey(shared, pairId(code)), vaultKey, "$WRAP_INFO\n${pairId(code)}")
        val pub = b64(encodePublic(pair.public))
        return Reply(pub, sealed.iv, sealed.data, b64(hmac(secret(code), "$REPLY_MAC\n${request.pub}\n$pub\n${sealed.iv}\n${sealed.data}")))
    }

    /** The new device: the vault key, or null when anything about the reply is off. */
    fun openReply(code: String, request: Request, private: PrivateKey, reply: Reply): ByteArray? = runCatching {
        val expected = hmac(secret(code), "$REPLY_MAC\n${request.pub}\n${reply.pub}\n${reply.iv}\n${reply.data}")
        if (!same(unb64(reply.mac), expected)) return null
        open(wrapKey(agree(private, reply.pub), pairId(code)), reply.iv, reply.data, "$WRAP_INFO\n${pairId(code)}")
    }.getOrNull()
}
