package com.reddy.vittify.presentation.ui.features.transactions

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.reddy.vittify.presentation.common.TransactionTypeFilter
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.theme.tokens.VittifySemanticColors
import com.reddy.vittify.utils.IconResolutionUtils
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal

internal fun buildTransactionTotalsStats(
    totals: FilteredTotals,
    baseCurrency: String,
    incomeLabel: String,
    expensesLabel: String,
    netLabel: String
): ImmutableList<VittifyStatItem> {
    val netTone = when {
        totals.netBalance > BigDecimal.ZERO -> FinancialTone.INCOME
        totals.netBalance < BigDecimal.ZERO -> FinancialTone.EXPENSE
        else -> FinancialTone.NEUTRAL
    }
    return persistentListOf(
        VittifyStatItem(
            label = incomeLabel,
            money = MoneyFormatter.format(
                amount = totals.income,
                currencyCode = baseCurrency,
                tone = FinancialTone.INCOME,
                showDirection = true
            )
        ),
        VittifyStatItem(
            label = expensesLabel,
            money = MoneyFormatter.format(
                amount = totals.expenses,
                currencyCode = baseCurrency,
                tone = FinancialTone.EXPENSE,
                showDirection = true
            )
        ),
        VittifyStatItem(
            label = netLabel,
            money = MoneyFormatter.format(
                amount = totals.netBalance,
                currencyCode = baseCurrency,
                tone = netTone,
                showDirection = false
            )
        )
    )
}

internal fun resolveCategoryOrSubcategoryIconSpec(
    context: Context,
    iconName: String?,
    iconResId: Int,
    fallbackVector: ImageVector
): VittifyIconSpec {
    val resolvedResId = when {
        !iconName.isNullOrBlank() -> {
            val res = IconResolutionUtils.nameToResId(context, iconName)
            if (res != 0) res else IconResolutionUtils.getSafeResId(context, iconResId, 0)
        }
        iconResId != 0 -> IconResolutionUtils.getSafeResId(context, iconResId, 0)
        else -> 0
    }
    return if (resolvedResId != 0) {
        VittifyIconSpec.Drawable(resId = resolvedResId, preserveOriginalTint = true)
    } else {
        VittifyIconSpec.Vector(imageVector = fallbackVector)
    }
}

internal fun TransactionTypeFilter.filterIcon(): ImageVector = when (this) {
    TransactionTypeFilter.ALL -> Icons.Rounded.AllInclusive
    TransactionTypeFilter.INCOME -> Icons.AutoMirrored.Rounded.TrendingUp
    TransactionTypeFilter.EXPENSE -> Icons.AutoMirrored.Rounded.TrendingDown
    TransactionTypeFilter.CREDIT -> Icons.Rounded.CreditCard
    TransactionTypeFilter.TRANSFER -> Icons.Rounded.SwapHoriz
    TransactionTypeFilter.INVESTMENT -> Icons.AutoMirrored.Rounded.ShowChart
}

internal fun TransactionTypeFilter.accentColor(colors: VittifySemanticColors): Color? = when (this) {
    TransactionTypeFilter.ALL -> null
    TransactionTypeFilter.INCOME -> colors.income
    TransactionTypeFilter.EXPENSE -> colors.expense
    TransactionTypeFilter.CREDIT -> colors.credit
    TransactionTypeFilter.TRANSFER -> colors.transfer
    TransactionTypeFilter.INVESTMENT -> colors.investment
}

internal fun SortOption.optionIcon(): ImageVector = when (this) {
    SortOption.DATE_NEWEST, SortOption.DATE_OLDEST -> Icons.Rounded.Schedule
    SortOption.AMOUNT_HIGHEST -> Icons.Rounded.ArrowDownward
    SortOption.AMOUNT_LOWEST -> Icons.Rounded.ArrowUpward
    SortOption.MERCHANT_AZ, SortOption.MERCHANT_ZA -> Icons.Rounded.SortByAlpha
}
