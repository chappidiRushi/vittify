package com.reddy.vittify.presentation.ui.features.settings.webhooks

import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.database.entity.WebhookLogEntity
import com.reddy.vittify.data.database.entity.WebhookProfileEntity
import com.reddy.vittify.data.webhook.WebhookSettings
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class WebhooksUiState(
    val profiles: ImmutableList<WebhookProfileEntity> = persistentListOf(),
    val logs: ImmutableList<WebhookLogEntity> = persistentListOf(),
    val settings: WebhookSettings = WebhookSettings(),
    val settingsLoaded: Boolean = false,
    val isSyncing: Boolean = false,
    val message: String? = null
)
