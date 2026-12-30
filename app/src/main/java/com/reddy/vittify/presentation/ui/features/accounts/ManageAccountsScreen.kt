package com.reddy.vittify.presentation.ui.features.accounts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.mappers.mapAccountToCardModel
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFab
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyAccountCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyFoldableSection
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyActionSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuList
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyNumberPadSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import com.reddy.vittify.utils.sumOfBigDecimal
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageAccountsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAccountDetail: (String, String, String) -> Unit,
    onNavigateToAccountAudit: (String, String, String?) -> Unit,
    onNavigateToDataSanitization: (String?) -> Unit = {},
    manageAccountsViewModel: ManageAccountsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val uiState by manageAccountsViewModel.uiState.collectAsState()
    val defaultCurrency by manageAccountsViewModel.defaultCurrencyForNewAccounts.collectAsState()

    var accountForActions by remember { mutableStateOf<AccountBalanceEntity?>(null) }
    var balanceUpdateTarget by remember { mutableStateOf<AccountBalanceEntity?>(null) }
    var historyAccount by remember { mutableStateOf<Pair<String, String>?>(null) }
    var accountToDelete by remember { mutableStateOf<AccountBalanceEntity?>(null) }
    var accountToEdit by remember { mutableStateOf<AccountBalanceEntity?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var cardToSettle by remember { mutableStateOf<AccountBalanceEntity?>(null) }
    var showHiddenAccounts by remember { mutableStateOf(false) }

    // Merge flow
    var accountForMerge by remember { mutableStateOf<AccountBalanceEntity?>(null) }
    var selectedMergeAccounts by remember { mutableStateOf<List<AccountBalanceEntity>>(emptyList()) }
    var showMergeBalanceOption by remember { mutableStateOf(false) }
    var showMergeManualInput by remember { mutableStateOf(false) }
    var showMergeConfirmation by remember { mutableStateOf(false) }
    var mergeNewBalance by remember { mutableStateOf<BigDecimal?>(null) }
    var convertedMergePreview by remember { mutableStateOf<BigDecimal?>(null) }

    var selectedCardForLink by remember { mutableStateOf<CardEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()
    val fabExpanded by remember { derivedStateOf { lazyListState.firstVisibleItemIndex == 0 } }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let { snackbarHostState.showSnackbar(it) }
    }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            manageAccountsViewModel.clearError()
        }
    }

    val wallets = remember(uiState.accounts) { uiState.accounts.filter { it.isWallet } }
    val visibleBankAccounts = remember(uiState.accounts, uiState.hiddenAccounts) {
        uiState.accounts.filter {
            !it.isCreditCard && !it.isWallet && !manageAccountsViewModel.isAccountHidden(it.bankName, it.accountLast4, it.id)
        }
    }
    val visibleCreditCards = remember(uiState.accounts, uiState.hiddenAccounts) {
        uiState.accounts.filter {
            it.isCreditCard && !manageAccountsViewModel.isAccountHidden(it.bankName, it.accountLast4, it.id)
        }
    }
    val hiddenAccounts = remember(uiState.accounts, uiState.hiddenAccounts) {
        uiState.accounts.filter {
            !it.isWallet && manageAccountsViewModel.isAccountHidden(it.bankName, it.accountLast4, it.id)
        }
    }
    val allRegularAccounts = remember(uiState.accounts) {
        uiState.accounts.filter { !it.isCreditCard && !it.isWallet }
    }

    VittifyScreenScaffold(
        scrollBehavior = scrollBehavior,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        isEmpty = uiState.accounts.isEmpty(),
        emptyContent = {
            VittifyStateView(
                mode = VittifyStateMode.Empty,
                title = stringResource(R.string.no_accounts_yet),
                message = stringResource(R.string.add_account_prompt),
                icon = Icons.Rounded.AccountBalance,
                actionLabel = stringResource(R.string.add_account_fab_desc),
                actionIcon = Icons.Rounded.Add,
                onAction = { showAddSheet = true }
            )
        },
        topBar = {
            VittifyTopAppBar(
                scrollBehavior = scrollBehavior,
                mode = VittifyTopBarMode.CollapsingLarge(
                    title = stringResource(R.string.title_accounts),
                    onBackClick = onNavigateBack,
                    actions = {
                        BadgedBox(
                            badge = {
                                if (uiState.issueCount > 0) {
                                    Badge { Text(uiState.issueCount.toString()) }
                                }
                            }
                        ) {
                            VittifyIconButton(
                                icon = Icons.Rounded.HealthAndSafety,
                                contentDescription = "Account Health & Diagnostics",
                                onClick = { onNavigateToDataSanitization("accounts") }
                            )
                        }
                    }
                )
            )
        },
        floatingActionButton = {
            VittifyFab(
                onClick = { showAddSheet = true },
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.add_account_fab_desc),
                contentDescription = stringResource(R.string.add_account_fab_desc),
                expanded = fabExpanded
            )
        },
        snackbarHost = { VittifySnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = innerPadding.calculateTopPadding() + spacing.tight,
                bottom = innerPadding.calculateBottomPadding() + spacing.hero * 3
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            item(key = "health_banner") {
                VittifyPlatter(
                    onClick = { onNavigateToDataSanitization("accounts") },
                    containerColor = VittifyTheme.platterColor(
                        if (uiState.issueCount > 0) VittifyTheme.colors.warningContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                    ) {
                        Icon(
                            imageVector = if (uiState.issueCount > 0) Icons.Rounded.HealthAndSafety else Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = if (uiState.issueCount > 0) VittifyTheme.colors.warning else MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Account Health & Diagnostics",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (uiState.issueCount > 0) {
                                    "${uiState.issueCount} issue(s) detected (Hidden, Duplicate, or Bad Accounts)"
                                } else {
                                    "Check for hidden, duplicate, or bad accounts"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (wallets.isNotEmpty()) {
                item(key = "wallets_header") {
                    VittifySectionHeader(
                        title = stringResource(R.string.section_wallets),
                        trailingContent = {
                            VittifyChip(label = wallets.size.toString(), variant = VittifyChipVariant.StatusTag, compact = true)
                        }
                    )
                }
                items(wallets, key = { "wallet_${it.id}" }) { wallet ->
                    AccountPlatterRow(
                        account = wallet,
                        linkedCards = emptyList(),
                        isHidden = false,
                        isPrimary = manageAccountsViewModel.isMainAccount(wallet),
                        onClick = { onNavigateToAccountDetail(wallet.bankName, wallet.accountLast4, wallet.id) },
                        onOpenActions = { accountForActions = wallet },
                        onUnlinkCard = {}
                    )
                }
            }

            if (visibleBankAccounts.isNotEmpty()) {
                item(key = "banks_header") {
                    VittifySectionHeader(
                        title = stringResource(R.string.section_bank_accounts),
                        trailingContent = {
                            VittifyChip(label = visibleBankAccounts.size.toString(), variant = VittifyChipVariant.StatusTag, compact = true)
                        }
                    )
                }
                items(visibleBankAccounts, key = { "bank_${it.id}" }) { account ->
                    AccountPlatterRow(
                        account = account,
                        linkedCards = manageAccountsViewModel.getLinkedCardsForAccount(account),
                        isHidden = false,
                        isPrimary = manageAccountsViewModel.isMainAccount(account),
                        onClick = { onNavigateToAccountDetail(account.bankName, account.accountLast4, account.id) },
                        onOpenActions = { accountForActions = account },
                        onUnlinkCard = manageAccountsViewModel::unlinkCard
                    )
                }
            }

            if (uiState.orphanedCards.isNotEmpty()) {
                item(key = "orphaned_header") {
                    VittifySectionHeader(
                        title = stringResource(R.string.section_unlinked_cards),
                        trailingContent = {
                            VittifyChip(label = uiState.orphanedCards.size.toString(), variant = VittifyChipVariant.StatusTag, compact = true)
                        }
                    )
                }
                itemsIndexed(uiState.orphanedCards, key = { _, c -> "orphan_${c.id}" }) { idx, card ->
                    OrphanedCardPlatter(
                        card = card,
                        position = ListItemPosition.from(idx, uiState.orphanedCards.size),
                        onLink = { selectedCardForLink = card },
                        onDelete = { manageAccountsViewModel.deleteCard(card.id) }
                    )
                }
            }

            if (visibleCreditCards.isNotEmpty()) {
                item(key = "cc_header") {
                    VittifySectionHeader(
                        title = stringResource(R.string.section_credit_cards),
                        trailingContent = {
                            VittifyChip(label = visibleCreditCards.size.toString(), variant = VittifyChipVariant.StatusTag, compact = true)
                        }
                    )
                }
                items(visibleCreditCards, key = { "cc_${it.id}" }) { card ->
                    AccountPlatterRow(
                        account = card,
                        linkedCards = emptyList(),
                        isHidden = false,
                        isPrimary = manageAccountsViewModel.isMainAccount(card),
                        onClick = { onNavigateToAccountDetail(card.bankName, card.accountLast4, card.id) },
                        onOpenActions = { accountForActions = card },
                        onUnlinkCard = {}
                    )
                }
            }

            if (hiddenAccounts.isNotEmpty()) {
                item(key = "hidden_section") {
                    VittifyPlatter {
                        VittifyFoldableSection(
                            title = stringResource(R.string.hidden_accounts_count, hiddenAccounts.size),
                            leadingIcon = Icons.Rounded.VisibilityOff,
                            expanded = showHiddenAccounts,
                            onToggle = { showHiddenAccounts = !showHiddenAccounts }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                                hiddenAccounts.forEach { account ->
                                    AccountPlatterRow(
                                        account = account,
                                        linkedCards = if (account.isCreditCard) emptyList() else manageAccountsViewModel.getLinkedCardsForAccount(account),
                                        isHidden = true,
                                        isPrimary = manageAccountsViewModel.isMainAccount(account),
                                        onClick = { onNavigateToAccountDetail(account.bankName, account.accountLast4, account.id) },
                                        onOpenActions = { accountForActions = account },
                                        onUnlinkCard = manageAccountsViewModel::unlinkCard
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    accountForActions?.let { target ->
        val isHidden = manageAccountsViewModel.isAccountHidden(target.bankName, target.accountLast4, target.id)
        val isPrimary = manageAccountsViewModel.isMainAccount(target)
        val isPartner = com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(
            target.ownerId,
            uiState.myDeviceId,
            uiState.partnerDeviceId
        )
        val canEditTarget = com.reddy.vittify.data.sync.model.canEditOwnerRecord(
            target.ownerId,
            uiState.myDeviceId,
            uiState.partnerDeviceId,
            uiState.canEditPartnerData
        )
        val canDeleteTarget = com.reddy.vittify.data.sync.model.canDeleteOwnerRecord(
            target.ownerId,
            uiState.myDeviceId,
            uiState.partnerDeviceId,
            uiState.canDeletePartnerData
        )
        AccountActionsBottomSheet(
            account = target,
            isHidden = isHidden,
            isPrimary = isPrimary,
            isPartnerAccount = isPartner,
            canEdit = canEditTarget,
            canDelete = canDeleteTarget,
            onDismiss = { accountForActions = null },
            onSettleBill = if (target.isCreditCard && !isPartner) { { cardToSettle = target } } else null,
            onUpdateBalance = { balanceUpdateTarget = target },
            onEditAccount = { accountToEdit = target },
            onMergeAccount = { accountForMerge = target },
            onViewHistory = {
                historyAccount = target.bankName to target.accountLast4
                manageAccountsViewModel.loadBalanceHistory(target.bankName, target.accountLast4, target.ownerId)
            },
            onAuditBalance = { onNavigateToAccountAudit(target.bankName, target.accountLast4, target.id) },
            onToggleVisibility = { manageAccountsViewModel.toggleAccountVisibility(target.bankName, target.accountLast4, target.id) },
            onSetAsPrimary = { manageAccountsViewModel.setAsMainAccount(target.bankName, target.accountLast4, target.id) },
            onDeleteAccount = { accountToDelete = target }
        )
    }

    balanceUpdateTarget?.let { target ->
        VittifyNumberPadSheet(
            title = if (target.isCreditCard) stringResource(R.string.update_outstanding_title) else stringResource(R.string.update_balance),
            initialValue = target.balance.toPlainString(),
            currencyCode = target.currency,
            currencySymbol = CurrencyFormatter.getCurrencySymbol(target.currency),
            doneButtonLabel = if (target.isCreditCard) stringResource(R.string.update_outstanding_title) else stringResource(R.string.update_balance),
            tone = if (target.isCreditCard) FinancialTone.CREDIT else FinancialTone.NEUTRAL,
            onDone = { value ->
                value.toBigDecimalOrNull()?.let { newBalance ->
                    if (target.isCreditCard) {
                        manageAccountsViewModel.updateCreditCard(
                            target.bankName,
                            target.accountLast4,
                            newBalance,
                            target.creditLimit ?: BigDecimal.ZERO,
                            accountId = target.id
                        )
                    } else {
                        manageAccountsViewModel.updateAccountBalance(
                            target.bankName,
                            target.accountLast4,
                            newBalance,
                            accountId = target.id
                        )
                    }
                }
            },
            onDismissRequest = { balanceUpdateTarget = null }
        )
    }

    cardToSettle?.let { card ->
        val sourceAccounts = remember(uiState.accounts, uiState.myDeviceId, uiState.partnerDeviceId) {
            uiState.accounts.filter {
                !it.isCreditCard && !com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(
                    it.ownerId,
                    uiState.myDeviceId,
                    uiState.partnerDeviceId
                )
            }
        }
        VittifyModalBottomSheet(
            onDismissRequest = { cardToSettle = null },
            title = "Settle Credit Card Bill"
        ) {
            SettleCreditCardSheet(
                creditCard = card,
                availableSourceAccounts = sourceAccounts,
                onDismiss = { cardToSettle = null },
                onConfirmSettle = { fromAccount, amount ->
                    manageAccountsViewModel.settleCreditCardBill(
                        creditCard = card,
                        fromAccount = fromAccount,
                        amount = amount
                    )
                    cardToSettle = null
                }
            )
        }
    }

    historyAccount?.let { (bankName, last4) ->
        VittifyModalBottomSheet(
            onDismissRequest = {
                historyAccount = null
                manageAccountsViewModel.clearBalanceHistory()
            }
        ) {
            HistorySheet(
                bankName = bankName,
                accountLast4 = last4,
                balanceHistory = uiState.balanceHistory,
                onDeleteBalance = { id -> manageAccountsViewModel.deleteBalanceRecord(id, bankName, last4) },
                onUpdateBalance = { id, bal -> manageAccountsViewModel.updateBalanceRecord(id, bal, bankName, last4) }
            )
        }
    }

    accountToDelete?.let { target ->
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_account_desc),
            message = "Delete ${target.bankName} (•••• ${target.accountLast4}) and all its balance records?",
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            onConfirm = {
                manageAccountsViewModel.deleteAccount(target.bankName, target.accountLast4, accountId = target.id)
                accountToDelete = null
            },
            onDismiss = { accountToDelete = null }
        )
    }

    if (uiState.isDeletingAccount) {
        VittifyDialog(
            title = "Deleting account...",
            onDismiss = {},
            confirmLabel = "",
            dismissLabel = "",
            onConfirm = null,
            bodyContent = {
                Box(modifier = Modifier.padding(spacing.standard), contentAlignment = Alignment.Center) {
                    VittifyLoadingIndicator()
                }
            }
        )
    }

    accountToEdit?.let { editing ->
        VittifyModalBottomSheet(
            onDismissRequest = { accountToEdit = null }
        ) {
            EditAccountSheet(
                account = editing,
                allAccounts = uiState.accounts,
                defaultCurrency = defaultCurrency,
                onDismiss = { accountToEdit = null },
                onDelete = {
                    accountToDelete = editing
                    accountToEdit = null
                },
                onSave = { bankName, balance, _, iconResId, iconName, color, isCC, isWallet, limit, currency, customId ->
                    manageAccountsViewModel.editAccount(
                        oldBankName = editing.bankName,
                        accountLast4 = editing.accountLast4,
                        newBankName = bankName,
                        newBalance = balance,
                        newCreditLimit = limit,
                        isCreditCard = isCC,
                        isWallet = isWallet,
                        newIconResId = iconResId,
                        newIconName = iconName,
                        newColorHex = color,
                        newCurrency = currency,
                        newCustomId = customId,
                        accountId = editing.id
                    )
                    accountToEdit = null
                }
            )
        }
    }

    if (showAddSheet) {
        VittifyModalBottomSheet(
            onDismissRequest = { showAddSheet = false }
        ) {
            EditAccountSheet(
                allAccounts = uiState.accounts,
                defaultCurrency = defaultCurrency,
                onDismiss = { showAddSheet = false },
                onSave = { bankName, balance, last4, iconResId, iconName, color, isCC, isWallet, limit, currency, customId ->
                    manageAccountsViewModel.addAccount(
                        bankName = bankName,
                        balance = balance,
                        accountLast4 = last4,
                        iconResId = iconResId,
                        iconName = iconName,
                        colorHex = color,
                        isCreditCard = isCC,
                        isWallet = isWallet,
                        creditLimit = limit,
                        currency = currency,
                        customId = customId
                    )
                    showAddSheet = false
                }
            )
        }
    }

    if (accountForMerge != null && !showMergeBalanceOption && !showMergeManualInput && !showMergeConfirmation) {
        MergeAccountSelectionDialog(
            currentAccount = accountForMerge!!,
            allAccounts = uiState.accounts,
            onDismiss = {
                accountForMerge = null
                selectedMergeAccounts = emptyList()
                convertedMergePreview = null
            },
            onNext = { selected ->
                selectedMergeAccounts = selected
                showMergeBalanceOption = true
            }
        )
    }

    if (showMergeBalanceOption && accountForMerge != null && selectedMergeAccounts.isNotEmpty()) {
        val current = accountForMerge!!
        LaunchedEffect(current, selectedMergeAccounts) {
            convertedMergePreview = manageAccountsViewModel.previewMergedBalance(current, selectedMergeAccounts)
        }
        MergeBalanceOptionDialog(
            currentAccount = current,
            selectedAccounts = selectedMergeAccounts,
            convertedTotalBalance = convertedMergePreview,
            onDismiss = {
                showMergeBalanceOption = false
                accountForMerge = null
                selectedMergeAccounts = emptyList()
                convertedMergePreview = null
            },
            onOptionSelected = { option ->
                showMergeBalanceOption = false
                when (option) {
                    BalanceMergeOption.SUM -> {
                        // Pass null so ViewModel uses its exact FX-converted, CC-signed combined balance
                        // without inserting a fake "Merge Correction" expense/income.
                        mergeNewBalance = null
                        showMergeConfirmation = true
                    }
                    BalanceMergeOption.MANUAL -> {
                        showMergeManualInput = true
                    }
                    BalanceMergeOption.NONE -> {
                        mergeNewBalance = current.balance
                        showMergeConfirmation = true
                    }
                }
            }
        )
    }

    if (showMergeManualInput && accountForMerge != null) {
        val target = accountForMerge!!
        VittifyNumberPadSheet(
            title = stringResource(R.string.enter_merged_balance),
            initialValue = target.balance.toPlainString(),
            currencyCode = target.currency,
            currencySymbol = CurrencyFormatter.getCurrencySymbol(target.currency),
            doneButtonLabel = stringResource(R.string.confirm_balance),
            onDone = { raw ->
                raw.toBigDecimalOrNull()?.let { parsed ->
                    mergeNewBalance = parsed
                    showMergeManualInput = false
                    showMergeConfirmation = true
                }
            },
            onDismissRequest = {
                showMergeManualInput = false
                accountForMerge = null
                selectedMergeAccounts = emptyList()
                convertedMergePreview = null
            }
        )
    }

    if (accountForMerge != null && selectedMergeAccounts.isNotEmpty() && showMergeConfirmation) {
        MergeConfirmationDialog(
            onDismiss = {
                showMergeConfirmation = false
                accountForMerge = null
                selectedMergeAccounts = emptyList()
                mergeNewBalance = null
                convertedMergePreview = null
            },
            onConfirm = {
                manageAccountsViewModel.mergeAccounts(
                    targetAccount = accountForMerge!!,
                    sourceAccounts = selectedMergeAccounts,
                    newBalance = mergeNewBalance
                )
                showMergeConfirmation = false
                accountForMerge = null
                selectedMergeAccounts = emptyList()
                mergeNewBalance = null
                convertedMergePreview = null
            }
        )
    }

    selectedCardForLink?.let { card ->
        val matchingAccounts = remember(uiState.accounts, card) {
            allRegularAccounts.filter { it.bankName == card.bankName }.ifEmpty { allRegularAccounts }
        }
        val options = remember(matchingAccounts, context) {
            matchingAccounts.map { account ->
                VittifySelectionOption(
                    key = account.id,
                    title = "${account.bankName} ••${account.accountLast4}",
                    trailingText = MoneyFormatter.format(account.balance, account.currency).formattedFull,
                    iconSpec = resolveAccountIconSpec(
                        context = context,
                        bankName = account.bankName,
                        iconResId = account.iconResId,
                        iconName = account.iconName,
                        isCreditCard = false
                    ),
                    badgeTone = VittifyBadgeTone.BLUE
                )
            }.toImmutableList()
        }
        VittifySelectionBottomSheet(
            title = stringResource(R.string.link_card_title),
            subtitle = "${card.bankName} ••${card.cardLast4}",
            options = options,
            selectedKeys = persistentSetOf(),
            emptySearchTitle = stringResource(R.string.no_accounts_found_link, card.bankName),
            emptySearchMessage = stringResource(R.string.add_account_prompt),
            onSingleSelect = { selectedAccountId ->
                scope.launch {
                    val pickedAcc = matchingAccounts.find { it.id == selectedAccountId }
                    if (pickedAcc != null) {
                        manageAccountsViewModel.linkCardToAccount(card.id, pickedAcc.accountLast4, pickedAcc.id)
                    }
                    selectedCardForLink = null
                }
            },
            onDismiss = { selectedCardForLink = null }
        )
    }
}

@Composable
private fun AccountPlatterRow(
    account: AccountBalanceEntity,
    linkedCards: List<CardEntity>,
    isHidden: Boolean,
    isPrimary: Boolean,
    onClick: () -> Unit,
    onOpenActions: () -> Unit,
    onUnlinkCard: (Long) -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val model = remember(account, isPrimary, isHidden, context) {
        mapAccountToCardModel(
            context = context,
            account = account,
            isPrimary = isPrimary,
            isHidden = isHidden
        )
    }

    VittifyAccountCard(
        model = model,
        isCompactCarouselTile = false,
        onClick = onClick,
        onLongClick = onOpenActions,
        onMoreClick = onOpenActions,
        moreContentDescription = stringResource(R.string.more_options_desc),
        footerContent = if (linkedCards.isNotEmpty()) {
            {
                VittifyHorizontalDivider()
                Text(
                    text = stringResource(R.string.linked_cards_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing.tight)
                )
                linkedCards.forEachIndexed { cardIndex, card ->
                    VittifyListItem(
                        position = ListItemPosition.from(cardIndex, linkedCards.size),
                        headline = {
                            Text(
                                text = "•••• ${card.cardLast4}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        supporting = if (!card.isActive) {
                            {
                                Text(
                                    text = stringResource(R.string.label_inactive),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        } else null,
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CreditCard),
                                tone = VittifyBadgeTone.NEUTRAL
                            )
                        },
                        trailing = {
                            VittifyIconButton(
                                icon = Icons.Rounded.LinkOff,
                                contentDescription = stringResource(R.string.unlink_card_desc),
                                onClick = { onUnlinkCard(card.id) },
                                variant = VittifyIconButtonVariant.Standard,
                                compactWidth = true
                            )
                        }
                    )
                }
            }
        } else null
    )
}

@Composable
private fun OrphanedCardPlatter(
    card: CardEntity,
    position: ListItemPosition,
    onLink: () -> Unit,
    onDelete: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    var expandedMenu by remember { mutableStateOf(false) }

    VittifyPlatter(shape = VittifyTheme.shapes.forListPosition(position)) {
        VittifyListItem(
            headline = {
                Text(
                    text = "${card.bankName} ••${card.cardLast4}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            supporting = {
                val cardKind = if (card.cardType == CardType.CREDIT) {
                    stringResource(R.string.credit_card)
                } else {
                    stringResource(R.string.debit_card)
                }
                val balText = card.lastBalance?.let {
                    " · ${stringResource(R.string.last_balance, CurrencyFormatter.formatCurrency(it, card.currency))}"
                }.orEmpty()
                Text(
                    text = "$cardKind$balText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leading = {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CreditCard),
                    tone = VittifyBadgeTone.ORANGE
                )
            },
            trailing = {
                Box {
                    VittifyIconButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(R.string.more_options_desc),
                        onClick = { expandedMenu = true },
                        variant = VittifyIconButtonVariant.Tonal,
                        compactWidth = true
                    )
                    val linkLabel = stringResource(R.string.link_to_account)
                    val deleteLabel = stringResource(R.string.action_delete)
                    VittifyDropdownMenu(
                        expanded = expandedMenu,
                        onDismissRequest = { expandedMenu = false }
                    ) {
                        VittifyDropdownMenuList(
                            actions = persistentListOf(
                                VittifyMenuAction(
                                    text = linkLabel,
                                    icon = Icons.Rounded.Link,
                                    onClick = onLink
                                ),
                                VittifyMenuAction(
                                    text = deleteLabel,
                                    icon = Icons.Rounded.DeleteOutline,
                                    isDestructive = true,
                                    onClick = onDelete
                                )
                            ),
                            onDismiss = { expandedMenu = false }
                        )
                    }
                }
            },
            contentPadding = PaddingValues(vertical = spacing.micro)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountActionsBottomSheet(
    account: AccountBalanceEntity,
    isHidden: Boolean,
    isPrimary: Boolean,
    isPartnerAccount: Boolean = false,
    canEdit: Boolean = true,
    canDelete: Boolean = true,
    onDismiss: () -> Unit,
    onSettleBill: (() -> Unit)?,
    onUpdateBalance: () -> Unit,
    onEditAccount: () -> Unit,
    onMergeAccount: () -> Unit,
    onViewHistory: () -> Unit,
    onAuditBalance: () -> Unit,
    onToggleVisibility: () -> Unit,
    onSetAsPrimary: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val deleteLabel = stringResource(R.string.delete)
    val actions = remember(
        account.id,
        isHidden,
        isPrimary,
        isPartnerAccount,
        canEdit,
        canDelete,
        onSettleBill != null,
        deleteLabel
    ) {
        buildList {
            if (onSettleBill != null && canEdit) {
                add(
                    VittifyMenuAction(
                        text = "Settle Bill",
                        icon = Icons.Rounded.SwapHoriz,
                        trailingIcon = Icons.Rounded.ChevronRight,
                        onClick = onSettleBill
                    )
                )
            }
            if (canEdit) {
                add(
                    VittifyMenuAction(
                        text = "Update Balance",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        trailingIcon = Icons.Rounded.ChevronRight,
                        onClick = onUpdateBalance
                    )
                )
                add(
                    VittifyMenuAction(
                        text = "Edit Details",
                        icon = Icons.Rounded.Edit,
                        trailingIcon = Icons.Rounded.ChevronRight,
                        onClick = onEditAccount
                    )
                )
                if (!isPartnerAccount) {
                    add(
                        VittifyMenuAction(
                            text = "Merge Account",
                            icon = Icons.AutoMirrored.Rounded.CallMerge,
                            trailingIcon = Icons.Rounded.ChevronRight,
                            onClick = onMergeAccount
                        )
                    )
                }
            }
            add(
                VittifyMenuAction(
                    text = "History",
                    icon = Icons.Rounded.History,
                    trailingIcon = Icons.Rounded.ChevronRight,
                    onClick = onViewHistory
                )
            )
            add(
                VittifyMenuAction(
                    text = "Audit Balance",
                    icon = Icons.AutoMirrored.Rounded.FactCheck,
                    trailingIcon = Icons.Rounded.ChevronRight,
                    onClick = onAuditBalance
                )
            )
            add(
                VittifyMenuAction(
                    text = if (isHidden) "Show Account" else "Hide Account",
                    icon = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    trailingIcon = Icons.Rounded.ChevronRight,
                    onClick = onToggleVisibility
                )
            )
            if (!isPrimary && !isPartnerAccount) {
                add(
                    VittifyMenuAction(
                        text = "Set as Primary",
                        icon = Icons.Rounded.Star,
                        trailingIcon = Icons.Rounded.ChevronRight,
                        onClick = onSetAsPrimary
                    )
                )
            }
            if (canDelete) {
                add(
                    VittifyMenuAction(
                        text = deleteLabel,
                        icon = Icons.Rounded.DeleteOutline,
                        trailingIcon = Icons.Rounded.ChevronRight,
                        isDestructive = true,
                        onClick = onDeleteAccount
                    )
                )
            }
        }.toImmutableList()
    }

    VittifyActionSheet(
        title = account.bankName,
        subtitle = if (account.isWallet) "Wallet" else "•••• ${account.accountLast4}",
        actions = actions,
        onDismissRequest = onDismiss
    )
}

@Composable
private fun SettleCreditCardSheet(
    creditCard: AccountBalanceEntity,
    availableSourceAccounts: List<AccountBalanceEntity>,
    onDismiss: () -> Unit,
    onConfirmSettle: (fromAccount: AccountBalanceEntity, amount: BigDecimal) -> Unit
) {
    val spacing = VittifyTheme.spacing
    var selectedFromAccount by remember { mutableStateOf(availableSourceAccounts.firstOrNull()) }
    var amountText by remember { mutableStateOf(creditCard.balance.toPlainString()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.standard, vertical = spacing.tight),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        VittifyPlatter(
            containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = creditCard.bankName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "•••• ${creditCard.accountLast4}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Outstanding",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VittifyMoneyText(
                        money = MoneyFormatter.format(creditCard.balance, creditCard.currency, FinancialTone.CREDIT),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        showDirection = false
                    )
                }
            }
        }

        VittifySectionHeader(title = "Pay From Account")

        if (availableSourceAccounts.isEmpty()) {
            VittifyInlineBanner(
                message = "No available bank accounts to pay from.",
                tone = VittifyBannerTone.Error
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.tight)) {
                items(availableSourceAccounts, key = { it.id }) { account ->
                    val isSelected = selectedFromAccount?.id == account.id
                    VittifyChip(
                        label = "${account.bankName} (${CurrencyFormatter.formatCurrency(account.balance, account.currency)})",
                        variant = VittifyChipVariant.Filter,
                        selected = isSelected,
                        onClick = { selectedFromAccount = account }
                    )
                }
            }
        }

        VittifyTextField(
            value = amountText,
            onValueChange = { input ->
                if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                    amountText = input
                    errorMessage = null
                }
            },
            label = "Settlement Amount (${creditCard.currency})",
            isRequired = true,
            errorText = errorMessage,
            trailingContent = {
                VittifyButton(
                    text = "Full Bill",
                    onClick = { amountText = creditCard.balance.toPlainString() },
                    variant = VittifyButtonVariant.Text,
                    size = VittifyButtonSize.Compact
                )
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            VittifyButton(
                text = stringResource(R.string.cancel),
                onClick = onDismiss,
                variant = VittifyButtonVariant.Tonal,
                modifier = Modifier.weight(1f)
            )
            VittifyButton(
                text = "Settle Bill",
                onClick = {
                    val fromAcc = selectedFromAccount
                    val amt = amountText.toBigDecimalOrNull()
                    if (fromAcc == null) {
                        errorMessage = "Please select a source account"
                    } else if (amt == null || amt <= BigDecimal.ZERO) {
                        errorMessage = "Please enter a valid amount"
                    } else {
                        onConfirmSettle(fromAcc, amt)
                    }
                },
                state = if (selectedFromAccount != null && amountText.isNotBlank()) {
                    VittifyButtonState.Default
                } else {
                    VittifyButtonState.Disabled
                },
                variant = VittifyButtonVariant.Primary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(spacing.standard))
    }
}
