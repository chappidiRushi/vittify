package com.reddy.vittify.presentation.ui.components.buttons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale

/**
 * Primary expressive squircle FAB with spring press compression, optional extended label,
 * and optional contextual dropdown menu.
 */
@Composable
fun VittifyFab(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Add,
    label: String? = null,
    expanded: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    dropdownContent: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null
) {
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val elevation = VittifyTheme.elevation
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier, contentAlignment = Alignment.BottomEnd) {
        FloatingActionButton(
            onClick = {
                haptic.click()
                if (dropdownContent != null) {
                    menuExpanded = !menuExpanded
                } else {
                    onClick()
                }
            },
            shape = shapes.button,
            containerColor = containerColor,
            contentColor = contentColor,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = elevation.floatingBar,
                pressedElevation = elevation.card
            ),
            interactionSource = interactionSource,
            modifier = Modifier
                .defaultMinSize(minWidth = sizes.fabSize, minHeight = sizes.fabSize)
                .vittifyPressScale(
                    interactionSource = interactionSource,
                    pressedScale = motion.pressScale,
                    reducedMotion = motion.reducedMotion
                )
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (!label.isNullOrEmpty() && expanded) spacing.standard else spacing.none
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = if (label.isNullOrEmpty() || !expanded) contentDescription else null,
                    modifier = Modifier.size(sizes.iconLg)
                )
                if (!label.isNullOrEmpty()) {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = fadeIn() + expandHorizontally(),
                        exit = fadeOut() + shrinkHorizontally()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(spacing.tight))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        if (dropdownContent != null) {
            val menuBorder = VittifyTheme.platterBorder()
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                shape = shapes.platter,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .clip(shapes.platter)
                    .then(if (menuBorder != null) Modifier.border(menuBorder, shapes.platter) else Modifier)
            ) {
                dropdownContent { menuExpanded = false }
            }
        }
    }
}
