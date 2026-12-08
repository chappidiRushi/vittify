package com.reddy.vittify.presentation.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import com.reddy.vittify.R
import com.reddy.vittify.data.currency.model.CurrencyConversion
import com.reddy.vittify.data.model.Currency
import com.reddy.vittify.presentation.accounts.CurrencyViewModel
import com.reddy.vittify.presentation.effects.rememberOverscrollFlingBehavior
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Information
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyFrostedGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CurrencyBottomSheet(
    selectedCurrency: String,
    onCurrencySelected: (String) -> Unit,
    onDismiss: () -> Unit,
    viewModel: CurrencyViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes

    var searchQuery by remember { mutableStateOf("") }
    var showAllCurrencies by rememberSaveable { mutableStateOf(false) }
    var showExchangeRateInfo by rememberSaveable { mutableStateOf(false) }
    var showExchangeRateSheet by rememberSaveable { mutableStateOf(false) }
    var showAddCustomCurrencySheet by rememberSaveable { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val exchangeRatesSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = "Currencies",
        sheetState = sheetState,
        footerContent = {
            VittifyButton(
                text = stringResource(R.string.add_custom_currency),
                onClick = { showAddCustomCurrencySheet = true },
                leadingIcon = Icons.Default.Add,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            VittifySearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search currencies...",
                trailingContent = if (searchQuery.isEmpty()) {
                    {
                        VittifyIconButton(
                            icon = Iconax.Information,
                            contentDescription = "Exchange rate info",
                            onClick = { showExchangeRateInfo = true },
                            variant = VittifyIconButtonVariant.Standard
                        )
                    }
                } else {
                    null
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(
                        state = scrollState,
                        flingBehavior = rememberOverscrollFlingBehavior { scrollState }
                    )
            ) {
                val sourceCurrencies =
                    (if (uiState.currencies.isNotEmpty()) uiState.currencies else Currency.SUPPORTED_CURRENCIES)
                        .sortedBy { it.name }
                val filteredCurrencies = sourceCurrencies.filter {
                    it.code.contains(searchQuery, ignoreCase = true) ||
                        it.name.contains(searchQuery, ignoreCase = true) ||
                        it.symbol.contains(searchQuery, ignoreCase = true)
                }

                if (filteredCurrencies.isEmpty()) {
                    VittifyStateView(
                        title = "Currency not available",
                        message = "Try searching with a different currency code or add a custom one.",
                        mode = VittifyStateMode.Empty,
                        icon = Icons.Rounded.CurrencyExchange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.standard)
                    )
                } else {
                    val displayedCurrencies =
                        if (showAllCurrencies || searchQuery.isNotEmpty()) {
                            filteredCurrencies
                        } else {
                            filteredCurrencies.filter { currency ->
                                Currency.POPULAR_CURRENCY_CODES.contains(currency.code)
                            }.take(15)
                        }

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.input),
                        maxItemsInEachRow = 3,
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        displayedCurrencies.forEach { currency ->
                            CurrencyCard(
                                currency = currency,
                                isSelected = currency.code.equals(selectedCurrency, ignoreCase = true),
                                onCurrencyCardClick = {
                                    scope.launch { sheetState.hide() }
                                        .invokeOnCompletion {
                                            if (!sheetState.isVisible) {
                                                onCurrencySelected(currency.code)
                                            }
                                        }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (!showAllCurrencies && searchQuery.isEmpty() && filteredCurrencies.size > 15) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = spacing.standard),
                            contentAlignment = Alignment.Center
                        ) {
                            VittifyButton(
                                text = stringResource(R.string.view_all_currencies),
                                onClick = { showAllCurrencies = true },
                                variant = VittifyButtonVariant.Tonal,
                                size = VittifyButtonSize.Compact
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.standard))
            }
        }
    }

    if (showExchangeRateInfo) {
        VittifyDialog(
            title = stringResource(R.string.exchange_rates_notice_title),
            message = stringResource(R.string.exchange_rates_notice_text),
            tone = VittifyDialogTone.Info,
            icon = Icons.Outlined.Info,
            confirmLabel = stringResource(R.string.exchange_rates),
            dismissLabel = stringResource(R.string.ok),
            onConfirm = {
                showExchangeRateInfo = false
                showExchangeRateSheet = true
                viewModel.loadConversions(selectedCurrency)
            },
            onDismiss = { showExchangeRateInfo = false }
        )
    }

    if (showExchangeRateSheet) {
        ExchangeRatesBottomSheet(
            uiState = uiState,
            onDismiss = { showExchangeRateSheet = false },
            sheetState = exchangeRatesSheetState,
            onSaveCustomRate = { fromCurrency, toCurrency, rate ->
                viewModel.saveCustomRate(fromCurrency, toCurrency, rate)
            },
            onResetCustomRate = { fromCurrency, toCurrency ->
                viewModel.resetCustomRate(fromCurrency, toCurrency)
            }
        )
    }

    if (showAddCustomCurrencySheet) {
        AddCustomCurrencyBottomSheet(
            onDismiss = { showAddCustomCurrencySheet = false },
            onSave = { name, symbol, code, rate ->
                viewModel.addCustomCurrency(name, symbol, code, rate)
                showAddCustomCurrencySheet = false
                showExchangeRateSheet = true
            }
        )
    }
}

@Composable
private fun CurrencyCard(
    currency: Currency,
    isSelected: Boolean = false,
    onCurrencyCardClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha

    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val borderStroke = if (isSelected) {
        BorderStroke(sizes.borderSelected, MaterialTheme.colorScheme.primary)
    } else if (!VittifyTheme.current.isFrostedGlassEnabled) {
        VittifyTheme.platterBorder()
    } else {
        null
    }

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = sizes.swipeActionWidth, minHeight = sizes.avatarInnerLg)
            .vittifyFrostedGlass(
                shape = shapes.input,
                containerColor = containerColor,
                tier = VittifyGlassTier.Subtle,
                border = borderStroke
            )
            .clickable(onClick = onCurrencyCardClick)
            .padding(spacing.tight),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = currency.code.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = alpha.mutedText)
        )
        Text(
            text = currency.symbol,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            modifier = Modifier.padding(vertical = spacing.micro)
        )
        Text(
            text = currency.name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = contentColor.copy(alpha = alpha.mutedText),
            textAlign = TextAlign.Center,
            modifier = Modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                animationMode = MarqueeAnimationMode.Immediately,
                initialDelayMillis = 1000
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExchangeRatesBottomSheet(
    uiState: CurrencyViewModel.CurrencyUiState,
    onDismiss: () -> Unit,
    sheetState: SheetState,
    onSaveCustomRate: (fromCurrency: String, toCurrency: String, rate: Double) -> Unit = { _, _, _ -> },
    onResetCustomRate: (fromCurrency: String, toCurrency: String) -> Unit = { _, _ -> }
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val alpha = VittifyTheme.alpha

    var searchQuery by remember { mutableStateOf("") }
    var editTarget by remember { mutableStateOf<CurrencyConversion?>(null) }
    var editRateText by remember { mutableStateOf("") }
    val filteredConversions = uiState.conversions.filter {
        it.currencyCode.contains(searchQuery, ignoreCase = true) ||
            it.symbol.contains(searchQuery, ignoreCase = true)
    }
    val baseCurrencyCode = uiState.selectedCurrency?.code ?: ""

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.exchange_rates),
        subtitle = stringResource(R.string.rates_relative_to, baseCurrencyCode),
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard)
                .padding(bottom = spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            VittifySearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = stringResource(R.string.search_currencies)
            )

            when {
                uiState.isLoadingConversions -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.chartHeight),
                        contentAlignment = Alignment.Center
                    ) {
                        VittifyLoadingIndicator()
                    }
                }
                uiState.conversionError != null -> {
                    VittifyStateView(
                        title = stringResource(R.string.exchange_rates),
                        message = uiState.conversionError,
                        mode = VittifyStateMode.Error,
                        icon = Icons.Rounded.ErrorOutline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.standard)
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
                        contentPadding = PaddingValues(vertical = spacing.micro)
                    ) {
                        itemsIndexed(filteredConversions) { index, conversion ->
                            ExchangeRateItem(
                                conversion = conversion,
                                baseCurrency = uiState.selectedCurrency,
                                position = ListItemPosition.from(index, filteredConversions.size),
                                onClick = {
                                    editTarget = conversion
                                    editRateText = conversion.displayRate
                                }
                            )
                        }

                        if (uiState.lastUpdated > 0) {
                            item {
                                val formatter = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
                                val dateStr = remember(uiState.lastUpdated) {
                                    formatter.format(Date(uiState.lastUpdated * 1000))
                                }
                                Text(
                                    text = stringResource(R.string.last_updated, dateStr),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = spacing.compact)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editTarget?.let { conversion ->
        VittifyDialog(
            title = "${conversion.currencyCode} (${conversion.symbol})",
            message = stringResource(
                R.string.exchange_rate_format,
                baseCurrencyCode,
                conversion.displayRate,
                conversion.symbol
            ),
            tone = VittifyDialogTone.Info,
            icon = Icons.Rounded.CurrencyExchange,
            confirmLabel = stringResource(R.string.save),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                val rate = editRateText.toDoubleOrNull()
                if (rate != null && rate > 0) {
                    onSaveCustomRate(baseCurrencyCode, conversion.currencyCode, rate)
                }
                editTarget = null
            },
            onDismiss = { editTarget = null }
        ) {
            VittifyTextField(
                value = editRateText,
                onValueChange = { editRateText = it },
                label = stringResource(R.string.custom_rate),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                supportingText = if (conversion.isCustom) {
                    stringResource(R.string.custom_rate_set)
                } else {
                    null
                }
            )
            if (conversion.isCustom) {
                VittifyButton(
                    text = stringResource(R.string.reset),
                    onClick = {
                        onResetCustomRate(baseCurrencyCode, conversion.currencyCode)
                        editTarget = null
                    },
                    variant = VittifyButtonVariant.Text,
                    size = VittifyButtonSize.Compact,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun ExchangeRateItem(
    conversion: CurrencyConversion,
    baseCurrency: Currency?,
    position: ListItemPosition,
    onClick: () -> Unit = {}
) {
    val spacing = VittifyTheme.spacing
    val baseSymbol = baseCurrency?.symbol ?: ""

    VittifyListItem(
        position = position,
        onClick = onClick,
        headline = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Text(
                    text = "${conversion.currencyCode} (${conversion.symbol})",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                if (conversion.isCustom) {
                    VittifyChip(
                        label = stringResource(R.string.custom_label),
                        variant = VittifyChipVariant.StatusTag,
                        compact = true
                    )
                }
            }
        },
        supporting = {
            Text(
                text = "1 $baseSymbol = ${conversion.displayRate} ${conversion.symbol}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCustomCurrencyBottomSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, symbol: String, code: String, rate: Double) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val spacing = VittifyTheme.spacing

    var countryName by remember { mutableStateOf("") }
    var symbol by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.custom_currency),
        sheetState = sheetState,
        footerContent = {
            VittifyButton(
                text = stringResource(R.string.save_currency),
                onClick = {
                    val rateValue = rate.toDoubleOrNull()
                    if (countryName.isNotBlank() &&
                        symbol.isNotBlank() &&
                        code.isNotBlank() &&
                        rateValue != null &&
                        rateValue > 0
                    ) {
                        onSave(countryName, symbol, code, rateValue)
                    } else {
                        showError = true
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(
                    state = scrollState,
                    flingBehavior = rememberOverscrollFlingBehavior { scrollState }
                )
                .padding(horizontal = spacing.standard, vertical = spacing.tight),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            VittifyTextField(
                value = countryName,
                onValueChange = {
                    countryName = it
                    showError = false
                },
                label = stringResource(R.string.currency_country_name),
                placeholder = stringResource(R.string.currency_name_hint),
                isRequired = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(spacing.standard)) {
                VittifyTextField(
                    value = code,
                    onValueChange = {
                        if (it.length <= 4) code = it.uppercase()
                        showError = false
                    },
                    label = stringResource(R.string.currency_code),
                    placeholder = stringResource(R.string.currency_code_hint),
                    isRequired = true,
                    modifier = Modifier.weight(1f)
                )

                VittifyTextField(
                    value = symbol,
                    onValueChange = {
                        if (it.length <= 3) symbol = it
                        showError = false
                    },
                    label = stringResource(R.string.currency_symbol),
                    placeholder = stringResource(R.string.currency_symbols_hint),
                    isRequired = true,
                    modifier = Modifier.weight(1f)
                )
            }

            VittifyTextField(
                value = rate,
                onValueChange = {
                    rate = it
                    showError = false
                },
                label = stringResource(R.string.exchange_rate),
                placeholder = stringResource(R.string.exchange_rate_hint),
                supportingText = stringResource(R.string.base_currency_hint),
                isRequired = true,
                errorText = if (showError) stringResource(R.string.please_fill_all_fields) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )

            Spacer(modifier = Modifier.height(spacing.tight))
        }
    }
}
