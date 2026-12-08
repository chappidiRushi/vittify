package com.reddy.vittify.presentation.ui.features.settings.dataprivacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.icons.HierarchySquare3
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Dialog shown while a PDF is being processed or when an error occurs.
 */
@Composable
fun PdfProcessingDialog(
    isVisible: Boolean,
    error: String?,
    onDismissError: () -> Unit,
    @Suppress("UNUSED_PARAMETER") blurEffects: Boolean = false
) {
    if (!isVisible && error == null) return

    val spacing = VittifyTheme.spacing

    if (error != null) {
        VittifyDialog(
            title = "PDF Import Error",
            tone = VittifyDialogTone.Destructive,
            icon = Icons.Rounded.ErrorOutline,
            confirmLabel = "Close",
            dismissLabel = "",
            onDismiss = onDismissError,
            onConfirm = onDismissError,
            bodyContent = {
                VittifyInlineBanner(
                    message = error,
                    tone = VittifyBannerTone.Error,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    } else {
        VittifyDialog(
            title = "Analyzing PDF",
            tone = VittifyDialogTone.Info,
            confirmLabel = "",
            dismissLabel = "",
            onDismiss = {},
            bodyContent = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    VittifyLoadingIndicator()
                    Text(
                        text = "Extracting transactions and bank accounts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        )
    }
}

/**
 * A platter for reviewing and selecting a decision for a bank account found in a PDF.
 */
@Composable
fun PdfAccountDecisionCard(
    match: PdfAccountMatch,
    availableAccounts: ImmutableList<AccountBalanceEntity>,
    currentDecision: AccountImportDecision,
    selectedMapping: AccountBalanceEntity?,
    onDecisionChanged: (AccountImportDecision) -> Unit,
    onMappingChanged: (AccountBalanceEntity?) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    var showAccountPicker by remember { mutableStateOf(false) }

    val statusText = when {
        selectedMapping != null -> "Linked to ${selectedMapping.bankName} (${selectedMapping.accountLast4})"
        match.existingAccount != null -> "Matches ${match.existingAccount.bankName}"
        else -> "No existing account found"
    }

    VittifyPlatter(
        modifier = Modifier.fillMaxWidth(),
        shape = shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AccountBalance),
                    tone = if (currentDecision == AccountImportDecision.MERGE_WITH_EXISTING) {
                        VittifyBadgeTone.BLUE
                    } else {
                        VittifyBadgeTone.PURPLE
                    },
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.iconLg
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                    Text(
                        text = "Account •••• ${match.last4}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (currentDecision == AccountImportDecision.MERGE_WITH_EXISTING) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                DecisionOptionRow(
                    selected = currentDecision == AccountImportDecision.MERGE_WITH_EXISTING,
                    label = if (selectedMapping != null) {
                        "Merge with ${selectedMapping.bankName}"
                    } else {
                        "Link to existing account"
                    },
                    description = if (selectedMapping != null) {
                        "Transactions will be added to this account"
                    } else {
                        "Select an account to link"
                    },
                    icon = Iconax.HierarchySquare3,
                    position = ListItemPosition.Top,
                    onClick = { showAccountPicker = true }
                )

                DecisionOptionRow(
                    selected = currentDecision == AccountImportDecision.CREATE_NEW,
                    label = "Create new bank \"${match.bankNameInPdf}\"",
                    description = "Add as a separate account",
                    icon = Icons.Rounded.Add,
                    position = ListItemPosition.Bottom,
                    onClick = {
                        onDecisionChanged(AccountImportDecision.CREATE_NEW)
                        onMappingChanged(null)
                    }
                )
            }
        }
    }

    if (showAccountPicker) {
        val options = remember(availableAccounts) {
            availableAccounts.map { account ->
                VittifySelectionOption(
                    key = account.id,
                    title = account.bankName,
                    subtitle = "•••• ${account.accountLast4} • ${CurrencyFormatter.formatCurrency(account.balance.toDouble(), account.currency)}",
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AccountBalance)
                )
            }.toImmutableList()
        }

        VittifySelectionBottomSheet(
            title = "Select Account to Link",
            subtitle = "Choose where transactions from ${match.bankNameInPdf} should go",
            options = options,
            selectedKeys = selectedMapping?.let { persistentSetOf(it.id) } ?: persistentSetOf(),
            onDismiss = { showAccountPicker = false },
            onSingleSelect = { selectedId ->
                val chosen = availableAccounts.firstOrNull { it.id == selectedId }
                onMappingChanged(chosen)
                if (chosen != null) {
                    onDecisionChanged(AccountImportDecision.MERGE_WITH_EXISTING)
                }
            }
        )
    }
}

@Composable
private fun DecisionOptionRow(
    selected: Boolean,
    label: String,
    description: String,
    icon: ImageVector,
    position: ListItemPosition,
    onClick: () -> Unit
) {
    val sizes = VittifyTheme.sizes
    VittifyListItem(
        position = position,
        isHighlighted = selected,
        onClick = onClick,
        leading = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.sizeIfIcon(),
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        },
        headline = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        },
        supporting = {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailing = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(sizes.iconSm)
                )
            }
        } else null
    )
}

@Composable
private fun Modifier.sizeIfIcon(): Modifier {
    val sizes = VittifyTheme.sizes
    return this.size(sizes.iconSm)
}
