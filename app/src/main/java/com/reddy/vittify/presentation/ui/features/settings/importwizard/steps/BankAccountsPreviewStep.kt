package com.reddy.vittify.presentation.ui.features.settings.importwizard.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.reddy.vittify.data.backup.importwizard.ImportAccountItem
import com.reddy.vittify.data.backup.importwizard.RangeSelectionTracker
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.features.settings.importwizard.components.SelectionActionBar
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter

@Composable
fun BankAccountsPreviewStep(
    accounts: List<ImportAccountItem>,
    rangeTracker: RangeSelectionTracker,
    onToggleAccount: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onApplyRange: () -> Unit,
    onUpdateAccount: (index: Int, updated: ImportAccountItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    var editingAccountIndex by remember { mutableStateOf<Int?>(null) }
    val selectedCount = remember(accounts) { accounts.count { it.isSelected } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.standard, vertical = spacing.tight),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
            Text(
                text = "Preview Bank Accounts",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Grouped bank accounts & wallets. Tap edit to fill in any missing account numbers.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SelectionActionBar(
            totalCount = accounts.size,
            selectedCount = selectedCount,
            rangeTracker = rangeTracker,
            onSelectAll = onSelectAll,
            onDeselectAll = onDeselectAll,
            onApplyRange = onApplyRange
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
            contentPadding = PaddingValues(vertical = spacing.micro)
        ) {
            itemsIndexed(accounts, key = { index, acc -> "${index}_${acc.id}" }) { index, account ->
                val icon = when {
                    account.isCreditCard -> Icons.Rounded.CreditCard
                    account.isWallet -> Icons.Rounded.Wallet
                    else -> Icons.Rounded.AccountBalance
                }

                VittifyListItem(
                    position = ListItemPosition.from(index, accounts.size),
                    isHighlighted = account.isSelected,
                    onClick = { onToggleAccount(index) },
                    leading = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            VittifyCheckbox(
                                checked = account.isSelected,
                                onCheckedChange = { onToggleAccount(index) }
                            )
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(icon),
                                tone = VittifyBadgeTone.BLUE,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = sizes.categoryBadge
                            )
                        }
                    },
                    headline = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            Text(
                                text = account.displayTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (account.accountLast4.isBlank()) {
                                VittifyChip(
                                    label = "Missing Last 4",
                                    selected = true,
                                    accentColor = MaterialTheme.colorScheme.error,
                                    compact = true
                                )
                            }
                        }
                    },
                    supporting = {
                        Text(
                            text = if (account.accountLast4.isNotBlank()) {
                                account.displaySubtitle
                            } else {
                                "Tap edit to add last 4 digits"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (account.accountLast4.isNotBlank()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    },
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            Text(
                                text = CurrencyFormatter.formatCurrency(account.balance, account.currency),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            VittifyIconButton(
                                icon = Icons.Rounded.Edit,
                                contentDescription = "Edit Account",
                                variant = VittifyIconButtonVariant.Tonal,
                                onClick = { editingAccountIndex = index }
                            )
                        }
                    }
                )
            }
        }
    }

    editingAccountIndex?.let { index ->
        val account = accounts.getOrNull(index)
        if (account != null) {
            EditAccountDialog(
                account = account,
                onDismiss = { editingAccountIndex = null },
                onSave = { updated ->
                    onUpdateAccount(index, updated)
                    editingAccountIndex = null
                }
            )
        }
    }
}

@Composable
private fun EditAccountDialog(
    account: ImportAccountItem,
    onDismiss: () -> Unit,
    onSave: (ImportAccountItem) -> Unit
) {
    val spacing = VittifyTheme.spacing

    var bankName by remember { mutableStateOf(account.bankName) }
    var accountName by remember { mutableStateOf(account.accountName.orEmpty()) }
    var last4 by remember { mutableStateOf(account.accountLast4) }
    var isCreditCard by remember { mutableStateOf(account.isCreditCard) }
    var isWallet by remember { mutableStateOf(account.isWallet) }

    VittifyDialog(
        title = "Account Details",
        tone = VittifyDialogTone.Info,
        icon = Icons.Rounded.AccountBalance,
        confirmLabel = "Save",
        dismissLabel = "Cancel",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                account.copy(
                    bankName = bankName.ifBlank { "Account" },
                    accountName = accountName.ifBlank { bankName },
                    accountLast4 = last4.trim(),
                    isCreditCard = isCreditCard,
                    isWallet = isWallet
                )
            )
        },
        bodyContent = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = "Bank / Institution Name",
                    isRequired = true
                )
                VittifyTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = "Account Nickname (Optional)"
                )
                VittifyTextField(
                    value = last4,
                    onValueChange = { if (it.length <= 4) last4 = it },
                    label = "Account Last 4 Digits",
                    placeholder = "e.g. 4321",
                    isRequired = !isWallet,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Text(
                    text = "Account Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    VittifyChip(
                        label = "Savings",
                        selected = !isCreditCard && !isWallet,
                        variant = VittifyChipVariant.Filter,
                        onClick = { isCreditCard = false; isWallet = false }
                    )
                    VittifyChip(
                        label = "Credit Card",
                        selected = isCreditCard,
                        variant = VittifyChipVariant.Filter,
                        onClick = { isCreditCard = true; isWallet = false }
                    )
                    VittifyChip(
                        label = "Wallet",
                        selected = isWallet,
                        variant = VittifyChipVariant.Filter,
                        onClick = { isCreditCard = false; isWallet = true }
                    )
                }
            }
        }
    )
}
