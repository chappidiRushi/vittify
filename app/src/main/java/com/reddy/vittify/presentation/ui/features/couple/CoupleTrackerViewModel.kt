package com.reddy.vittify.presentation.ui.features.couple

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.dao.SyncChangeDao
import com.reddy.vittify.data.sync.engine.P2pSyncEngine
import com.reddy.vittify.data.sync.engine.SyncProgressState
import com.reddy.vittify.data.sync.model.PairedDevice
import com.reddy.vittify.data.sync.qr.P2pPairingParser
import com.reddy.vittify.data.sync.qr.QrCodeGenerator
import com.reddy.vittify.data.sync.qr.QrCodeScanner
import com.reddy.vittify.data.sync.scheduler.CoupleSyncScheduler
import com.reddy.vittify.data.sync.security.P2pCryptoEngine
import com.reddy.vittify.data.sync.transport.ConnectionState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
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
    val showQrDialog: Boolean = false,
    val qrBitmap: Bitmap? = null,
    val showPairCodeDialog: Boolean = false,
    val pairingCodeInput: String = "",
    val pairingCodeError: String? = null,
    val showUnpairDialog: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val syncProgress: SyncProgressState = SyncProgressState()
)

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

    private val _uiState = MutableStateFlow(
        CoupleTrackerUiState(
            isCoupleTrackingEnabled = p2pPreferences.isCoupleTrackingEnabled(),
            partnerUserId = p2pPreferences.getPartnerUserId(),
            partnerName = p2pPreferences.getPartnerName(),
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
            partnerAllowsSeeBalances = p2pPreferences.isPartnerAllowsSeeBalances()
        )
    )
    val uiState: StateFlow<CoupleTrackerUiState> = _uiState.asStateFlow()

    init {
        observeEngineState()
        observePairingPreferences()
        observeMyPrivacyPreferences()
        observePartnerPrivacyPreferences()

        if (p2pPreferences.isCoupleTrackingEnabled() && !syncEngine.isSyncRunning()) {
            syncEngine.startSync()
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
            listOf(connection, local, remote, syncing, progress)
        }.onEach { values ->
            val connection = values[0] as ConnectionState
            val local = values[1] as ConnectionState
            val remote = values[2] as ConnectionState
            val syncing = values[3] as Boolean
            val progress = values[4] as SyncProgressState

            _uiState.update { current ->
                val finishedSync = current.isSyncing && !syncing
                val nextStatus = if (finishedSync) {
                    when {
                        connection is ConnectionState.Connected -> "Sync completed!"
                        current.statusMessage?.contains("Syncing") == true ||
                            current.statusMessage?.contains("Connecting") == true ->
                            "Sync finished. Ensure both devices are nearby."
                        else -> current.statusMessage
                    }
                } else {
                    current.statusMessage
                }

                current.copy(
                    connectionState = connection,
                    localConnectionState = local,
                    remoteConnectionState = remote,
                    isSyncing = syncing,
                    syncProgress = progress,
                    statusMessage = nextStatus
                )
            }
        }.launchIn(viewModelScope)

        combine(
            syncChangeDao.observePendingChangesCount(),
            p2pPreferences.lastConnectedTimestampFlow,
            p2pPreferences.lastSyncTimestampFlow
        ) { pending, lastConnected, lastSync ->
            Triple(pending, lastConnected, lastSync)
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
                val pairedNow = !snap.partnerId.isNullOrBlank()
                current.copy(
                    isCoupleTrackingEnabled = snap.enabled,
                    partnerUserId = snap.partnerId,
                    partnerName = snap.partnerName,
                    clusterId = snap.clusterId,
                    isHourlySyncEnabled = snap.hourlyEnabled,
                    showQrDialog = if (pairedNow) false else current.showQrDialog,
                    showPairCodeDialog = if (pairedNow) false else current.showPairCodeDialog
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

    fun retryConnection() {
        _uiState.update { it.copy(statusMessage = "Reconnecting to partner...") }
        syncEngine.retryConnection()
    }

    fun toggleCoupleTracking(enabled: Boolean) {
        if (!enabled) {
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
                syncEngine.startSync()
                coupleSyncScheduler.applyScheduling()
            }
        }
    }

    fun toggleHourlySync(enabled: Boolean) {
        p2pPreferences.setHourlySyncEnabled(enabled)
        _uiState.update { it.copy(isHourlySyncEnabled = enabled) }
        coupleSyncScheduler.applyScheduling()
        _uiState.update {
            it.copy(
                statusMessage = if (enabled) {
                    "Hourly background sync enabled (UTC hour window)"
                } else {
                    "Hourly background sync disabled"
                }
            )
        }
    }

    fun createNewCluster() {
        viewModelScope.launch(Dispatchers.Default) {
            val clusterId = "vittify-" + UUID.randomUUID().toString().take(8)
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
            syncEngine.startSync()
            coupleSyncScheduler.applyScheduling()
        }
    }

    fun setShareMyData(enabled: Boolean) {
        p2pPreferences.setShareMyDataWithPartner(enabled)
    }

    fun setPartnerCanEditMyData(enabled: Boolean) {
        p2pPreferences.setPartnerCanEditMyData(enabled)
    }

    fun setPartnerCanDeleteMyData(enabled: Boolean) {
        p2pPreferences.setPartnerCanDeleteMyData(enabled)
    }

    fun setPartnerCanSeeMyBalances(enabled: Boolean) {
        p2pPreferences.setPartnerCanSeeMyBalances(enabled)
    }

    fun triggerSync() {
        val current = _uiState.value
        if (current.isSyncing) {
            _uiState.update { it.copy(statusMessage = "Sync is already running...") }
            return
        }
        syncEngine.triggerManualSync()
        val msg = if (current.connectionState is ConnectionState.Connected) {
            "Syncing data with partner..."
        } else {
            "Connecting to partner and syncing..."
        }
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun showQrCodeDialog() {
        val clusterId = _uiState.value.clusterId ?: return
        generateQrCode(clusterId)
        _uiState.update { it.copy(showQrDialog = true) }
    }

    fun dismissQrCodeDialog() {
        _uiState.update { it.copy(showQrDialog = false) }
    }

    private fun generateQrCode(clusterId: String) {
        val myDeviceId = p2pPreferences.getDeviceId()
        val myDeviceName = p2pPreferences.getDeviceName()
        viewModelScope.launch(Dispatchers.Default) {
            val pairingUri = P2pPairingParser.buildPairingUri(clusterId, myDeviceId, myDeviceName)
            val bitmap = QrCodeGenerator.generateQrBitmap(pairingUri, 600)
            _uiState.update { it.copy(qrBitmap = bitmap) }
        }
    }

    fun showPairCodeDialog() {
        _uiState.update { it.copy(showPairCodeDialog = true, pairingCodeInput = "", pairingCodeError = null) }
    }

    fun dismissPairCodeDialog() {
        _uiState.update { it.copy(showPairCodeDialog = false, pairingCodeError = null) }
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
                            pairingCodeError = "Cannot pair with yourself",
                            statusMessage = if (it.showPairCodeDialog) null else "Cannot pair with yourself"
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
        p2pPreferences.savePairingConfig(clusterId, secretKeyBase64)
        p2pPreferences.setCoupleTrackingEnabled(true)
        if (!partnerDeviceId.isNullOrBlank()) {
            p2pPreferences.setPartnerUserId(partnerDeviceId)
            val effectiveName = partnerDeviceName?.takeIf { it.isNotBlank() } ?: "Partner"
            p2pPreferences.setPartnerName(effectiveName)
            p2pPreferences.recordPairedDevice(
                PairedDevice(
                    deviceId = partnerDeviceId,
                    deviceName = effectiveName,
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
                partnerName = partnerDeviceName,
                showPairCodeDialog = false,
                pairingCodeError = null,
                showQrDialog = false,
                statusMessage = if (!partnerDeviceId.isNullOrBlank()) {
                    "Pairing successful!"
                } else {
                    "Joined sync group. Searching for partner..."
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
                _uiState.update { it.copy(statusMessage = "QR scan failed: ${e.message}") }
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
                statusMessage = "Unpairing from partner..."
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
                    showUnpairDialog = false,
                    statusMessage = "Unpaired from partner and removed partner data"
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
