package com.reddy.vittify.presentation.ui.features.settings.applock

import androidx.compose.runtime.Immutable
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.repository.AppLockRepository
import com.reddy.vittify.domain.security.BiometricAuthManager
import com.reddy.vittify.domain.security.BiometricCapability
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class AppLockUiState(
    val isLockEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val timeoutMinutes: Int = 1,
    val canUseBiometric: Boolean = false,
    val biometricCapability: BiometricCapability = BiometricCapability.Unknown,
    val authenticationError: String? = null,
    val authenticationSucceeded: Boolean = false
)

@HiltViewModel
class AppLockViewModel @Inject constructor(
    private val appLockRepository: AppLockRepository,
    private val biometricAuthManager: BiometricAuthManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppLockUiState())
    val uiState: StateFlow<AppLockUiState> = _uiState.asStateFlow()

    init {
        observeAppLockState()
        checkBiometricCapability()
    }

    private fun observeAppLockState() {
        combine(
            appLockRepository.isAppLockEnabled,
            appLockRepository.timeoutMinutes,
            appLockRepository.isLocked,
            appLockRepository.shouldLockAppFlow()
        ) { isEnabled, timeoutMinutes, repoIsLocked, shouldLock ->
            val isLocked = isEnabled && (repoIsLocked || shouldLock)
            Triple(isEnabled, timeoutMinutes, isLocked)
        }
            .onEach { (isEnabled, timeoutMinutes, isLocked) ->
                _uiState.update {
                    it.copy(
                        isLockEnabled = isEnabled,
                        timeoutMinutes = timeoutMinutes,
                        isLocked = isLocked
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    private fun checkBiometricCapability() {
        val capability = biometricAuthManager.canAuthenticate()
        _uiState.update {
            it.copy(
                biometricCapability = capability,
                canUseBiometric = capability == BiometricCapability.Available
            )
        }
    }

    fun onAuthenticationSuccess() {
        viewModelScope.launch {
            appLockRepository.updateAuthTimestamp()
            appLockRepository.unlock()
            _uiState.update {
                it.copy(
                    isLocked = false,
                    authenticationError = null,
                    authenticationSucceeded = true
                )
            }
        }
    }

    fun resetAuthenticationSucceeded() {
        _uiState.update { it.copy(authenticationSucceeded = false) }
    }

    fun onAuthenticationError(errorMessage: String) {
        _uiState.update { it.copy(authenticationError = errorMessage) }
    }

    fun onAuthenticationFailed() {
        _uiState.update { it.copy(authenticationError = "Authentication failed. Please try again.") }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authenticationError = null) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            appLockRepository.setAppLockEnabled(enabled)
        }
    }

    fun setTimeoutMinutes(minutes: Int) {
        viewModelScope.launch {
            appLockRepository.setTimeoutMinutes(minutes)
        }
    }

    fun refreshLockState() {
        viewModelScope.launch {
            val shouldLock = appLockRepository.checkAndLock()
            _uiState.update { it.copy(isLocked = shouldLock) }
        }
    }

    fun triggerAuthentication(activity: FragmentActivity) {
        biometricAuthManager.authenticate(
            activity = activity,
            onSuccess = { onAuthenticationSuccess() },
            onError = { error -> onAuthenticationError(error) },
            onFailed = { onAuthenticationFailed() }
        )
    }

    fun authenticateToDisable(activity: FragmentActivity, onSuccess: () -> Unit = {}) {
        biometricAuthManager.authenticate(
            activity = activity,
            title = "Disable App Lock",
            subtitle = "Confirm identity to disable lock",
            description = "Use biometric or device PIN/password",
            onSuccess = {
                setAppLockEnabled(false)
                onSuccess()
            },
            onError = { error -> onAuthenticationError(error) },
            onFailed = { onAuthenticationFailed() }
        )
    }
}
