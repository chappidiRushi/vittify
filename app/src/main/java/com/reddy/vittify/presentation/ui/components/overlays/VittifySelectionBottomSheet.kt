package com.reddy.vittify.presentation.ui.components.overlays

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf

@Immutable
data class VittifySelectionOption<K>(
    val key: K,
    val title: String,
    val subtitle: String? = null,
    val trailingText: String? = null,
    val iconSpec: VittifyIconSpec? = null,
    val badgeTone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL
)

@Immutable
enum class VittifySelectionLayout {
    List,
    Grid
}

/**
 * Generic searchable single- or multi-select bottom sheet replacing AccountSelectionSheet,
 * CategorySelectionSheet, CurrencySelectionBottomSheet, LanguageSelectionBottomSheet, and BudgetSelectionSheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <K> VittifySelectionBottomSheet(
    title: String,
    options: ImmutableList<VittifySelectionOption<K>>,
    selectedKeys: ImmutableSet<K>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    layout: VittifySelectionLayout = VittifySelectionLayout.List,
    multiSelect: Boolean = false,
    searchable: Boolean = options.size > 6,
    searchPlaceholder: String = "Search...",
    emptySearchTitle: String = "No matches",
    emptySearchMessage: String = "Try a different keyword.",
    noneOptionLabel: String? = null,
    onNoneSelected: (() -> Unit)? = null,
    applyButtonLabel: String = "Apply",
    onSingleSelect: ((K) -> Unit)? = null,
    onMultiSelectApply: ((Set<K>) -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val haptic = rememberAppHapticFeedback()

    var query by remember { mutableStateOf("") }
    var workingSelection by remember(selectedKeys) { mutableStateOf(selectedKeys.toSet()) }

    val filteredOptions = remember(options, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) options
        else options.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                (it.subtitle?.contains(trimmed, ignoreCase = true) == true)
        }
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle,
        modifier = modifier,
        footerContent = if (multiSelect && onMultiSelectApply != null) {
            {
                VittifyButton(
                    text = "$applyButtonLabel (${workingSelection.size})",
                    onClick = {
                        onMultiSelectApply(workingSelection)
                        onDismiss()
                    },
                    variant = VittifyButtonVariant.Primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            if (searchable) {
                VittifySearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = searchPlaceholder
                )
            }

            if (noneOptionLabel != null && onNoneSelected != null) {
                val noneSelected = if (multiSelect) workingSelection.isEmpty() else selectedKeys.isEmpty()
                VittifyListItem(
                    headline = {
                        Text(
                            text = noneOptionLabel,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    selected = noneSelected,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    position = ListItemPosition.Single,
                    onClick = {
                        if (multiSelect) {
                            workingSelection = emptySet()
                        } else {
                            onNoneSelected()
                            onDismiss()
                        }
                    }
                )
            }

            if (filteredOptions.isEmpty()) {
                VittifyStateView(
                    mode = VittifyStateMode.Empty,
                    icon = Icons.Rounded.SearchOff,
                    title = emptySearchTitle,
                    message = emptySearchMessage
                )
            } else if (layout == VittifySelectionLayout.Grid) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = sizes.gridMinCellWidth),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = sizes.chartHeight * 2),
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                    verticalArrangement = Arrangement.spacedBy(spacing.compact),
                    contentPadding = PaddingValues(bottom = spacing.standard)
                ) {
                    items(items = filteredOptions, key = { it.key.toString() }) { option ->
                        val isSelected = if (multiSelect) option.key in workingSelection else option.key in selectedKeys
                        VittifySurface(
                            onClick = {
                                haptic.selection()
                                if (multiSelect) {
                                    workingSelection = if (isSelected) {
                                        workingSelection - option.key
                                    } else {
                                        workingSelection + option.key
                                    }
                                } else {
                                    onSingleSelect?.invoke(option.key)
                                    onDismiss()
                                }
                            },
                            shape = shapes.input,
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shadowTier = VittifyShadowTier.Subtle,
                            border = if (isSelected) {
                                BorderStroke(sizes.borderSelected, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            }
                        ) {
                            Column(
                                modifier = Modifier.padding(spacing.compact),
                                verticalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (option.iconSpec != null) {
                                        VittifyCategoryBadge(
                                            iconSpec = option.iconSpec,
                                            tone = option.badgeTone,
                                            badgeSize = sizes.avatarSm,
                                            iconSize = sizes.iconMd
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!option.subtitle.isNullOrBlank()) {
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!option.trailingText.isNullOrBlank()) {
                                    Text(
                                        text = option.trailingText,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = sizes.chartHeight * 2),
                    verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
                    contentPadding = PaddingValues(bottom = spacing.standard)
                ) {
                    itemsIndexed(
                        items = filteredOptions,
                        key = { _, item -> item.key.toString() }
                    ) { index, option ->
                        val isSelected = if (multiSelect) option.key in workingSelection else option.key in selectedKeys
                        val position = ListItemPosition.from(index, filteredOptions.size)
                        VittifyListItem(
                            position = position,
                            selected = isSelected,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = {
                                if (multiSelect) {
                                    workingSelection = if (isSelected) {
                                        workingSelection - option.key
                                    } else {
                                        workingSelection + option.key
                                    }
                                } else {
                                    onSingleSelect?.invoke(option.key)
                                    onDismiss()
                                }
                            },
                            leading = option.iconSpec?.let { spec ->
                                {
                                    VittifyCategoryBadge(
                                        iconSpec = spec,
                                        tone = option.badgeTone,
                                        badgeSize = sizes.avatarSm,
                                        iconSize = sizes.iconMd
                                    )
                                }
                            },
                            headline = {
                                Text(
                                    text = option.title,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supporting = option.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                                {
                                    Text(
                                        text = sub,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                ) {
                                    if (!option.trailingText.isNullOrBlank()) {
                                        Text(
                                            text = option.trailingText,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (multiSelect) {
                                        VittifyCheckbox(
                                            checked = isSelected,
                                            onCheckedChange = null
                                        )
                                    } else if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }

            if (!multiSelect) {
                Spacer(modifier = Modifier.height(spacing.tight))
            }
        }
    }
}
