package com.reddy.vittify.presentation.ui.features.settings.importwizard.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.R
import com.reddy.vittify.data.backup.importwizard.RangeSelectionTracker
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
fun SelectionActionBar(
    totalCount: Int,
    selectedCount: Int,
    rangeTracker: RangeSelectionTracker,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onApplyRange: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val allSelected = selectedCount == totalCount && totalCount > 0

    VittifyPlatter(
        modifier = modifier.fillMaxWidth(),
        shape = shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.items_selected_format, selectedCount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (rangeTracker.isRangeReady) {
                        VittifyChip(
                            label = "Select Range (${rangeTracker.rangeCount})",
                            selected = true,
                            variant = VittifyChipVariant.Filter,
                            leadingIcon = Icons.Rounded.CheckCircle,
                            compact = true,
                            onClick = onApplyRange
                        )
                    }

                    VittifyIconButton(
                        icon = if (allSelected) Icons.Rounded.Deselect else Icons.Rounded.SelectAll,
                        contentDescription = if (allSelected) {
                            stringResource(R.string.deselect_all)
                        } else {
                            stringResource(R.string.select_all)
                        },
                        variant = VittifyIconButtonVariant.Tonal,
                        onClick = {
                            if (allSelected) onDeselectAll() else onSelectAll()
                        }
                    )
                }
            }

            if (!rangeTracker.isRangeReady) {
                Text(
                    text = if (rangeTracker.firstIndex != null) {
                        "1 item picked for range. Tap another item to select range."
                    } else {
                        "Tip: Select any 2 items to quickly select a range."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
