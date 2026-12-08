package com.reddy.vittify.presentation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.data.generator.HistoryDuration
import com.reddy.vittify.data.generator.RandomDataConfig
import com.reddy.vittify.data.generator.RandomDataPreset
import com.reddy.vittify.data.generator.TransactionDensity
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyFrostedGlass
import com.reddy.vittify.utils.CurrencyFormatter

private val SUPPORTED_CURRENCIES = listOf("INR", "USD", "EUR", "GBP", "AED", "SGD", "JPY")
private val ACCOUNT_COUNT_OPTIONS = listOf(2, 3, 4, 5, 6, 8)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RandomDataConfigSheet(
    initialConfig: RandomDataConfig = RandomDataConfig(),
    onDismiss: () -> Unit,
    onGenerate: (RandomDataConfig) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha
    val motion = VittifyTheme.motion

    var config by remember { mutableStateOf(initialConfig) }
    var showCurrencyPicker by remember { mutableStateOf(false) }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = "Generate Random Data",
        subtitle = "Customize accounts, timeline, currencies & features",
        sheetState = sheetState,
        footerContent = {
            VittifyButton(
                text = "Generate ${config.historyDuration.label} of Random Data",
                onClick = { onGenerate(config) },
                leadingIcon = Icons.Rounded.AutoAwesome,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            VittifySectionHeader(
                title = "Predefined Presets",
                trailingContent = {
                    VittifyChip(
                        label = "Randomize All",
                        variant = VittifyChipVariant.Action,
                        leadingIcon = Icons.Rounded.Shuffle,
                        compact = true,
                        onClick = { config = RandomDataPreset.SURPRISE_ME.toConfig() }
                    )
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                RandomDataPreset.entries.forEach { preset ->
                    PresetSelectionCard(
                        preset = preset,
                        isSelected = config.preset == preset,
                        onClick = { config = preset.toConfig() }
                    )
                }
            }

            VittifyPlatter(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    VittifySectionHeader(title = "Date Range (Timeline History)")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        HistoryDuration.entries.forEach { duration ->
                            val selected = config.historyDuration == duration
                            VittifyChip(
                                label = duration.label,
                                selected = selected,
                                leadingIcon = if (selected) Icons.Rounded.Check else null,
                                onClick = { config = config.copy(historyDuration = duration) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.micro))
                    VittifySectionHeader(title = "Number of Bank & Wallet Accounts")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        ACCOUNT_COUNT_OPTIONS.forEach { count ->
                            val selected = config.accountCount == count
                            val bg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                animationSpec = motion.snappyColorSpec,
                                label = "accCountBg_$count"
                            )
                            val contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = sizes.buttonMediumHeight)
                                    .clip(shapes.input)
                                    .background(bg, shapes.input)
                                    .clickable { config = config.copy(accountCount = count) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor
                                )
                            }
                        }
                    }
                    Text(
                        text = "Includes Savings, Credit Cards, Current & Cash Wallets with distinct 4-digit suffixes.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            VittifyPlatter(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(
                        title = "Currencies & Foreign Exchange",
                        trailingContent = {
                            VittifyChip(
                                label = if (config.isMultiCurrency) "Multi-Currency ON" else "Single Currency",
                                selected = config.isMultiCurrency,
                                leadingIcon = Icons.Rounded.CurrencyExchange,
                                compact = true,
                                onClick = {
                                    val nextMulti = !config.isMultiCurrency
                                    val defaultSecondaries = if (nextMulti && config.secondaryCurrencies.isEmpty()) {
                                        setOf("USD", "EUR", "AED") - config.baseCurrency
                                    } else {
                                        config.secondaryCurrencies
                                    }
                                    config = config.copy(
                                        isMultiCurrency = nextMulti,
                                        secondaryCurrencies = defaultSecondaries
                                    )
                                }
                            )
                        }
                    )

                    Text(
                        text = "Primary Base Currency",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val allBaseCurrencies = remember(config.baseCurrency) {
                        if (config.baseCurrency !in SUPPORTED_CURRENCIES) {
                            SUPPORTED_CURRENCIES + config.baseCurrency
                        } else {
                            SUPPORTED_CURRENCIES
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        allBaseCurrencies.forEach { code ->
                            val selected = config.baseCurrency == code
                            VittifyChip(
                                label = "${CurrencyFormatter.getCurrencySymbol(code)} $code",
                                selected = selected,
                                onClick = {
                                    config = config.copy(
                                        baseCurrency = code,
                                        secondaryCurrencies = config.secondaryCurrencies - code
                                    )
                                }
                            )
                        }
                        VittifyChip(
                            label = "Other",
                            variant = VittifyChipVariant.Action,
                            leadingIcon = Icons.Rounded.Add,
                            onClick = { showCurrencyPicker = true }
                        )
                    }

                    AnimatedVisibility(visible = config.isMultiCurrency) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                            Text(
                                text = "Foreign Account Currencies (Select 1 or more)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                            ) {
                                SUPPORTED_CURRENCIES.filter { it != config.baseCurrency }.forEach { code ->
                                    val selected = code in config.secondaryCurrencies
                                    VittifyChip(
                                        label = "${CurrencyFormatter.getCurrencySymbol(code)} $code",
                                        selected = selected,
                                        leadingIcon = if (selected) Icons.Rounded.Check else null,
                                        onClick = {
                                            val updated = if (selected && config.secondaryCurrencies.size > 1) {
                                                config.secondaryCurrencies - code
                                            } else {
                                                config.secondaryCurrencies + code
                                            }
                                            config = config.copy(secondaryCurrencies = updated)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            VittifyPlatter(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    VittifySectionHeader(title = "Transaction Density")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        TransactionDensity.entries.forEach { density ->
                            val selected = config.density == density
                            VittifyChip(
                                label = "${density.label} (~${density.avgTxPerMonth}/mo)",
                                selected = selected,
                                onClick = { config = config.copy(density = density) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.micro))
                    VittifySectionHeader(title = "Included Vittify Features")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalArrangement = Arrangement.spacedBy(spacing.micro)
                    ) {
                        FeatureToggleChip(
                            label = "Transfers & CC Bills",
                            checked = config.includeTransfersAndCcPayments,
                            onToggle = { config = config.copy(includeTransfersAndCcPayments = it) }
                        )
                        FeatureToggleChip(
                            label = "Budgets & Limits",
                            checked = config.includeBudgets,
                            onToggle = { config = config.copy(includeBudgets = it) }
                        )
                        FeatureToggleChip(
                            label = "Subscriptions",
                            checked = config.includeSubscriptions,
                            onToggle = { config = config.copy(includeSubscriptions = it) }
                        )
                        FeatureToggleChip(
                            label = "SIP Investments",
                            checked = config.includeInvestments,
                            onToggle = { config = config.copy(includeInvestments = it) }
                        )
                        FeatureToggleChip(
                            label = "Debit & Credit Cards",
                            checked = config.includeCards,
                            onToggle = { config = config.copy(includeCards = it) }
                        )
                    }
                }
            }

            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.large,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = alpha.badgeContainer)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(sizes.iconLg)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Estimated Volume",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Est. ~${config.estimatedTransactionsCount} transactions across ${config.accountCount} accounts (${config.historyDuration.label}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.tight))
        }
    }

    if (showCurrencyPicker) {
        CurrencyBottomSheet(
            selectedCurrency = config.baseCurrency,
            onCurrencySelected = { code ->
                config = config.copy(
                    baseCurrency = code,
                    secondaryCurrencies = config.secondaryCurrencies - code
                )
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false }
        )
    }
}

@Composable
private fun PresetSelectionCard(
    preset: RandomDataPreset,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
        },
        animationSpec = motion.snappyColorSpec,
        label = "presetCardColor_${preset.name}"
    )

    val borderStroke = if (isSelected) {
        BorderStroke(sizes.borderFocused, MaterialTheme.colorScheme.primary)
    } else if (!VittifyTheme.current.isFrostedGlassEnabled) {
        VittifyTheme.platterBorder()
    } else {
        null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .vittifyFrostedGlass(
                shape = shapes.input,
                containerColor = containerColor,
                tier = VittifyGlassTier.Subtle,
                border = borderStroke
            )
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.standard, vertical = spacing.compact),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                preset.badge?.let { badge ->
                    VittifyChip(
                        label = badge,
                        variant = VittifyChipVariant.StatusTag,
                        compact = true
                    )
                }
            }
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(sizes.iconLg)
                    .clip(shapes.pill)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(sizes.iconXs)
                )
            }
        }
    }
}

@Composable
private fun FeatureToggleChip(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    VittifyChip(
        label = label,
        selected = checked,
        leadingIcon = if (checked) Icons.Rounded.Check else null,
        compact = true,
        onClick = { onToggle(!checked) }
    )
}
