package com.reddy.vittify.presentation.ui.features.settings.importwizard.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.data.backup.importwizard.ImportAccountItem
import com.reddy.vittify.data.backup.importwizard.ImportTransactionItem
import com.reddy.vittify.data.backup.importwizard.RangeSelectionTracker
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuItem
import com.reddy.vittify.presentation.ui.features.settings.importwizard.components.SelectionActionBar
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import java.time.format.DateTimeFormatter

private val TXN_PREVIEW_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy")

@Composable
fun TransactionsPreviewStep(
    transactions: List<ImportTransactionItem>,
    accounts: List<ImportAccountItem>,
    rangeTracker: RangeSelectionTracker,
    hasUnmappedTransactions: Boolean,
    unmappedTransactionsCount: Int,
    onToggleTransaction: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onApplyRange: () -> Unit,
    onMapAccount: (index: Int, accountId: String) -> Unit,
    onBulkMapUnmapped: (accountId: String) -> Unit,
    onMapToAccount: (index: Int, toAccountId: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    var bulkDropdownExpanded by remember { mutableStateOf(false) }
    val selectedCount = remember(transactions) { transactions.count { it.isSelected } }
    val accountMap = remember(accounts) { accounts.associateBy { it.id } }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.standard, vertical = spacing.micro),
            verticalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            Text(
                text = "Preview Transactions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Review transactions and tap the account chip to map them.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(modifier = Modifier.padding(horizontal = spacing.standard)) {
            SelectionActionBar(
                totalCount = transactions.size,
                selectedCount = selectedCount,
                rangeTracker = rangeTracker,
                onSelectAll = onSelectAll,
                onDeselectAll = onDeselectAll,
                onApplyRange = onApplyRange
            )
        }

        if (hasUnmappedTransactions && accounts.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(horizontal = spacing.standard),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifyInlineBanner(
                    message = "$unmappedTransactionsCount transactions need an account",
                    tone = VittifyBannerTone.Error,
                    actions = {
                        Box {
                            VittifyButton(
                                text = "Assign All",
                                variant = VittifyButtonVariant.Tonal,
                                size = VittifyButtonSize.Compact,
                                leadingIcon = Icons.Rounded.AccountBalance,
                                trailingIcon = Icons.Rounded.ArrowDropDown,
                                onClick = { bulkDropdownExpanded = true }
                            )
                            VittifyDropdownMenu(
                                expanded = bulkDropdownExpanded,
                                onDismissRequest = { bulkDropdownExpanded = false }
                            ) {
                                accounts.forEachIndexed { idx, acc ->
                                    VittifyDropdownMenuItem(
                                        text = acc.displayTitle,
                                        leadingIcon = Icons.Rounded.AccountBalance,
                                        position = ListItemPosition.from(idx, accounts.size),
                                        onClick = {
                                            onBulkMapUnmapped(acc.id)
                                            bulkDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
            contentPadding = PaddingValues(horizontal = spacing.standard, vertical = spacing.micro)
        ) {
            itemsIndexed(transactions, key = { index, txn -> "${index}_${txn.merchantName}_${txn.dateTime}" }) { index, txn ->
                val mappedAccount = txn.mappedAccountId?.let { accountMap[it] }
                val mappedToAccount = txn.mappedToAccountId?.let { accountMap[it] }

                TransactionPreviewListItem(
                    transaction = txn,
                    mappedAccount = mappedAccount,
                    mappedToAccount = mappedToAccount,
                    accounts = accounts,
                    position = ListItemPosition.from(index, transactions.size),
                    onToggle = { onToggleTransaction(index) },
                    onMapAccount = { accountId -> onMapAccount(index, accountId) },
                    onMapToAccount = { toAccountId -> onMapToAccount(index, toAccountId) }
                )
            }
        }
    }
}

@Composable
private fun TransactionPreviewListItem(
    transaction: ImportTransactionItem,
    mappedAccount: ImportAccountItem?,
    mappedToAccount: ImportAccountItem?,
    accounts: List<ImportAccountItem>,
    position: ListItemPosition,
    onToggle: () -> Unit,
    onMapAccount: (String) -> Unit,
    onMapToAccount: (String) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val semanticColors = VittifyTheme.colors

    var accountDropdownExpanded by remember { mutableStateOf(false) }
    var toAccountDropdownExpanded by remember { mutableStateOf(false) }

    val isTransfer = transaction.transactionType == TransactionType.TRANSFER
    val isIncome = transaction.transactionType == TransactionType.INCOME

    val amountColor = when {
        isTransfer -> semanticColors.transfer
        isIncome -> semanticColors.income
        else -> semanticColors.expense
    }
    val prefix = when {
        isTransfer -> "⇄ "
        isIncome -> "↑ "
        else -> "↓ "
    }

    val amountDisplay = remember(transaction) {
        if (isTransfer && transaction.targetAmount != null &&
            transaction.targetCurrency != null &&
            !transaction.targetCurrency.equals(transaction.currency, ignoreCase = true)
        ) {
            "${CurrencyFormatter.formatCurrency(transaction.amount, transaction.currency)} → ${
                CurrencyFormatter.formatCurrency(transaction.targetAmount, transaction.targetCurrency)
            }"
        } else {
            prefix + CurrencyFormatter.formatCurrency(transaction.amount, transaction.currency)
        }
    }

    VittifyListItem(
        position = position,
        isHighlighted = transaction.isSelected,
        onClick = onToggle,
        leading = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifyCheckbox(
                    checked = transaction.isSelected,
                    onCheckedChange = { onToggle() }
                )
                if (isTransfer) {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.SwapHoriz),
                        tone = VittifyBadgeTone.PURPLE,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.categoryBadge
                    )
                } else {
                    val context = LocalContext.current
                    val iconSpec = remember(transaction.merchantName, transaction.categoryName, transaction.subcategoryName) {
                        IconProvider.getIconForTransaction(
                            context = context,
                            merchantName = transaction.merchantName,
                            category = transaction.categoryName,
                            subcategory = transaction.subcategoryName
                        ).toVittifyIconSpec()
                    }
                    VittifyCategoryBadge(
                        iconSpec = iconSpec,
                        tone = if (isIncome) VittifyBadgeTone.GREEN else VittifyBadgeTone.RED,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.categoryBadge
                    )
                }
            }
        },
        headline = {
            Text(
                text = transaction.merchantName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    Text(
                        text = transaction.dateTime.format(TXN_PREVIEW_DATE_FORMATTER),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = transaction.categoryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isTransfer) semanticColors.transfer else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                if (isTransfer) {
                    val fromTitle = mappedAccount?.displayTitle ?: (transaction.originalBankName ?: "From")
                    val toTitle = mappedToAccount?.displayTitle ?: (transaction.toBankName ?: "To")

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                    ) {
                        Box(modifier = Modifier.weight(1f, fill = false)) {
                            VittifyChip(
                                label = fromTitle,
                                selected = mappedAccount != null,
                                accentColor = if (mappedAccount != null) semanticColors.transfer else MaterialTheme.colorScheme.error,
                                trailingIcon = Icons.Rounded.ArrowDropDown,
                                compact = true,
                                onClick = { accountDropdownExpanded = true }
                            )
                            AccountPickerDropdown(
                                expanded = accountDropdownExpanded,
                                accounts = accounts,
                                selectedId = transaction.mappedAccountId,
                                onDismiss = { accountDropdownExpanded = false },
                                onSelect = {
                                    onMapAccount(it)
                                    accountDropdownExpanded = false
                                }
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconXs),
                            tint = semanticColors.transfer
                        )

                        Box(modifier = Modifier.weight(1f, fill = false)) {
                            VittifyChip(
                                label = toTitle,
                                selected = mappedToAccount != null,
                                accentColor = if (mappedToAccount != null) semanticColors.transfer else MaterialTheme.colorScheme.error,
                                trailingIcon = Icons.Rounded.ArrowDropDown,
                                compact = true,
                                onClick = { toAccountDropdownExpanded = true }
                            )
                            AccountPickerDropdown(
                                expanded = toAccountDropdownExpanded,
                                accounts = accounts,
                                selectedId = transaction.mappedToAccountId,
                                onDismiss = { toAccountDropdownExpanded = false },
                                onSelect = {
                                    onMapToAccount(it)
                                    toAccountDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        trailing = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                Text(
                    text = amountDisplay,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )

                if (!isTransfer) {
                    Box {
                        val chipLabel = mappedAccount?.accountLast4?.takeIf { it.isNotBlank() }?.let { "•••• $it" }
                            ?: (mappedAccount?.displayTitle ?: "Select Account")
                        VittifyChip(
                            label = chipLabel,
                            selected = mappedAccount != null,
                            variant = VittifyChipVariant.StatusTag,
                            accentColor = if (mappedAccount != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            trailingIcon = Icons.Rounded.ArrowDropDown,
                            compact = true,
                            onClick = { accountDropdownExpanded = true }
                        )
                        AccountPickerDropdown(
                            expanded = accountDropdownExpanded,
                            accounts = accounts,
                            selectedId = transaction.mappedAccountId,
                            onDismiss = { accountDropdownExpanded = false },
                            onSelect = {
                                onMapAccount(it)
                                accountDropdownExpanded = false
                            }
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun AccountPickerDropdown(
    expanded: Boolean,
    accounts: List<ImportAccountItem>,
    selectedId: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    VittifyDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        accounts.forEachIndexed { idx, acc ->
            val isSelected = acc.id == selectedId
            VittifyDropdownMenuItem(
                text = acc.displayTitle,
                leadingIcon = if (isSelected) Icons.Rounded.Check else Icons.Rounded.AccountBalance,
                position = ListItemPosition.from(idx, accounts.size),
                onClick = { onSelect(acc.id) }
            )
        }
    }
}
