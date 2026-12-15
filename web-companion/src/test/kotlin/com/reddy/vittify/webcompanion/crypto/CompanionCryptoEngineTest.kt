package com.reddy.vittify.webcompanion.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class CompanionCryptoEngineTest {

    private val engine = CompanionCryptoEngine()

    @Test
    fun `ecdh plus psk handshake derives matching session keys and mutual proofs`() {
        val clientPair = engine.generateEphemeralEcKeyPair()
        val serverPair = engine.generateEphemeralEcKeyPair()

        val clientNonce = engine.generateRandomBytes(16)
        val serverNonce = engine.generateRandomBytes(16)
        val salt = engine.generateRandomBytes(16)
        val password = "TEST-PASS-99"

        val clientShared = engine.deriveSharedSecret(clientPair.private, serverPair.public)
        val serverShared = engine.deriveSharedSecret(serverPair.private, clientPair.public)

        val pskClient = engine.derivePsk(password, salt, iterations = 1_000)
        val pskServer = engine.derivePsk(password, salt, iterations = 1_000)

        val clientKeys = engine.deriveHandshakeKeys(clientShared, pskClient, clientNonce, serverNonce)
        val serverKeys = engine.deriveHandshakeKeys(serverShared, pskServer, clientNonce, serverNonce)

        val transcript = engine.buildTranscript(
            challengeId = "ch-1",
            clientNonceB64 = Base64.getEncoder().encodeToString(clientNonce),
            serverNonceB64 = Base64.getEncoder().encodeToString(serverNonce),
            clientPubB64 = engine.encodePublicKeyBase64(clientPair.public),
            serverPubB64 = engine.encodePublicKeyBase64(serverPair.public),
        )

        val clientProof = engine.computeProof(clientKeys.authKey, "client", transcript)
        val expectedClientProof = engine.computeProof(serverKeys.authKey, "client", transcript)
        assertTrue(engine.constantTimeEqualsBase64(clientProof, expectedClientProof))

        val envelope = engine.encryptEnvelope(
            sessionId = "sid-1",
            seq = 1L,
            direction = "c2s",
            plaintextUtf8 = """{"hello":"vittify"}""",
            sessionKey = clientKeys.sessionKey,
        )
        val decrypted = engine.decryptEnvelope(
            envelope = envelope,
            direction = "c2s",
            sessionKey = serverKeys.sessionKey,
        )
        assertEquals("""{"hello":"vittify"}""", decrypted)
    }

    @Test
    fun `wrong password produces mismatched proof`() {
        val clientPair = engine.generateEphemeralEcKeyPair()
        val serverPair = engine.generateEphemeralEcKeyPair()
        val clientNonce = engine.generateRandomBytes(16)
        val serverNonce = engine.generateRandomBytes(16)
        val salt = engine.generateRandomBytes(16)

        val clientShared = engine.deriveSharedSecret(clientPair.private, serverPair.public)
        val serverShared = engine.deriveSharedSecret(serverPair.private, clientPair.public)

        val clientKeys = engine.deriveHandshakeKeys(
            clientShared,
            engine.derivePsk("WRONG-PASS", salt, iterations = 1_000),
            clientNonce,
            serverNonce,
        )
        val serverKeys = engine.deriveHandshakeKeys(
            serverShared,
            engine.derivePsk("RIGHT-PASS", salt, iterations = 1_000),
            clientNonce,
            serverNonce,
        )

        val transcript = engine.buildTranscript("ch-1", "a", "b", "c", "d")
        val p1 = engine.computeProof(clientKeys.authKey, "client", transcript)
        val p2 = engine.computeProof(serverKeys.authKey, "client", transcript)
        assertFalse(engine.constantTimeEqualsBase64(p1, p2))
    }

    @Test
    fun `generated pairing password follows grouped format`() {
        val p1 = engine.generatePairingPassword()
        val p2 = engine.generatePairingPassword()
        assertEquals(12, p1.length) // XXXX-XXXX-XX
        assertEquals('-', p1[4])
        assertEquals('-', p1[9])
        assertNotEquals(p1, p2)
    }
}
