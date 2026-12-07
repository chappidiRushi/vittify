package com.reddy.vittify.presentation.ui.features.home

import android.content.Context
import androidx.annotation.StringRes
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.repository.BudgetWithSpending
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.common.mappers.mapAccountToCardModel as sharedMapAccountToCardModel
import com.reddy.vittify.presentation.common.mappers.mapBudgetToCardModel as sharedMapBudgetToCardModel
import com.reddy.vittify.presentation.ui.components.financial.AccountCardUiModel
import com.reddy.vittify.presentation.ui.components.financial.BudgetCardUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeStackItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalTime

@StringRes
internal fun resolveGreetingRes(hour: Int = LocalTime.now().hour): Int = when (hour) {
    in 5..11 -> R.string.greeting_morning
    in 12..16 -> R.string.greeting_afternoon
    in 17..21 -> R.string.greeting_evening
    else -> R.string.greeting_night
}

internal fun mapAccountToCardModel(
    context: Context,
    account: AccountBalanceEntity
): AccountCardUiModel = sharedMapAccountToCardModel(context = context, account = account)

internal fun mapBudgetToCardModel(budgetWithSpending: BudgetWithSpending): BudgetCardUiModel =
    sharedMapBudgetToCardModel(budgetWithSpending)

internal fun mapSubscriptionsToBadgeStack(
    context: Context,
    subscriptions: ImmutableList<SubscriptionEntity>,
    categoriesMap: ImmutableMap<String, CategoryEntity>,
    subcategoriesMap: ImmutableMap<String, SubcategoryEntity>
): ImmutableList<VittifyBadgeStackItem> = subscriptions.map { sub ->
    val cat = categoriesMap[sub.category]
    val subCat = if (cat != null && sub.subcategory != null) subcategoriesMap[sub.subcategory] else null
    val iconSpec = IconProvider.getIconForTransaction(
        context = context,
        merchantName = sub.merchantName,
        categoryEntity = cat,
        subcategoryEntity = subCat,
        category = sub.category,
        subcategory = sub.subcategory
    ).toVittifyIconSpec()
    VittifyBadgeStackItem(iconSpec = iconSpec, tone = VittifyBadgeTone.ORANGE)
}.toImmutableList()

internal fun buildFinancialOverviewStats(
    uiState: HomeUiState,
    netWorthLabel: String,
    incomeLabel: String,
    expensesLabel: String
): ImmutableList<VittifyStatItem> = persistentListOf(
    VittifyStatItem(
        label = netWorthLabel,
        money = MoneyFormatter.format(uiState.totalBalance, uiState.selectedCurrency, tone = FinancialTone.NEUTRAL)
    ),
    VittifyStatItem(
        label = incomeLabel,
        money = MoneyFormatter.format(uiState.currentMonthIncome, uiState.selectedCurrency, tone = FinancialTone.INCOME, showDirection = true)
    ),
    VittifyStatItem(
        label = expensesLabel,
        money = MoneyFormatter.format(uiState.currentMonthExpenses, uiState.selectedCurrency, tone = FinancialTone.EXPENSE, showDirection = true)
    )
)

internal fun buildSummaryBreakdownStats(
    uiState: HomeUiState,
    thisMonthLabel: String,
    lastMonthLabel: String,
    thisYearLabel: String
): ImmutableList<VittifyStatItem> = persistentListOf(
    VittifyStatItem(
        label = thisMonthLabel,
        money = MoneyFormatter.format(uiState.currentMonthTotal, uiState.selectedCurrency, tone = FinancialTone.NEUTRAL)
    ),
    VittifyStatItem(
        label = lastMonthLabel,
        money = MoneyFormatter.format(uiState.lastMonthTotal, uiState.selectedCurrency, tone = FinancialTone.NEUTRAL)
    ),
    VittifyStatItem(
        label = thisYearLabel,
        money = MoneyFormatter.format(uiState.currentYearTotal, uiState.selectedCurrency, tone = FinancialTone.NEUTRAL)
    )
)
