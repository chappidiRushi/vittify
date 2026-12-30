package com.reddy.vittify.presentation.ui.features.couple

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.R
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.data.sync.dao.SyncChangeDao
import com.reddy.vittify.data.sync.engine.P2pSyncEngine
import com.reddy.vittify.data.sync.engine.SyncProgressState
import com.reddy.vittify.data.sync.model.DiscoveredNearbyDevice
import com.reddy.vittify.data.sync.model.IncomingPairRequest
import com.reddy.vittify.data.sync.model.OutgoingPairState
import com.reddy.vittify.data.sync.model.PairedDevice
import com.reddy.vittify.data.sync.qr.P2pPairingParser
import com.reddy.vittify.data.sync.qr.QrCodeGenerator
import com.reddy.vittify.data.sync.qr.QrCodeScanner
import com.reddy.vittify.data.sync.scheduler.CoupleSyncScheduler
import com.reddy.vittify.data.sync.security.P2pCryptoEngine
import com.reddy.vittify.data.sync.transport.ConnectionState
import com.reddy.vittify.presentation.common.core.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class CoupleTrackerUiState(
    val isCoupleTrackingEnabled: Boolean = false,
    val partnerUserId: String? = null,
    val partnerName: String? = null,
    val partnerProfileImageUri: Uri? = null,
    val partnerProfileBackgroundColor: Color = Color.Transparent,
    val clusterId: String? = null,
    val secretKeyBase64: String? = null,
    val myDeviceId: String = "",
    val myDeviceName: String = "",
    val connectionState: ConnectionState = ConnectionState.Idle,
    val localConnectionState: ConnectionState = ConnectionState.Idle,
    val remoteConnectionState: ConnectionState = ConnectionState.Idle,
    val isLocalP2pEnabled: Boolean = true,
    val isRemoteP2pEnabled: Boolean = false,
    val lastConnectedTimestamp: Long = 0L,
    val lastSyncTimestamp: Long = 0L,
    val pendingChangesCount: Int = 0,
    val isHourlySyncEnabled: Boolean = false,
    val shareMyData: Boolean = true,
    val partnerCanEditMyData: Boolean = true,
    val partnerCanDeleteMyData: Boolean = true,
    val partnerCanSeeMyBalances: Boolean = true,
    val partnerAllowsShareData: Boolean = true,
    val partnerAllowsEditData: Boolean = true,
    val partnerAllowsDeleteData: Boolean = true,
    val partnerAllowsSeeBalances: Boolean = true,
    val qrBitmap: Bitmap? = null,
    val isGeneratingQr: Boolean = false,
    val pairingCodeInput: String = "",
    val pairingCodeError: UiText? = null,
    val showDeviceRenameDialog: Boolean = false,
    val deviceNameInput: String = "",
    val showUnpairDialog: Boolean = false,
    val isPairingDiscoveryActive: Boolean = false,
    val nearbyDevices: ImmutableList<DiscoveredNearbyDevice> = persistentListOf(),
    val incomingPairRequest: IncomingPairRequest? = null,
    val outgoingPairState: OutgoingPairState = OutgoingPairState.Idle,
    val isSyncing: Boolean = false,
    val statusMessage: UiText? = null,
    val syncProgress: SyncProgressState = SyncProgressState()
) {
    val isPaired: Boolean
        get() = !partnerUserId.isNullOrBlank() || !partnerName.isNullOrBlank()
}

@HiltViewModel
class CoupleTrackerViewModel @Inject constructor(
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val syncEngine: P2pSyncEngine,
    private val syncChangeDao: SyncChangeDao,
    private val cryptoEngine: P2pCryptoEngine,
    private val coupleSyncScheduler: CoupleSyncScheduler
) : ViewModel() {

    companion object {
        private const val TAG = "CoupleTrackerVM"
    }

    private var isUiVisible = false
    private var hasNearbyPermissions = false

    private val _uiState = MutableStateFlow(
        CoupleTrackerUiState(
            isCoupleTrackingEnabled = p2pPreferences.isCoupleTrackingEnabled(),
            partnerUserId = p2pPreferences.getPartnerUserId(),
            partnerName = p2pPreferences.getPartnerName(),
            partnerProfileImageUri = p2pPreferences.getPartnerProfileImageUri()?.let(Uri::parse),
            partnerProfileBackgroundColor = p2pPreferences.getPartnerProfileBackgroundColor()?.let(::Color) ?: Color.Transparent,
            clusterId = p2pPreferences.getClusterId(),
            secretKeyBase64 = p2pPreferences.getSecretKeyBase64(),
            myDeviceId = p2pPreferences.getDeviceId(),
            myDeviceName = p2pPreferences.getDeviceName(),
            connectionState = syncEngine.connectionState.value,
            localConnectionState = syncEngine.localConnectionState.value,
            remoteConnectionState = syncEngine.remoteConnectionState.value,
            isLocalP2pEnabled = p2pPreferences.isLocalP2pEnabled(),
            isRemoteP2pEnabled = p2pPreferences.isRemoteP2pEnabled(),
            lastConnectedTimestamp = p2pPreferences.getLastConnectedTimestamp(),
            lastSyncTimestamp = p2pPreferences.getLastSyncTimestamp(),
            isHourlySyncEnabled = p2pPreferences.isHourlySyncEnabled(),
            shareMyData = p2pPreferences.isShareMyDataWithPartner(),
            partnerCanEditMyData = p2pPreferences.isPartnerCanEditMyData(),
            partnerCanDeleteMyData = p2pPreferences.isPartnerCanDeleteMyData(),
            partnerCanSeeMyBalances = p2pPreferences.isPartnerCanSeeMyBalances(),
            partnerAllowsShareData = p2pPreferences.isPartnerAllowsShareData(),
            partnerAllowsEditData = p2pPreferences.isPartnerAllowsEditData(),
            partnerAllowsDeleteData = p2pPreferences.isPartnerAllowsDeleteData(),
            partnerAllowsSeeBalances = p2pPreferences.isPartnerAllowsSeeBalances(),
            isPairingDiscoveryActive = syncEngine.isPairingDiscoveryActive.value,
            nearbyDevices = syncEngine.discoveredPairingPeers.value.toImmutableList(),
            incomingPairRequest = syncEngine.incomingPairRequest.value,
            outgoingPairState = syncEngine.outgoingPairState.value
        )
    )
    val uiState: StateFlow<CoupleTrackerUiState> = _uiState.asStateFlow()

    init {
        observeEngineState()
        observePairingDiscoveryState()
        observePairingPreferences()
        observeMyPrivacyPreferences()
        observePartnerPrivacyPreferences()

        val initial = _uiState.value
        if (initial.isCoupleTrackingEnabled) {
            if (initial.clusterId == null) {
                createNewCluster()
            } else if (!initial.isPaired) {
                generateQrCode(initial.clusterId)
            }
            if ((initial.isPaired || p2pPreferences.isScannerDevice()) && !syncEngine.isSyncRunning()) {
                syncEngine.startSync()
            }
        }
    }

    private fun observeEngineState() {
        combine(
            syncEngine.connectionState,
            syncEngine.localConnectionState,
            syncEngine.remoteConnectionState,
            syncEngine.isSyncingFlow,
            syncEngine.syncProgressFlow
        ) { connection, local, remote, syncing, progress ->
            EngineSnapshot(connection, local, remote, syncing, progress)
        }.onEach { snap ->
            _uiState.update { current ->
                val finishedSync = current.isSyncing && !snap.syncing
                val nextStatus = if (finishedSync) {
                    when {
                        snap.connection is ConnectionState.Connected ->
                            UiText.res(R.string.partner_msg_sync_completed)
                        current.statusMessage != null ->
                            UiText.res(R.string.partner_msg_sync_nearby_hint)
                        else -> current.statusMessage
                    }
                } else {
                    current.statusMessage
                }

                current.copy(
                    connectionState = snap.connection,
                    localConnectionState = snap.local,
                    remoteConnectionState = snap.remote,
                    isSyncing = snap.syncing,
                    syncProgress = snap.progress,
                    statusMessage = nextStatus
                )
            }
        }.launchIn(viewModelScope)

        combine(
            syncChangeDao.observePendingChangesCount(),
            syncChangeDao.observeNonAccountPendingChangesCount(),
            p2pPreferences.partnerCanSeeBalancesFlow,
            p2pPreferences.lastConnectedTimestampFlow,
            p2pPreferences.lastSyncTimestampFlow
        ) { allPending, nonAccountPending, canSeeBalances, lastConnected, lastSync ->
            val visiblePending = if (canSeeBalances) allPending else nonAccountPending
            Triple(visiblePending, lastConnected, lastSync)
        }.onEach { (pending, lastConnected, lastSync) ->
            _uiState.update {
                it.copy(
                    pendingChangesCount = pending,
                    lastConnectedTimestamp = lastConnected,
                    lastSyncTimestamp = lastSync
                )
            }
        }.launchIn(viewModelScope)
    }

    private fun observePairingDiscoveryState() {
        combine(
            syncEngine.isPairingDiscoveryActive,
            syncEngine.discoveredPairingPeers,
            syncEngine.incomingPairRequest,
            syncEngine.outgoingPairState
        ) { active, peers, incoming, outgoing ->
            DiscoverySnapshot(active, peers, incoming, outgoing)
        }.onEach { snap ->
            _uiState.update {
                it.copy(
                    isPairingDiscoveryActive = snap.active,
                    nearbyDevices = snap.peers.toImmutableList(),
                    incomingPairRequest = snap.incoming,
                    outgoingPairState = snap.outgoing
                )
            }
        }.launchIn(viewModelScope)

        syncEngine.nearbyPairingSuccessFlow
            .onEach { partnerName ->
                _uiState.update {
                    it.copy(statusMessage = UiText.res(R.string.partner_paired_toast, partnerName))
                }
                refreshDiscoveryState()
            }
            .launchIn(viewModelScope)
    }

    private fun observePairingPreferences() {
        combine(
            p2pPreferences.coupleTrackingEnabledFlow,
            p2pPreferences.partnerUserIdFlow,
            p2pPreferences.partnerNameFlow,
            p2pPreferences.clusterIdFlow,
            p2pPreferences.hourlySyncEnabledFlow
        ) { enabled, partnerId, partnerName, clusterId, hourlyEnabled ->
            PairingSnapshot(enabled, partnerId, partnerName, clusterId, hourlyEnabled)
        }.onEach { snap ->
            _uiState.update { current ->
                current.copy(
                    isCoupleTrackingEnabled = snap.enabled,
                    partnerUserId = snap.partnerId,
                    partnerName = snap.partnerName,
                    clusterId = snap.clusterId,
                    isHourlySyncEnabled = snap.hourlyEnabled
                )
            }
            if (snap.enabled && snap.clusterId != null && snap.partnerId.isNullOrBlank()) {
                generateQrCode(snap.clusterId)
            }
            refreshDiscoveryState()
        }.launchIn(viewModelScope)

        p2pPreferences.deviceNameFlow
            .onEach { name ->
                _uiState.update { it.copy(myDeviceName = name) }
                val current = _uiState.value
                if (current.isCoupleTrackingEnabled && !current.isPaired && current.clusterId != null) {
                    generateQrCode(current.clusterId)
                }
            }
            .launchIn(viewModelScope)

        combine(
            p2pPreferences.partnerProfileImageUriFlow,
            p2pPreferences.partnerProfileBackgroundColorFlow
        ) { uriStr, bgInt ->
            uriStr?.let(Uri::parse) to (bgInt?.let(::Color) ?: Color.Transparent)
        }.onEach { (uri, bg) ->
            _uiState.update {
                it.copy(
                    partnerProfileImageUri = uri,
                    partnerProfileBackgroundColor = bg
                )
            }
        }.launchIn(viewModelScope)

        combine(
            p2pPreferences.localP2pEnabledFlow,
            p2pPreferences.remoteP2pEnabledFlow
        ) { localEnabled, remoteEnabled ->
            localEnabled to remoteEnabled
        }.onEach { (localEnabled, remoteEnabled) ->
            _uiState.update {
                it.copy(isLocalP2pEnabled = localEnabled, isRemoteP2pEnabled = remoteEnabled)
            }
            refreshDiscoveryState()
        }.launchIn(viewModelScope)
    }

    private fun observeMyPrivacyPreferences() {
        combine(
            p2pPreferences.shareMyDataFlow,
            p2pPreferences.partnerCanEditFlow,
            p2pPreferences.partnerCanDeleteFlow,
            p2pPreferences.partnerCanSeeBalancesFlow
        ) { share, edit, delete, balances ->
            PrivacyQuad(share, edit, delete, balances)
        }.onEach { quad ->
            _uiState.update {
                it.copy(
                    shareMyData = quad.share,
                    partnerCanEditMyData = quad.edit,
                    partnerCanDeleteMyData = quad.delete,
                    partnerCanSeeMyBalances = quad.balances
                )
            }
        }.launchIn(viewModelScope)
    }

    private fun observePartnerPrivacyPreferences() {
        combine(
            p2pPreferences.partnerAllowsShareDataFlow,
            p2pPreferences.partnerAllowsEditDataFlow,
            p2pPreferences.partnerAllowsDeleteDataFlow,
            p2pPreferences.partnerAllowsSeeBalancesFlow
        ) { share, edit, delete, balances ->
            PrivacyQuad(share, edit, delete, balances)
        }.onEach { quad ->
            _uiState.update {
                it.copy(
                    partnerAllowsShareData = quad.share,
                    partnerAllowsEditData = quad.edit,
                    partnerAllowsDeleteData = quad.delete,
                    partnerAllowsSeeBalances = quad.balances
                )
            }
        }.launchIn(viewModelScope)
    }

    private data class EngineSnapshot(
        val connection: ConnectionState,
        val local: ConnectionState,
        val remote: ConnectionState,
        val syncing: Boolean,
        val progress: SyncProgressState
    )

    private data class DiscoverySnapshot(
        val active: Boolean,
        val peers: List<DiscoveredNearbyDevice>,
        val incoming: IncomingPairRequest?,
        val outgoing: OutgoingPairState
    )

    private data class PairingSnapshot(
        val enabled: Boolean,
        val partnerId: String?,
        val partnerName: String?,
        val clusterId: String?,
        val hourlyEnabled: Boolean
    )

    private data class PrivacyQuad(
        val share: Boolean,
        val edit: Boolean,
        val delete: Boolean,
        val balances: Boolean
    )

    fun updatePairingScreenState(isVisible: Boolean, hasPermissions: Boolean) {
        isUiVisible = isVisible
        hasNearbyPermissions = hasPermissions
        refreshDiscoveryState()
    }

    private fun refreshDiscoveryState() {
        val state = _uiState.value
        val shouldDiscover = isUiVisible &&
            hasNearbyPermissions &&
            state.isCoupleTrackingEnabled &&
            state.isLocalP2pEnabled &&
            !state.isPaired &&
            !p2pPreferences.isScannerDevice()

        if (shouldDiscover) {
            syncEngine.startPairingDiscovery()
        } else if (syncEngine.isPairingDiscoveryActive.value) {
            syncEngine.stopPairingDiscovery()
        }
    }

    fun requestNearbyPairing(endpointId: String) {
        syncEngine.requestNearbyPairing(endpointId)
    }

    fun acceptIncomingPair(endpointId: String) {
        syncEngine.acceptNearbyPairing(endpointId)
    }

    fun rejectIncomingPair(endpointId: String) {
        syncEngine.rejectNearbyPairing(endpointId)
    }

    fun cancelOutgoingPair() {
        syncEngine.cancelOutgoingNearbyPairing()
    }

    fun clearOutgoingPairError() {
        syncEngine.clearOutgoingPairingError()
    }

    fun toggleCoupleTracking(enabled: Boolean) {
        if (!enabled) {
            syncEngine.stopPairingDiscovery()
            syncEngine.stopSync()
            p2pPreferences.setInitialDataSeeded(false)
            p2pPreferences.setCoupleTrackingEnabled(false)
            _uiState.update { it.copy(isCoupleTrackingEnabled = false) }
            coupleSyncScheduler.cancelHourlySync()
        } else {
            if (_uiState.value.clusterId == null) {
                createNewCluster()
            } else {
                p2pPreferences.setCoupleTrackingEnabled(true)
                _uiState.update { it.copy(isCoupleTrackingEnabled = true) }
                if (_uiState.value.isPaired || p2pPreferences.isScannerDevice()) {
                    syncEngine.startSync()
                }
                coupleSyncScheduler.applyScheduling()
                refreshDiscoveryState()
            }
        }
    }

    fun toggleHourlySync(enabled: Boolean) {
        p2pPreferences.setHourlySyncEnabled(enabled)
        _uiState.update {
            it.copy(
                isHourlySyncEnabled = enabled,
                statusMessage = UiText.res(
                    if (enabled) R.string.partner_msg_hourly_enabled
                    else R.string.partner_msg_hourly_disabled
                )
            )
        }
        coupleSyncScheduler.applyScheduling()
    }

    fun createNewCluster() {
        viewModelScope.launch(Dispatchers.Default) {
            val clusterId = P2pPairingParser.generateReadableClusterId()
            val secretKey = cryptoEngine.deriveKey(clusterId)
            val keyBase64 = cryptoEngine.keyToBase64(secretKey)

            p2pPreferences.savePairingConfig(clusterId, keyBase64)
            p2pPreferences.setCoupleTrackingEnabled(true)
            _uiState.update {
                it.copy(
                    isCoupleTrackingEnabled = true,
                    clusterId = clusterId,
                    secretKeyBase64 = keyBase64
                )
            }

            generateQrCode(clusterId)
            coupleSyncScheduler.applyScheduling()
            refreshDiscoveryState()
        }
    }

    fun openDeviceRenameDialog() {
        _uiState.update {
            it.copy(
                showDeviceRenameDialog = true,
                deviceNameInput = it.myDeviceName
            )
        }
    }

    fun dismissDeviceRenameDialog() {
        _uiState.update { it.copy(showDeviceRenameDialog = false) }
    }

    fun updateDeviceNameInput(name: String) {
        _uiState.update { it.copy(deviceNameInput = name) }
    }

    fun saveDeviceName() {
        val trimmed = _uiState.value.deviceNameInput.trim()
        if (trimmed.isBlank()) return
        p2pPreferences.setDeviceName(trimmed)
        if (_uiState.value.isPaired) {
            syncEngine.broadcastDeviceName(trimmed)
        } else if (syncEngine.isPairingDiscoveryActive.value) {
            syncEngine.startPairingDiscovery()
        }
        _uiState.update {
            it.copy(
                myDeviceName = trimmed,
                showDeviceRenameDialog = false,
                statusMessage = UiText.res(R.string.partner_msg_device_renamed, trimmed)
            )
        }
    }

    fun setShareMyData(enabled: Boolean) {
        p2pPreferences.setShareMyDataWithPartner(enabled)
        syncEngine.onSharingPermissionsUpdated(triggerSync = enabled)
    }

    fun setPartnerCanEditMyData(enabled: Boolean) {
        p2pPreferences.setPartnerCanEditMyData(enabled)
        syncEngine.onSharingPermissionsUpdated(triggerSync = false)
    }

    fun setPartnerCanDeleteMyData(enabled: Boolean) {
        p2pPreferences.setPartnerCanDeleteMyData(enabled)
        syncEngine.onSharingPermissionsUpdated(triggerSync = false)
    }

    fun setPartnerCanSeeMyBalances(enabled: Boolean) {
        p2pPreferences.setPartnerCanSeeMyBalances(enabled)
        syncEngine.onSharingPermissionsUpdated(triggerSync = enabled)
    }

    fun triggerSync() {
        val current = _uiState.value
        if (current.isSyncing) {
            _uiState.update { it.copy(statusMessage = UiText.res(R.string.partner_msg_already_syncing)) }
            return
        }
        syncEngine.triggerManualSync()
        _uiState.update {
            it.copy(
                statusMessage = UiText.res(
                    if (current.connectionState is ConnectionState.Connected) {
                        R.string.partner_sync_progress_default
                    } else {
                        R.string.partner_msg_connecting_sync
                    }
                )
            )
        }
    }

    private fun generateQrCode(clusterId: String) {
        val myDeviceId = p2pPreferences.getDeviceId()
        val myDeviceName = p2pPreferences.getDeviceName()
        viewModelScope.launch(Dispatchers.Default) {
            _uiState.update { it.copy(isGeneratingQr = true) }
            val pairingUri = P2pPairingParser.buildPairingUri(clusterId, myDeviceId, myDeviceName)
            val bitmap = QrCodeGenerator.generateQrBitmap(pairingUri, 720)
            _uiState.update { it.copy(qrBitmap = bitmap, isGeneratingQr = false) }
        }
    }

    fun updatePairingCodeInput(input: String) {
        _uiState.update { it.copy(pairingCodeInput = input, pairingCodeError = null) }
    }

    fun applyPairingInput(rawInput: String) {
        val ownCluster = _uiState.value.clusterId ?: p2pPreferences.getClusterId()
        val ownDeviceId = p2pPreferences.getDeviceId()

        viewModelScope.launch(Dispatchers.Default) {
            when (val result = P2pPairingParser.parse(rawInput, ownCluster, ownDeviceId, cryptoEngine)) {
                is P2pPairingParser.ParseResult.SelfPairingError -> {
                    _uiState.update {
                        it.copy(
                            pairingCodeError = UiText.res(R.string.partner_self_pairing_error),
                            statusMessage = UiText.res(R.string.partner_self_pairing_error)
                        )
                    }
                }
                is P2pPairingParser.ParseResult.BlankInput -> Unit
                is P2pPairingParser.ParseResult.Valid -> {
                    p2pPreferences.setIsScannerDevice(true)
                    pairWithCluster(
                        clusterId = result.clusterId,
                        secretKeyBase64 = result.secretKeyBase64,
                        partnerDeviceId = result.partnerDeviceId,
                        partnerDeviceName = result.partnerDeviceName
                    )
                }
            }
        }
    }

    private fun pairWithCluster(
        clusterId: String,
        secretKeyBase64: String,
        partnerDeviceId: String? = null,
        partnerDeviceName: String? = null
    ) {
        syncEngine.stopPairingDiscovery()
        p2pPreferences.savePairingConfig(clusterId, secretKeyBase64)
        p2pPreferences.setCoupleTrackingEnabled(true)
        p2pPreferences.setActiveViewMode(ViewMode.COMBINED)
        val effectiveName = partnerDeviceName?.takeIf { it.isNotBlank() }
        if (!partnerDeviceId.isNullOrBlank()) {
            val savedName = effectiveName ?: "Partner"
            p2pPreferences.setPartnerUserId(partnerDeviceId)
            p2pPreferences.setPartnerName(savedName)
            p2pPreferences.recordPairedDevice(
                PairedDevice(
                    deviceId = partnerDeviceId,
                    deviceName = savedName,
                    lastSeen = System.currentTimeMillis()
                )
            )
        }
        _uiState.update { current ->
            current.copy(
                isCoupleTrackingEnabled = true,
                clusterId = clusterId,
                secretKeyBase64 = secretKeyBase64,
                partnerUserId = partnerDeviceId,
                partnerName = effectiveName,
                pairingCodeInput = "",
                pairingCodeError = null,
                statusMessage = if (!partnerDeviceId.isNullOrBlank()) {
                    UiText.res(R.string.partner_paired_toast, effectiveName ?: "Partner")
                } else {
                    UiText.res(R.string.partner_msg_joined_group)
                }
            )
        }
        syncEngine.restartSync()
        coupleSyncScheduler.applyScheduling()
    }

    fun scanQrCode(context: Context) {
        val scanner = QrCodeScanner(context)
        scanner.scan(
            onSuccess = { result ->
                applyPairingInput(result)
            },
            onFailure = { e ->
                Log.e(TAG, "QR scan failed", e)
                _uiState.update {
                    it.copy(statusMessage = UiText.res(R.string.partner_scan_failed_toast, e.message ?: ""))
                }
            }
        )
    }

    fun dismissSyncProgressModal() {
        syncEngine.dismissProgressModal()
    }

    fun showSyncProgressModal() {
        syncEngine.showProgressModal()
    }

    fun cancelSync() {
        syncEngine.cancelSync()
    }

    fun showUnpairDialog() {
        _uiState.update { it.copy(showUnpairDialog = true) }
    }

    fun dismissUnpairDialog() {
        _uiState.update { it.copy(showUnpairDialog = false) }
    }

    fun confirmUnpair() {
        coupleSyncScheduler.cancelHourlySync()
        _uiState.update {
            it.copy(
                showUnpairDialog = false,
                statusMessage = UiText.res(R.string.partner_msg_unpairing)
            )
        }
        viewModelScope.launch {
            syncEngine.unpair(notifyPartner = true)
            _uiState.update {
                it.copy(
                    isCoupleTrackingEnabled = false,
                    partnerUserId = null,
                    partnerName = null,
                    clusterId = null,
                    secretKeyBase64 = null,
                    qrBitmap = null,
                    showUnpairDialog = false,
                    statusMessage = UiText.res(R.string.partner_msg_unpaired)
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
