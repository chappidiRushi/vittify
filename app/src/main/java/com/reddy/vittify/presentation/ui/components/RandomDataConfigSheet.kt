package com.reddy.vittify.presentation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.generator.HistoryDuration
import com.reddy.vittify.data.generator.RandomDataConfig
import com.reddy.vittify.data.generator.RandomDataPreset
import com.reddy.vittify.data.generator.TransactionDensity
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyRollingNumber
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyClickable
import com.reddy.vittify.utils.CurrencyFormatter
import kotlinx.collections.immutable.toImmutableList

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
    val motion = VittifyTheme.motion

    var config by remember { mutableStateOf(initialConfig) }
    var isCustomModified by remember { mutableStateOf(false) }
    var isCustomizeExpanded by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }

    val durationFull = durationFullLabel(config.historyDuration)

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.sample_data_title),
        subtitle = stringResource(R.string.sample_data_sheet_subtitle),
        sheetState = sheetState,
        footerContent = {
            VittifyButton(
                text = stringResource(R.string.sample_generate_cta_format, durationFull),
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
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            // 2x2 Tonal Preset Grid
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    PresetTile(
                        preset = RandomDataPreset.REALISTIC_2_YEARS,
                        isSelected = !isCustomModified && config.preset == RandomDataPreset.REALISTIC_2_YEARS,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            config = RandomDataPreset.REALISTIC_2_YEARS.toConfig()
                            isCustomModified = false
                        }
                    )
                    PresetTile(
                        preset = RandomDataPreset.MINIMAL_STARTER,
                        isSelected = !isCustomModified && config.preset == RandomDataPreset.MINIMAL_STARTER,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            config = RandomDataPreset.MINIMAL_STARTER.toConfig()
                            isCustomModified = false
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    PresetTile(
                        preset = RandomDataPreset.GLOBAL_MULTI_CURRENCY,
                        isSelected = !isCustomModified && config.preset == RandomDataPreset.GLOBAL_MULTI_CURRENCY,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            config = RandomDataPreset.GLOBAL_MULTI_CURRENCY.toConfig()
                            isCustomModified = false
                        }
                    )
                    PresetTile(
                        preset = RandomDataPreset.SURPRISE_ME,
                        isSelected = !isCustomModified && config.preset == RandomDataPreset.SURPRISE_ME,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            config = RandomDataPreset.SURPRISE_ME.toConfig()
                            isCustomModified = false
                        }
                    )
                }
            }

            // Live Odometer Summary Strip
            LiveSampleStatsStrip(config = config, durationFull = durationFull)

            // Collapsible Customize Platter
            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.large,
                containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow),
                contentPadding = PaddingValues(spacing.none)
            ) {
                val fxLabel = if (config.isMultiCurrency && config.secondaryCurrencies.isNotEmpty()) {
                    "${config.baseCurrency} ${stringResource(R.string.sample_fx_extra_format, config.secondaryCurrencies.size)}"
                } else {
                    config.baseCurrency
                }
                val summaryLine = listOf(
                    durationFull,
                    stringResource(R.string.sample_summary_accts_format, config.accountCount),
                    fxLabel,
                    densityLabel(config.density)
                ).joinToString(" · ")

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.large)
                        .vittifyClickable(
                            pressedScale = motion.cardPressScale,
                            role = Role.Button,
                            onClick = { isCustomizeExpanded = !isCustomizeExpanded }
                        )
                        .padding(horizontal = spacing.standard, vertical = spacing.compact),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.avatarSm)
                            .clip(shapes.input)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(sizes.iconSm)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            Text(
                                text = stringResource(R.string.sample_customize_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isCustomModified) {
                                VittifyChip(
                                    label = stringResource(R.string.sample_customize_modified),
                                    variant = VittifyChipVariant.StatusTag,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    compact = true
                                )
                            }
                        }
                        Text(
                            text = summaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    VittifyChip(
                        label = if (isCustomizeExpanded) {
                            stringResource(R.string.sample_customize_done)
                        } else {
                            stringResource(R.string.sample_customize_edit)
                        },
                        variant = VittifyChipVariant.Action,
                        compact = true
                    )
                }

                AnimatedVisibility(
                    visible = isCustomizeExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = spacing.standard,
                                end = spacing.standard,
                                bottom = spacing.standard
                            ),
                        verticalArrangement = Arrangement.spacedBy(spacing.standard)
                    ) {
                        HorizontalDivider(color = VittifyTheme.dividerColor())

                        // Timeline
                        CustomizeFieldGroup(label = stringResource(R.string.sample_field_timeline)) {
                            val durationOptions = HistoryDuration.entries.map { dur ->
                                VittifySwitcherOption(value = dur, label = durationShortLabel(dur))
                            }.toImmutableList()
                            VittifySegmentedSwitcher(
                                options = durationOptions,
                                selected = config.historyDuration,
                                onSelect = { dur ->
                                    config = config.copy(historyDuration = dur)
                                    isCustomModified = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                style = VittifySwitcherStyle.Compact
                            )
                        }

                        // Accounts
                        CustomizeFieldGroup(
                            label = stringResource(R.string.sample_field_accounts_format, config.accountCount)
                        ) {
                            val accountOptions = ACCOUNT_COUNT_OPTIONS.map { count ->
                                VittifySwitcherOption(value = count, label = count.toString())
                            }.toImmutableList()
                            VittifySegmentedSwitcher(
                                options = accountOptions,
                                selected = config.accountCount,
                                onSelect = { count ->
                                    config = config.copy(accountCount = count)
                                    isCustomModified = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                style = VittifySwitcherStyle.Compact
                            )
                        }

                        // Currencies
                        CustomizeFieldGroup(
                            label = stringResource(R.string.sample_field_currencies),
                            trailing = {
                                VittifyChip(
                                    label = if (config.isMultiCurrency) {
                                        stringResource(R.string.sample_multi_currency_on)
                                    } else {
                                        stringResource(R.string.sample_single_currency)
                                    },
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
                                        isCustomModified = true
                                    }
                                )
                            }
                        ) {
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
                                    VittifyChip(
                                        label = "${CurrencyFormatter.getCurrencySymbol(code)} $code",
                                        selected = config.baseCurrency == code,
                                        compact = true,
                                        onClick = {
                                            config = config.copy(
                                                baseCurrency = code,
                                                secondaryCurrencies = config.secondaryCurrencies - code
                                            )
                                            isCustomModified = true
                                        }
                                    )
                                }
                                VittifyChip(
                                    label = stringResource(R.string.sample_other_currency),
                                    variant = VittifyChipVariant.Action,
                                    leadingIcon = Icons.Rounded.Add,
                                    compact = true,
                                    onClick = { showCurrencyPicker = true }
                                )
                            }

                            AnimatedVisibility(visible = config.isMultiCurrency) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = spacing.micro)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                ) {
                                    SUPPORTED_CURRENCIES.filter { it != config.baseCurrency }.forEach { code ->
                                        val selected = code in config.secondaryCurrencies
                                        VittifyChip(
                                            label = "${CurrencyFormatter.getCurrencySymbol(code)} $code",
                                            selected = selected,
                                            leadingIcon = if (selected) Icons.Rounded.Check else null,
                                            compact = true,
                                            onClick = {
                                                val updated = if (selected && config.secondaryCurrencies.size > 1) {
                                                    config.secondaryCurrencies - code
                                                } else {
                                                    config.secondaryCurrencies + code
                                                }
                                                config = config.copy(secondaryCurrencies = updated)
                                                isCustomModified = true
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Activity Density
                        CustomizeFieldGroup(
                            label = stringResource(R.string.sample_field_density),
                            trailing = {
                                Text(
                                    text = stringResource(
                                        R.string.sample_density_rate_format,
                                        config.density.avgTxPerMonth
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        ) {
                            val densityOptions = TransactionDensity.entries.map { d ->
                                VittifySwitcherOption(value = d, label = densityLabel(d))
                            }.toImmutableList()
                            VittifySegmentedSwitcher(
                                options = densityOptions,
                                selected = config.density,
                                onSelect = { density ->
                                    config = config.copy(density = density)
                                    isCustomModified = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                style = VittifySwitcherStyle.Compact
                            )
                        }

                        // Modules Included
                        CustomizeFieldGroup(label = stringResource(R.string.sample_field_modules)) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                verticalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                FeatureToggleChip(
                                    label = stringResource(R.string.sample_module_transfers),
                                    checked = config.includeTransfersAndCcPayments,
                                    onToggle = {
                                        config = config.copy(includeTransfersAndCcPayments = it)
                                        isCustomModified = true
                                    }
                                )
                                FeatureToggleChip(
                                    label = stringResource(R.string.sample_module_budgets),
                                    checked = config.includeBudgets,
                                    onToggle = {
                                        config = config.copy(includeBudgets = it)
                                        isCustomModified = true
                                    }
                                )
                                FeatureToggleChip(
                                    label = stringResource(R.string.sample_module_subscriptions),
                                    checked = config.includeSubscriptions,
                                    onToggle = {
                                        config = config.copy(includeSubscriptions = it)
                                        isCustomModified = true
                                    }
                                )
                                FeatureToggleChip(
                                    label = stringResource(R.string.sample_module_investments),
                                    checked = config.includeInvestments,
                                    onToggle = {
                                        config = config.copy(includeInvestments = it)
                                        isCustomModified = true
                                    }
                                )
                                FeatureToggleChip(
                                    label = stringResource(R.string.sample_module_cards),
                                    checked = config.includeCards,
                                    onToggle = {
                                        config = config.copy(includeCards = it)
                                        isCustomModified = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.micro))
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
                isCustomModified = true
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false }
        )
    }
}

@Composable
private fun PresetTile(
    preset: RandomDataPreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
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
        label = "presetTileBg_${preset.name}"
    )

    val titleColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val metaColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = VittifyTheme.alpha.subtleText)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val (icon, badgeRes) = when (preset) {
        RandomDataPreset.REALISTIC_2_YEARS -> Icons.Rounded.AutoAwesome to R.string.preset_realistic_badge
        RandomDataPreset.MINIMAL_STARTER -> Icons.Rounded.RocketLaunch to null
        RandomDataPreset.GLOBAL_MULTI_CURRENCY -> Icons.Rounded.CurrencyExchange to R.string.preset_global_badge
        RandomDataPreset.SURPRISE_ME -> Icons.Rounded.Shuffle to null
    }

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.large,
        containerColor = containerColor,
        contentPadding = PaddingValues(spacing.compact),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.iconXl)
                    .clip(shapes.badge)
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(sizes.iconXs)
                )
            }

            if (badgeRes != null) {
                VittifyChip(
                    label = stringResource(badgeRes),
                    variant = VittifyChipVariant.StatusTag,
                    accentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        VittifyTheme.colors.investment
                    },
                    compact = true
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.tight))

        Text(
            text = presetTitle(preset),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = presetMeta(preset),
            style = MaterialTheme.typography.bodySmall,
            color = metaColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LiveSampleStatsStrip(
    config: RandomDataConfig,
    durationFull: String
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val currencySub = if (config.isMultiCurrency && config.secondaryCurrencies.isNotEmpty()) {
        "${config.baseCurrency} ${stringResource(R.string.sample_fx_extra_format, config.secondaryCurrencies.size)}"
    } else {
        "${CurrencyFormatter.getCurrencySymbol(config.baseCurrency)} ${config.baseCurrency}"
    }

    VittifyPlatter(
        modifier = Modifier.fillMaxWidth(),
        shape = shapes.large,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        contentPadding = PaddingValues(horizontal = spacing.compact, vertical = spacing.compact)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.hairline)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "~",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    VittifyRollingNumber(
                        value = config.estimatedTransactionsCount,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = stringResource(R.string.sample_stat_transactions),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            VerticalDivider(
                modifier = Modifier.height(VittifyTheme.sizes.iconXl),
                color = VittifyTheme.dividerColor()
            )

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.hairline)
            ) {
                VittifyRollingNumber(
                    value = config.accountCount,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.sample_stat_accounts),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            VerticalDivider(
                modifier = Modifier.height(VittifyTheme.sizes.iconXl),
                color = VittifyTheme.dividerColor()
            )

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.hairline)
            ) {
                Text(
                    text = durationFull,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currencySub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CustomizeFieldGroup(
    label: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val spacing = VittifyTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            trailing?.invoke()
        }
        content()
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

@Composable
private fun presetTitle(preset: RandomDataPreset): String = when (preset) {
    RandomDataPreset.REALISTIC_2_YEARS -> stringResource(R.string.preset_realistic_title)
    RandomDataPreset.MINIMAL_STARTER -> stringResource(R.string.preset_minimal_title)
    RandomDataPreset.GLOBAL_MULTI_CURRENCY -> stringResource(R.string.preset_global_title)
    RandomDataPreset.SURPRISE_ME -> stringResource(R.string.preset_surprise_title)
}

@Composable
private fun presetMeta(preset: RandomDataPreset): String = when (preset) {
    RandomDataPreset.REALISTIC_2_YEARS -> stringResource(R.string.preset_realistic_meta)
    RandomDataPreset.MINIMAL_STARTER -> stringResource(R.string.preset_minimal_meta)
    RandomDataPreset.GLOBAL_MULTI_CURRENCY -> stringResource(R.string.preset_global_meta)
    RandomDataPreset.SURPRISE_ME -> stringResource(R.string.preset_surprise_meta)
}

@Composable
private fun durationShortLabel(duration: HistoryDuration): String = when (duration) {
    HistoryDuration.MONTHS_3 -> stringResource(R.string.sample_duration_3m_short)
    HistoryDuration.MONTHS_6 -> stringResource(R.string.sample_duration_6m_short)
    HistoryDuration.YEAR_1 -> stringResource(R.string.sample_duration_1y_short)
    HistoryDuration.YEARS_2 -> stringResource(R.string.sample_duration_2y_short)
    HistoryDuration.YEARS_3 -> stringResource(R.string.sample_duration_3y_short)
}

@Composable
private fun durationFullLabel(duration: HistoryDuration): String = when (duration) {
    HistoryDuration.MONTHS_3 -> stringResource(R.string.sample_duration_3m_full)
    HistoryDuration.MONTHS_6 -> stringResource(R.string.sample_duration_6m_full)
    HistoryDuration.YEAR_1 -> stringResource(R.string.sample_duration_1y_full)
    HistoryDuration.YEARS_2 -> stringResource(R.string.sample_duration_2y_full)
    HistoryDuration.YEARS_3 -> stringResource(R.string.sample_duration_3y_full)
}

@Composable
private fun densityLabel(density: TransactionDensity): String = when (density) {
    TransactionDensity.LIGHT -> stringResource(R.string.sample_density_light)
    TransactionDensity.REALISTIC -> stringResource(R.string.sample_density_realistic)
    TransactionDensity.HEAVY -> stringResource(R.string.sample_density_heavy)
}
