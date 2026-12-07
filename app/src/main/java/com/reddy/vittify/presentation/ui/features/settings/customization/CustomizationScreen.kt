package com.reddy.vittify.presentation.ui.features.settings.customization

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.reddy.vittify.R
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.settingOptionHighlight
import com.reddy.vittify.presentation.ui.features.globalsearch.GlobalSearchViewModel
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Search
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizationScreen(
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    globalSearchViewModel: GlobalSearchViewModel = hiltViewModel(),
    @Suppress("UNUSED_PARAMETER") blurEffects: Boolean = true
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    var showGlobalSearchSettings by remember { mutableStateOf(false) }

    val bringIntoViewRequesters = remember {
        mapOf("global-search" to BringIntoViewRequester())
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            val id = SettingsDeepLink.normalizeOptionSlug("customization", rawId)
            if (id == "global-search") {
                showGlobalSearchSettings = true
            }
            delay(300)
            bringIntoViewRequesters[id]?.bringIntoView()
            highlightedOptionId = id
            delay(2500)
            highlightedOptionId = null
        }
    }

    VittifyScreenScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.customization),
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = spacing.standard, vertical = spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
        ) {
            VittifyListItem(
                modifier = Modifier.settingOptionHighlight(
                    id = "global-search",
                    requester = bringIntoViewRequesters["global-search"],
                    highlightedId = highlightedOptionId,
                    shape = shapes.forListPosition(ListItemPosition.Single)
                ),
                position = ListItemPosition.Single,
                onClick = { showGlobalSearchSettings = true },
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Iconax.Search),
                        tone = VittifyBadgeTone.ORANGE,
                        badgeShape = VittifyBadgeShape.Scallop,
                        badgeSize = sizes.settingsBadge,
                        iconSize = sizes.iconMd
                    )
                },
                headline = {
                    Text(
                        text = stringResource(R.string.global_search_settings),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                },
                supporting = {
                    Text(
                        text = stringResource(R.string.global_search_settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailing = {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
        }
    }

    if (showGlobalSearchSettings) {
        GlobalSearchSettingsBottomSheet(
            viewModel = globalSearchViewModel,
            onDismiss = { showGlobalSearchSettings = false }
        )
    }
}
