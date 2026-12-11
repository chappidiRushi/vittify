package com.reddy.vittify.presentation.ui.components.overlays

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.reddy.vittify.R
import com.reddy.vittify.presentation.common.icons.VittifyIconCatalog
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifySelectableBadgeTile
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Searchable icon and brand picker bottom sheet built from [VittifyModalBottomSheet],
 * [VittifySearchBar], and [VittifySelectableBadgeTile]. Replaces the legacy `IconSelector`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyIconPickerSheet(
    selectedIconName: String?,
    onIconSelected: (String) -> Unit,
    onDismissRequest: () -> Unit,
    title: String = stringResource(R.string.select_category_icon)
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.72f).dp

    var query by remember { mutableStateOf("") }
    val allIcons = remember(context) { VittifyIconCatalog.getAllIcons(context) }
    val groupedIcons = remember(allIcons, query) {
        val trimmed = query.trim()
        val matches = if (trimmed.isEmpty()) {
            allIcons
        } else {
            allIcons.filter {
                it.name.contains(trimmed, ignoreCase = true) ||
                    it.category.contains(trimmed, ignoreCase = true)
            }
        }
        matches.groupBy { it.category }
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismissRequest,
        title = title
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = spacing.compact)
        ) {
            VittifySearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search icons..."
            )

            Spacer(modifier = Modifier.height(spacing.compact))

            if (groupedIcons.isEmpty()) {
                VittifyStateView(
                    mode = VittifyStateMode.Empty,
                    title = "No matching icons",
                    message = "Try a different keyword.",
                    icon = Icons.Rounded.SearchOff,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.chartHeight)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.compact),
                    contentPadding = PaddingValues(bottom = spacing.hero)
                ) {
                    groupedIcons.forEach { (category, iconsInCategory) ->
                        item(key = "header_$category") {
                            VittifySectionHeader(
                                title = category,
                                trailingContent = {
                                    VittifyChip(
                                        label = iconsInCategory.size.toString(),
                                        variant = VittifyChipVariant.StatusTag,
                                        compact = true
                                    )
                                }
                            )
                        }
                        val rows = iconsInCategory.chunked(4)
                        rows.forEachIndexed { rowIndex, rowIcons ->
                            item(key = "grid_${category}_$rowIndex") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                ) {
                                    rowIcons.forEach { icon ->
                                        VittifySelectableBadgeTile(
                                            label = icon.name,
                                            iconSpec = VittifyIconSpec.Drawable(
                                                resId = icon.resourceId,
                                                preserveOriginalTint = true
                                            ),
                                            selected = icon.iconName == selectedIconName,
                                            tone = VittifyBadgeTone.NEUTRAL,
                                            compact = false,
                                            fillAvailableWidth = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                onIconSelected(icon.iconName)
                                                onDismissRequest()
                                            }
                                        )
                                    }
                                    repeat(4 - rowIcons.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
