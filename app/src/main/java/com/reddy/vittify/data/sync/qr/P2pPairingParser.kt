package com.reddy.vittify.data.sync.qr

import android.net.Uri
import android.util.Log
import com.reddy.vittify.data.sync.security.P2pCryptoEngine
import java.security.SecureRandom

/**
 * Shared parser, readable code generator, and URI builder for P2P pairing codes and QR payloads.
 * Avoids duplicating URI parsing and self-pairing validation across ViewModels.
 */
object P2pPairingParser {
    private const val TAG = "P2pPairingParser"
    const val URI_SCHEME = "vittify"
    const val URI_HOST = "sync"

    private val secureRandom = SecureRandom()

    // Short (3-6 char), unmistakable words so "vittify-<word>-<2 digits>" stays under 15 chars
    // without prefix hyphens when used as a Google Nearby serviceId suffix.
    private val CODE_WORDS = listOf(
        "amber", "apple", "aqua", "bamboo", "berry", "birch", "bloom", "breeze",
        "cedar", "cherry", "cloud", "clover", "comet", "coral", "cozy", "crisp",
        "daisy", "dawn", "delta", "dune", "ember", "fern", "flame", "flora",
        "forest", "frost", "garden", "ginger", "harbor", "hazel", "honey", "iris",
        "ivory", "jade", "jasper", "kiwi", "lagoon", "lark", "lemon", "lilac",
        "lime", "lotus", "lunar", "mango", "maple", "meadow", "melon", "mint",
        "mist", "moon", "moss", "nectar", "oasis", "ocean", "olive", "opal",
        "orchid", "palm", "peach", "pearl", "pebble", "petal", "pine", "plum",
        "poppy", "prism", "quartz", "rain", "reed", "ridge", "river", "robin",
        "rose", "ruby", "sage", "sand", "shell", "sierra", "sky", "snow",
        "solar", "spark", "spruce", "star", "stone", "stream", "sugar", "sunny",
        "terra", "thyme", "tide", "tulip", "valley", "velvet", "violet", "wave",
        "willow", "wind", "zen", "zephyr"
    )

    fun generateReadableClusterId(): String {
        val word = CODE_WORDS[secureRandom.nextInt(CODE_WORDS.size)]
        val digits = 10 + secureRandom.nextInt(90)
        return "vittify-$word-$digits"
    }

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
                input.lowercase().startsWith("vittify-") -> input.lowercase()
                else -> uri.getQueryParameter("cluster") ?: input
            }
            val partnerDeviceId = if (isPairingUri) uri.getQueryParameter("deviceId") else null
            val partnerDeviceName = if (isPairingUri) uri.getQueryParameter("name") else null
            Triple(cluster, partnerDeviceId, partnerDeviceName)
        }.onFailure { error ->
            Log.w(TAG, "Failed to parse pairing URI, falling back to cluster code", error)
        }.getOrNull()

        val normalizedFallback = if (input.lowercase().startsWith("vittify-")) input.lowercase() else input
        val cluster = parsed?.first?.takeIf { it.isNotBlank() } ?: normalizedFallback
        val partnerDeviceId = parsed?.second
        val partnerDeviceName = parsed?.third

        if (cluster == ownClusterId ||
            (!partnerDeviceId.isNullOrBlank() && partnerDeviceId == ownDeviceId) ||
            normalizedFallback == ownClusterId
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
