package com.reddy.vittify.presentation.navigation.graphs

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.reddy.vittify.presentation.navigation.AddTransaction
import com.reddy.vittify.presentation.navigation.Analytics
import com.reddy.vittify.presentation.navigation.BudgetDetail
import com.reddy.vittify.presentation.navigation.BudgetHistory
import com.reddy.vittify.presentation.navigation.Budgets
import com.reddy.vittify.presentation.navigation.DataSanitization
import com.reddy.vittify.presentation.navigation.Home
import com.reddy.vittify.presentation.navigation.Settings
import com.reddy.vittify.presentation.navigation.Subscriptions
import com.reddy.vittify.presentation.navigation.TransactionDetail
import com.reddy.vittify.presentation.navigation.Transactions
import com.reddy.vittify.presentation.navigation.safeNavigate
import com.reddy.vittify.presentation.navigation.safePopBackStack
import com.reddy.vittify.presentation.ui.features.analytics.AnalyticsScreen
import com.reddy.vittify.presentation.ui.features.home.HomeScreen
import com.reddy.vittify.presentation.ui.features.home.HomeViewModel
import com.reddy.vittify.presentation.ui.features.settings.appearance.ThemeUiState
import com.reddy.vittify.presentation.ui.features.settings.appearance.ThemeViewModel
import com.reddy.vittify.presentation.ui.features.transactions.TransactionsScreen
import com.reddy.vittify.presentation.ui.features.transactions.TransactionsViewModel

@OptIn(ExperimentalSharedTransitionApi::class)
fun NavGraphBuilder.coreTabsNavGraph(
    navController: NavHostController,
    homeViewModel: HomeViewModel,
    transactionsViewModel: TransactionsViewModel,
    themeViewModel: ThemeViewModel,
    themeUiState: ThemeUiState,
    sharedTransitionScope: SharedTransitionScope,
    onRequestFullResync: () -> Unit
) {
    bottomTabComposable<Home> {
        with(sharedTransitionScope) {
            HomeScreen(
                homeViewModel = homeViewModel,
                themeViewModel = themeViewModel,
                navController = navController,
                onNavigateToSettings = { navController.safeNavigate(Settings()) },
                onNavigateToTransactions = { navController.safeNavigate(Transactions()) },
                onNavigateToTransactionsWithSearch = {
                    navController.safeNavigate(Transactions(focusSearch = true))
                },
                onNavigateToSubscriptions = { navController.safeNavigate(Subscriptions) },
                onNavigateToBudgets = { id ->
                    if (id != null) {
                        navController.safeNavigate(BudgetDetail(budgetId = id, sharedElementKey = "budget_card_$id"))
                    } else {
                        navController.safeNavigate(Budgets())
                    }
                },
                onNavigateToBudgetHistory = { id ->
                    navController.safeNavigate(BudgetHistory(id))
                },
                onTransactionClick = { transactionId, key ->
                    navController.safeNavigate(TransactionDetail(transactionId, key))
                },
                onFullResyncClick = onRequestFullResync,
                animatedContentScope = this@bottomTabComposable
            )
        }
    }

    bottomTabComposable<Analytics> {
        with(sharedTransitionScope) {
            AnalyticsScreen(
                onNavigateToTransactions = { category, merchant, period, currency ->
                    navController.safeNavigate(
                        Transactions(
                            category = category,
                            merchant = merchant,
                            period = period,
                            currency = currency
                        )
                    )
                },
                animatedContentScope = this@bottomTabComposable,
                blurEffects = themeUiState.blurEffects
            )
        }
    }

    bottomTabComposable<Transactions> { backStackEntry ->
        val transactions = backStackEntry.toRoute<Transactions>()
        with(sharedTransitionScope) {
            TransactionsScreen(
                transactionsViewModel = transactionsViewModel,
                initialCategory = transactions.category,
                initialMerchant = transactions.merchant,
                initialPeriod = transactions.period,
                initialCurrency = transactions.currency,
                initialType = transactions.type,
                focusSearch = transactions.focusSearch,
                onNavigateBack = { navController.safePopBackStack() },
                onTransactionClick = { transactionId, key ->
                    navController.safeNavigate(TransactionDetail(transactionId, key))
                },
                onNavigateToSettings = {
                    navController.safeNavigate(Settings())
                },
                onNavigateToArchivedTransactions = {
                    navController.safeNavigate(DataSanitization(initialTab = "archived"))
                },
                animatedContentScope = this@bottomTabComposable,
                blurEffects = themeUiState.blurEffects
            )
        }
    }

    // Destination placeholder: AddScreen renders inside the app shell overlay for FAB shared-bounds transitions.
    fadeComposable<AddTransaction> {
        Box(Modifier.fillMaxSize())
    }
}
