package com.reddy.vittify.presentation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.graphics.toColorInt
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.IconResolutionUtils

@Composable
fun CategoryChip(
    category: CategoryEntity,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    showText: Boolean = true
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    val iconResId = remember(category.iconName, category.iconResId) {
        if (category.iconName.isNotEmpty()) {
            IconResolutionUtils.nameToResId(context, category.iconName)
                .takeIf { it != 0 } ?: R.drawable.type_food_dining
        } else {
            IconResolutionUtils.getSafeResId(
                context,
                category.iconResId,
                R.drawable.type_food_dining
            )
        }
    }
    val containerColor = remember(category.color) { parseColor(category.color) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        if (onClick != null) {
            IconButton(
                onClick = onClick,
                modifier = Modifier
                    .size(sizes.categoryBadge)
                    .background(
                        color = containerColor,
                        shape = shapes.input
                    )
            ) {
                Icon(
                    painter = painterResource(id = iconResId),
                    contentDescription = null,
                    modifier = Modifier
                        .size(sizes.iconXl)
                        .padding(spacing.micro),
                    tint = Color.Unspecified
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(sizes.categoryBadge)
                    .background(
                        color = containerColor,
                        shape = shapes.input
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconResId),
                    contentDescription = null,
                    modifier = Modifier
                        .size(sizes.iconXl)
                        .padding(spacing.micro),
                    tint = Color.Unspecified
                )
            }
        }

        Spacer(modifier = Modifier.width(spacing.comfortable))

        if (showText) {
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = MaterialTheme.typography.titleMedium.fontWeight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (category.description.isNotEmpty()) {
                    Text(
                        text = category.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = MaterialTheme.typography.bodySmall.fontWeight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Helper function to parse color string to Compose Color.
 * Handles hex colors like "#FF0000" or "FF0000".
 */
private fun parseColor(colorString: String): Color {
    return try {
        val cleanColor = if (colorString.startsWith("#")) colorString else "#$colorString"
        Color(cleanColor.toColorInt())
    } catch (e: Exception) {
        Color.Gray
    }
}