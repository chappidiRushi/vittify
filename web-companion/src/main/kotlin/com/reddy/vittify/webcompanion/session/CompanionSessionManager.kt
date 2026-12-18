package com.reddy.vittify.webcompanion.session

import com.reddy.vittify.webcompanion.crypto.CompanionCryptoEngine
import com.reddy.vittify.webcompanion.network.AuthChallengeRequest
import com.reddy.vittify.webcompanion.network.AuthChallengeResponse
import com.reddy.vittify.webcompanion.network.AuthVerifyRequest
import com.reddy.vittify.webcompanion.network.AuthVerifyResponse
import com.reddy.vittify.webcompanion.network.EncryptedEnvelope
import com.reddy.vittify.webcompanion.network.QrAuthClaimRequest
import com.reddy.vittify.webcompanion.network.QrAuthInitRequest
import com.reddy.vittify.webcompanion.network.QrAuthInitResponse
import com.reddy.vittify.webcompanion.network.QrAuthStatusResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

data class ConnectedClientInfo(
    val sessionId: String,
    val label: String,
    val remoteIp: String,
    val connectedAtMs: Long,
    val lastSeenAtMs: Long,
)

sealed interface AuthResult {
    data class Success(val response: AuthVerifyResponse) : AuthResult
    data class RateLimited(val retryAfterSeconds: Long) : AuthResult
    data class Rejected(val reason: String) : AuthResult
}

sealed interface QrApprovalResult {
    data class Approved(val qrId: String) : QrApprovalResult
    data class Rejected(val reason: String) : QrApprovalResult
}

data class ParsedQrPairingPayload(
    val qrId: String,
    val secretBytes: ByteArray,
    val fingerprintB64Url: String,
)

/**
 * Manages pairing challenges, rate limiting, active encrypted sessions,
 * and replay protection for local Wi-Fi web clients.
 */
@Singleton
class CompanionSessionManager @Inject constructor(
    private val crypto: CompanionCryptoEngine,
) {
    companion object {
        private const val CHALLENGE_TTL_MS = 60_000L
        private const val QR_CHALLENGE_TTL_MS = 120_000L
        private const val QR_SECRET_BYTES = 32
        private const val SESSION_TTL_SECONDS = 3_600L
        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 60_000L
    }

    private data class PendingChallenge(
        val challengeId: String,
        val clientIp: String,
        val createdAtMs: Long,
        val sessionKey: SecretKey,
        val expectedClientProof: String,
        val serverProof: String,
    )

    private class PendingQrChallenge(
        val qrId: String,
        val clientIp: String,
        val createdAtMs: Long,
        val expiresAtMs: Long,
        val sharedSecret: ByteArray,
        val clientNonceBytes: ByteArray,
        val serverNonceBytes: ByteArray,
        val clientNonceB64: String,
        val serverNonceB64: String,
        val clientPubB64: String,
        val serverPubB64: String,
        val expectedFingerprint: String,
        var approved: Boolean = false,
        var sessionKey: SecretKey? = null,
        var expectedClientProof: String? = null,
        var serverProof: String? = null,
    )

    private data class ActiveSession(
        val sessionId: String,
        val label: String,
        val remoteIp: String,
        val sessionKey: SecretKey,
        val createdAtMs: Long,
        var lastSeenAtMs: Long,
        val expiresAtMs: Long,
        val replayLock: Any = Any(),
        var highestClientSeq: Long = 0L,
        var clientReplayBitmap: Long = 0L,
        val nextServerSeq: AtomicLong = AtomicLong(0L),
    )

    private data class FailureRecord(
        var consecutiveFailures: Int = 0,
        var lockedUntilMs: Long = 0L,
    )

    private val challenges = ConcurrentHashMap<String, PendingChallenge>()
    private val qrChallenges = ConcurrentHashMap<String, PendingQrChallenge>()
    private val sessions = ConcurrentHashMap<String, ActiveSession>()
    private val failuresByIp = ConcurrentHashMap<String, FailureRecord>()

    private val _connectedClients = MutableStateFlow<List<ConnectedClientInfo>>(emptyList())
    val connectedClients: StateFlow<List<ConnectedClientInfo>> = _connectedClients.asStateFlow()

    @Volatile
    private var activePassword: String = ""

    fun configurePassword(password: String) {
        activePassword = password
        challenges.clear()
        qrChallenges.clear()
        sessions.clear()
        failuresByIp.clear()
        publishClients()
    }

    fun clearAll() {
        activePassword = ""
        challenges.clear()
        qrChallenges.clear()
        sessions.clear()
        failuresByIp.clear()
        publishClients()
    }

    fun createChallenge(
        request: AuthChallengeRequest,
        clientIp: String,
        nowMs: Long = System.currentTimeMillis(),
    ): AuthChallengeResponse {
        require(activePassword.isNotBlank()) { "Pairing password not configured." }
        pruneExpired(nowMs)
        val challengeId = UUID.randomUUID().toString()
        val salt = crypto.generateRandomBytes(CompanionCryptoEngine.SALT_BYTES)
        val serverNonce = crypto.generateRandomBytes(CompanionCryptoEngine.NONCE_BYTES)
        val serverKeyPair = crypto.generateEphemeralEcKeyPair()

        val clientPubKey = crypto.decodePublicKeyBase64(request.clientEphemeralPubKey)
        val clientNonceBytes = Base64.getDecoder().decode(request.clientNonce)
        require(clientNonceBytes.size >= CompanionCryptoEngine.NONCE_BYTES) {
            "Client nonce too short"
        }

        val sharedSecret = crypto.deriveSharedSecret(serverKeyPair.private, clientPubKey)
        val psk = crypto.derivePsk(activePassword, salt, CompanionCryptoEngine.PBKDF2_ITERATIONS)
        val keys = crypto.deriveHandshakeKeys(sharedSecret, psk, clientNonceBytes, serverNonce)

        val encoder = Base64.getEncoder()
        val serverNonceB64 = encoder.encodeToString(serverNonce)
        val serverPubB64 = crypto.encodePublicKeyBase64(serverKeyPair.public)
        val transcript = crypto.buildTranscript(
            challengeId = challengeId,
            clientNonceB64 = request.clientNonce,
            serverNonceB64 = serverNonceB64,
            clientPubB64 = request.clientEphemeralPubKey,
            serverPubB64 = serverPubB64,
        )

        val expectedClientProof = crypto.computeProof(keys.authKey, "client", transcript)
        val serverProof = crypto.computeProof(keys.authKey, "server", transcript)

        challenges[challengeId] = PendingChallenge(
            challengeId = challengeId,
            clientIp = clientIp,
            createdAtMs = nowMs,
            sessionKey = keys.sessionKey,
            expectedClientProof = expectedClientProof,
            serverProof = serverProof,
        )

        return AuthChallengeResponse(
            challengeId = challengeId,
            serverEphemeralPubKey = serverPubB64,
            salt = encoder.encodeToString(salt),
            serverNonce = serverNonceB64,
            iterations = CompanionCryptoEngine.PBKDF2_ITERATIONS,
        )
    }

    fun verifyChallenge(
        request: AuthVerifyRequest,
        clientIp: String,
        nowMs: Long = System.currentTimeMillis(),
    ): AuthResult {
        pruneExpired(nowMs)

        val failureState = failuresByIp.computeIfAbsent(clientIp) { FailureRecord() }
        synchronized(failureState) {
            if (failureState.lockedUntilMs > nowMs) {
                val retryAfter = ((failureState.lockedUntilMs - nowMs) / 1000L).coerceAtLeast(1L)
                return AuthResult.RateLimited(retryAfter)
            }
        }

        val pending = challenges.remove(request.challengeId)
            ?: return AuthResult.Rejected("Challenge expired or invalid.")

        if (nowMs - pending.createdAtMs > CHALLENGE_TTL_MS || pending.clientIp != clientIp) {
            return AuthResult.Rejected("Challenge expired or origin mismatch.")
        }

        val valid = crypto.constantTimeEqualsBase64(request.clientProof, pending.expectedClientProof)
        if (!valid) {
            synchronized(failureState) {
                failureState.consecutiveFailures += 1
                if (failureState.consecutiveFailures >= MAX_FAILED_ATTEMPTS) {
                    failureState.lockedUntilMs = nowMs + LOCKOUT_DURATION_MS
                    failureState.consecutiveFailures = 0
                }
            }
            return AuthResult.Rejected("Incorrect pairing password.")
        }

        synchronized(failureState) {
            failureState.consecutiveFailures = 0
            failureState.lockedUntilMs = 0L
        }

        return createActiveSession(
            label = request.clientLabel,
            clientIp = clientIp,
            sessionKey = pending.sessionKey,
            serverProof = pending.serverProof,
            nowMs = nowMs,
        )
    }

    fun createQrChallenge(
        request: QrAuthInitRequest,
        clientIp: String,
        nowMs: Long = System.currentTimeMillis(),
    ): QrAuthInitResponse {
        require(activePassword.isNotBlank()) { "Web Companion is not active." }
        pruneExpired(nowMs)

        val qrId = UUID.randomUUID().toString()
        val serverNonceBytes = crypto.generateRandomBytes(CompanionCryptoEngine.NONCE_BYTES)
        val serverKeyPair = crypto.generateEphemeralEcKeyPair()

        val clientPubKey = crypto.decodePublicKeyBase64(request.clientEphemeralPubKey)
        val clientNonceBytes = Base64.getDecoder().decode(request.clientNonce)
        require(clientNonceBytes.size >= CompanionCryptoEngine.NONCE_BYTES) {
            "Client nonce too short"
        }

        val sharedSecret = crypto.deriveSharedSecret(serverKeyPair.private, clientPubKey)
        val encoder = Base64.getEncoder()
        val serverNonceB64 = encoder.encodeToString(serverNonceBytes)
        val serverPubB64 = crypto.encodePublicKeyBase64(serverKeyPair.public)
        val expectedFingerprint = crypto.computeQrFingerprintBase64Url(
            qrId = qrId,
            clientNonceB64 = request.clientNonce,
            serverNonceB64 = serverNonceB64,
            clientPubB64 = request.clientEphemeralPubKey,
            serverPubB64 = serverPubB64,
        )

        qrChallenges[qrId] = PendingQrChallenge(
            qrId = qrId,
            clientIp = clientIp,
            createdAtMs = nowMs,
            expiresAtMs = nowMs + QR_CHALLENGE_TTL_MS,
            sharedSecret = sharedSecret,
            clientNonceBytes = clientNonceBytes,
            serverNonceBytes = serverNonceBytes,
            clientNonceB64 = request.clientNonce,
            serverNonceB64 = serverNonceB64,
            clientPubB64 = request.clientEphemeralPubKey,
            serverPubB64 = serverPubB64,
            expectedFingerprint = expectedFingerprint,
        )

        return QrAuthInitResponse(
            qrId = qrId,
            serverEphemeralPubKey = serverPubB64,
            serverNonce = serverNonceB64,
            expiresInSeconds = QR_CHALLENGE_TTL_MS / 1_000L,
        )
    }

    fun getQrStatus(
        qrId: String,
        clientIp: String,
        nowMs: Long = System.currentTimeMillis(),
    ): QrAuthStatusResponse {
        pruneExpired(nowMs)
        val pending = qrChallenges[qrId]
        if (pending == null || nowMs > pending.expiresAtMs || pending.clientIp != clientIp) {
            return QrAuthStatusResponse(status = "EXPIRED", expiresInSeconds = 0L)
        }
        val remainingSeconds = ((pending.expiresAtMs - nowMs) / 1_000L).coerceAtLeast(1L)
        val status = synchronized(pending) {
            if (pending.approved) "APPROVED" else "PENDING"
        }
        return QrAuthStatusResponse(status = status, expiresInSeconds = remainingSeconds)
    }

    fun parseQrPairingPayload(rawPayload: String): ParsedQrPairingPayload? {
        val uri = runCatching { URI.create(rawPayload.trim()) }.getOrNull() ?: return null
        if (uri.scheme != "vittify" || uri.host != "web-pair") return null

        val params = parseQueryParams(uri.rawQuery ?: return null)
        if (params["v"] != "1") return null
        val qrId = params["id"]?.takeIf { it.isNotBlank() } ?: return null
        val secretRaw = params["k"]?.takeIf { it.isNotBlank() } ?: return null
        val fp = params["fp"]?.takeIf { it.isNotBlank() } ?: return null

        val secretBytes = crypto.decodeBase64Url(secretRaw) ?: return null
        if (secretBytes.size != QR_SECRET_BYTES) return null

        return ParsedQrPairingPayload(
            qrId = qrId,
            secretBytes = secretBytes,
            fingerprintB64Url = fp,
        )
    }

    fun approveQrPairing(
        rawPayload: String,
        nowMs: Long = System.currentTimeMillis(),
    ): QrApprovalResult {
        if (activePassword.isBlank()) {
            return QrApprovalResult.Rejected("Web Companion is not running.")
        }
        pruneExpired(nowMs)

        val parsed = parseQrPairingPayload(rawPayload)
            ?: return QrApprovalResult.Rejected("Not a valid Vittify Web pairing QR code.")

        val pending = qrChallenges[parsed.qrId]
            ?: return QrApprovalResult.Rejected("QR code expired. Refresh the QR in your browser and try again.")

        synchronized(pending) {
            if (nowMs > pending.expiresAtMs) {
                qrChallenges.remove(parsed.qrId)
                return QrApprovalResult.Rejected("QR code expired. Refresh the QR in your browser and try again.")
            }
            if (pending.approved) {
                return QrApprovalResult.Rejected("This QR code was already scanned.")
            }
            if (!crypto.constantTimeEqualsBase64Url(parsed.fingerprintB64Url, pending.expectedFingerprint)) {
                return QrApprovalResult.Rejected("QR security check failed. Refresh your browser and try again.")
            }

            val keys = crypto.deriveHandshakeKeys(
                sharedSecret = pending.sharedSecret,
                psk = parsed.secretBytes,
                clientNonce = pending.clientNonceBytes,
                serverNonce = pending.serverNonceBytes,
            )
            val transcript = crypto.buildTranscript(
                challengeId = pending.qrId,
                clientNonceB64 = pending.clientNonceB64,
                serverNonceB64 = pending.serverNonceB64,
                clientPubB64 = pending.clientPubB64,
                serverPubB64 = pending.serverPubB64,
            )

            pending.sessionKey = keys.sessionKey
            pending.expectedClientProof = crypto.computeProof(keys.authKey, "client", transcript)
            pending.serverProof = crypto.computeProof(keys.authKey, "server", transcript)
            pending.sharedSecret.fill(0)
            pending.approved = true
        }

        return QrApprovalResult.Approved(parsed.qrId)
    }

    fun claimQrChallenge(
        request: QrAuthClaimRequest,
        clientIp: String,
        nowMs: Long = System.currentTimeMillis(),
    ): AuthResult {
        pruneExpired(nowMs)

        val failureState = failuresByIp.computeIfAbsent(clientIp) { FailureRecord() }
        synchronized(failureState) {
            if (failureState.lockedUntilMs > nowMs) {
                val retryAfter = ((failureState.lockedUntilMs - nowMs) / 1000L).coerceAtLeast(1L)
                return AuthResult.RateLimited(retryAfter)
            }
        }

        val pending = qrChallenges[request.qrId]
            ?: return AuthResult.Rejected("QR pairing expired or invalid.")

        val sessionKey: SecretKey
        val serverProof: String
        synchronized(pending) {
            if (nowMs > pending.expiresAtMs || pending.clientIp != clientIp) {
                qrChallenges.remove(request.qrId)
                return AuthResult.Rejected("QR pairing expired or origin mismatch.")
            }
            if (!pending.approved || pending.sessionKey == null || pending.expectedClientProof == null || pending.serverProof == null) {
                return AuthResult.Rejected("Waiting for approval on your phone.")
            }
            val valid = crypto.constantTimeEqualsBase64(request.clientProof, pending.expectedClientProof!!)
            if (!valid) {
                synchronized(failureState) {
                    failureState.consecutiveFailures += 1
                    if (failureState.consecutiveFailures >= MAX_FAILED_ATTEMPTS) {
                        failureState.lockedUntilMs = nowMs + LOCKOUT_DURATION_MS
                        failureState.consecutiveFailures = 0
                    }
                }
                return AuthResult.Rejected("QR proof mismatch.")
            }
            sessionKey = pending.sessionKey!!
            serverProof = pending.serverProof!!
            qrChallenges.remove(request.qrId)
        }

        synchronized(failureState) {
            failureState.consecutiveFailures = 0
            failureState.lockedUntilMs = 0L
        }

        return createActiveSession(
            label = request.clientLabel,
            clientIp = clientIp,
            sessionKey = sessionKey,
            serverProof = serverProof,
            nowMs = nowMs,
        )
    }

    private fun createActiveSession(
        label: String,
        clientIp: String,
        sessionKey: SecretKey,
        serverProof: String,
        nowMs: Long,
    ): AuthResult.Success {
        val sessionId = UUID.randomUUID().toString()
        val cleanLabel = label.trim().ifEmpty { "Browser" }.take(40)
        sessions[sessionId] = ActiveSession(
            sessionId = sessionId,
            label = cleanLabel,
            remoteIp = clientIp,
            sessionKey = sessionKey,
            createdAtMs = nowMs,
            lastSeenAtMs = nowMs,
            expiresAtMs = nowMs + SESSION_TTL_SECONDS * 1_000L,
        )
        publishClients()

        return AuthResult.Success(
            AuthVerifyResponse(
                sessionId = sessionId,
                serverProof = serverProof,
                expiresInSeconds = SESSION_TTL_SECONDS,
            ),
        )
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val result = HashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) continue
            val k = URLDecoder.decode(pair.substring(0, eqIdx), StandardCharsets.UTF_8.name())
            val v = URLDecoder.decode(pair.substring(eqIdx + 1), StandardCharsets.UTF_8.name())
            result[k] = v
        }
        return result
    }

    fun validateSession(sessionId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val session = sessions[sessionId] ?: return false
        if (nowMs > session.expiresAtMs) {
            sessions.remove(sessionId)
            publishClients()
            return false
        }
        session.lastSeenAtMs = nowMs
        publishClients()
        return true
    }

    fun decryptClientEnvelope(
        envelope: EncryptedEnvelope,
        nowMs: Long = System.currentTimeMillis(),
    ): String? {
        val session = sessions[envelope.sid] ?: return null
        if (nowMs > session.expiresAtMs) {
            sessions.remove(envelope.sid)
            publishClients()
            return null
        }

        if (envelope.seq <= 0L) {
            return null
        }

        // Pre-check 64-sequence sliding replay window before crypto work
        synchronized(session.replayLock) {
            if (isReplayOrTooOldLocked(session, envelope.seq)) {
                return null
            }
        }

        val decrypted = runCatching {
            crypto.decryptEnvelope(envelope, direction = "c2s", sessionKey = session.sessionKey)
        }.getOrNull() ?: return null

        // Atomically commit sequence into sliding window after AEAD verification
        synchronized(session.replayLock) {
            if (isReplayOrTooOldLocked(session, envelope.seq)) {
                return null
            }
            markSeqAcceptedLocked(session, envelope.seq)
        }
        session.lastSeenAtMs = nowMs
        publishClients()
        return decrypted
    }

    private fun isReplayOrTooOldLocked(session: ActiveSession, seq: Long): Boolean {
        val highest = session.highestClientSeq
        if (seq > highest) return false
        val diff = highest - seq
        if (diff >= 64L) return true
        return ((session.clientReplayBitmap ushr diff.toInt()) and 1L) != 0L
    }

    private fun markSeqAcceptedLocked(session: ActiveSession, seq: Long) {
        val highest = session.highestClientSeq
        if (seq > highest) {
            val shift = seq - highest
            session.clientReplayBitmap = if (shift >= 64L) {
                1L
            } else {
                (session.clientReplayBitmap shl shift.toInt()) or 1L
            }
            session.highestClientSeq = seq
        } else {
            val diff = highest - seq
            session.clientReplayBitmap = session.clientReplayBitmap or (1L shl diff.toInt())
        }
    }

    fun encryptServerPayload(
        sessionId: String,
        plaintextUtf8: String,
        nowMs: Long = System.currentTimeMillis(),
    ): EncryptedEnvelope? {
        val session = sessions[sessionId] ?: return null
        if (nowMs > session.expiresAtMs) {
            sessions.remove(sessionId)
            publishClients()
            return null
        }
        val seq = session.nextServerSeq.incrementAndGet()
        session.lastSeenAtMs = nowMs
        return crypto.encryptEnvelope(
            sessionId = sessionId,
            seq = seq,
            direction = "s2c",
            plaintextUtf8 = plaintextUtf8,
            sessionKey = session.sessionKey,
        )
    }

    fun revokeSession(sessionId: String) {
        if (sessions.remove(sessionId) != null) {
            publishClients()
        }
    }

    fun hasActiveSessions(nowMs: Long = System.currentTimeMillis()): Boolean {
        pruneExpired(nowMs)
        return sessions.isNotEmpty()
    }

    private fun pruneExpired(nowMs: Long) {
        challenges.entries.removeIf { nowMs - it.value.createdAtMs > CHALLENGE_TTL_MS }
        qrChallenges.entries.removeIf { nowMs > it.value.expiresAtMs }
        val removed = sessions.entries.removeIf { nowMs > it.value.expiresAtMs }
        if (removed) publishClients()
    }

    private fun publishClients() {
        _connectedClients.value = sessions.values
            .sortedByDescending { it.lastSeenAtMs }
            .map {
                ConnectedClientInfo(
                    sessionId = it.sessionId,
                    label = it.label,
                    remoteIp = it.remoteIp,
                    connectedAtMs = it.createdAtMs,
                    lastSeenAtMs = it.lastSeenAtMs,
                )
            }
    }
}
