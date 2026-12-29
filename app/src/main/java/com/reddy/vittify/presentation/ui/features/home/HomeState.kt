package com.reddy.vittify.presentation.ui.features.home

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.nlp.NlpParsingMode
import com.reddy.vittify.data.repository.BudgetWithSpending
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartPoint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import java.math.BigDecimal
import java.time.LocalDate

@Immutable
data class HomeUiState(
    val currentMonthTotal: BigDecimal = BigDecimal.ZERO,
    val currentYearTotal: BigDecimal = BigDecimal.ZERO,
    val currentMonthIncome: BigDecimal = BigDecimal.ZERO,
    val currentMonthExpenses: BigDecimal = BigDecimal.ZERO,
    val lastMonthTotal: BigDecimal = BigDecimal.ZERO,
    val lastMonthIncome: BigDecimal = BigDecimal.ZERO,
    val lastMonthExpenses: BigDecimal = BigDecimal.ZERO,
    val monthlyChange: BigDecimal = BigDecimal.ZERO,
    val monthlyChangePercent: Int = 0,
    val recentTransactions: ImmutableList<TransactionEntity> = persistentListOf(),
    val upcomingSubscriptions: ImmutableList<SubscriptionEntity> = persistentListOf(),
    val upcomingSubscriptionsTotal: BigDecimal = BigDecimal.ZERO,
    val upcomingSubscriptionsCurrency: String = "INR",
    val accountBalances: ImmutableList<AccountBalanceEntity> = persistentListOf(),
    val creditCards: ImmutableList<AccountBalanceEntity> = persistentListOf(),
    val totalBalance: BigDecimal = BigDecimal.ZERO,
    val selectedCurrency: String = "INR",
    val availableCurrencies: ImmutableList<String> = persistentListOf(),
    val isLoading: Boolean = true,
    val isScanning: Boolean = false,
    val userName: String = "User",
    val profileImageUri: Uri? = null,
    val profileBackgroundColor: Color = Color.Transparent,
    val unreadUpdatesCount: Int = 0,
    val activeBudgets: ImmutableList<BudgetWithSpending> = persistentListOf(),
    val balanceHistory: ImmutableList<VittifyChartPoint> = persistentListOf(),
    val balanceHistoryDays: Long = 0L,
    val transactionHeatmap: ImmutableMap<LocalDate, Int> = persistentMapOf(),
    val convertedAmounts: ImmutableMap<Long, BigDecimal> = persistentMapOf(),
    val splitTransactionIds: ImmutableSet<Long> = persistentSetOf(),
    val baseCurrency: String = "INR",
    val nlpIsProcessing: Boolean = false,
    val nlpParsingMode: NlpParsingMode? = null,
    val nlpError: String? = null,
    val isCoupleTrackingEnabled: Boolean = false,
    val activeViewMode: ViewMode = ViewMode.COMBINED,
    val partnerName: String? = null,
    val partnerProfileImageUri: Uri? = null,
    val partnerProfileBackgroundColor: Color = Color.Transparent,
    val isPartnerOnline: Boolean = false,
    val myUserId: String = "",
    val effectiveDisplayName: String = "User",
    val abbreviatedName: String = "USER"
)
