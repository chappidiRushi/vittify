package com.reddy.vittify.webcompanion.contract

import kotlinx.serialization.Serializable

/**
 * High-level overview returned after a client authenticates so the web shell
 * can verify live access to Vittify's local database.
 */
@Serializable
data class CompanionOverviewDto(
    val deviceName: String,
    val accountCount: Int,
    val cardCount: Int,
    val transactionCount: Int,
    val primaryCurrency: String,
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
    val updatedAtIso: String,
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
    val updatedAtIso: String,
)
