package com.reddy.vittify.presentation.ui.features.categories

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.theme.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme as TokenTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Transparent overlay activity for fast, real-time category searching
 * triggered from a transaction notification.
 */
@AndroidEntryPoint
class QuickCategoryPickerActivity : ComponentActivity() {

    private val viewModel: QuickCategoryPickerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setFinishOnTouchOutside(true)

        setContent {
            VittifyTheme {
                QuickCategoryPickerOverlayScreen(
                    viewModel = viewModel,
                    onDismiss = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickCategoryPickerOverlayScreen(
    viewModel: QuickCategoryPickerViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val spacing = TokenTheme.spacing
    val sizes = TokenTheme.sizes
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.78f).dp

    val transaction by viewModel.transaction.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val subcategoriesMap by viewModel.subcategoriesMap.collectAsState()
    val recentSubcategories by viewModel.recentSubcategories.collectAsState()
    val isCompleted by viewModel.isCompleted.collectAsState()

    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isCompleted) {
        if (isCompleted) onDismiss()
    }

    val relevantCategories = remember(categories, transaction) {
        val tx = transaction ?: return@remember categories
        val targetType = when (tx.transactionType) {
            TransactionType.INCOME -> CategoryType.INCOME
            TransactionType.INVESTMENT -> CategoryType.INVESTMENT
            TransactionType.CREDIT -> CategoryType.CREDIT
            else -> CategoryType.EXPENSE
        }
        categories.filter { it.categoryType == targetType }.ifEmpty { categories }
    }

    val filteredCategories = remember(relevantCategories, subcategoriesMap, query) {
        val q = query.trim()
        if (q.isEmpty()) relevantCategories
        else relevantCategories.filter { cat ->
            cat.name.contains(q, ignoreCase = true) ||
                subcategoriesMap[cat.id].orEmpty().any { it.name.contains(q, ignoreCase = true) }
        }
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = transaction?.merchantName?.ifBlank { stringResource(R.string.category) }
            ?: stringResource(R.string.category),
        subtitle = transaction?.let { tx ->
            "Current: ${tx.category}${tx.subcategory?.let { " • $it" }.orEmpty()}"
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            transaction?.let { tx ->
                VittifyMoneyText(
                    money = MoneyFormatter.format(
                        amount = tx.amount,
                        currencyCode = tx.currency,
                        tone = FinancialTone.fromTransactionType(tx.transactionType),
                        showDirection = true
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            VittifySearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search categories...",
                modifier = Modifier.focusRequester(focusRequester)
            )

            if (query.isBlank() && recentSubcategories.isNotEmpty()) {
                VittifySectionHeader(title = stringResource(R.string.recent))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    recentSubcategories.forEach { (category, sub) ->
                        VittifyChip(
                            label = sub.name,
                            variant = VittifyChipVariant.Action,
                            compact = true,
                            onClick = { viewModel.selectCategory(category, sub) }
                        )
                    }
                }
            }

            if (filteredCategories.isEmpty()) {
                VittifyStateView(
                    mode = VittifyStateMode.Empty,
                    title = stringResource(R.string.no_matching_categories_found),
                    message = "Try a different keyword.",
                    icon = Icons.Rounded.SearchOff
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
                    contentPadding = PaddingValues(bottom = spacing.hero)
                ) {
                    itemsIndexed(filteredCategories, key = { _, cat -> cat.id }) { index, category ->
                        QuickCategoryItemRow(
                            category = category,
                            subcategories = subcategoriesMap[category.id].orEmpty(),
                            query = query,
                            position = ListItemPosition.from(index, filteredCategories.size),
                            onSelect = { sub -> viewModel.selectCategory(category, sub) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickCategoryItemRow(
    category: CategoryEntity,
    subcategories: List<SubcategoryEntity>,
    query: String,
    position: ListItemPosition,
    onSelect: (SubcategoryEntity?) -> Unit
) {
    val context = LocalContext.current
    val spacing = TokenTheme.spacing
    val sizes = TokenTheme.sizes
    val catColor = remember(category.color) {
        runCatching { Color(category.color.toColorInt()) }.getOrNull()
    }
    val visibleSubs = remember(subcategories, query) {
        val q = query.trim()
        if (q.isEmpty() || category.name.contains(q, ignoreCase = true)) subcategories
        else subcategories.filter { it.name.contains(q, ignoreCase = true) }
    }

    VittifyPlatter(
        shape = TokenTheme.shapes.forListPosition(position),
        containerColor = TokenTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        onClick = { onSelect(null) }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifyCategoryBadge(
                    iconSpec = resolveCategoryIconSpec(context, category.iconName, category.iconResId, Icons.Rounded.Category),
                    badgeSize = sizes.categoryBadge,
                    iconSize = sizes.iconLg,
                    containerColorOverride = catColor?.copy(alpha = TokenTheme.alpha.badgeContainer)
                )
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (visibleSubs.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    visibleSubs.forEach { sub ->
                        val subColor = remember(sub.color) {
                            runCatching { Color(sub.color.toColorInt()) }.getOrNull()
                        }
                        VittifyChip(
                            label = sub.name,
                            variant = VittifyChipVariant.Action,
                            accentColor = subColor,
                            compact = true,
                            onClick = { onSelect(sub) }
                        )
                    }
                }
            }
        }
    }
}
