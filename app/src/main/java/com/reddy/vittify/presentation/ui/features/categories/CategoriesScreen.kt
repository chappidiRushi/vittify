package com.reddy.vittify.presentation.ui.features.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.graphics.toColorInt
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.domain.catalogue.CategoryItemCatalogue
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFab
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifySwipeableRow
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.IconResolutionUtils
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(
    onNavigateBack: () -> Unit,
    showTopBar: Boolean = true,
    categoriesViewModel: CategoriesViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing

    val categories by categoriesViewModel.filteredCategories.collectAsStateWithLifecycle()
    val allCategories by categoriesViewModel.categories.collectAsStateWithLifecycle()
    val searchQuery by categoriesViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedTab by categoriesViewModel.selectedTab.collectAsStateWithLifecycle()
    val addCategoryInitialType by categoriesViewModel.addCategoryInitialType.collectAsStateWithLifecycle()
    val showAddEditDialog by categoriesViewModel.showAddEditDialog.collectAsStateWithLifecycle()
    val editingCategory by categoriesViewModel.editingCategory.collectAsStateWithLifecycle()
    val snackbarMessage by categoriesViewModel.snackbarMessage.collectAsStateWithLifecycle()
    val subcategories by categoriesViewModel.subcategories.collectAsStateWithLifecycle()
    val showSubcategoryDialog by categoriesViewModel.showSubcategoryDialog.collectAsStateWithLifecycle()
    val editingSubcategory by categoriesViewModel.editingSubcategory.collectAsStateWithLifecycle()
    val showDeleteConfirmation by categoriesViewModel.showDeleteConfirmation.collectAsStateWithLifecycle()
    val categoryToDelete by categoriesViewModel.categoryToDelete.collectAsStateWithLifecycle()
    val hasTransactions by categoriesViewModel.hasTransactions.collectAsStateWithLifecycle()
    val showMigrationSheet by categoriesViewModel.showMigrationSheet.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()
    val fabExpanded by remember { derivedStateOf { lazyListState.firstVisibleItemIndex == 0 } }
    val categoryTabs = remember {
        listOf(
            CategoryType.EXPENSE,
            CategoryType.INCOME,
            CategoryType.CREDIT,
            CategoryType.INVESTMENT
        )
    }

    LaunchedEffect(selectedTab) {
        lazyListState.scrollToItem(0)
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            categoriesViewModel.clearSnackbarMessage()
        }
    }

    val bodyContent: @Composable (PaddingValues) -> Unit = { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.standard, vertical = spacing.tight),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                val colors = VittifyTheme.colors
                val tabOptions = categoryTabs.map { type ->
                    val (icon, accent) = when (type) {
                        CategoryType.EXPENSE -> Icons.Rounded.ArrowDownward to colors.expense
                        CategoryType.INCOME -> Icons.Rounded.ArrowUpward to colors.income
                        CategoryType.CREDIT -> Icons.Rounded.CreditCard to colors.warning
                        CategoryType.INVESTMENT -> Icons.AutoMirrored.Rounded.TrendingUp to colors.investment
                    }
                    VittifySwitcherOption(
                        value = type,
                        label = stringResource(type.labelRes),
                        icon = icon,
                        accentColor = accent
                    )
                }.toImmutableList()

                VittifySegmentedSwitcher(
                    options = tabOptions,
                    selected = selectedTab,
                    onSelect = categoriesViewModel::selectTab,
                    style = VittifySwitcherStyle.Standard,
                    modifier = Modifier.padding(vertical = spacing.micro)
                )

                VittifySearchBar(
                    query = searchQuery,
                    onQueryChange = categoriesViewModel::updateSearchQuery,
                    placeholder = stringResource(R.string.search_in_categories_format, stringResource(selectedTab.labelRes))
                )
            }

            if (categories.isEmpty()) {
                VittifyStateView(
                    mode = VittifyStateMode.Empty,
                    title = if (searchQuery.isBlank()) {
                        stringResource(R.string.no_categories_found, stringResource(selectedTab.labelRes))
                    } else {
                        stringResource(R.string.no_matching_categories_found)
                    },
                    message = stringResource(R.string.add_category),
                    icon = Icons.Rounded.Category,
                    actionLabel = if (searchQuery.isBlank()) stringResource(R.string.add_category) else null,
                    actionIcon = Icons.Rounded.Add,
                    onAction = if (searchQuery.isBlank()) { { categoriesViewModel.showAddDialog(selectedTab) } } else null,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = spacing.standard,
                        end = spacing.standard,
                        top = spacing.tight,
                        bottom = innerPadding.calculateBottomPadding() + spacing.hero * 3
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
                ) {
                    itemsIndexed(
                        items = categories,
                        key = { _, cat -> cat.id }
                    ) { index, category ->
                        val categorySubcategories = subcategories[category.id].orEmpty()
                        val q = searchQuery.trim()
                        val displayedSubs = remember(q, category, categorySubcategories) {
                            if (q.isBlank()) {
                                categorySubcategories
                            } else {
                                val matchingSubs = categorySubcategories.filter { sub ->
                                    sub.name.contains(q, ignoreCase = true) ||
                                        CategoryItemCatalogue.matchesSubcategory(category.name, sub.name, q)
                                }
                                if (matchingSubs.isNotEmpty()) matchingSubs
                                else if (
                                    category.name.contains(q, ignoreCase = true) ||
                                    CategoryItemCatalogue.matchesCategory(category.name, q)
                                ) categorySubcategories else emptyList()
                            }
                        }
                        CategoryPlatterRow(
                            category = category,
                            subcategories = displayedSubs,
                            position = ListItemPosition.from(index, categories.size),
                            onEdit = { categoriesViewModel.showEditDialog(category) },
                            onDelete = { categoriesViewModel.deleteCategory(category) },
                            onAddSubcategory = { categoriesViewModel.showAddSubcategoryDialog(category.id) },
                            onEditSubcategory = categoriesViewModel::showEditSubcategoryDialog
                        )
                    }
                }
            }
        }
    }

    if (showTopBar) {
        VittifyScreenScaffold(
            scrollBehavior = scrollBehavior,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            topBar = {
                VittifyTopAppBar(
                    scrollBehavior = scrollBehavior,
                    mode = VittifyTopBarMode.CollapsingLarge(
                        title = stringResource(R.string.categories),
                        onBackClick = onNavigateBack
                    )
                )
            },
            floatingActionButton = {
                VittifyFab(
                    onClick = { categoriesViewModel.showAddDialog(selectedTab) },
                    icon = Icons.Rounded.Add,
                    label = stringResource(R.string.add_category),
                    contentDescription = stringResource(R.string.add_category),
                    expanded = fabExpanded
                )
            },
            snackbarHost = { VittifySnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            bodyContent(innerPadding)
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            bodyContent(PaddingValues())
            VittifyFab(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(spacing.standard),
                onClick = { categoriesViewModel.showAddDialog(selectedTab) },
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.add_category),
                contentDescription = stringResource(R.string.add_category),
                expanded = fabExpanded
            )
            VittifySnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showAddEditDialog) {
        VittifyModalBottomSheet(
            onDismissRequest = categoriesViewModel::hideDialog,
            title = if (editingCategory == null) stringResource(R.string.create_category) else stringResource(R.string.update_category)
        ) {
            EditCategorySheet(
                category = editingCategory,
                initialCategoryType = addCategoryInitialType,
                onDismiss = categoriesViewModel::hideDialog,
                onSave = categoriesViewModel::saveCategory,
                onReset = if (editingCategory?.isSystem == true) {
                    { categoryId -> categoriesViewModel.resetCategory(categoryId) }
                } else null,
                onDelete = editingCategory?.takeIf { !it.isSystem }?.let { cat ->
                    { categoriesViewModel.deleteCategory(cat) }
                }
            )
        }
    }

    if (showSubcategoryDialog) {
        val currentCategory = editingSubcategory?.categoryId?.let { catId ->
            allCategories.find { it.id == catId } ?: categories.find { it.id == catId }
        }
        val catIconResId = currentCategory?.let { cat ->
            if (cat.iconName.isNotEmpty()) {
                IconResolutionUtils.nameToResId(context, cat.iconName).takeIf { it != 0 } ?: cat.iconResId
            } else cat.iconResId
        } ?: R.drawable.type_food_dining

        VittifyModalBottomSheet(
            onDismissRequest = categoriesViewModel::hideSubcategoryDialog,
            title = if (editingSubcategory == null) stringResource(R.string.create_subcategory) else stringResource(R.string.update_subcategory)
        ) {
            EditSubcategorySheet(
                subcategory = editingSubcategory,
                categoryColor = currentCategory?.color ?: "#757575",
                categoryIconResId = catIconResId,
                onDismiss = categoriesViewModel::hideSubcategoryDialog,
                onSave = categoriesViewModel::saveSubcategory,
                onReset = if (editingSubcategory?.isSystem == true) {
                    { subId -> categoriesViewModel.resetSubcategory(subId) }
                } else null,
                onDelete = if (editingSubcategory != null) {
                    {
                        editingSubcategory?.let { categoriesViewModel.deleteSubcategory(it) }
                        categoriesViewModel.hideSubcategoryDialog()
                    }
                } else null
            )
        }
    }

    if (showDeleteConfirmation && categoryToDelete != null) {
        val categoryName = categoryToDelete?.name.orEmpty().ifBlank { "this category" }
        if (hasTransactions) {
            VittifyDialog(
                title = stringResource(R.string.delete_category_title),
                message = stringResource(R.string.delete_category_confirm_with_transactions, categoryName),
                tone = VittifyDialogTone.Warning,
                onDismiss = categoriesViewModel::dismissDeleteConfirmation,
                confirmLabel = "",
                dismissLabel = stringResource(R.string.cancel),
                onConfirm = null,
                bodyContent = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        VittifyButton(
                            text = stringResource(R.string.move_to_different_category),
                            onClick = categoriesViewModel::showMigrationSheet,
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Medium,
                            modifier = Modifier.fillMaxWidth()
                        )
                        VittifyButton(
                            text = stringResource(R.string.move_to_miscellaneous),
                            onClick = { categoriesViewModel.confirmDelete(moveToMiscellaneous = true) },
                            variant = VittifyButtonVariant.Tonal,
                            size = VittifyButtonSize.Medium,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            )
        } else {
            VittifyConfirmDialog(
                title = stringResource(R.string.delete_category_title),
                message = stringResource(R.string.delete_category_confirm_no_transactions, categoryName),
                confirmLabel = stringResource(R.string.delete),
                dismissLabel = stringResource(R.string.cancel),
                tone = VittifyDialogTone.Destructive,
                onConfirm = { categoriesViewModel.confirmDelete() },
                onDismiss = categoriesViewModel::dismissDeleteConfirmation
            )
        }
    }

    if (showMigrationSheet && categoryToDelete != null) {
        val migrationOptions = remember(allCategories, categoryToDelete, context) {
            allCategories
                .filter { it.id != (categoryToDelete?.id ?: -1L) }
                .map { cat ->
                    VittifySelectionOption(
                        key = cat,
                        title = cat.name,
                        iconSpec = resolveCategoryIconSpec(context, cat.iconName, cat.iconResId, Icons.Rounded.Category),
                        badgeTone = VittifyBadgeTone.NEUTRAL
                    )
                }.toImmutableList()
        }
        VittifySelectionBottomSheet(
            title = stringResource(R.string.move_to_different_category),
            options = migrationOptions,
            selectedKeys = persistentSetOf(),
            onSingleSelect = { target ->
                categoriesViewModel.confirmMigrationToCategory(target, null)
            },
            onDismiss = categoriesViewModel::hideMigrationSheet
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryPlatterRow(
    category: CategoryEntity,
    subcategories: List<SubcategoryEntity>,
    position: ListItemPosition,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddSubcategory: () -> Unit,
    onEditSubcategory: (SubcategoryEntity) -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shape = VittifyTheme.shapes.forListPosition(position)
    val catColor = remember(category.color) {
        runCatching { Color(category.color.toColorInt()) }.getOrNull()
    }

    VittifySwipeableRow(
        shape = shape,
        onSwipeLeftDelete = if (!category.isSystem) onDelete else null,
        swipeLeftLabel = stringResource(R.string.delete)
    ) {
        VittifyPlatter(
            shape = shape,
            containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
            onClick = onEdit
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VittifyCategoryBadge(
                        iconSpec = resolveCategoryIconSpec(context, category.iconName, category.iconResId, Icons.Rounded.Category),
                        badgeSize = sizes.categoryBadge,
                        iconSize = sizes.iconLg,
                        containerColorOverride = catColor?.copy(alpha = VittifyTheme.alpha.badgeContainer)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (category.description.isNotBlank()) {
                            Text(
                                text = category.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    VittifyIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.add_subcategory),
                        onClick = onAddSubcategory,
                        variant = VittifyIconButtonVariant.Tonal,
                        compactWidth = true
                    )
                }

                if (subcategories.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        subcategories.forEach { sub ->
                            val subColor = remember(sub.color) {
                                runCatching { Color(sub.color.toColorInt()) }.getOrNull()
                            }
                            val subIconSpec = remember(sub.iconName, sub.iconResId, context) {
                                resolveCategoryIconSpec(context, sub.iconName, sub.iconResId, Icons.Rounded.Category)
                            }
                            VittifyChip(
                                label = sub.name,
                                variant = VittifyChipVariant.Action,
                                accentColor = subColor,
                                leadingContent = {
                                    when (subIconSpec) {
                                        is VittifyIconSpec.Drawable -> Icon(
                                            painter = painterResource(id = subIconSpec.resId),
                                            contentDescription = null,
                                            tint = Color.Unspecified,
                                            modifier = Modifier.size(sizes.iconXs)
                                        )
                                        is VittifyIconSpec.Vector -> Icon(
                                            imageVector = subIconSpec.imageVector,
                                            contentDescription = null,
                                            tint = subColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(sizes.iconXs)
                                        )
                                        else -> Unit
                                    }
                                },
                                compact = true,
                                onClick = { onEditSubcategory(sub) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared back-button composable preserved for existing screens until all top bars migrate to [VittifyTopAppBar].
 */
@Composable
fun NavigationContent(onNavigateBack: () -> Unit) {
    VittifyIconButton(
        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
        contentDescription = stringResource(R.string.back),
        onClick = onNavigateBack,
        variant = VittifyIconButtonVariant.Tonal
    )
}
