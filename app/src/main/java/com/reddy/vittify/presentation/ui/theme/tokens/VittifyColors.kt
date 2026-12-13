package com.reddy.vittify.presentation.ui.theme.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.ui.theme.blue_dark
import com.reddy.vittify.presentation.ui.theme.blue_light
import com.reddy.vittify.presentation.ui.theme.credit_dark
import com.reddy.vittify.presentation.ui.theme.credit_light
import com.reddy.vittify.presentation.ui.theme.cyan_dark
import com.reddy.vittify.presentation.ui.theme.cyan_light
import com.reddy.vittify.presentation.ui.theme.expense_dark
import com.reddy.vittify.presentation.ui.theme.expense_light
import com.reddy.vittify.presentation.ui.theme.green_dark
import com.reddy.vittify.presentation.ui.theme.green_light
import com.reddy.vittify.presentation.ui.theme.grey_dark
import com.reddy.vittify.presentation.ui.theme.grey_light
import com.reddy.vittify.presentation.ui.theme.income_dark
import com.reddy.vittify.presentation.ui.theme.income_light
import com.reddy.vittify.presentation.ui.theme.investment_dark
import com.reddy.vittify.presentation.ui.theme.investment_light
import com.reddy.vittify.presentation.ui.theme.orange_dark
import com.reddy.vittify.presentation.ui.theme.orange_light
import com.reddy.vittify.presentation.ui.theme.pink_dark
import com.reddy.vittify.presentation.ui.theme.pink_light
import com.reddy.vittify.presentation.ui.theme.purple_dark
import com.reddy.vittify.presentation.ui.theme.purple_light
import com.reddy.vittify.presentation.ui.theme.red_dark
import com.reddy.vittify.presentation.ui.theme.red_light
import com.reddy.vittify.presentation.ui.theme.success_dark
import com.reddy.vittify.presentation.ui.theme.success_light
import com.reddy.vittify.presentation.ui.theme.transfer_dark
import com.reddy.vittify.presentation.ui.theme.transfer_light
import com.reddy.vittify.presentation.ui.theme.warning_dark
import com.reddy.vittify.presentation.ui.theme.warning_light
import com.reddy.vittify.presentation.ui.theme.yellow_dark
import com.reddy.vittify.presentation.ui.theme.yellow_light

/**
 * Named tonal color pair for decorative/category/settings icon badges.
 * Prevents components from importing raw light/dark Color constants or calling `isSystemInDarkTheme()`.
 */
@Immutable
enum class VittifyBadgeTone {
    BLUE,
    CYAN,
    GREEN,
    ORANGE,
    YELLOW,
    PURPLE,
    PINK,
    RED,
    NEUTRAL
}

@Immutable
data class VittifyTonalPair(
    val container: Color,
    val content: Color
)

/**
 * Single source of truth for semantic financial, status, and badge colors resolved for the active
 * in-app light/dark theme (never bypassed by `isSystemInDarkTheme()`).
 */
@Immutable
data class VittifySemanticColors(
    val isDark: Boolean,
    val income: Color,
    val onIncome: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expense: Color,
    val onExpense: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val transfer: Color,
    val onTransfer: Color,
    val transferContainer: Color,
    val onTransferContainer: Color,
    val investment: Color,
    val onInvestment: Color,
    val investmentContainer: Color,
    val onInvestmentContainer: Color,
    val credit: Color,
    val onCredit: Color,
    val creditContainer: Color,
    val onCreditContainer: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val onInfo: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val badgeBlue: VittifyTonalPair,
    val badgeCyan: VittifyTonalPair,
    val badgeGreen: VittifyTonalPair,
    val badgeOrange: VittifyTonalPair,
    val badgeYellow: VittifyTonalPair,
    val badgePurple: VittifyTonalPair,
    val badgePink: VittifyTonalPair,
    val badgeRed: VittifyTonalPair,
    val badgeNeutral: VittifyTonalPair
) {
    fun colorForTone(tone: FinancialTone, neutralFallback: Color): Color = when (tone) {
        FinancialTone.INCOME -> income
        FinancialTone.EXPENSE -> expense
        FinancialTone.TRANSFER -> transfer
        FinancialTone.INVESTMENT -> investment
        FinancialTone.CREDIT -> credit
        FinancialTone.NEUTRAL -> neutralFallback
    }

    fun containerForTone(tone: FinancialTone, neutralFallback: Color): Color = when (tone) {
        FinancialTone.INCOME -> incomeContainer
        FinancialTone.EXPENSE -> expenseContainer
        FinancialTone.TRANSFER -> transferContainer
        FinancialTone.INVESTMENT -> investmentContainer
        FinancialTone.CREDIT -> creditContainer
        FinancialTone.NEUTRAL -> neutralFallback
    }

    fun badgePair(tone: VittifyBadgeTone): VittifyTonalPair = when (tone) {
        VittifyBadgeTone.BLUE -> badgeBlue
        VittifyBadgeTone.CYAN -> badgeCyan
        VittifyBadgeTone.GREEN -> badgeGreen
        VittifyBadgeTone.ORANGE -> badgeOrange
        VittifyBadgeTone.YELLOW -> badgeYellow
        VittifyBadgeTone.PURPLE -> badgePurple
        VittifyBadgeTone.PINK -> badgePink
        VittifyBadgeTone.RED -> badgeRed
        VittifyBadgeTone.NEUTRAL -> badgeNeutral
    }
}

fun createVittifySemanticColors(isDark: Boolean): VittifySemanticColors {
    return if (isDark) {
        VittifySemanticColors(
            isDark = true,
            income = income_dark,
            onIncome = Color(0xFF0A2E0D),
            incomeContainer = income_dark.copy(alpha = 0.16f),
            onIncomeContainer = income_dark,
            expense = expense_dark,
            onExpense = Color(0xFF3B0808),
            expenseContainer = expense_dark.copy(alpha = 0.16f),
            onExpenseContainer = expense_dark,
            transfer = transfer_dark,
            onTransfer = Color(0xFF2D0A38),
            transferContainer = transfer_dark.copy(alpha = 0.16f),
            onTransferContainer = transfer_dark,
            investment = investment_dark,
            onInvestment = Color(0xFF002E28),
            investmentContainer = investment_dark.copy(alpha = 0.16f),
            onInvestmentContainer = investment_dark,
            credit = credit_dark,
            onCredit = Color(0xFF3A1D00),
            creditContainer = credit_dark.copy(alpha = 0.16f),
            onCreditContainer = credit_dark,
            success = success_dark,
            onSuccess = Color(0xFF0A2E0D),
            successContainer = success_dark.copy(alpha = 0.16f),
            onSuccessContainer = success_dark,
            warning = warning_dark,
            onWarning = Color(0xFF3A1D00),
            warningContainer = warning_dark.copy(alpha = 0.16f),
            onWarningContainer = warning_dark,
            info = Color(0xFF90CAF9),
            onInfo = Color(0xFF002B4D),
            infoContainer = Color(0xFF90CAF9).copy(alpha = 0.16f),
            onInfoContainer = Color(0xFF90CAF9),
            badgeBlue = VittifyTonalPair(blue_dark, blue_light),
            badgeCyan = VittifyTonalPair(cyan_dark, cyan_light),
            badgeGreen = VittifyTonalPair(green_dark, green_light),
            badgeOrange = VittifyTonalPair(orange_dark, orange_light),
            badgeYellow = VittifyTonalPair(yellow_dark, yellow_light),
            badgePurple = VittifyTonalPair(purple_dark, purple_light),
            badgePink = VittifyTonalPair(pink_dark, pink_light),
            badgeRed = VittifyTonalPair(red_dark, red_light),
            badgeNeutral = VittifyTonalPair(grey_dark, grey_light)
        )
    } else {
        VittifySemanticColors(
            isDark = false,
            income = income_light,
            onIncome = Color.White,
            incomeContainer = income_light.copy(alpha = 0.12f),
            onIncomeContainer = income_light,
            expense = expense_light,
            onExpense = Color.White,
            expenseContainer = expense_light.copy(alpha = 0.12f),
            onExpenseContainer = expense_light,
            transfer = transfer_light,
            onTransfer = Color.White,
            transferContainer = transfer_light.copy(alpha = 0.12f),
            onTransferContainer = transfer_light,
            investment = investment_light,
            onInvestment = Color.White,
            investmentContainer = investment_light.copy(alpha = 0.12f),
            onInvestmentContainer = investment_light,
            credit = credit_light,
            onCredit = Color.White,
            creditContainer = credit_light.copy(alpha = 0.12f),
            onCreditContainer = credit_light,
            success = success_light,
            onSuccess = Color.White,
            successContainer = success_light.copy(alpha = 0.12f),
            onSuccessContainer = success_light,
            warning = warning_light,
            onWarning = Color.White,
            warningContainer = warning_light.copy(alpha = 0.14f),
            onWarningContainer = warning_light,
            info = Color(0xFF1565C0),
            onInfo = Color.White,
            infoContainer = Color(0xFF1565C0).copy(alpha = 0.12f),
            onInfoContainer = Color(0xFF1565C0),
            badgeBlue = VittifyTonalPair(blue_light, blue_dark),
            badgeCyan = VittifyTonalPair(cyan_light, cyan_dark),
            badgeGreen = VittifyTonalPair(green_light, green_dark),
            badgeOrange = VittifyTonalPair(orange_light, orange_dark),
            badgeYellow = VittifyTonalPair(yellow_light, yellow_dark),
            badgePurple = VittifyTonalPair(purple_light, purple_dark),
            badgePink = VittifyTonalPair(pink_light, pink_dark),
            badgeRed = VittifyTonalPair(red_light, red_dark),
            badgeNeutral = VittifyTonalPair(grey_light, grey_dark)
        )
    }
}
