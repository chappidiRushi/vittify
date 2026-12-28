package com.reddy.vittify.presentation.ui.features.settings.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.domain.model.rule.TransactionRule
import com.reddy.vittify.domain.repository.RuleRepository
import com.reddy.vittify.domain.usecase.ApplyRulesToPastTransactionsUseCase
import com.reddy.vittify.domain.usecase.BatchApplyResult
import com.reddy.vittify.domain.usecase.GetCategoriesUseCase
import com.reddy.vittify.domain.usecase.InitializeRuleTemplatesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class RulesViewModel @Inject constructor(
    private val ruleRepository: RuleRepository,
    private val initializeRuleTemplatesUseCase: InitializeRuleTemplatesUseCase,
    private val applyRulesToPastTransactionsUseCase: ApplyRulesToPastTransactionsUseCase,
    private val getCategoriesUseCase: GetCategoriesUseCase,
    private val subcategoryRepository: SubcategoryRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val tagRepository: TagRepository
) : ViewModel() {

    private data class OperationState(
        val isLoading: Boolean = false,
        val batchApplyProgress: Pair<Int, Int>? = null,
        val batchApplyResult: BatchApplyResult? = null
    )

    private val operationState = MutableStateFlow(OperationState())

    val rules: StateFlow<List<TransactionRule>> = ruleRepository.getAllRules()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val groupedRulesFlow = ruleRepository.getAllRules()
        .map { ruleList ->
            groupRules(ruleList) to ruleList.isNotEmpty()
        }
        .flowOn(Dispatchers.Default)

    val uiState: StateFlow<RulesUiState> = combine(
        groupedRulesFlow,
        operationState
    ) { (grouped, hasRules), ops ->
        RulesUiState(
            isLoading = ops.isLoading,
            groupedRules = grouped,
            hasRules = hasRules,
            batchApplyProgress = ops.batchApplyProgress,
            batchApplyResult = ops.batchApplyResult
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RulesUiState()
    )

    val categories: StateFlow<ImmutableList<CategoryEntity>> = getCategoriesUseCase.execute()
        .map { it.toImmutableList() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = persistentListOf()
        )

    val allSubcategories = subcategoryRepository.subcategoriesMap

    val accounts: StateFlow<ImmutableList<AccountBalanceEntity>> = accountBalanceRepository.getAllLatestBalances()
        .map { it.toImmutableList() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = persistentListOf()
        )

    val allTags: StateFlow<ImmutableList<TagEntity>> = tagRepository.getAllTags()
        .map { it.toImmutableList() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = persistentListOf()
        )

    init {
        initializeRules()
    }

    private fun initializeRules() {
        viewModelScope.launch {
            operationState.update { it.copy(isLoading = true) }
            try {
                withContext(Dispatchers.IO) {
                    initializeRuleTemplatesUseCase()
                }
            } catch (_: Exception) {
                // Keep empty state gracefully if initialization fails
            } finally {
                operationState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun toggleRule(ruleId: String, isActive: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { ruleRepository.setRuleActive(ruleId, isActive) }
        }
    }

    fun createRule(rule: TransactionRule) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { ruleRepository.insertRule(rule) }
        }
    }

    fun deleteRule(ruleId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { ruleRepository.deleteRule(ruleId) }
        }
    }

    fun updateRule(rule: TransactionRule) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { ruleRepository.updateRule(rule) }
        }
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            operationState.update { it.copy(isLoading = true) }
            try {
                withContext(Dispatchers.IO) {
                    initializeRuleTemplatesUseCase(forceReset = true)
                }
            } finally {
                operationState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun applyRuleToPastTransactions(
        rule: TransactionRule,
        applyToUncategorizedOnly: Boolean = false
    ) {
        viewModelScope.launch {
            operationState.update {
                it.copy(
                    isLoading = true,
                    batchApplyProgress = 0 to 0,
                    batchApplyResult = null
                )
            }

            try {
                val result = withContext(Dispatchers.Default) {
                    if (applyToUncategorizedOnly) {
                        applyRulesToPastTransactionsUseCase.applyRuleToUncategorizedTransactions(
                            rule = rule,
                            onProgress = { processed, total ->
                                operationState.update { it.copy(batchApplyProgress = processed to total) }
                            }
                        )
                    } else {
                        applyRulesToPastTransactionsUseCase.applyRuleToAllTransactions(
                            rule = rule,
                            onProgress = { processed, total ->
                                operationState.update { it.copy(batchApplyProgress = processed to total) }
                            }
                        )
                    }
                }
                operationState.update { it.copy(batchApplyResult = result) }
            } catch (e: Exception) {
                operationState.update {
                    it.copy(
                        batchApplyResult = BatchApplyResult(
                            totalProcessed = 0,
                            totalUpdated = 0,
                            errors = listOf(e.message ?: "Unable to apply rule")
                        )
                    )
                }
            } finally {
                operationState.update {
                    it.copy(isLoading = false, batchApplyProgress = null)
                }
            }
        }
    }

    fun clearBatchApplyResult() {
        operationState.update { it.copy(batchApplyResult = null) }
    }

    fun saveSubcategory(
        categoryId: Long,
        name: String,
        iconResId: Int,
        iconName: String,
        color: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                subcategoryRepository.createSubcategory(
                    categoryId = categoryId,
                    name = name,
                    iconResId = iconResId,
                    iconName = iconName,
                    color = color
                )
            }
        }
    }

    private fun groupRules(
        ruleList: List<TransactionRule>
    ): ImmutableMap<RuleCategoryGroup, ImmutableList<TransactionRule>> {
        if (ruleList.isEmpty()) return persistentMapOf()
        val grouped = ruleList.groupBy { rule ->
            when {
                rule.name.contains("Food", ignoreCase = true) ||
                    rule.name.contains("Fuel", ignoreCase = true) ||
                    rule.name.contains("Small Payments", ignoreCase = true) -> RuleCategoryGroup.DAILY

                rule.name.contains("Salary", ignoreCase = true) ||
                    rule.name.contains("Cashback", ignoreCase = true) -> RuleCategoryGroup.INCOME

                rule.name.contains("Rent", ignoreCase = true) ||
                    rule.name.contains("EMI", ignoreCase = true) ||
                    rule.name.contains("Subscription", ignoreCase = true) -> RuleCategoryGroup.RECURRING

                rule.name.contains("Investment", ignoreCase = true) ||
                    rule.name.contains("Transfer", ignoreCase = true) -> RuleCategoryGroup.BANKING

                rule.name.contains("Healthcare", ignoreCase = true) -> RuleCategoryGroup.HEALTHCARE

                else -> RuleCategoryGroup.OTHER
            }
        }
        return RuleCategoryGroup.entries
            .mapNotNull { group ->
                grouped[group]?.let { items -> group to items.toImmutableList() }
            }
            .toMap()
            .toImmutableMap()
    }
}
