package com.reddy.vittify.presentation.common.mappers

import android.content.Context
import androidx.core.graphics.toColorInt
import androidx.compose.ui.graphics.Color
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.repository.BudgetWithSpending
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.financial.AccountCardUiModel
import com.reddy.vittify.presentation.ui.components.financial.BudgetCardUiModel
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import java.math.BigDecimal

/**
 * Shared mappers converting database entities into generic card UI models used across
 * Home, Accounts, and Budgets.
 */
fun mapAccountToCardModel(
    context: Context,
    account: AccountBalanceEntity,
    isPrimary: Boolean = false,
    isHidden: Boolean = false
): AccountCardUiModel {
    val iconSpec = resolveAccountIconSpec(
        context = context,
        bankName = account.bankName,
        accountName = account.accountName,
        iconResId = account.iconResId,
        iconName = account.iconName,
        isCreditCard = account.isCreditCard
    )

    val badgeTone = when {
        account.isCreditCard -> VittifyBadgeTone.ORANGE
        account.isWallet -> VittifyBadgeTone.PURPLE
        else -> VittifyBadgeTone.BLUE
    }
    val utilization = if (account.isCreditCard && account.creditLimit != null && account.creditLimit > BigDecimal.ZERO) {
        (account.balance.toFloat() / account.creditLimit.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }
    val availableCredit = if (account.isCreditCard && account.creditLimit != null) {
        MoneyFormatter.format(account.creditLimit - account.balance, account.currency)
    } else {
        null
    }
    val tone = if (account.isCreditCard) FinancialTone.CREDIT else FinancialTone.NEUTRAL
    val parsedColor = account.color.takeIf { it.isNotBlank() }?.let { hex ->
        runCatching { Color(hex.toColorInt()) }.getOrNull()
    }

    return AccountCardUiModel(
        id = account.id,
        bankName = account.accountName?.takeIf { it.isNotBlank() } ?: account.bankName,
        accountMask = when {
            account.isWallet -> "wallet"
            account.accountLast4.isNotBlank() -> "**** **** **** ${account.accountLast4}"
            else -> ""
        },
        accountTypeLabel = when {
            account.isCreditCard -> "Outstanding"
            account.isWallet -> "Balance"
            else -> "Balance"
        },
        balance = MoneyFormatter.format(account.balance, account.currency, tone = tone),
        iconSpec = iconSpec,
        badgeTone = badgeTone,
        creditLimit = account.creditLimit?.let { MoneyFormatter.format(it, account.currency) },
        availableCredit = availableCredit,
        utilizationProgress = utilization,
        isPrimary = isPrimary,
        isHidden = isHidden,
        isCreditCard = account.isCreditCard,
        isWallet = account.isWallet,
        accentColor = parsedColor
    )
}

fun mapBudgetToCardModel(budgetWithSpending: BudgetWithSpending): BudgetCardUiModel {
    val budget = budgetWithSpending.budget
    val isSavings = budget.budgetType == BudgetType.SAVINGS
    val scopeLabels = buildList {
        budgetWithSpending.scopeCategories.forEach { add(it.categoryName) }
        budgetWithSpending.scopeEventTags.forEach { add(it.name) }
        budgetWithSpending.scopePeople.forEach { add(it.name) }
    }
    val suffix = when {
        budgetWithSpending.hasEmptyScopeWarning -> " • Filters removed"
        scopeLabels.isNotEmpty() -> " • ${scopeLabels.take(2).joinToString(", ")}${if (scopeLabels.size > 2) " +${scopeLabels.size - 2}" else ""}"
        else -> ""
    }
    val periodLabel = "${budgetWithSpending.daysRemaining}d left$suffix"
    val tone = when {
        isSavings && budgetWithSpending.isOverBudget -> FinancialTone.INCOME
        isSavings -> FinancialTone.NEUTRAL
        budgetWithSpending.isOverBudget -> FinancialTone.EXPENSE
        else -> FinancialTone.NEUTRAL
    }
    val remainingTone = if (isSavings) FinancialTone.INCOME else tone
    val accent = budget.color.takeIf { it.isNotBlank() }?.let { hex ->
        runCatching { Color(hex.toColorInt()) }.getOrNull()
    }
    return BudgetCardUiModel(
        id = budget.id,
        name = budget.name,
        periodLabel = periodLabel,
        spent = MoneyFormatter.format(budgetWithSpending.currentSpending, budget.currency, tone = tone),
        limit = MoneyFormatter.format(budget.amount, budget.currency),
        remaining = MoneyFormatter.format(budgetWithSpending.remaining.abs(), budget.currency, tone = remainingTone),
        progress = budgetWithSpending.percentUsed,
        isExceeded = budgetWithSpending.isOverBudget,
        accentColor = accent,
        isSavings = isSavings
    )
}
