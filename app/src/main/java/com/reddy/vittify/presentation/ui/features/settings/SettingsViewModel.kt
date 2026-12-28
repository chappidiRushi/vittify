package com.reddy.vittify.presentation.ui.features.settings

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.core.app.NotificationCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.reddy.vittify.MainActivity
import com.reddy.vittify.R
import com.reddy.vittify.data.cloud.security.CloudCredentialStore
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.generator.RandomDataConfig
import com.reddy.vittify.data.generator.RandomDataGeneratorService
import com.reddy.vittify.data.manager.SmsScanManager
import com.reddy.vittify.data.manager.SmsTransactionProcessor
import com.reddy.vittify.data.manager.TransactionNotificationManager
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.CardRepository
import com.reddy.vittify.data.repository.MerchantMappingRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.repository.UnrecognizedSmsRepository
import com.reddy.vittify.data.webhook.WebhookSyncScheduler
import com.reddy.vittify.domain.repository.RuleRepository
import com.reddy.vittify.receiver.SmsBroadcastReceiver
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val unrecognizedSmsRepository: UnrecognizedSmsRepository,
    private val transactionRepository: TransactionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val cardRepository: CardRepository,
    private val budgetRepository: BudgetRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val ruleRepository: RuleRepository,
    private val merchantMappingRepository: MerchantMappingRepository,
    private val database: VittifyDatabase,
    private val webhookSyncScheduler: WebhookSyncScheduler,
    cloudCredentialStore: CloudCredentialStore,
    private val smsScanManager: SmsScanManager,
    private val smsTransactionProcessor: SmsTransactionProcessor,
    private val transactionNotificationManager: TransactionNotificationManager,
    private val randomDataGeneratorService: RandomDataGeneratorService
) : ViewModel() {

    val databaseVersion: StateFlow<Int> = flow {
        val version = withContext(Dispatchers.IO) {
            runCatching { database.openHelper.readableDatabase.version }.getOrDefault(0)
        }
        emit(version)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val hubHeaderState: StateFlow<SettingsHubHeaderState> = userPreferencesRepository.userPreferences
        .map { prefs ->
            SettingsHubHeaderState(
                userName = prefs.userName,
                profileImageUri = prefs.profileImageUri?.let(Uri::parse),
                profileBackgroundColor = if (prefs.profileBackgroundColor != 0) {
                    Color(prefs.profileBackgroundColor)
                } else {
                    Color.Transparent
                },
                isWebhookModeEnabled = prefs.isWebhookModeEnabled
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SettingsHubHeaderState()
        )

    val googleDriveEmail: StateFlow<String?> = cloudCredentialStore.googleDriveConfigFlow
        .map { it.accountEmail.ifBlank { null } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val isWebhookModeEnabled = userPreferencesRepository.isWebhookModeEnabled
    val isTestNotificationAlertsEnabled = userPreferencesRepository.isTestNotificationAlertsEnabled
    val smsScanMonths = userPreferencesRepository.smsScanMonths
    val smsScanAllTime = userPreferencesRepository.smsScanAllTime
    val isSampleDataSeeded = userPreferencesRepository.isSampleDataSeeded

    val unreportedSmsCount: StateFlow<Int> = unrecognizedSmsRepository.getUnreportedCount()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val isScanningSms: StateFlow<Boolean> = smsScanManager.getSmsScanWorkInfo()
        .asFlow()
        .map { workInfos ->
            workInfos?.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED } == true
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    suspend fun simulateSmsTransaction(
        sender: String,
        body: String
    ): SmsTransactionProcessor.ProcessingResult = withContext(Dispatchers.Default) {
        val effectiveSender = sender.ifBlank { "HDFCBK" }
        val timestamp = System.currentTimeMillis()
        val result = smsTransactionProcessor.processAndSaveTransaction(
            sender = effectiveSender,
            body = body,
            timestamp = timestamp
        )
        if (result.success && result.transactionId != null) {
            transactionNotificationManager.showTransactionNotification(
                transactionId = result.transactionId,
                sender = effectiveSender,
                body = body,
                timestamp = timestamp
            )
        } else {
            val existing = transactionRepository.getTransactionBySmsBody(body)
            if (existing != null) {
                transactionNotificationManager.showTransactionNotification(
                    transactionId = existing.id,
                    sender = effectiveSender,
                    body = body,
                    timestamp = timestamp
                )
            }
        }
        result
    }

    fun toggleWebhookMode(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setWebhookModeEnabled(enabled)
            runCatching { webhookSyncScheduler.applyScheduling() }
                .onFailure { Log.e("SettingsViewModel", "Failed to apply webhook scheduling", it) }
        }
    }

    fun toggleTestNotificationAlerts(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setTestNotificationAlertsEnabled(enabled)
            if (enabled) {
                withContext(Dispatchers.Default) { sendTestNotification() }
            }
        }
    }

    fun toggleSampleData(enabled: Boolean) {
        if (enabled) seedSampleData() else removeSampleData()
    }

    private fun sendTestNotification() {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                SmsBroadcastReceiver.CHANNEL_ID,
                SmsBroadcastReceiver.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for new transactions"
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, SmsBroadcastReceiver.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Test Notification")
                .setContentText("This is a test notification from Vittify.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            notificationManager.notify(999, notification)
        } catch (e: Exception) {
            Log.e("SettingsViewModel", "Error sending test notification", e)
        }
    }

    fun updateSmsScanMonths(months: Int) {
        viewModelScope.launch {
            val currentMonths = userPreferencesRepository.getSmsScanMonths()
            if (months > currentMonths) {
                userPreferencesRepository.setLastScanTimestamp(0L)
            }
            userPreferencesRepository.updateSmsScanMonths(months)
        }
    }

    fun updateSmsScanAllTime(allTime: Boolean) {
        viewModelScope.launch {
            if (allTime) {
                userPreferencesRepository.setLastScanTimestamp(0L)
            }
            userPreferencesRepository.updateSmsScanAllTime(allTime)
        }
    }

    fun rescanSms() {
        viewModelScope.launch {
            userPreferencesRepository.setLastScanTimestamp(0L)
            smsScanManager.startSmsLoggingScan()
        }
    }

    fun seedSampleData(config: RandomDataConfig = RandomDataConfig()) {
        viewModelScope.launch(Dispatchers.Default) {
            _uiState.update { it.copy(isSeeding = true, seedMessage = null) }
            try {
                val result = randomDataGeneratorService.generateRandomData(config)
                _uiState.update {
                    it.copy(
                        isSeeding = false,
                        seedMessage = "Generated ${result.transactionsCreated} transactions across ${result.accountsCreated} accounts & ${result.cardsCreated} cards!"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSeeding = false, seedMessage = "Error generating data: ${e.message}")
                }
            }
        }
    }

    fun removeSampleData() {
        viewModelScope.launch(Dispatchers.Default) {
            _uiState.update { it.copy(isSeeding = true, seedMessage = null) }
            try {
                randomDataGeneratorService.clearSampleData()
                _uiState.update {
                    it.copy(isSeeding = false, seedMessage = "Sample data cleared!")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSeeding = false, seedMessage = "Error clearing data: ${e.message}")
                }
            }
        }
    }

    fun clearSeedMessage() {
        _uiState.update { it.copy(seedMessage = null) }
    }

    fun deleteAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                transactionRepository.deleteAllTransactions()
                accountBalanceRepository.deleteAllBalances()
                cardRepository.deleteAllCards()
                budgetRepository.deleteAllBudgets()
                subscriptionRepository.deleteAllSubscriptions()
                ruleRepository.deleteAllRules()
                merchantMappingRepository.deleteAllMappings()
                unrecognizedSmsRepository.deleteAll()
                database.personLedgerDao().deleteAllEntries()
                database.tagDao().deleteAllTransactionItemTags()
                database.tagDao().deleteAllTransactionTags()
                database.tagDao().deleteAllTags()
                userPreferencesRepository.setSampleDataSeeded(false)
                _uiState.update { it.copy(seedMessage = "All data deleted successfully") }
            } catch (e: Exception) {
                Log.e("SettingsViewModel", "Error deleting data", e)
                _uiState.update { it.copy(seedMessage = "Failed to delete data: ${e.message}") }
            }
        }
    }
}
