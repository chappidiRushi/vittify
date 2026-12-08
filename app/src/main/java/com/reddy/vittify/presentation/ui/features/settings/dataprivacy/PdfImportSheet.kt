package com.reddy.vittify.presentation.ui.features.settings.dataprivacy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import com.reddy.parser.core.ParsedTransaction
import com.reddy.parser.core.TransactionType
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

private val PDF_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy · hh:mm a")

/**
 * Bottom sheet for reviewing and confirming transactions extracted from a PDF.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfImportSheet(
    analysisResult: PdfAnalysisResult,
    availableAccounts: List<AccountBalanceEntity>,
    onConfirm: (
        transactionDecisions: Map<Int, TransactionImportDecision>,
        accountDecisions: Map<String, AccountImportDecision>,
        accountMappings: Map<String, AccountBalanceEntity?>,
        shouldUpdateBalances: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val immutableAccounts = remember(availableAccounts) { availableAccounts.toImmutableList() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val accountDecisions = remember(analysisResult) {
        mutableStateMapOf<String, AccountImportDecision>().apply {
            analysisResult.accountMatches.forEach { match ->
                this[match.last4] = if (match.hasExistingMatch) {
                    AccountImportDecision.MERGE_WITH_EXISTING
                } else {
                    AccountImportDecision.CREATE_NEW
                }
            }
        }
    }

    val accountMappings = remember(analysisResult) {
        mutableStateMapOf<String, AccountBalanceEntity?>().apply {
            analysisResult.accountMatches.forEach { match ->
                this[match.last4] = match.existingAccount
            }
        }
    }

    var shouldUpdateBalances by remember { mutableStateOf(true) }

    val transactionDecisions = remember(analysisResult) {
        mutableStateMapOf<Int, TransactionImportDecision>().apply {
            analysisResult.transactionItems.forEachIndexed { index, item ->
                this[index] = item.initialDecision
            }
        }
    }

    var filterIndex by remember { mutableIntStateOf(0) }

    val filterOptions = remember(analysisResult) {
        val dupCount = analysisResult.transactionItems.count { it.duplicateMatch != null }
        persistentListOf(
            VittifySwitcherOption(value = 0, label = "All (${analysisResult.transactionCount})"),
            VittifySwitcherOption(value = 1, label = "Duplicates ($dupCount)")
        )
    }

    val duplicatesWithIndices = remember(analysisResult) {
        analysisResult.transactionItems
            .mapIndexed { index, item -> index to item }
            .filter { it.second.duplicateMatch != null }
    }

    val displayedItemsWithIndices = remember(analysisResult, filterIndex) {
        analysisResult.transactionItems
            .mapIndexed { index, item -> index to item }
            .filter { (_, item) ->
                filterIndex == 0 || item.duplicateMatch != null
            }
    }

    val isAllSkipped = duplicatesWithIndices.isNotEmpty() && duplicatesWithIndices.all { (idx, _) ->
        transactionDecisions[idx] == TransactionImportDecision.SKIP
    }
    val isAllOverridden = duplicatesWithIndices.isNotEmpty() && duplicatesWithIndices.all { (idx, _) ->
        transactionDecisions[idx] == TransactionImportDecision.OVERRIDE_EXISTING
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        title = "Review Import",
        subtitle = "${analysisResult.transactionCount} transactions across ${analysisResult.accountMatches.size} accounts",
        footerContent = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyButton(
                    text = "Cancel",
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Large,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                VittifyButton(
                    text = "Import",
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Large,
                    onClick = {
                        onConfirm(
                            transactionDecisions.toMap(),
                            accountDecisions.toMap(),
                            accountMappings.toMap(),
                            shouldUpdateBalances
                        )
                    },
                    modifier = Modifier.weight(1.4f)
                )
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(spacing.compact),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                bottom = spacing.comfortable
            )
        ) {
            item(key = "accounts_header") {
                VittifySectionHeader(title = "Bank Accounts")
            }

            items(
                items = analysisResult.accountMatches,
                key = { match -> "${match.bankNameInPdf}_${match.last4}" }
            ) { accountMatch ->
                PdfAccountDecisionCard(
                    match = accountMatch,
                    availableAccounts = immutableAccounts,
                    currentDecision = accountDecisions[accountMatch.last4] ?: AccountImportDecision.CREATE_NEW,
                    selectedMapping = accountMappings[accountMatch.last4],
                    onDecisionChanged = { accountDecisions[accountMatch.last4] = it },
                    onMappingChanged = { accountMappings[accountMatch.last4] = it }
                )
            }

            item(key = "balance_toggle") {
                VittifyPreferenceSwitch(
                    title = "Update Account Balances",
                    subtitle = "Automatically adjust balances based on imported transactions",
                    checked = shouldUpdateBalances,
                    onCheckedChange = { shouldUpdateBalances = it },
                    position = ListItemPosition.Single
                )
            }

            item(key = "txns_header") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = "Transactions")
                    VittifySegmentedSwitcher(
                        options = filterOptions,
                        selected = filterIndex,
                        onSelect = { filterIndex = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "dup_bulk_actions") {
                AnimatedVisibility(
                    visible = filterIndex == 1 && duplicatesWithIndices.isNotEmpty(),
                    enter = if (motion.reducedMotion) fadeIn() else fadeIn() + slideInVertically { it / 2 },
                    exit = if (motion.reducedMotion) fadeOut() else fadeOut() + slideOutVertically { it / 2 }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                    ) {
                        VittifyButton(
                            text = "Skip All",
                            variant = if (isAllSkipped) VittifyButtonVariant.Primary else VittifyButtonVariant.Destructive,
                            size = VittifyButtonSize.Medium,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                duplicatesWithIndices.forEach { (index, _) ->
                                    transactionDecisions[index] = TransactionImportDecision.SKIP
                                }
                            }
                        )
                        VittifyButton(
                            text = "Override All",
                            variant = if (isAllOverridden) VittifyButtonVariant.Primary else VittifyButtonVariant.Destructive,
                            size = VittifyButtonSize.Medium,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                duplicatesWithIndices.forEach { (index, _) ->
                                    transactionDecisions[index] = TransactionImportDecision.OVERRIDE_EXISTING
                                }
                            }
                        )
                    }
                }
            }

            if (filterIndex == 1 && displayedItemsWithIndices.isEmpty()) {
                item(key = "no_duplicates_state") {
                    VittifyStateView(
                        mode = VittifyStateMode.Empty,
                        icon = Icons.Rounded.CheckCircle,
                        title = "No duplicates detected",
                        message = "All transactions are ready for import."
                    )
                }
            }

            items(
                items = displayedItemsWithIndices,
                key = { pair -> pair.first }
            ) { (originalIndex, item) ->
                TransactionImportItemCard(
                    item = item,
                    currentDecision = transactionDecisions[originalIndex] ?: item.initialDecision,
                    availableAccounts = immutableAccounts,
                    onDecisionChanged = { transactionDecisions[originalIndex] = it }
                )
            }
        }
    }
}

@Composable
fun TransactionImportItemCard(
    item: PdfTransactionImportItem,
    currentDecision: TransactionImportDecision,
    availableAccounts: List<AccountBalanceEntity> = emptyList(),
    onDecisionChanged: (TransactionImportDecision) -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val semanticColors = VittifyTheme.colors
    var showComparison by remember { mutableStateOf(false) }

    val formattedTime = remember(item.parsed.timestamp) { formatTimestamp(item.parsed.timestamp) }
    val isIncome = item.parsed.type == TransactionType.INCOME
    val merchantName = item.parsed.merchant ?: "Unknown"
    val iconSpec = remember(merchantName) {
        IconProvider.getIconForTransaction(
            context = context,
            merchantName = merchantName,
            category = "Miscellaneous"
        ).toVittifyIconSpec()
    }
    val decisionOptions = remember {
        persistentListOf(
            VittifySwitcherOption(value = TransactionImportDecision.SKIP, label = "Skip"),
            VittifySwitcherOption(value = TransactionImportDecision.OVERRIDE_EXISTING, label = "Override")
        )
    }

    VittifyPlatter(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = shapes.large,
        containerColor = if (item.duplicateMatch != null) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = VittifyTheme.alpha.badgeContainer)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyCategoryBadge(
                    iconSpec = iconSpec,
                    tone = if (isIncome) VittifyBadgeTone.GREEN else VittifyBadgeTone.NEUTRAL,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.settingsBadge
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.parsed.merchant ?: "Unknown Merchant",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "${if (isIncome) "↑" else "↓"} ₹${item.parsed.amount}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isIncome) semanticColors.income else semanticColors.expense
                )
            }

            if (item.duplicateMatch != null) {
                VittifyInlineBanner(
                    message = "Potential duplicate found",
                    tone = VittifyBannerTone.Error,
                    primaryActionLabel = "Compare",
                    onPrimaryAction = { showComparison = true }
                )

                VittifySegmentedSwitcher(
                    options = decisionOptions,
                    selected = if (currentDecision == TransactionImportDecision.OVERRIDE_EXISTING) {
                        TransactionImportDecision.OVERRIDE_EXISTING
                    } else {
                        TransactionImportDecision.SKIP
                    },
                    onSelect = onDecisionChanged,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    val toImport = currentDecision == TransactionImportDecision.IMPORT_NEW
                    VittifyChip(
                        label = if (toImport) "To Import" else "Skipped",
                        selected = toImport,
                        variant = VittifyChipVariant.Filter,
                        leadingIcon = if (toImport) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        onClick = {
                            onDecisionChanged(
                                if (toImport) TransactionImportDecision.SKIP else TransactionImportDecision.IMPORT_NEW
                            )
                        }
                    )
                }
            }
        }
    }

    if (showComparison && item.duplicateMatch != null) {
        DuplicateComparisonSheet(
            parsed = item.parsed,
            existing = item.duplicateMatch,
            availableAccounts = availableAccounts,
            onDismiss = { showComparison = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateComparisonSheet(
    parsed: ParsedTransaction,
    existing: TransactionEntity,
    availableAccounts: List<AccountBalanceEntity> = emptyList(),
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val existingAccountLast4 = remember(existing, availableAccounts) {
        existing.accountId?.let { id ->
            availableAccounts.find { it.id.toString() == id }?.accountLast4
        } ?: existing.fromAccount ?: existing.toAccount ?: ""
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        title = "Transaction Comparison",
        subtitle = "Compare extracted PDF details with existing records",
        footerContent = {
            VittifyButton(
                text = "Close",
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.compact),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                bottom = spacing.comfortable
            )
        ) {
            item(key = "cmp_amount") {
                ComparisonSection(
                    title = "Amount",
                    pdfValue = "₹${parsed.amount}",
                    existingValue = "₹${existing.amount}",
                    isMatch = parsed.amount.toDouble() == existing.amount.toDouble()
                )
            }
            item(key = "cmp_date") {
                ComparisonSection(
                    title = "Date & Time",
                    pdfValue = formatTimestamp(parsed.timestamp),
                    existingValue = formatLocalDateTime(existing.dateTime),
                    isMatch = false
                )
            }
            item(key = "cmp_merchant") {
                ComparisonSection(
                    title = "Merchant",
                    pdfValue = parsed.merchant ?: "Unknown",
                    existingValue = existing.merchantName,
                    isMatch = parsed.merchant?.equals(existing.merchantName, ignoreCase = true) == true
                )
            }
            item(key = "cmp_account") {
                val pdfAccount = parsed.accountLast4?.let { "•••• $it" } ?: "Unknown"
                val existingAccount = if (existingAccountLast4.isNotBlank()) "•••• $existingAccountLast4" else "None"
                ComparisonSection(
                    title = "Account",
                    pdfValue = pdfAccount,
                    existingValue = existingAccount,
                    isMatch = parsed.accountLast4 == existingAccountLast4 && existingAccountLast4.isNotBlank()
                )
            }
        }
    }
}

@Composable
private fun ComparisonSection(
    title: String,
    pdfValue: String,
    existingValue: String,
    isMatch: Boolean
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val semanticColors = VittifyTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
        VittifySectionHeader(
            title = title,
            trailingContent = {
                Text(
                    text = if (isMatch) "Match" else "Differs",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMatch) semanticColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
        )

        Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
            VittifyListItem(
                position = ListItemPosition.Top,
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(sizes.iconSm),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                headline = { Text(pdfValue) },
                supporting = { Text("Extracted from PDF") }
            )
            VittifyListItem(
                position = ListItemPosition.Bottom,
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        modifier = Modifier.size(sizes.iconSm),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                },
                headline = { Text(existingValue) },
                supporting = { Text("Existing in Database") }
            )
        }
    }
}

private fun formatTimestamp(timestamp: Long): String {
    val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
    return dateTime.format(PDF_DATE_FORMATTER)
}

private fun formatLocalDateTime(dateTime: LocalDateTime): String = dateTime.format(PDF_DATE_FORMATTER)
