package com.reddy.vittify.presentation.ui.features.settings.rules

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.domain.model.rule.ActionType
import com.reddy.vittify.domain.model.rule.ConditionOperator
import com.reddy.vittify.domain.model.rule.LogicalOperator
import com.reddy.vittify.domain.model.rule.RuleAction
import com.reddy.vittify.domain.model.rule.RuleCondition
import com.reddy.vittify.domain.model.rule.TransactionField
import com.reddy.vittify.domain.model.rule.TransactionRule
import com.reddy.vittify.presentation.ui.components.CategorySelectionSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.foundation.VittifyFoldableSection
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuItem
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.features.categories.EditSubcategorySheet
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.IconResolutionUtils
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

private data class RulePreset(
    val label: String,
    val ruleName: String,
    val description: String,
    val conditions: List<RuleCondition>,
    val actionType: ActionType,
    val actionField: TransactionField,
    val actionValue: String
)

private val TRANSACTION_TYPE_OPTIONS = listOf("INCOME", "EXPENSE", "CREDIT", "TRANSFER", "INVESTMENT")
private val SUGGESTED_MERCHANTS = listOf("Amazon", "Swiggy", "Zomato", "Uber", "Netflix", "Google", "Flipkart")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateRuleScreen(
    onNavigateBack: () -> Unit,
    onSaveRule: (TransactionRule) -> Unit,
    existingRule: TransactionRule? = null,
    rulesViewModel: RulesViewModel = hiltViewModel()
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val categories by rulesViewModel.categories.collectAsStateWithLifecycle()
    val allSubcategories by rulesViewModel.allSubcategories.collectAsStateWithLifecycle()
    val accounts by rulesViewModel.accounts.collectAsStateWithLifecycle()
    val allTags by rulesViewModel.allTags.collectAsStateWithLifecycle()

    var ruleName by remember { mutableStateOf(existingRule?.name ?: "") }
    var description by remember { mutableStateOf(existingRule?.description ?: "") }
    var conditions by remember {
        mutableStateOf(
            existingRule?.conditions ?: listOf(
                RuleCondition(
                    field = TransactionField.MERCHANT,
                    operator = ConditionOperator.CONTAINS,
                    value = "",
                    logicalOperator = LogicalOperator.AND
                )
            )
        )
    }
    var actionType by remember {
        mutableStateOf(existingRule?.actions?.firstOrNull()?.actionType ?: ActionType.SET)
    }
    var actionField by remember {
        mutableStateOf(existingRule?.actions?.firstOrNull()?.field ?: TransactionField.CATEGORY)
    }
    var actionValue by remember {
        mutableStateOf(existingRule?.actions?.firstOrNull()?.value ?: "")
    }

    var templatesExpanded by remember { mutableStateOf(existingRule == null) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showAddSubcategorySheet by remember { mutableStateOf(false) }
    var targetCategoryForSubcategory by remember { mutableStateOf<CategoryEntity?>(null) }

    LaunchedEffect(existingRule?.id) {
        existingRule?.let { rule ->
            ruleName = rule.name
            description = rule.description ?: ""
            conditions = rule.conditions
            rule.actions.firstOrNull()?.let { action ->
                actionType = action.actionType
                actionField = action.field
                actionValue = action.value
            }
        }
    }

    val presets = remember {
        listOf(
            RulePreset(
                label = "Block OTPs",
                ruleName = "Block OTP Messages",
                description = "Ignore SMS messages containing OTP codes",
                conditions = listOf(RuleCondition(TransactionField.SMS_TEXT, ConditionOperator.CONTAINS, "OTP")),
                actionType = ActionType.BLOCK,
                actionField = TransactionField.CATEGORY,
                actionValue = ""
            ),
            RulePreset(
                label = "Skip < ₹10",
                ruleName = "Block Tiny Amounts",
                description = "Ignore test or tiny charges under 10",
                conditions = listOf(RuleCondition(TransactionField.AMOUNT, ConditionOperator.LESS_THAN, "10")),
                actionType = ActionType.BLOCK,
                actionField = TransactionField.CATEGORY,
                actionValue = ""
            ),
            RulePreset(
                label = "Small Food",
                ruleName = "Small Food Payments",
                description = "Auto-categorize small transactions as Food & Drinks",
                conditions = listOf(RuleCondition(TransactionField.AMOUNT, ConditionOperator.LESS_THAN, "200")),
                actionType = ActionType.SET,
                actionField = TransactionField.CATEGORY,
                actionValue = "Food & Drinks"
            ),
            RulePreset(
                label = "Rename AMZN",
                ruleName = "Standardize Amazon",
                description = "Clean up AMZN merchant labels to Amazon",
                conditions = listOf(RuleCondition(TransactionField.MERCHANT, ConditionOperator.CONTAINS, "AMZN")),
                actionType = ActionType.SET,
                actionField = TransactionField.MERCHANT,
                actionValue = "Amazon"
            ),
            RulePreset(
                label = "Salary Credits",
                ruleName = "Mark Credits as Income",
                description = "Tag credited SMS alerts as Income",
                conditions = listOf(RuleCondition(TransactionField.SMS_TEXT, ConditionOperator.CONTAINS, "credited")),
                actionType = ActionType.SET,
                actionField = TransactionField.TYPE,
                actionValue = "INCOME"
            )
        )
    }

    val allConditionsValid = conditions.all { it.value.isNotBlank() }
    val isValid = ruleName.isNotBlank() && allConditionsValid &&
        (actionType == ActionType.BLOCK || actionValue.isNotBlank())

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = if (existingRule != null) stringResource(R.string.edit_rule) else stringResource(R.string.create_rule),
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.compact,
                bottom = (sizes.fabSize + spacing.hero)
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            // Live plain-English rule preview card at top
            item(key = "live_sentence_preview") {
                LiveRuleSentenceCard(
                    conditions = conditions,
                    actionType = actionType,
                    actionField = actionField,
                    actionValue = actionValue,
                    accounts = accounts,
                    isReady = isValid
                )
            }

            // Optional collapsible starter examples
            item(key = "presets") {
                VittifyPlatter {
                    VittifyFoldableSection(
                        title = stringResource(R.string.quick_templates),
                        subtitle = "Tap an example to fill conditions & action automatically",
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        expanded = templatesExpanded,
                        onToggle = { templatesExpanded = !templatesExpanded }
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalArrangement = Arrangement.spacedBy(spacing.tight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            presets.forEach { preset ->
                                VittifyChip(
                                    label = preset.label,
                                    variant = VittifyChipVariant.Action,
                                    compact = true,
                                    onClick = {
                                        ruleName = preset.ruleName
                                        description = preset.description
                                        conditions = preset.conditions
                                        actionType = preset.actionType
                                        actionField = preset.actionField
                                        actionValue = preset.actionValue
                                        templatesExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Step 1: Rule Identity
            item(key = "basic_info") {
                VittifyPlatter {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                        StepSectionHeader(
                            stepNumber = "1",
                            title = "Name your rule",
                            subtitle = "Give it a short, recognizable label"
                        )
                        VittifyTextField(
                            value = ruleName,
                            onValueChange = { ruleName = it },
                            label = stringResource(R.string.rule_name_label),
                            placeholder = stringResource(R.string.rule_name_placeholder),
                            leadingIcon = Icons.Rounded.Edit,
                            isRequired = true,
                            singleLine = true
                        )
                        VittifyTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = stringResource(R.string.description_optional_label),
                            placeholder = stringResource(R.string.description_placeholder),
                            leadingIcon = Icons.Rounded.Description,
                            singleLine = false,
                            maxLines = 2
                        )
                    }
                }
            }

            // Step 2: IF Conditions
            item(key = "conditions") {
                ConditionsSection(
                    conditions = conditions,
                    accounts = accounts,
                    onConditionsChange = { conditions = it }
                )
            }

            // Step 3: THEN Action
            item(key = "action") {
                ActionSection(
                    actionType = actionType,
                    actionField = actionField,
                    actionValue = actionValue,
                    accounts = accounts,
                    allTags = allTags,
                    onActionTypeChange = { nextType ->
                        actionType = nextType
                        if (nextType == ActionType.BLOCK) actionValue = ""
                    },
                    onActionFieldChange = { nextField ->
                        actionField = nextField
                        actionValue = ""
                        actionType = when {
                            actionType == ActionType.BLOCK -> ActionType.BLOCK
                            nextField == TransactionField.TAG || nextField == TransactionField.PERSON -> {
                                if (actionType == ActionType.REMOVE_TAG) ActionType.REMOVE_TAG else ActionType.ADD_TAG
                            }
                            actionType == ActionType.ADD_TAG || actionType == ActionType.REMOVE_TAG -> ActionType.SET
                            else -> actionType
                        }
                    },
                    onActionValueChange = { actionValue = it },
                    onOpenCategorySheet = { showCategorySheet = true }
                )
            }

            item(key = "save_button") {
                VittifyButton(
                    text = if (existingRule != null) stringResource(R.string.save_changes) else stringResource(R.string.save),
                    onClick = {
                        val rule = TransactionRule(
                            id = existingRule?.id ?: UUID.randomUUID().toString(),
                            name = ruleName.trim(),
                            description = description.trim().takeIf { it.isNotBlank() },
                            priority = existingRule?.priority ?: 100,
                            conditions = conditions,
                            actions = listOf(
                                RuleAction(
                                    field = actionField,
                                    actionType = actionType,
                                    value = if (actionType == ActionType.BLOCK) "" else actionValue.trim()
                                )
                            ),
                            isActive = existingRule?.isActive ?: true,
                            isSystemTemplate = existingRule?.isSystemTemplate ?: false,
                            createdAt = existingRule?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                        onSaveRule(rule)
                        onNavigateBack()
                    },
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Large,
                    state = if (isValid) VittifyButtonState.Default else VittifyButtonState.Disabled,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showCategorySheet) {
        VittifyModalBottomSheet(
            onDismissRequest = { showCategorySheet = false }
        ) {
            CategorySelectionSheet(
                categories = categories,
                subcategoriesMap = allSubcategories,
                onSelectionComplete = { category, subcategory ->
                    actionValue = if (actionField == TransactionField.SUBCATEGORY) {
                        subcategory?.name ?: category.name
                    } else {
                        category.name
                    }
                    showCategorySheet = false
                },
                onDismiss = { showCategorySheet = false },
                onAddSubcategory = { category ->
                    targetCategoryForSubcategory = category
                    showAddSubcategorySheet = true
                }
            )
        }
    }

    val targetCategory = targetCategoryForSubcategory
    if (showAddSubcategorySheet && targetCategory != null) {
        val context = LocalContext.current
        VittifyModalBottomSheet(
            onDismissRequest = { showAddSubcategorySheet = false }
        ) {
            EditSubcategorySheet(
                subcategory = null,
                categoryColor = targetCategory.color,
                categoryIconResId = IconResolutionUtils.nameToResId(context, targetCategory.iconName),
                onDismiss = { showAddSubcategorySheet = false },
                onSave = { name, iconResId, iconName, color ->
                    rulesViewModel.saveSubcategory(targetCategory.id, name, iconResId, iconName, color)
                    showAddSubcategorySheet = false
                }
            )
        }
    }
}

@Composable
private fun StepSectionHeader(
    stepNumber: String,
    title: String,
    subtitle: String
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        Box(
            modifier = Modifier
                .size(sizes.toastBadge)
                .clip(shapes.pill)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LiveRuleSentenceCard(
    conditions: List<RuleCondition>,
    actionType: ActionType,
    actionField: TransactionField,
    actionValue: String,
    accounts: ImmutableList<AccountBalanceEntity>,
    isReady: Boolean
) {
    val spacing = VittifyTheme.spacing
    val colors = VittifyTheme.colors

    val whenSummary = remember(conditions, accounts) {
        conditions.joinToString(" and ") { cond ->
            val fieldLabel = cond.field.humanLabel()
            val opLabel = cond.operator.humanLabel(cond.field)
            val valText = when {
                cond.value.isBlank() -> "…"
                cond.field == TransactionField.ACCOUNT -> accounts.firstOrNull {
                    it.id == cond.value || "${it.bankName}|${it.accountLast4}" == cond.value
                }?.let { "${it.bankName} ••${it.accountLast4}" } ?: cond.value
                cond.field == TransactionField.TYPE -> cond.value.lowercase().replaceFirstChar { it.uppercase() }
                else -> "\"${cond.value}\""
            }
            "$fieldLabel $opLabel $valText"
        }
    }

    val thenSummary = remember(actionType, actionField, actionValue, accounts) {
        if (actionType == ActionType.BLOCK) {
            "ignore and block the SMS"
        } else if (actionType == ActionType.ADD_TAG || actionType == ActionType.REMOVE_TAG) {
            val verb = if (actionType == ActionType.ADD_TAG) "add" else "remove"
            val fieldLabel = actionField.humanLabel().lowercase()
            val valText = if (actionValue.isBlank()) "…" else "\"$actionValue\""
            "$verb $fieldLabel $valText"
        } else {
            val verb = when (actionType) {
                ActionType.APPEND -> "append to"
                ActionType.PREPEND -> "prepend to"
                else -> "set"
            }
            val fieldLabel = actionField.humanLabel().lowercase()
            val valText = when {
                actionValue.isBlank() -> "…"
                actionField == TransactionField.ACCOUNT -> accounts.firstOrNull {
                    it.id == actionValue || "${it.bankName}|${it.accountLast4}" == actionValue
                }?.let { "${it.bankName} ••${it.accountLast4}" } ?: actionValue
                else -> "\"$actionValue\""
            }
            "$verb $fieldLabel to $valText"
        }
    }

    VittifyPlatter(
        containerColor = if (isReady) {
            colors.successContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Icon(
                    imageVector = if (isReady) Icons.Rounded.CheckCircle else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isReady) colors.success else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isReady) "Rule is ready" else "How this rule will read",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Surface(
                    shape = VittifyTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "IF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = spacing.tight, vertical = spacing.hairline)
                    )
                }
                Text(
                    text = whenSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Surface(
                    shape = VittifyTheme.shapes.small,
                    color = if (actionType == ActionType.BLOCK) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                ) {
                    Text(
                        text = "THEN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (actionType == ActionType.BLOCK) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier.padding(horizontal = spacing.tight, vertical = spacing.hairline)
                    )
                }
                Text(
                    text = thenSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionsSection(
    conditions: List<RuleCondition>,
    accounts: ImmutableList<AccountBalanceEntity>,
    onConditionsChange: (List<RuleCondition>) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val semanticColors = VittifyTheme.colors

    val conditionFieldOptions = listOf(
        TransactionField.MERCHANT to stringResource(R.string.field_merchant),
        TransactionField.SMS_TEXT to stringResource(R.string.field_sms_text),
        TransactionField.AMOUNT to stringResource(R.string.field_amount),
        TransactionField.TYPE to stringResource(R.string.field_transaction_type),
        TransactionField.BANK_NAME to stringResource(R.string.field_bank_name),
        TransactionField.ACCOUNT to stringResource(R.string.account),
        TransactionField.CATEGORY to stringResource(R.string.field_category),
        TransactionField.SUBCATEGORY to stringResource(R.string.field_subcategory)
    )

    VittifyPlatter {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    StepSectionHeader(
                        stepNumber = "2",
                        title = "When this happens (IF)",
                        subtitle = "All conditions below must match"
                    )
                }
                VittifyButton(
                    text = stringResource(R.string.add),
                    onClick = {
                        onConditionsChange(
                            conditions + RuleCondition(
                                field = TransactionField.MERCHANT,
                                operator = ConditionOperator.CONTAINS,
                                value = "",
                                logicalOperator = LogicalOperator.AND
                            )
                        )
                    },
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Compact,
                    leadingIcon = Icons.Rounded.Add
                )
            }

            conditions.forEachIndexed { index, condition ->
                if (index > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        VittifyChip(
                            label = "AND",
                            variant = VittifyChipVariant.StatusTag,
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                var fieldMenuExpanded by remember { mutableStateOf(false) }
                var showAccountSheet by remember { mutableStateOf(false) }

                Surface(
                    shape = VittifyTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.compact),
                        verticalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(VittifyTheme.sizes.iconSm)
                                )
                                Text(
                                    text = stringResource(R.string.condition_n_format, index + 1),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (conditions.size > 1) {
                                VittifyIconButton(
                                    icon = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.delete),
                                    onClick = {
                                        onConditionsChange(conditions.filterIndexed { i, _ -> i != index })
                                    },
                                    tintOverride = semanticColors.expense,
                                    compactWidth = true
                                )
                            }
                        }

                        Box {
                            VittifyPickerField(
                                label = "Check this detail",
                                value = conditionFieldOptions.firstOrNull { it.first == condition.field }?.second
                                    ?: condition.field.name,
                                placeholder = stringResource(R.string.field_label),
                                isRequired = true,
                                onClick = { fieldMenuExpanded = true }
                            )
                            VittifyDropdownMenu(
                                expanded = fieldMenuExpanded,
                                onDismissRequest = { fieldMenuExpanded = false }
                            ) {
                                conditionFieldOptions.forEachIndexed { menuIndex, (field, label) ->
                                    VittifyDropdownMenuItem(
                                        text = label,
                                        position = ListItemPosition.from(menuIndex, conditionFieldOptions.size),
                                        onClick = {
                                            val nextOp = if (field == TransactionField.AMOUNT) {
                                                ConditionOperator.LESS_THAN
                                            } else {
                                                ConditionOperator.CONTAINS
                                            }
                                            val nextVal = if (field == TransactionField.TYPE) "EXPENSE" else ""
                                            onConditionsChange(
                                                conditions.mapIndexed { i, item ->
                                                    if (i == index) {
                                                        item.copy(field = field, operator = nextOp, value = nextVal)
                                                    } else {
                                                        item
                                                    }
                                                }
                                            )
                                            fieldMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        val operators = if (condition.field == TransactionField.AMOUNT) {
                            listOf(
                                ConditionOperator.LESS_THAN to "Less than (<)",
                                ConditionOperator.GREATER_THAN to "Greater than (>)",
                                ConditionOperator.EQUALS to "Equals (=)"
                            )
                        } else {
                            listOf(
                                ConditionOperator.CONTAINS to "Contains",
                                ConditionOperator.EQUALS to "Exactly equals",
                                ConditionOperator.STARTS_WITH to "Starts with"
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalArrangement = Arrangement.spacedBy(spacing.tight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            operators.forEach { (op, label) ->
                                VittifyChip(
                                    label = label,
                                    selected = condition.operator == op,
                                    variant = VittifyChipVariant.Filter,
                                    compact = true,
                                    onClick = {
                                        onConditionsChange(
                                            conditions.mapIndexed { i, item ->
                                                if (i == index) item.copy(operator = op) else item
                                            }
                                        )
                                    }
                                )
                            }
                        }

                        when (condition.field) {
                            TransactionField.TYPE -> {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                    verticalArrangement = Arrangement.spacedBy(spacing.tight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    TRANSACTION_TYPE_OPTIONS.forEach { type ->
                                        VittifyChip(
                                            label = type.lowercase().replaceFirstChar { it.uppercase() },
                                            selected = condition.value == type,
                                            variant = VittifyChipVariant.Filter,
                                            compact = true,
                                            onClick = {
                                                onConditionsChange(
                                                    conditions.mapIndexed { i, item ->
                                                        if (i == index) item.copy(value = type) else item
                                                    }
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            TransactionField.ACCOUNT -> {
                                val selectedAccount = accounts.firstOrNull {
                                    it.id == condition.value || "${it.bankName}|${it.accountLast4}" == condition.value
                                }
                                VittifyPickerField(
                                    label = stringResource(R.string.account),
                                    value = selectedAccount?.let { "${it.bankName} (${it.accountLast4})" },
                                    placeholder = stringResource(R.string.account),
                                    isRequired = true,
                                    onClick = { showAccountSheet = true }
                                )
                                if (showAccountSheet) {
                                    val options = accounts.map { account ->
                                        VittifySelectionOption(
                                            key = account.id,
                                            title = "${account.bankName} (${account.accountLast4})"
                                        )
                                    }.toImmutableList()
                                    VittifySelectionBottomSheet(
                                        title = stringResource(R.string.account),
                                        options = options,
                                        selectedKeys = persistentSetOf(selectedAccount?.id ?: condition.value),
                                        onSingleSelect = { picked ->
                                            onConditionsChange(
                                                conditions.mapIndexed { i, item ->
                                                    if (i == index) item.copy(value = picked) else item
                                                }
                                            )
                                            showAccountSheet = false
                                        },
                                        onDismiss = { showAccountSheet = false }
                                    )
                                }
                            }

                            else -> {
                                VittifyTextField(
                                    value = condition.value,
                                    onValueChange = { newValue ->
                                        onConditionsChange(
                                            conditions.mapIndexed { i, item ->
                                                if (i == index) item.copy(value = newValue) else item
                                            }
                                        )
                                    },
                                    label = "Match text or value",
                                    isRequired = true,
                                    placeholder = when (condition.field) {
                                        TransactionField.AMOUNT -> "e.g., 200"
                                        TransactionField.MERCHANT -> "e.g., Swiggy"
                                        TransactionField.SMS_TEXT -> "e.g., salary or OTP"
                                        TransactionField.SUBCATEGORY -> "e.g., Rent"
                                        TransactionField.CATEGORY -> "e.g., Food"
                                        TransactionField.BANK_NAME -> "e.g., HDFC Bank"
                                        else -> "Enter value"
                                    },
                                    keyboardOptions = if (condition.field == TransactionField.AMOUNT) {
                                        KeyboardOptions(keyboardType = KeyboardType.Number)
                                    } else {
                                        KeyboardOptions.Default
                                    },
                                    singleLine = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class RuleActionMode {
    MODIFY,
    BLOCK
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionSection(
    actionType: ActionType,
    actionField: TransactionField,
    actionValue: String,
    accounts: ImmutableList<AccountBalanceEntity>,
    allTags: ImmutableList<TagEntity>,
    onActionTypeChange: (ActionType) -> Unit,
    onActionFieldChange: (TransactionField) -> Unit,
    onActionValueChange: (String) -> Unit,
    onOpenCategorySheet: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    var actionFieldMenuExpanded by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }

    val selectedMode = if (actionType == ActionType.BLOCK) RuleActionMode.BLOCK else RuleActionMode.MODIFY
    val modeOptions = remember {
        persistentListOf(
            VittifySwitcherOption(RuleActionMode.MODIFY, "Update Field", Icons.AutoMirrored.Rounded.ArrowForward),
            VittifySwitcherOption(RuleActionMode.BLOCK, "Block SMS", Icons.Rounded.Block)
        )
    }

    val modifyModes = remember {
        listOf(
            ActionType.SET to "Set to",
            ActionType.APPEND to "Add at end",
            ActionType.PREPEND to "Add at start"
        )
    }

    val tagModes = remember {
        listOf(
            ActionType.ADD_TAG to "Add",
            ActionType.REMOVE_TAG to "Remove"
        )
    }

    val actionFieldOptions = listOf(
        TransactionField.CATEGORY to stringResource(R.string.action_set_category),
        TransactionField.SUBCATEGORY to stringResource(R.string.action_set_subcategory),
        TransactionField.MERCHANT to stringResource(R.string.action_set_merchant),
        TransactionField.TYPE to stringResource(R.string.action_set_type),
        TransactionField.ACCOUNT to stringResource(R.string.account),
        TransactionField.TAG to "Tag / Event",
        TransactionField.PERSON to "Person"
    )

    VittifyPlatter {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            StepSectionHeader(
                stepNumber = "3",
                title = "Do this automatically (THEN)",
                subtitle = "Choose whether to update details or ignore the message"
            )

            VittifySegmentedSwitcher(
                options = modeOptions,
                selected = selectedMode,
                onSelect = { mode ->
                    if (mode == RuleActionMode.BLOCK) {
                        onActionTypeChange(ActionType.BLOCK)
                    } else if (actionType == ActionType.BLOCK) {
                        onActionTypeChange(ActionType.SET)
                    }
                },
                style = VittifySwitcherStyle.Standard
            )

            AnimatedVisibility(visible = selectedMode == RuleActionMode.BLOCK) {
                VittifyInlineBanner(
                    title = "Ignore matching SMS",
                    message = "When a message matches your conditions, Vittify will skip importing it.",
                    tone = VittifyBannerTone.Warning,
                    icon = Icons.Rounded.Block
                )
            }

            AnimatedVisibility(visible = selectedMode == RuleActionMode.MODIFY) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    Box {
                        VittifyPickerField(
                            label = "Which detail to update",
                            value = actionFieldOptions.firstOrNull { it.first == actionField }?.second
                                ?: actionField.name,
                            placeholder = stringResource(R.string.field_label),
                            isRequired = true,
                            onClick = { actionFieldMenuExpanded = true }
                        )
                        VittifyDropdownMenu(
                            expanded = actionFieldMenuExpanded,
                            onDismissRequest = { actionFieldMenuExpanded = false }
                        ) {
                            actionFieldOptions.forEachIndexed { idx, (field, label) ->
                                VittifyDropdownMenuItem(
                                    text = label,
                                    position = ListItemPosition.from(idx, actionFieldOptions.size),
                                    onClick = {
                                        onActionFieldChange(field)
                                        actionFieldMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (actionField == TransactionField.MERCHANT) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            modifyModes.forEach { (type, label) ->
                                VittifyChip(
                                    label = label,
                                    selected = actionType == type,
                                    variant = VittifyChipVariant.Filter,
                                    compact = true,
                                    onClick = { onActionTypeChange(type) }
                                )
                            }
                        }
                    }

                    if (actionField == TransactionField.TAG || actionField == TransactionField.PERSON) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            tagModes.forEach { (type, label) ->
                                VittifyChip(
                                    label = label,
                                    selected = actionType == type,
                                    variant = VittifyChipVariant.Filter,
                                    compact = true,
                                    onClick = { onActionTypeChange(type) }
                                )
                            }
                        }
                    }

                    when (actionField) {
                        TransactionField.TAG, TransactionField.PERSON -> {
                            val targetType = if (actionField == TransactionField.PERSON) TagType.PERSON else TagType.TAG
                            val suggestions = remember(allTags, targetType) {
                                allTags.filter { it.type == targetType && !it.isArchived }
                            }
                            if (suggestions.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                    verticalArrangement = Arrangement.spacedBy(spacing.tight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    suggestions.forEach { tag ->
                                        VittifyChip(
                                            label = tag.name,
                                            selected = actionValue.equals(tag.name, ignoreCase = true),
                                            variant = VittifyChipVariant.Filter,
                                            compact = true,
                                            onClick = { onActionValueChange(tag.name) }
                                        )
                                    }
                                }
                            }
                            VittifyTextField(
                                value = actionValue,
                                onValueChange = onActionValueChange,
                                label = if (targetType == TagType.PERSON) "Person name" else "Tag name",
                                placeholder = if (targetType == TagType.PERSON) "e.g., Mom" else "e.g., Pregnancy",
                                isRequired = true,
                                singleLine = true
                            )
                        }

                        TransactionField.CATEGORY -> {
                            VittifyPickerField(
                                label = stringResource(R.string.field_category),
                                value = actionValue.takeIf { it.isNotBlank() },
                                placeholder = stringResource(R.string.choose_category),
                                leadingIcon = Icons.Rounded.Category,
                                isRequired = true,
                                onClick = onOpenCategorySheet
                            )
                        }

                        TransactionField.SUBCATEGORY -> {
                            VittifyPickerField(
                                label = stringResource(R.string.field_subcategory),
                                value = actionValue.takeIf { it.isNotBlank() },
                                placeholder = stringResource(R.string.choose_category),
                                leadingIcon = Icons.Rounded.Category,
                                isRequired = true,
                                onClick = onOpenCategorySheet
                            )
                        }

                        TransactionField.TYPE -> {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                verticalArrangement = Arrangement.spacedBy(spacing.tight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TRANSACTION_TYPE_OPTIONS.forEach { type ->
                                    VittifyChip(
                                        label = type.lowercase().replaceFirstChar { it.uppercase() },
                                        selected = actionValue.equals(type, ignoreCase = true),
                                        variant = VittifyChipVariant.Filter,
                                        compact = true,
                                        onClick = { onActionValueChange(type) }
                                    )
                                }
                            }
                        }

                        TransactionField.ACCOUNT -> {
                            val selectedAccount = accounts.firstOrNull {
                                it.id == actionValue || "${it.bankName}|${it.accountLast4}" == actionValue
                            }
                            VittifyPickerField(
                                label = stringResource(R.string.account),
                                value = selectedAccount?.let { "${it.bankName} (${it.accountLast4})" },
                                placeholder = stringResource(R.string.account),
                                isRequired = true,
                                onClick = { showAccountSheet = true }
                            )
                            if (showAccountSheet) {
                                val options = accounts.map { account ->
                                    VittifySelectionOption(
                                        key = account.id,
                                        title = "${account.bankName} (${account.accountLast4})"
                                    )
                                }.toImmutableList()
                                VittifySelectionBottomSheet(
                                    title = stringResource(R.string.account),
                                    options = options,
                                    selectedKeys = persistentSetOf(selectedAccount?.id ?: actionValue),
                                    onSingleSelect = { picked ->
                                        onActionValueChange(picked)
                                        showAccountSheet = false
                                    },
                                    onDismiss = { showAccountSheet = false }
                                )
                            }
                        }

                        TransactionField.MERCHANT -> {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                verticalArrangement = Arrangement.spacedBy(spacing.tight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SUGGESTED_MERCHANTS.forEach { merchant ->
                                    VittifyChip(
                                        label = merchant,
                                        selected = actionValue == merchant,
                                        variant = VittifyChipVariant.Action,
                                        compact = true,
                                        onClick = { onActionValueChange(merchant) }
                                    )
                                }
                            }
                            VittifyTextField(
                                value = actionValue,
                                onValueChange = onActionValueChange,
                                label = stringResource(R.string.field_merchant),
                                placeholder = "e.g., Amazon",
                                isRequired = true,
                                singleLine = true
                            )
                        }

                        else -> {
                            VittifyTextField(
                                value = actionValue,
                                onValueChange = onActionValueChange,
                                label = stringResource(R.string.value_label),
                                placeholder = "Enter value",
                                isRequired = true,
                                singleLine = true
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun TransactionField.humanLabel(): String = when (this) {
    TransactionField.AMOUNT -> "Amount"
    TransactionField.TYPE -> "Type"
    TransactionField.CATEGORY -> "Category"
    TransactionField.SUBCATEGORY -> "Subcategory"
    TransactionField.MERCHANT -> "Merchant"
    TransactionField.SMS_TEXT -> "SMS text"
    TransactionField.BANK_NAME -> "Bank"
    TransactionField.ACCOUNT -> "Account"
    TransactionField.NARRATION -> "Narration"
    TransactionField.TAG -> "Tag"
    TransactionField.PERSON -> "Person"
}

private fun ConditionOperator.humanLabel(field: TransactionField): String = when (this) {
    ConditionOperator.LESS_THAN -> "is less than"
    ConditionOperator.GREATER_THAN -> "is greater than"
    ConditionOperator.EQUALS -> if (field == TransactionField.AMOUNT) "equals" else "is"
    ConditionOperator.CONTAINS -> "contains"
    ConditionOperator.STARTS_WITH -> "starts with"
    ConditionOperator.ENDS_WITH -> "ends with"
    ConditionOperator.REGEX_MATCHES -> "matches"
    else -> name.lowercase().replace('_', ' ')
}
