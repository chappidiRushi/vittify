package com.reddy.vittify.presentation.ui.features.settings.notifications

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Upcoming
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyTimePickerDialog
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    notificationViewModel: NotificationViewModel = hiltViewModel()
) {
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
    val context = LocalContext.current

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "Notifications & Reminders",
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
                bottom = spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
        ) {
            item(key = "header_scan", contentType = "header") {
                VittifySectionHeader(title = "Daily Scan Reminders")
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
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Notifications),
                    badgeTone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Squircle,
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
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Schedule),
                                    tone = VittifyBadgeTone.GREEN,
                                    badgeShape = VittifyBadgeShape.Circle,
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
                            supporting = {
                                Text(
                                    text = "Preferred daily reminder time",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    title = "Upcoming Bills",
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
                    badgeShape = VittifyBadgeShape.Flower,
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
                        badgeShape = when (index % 4) {
                            0 -> VittifyBadgeShape.Scallop
                            1 -> VittifyBadgeShape.Pentagon
                            2 -> VittifyBadgeShape.Clover
                            else -> VittifyBadgeShape.Squircle
                        },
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
}
