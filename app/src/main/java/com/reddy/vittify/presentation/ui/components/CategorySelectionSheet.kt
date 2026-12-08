package com.reddy.vittify.presentation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.graphics.toColorInt
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.domain.catalogue.CategoryItemCatalogue
import com.reddy.vittify.domain.catalogue.QuickSuggestionMatch
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.IconResolutionUtils
import kotlinx.coroutines.delay

@Composable
fun CategorySelectionSheet(
    categories: List<CategoryEntity>,
    subcategoriesMap: Map<Long, List<SubcategoryEntity>>,
    onSelectionComplete: (CategoryEntity, SubcategoryEntity?) -> Unit,
    onDismiss: () -> Unit,
    onAddSubcategory: ((CategoryEntity) -> Unit)? = null,
    recentSubcategories: List<Pair<CategoryEntity, SubcategoryEntity>> = emptyList(),
    focusRequester: FocusRequester? = null
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes

    val categoryType = remember(categories) {
        categories.firstOrNull()?.categoryType ?: CategoryType.EXPENSE
    }
    val labels = remember(categoryType) {
        when (categoryType) {
            CategoryType.INCOME -> listOf("Search Salary", "Search Bonus", "Search Freelance", "Search Dividends")
            CategoryType.INVESTMENT -> listOf("Search Stocks", "Search Mutual Funds", "Search Gold", "Search Crypto")
            CategoryType.CREDIT -> listOf("Search EMI", "Search Credit Bill", "Search Loan", "Search Repayment")
            CategoryType.EXPENSE -> listOf("Search Fruits", "Search Shopping", "Search Fitness", "Search Dining")
        }
    }
    var currentLabelIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(labels) {
        currentLabelIndex = 0
        while (true) {
            delay(3000)
            currentLabelIndex = (currentLabelIndex + 1) % labels.size
        }
    }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(focusRequester) {
        if (focusRequester != null) {
            delay(150)
            runCatching { focusRequester.requestFocus() }
        }
    }

    val filteredCategories = remember(categories, subcategoriesMap, searchQuery) {
        val query = searchQuery.trim()
        if (query.isBlank()) {
            categories
        } else {
            categories.filter { category ->
                val categoryMatches = category.name.contains(query, ignoreCase = true) ||
                    CategoryItemCatalogue.matchesCategory(category.name, query)
                val subcategoriesMatch = subcategoriesMap[category.id]?.any { sub ->
                    sub.name.contains(query, ignoreCase = true) ||
                        CategoryItemCatalogue.matchesSubcategory(category.name, sub.name, query)
                } == true
                categoryMatches || subcategoriesMatch
            }
        }
    }

    val expandedStates = remember { mutableStateMapOf<Long, Boolean>() }

    LaunchedEffect(searchQuery) {
        val query = searchQuery.trim()
        if (query.isNotBlank()) {
            filteredCategories.forEach { category ->
                val hasMatchingSubcategory = subcategoriesMap[category.id]?.any { sub ->
                    sub.name.contains(query, ignoreCase = true) ||
                        CategoryItemCatalogue.matchesSubcategory(category.name, sub.name, query)
                } == true
                if (hasMatchingSubcategory) {
                    expandedStates[category.id] = true
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        VittifySearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = labels[currentLabelIndex],
            focusRequester = focusRequester,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard, vertical = spacing.tight)
        )

        val validCategoryIds = remember(categories) { categories.map { it.id }.toSet() }
        val filteredRecentSubcategories = remember(recentSubcategories, validCategoryIds) {
            recentSubcategories.filter { it.first.id in validCategoryIds }
        }

        val isSearching = searchQuery.isNotBlank()
        val matchingSuggestions = remember(categories, subcategoriesMap, searchQuery) {
            if (!isSearching) {
                emptyList<QuickSuggestionMatch>()
            } else {
                CategoryItemCatalogue.searchSuggestions(
                    categories = categories,
                    subcategoriesMap = subcategoriesMap,
                    query = searchQuery,
                    limit = 12
                )
            }
        }

        val showSuggestions = (!isSearching && filteredRecentSubcategories.isNotEmpty()) ||
            (isSearching && matchingSuggestions.isNotEmpty())

        if (showSuggestions) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = spacing.micro)
            ) {
                Text(
                    text = if (isSearching) "Matching Suggestions" else "Recently Used",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.standard, vertical = spacing.micro)
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = spacing.standard),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isSearching) {
                        items(
                            items = filteredRecentSubcategories,
                            key = { "recent_${it.first.id}_${it.second.id}" }
                        ) { (category, subcategory) ->
                            QuickSuggestionChip(
                                category = category,
                                subcategory = subcategory,
                                matchedItem = null,
                                onClick = { onSelectionComplete(category, subcategory) }
                            )
                        }
                    } else {
                        items(
                            items = matchingSuggestions,
                            key = { "match_${it.category.id}_${it.subcategory?.id ?: -1}" }
                        ) { match ->
                            QuickSuggestionChip(
                                category = match.category,
                                subcategory = match.subcategory,
                                matchedItem = match.matchedItem,
                                onClick = { onSelectionComplete(match.category, match.subcategory) }
                            )
                        }
                    }
                }
            }
        }

        if (filteredCategories.isEmpty()) {
            VittifyStateView(
                title = "No categories found",
                message = "Try a different keyword.",
                mode = VittifyStateMode.Empty,
                icon = Icons.Rounded.SearchOff,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.standard, vertical = spacing.section)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(
                        start = spacing.standard,
                        end = spacing.standard,
                        top = spacing.tight,
                        bottom = spacing.none
                    )
                    .clip(shapes.input),
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                items(
                    items = filteredCategories,
                    key = { it.id },
                    contentType = { "category_row" }
                ) { category ->
                    val subs = subcategoriesMap[category.id] ?: emptyList()
                    val isExpanded = expandedStates[category.id] == true
                    val query = searchQuery.trim()
                    val displayedSubcategories = if (query.isNotBlank()) {
                        val matchingSubs = subs.filter { sub ->
                            sub.name.contains(query, ignoreCase = true) ||
                                CategoryItemCatalogue.matchesSubcategory(category.name, sub.name, query)
                        }
                        if (matchingSubs.isNotEmpty()) {
                            matchingSubs
                        } else {
                            val categoryMatches = category.name.contains(query, ignoreCase = true) ||
                                CategoryItemCatalogue.matchesCategory(category.name, query)
                            if (categoryMatches) subs else emptyList()
                        }
                    } else if (isExpanded) {
                        subs
                    } else {
                        emptyList()
                    }

                    CategoryTreeItem(
                        category = category,
                        subcategories = displayedSubcategories,
                        onClick = {
                            if (query.isNotBlank() && displayedSubcategories.size == 1) {
                                onSelectionComplete(category, displayedSubcategories.first())
                            } else if (subs.isNotEmpty()) {
                                if (isExpanded) {
                                    if (query.isBlank()) {
                                        onSelectionComplete(category, null)
                                    }
                                } else {
                                    expandedStates[category.id] = true
                                }
                            } else {
                                onSelectionComplete(category, null)
                            }
                        },
                        onAddSubcategory = { onAddSubcategory?.invoke(category) },
                        onSelectSubcategory = { sub -> onSelectionComplete(category, sub) },
                        showAddSubcategoryButton = onAddSubcategory != null
                    )
                }
                item(key = "bottom_spacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.height(spacing.hero))
                }
            }
        }
    }
}

@Composable
private fun CategoryTreeItem(
    category: CategoryEntity,
    subcategories: List<SubcategoryEntity>,
    onClick: () -> Unit,
    onAddSubcategory: () -> Unit,
    onSelectSubcategory: (SubcategoryEntity) -> Unit,
    showAddSubcategoryButton: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val fallbackContainer = MaterialTheme.colorScheme.secondaryContainer
    val badgeColor = remember(category.color, fallbackContainer) {
        parseCategoryColor(category.color, fallbackContainer)
    }
    val iconSpec = remember(category.iconName, category.iconResId) {
        resolveCategoryIconSpec(
            context = context,
            iconName = category.iconName,
            iconResId = category.iconResId,
            fallbackVector = Icons.Rounded.Category
        )
    }

    VittifyPlatter(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        shape = VittifyTheme.shapes.platter,
        contentPadding = PaddingValues(spacing.none)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.standard),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.comfortable)
            ) {
                Box(modifier = Modifier.clickable(onClick = onClick)) {
                    VittifyCategoryBadge(
                        iconSpec = iconSpec,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.categoryBadge,
                        iconSize = sizes.iconXl,
                        containerColorOverride = badgeColor
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (category.description.isNotEmpty()) {
                        Text(
                            text = category.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (showAddSubcategoryButton) {
                    VittifyIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add Subcategory",
                        onClick = onAddSubcategory,
                        variant = VittifyIconButtonVariant.Tonal,
                        tintOverride = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AnimatedVisibility(
                visible = subcategories.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = spacing.tight),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    contentPadding = PaddingValues(horizontal = spacing.standard)
                ) {
                    items(subcategories, key = { it.id }) { sub ->
                        val subColor = remember(sub.color) {
                            runCatching { Color(sub.color.toColorInt()) }.getOrNull()
                        }
                        VittifyChip(
                            label = sub.name,
                            variant = VittifyChipVariant.Action,
                            accentColor = subColor,
                            compact = true,
                            onClick = { onSelectSubcategory(sub) }
                        )
                    }
                }
            }

            if (subcategories.isEmpty() && showAddSubcategoryButton) {
                Spacer(modifier = Modifier.height(spacing.micro))
            }
        }
    }
}

@Composable
private fun QuickSuggestionChip(
    category: CategoryEntity,
    subcategory: SubcategoryEntity?,
    matchedItem: String? = null,
    onClick: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val alpha = VittifyTheme.alpha
    val fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val backgroundColor = remember(subcategory?.color, category.color, fallbackColor) {
        parseCategoryColor(subcategory?.color ?: category.color, fallbackColor)
            .copy(alpha = alpha.badgeContainer)
    }

    val context = LocalContext.current
    val iconResId = remember(subcategory?.iconName, subcategory?.iconResId, category.iconName, category.iconResId) {
        if (subcategory != null && subcategory.iconName.isNotEmpty()) {
            IconResolutionUtils.nameToResId(context, subcategory.iconName).takeIf { it != 0 } ?: 0
        } else if (subcategory != null && subcategory.iconResId != 0) {
            IconResolutionUtils.getSafeResId(context, subcategory.iconResId, 0)
        } else if (category.iconName.isNotEmpty()) {
            IconResolutionUtils.nameToResId(context, category.iconName).takeIf { it != 0 } ?: 0
        } else {
            IconResolutionUtils.getSafeResId(context, category.iconResId, 0)
        }
    }

    val primaryLabel = subcategory?.name ?: category.name
    val showItemHint = matchedItem != null &&
        !matchedItem.equals(primaryLabel, ignoreCase = true) &&
        !matchedItem.equals(category.name, ignoreCase = true)

    Surface(
        onClick = onClick,
        shape = VittifyTheme.shapes.pill,
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.compact, vertical = spacing.micro + spacing.hairline),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconResId != 0) {
                Icon(
                    painter = painterResource(id = iconResId),
                    contentDescription = null,
                    modifier = Modifier.size(sizes.iconXxs),
                    tint = Color.Unspecified
                )
            }
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (showItemHint) {
                Text(
                    text = "· $matchedItem",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText)
                )
            }
        }
    }
}

private fun parseCategoryColor(colorString: String, fallback: Color): Color {
    return try {
        val cleanColor = if (colorString.startsWith("#")) colorString else "#$colorString"
        Color(cleanColor.toColorInt())
    } catch (_: Exception) {
        fallback
    }
}
