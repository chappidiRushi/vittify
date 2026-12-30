package com.reddy.vittify.presentation.ui.features.settings.autocapture

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyCircularProgress
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.features.settings.SettingsViewModel
import com.reddy.vittify.presentation.ui.features.settings.notifications.NotificationViewModel
import com.reddy.vittify.presentation.ui.features.settings.transactions.TransactionSettingsViewModel
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Unified auto-capture screen combining SMS inbox scanning, SMS merchant fallback,
 * unrecognized message reporting, bank push notification access, and transaction review popup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoCaptureScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    onNavigateToUnrecognizedSms: () -> Unit = {},
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    transactionSettingsViewModel: TransactionSettingsViewModel = hiltViewModel(),
    notificationViewModel: NotificationViewModel = hiltViewModel()
) {
    val smsScanMonths by settingsViewModel.smsScanMonths.collectAsStateWithLifecycle(initialValue = 3)
    val smsScanAllTime by settingsViewModel.smsScanAllTime.collectAsStateWithLifecycle(initialValue = true)
    val isScanningSms by settingsViewModel.isScanningSms.collectAsStateWithLifecycle()
    val unreportedCount by settingsViewModel.unreportedSmsCount.collectAsStateWithLifecycle()
    val useCategoryAsMerchantSms by transactionSettingsViewModel.useCategoryAsMerchantSms.collectAsStateWithLifecycle()
    val transactionPopupEnabled by notificationViewModel.transactionPopupEnabled.collectAsStateWithLifecycle()

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val haptic = rememberAppHapticFeedback()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var showSmsScanSheet by remember { mutableStateOf(false) }
    var showPermissionGuide by remember { mutableStateOf(false) }
    var showOverlayPermissionGuide by remember { mutableStateOf(false) }
    var pendingEnablePopup by remember { mutableStateOf(false) }
    var isNotificationAccessGranted by remember { mutableStateOf(false) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    LaunchedEffect(context) {
        isNotificationAccessGranted = withContext(Dispatchers.IO) {
            isNotificationListenerEnabled(context)
        }
        hasOverlayPermission = Settings.canDrawOverlays(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                coroutineScope.launch {
                    isNotificationAccessGranted = withContext(Dispatchers.IO) {
                        isNotificationListenerEnabled(context)
                    }
                    val overlayGranted = Settings.canDrawOverlays(context)
                    hasOverlayPermission = overlayGranted
                    if (pendingEnablePopup) {
                        pendingEnablePopup = false
                        if (overlayGranted) {
                            notificationViewModel.setTransactionPopupEnabled(true)
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val bringIntoViewRequesters = remember {
        mapOf(
            "rescan-sms" to BringIntoViewRequester(),
            "scan-range" to BringIntoViewRequester(),
            "scan-all-time" to BringIntoViewRequester(),
            "use-category-as-merchant-sms" to BringIntoViewRequester(),
            "unrecognized" to BringIntoViewRequester(),
            "unrecognized-sms" to BringIntoViewRequester(),
            "bank-push-notifications" to BringIntoViewRequester(),
            "transaction-popup" to BringIntoViewRequester()
        )
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            val id = when (rawId.lowercase().trim().replace("_", "-")) {
                "scan-range", "sms-range", "months", "scan-all-time", "all-time" -> "scan-range"
                "unrecognized-sms", "unrecognized" -> "unrecognized"
                else -> SettingsDeepLink.normalizeOptionSlug(
                    page = if (rawId.contains("push") || rawId.contains("popup") || rawId.contains("overlay")) "notifications" else "sms",
                    option = rawId
                )
            }
            if (id == "scan-range") {
                showSmsScanSheet = true
            }
            delay(300)
            bringIntoViewRequesters[id]?.bringIntoView()
            highlightedOptionId = id
            delay(2500)
            highlightedOptionId = null
        }
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "Auto-Capture",
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = paddingValues.calculateTopPadding() + spacing.compact,
                bottom = paddingValues.calculateBottomPadding() + spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.section)
        ) {
            item(key = "sms_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = stringResource(R.string.sms_section_sync))

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyListItem(
                            modifier = Modifier.settingOptionHighlight(
                                id = "rescan-sms",
                                requester = bringIntoViewRequesters["rescan-sms"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Top)
                            ),
                            position = ListItemPosition.Top,
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Sync),
                                    tone = VittifyBadgeTone.BLUE,
                                    badgeShape = VittifyBadgeShape.Scallop,
                                    badgeSize = sizes.categoryBadge,
                                    iconSize = sizes.iconMd
                                )
                            },
                            headline = { Text(stringResource(R.string.rescan_sms_title)) },
                            supporting = { Text(stringResource(R.string.rescan_sms_desc)) },
                            trailing = {
                                if (isScanningSms) {
                                    VittifyCircularProgress()
                                } else {
                                    VittifyChip(
                                        label = stringResource(R.string.rescan_sms_button),
                                        selected = true,
                                        variant = VittifyChipVariant.StatusTag,
                                        compact = true,
                                        onClick = {
                                            haptic.success()
                                            settingsViewModel.rescanSms()
                                        }
                                    )
                                }
                            },
                            onClick = {
                                if (!isScanningSms) {
                                    haptic.success()
                                    settingsViewModel.rescanSms()
                                }
                            }
                        )

                        VittifyListItem(
                            modifier = Modifier.settingOptionHighlight(
                                id = "scan-range",
                                requester = bringIntoViewRequesters["scan-range"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Middle)
                            ),
                            position = ListItemPosition.Middle,
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Schedule),
                                    tone = VittifyBadgeTone.PURPLE,
                                    badgeShape = VittifyBadgeShape.Flower,
                                    badgeSize = sizes.categoryBadge,
                                    iconSize = sizes.iconMd
                                )
                            },
                            headline = { Text(stringResource(R.string.sms_scan_period)) },
                            supporting = {
                                Text(
                                    if (smsScanAllTime) {
                                        stringResource(R.string.scan_all_sms)
                                    } else {
                                        stringResource(R.string.scan_months_format, smsScanMonths)
                                    }
                                )
                            },
                            trailing = {
                                VittifyChip(
                                    label = if (smsScanAllTime) {
                                        stringResource(R.string.range_all_time)
                                    } else {
                                        stringResource(R.string.months_count_format, smsScanMonths)
                                    },
                                    selected = false,
                                    variant = VittifyChipVariant.StatusTag,
                                    compact = true,
                                    onClick = { showSmsScanSheet = true }
                                )
                            },
                            onClick = { showSmsScanSheet = true }
                        )

                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "use-category-as-merchant-sms",
                                requester = bringIntoViewRequesters["use-category-as-merchant-sms"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Middle)
                            ),
                            title = stringResource(R.string.use_category_as_merchant_sms),
                            subtitle = "Fill category name when SMS merchant is blank",
                            checked = useCategoryAsMerchantSms,
                            onCheckedChange = transactionSettingsViewModel::setUseCategoryAsMerchantSms,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Sms),
                            badgeTone = VittifyBadgeTone.CYAN,
                            badgeShape = VittifyBadgeShape.Pentagon,
                            position = ListItemPosition.Middle
                        )

                        VittifyListItem(
                            modifier = Modifier.settingOptionHighlight(
                                id = "unrecognized",
                                requester = bringIntoViewRequesters["unrecognized"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Bottom)
                            ),
                            position = ListItemPosition.Bottom,
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.BugReport),
                                    tone = VittifyBadgeTone.ORANGE,
                                    badgeShape = VittifyBadgeShape.TiltedOval,
                                    badgeSize = sizes.categoryBadge,
                                    iconSize = sizes.iconMd
                                )
                            },
                            headline = { Text(stringResource(R.string.unrecognized_bank_messages)) },
                            supporting = {
                                Text(
                                    if (unreportedCount > 0) {
                                        pluralStringResource(R.plurals.unrecognized_messages_count, unreportedCount, unreportedCount)
                                    } else {
                                        stringResource(R.string.no_unrecognized_messages)
                                    }
                                )
                            },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                ) {
                                    if (unreportedCount > 0) {
                                        VittifyChip(
                                            label = unreportedCount.toString(),
                                            selected = true,
                                            variant = VittifyChipVariant.StatusTag,
                                            compact = true
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = onNavigateToUnrecognizedSms
                        )
                    }
                }
            }

            item(key = "realtime_alerts_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = "Real-Time Alerts")

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "bank-push-notifications",
                                requester = bringIntoViewRequesters["bank-push-notifications"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Top)
                            ),
                            title = stringResource(R.string.bank_push_notifications),
                            subtitle = if (isNotificationAccessGranted) {
                                stringResource(R.string.notification_access_active)
                            } else {
                                stringResource(R.string.notification_access_desc)
                            },
                            checked = isNotificationAccessGranted,
                            onCheckedChange = {
                                if (!isNotificationAccessGranted) {
                                    showPermissionGuide = true
                                } else {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            },
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.NotificationsActive),
                            badgeTone = if (isNotificationAccessGranted) VittifyBadgeTone.GREEN else VittifyBadgeTone.ORANGE,
                            badgeShape = VittifyBadgeShape.Clover,
                            position = ListItemPosition.Top
                        )

                        val needsOverlayPermission = transactionPopupEnabled && !hasOverlayPermission
                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "transaction-popup",
                                requester = bringIntoViewRequesters["transaction-popup"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(
                                    if (needsOverlayPermission) ListItemPosition.Middle else ListItemPosition.Bottom
                                )
                            ),
                            title = stringResource(R.string.transaction_popup),
                            subtitle = "Show quick review overlay after a bank alert",
                            checked = transactionPopupEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && !hasOverlayPermission) {
                                    showOverlayPermissionGuide = true
                                } else {
                                    notificationViewModel.setTransactionPopupEnabled(enabled)
                                }
                            },
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Layers),
                            badgeTone = if (needsOverlayPermission) VittifyBadgeTone.ORANGE else VittifyBadgeTone.CYAN,
                            badgeShape = VittifyBadgeShape.Squircle,
                            position = if (needsOverlayPermission) ListItemPosition.Middle else ListItemPosition.Bottom
                        )

                        if (needsOverlayPermission) {
                            VittifyListItem(
                                position = ListItemPosition.Bottom,
                                onClick = { showOverlayPermissionGuide = true },
                                leading = {
                                    VittifyCategoryBadge(
                                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.WarningAmber),
                                        tone = VittifyBadgeTone.ORANGE,
                                        badgeShape = VittifyBadgeShape.Squircle,
                                        badgeSize = sizes.categoryBadge,
                                        iconSize = sizes.iconMd
                                    )
                                },
                                headline = {
                                    Text(
                                        text = stringResource(R.string.overlay_permission_required),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                supporting = {
                                    Text(
                                        text = stringResource(R.string.transaction_popup_permission_missing),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailing = {
                                    VittifyChip(
                                        label = stringResource(R.string.open_settings),
                                        variant = VittifyChipVariant.StatusTag,
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        onClick = { showOverlayPermissionGuide = true }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSmsScanSheet) {
        val monthOptions = listOf(-1, 1, 2, 3, 6, 12, 24)
        val selectionOptions = monthOptions.map { months ->
            val label = when (months) {
                -1 -> stringResource(R.string.range_all_time)
                1 -> stringResource(R.string.one_month)
                24 -> stringResource(R.string.two_years)
                else -> stringResource(R.string.months_count_format, months)
            }
            VittifySelectionOption(
                key = months,
                title = label,
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Schedule)
            )
        }.toImmutableList()

        val selectedKey = if (smsScanAllTime) -1 else smsScanMonths

        VittifySelectionBottomSheet(
            title = stringResource(R.string.sms_scan_period),
            subtitle = stringResource(R.string.sms_scan_period_desc),
            options = selectionOptions,
            selectedKeys = persistentSetOf(selectedKey),
            searchable = false,
            onDismiss = { showSmsScanSheet = false },
            onSingleSelect = { months ->
                if (months == -1) {
                    settingsViewModel.updateSmsScanAllTime(true)
                } else {
                    settingsViewModel.updateSmsScanMonths(months)
                    settingsViewModel.updateSmsScanAllTime(false)
                }
            }
        )
    }

    if (showPermissionGuide) {
        VittifyDialog(
            title = stringResource(R.string.notification_access_required),
            tone = VittifyDialogTone.Warning,
            icon = Icons.Rounded.WarningAmber,
            confirmLabel = stringResource(R.string.open_settings),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                showPermissionGuide = false
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            },
            onDismiss = { showPermissionGuide = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                Text(
                    text = stringResource(R.string.notification_access_required_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                VittifyPlatter(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shapes.input,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentPadding = PaddingValues(spacing.standard)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        Text(
                            text = stringResource(R.string.how_to_enable),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        AutoCapturePermissionStepRow("1.", stringResource(R.string.step_1))
                        AutoCapturePermissionStepRow("2.", stringResource(R.string.step_2))
                        AutoCapturePermissionStepRow("3.", stringResource(R.string.step_3))
                    }
                }
            }
        }
    }

    if (showOverlayPermissionGuide) {
        VittifyDialog(
            title = stringResource(R.string.overlay_permission_required),
            tone = VittifyDialogTone.Warning,
            icon = Icons.Rounded.Layers,
            confirmLabel = stringResource(R.string.open_settings),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                showOverlayPermissionGuide = false
                pendingEnablePopup = true
                val overlayIntent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                runCatching { context.startActivity(overlayIntent) }.onFailure {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                }
            },
            onDismiss = {
                showOverlayPermissionGuide = false
                pendingEnablePopup = false
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                Text(
                    text = stringResource(R.string.overlay_permission_required_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                VittifyPlatter(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shapes.input,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentPadding = PaddingValues(spacing.standard)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        Text(
                            text = stringResource(R.string.how_to_enable),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        AutoCapturePermissionStepRow("1.", stringResource(R.string.overlay_step_1))
                        AutoCapturePermissionStepRow("2.", stringResource(R.string.overlay_step_2))
                        AutoCapturePermissionStepRow("3.", stringResource(R.string.overlay_step_3))
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoCapturePermissionStepRow(stepNumber: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(VittifyTheme.spacing.tight)) {
        Text(
            text = stepNumber,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    )
    return flat?.contains(context.packageName) == true
}
