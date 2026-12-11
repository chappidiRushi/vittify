package com.reddy.vittify.presentation.ui.features.settings.importwizard.steps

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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.data.backup.importwizard.ImportCategoryItem
import com.reddy.vittify.data.backup.importwizard.RangeSelectionTracker
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.presentation.ui.components.CategorySelectionSheet
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.features.settings.importwizard.components.SelectionActionBar
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesPreviewStep(
    categories: List<ImportCategoryItem>,
    existingAppCategories: List<CategoryEntity>,
    subcategoriesMap: Map<Long, List<SubcategoryEntity>>,
    rangeTracker: RangeSelectionTracker,
    onToggleCategory: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onApplyRange: () -> Unit,
    onMapCategorySelection: (index: Int, category: CategoryEntity, subcategory: SubcategoryEntity?) -> Unit,
    onToggleCreateAsNew: (index: Int, isNew: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val semanticColors = VittifyTheme.colors

    var mappingCategoryIndex by remember { mutableStateOf<Int?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedCount = remember(categories) { categories.count { it.isSelected } }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.standard, vertical = spacing.micro),
            verticalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            Text(
                text = "Preview & Map Categories",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Tap any category to map it to an in-app category, or toggle 'New' to create as root.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(modifier = Modifier.padding(horizontal = spacing.standard)) {
            SelectionActionBar(
                totalCount = categories.size,
                selectedCount = selectedCount,
                rangeTracker = rangeTracker,
                onSelectAll = onSelectAll,
                onDeselectAll = onDeselectAll,
                onApplyRange = onApplyRange
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
            contentPadding = PaddingValues(horizontal = spacing.standard, vertical = spacing.micro)
        ) {
            itemsIndexed(categories, key = { index, item -> "${index}_${item.name}" }) { index, category ->
                val mappingDescription = when {
                    category.createAsNew -> if (!category.parentCategoryName.isNullOrBlank()) {
                        "Create under: ${category.parentCategoryName}"
                    } else {
                        "Create as new root category"
                    }
                    category.createAsSubcategoryUnderParent -> "Create under: ${category.mappedCategoryName}"
                    category.mappedSubcategoryName != null -> "${category.mappedCategoryName} -> ${category.mappedSubcategoryName}"
                    category.mappedCategoryName != null -> "${category.mappedCategoryName}"
                    else -> "Tap to map category..."
                }
                val accentColor = when {
                    category.createAsNew -> MaterialTheme.colorScheme.primary
                    category.createAsSubcategoryUnderParent -> semanticColors.warning
                    category.mappedCategoryName != null -> semanticColors.success
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                VittifyListItem(
                    position = ListItemPosition.from(index, categories.size),
                    isHighlighted = category.isSelected,
                    onClick = { mappingCategoryIndex = index },
                    leading = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            VittifyCheckbox(
                                checked = category.isSelected,
                                onCheckedChange = { onToggleCategory(index) }
                            )
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Category),
                                tone = VittifyBadgeTone.PURPLE,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = sizes.categoryBadge
                            )
                        }
                    },
                    headline = {
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    supporting = {
                        VittifyChip(
                            label = mappingDescription,
                            selected = category.mappedCategoryName != null || category.createAsNew,
                            accentColor = accentColor,
                            trailingIcon = Icons.Rounded.ArrowDropDown,
                            compact = true,
                            onClick = { mappingCategoryIndex = index }
                        )
                    },
                    trailing = {
                        VittifyChip(
                            label = if (category.createAsNew) "New" else "Map",
                            selected = category.createAsNew,
                            variant = VittifyChipVariant.Filter,
                            compact = true,
                            onClick = { onToggleCreateAsNew(index, !category.createAsNew) }
                        )
                    }
                )
            }
        }
    }

    mappingCategoryIndex?.let { index ->
        VittifyModalBottomSheet(
            onDismissRequest = { mappingCategoryIndex = null },
            sheetState = sheetState
        ) {
            CategorySelectionSheet(
                categories = existingAppCategories,
                subcategoriesMap = subcategoriesMap,
                onSelectionComplete = { selectedCategory, selectedSubcategory ->
                    onMapCategorySelection(index, selectedCategory, selectedSubcategory)
                    mappingCategoryIndex = null
                },
                onDismiss = { mappingCategoryIndex = null }
            )
        }
    }
}
