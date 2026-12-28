package com.reddy.vittify.presentation.ui.features.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.rememberDecimalInputState
import com.reddy.vittify.presentation.ui.components.CategorySelectionSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifySkeletonBox
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.rememberVittifyShimmerBrush
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.inputs.VittifyHeroAmountInput
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionLayout
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.features.categories.EditSubcategorySheet
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import com.reddy.vittify.utils.CurrencyFormatter
import com.reddy.vittify.utils.IconResolutionUtils
import com.reddy.vittify.utils.capitalizeFirst
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val FORM_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
private val FORM_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a")

/**
 * Lightweight skeleton mirroring the Add Transaction / Subscription form while initial account or
 * subscription data loads off the main thread. Shares one shimmer brush across all placeholders.
 */
@Composable
internal fun AddFormSkeleton(
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val sharedBrush = rememberVittifyShimmerBrush()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.standard, vertical = spacing.compact),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        VittifyPlatter(shape = shapes.large) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifySkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.32f)
                        .height(sizes.skeletonLineSm),
                    brush = sharedBrush
                )
                VittifySkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(sizes.avatarSm),
                    brush = sharedBrush
                )
                VittifySkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.24f)
                        .height(sizes.chipHeight),
                    shape = shapes.pill,
                    brush = sharedBrush
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            repeat(3) {
                VittifySkeletonBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(sizes.chipHeight),
                    shape = shapes.pill,
                    brush = sharedBrush
                )
            }
        }

        VittifyTransactionPlatterSkeleton(count = 4)
    }
}

/**
 * Tappable hero amount card for Transaction and Subscription tabs using [VittifyHeroAmountInput].
 */
@Composable
internal fun AddHeroAmountCard(
    amount: String,
    currencyCode: String,
    tone: FinancialTone,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isRequired: Boolean = false,
    errorText: String? = null
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }
    val currencySymbol = remember(currencyCode) {
        CurrencyFormatter.getCurrencySymbol(currencyCode)
    }

    val cardModifier = if (enabled) {
        Modifier
            .clip(shapes.large)
            .vittifyPressScale(
                interactionSource = interactionSource,
                pressedScale = motion.cardPressScale,
                reducedMotion = motion.reducedMotion
            )
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.click()
                onClick()
            }
    } else {
        Modifier.clip(shapes.large)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.micro)
    ) {
        VittifyHeroAmountInput(
            amountText = amount.ifBlank { "0" },
            currencyCode = currencyCode,
            currencySymbol = currencySymbol,
            tone = tone,
            label = label,
            isRequired = isRequired,
            modifier = cardModifier
        )

        if (!errorText.isNullOrBlank()) {
            androidx.compose.material3.Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = spacing.micro)
            )
        }
    }
}

/**
 * Side-by-side Date and optional Time picker row powered by [VittifyPickerField].
 */
@Composable
internal fun AddDateTimePickerRow(
    date: LocalDate,
    onDateClick: () -> Unit,
    modifier: Modifier = Modifier,
    dateLabel: String = stringResource(R.string.date),
    time: LocalTime? = null,
    onTimeClick: (() -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val formattedDate = remember(date) { date.format(FORM_DATE_FORMATTER) }
    val formattedTime = remember(time) { time?.format(FORM_TIME_FORMATTER) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.compact),
        verticalAlignment = Alignment.Top
    ) {
        VittifyPickerField(
            label = dateLabel,
            value = formattedDate,
            placeholder = dateLabel,
            leadingIcon = Icons.Rounded.CalendarMonth,
            isRequired = true,
            compact = formattedTime != null && onTimeClick != null,
            onClick = onDateClick,
            modifier = Modifier.weight(1f)
        )

        if (formattedTime != null && onTimeClick != null) {
            VittifyPickerField(
                label = "Time",
                value = formattedTime,
                placeholder = formattedTime,
                leadingIcon = Icons.Rounded.Schedule,
                compact = true,
                onClick = onTimeClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Single tokenized account picker field backed by real brand artwork and [VittifySelectionBottomSheet].
 */
@Composable
internal fun AddAccountPickerField(
    label: String,
    accounts: List<AccountBalanceEntity>,
    selectedAccount: AccountBalanceEntity?,
    onAccountSelected: (AccountBalanceEntity) -> Unit,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier,
    isRequired: Boolean = false,
    errorText: String? = null
) {
    val context = LocalContext.current
    val sizes = VittifyTheme.sizes
    val formattedValue = remember(selectedAccount) {
        selectedAccount?.let { account ->
            val suffix = if (account.isWallet || account.accountLast4.equals("wallet", ignoreCase = true)) {
                "Wallet"
            } else {
                "•••• ${account.accountLast4}"
            }
            val balanceText = CurrencyFormatter.formatCurrency(account.balance, account.currency)
            "${account.bankName} ($suffix) • $balanceText"
        }
    }
    val accountIconSpec = remember(selectedAccount, context) {
        selectedAccount?.let { account ->
            resolveAccountIconSpec(
                context = context,
                bankName = account.bankName,
                iconResId = account.iconResId,
                iconName = account.iconName,
                isCreditCard = account.isCreditCard
            )
        }
    }

    VittifyPickerField(
        label = label,
        value = formattedValue,
        placeholder = if (accounts.isEmpty()) "No available accounts" else stringResource(R.string.select_account),
        leadingIcon = Icons.Rounded.AccountBalance,
        leadingContent = if (accountIconSpec != null) {
            {
                VittifyCategoryBadge(
                    iconSpec = accountIconSpec,
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.avatarSm,
                    iconSize = sizes.iconMd
                )
            }
        } else null,
        errorText = errorText,
        isRequired = isRequired,
        enabled = accounts.isNotEmpty(),
        onClick = onOpenSheet,
        modifier = modifier
    )
}

@Composable
internal fun AddAccountPickerSheet(
    title: String,
    accounts: List<AccountBalanceEntity>,
    selectedAccount: AccountBalanceEntity?,
    onAccountSelected: (AccountBalanceEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val options = remember(accounts, context) {
        accounts.map { account ->
            val subtitle = if (account.isWallet || account.accountLast4.equals("wallet", ignoreCase = true)) {
                "Wallet"
            } else {
                "•••• ${account.accountLast4}"
            }
            VittifySelectionOption(
                key = account.id,
                title = account.bankName,
                subtitle = subtitle,
                trailingText = CurrencyFormatter.formatCurrency(account.balance, account.currency),
                iconSpec = resolveAccountIconSpec(
                    context = context,
                    bankName = account.bankName,
                    iconResId = account.iconResId,
                    iconName = account.iconName,
                    isCreditCard = account.isCreditCard
                ),
                badgeTone = if (account.isCreditCard) VittifyBadgeTone.ORANGE else VittifyBadgeTone.BLUE
            )
        }.toImmutableList()
    }
    val selectedKeys = remember(selectedAccount) {
        selectedAccount?.id?.let { persistentSetOf(it) } ?: persistentSetOf()
    }

    VittifySelectionBottomSheet(
        title = title,
        options = options,
        selectedKeys = selectedKeys,
        layout = VittifySelectionLayout.List,
        searchable = accounts.size > 5,
        searchPlaceholder = "Search accounts...",
        onSingleSelect = { accountId ->
            accounts.find { it.id == accountId }?.let(onAccountSelected)
        },
        onDismiss = onDismiss
    )
}

/**
 * Shared Category and Subcategory picker fields used by both Transaction and Subscription tabs,
 * eliminating four duplicated raw TextField implementations.
 */
@Composable
internal fun AddCategoryAndSubcategoryFields(
    categoryName: String,
    subcategoryName: String?,
    selectedCategory: CategoryEntity?,
    selectedSubcategory: SubcategoryEntity?,
    isSplit: Boolean,
    categoryError: String?,
    onOpenCategorySheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val motion = VittifyTheme.motion

    val categoryIconSpec = remember(selectedCategory, isSplit, context) {
        when {
            isSplit -> VittifyIconSpec.Vector(Icons.Rounded.SwapVert)
            selectedCategory != null -> resolveCategoryIconSpec(
                context = context,
                iconName = selectedCategory.iconName,
                iconResId = selectedCategory.iconResId,
                fallbackVector = Icons.Rounded.Category
            )
            else -> VittifyIconSpec.Vector(Icons.Rounded.Category)
        }
    }

    val subcategoryIconSpec = remember(selectedSubcategory, context) {
        selectedSubcategory?.let { sub ->
            resolveCategoryIconSpec(
                context = context,
                iconName = sub.iconName,
                iconResId = sub.iconResId,
                fallbackVector = Icons.Rounded.SubdirectoryArrowRight
            )
        } ?: VittifyIconSpec.Vector(Icons.Rounded.SubdirectoryArrowRight)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        VittifyPickerField(
            label = stringResource(R.string.category_label),
            value = if (isSplit) stringResource(R.string.split_transaction) else categoryName.ifBlank { null },
            placeholder = stringResource(R.string.category_label),
            leadingContent = {
                VittifyCategoryBadge(
                    iconSpec = categoryIconSpec,
                    tone = VittifyBadgeTone.NEUTRAL,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.avatarSm,
                    iconSize = sizes.iconMd
                )
            },
            isRequired = true,
            enabled = !isSplit,
            errorText = categoryError,
            onClick = onOpenCategorySheet
        )

        AnimatedVisibility(
            visible = !isSplit && !subcategoryName.isNullOrBlank(),
            enter = if (motion.reducedMotion) fadeIn() else fadeIn() + expandVertically(),
            exit = if (motion.reducedMotion) fadeOut() else fadeOut() + shrinkVertically()
        ) {
            VittifyPickerField(
                label = stringResource(R.string.subcategory_label),
                value = subcategoryName,
                placeholder = stringResource(R.string.none_label),
                leadingContent = {
                    VittifyCategoryBadge(
                        iconSpec = subcategoryIconSpec,
                        tone = VittifyBadgeTone.PURPLE,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.avatarSm,
                        iconSize = sizes.iconMd
                    )
                },
                onClick = onOpenCategorySheet
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddCategoryAndSubcategoryModals(
    showCategorySheet: Boolean,
    onDismissCategorySheet: () -> Unit,
    categories: List<CategoryEntity>,
    subcategoriesMap: Map<Long, List<SubcategoryEntity>>,
    recentSubcategories: List<Pair<CategoryEntity, SubcategoryEntity>>,
    onSelectionComplete: (CategoryEntity, SubcategoryEntity?) -> Unit,
    targetCategoryForSubcategory: CategoryEntity?,
    onOpenAddSubcategory: (CategoryEntity) -> Unit,
    onDismissAddSubcategory: () -> Unit,
    onSaveSubcategory: (categoryId: Long, name: String, iconResId: Int, iconName: String, color: String) -> Unit
) {
    val context = LocalContext.current

    if (showCategorySheet) {
        VittifyModalBottomSheet(
            onDismissRequest = onDismissCategorySheet,
            title = stringResource(R.string.category_label)
        ) {
            CategorySelectionSheet(
                categories = categories,
                subcategoriesMap = subcategoriesMap,
                recentSubcategories = recentSubcategories,
                onSelectionComplete = { category, subcategory ->
                    onSelectionComplete(category, subcategory)
                    onDismissCategorySheet()
                },
                onDismiss = onDismissCategorySheet,
                onAddSubcategory = onOpenAddSubcategory
            )
        }
    }

    if (targetCategoryForSubcategory != null) {
        VittifyModalBottomSheet(
            onDismissRequest = onDismissAddSubcategory,
            title = stringResource(R.string.subcategory_label)
        ) {
            val categoryIconResId = remember(targetCategoryForSubcategory, context) {
                if (targetCategoryForSubcategory.iconName.isNotEmpty()) {
                    IconResolutionUtils.nameToResId(context, targetCategoryForSubcategory.iconName)
                        .takeIf { it != 0 } ?: targetCategoryForSubcategory.iconResId
                } else {
                    targetCategoryForSubcategory.iconResId
                }
            }
            EditSubcategorySheet(
                subcategory = null,
                categoryColor = targetCategoryForSubcategory.color,
                categoryIconResId = categoryIconResId.takeIf { it != 0 } ?: R.drawable.type_food_dining,
                onDismiss = onDismissAddSubcategory,
                onSave = { name, iconResId, iconName, color ->
                    onSaveSubcategory(targetCategoryForSubcategory.id, name, iconResId, iconName, color)
                    onDismissAddSubcategory()
                }
            )
        }
    }
}

/**
 * Split-transaction line items section refactored with [VittifyPlatter], [VittifyTextField],
 * [VittifyPickerField], [VittifyButton], and [VittifyIconButton].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddSplitItemsSection(
    items: List<TransactionItemEntity>,
    onAddItem: () -> Unit,
    onUpdateItem: (Int, TransactionItemEntity) -> Unit,
    onRemoveItem: (Int) -> Unit,
    categories: List<CategoryEntity>,
    subcategoriesMap: Map<Long, List<SubcategoryEntity>>,
    onAddSubcategory: (CategoryEntity) -> Unit,
    onEditItemCategory: (Int) -> Unit,
    modifier: Modifier = Modifier,
    allTags: List<com.reddy.vittify.data.database.entity.TagEntity> = emptyList(),
    itemPeopleIds: Map<Int, Set<Long>> = emptyMap(),
    itemEventTagIds: Map<Int, Set<Long>> = emptyMap(),
    itemDebtModes: Map<Int, com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode> = emptyMap(),
    onPickItemPeople: (Int) -> Unit = {},
    onPickItemTags: (Int) -> Unit = {},
    onItemDebtModeChange: (Int, com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode) -> Unit = { _, _ -> }
) {
    val spacing = VittifyTheme.spacing

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        VittifySectionHeader(
            title = stringResource(R.string.items_label),
            trailingContent = {
                VittifyButton(
                    text = stringResource(R.string.add_item),
                    onClick = onAddItem,
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Compact,
                    leadingIcon = Icons.Rounded.Add
                )
            }
        )

        items.forEachIndexed { index, item ->
            AddSplitItemRow(
                index = index,
                item = item,
                onUpdate = { onUpdateItem(index, it) },
                onRemove = { onRemoveItem(index) },
                onPickCategory = { onEditItemCategory(index) },
                allTags = allTags,
                selectedPeopleIds = itemPeopleIds[index].orEmpty(),
                selectedEventTagIds = itemEventTagIds[index].orEmpty(),
                debtMode = itemDebtModes[index] ?: com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.NONE,
                onPickPeople = { onPickItemPeople(index) },
                onPickTags = { onPickItemTags(index) },
                onDebtModeChange = { onItemDebtModeChange(index, it) }
            )
        }
    }
}

@Composable
private fun AddSplitItemRow(
    index: Int,
    item: TransactionItemEntity,
    onUpdate: (TransactionItemEntity) -> Unit,
    onRemove: () -> Unit,
    onPickCategory: () -> Unit,
    allTags: List<com.reddy.vittify.data.database.entity.TagEntity> = emptyList(),
    selectedPeopleIds: Set<Long> = emptySet(),
    selectedEventTagIds: Set<Long> = emptySet(),
    debtMode: com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode = com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.NONE,
    onPickPeople: () -> Unit = {},
    onPickTags: () -> Unit = {},
    onDebtModeChange: (com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode) -> Unit = {}
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val focusManager = LocalFocusManager.current
    val (amountText, onAmountInputChanged) = rememberDecimalInputState(
        amount = item.amount,
        key = index
    )
    val categoryDisplay = if (!item.subcategory.isNullOrBlank()) {
        "${item.category} > ${item.subcategory}"
    } else {
        item.category
    }

    VittifyPlatter(
        shape = shapes.input,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow),
        contentPadding = PaddingValues(spacing.compact)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifyTextField(
                    value = item.name,
                    onValueChange = { onUpdate(item.copy(name = it)) },
                    placeholder = stringResource(R.string.item_name),
                    showClearButton = false,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f)
                )
                VittifyIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    variant = VittifyIconButtonVariant.Standard,
                    tintOverride = MaterialTheme.colorScheme.error,
                    onClick = onRemove
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifyTextField(
                    value = amountText,
                    onValueChange = { text ->
                        onUpdate(item.copy(amount = onAmountInputChanged(text)))
                    },
                    placeholder = stringResource(R.string.amount),
                    showClearButton = false,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.weight(1f)
                )

                VittifyPickerField(
                    label = stringResource(R.string.category_label),
                    value = categoryDisplay,
                    placeholder = stringResource(R.string.category_label),
                    isRequired = true,
                    onClick = onPickCategory,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.PERSON,
                    allTags = allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON },
                    selectedIds = selectedPeopleIds,
                    compact = true,
                    onClick = onPickPeople,
                    modifier = Modifier.weight(1f)
                )
                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.TAG,
                    allTags = allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.TAG },
                    selectedIds = selectedEventTagIds,
                    compact = true,
                    onClick = onPickTags,
                    modifier = Modifier.weight(1f)
                )
            }

            if (selectedPeopleIds.isNotEmpty()) {
                com.reddy.vittify.presentation.ui.features.tags.DebtTrackingModePicker(
                    selectedMode = debtMode,
                    onModeChange = onDebtModeChange,
                    title = "Item balance"
                )
            }
        }
    }
}

/**
 * Custom billing cycle configuration card built cleanly with [VittifyPlatter], [VittifySectionHeader],
 * and [VittifyPickerField]s (zero hardcoded dp/sp or raw DropdownMenu).
 */
@Composable
internal fun SubscriptionCustomCyclePlatter(
    count: Int,
    unit: String,
    endDate: LocalDate?,
    onCountClick: () -> Unit,
    onUnitClick: () -> Unit,
    onEndDateClick: () -> Unit,
    onClearEndDate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val endDateLabel = remember(endDate) {
        endDate?.format(FORM_DATE_FORMATTER) ?: "Forever"
    }

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.input,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow),
        contentPadding = PaddingValues(spacing.compact)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            VittifySectionHeader(
                title = stringResource(R.string.repeat_every),
                leadingIcon = Icons.Rounded.Repeat
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifyPickerField(
                    label = "Every",
                    value = count.toString(),
                    placeholder = "1",
                    onClick = onCountClick,
                    modifier = Modifier.weight(0.85f)
                )
                VittifyPickerField(
                    label = "Unit",
                    value = unit.capitalizeFirst(),
                    placeholder = "Month",
                    onClick = onUnitClick,
                    modifier = Modifier.weight(1.15f)
                )
            }

            VittifyPickerField(
                label = "Ends",
                value = endDateLabel,
                placeholder = "Forever",
                leadingIcon = Icons.Rounded.CalendarMonth,
                onClear = if (endDate != null) onClearEndDate else null,
                onClick = onEndDateClick
            )
        }
    }
}

/**
 * Anchored bottom Save CTA (56dp [VittifyButtonSize.Large] button) docked cleanly below scrollable content.
 */
@Composable
internal fun AddStickySaveBar(
    isValid: Boolean,
    isLoading: Boolean,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.action_save)
) {
    val spacing = VittifyTheme.spacing
    val buttonState = when {
        isLoading -> VittifyButtonState.Loading
        isValid -> VittifyButtonState.Default
        else -> VittifyButtonState.Disabled
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        VittifyHorizontalDivider()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = spacing.standard,
                    vertical = spacing.compact
                ),
            contentAlignment = Alignment.Center
        ) {
            VittifyButton(
                text = label,
                onClick = onSaveClick,
                variant = VittifyButtonVariant.Primary,
                state = buttonState,
                size = VittifyButtonSize.Large,
                leadingIcon = Icons.Rounded.Done,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
