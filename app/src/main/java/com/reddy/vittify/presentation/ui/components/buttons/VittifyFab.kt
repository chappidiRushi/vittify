package com.reddy.vittify.presentation.ui.components.buttons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuList
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyDropShadow
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import kotlinx.collections.immutable.ImmutableList

@Immutable
enum class VittifyFabSize {
    Default,
    Small
}

/**
 * Primary expressive squircle FAB with spring press compression, optional Small size,
 * optional extended label, and optional data-driven [menuActions] or custom [dropdownContent].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VittifyFab(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Add,
    label: String? = null,
    expanded: Boolean = true,
    size: VittifyFabSize = VittifyFabSize.Default,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    menuActions: ImmutableList<VittifyMenuAction>? = null,
    longClickMenuActions: ImmutableList<VittifyMenuAction>? = null,
    onLongClick: (() -> Unit)? = null,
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
    var longClickMenuExpanded by remember { mutableStateOf(false) }

    val fabDimension = when (size) {
        VittifyFabSize.Default -> sizes.fabSize
        VittifyFabSize.Small -> sizes.smallFabSize
    }
    val iconDimension = when (size) {
        VittifyFabSize.Default -> sizes.iconLg
        VittifyFabSize.Small -> sizes.iconMd
    }
    val fabShape = when (size) {
        VittifyFabSize.Default -> shapes.button
        VittifyFabSize.Small -> shapes.input
    }
    val showLabel = size == VittifyFabSize.Default && !label.isNullOrEmpty() && expanded
    val hasMenu = !menuActions.isNullOrEmpty() || dropdownContent != null
    val hasLongClick = onLongClick != null || !longClickMenuActions.isNullOrEmpty()

    val fabInnerContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(
                horizontal = if (showLabel) spacing.standard else spacing.none
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (!showLabel) contentDescription else null,
                modifier = Modifier.size(iconDimension)
            )
            if (size == VittifyFabSize.Default && !label.isNullOrEmpty()) {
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

    Box(modifier = modifier, contentAlignment = Alignment.BottomEnd) {
        if (hasLongClick) {
            Surface(
                shape = fabShape,
                color = containerColor,
                contentColor = contentColor,
                shadowElevation = elevation.none,
                tonalElevation = elevation.card,
                modifier = Modifier
                    .defaultMinSize(minWidth = fabDimension, minHeight = fabDimension)
                    .vittifyDropShadow(shape = fabShape, tier = VittifyShadowTier.Elevated)
                    .vittifyPressScale(
                        interactionSource = interactionSource,
                        pressedScale = motion.pressScale,
                        reducedMotion = motion.reducedMotion
                    )
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = {
                            haptic.click()
                            if (hasMenu) {
                                menuExpanded = !menuExpanded
                            } else {
                                onClick()
                            }
                        },
                        onLongClick = {
                            haptic.longClick()
                            if (!longClickMenuActions.isNullOrEmpty()) {
                                longClickMenuExpanded = true
                            } else {
                                onLongClick?.invoke()
                            }
                        }
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    fabInnerContent()
                }
            }
        } else {
            FloatingActionButton(
                onClick = {
                    haptic.click()
                    if (hasMenu) {
                        menuExpanded = !menuExpanded
                    } else {
                        onClick()
                    }
                },
                shape = fabShape,
                containerColor = containerColor,
                contentColor = contentColor,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = elevation.none,
                    pressedElevation = elevation.none,
                    focusedElevation = elevation.none,
                    hoveredElevation = elevation.none
                ),
                interactionSource = interactionSource,
                modifier = Modifier
                    .defaultMinSize(minWidth = fabDimension, minHeight = fabDimension)
                    .vittifyDropShadow(shape = fabShape, tier = VittifyShadowTier.Elevated)
                    .vittifyPressScale(
                        interactionSource = interactionSource,
                        pressedScale = motion.pressScale,
                        reducedMotion = motion.reducedMotion
                    )
            ) {
                fabInnerContent()
            }
        }

        if (hasMenu) {
            VittifyDropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                if (!menuActions.isNullOrEmpty()) {
                    VittifyDropdownMenuList(
                        actions = menuActions,
                        onDismiss = { menuExpanded = false }
                    )
                } else {
                    dropdownContent?.invoke(this) { menuExpanded = false }
                }
            }
        }

        if (!longClickMenuActions.isNullOrEmpty()) {
            VittifyDropdownMenu(
                expanded = longClickMenuExpanded,
                onDismissRequest = { longClickMenuExpanded = false }
            ) {
                VittifyDropdownMenuList(
                    actions = longClickMenuActions,
                    onDismiss = { longClickMenuExpanded = false }
                )
            }
        }
    }
}

/**
 * Animated bottom-end container for stacked [VittifyFab] actions with tokenized spacing
 * and navigation-bar inset handling.
 */
@Composable
fun BoxScope.VittifyFabStack(
    visible: Boolean,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(AnimatedVisibilityScope) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion

    AnimatedVisibility(
        visible = visible,
        enter = if (motion.reducedMotion) fadeIn() else fadeIn() + scaleIn(),
        exit = if (motion.reducedMotion) fadeOut() else fadeOut() + scaleOut(),
        modifier = modifier
            .align(Alignment.BottomEnd)
            .padding(spacing.standard)
            .padding(bottom = bottomPadding)
            .navigationBarsPadding()
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            content(this@AnimatedVisibility)
        }
    }
}
