package com.reddy.vittify.presentation.ui.features.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.graphics.toColorInt
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyColorPicker
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyIconPickerSheet
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.IconResolutionUtils

@Composable
fun EditSubcategorySheet(
    subcategory: SubcategoryEntity?,
    categoryColor: String,
    categoryIconResId: Int,
    onDismiss: () -> Unit,
    onSave: (name: String, iconResId: Int, iconName: String, color: String) -> Unit,
    onReset: ((Long) -> Unit)? = null,
    onDelete: ((Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    var name by remember(subcategory) { mutableStateOf(subcategory?.name ?: "") }
    var colorHex by remember(subcategory, categoryColor) {
        mutableStateOf(subcategory?.color ?: categoryColor)
    }
    var iconName by remember(subcategory, categoryIconResId) {
        mutableStateOf(
            subcategory?.iconName?.takeIf { it.isNotEmpty() }
                ?: IconResolutionUtils.resIdToName(context, subcategory?.iconResId ?: categoryIconResId)
                    .takeIf { it.isNotEmpty() } ?: "type_food_dining"
        )
    }
    var iconResId by remember(iconName) {
        mutableIntStateOf(
            IconResolutionUtils.nameToResId(context, iconName)
                .takeIf { it != 0 } ?: R.drawable.type_food_dining
        )
    }

    var showIconSelector by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    val fallbackColor = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (showDeleteConfirmation && subcategory != null) {
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_subcategory),
            message = "Delete \"${subcategory.name}\" subcategory?",
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            onConfirm = {
                showDeleteConfirmation = false
                onDelete?.invoke(subcategory.id)
            },
            onDismiss = { showDeleteConfirmation = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.standard, vertical = spacing.tight),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        // Top Preview Section
        VittifyPlatter(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Text(
                    text = "Preview",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VittifyChip(
                    label = name.ifEmpty { stringResource(R.string.subcategory) },
                    variant = VittifyChipVariant.Action,
                    accentColor = parsedColor,
                    leadingContent = {
                        Icon(
                            painter = painterResource(id = iconResId),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(sizes.iconSm)
                        )
                    },
                    compact = true,
                    onClick = null
                )
            }
        }

        // Icon picker with bottom-right pencil + Name input
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.fabSize)
                    .clickable { showIconSelector = true },
                contentAlignment = Alignment.Center
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Drawable(resId = iconResId, preserveOriginalTint = true),
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.fabSize,
                    iconSize = sizes.iconLg,
                    containerColorOverride = parsedColor.copy(alpha = 0.22f)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(sizes.iconMd)
                        .clip(VittifyTheme.shapes.pill)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(
                            width = sizes.borderFocused,
                            color = MaterialTheme.colorScheme.surface,
                            shape = VittifyTheme.shapes.pill
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.select_category_icon),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(sizes.iconXxs)
                    )
                }
            }

            VittifyTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.name_label),
                placeholder = stringResource(R.string.subcategory),
                isRequired = true,
                modifier = Modifier.weight(1f)
            )
        }

        VittifyPlatter {
            VittifyColorPicker(
                initialColor = remember(colorHex) {
                    runCatching { colorHex.toColorInt() }.getOrElse { 0xFF757575.toInt() }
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
            if (onDelete != null && subcategory != null && !subcategory.isSystem) {
                VittifyButton(
                    text = stringResource(R.string.delete),
                    onClick = { showDeleteConfirmation = true },
                    variant = VittifyButtonVariant.Destructive,
                    leadingIcon = Icons.Rounded.DeleteOutline
                )
            }

            VittifyButton(
                text = if (subcategory == null) stringResource(R.string.create_subcategory) else stringResource(R.string.update_subcategory),
                onClick = { onSave(name.trim(), iconResId, iconName, colorHex) },
                state = if (name.isNotBlank()) VittifyButtonState.Default else VittifyButtonState.Disabled,
                variant = VittifyButtonVariant.Primary,
                modifier = Modifier.weight(1f)
            )

            if (subcategory?.isSystem == true && onReset != null) {
                VittifyIconButton(
                    icon = Icons.Outlined.RestartAlt,
                    contentDescription = stringResource(R.string.reset_to_default),
                    onClick = {
                        name = subcategory.defaultName ?: subcategory.name
                        colorHex = subcategory.defaultColor ?: categoryColor
                        iconName = subcategory.defaultIconName ?: subcategory.iconName
                        iconResId = IconResolutionUtils.nameToResId(context, iconName)
                        onReset(subcategory.id)
                    },
                    variant = VittifyIconButtonVariant.Tonal
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.standard))
    }
}
