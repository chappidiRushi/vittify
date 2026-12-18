package com.reddy.vittify.webcompanion.contract

import kotlinx.coroutines.flow.Flow

/**
 * Port interface implemented by `:app` so `:web-companion` never touches Room DAOs
 * directly and all mutations pass through existing repositories & balance services.
 */
interface WebCompanionGateway {
    suspend fun getDeviceDisplayName(): String
    suspend fun getOverview(): CompanionOverviewDto

    // Accounts
    suspend fun listAccounts(): List<CompanionAccountDto>
    suspend fun upsertAccount(request: UpsertAccountRequest): CompanionAccountDto
    suspend fun deleteAccount(id: String): MutationResultDto

    // Cards
    suspend fun listCards(): List<CompanionCardDto>
    suspend fun upsertCard(request: UpsertCardRequest): CompanionCardDto
    suspend fun deleteCard(id: Long): MutationResultDto

    // Transactions & NLP
    suspend fun listTransactions(request: ListTransactionsRequest): ListTransactionsResponse
    suspend fun upsertTransaction(request: UpsertTransactionRequest): CompanionTransactionDto
    suspend fun bulkUpdateTransactions(request: BulkUpdateTransactionsRequest): MutationResultDto
    suspend fun bulkDeleteTransactions(ids: List<Long>): MutationResultDto
    suspend fun restoreTransactions(ids: List<Long>): MutationResultDto
    suspend fun parseNlpDraft(input: String): ParsedTransactionDraftDto

    // Categories
    suspend fun listCategories(): List<CompanionCategoryDto>
    suspend fun createCategory(request: CreateCategoryRequest): CompanionCategoryDto
    suspend fun deleteCategory(id: Long): MutationResultDto

    // Budgets & Subscriptions
    suspend fun listBudgets(): List<CompanionBudgetDto>
    suspend fun upsertBudget(request: UpsertBudgetRequest): CompanionBudgetDto
    suspend fun deleteBudget(id: Long): MutationResultDto

    suspend fun listSubscriptions(): List<CompanionSubscriptionDto>
    suspend fun upsertSubscription(request: UpsertSubscriptionRequest): CompanionSubscriptionDto
    suspend fun deleteSubscription(id: Long): MutationResultDto

    // Shortcuts
    suspend fun listShortcuts(): List<CompanionShortcutDto>
    suspend fun saveShortcuts(items: List<CompanionShortcutDto>): List<CompanionShortcutDto>

    // Global Search
    suspend fun globalSearch(query: String): GlobalSearchResponse

    // Settings & Live Phone Theme Sync
    suspend fun getBootstrapSettings(): CompanionBootstrapSettingsDto
    suspend fun saveWebPreferences(prefs: WebCompanionPreferencesDto): CompanionBootstrapSettingsDto
    fun observePhoneTheme(): Flow<PhoneThemeStateDto>
}
