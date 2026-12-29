package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuList
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.data.preferences.NavigationBarStyle
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyWindowWidthClass
import com.reddy.vittify.presentation.ui.theme.vittifySurface
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class VittifyNavItem<T>(
    val route: T,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon
)

@Immutable
data class VittifyNavUtilityAction(
    val label: String,
    val icon: ImageVector,
    val contentDescription: String = label,
    val iconContent: (@Composable () -> Unit)? = null,
    val statusDotColor: Color? = null,
    val onClick: () -> Unit
)

/**
 * Adaptive navigation chrome supporting Compact bottom bars (Normal & Floating Toolbar)
 * and Medium/Expanded NavigationRail per GEMINI.md Rules 34 and 46.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
fun <T> VittifyBottomBar(
    items: ImmutableList<VittifyNavItem<T>>,
    selectedRoute: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    style: NavigationBarStyle = NavigationBarStyle.NORMAL,
    visible: Boolean = true,
    hideLabels: Boolean = false,
    hidePillIndicator: Boolean = false,
    onQuickAddClick: (() -> Unit)? = null,
    quickAddLongClickActions: ImmutableList<VittifyMenuAction>? = null,
    quickAddContentDescription: String = "Add",
    quickAddModifier: (@Composable AnimatedVisibilityScope.() -> Modifier)? = null,
    utilityAction: VittifyNavUtilityAction? = null,
    trailingFabContent: (@Composable () -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()

    val barEnter = if (motion.reducedMotion) fadeIn() else fadeIn() + slideInVertically(initialOffsetY = { it })
    val barExit = if (motion.reducedMotion) fadeOut() else fadeOut() + slideOutVertically(targetOffsetY = { it })

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = visible && style == NavigationBarStyle.NORMAL,
            enter = barEnter,
            exit = barExit
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                VittifyHorizontalDivider(
                    thickness = sizes.hairlineThickness,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = VittifyTheme.alpha.hairlineDivider)
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = VittifyTheme.elevation.card,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items.forEachIndexed { index, item ->
                        if (utilityAction != null && index == items.lastIndex && items.size > 1) {
                            val utilityIconSize = if (hidePillIndicator && hideLabels) sizes.iconXl else sizes.iconLg
                            NavigationBarItem(
                                selected = false,
                                onClick = {
                                    haptic.selection()
                                    utilityAction.onClick()
                                },
                                icon = {
                                    if (utilityAction.iconContent != null) {
                                        utilityAction.iconContent.invoke()
                                    } else {
                                        Icon(
                                            imageVector = utilityAction.icon,
                                            contentDescription = utilityAction.contentDescription,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(utilityIconSize)
                                        )
                                    }
                                },
                                label = if (hideLabels) null else {
                                    {
                                        NavBarUtilityLabel(
                                            text = utilityAction.label,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            statusDotColor = utilityAction.statusDotColor
                                        )
                                    }
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = Color.Transparent
                                )
                            )
                        }

                        val isSelected = selectedRoute != null && item.route == selectedRoute
                        val iconSize = if (hidePillIndicator && hideLabels) sizes.iconXl else sizes.iconLg
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                haptic.selection()
                                onSelect(item.route)
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.icon,
                                    contentDescription = item.label,
                                    tint = if (isSelected) {
                                        if (hidePillIndicator) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(iconSize)
                                )
                            },
                            label = if (hideLabels) null else {
                                {
                                    NavBarItemLabel(
                                        text = item.label,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = if (hidePillIndicator) Color.Transparent else MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = visible && style == NavigationBarStyle.FLOATING,
            enter = barEnter,
            exit = barExit,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, MaterialTheme.colorScheme.surface)
                        )
                    ),
                contentAlignment = Alignment.BottomCenter
            ) {
                Row(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.standard, vertical = spacing.tight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    val toolbarShape = FloatingToolbarDefaults.ContainerShape
                    HorizontalFloatingToolbar(
                        expanded = true,
                        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                            toolbarContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .vittifySurface(
                                shape = toolbarShape,
                                containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow),
                                shadowTier = VittifyShadowTier.Elevated,
                                applyShadow = true
                            )
                    ) {
                        items.forEachIndexed { index, item ->
                            if (index == 2 && onQuickAddClick != null) {
                                var quickAddMenuExpanded by remember { mutableStateOf(false) }
                                Box {
                                    if (!quickAddLongClickActions.isNullOrEmpty()) {
                                        val quickAddInteraction = remember { MutableInteractionSource() }
                                        Surface(
                                            shape = FloatingToolbarDefaults.ContainerShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier
                                                .padding(horizontal = spacing.micro)
                                                .defaultMinSize(minWidth = sizes.minTouchTarget, minHeight = sizes.minTouchTarget)
                                                .clip(FloatingToolbarDefaults.ContainerShape)
                                                .then(quickAddModifier?.invoke(this@AnimatedVisibility) ?: Modifier)
                                                .combinedClickable(
                                                    interactionSource = quickAddInteraction,
                                                    indication = ripple(),
                                                    onClick = {
                                                        haptic.click()
                                                        onQuickAddClick()
                                                    },
                                                    onLongClick = {
                                                        haptic.longClick()
                                                        quickAddMenuExpanded = true
                                                    }
                                                )
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = spacing.compact),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = quickAddContentDescription
                                                )
                                            }
                                        }
                                        VittifyDropdownMenu(
                                            expanded = quickAddMenuExpanded,
                                            onDismissRequest = { quickAddMenuExpanded = false }
                                        ) {
                                            VittifyDropdownMenuList(
                                                actions = quickAddLongClickActions,
                                                onDismiss = { quickAddMenuExpanded = false }
                                            )
                                        }
                                    } else {
                                        FloatingToolbarButton(
                                            checked = false,
                                            onCheckedChange = {
                                                haptic.click()
                                                onQuickAddClick()
                                            },
                                            icon = Icons.Rounded.Add,
                                            contentDescription = quickAddContentDescription,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = quickAddModifier?.invoke(this@AnimatedVisibility) ?: Modifier
                                        )
                                    }
                                }
                            }

                            val isSelected = selectedRoute != null && item.route == selectedRoute
                            FloatingToolbarButton(
                                checked = isSelected,
                                onCheckedChange = {
                                    haptic.selection()
                                    onSelect(item.route)
                                },
                                icon = if (isSelected) item.selectedIcon else item.icon,
                                contentDescription = item.label,
                                label = item.label,
                                showLabel = isSelected && !hideLabels,
                                animateLabel = true,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (utilityAction != null) {
                            FloatingToolbarButton(
                                checked = false,
                                onCheckedChange = {
                                    haptic.selection()
                                    utilityAction.onClick()
                                },
                                icon = utilityAction.icon,
                                iconContent = utilityAction.iconContent,
                                statusDotColor = utilityAction.statusDotColor,
                                contentDescription = utilityAction.contentDescription,
                                label = utilityAction.label,
                                showLabel = !hideLabels,
                                animateLabel = false,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }

                    trailingFabContent?.invoke()
                }
            }
        }
    }
}

@Composable
fun <T> VittifyNavigationRail(
    items: ImmutableList<VittifyNavItem<T>>,
    selectedRoute: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    headerContent: (@Composable () -> Unit)? = null,
    utilityAction: VittifyNavUtilityAction? = null
) {
    val haptic = rememberAppHapticFeedback()
    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        header = { headerContent?.invoke() }
    ) {
        items.forEach { item ->
            val isSelected = selectedRoute != null && item.route == selectedRoute
            NavigationRailItem(
                selected = isSelected,
                onClick = {
                    haptic.selection()
                    onSelect(item.route)
                },
                icon = {
                    Icon(
                        imageVector = if (isSelected) item.selectedIcon else item.icon,
                        contentDescription = item.label
                    )
                },
                label = {
                    NavBarItemLabel(text = item.label)
                },
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
        if (utilityAction != null) {
            NavigationRailItem(
                selected = false,
                onClick = {
                    haptic.selection()
                    utilityAction.onClick()
                },
                icon = {
                    if (utilityAction.iconContent != null) {
                        utilityAction.iconContent.invoke()
                    } else {
                        Icon(
                            imageVector = utilityAction.icon,
                            contentDescription = utilityAction.contentDescription,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                },
                label = {
                    NavBarUtilityLabel(
                        text = utilityAction.label,
                        color = MaterialTheme.colorScheme.tertiary,
                        statusDotColor = utilityAction.statusDotColor
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingToolbarButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    iconContent: (@Composable () -> Unit)? = null,
    statusDotColor: Color? = null,
    label: String? = null,
    showLabel: Boolean = false,
    animateLabel: Boolean = false
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    TonalToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = ToggleButtonDefaults.shapes(
            shape = FloatingToolbarDefaults.ContainerShape,
            checkedShape = shapes.pill
        ),
        colors = ToggleButtonDefaults.toggleButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            checkedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onTertiaryContainer
        ),
        modifier = Modifier
            .padding(horizontal = spacing.micro)
            .defaultMinSize(minWidth = sizes.minTouchTarget, minHeight = sizes.minTouchTarget)
            .then(modifier)
    ) {
        if (iconContent != null) {
            iconContent()
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription
            )
        }
        if (!label.isNullOrEmpty()) {
            if (animateLabel) {
                AnimatedVisibility(
                    visible = showLabel,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally()
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = spacing.tight)
                    )
                }
            } else if (showLabel) {
                Row(
                    modifier = Modifier.padding(start = spacing.tight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    if (statusDotColor != null) {
                        Box(
                            modifier = Modifier
                                .size(sizes.statusDot)
                                .clip(shapes.pill)
                                .background(statusDotColor)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun NavBarUtilityLabel(
    text: String,
    color: Color,
    statusDotColor: Color?
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    if (statusDotColor == null) {
        NavBarItemLabel(text = text, color = color)
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.statusDot)
                    .clip(shapes.pill)
                    .background(statusDotColor)
            )
            NavBarItemLabel(text = text, color = color)
        }
    }
}

@Composable
private fun NavBarItemLabel(
    text: String,
    color: Color = Color.Unspecified
) {
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun VittifyWindowWidthClass.usesNavigationRail(): Boolean = isMediumOrLarger
