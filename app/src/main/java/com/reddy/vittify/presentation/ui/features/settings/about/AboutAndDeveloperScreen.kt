package com.reddy.vittify.presentation.ui.features.settings.about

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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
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
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.features.settings.developer.DeveloperScreen
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutAndDeveloperScreen(
    onNavigateBack: () -> Unit,
    onNavigateToLicenses: () -> Unit,
    onNavigateToFaq: () -> Unit,
    onNavigateToGuides: () -> Unit,
    onNavigateToPrivacyPolicy: () -> Unit,
    onNavigateToTermsOfService: () -> Unit,
    onNavigateToCredits: () -> Unit,
    onNavigateToComponentPreview: () -> Unit,
    initialTab: Int = 0,
    targetOptionId: String? = null
) {
    val spacing = VittifyTheme.spacing
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var selectedTab by rememberSaveable(initialTab) {
        mutableIntStateOf(initialTab.coerceIn(0, 1))
    }

    LaunchedEffect(targetOptionId) {
        when (targetOptionId?.lowercase()) {
            "developer", "developer-options", "webhook-mode", "sample-data", "simulate-sms" -> selectedTab = 1
            "about", "check-updates", "faq", "guides", "licenses", "privacy-policy" -> selectedTab = 0
        }
    }

    val tabOptions = remember {
        persistentListOf(
            VittifySwitcherOption(value = 0, label = "About", icon = Icons.Rounded.Info),
            VittifySwitcherOption(value = 1, label = "Developer", icon = Icons.Rounded.Code)
        )
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "About & Developer",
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
                    label = "about_developer_tabs"
                ) { tab ->
                    if (tab == 0) {
                        AboutScreen(
                            onNavigateBack = onNavigateBack,
                            onNavigateToLicenses = onNavigateToLicenses,
                            onNavigateToDeveloper = { selectedTab = 1 },
                            onNavigateToFaq = onNavigateToFaq,
                            onNavigateToGuides = onNavigateToGuides,
                            onNavigateToPrivacyPolicy = onNavigateToPrivacyPolicy,
                            onNavigateToTermsOfService = onNavigateToTermsOfService,
                            onNavigateToCredits = onNavigateToCredits,
                            showTopBar = false
                        )
                    } else {
                        DeveloperScreen(
                            onNavigateBack = onNavigateBack,
                            onNavigateToComponentPreview = onNavigateToComponentPreview,
                            showTopBar = false
                        )
                    }
                }
            }
        }
    }
}
