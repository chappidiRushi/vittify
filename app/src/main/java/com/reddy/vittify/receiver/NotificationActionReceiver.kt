package com.reddy.vittify.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.RemoteInput
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.model.canDeleteOwnerRecord
import com.reddy.vittify.data.sync.model.canEditOwnerRecord
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * BroadcastReceiver that handles actions from transaction notifications.
 * Supports updating merchant, category, confirming, and deleting transactions.
 */
@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var transactionRepository: TransactionRepository

    @Inject
    lateinit var p2pPreferences: P2pSyncPreferencesRepository

    companion object {
        private const val TAG = "NotificationActionReceiver"

        const val ACTION_DELETE_TRANSACTION = "com.vittifyai.tracker.ACTION_DELETE_TRANSACTION"
        const val ACTION_CONFIRM_TRANSACTION = "com.vittifyai.tracker.ACTION_CONFIRM_TRANSACTION"
        const val ACTION_CHANGE_CATEGORY = "com.vittifyai.tracker.ACTION_CHANGE_CATEGORY"
        const val ACTION_REPLY_CATEGORY = "com.vittifyai.tracker.ACTION_REPLY_CATEGORY"
        const val KEY_TEXT_REPLY = "key_category_reply"
        const val EXTRA_TRANSACTION_ID = "transaction_id"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val EXTRA_NEW_CATEGORY = "new_category"
    }

    private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val transactionId = intent.getLongExtra(EXTRA_TRANSACTION_ID, -1)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)

        if (transactionId == -1L) {
            Log.e(TAG, "No transaction ID provided")
            return
        }

        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                when (intent.action) {
                    ACTION_DELETE_TRANSACTION -> {
                        deleteTransaction(context, transactionId, notificationId)
                    }
                    ACTION_CONFIRM_TRANSACTION -> {
                        confirmTransaction(context, notificationId)
                    }
                    ACTION_CHANGE_CATEGORY -> {
                        val newCategory = intent.getStringExtra(EXTRA_NEW_CATEGORY)
                        if (newCategory != null) {
                            changeCategory(context, transactionId, newCategory, notificationId)
                        } else {
                            Log.e(TAG, "No category provided")
                        }
                    }
                    ACTION_REPLY_CATEGORY -> {
                        val results = RemoteInput.getResultsFromIntent(intent)
                        val replyText = results?.getCharSequence(KEY_TEXT_REPLY)?.toString()?.trim()
                        if (!replyText.isNullOrBlank()) {
                            handleReplyCategory(context, transactionId, replyText, notificationId)
                        } else {
                            dismissNotification(context, notificationId)
                        }
                    }
                    else -> {
                        Log.w(TAG, "Unknown action: ${intent.action}")
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun deleteTransaction(context: Context, transactionId: Long, notificationId: Int) {
        try {
            val existing = transactionRepository.getTransactionById(transactionId)
            if (existing == null) {
                Log.e(TAG, "Transaction not found: $transactionId")
                dismissNotification(context, notificationId)
                return
            }
            if (!canDeleteOwnerRecord(
                    recordOwnerId = existing.ownerId,
                    myDeviceId = p2pPreferences.getDeviceId(),
                    partnerDeviceId = p2pPreferences.getPartnerUserId(),
                    partnerAllowsDeleteData = p2pPreferences.isPartnerAllowsDeleteData()
                )
            ) {
                Log.w(TAG, "Blocked delete for read-only partner transaction: $transactionId")
                dismissNotification(context, notificationId)
                return
            }

            transactionRepository.deleteTransaction(existing, hardDelete = false)
            Log.d(TAG, "Deleted and reverted balance for transaction: $transactionId")

            dismissNotification(context, notificationId)
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting transaction", e)
        }
    }

    private fun confirmTransaction(context: Context, notificationId: Int) {
        // Simply dismiss the notification - transaction is already saved
        dismissNotification(context, notificationId)
        Log.d(TAG, "Transaction confirmed, notification dismissed")
    }

    private suspend fun changeCategory(context: Context, transactionId: Long, newCategory: String, notificationId: Int) {
        try {
            val transaction = transactionRepository.getTransactionById(transactionId)
            if (transaction != null) {
                if (!canEditOwnerRecord(
                        recordOwnerId = transaction.ownerId,
                        myDeviceId = p2pPreferences.getDeviceId(),
                        partnerDeviceId = p2pPreferences.getPartnerUserId(),
                        partnerAllowsEditData = p2pPreferences.isPartnerAllowsEditData()
                    )
                ) {
                    Log.w(TAG, "Blocked category change for read-only partner transaction: $transactionId")
                    dismissNotification(context, notificationId)
                    return
                }
                val updated = transaction.copy(
                    category = newCategory,
                    updatedAt = LocalDateTime.now()
                )
                transactionRepository.updateTransaction(updated)
                Log.d(TAG, "Updated transaction $transactionId category to: $newCategory")

                dismissNotification(context, notificationId)
            } else {
                Log.e(TAG, "Transaction not found: $transactionId")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error changing category", e)
        }
    }

    private suspend fun handleReplyCategory(context: Context, transactionId: Long, input: String, notificationId: Int) {
        try {
            val database = VittifyDatabase.getInstance(context)
            val categoryDao = database.categoryDao()
            val subcategoryDao = database.subcategoryDao()

            val transaction = transactionRepository.getTransactionById(transactionId)
            if (transaction != null) {
                if (!canEditOwnerRecord(
                        recordOwnerId = transaction.ownerId,
                        myDeviceId = p2pPreferences.getDeviceId(),
                        partnerDeviceId = p2pPreferences.getPartnerUserId(),
                        partnerAllowsEditData = p2pPreferences.isPartnerAllowsEditData()
                    )
                ) {
                    Log.w(TAG, "Blocked reply category change for read-only partner transaction: $transactionId")
                    dismissNotification(context, notificationId)
                    return
                }
                var targetCat: String = input
                var targetSubcat: String? = null

                val parts = when {
                    input.contains("/") -> input.split("/").map { it.trim() }
                    input.contains(":") -> input.split(":").map { it.trim() }
                    input.contains(" - ") -> input.split(" - ").map { it.trim() }
                    else -> null
                }

                if (parts != null && parts.size >= 2) {
                    targetCat = parts[0]
                    targetSubcat = parts[1]
                } else {
                    val matchedSubcat = subcategoryDao.getSubcategoryByName(input)
                    if (matchedSubcat != null) {
                        val parentCat = categoryDao.getCategoryById(matchedSubcat.categoryId)
                        if (parentCat != null) {
                            targetCat = parentCat.name
                            targetSubcat = matchedSubcat.name
                        }
                    } else {
                        val matchedCat = categoryDao.getCategoryByName(input)
                        if (matchedCat != null) {
                            targetCat = matchedCat.name
                        }
                    }
                }

                val updated = transaction.copy(
                    category = targetCat,
                    subcategory = targetSubcat ?: transaction.subcategory,
                    updatedAt = LocalDateTime.now()
                )
                transactionRepository.updateTransaction(updated)
                Log.d(TAG, "Updated transaction $transactionId category to: $targetCat, subcategory: $targetSubcat via inline reply")
                dismissNotification(context, notificationId)
            } else {
                Log.e(TAG, "Transaction not found: $transactionId")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error processing inline category reply", e)
        }
    }

    private fun dismissNotification(context: Context, notificationId: Int) {
        if (notificationId != -1) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(notificationId)
        }
    }
}
