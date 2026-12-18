package com.reddy.vittify.webcompanion.session

import com.reddy.vittify.webcompanion.crypto.CompanionCryptoEngine
import com.reddy.vittify.webcompanion.network.AuthChallengeRequest
import com.reddy.vittify.webcompanion.network.AuthVerifyRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class CompanionSessionManagerTest {

    private val crypto = CompanionCryptoEngine()
    private val manager = CompanionSessionManager(crypto)

    @Test
    fun `full challenge verify and monotonic replay protection works`() {
        manager.configurePassword("VITT-2026-AB")

        val clientPair = crypto.generateEphemeralEcKeyPair()
        val clientNonce = crypto.generateRandomBytes(16)
        val clientNonceB64 = Base64.getEncoder().encodeToString(clientNonce)
        val clientPubB64 = crypto.encodePublicKeyBase64(clientPair.public)

        val challenge = manager.createChallenge(
            AuthChallengeRequest(
                clientEphemeralPubKey = clientPubB64,
                clientNonce = clientNonceB64,
            ),
            clientIp = "192.168.1.10",
            nowMs = 1_000L,
        )

        val serverPub = crypto.decodePublicKeyBase64(challenge.serverEphemeralPubKey)
        val shared = crypto.deriveSharedSecret(clientPair.private, serverPub)
        val salt = Base64.getDecoder().decode(challenge.salt)
        val serverNonce = Base64.getDecoder().decode(challenge.serverNonce)
        val psk = crypto.derivePsk("VITT-2026-AB", salt, challenge.iterations)
        val keys = crypto.deriveHandshakeKeys(shared, psk, clientNonce, serverNonce)

        val transcript = crypto.buildTranscript(
            challengeId = challenge.challengeId,
            clientNonceB64 = clientNonceB64,
            serverNonceB64 = challenge.serverNonce,
            clientPubB64 = clientPubB64,
            serverPubB64 = challenge.serverEphemeralPubKey,
        )
        val clientProof = crypto.computeProof(keys.authKey, "client", transcript)

        val result = manager.verifyChallenge(
            AuthVerifyRequest(
                challengeId = challenge.challengeId,
                clientProof = clientProof,
                clientLabel = "Chrome Desktop",
            ),
            clientIp = "192.168.1.10",
            nowMs = 2_000L,
        )

        assertTrue(result is AuthResult.Success)
        val sid = (result as AuthResult.Success).response.sessionId
        assertEquals(1, manager.connectedClients.value.size)

        val env1 = crypto.encryptEnvelope(sid, seq = 1L, direction = "c2s", plaintextUtf8 = "ping", sessionKey = keys.sessionKey)
        val env2 = crypto.encryptEnvelope(sid, seq = 2L, direction = "c2s", plaintextUtf8 = "second", sessionKey = keys.sessionKey)
        val env3 = crypto.encryptEnvelope(sid, seq = 3L, direction = "c2s", plaintextUtf8 = "third", sessionKey = keys.sessionKey)

        // Concurrent HTTP calls may arrive out of order within the 64-seq sliding window
        assertEquals("third", manager.decryptClientEnvelope(env3, nowMs = 3_000L))
        assertEquals("ping", manager.decryptClientEnvelope(env1, nowMs = 3_100L))
        assertEquals("second", manager.decryptClientEnvelope(env2, nowMs = 3_200L))

        // Duplicate replay of any already-processed sequence must fail
        assertNull(manager.decryptClientEnvelope(env1, nowMs = 4_000L))
        assertNull(manager.decryptClientEnvelope(env2, nowMs = 4_100L))
        assertNull(manager.decryptClientEnvelope(env3, nowMs = 4_200L))

        // Sequence older than 64-message window after seq 70 must fail
        val env70 = crypto.encryptEnvelope(sid, seq = 70L, direction = "c2s", plaintextUtf8 = "latest", sessionKey = keys.sessionKey)
        val env5Stale = crypto.encryptEnvelope(sid, seq = 5L, direction = "c2s", plaintextUtf8 = "stale", sessionKey = keys.sessionKey)
        assertEquals("latest", manager.decryptClientEnvelope(env70, nowMs = 4_500L))
        assertNull(manager.decryptClientEnvelope(env5Stale, nowMs = 4_600L))

        val serverEnv = manager.encryptServerPayload(sid, "pong", nowMs = 5_000L)
        assertNotNull(serverEnv)
        assertEquals("pong", crypto.decryptEnvelope(serverEnv!!, "s2c", keys.sessionKey))
    }

    @Test
    fun `lockout triggers after five consecutive failed verifications`() {
        manager.configurePassword("GOOD-PASS-11")
        val clientPair = crypto.generateEphemeralEcKeyPair()
        val clientPubB64 = crypto.encodePublicKeyBase64(clientPair.public)
        val clientNonceB64 = Base64.getEncoder().encodeToString(crypto.generateRandomBytes(16))

        repeat(5) { attempt ->
            val ch = manager.createChallenge(
                AuthChallengeRequest(clientPubB64, clientNonceB64),
                clientIp = "192.168.1.55",
                nowMs = 1_000L + attempt,
            )
            val res = manager.verifyChallenge(
                AuthVerifyRequest(ch.challengeId, Base64.getEncoder().encodeToString(ByteArray(32))),
                clientIp = "192.168.1.55",
                nowMs = 1_000L + attempt,
            )
            assertTrue(res is AuthResult.Rejected)
        }

        val ch6 = manager.createChallenge(
            AuthChallengeRequest(clientPubB64, clientNonceB64),
            clientIp = "192.168.1.55",
            nowMs = 2_000L,
        )
        val res6 = manager.verifyChallenge(
            AuthVerifyRequest(ch6.challengeId, Base64.getEncoder().encodeToString(ByteArray(32))),
            clientIp = "192.168.1.55",
            nowMs = 2_000L,
        )
        assertTrue(res6 is AuthResult.RateLimited)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `createChallenge rejects unconfigured or cleared password`() {
        manager.clearAll()
        val clientPair = crypto.generateEphemeralEcKeyPair()
        manager.createChallenge(
            AuthChallengeRequest(
                clientEphemeralPubKey = crypto.encodePublicKeyBase64(clientPair.public),
                clientNonce = Base64.getEncoder().encodeToString(crypto.generateRandomBytes(16)),
            ),
            clientIp = "192.168.1.10",
        )
    }
}
