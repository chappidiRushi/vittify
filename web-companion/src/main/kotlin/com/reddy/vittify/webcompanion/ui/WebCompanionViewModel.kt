package com.reddy.vittify.webcompanion.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.webcompanion.service.WebCompanionController
import com.reddy.vittify.webcompanion.service.WebCompanionServerState
import com.reddy.vittify.webcompanion.session.ConnectedClientInfo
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
) : ViewModel() {

    private val portInput = MutableStateFlow(WebCompanionController.DEFAULT_PORT.toString())
    private val customPasswordInput = MutableStateFlow("")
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
    }

    fun onCustomPasswordChanged(value: String) {
        customPasswordInput.value = value.take(32)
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
        controller.regeneratePassword()
        snackbarMessage.value = "New pairing password generated."
    }

    fun revokeClient(sessionId: String) {
        controller.revokeClient(sessionId)
        snackbarMessage.value = "Browser session disconnected."
    }

    fun notifyCopied(label: String) {
        snackbarMessage.value = "$label copied."
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }
}
