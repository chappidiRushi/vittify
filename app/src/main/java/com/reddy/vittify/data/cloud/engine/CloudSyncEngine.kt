package com.reddy.vittify.data.cloud.engine

import android.content.Context
import android.net.Uri
import android.util.Log
import com.reddy.vittify.data.backup.BackupConfiguration
import com.reddy.vittify.data.backup.BackupExporter
import com.reddy.vittify.data.backup.BackupImporter
import com.reddy.vittify.data.backup.ExportResult
import com.reddy.vittify.data.backup.ImportResult
import com.reddy.vittify.data.backup.ImportStrategy
import com.reddy.vittify.data.cloud.CloudSyncResult
import com.reddy.vittify.data.cloud.security.BackupEncryptionEngine
import com.reddy.vittify.data.cloud.security.CloudCredentialStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Engine implementing differential multi-device synchronization modeled on Cashew (`syncClient.dart`).
 */
@Singleton
class CloudSyncEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupExporter: BackupExporter,
    private val backupImporter: BackupImporter,
    private val cloudBackupManager: CloudBackupManager,
    private val cloudCredentialStore: CloudCredentialStore,
    private val encryptionEngine: BackupEncryptionEngine
) {

    companion object {
        const val SYNC_FOLDER = "vittify_sync"
    }

    /**
     * Perform differential synchronization across devices via the active cloud provider.
     */
    suspend fun synchronize(progressListener: ((Int) -> Unit)? = null): Result<CloudSyncResult> = withContext(Dispatchers.IO) {
        val (provider, providerConfig) = cloudBackupManager.getActiveProvider()
            ?: return@withContext Result.failure(IllegalStateException("No active or configured cloud storage provider."))

        try {
            val deviceId = cloudCredentialStore.getDeviceId()
            val isEncrypted = cloudCredentialStore.isE2eEncryptionEnabled()
            val passphrase = cloudCredentialStore.getE2ePassphrase()
            if (isEncrypted && passphrase.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("E2E encryption is enabled, but no passphrase is set.")
                )
            }

            val ext = if (isEncrypted) ".enc" else ".zip"
            val syncFileName = "sync-$deviceId$ext"
            val remoteSyncPath = "$SYNC_FOLDER/$syncFileName"

            progressListener?.invoke(10)
            // Step 1: Export local state snapshot (encrypting when E2E is enabled) and publish to sync folder
            val exportResult = backupExporter.exportBackup(BackupConfiguration())
            if (exportResult !is ExportResult.Success) {
                val errorMsg = if (exportResult is ExportResult.Error) exportResult.message else "Sync local export failed"
                return@withContext Result.failure(Exception(errorMsg))
            }

            val localUploadFile = prepareUploadFile(exportResult.file, isEncrypted, passphrase)
                ?: return@withContext Result.failure(Exception("Failed to encrypt sync snapshot."))
            val uploadResult = provider.uploadFile(localUploadFile, remoteSyncPath, providerConfig) { upProg ->
                progressListener?.invoke(10 + (upProg * 25 / 100))
            }

            if (localUploadFile.exists()) localUploadFile.delete()

            if (uploadResult.isFailure) {
                return@withContext Result.failure(uploadResult.exceptionOrNull() ?: Exception("Failed to publish local sync state."))
            }

            progressListener?.invoke(40)

            // Step 2: List remote sync snapshots and discover peer devices using exact peer IDs
            val listResult = provider.listFiles(SYNC_FOLDER, providerConfig)
            if (listResult.isFailure) {
                return@withContext Result.failure(listResult.exceptionOrNull() ?: Exception("Failed to list remote sync files."))
            }

            val allSyncFiles = listResult.getOrNull() ?: emptyList()
            val peerSyncFiles = allSyncFiles.filter { file ->
                val peerId = extractSyncPeerId(file.name)
                peerId != null && peerId != deviceId
            }

            var peersSynced = 0
            var totalTransactionsImported = 0
            var totalCategoriesImported = 0
            var anyChangesMerged = false

            val cacheDir = File(context.cacheDir, "peer_syncs")
            if (!cacheDir.exists()) cacheDir.mkdirs()

            // Step 3: Compare timestamps and merge new peer updates
            for ((index, peerFile) in peerSyncFiles.withIndex()) {
                val peerId = extractSyncPeerId(peerFile.name) ?: continue
                val lastSyncedTime = cloudCredentialStore.getPeerLastSyncedTimestamp(peerId)

                // If remote peer file is newer than when we last synced with this peer
                if (peerFile.lastModified > lastSyncedTime) {
                    val peerExt = if (peerFile.name.endsWith(".enc")) ".enc" else ".zip"
                    val peerDestFile = File(cacheDir, "peer_$peerId$peerExt")
                    val downResult = provider.downloadFile(peerFile.path, peerDestFile, providerConfig)
                    if (downResult.isSuccess && peerDestFile.exists()) {
                        var importFile = peerDestFile
                        var decryptedTemp: File? = null
                        val needsDecrypt = peerExt == ".enc" || encryptionEngine.isEncryptedBackup(peerDestFile)
                        val canImport = if (needsDecrypt) {
                            if (passphrase.isBlank()) {
                                false
                            } else {
                                decryptedTemp = File(cacheDir, "peer_${peerId}_decrypted.zip")
                                val decRes = encryptionEngine.decryptFile(peerDestFile, decryptedTemp!!, passphrase)
                                if (decRes.isSuccess && decryptedTemp!!.exists()) {
                                    importFile = decryptedTemp!!
                                    true
                                } else {
                                    false
                                }
                            }
                        } else {
                            true
                        }

                        if (canImport) {
                            val importResult = backupImporter.importBackup(Uri.fromFile(importFile), ImportStrategy.MERGE)
                            if (importResult is ImportResult.Success) {
                                totalTransactionsImported += importResult.importedTransactions
                                totalCategoriesImported += importResult.importedCategories
                                if (importResult.importedTransactions > 0 || importResult.importedCategories > 0) {
                                    anyChangesMerged = true
                                }
                                peersSynced++
                                cloudCredentialStore.setPeerLastSyncedTimestamp(peerId, peerFile.lastModified)
                            }
                        }
                        if (decryptedTemp?.exists() == true) decryptedTemp.delete()
                        if (peerDestFile.exists()) peerDestFile.delete()
                    }
                }
                val currentProgress = 40 + ((index + 1) * 45 / peerSyncFiles.size.coerceAtLeast(1))
                progressListener?.invoke(currentProgress)
            }

            // Step 4: If we merged incoming peer updates into our local database, re-publish our updated state
            if (anyChangesMerged) {
                val updatedExport = backupExporter.exportBackup(BackupConfiguration())
                if (updatedExport is ExportResult.Success) {
                    val updatedUploadFile = prepareUploadFile(updatedExport.file, isEncrypted, passphrase)
                    if (updatedUploadFile != null) {
                        provider.uploadFile(updatedUploadFile, remoteSyncPath, providerConfig)
                        if (updatedUploadFile.exists()) updatedUploadFile.delete()
                    }
                }
            }

            cloudCredentialStore.setLastSyncTimestamp(System.currentTimeMillis())
            progressListener?.invoke(100)

            Result.success(
                CloudSyncResult(
                    peersSynced = peersSynced,
                    importedTransactions = totalTransactionsImported,
                    importedCategories = totalCategoriesImported
                )
            )
        } catch (e: Exception) {
            Log.e("CloudSyncEngine", "Synchronization failed", e)
            Result.failure(e)
        }
    }

    private fun extractSyncPeerId(fileName: String): String? {
        if (!fileName.startsWith("sync-")) return null
        val suffix = when {
            fileName.endsWith(".enc") -> ".enc"
            fileName.endsWith(".zip") -> ".zip"
            else -> return null
        }
        return fileName.removePrefix("sync-").removeSuffix(suffix).takeIf { it.isNotBlank() }
    }

    private fun prepareUploadFile(plainZip: File, isEncrypted: Boolean, passphrase: String): File? {
        if (!isEncrypted) return plainZip
        val encFile = File(context.cacheDir, "${plainZip.nameWithoutExtension}.enc")
        val encRes = encryptionEngine.encryptFile(plainZip, encFile, passphrase)
        if (plainZip.exists()) plainZip.delete()
        return if (encRes.isSuccess && encFile.exists()) {
            encFile
        } else {
            if (encFile.exists()) encFile.delete()
            null
        }
    }
}
