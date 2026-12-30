package com.reddy.vittify.data.sync.transport

import android.content.Context
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.reddy.vittify.data.sync.SyncJsonSerializer
import com.reddy.vittify.data.sync.model.DiscoveredNearbyDevice
import com.reddy.vittify.data.sync.model.IncomingPairRequest
import com.reddy.vittify.data.sync.model.NearbyPairingResult
import com.reddy.vittify.data.sync.model.OutgoingPairState
import com.reddy.vittify.data.sync.model.PairingTransferPayload
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NearbyP2pTransport @Inject constructor(
    @ApplicationContext private val context: Context,
    private val serializer: SyncJsonSerializer
) : P2pTransport {

    companion object {
        private const val TAG = "NearbyP2pTransport"
        private const val SERVICE_ID_PREFIX = "vittify_p2p_"
        private const val PAIRING_SERVICE_ID = "vittify_pair_v1"
    }

    override val transportType: P2pTransportType = P2pTransportType.LOCAL_NEARBY

    private val connectionsClient: ConnectionsClient by lazy {
        Nearby.getConnectionsClient(context)
    }

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingPackets = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    override fun incomingPackets(): Flow<ByteArray> = _incomingPackets.asSharedFlow()

    private val endpointNames = ConcurrentHashMap<String, String>() // endpointId -> raw advertisedName
    private val connectedEndpoints = ConcurrentHashMap<String, String>() // endpointId -> advertisedName
    private val _connectedPeers = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val connectedPeers: StateFlow<List<Pair<String, String>>> = _connectedPeers.asStateFlow()

    private var activeClusterId: String? = null
    private var currentDeviceId: String? = null
    private var currentDeviceName: String? = null
    private var isRunning = false

    // ─── Unpaired Discovery & Approval Handshake State ────────────────────────
    private val _isPairingDiscoveryActive = MutableStateFlow(false)
    val isPairingDiscoveryActive: StateFlow<Boolean> = _isPairingDiscoveryActive.asStateFlow()

    private val _discoveredPairingPeers = MutableStateFlow<List<DiscoveredNearbyDevice>>(emptyList())
    val discoveredPairingPeers: StateFlow<List<DiscoveredNearbyDevice>> = _discoveredPairingPeers.asStateFlow()

    private val _incomingPairRequest = MutableStateFlow<IncomingPairRequest?>(null)
    val incomingPairRequest: StateFlow<IncomingPairRequest?> = _incomingPairRequest.asStateFlow()

    private val _outgoingPairState = MutableStateFlow<OutgoingPairState>(OutgoingPairState.Idle)
    val outgoingPairState: StateFlow<OutgoingPairState> = _outgoingPairState.asStateFlow()

    private val _pairingCompleted = MutableSharedFlow<NearbyPairingResult>(extraBufferCapacity = 8)
    val pairingCompleted: Flow<NearbyPairingResult> = _pairingCompleted.asSharedFlow()

    private val discoveredEndpointsMap = ConcurrentHashMap<String, DiscoveredNearbyDevice>()
    private val pairingEndpointMeta = ConcurrentHashMap<String, Pair<String, String>>()
    private val pendingAckPairingCompletions = ConcurrentHashMap<Long, NearbyPairingResult>()
    private var isDiscoveryMode = false
    private var discoveryDeviceId: String? = null
    private var discoveryDeviceName: String? = null
    private var pendingOutgoingEndpointId: String? = null
    private var pendingOutgoingTargetName: String? = null
    private var pendingOutgoingClusterId: String? = null
    private var pendingOutgoingSecretKey: String? = null
    private var acceptedIncomingEndpointId: String? = null

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type == Payload.Type.BYTES) {
                val bytes = payload.asBytes()
                if (bytes != null && bytes.isNotEmpty()) {
                    _incomingPackets.tryEmit(bytes)
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            Log.d(TAG, "Connection initiated with endpoint: $endpointId (${connectionInfo.endpointName})")
            endpointNames[endpointId] = connectionInfo.endpointName
            _connectionState.value = ConnectionState.Connecting(endpointId, connectionInfo.endpointName)
            // Automatically accept incoming connections from peers in our already-paired cluster
            connectionsClient.acceptConnection(endpointId, payloadCallback)
                .addOnFailureListener { e ->
                    Log.e(TAG, "Failed to accept connection from $endpointId", e)
                }
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            if (resolution.status.isSuccess) {
                val name = endpointNames[endpointId] ?: "Vittify Device"
                val (remoteDeviceId, _) = parseAdvertisedName(name)
                // Evict any stale endpoint for the same peer (e.g. peer restarted before disconnect fired)
                var evictedStale = false
                if (remoteDeviceId.isNotBlank()) {
                    val staleIds = connectedEndpoints.entries
                        .filter { (existingId, existingName) ->
                            existingId != endpointId && parseAdvertisedName(existingName).first == remoteDeviceId
                        }
                        .map { it.key }
                    staleIds.forEach { staleId ->
                        connectedEndpoints.remove(staleId)
                        endpointNames.remove(staleId)
                        evictedStale = true
                    }
                }
                Log.d(TAG, "Successfully connected to endpoint: $endpointId ($name)")
                connectedEndpoints[endpointId] = name
                updateConnectedPeers()
                if (evictedStale) {
                    // Force a StateFlow transition so P2pSyncEngine resets interrupted sync and re-handshakes
                    _connectionState.value = ConnectionState.Connecting(endpointId, name)
                }
                _connectionState.value = ConnectionState.Connected(
                    peerCount = connectedEndpoints.size,
                    activeTransport = P2pTransportType.LOCAL_NEARBY
                )
            } else {
                Log.w(TAG, "Connection to $endpointId failed with status: ${resolution.status.statusCode}")
                connectedEndpoints.remove(endpointId)
                endpointNames.remove(endpointId)
                updateConnectedPeers()
                updateStateAfterDisconnection()
            }
        }

        override fun onDisconnected(endpointId: String) {
            Log.d(TAG, "Disconnected from endpoint: $endpointId")
            connectedEndpoints.remove(endpointId)
            endpointNames.remove(endpointId)
            updateConnectedPeers()
            updateStateAfterDisconnection()
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            Log.d(TAG, "Discovered endpoint: $endpointId (${info.endpointName})")
            val myId = currentDeviceId ?: return
            val remoteId = info.endpointName.substringBefore("|")

            // Tie-breaker: device with higher ID calls requestConnection
            val shouldInitiate = if (remoteId != info.endpointName && remoteId.isNotBlank()) {
                myId > remoteId
            } else {
                myId.hashCode() > endpointId.hashCode()
            }

            if (shouldInitiate) {
                Log.d(TAG, "Initiating connection to $endpointId ($myId > $remoteId)")
                val advertisedName = "$myId|${currentDeviceName ?: "Vittify Device"}"
                connectionsClient.requestConnection(advertisedName, endpointId, connectionLifecycleCallback)
                    .addOnSuccessListener {
                        Log.d(TAG, "Requested connection to $endpointId")
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Failed requesting connection to $endpointId", e)
                    }
            } else {
                Log.d(TAG, "Waiting for incoming connection from $endpointId ($myId <= $remoteId)")
            }
        }

        override fun onEndpointLost(endpointId: String) {
            Log.d(TAG, "Lost endpoint: $endpointId")
        }
    }

    // ─── Pairing Discovery Callbacks ──────────────────────────────────────────

    private val pairingPayloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type != Payload.Type.BYTES) return
            val bytes = payload.asBytes() ?: return
            try {
                val transfer = serializer.fromJson(String(bytes, Charsets.UTF_8), PairingTransferPayload::class.java)
                val meta = pairingEndpointMeta[endpointId]
                val partnerId = transfer.senderDeviceId.ifBlank { meta?.first.orEmpty() }
                val partnerName = transfer.senderDeviceName.ifBlank { meta?.second ?: "Partner" }

                if (!transfer.isAck) {
                    val ack = PairingTransferPayload(
                        clusterId = transfer.clusterId,
                        secretKeyBase64 = transfer.secretKeyBase64,
                        senderDeviceId = discoveryDeviceId.orEmpty(),
                        senderDeviceName = discoveryDeviceName?.ifBlank { "Vittify Device" } ?: "Vittify Device",
                        isAck = true
                    )
                    val ackBytes = serializer.toJson(ack).toByteArray(Charsets.UTF_8)
                    val ackPayload = Payload.fromBytes(ackBytes)
                    val completion = NearbyPairingResult(
                        clusterId = transfer.clusterId,
                        secretKeyBase64 = transfer.secretKeyBase64,
                        partnerDeviceId = partnerId,
                        partnerDeviceName = partnerName,
                        isAccepter = true
                    )
                    pendingAckPairingCompletions[ackPayload.id] = completion
                    connectionsClient.sendPayload(endpointId, ackPayload)
                        .addOnFailureListener { e ->
                            Log.w(TAG, "Failed sending pairing ACK payload, emitting completion locally", e)
                            if (pendingAckPairingCompletions.remove(ackPayload.id) != null) {
                                acceptedIncomingEndpointId = null
                                _incomingPairRequest.value = null
                                _pairingCompleted.tryEmit(completion)
                            }
                        }
                } else {
                    clearPendingOutgoing()
                    _outgoingPairState.value = OutgoingPairState.Idle
                    _pairingCompleted.tryEmit(
                        NearbyPairingResult(
                            clusterId = transfer.clusterId,
                            secretKeyBase64 = transfer.secretKeyBase64,
                            partnerDeviceId = partnerId,
                            partnerDeviceName = partnerName,
                            isAccepter = false
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed handling pairing transfer payload", e)
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            if (update.status == PayloadTransferUpdate.Status.SUCCESS ||
                update.status == PayloadTransferUpdate.Status.FAILURE ||
                update.status == PayloadTransferUpdate.Status.CANCELED
            ) {
                val pending = pendingAckPairingCompletions.remove(update.payloadId)
                if (pending != null) {
                    acceptedIncomingEndpointId = null
                    _incomingPairRequest.value = null
                    _pairingCompleted.tryEmit(pending)
                }
            }
        }
    }

    private val pairingConnectionCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            val (remoteId, remoteName) = parseAdvertisedName(connectionInfo.endpointName)
            pairingEndpointMeta[endpointId] = remoteId to remoteName
            val digits = connectionInfo.authenticationDigits.ifBlank { "----" }

            val isSameOutgoing = pendingOutgoingEndpointId == endpointId
            val shouldActAsInitiator = !connectionInfo.isIncomingConnection ||
                (isSameOutgoing && (discoveryDeviceId.orEmpty() > remoteId))

            if (shouldActAsInitiator) {
                if (isSameOutgoing) {
                    _outgoingPairState.value = OutgoingPairState.Requesting(
                        endpointId = endpointId,
                        targetDeviceName = remoteName,
                        authDigits = digits
                    )
                }
                connectionsClient.acceptConnection(endpointId, pairingPayloadCallback)
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Failed accepting outgoing pairing transport", e)
                        clearPendingOutgoing()
                        _outgoingPairState.value = OutgoingPairState.Failed("Could not connect to device")
                    }
            } else {
                if (isSameOutgoing) {
                    clearPendingOutgoing()
                    _outgoingPairState.value = OutgoingPairState.Idle
                }
                _incomingPairRequest.value = IncomingPairRequest(
                    endpointId = endpointId,
                    deviceId = remoteId,
                    deviceName = remoteName,
                    authDigits = digits
                )
            }
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            if (resolution.status.isSuccess) {
                if (endpointId == pendingOutgoingEndpointId) {
                    val clusterId = pendingOutgoingClusterId
                    val secretKey = pendingOutgoingSecretKey
                    val myId = discoveryDeviceId
                    val myName = discoveryDeviceName?.ifBlank { "Vittify Device" } ?: "Vittify Device"
                    if (clusterId != null && secretKey != null && myId != null) {
                        val payload = PairingTransferPayload(
                            clusterId = clusterId,
                            secretKeyBase64 = secretKey,
                            senderDeviceId = myId,
                            senderDeviceName = myName,
                            isAck = false
                        )
                        val bytes = serializer.toJson(payload).toByteArray(Charsets.UTF_8)
                        connectionsClient.sendPayload(endpointId, Payload.fromBytes(bytes))
                            .addOnFailureListener { e ->
                                Log.e(TAG, "Failed sending pairing credentials", e)
                                clearPendingOutgoing()
                                _outgoingPairState.value = OutgoingPairState.Failed("Could not send pairing info")
                            }
                    }
                }
            } else {
                val statusCode = resolution.status.statusCode
                if (endpointId == pendingOutgoingEndpointId) {
                    clearPendingOutgoing()
                    val reason = if (statusCode == ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED) {
                        "Request declined"
                    } else {
                        "Could not connect"
                    }
                    _outgoingPairState.value = OutgoingPairState.Failed(reason)
                }
                if (endpointId == acceptedIncomingEndpointId || _incomingPairRequest.value?.endpointId == endpointId) {
                    acceptedIncomingEndpointId = null
                    _incomingPairRequest.value = null
                }
                pairingEndpointMeta.remove(endpointId)
            }
        }

        override fun onDisconnected(endpointId: String) {
            pairingEndpointMeta.remove(endpointId)
            if (endpointId == pendingOutgoingEndpointId) {
                clearPendingOutgoing()
                _outgoingPairState.value = OutgoingPairState.Idle
            }
            if (endpointId == acceptedIncomingEndpointId || _incomingPairRequest.value?.endpointId == endpointId) {
                acceptedIncomingEndpointId = null
                _incomingPairRequest.value = null
            }
        }
    }

    private val pairingDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val (remoteId, remoteName) = parseAdvertisedName(info.endpointName)
            if (remoteId.isBlank() || remoteId == discoveryDeviceId) return
            discoveredEndpointsMap[endpointId] = DiscoveredNearbyDevice(
                endpointId = endpointId,
                deviceId = remoteId,
                deviceName = remoteName
            )
            publishDiscoveredPairingPeers()
        }

        override fun onEndpointLost(endpointId: String) {
            discoveredEndpointsMap.remove(endpointId)
            publishDiscoveredPairingPeers()
            if (_incomingPairRequest.value?.endpointId == endpointId) {
                _incomingPairRequest.value = null
            }
        }
    }

    fun startPairingDiscovery(deviceId: String, deviceName: String) {
        val normalizedName = deviceName.ifBlank { "Vittify Device" }
        if (isDiscoveryMode && discoveryDeviceId == deviceId && discoveryDeviceName == normalizedName) {
            return
        }

        stop()
        stopPairingDiscoveryInternal(clearDiscoveryState = true)

        discoveryDeviceId = deviceId
        discoveryDeviceName = normalizedName
        isDiscoveryMode = true
        _isPairingDiscoveryActive.value = true

        val advertisedName = "$deviceId|$normalizedName"
        val advOptions = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()
        connectionsClient.startAdvertising(advertisedName, PAIRING_SERVICE_ID, pairingConnectionCallback, advOptions)
            .addOnSuccessListener {
                Log.d(TAG, "Started pairing advertising as $normalizedName")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed starting pairing advertising", e)
            }

        val discOptions = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()
        connectionsClient.startDiscovery(PAIRING_SERVICE_ID, pairingDiscoveryCallback, discOptions)
            .addOnSuccessListener {
                Log.d(TAG, "Started pairing discovery on $PAIRING_SERVICE_ID")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed starting pairing discovery", e)
            }
    }

    fun stopPairingDiscovery() {
        stopPairingDiscoveryInternal(clearDiscoveryState = true)
    }

    private fun stopPairingDiscoveryInternal(clearDiscoveryState: Boolean) {
        val wasInDiscoveryMode = isDiscoveryMode
        isDiscoveryMode = false
        _isPairingDiscoveryActive.value = false
        // Only tear down ConnectionsClient endpoints if pairing discovery was actually running, or if no
        // cluster sync session is active; otherwise calling this after pairing/onboarding kills active sync.
        if (wasInDiscoveryMode || (!isRunning && activeClusterId == null && connectedEndpoints.isEmpty())) {
            try {
                connectionsClient.stopAdvertising()
                connectionsClient.stopDiscovery()
                connectionsClient.stopAllEndpoints()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping pairing discovery", e)
            }
        }
        if (clearDiscoveryState) {
            discoveredEndpointsMap.clear()
            pairingEndpointMeta.clear()
            pendingAckPairingCompletions.clear()
            _discoveredPairingPeers.value = emptyList()
            _incomingPairRequest.value = null
            clearPendingOutgoing()
            _outgoingPairState.value = OutgoingPairState.Idle
            acceptedIncomingEndpointId = null
        }
    }

    fun requestPairingWith(endpointId: String, clusterId: String, secretKeyBase64: String) {
        val target = discoveredEndpointsMap[endpointId] ?: run {
            _outgoingPairState.value = OutgoingPairState.Failed("Device is no longer nearby")
            return
        }
        val myId = discoveryDeviceId ?: return
        val myName = discoveryDeviceName?.ifBlank { "Vittify Device" } ?: "Vittify Device"

        pendingOutgoingEndpointId = endpointId
        pendingOutgoingTargetName = target.deviceName
        pendingOutgoingClusterId = clusterId
        pendingOutgoingSecretKey = secretKeyBase64
        _outgoingPairState.value = OutgoingPairState.Requesting(
            endpointId = endpointId,
            targetDeviceName = target.deviceName,
            authDigits = null
        )

        connectionsClient.requestConnection("$myId|$myName", endpointId, pairingConnectionCallback)
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed requesting pairing with $endpointId", e)
                clearPendingOutgoing()
                _outgoingPairState.value = OutgoingPairState.Failed("Could not reach ${target.deviceName}")
            }
    }

    fun acceptIncomingPairing(endpointId: String) {
        if (_incomingPairRequest.value?.endpointId != endpointId) return
        acceptedIncomingEndpointId = endpointId
        _incomingPairRequest.value = null
        connectionsClient.acceptConnection(endpointId, pairingPayloadCallback)
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed accepting pairing from $endpointId", e)
                acceptedIncomingEndpointId = null
            }
    }

    fun rejectIncomingPairing(endpointId: String) {
        if (_incomingPairRequest.value?.endpointId == endpointId) {
            _incomingPairRequest.value = null
        }
        connectionsClient.rejectConnection(endpointId)
            .addOnFailureListener { e ->
                Log.w(TAG, "Error rejecting pairing from $endpointId", e)
            }
    }

    fun cancelOutgoingPairing() {
        val endpointId = pendingOutgoingEndpointId
        clearPendingOutgoing()
        _outgoingPairState.value = OutgoingPairState.Idle
        if (endpointId != null) {
            connectionsClient.disconnectFromEndpoint(endpointId)
        }
    }

    fun clearOutgoingPairingError() {
        if (_outgoingPairState.value is OutgoingPairState.Failed) {
            _outgoingPairState.value = OutgoingPairState.Idle
        }
    }

    private fun clearPendingOutgoing() {
        pendingOutgoingEndpointId = null
        pendingOutgoingTargetName = null
        pendingOutgoingClusterId = null
        pendingOutgoingSecretKey = null
    }

    private fun publishDiscoveredPairingPeers() {
        _discoveredPairingPeers.value = discoveredEndpointsMap.values
            .distinctBy { it.deviceId }
            .sortedBy { it.deviceName.lowercase() }
    }

    private fun parseAdvertisedName(rawName: String): Pair<String, String> {
        val parts = rawName.split("|", limit = 2)
        return if (parts.size == 2 && parts[0].isNotBlank()) {
            parts[0] to parts[1].ifBlank { "Vittify Device" }
        } else {
            rawName to "Vittify Device"
        }
    }

    // ─── Paired Cluster Sync ──────────────────────────────────────────────────

    override fun start(clusterId: String, deviceId: String, deviceName: String) {
        val normalizedName = deviceName.ifBlank { "Vittify Device" }
        if (isRunning && activeClusterId == clusterId && currentDeviceName == normalizedName) return

        stopPairingDiscoveryInternal(clearDiscoveryState = true)
        stop()

        activeClusterId = clusterId
        currentDeviceId = deviceId
        currentDeviceName = normalizedName
        isRunning = true

        val serviceId = SERVICE_ID_PREFIX + clusterId.replace("-", "").take(15)
        _connectionState.value = ConnectionState.Searching("Searching for local devices...")

        val advOptions = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()

        val advertisedName = "$deviceId|$normalizedName"
        connectionsClient.startAdvertising(advertisedName, serviceId, connectionLifecycleCallback, advOptions)
            .addOnSuccessListener {
                Log.d(TAG, "Started advertising with serviceId: $serviceId")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to start advertising", e)
                _connectionState.value = ConnectionState.Error("Nearby advertising failed: ${e.message}")
            }

        val discOptions = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()

        connectionsClient.startDiscovery(serviceId, endpointDiscoveryCallback, discOptions)
            .addOnSuccessListener {
                Log.d(TAG, "Started discovery with serviceId: $serviceId")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to start discovery", e)
            }
    }

    override fun stop() {
        if (!isRunning) return
        isRunning = false
        try {
            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()
            connectionsClient.stopAllEndpoints()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping Nearby client", e)
        }
        connectedEndpoints.clear()
        endpointNames.clear()
        _connectedPeers.value = emptyList()
        _connectionState.value = ConnectionState.Idle
    }

    private fun updateConnectedPeers() {
        val peers = connectedEndpoints.values.mapNotNull { name ->
            val parts = name.split("|", limit = 2)
            if (parts.size == 2 && parts[0].isNotBlank()) {
                Pair(parts[0], parts[1])
            } else null
        }
        _connectedPeers.value = peers
    }

    override suspend fun broadcastPacket(packetBytes: ByteArray): Boolean {
        if (connectedEndpoints.isEmpty()) return false
        val endpoints = connectedEndpoints.keys.toList()
        return try {
            val payload = Payload.fromBytes(packetBytes)
            connectionsClient.sendPayload(endpoints, payload)
                .addOnFailureListener { e ->
                    Log.e(TAG, "Nearby async sendPayload failed for ${endpoints.size} endpoints", e)
                }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to broadcast packet to ${endpoints.size} endpoints", e)
            false
        }
    }

    private fun updateStateAfterDisconnection() {
        if (connectedEndpoints.isNotEmpty()) {
            _connectionState.value = ConnectionState.Connected(
                peerCount = connectedEndpoints.size,
                activeTransport = P2pTransportType.LOCAL_NEARBY
            )
        } else if (isRunning) {
            _connectionState.value = ConnectionState.Searching("Searching for local devices...")
        } else {
            _connectionState.value = ConnectionState.Idle
        }
    }
}
