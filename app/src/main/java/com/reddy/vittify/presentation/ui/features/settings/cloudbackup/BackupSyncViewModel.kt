package com.reddy.vittify.presentation.ui.features.settings.cloudbackup

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.reddy.vittify.R
import com.reddy.vittify.data.cloud.BackupSchedule
import com.reddy.vittify.data.cloud.CloudFileInfo
import com.reddy.vittify.data.cloud.CloudProviderConfig
import com.reddy.vittify.data.cloud.CloudProviderType
import com.reddy.vittify.data.cloud.DeviceSyncSchedule
import com.reddy.vittify.data.cloud.SyncStatus
import com.reddy.vittify.data.cloud.engine.CloudBackupManager
import com.reddy.vittify.data.cloud.engine.CloudSyncEngine
import com.reddy.vittify.data.cloud.providers.GoogleDriveStorageProvider
import com.reddy.vittify.data.cloud.providers.WebDavStorageProvider
import com.reddy.vittify.data.cloud.security.CloudCredentialStore
import com.reddy.vittify.data.cloud.worker.CloudBackupWorker
import com.reddy.vittify.data.cloud.worker.DeviceSyncWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class BackupSyncViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cloudBackupManager: CloudBackupManager,
    private val cloudSyncEngine: CloudSyncEngine,
    private val cloudCredentialStore: CloudCredentialStore,
    private val webDavProvider: WebDavStorageProvider,
    private val googleDriveProvider: GoogleDriveStorageProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupSyncState())
    val uiState: StateFlow<BackupSyncState> = _uiState.asStateFlow()

    init {
        loadInitialState()
    }

    private fun loadInitialState() {
        viewModelScope.launch {
            val loadedState = withContext(Dispatchers.IO) {
                logAppFingerprint()
                val gConfig = cloudCredentialStore.getGoogleDriveConfig()
                BackupSyncState(
                    activeProviderType = cloudCredentialStore.getActiveProviderType(),
                    webDavConfig = cloudCredentialStore.getWebDavConfig(),
                    googleDriveConfig = gConfig,
                    isGoogleDriveSignedIn = gConfig.isConfigured && gConfig.accountEmail.isNotBlank(),
                    backupSchedule = cloudCredentialStore.getBackupSchedule(),
                    deviceSyncSchedule = cloudCredentialStore.getDeviceSyncSchedule(),
                    retentionLimit = cloudCredentialStore.getRetentionLimit(),
                    isE2eEnabled = cloudCredentialStore.isE2eEncryptionEnabled(),
                    e2ePassphrase = cloudCredentialStore.getE2ePassphrase(),
                    lastBackupTime = cloudCredentialStore.getLastBackupTimestamp(),
                    lastSyncTime = cloudCredentialStore.getLastSyncTimestamp()
                )
            }
            _uiState.value = loadedState
            loadRemoteSnapshots()
        }
    }

    private fun logAppFingerprint() {
        try {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val info = context.packageManager.getPackageInfo(context.packageName, flags)
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                info.signatures
            }
            signatures?.forEach { signature ->
                val md = MessageDigest.getInstance("SHA-1")
                val digest = md.digest(signature.toByteArray())
                val hex = digest.joinToString(":") { "%02X".format(it) }
                Log.d("AppFingerprint", "CURRENT SHA-1: $hex")
            }
        } catch (e: Exception) {
            Log.e("AppFingerprint", "Error getting fingerprint", e)
        }
    }

    fun setActiveProviderType(type: CloudProviderType) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                cloudCredentialStore.setActiveProviderType(type)
            }
            _uiState.update { it.copy(activeProviderType = type, connectionTestResult = null) }
            if (type != CloudProviderType.LOCAL_ONLY) {
                loadRemoteSnapshots()
            } else {
                _uiState.update { it.copy(remoteSnapshots = persistentListOf(), isLoadingSnapshots = false) }
            }
        }
    }

    fun updateWebDavConfig(url: String, username: String, passwordOrToken: String, isEnabled: Boolean) {
        val config = CloudProviderConfig.WebDavConfig(
            url = url.trim(),
            username = username.trim(),
            passwordOrToken = passwordOrToken,
            isEnabled = isEnabled
        )
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                cloudCredentialStore.saveWebDavConfig(config)
            }
            _uiState.update {
                it.copy(
                    webDavConfig = config,
                    remoteSnapshots = if (isEnabled) it.remoteSnapshots else persistentListOf(),
                    isLoadingSnapshots = false,
                    connectionTestResult = if (isEnabled) "WebDAV configuration saved" else "WebDAV disabled",
                    isConnectionTestSuccess = true
                )
            }
            if (isEnabled) {
                loadRemoteSnapshots()
            }
        }
    }

    fun handleGoogleSignInResult(account: GoogleSignInAccount?) {
        if (account == null) {
            _uiState.update {
                it.copy(
                    connectionTestResult = context.getString(R.string.google_signin_failed_null),
                    isConnectionTestSuccess = false
                )
            }
            return
        }
        val email = account.email.orEmpty()
        if (email.isBlank()) {
            _uiState.update {
                it.copy(
                    connectionTestResult = context.getString(R.string.google_signin_failed_no_email),
                    isConnectionTestSuccess = false
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true) }
            try {
                val config = withContext(Dispatchers.IO) {
                    val token = GoogleAuthUtil.getToken(
                        context,
                        email,
                        "oauth2:https://www.googleapis.com/auth/drive.appdata"
                    ) ?: throw IllegalStateException(context.getString(R.string.err_token_null))

                    CloudProviderConfig.GoogleDriveConfig(
                        accountEmail = email,
                        accessToken = token,
                        isEnabled = true
                    ).also { cloudCredentialStore.saveGoogleDriveConfig(it) }
                }

                _uiState.update {
                    it.copy(
                        googleDriveConfig = config,
                        isGoogleDriveSignedIn = true,
                        isTestingConnection = false,
                        connectionTestResult = context.getString(R.string.signed_in_as_format, email),
                        isConnectionTestSuccess = true
                    )
                }
                loadRemoteSnapshots()
            } catch (e: UserRecoverableAuthException) {
                Log.i("CloudBackupVM", "Triggering user recovery intent for consent")
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        recoverableAuthIntent = e.intent
                    )
                }
            } catch (e: Exception) {
                Log.e("CloudBackupVM", "Google sign-in token acquisition failed: ${e.javaClass.name}", e)
                val errorMsg = when {
                    e.message?.contains("NETWORK_ERROR") == true -> context.getString(R.string.err_network)
                    e.message?.contains("BAD_AUTHENTICATION") == true -> context.getString(R.string.err_auth_failed_retry)
                    else -> e.message ?: e.javaClass.simpleName
                }
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionTestResult = context.getString(R.string.auth_failed_format, errorMsg),
                        isConnectionTestSuccess = false
                    )
                }
            }
        }
    }

    fun clearRecoverableAuthIntent() {
        _uiState.update { it.copy(recoverableAuthIntent = null) }
    }

    fun onGoogleDriveSignOut() {
        val config = CloudProviderConfig.GoogleDriveConfig(
            accountEmail = "",
            accessToken = "",
            isEnabled = false
        )
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                cloudCredentialStore.saveGoogleDriveConfig(config)
            }
            _uiState.update {
                it.copy(
                    googleDriveConfig = config,
                    isGoogleDriveSignedIn = false,
                    remoteSnapshots = persistentListOf(),
                    connectionTestResult = null
                )
            }
        }
    }

    fun deleteEverythingFromGoogleDrive() {
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = SyncStatus.Syncing(context.getString(R.string.deleting_google_drive_data))) }
            val result = cloudBackupManager.deleteEverythingFromCloud()
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(syncStatus = SyncStatus.Success(context.getString(R.string.google_drive_data_deleted_success)))
                }
                loadRemoteSnapshots()
            } else {
                val errorMsg = result.exceptionOrNull()?.message
                    ?: context.getString(R.string.failed_delete_google_drive_data)
                _uiState.update { it.copy(syncStatus = SyncStatus.Error(errorMsg)) }
            }
        }
    }

    fun deleteSyncedDataFromGoogleDrive() {
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = SyncStatus.Syncing(context.getString(R.string.deleting_google_drive_synced_data))) }
            val result = cloudBackupManager.deleteSyncedDataFromCloud()
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(syncStatus = SyncStatus.Success(context.getString(R.string.google_drive_synced_data_deleted_success)))
                }
                loadRemoteSnapshots()
            } else {
                val errorMsg = result.exceptionOrNull()?.message
                    ?: context.getString(R.string.failed_delete_google_drive_synced_data)
                _uiState.update { it.copy(syncStatus = SyncStatus.Error(errorMsg)) }
            }
        }
    }

    fun testConnection(type: CloudProviderType) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, connectionTestResult = null) }
            try {
                val result = withContext(Dispatchers.IO) {
                    when (type) {
                        CloudProviderType.WEBDAV -> webDavProvider.testConnection(cloudCredentialStore.getWebDavConfig())
                        CloudProviderType.GOOGLE_DRIVE -> googleDriveProvider.testConnection(cloudCredentialStore.getGoogleDriveConfig())
                        CloudProviderType.LOCAL_ONLY -> Result.success(true)
                    }
                }
                if (result.isSuccess) {
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            connectionTestResult = context.getString(R.string.connection_verified),
                            isConnectionTestSuccess = true
                        )
                    }
                } else {
                    val msg = result.exceptionOrNull()?.message ?: context.getString(R.string.verification_failed)
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            connectionTestResult = context.getString(R.string.connection_failed_format, msg),
                            isConnectionTestSuccess = false
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionTestResult = context.getString(R.string.error_testing_connection_format, e.message ?: ""),
                        isConnectionTestSuccess = false
                    )
                }
            }
        }
    }

    fun clearConnectionTestResult() {
        _uiState.update { it.copy(connectionTestResult = null) }
    }

    fun performManualBackup() {
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = SyncStatus.BackingUp(0, 100, context.getString(R.string.starting_cloud_backup))) }
            val result = cloudBackupManager.performBackup { progress ->
                _uiState.update {
                    it.copy(syncStatus = SyncStatus.BackingUp(progress, 100, context.getString(R.string.uploading_to_cloud_format, progress)))
                }
            }
            if (result.isSuccess) {
                val lastTime = System.currentTimeMillis()
                _uiState.update {
                    it.copy(
                        syncStatus = SyncStatus.Success(context.getString(R.string.backup_uploaded_success)),
                        lastBackupTime = lastTime
                    )
                }
                loadRemoteSnapshots()
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: context.getString(R.string.cloud_backup_failed)
                _uiState.update { it.copy(syncStatus = SyncStatus.Error(errorMsg)) }
            }
        }
    }

    fun performManualSync() {
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = SyncStatus.Syncing(context.getString(R.string.synchronizing_devices))) }
            val result = cloudSyncEngine.synchronize { progress ->
                _uiState.update {
                    it.copy(syncStatus = SyncStatus.Syncing(context.getString(R.string.syncing_devices_format, progress)))
                }
            }
            if (result.isSuccess) {
                val syncData = result.getOrNull()
                val lastTime = System.currentTimeMillis()
                _uiState.update {
                    it.copy(
                        syncStatus = SyncStatus.Success(
                            if (syncData != null) {
                                context.getString(R.string.sync_complete_format, syncData.peersSynced, syncData.importedTransactions)
                            } else {
                                context.getString(R.string.backup_uploaded_success)
                            }
                        ),
                        lastSyncTime = lastTime
                    )
                }
                loadRemoteSnapshots()
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: context.getString(R.string.device_sync_failed)
                _uiState.update { it.copy(syncStatus = SyncStatus.Error(errorMsg)) }
            }
        }
    }

    fun restoreSnapshot(fileInfo: CloudFileInfo) {
        viewModelScope.launch {
            val storedPassphrase = withContext(Dispatchers.IO) { cloudCredentialStore.getE2ePassphrase() }
            if (fileInfo.name.endsWith(".enc") && storedPassphrase.isBlank()) {
                _uiState.update {
                    it.copy(
                        showRestorePassphraseDialog = true,
                        restoreTargetFile = fileInfo,
                        restorePassphraseError = null
                    )
                }
                return@launch
            }
            executeRestore(fileInfo)
        }
    }

    fun retryRestoreWithPassphrase(passphrase: String) {
        val fileInfo = _uiState.value.restoreTargetFile ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                cloudCredentialStore.setE2ePassphrase(passphrase)
            }
            _uiState.update {
                it.copy(
                    e2ePassphrase = passphrase,
                    isE2eEnabled = true,
                    showRestorePassphraseDialog = false,
                    restoreTargetFile = null,
                    restorePassphraseError = null
                )
            }
            executeRestore(fileInfo)
        }
    }

    fun dismissRestorePassphraseDialog() {
        _uiState.update {
            it.copy(
                showRestorePassphraseDialog = false,
                restoreTargetFile = null,
                restorePassphraseError = null
            )
        }
    }

    private fun executeRestore(fileInfo: CloudFileInfo) {
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = SyncStatus.Restoring(0, 100, context.getString(R.string.downloading_snapshot))) }
            val result = cloudBackupManager.restoreBackup(fileInfo) { progress ->
                _uiState.update {
                    it.copy(syncStatus = SyncStatus.Restoring(progress, 100, context.getString(R.string.restoring_data_format, progress)))
                }
            }
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        syncStatus = SyncStatus.Success(context.getString(R.string.snapshot_restored_success)),
                        restorePassphraseError = null
                    )
                }
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: context.getString(R.string.failed_restore_snapshot)
                val isDecryptFailure = fileInfo.name.endsWith(".enc") && (
                    errorMsg.contains("decrypt", ignoreCase = true) ||
                        errorMsg.contains("passphrase", ignoreCase = true)
                    )
                if (isDecryptFailure) {
                    _uiState.update {
                        it.copy(
                            syncStatus = SyncStatus.Idle,
                            showRestorePassphraseDialog = true,
                            restoreTargetFile = fileInfo,
                            restorePassphraseError = errorMsg
                        )
                    }
                } else {
                    _uiState.update { it.copy(syncStatus = SyncStatus.Error(errorMsg)) }
                }
            }
        }
    }

    fun deleteSnapshot(fileInfo: CloudFileInfo) {
        viewModelScope.launch {
            val result = cloudBackupManager.deleteBackup(fileInfo)
            if (result.isSuccess) {
                loadRemoteSnapshots()
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: context.getString(R.string.unknown_error)
                Log.e("CloudBackupVM", "Failed to delete remote snapshot ${fileInfo.name}")
                _uiState.update { it.copy(syncStatus = SyncStatus.Error("Failed to delete snapshot: $errorMsg")) }
            }
        }
    }

    fun setBackupSchedule(schedule: BackupSchedule) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                cloudCredentialStore.setBackupSchedule(schedule)
                CloudBackupWorker.updateSchedule(context, schedule)
                DeviceSyncWorker.updateSchedule(context, cloudCredentialStore.getDeviceSyncSchedule(), schedule)
            }
            _uiState.update { it.copy(backupSchedule = schedule) }
        }
    }

    fun setDeviceSyncSchedule(schedule: DeviceSyncSchedule) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                cloudCredentialStore.setDeviceSyncSchedule(schedule)
                DeviceSyncWorker.updateSchedule(context, schedule, cloudCredentialStore.getBackupSchedule())
            }
            _uiState.update { it.copy(deviceSyncSchedule = schedule) }
        }
    }

    fun setRetentionLimit(limit: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                cloudCredentialStore.setRetentionLimit(limit)
            }
            _uiState.update { it.copy(retentionLimit = limit) }
        }
    }

    fun setE2eEncryption(enabled: Boolean, passphrase: String) {
        viewModelScope.launch {
            val effectivePassphrase = withContext(Dispatchers.IO) {
                cloudCredentialStore.setE2eEncryptionEnabled(enabled)
                if (passphrase.isNotBlank()) {
                    cloudCredentialStore.setE2ePassphrase(passphrase)
                }
                cloudCredentialStore.getE2ePassphrase()
            }
            _uiState.update { it.copy(isE2eEnabled = enabled, e2ePassphrase = effectivePassphrase) }
        }
    }

    fun loadRemoteSnapshots() {
        viewModelScope.launch {
            if (_uiState.value.activeProviderType == CloudProviderType.LOCAL_ONLY) {
                _uiState.update { it.copy(remoteSnapshots = persistentListOf(), isLoadingSnapshots = false) }
                return@launch
            }
            _uiState.update { it.copy(isLoadingSnapshots = true) }
            val result = cloudBackupManager.listRemoteBackups()
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        remoteSnapshots = (result.getOrNull() ?: emptyList()).toImmutableList(),
                        isLoadingSnapshots = false
                    )
                }
            } else {
                val error = result.exceptionOrNull()?.message ?: context.getString(R.string.unknown_error)
                _uiState.update {
                    it.copy(
                        remoteSnapshots = persistentListOf(),
                        isLoadingSnapshots = false,
                        connectionTestResult = context.getString(R.string.failed_list_backups_format, error),
                        isConnectionTestSuccess = false
                    )
                }
            }
        }
    }

    fun dismissSyncStatus() {
        _uiState.update { it.copy(syncStatus = SyncStatus.Idle) }
    }
}
