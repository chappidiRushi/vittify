package com.reddy.vittify.presentation.ui.features.settings.transactions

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.accounts.CurrencyViewModel
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.components.CurrencyBottomSheet
import com.reddy.vittify.presentation.ui.components.ExchangeRatesBottomSheet
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.features.settings.currency.CurrencySettingsViewModel
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.delay

/**
 * Unified transaction behavior and currency preferences screen.
 * Replaces the separate TransactionSettingsScreen and CurrencySettingsScreen while preserving
 * all options and removing duplicate currency controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsAndCurrencyScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    transactionSettingsViewModel: TransactionSettingsViewModel = hiltViewModel(),
    currencySettingsViewModel: CurrencySettingsViewModel = hiltViewModel(),
    currencyViewModel: CurrencyViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    val useCategoryAsMerchant by transactionSettingsViewModel.useCategoryAsMerchant.collectAsStateWithLifecycle()
    val preserveAccountOrder by transactionSettingsViewModel.preserveAccountOrder.collectAsStateWithLifecycle()
    val directFieldEditing by transactionSettingsViewModel.directFieldEditing.collectAsStateWithLifecycle()

    val currencyState by currencySettingsViewModel.uiState.collectAsStateWithLifecycle()
    val ratesUiState by currencyViewModel.uiState.collectAsStateWithLifecycle()

    var showUnifiedCurrencyPicker by remember { mutableStateOf(false) }
    var showDefaultCurrencyPicker by remember { mutableStateOf(false) }
    var showExchangeRateSheet by remember { mutableStateOf(false) }

    val bringIntoViewRequesters = remember {
        mapOf(
            "use-category-as-merchant" to BringIntoViewRequester(),
            "preserve-account-order" to BringIntoViewRequester(),
            "direct-field-editing" to BringIntoViewRequester(),
            "unified-currency" to BringIntoViewRequester(),
            "currency-picker" to BringIntoViewRequester(),
            "default-currency" to BringIntoViewRequester(),
            "exchange-rates" to BringIntoViewRequester()
        )
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            val txId = SettingsDeepLink.normalizeOptionSlug("transactions", rawId)
            val currencyId = SettingsDeepLink.normalizeOptionSlug("currency", rawId)
            val id = if (txId in bringIntoViewRequesters) txId else currencyId
            when (id) {
                "currency-picker" -> showUnifiedCurrencyPicker = true
                "exchange-rates" -> {
                    currencyViewModel.loadConversions(ratesUiState.selectedCurrency?.code ?: "INR")
                    showExchangeRateSheet = true
                }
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
                    title = "Transactions & Currency",
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = innerPadding.calculateTopPadding() + spacing.compact,
                bottom = innerPadding.calculateBottomPadding() + spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.section)
        ) {
            item(key = "entry_editing_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = "Entry & Editing")

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "use-category-as-merchant",
                                requester = bringIntoViewRequesters["use-category-as-merchant"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Top)
                            ),
                            title = stringResource(R.string.use_category_as_merchant),
                            subtitle = "Auto-fill merchant from category when blank",
                            checked = useCategoryAsMerchant,
                            onCheckedChange = transactionSettingsViewModel::setUseCategoryAsMerchant,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Storefront),
                            badgeTone = VittifyBadgeTone.BLUE,
                            badgeShape = VittifyBadgeShape.Scallop,
                            position = ListItemPosition.Top
                        )

                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "preserve-account-order",
                                requester = bringIntoViewRequesters["preserve-account-order"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Middle)
                            ),
                            title = stringResource(R.string.preserve_account_order),
                            subtitle = "Keep account list order steady while editing",
                            checked = preserveAccountOrder,
                            onCheckedChange = transactionSettingsViewModel::setPreserveAccountOrder,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AccountBalance),
                            badgeTone = VittifyBadgeTone.CYAN,
                            badgeShape = VittifyBadgeShape.Pentagon,
                            position = ListItemPosition.Middle
                        )

                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "direct-field-editing",
                                requester = bringIntoViewRequesters["direct-field-editing"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Bottom)
                            ),
                            title = stringResource(R.string.direct_field_editing),
                            subtitle = "Tap merchant, date, or type to edit inline",
                            checked = directFieldEditing,
                            onCheckedChange = transactionSettingsViewModel::setDirectFieldEditing,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Edit),
                            badgeTone = VittifyBadgeTone.ORANGE,
                            badgeShape = VittifyBadgeShape.TiltedOval,
                            position = ListItemPosition.Bottom
                        )
                    }
                }
            }

            item(key = "currency_rates_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = "Currency & Rates")

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "unified-currency",
                                requester = bringIntoViewRequesters["unified-currency"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Top)
                            ),
                            title = "Display Currency",
                            subtitle = if (currencyState.unifiedCurrencyEnabled) {
                                "Converting all totals to ${currencyState.unifiedCurrencyCode ?: "INR"}"
                            } else {
                                "Show all totals in a single currency"
                            },
                            checked = currencyState.unifiedCurrencyEnabled,
                            onCheckedChange = { currencySettingsViewModel.toggleUnifiedCurrency() },
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CurrencyExchange),
                            badgeTone = VittifyBadgeTone.GREEN,
                            badgeShape = VittifyBadgeShape.Circle,
                            position = ListItemPosition.Top
                        )

                        AnimatedVisibility(
                            visible = currencyState.unifiedCurrencyEnabled,
                            enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                            exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                        ) {
                            CurrencyPickerSubRow(
                                modifier = Modifier.settingOptionHighlight(
                                    id = "currency-picker",
                                    requester = bringIntoViewRequesters["currency-picker"],
                                    highlightedId = highlightedOptionId,
                                    shape = shapes.forListPosition(ListItemPosition.Middle)
                                ),
                                label = stringResource(R.string.display_currency),
                                value = currencyState.unifiedCurrencyCode ?: stringResource(R.string.none),
                                position = ListItemPosition.Middle,
                                onClick = { showUnifiedCurrencyPicker = true }
                            )
                        }

                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "default-currency",
                                requester = bringIntoViewRequesters["default-currency"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Middle)
                            ),
                            title = "Default Entry Currency",
                            subtitle = if (currencyState.defaultCurrencyEnabled) {
                                "Pre-selected as ${currencyState.defaultCurrencyCode ?: "INR"} for new entries"
                            } else {
                                stringResource(R.string.default_currency_subtitle)
                            },
                            checked = currencyState.defaultCurrencyEnabled,
                            onCheckedChange = { currencySettingsViewModel.toggleDefaultCurrency() },
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AttachMoney),
                            badgeTone = VittifyBadgeTone.GREEN,
                            badgeShape = VittifyBadgeShape.Clover,
                            position = ListItemPosition.Middle
                        )

                        AnimatedVisibility(
                            visible = currencyState.defaultCurrencyEnabled,
                            enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                            exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                        ) {
                            CurrencyPickerSubRow(
                                label = stringResource(R.string.default_label),
                                value = currencyState.defaultCurrencyCode ?: stringResource(R.string.none),
                                position = ListItemPosition.Middle,
                                onClick = { showDefaultCurrencyPicker = true }
                            )
                        }

                        VittifyListItem(
                            modifier = Modifier.settingOptionHighlight(
                                id = "exchange-rates",
                                requester = bringIntoViewRequesters["exchange-rates"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Bottom)
                            ),
                            position = ListItemPosition.Bottom,
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.AutoMirrored.Rounded.ShowChart),
                                    tone = VittifyBadgeTone.BLUE,
                                    badgeShape = VittifyBadgeShape.Flower,
                                    badgeSize = sizes.categoryBadge,
                                    iconSize = sizes.iconMd
                                )
                            },
                            headline = {
                                Text(
                                    text = stringResource(R.string.exchange_rates),
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            supporting = {
                                Text("View and customize live conversion rates")
                            },
                            trailing = {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = {
                                currencyViewModel.loadConversions(ratesUiState.selectedCurrency?.code ?: "INR")
                                showExchangeRateSheet = true
                            }
                        )
                    }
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
            selectedCurrency = currencyState.unifiedCurrencyCode ?: "INR",
            onCurrencySelected = { code ->
                currencySettingsViewModel.setUnifiedCurrency(code)
                showUnifiedCurrencyPicker = false
            },
            onDismiss = { showUnifiedCurrencyPicker = false }
        )
    }

    if (showDefaultCurrencyPicker) {
        CurrencyBottomSheet(
            selectedCurrency = currencyState.defaultCurrencyCode ?: "INR",
            onCurrencySelected = { code ->
                currencySettingsViewModel.setDefaultCurrency(code)
                showDefaultCurrencyPicker = false
            },
            onDismiss = { showDefaultCurrencyPicker = false }
        )
    }
}

@Composable
private fun CurrencyPickerSubRow(
    label: String,
    value: String,
    position: ListItemPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    VittifyListItem(
        modifier = modifier,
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
