package com.reddy.vittify.presentation.ui.features.settings.webhooks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.database.entity.WebhookDataType
import com.reddy.vittify.data.database.entity.WebhookProfileEntity
import com.reddy.vittify.data.database.entity.WebhookRangePreset
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.WebhookRepository
import com.reddy.vittify.data.webhook.WebhookHeader
import com.reddy.vittify.data.webhook.WebhookProfileDraft
import com.reddy.vittify.data.webhook.WebhookSettings
import com.reddy.vittify.data.webhook.WebhookSyncManager
import com.reddy.vittify.data.webhook.WebhookSyncReason
import com.reddy.vittify.data.webhook.WebhookSyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class WebhooksViewModel @Inject constructor(
    private val webhookRepository: WebhookRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val webhookSyncManager: WebhookSyncManager,
    private val webhookSyncScheduler: WebhookSyncScheduler
) : ViewModel() {

    private val syncing = MutableStateFlow(false)
    private val flashMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<WebhooksUiState> = combine(
        webhookRepository.getAllProfiles(),
        webhookRepository.getRecentLogs(),
        userPreferencesRepository.webhookSettings,
        syncing,
        flashMessage
    ) { profiles, logs, settings, isSyncing, message ->
        WebhooksUiState(
            profiles = profiles.toImmutableList(),
            logs = logs.toImmutableList(),
            settings = settings,
            settingsLoaded = true,
            isSyncing = isSyncing,
            message = message
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WebhooksUiState()
        )

    fun clearMessage() {
        flashMessage.value = null
    }

    fun syncNow() {
        runSync(WebhookSyncReason.MANUAL)
    }

    fun saveSettings(newSettings: WebhookSettings) {
        viewModelScope.launch(Dispatchers.IO) {
            userPreferencesRepository.updateWebhookSettings(newSettings)
            webhookSyncScheduler.applyScheduling()
        }
    }

    fun toggleProfile(profile: WebhookProfileEntity, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val draft = profile.toDraft(
                dataTypes = webhookRepository.decodeDataTypes(profile.dataTypes),
                headers = webhookRepository.decodeHeaders(profile.headersJson),
                currency = userPreferencesRepository.baseCurrency.first()
            ).copy(enabled = enabled)
            webhookRepository.saveProfile(draft)
            flashMessage.value = if (enabled) "Webhook enabled" else "Webhook disabled"
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            webhookRepository.deleteProfile(profileId)
            flashMessage.value = "Webhook deleted"
        }
    }

    suspend fun loadDraft(profileId: String?): WebhookProfileDraft = withContext(Dispatchers.IO) {
        val baseCurrency = userPreferencesRepository.baseCurrency.first()
        if (profileId == null) {
            return@withContext blankDraft(baseCurrency)
        }
        val profile = webhookRepository.getProfile(profileId)
            ?: return@withContext blankDraft(baseCurrency)
        profile.toDraft(
            dataTypes = webhookRepository.decodeDataTypes(profile.dataTypes),
            headers = webhookRepository.decodeHeaders(profile.headersJson),
            currency = baseCurrency
        )
    }

    private fun blankDraft(currency: String): WebhookProfileDraft = WebhookProfileDraft(
        name = "",
        url = "",
        enabled = true,
        dataTypes = setOf(WebhookDataType.SUMMARY, WebhookDataType.TRANSACTIONS),
        rangePreset = WebhookRangePreset.SINCE_LAST_SUCCESS,
        currency = currency,
        headers = emptyList()
    )

    fun saveProfile(draft: WebhookProfileDraft, onSaved: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val trimmedUrl = draft.url.trim()
            val parsedHost = runCatching { java.net.URI(trimmedUrl).host }.getOrNull()
            if ((!trimmedUrl.startsWith("http://", ignoreCase = true) &&
                !trimmedUrl.startsWith("https://", ignoreCase = true)) ||
                parsedHost.isNullOrBlank()
            ) {
                onError("Enter a valid http:// or https:// webhook URL")
                return@launch
            }
            if (draft.name.isBlank()) {
                onError("Webhook name is required")
                return@launch
            }
            if (draft.dataTypes.isEmpty()) {
                onError("Choose at least one data type")
                return@launch
            }
            if (draft.rangePreset == WebhookRangePreset.CUSTOM && (draft.customStart == null || draft.customEnd == null)) {
                onError("Custom range needs both start and end")
                return@launch
            }
            val profileId = withContext(Dispatchers.IO) {
                webhookRepository.saveProfile(draft.copy(url = trimmedUrl))
            }
            flashMessage.value = "Webhook saved"
            onSaved(profileId)
        }
    }

    private fun runSync(reason: WebhookSyncReason) {
        viewModelScope.launch {
            syncing.value = true
            val result = withContext(Dispatchers.IO) {
                webhookSyncManager.syncAll(reason, sendTestPayload = false)
            }
            syncing.value = false
            flashMessage.value = when {
                result.anySuccess -> "Webhook sync completed"
                result.anyRetryableFailure -> "Webhook sync failed, retry scheduled"
                else -> "No enabled webhook profiles to sync"
            }
        }
    }
}

private fun WebhookProfileEntity.toDraft(
    dataTypes: Set<WebhookDataType>,
    headers: List<WebhookHeader>,
    currency: String
): WebhookProfileDraft = WebhookProfileDraft(
    id = id,
    name = name,
    url = url,
    enabled = enabled,
    dataTypes = dataTypes,
    rangePreset = rangePreset,
    customStart = customStart,
    customEnd = customEnd,
    currency = currency,
    headers = headers
)
