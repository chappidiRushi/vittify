package com.reddy.vittify.presentation.common.core

import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.database.entity.TransactionType

/**
 * Semantic financial tone decoupled from raw light/dark Color constants.
 * Used across the token layer and [MoneyDisplay] so financial meaning never depends on color alone.
 */
@Immutable
enum class FinancialTone {
    INCOME,
    EXPENSE,
    TRANSFER,
    INVESTMENT,
    CREDIT,
    NEUTRAL;

    companion object {
        fun fromTransactionType(type: TransactionType): FinancialTone = when (type) {
            TransactionType.INCOME -> INCOME
            TransactionType.EXPENSE -> EXPENSE
            TransactionType.CREDIT -> CREDIT
            TransactionType.TRANSFER -> TRANSFER
            TransactionType.INVESTMENT -> INVESTMENT
            TransactionType.BALANCE_UPDATE -> TRANSFER
            TransactionType.INITIAL_BALANCE -> NEUTRAL
        }
    }
}
