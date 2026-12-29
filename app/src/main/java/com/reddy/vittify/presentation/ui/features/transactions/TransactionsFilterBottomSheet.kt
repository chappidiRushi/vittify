package com.reddy.vittify.presentation.ui.features.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberRangeSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.model.Currency
import com.reddy.vittify.presentation.common.TransactionTypeFilter
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyRangeSlider
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.VittifySelectableBadgeTile
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyNumberPadSheet
import com.reddy.vittify.presentation.ui.icons.Category2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Wallet3
import com.reddy.vittify.presentation.ui.icons.WalletMinus
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import java.math.BigDecimal
import java.math.RoundingMode

private enum class AmountPadTarget {
    MIN,
    MAX
}

private const val COLLAPSED_ACCOUNTS_LIMIT = 4

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionsFilterBottomSheet(
    viewModel: TransactionsViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val colors = VittifyTheme.colors

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val subcategoryFilter by viewModel.subcategoryFilter.collectAsStateWithLifecycle()
    val amountRangeFilter by viewModel.amountRangeFilter.collectAsStateWithLifecycle()
    val accountsFilter by viewModel.accountsFilter.collectAsStateWithLifecycle()
    val currenciesFilter by viewModel.currenciesFilter.collectAsStateWithLifecycle()
    val typeFilter by viewModel.transactionTypeFilter.collectAsStateWithLifecycle()
    val peopleFilter by viewModel.peopleTagFilter.collectAsStateWithLifecycle()
    val eventTagFilter by viewModel.eventTagFilter.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val peopleOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON } }
    val eventTagOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.TAG } }
    val categoriesMap by viewModel.categories.collectAsStateWithLifecycle()
    val subcategoriesMap by viewModel.subcategories.collectAsStateWithLifecycle()
    val accountsMap by viewModel.accountsMap.collectAsStateWithLifecycle()
    val availableCurrencies by viewModel.availableCurrencies.collectAsStateWithLifecycle()
    val maxTransactionAmount by viewModel.maxTransactionAmount.collectAsStateWithLifecycle()
    val baseCurrency by viewModel.baseCurrency.collectAsStateWithLifecycle()
    val activeFilterCount by viewModel.activeFilterCount.collectAsStateWithLifecycle()

    val categoryList = remember(categoriesMap) { categoriesMap.values.toList() }
    val accountList = remember(accountsMap) { accountsMap.values.toList() }
    val currentSubcategoriesList = remember(categoryFilter, subcategoriesMap, categoriesMap) {
        if (categoryFilter.isEmpty()) {
            emptyList()
        } else {
            val selectedCategoryIds = categoryFilter.mapNotNull { categoriesMap[it]?.id }.toSet()
            subcategoriesMap.values.filter { it.categoryId in selectedCategoryIds }
        }
    }

    val maxBound = remember(maxTransactionAmount, amountRangeFilter) {
        val filterMax = amountRangeFilter?.second?.toFloat() ?: 0f
        maxOf(maxTransactionAmount, filterMax).takeIf { it > 0f } ?: 1_000_000f
    }

    val rangeSliderState = key(maxBound) {
        rememberRangeSliderState(
            activeRangeStart = (amountRangeFilter?.first?.toFloat() ?: 0f).coerceIn(0f, maxBound),
            activeRangeEnd = (amountRangeFilter?.second?.toFloat() ?: maxBound).coerceIn(0f, maxBound),
            valueRange = 0f..maxBound
        )
    }

    LaunchedEffect(amountRangeFilter, maxBound) {
        val targetStart = (amountRangeFilter?.first?.toFloat() ?: 0f).coerceIn(0f, maxBound)
        val targetEnd = (amountRangeFilter?.second?.toFloat() ?: maxBound).coerceIn(targetStart, maxBound)
        rangeSliderState.activeRangeStart = targetStart
        rangeSliderState.activeRangeEnd = targetEnd
    }

    rangeSliderState.onValueChangeFinished = {
        viewModel.setAmountRangeFilter(
            min = BigDecimal(rangeSliderState.activeRangeStart.toDouble()).setScale(2, RoundingMode.HALF_UP),
            max = BigDecimal(rangeSliderState.activeRangeEnd.toDouble()).setScale(2, RoundingMode.HALF_UP)
        )
    }

    var activePadTarget by remember { mutableStateOf<AmountPadTarget?>(null) }
    var showAllAccounts by remember { mutableStateOf(false) }

    val baseCurrencySymbol = remember(baseCurrency) {
        CurrencyFormatter.getCurrencySymbol(baseCurrency)
    }

    val matchCount = uiState.transactions.size
    val subtitleText = if (activeFilterCount > 0) {
        "$activeFilterCount active • $matchCount matching"
    } else {
        "$matchCount matching"
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.filters),
        subtitle = subtitleText,
        footerContent = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.hairline),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifyButton(
                    text = stringResource(R.string.reset),
                    onClick = { viewModel.resetFilters() },
                    variant = VittifyButtonVariant.Secondary,
                    size = VittifyButtonSize.Medium,
                    state = if (activeFilterCount > 0) VittifyButtonState.Default else VittifyButtonState.Disabled,
                    shapeOverride = shapes.splitLeft,
                    modifier = Modifier.weight(1f)
                )
                VittifyButton(
                    text = "${stringResource(R.string.apply)} ($matchCount)",
                    onClick = onDismiss,
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Medium,
                    shapeOverride = shapes.splitRight,
                    modifier = Modifier.weight(2f)
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.standard)
                .padding(bottom = spacing.compact),
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            // 0. People & Tags (separate sections)
            if (peopleOptions.isNotEmpty()) {
                VittifyPlatter(
                    containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
                    contentPadding = PaddingValues(spacing.compact)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        VittifySectionHeader(
                            title = "People",
                            actionLabel = if (peopleFilter.isNotEmpty()) stringResource(R.string.clear) else null,
                            onActionClick = viewModel::clearPeopleTagFilter
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalArrangement = Arrangement.spacedBy(spacing.micro)
                        ) {
                            peopleOptions.forEach { person ->
                                VittifyChip(
                                    label = person.name,
                                    variant = VittifyChipVariant.Filter,
                                    selected = person.id in peopleFilter,
                                    accentColor = com.reddy.vittify.presentation.ui.features.tags.parseTagColor(
                                        person.color,
                                        MaterialTheme.colorScheme.primary
                                    ),
                                    leadingContent = com.reddy.vittify.presentation.ui.features.tags.TagChipLeading(person),
                                    onClick = { viewModel.togglePeopleTagFilter(person.id) }
                                )
                            }
                        }
                    }
                }
            }

            if (eventTagOptions.isNotEmpty()) {
                VittifyPlatter(
                    containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
                    contentPadding = PaddingValues(spacing.compact)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        VittifySectionHeader(
                            title = "Tags",
                            actionLabel = if (eventTagFilter.isNotEmpty()) stringResource(R.string.clear) else null,
                            onActionClick = viewModel::clearEventTagFilter
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalArrangement = Arrangement.spacedBy(spacing.micro)
                        ) {
                            eventTagOptions.forEach { tag ->
                                VittifyChip(
                                    label = tag.name,
                                    variant = VittifyChipVariant.Filter,
                                    selected = tag.id in eventTagFilter,
                                    accentColor = com.reddy.vittify.presentation.ui.features.tags.parseTagColor(
                                        tag.color,
                                        colors.transfer
                                    ),
                                    leadingContent = com.reddy.vittify.presentation.ui.features.tags.TagChipLeading(tag),
                                    onClick = { viewModel.toggleEventTagFilter(tag.id) }
                                )
                            }
                        }
                    }
                }
            }

            // 1. Transaction Type
            VittifyPlatter(
                containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
                contentPadding = PaddingValues(spacing.compact)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(
                        title = stringResource(R.string.type),
                        actionLabel = if (typeFilter.isNotEmpty()) stringResource(R.string.clear) else null,
                        onActionClick = { viewModel.setTransactionTypeFilter(TransactionTypeFilter.ALL) }
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalArrangement = Arrangement.spacedBy(spacing.micro)
                    ) {
                        TransactionTypeFilter.entries.forEach { type ->
                            val isSelected = if (type == TransactionTypeFilter.ALL) {
                                typeFilter.isEmpty()
                            } else {
                                typeFilter.contains(type)
                            }
                            VittifyChip(
                                label = stringResource(type.labelRes),
                                variant = VittifyChipVariant.Filter,
                                selected = isSelected,
                                leadingIcon = type.filterIcon(),
                                accentColor = type.accentColor(colors),
                                compact = true,
                                onClick = { viewModel.setTransactionTypeFilter(type) }
                            )
                        }
                    }
                }
            }

            // 2. Category & Subcategory (grouped inside a single seamless platter)
            if (categoryList.isNotEmpty()) {
                FilterCategoryPlatter(
                    categoryList = categoryList,
                    subcategoriesList = currentSubcategoriesList,
                    categoryFilter = categoryFilter,
                    subcategoryFilter = subcategoryFilter,
                    onClearCategories = {
                        viewModel.clearCategoryFilter()
                        viewModel.setSubcategoryFilter(null)
                    },
                    onToggleCategory = viewModel::setCategoryFilter,
                    onClearSubcategories = { viewModel.setSubcategoryFilter(null) },
                    onToggleSubcategory = { viewModel.setSubcategoryFilter(it) }
                )
            }

            // 3. Amount Range
            VittifyPlatter(
                containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
                contentPadding = PaddingValues(spacing.compact)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    val minDisplay = remember(rangeSliderState.activeRangeStart, baseCurrency) {
                        MoneyFormatter.format(
                            amount = BigDecimal(rangeSliderState.activeRangeStart.toDouble()).setScale(0, RoundingMode.HALF_UP),
                            currencyCode = baseCurrency,
                            includeZeroDecimals = false
                        ).major
                    }
                    val maxDisplay = remember(rangeSliderState.activeRangeEnd, baseCurrency) {
                        MoneyFormatter.format(
                            amount = BigDecimal(rangeSliderState.activeRangeEnd.toDouble()).setScale(0, RoundingMode.HALF_UP),
                            currencyCode = baseCurrency,
                            includeZeroDecimals = false
                        ).major
                    }

                    VittifyRangeSlider(
                        title = stringResource(R.string.amount_range),
                        state = rangeSliderState,
                        resetRange = 0f..maxBound,
                        onReset = viewModel::clearAmountRangeFilter,
                        valueFormatter = { "$baseCurrencySymbol$minDisplay – $baseCurrencySymbol$maxDisplay" }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        VittifyPickerField(
                            label = "Min",
                            value = "$baseCurrencySymbol $minDisplay",
                            placeholder = "0",
                            onClick = { activePadTarget = AmountPadTarget.MIN },
                            modifier = Modifier.weight(1f)
                        )
                        VittifyPickerField(
                            label = "Max",
                            value = "$baseCurrencySymbol $maxDisplay",
                            placeholder = "0",
                            onClick = { activePadTarget = AmountPadTarget.MAX },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Accounts (vertical scannable segmented list with progressive disclosure)
            if (accountList.isNotEmpty()) {
                FilterAccountsPlatter(
                    accountList = accountList,
                    accountsFilter = accountsFilter,
                    showAllAccounts = showAllAccounts,
                    onToggleShowAll = { showAllAccounts = !showAllAccounts },
                    onClearAccounts = viewModel::clearAccountFilter,
                    onToggleAccount = viewModel::toggleAccountFilter
                )
            }

            // 5. Currencies
            if (availableCurrencies.size > 1 || currenciesFilter.isNotEmpty()) {
                VittifyPlatter(
                    containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
                    contentPadding = PaddingValues(spacing.compact)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        VittifySectionHeader(
                            title = stringResource(R.string.currencies),
                            actionLabel = if (currenciesFilter.isNotEmpty()) stringResource(R.string.clear) else null,
                            onActionClick = viewModel::clearCurrencyFilter
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalArrangement = Arrangement.spacedBy(spacing.micro)
                        ) {
                            availableCurrencies.forEach { code ->
                                val symbol = Currency.getByCode(code)?.symbol.orEmpty()
                                val label = if (symbol.isNotBlank()) "$symbol $code" else code
                                VittifyChip(
                                    label = label,
                                    variant = VittifyChipVariant.Filter,
                                    selected = currenciesFilter.contains(code),
                                    compact = true,
                                    onClick = { viewModel.toggleCurrencyFilter(code) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    activePadTarget?.let { target ->
        val isMin = target == AmountPadTarget.MIN
        val initialNumeric = if (isMin) {
            rangeSliderState.activeRangeStart.toLong().toString()
        } else {
            rangeSliderState.activeRangeEnd.toLong().toString()
        }

        VittifyNumberPadSheet(
            title = if (isMin) {
                stringResource(R.string.set_minimum_amount)
            } else {
                stringResource(R.string.set_maximum_amount)
            },
            initialValue = initialNumeric,
            currencyCode = baseCurrency,
            currencySymbol = baseCurrencySymbol,
            doneButtonLabel = stringResource(R.string.confirm),
            onDismissRequest = { activePadTarget = null },
            onDone = { resultString ->
                val cleanString = resultString.trim().replace(Regex("\\.+\$"), "")
                val entered = cleanString.toBigDecimalOrNull() ?: BigDecimal.ZERO
                if (isMin) {
                    val currentMax = amountRangeFilter?.second
                        ?: BigDecimal(rangeSliderState.activeRangeEnd.toDouble()).setScale(2, RoundingMode.HALF_UP)
                    val nextMax = if (entered <= currentMax) currentMax else entered
                    viewModel.setAmountRangeFilter(entered, nextMax)
                } else {
                    val currentMin = amountRangeFilter?.first
                        ?: BigDecimal(rangeSliderState.activeRangeStart.toDouble()).setScale(2, RoundingMode.HALF_UP)
                    val nextMin = if (entered >= currentMin) currentMin else entered
                    viewModel.setAmountRangeFilter(nextMin, entered)
                }
            }
        )
    }
}

@Composable
private fun FilterCategoryPlatter(
    categoryList: List<CategoryEntity>,
    subcategoriesList: List<SubcategoryEntity>,
    categoryFilter: Set<String>,
    subcategoryFilter: Set<String>,
    onClearCategories: () -> Unit,
    onToggleCategory: (String) -> Unit,
    onClearSubcategories: () -> Unit,
    onToggleSubcategory: (String) -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion

    VittifyPlatter(
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        contentPadding = PaddingValues(vertical = spacing.compact)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifySectionHeader(
                title = stringResource(R.string.categories),
                actionLabel = if (categoryFilter.isNotEmpty()) stringResource(R.string.clear) else null,
                onActionClick = onClearCategories,
                modifier = Modifier.padding(horizontal = spacing.compact)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.compact),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                item(key = "__all_categories__") {
                    VittifySelectableBadgeTile(
                        label = stringResource(R.string.all),
                        iconSpec = VittifyIconSpec.Vector(Iconax.Category2),
                        selected = categoryFilter.isEmpty(),
                        containerColorOverride = MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = onClearCategories
                    )
                }
                items(categoryList, key = { it.id }) { category ->
                    val iconSpec = remember(category.iconName, category.iconResId, context) {
                        resolveCategoryOrSubcategoryIconSpec(
                            context = context,
                            iconName = category.iconName,
                            iconResId = category.iconResId,
                            fallbackVector = Iconax.Category2
                        )
                    }
                    VittifySelectableBadgeTile(
                        label = category.name,
                        iconSpec = iconSpec,
                        selected = categoryFilter.contains(category.name),
                        containerColorOverride = MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = { onToggleCategory(category.name) }
                    )
                }
            }

            AnimatedVisibility(
                visible = subcategoriesList.isNotEmpty(),
                enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifyHorizontalDivider(modifier = Modifier.padding(horizontal = spacing.compact))

                    VittifySectionHeader(
                        title = if (categoryFilter.size == 1) {
                            categoryFilter.first()
                        } else {
                            stringResource(R.string.subcategories)
                        },
                        actionLabel = if (subcategoryFilter.isNotEmpty()) stringResource(R.string.clear) else null,
                        onActionClick = onClearSubcategories,
                        modifier = Modifier.padding(horizontal = spacing.compact)
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = spacing.compact),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        item(key = "__all_subcategories__") {
                            VittifySelectableBadgeTile(
                                label = stringResource(R.string.all),
                                iconSpec = VittifyIconSpec.Vector(Iconax.Category2),
                                selected = subcategoryFilter.isEmpty(),
                                containerColorOverride = MaterialTheme.colorScheme.surfaceContainerHigh,
                                compact = true,
                                onClick = onClearSubcategories
                            )
                        }
                        items(subcategoriesList, key = { it.id }) { subcat ->
                            val iconSpec = remember(subcat.iconName, subcat.iconResId, context) {
                                resolveCategoryOrSubcategoryIconSpec(
                                    context = context,
                                    iconName = subcat.iconName,
                                    iconResId = subcat.iconResId,
                                    fallbackVector = Iconax.Category2
                                )
                            }
                            VittifySelectableBadgeTile(
                                label = subcat.name,
                                iconSpec = iconSpec,
                                selected = subcategoryFilter.contains(subcat.name),
                                containerColorOverride = MaterialTheme.colorScheme.surfaceContainerHigh,
                                compact = true,
                                onClick = { onToggleSubcategory(subcat.name) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterAccountsPlatter(
    accountList: List<AccountBalanceEntity>,
    accountsFilter: Set<String>,
    showAllAccounts: Boolean,
    onToggleShowAll: () -> Unit,
    onClearAccounts: () -> Unit,
    onToggleAccount: (String) -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    val displayedAccounts = remember(accountList, accountsFilter, showAllAccounts) {
        if (showAllAccounts || accountList.size <= COLLAPSED_ACCOUNTS_LIMIT) {
            accountList
        } else {
            val selectedIds = accountsFilter
            val prioritized = accountList.sortedByDescending { it.id in selectedIds }
            prioritized.take(COLLAPSED_ACCOUNTS_LIMIT)
        }
    }
    val totalRowCount = 2 + displayedAccounts.size

    VittifyPlatter(
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        contentPadding = PaddingValues(spacing.compact)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifySectionHeader(
                title = stringResource(R.string.accounts),
                actionLabel = if (accountsFilter.isNotEmpty()) stringResource(R.string.clear) else null,
                onActionClick = onClearAccounts
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                VittifyListItem(
                    position = ListItemPosition.from(0, totalRowCount),
                    selected = accountsFilter.isEmpty(),
                    onClick = onClearAccounts,
                    leading = {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(Iconax.Wallet3),
                            tone = VittifyBadgeTone.BLUE,
                            badgeShape = VittifyBadgeShape.Squircle,
                            badgeSize = sizes.avatarSm,
                            iconSize = sizes.iconMd
                        )
                    },
                    headline = {
                        Text(
                            text = stringResource(R.string.all_accounts),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    supporting = {
                        Text(
                            text = stringResource(R.string.all_transactions),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailing = {
                        VittifyCheckbox(
                            checked = accountsFilter.isEmpty(),
                            onCheckedChange = { onClearAccounts() }
                        )
                    }
                )

                displayedAccounts.forEachIndexed { idx, account ->
                    val iconSpec = remember(
                        account.bankName,
                        account.accountName,
                        account.iconResId,
                        account.iconName,
                        account.isCreditCard,
                        context
                    ) {
                        resolveAccountIconSpec(
                            context = context,
                            bankName = account.bankName,
                            accountName = account.accountName,
                            iconResId = account.iconResId,
                            iconName = account.iconName,
                            isCreditCard = account.isCreditCard
                        )
                    }
                    val badgeTone = when {
                        account.isCreditCard -> VittifyBadgeTone.ORANGE
                        account.isWallet -> VittifyBadgeTone.PURPLE
                        else -> VittifyBadgeTone.BLUE
                    }
                    val balanceMoney = remember(account.balance, account.currency) {
                        MoneyFormatter.format(account.balance, account.currency)
                    }
                    val isSelected = accountsFilter.contains(account.id)

                    VittifyListItem(
                        position = ListItemPosition.from(1 + idx, totalRowCount),
                        selected = isSelected,
                        onClick = { onToggleAccount(account.id) },
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = iconSpec,
                                tone = badgeTone,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = sizes.avatarSm,
                                iconSize = sizes.iconMd
                            )
                        },
                        headline = {
                            Text(
                                text = account.accountName?.takeIf { it.isNotBlank() } ?: account.bankName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supporting = {
                            val meta = if (account.accountLast4.isNotBlank()) {
                                "•••• ${account.accountLast4}"
                            } else {
                                account.bankName
                            }
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                            ) {
                                VittifyMoneyText(
                                    money = balanceMoney,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    showDirection = false
                                )
                                VittifyCheckbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleAccount(account.id) }
                                )
                            }
                        }
                    )
                }

                val noAccountSelected = accountsFilter.contains(TransactionsViewModel.NO_ACCOUNT_FILTER)
                VittifyListItem(
                    position = ListItemPosition.from(totalRowCount - 1, totalRowCount),
                    selected = noAccountSelected,
                    onClick = { onToggleAccount(TransactionsViewModel.NO_ACCOUNT_FILTER) },
                    leading = {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(Iconax.WalletMinus),
                            tone = VittifyBadgeTone.NEUTRAL,
                            badgeShape = VittifyBadgeShape.Squircle,
                            badgeSize = sizes.avatarSm,
                            iconSize = sizes.iconMd
                        )
                    },
                    headline = {
                        Text(
                            text = stringResource(R.string.no_account),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    supporting = {
                        Text(
                            text = stringResource(R.string.no_account_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailing = {
                        VittifyCheckbox(
                            checked = noAccountSelected,
                            onCheckedChange = { onToggleAccount(TransactionsViewModel.NO_ACCOUNT_FILTER) }
                        )
                    }
                )
            }

            if (accountList.size > COLLAPSED_ACCOUNTS_LIMIT) {
                VittifyButton(
                    text = if (showAllAccounts) {
                        "Show fewer accounts"
                    } else {
                        "Show all ${accountList.size} accounts"
                    },
                    onClick = onToggleShowAll,
                    variant = VittifyButtonVariant.Text,
                    size = VittifyButtonSize.Compact,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}
