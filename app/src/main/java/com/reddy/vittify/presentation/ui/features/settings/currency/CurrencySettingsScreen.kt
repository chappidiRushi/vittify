package com.reddy.vittify.presentation.ui.features.settings.currency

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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.accounts.CurrencyViewModel
import com.reddy.vittify.presentation.ui.components.CurrencyBottomSheet
import com.reddy.vittify.presentation.ui.components.ExchangeRatesBottomSheet
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.settingOptionHighlight
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencySettingsScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    currencySettingsViewModel: CurrencySettingsViewModel = hiltViewModel(),
    currencyViewModel: CurrencyViewModel = hiltViewModel()
) {
    val uiState by currencySettingsViewModel.uiState.collectAsStateWithLifecycle()
    val ratesUiState by currencyViewModel.uiState.collectAsStateWithLifecycle()
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    var showUnifiedCurrencyPicker by remember { mutableStateOf(false) }
    var showDefaultCurrencyPicker by remember { mutableStateOf(false) }
    var showExchangeRateSheet by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val bringIntoViewRequesters = remember {
        mapOf(
            "unified-currency" to BringIntoViewRequester(),
            "currency-picker" to BringIntoViewRequester(),
            "exchange-rates" to BringIntoViewRequester()
        )
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            val id = SettingsDeepLink.normalizeOptionSlug("currency", rawId)
            delay(300)
            bringIntoViewRequesters[id]?.bringIntoView()
            highlightedOptionId = id
            delay(2500)
            highlightedOptionId = null
        }
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.currency_settings_title),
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
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                CurrencyActionTile(
                    title = stringResource(R.string.currency),
                    subtitle = uiState.unifiedCurrencyCode ?: stringResource(R.string.select_currency),
                    icon = Icons.Rounded.AttachMoney,
                    tone = VittifyBadgeTone.GREEN,
                    onClick = { showUnifiedCurrencyPicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .settingOptionHighlight(
                            id = "currency-picker",
                            requester = bringIntoViewRequesters["currency-picker"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.large
                        )
                )

                CurrencyActionTile(
                    title = stringResource(R.string.exchange_rates),
                    subtitle = stringResource(R.string.rates_info_subtitle),
                    icon = Icons.AutoMirrored.Rounded.ShowChart,
                    tone = VittifyBadgeTone.BLUE,
                    onClick = {
                        currencyViewModel.loadConversions(ratesUiState.selectedCurrency?.code ?: "INR")
                        showExchangeRateSheet = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .settingOptionHighlight(
                            id = "exchange-rates",
                            requester = bringIntoViewRequesters["exchange-rates"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.large
                        )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "unified-currency",
                        requester = bringIntoViewRequesters["unified-currency"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(ListItemPosition.Top)
                    ),
                    title = stringResource(R.string.unified_currency),
                    subtitle = stringResource(R.string.unified_currency_subtitle),
                    checked = uiState.unifiedCurrencyEnabled,
                    onCheckedChange = { currencySettingsViewModel.toggleUnifiedCurrency() },
                    position = ListItemPosition.Top
                )

                AnimatedVisibility(
                    visible = uiState.unifiedCurrencyEnabled,
                    enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                    exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                ) {
                    CurrencySelectionRow(
                        label = stringResource(R.string.display_currency),
                        value = uiState.unifiedCurrencyCode ?: stringResource(R.string.none),
                        position = ListItemPosition.Middle,
                        onClick = { showUnifiedCurrencyPicker = true }
                    )
                }

                VittifyPreferenceSwitch(
                    title = stringResource(R.string.default_currency),
                    subtitle = stringResource(R.string.default_currency_subtitle),
                    checked = uiState.defaultCurrencyEnabled,
                    onCheckedChange = { currencySettingsViewModel.toggleDefaultCurrency() },
                    position = if (uiState.defaultCurrencyEnabled) {
                        ListItemPosition.Middle
                    } else {
                        ListItemPosition.Bottom
                    }
                )

                AnimatedVisibility(
                    visible = uiState.defaultCurrencyEnabled,
                    enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                    exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                ) {
                    CurrencySelectionRow(
                        label = stringResource(R.string.default_label),
                        value = uiState.defaultCurrencyCode ?: stringResource(R.string.none),
                        position = ListItemPosition.Bottom,
                        onClick = { showDefaultCurrencyPicker = true }
                    )
                }
            }
        }
    }

    if (showExchangeRateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ExchangeRatesBottomSheet(
            uiState = ratesUiState,
            onDismiss = { showExchangeRateSheet = false },
            sheetState = sheetState,
            onSaveCustomRate = currencyViewModel::saveCustomRate,
            onResetCustomRate = currencyViewModel::resetCustomRate
        )
    }

    if (showUnifiedCurrencyPicker) {
        CurrencyBottomSheet(
            selectedCurrency = uiState.unifiedCurrencyCode ?: "INR",
            onCurrencySelected = { code ->
                currencySettingsViewModel.setUnifiedCurrency(code)
                showUnifiedCurrencyPicker = false
            },
            onDismiss = { showUnifiedCurrencyPicker = false }
        )
    }

    if (showDefaultCurrencyPicker) {
        CurrencyBottomSheet(
            selectedCurrency = uiState.defaultCurrencyCode ?: "INR",
            onCurrencySelected = { code ->
                currencySettingsViewModel.setDefaultCurrency(code)
                showDefaultCurrencyPicker = false
            },
            onDismiss = { showDefaultCurrencyPicker = false }
        )
    }
}

@Composable
private fun CurrencyActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tone: VittifyBadgeTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentPadding = PaddingValues(spacing.standard),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(icon),
                tone = tone,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = sizes.categoryBadge,
                iconSize = sizes.iconMd
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CurrencySelectionRow(
    label: String,
    value: String,
    position: ListItemPosition,
    onClick: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    VittifyListItem(
        position = position,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
        headline = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.micro)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
