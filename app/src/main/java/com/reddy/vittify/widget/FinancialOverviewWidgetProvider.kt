package com.reddy.vittify.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.reddy.vittify.MainActivity
import com.reddy.vittify.R
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.PersonLedgerRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.data.sync.model.isLocalOwnerRecord
import com.reddy.vittify.data.sync.model.isPartnerOwnerRecord
import com.reddy.vittify.data.sync.model.resolveRecordOwnerId
import com.reddy.vittify.utils.CurrencyFormatter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FinancialOverviewWidgetProvider : AppWidgetProvider() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface FinancialOverviewWidgetEntryPoint {
        fun accountBalanceRepository(): AccountBalanceRepository
        fun transactionRepository(): TransactionRepository
        fun subscriptionRepository(): SubscriptionRepository
        fun personLedgerRepository(): PersonLedgerRepository
        fun currencyRepository(): CurrencyRepository
        fun currencyConversionService(): CurrencyConversionService
        fun p2pPreferences(): P2pSyncPreferencesRepository
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgetsInternal(context.applicationContext, appWidgetManager, appWidgetIds)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update Financial Overview widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "FinancialOverviewWidget"

        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val appWidgetManager = AppWidgetManager.getInstance(appContext)
            val componentName = ComponentName(appContext, FinancialOverviewWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            if (appWidgetIds.isEmpty()) return

            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    updateWidgetsInternal(appContext, appWidgetManager, appWidgetIds)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to refresh Financial Overview widget", e)
                }
            }
        }

        private suspend fun updateWidgetsInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val entryPoint = EntryPointAccessors.fromApplication(
                context,
                FinancialOverviewWidgetEntryPoint::class.java
            )

            val baseCurrency = entryPoint.currencyRepository().effectiveBaseCurrencyCode.first()
            val conversionService = entryPoint.currencyConversionService()
            val p2pPrefs = entryPoint.p2pPreferences()
            val coupleState = p2pPrefs.coupleViewState.first()
            val partnerAllowsSeeBalances = p2pPrefs.partnerAllowsSeeBalancesFlow.first()
            val myDeviceId = p2pPrefs.getDeviceId()
            val partnerId = coupleState.partnerDeviceId

            // 1. Calculate Net Worth scoped by ViewMode, partner permissions & hidden accounts
            val sharedPrefs = context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)
            val hiddenAccounts = sharedPrefs.getStringSet("hidden_accounts", emptySet()) ?: emptySet()
            val rawBalances = entryPoint.accountBalanceRepository().getAllLatestBalances().first()
            val accountOwnerById = rawBalances.associate { it.id to it.ownerId }
            val unambiguousLast4Owner = rawBalances
                .filter { it.accountLast4.isNotBlank() }
                .groupBy { it.accountLast4 }
                .mapNotNull { (last4, list) ->
                    val owners = list.map { it.ownerId }.filter { it.isNotBlank() }.distinct()
                    if (owners.size == 1) last4 to owners.first() else null
                }
                .toMap()

            val allBalances = rawBalances
                .filterByViewMode(coupleState.viewMode, coupleState.coupleEnabled, myDeviceId, partnerId) { it.ownerId }
                .filter { account ->
                    if (!partnerAllowsSeeBalances && isPartnerOwnerRecord(account.ownerId, myDeviceId, partnerId)) {
                        return@filter false
                    }
                    val legacyKey = "${account.bankName}_${account.accountLast4}"
                    !hiddenAccounts.contains(account.id) && !hiddenAccounts.contains(legacyKey)
                }

            var netWorth = BigDecimal.ZERO
            for (account in allBalances) {
                val amt = if (account.currency.equals(baseCurrency, ignoreCase = true)) {
                    account.balance
                } else {
                    conversionService.convertAmount(
                        amount = account.balance,
                        fromCurrency = account.currency,
                        toCurrency = baseCurrency
                    )
                }
                if (account.isCreditCard) {
                    netWorth = netWorth.subtract(amt)
                } else {
                    netWorth = netWorth.add(amt)
                }
            }

            // 2. Calculate Active Subscriptions scoped by ViewMode
            val activeSubscriptionsCount = entryPoint.subscriptionRepository()
                .getActiveSubscriptions()
                .first()
                .filterByViewMode(coupleState.viewMode, coupleState.coupleEnabled, myDeviceId, partnerId) { it.ownerId }
                .size

            // 3. Calculate Current Month Income & Expense scoped by ViewMode (skip settlements/markers, honor CC CREDIT)
            val now = LocalDate.now()
            val firstDay = now.withDayOfMonth(1)
            val lastDay = now.withDayOfMonth(now.lengthOfMonth())
            val settlementIds = entryPoint.personLedgerRepository().getSettlementTransactionIdsSync().toSet()
            val ccAccountIds = rawBalances.filter { it.isCreditCard }.map { it.id }.toSet()
            val ccLast4Keys = rawBalances
                .filter { it.isCreditCard && it.accountLast4.isNotBlank() }
                .map { "${it.accountLast4}|${isLocalOwnerRecord(it.ownerId, myDeviceId, partnerId)}" }
                .toSet()

            val monthTransactions = entryPoint.transactionRepository()
                .getTransactionsBetweenDates(firstDay, lastDay)
                .first()
                .filter { !it.isDeleted && !it.transactionType.isBalanceMarker() && it.id !in settlementIds }
                .filterByViewMode(coupleState.viewMode, coupleState.coupleEnabled, myDeviceId, partnerId) { tx ->
                    resolveRecordOwnerId(
                        recordOwnerId = tx.ownerId,
                        accountId = tx.fromAccountId ?: tx.toAccountId,
                        accountLast4 = tx.fromAccount ?: tx.toAccount,
                        accountOwnerById = accountOwnerById,
                        unambiguousLast4Owner = unambiguousLast4Owner,
                        fallbackOwnerId = myDeviceId
                    )
                }

            var monthlyIncome = BigDecimal.ZERO
            var monthlyExpense = BigDecimal.ZERO
            for (txn in monthTransactions) {
                val amt = if (txn.currency.equals(baseCurrency, ignoreCase = true)) {
                    txn.amount
                } else {
                    conversionService.convertAmount(
                        amount = txn.amount,
                        fromCurrency = txn.currency,
                        toCurrency = baseCurrency
                    )
                }
                when (txn.transactionType) {
                    TransactionType.INCOME -> monthlyIncome = monthlyIncome.add(amt)
                    TransactionType.EXPENSE -> monthlyExpense = monthlyExpense.add(amt)
                    TransactionType.CREDIT -> {
                        val isCc = txn.accountId in ccAccountIds ||
                            txn.fromAccountId in ccAccountIds ||
                            "${txn.fromAccount.orEmpty()}|${isLocalOwnerRecord(txn.ownerId, myDeviceId, partnerId)}" in ccLast4Keys
                        if (isCc) {
                            monthlyExpense = monthlyExpense.add(amt)
                        } else {
                            monthlyIncome = monthlyIncome.add(amt)
                        }
                    }
                    else -> {}
                }
            }

            val formattedNetWorth = CurrencyFormatter.formatCurrency(netWorth, baseCurrency)
            val formattedUpcoming = if (activeSubscriptionsCount == 1) {
                context.getString(R.string.active_subscriptions_singular)
            } else {
                context.getString(R.string.active_subscriptions_plural, activeSubscriptionsCount)
            }
            val formattedExpense = CurrencyFormatter.formatCurrency(monthlyExpense, baseCurrency)
            val formattedIncome = CurrencyFormatter.formatCurrency(monthlyIncome, baseCurrency)

            for (appWidgetId in appWidgetIds) {
                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val views = RemoteViews(context.packageName, R.layout.widget_financial_overview).apply {
                    setTextViewText(R.id.widget_net_worth_value, formattedNetWorth)
                    setTextViewText(R.id.widget_upcoming_value, formattedUpcoming)
                    setTextViewText(R.id.widget_expense_value, formattedExpense)
                    setTextViewText(R.id.widget_income_value, formattedIncome)
                    setOnClickPendingIntent(android.R.id.background, pendingIntent)
                    setOnClickPendingIntent(R.id.widget_financial_overview_container, pendingIntent)
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
