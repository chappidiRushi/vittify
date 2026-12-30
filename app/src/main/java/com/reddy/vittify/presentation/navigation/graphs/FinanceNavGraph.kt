package com.reddy.vittify.presentation.navigation.graphs

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.reddy.vittify.presentation.navigation.AccountAudit
import com.reddy.vittify.presentation.navigation.AccountDetail
import com.reddy.vittify.presentation.navigation.AddAccount
import com.reddy.vittify.presentation.navigation.AddTransaction
import com.reddy.vittify.presentation.navigation.AiSettings
import com.reddy.vittify.presentation.navigation.BudgetDetail
import com.reddy.vittify.presentation.navigation.BudgetHistory
import com.reddy.vittify.presentation.navigation.Budgets
import com.reddy.vittify.presentation.navigation.Categories
import com.reddy.vittify.presentation.navigation.CategoriesAndTags
import com.reddy.vittify.presentation.navigation.CreateRule
import com.reddy.vittify.presentation.navigation.DataSanitization
import com.reddy.vittify.presentation.navigation.ManageAccounts
import com.reddy.vittify.presentation.navigation.PeopleAndTags
import com.reddy.vittify.presentation.navigation.Rules
import com.reddy.vittify.presentation.navigation.Subscriptions
import com.reddy.vittify.presentation.navigation.TransactionDetail
import com.reddy.vittify.presentation.navigation.TransactionSettings
import com.reddy.vittify.presentation.navigation.Transactions
import com.reddy.vittify.presentation.navigation.UnrecognizedSms
import com.reddy.vittify.presentation.navigation.safeNavigate
import com.reddy.vittify.presentation.navigation.safePopBackStack
import com.reddy.vittify.presentation.ui.features.accounts.AccountAuditScreen
import com.reddy.vittify.presentation.ui.features.accounts.AccountDetailScreen
import com.reddy.vittify.presentation.ui.features.accounts.AddAccountScreen
import com.reddy.vittify.presentation.ui.features.accounts.ManageAccountsScreen
import com.reddy.vittify.presentation.ui.features.budgets.BudgetDetailScreen
import com.reddy.vittify.presentation.ui.features.budgets.BudgetHistoryScreen
import com.reddy.vittify.presentation.ui.features.budgets.BudgetsScreen
import com.reddy.vittify.presentation.ui.features.categories.CategoriesScreen
import com.reddy.vittify.presentation.ui.features.tags.TagsScreen
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.presentation.ui.features.settings.rules.CreateRuleScreen
import com.reddy.vittify.presentation.ui.features.settings.rules.RulesScreen
import com.reddy.vittify.presentation.ui.features.settings.rules.RulesViewModel
import com.reddy.vittify.presentation.ui.features.settings.unrecognized.UnrecognizedSmsScreen
import com.reddy.vittify.presentation.ui.features.subscriptions.SubscriptionsScreen
import com.reddy.vittify.presentation.ui.features.transactions.TransactionDetailScreen

@OptIn(ExperimentalSharedTransitionApi::class)
fun NavGraphBuilder.financeNavGraph(
    navController: NavHostController,
    sharedTransitionScope: SharedTransitionScope,
    onEditComplete: () -> Unit
) {
    fadeComposable<TransactionDetail> { backStackEntry ->
        val transactionDetail = backStackEntry.toRoute<TransactionDetail>()
        with(sharedTransitionScope) {
            TransactionDetailScreen(
                transactionId = transactionDetail.transactionId,
                sharedElementKey = transactionDetail.sharedElementKey,
                onNavigateBack = {
                    onEditComplete()
                    navController.safePopBackStack()
                },
                onNavigateToAi = { navController.safeNavigate(AiSettings()) },
                onNavigateToTransactionSettings = { navController.safeNavigate(TransactionSettings()) },
                animatedContentScope = this@fadeComposable
            )
        }
    }

    fadeComposable<Subscriptions> {
        SubscriptionsScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onEditSubscription = { id ->
                navController.safeNavigate(AddTransaction(initialTab = 1, subscriptionId = id))
            },
            sharedTransitionScope = sharedTransitionScope,
            animatedContentScope = this@fadeComposable
        )
    }

    slideComposable<Budgets> { backStackEntry ->
        val budgets = backStackEntry.toRoute<Budgets>()
        with(sharedTransitionScope) {
            BudgetsScreen(
                onNavigateBack = { navController.safePopBackStack() },
                onBudgetClick = { id, key ->
                    navController.safeNavigate(BudgetDetail(budgetId = id, sharedElementKey = key))
                },
                onHistoryClick = { id ->
                    navController.safeNavigate(BudgetHistory(id))
                },
                animatedContentScope = this@slideComposable,
                sharedElementPrefix = budgets.sharedElementPrefix,
                openCreateBudget = budgets.openCreateBudget
            )
        }
    }

    slideComposable<BudgetDetail> { backStackEntry ->
        val budgetDetail = backStackEntry.toRoute<BudgetDetail>()
        with(sharedTransitionScope) {
            BudgetDetailScreen(
                budgetId = budgetDetail.budgetId,
                startDate = budgetDetail.startDate,
                endDate = budgetDetail.endDate,
                onNavigateBack = { navController.safePopBackStack() },
                onNavigateToHistory = { id -> navController.safeNavigate(BudgetHistory(id)) },
                onTransactionClick = { transactionId, key ->
                    navController.safeNavigate(TransactionDetail(transactionId, key))
                },
                animatedContentScope = this@slideComposable,
                sharedElementKey = budgetDetail.sharedElementKey
            )
        }
    }

    slideComposable<BudgetHistory> { backStackEntry ->
        val budgetHistory = backStackEntry.toRoute<BudgetHistory>()
        BudgetHistoryScreen(
            budgetId = budgetHistory.budgetId,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToDetail = { id, start, end ->
                navController.safeNavigate(
                    BudgetDetail(
                        budgetId = id,
                        startDate = start?.toString(),
                        endDate = end?.toString()
                    )
                )
            }
        )
    }

    slideComposable<ManageAccounts> {
        ManageAccountsScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToAccountDetail = { bankName, last4, accountId ->
                navController.safeNavigate(AccountDetail(bankName, last4, accountId))
            },
            onNavigateToAccountAudit = { bankName, last4, accountId ->
                navController.safeNavigate(AccountAudit(bankName, last4, accountId))
            },
            onNavigateToDataSanitization = { tab ->
                navController.safeNavigate(DataSanitization(tab))
            }
        )
    }

    slideComposable<AddAccount> {
        AddAccountScreen(onNavigateBack = { navController.safePopBackStack() })
    }

    slideComposable<AccountDetail> { backStackEntry ->
        val accountDetail = backStackEntry.toRoute<AccountDetail>()
        with(sharedTransitionScope) {
            AccountDetailScreen(
                navController = navController,
                bankName = accountDetail.bankName,
                accountLast4 = accountDetail.accountLast4,
                accountId = accountDetail.accountId,
                animatedContentScope = this@slideComposable
            )
        }
    }

    slideComposable<AccountAudit> { backStackEntry ->
        val accountAudit = backStackEntry.toRoute<AccountAudit>()
        AccountAuditScreen(
            bankName = accountAudit.bankName,
            accountLast4 = accountAudit.accountLast4,
            accountId = accountAudit.accountId,
            onNavigateBack = { navController.safePopBackStack() },
            onTransactionClick = { transactionId ->
                navController.safeNavigate(TransactionDetail(transactionId))
            }
        )
    }

    slideComposable<Categories> {
        CategoriesScreen(
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<CategoriesAndTags> { backStackEntry ->
        val route = backStackEntry.toRoute<CategoriesAndTags>()
        val initialTagTab = runCatching { TagType.valueOf(route.initialTagTab) }.getOrDefault(TagType.PERSON)
        com.reddy.vittify.presentation.ui.features.categories.CategoriesAndTagsScreen(
            initialMainTab = route.initialSection,
            initialTagType = initialTagTab,
            initialPersonId = route.personId,
            onNavigateBack = { navController.safePopBackStack() },
            onTagClick = { tag ->
                navController.safeNavigate(
                    Transactions(
                        period = "ALL",
                        tagId = tag.id
                    )
                )
            }
        )
    }

    slideComposable<PeopleAndTags> { backStackEntry ->
        val route = backStackEntry.toRoute<PeopleAndTags>()
        val initialTab = runCatching { TagType.valueOf(route.initialTab) }.getOrDefault(TagType.PERSON)
        TagsScreen(
            initialTab = initialTab,
            initialPersonId = route.personId,
            onNavigateBack = { navController.safePopBackStack() },
            onTagClick = { tag ->
                navController.safeNavigate(
                    Transactions(
                        period = "ALL",
                        tagId = tag.id
                    )
                )
            }
        )
    }

    slideComposable<Rules> {
        RulesScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToCreateRule = { navController.safeNavigate(CreateRule()) },
            onEditRule = { rule ->
                navController.safeNavigate(CreateRule(ruleId = rule.id))
            }
        )
    }

    slideComposable<CreateRule> { backStackEntry ->
        val createRuleRoute = backStackEntry.toRoute<CreateRule>()
        val rulesViewModel: RulesViewModel = hiltViewModel()
        val rules by rulesViewModel.rules.collectAsState()
        val existingRule = remember(createRuleRoute.ruleId, rules) {
            rules.find { it.id == createRuleRoute.ruleId }
        }

        CreateRuleScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onSaveRule = { rule ->
                if (createRuleRoute.ruleId != null) {
                    rulesViewModel.updateRule(rule)
                } else {
                    rulesViewModel.createRule(rule)
                }
                navController.safePopBackStack()
            },
            existingRule = existingRule,
            rulesViewModel = rulesViewModel
        )
    }

    slideComposable<UnrecognizedSms> {
        UnrecognizedSmsScreen(onNavigateBack = { navController.safePopBackStack() })
    }
}
