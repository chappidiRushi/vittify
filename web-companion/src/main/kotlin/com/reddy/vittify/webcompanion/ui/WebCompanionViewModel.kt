package com.reddy.vittify.webcompanion.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.webcompanion.contract.WebCompanionQrScanner
import com.reddy.vittify.webcompanion.service.WebCompanionConfigStore
import com.reddy.vittify.webcompanion.service.WebCompanionController
import com.reddy.vittify.webcompanion.service.WebCompanionServerState
import com.reddy.vittify.webcompanion.session.ConnectedClientInfo
import com.reddy.vittify.webcompanion.session.QrApprovalResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class WebCompanionUiState(
    val portInput: String = WebCompanionController.DEFAULT_PORT.toString(),
    val customPasswordInput: String = "",
    val serverState: WebCompanionServerState = WebCompanionServerState.Stopped,
    val connectedClients: List<ConnectedClientInfo> = emptyList(),
    val snackbarMessage: String? = null,
) {
    val isRunning: Boolean
        get() = serverState is WebCompanionServerState.Running

    val isStarting: Boolean
        get() = serverState is WebCompanionServerState.Starting
}

@HiltViewModel
class WebCompanionViewModel @Inject constructor(
    private val controller: WebCompanionController,
    private val configStore: WebCompanionConfigStore,
    private val qrScanner: WebCompanionQrScanner,
) : ViewModel() {

    private val portInput = MutableStateFlow(configStore.getPort().toString())
    private val customPasswordInput = MutableStateFlow(configStore.getPassword().orEmpty())
    private val snackbarMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<WebCompanionUiState> = combine(
        portInput,
        customPasswordInput,
        controller.serverState,
        controller.connectedClients,
        snackbarMessage,
    ) { port, password, state, clients, snack ->
        WebCompanionUiState(
            portInput = port,
            customPasswordInput = password,
            serverState = state,
            connectedClients = clients,
            snackbarMessage = snack,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WebCompanionUiState(),
    )

    fun onPortChanged(raw: String) {
        val digitsOnly = raw.filter { it.isDigit() }.take(5)
        portInput.value = digitsOnly
        digitsOnly.toIntOrNull()?.takeIf { it in 1024..65535 }?.let { configStore.savePort(it) }
    }

    fun onCustomPasswordChanged(value: String) {
        val capped = value.take(32)
        customPasswordInput.value = capped
        val trimmed = capped.trim()
        if (trimmed.isEmpty()) {
            configStore.savePassword(null)
        } else if (trimmed.length >= 6) {
            configStore.savePassword(trimmed)
        }
    }

    fun startServer() {
        val port = portInput.value.toIntOrNull()
        if (port == null || port !in 1024..65535) {
            snackbarMessage.value = "Enter a port number between 1024 and 65535."
            return
        }
        val custom = customPasswordInput.value.trim()
        if (custom.isNotEmpty() && custom.length < 6) {
            snackbarMessage.value = "Use at least 6 characters, or leave empty to auto-generate."
            return
        }
        controller.startServer(
            port = port,
            customPassword = custom.ifEmpty { null },
        )
    }

    fun stopServer() {
        controller.stopServer()
        snackbarMessage.value = "Web Companion stopped."
    }

    fun regeneratePassword() {
        val next = controller.regeneratePassword()
        if (!next.isNullOrBlank()) {
            customPasswordInput.value = next
        }
        snackbarMessage.value = "New pairing password generated."
    }

    fun revokeClient(sessionId: String) {
        controller.revokeClient(sessionId)
        snackbarMessage.value = "Browser session disconnected."
    }

    fun scanQrToApprove(context: Context) {
        qrScanner.scan(
            context = context,
            onSuccess = { rawPayload ->
                when (val result = controller.approveQrPairing(rawPayload)) {
                    is QrApprovalResult.Approved -> {
                        snackbarMessage.value = "Browser approved! Signing in..."
                    }
                    is QrApprovalResult.Rejected -> {
                        snackbarMessage.value = result.reason
                    }
                }
            },
            onFailure = { err ->
                snackbarMessage.value = err.message ?: "QR scanner unavailable on this device."
            },
            onCancel = {
                // User cancelled scanner; no message needed
            },
        )
    }

    fun notifyCopied(label: String) {
        snackbarMessage.value = "$label copied."
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }
}
