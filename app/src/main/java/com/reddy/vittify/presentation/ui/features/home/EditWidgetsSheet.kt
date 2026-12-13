package com.reddy.vittify.presentation.ui.features.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.preferences.HomeWidget
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitch
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyReorderableList
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Immutable
data class HomeWidgetUiModel(
    val widget: HomeWidget,
    val isVisible: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditWidgetsSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    widgets: ImmutableList<HomeWidgetUiModel>,
    onToggleVisibility: (HomeWidget, Boolean) -> Unit,
    onReorder: (List<HomeWidget>) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    var reorderableWidgets by remember { mutableStateOf(widgets) }

    LaunchedEffect(widgets) {
        if (reorderableWidgets != widgets) {
            reorderableWidgets = widgets
        }
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        title = stringResource(R.string.edit_widgets),
        subtitle = stringResource(R.string.edit_widgets_desc)
    ) {
        VittifyReorderableList(
            items = reorderableWidgets,
            keyOf = { it.widget.name },
            onMove = { fromIndex, toIndex ->
                val mutable = reorderableWidgets.toMutableList()
                val moved = mutable.removeAt(fromIndex)
                mutable.add(toIndex, moved)
                val updated = mutable.toImmutableList()
                reorderableWidgets = updated
                onReorder(updated.map { it.widget })
            },
            contentPadding = PaddingValues(horizontal = spacing.standard, vertical = spacing.micro),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = spacing.hero)
        ) { widgetModel, position, dragHandleModifier, _ ->
            VittifyListItem(
                position = position,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                onClick = { onToggleVisibility(widgetModel.widget, !widgetModel.isVisible) },
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = stringResource(R.string.reorder),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = dragHandleModifier.size(sizes.iconLg)
                    )
                },
                headline = {
                    Text(
                        text = widgetModel.widget.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailing = {
                    VittifySwitch(
                        checked = widgetModel.isVisible,
                        onCheckedChange = { checked -> onToggleVisibility(widgetModel.widget, checked) }
                    )
                }
            )
        }
    }
}
