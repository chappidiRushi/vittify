package com.reddy.vittify.presentation.ui.features.settings.rules

import androidx.compose.runtime.Immutable
import com.reddy.vittify.domain.model.rule.TransactionRule
import com.reddy.vittify.domain.usecase.BatchApplyResult
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf

@Immutable
enum class RuleCategoryGroup {
    DAILY,
    INCOME,
    RECURRING,
    BANKING,
    HEALTHCARE,
    OTHER
}

@Immutable
data class RulesUiState(
    val isLoading: Boolean = false,
    val groupedRules: ImmutableMap<RuleCategoryGroup, ImmutableList<TransactionRule>> = persistentMapOf(),
    val hasRules: Boolean = false,
    val batchApplyProgress: Pair<Int, Int>? = null,
    val batchApplyResult: BatchApplyResult? = null
)
