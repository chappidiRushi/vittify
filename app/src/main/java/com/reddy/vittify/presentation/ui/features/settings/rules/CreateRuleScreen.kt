package com.reddy.vittify.presentation.ui.features.settings.rules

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuItem
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.features.categories.EditSubcategorySheet
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.IconResolutionUtils
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

private data class RulePreset(
    val label: String,
    val ruleName: String,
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

    var ruleName by remember { mutableStateOf(existingRule?.name ?: "") }
    var description by remember { mutableStateOf(existingRule?.description ?: "") }
    var conditions by remember {
        mutableStateOf(
            existingRule?.conditions ?: listOf(
                RuleCondition(
                    field = TransactionField.AMOUNT,
                    operator = ConditionOperator.LESS_THAN,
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
                label = "Block OTP Messages",
                ruleName = "Block OTP Messages",
                conditions = listOf(RuleCondition(TransactionField.SMS_TEXT, ConditionOperator.CONTAINS, "OTP")),
                actionType = ActionType.BLOCK,
                actionField = TransactionField.CATEGORY,
                actionValue = ""
            ),
            RulePreset(
                label = "Block Small Transactions",
                ruleName = "Block Small Transactions",
                conditions = listOf(RuleCondition(TransactionField.AMOUNT, ConditionOperator.LESS_THAN, "10")),
                actionType = ActionType.BLOCK,
                actionField = TransactionField.CATEGORY,
                actionValue = ""
            ),
            RulePreset(
                label = "Small Food Payments",
                ruleName = "Small Food Payments",
                conditions = listOf(RuleCondition(TransactionField.AMOUNT, ConditionOperator.LESS_THAN, "200")),
                actionType = ActionType.SET,
                actionField = TransactionField.CATEGORY,
                actionValue = "Food & Drinks"
            ),
            RulePreset(
                label = "Standardize Merchant",
                ruleName = "Standardize Merchant Name",
                conditions = listOf(RuleCondition(TransactionField.MERCHANT, ConditionOperator.CONTAINS, "AMZN")),
                actionType = ActionType.SET,
                actionField = TransactionField.MERCHANT,
                actionValue = "Amazon"
            ),
            RulePreset(
                label = "Mark Credits as Income",
                ruleName = "Mark Credits as Income",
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
            item(key = "presets") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = stringResource(R.string.quick_templates))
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
                                    conditions = preset.conditions
                                    actionType = preset.actionType
                                    actionField = preset.actionField
                                    actionValue = preset.actionValue
                                }
                            )
                        }
                    }
                }
            }

            item(key = "basic_info") {
                VittifyPlatter {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                        VittifyTextField(
                            value = ruleName,
                            onValueChange = { ruleName = it },
                            label = stringResource(R.string.rule_name_label),
                            placeholder = stringResource(R.string.rule_name_placeholder),
                            leadingIcon = Icons.Rounded.Edit,
                            singleLine = true
                        )
                        VittifyTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = stringResource(R.string.description_optional_label),
                            placeholder = stringResource(R.string.description_placeholder),
                            leadingIcon = Icons.Rounded.Description,
                            singleLine = false,
                            maxLines = 3
                        )
                    }
                }
            }

            item(key = "conditions") {
                ConditionsSection(
                    conditions = conditions,
                    accounts = accounts,
                    onConditionsChange = { conditions = it }
                )
            }

            item(key = "action") {
                ActionSection(
                    actionType = actionType,
                    actionField = actionField,
                    actionValue = actionValue,
                    accounts = accounts,
                    onActionTypeChange = { nextType ->
                        actionType = nextType
                        if (nextType == ActionType.BLOCK) actionValue = ""
                    },
                    onActionFieldChange = { nextField ->
                        actionField = nextField
                        actionValue = ""
                    },
                    onActionValueChange = { actionValue = it },
                    onOpenCategorySheet = { showCategorySheet = true }
                )
            }

            if (isValid) {
                item(key = "preview") {
                    RulePreviewBanner(
                        conditions = conditions,
                        actionType = actionType,
                        actionField = actionField,
                        actionValue = actionValue
                    )
                }
            }

            item(key = "save_button") {
                VittifyButton(
                    text = stringResource(R.string.save),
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
        TransactionField.AMOUNT to stringResource(R.string.field_amount),
        TransactionField.TYPE to stringResource(R.string.field_transaction_type),
        TransactionField.CATEGORY to stringResource(R.string.field_category),
        TransactionField.SUBCATEGORY to stringResource(R.string.field_subcategory),
        TransactionField.MERCHANT to stringResource(R.string.field_merchant),
        TransactionField.SMS_TEXT to stringResource(R.string.field_sms_text),
        TransactionField.BANK_NAME to stringResource(R.string.field_bank_name),
        TransactionField.ACCOUNT to stringResource(R.string.account)
    )

    VittifyPlatter {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.conditions_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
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
                var fieldMenuExpanded by remember { mutableStateOf(false) }
                var showAccountSheet by remember { mutableStateOf(false) }

                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.condition_n_format, index + 1),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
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
                            label = stringResource(R.string.field_label),
                            value = conditionFieldOptions.firstOrNull { it.first == condition.field }?.second
                                ?: condition.field.name,
                            placeholder = stringResource(R.string.field_label),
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
                            ConditionOperator.LESS_THAN to "<",
                            ConditionOperator.GREATER_THAN to ">",
                            ConditionOperator.EQUALS to "="
                        )
                    } else {
                        listOf(
                            ConditionOperator.CONTAINS to "contains",
                            ConditionOperator.EQUALS to "equals",
                            ConditionOperator.STARTS_WITH to "starts with"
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
                                "${it.bankName}|${it.accountLast4}" == condition.value
                            }
                            VittifyPickerField(
                                label = stringResource(R.string.account),
                                value = selectedAccount?.let { "${it.bankName} (${it.accountLast4})" },
                                placeholder = stringResource(R.string.account),
                                onClick = { showAccountSheet = true }
                            )
                            if (showAccountSheet) {
                                val options = accounts.map { account ->
                                    val key = "${account.bankName}|${account.accountLast4}"
                                    VittifySelectionOption(
                                        key = key,
                                        title = "${account.bankName} (${account.accountLast4})"
                                    )
                                }.toImmutableList()
                                VittifySelectionBottomSheet(
                                    title = stringResource(R.string.account),
                                    options = options,
                                    selectedKeys = persistentSetOf(condition.value),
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
                                label = stringResource(R.string.value_label),
                                placeholder = when (condition.field) {
                                    TransactionField.AMOUNT -> "e.g., 200"
                                    TransactionField.MERCHANT -> "e.g., Swiggy"
                                    TransactionField.SMS_TEXT -> "e.g., salary"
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionSection(
    actionType: ActionType,
    actionField: TransactionField,
    actionValue: String,
    accounts: ImmutableList<AccountBalanceEntity>,
    onActionTypeChange: (ActionType) -> Unit,
    onActionFieldChange: (TransactionField) -> Unit,
    onActionValueChange: (String) -> Unit,
    onOpenCategorySheet: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    var actionTypeMenuExpanded by remember { mutableStateOf(false) }
    var actionFieldMenuExpanded by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }

    val actionTypeOptions = listOf(
        ActionType.BLOCK to stringResource(R.string.action_block_transaction),
        ActionType.SET to stringResource(R.string.action_set_field),
        ActionType.APPEND to "Append to Field",
        ActionType.PREPEND to "Prepend to Field"
    )
    val actionFieldOptions = listOf(
        TransactionField.CATEGORY to stringResource(R.string.action_set_category),
        TransactionField.SUBCATEGORY to stringResource(R.string.action_set_subcategory),
        TransactionField.MERCHANT to stringResource(R.string.action_set_merchant),
        TransactionField.TYPE to stringResource(R.string.action_set_type),
        TransactionField.ACCOUNT to stringResource(R.string.account)
    )

    VittifyPlatter {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.then_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box {
                VittifyPickerField(
                    label = stringResource(R.string.then_title),
                    value = actionTypeOptions.firstOrNull { it.first == actionType }?.second ?: actionType.name,
                    placeholder = stringResource(R.string.then_title),
                    onClick = { actionTypeMenuExpanded = true }
                )
                VittifyDropdownMenu(
                    expanded = actionTypeMenuExpanded,
                    onDismissRequest = { actionTypeMenuExpanded = false }
                ) {
                    actionTypeOptions.forEachIndexed { idx, (type, label) ->
                        VittifyDropdownMenuItem(
                            text = label,
                            position = ListItemPosition.from(idx, actionTypeOptions.size),
                            onClick = {
                                onActionTypeChange(type)
                                actionTypeMenuExpanded = false
                            }
                        )
                    }
                }
            }

            if (actionType == ActionType.BLOCK) {
                VittifyInlineBanner(
                    message = stringResource(R.string.action_block_transaction),
                    tone = VittifyBannerTone.Warning,
                    icon = Icons.Rounded.Block
                )
            } else {
                Box {
                    VittifyPickerField(
                        label = stringResource(R.string.field_label),
                        value = actionFieldOptions.firstOrNull { it.first == actionField }?.second
                            ?: actionField.name,
                        placeholder = stringResource(R.string.field_label),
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

                when (actionField) {
                    TransactionField.CATEGORY -> {
                        VittifyPickerField(
                            label = stringResource(R.string.field_category),
                            value = actionValue.takeIf { it.isNotBlank() },
                            placeholder = stringResource(R.string.choose_category),
                            leadingIcon = Icons.Rounded.Category,
                            onClick = onOpenCategorySheet
                        )
                    }

                    TransactionField.SUBCATEGORY -> {
                        VittifyPickerField(
                            label = stringResource(R.string.field_subcategory),
                            value = actionValue.takeIf { it.isNotBlank() },
                            placeholder = stringResource(R.string.choose_category),
                            leadingIcon = Icons.Rounded.Category,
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
                            "${it.bankName}|${it.accountLast4}" == actionValue
                        }
                        VittifyPickerField(
                            label = stringResource(R.string.account),
                            value = selectedAccount?.let { "${it.bankName} (${it.accountLast4})" },
                            placeholder = stringResource(R.string.account),
                            onClick = { showAccountSheet = true }
                        )
                        if (showAccountSheet) {
                            val options = accounts.map { account ->
                                VittifySelectionOption(
                                    key = "${account.bankName}|${account.accountLast4}",
                                    title = "${account.bankName} (${account.accountLast4})"
                                )
                            }.toImmutableList()
                            VittifySelectionBottomSheet(
                                title = stringResource(R.string.account),
                                options = options,
                                selectedKeys = persistentSetOf(actionValue),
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
                            singleLine = true
                        )
                    }

                    else -> {
                        VittifyTextField(
                            value = actionValue,
                            onValueChange = onActionValueChange,
                            label = stringResource(R.string.value_label),
                            placeholder = "Enter value",
                            singleLine = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RulePreviewBanner(
    conditions: List<RuleCondition>,
    actionType: ActionType,
    actionField: TransactionField,
    actionValue: String
) {
    val conditionSummary = remember(conditions) {
        conditions.joinToString(" AND ") { cond ->
            val opText = when (cond.operator) {
                ConditionOperator.LESS_THAN -> "<"
                ConditionOperator.GREATER_THAN -> ">"
                ConditionOperator.EQUALS -> "="
                ConditionOperator.CONTAINS -> "contains"
                ConditionOperator.STARTS_WITH -> "starts with"
                ConditionOperator.ENDS_WITH -> "ends with"
                ConditionOperator.REGEX_MATCHES -> "matches"
                else -> cond.operator.name.lowercase().replace('_', ' ')
            }
            "${cond.field.name.lowercase()} $opText \"${cond.value}\""
        }
    }
    val actionSummary = remember(actionType, actionField, actionValue) {
        if (actionType == ActionType.BLOCK) {
            "block matching transaction"
        } else {
            "set ${actionField.name.lowercase()} to \"$actionValue\""
        }
    }
    VittifyInlineBanner(
        title = "Rule Preview",
        message = "If $conditionSummary, then $actionSummary.",
        tone = VittifyBannerTone.Success,
        icon = Icons.Rounded.CheckCircle
    )
}
