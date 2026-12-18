package com.reddy.vittify.webcompanion.crypto

import com.reddy.vittify.webcompanion.network.EncryptedEnvelope
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cryptographic engine for the Web Companion local Wi-Fi protocol:
 * - Ephemeral ECDH (secp256r1 / P-256) key agreement for Forward Secrecy
 * - PBKDF2-HMAC-SHA256 password key derivation with per-challenge random salt
 * - HKDF-SHA256 separation into AES-256-GCM session key and HMAC-SHA256 auth key
 * - AES-256-GCM authenticated envelopes with monotonic sequence AAD
 */
@Singleton
class CompanionCryptoEngine @Inject constructor() {

    companion object {
        const val PBKDF2_ITERATIONS = 100_000
        const val NONCE_BYTES = 16
        const val SALT_BYTES = 16
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val AES_KEY_BYTES = 32
        private const val PASSWORD_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }

    data class HandshakeKeys(
        val sessionKey: SecretKey,
        val authKey: ByteArray,
    )

    private val secureRandom = SecureRandom()

    fun generateRandomBytes(length: Int): ByteArray =
        ByteArray(length).also { secureRandom.nextBytes(it) }

    /**
     * Generates an unambiguous pairing passphrase formatted as XXXX-XXXX-XX.
     */
    fun generatePairingPassword(groups: IntArray = intArrayOf(4, 4, 2)): String {
        return groups.joinToString("-") { len ->
            buildString(len) {
                repeat(len) {
                    append(PASSWORD_ALPHABET[secureRandom.nextInt(PASSWORD_ALPHABET.length)])
                }
            }
        }
    }

    fun generateEphemeralEcKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        return generator.generateKeyPair()
    }

    fun encodePublicKeyBase64(publicKey: PublicKey): String =
        Base64.getEncoder().encodeToString(publicKey.encoded)

    fun decodePublicKeyBase64(spkiBase64: String): PublicKey {
        val bytes = Base64.getDecoder().decode(spkiBase64)
        val factory = KeyFactory.getInstance("EC")
        return factory.generatePublic(X509EncodedKeySpec(bytes))
    }

    fun deriveSharedSecret(privateKey: PrivateKey, peerPublicKey: PublicKey): ByteArray {
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(privateKey)
        agreement.doPhase(peerPublicKey, true)
        return agreement.generateSecret()
    }

    fun derivePsk(
        password: String,
        salt: ByteArray,
        iterations: Int = PBKDF2_ITERATIONS,
    ): ByteArray {
        val spec = PBEKeySpec(password.trim().toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    fun hkdfSha256(
        ikm: ByteArray,
        salt: ByteArray,
        info: ByteArray,
        length: Int = AES_KEY_BYTES,
    ): ByteArray {
        val effectiveSalt = if (salt.isEmpty()) ByteArray(32) else salt
        val prk = hmacSha256(effectiveSalt, ikm)
        val result = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            mac.update(t)
            mac.update(info)
            mac.update(counter.toByte())
            t = mac.doFinal()
            val copyLen = minOf(t.size, length - offset)
            System.arraycopy(t, 0, result, offset, copyLen)
            offset += copyLen
            counter++
        }
        return result
    }

    fun deriveHandshakeKeys(
        sharedSecret: ByteArray,
        psk: ByteArray,
        clientNonce: ByteArray,
        serverNonce: ByteArray,
    ): HandshakeKeys {
        val ikm = ByteArray(sharedSecret.size + psk.size)
        System.arraycopy(sharedSecret, 0, ikm, 0, sharedSecret.size)
        System.arraycopy(psk, 0, ikm, sharedSecret.size, psk.size)

        val hkdfSalt = ByteArray(clientNonce.size + serverNonce.size)
        System.arraycopy(clientNonce, 0, hkdfSalt, 0, clientNonce.size)
        System.arraycopy(serverNonce, 0, hkdfSalt, clientNonce.size, serverNonce.size)

        val sessionKeyBytes = hkdfSha256(
            ikm = ikm,
            salt = hkdfSalt,
            info = "vittify-session-aes-gcm-v1".toByteArray(StandardCharsets.UTF_8),
            length = AES_KEY_BYTES,
        )
        val authKeyBytes = hkdfSha256(
            ikm = ikm,
            salt = hkdfSalt,
            info = "vittify-auth-mac-v1".toByteArray(StandardCharsets.UTF_8),
            length = AES_KEY_BYTES,
        )
        return HandshakeKeys(
            sessionKey = SecretKeySpec(sessionKeyBytes, "AES"),
            authKey = authKeyBytes,
        )
    }

    fun buildTranscript(
        challengeId: String,
        clientNonceB64: String,
        serverNonceB64: String,
        clientPubB64: String,
        serverPubB64: String,
    ): ByteArray {
        val text = "vittify-web-v1|$challengeId|$clientNonceB64|$serverNonceB64|$clientPubB64|$serverPubB64"
        return text.toByteArray(StandardCharsets.UTF_8)
    }

    /**
     * Computes a compact 16-byte SHA-256 fingerprint (Base64Url, unpadded) binding the browser
     * and phone ephemeral keys + nonces inside a QR pairing code against LAN MitM tampering.
     */
    fun computeQrFingerprintBase64Url(
        qrId: String,
        clientNonceB64: String,
        serverNonceB64: String,
        clientPubB64: String,
        serverPubB64: String,
    ): String {
        val input = "vittify-web-qr-v1|$qrId|$clientNonceB64|$serverNonceB64|$clientPubB64|$serverPubB64"
            .toByteArray(StandardCharsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(input)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest.copyOf(16))
    }

    fun decodeBase64Url(value: String): ByteArray? =
        runCatching { Base64.getUrlDecoder().decode(value) }.getOrNull()

    fun constantTimeEqualsBase64Url(aBase64Url: String, bBase64Url: String): Boolean {
        val a = decodeBase64Url(aBase64Url) ?: return false
        val b = decodeBase64Url(bBase64Url) ?: return false
        return MessageDigest.isEqual(a, b)
    }

    fun computeProof(authKey: ByteArray, role: String, transcript: ByteArray): String {
        val prefix = "$role|".toByteArray(StandardCharsets.UTF_8)
        val input = ByteArray(prefix.size + transcript.size)
        System.arraycopy(prefix, 0, input, 0, prefix.size)
        System.arraycopy(transcript, 0, input, prefix.size, transcript.size)
        return Base64.getEncoder().encodeToString(hmacSha256(authKey, input))
    }

    fun constantTimeEqualsBase64(aBase64: String, bBase64: String): Boolean {
        val a = runCatching { Base64.getDecoder().decode(aBase64) }.getOrNull() ?: return false
        val b = runCatching { Base64.getDecoder().decode(bBase64) }.getOrNull() ?: return false
        return MessageDigest.isEqual(a, b)
    }

    fun encryptEnvelope(
        sessionId: String,
        seq: Long,
        direction: String,
        plaintextUtf8: String,
        sessionKey: SecretKey,
    ): EncryptedEnvelope {
        val iv = generateRandomBytes(GCM_IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, sessionKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD("$sessionId|$seq|$direction".toByteArray(StandardCharsets.UTF_8))
        val ciphertext = cipher.doFinal(plaintextUtf8.toByteArray(StandardCharsets.UTF_8))
        val encoder = Base64.getEncoder()
        return EncryptedEnvelope(
            sid = sessionId,
            seq = seq,
            iv = encoder.encodeToString(iv),
            ct = encoder.encodeToString(ciphertext),
        )
    }

    fun decryptEnvelope(
        envelope: EncryptedEnvelope,
        direction: String,
        sessionKey: SecretKey,
    ): String {
        val decoder = Base64.getDecoder()
        val iv = decoder.decode(envelope.iv)
        require(iv.size == GCM_IV_BYTES) { "Invalid IV size" }
        val ciphertext = decoder.decode(envelope.ct)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, sessionKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD("${envelope.sid}|${envelope.seq}|$direction".toByteArray(StandardCharsets.UTF_8))
        val plaintext = cipher.doFinal(ciphertext)
        return String(plaintext, StandardCharsets.UTF_8)
    }
}
