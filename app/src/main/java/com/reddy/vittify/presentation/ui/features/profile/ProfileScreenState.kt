package com.reddy.vittify.presentation.ui.features.profile

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import java.math.BigDecimal

@Immutable
data class ProfileScreenState(
    val userName: String = "User",
    val profileImageUri: Uri? = null,
    val profileBackgroundColor: Color = Color.Transparent,
    val totalTransactions: Int = 0,
    val netWorth: BigDecimal = BigDecimal.ZERO,
    val totalIncome: BigDecimal = BigDecimal.ZERO,
    val totalExpense: BigDecimal = BigDecimal.ZERO,
    val netWorthMoney: MoneyDisplay = MoneyFormatter.format(BigDecimal.ZERO, "INR", FinancialTone.NEUTRAL),
    val totalIncomeMoney: MoneyDisplay = MoneyFormatter.format(BigDecimal.ZERO, "INR", FinancialTone.INCOME),
    val totalExpenseMoney: MoneyDisplay = MoneyFormatter.format(BigDecimal.ZERO, "INR", FinancialTone.EXPENSE),
    val activeSubscriptions: Int = 0,
    val baseCurrency: String = "INR",
    val isLoading: Boolean = true,
    val isEditSheetOpen: Boolean = false,
    val editState: EditProfileState = EditProfileState()
)

@Immutable
data class EditProfileState(
    val editedUserName: String = "",
    val editedProfileImageUri: Uri? = null,
    val editedProfileBackgroundColor: Color = Color.Transparent,
    val hasChanges: Boolean = false
)
