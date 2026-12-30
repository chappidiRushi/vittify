package com.reddy.vittify.presentation.ui.features.tags

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.toColorInt
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.IconResolutionUtils
import kotlinx.collections.immutable.persistentListOf

enum class DebtTrackingMode {
    NONE,
    THEY_OWE_ME,
    I_OWE_THEM;

    fun toLedgerDirection(): LedgerDirection? = when (this) {
        NONE -> null
        THEY_OWE_ME -> LedgerDirection.LENT
        I_OWE_THEM -> LedgerDirection.BORROWED
    }

    companion object {
        fun fromLedgerDirection(direction: LedgerDirection?): DebtTrackingMode = when (direction) {
            LedgerDirection.LENT -> THEY_OWE_ME
            LedgerDirection.BORROWED -> I_OWE_THEM
            else -> NONE
        }
    }
}

fun parseTagColorOrNull(hex: String): Color? =
    if (hex.isBlank()) {
        null
    } else {
        runCatching { Color(hex.toColorInt()) }.getOrNull()?.takeIf { it.alpha > 0f }
    }

fun parseTagColor(hex: String, fallback: Color): Color =
    parseTagColorOrNull(hex) ?: fallback

/**
 * Renders the leading avatar (for people) or icon badge (for tags) consistently across lists and sheets.
 */
@Composable
fun TagLeadingBadge(
    tag: TagEntity,
    badgeSize: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shapes = VittifyTheme.shapes
    val colors = VittifyTheme.colors

    if (tag.type == TagType.PERSON) {
        if (tag.iconName.isNotBlank()) {
            val avatarUri = remember(tag.iconName) { Uri.parse(tag.iconName) }
            val bgColor = parseTagColorOrNull(tag.color) ?: Color.Transparent
            VittifyProfileAvatar(
                profileImageUri = avatarUri,
                backgroundColor = bgColor,
                size = badgeSize,
                shape = shapes.pill,
                contentDescription = tag.name,
                modifier = modifier
            )
        } else {
            val dotColor = parseTagColor(tag.color, MaterialTheme.colorScheme.primary)
            Box(
                modifier = modifier
                    .size(badgeSize)
                    .clip(shapes.pill)
                    .background(dotColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = tag.name,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    } else {
        val dotColor = parseTagColor(tag.color, colors.transfer)
        val iconSpec = remember(tag.iconName, context) {
            resolveCategoryIconSpec(context, tag.iconName, 0, Icons.Rounded.LocalOffer)
        }
        VittifyCategoryBadge(
            iconSpec = iconSpec,
            badgeShape = VittifyBadgeShape.Squircle,
            badgeSize = badgeSize,
            iconSize = iconSize,
            containerColorOverride = dotColor.copy(alpha = VittifyTheme.alpha.badgeContainer),
            contentColorOverride = dotColor,
            contentDescription = tag.name,
            modifier = modifier
        )
    }
}

/**
 * Compact leading avatar/icon for [VittifyChip] when the tag has an assigned icon or person avatar.
 */
@Composable
fun TagChipLeading(tag: TagEntity): (@Composable () -> Unit)? {
    if (tag.iconName.isBlank()) return null
    val context = LocalContext.current
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    if (tag.type == TagType.PERSON) {
        val avatarUri = remember(tag.iconName) { Uri.parse(tag.iconName) }
        val bgColor = parseTagColorOrNull(tag.color) ?: Color.Transparent
        return {
            VittifyProfileAvatar(
                profileImageUri = avatarUri,
                backgroundColor = bgColor,
                size = sizes.iconSm,
                shape = shapes.pill,
                contentDescription = ""
            )
        }
    }

    val resId = remember(tag.iconName, context) {
        IconResolutionUtils.nameToResId(context, tag.iconName)
    }
    if (resId == 0) return null
    return {
        Icon(
            painter = painterResource(id = resId),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(sizes.iconSm)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagFieldPickerRow(
    type: TagType,
    allTags: List<TagEntity>,
    selectedIds: Set<Long>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = if (type == TagType.PERSON) "People" else "Tags",
    placeholder: String? = null,
    compact: Boolean = false
) {
    val resolvedPlaceholder = placeholder ?: when {
        compact -> "None"
        type == TagType.PERSON -> "Select people (e.g. Mom, Wife)"
        else -> "Select tags (e.g. Trips, Wedding)"
    }
    val spacing = VittifyTheme.spacing
    val fallbackColor = if (type == TagType.PERSON) MaterialTheme.colorScheme.primary else VittifyTheme.colors.transfer
    val selectedTags = remember(allTags, selectedIds) {
        allTags.filter { it.id in selectedIds }
    }
    val summaryValue = remember(selectedTags) {
        when {
            selectedTags.isEmpty() -> null
            selectedTags.size <= 3 -> selectedTags.joinToString(", ") { it.name }
            else -> "${selectedTags.take(2).joinToString(", ") { it.name }} +${selectedTags.size - 2}"
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.micro)
    ) {
        VittifyPickerField(
            label = label,
            value = summaryValue,
            placeholder = resolvedPlaceholder,
            leadingIcon = if (type == TagType.PERSON) Icons.Rounded.Person else Icons.Rounded.LocalOffer,
            compact = compact,
            onClick = onClick
        )
        if (selectedTags.isNotEmpty() && !compact) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                selectedTags.forEach { tag ->
                    VittifyChip(
                        label = tag.name,
                        variant = VittifyChipVariant.StatusTag,
                        accentColor = parseTagColor(tag.color, fallbackColor),
                        leadingContent = TagChipLeading(tag),
                        compact = true
                    )
                }
            }
        }
    }
}

@Composable
fun DebtTrackingModePicker(
    selectedMode: DebtTrackingMode,
    onModeChange: (DebtTrackingMode) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Track balance"
) {
    val spacing = VittifyTheme.spacing
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.micro)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        VittifySegmentedSwitcher(
            options = persistentListOf(
                VittifySwitcherOption(DebtTrackingMode.NONE, "No payback"),
                VittifySwitcherOption(DebtTrackingMode.THEY_OWE_ME, "They owe"),
                VittifySwitcherOption(DebtTrackingMode.I_OWE_THEM, "I owe")
            ),
            selected = selectedMode,
            onSelect = onModeChange
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TagMultiSelectBottomSheet(
    type: TagType,
    options: List<TagEntity>,
    selectedIds: Set<Long>,
    onApply: (Set<Long>) -> Unit,
    onQuickCreate: (String, (TagEntity) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onManageClick: (() -> Unit)? = null,
    title: String = if (type == TagType.PERSON) "Select people" else "Select tags"
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    var query by remember { mutableStateOf("") }
    var workingSelection by remember(selectedIds) { mutableStateOf(selectedIds) }

    val filtered = remember(options, query) {
        val q = query.trim().lowercase()
        options.filter { !it.isArchived || it.id in workingSelection }
            .filter { q.isEmpty() || it.name.lowercase().contains(q) }
    }
    val canQuickCreate = remember(options, query) {
        val norm = TagEntity.normalize(query)
        norm.isNotEmpty() && options.none { it.normalizedName == norm && it.type == type }
    }

    VittifyModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard, vertical = spacing.tight),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (onManageClick != null) {
                    VittifyIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Manage",
                        variant = VittifyIconButtonVariant.Tonal,
                        onClick = {
                            onDismiss()
                            onManageClick()
                        }
                    )
                }
            }

            VittifyTextField(
                value = query,
                onValueChange = { query = it },
                label = if (type == TagType.PERSON) "Search or add person" else "Search or add tag",
                placeholder = if (type == TagType.PERSON) "Mom, Dad, Wife..." else "Trips, Wedding...",
                leadingIcon = if (type == TagType.PERSON) Icons.Rounded.Person else Icons.Rounded.LocalOffer
            )

            if (canQuickCreate) {
                val createLabel = if (type == TagType.PERSON) "Add person \"${query.trim()}\"" else "Create tag \"${query.trim()}\""
                VittifyButton(
                    text = createLabel,
                    leadingIcon = Icons.Rounded.Add,
                    variant = VittifyButtonVariant.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val nameToCreate = query.trim()
                        onQuickCreate(nameToCreate) { created ->
                            workingSelection = workingSelection + created.id
                            query = ""
                        }
                    }
                )
            }

            if (filtered.isEmpty()) {
                Text(
                    text = if (type == TagType.PERSON) {
                        "No people yet. Type a name above to add one."
                    } else {
                        "No tags yet. Type a name above to create one."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing.standard)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = sizes.chartHeight * 1.4f),
                    verticalArrangement = Arrangement.spacedBy(spacing.none)
                ) {
                    items(filtered, key = { it.id }) { tag ->
                        val isSelected = tag.id in workingSelection
                        VittifyListItem(
                            headline = {
                                Text(
                                    text = tag.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            supporting = if (tag.isArchived) {
                                {
                                    Text(
                                        text = "Archived",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else null,
                            leading = {
                                TagLeadingBadge(
                                    tag = tag,
                                    badgeSize = sizes.iconLg,
                                    iconSize = sizes.iconXs
                                )
                            },
                            trailing = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            onClick = {
                                workingSelection = if (isSelected) {
                                    workingSelection - tag.id
                                } else {
                                    workingSelection + tag.id
                                }
                            }
                        )
                        VittifyHorizontalDivider()
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = spacing.standard),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                if (workingSelection.isNotEmpty()) {
                    VittifyButton(
                        text = "Clear",
                        variant = VittifyButtonVariant.Tonal,
                        onClick = { workingSelection = emptySet() }
                    )
                }
                VittifyButton(
                    text = "Done (${workingSelection.size})",
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Large,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onApply(workingSelection)
                        onDismiss()
                    }
                )
            }
        }
    }
}
