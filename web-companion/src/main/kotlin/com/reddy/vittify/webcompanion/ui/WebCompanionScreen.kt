package com.reddy.vittify.webcompanion.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.webcompanion.service.WebCompanionServerState
import com.reddy.vittify.webcompanion.ui.components.CompanionPlatter
import com.reddy.vittify.webcompanion.ui.components.CompanionStatusBadge
import com.reddy.vittify.webcompanion.ui.components.CompanionStatusKind
import com.reddy.vittify.webcompanion.ui.components.CompanionTokens
import com.reddy.vittify.webcompanion.ui.components.ConnectedClientRow
import com.reddy.vittify.webcompanion.ui.components.CredentialCopyRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebCompanionScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    showTopBar: Boolean = true,
    viewModel: WebCompanionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = androidx.compose.runtime.remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val (statusKind, statusLabel) = when (uiState.serverState) {
        is WebCompanionServerState.Running -> CompanionStatusKind.RUNNING to "Active on Local Wi-Fi"
        is WebCompanionServerState.Starting -> CompanionStatusKind.STARTING to "Starting Server"
        is WebCompanionServerState.Error -> CompanionStatusKind.ERROR to "Attention Needed"
        is WebCompanionServerState.Stopped -> CompanionStatusKind.STOPPED to "Offline"
    }

    val companionBody: @Composable (PaddingValues) -> Unit = { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = CompanionTokens.SpaceStandard,
                end = CompanionTokens.SpaceStandard,
                top = CompanionTokens.SpaceCompact,
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(CompanionTokens.SpaceStandard),
        ) {
            item {
                CompanionPlatter {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompanionStatusBadge(kind = statusKind, label = statusLabel)
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "Open the address below in any browser on the same Wi-Fi network, then scan the QR code or enter the pairing password. All payloads stay end-to-end encrypted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                AnimatedContent(
                    targetState = uiState.serverState,
                    label = "WebCompanionServerStateContent",
                ) { state ->
                    when (state) {
                        is WebCompanionServerState.Running -> {
                            CompanionPlatter {
                                Text(
                                    text = "Connection Details",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )

                                val mdnsUrl = state.mdnsHostname?.let { "http://$it:${state.port}" }
                                if (mdnsUrl != null) {
                                    CredentialCopyRow(
                                        label = "Memorable Address",
                                        value = mdnsUrl,
                                        icon = Icons.Rounded.Language,
                                        onCopy = {
                                            clipboard.setText(AnnotatedString(mdnsUrl))
                                            viewModel.notifyCopied("Web address")
                                        },
                                    )
                                }

                                val browserUrl = "http://${state.hostIp}:${state.port}"
                                CredentialCopyRow(
                                    label = if (mdnsUrl != null) "Direct IP Address (Fallback)" else "Open in Browser",
                                    value = browserUrl,
                                    icon = Icons.Rounded.Wifi,
                                    onCopy = {
                                        clipboard.setText(AnnotatedString(browserUrl))
                                        viewModel.notifyCopied("Browser URL")
                                    },
                                )

                                Button(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.scanQrToApprove(context)
                                    },
                                    shape = CompanionTokens.ButtonShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(CompanionTokens.SpaceTight))
                                    Text(
                                        text = "Scan Browser QR to Sign In",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                CredentialCopyRow(
                                    label = "Phone IP Address",
                                    value = state.hostIp,
                                    icon = Icons.Rounded.Wifi,
                                    onCopy = {
                                        clipboard.setText(AnnotatedString(state.hostIp))
                                        viewModel.notifyCopied("Phone IP")
                                    },
                                )

                                CredentialCopyRow(
                                    label = "Port",
                                    value = state.port.toString(),
                                    icon = Icons.Rounded.Router,
                                    onCopy = {
                                        clipboard.setText(AnnotatedString(state.port.toString()))
                                        viewModel.notifyCopied("Port")
                                    },
                                )

                                CredentialCopyRow(
                                    label = "Pairing Password",
                                    value = state.password,
                                    icon = Icons.Rounded.Key,
                                    onCopy = {
                                        clipboard.setText(AnnotatedString(state.password))
                                        viewModel.notifyCopied("Password")
                                    },
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(CompanionTokens.SpaceCompact),
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.regeneratePassword()
                                        },
                                        shape = CompanionTokens.ButtonShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(CompanionTokens.SpaceTight))
                                        Text("New Password")
                                    }

                                    Button(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.stopServer()
                                        },
                                        shape = CompanionTokens.ButtonShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PowerSettingsNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(CompanionTokens.SpaceTight))
                                        Text("Stop")
                                    }
                                }

                                Text(
                                    text = "Auto-stops after ${state.idleTimeoutMinutes} min of inactivity.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        is WebCompanionServerState.Error,
                        is WebCompanionServerState.Stopped,
                        is WebCompanionServerState.Starting -> {
                            CompanionPlatter {
                                if (state is WebCompanionServerState.Error) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }

                                Text(
                                    text = "Server Setup",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )

                                OutlinedTextField(
                                    value = uiState.portInput,
                                    onValueChange = viewModel::onPortChanged,
                                    label = { Text("Local Port (1024–65535)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = CompanionTokens.InputShape,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                OutlinedTextField(
                                    value = uiState.customPasswordInput,
                                    onValueChange = viewModel::onCustomPasswordChanged,
                                    label = { Text("Custom Password (optional)") },
                                    supportingText = {
                                        Text("Leave blank to generate a strong one-time pairing code.")
                                    },
                                    singleLine = true,
                                    shape = CompanionTokens.InputShape,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Button(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.startServer()
                                    },
                                    enabled = !uiState.isStarting,
                                    shape = CompanionTokens.ButtonShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Wifi,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(CompanionTokens.SpaceTight))
                                    Text(
                                        text = if (uiState.isStarting) "Starting..." else "Start Local Web Access",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isRunning) {
                item {
                    CompanionPlatter {
                        Text(
                            text = "Connected Browsers (${uiState.connectedClients.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (uiState.connectedClients.isEmpty()) {
                            val running = uiState.serverState as? WebCompanionServerState.Running
                            val hintUrl = running?.let {
                                val host = it.mdnsHostname ?: it.hostIp
                                "http://$host:${it.port}"
                            } ?: "the browser URL above"
                            Text(
                                text = "Open $hintUrl in your browser, then scan the QR code or enter the pairing password.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Column {
                                uiState.connectedClients.forEachIndexed { index, client ->
                                    ConnectedClientRow(
                                        client = client,
                                        onDisconnect = { viewModel.revokeClient(client.sessionId) },
                                    )
                                    if (index < uiState.connectedClients.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTopBar) {
        Scaffold(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Web Companion",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
            },
        ) { innerPadding ->
            companionBody(innerPadding)
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            companionBody(PaddingValues())
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
