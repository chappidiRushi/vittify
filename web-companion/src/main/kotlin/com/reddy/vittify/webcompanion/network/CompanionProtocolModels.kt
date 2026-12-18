package com.reddy.vittify.webcompanion.network

import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(
    val service: String = "vittify-web-companion",
    val protocolVersion: Int = 1,
    val deviceName: String,
    val requiresAuth: Boolean = true,
)

@Serializable
data class AuthChallengeRequest(
    val clientEphemeralPubKey: String,
    val clientNonce: String,
)

@Serializable
data class AuthChallengeResponse(
    val challengeId: String,
    val serverEphemeralPubKey: String,
    val salt: String,
    val serverNonce: String,
    val iterations: Int,
)

@Serializable
data class AuthVerifyRequest(
    val challengeId: String,
    val clientProof: String,
    val clientLabel: String = "Browser",
)

@Serializable
data class AuthVerifyResponse(
    val sessionId: String,
    val serverProof: String,
    val expiresInSeconds: Long,
)

@Serializable
data class QrAuthInitRequest(
    val clientEphemeralPubKey: String,
    val clientNonce: String,
)

@Serializable
data class QrAuthInitResponse(
    val qrId: String,
    val serverEphemeralPubKey: String,
    val serverNonce: String,
    val expiresInSeconds: Long,
)

@Serializable
data class QrAuthStatusResponse(
    val status: String,
    val expiresInSeconds: Long,
)

@Serializable
data class QrAuthClaimRequest(
    val qrId: String,
    val clientProof: String,
    val clientLabel: String = "Browser",
)

/**
 * AES-256-GCM encrypted envelope carrying authenticated payloads after login.
 */
@Serializable
data class EncryptedEnvelope(
    val sid: String,
    val seq: Long,
    val iv: String,
    val ct: String,
)

@Serializable
data class WsFramePayload(
    val type: String,
    val timestampEpochMs: Long,
    val dataJson: String? = null,
)

@Serializable
data class ApiErrorResponse(
    val code: String,
    val message: String,
)
