package com.reddy.vittify.webcompanion.contract

import kotlinx.serialization.Serializable

@Serializable
class EmptyRequest

@Serializable
data class MutationResultDto(
    val success: Boolean = true,
    val id: String? = null,
    val affectedCount: Int = 0,
    val message: String? = null,
)

@Serializable
data class CompanionDailySpendDto(
    val dateIso: String,
    val label: String,
    val amount: String,
)

@Serializable
data class CompanionCategorySpendDto(
    val category: String,
    val amount: String,
    val percentage: Int,
    val count: Int,
)

/**
 * High-level overview returned after a client authenticates so the web shell
 * renders real device totals, 7-day spend pulse, and monthly breakdown.
 */
@Serializable
data class CompanionOverviewDto(
    val deviceName: String,
    val accountCount: Int,
    val cardCount: Int,
    val transactionCount: Int,
    val primaryCurrency: String,
    val totalLiquidity: String = "0.00",
    val monthIncome: String = "0.00",
    val monthExpense: String = "0.00",
    val monthSavingsRatePct: Int = 0,
    val activeSubscriptionCount: Int = 0,
    val monthlySubscriptionTotal: String = "0.00",
    val dailySpendLast7: List<CompanionDailySpendDto> = emptyList(),
    val topCategoriesThisMonth: List<CompanionCategorySpendDto> = emptyList(),
)

/**
 * Shared DTO for bank accounts, credit-card accounts, and wallets.
 * Monetary values are serialized as decimal strings to avoid JS float rounding.
 */
@Serializable
data class CompanionAccountDto(
    val id: String,
    val bankName: String,
    val accountLast4: String,
    val accountName: String? = null,
    val balance: String,
    val currency: String,
    val isCreditCard: Boolean = false,
    val isWallet: Boolean = false,
    val creditLimit: String? = null,
    val iconName: String? = null,
    val updatedAtIso: String,
)

@Serializable
data class UpsertAccountRequest(
    val id: String? = null,
    val bankName: String,
    val accountLast4: String,
    val accountName: String? = null,
    val balance: String,
    val currency: String = "INR",
    val isCreditCard: Boolean = false,
    val isWallet: Boolean = false,
    val creditLimit: String? = null,
)

@Serializable
data class DeleteAccountRequest(
    val id: String,
)

/**
 * Shared DTO for debit and credit cards.
 */
@Serializable
data class CompanionCardDto(
    val id: Long,
    val bankName: String,
    val cardLast4: String,
    val cardType: String,
    val accountLast4: String? = null,
    val nickname: String? = null,
    val currency: String,
    val isActive: Boolean = true,
    val lastBalance: String? = null,
    val updatedAtIso: String,
)

@Serializable
data class UpsertCardRequest(
    val id: Long? = null,
    val bankName: String,
    val cardLast4: String,
    val cardType: String,
    val accountLast4: String? = null,
    val nickname: String? = null,
    val currency: String = "INR",
    val isActive: Boolean = true,
    val lastBalance: String? = null,
)

@Serializable
data class DeleteCardRequest(
    val id: Long,
)

/**
 * Shared DTO for transactions exposed to the local web companion.
 */
@Serializable
data class CompanionTransactionDto(
    val id: Long,
    val uuid: String,
    val amount: String,
    val merchantName: String,
    val category: String,
    val subcategory: String? = null,
    val transactionType: String,
    val dateTimeIso: String,
    val description: String? = null,
    val currency: String,
    val accountId: String? = null,
    val fromAccount: String? = null,
    val toAccount: String? = null,
    val balanceAfter: String? = null,
    val updatedAtIso: String,
)

@Serializable
data class ListTransactionsRequest(
    val query: String? = null,
    val type: String? = null,
    val category: String? = null,
    val accountId: String? = null,
    val limit: Int = 250,
    val offset: Int = 0,
)

@Serializable
data class ListTransactionsResponse(
    val items: List<CompanionTransactionDto>,
    val totalCount: Int,
)

@Serializable
data class UpsertTransactionRequest(
    val id: Long? = null,
    val amount: String,
    val merchantName: String,
    val category: String,
    val subcategory: String? = null,
    val transactionType: String,
    val dateTimeIso: String? = null,
    val description: String? = null,
    val currency: String = "INR",
    val accountId: String? = null,
    val toAccountId: String? = null,
)

@Serializable
data class BulkUpdateTransactionsRequest(
    val ids: List<Long>,
    val category: String? = null,
    val subcategory: String? = null,
    val transactionType: String? = null,
    val accountId: String? = null,
    val appendNoteTag: String? = null,
)

@Serializable
data class TransactionIdsRequest(
    val ids: List<Long>,
)

@Serializable
data class ParseNlpRequest(
    val input: String,
)

@Serializable
data class ParsedTransactionDraftDto(
    val amount: String = "",
    val merchantName: String = "",
    val transactionType: String = "EXPENSE",
    val bankName: String = "",
    val accountId: String? = null,
    val category: String = "Miscellaneous",
    val subcategory: String = "",
    val description: String = "",
    val dateTimeIso: String? = null,
)

@Serializable
data class CompanionSubcategoryDto(
    val id: Long,
    val categoryId: Long,
    val name: String,
    val color: String,
    val iconName: String? = null,
)

@Serializable
data class CompanionCategoryDto(
    val id: Long,
    val name: String,
    val description: String = "",
    val color: String,
    val categoryType: String,
    val isSystem: Boolean = false,
    val iconName: String? = null,
    val subcategories: List<CompanionSubcategoryDto> = emptyList(),
)

@Serializable
data class CreateCategoryRequest(
    val name: String,
    val description: String = "",
    val color: String = "#5E43D6",
    val categoryType: String = "EXPENSE",
)

@Serializable
data class DeleteIdRequest(
    val id: Long,
)

@Serializable
data class CompanionBudgetDto(
    val id: Long,
    val name: String,
    val amount: String,
    val spent: String,
    val remaining: String,
    val percentUsed: Float,
    val isOverBudget: Boolean,
    val currency: String,
    val year: Int,
    val month: Int,
    val periodType: String,
    val color: String,
    val daysRemaining: Int,
    val updatedAtIso: String,
)

@Serializable
data class UpsertBudgetRequest(
    val id: Long? = null,
    val name: String,
    val amount: String,
    val currency: String = "INR",
    val year: Int,
    val month: Int,
    val color: String = "#34D399",
)

@Serializable
data class CompanionSubscriptionDto(
    val id: Long,
    val merchantName: String,
    val amount: String,
    val currency: String,
    val nextPaymentDateIso: String? = null,
    val state: String,
    val bankName: String? = null,
    val category: String? = null,
    val billingCycle: String? = null,
    val updatedAtIso: String,
)

@Serializable
data class UpsertSubscriptionRequest(
    val id: Long? = null,
    val merchantName: String,
    val amount: String,
    val currency: String = "INR",
    val nextPaymentDateIso: String? = null,
    val bankName: String? = null,
    val category: String? = null,
    val billingCycle: String? = "MONTHLY",
    val state: String = "ACTIVE",
)

@Serializable
data class CompanionShortcutDto(
    val id: String,
    val title: String,
    val nlpText: String = "",
    val merchantName: String,
    val amount: String,
    val category: String,
    val transactionType: String = "EXPENSE",
    val accountId: String? = null,
    val createdAtIso: String,
)

@Serializable
data class SaveShortcutsRequest(
    val items: List<CompanionShortcutDto>,
)

@Serializable
data class GlobalSearchRequest(
    val query: String,
)

@Serializable
data class GlobalSearchResponse(
    val transactions: List<CompanionTransactionDto> = emptyList(),
    val accounts: List<CompanionAccountDto> = emptyList(),
    val cards: List<CompanionCardDto> = emptyList(),
    val budgets: List<CompanionBudgetDto> = emptyList(),
)

@Serializable
data class PhoneThemeStateDto(
    val isDark: Boolean = true,
    val isAmoled: Boolean = false,
    val themeStyle: String = "DYNAMIC",
    val accentName: String = "LAVENDER",
    val accentHex: String = "#B79EFF",
    val suggestedWebThemeId: String = "catppuccin-macchiato",
)

@Serializable
data class WebCompanionPreferencesDto(
    val syncPhoneTheme: Boolean = true,
    val themeId: String = "catppuccin-macchiato",
    val customAccentHex: String? = null,
    val fontPairing: String = "theme-default",
    val density: String = "comfortable",
    val railCollapsed: Boolean = false,
    val privacyMask: Boolean = false,
    val defaultRoute: String = "home",
    val idleLockMinutes: Int = 15,
    val rememberHost: Boolean = true,
)

@Serializable
data class CompanionBootstrapSettingsDto(
    val phoneTheme: PhoneThemeStateDto,
    val webPreferences: WebCompanionPreferencesDto,
)
