package com.reddy.vittify.presentation.ui.features.settings.developer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dataset
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Webhook
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.RandomDataConfigSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.features.settings.SettingsViewModel
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperScreen(
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit,
    onNavigateToComponentPreview: () -> Unit = {},
    showTopBar: Boolean = true,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val isWebhookModeEnabled by settingsViewModel.isWebhookModeEnabled.collectAsStateWithLifecycle(initialValue = false)
    val isTestNotificationAlertsEnabled by settingsViewModel.isTestNotificationAlertsEnabled.collectAsStateWithLifecycle(initialValue = false)
    val isSampleDataSeeded by settingsViewModel.isSampleDataSeeded.collectAsStateWithLifecycle(initialValue = false)
    val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val context = LocalContext.current

    var isSimulating by remember { mutableStateOf(false) }
    var pendingSimulation by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showRandomConfigSheet by remember { mutableStateOf(false) }
    var simSender by remember { mutableStateOf("HDFCBK") }
    var simBody by remember { mutableStateOf("") }

    val executeSimulation: (String, String) -> Unit = { sender, body ->
        isSimulating = true
        scope.launch {
            try {
                val result = settingsViewModel.simulateSmsTransaction(sender, body)
                when {
                    result.success -> snackbarHostState.showSnackbar("Processed transaction #${result.transactionId}")
                    result.reason == "Duplicate transaction" -> snackbarHostState.showSnackbar("Transaction already exists, notification posted")
                    else -> snackbarHostState.showSnackbar(result.reason ?: "Could not parse SMS")
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar("Error: ${e.message}")
            } finally {
                isSimulating = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val pending = pendingSimulation
        pendingSimulation = null
        if (isGranted && pending != null) {
            executeSimulation(pending.first, pending.second)
        } else if (!isGranted) {
            scope.launch {
                snackbarHostState.showSnackbar("Notification permission is required to display transaction alerts")
            }
        }
    }

    LaunchedEffect(uiState.seedMessage) {
        uiState.seedMessage?.let {
            snackbarHostState.showSnackbar(it)
            settingsViewModel.clearSeedMessage()
        }
    }

    val bodyList: @Composable (PaddingValues) -> Unit = { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.compact,
                bottom = spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            item(key = "component_showcase") {
                VittifyListItem(
                    position = ListItemPosition.Single,
                    onClick = onNavigateToComponentPreview,
                    leading = {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Widgets),
                            tone = VittifyBadgeTone.NEUTRAL,
                            badgeShape = VittifyBadgeShape.Clover
                        )
                    },
                    headline = { Text("Generic Component Showcase") },
                    supporting = { Text("Interactive preview of all token-only generic UI components") },
                    trailing = {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }

            item(key = "developer_toggles") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                    VittifyPreferenceSwitch(
                        title = stringResource(R.string.webhook_mode),
                        subtitle = stringResource(R.string.webhook_mode_desc),
                        checked = isWebhookModeEnabled,
                        onCheckedChange = settingsViewModel::toggleWebhookMode,
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Webhook),
                        badgeTone = VittifyBadgeTone.PURPLE,
                        badgeShape = VittifyBadgeShape.Scallop,
                        position = ListItemPosition.Top
                    )
                    VittifyPreferenceSwitch(
                        title = stringResource(R.string.test_notification_alerts),
                        subtitle = stringResource(R.string.test_notification_alerts_desc),
                        checked = isTestNotificationAlertsEnabled,
                        onCheckedChange = settingsViewModel::toggleTestNotificationAlerts,
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.NotificationsActive),
                        badgeTone = VittifyBadgeTone.ORANGE,
                        badgeShape = VittifyBadgeShape.Flower,
                        position = ListItemPosition.Middle
                    )
                    VittifyPreferenceSwitch(
                        title = stringResource(R.string.sample_data),
                        subtitle = "Generate configurable 2-year random financial history with verified balances",
                        checked = isSampleDataSeeded,
                        enabled = !uiState.isSeeding,
                        onCheckedChange = { wantEnabled ->
                            if (!uiState.isSeeding) {
                                if (wantEnabled) showRandomConfigSheet = true
                                else settingsViewModel.toggleSampleData(false)
                            }
                        },
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Dataset),
                        badgeTone = VittifyBadgeTone.CYAN,
                        badgeShape = VittifyBadgeShape.Pentagon,
                        position = ListItemPosition.Bottom
                    )
                }
            }

            if (isSampleDataSeeded) {
                item(key = "regenerate_sample_data") {
                    VittifyButton(
                        text = "Configure & Regenerate Random Data",
                        onClick = { showRandomConfigSheet = true },
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Medium,
                        state = if (uiState.isSeeding) VittifyButtonState.Loading else VittifyButtonState.Default,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "simulate_sms_header") {
                VittifySectionHeader(
                    title = stringResource(R.string.simulate_sms_transaction),
                    modifier = Modifier.padding(top = spacing.tight)
                )
            }

            item(key = "simulate_sms_card") {
                VittifyPlatter {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                        Text(
                            text = stringResource(R.string.simulate_sms_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        VittifyTextField(
                            value = simSender,
                            onValueChange = { simSender = it },
                            label = stringResource(R.string.sender_address),
                            leadingIcon = Icons.Rounded.Sms,
                            singleLine = true
                        )

                        VittifyTextField(
                            value = simBody,
                            onValueChange = { simBody = it },
                            label = stringResource(R.string.sample_message),
                            placeholder = "e.g. Sent Rs.450.00 from HDFC Bank AC **1234 to SWIGGY on 15-09-24",
                            singleLine = false,
                            maxLines = 5
                        )

                        VittifyButton(
                            text = stringResource(R.string.simulate_button),
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    pendingSimulation = simSender to simBody
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    executeSimulation(simSender, simBody)
                                }
                            },
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Medium,
                            state = when {
                                isSimulating -> VittifyButtonState.Loading
                                simBody.isBlank() -> VittifyButtonState.Disabled
                                else -> VittifyButtonState.Default
                            },
                            leadingIcon = Icons.Rounded.PlayArrow,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showTopBar) {
        VittifyScreenScaffold(
            modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            snackbarHost = { VittifySnackbarHost(snackbarHostState) },
            topBar = {
                VittifyTopAppBar(
                    mode = VittifyTopBarMode.Standard(
                        title = stringResource(R.string.developer_options),
                        showBackButton = true,
                        onBackClick = onNavigateBack
                    ),
                    scrollBehavior = scrollBehavior
                )
            }
        ) { contentPadding ->
            bodyList(contentPadding)
        }
    } else {
        Box(modifier = modifier.fillMaxSize()) {
            bodyList(PaddingValues())
            VittifySnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
            )
        }
    }

    if (showRandomConfigSheet) {
        RandomDataConfigSheet(
            onDismiss = { showRandomConfigSheet = false },
            onGenerate = { config ->
                showRandomConfigSheet = false
                settingsViewModel.seedSampleData(config)
            }
        )
    }
}
