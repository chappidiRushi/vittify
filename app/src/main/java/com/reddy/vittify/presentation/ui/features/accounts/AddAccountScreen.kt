package com.reddy.vittify.presentation.ui.features.accounts

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode

/**
 * Standalone screen route wrapper hosting the shared [AccountEditorContent].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAccountScreen(
    onNavigateBack: () -> Unit,
    manageAccountsViewModel: ManageAccountsViewModel = hiltViewModel()
) {
    val defaultCurrency by manageAccountsViewModel.defaultCurrencyForNewAccounts.collectAsStateWithLifecycle()
    val uiState by manageAccountsViewModel.uiState.collectAsStateWithLifecycle()

    VittifyScreenScaffold(
        bottomPadding = com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme.spacing.none,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.add_account_title),
                    onBackClick = onNavigateBack
                )
            )
        }
    ) { innerPadding ->
        AccountEditorContent(
            defaultCurrency = defaultCurrency,
            showHeaderTitle = false,
            infoBanner = stringResource(R.string.add_account_info),
            errorBanner = uiState.errorMessage,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            onSave = { bankName, balance, accountLast4, iconResId, iconName, colorHex, isCreditCard, isWallet, creditLimit, currency, customId ->
                manageAccountsViewModel.addAccount(
                    bankName = bankName,
                    balance = balance,
                    accountLast4 = accountLast4,
                    iconResId = iconResId,
                    iconName = iconName,
                    colorHex = colorHex,
                    isCreditCard = isCreditCard,
                    isWallet = isWallet,
                    creditLimit = creditLimit,
                    currency = currency,
                    customId = customId
                )
                onNavigateBack()
            }
        )
    }
}
