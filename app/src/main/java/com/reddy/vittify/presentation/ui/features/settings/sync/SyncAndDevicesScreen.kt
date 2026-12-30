package com.reddy.vittify.presentation.ui.features.settings.sync

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Webhook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.features.couple.CoupleTrackerScreen
import com.reddy.vittify.presentation.ui.features.settings.SettingsViewModel
import com.reddy.vittify.presentation.ui.features.settings.webhooks.WebhooksScreen
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.webcompanion.ui.WebCompanionScreen
import kotlinx.collections.immutable.toImmutableList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncAndDevicesScreen(
    onNavigateBack: () -> Unit,
    onNavigateToWebhookEditor: (String?) -> Unit,
    initialTab: Int = 0,
    targetOptionId: String? = null,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val isWebhookModeEnabled by settingsViewModel.isWebhookModeEnabled.collectAsStateWithLifecycle(initialValue = false)
    val spacing = VittifyTheme.spacing
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val tabOptions = remember(isWebhookModeEnabled) {
        buildList {
            add(VittifySwitcherOption(value = 0, label = "Partner Sync", icon = Icons.Rounded.Favorite))
            add(VittifySwitcherOption(value = 1, label = "Web Access", icon = Icons.Rounded.Laptop))
            if (isWebhookModeEnabled) {
                add(VittifySwitcherOption(value = 2, label = "Webhooks", icon = Icons.Rounded.Webhook))
            }
        }.toImmutableList()
    }

    var selectedTab by rememberSaveable(initialTab) {
        mutableIntStateOf(initialTab.coerceIn(0, 2))
    }

    LaunchedEffect(targetOptionId, isWebhookModeEnabled) {
        when (targetOptionId?.lowercase()) {
            "web-companion", "web_companion", "web-access" -> selectedTab = 1
            "webhooks" -> if (isWebhookModeEnabled) selectedTab = 2
            "partner-sync", "couple-tracker" -> selectedTab = 0
        }
    }

    LaunchedEffect(isWebhookModeEnabled, selectedTab) {
        if (!isWebhookModeEnabled && selectedTab >= 2) {
            selectedTab = 0
        }
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "Sync & Connected Devices",
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.standard, vertical = spacing.tight)
            ) {
                VittifySegmentedSwitcher(
                    options = tabOptions,
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "sync_devices_tabs"
                ) { tab ->
                    when (tab) {
                        0 -> CoupleTrackerScreen(
                            onNavigateBack = onNavigateBack,
                            showTopBar = false
                        )
                        1 -> WebCompanionScreen(
                            onNavigateBack = onNavigateBack,
                            showTopBar = false
                        )
                        else -> if (isWebhookModeEnabled) {
                            WebhooksScreen(
                                onNavigateBack = onNavigateBack,
                                onNavigateToEditor = onNavigateToWebhookEditor,
                                showTopBar = false
                            )
                        } else {
                            CoupleTrackerScreen(
                                onNavigateBack = onNavigateBack,
                                showTopBar = false
                            )
                        }
                    }
                }
            }
        }
    }
}
