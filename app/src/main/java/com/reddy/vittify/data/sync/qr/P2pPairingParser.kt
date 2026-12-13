package com.reddy.vittify.data.sync.qr

import android.net.Uri
import android.util.Log
import com.reddy.vittify.data.sync.security.P2pCryptoEngine

/**
 * Shared parser and URI builder for P2P pairing codes and QR payloads.
 * Avoids duplicating URI parsing and self-pairing validation across ViewModels.
 */
object P2pPairingParser {
    private const val TAG = "P2pPairingParser"
    const val URI_SCHEME = "vittify"
    const val URI_HOST = "sync"

    sealed class ParseResult {
        data class Valid(
            val clusterId: String,
            val secretKeyBase64: String,
            val partnerDeviceId: String?,
            val partnerDeviceName: String?
        ) : ParseResult()

        data object SelfPairingError : ParseResult()
        data object BlankInput : ParseResult()
    }

    fun buildPairingUri(
        clusterId: String,
        deviceId: String,
        deviceName: String
    ): String {
        return "$URI_SCHEME://$URI_HOST?cluster=$clusterId" +
            "&deviceId=${Uri.encode(deviceId)}" +
            "&name=${Uri.encode(deviceName)}"
    }

    fun parse(
        rawInput: String,
        ownClusterId: String?,
        ownDeviceId: String?,
        cryptoEngine: P2pCryptoEngine
    ): ParseResult {
        val input = rawInput.trim()
        if (input.isBlank()) return ParseResult.BlankInput

        val isPairingUri = input.startsWith("$URI_SCHEME://$URI_HOST")
        val parsed = runCatching {
            val uri = Uri.parse(input)
            val cluster = when {
                isPairingUri -> uri.getQueryParameter("cluster")
                input.startsWith("vittify-") -> input
                else -> uri.getQueryParameter("cluster") ?: input
            }
            val partnerDeviceId = if (isPairingUri) uri.getQueryParameter("deviceId") else null
            val partnerDeviceName = if (isPairingUri) uri.getQueryParameter("name") else null
            Triple(cluster, partnerDeviceId, partnerDeviceName)
        }.onFailure { error ->
            Log.w(TAG, "Failed to parse pairing URI, falling back to cluster code", error)
        }.getOrNull()

        val cluster = parsed?.first?.takeIf { it.isNotBlank() } ?: input
        val partnerDeviceId = parsed?.second
        val partnerDeviceName = parsed?.third

        if (cluster == ownClusterId ||
            (!partnerDeviceId.isNullOrBlank() && partnerDeviceId == ownDeviceId) ||
            input == ownClusterId
        ) {
            return ParseResult.SelfPairingError
        }

        val derivedKey = cryptoEngine.deriveKey(cluster)
        val keyBase64 = cryptoEngine.keyToBase64(derivedKey)
        return ParseResult.Valid(
            clusterId = cluster,
            secretKeyBase64 = keyBase64,
            partnerDeviceId = partnerDeviceId,
            partnerDeviceName = partnerDeviceName
        )
    }
}
