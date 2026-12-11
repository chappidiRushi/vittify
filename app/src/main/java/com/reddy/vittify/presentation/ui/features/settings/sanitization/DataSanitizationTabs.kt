package com.reddy.vittify.presentation.ui.features.settings.sanitization

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CopyAll
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PersonPin
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SmsFailed
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.model.AccountHealthIssue
import com.reddy.vittify.data.model.DataHealthAudit
import com.reddy.vittify.data.model.DuplicateTransactionGroup
import com.reddy.vittify.data.model.OwnershipIssue
import com.reddy.vittify.data.model.SystemJunkIssue
import com.reddy.vittify.data.model.TransactionAnomalyIssue
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import java.math.BigDecimal

fun LazyListScope.overviewTabContent(
    audit: DataHealthAudit,
    onSelectTab: (SanitizationTab) -> Unit
) {
    item(key = "overview_header") {
        VittifySectionHeader(title = "Health Audit Summary")
    }

    item(key = "overview_platter") {
        val spacing = VittifyTheme.spacing
        val shapes = VittifyTheme.shapes

        VittifyPlatter(
            modifier = Modifier.fillMaxWidth(),
            shape = shapes.hero,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                DomainSummaryRow(
                    title = "Ownership & Sync Hygiene",
                    desc = if (audit.ownership.totalIssuesCount == 0) {
                        "All data assigned to your verified device"
                    } else {
                        "${audit.ownership.totalUnassignedCount} unassigned & ${audit.ownership.totalForeignCount} foreign records"
                    },
                    icon = Icons.Rounded.PersonPin,
                    issueCount = audit.ownership.totalIssuesCount,
                    onClick = { onSelectTab(SanitizationTab.OWNERSHIP) }
                )
                VittifyHorizontalDivider()
                DomainSummaryRow(
                    title = "Account Health & Diagnostics",
                    desc = if (audit.accounts.totalIssuesCount == 0) {
                        "No duplicate or malformed accounts detected"
                    } else {
                        "${audit.accounts.duplicateAccountGroups.size} duplicate groups • ${audit.accounts.discrepancies.size} balance discrepancies"
                    },
                    icon = Icons.Rounded.AccountBalance,
                    issueCount = audit.accounts.totalIssuesCount,
                    onClick = { onSelectTab(SanitizationTab.ACCOUNTS) }
                )
                VittifyHorizontalDivider()
                DomainSummaryRow(
                    title = "Transaction Hygiene & Anomalies",
                    desc = if (audit.transactions.totalIssuesCount == 0) {
                        "No duplicate or corrupted transactions found"
                    } else {
                        "${audit.transactions.totalDuplicateTxnCount} duplicates • ${audit.transactions.corruptedTransactions.size} corrupted"
                    },
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    issueCount = audit.transactions.totalIssuesCount,
                    onClick = { onSelectTab(SanitizationTab.TRANSACTIONS) }
                )
                VittifyHorizontalDivider()
                DomainSummaryRow(
                    title = "Archived Transactions (Trash)",
                    desc = "${audit.system.archivedTransactionsCount} transaction(s) waiting in recycle bin",
                    icon = Icons.Rounded.DeleteSweep,
                    issueCount = audit.system.archivedTransactionsCount,
                    onClick = { onSelectTab(SanitizationTab.ARCHIVED) }
                )
                VittifyHorizontalDivider()
                DomainSummaryRow(
                    title = "Demo Data & SMS Junk",
                    desc = "${audit.system.totalSampleCount} sample items • ${audit.system.unrecognizedSmsCount} unparsed SMS",
                    icon = Icons.Rounded.CleaningServices,
                    issueCount = audit.system.totalSampleCount + audit.system.unrecognizedSmsCount,
                    onClick = { onSelectTab(SanitizationTab.SYSTEM) }
                )
            }
        }
    }
}

@Composable
private fun DomainSummaryRow(
    title: String,
    desc: String,
    icon: ImageVector,
    issueCount: Int,
    onClick: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = spacing.tight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        VittifyCategoryBadge(
            iconSpec = VittifyIconSpec.Vector(icon),
            tone = if (issueCount > 0) VittifyBadgeTone.RED else VittifyBadgeTone.BLUE,
            badgeShape = VittifyBadgeShape.Squircle,
            badgeSize = sizes.iconLg
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun LazyListScope.ownershipTabContent(
    issue: OwnershipIssue,
    myDeviceId: String,
    expandedSectionId: String?,
    onToggleSection: (String) -> Unit,
    onClaimAll: () -> Unit,
    onClaimAccount: (String) -> Unit,
    onClaimCard: (Long) -> Unit,
    onAlignOwners: () -> Unit,
    onReassignForeign: (String, String) -> Unit
) {
    if (issue.totalIssuesCount == 0) {
        item(key = "ownership_healthy") {
            HealthyStateCard(
                title = "Ownership Verified",
                desc = "All records belong to your active device (${if (myDeviceId.length > 8) "${myDeviceId.take(8)}..." else myDeviceId})."
            )
        }
        return
    }

    if (issue.totalUnassignedCount > 0) {
        item(key = "ownership_unassigned") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Unassigned Records (${issue.totalUnassignedCount})",
                desc = "Records missing an owner device ID. Claim them so they sync and track under your active device.",
                icon = Icons.Rounded.PersonOff,
                primaryActionLabel = stringResource(R.string.claim_all_mine),
                onPrimaryAction = onClaimAll,
                isExpanded = expandedSectionId == "unassigned" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("unassigned") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    if (issue.unassignedAccounts.isNotEmpty()) {
                        Text(
                            text = "Accounts (${issue.unassignedAccounts.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        issue.unassignedAccounts.forEachIndexed { idx, acc ->
                            VittifyListItem(
                                position = ListItemPosition.from(idx, issue.unassignedAccounts.size),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                headline = {
                                    Text(
                                        if (acc.isWallet || acc.accountLast4.equals("wallet", ignoreCase = true)) {
                                            "Cash (Wallet)"
                                        } else {
                                            "${acc.bankName} (••• ${acc.accountLast4})"
                                        }
                                    )
                                },
                                supporting = {
                                    Text("Balance: ${CurrencyFormatter.formatCurrency(acc.balance, acc.currency)}")
                                },
                                trailing = {
                                    VittifyButton(
                                        text = "Claim",
                                        variant = VittifyButtonVariant.Tonal,
                                        size = VittifyButtonSize.Compact,
                                        onClick = { onClaimAccount(acc.id) }
                                    )
                                }
                            )
                        }
                    }

                    if (issue.unassignedCards.isNotEmpty()) {
                        Text(
                            text = "Cards (${issue.unassignedCards.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        issue.unassignedCards.forEachIndexed { idx, card ->
                            VittifyListItem(
                                position = ListItemPosition.from(idx, issue.unassignedCards.size),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                headline = { Text("${card.bankName} (•••• ${card.cardLast4})") },
                                supporting = { Text("${card.cardType.name} Card") },
                                trailing = {
                                    VittifyButton(
                                        text = "Claim",
                                        variant = VittifyButtonVariant.Tonal,
                                        size = VittifyButtonSize.Compact,
                                        onClick = { onClaimCard(card.id) }
                                    )
                                }
                            )
                        }
                    }

                    if (issue.unassignedTransactions.isNotEmpty()) {
                        Text(
                            text = "Transactions (${issue.unassignedTransactions.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val preview = issue.unassignedTransactions.take(5)
                        preview.forEachIndexed { idx, tx ->
                            VittifyListItem(
                                position = ListItemPosition.from(idx, preview.size),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                headline = { Text(tx.merchantName) },
                                supporting = { Text(tx.dateTime.toLocalDate().toString()) },
                                trailing = {
                                    Text(
                                        text = CurrencyFormatter.formatCurrency(tx.amount, tx.currency),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            )
                        }
                        if (issue.unassignedTransactions.size > 5) {
                            Text(
                                text = "+ ${issue.unassignedTransactions.size - 5} more transactions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (issue.unassignedSubscriptions.isNotEmpty()) {
                        Text(
                            text = "Subscriptions (${issue.unassignedSubscriptions.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        issue.unassignedSubscriptions.forEach { sub ->
                            Text(
                                text = "• ${sub.merchantName} (${CurrencyFormatter.formatCurrency(sub.amount, sub.currency)})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    if (issue.unassignedBudgets.isNotEmpty()) {
                        Text(
                            text = "Budgets (${issue.unassignedBudgets.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        issue.unassignedBudgets.forEach { b ->
                            Text(
                                text = "• ${b.name} (${CurrencyFormatter.formatCurrency(b.amount, b.currency)})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }

    if (issue.totalForeignCount > 0) {
        val foreignOwnerId = issue.foreignTransactions.firstOrNull()?.ownerId
            ?: issue.foreignAccounts.firstOrNull()?.ownerId.orEmpty()
        item(key = "ownership_foreign") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Foreign Device Records (${issue.totalForeignCount})",
                desc = "Records tagged with unknown owner ID (${if (foreignOwnerId.length > 12) "${foreignOwnerId.take(12)}..." else foreignOwnerId}).",
                icon = Icons.Rounded.DevicesOther,
                primaryActionLabel = stringResource(R.string.reassign_to_current),
                onPrimaryAction = {
                    if (foreignOwnerId.isNotBlank()) onReassignForeign(foreignOwnerId, myDeviceId)
                },
                isExpanded = expandedSectionId == "foreign" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("foreign") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    if (issue.foreignAccounts.isNotEmpty()) {
                        Text(
                            text = "Accounts (${issue.foreignAccounts.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        issue.foreignAccounts.forEachIndexed { idx, acc ->
                            VittifyListItem(
                                position = ListItemPosition.from(idx, issue.foreignAccounts.size),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                headline = { Text("${acc.bankName} (••• ${acc.accountLast4})") },
                                supporting = {
                                    Text("Owner: ${acc.ownerId.take(12)}... • ${CurrencyFormatter.formatCurrency(acc.balance, acc.currency)}")
                                }
                            )
                        }
                    }

                    if (issue.foreignTransactions.isNotEmpty()) {
                        Text(
                            text = "Transactions (${issue.foreignTransactions.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val preview = issue.foreignTransactions.take(5)
                        preview.forEachIndexed { idx, tx ->
                            VittifyListItem(
                                position = ListItemPosition.from(idx, preview.size),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                headline = { Text(tx.merchantName) },
                                supporting = { Text("Owner: ${tx.ownerId.take(12)}...") },
                                trailing = {
                                    Text(
                                        text = CurrencyFormatter.formatCurrency(tx.amount, tx.currency),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            )
                        }
                        if (issue.foreignTransactions.size > 5) {
                            Text(
                                text = "+ ${issue.foreignTransactions.size - 5} more transactions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (issue.ownerMismatchedTransactions.isNotEmpty()) {
        item(key = "ownership_mismatched") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Owner Mismatches (${issue.ownerMismatchedTransactions.size})",
                desc = "Transactions whose owner ID differs from their linked bank account.",
                icon = Icons.Rounded.SyncProblem,
                primaryActionLabel = stringResource(R.string.align_owners_action),
                onPrimaryAction = onAlignOwners,
                isExpanded = expandedSectionId == "mismatched" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("mismatched") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    val preview = issue.ownerMismatchedTransactions.take(5)
                    preview.forEachIndexed { idx, tx ->
                        VittifyListItem(
                            position = ListItemPosition.from(idx, preview.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            headline = { Text(tx.merchantName) },
                            supporting = { Text("Tx Owner: ${tx.ownerId.take(8)}...") },
                            trailing = {
                                Text(
                                    text = CurrencyFormatter.formatCurrency(tx.amount, tx.currency),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

fun LazyListScope.accountsTabContent(
    issue: AccountHealthIssue,
    expandedSectionId: String?,
    onToggleSection: (String) -> Unit,
    onUnhideAll: () -> Unit,
    onUnhideSingle: (String, String) -> Unit,
    onFixAllBalances: () -> Unit,
    onFixBalance: (String, BigDecimal) -> Unit,
    onAuditAccount: (String, String, String?) -> Unit,
    onEditAccount: (AccountBalanceEntity) -> Unit,
    onDeleteAccount: (AccountBalanceEntity) -> Unit,
    onDeleteCard: (Long) -> Unit
) {
    if (issue.totalIssuesCount == 0) {
        item(key = "accounts_healthy") {
            HealthyStateCard(
                title = "All Accounts Healthy",
                desc = "No duplicate, hidden, or malformed accounts found. All running balances match verified ledgers."
            )
        }
        return
    }

    if (issue.discrepancies.isNotEmpty()) {
        item(key = "acc_discrepancies") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Balance Discrepancies (${issue.discrepancies.size})",
                desc = "Accounts whose recorded balance differs from the verified running ledger sum.",
                icon = Icons.Rounded.AccountBalanceWallet,
                primaryActionLabel = stringResource(R.string.fix_all_balances),
                onPrimaryAction = onFixAllBalances,
                isExpanded = expandedSectionId == "discrepancies" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("discrepancies") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    issue.discrepancies.forEachIndexed { idx, disc ->
                        VittifyListItem(
                            position = ListItemPosition.from(idx, issue.discrepancies.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            headline = { Text("${disc.account.bankName} (••• ${disc.account.accountLast4})") },
                            supporting = {
                                Text(
                                    "Recorded: ${CurrencyFormatter.formatCurrency(disc.currentBalance, disc.account.currency)} → Verified: ${
                                        CurrencyFormatter.formatCurrency(disc.expectedBalance, disc.account.currency)
                                    }"
                                )
                            },
                            trailing = {
                                Row(horizontalArrangement = Arrangement.spacedBy(spacing.micro)) {
                                    VittifyButton(
                                        text = "Audit",
                                        variant = VittifyButtonVariant.Text,
                                        size = VittifyButtonSize.Compact,
                                        onClick = {
                                            onAuditAccount(disc.account.bankName, disc.account.accountLast4, disc.account.id)
                                        }
                                    )
                                    VittifyButton(
                                        text = stringResource(R.string.fix_balance),
                                        variant = VittifyButtonVariant.Tonal,
                                        size = VittifyButtonSize.Compact,
                                        onClick = { onFixBalance(disc.account.id, disc.expectedBalance) }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (issue.duplicateAccountGroups.isNotEmpty()) {
        item(key = "acc_duplicates") {
            val spacing = VittifyTheme.spacing
            val shapes = VittifyTheme.shapes
            SanitizationGroupPlatter(
                title = "Duplicate Accounts (${issue.duplicateAccountGroups.size} group(s))",
                desc = "Multiple accounts detected sharing the same last-4 digits.",
                icon = Icons.Rounded.ContentCopy,
                primaryActionLabel = null,
                onPrimaryAction = null,
                isExpanded = expandedSectionId == "dup_accounts" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("dup_accounts") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    issue.duplicateAccountGroups.forEach { (last4, accounts) ->
                        VittifyPlatter(
                            shape = shapes.large,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                                Text(
                                    text = "Ending in ••• $last4",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                accounts.forEach { acc ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${acc.bankName} • ${CurrencyFormatter.formatCurrency(acc.balance, acc.currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        VittifyIconButton(
                                            icon = Icons.Rounded.Delete,
                                            contentDescription = "Delete",
                                            variant = VittifyIconButtonVariant.Standard,
                                            tintOverride = MaterialTheme.colorScheme.error,
                                            onClick = { onDeleteAccount(acc) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (issue.badAccounts.isNotEmpty()) {
        item(key = "acc_bad") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Bad / Malformed Accounts (${issue.badAccounts.size})",
                desc = "Accounts with invalid account numbers or missing bank names.",
                icon = Icons.Rounded.ReportProblem,
                primaryActionLabel = null,
                onPrimaryAction = null,
                isExpanded = expandedSectionId == "bad_accounts" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("bad_accounts") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    issue.badAccounts.forEachIndexed { idx, acc ->
                        VittifyListItem(
                            position = ListItemPosition.from(idx, issue.badAccounts.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            headline = { Text(acc.bankName.ifBlank { "Missing Bank Name" }) },
                            supporting = {
                                Text(
                                    text = "Number: '${acc.accountLast4}'",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            trailing = {
                                Row {
                                    VittifyIconButton(
                                        icon = Icons.Rounded.Edit,
                                        contentDescription = "Edit",
                                        variant = VittifyIconButtonVariant.Standard,
                                        onClick = { onEditAccount(acc) }
                                    )
                                    VittifyIconButton(
                                        icon = Icons.Rounded.Delete,
                                        contentDescription = "Delete",
                                        variant = VittifyIconButtonVariant.Standard,
                                        tintOverride = MaterialTheme.colorScheme.error,
                                        onClick = { onDeleteAccount(acc) }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (issue.hiddenAccounts.isNotEmpty()) {
        item(key = "acc_hidden") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Hidden Accounts (${issue.hiddenAccounts.size})",
                desc = "Accounts currently hidden from your home screen and account lists.",
                icon = Icons.Rounded.VisibilityOff,
                primaryActionLabel = "Unhide All",
                onPrimaryAction = onUnhideAll,
                isExpanded = expandedSectionId == "hidden_accounts" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("hidden_accounts") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    issue.hiddenAccounts.forEachIndexed { idx, acc ->
                        VittifyListItem(
                            position = ListItemPosition.from(idx, issue.hiddenAccounts.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            headline = { Text("${acc.bankName} (••• ${acc.accountLast4})") },
                            trailing = {
                                VittifyIconButton(
                                    icon = Icons.Rounded.Visibility,
                                    contentDescription = "Unhide",
                                    variant = VittifyIconButtonVariant.Tonal,
                                    onClick = { onUnhideSingle(acc.bankName, acc.accountLast4) }
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (issue.orphanedCards.isNotEmpty()) {
        item(key = "acc_orphaned_cards") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Orphaned Cards (${issue.orphanedCards.size})",
                desc = "Debit cards linked to non-existent bank accounts.",
                icon = Icons.Rounded.CreditCard,
                primaryActionLabel = null,
                onPrimaryAction = null,
                isExpanded = expandedSectionId == "orphaned_cards" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("orphaned_cards") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    issue.orphanedCards.forEachIndexed { idx, card ->
                        VittifyListItem(
                            position = ListItemPosition.from(idx, issue.orphanedCards.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            headline = { Text("${card.bankName} (•••• ${card.cardLast4})") },
                            supporting = {
                                Text(
                                    text = "Missing linked account: ••• ${card.accountLast4 ?: "None"}",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            trailing = {
                                VittifyIconButton(
                                    icon = Icons.Rounded.Delete,
                                    contentDescription = "Delete Card",
                                    variant = VittifyIconButtonVariant.Standard,
                                    tintOverride = MaterialTheme.colorScheme.error,
                                    onClick = { onDeleteCard(card.id) }
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (issue.ghostAccounts.isNotEmpty()) {
        item(key = "acc_ghost") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Inactive / Ghost Accounts (${issue.ghostAccounts.size})",
                desc = "Accounts with zero balance and no transaction history.",
                icon = Icons.Rounded.AccountBalance,
                primaryActionLabel = null,
                onPrimaryAction = null,
                isExpanded = expandedSectionId == "ghost_accounts" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("ghost_accounts") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    issue.ghostAccounts.forEachIndexed { idx, acc ->
                        VittifyListItem(
                            position = ListItemPosition.from(idx, issue.ghostAccounts.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            headline = { Text("${acc.bankName} (••• ${acc.accountLast4})") },
                            supporting = { Text("Zero balance • No transactions recorded") },
                            trailing = {
                                VittifyIconButton(
                                    icon = Icons.Rounded.Delete,
                                    contentDescription = "Delete Account",
                                    variant = VittifyIconButtonVariant.Standard,
                                    tintOverride = MaterialTheme.colorScheme.error,
                                    onClick = { onDeleteAccount(acc) }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

fun LazyListScope.transactionsTabContent(
    issue: TransactionAnomalyIssue,
    expandedSectionId: String?,
    onToggleSection: (String) -> Unit,
    onDeduplicateAll: () -> Unit,
    onDeleteSingleTransaction: (Long) -> Unit,
    onMarkDuplicateDismissed: (Long) -> Unit,
    onMarkDuplicateGroupDismissed: (DuplicateTransactionGroup) -> Unit,
    onDeleteCorrupted: () -> Unit,
    onUnlinkAllOrphaned: () -> Unit,
    onUnlinkSingleTransaction: (Long) -> Unit,
    onDeleteOrphanedTransactions: () -> Unit,
    onAutoResolveUnknownMerchants: () -> Unit,
    onUpdateMerchantName: (Long, String) -> Unit
) {
    if (issue.totalIssuesCount == 0) {
        item(key = "txns_healthy") {
            HealthyStateCard(
                title = "Transactions Clean & Organized",
                desc = "No duplicate transactions, zero-amount entries, or orphaned account references found."
            )
        }
        return
    }

    if (issue.orphanedTransactions.isNotEmpty()) {
        item(key = "txn_orphaned") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Orphaned Transactions (${issue.orphanedTransactions.size})",
                desc = "Transactions pointing to deleted bank accounts. Unlinking restores ledger health while keeping your history.",
                icon = Icons.Rounded.LinkOff,
                primaryActionLabel = stringResource(R.string.unlink_all_action),
                onPrimaryAction = onUnlinkAllOrphaned,
                isExpanded = expandedSectionId == "orphaned_txns" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("orphaned_txns") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    VittifyInlineBanner(
                        message = "These transactions belonged to deleted accounts. Unlinking removes the broken reference while preserving your timeline.",
                        tone = VittifyBannerTone.Info
                    )

                    val preview = issue.orphanedTransactions.take(10)
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        preview.forEachIndexed { idx, tx ->
                            VittifyListItem(
                                position = ListItemPosition.from(idx, preview.size),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                headline = { Text(tx.merchantName.ifBlank { "Unknown" }) },
                                supporting = {
                                    Text(
                                        buildString {
                                            append(CurrencyFormatter.formatCurrency(tx.amount, tx.currency))
                                            if (!tx.fromAccount.isNullOrBlank()) append(" • A/C ••• ${tx.fromAccount}")
                                            append(" • ${tx.dateTime.toLocalDate()}")
                                        }
                                    )
                                },
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        VittifyButton(
                                            text = stringResource(R.string.unlink_action),
                                            variant = VittifyButtonVariant.Text,
                                            size = VittifyButtonSize.Compact,
                                            onClick = { onUnlinkSingleTransaction(tx.id) }
                                        )
                                        VittifyIconButton(
                                            icon = Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.delete),
                                            variant = VittifyIconButtonVariant.Standard,
                                            tintOverride = MaterialTheme.colorScheme.error,
                                            onClick = { onDeleteSingleTransaction(tx.id) }
                                        )
                                    }
                                }
                            )
                        }
                    }

                    if (issue.orphanedTransactions.size > 10) {
                        Text(
                            text = "+ ${issue.orphanedTransactions.size - 10} more orphaned transactions",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    VittifyButton(
                        text = "Delete All Orphaned",
                        variant = VittifyButtonVariant.Destructive,
                        size = VittifyButtonSize.Compact,
                        leadingIcon = Icons.Rounded.DeleteSweep,
                        onClick = onDeleteOrphanedTransactions,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }

    if (issue.blankMerchantTransactions.isNotEmpty()) {
        item(key = "txn_blank_merchants") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Unknown / Blank Merchants (${issue.blankMerchantTransactions.size})",
                desc = "Transactions recorded with 'Unknown' or missing merchant names.",
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                primaryActionLabel = stringResource(R.string.auto_resolve_merchants_action),
                onPrimaryAction = onAutoResolveUnknownMerchants,
                isExpanded = expandedSectionId == "blank_merchants" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("blank_merchants") }
            ) {
                val preview = issue.blankMerchantTransactions.take(10)
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    preview.forEachIndexed { idx, tx ->
                        val suggestion = when {
                            !tx.subcategory.isNullOrBlank() -> tx.subcategory
                            tx.category.isNotBlank() && !tx.category.equals("Miscellaneous", ignoreCase = true) -> "${tx.category} Expense"
                            else -> "General Expense"
                        }
                        VittifyListItem(
                            position = ListItemPosition.from(idx, preview.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            headline = {
                                Text(
                                    text = "Suggested: $suggestion",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            },
                            supporting = {
                                Text("${CurrencyFormatter.formatCurrency(tx.amount, tx.currency)} • ${tx.category} • ${tx.dateTime.toLocalDate()}")
                            },
                            trailing = {
                                VittifyButton(
                                    text = "Apply",
                                    variant = VittifyButtonVariant.Tonal,
                                    size = VittifyButtonSize.Compact,
                                    onClick = { onUpdateMerchantName(tx.id, suggestion) }
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (issue.duplicateGroups.isNotEmpty()) {
        item(key = "txn_duplicates") {
            val spacing = VittifyTheme.spacing
            val shapes = VittifyTheme.shapes
            SanitizationGroupPlatter(
                title = "Duplicate Transactions (${issue.totalDuplicateTxnCount} extra)",
                desc = "Transactions with same amount, merchant, and timestamp within 5 minutes.",
                icon = Icons.Rounded.CopyAll,
                primaryActionLabel = stringResource(R.string.deduplicate_all_action),
                onPrimaryAction = onDeduplicateAll,
                isExpanded = expandedSectionId == "dup_txns" || expandedSectionId == null,
                onToggleExpand = { onToggleSection("dup_txns") }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    issue.duplicateGroups.take(10).forEach { group ->
                        val currency = group.transactions.firstOrNull()?.currency ?: "INR"
                        VittifyPlatter(
                            shape = shapes.large,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = group.merchantName.ifBlank { "Unknown Merchant" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${group.transactions.size} identical entries detected",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Text(
                                        text = CurrencyFormatter.formatCurrency(group.amount, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                VittifyHorizontalDivider()

                                group.transactions.forEachIndexed { idx, tx ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tx.dateTime.toLocalDate().toString(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "${tx.dateTime.toLocalTime().toString().take(5)} • ${
                                                    when (tx.transactionType) {
                                                        TransactionType.INCOME -> "Income"
                                                        TransactionType.EXPENSE -> "Expense"
                                                        TransactionType.TRANSFER -> "Transfer"
                                                        else -> tx.transactionType.name
                                                    }
                                                }",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row {
                                            VittifyIconButton(
                                                icon = Icons.Rounded.Check,
                                                contentDescription = "Mark as not duplicate",
                                                variant = VittifyIconButtonVariant.Standard,
                                                tintOverride = MaterialTheme.colorScheme.primary,
                                                onClick = { onMarkDuplicateDismissed(tx.id) }
                                            )
                                            VittifyIconButton(
                                                icon = Icons.Rounded.Delete,
                                                contentDescription = "Remove duplicate",
                                                variant = VittifyIconButtonVariant.Standard,
                                                tintOverride = MaterialTheme.colorScheme.error,
                                                onClick = { onDeleteSingleTransaction(tx.id) }
                                            )
                                        }
                                    }
                                    if (idx < group.transactions.lastIndex) {
                                        VittifyHorizontalDivider()
                                    }
                                }

                                VittifyHorizontalDivider()

                                VittifyButton(
                                    text = "Keep All (Not Duplicate)",
                                    variant = VittifyButtonVariant.Text,
                                    size = VittifyButtonSize.Compact,
                                    leadingIcon = Icons.Rounded.CheckCircle,
                                    onClick = { onMarkDuplicateGroupDismissed(group) },
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (issue.corruptedTransactions.isNotEmpty()) {
        item(key = "txn_corrupted") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Corrupted Zero-Amount (${issue.corruptedTransactions.size})",
                desc = "Transactions recorded with zero or negative amounts.",
                icon = Icons.Rounded.MoneyOff,
                primaryActionLabel = stringResource(R.string.purge_corrupted_action),
                onPrimaryAction = onDeleteCorrupted,
                isExpanded = expandedSectionId == "corrupted",
                onToggleExpand = { onToggleSection("corrupted") }
            ) {
                val preview = issue.corruptedTransactions.take(5)
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    preview.forEachIndexed { idx, tx ->
                        VittifyListItem(
                            position = ListItemPosition.from(idx, preview.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            headline = { Text(tx.merchantName.ifBlank { "Unknown" }) },
                            trailing = {
                                VittifyIconButton(
                                    icon = Icons.Rounded.Delete,
                                    contentDescription = "Delete",
                                    variant = VittifyIconButtonVariant.Standard,
                                    tintOverride = MaterialTheme.colorScheme.error,
                                    onClick = { onDeleteSingleTransaction(tx.id) }
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (issue.extremeDateTransactions.isNotEmpty()) {
        item(key = "txn_extreme_dates") {
            val spacing = VittifyTheme.spacing
            SanitizationGroupPlatter(
                title = "Extreme Dates (${issue.extremeDateTransactions.size})",
                desc = "Transactions dated in the far future or before year 2000.",
                icon = Icons.Rounded.EventBusy,
                primaryActionLabel = null,
                onPrimaryAction = null,
                isExpanded = expandedSectionId == "extreme_dates",
                onToggleExpand = { onToggleSection("extreme_dates") }
            ) {
                val preview = issue.extremeDateTransactions.take(5)
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    preview.forEachIndexed { idx, tx ->
                        VittifyListItem(
                            position = ListItemPosition.from(idx, preview.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            headline = { Text(tx.merchantName.ifBlank { "Unknown" }) },
                            supporting = { Text("Date: ${tx.dateTime}", color = MaterialTheme.colorScheme.error) },
                            trailing = {
                                VittifyIconButton(
                                    icon = Icons.Rounded.Delete,
                                    contentDescription = "Delete",
                                    variant = VittifyIconButtonVariant.Standard,
                                    tintOverride = MaterialTheme.colorScheme.error,
                                    onClick = { onDeleteSingleTransaction(tx.id) }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

fun LazyListScope.archivedTabContent(
    uiState: DataSanitizationUiState,
    onSearchQueryChanged: (String) -> Unit,
    onToggleSelectionMode: () -> Unit,
    onToggleSelect: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onRestoreSelected: () -> Unit,
    onRestoreSingle: (TransactionEntity) -> Unit,
    onDeleteSelected: () -> Unit,
    onDeleteSingle: (TransactionEntity) -> Unit,
    onEmptyArchive: () -> Unit,
    onConfigureAutoDelete: () -> Unit
) {
    item(key = "arch_policy") {
        VittifyListItem(
            position = ListItemPosition.Single,
            leading = {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Schedule),
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = VittifyTheme.sizes.iconLg
                )
            },
            headline = { Text("Auto-Delete Retention") },
            supporting = {
                Text(
                    if (uiState.autoDeleteArchivedEnabled) {
                        "Deletes trash after ${uiState.autoDeleteArchivedDays} days"
                    } else {
                        "Auto-delete disabled"
                    }
                )
            },
            trailing = {
                VittifyButton(
                    text = "Policy",
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Compact,
                    onClick = onConfigureAutoDelete
                )
            },
            onClick = onConfigureAutoDelete
        )
    }

    if (uiState.allArchivedTransactions.isEmpty()) {
        item(key = "arch_empty") {
            VittifyStateView(
                mode = VittifyStateMode.Empty,
                icon = Icons.Rounded.DeleteSweep,
                title = "Recycle Bin is Empty",
                message = "There are no deleted or archived transactions taking up space."
            )
        }
        return
    }

    item(key = "arch_toolbar") {
        val spacing = VittifyTheme.spacing
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            VittifySearchBar(
                query = uiState.archivedSearchQuery,
                onQueryChange = onSearchQueryChanged,
                placeholder = "Search trash...",
                modifier = Modifier.weight(1f)
            )
            VittifyIconButton(
                icon = if (uiState.isArchivedSelectionMode) Icons.Rounded.Close else Icons.Rounded.Checklist,
                contentDescription = "Selection Mode",
                variant = VittifyIconButtonVariant.Tonal,
                onClick = onToggleSelectionMode
            )
            VittifyIconButton(
                icon = Icons.Rounded.DeleteForever,
                contentDescription = "Empty Archive",
                variant = VittifyIconButtonVariant.Tonal,
                tintOverride = MaterialTheme.colorScheme.error,
                onClick = onEmptyArchive
            )
        }
    }

    if (uiState.isArchivedSelectionMode) {
        item(key = "arch_sel_bar") {
            val spacing = VittifyTheme.spacing
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${uiState.archivedSelectedIds.size} selected",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.micro)) {
                    VittifyButton(
                        text = stringResource(R.string.select_all),
                        variant = VittifyButtonVariant.Text,
                        size = VittifyButtonSize.Compact,
                        onClick = onSelectAll
                    )
                    VittifyIconButton(
                        icon = Icons.Rounded.Restore,
                        contentDescription = "Restore",
                        variant = VittifyIconButtonVariant.Tonal,
                        enabled = uiState.archivedSelectedIds.isNotEmpty(),
                        onClick = onRestoreSelected
                    )
                    VittifyIconButton(
                        icon = Icons.Rounded.DeleteForever,
                        contentDescription = "Delete",
                        variant = VittifyIconButtonVariant.Tonal,
                        tintOverride = MaterialTheme.colorScheme.error,
                        enabled = uiState.archivedSelectedIds.isNotEmpty(),
                        onClick = onDeleteSelected
                    )
                }
            }
        }
    }

    items(uiState.archivedTransactions, key = { "archived_${it.id}" }) { tx ->
        val isSelected = uiState.archivedSelectedIds.contains(tx.id)
        val idx = uiState.archivedTransactions.indexOf(tx)
        VittifyListItem(
            position = ListItemPosition.from(idx.coerceAtLeast(0), uiState.archivedTransactions.size),
            isHighlighted = isSelected,
            onClick = {
                if (uiState.isArchivedSelectionMode) onToggleSelect(tx.id)
            },
            leading = if (uiState.isArchivedSelectionMode) {
                {
                    VittifyCheckbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect(tx.id) }
                    )
                }
            } else null,
            headline = { Text(tx.merchantName) },
            supporting = { Text("${tx.category} • ${tx.dateTime.toLocalDate()}") },
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VittifyTheme.spacing.tight)
                ) {
                    Text(
                        text = CurrencyFormatter.formatCurrency(tx.amount, tx.currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (!uiState.isArchivedSelectionMode) {
                        VittifyIconButton(
                            icon = Icons.Rounded.Restore,
                            contentDescription = "Restore",
                            variant = VittifyIconButtonVariant.Standard,
                            tintOverride = MaterialTheme.colorScheme.primary,
                            onClick = { onRestoreSingle(tx) }
                        )
                        VittifyIconButton(
                            icon = Icons.Rounded.DeleteForever,
                            contentDescription = "Delete Permanently",
                            variant = VittifyIconButtonVariant.Standard,
                            tintOverride = MaterialTheme.colorScheme.error,
                            onClick = { onDeleteSingle(tx) }
                        )
                    }
                }
            }
        )
    }
}

fun LazyListScope.systemTabContent(
    issue: SystemJunkIssue,
    onPurgeSample: () -> Unit,
    onPurgeSms: () -> Unit,
    onPurgeTrash: () -> Unit
) {
    item(key = "sys_items") {
        val spacing = VittifyTheme.spacing
        val sizes = VittifyTheme.sizes

        Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
            VittifyListItem(
                position = ListItemPosition.Top,
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Science),
                        tone = VittifyBadgeTone.BLUE,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.iconLg
                    )
                },
                headline = { Text("Demo / Sample Data") },
                supporting = { Text("${issue.totalSampleCount} test item(s) in database") },
                trailing = if (issue.totalSampleCount > 0) {
                    {
                        VittifyButton(
                            text = "Remove",
                            variant = VittifyButtonVariant.Destructive,
                            size = VittifyButtonSize.Compact,
                            onClick = onPurgeSample
                        )
                    }
                } else null
            )

            VittifyListItem(
                position = ListItemPosition.Middle,
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.SmsFailed),
                        tone = VittifyBadgeTone.ORANGE,
                        badgeShape = VittifyBadgeShape.Pentagon,
                        badgeSize = sizes.iconLg
                    )
                },
                headline = { Text("Unrecognized SMS Backlog") },
                supporting = { Text("${issue.unrecognizedSmsCount} unparseable message(s)") },
                trailing = if (issue.unrecognizedSmsCount > 0) {
                    {
                        VittifyButton(
                            text = "Purge",
                            variant = VittifyButtonVariant.Tonal,
                            size = VittifyButtonSize.Compact,
                            onClick = onPurgeSms
                        )
                    }
                } else null
            )

            VittifyListItem(
                position = ListItemPosition.Bottom,
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.DeleteSweep),
                        tone = VittifyBadgeTone.RED,
                        badgeShape = VittifyBadgeShape.TiltedOval,
                        badgeSize = sizes.iconLg
                    )
                },
                headline = { Text("Archived Trash") },
                supporting = { Text("${issue.archivedTransactionsCount} archived transaction(s)") },
                trailing = if (issue.archivedTransactionsCount > 0) {
                    {
                        VittifyButton(
                            text = "Empty",
                            variant = VittifyButtonVariant.Destructive,
                            size = VittifyButtonSize.Compact,
                            onClick = onPurgeTrash
                        )
                    }
                } else null
            )
        }
    }
}

@Composable
fun SanitizationGroupPlatter(
    title: String,
    desc: String,
    icon: ImageVector,
    primaryActionLabel: String?,
    onPrimaryAction: (() -> Unit)?,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    content: @Composable () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    VittifyPlatter(
        modifier = Modifier.fillMaxWidth(),
        shape = shapes.platter,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(icon),
                    tone = VittifyBadgeTone.RED,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.categoryBadge
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    VittifyHorizontalDivider()
                    content()
                    if (primaryActionLabel != null && onPrimaryAction != null) {
                        VittifyButton(
                            text = primaryActionLabel,
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Medium,
                            onClick = onPrimaryAction,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HealthyStateCard(title: String, desc: String) {
    VittifyStateView(
        mode = VittifyStateMode.Empty,
        icon = Icons.Rounded.VerifiedUser,
        title = title,
        message = desc
    )
}
