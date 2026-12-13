package com.reddy.vittify.presentation.ui.features.settings.notifications

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Upcoming
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyTimePickerDialog
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.icons.Clock
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Notification
import com.reddy.vittify.presentation.ui.icons.Notifications
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    notificationViewModel: NotificationViewModel = hiltViewModel()
) {
    val transactionPopupEnabled by notificationViewModel.transactionPopupEnabled.collectAsStateWithLifecycle()
    val scanEnabled by notificationViewModel.scanNewTransactionsEnabled.collectAsStateWithLifecycle()
    val alertTimeMinutes by notificationViewModel.scanNewTransactionsAlertTime.collectAsStateWithLifecycle()
    val formattedAlertTime by notificationViewModel.formattedAlertTime.collectAsStateWithLifecycle()
    val upcomingEnabled by notificationViewModel.upcomingNotificationsEnabled.collectAsStateWithLifecycle()
    val subscriptions by notificationViewModel.subscriptions.collectAsStateWithLifecycle()

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    val bringIntoViewRequesters = remember {
        mapOf(
            "bank-push-notifications" to BringIntoViewRequester(),
            "transaction-popup" to BringIntoViewRequester(),
            "remind-transactions" to BringIntoViewRequester(),
            "alert-time" to BringIntoViewRequester(),
            "upcoming-alerts" to BringIntoViewRequester()
        )
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            val id = SettingsDeepLink.normalizeOptionSlug("notifications", rawId)
            delay(300)
            bringIntoViewRequesters[id]?.bringIntoView()
            highlightedOptionId = id
            delay(2500)
            highlightedOptionId = null
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showTimePicker by remember { mutableStateOf(false) }
    var showPermissionGuide by remember { mutableStateOf(false) }
    var showOverlayPermissionGuide by remember { mutableStateOf(false) }
    var pendingEnablePopup by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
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

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.notifications),
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.tight,
                bottom = sizes.bottomBarHeight + spacing.standard
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
        ) {
            item(key = "header_access", contentType = "header") {
                VittifySectionHeader(title = stringResource(R.string.notification_access))
            }

            item(key = "bank_push_notifications", contentType = "switch") {
                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "bank-push-notifications",
                        requester = bringIntoViewRequesters["bank-push-notifications"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(ListItemPosition.Single)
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
                    iconSpec = VittifyIconSpec.Vector(Iconax.Notifications),
                    badgeTone = if (isNotificationAccessGranted) VittifyBadgeTone.GREEN else VittifyBadgeTone.ORANGE,
                    position = ListItemPosition.Single
                )
            }

            item(key = "header_transaction_alerts", contentType = "header") {
                VittifySectionHeader(
                    title = stringResource(R.string.transaction_alerts_section),
                    modifier = Modifier.padding(top = spacing.compact)
                )
            }

            item(key = "transaction_popup", contentType = "switch") {
                val needsPermission = transactionPopupEnabled && !hasOverlayPermission
                val position = if (needsPermission) ListItemPosition.Top else ListItemPosition.Single
                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "transaction-popup",
                        requester = bringIntoViewRequesters["transaction-popup"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(position)
                    ),
                    title = stringResource(R.string.transaction_popup),
                    subtitle = stringResource(R.string.transaction_popup_desc),
                    checked = transactionPopupEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasOverlayPermission) {
                            showOverlayPermissionGuide = true
                        } else {
                            notificationViewModel.setTransactionPopupEnabled(enabled)
                        }
                    },
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Layers),
                    badgeTone = if (needsPermission) VittifyBadgeTone.ORANGE else VittifyBadgeTone.CYAN,
                    position = position
                )
            }

            if (transactionPopupEnabled && !hasOverlayPermission) {
                item(key = "transaction_popup_permission", contentType = "row") {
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

            item(key = "header_scan", contentType = "header") {
                VittifySectionHeader(
                    title = stringResource(R.string.scan_settings),
                    modifier = Modifier.padding(top = spacing.compact)
                )
            }

            item(key = "remind_transactions", contentType = "switch") {
                val position = if (scanEnabled) ListItemPosition.Top else ListItemPosition.Single
                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "remind-transactions",
                        requester = bringIntoViewRequesters["remind-transactions"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(position)
                    ),
                    title = stringResource(R.string.remind_transactions),
                    subtitle = stringResource(R.string.remind_transactions_desc),
                    checked = scanEnabled,
                    onCheckedChange = notificationViewModel::setScanNewTransactionsEnabled,
                    iconSpec = VittifyIconSpec.Vector(Iconax.Notification),
                    badgeTone = VittifyBadgeTone.BLUE,
                    position = position
                )
            }

            if (scanEnabled) {
                item(key = "alert_time", contentType = "row") {
                    AnimatedVisibility(
                        visible = scanEnabled,
                        enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                        exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                    ) {
                        VittifyListItem(
                            modifier = Modifier.settingOptionHighlight(
                                id = "alert-time",
                                requester = bringIntoViewRequesters["alert-time"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Bottom)
                            ),
                            position = ListItemPosition.Bottom,
                            onClick = { showTimePicker = true },
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Iconax.Clock),
                                    tone = VittifyBadgeTone.GREEN,
                                    badgeShape = VittifyBadgeShape.Squircle,
                                    badgeSize = sizes.categoryBadge,
                                    iconSize = sizes.iconMd
                                )
                            },
                            headline = {
                                Text(
                                    text = stringResource(R.string.alert_time),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            trailing = {
                                VittifyChip(
                                    label = formattedAlertTime,
                                    variant = VittifyChipVariant.StatusTag,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    onClick = { showTimePicker = true }
                                )
                            }
                        )
                    }
                }
            }

            item(key = "header_upcoming", contentType = "header") {
                VittifySectionHeader(
                    title = stringResource(R.string.upcoming_transactions_section),
                    modifier = Modifier.padding(top = spacing.compact)
                )
            }

            item(key = "upcoming_toggle", contentType = "switch") {
                val position = if (!upcomingEnabled || subscriptions.isEmpty()) {
                    ListItemPosition.Single
                } else {
                    ListItemPosition.Top
                }
                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "upcoming-alerts",
                        requester = bringIntoViewRequesters["upcoming-alerts"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(position)
                    ),
                    title = stringResource(R.string.upcoming_transactions_section),
                    subtitle = stringResource(R.string.upcoming_transactions_desc),
                    checked = upcomingEnabled,
                    onCheckedChange = notificationViewModel::setUpcomingNotificationsEnabled,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Upcoming),
                    badgeTone = VittifyBadgeTone.PURPLE,
                    position = position
                )
            }

            if (upcomingEnabled && subscriptions.isNotEmpty()) {
                itemsIndexed(
                    items = subscriptions,
                    key = { _, item -> "sub_${item.subscription.id}" },
                    contentType = { _, _ -> "subscription_switch" }
                ) { index, item ->
                    val iconSpec = remember(
                        item.subscription.merchantName,
                        item.subscription.category,
                        item.subscription.subcategory
                    ) {
                        IconProvider.getIconForTransaction(
                            context = context,
                            merchantName = item.subscription.merchantName,
                            category = item.subscription.category,
                            subcategory = item.subscription.subcategory
                        ).toVittifyIconSpec()
                    }
                    val position = if (index == subscriptions.lastIndex) {
                        ListItemPosition.Bottom
                    } else {
                        ListItemPosition.Middle
                    }
                    VittifyPreferenceSwitch(
                        title = item.subscription.merchantName,
                        subtitle = item.formattedNextPaymentDate,
                        checked = item.isNotificationEnabled,
                        onCheckedChange = { enabled ->
                            notificationViewModel.toggleSubscriptionNotification(item.subscription.id, enabled)
                        },
                        iconSpec = iconSpec,
                        position = position
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        val initialHour = (alertTimeMinutes / 60).toInt().coerceIn(0, 23)
        val initialMinute = (alertTimeMinutes % 60).toInt().coerceIn(0, 59)
        val timePickerState = rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute
        )
        VittifyTimePickerDialog(
            state = timePickerState,
            title = stringResource(R.string.alert_time),
            onConfirm = {
                val newMinutes = (timePickerState.hour * 60 + timePickerState.minute).toLong()
                notificationViewModel.setScanNewTransactionsAlertTime(newMinutes)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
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
                        PermissionStepRow("1.", stringResource(R.string.step_1))
                        PermissionStepRow("2.", stringResource(R.string.step_2))
                        PermissionStepRow("3.", stringResource(R.string.step_3))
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
                        PermissionStepRow("1.", stringResource(R.string.overlay_step_1))
                        PermissionStepRow("2.", stringResource(R.string.overlay_step_2))
                        PermissionStepRow("3.", stringResource(R.string.overlay_step_3))
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStepRow(stepNumber: String, text: String) {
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
