package com.reddy.vittify.presentation.ui.features.settings.rules

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.domain.model.rule.ActionType
import com.reddy.vittify.domain.model.rule.TransactionRule
import com.reddy.vittify.domain.usecase.BatchApplyResult
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFab
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLinearProgress
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuItem
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(
    onNavigateBack: () -> Unit,
    onNavigateToCreateRule: () -> Unit,
    onEditRule: (TransactionRule) -> Unit,
    rulesViewModel: RulesViewModel = hiltViewModel(),
    @Suppress("UNUSED_PARAMETER") blurEffects: Boolean = false
) {
    val uiState by rulesViewModel.uiState.collectAsStateWithLifecycle()
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var showResetDialog by remember { mutableStateOf(false) }
    var ruleToDelete by remember { mutableStateOf<TransactionRule?>(null) }
    var ruleToApplyToPast by remember { mutableStateOf<TransactionRule?>(null) }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.smart_rules),
                    showBackButton = true,
                    onBackClick = onNavigateBack,
                    actions = {
                        VittifyIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.reset_to_defaults),
                            onClick = { showResetDialog = true },
                            variant = VittifyIconButtonVariant.Standard
                        )
                    }
                ),
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            VittifyFab(
                onClick = onNavigateToCreateRule,
                contentDescription = stringResource(R.string.create_rule),
                label = stringResource(R.string.create_rule)
            )
        }
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            if (uiState.isLoading && !uiState.hasRules) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    VittifyLoadingIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = spacing.standard,
                        end = spacing.standard,
                        top = spacing.compact,
                        bottom = (sizes.fabSize + spacing.hero)
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    item(key = "intro_banner") {
                        VittifyInlineBanner(
                            title = stringResource(R.string.automatic_categorization),
                            message = stringResource(R.string.automatic_categorization_desc),
                            tone = VittifyBannerTone.Info,
                            icon = Icons.Rounded.AutoAwesome
                        )
                    }

                    if (!uiState.hasRules) {
                        item(key = "empty_rules") {
                            VittifyStateView(
                                title = stringResource(R.string.smart_rules),
                                message = stringResource(R.string.rules_explanation),
                                mode = VittifyStateMode.Empty,
                                icon = Icons.Rounded.AutoAwesome,
                                actionLabel = stringResource(R.string.create_rule),
                                onAction = onNavigateToCreateRule
                            )
                        }
                    } else {
                        uiState.groupedRules.forEach { (group, groupRules) ->
                            item(key = "header_${group.name}") {
                                VittifySectionHeader(
                                    title = groupTitle(group),
                                    modifier = Modifier.padding(top = spacing.tight)
                                )
                            }
                            ruleGroupItems(
                                groupKey = group.name,
                                groupRules = groupRules,
                                onToggle = { id, active -> rulesViewModel.toggleRule(id, active) },
                                onEdit = onEditRule,
                                onApplyToPast = { ruleToApplyToPast = it },
                                onDelete = { ruleToDelete = it }
                            )
                        }

                        item(key = "explanation_footer") {
                            VittifyInlineBanner(
                                message = stringResource(R.string.rules_explanation),
                                tone = VittifyBannerTone.Info,
                                icon = Icons.Rounded.Info,
                                modifier = Modifier.padding(top = spacing.tight)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        VittifyDialog(
            title = stringResource(R.string.reset_rules_title),
            message = stringResource(R.string.reset_rules_confirm),
            icon = Icons.Rounded.Refresh,
            tone = VittifyDialogTone.Warning,
            confirmLabel = stringResource(R.string.reset_to_defaults),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                rulesViewModel.resetToDefaults()
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
        )
    }

    ruleToDelete?.let { rule ->
        VittifyDialog(
            title = stringResource(R.string.delete_rule_title),
            message = stringResource(R.string.delete_rule_confirm, rule.name),
            icon = Icons.Rounded.Delete,
            tone = VittifyDialogTone.Destructive,
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                rulesViewModel.deleteRule(rule.id)
                ruleToDelete = null
            },
            onDismiss = { ruleToDelete = null }
        )
    }

    val batchProgress = uiState.batchApplyProgress
    val batchResult = uiState.batchApplyResult
    val activeRuleForBatch = ruleToApplyToPast

    if (activeRuleForBatch != null || batchProgress != null || batchResult != null) {
        RuleBatchApplyDialog(
            rule = activeRuleForBatch,
            progress = batchProgress,
            result = batchResult,
            onApplyAll = { rule ->
                rulesViewModel.applyRuleToPastTransactions(rule, applyToUncategorizedOnly = false)
            },
            onApplyUncategorized = { rule ->
                rulesViewModel.applyRuleToPastTransactions(rule, applyToUncategorizedOnly = true)
            },
            onDismiss = {
                ruleToApplyToPast = null
                rulesViewModel.clearBatchApplyResult()
            }
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.ruleGroupItems(
    groupKey: String,
    groupRules: ImmutableList<TransactionRule>,
    onToggle: (String, Boolean) -> Unit,
    onEdit: (TransactionRule) -> Unit,
    onApplyToPast: (TransactionRule) -> Unit,
    onDelete: (TransactionRule) -> Unit
) {
    itemsIndexed(
        items = groupRules,
        key = { _, rule -> "${groupKey}_${rule.id}" }
    ) { index, rule ->
        RuleItemRow(
            rule = rule,
            position = ListItemPosition.from(index, groupRules.size),
            onToggle = { onToggle(rule.id, !rule.isActive) },
            onEdit = { onEdit(rule) },
            onApplyToPast = { onApplyToPast(rule) },
            onDelete = { onDelete(rule) }
        )
    }
}

@Composable
private fun RuleItemRow(
    rule: TransactionRule,
    position: ListItemPosition,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onApplyToPast: () -> Unit,
    onDelete: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val semanticColors = VittifyTheme.colors
    var showMenu by remember { mutableStateOf(false) }

    val summaryText = ruleSummaryText(rule)
    val isBlockRule = rule.actions.any { it.actionType == ActionType.BLOCK }

    VittifyListItem(
        position = position,
        isHighlighted = rule.isActive,
        onClick = onEdit,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(
                    if (isBlockRule) Icons.Rounded.Block else Icons.Rounded.AutoAwesome
                ),
                tone = when {
                    !rule.isActive -> VittifyBadgeTone.NEUTRAL
                    isBlockRule -> VittifyBadgeTone.RED
                    else -> VittifyBadgeTone.BLUE
                }
            )
        },
        headline = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Text(
                    text = rule.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (rule.isActive) {
                    VittifyChip(
                        label = stringResource(R.string.priority_format, rule.priority),
                        variant = VittifyChipVariant.StatusTag,
                        accentColor = semanticColors.transfer,
                        compact = true
                    )
                }
            }
        },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                rule.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AnimatedVisibility(visible = summaryText != null) {
                    summaryText?.let { summary ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                modifier = Modifier.padding(end = spacing.micro).let {
                                    Modifier
                                },
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                Box {
                    VittifyIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more_options_desc),
                        onClick = { showMenu = true },
                        compactWidth = true,
                        iconSizeOverride = sizes.iconMd
                    )
                    VittifyDropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        VittifyDropdownMenuItem(
                            text = stringResource(R.string.edit_rule),
                            leadingIcon = Icons.Rounded.Edit,
                            position = ListItemPosition.Top,
                            onClick = {
                                showMenu = false
                                onEdit()
                            }
                        )
                        VittifyDropdownMenuItem(
                            text = stringResource(R.string.apply_to_past_transactions),
                            leadingIcon = Icons.Rounded.PlayArrow,
                            position = if (rule.isSystemTemplate) ListItemPosition.Bottom else ListItemPosition.Middle,
                            onClick = {
                                showMenu = false
                                onApplyToPast()
                            }
                        )
                        if (!rule.isSystemTemplate) {
                            VittifyDropdownMenuItem(
                                text = stringResource(R.string.delete),
                                leadingIcon = Icons.Rounded.Delete,
                                position = ListItemPosition.Bottom,
                                isDestructive = true,
                                onClick = {
                                    showMenu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
                VittifySwitch(
                    checked = rule.isActive,
                    onCheckedChange = { onToggle() }
                )
            }
        }
    )
}

@Composable
private fun RuleBatchApplyDialog(
    rule: TransactionRule?,
    progress: Pair<Int, Int>?,
    result: BatchApplyResult?,
    onApplyAll: (TransactionRule) -> Unit,
    onApplyUncategorized: (TransactionRule) -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing

    when {
        progress != null -> {
            val (processed, total) = progress
            val fraction = if (total > 0) (processed.toFloat() / total).coerceIn(0f, 1f) else 0f
            VittifyDialog(
                title = stringResource(R.string.applying_rule),
                icon = Icons.Rounded.AutoAwesome,
                tone = VittifyDialogTone.Info,
                dismissLabel = stringResource(R.string.close),
                onDismiss = {},
                bodyContent = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(spacing.compact),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        VittifyLinearProgress(
                            progress = fraction,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stringResource(R.string.processing_transactions_format, processed, total),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }

        result != null -> {
            VittifyDialog(
                title = stringResource(R.string.completed),
                icon = Icons.Rounded.CheckCircle,
                tone = if (result.errors.isEmpty()) VittifyDialogTone.Info else VittifyDialogTone.Warning,
                confirmLabel = stringResource(R.string.close),
                dismissLabel = stringResource(R.string.close),
                onConfirm = onDismiss,
                onDismiss = onDismiss,
                bodyContent = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(spacing.tight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.transactions_processed_format, result.totalProcessed),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (result.totalUpdated > 0) {
                            Text(
                                text = stringResource(R.string.transactions_updated_format, result.totalUpdated),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (result.totalDeleted > 0) {
                            Text(
                                text = stringResource(R.string.transactions_blocked_format, result.totalDeleted),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (result.errors.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.errors_count_format, result.errors.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }

        rule != null -> {
            VittifyDialog(
                title = stringResource(R.string.apply_rule_past_transactions_title),
                message = stringResource(R.string.apply_rule_to_existing_confirm, rule.name),
                icon = Icons.Rounded.PlayArrow,
                tone = VittifyDialogTone.Info,
                dismissLabel = stringResource(R.string.cancel),
                onDismiss = onDismiss,
                bodyContent = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(spacing.tight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.apply_rule_instruction),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VittifyButton(
                            text = "${stringResource(R.string.uncategorized)} — ${stringResource(R.string.apply_rule_option_uncategorized)}",
                            onClick = { onApplyUncategorized(rule) },
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Medium,
                            modifier = Modifier.fillMaxWidth()
                        )
                        VittifyButton(
                            text = "${stringResource(R.string.all)} — ${stringResource(R.string.apply_rule_option_all)}",
                            onClick = { onApplyAll(rule) },
                            variant = VittifyButtonVariant.Tonal,
                            size = VittifyButtonSize.Medium,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun groupTitle(group: RuleCategoryGroup): String = when (group) {
    RuleCategoryGroup.DAILY -> stringResource(R.string.rules_group_daily)
    RuleCategoryGroup.INCOME -> stringResource(R.string.rules_group_income)
    RuleCategoryGroup.RECURRING -> stringResource(R.string.rules_group_recurring)
    RuleCategoryGroup.BANKING -> stringResource(R.string.rules_group_banking)
    RuleCategoryGroup.HEALTHCARE -> stringResource(R.string.rules_group_healthcare)
    RuleCategoryGroup.OTHER -> stringResource(R.string.rules_group_other)
}

@Composable
private fun ruleSummaryText(rule: TransactionRule): String? = when {
    rule.name.contains("Small Payments", ignoreCase = true) -> stringResource(R.string.rule_summary_small_payments)
    rule.name.contains("UPI Cashback", ignoreCase = true) -> stringResource(R.string.rule_summary_upi_cashback)
    rule.name.contains("Salary", ignoreCase = true) -> stringResource(R.string.rule_summary_salary)
    rule.name.contains("Rent", ignoreCase = true) -> stringResource(R.string.rule_summary_rent)
    rule.name.contains("EMI", ignoreCase = true) -> stringResource(R.string.rule_summary_emi)
    rule.name.contains("Investment", ignoreCase = true) -> stringResource(R.string.rule_summary_investment)
    rule.name.contains("Subscription", ignoreCase = true) -> stringResource(R.string.rule_summary_subscription)
    rule.name.contains("Fuel", ignoreCase = true) -> stringResource(R.string.rule_summary_fuel)
    rule.name.contains("Healthcare", ignoreCase = true) -> stringResource(R.string.rule_summary_healthcare)
    rule.name.contains("Transfer", ignoreCase = true) -> stringResource(R.string.rule_summary_transfer)
    else -> null
}
