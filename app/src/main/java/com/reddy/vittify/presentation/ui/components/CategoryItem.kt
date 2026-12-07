package com.reddy.vittify.presentation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.toColorInt
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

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
    val spacing = VittifyTheme.spacing

    VittifyPlatter(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        shape = shape ?: VittifyTheme.shapes.platter,
        contentPadding = PaddingValues(spacing.none)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.standard),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryChip(
                    category = category,
                    onClick = onClick,
                    showText = true,
                    modifier = Modifier.weight(1f)
                )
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
                            onClick = { onEditSubcategory(sub) }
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
