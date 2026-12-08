package com.reddy.vittify.presentation.ui.features.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.graphics.toColorInt
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyColorPicker
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyIconPickerSheet
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.IconResolutionUtils
import kotlinx.collections.immutable.toImmutableList

@Composable
fun EditCategorySheet(
    category: CategoryEntity?,
    initialCategoryType: CategoryType = CategoryType.EXPENSE,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, color: String, iconResId: Int, iconName: String, categoryType: CategoryType) -> Unit,
    onReset: ((Long) -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    val defaultIconForType = remember(initialCategoryType) {
        when (initialCategoryType) {
            CategoryType.INCOME -> "type_finance_money_bag" to R.drawable.type_finance_money_bag
            CategoryType.INVESTMENT -> "type_flower_and_tree_herb" to R.drawable.type_flower_and_tree_herb
            CategoryType.CREDIT -> "type_stationary_card_file_box" to R.drawable.type_stationary_card_file_box
            CategoryType.EXPENSE -> "type_food_dining" to R.drawable.type_food_dining
        }
    }
    val defaultColorForType = remember(initialCategoryType) {
        when (initialCategoryType) {
            CategoryType.INCOME -> "#4CAF50"
            CategoryType.INVESTMENT -> "#00796B"
            CategoryType.CREDIT -> "#1976D2"
            CategoryType.EXPENSE -> "#33B5E5"
        }
    }

    var name by remember(category) { mutableStateOf(category?.name ?: "") }
    var description by remember(category) { mutableStateOf(category?.description ?: "") }
    var colorHex by remember(category, defaultColorForType) {
        mutableStateOf(category?.color ?: defaultColorForType)
    }
    var iconName by remember(category, defaultIconForType) {
        mutableStateOf(
            category?.iconName?.takeIf { it.isNotEmpty() }
                ?: IconResolutionUtils.resIdToName(context, category?.iconResId ?: defaultIconForType.second)
                    .takeIf { it.isNotEmpty() } ?: defaultIconForType.first
        )
    }
    var iconResId by remember(iconName, defaultIconForType) {
        mutableIntStateOf(
            IconResolutionUtils.nameToResId(context, iconName)
                .takeIf { it != 0 } ?: defaultIconForType.second
        )
    }
    var categoryType by remember(category, initialCategoryType) {
        mutableStateOf(category?.categoryType ?: initialCategoryType)
    }
    var showIconSelector by remember { mutableStateOf(false) }

    val fallbackColor = VittifyTheme.colors.info
    val parsedColor = remember(colorHex, fallbackColor) {
        runCatching { Color(colorHex.toColorInt()) }.getOrElse { fallbackColor }
    }

    if (showIconSelector) {
        VittifyIconPickerSheet(
            selectedIconName = iconName,
            onIconSelected = { chosen ->
                iconName = chosen
                iconResId = IconResolutionUtils.nameToResId(context, chosen)
            },
            onDismissRequest = { showIconSelector = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.standard, vertical = spacing.tight),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        VittifyPlatter {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Drawable(resId = iconResId, preserveOriginalTint = true),
                    tone = VittifyBadgeTone.NEUTRAL,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.fabSize,
                    iconSize = sizes.iconXl,
                    containerColorOverride = parsedColor
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name.ifEmpty { stringResource(R.string.category_name) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = description.ifEmpty { stringResource(R.string.category_description_placeholder) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        val typeOptions = listOf(
            CategoryType.EXPENSE,
            CategoryType.INCOME,
            CategoryType.CREDIT,
            CategoryType.INVESTMENT
        ).map { VittifySwitcherOption(it, stringResource(it.labelRes)) }.toImmutableList()

        VittifySegmentedSwitcher(
            options = typeOptions,
            selected = categoryType,
            onSelect = { categoryType = it },
            style = VittifySwitcherStyle.Compact
        )

        VittifyPickerField(
            label = stringResource(R.string.select_category_icon),
            value = stringResource(R.string.change_action),
            placeholder = stringResource(R.string.select_category_icon),
            isRequired = true,
            leadingContent = {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Drawable(resId = iconResId, preserveOriginalTint = true),
                    badgeSize = sizes.avatarSm,
                    iconSize = sizes.iconLg,
                    containerColorOverride = parsedColor.copy(alpha = VittifyTheme.alpha.badgeContainer)
                )
            },
            onClick = { showIconSelector = true }
        )

        VittifyTextField(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.name_label),
            placeholder = stringResource(R.string.category_name),
            isRequired = true
        )

        VittifyTextField(
            value = description,
            onValueChange = { description = it },
            label = stringResource(R.string.description_label),
            placeholder = stringResource(R.string.description_hint),
            singleLine = false,
            maxLines = 2
        )

        VittifyPlatter {
            VittifyColorPicker(
                initialColor = remember(colorHex) {
                    runCatching { colorHex.toColorInt() }.getOrElse { 0xFF33B5E5.toInt() }
                },
                onColorChanged = { colorInt ->
                    colorHex = String.format("#%06X", 0xFFFFFF and colorInt)
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.compact),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onDelete != null && category != null && !category.isSystem) {
                VittifyButton(
                    text = stringResource(R.string.delete),
                    onClick = onDelete,
                    variant = VittifyButtonVariant.Destructive,
                    leadingIcon = Icons.Rounded.DeleteOutline
                )
            }

            VittifyButton(
                text = if (category == null) stringResource(R.string.create_category) else stringResource(R.string.update_category),
                onClick = { onSave(name.trim(), description.trim(), colorHex, iconResId, iconName, categoryType) },
                state = if (name.isNotBlank()) VittifyButtonState.Default else VittifyButtonState.Disabled,
                variant = VittifyButtonVariant.Primary,
                modifier = Modifier.weight(1f)
            )

            if (category?.isSystem == true && onReset != null) {
                VittifyIconButton(
                    icon = Icons.Outlined.RestartAlt,
                    contentDescription = stringResource(R.string.reset_to_default),
                    onClick = {
                        name = category.defaultName ?: category.name
                        description = category.defaultDescription ?: ""
                        colorHex = category.defaultColor ?: category.color
                        iconName = category.defaultIconName ?: category.iconName
                        iconResId = IconResolutionUtils.nameToResId(context, iconName)
                        categoryType = category.defaultCategoryType?.let { CategoryType.fromString(it) } ?: category.categoryType
                        onReset(category.id)
                    },
                    variant = VittifyIconButtonVariant.Tonal
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.standard))
    }
}
