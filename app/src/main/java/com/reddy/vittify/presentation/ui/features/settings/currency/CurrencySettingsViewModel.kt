package com.reddy.vittify.presentation.ui.features.settings.currency

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class CurrencySettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<CurrencySettingsUiState> = combine(
        userPreferencesRepository.unifiedCurrencyEnabled,
        userPreferencesRepository.unifiedCurrencyCode,
        userPreferencesRepository.defaultCurrencyEnabled,
        userPreferencesRepository.defaultCurrencyCode
    ) { unifiedEnabled, unifiedCode, defaultEnabled, defaultCode ->
        CurrencySettingsUiState(
            unifiedCurrencyEnabled = unifiedEnabled,
            unifiedCurrencyCode = unifiedCode,
            defaultCurrencyEnabled = defaultEnabled,
            defaultCurrencyCode = defaultCode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CurrencySettingsUiState()
    )

    fun toggleUnifiedCurrency() {
        viewModelScope.launch {
            userPreferencesRepository.setUnifiedCurrencyEnabled(!uiState.value.unifiedCurrencyEnabled)
        }
    }

    fun setUnifiedCurrency(code: String) {
        viewModelScope.launch {
            userPreferencesRepository.setUnifiedCurrencyCode(code)
        }
    }

    fun toggleDefaultCurrency() {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultCurrencyEnabled(!uiState.value.defaultCurrencyEnabled)
        }
    }

    fun setDefaultCurrency(code: String) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultCurrencyCode(code)
        }
    }
}
