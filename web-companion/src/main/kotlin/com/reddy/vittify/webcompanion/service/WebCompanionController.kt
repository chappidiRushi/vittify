package com.reddy.vittify.webcompanion.service

import android.content.Context
import com.reddy.vittify.webcompanion.contract.WebCompanionGateway
import com.reddy.vittify.webcompanion.crypto.CompanionCryptoEngine
import com.reddy.vittify.webcompanion.network.KtorCompanionServer
import com.reddy.vittify.webcompanion.network.LanNetworkGuard
import com.reddy.vittify.webcompanion.network.MdnsPacketCodec
import com.reddy.vittify.webcompanion.network.MdnsResponder
import com.reddy.vittify.webcompanion.session.CompanionSessionManager
import com.reddy.vittify.webcompanion.session.ConnectedClientInfo
import com.reddy.vittify.webcompanion.session.QrApprovalResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
        val mdnsHostname: String? = null,
    ) : WebCompanionServerState

    data class Error(val message: String) : WebCompanionServerState
}

/**
 * Coordinates the local Wi-Fi server lifecycle, foreground service, live theme broadcasts, and idle timeout.
 */
@Singleton
class WebCompanionController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val crypto: CompanionCryptoEngine,
    private val networkGuard: LanNetworkGuard,
    private val mdnsResponder: MdnsResponder,
    private val sessionManager: CompanionSessionManager,
    private val server: KtorCompanionServer,
    private val gateway: WebCompanionGateway,
    private val configStore: WebCompanionConfigStore,
) {
    companion object {
        const val DEFAULT_PORT = 8443
        const val DEFAULT_IDLE_TIMEOUT_MINUTES = 20
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { encodeDefaults = true }
    private var idleWatchJob: Job? = null
    private var themeObserverJob: Job? = null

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

        configStore.savePort(port)
        configStore.savePassword(password)

        _serverState.value = WebCompanionServerState.Starting
        scope.launch {
            runCatching {
                lastActivityMs = System.currentTimeMillis()
                server.start(lanInfo = lanInfo, port = port) {
                    lastActivityMs = System.currentTimeMillis()
                }
                sessionManager.configurePassword(password)
                val mdnsStarted = mdnsResponder.start(
                    lanInfo = lanInfo,
                    hostname = MdnsPacketCodec.DEFAULT_HOSTNAME,
                )
                WebCompanionService.start(context, lanInfo.hostAddress, port)
                startIdleWatcher(idleTimeoutMinutes)
                startPhoneThemeWatcher()
                _serverState.value = WebCompanionServerState.Running(
                    hostIp = lanInfo.hostAddress,
                    port = port,
                    password = password,
                    startedAtMs = System.currentTimeMillis(),
                    idleTimeoutMinutes = idleTimeoutMinutes,
                    mdnsHostname = if (mdnsStarted) MdnsPacketCodec.DEFAULT_HOSTNAME else null,
                )
            }.onFailure { err ->
                themeObserverJob?.cancel()
                mdnsResponder.stop()
                server.stop()
                sessionManager.clearAll()
                WebCompanionService.stop(context)
                _serverState.value = WebCompanionServerState.Error(
                    err.message ?: "Could not start on port $port. Try another port.",
                )
            }
        }
    }

    fun approveQrPairing(rawPayload: String): QrApprovalResult {
        lastActivityMs = System.currentTimeMillis()
        return sessionManager.approveQrPairing(rawPayload)
    }

    fun regeneratePassword(): String? {
        val current = _serverState.value as? WebCompanionServerState.Running ?: return null
        val nextPassword = crypto.generatePairingPassword()
        configStore.savePassword(nextPassword)
        sessionManager.configurePassword(nextPassword)
        lastActivityMs = System.currentTimeMillis()
        _serverState.value = current.copy(password = nextPassword)
        return nextPassword
    }

    fun revokeClient(sessionId: String) {
        scope.launch {
            server.revokeAndCloseSocket(sessionId)
        }
    }

    fun stopServer() {
        idleWatchJob?.cancel()
        idleWatchJob = null
        themeObserverJob?.cancel()
        themeObserverJob = null
        scope.launch {
            mdnsResponder.stop()
            server.stop()
            sessionManager.clearAll()
            WebCompanionService.stop(context)
            _serverState.value = WebCompanionServerState.Stopped
        }
    }

    private fun startPhoneThemeWatcher() {
        themeObserverJob?.cancel()
        themeObserverJob = scope.launch {
            gateway.observePhoneTheme()
                .drop(1)
                .collect { phoneTheme ->
                    server.broadcastEvent(
                        type = "THEME_CHANGED",
                        dataJson = json.encodeToString(phoneTheme),
                    )
                }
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
