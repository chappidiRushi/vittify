package com.reddy.vittify.presentation.ui.features.settings.sms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyCircularProgress
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.components.settingOptionHighlight
import com.reddy.vittify.presentation.ui.features.settings.SettingsViewModel
import com.reddy.vittify.presentation.ui.icons.Clock
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SMSScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    onNavigateToUnrecognizedSms: () -> Unit = {},
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    @Suppress("UNUSED_PARAMETER") blurEffects: Boolean = false
) {
    val smsScanMonths by settingsViewModel.smsScanMonths.collectAsStateWithLifecycle(initialValue = 3)
    val smsScanAllTime by settingsViewModel.smsScanAllTime.collectAsStateWithLifecycle(initialValue = true)
    val isScanningSms by settingsViewModel.isScanningSms.collectAsStateWithLifecycle()
    val unreportedCount by settingsViewModel.unreportedSmsCount.collectAsStateWithLifecycle()

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val haptic = rememberAppHapticFeedback()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showSmsScanSheet by remember { mutableStateOf(false) }

    val bringIntoViewRequesters = remember {
        mapOf(
            "rescan-sms" to BringIntoViewRequester(),
            "scan-range" to BringIntoViewRequester(),
            "scan-all-time" to BringIntoViewRequester(),
            "unrecognized" to BringIntoViewRequester()
        )
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            val id = SettingsDeepLink.normalizeOptionSlug("sms", rawId)
            when (id) {
                "scan-range", "scan-all-time" -> {
                    showSmsScanSheet = true
                    delay(300)
                    bringIntoViewRequesters["scan-range"]?.bringIntoView()
                    highlightedOptionId = "scan-range"
                    delay(2500)
                    highlightedOptionId = null
                }
                else -> {
                    delay(300)
                    bringIntoViewRequesters[id]?.bringIntoView()
                    highlightedOptionId = id
                    delay(2500)
                    highlightedOptionId = null
                }
            }
        }
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.sms_title),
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
            item(key = "sms_sync_section") {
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
                                    badgeSize = sizes.iconLg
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
                                shape = shapes.forListPosition(ListItemPosition.Bottom)
                            ),
                            position = ListItemPosition.Bottom,
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Iconax.Clock),
                                    tone = VittifyBadgeTone.PURPLE,
                                    badgeShape = VittifyBadgeShape.Flower,
                                    badgeSize = sizes.iconLg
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
                    }
                }
            }

            item(key = "sms_diagnostics_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = stringResource(R.string.sms_section_diagnostics))

                    VittifyListItem(
                        modifier = Modifier.settingOptionHighlight(
                            id = "unrecognized",
                            requester = bringIntoViewRequesters["unrecognized"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.forListPosition(ListItemPosition.Single)
                        ),
                        position = ListItemPosition.Single,
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.BugReport),
                                tone = VittifyBadgeTone.ORANGE,
                                badgeShape = VittifyBadgeShape.Pentagon,
                                badgeSize = sizes.iconLg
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
}
