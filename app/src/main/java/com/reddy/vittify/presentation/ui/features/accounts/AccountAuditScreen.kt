package com.reddy.vittify.presentation.ui.features.accounts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyChartCardSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionTotalsSkeleton
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountAuditScreen(
    bankName: String,
    accountLast4: String,
    accountId: String? = null,
    onNavigateBack: () -> Unit,
    onTransactionClick: (Long) -> Unit = {},
    viewModel: AccountAuditViewModel = hiltViewModel()
) {
    val spacing = VittifyTheme.spacing
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()

    LaunchedEffect(accountId, bankName, accountLast4) {
        viewModel.runAudit(accountId = accountId, bankName = bankName, accountLast4 = accountLast4)
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    VittifyScreenScaffold(
        scrollBehavior = scrollBehavior,
        bottomPadding = spacing.none,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        isLoading = uiState.isLoading,
        loadingContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.standard, vertical = spacing.standard),
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                VittifyTransactionTotalsSkeleton()
                VittifyChartCardSkeleton()
            }
        },
        topBar = {
            VittifyTopAppBar(
                scrollBehavior = scrollBehavior,
                mode = VittifyTopBarMode.CollapsingLarge(
                    title = "Balance Audit",
                    onBackClick = onNavigateBack,
                    actions = {
                        VittifyIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Recalculate Balances",
                            onClick = { viewModel.recalculateBalances() },
                            variant = VittifyIconButtonVariant.Standard
                        )
                    }
                )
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
                bottom = innerPadding.calculateBottomPadding() + spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            item(key = "header") {
                AuditAccountHeader(
                    bankName = uiState.bankName,
                    accountLast4 = uiState.accountLast4,
                    transactionCount = uiState.transactionCount,
                    isCreditCard = uiState.isCreditCard
                )
            }

            item(key = "health") {
                val absDiscrepancy = uiState.discrepancy.abs()
                val hasDiscrepancy = uiState.discrepancy.abs() >= BigDecimal("0.01")
                val hasMissingFlags = uiState.flaggedMissingCount > 0
                val title = when {
                    uiState.isHealthy -> "Account Healthy"
                    hasDiscrepancy -> "Balance Discrepancy Found"
                    hasMissingFlags -> "${uiState.flaggedMissingCount} Balance Mismatch(es) Flagged"
                    else -> "Review Recommended"
                }
                val message = when {
                    uiState.isHealthy -> if (uiState.isCreditCard) {
                        "Transactions align with your current outstanding balance."
                    } else {
                        "Transactions align with your current account balance."
                    }
                    hasDiscrepancy -> {
                        val verb = if (uiState.discrepancy > BigDecimal.ZERO) "higher" else "lower"
                        val balanceKind = if (uiState.isCreditCard) "debt" else "balance"
                        "Expected $balanceKind is ${CurrencyFormatter.formatCurrency(absDiscrepancy, uiState.currency)} $verb than recorded."
                    }
                    hasMissingFlags -> "Looks like some transactions are missing before ${uiState.flaggedMissingCount} SMS-verified transaction(s) in the ledger below."
                    else -> "Check the audit details below."
                }
                VittifyInlineBanner(
                    title = title,
                    message = message,
                    tone = if (uiState.isHealthy) VittifyBannerTone.Success else VittifyBannerTone.Warning
                )
            }

            item(key = "breakdown_header") {
                VittifySectionHeader(title = "Balance Breakdown")
            }

            item(key = "breakdown_card") {
                AuditBreakdownPlatter(uiState = uiState)
            }

            if (uiState.duplicateSuspects.isNotEmpty()) {
                item(key = "duplicates_header") {
                    VittifySectionHeader(
                        title = "Suspected Duplicates",
                        trailingContent = {
                            VittifyChip(
                                label = uiState.duplicateSuspects.size.toString(),
                                variant = VittifyChipVariant.StatusTag,
                                compact = true
                            )
                        }
                    )
                }

                items(
                    items = uiState.duplicateSuspects,
                    key = { it.transactions.first().id }
                ) { group ->
                    AuditDuplicateGroupPlatter(
                        group = group,
                        currency = uiState.currency,
                        onDeleteTransaction = viewModel::deleteDuplicateTransaction,
                        onKeepTransaction = viewModel::markDuplicateDismissed,
                        onKeepAll = { viewModel.markGroupAsNotDuplicate(group) }
                    )
                }
            }

            item(key = "actions_header") {
                val hasDiscrepancy = uiState.discrepancy.abs() >= BigDecimal("0.01")
                VittifySectionHeader(
                    title = if (hasDiscrepancy || uiState.duplicateSuspects.isNotEmpty()) "Fix Actions" else "Actions"
                )
            }

            item(key = "actions_card") {
                val hasDiscrepancy = uiState.discrepancy.abs() >= BigDecimal("0.01")
                VittifyPlatter {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                        if (hasDiscrepancy) {
                            VittifyButton(
                                text = "Add Balance Adjustment (${CurrencyFormatter.formatCurrency(uiState.discrepancy.abs(), uiState.currency)})",
                                onClick = { viewModel.fixDiscrepancyWithCorrection() },
                                leadingIcon = Icons.Rounded.Build,
                                variant = VittifyButtonVariant.Primary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        VittifyButton(
                            text = "Recalculate Account Balances",
                            onClick = { viewModel.recalculateBalances() },
                            leadingIcon = Icons.Rounded.Refresh,
                            variant = if (hasDiscrepancy) VittifyButtonVariant.Tonal else VittifyButtonVariant.Primary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (uiState.ledgerRows.isNotEmpty()) {
                item(key = "ledger") {
                    AuditStatementLedger(
                        ledgerRows = uiState.ledgerRows,
                        currency = uiState.currency,
                        isCreditCard = uiState.isCreditCard,
                        flaggedMissingCount = uiState.flaggedMissingCount,
                        onTransactionClick = onTransactionClick,
                        onDeleteTransaction = viewModel::deleteTransaction
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditAccountHeader(
    bankName: String,
    accountLast4: String,
    transactionCount: Int,
    isCreditCard: Boolean
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    VittifyPlatter {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(
                    if (isCreditCard) Icons.Rounded.CreditCard else Icons.Rounded.AccountBalance
                ),
                tone = if (isCreditCard) VittifyBadgeTone.ORANGE else VittifyBadgeTone.BLUE,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = sizes.categoryBadge,
                iconSize = sizes.iconLg
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bankName.ifBlank { "Account" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${if (isCreditCard) "Credit Card" else "Bank Account"} ••$accountLast4",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            VittifyChip(
                label = "$transactionCount txns",
                variant = VittifyChipVariant.StatusTag,
                compact = true
            )
        }
    }
}

@Composable
private fun AuditBreakdownPlatter(uiState: AccountAuditUiState) {
    val spacing = VittifyTheme.spacing
    val colors = VittifyTheme.colors

    VittifyPlatter {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            AuditBreakdownRow(
                label = if (uiState.isCreditCard) "Starting Debt" else "Starting Balance",
                amount = uiState.initialBalance,
                currency = uiState.currency
            )
            VittifyHorizontalDivider()
            AuditBreakdownRow(
                label = if (uiState.isCreditCard) "Total Spends" else "Total Income",
                amount = if (uiState.isCreditCard) uiState.totalExpenses else uiState.totalIncome,
                currency = uiState.currency,
                tone = if (uiState.isCreditCard) FinancialTone.EXPENSE else FinancialTone.INCOME,
                explicitSign = "+"
            )
            AuditBreakdownRow(
                label = if (uiState.isCreditCard) "Total Payments" else "Total Expenses",
                amount = if (uiState.isCreditCard) uiState.totalIncome else uiState.totalExpenses,
                currency = uiState.currency,
                tone = if (uiState.isCreditCard) FinancialTone.INCOME else FinancialTone.EXPENSE,
                explicitSign = "-"
            )
            if (uiState.totalTransfersIn > BigDecimal.ZERO) {
                AuditBreakdownRow(
                    label = "Transfers In",
                    amount = uiState.totalTransfersIn,
                    currency = uiState.currency,
                    tone = FinancialTone.TRANSFER,
                    explicitSign = if (uiState.isCreditCard) "-" else "+"
                )
            }
            if (uiState.totalTransfersOut > BigDecimal.ZERO) {
                AuditBreakdownRow(
                    label = "Transfers Out",
                    amount = uiState.totalTransfersOut,
                    currency = uiState.currency,
                    tone = FinancialTone.TRANSFER,
                    explicitSign = if (uiState.isCreditCard) "+" else "-"
                )
            }
            VittifyHorizontalDivider()
            AuditBreakdownRow(
                label = if (uiState.isCreditCard) "Expected Debt" else "Expected Balance",
                amount = uiState.expectedBalance,
                currency = uiState.currency,
                emphasized = true
            )
            AuditBreakdownRow(
                label = if (uiState.isCreditCard) "Actual Debt" else "Current Balance",
                amount = uiState.currentBalance,
                currency = uiState.currency,
                emphasized = true,
                colorOverride = MaterialTheme.colorScheme.primary
            )
            if (uiState.isCreditCard && uiState.creditLimit != null && uiState.creditLimit > BigDecimal.ZERO) {
                VittifyHorizontalDivider()
                AuditBreakdownRow(
                    label = "Card Limit",
                    amount = uiState.creditLimit,
                    currency = uiState.currency
                )
                AuditBreakdownRow(
                    label = "Actual Available Limit",
                    amount = uiState.creditLimit - uiState.currentBalance,
                    currency = uiState.currency,
                    emphasized = true,
                    colorOverride = MaterialTheme.colorScheme.primary
                )
            }
            if (uiState.discrepancy.compareTo(BigDecimal.ZERO) != 0) {
                VittifyHorizontalDivider()
                AuditBreakdownRow(
                    label = "Discrepancy",
                    amount = uiState.discrepancy,
                    currency = uiState.currency,
                    emphasized = true,
                    colorOverride = colors.expense
                )
            }
        }
    }
}

@Composable
private fun AuditBreakdownRow(
    label: String,
    amount: BigDecimal,
    currency: String,
    tone: FinancialTone = FinancialTone.NEUTRAL,
    explicitSign: String? = null,
    emphasized: Boolean = false,
    colorOverride: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasized) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
        VittifyMoneyText(
            money = MoneyFormatter.format(
                amount = amount,
                currencyCode = currency,
                tone = tone,
                showDirection = explicitSign != null,
                explicitSign = explicitSign
            ),
            style = if (emphasized) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.SemiBold,
            showDirection = explicitSign != null,
            colorOverride = colorOverride
        )
    }
}

@Composable
private fun AuditDuplicateGroupPlatter(
    group: DuplicateGroup,
    currency: String,
    onDeleteTransaction: (Long) -> Unit,
    onKeepTransaction: (Long) -> Unit,
    onKeepAll: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val colors = VittifyTheme.colors

    VittifyPlatter(
        containerColor = VittifyTheme.platterColor(colors.warningContainer.copy(alpha = 0.35f))
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.merchantName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${group.transactions.size} identical transactions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VittifyMoneyText(
                    money = MoneyFormatter.format(group.amount, currency, tone = FinancialTone.EXPENSE),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    showDirection = false,
                    colorOverride = colors.warning
                )
            }

            VittifyHorizontalDivider()

            group.transactions.forEachIndexed { index, transaction ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = transaction.dateTime.toLocalDate().toString(),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "${transaction.dateTime.toLocalTime().toString().take(5)} · ${transaction.transactionType.name.lowercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (index > 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.micro)) {
                            VittifyIconButton(
                                icon = Icons.Rounded.Check,
                                contentDescription = "Mark as not duplicate",
                                onClick = { onKeepTransaction(transaction.id) },
                                tintOverride = MaterialTheme.colorScheme.primary,
                                compactWidth = true
                            )
                            VittifyIconButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove duplicate",
                                onClick = { onDeleteTransaction(transaction.id) },
                                tintOverride = MaterialTheme.colorScheme.error,
                                compactWidth = true
                            )
                        }
                    }
                }
                if (index < group.transactions.lastIndex) {
                    VittifyHorizontalDivider()
                }
            }

            VittifyButton(
                text = "Keep All (Not Duplicate)",
                onClick = onKeepAll,
                leadingIcon = Icons.Rounded.CheckCircle,
                variant = VittifyButtonVariant.Tonal,
                size = VittifyButtonSize.Medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AuditStatementLedger(
    ledgerRows: List<LedgerRow>,
    currency: String,
    isCreditCard: Boolean,
    flaggedMissingCount: Int,
    onTransactionClick: (Long) -> Unit,
    onDeleteTransaction: (Long) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val colors = VittifyTheme.colors
    var expanded by rememberSaveable { mutableStateOf(flaggedMissingCount > 0) }
    LaunchedEffect(flaggedMissingCount) {
        if (flaggedMissingCount > 0) expanded = true
    }

    VittifyPlatter {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Transaction Ledger",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${ledgerRows.size} entries · Tap to ${if (expanded) "collapse" else "view running statement"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VittifyIconButton(
                    icon = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse ledger" else "Expand ledger",
                    onClick = { expanded = !expanded },
                    variant = VittifyIconButtonVariant.Tonal,
                    compactWidth = true
                )
            }

            if (expanded) {
                val hScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(hScroll)
                ) {
                    Row(
                        modifier = Modifier
                            .width(sizes.maxContentWidth)
                            .padding(vertical = spacing.micro),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("#", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(sizes.iconXl))
                        Text("Transaction", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(if (isCreditCard) "Spent" else "Paid", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.expense, modifier = Modifier.width(sizes.avatarLg), textAlign = TextAlign.End)
                        Text(if (isCreditCard) "Repaid" else "Income", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.income, modifier = Modifier.width(sizes.avatarLg), textAlign = TextAlign.End)
                        Text("Balance", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(sizes.emptyIllustration), textAlign = TextAlign.End)
                        Box(modifier = Modifier.width(sizes.minTouchTarget))
                    }
                    VittifyHorizontalDivider()
                    ledgerRows.forEachIndexed { idx, row ->
                        val tx = row.transaction
                        val typeLabel = when (tx.transactionType) {
                            TransactionType.INITIAL_BALANCE -> "Initial Balance"
                            TransactionType.INCOME -> "Income"
                            TransactionType.EXPENSE -> "Expense"
                            TransactionType.TRANSFER -> if (row.income != null) "Transfer In" else "Transfer Out"
                            TransactionType.CREDIT -> "Credit"
                            TransactionType.INVESTMENT -> "Investment"
                            else -> tx.transactionType.name
                        }
                        Row(
                            modifier = Modifier
                                .width(sizes.maxContentWidth)
                                .clickable { onTransactionClick(tx.id) }
                                .padding(vertical = spacing.micro),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${row.rowNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(sizes.iconXl))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.merchantName.ifBlank { "Unknown" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${tx.dateTime.toLocalDate()} · $typeLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            Text(
                                text = row.paid?.let { CurrencyFormatter.formatCurrency(it, currency) } ?: "-",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (row.paid != null) colors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(sizes.avatarLg),
                                textAlign = TextAlign.End,
                                maxLines = 1
                            )
                            Text(
                                text = row.income?.let { CurrencyFormatter.formatCurrency(it, currency) } ?: "-",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (row.income != null) colors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(sizes.avatarLg),
                                textAlign = TextAlign.End,
                                maxLines = 1
                            )
                            Text(
                                text = CurrencyFormatter.formatCurrency(row.balance, currency),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(sizes.emptyIllustration),
                                textAlign = TextAlign.End,
                                maxLines = 1
                            )
                            VittifyIconButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete transaction",
                                tintOverride = MaterialTheme.colorScheme.error,
                                onClick = { onDeleteTransaction(tx.id) },
                                compactWidth = true
                            )
                        }
                        if (row.hasMissingTransactionsBefore) {
                            Row(
                                modifier = Modifier
                                    .width(sizes.maxContentWidth)
                                    .padding(start = sizes.iconXl, bottom = spacing.micro),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = colors.credit,
                                    modifier = Modifier.width(sizes.iconSm)
                                )
                                val smsBal = row.balanceAfterSnapshot?.let { CurrencyFormatter.formatCurrency(it, currency) } ?: ""
                                val calcBal = CurrencyFormatter.formatCurrency(row.balance, currency)
                                Column {
                                    Text(
                                        text = "Looks like some transactions are missing before this transaction",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.credit
                                    )
                                    Text(
                                        text = "Calculated: $calcBal · Bank balance after: $smsBal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (idx < ledgerRows.lastIndex) {
                            VittifyHorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
