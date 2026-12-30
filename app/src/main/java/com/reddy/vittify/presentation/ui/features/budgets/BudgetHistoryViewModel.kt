package com.reddy.vittify.presentation.ui.features.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetPeriod
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class BudgetPeriodHistory(
    val name: String,
    val startDate: LocalDateTime,
    val endDate: LocalDateTime,
    val amount: BigDecimal,
    val spent: BigDecimal,
    val currency: String
) {
    val percentUsed: Float get() = if (amount > BigDecimal.ZERO) {
        (spent.toFloat() / amount.toFloat()).coerceAtLeast(0f)
    } else 0f
    
    val isOverBudget: Boolean get() = spent > amount
}

data class BudgetHistoryUiState(
    val isLoading: Boolean = false,
    val budget: BudgetEntity? = null,
    val periods: List<BudgetPeriodHistory> = emptyList(),
    val chartPoints: List<VittifyChartPoint> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class BudgetHistoryViewModel private constructor(
    private val budgetRepository: BudgetRepository,
    private val currencyRepositoryOrNull: CurrencyRepository?,
    private val currencyConversionServiceOrNull: CurrencyConversionService?,
    private val marker: Unit
) : ViewModel() {

    @Inject
    constructor(
        budgetRepository: BudgetRepository,
        currencyRepository: CurrencyRepository,
        currencyConversionService: CurrencyConversionService
    ) : this(
        budgetRepository = budgetRepository,
        currencyRepositoryOrNull = currencyRepository,
        currencyConversionServiceOrNull = currencyConversionService,
        marker = Unit
    )

    constructor(budgetRepository: BudgetRepository) : this(
        budgetRepository = budgetRepository,
        currencyRepositoryOrNull = null,
        currencyConversionServiceOrNull = null,
        marker = Unit
    )

    private val _uiState = MutableStateFlow(BudgetHistoryUiState())
    val uiState: StateFlow<BudgetHistoryUiState> = _uiState.asStateFlow()

    fun loadBudgetHistory(budgetId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val budget = budgetRepository.getBudgetById(budgetId)
                if (budget != null) {
                    val targetCurrency = currencyRepositoryOrNull?.effectiveBaseCurrencyCode?.first() ?: budget.currency
                    val displayBudget = if (!targetCurrency.equals(budget.currency, ignoreCase = true) && currencyConversionServiceOrNull != null) {
                        budget.copy(
                            amount = currencyConversionServiceOrNull.convertAmount(budget.amount, budget.currency, targetCurrency),
                            currency = targetCurrency
                        )
                    } else {
                        budget
                    }
                    val periods = calculateHistoricalPeriods(budget)
                    val historyWithSpending = periods.map { period ->
                        val spending = calculateSpendingForPeriod(budget, period.first, period.second, targetCurrency)
                        BudgetPeriodHistory(
                            name = formatPeriodName(period.first, period.second, budget.periodType),
                            startDate = period.first,
                            endDate = period.second,
                            amount = displayBudget.amount,
                            spent = spending,
                            currency = displayBudget.currency
                        )
                    }

                    val chartPoints = historyWithSpending.reversed().map {
                        VittifyChartPoint(
                            timestamp = it.startDate,
                            value = it.spent
                        )
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            budget = displayBudget,
                            periods = historyWithSpending,
                            chartPoints = chartPoints
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoading = false, error = "Budget not found") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message ?: "Failed to load history") }
            }
        }
    }

    private fun calculateHistoricalPeriods(budget: BudgetEntity): List<Pair<LocalDateTime, LocalDateTime>> {
        val periods = mutableListOf<Pair<LocalDateTime, LocalDateTime>>()
        val creationDate = budget.createdAt
        
        // If Custom (one-time), only show the original period
        if (budget.periodType == BudgetPeriod.CUSTOM) {
            return listOf(budget.startDate to budget.endDate)
        }

        val anchorStartDate = budget.startDate.toLocalDate()
        var nextStartDate = anchorStartDate

        // Add current period
        periods.add(budget.startDate to budget.endDate)

        // Go backwards until the budget's actual creation date (or creation month for monthly/yearly)
        val creationLocalDate = creationDate.toLocalDate()
        val creationYearMonth = YearMonth.from(creationDate)
        
        var step = 1L
        while (true) {
            val prevStartLocal = when (budget.periodType) {
                BudgetPeriod.DAILY -> anchorStartDate.minusDays(step)
                BudgetPeriod.WEEKLY -> anchorStartDate.minusWeeks(step)
                BudgetPeriod.MONTHLY -> anchorStartDate.minusMonths(step)
                BudgetPeriod.YEARLY -> anchorStartDate.minusYears(step)
                else -> break
            }
            val prevStart = prevStartLocal.atStartOfDay()
            // End exactly the day before the next period starts so month-end dates never overlap
            val prevEnd = nextStartDate.minusDays(1).atTime(LocalTime.MAX).let { candidate ->
                if (candidate.isBefore(prevStart)) prevStartLocal.atTime(LocalTime.MAX) else candidate
            }

            val isBeforeCreation = when (budget.periodType) {
                BudgetPeriod.DAILY, BudgetPeriod.WEEKLY -> prevEnd.toLocalDate().isBefore(creationLocalDate)
                else -> YearMonth.from(prevStart).isBefore(creationYearMonth)
            }
            if (isBeforeCreation) {
                break
            }

            periods.add(prevStart to prevEnd)
            nextStartDate = prevStartLocal
            step++
            
            // Safety break to prevent infinite loops (back up to 2 years)
            if (periods.size > 24) break
        }

        return periods
    }

    private suspend fun calculateSpendingForPeriod(
        budget: BudgetEntity,
        startDate: LocalDateTime,
        endDate: LocalDateTime,
        displayCurrency: String
    ): BigDecimal {
        val tempBudget = budget.copy(
            startDate = startDate,
            endDate = endDate
        )
        // BudgetRepository.getBudgetWithSpending automatically scopes transactions to budget.ownerId
        val spending = budgetRepository.getBudgetWithSpending(tempBudget, displayCurrency = displayCurrency)
        return spending.currentSpending
    }

    private fun formatPeriodName(start: LocalDateTime, end: LocalDateTime, periodType: BudgetPeriod): String {
        val now = LocalDateTime.now()
        val isCurrentPeriod = (now.isAfter(start) || now.isEqual(start)) && (now.isBefore(end) || now.isEqual(end))
        
        if (isCurrentPeriod) return "Current Period"
        
        return when (periodType) {
            BudgetPeriod.MONTHLY -> {
                if (start.dayOfMonth == 1) {
                    if (start.year == now.year) {
                        start.format(DateTimeFormatter.ofPattern("MMMM"))
                    } else {
                        start.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                    }
                } else {
                    if (start.year == now.year && end.year == now.year) {
                        "${start.format(DateTimeFormatter.ofPattern("MMM d"))} - ${end.format(DateTimeFormatter.ofPattern("MMM d"))}"
                    } else {
                        "${start.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))} - ${end.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))}"
                    }
                }
            }
            BudgetPeriod.WEEKLY -> {
                "${start.format(DateTimeFormatter.ofPattern("MMM d"))} - ${end.format(DateTimeFormatter.ofPattern("MMM d"))}"
            }
            BudgetPeriod.DAILY -> {
                start.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
            }
            BudgetPeriod.YEARLY -> {
                start.format(DateTimeFormatter.ofPattern("yyyy"))
            }
            BudgetPeriod.CUSTOM -> {
                "${start.format(DateTimeFormatter.ofPattern("MMM d"))} - ${end.format(DateTimeFormatter.ofPattern("MMM d"))}"
            }
        }
    }
}
