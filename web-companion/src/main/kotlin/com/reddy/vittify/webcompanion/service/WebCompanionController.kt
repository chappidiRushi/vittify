package com.reddy.vittify.webcompanion.service

import android.content.Context
import com.reddy.vittify.webcompanion.crypto.CompanionCryptoEngine
import com.reddy.vittify.webcompanion.network.KtorCompanionServer
import com.reddy.vittify.webcompanion.network.LanNetworkGuard
import com.reddy.vittify.webcompanion.session.CompanionSessionManager
import com.reddy.vittify.webcompanion.session.ConnectedClientInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

sealed interface WebCompanionServerState {
    data object Stopped : WebCompanionServerState
    data object Starting : WebCompanionServerState
    data class Running(
        val hostIp: String,
        val port: Int,
        val password: String,
        val startedAtMs: Long,
        val idleTimeoutMinutes: Int,
    ) : WebCompanionServerState

    data class Error(val message: String) : WebCompanionServerState
}

/**
 * Coordinates the local Wi-Fi server lifecycle, foreground service, and idle timeout.
 */
@Singleton
class WebCompanionController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crypto: CompanionCryptoEngine,
    private val networkGuard: LanNetworkGuard,
    private val sessionManager: CompanionSessionManager,
    private val server: KtorCompanionServer,
) {
    companion object {
        const val DEFAULT_PORT = 8443
        const val DEFAULT_IDLE_TIMEOUT_MINUTES = 20
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var idleWatchJob: Job? = null

    @Volatile
    private var lastActivityMs: Long = System.currentTimeMillis()

    private val _serverState = MutableStateFlow<WebCompanionServerState>(WebCompanionServerState.Stopped)
    val serverState: StateFlow<WebCompanionServerState> = _serverState.asStateFlow()

    val connectedClients: StateFlow<List<ConnectedClientInfo>> = sessionManager.connectedClients

    fun startServer(
        port: Int = DEFAULT_PORT,
        customPassword: String? = null,
        idleTimeoutMinutes: Int = DEFAULT_IDLE_TIMEOUT_MINUTES,
    ) {
        if (port !in 1024..65535) {
            _serverState.value = WebCompanionServerState.Error("Choose a port between 1024 and 65535.")
            return
        }

        val lanInfo = networkGuard.resolveActiveWifiIpv4()
        if (lanInfo == null) {
            _serverState.value = WebCompanionServerState.Error(
                "Connect to a Wi-Fi network first. Web Companion works on local Wi-Fi only.",
            )
            return
        }

        val password = customPassword?.trim()?.takeIf { it.length >= 6 }
            ?: crypto.generatePairingPassword()

        _serverState.value = WebCompanionServerState.Starting
        scope.launch {
            runCatching {
                lastActivityMs = System.currentTimeMillis()
                server.start(lanInfo = lanInfo, port = port) {
                    lastActivityMs = System.currentTimeMillis()
                }
                sessionManager.configurePassword(password)
                WebCompanionService.start(context, lanInfo.hostAddress, port)
                startIdleWatcher(idleTimeoutMinutes)
                _serverState.value = WebCompanionServerState.Running(
                    hostIp = lanInfo.hostAddress,
                    port = port,
                    password = password,
                    startedAtMs = System.currentTimeMillis(),
                    idleTimeoutMinutes = idleTimeoutMinutes,
                )
            }.onFailure { err ->
                server.stop()
                sessionManager.clearAll()
                WebCompanionService.stop(context)
                _serverState.value = WebCompanionServerState.Error(
                    err.message ?: "Could not start on port $port. Try another port.",
                )
            }
        }
    }

    fun regeneratePassword() {
        val current = _serverState.value as? WebCompanionServerState.Running ?: return
        val nextPassword = crypto.generatePairingPassword()
        sessionManager.configurePassword(nextPassword)
        lastActivityMs = System.currentTimeMillis()
        _serverState.value = current.copy(password = nextPassword)
    }

    fun revokeClient(sessionId: String) {
        scope.launch {
            server.revokeAndCloseSocket(sessionId)
        }
    }

    fun stopServer() {
        idleWatchJob?.cancel()
        idleWatchJob = null
        scope.launch {
            server.stop()
            sessionManager.clearAll()
            WebCompanionService.stop(context)
            _serverState.value = WebCompanionServerState.Stopped
        }
    }

    private fun startIdleWatcher(idleTimeoutMinutes: Int) {
        idleWatchJob?.cancel()
        if (idleTimeoutMinutes <= 0) return
        val timeoutMs = idleTimeoutMinutes * 60_000L
        idleWatchJob = scope.launch {
            while (isActive) {
                delay(30_000L)
                val idleElapsed = System.currentTimeMillis() - lastActivityMs
                if (idleElapsed >= timeoutMs) {
                    stopServer()
                    break
                }
            }
        }
    }
}
