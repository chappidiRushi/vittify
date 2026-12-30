package com.reddy.vittify.data.sync.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable

@Keep
@Immutable
data class DiscoveredNearbyDevice(
    val endpointId: String,
    val deviceId: String,
    val deviceName: String
)

@Keep
@Immutable
data class IncomingPairRequest(
    val endpointId: String,
    val deviceId: String,
    val deviceName: String,
    val authDigits: String
)

@Keep
@Immutable
sealed class OutgoingPairState {
    data object Idle : OutgoingPairState()

    data class Requesting(
        val endpointId: String,
        val targetDeviceName: String,
        val authDigits: String? = null
    ) : OutgoingPairState()

    data class Failed(
        val reason: String
    ) : OutgoingPairState()
}

@Keep
data class NearbyPairingResult(
    val clusterId: String,
    val secretKeyBase64: String,
    val partnerDeviceId: String,
    val partnerDeviceName: String,
    val isAccepter: Boolean
)

@Keep
data class PairingTransferPayload(
    val clusterId: String,
    val secretKeyBase64: String,
    val senderDeviceId: String,
    val senderDeviceName: String,
    val isAck: Boolean = false
)
