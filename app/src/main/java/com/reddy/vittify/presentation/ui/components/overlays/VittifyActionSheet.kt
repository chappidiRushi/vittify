package com.reddy.vittify.presentation.ui.components.overlays

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList

/**
 * Reusable modal bottom sheet displaying a segmented list of [VittifyMenuAction] items.
 * Eliminates ad-hoc modal sheets that manually map action lists into [VittifyListItem] columns.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyActionSheet(
    title: String,
    actions: ImmutableList<VittifyMenuAction>,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
) {
    val spacing = VittifyTheme.spacing
    val alpha = VittifyTheme.alpha

    VittifyModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        title = title,
        subtitle = subtitle,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard)
                .padding(bottom = spacing.hero),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
        ) {
            actions.forEachIndexed { index, action ->
                val tint = when {
                    !action.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = alpha.disabled)
                    action.isDestructive -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
                val iconTint = when {
                    !action.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = alpha.disabled)
                    action.isDestructive -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                VittifyListItem(
                    position = ListItemPosition.from(index, actions.size),
                    leading = action.icon?.let { icon ->
                        {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint
                            )
                        }
                    },
                    headline = {
                        Text(
                            text = action.text,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    supporting = action.subtitle?.let { sub ->
                        {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    trailing = action.trailingIcon?.let { trailing ->
                        {
                            Icon(
                                imageVector = trailing,
                                contentDescription = null,
                                tint = iconTint
                            )
                        }
                    },
                    onClick = if (action.enabled) {
                        {
                            onDismissRequest()
                            action.onClick()
                        }
                    } else {
                        null
                    },
                    onLongClick = if (action.enabled && action.onLongClick != null) {
                        {
                            onDismissRequest()
                            action.onLongClick.invoke()
                        }
                    } else {
                        null
                    }
                )
            }
        }
    }
}
