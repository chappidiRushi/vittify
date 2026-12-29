package com.reddy.vittify.presentation.ui.features.sync.p2p

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.dao.SyncChangeDao
import com.reddy.vittify.data.sync.engine.P2pSyncEngine
import com.reddy.vittify.data.sync.model.PairedDevice
import com.reddy.vittify.data.sync.qr.P2pPairingParser
import com.reddy.vittify.data.sync.qr.QrCodeGenerator
import com.reddy.vittify.data.sync.qr.QrCodeScanner
import com.reddy.vittify.data.sync.security.P2pCryptoEngine
import com.reddy.vittify.data.sync.transport.ConnectionState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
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
data class P2pSyncUiState(
    val isSyncEnabled: Boolean = false,
    val isLocalP2pEnabled: Boolean = true,
    val isRemoteP2pEnabled: Boolean = false,
    val clusterId: String? = null,
    val secretKeyBase64: String? = null,
    val deviceId: String = "",
    val deviceName: String = "",
    val connectionState: ConnectionState = ConnectionState.Idle,
    val localConnectionState: ConnectionState = ConnectionState.Idle,
    val remoteConnectionState: ConnectionState = ConnectionState.Idle,
    val lastSyncTimestamp: Long = 0L,
    val pendingChangesCount: Int = 0,
    val pairedDevices: ImmutableList<PairedDevice> = persistentListOf(),
    val showQrDialog: Boolean = false,
    val qrBitmap: Bitmap? = null,
    val showPairCodeDialog: Boolean = false,
    val pairingCodeInput: String = "",
    val pairingCodeError: String? = null,
    val showRenameDialog: Boolean = false,
    val renameTargetDeviceId: String? = null,
    val renameTargetInitialName: String = "",
    val statusBanner: String? = null
)

@HiltViewModel
class P2pSyncViewModel @Inject constructor(
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val syncEngine: P2pSyncEngine,
    private val syncChangeDao: SyncChangeDao,
    private val cryptoEngine: P2pCryptoEngine
) : ViewModel() {

    companion object {
        private const val TAG = "P2pSyncViewModel"
    }

    private val _uiState = MutableStateFlow(
        P2pSyncUiState(
            isSyncEnabled = p2pPreferences.isSyncEnabled(),
            isLocalP2pEnabled = p2pPreferences.isLocalP2pEnabled(),
            isRemoteP2pEnabled = p2pPreferences.isRemoteP2pEnabled(),
            clusterId = p2pPreferences.getClusterId(),
            secretKeyBase64 = p2pPreferences.getSecretKeyBase64(),
            deviceId = p2pPreferences.getDeviceId(),
            deviceName = p2pPreferences.getDeviceName(),
            localConnectionState = syncEngine.localConnectionState.value,
            remoteConnectionState = syncEngine.remoteConnectionState.value,
            lastSyncTimestamp = p2pPreferences.getLastSyncTimestamp(),
            pairedDevices = p2pPreferences.getPairedDevices().toImmutableList()
        )
    )
    val uiState: StateFlow<P2pSyncUiState> = _uiState.asStateFlow()

    init {
        observeEngineAndCounts()
        observePreferences()

        if (p2pPreferences.isSyncEnabled() && !syncEngine.isSyncRunning()) {
            syncEngine.startSync()
        }
    }

    private fun observeEngineAndCounts() {
        combine(
            syncEngine.connectionState,
            syncEngine.localConnectionState,
            syncEngine.remoteConnectionState,
            syncChangeDao.observePendingChangesCount()
        ) { connection, local, remote, pendingCount ->
            listOf(connection, local, remote, pendingCount)
        }.onEach { values ->
            _uiState.update {
                it.copy(
                    connectionState = values[0] as ConnectionState,
                    localConnectionState = values[1] as ConnectionState,
                    remoteConnectionState = values[2] as ConnectionState,
                    pendingChangesCount = values[3] as Int
                )
            }
        }.launchIn(viewModelScope)
    }

    private fun observePreferences() {
        combine(
            p2pPreferences.pairedDevicesFlow,
            p2pPreferences.lastSyncTimestampFlow,
            p2pPreferences.deviceNameFlow,
            p2pPreferences.localP2pEnabledFlow,
            p2pPreferences.remoteP2pEnabledFlow
        ) { devices, lastSync, deviceName, localEnabled, remoteEnabled ->
            PreferenceSnapshot(devices.toImmutableList(), lastSync, deviceName, localEnabled, remoteEnabled)
        }.onEach { snap ->
            _uiState.update { current ->
                val hasDevices = snap.devices.isNotEmpty()
                current.copy(
                    pairedDevices = snap.devices,
                    lastSyncTimestamp = snap.lastSync,
                    deviceName = snap.deviceName,
                    isLocalP2pEnabled = snap.localEnabled,
                    isRemoteP2pEnabled = snap.remoteEnabled,
                    showQrDialog = if (hasDevices) false else current.showQrDialog,
                    showPairCodeDialog = if (hasDevices) false else current.showPairCodeDialog
                )
            }
        }.launchIn(viewModelScope)
    }

    private data class PreferenceSnapshot(
        val devices: ImmutableList<PairedDevice>,
        val lastSync: Long,
        val deviceName: String,
        val localEnabled: Boolean,
        val remoteEnabled: Boolean
    )

    fun retryConnection() {
        _uiState.update { it.copy(statusBanner = "Reconnecting to devices...") }
        syncEngine.retryConnection()
    }

    fun toggleSync(enabled: Boolean) {
        if (!enabled) {
            syncEngine.stopSync()
            p2pPreferences.setInitialDataSeeded(false)
            p2pPreferences.setSyncEnabled(false)
            _uiState.update { it.copy(isSyncEnabled = false) }
        } else if (_uiState.value.clusterId == null) {
            createNewCluster()
        } else {
            p2pPreferences.setSyncEnabled(true)
            _uiState.update { it.copy(isSyncEnabled = true) }
            syncEngine.startSync()
        }
    }

    fun createNewCluster() {
        viewModelScope.launch(Dispatchers.Default) {
            val clusterId = "vittify-" + UUID.randomUUID().toString().take(8)
            val secretKey = cryptoEngine.deriveKey(clusterId)
            val keyBase64 = cryptoEngine.keyToBase64(secretKey)

            p2pPreferences.savePairingConfig(clusterId, keyBase64)
            _uiState.update {
                it.copy(
                    isSyncEnabled = true,
                    clusterId = clusterId,
                    secretKeyBase64 = keyBase64
                )
            }

            generateQrCode(clusterId)
            syncEngine.startSync()
        }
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
            val bitmap = QrCodeGenerator.generateQrBitmap(pairingUri, 720)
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
                            statusBanner = if (it.showPairCodeDialog) null else "Cannot pair with yourself"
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

    fun scanQrCode(context: Context) {
        val scanner = QrCodeScanner(context)
        scanner.scan(
            onSuccess = { result -> applyPairingInput(result) },
            onFailure = { e ->
                Log.w(TAG, "QR scan failed or cancelled", e)
                _uiState.update { it.copy(statusBanner = "QR scan cancelled or unavailable") }
            }
        )
    }

    private fun pairWithCluster(
        clusterId: String,
        secretKeyBase64: String,
        partnerDeviceId: String? = null,
        partnerDeviceName: String? = null
    ) {
        p2pPreferences.savePairingConfig(clusterId, secretKeyBase64)
        if (!partnerDeviceId.isNullOrBlank()) {
            p2pPreferences.recordPairedDevice(
                PairedDevice(
                    deviceId = partnerDeviceId,
                    deviceName = partnerDeviceName ?: "Android Device",
                    lastSeen = System.currentTimeMillis()
                )
            )
        }
        _uiState.update {
            it.copy(
                isSyncEnabled = true,
                clusterId = clusterId,
                secretKeyBase64 = secretKeyBase64,
                showPairCodeDialog = false,
                pairingCodeError = null,
                showQrDialog = false,
                statusBanner = if (!partnerDeviceId.isNullOrBlank()) {
                    "Successfully paired to sync group!"
                } else {
                    "Joined sync group. Searching for devices..."
                }
            )
        }
        syncEngine.restartSync()
    }

    fun triggerManualSync() {
        syncEngine.triggerManualSync()
        _uiState.update { it.copy(statusBanner = "Sync requested...") }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun toggleLocalP2p(enabled: Boolean) {
        p2pPreferences.setLocalP2pEnabled(enabled)
        _uiState.update { it.copy(isLocalP2pEnabled = enabled) }
        if (_uiState.value.isSyncEnabled) {
            syncEngine.restartSync()
        }
    }

    fun toggleRemoteP2p(enabled: Boolean) {
        p2pPreferences.setRemoteP2pEnabled(enabled)
        _uiState.update { it.copy(isRemoteP2pEnabled = enabled) }
        if (_uiState.value.isSyncEnabled) {
            syncEngine.restartSync()
        }
    }

    fun openRenameDialog(targetDeviceId: String?, initialName: String) {
        _uiState.update {
            it.copy(
                showRenameDialog = true,
                renameTargetDeviceId = targetDeviceId,
                renameTargetInitialName = initialName
            )
        }
    }

    fun dismissRenameDialog() {
        _uiState.update {
            it.copy(
                showRenameDialog = false,
                renameTargetDeviceId = null,
                renameTargetInitialName = ""
            )
        }
    }

    fun confirmRename(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        val targetId = _uiState.value.renameTargetDeviceId
        if (targetId == null) {
            p2pPreferences.setDeviceName(trimmed)
            _uiState.update { it.copy(deviceName = trimmed) }
            syncEngine.broadcastDeviceName(trimmed)
        } else {
            p2pPreferences.renamePairedDevice(targetId, trimmed)
        }
        dismissRenameDialog()
    }

    fun unpairAndReset() {
        viewModelScope.launch {
            syncEngine.unpair(notifyPartner = true)
            _uiState.update {
                it.copy(
                    isSyncEnabled = false,
                    clusterId = null,
                    secretKeyBase64 = null,
                    pairedDevices = persistentListOf(),
                    lastSyncTimestamp = 0L,
                    qrBitmap = null,
                    statusBanner = "Sync group reset and unpaired"
                )
            }
        }
    }
}
