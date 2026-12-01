package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TonalToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.data.preferences.NavigationBarStyle
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyWindowWidthClass
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class VittifyNavItem<T>(
    val route: T,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon
)

/**
 * Adaptive navigation chrome supporting Compact bottom bars (Normal & Floating Toolbar)
 * and Medium/Expanded NavigationRail per GEMINI.md Rules 34 and 46.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> VittifyBottomBar(
    items: ImmutableList<VittifyNavItem<T>>,
    selectedRoute: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    style: NavigationBarStyle = NavigationBarStyle.NORMAL,
    visible: Boolean = true,
    hideLabels: Boolean = false,
    hidePillIndicator: Boolean = false,
    onQuickAddClick: (() -> Unit)? = null,
    quickAddContentDescription: String = "Add",
    trailingFabContent: (@Composable () -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = visible && style == NavigationBarStyle.NORMAL,
            enter = if (motion.reducedMotion) fadeIn() else fadeIn() + slideInVertically(initialOffsetY = { it }),
            exit = if (motion.reducedMotion) fadeOut() else fadeOut() + slideOutVertically(targetOffsetY = { it })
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
                    items.forEach { item ->
                        val isSelected = item.route == selectedRoute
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
                                    Text(
                                        text = item.label,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
            enter = if (motion.reducedMotion) fadeIn() else fadeIn() + slideInVertically(initialOffsetY = { it }),
            exit = if (motion.reducedMotion) fadeOut() else fadeOut() + slideOutVertically(targetOffsetY = { it }),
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
                    val border = VittifyTheme.platterBorder()
                    HorizontalFloatingToolbar(
                        expanded = true,
                        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                            toolbarContainerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow)
                        ),
                        modifier = Modifier
                            .clip(FloatingToolbarDefaults.ContainerShape)
                            .then(if (border != null) Modifier.border(border, shapes.pill) else Modifier)
                    ) {
                        items.forEachIndexed { index, item ->
                            if (index == 2 && onQuickAddClick != null) {
                                TonalToggleButton(
                                    checked = false,
                                    onCheckedChange = {
                                        haptic.click()
                                        onQuickAddClick()
                                    },
                                    shapes = ToggleButtonDefaults.shapes(
                                        shape = FloatingToolbarDefaults.ContainerShape,
                                        checkedShape = shapes.pill
                                    ),
                                    colors = ToggleButtonDefaults.toggleButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.padding(horizontal = spacing.micro)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = quickAddContentDescription
                                    )
                                }
                            }

                            val isSelected = item.route == selectedRoute
                            TonalToggleButton(
                                checked = isSelected,
                                onCheckedChange = {
                                    haptic.selection()
                                    onSelect(item.route)
                                },
                                shapes = ToggleButtonDefaults.shapes(
                                    shape = FloatingToolbarDefaults.ContainerShape,
                                    checkedShape = shapes.pill
                                ),
                                colors = ToggleButtonDefaults.toggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    checkedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    checkedContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                ),
                                modifier = Modifier.padding(horizontal = spacing.micro)
                            ) {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.icon,
                                    contentDescription = item.label
                                )
                                AnimatedVisibility(
                                    visible = isSelected && !hideLabels,
                                    enter = fadeIn() + expandHorizontally(),
                                    exit = fadeOut() + shrinkHorizontally()
                                ) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(start = spacing.tight)
                                    )
                                }
                            }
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
    selectedRoute: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    headerContent: (@Composable () -> Unit)? = null
) {
    val haptic = rememberAppHapticFeedback()
    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        header = { headerContent?.invoke() }
    ) {
        items.forEach { item ->
            val isSelected = item.route == selectedRoute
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
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
    }
}

@Composable
fun VittifyWindowWidthClass.usesNavigationRail(): Boolean = isMediumOrLarger
