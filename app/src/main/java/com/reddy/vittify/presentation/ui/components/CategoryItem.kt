package com.reddy.vittify.presentation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.presentation.ui.features.categories.SubcategoryRow
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CategoryItem(
    category: CategoryEntity,
    subcategories: List<SubcategoryEntity>,
    onClick: (() -> Unit)?,
    onAddSubcategory: () -> Unit,
    onEditSubcategory: (SubcategoryEntity) -> Unit,
    showAddSubcategoryButton: Boolean = true,
    shape: CornerBasedShape? = null,
    modifier: Modifier = Modifier
) {
    val showAddButton = showAddSubcategoryButton
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    VittifyCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        shape = shape,
        contentPadding = spacing.none
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(spacing.standard),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category with Icon
                CategoryChip(
                    category = category,
                    onClick = onClick,
                    showText = true,
                    modifier = Modifier.weight(1f)
                )

                // Subcategory Add Button
                if (showAddButton) {
                    FilledTonalIconButton(
                        onClick = onAddSubcategory,
                        modifier = Modifier.size(sizes.minTouchTarget),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Add Subcategory",
                            modifier = Modifier.size(sizes.iconMd)
                        )
                    }
                }
            }

            // Subcategory Row (horizontal chips)
            AnimatedVisibility(
                visible = subcategories.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                SubcategoryRow(
                    subcategories = subcategories,
                    onSubcategoryClick = onEditSubcategory,
                    onAddClick = onAddSubcategory,
                    modifier = Modifier.padding(bottom = spacing.micro),
                    showAddButton = false
                )
            }
            if (subcategories.isEmpty() && showAddSubcategoryButton) {
                Spacer(modifier = Modifier.height(spacing.micro))
            }
        }
    }
}
