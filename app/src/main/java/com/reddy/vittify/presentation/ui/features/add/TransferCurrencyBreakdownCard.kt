package com.reddy.vittify.presentation.ui.features.add

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifySkeletonBox
import com.reddy.vittify.presentation.ui.components.feedback.rememberVittifyShimmerBrush
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.math.BigDecimal
import java.util.Locale

/**
 * Recreated transfer breakdown platter using [VittifyPlatter], [VittifyChip], [VittifyMoneyText],
 * [VittifyHorizontalDivider], and [VittifySkeletonBox] shimmer placeholders while exchange rates load.
 */
@Composable
fun TransferCurrencyBreakdownCard(
    fromAccountName: String,
    fromCurrency: String,
    fromAmount: BigDecimal,
    toAccountName: String,
    toCurrency: String,
    toAmount: BigDecimal,
    exchangeRate: BigDecimal?,
    isLoadingRate: Boolean,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val colors = VittifyTheme.colors
    val alpha = VittifyTheme.alpha

    val isDifferentCurrency = !fromCurrency.equals(toCurrency, ignoreCase = true)
    val sharedShimmerBrush = if (isDifferentCurrency && isLoadingRate) {
        rememberVittifyShimmerBrush()
    } else {
        null
    }

    val debitedMoney = remember(fromAmount, fromCurrency) {
        MoneyFormatter.format(
            amount = fromAmount,
            currencyCode = fromCurrency,
            tone = FinancialTone.EXPENSE,
            showDirection = true,
            explicitSign = "-"
        )
    }
    val creditedMoney = remember(toAmount, toCurrency) {
        MoneyFormatter.format(
            amount = toAmount,
            currencyCode = toCurrency,
            tone = FinancialTone.INCOME,
            showDirection = true,
            explicitSign = "+"
        )
    }

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.platter,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow),
        contentPadding = PaddingValues(spacing.standard)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transfer Breakdown",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isDifferentCurrency) {
                    VittifyChip(
                        label = "$fromCurrency → $toCurrency",
                        variant = VittifyChipVariant.StatusTag,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }
            }

            TransferLegWell(
                directionLabel = "Debited From",
                accountName = fromAccountName,
                currencyCode = fromCurrency,
                icon = Icons.AutoMirrored.Rounded.TrendingDown,
                accentColor = colors.expense,
                wellColor = colors.expense.copy(alpha = alpha.badgeContainer),
                isLoading = false,
                moneyDisplay = {
                    VittifyMoneyText(
                        money = debitedMoney,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        showDirection = true
                    )
                }
            )

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                VittifyHorizontalDivider(modifier = Modifier.fillMaxWidth())

                Surface(
                    shape = shapes.pill,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = VittifyTheme.platterBorder()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                        modifier = Modifier.padding(
                            horizontal = spacing.compact,
                            vertical = spacing.micro
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "Conversion direction",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(sizes.iconXs)
                        )
                        if (isDifferentCurrency) {
                            when {
                                isLoadingRate -> {
                                    VittifySkeletonBox(
                                        modifier = Modifier
                                            .width(sizes.skeletonWidthMd)
                                            .height(sizes.skeletonLineSm),
                                        brush = sharedShimmerBrush ?: rememberVittifyShimmerBrush()
                                    )
                                }
                                exchangeRate != null -> {
                                    Text(
                                        text = "1 $fromCurrency = ${String.format(Locale.US, "%.4f", exchangeRate)} $toCurrency",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            TransferLegWell(
                directionLabel = "Credited To",
                accountName = toAccountName,
                currencyCode = toCurrency,
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                accentColor = colors.income,
                wellColor = colors.income.copy(alpha = alpha.badgeContainer),
                isLoading = isDifferentCurrency && isLoadingRate,
                shimmerBrush = sharedShimmerBrush,
                moneyDisplay = {
                    VittifyMoneyText(
                        money = creditedMoney,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        showDirection = true
                    )
                }
            )
        }
    }
}

@Composable
private fun TransferLegWell(
    directionLabel: String,
    accountName: String,
    currencyCode: String,
    icon: ImageVector,
    accentColor: Color,
    wellColor: Color,
    isLoading: Boolean,
    shimmerBrush: androidx.compose.ui.graphics.Brush? = null,
    moneyDisplay: @Composable () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val alpha = VittifyTheme.alpha

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.input)
            .background(wellColor)
            .padding(horizontal = spacing.standard, vertical = spacing.compact),
        horizontalArrangement = Arrangement.spacedBy(spacing.compact),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(sizes.iconMd)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.hairline)
        ) {
            Text(
                text = directionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText)
            )
            Text(
                text = accountName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(spacing.hairline)
        ) {
            if (isLoading) {
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthSm)
                        .height(sizes.skeletonLineMd),
                    brush = shimmerBrush ?: rememberVittifyShimmerBrush()
                )
            } else {
                moneyDisplay()
            }
            Text(
                text = currencyCode,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor.copy(alpha = alpha.mutedText)
            )
        }
    }
}
