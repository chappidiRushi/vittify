package com.reddy.vittify.presentation.ui.features.budgets

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.BudgetTrackType
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.presentation.common.mappers.mapBudgetToCardModel
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFab
import com.reddy.vittify.presentation.ui.components.feedback.VittifyAccountCardSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBudgetCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.features.categories.CategoriesViewModel
import com.reddy.vittify.presentation.ui.util.ToastManager
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.BudgetsScreen(
    onNavigateBack: () -> Unit,
    onBudgetClick: (Long, String?) -> Unit,
    onHistoryClick: (Long) -> Unit = {},
    budgetViewModel: BudgetViewModel = hiltViewModel(),
    categoriesViewModel: CategoriesViewModel = hiltViewModel(),
    animatedContentScope: AnimatedContentScope? = null,
    sharedElementPrefix: Long? = null,
    openCreateBudget: Boolean = false
) {
    val spacing = VittifyTheme.spacing
    val uiState by budgetViewModel.uiState.collectAsStateWithLifecycle()
    val editBudgetState by budgetViewModel.editBudgetState.collectAsStateWithLifecycle()
    val categories by categoriesViewModel.categories.collectAsStateWithLifecycle()
    val subcategories by categoriesViewModel.subcategories.collectAsStateWithLifecycle()

    var showEditSheet by remember { mutableStateOf(false) }
    var showTypeWizard by remember { mutableStateOf(openCreateBudget) }
    var showTrackWizard by remember { mutableStateOf(false) }
    var editingBudgetId by remember { mutableStateOf<Long?>(null) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()
    val fabExpanded by remember { derivedStateOf { lazyListState.firstVisibleItemIndex == 0 } }

    if (showEditSheet) {
        VittifyModalBottomSheet(
            onDismissRequest = {
                showEditSheet = false
                editingBudgetId = null
                budgetViewModel.clearEditState()
            }
        ) {
            EditBudgetSheet(
                budgetState = editBudgetState,
                categories = categories,
                subcategoriesMap = subcategories,
                allAccounts = uiState.allAccounts,
                allTags = uiState.allTags,
                onAmountChange = budgetViewModel::updateBudgetAmount,
                onNameChange = budgetViewModel::updateBudgetName,
                onStartDateChange = budgetViewModel::updateStartDate,
                onEndDateChange = budgetViewModel::updateEndDate,
                onPeriodTypeChange = budgetViewModel::updatePeriodType,
                onTrackTypeChange = budgetViewModel::updateTrackType,
                onBudgetTypeChange = budgetViewModel::updateBudgetType,
                onAccountIdsChange = budgetViewModel::updateAccountIds,
                onColorChange = budgetViewModel::updateColor,
                onAddCategoryLimit = budgetViewModel::addCategoryLimit,
                onRemoveCategoryLimit = budgetViewModel::removeCategoryLimit,
                onScopeModeChange = budgetViewModel::updateScopeMode,
                onNetReimbursementsChange = budgetViewModel::updateNetReimbursements,
                onScopeCategoriesChange = budgetViewModel::updateScopeCategories,
                onScopeEventTagIdsChange = budgetViewModel::updateScopeEventTagIds,
                onScopePersonTagIdsChange = budgetViewModel::updateScopePersonTagIds,
                onQuickCreateTag = budgetViewModel::quickCreateTag,
                onSave = {
                    budgetViewModel.saveBudget(
                        onSuccess = {
                            showEditSheet = false
                            editingBudgetId = null
                            budgetViewModel.clearEditState()
                        },
                        onError = { ToastManager.showError(it) }
                    )
                },
                onDelete = editingBudgetId?.let { id ->
                    {
                        budgetViewModel.deleteBudget(
                            budgetId = id,
                            onSuccess = {
                                showEditSheet = false
                                editingBudgetId = null
                                budgetViewModel.clearEditState()
                            },
                            onError = { ToastManager.showError(it) }
                        )
                    }
                },
                onDismiss = {
                    showEditSheet = false
                    editingBudgetId = null
                    budgetViewModel.clearEditState()
                }
            )
        }
    }

    if (showTypeWizard) {
        val savingsTitle = stringResource(R.string.savings_budget)
        val savingsDesc = stringResource(R.string.savings_budget_desc)
        val expenseTitle = stringResource(R.string.expense_budget)
        val expenseDesc = stringResource(R.string.expense_budget_desc)
        val typeOptions = remember(savingsTitle, savingsDesc, expenseTitle, expenseDesc) {
            listOf(
                VittifySelectionOption(
                    key = BudgetType.SAVINGS,
                    title = savingsTitle,
                    subtitle = savingsDesc,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Savings),
                    badgeTone = VittifyBadgeTone.GREEN
                ),
                VittifySelectionOption(
                    key = BudgetType.EXPENSE,
                    title = expenseTitle,
                    subtitle = expenseDesc,
                    iconSpec = VittifyIconSpec.Vector(Icons.AutoMirrored.Rounded.ReceiptLong),
                    badgeTone = VittifyBadgeTone.ORANGE
                )
            ).toImmutableList()
        }
        VittifySelectionBottomSheet(
            title = stringResource(R.string.select_budget_type),
            options = typeOptions,
            selectedKeys = persistentSetOf(),
            searchable = false,
            onSingleSelect = { type ->
                budgetViewModel.initNewBudget(budgetType = type)
                showTypeWizard = false
                showTrackWizard = true
            },
            onDismiss = { showTypeWizard = false }
        )
    }

    if (showTrackWizard) {
        val addedTitle = stringResource(R.string.added_only)
        val addedDesc = stringResource(R.string.added_only_desc)
        val allTitle = stringResource(R.string.all_transactions)
        val allDesc = stringResource(R.string.all_transactions_desc)
        val trackOptions = remember(addedTitle, addedDesc, allTitle, allDesc) {
            listOf(
                VittifySelectionOption(
                    key = BudgetTrackType.ADDED_ONLY,
                    title = addedTitle,
                    subtitle = addedDesc,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.FolderCopy),
                    badgeTone = VittifyBadgeTone.BLUE
                ),
                VittifySelectionOption(
                    key = BudgetTrackType.ALL_TRANSACTIONS,
                    title = allTitle,
                    subtitle = allDesc,
                    iconSpec = VittifyIconSpec.Vector(Icons.AutoMirrored.Rounded.List),
                    badgeTone = VittifyBadgeTone.PURPLE
                )
            ).toImmutableList()
        }
        VittifySelectionBottomSheet(
            title = stringResource(R.string.select_tracking_mode),
            options = trackOptions,
            selectedKeys = persistentSetOf(),
            searchable = false,
            onSingleSelect = { trackType ->
                budgetViewModel.updateTrackType(trackType)
                showTrackWizard = false
                editingBudgetId = null
                showEditSheet = true
            },
            onDismiss = { showTrackWizard = false }
        )
    }

    val sharedModifier = if (animatedContentScope != null && sharedElementPrefix != null) {
        Modifier
            .sharedBounds(
                rememberSharedContentState(key = "budget_card_$sharedElementPrefix"),
                animatedVisibilityScope = animatedContentScope,
                boundsTransform = { _, _ ->
                    spring(
                        stiffness = Spring.StiffnessLow,
                        dampingRatio = Spring.DampingRatioNoBouncy
                    )
                },
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                    contentScale = ContentScale.Inside,
                    alignment = Alignment.Center
                )
            )
            .skipToLookaheadSize()
    } else {
        Modifier
    }

    VittifyScreenScaffold(
        modifier = sharedModifier,
        scrollBehavior = scrollBehavior,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        isLoading = uiState.isLoading,
        isEmpty = !uiState.isLoading && uiState.budgets.isEmpty(),
        loadingContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.standard, vertical = spacing.standard),
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                VittifyAccountCardSkeleton()
                VittifyAccountCardSkeleton()
            }
        },
        emptyContent = {
            VittifyStateView(
                mode = VittifyStateMode.Empty,
                title = stringResource(R.string.no_budgets_yet),
                message = stringResource(R.string.create_first_budget_desc),
                icon = Icons.Rounded.TrackChanges,
                actionLabel = stringResource(R.string.create_budget),
                actionIcon = Icons.Rounded.Add,
                onAction = { showTypeWizard = true }
            )
        },
        topBar = {
            VittifyTopAppBar(
                scrollBehavior = scrollBehavior,
                mode = VittifyTopBarMode.CollapsingLarge(
                    title = stringResource(R.string.budgets),
                    onBackClick = onNavigateBack
                )
            )
        },
        floatingActionButton = {
            if (!uiState.isLoading && uiState.budgets.isNotEmpty()) {
                VittifyFab(
                    onClick = { showTypeWizard = true },
                    icon = Icons.Rounded.Add,
                    label = stringResource(R.string.new_budget),
                    contentDescription = stringResource(R.string.new_budget),
                    expanded = fabExpanded
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = innerPadding.calculateTopPadding() + spacing.tight,
                bottom = innerPadding.calculateBottomPadding() + spacing.hero * 3
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            items(
                items = uiState.budgets,
                key = { it.budget.id }
            ) { budgetWithSpending ->
                val cardModel = remember(budgetWithSpending) {
                    mapBudgetToCardModel(budgetWithSpending)
                }
                val itemSharedModifier = if (animatedContentScope != null && sharedElementPrefix == null) {
                    Modifier.sharedBounds(
                        rememberSharedContentState(key = "budget_card_${budgetWithSpending.budget.id}"),
                        animatedVisibilityScope = animatedContentScope,
                        boundsTransform = { _, _ ->
                            spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioNoBouncy)
                        }
                    )
                } else {
                    Modifier
                }
                Box(modifier = itemSharedModifier) {
                    VittifyBudgetCard(
                        model = cardModel,
                        onClick = {
                            onBudgetClick(
                                budgetWithSpending.budget.id,
                                "budget_card_${budgetWithSpending.budget.id}"
                            )
                        },
                        onHistoryClick = { onHistoryClick(budgetWithSpending.budget.id) },
                        historyContentDescription = stringResource(R.string.budget_history)
                    )
                }
            }
        }
    }
}
