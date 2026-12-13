package com.reddy.vittify.presentation.ui.features.settings

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class SettingsUiState(
    val isSeeding: Boolean = false,
    val seedMessage: String? = null
)

@Immutable
data class SettingsHubHeaderState(
    val userName: String = "",
    val profileImageUri: Uri? = null,
    val profileBackgroundColor: Color = Color.Transparent,
    val isWebhookModeEnabled: Boolean = false
)
