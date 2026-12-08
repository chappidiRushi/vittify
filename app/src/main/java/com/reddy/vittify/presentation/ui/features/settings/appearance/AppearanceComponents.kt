package com.reddy.vittify.presentation.ui.features.settings.appearance

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.preferences.AccentColor
import com.reddy.vittify.data.preferences.AppFont
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.*
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Immutable
data class FontOptionItem(
    val font: AppFont,
    @StringRes val nameRes: Int,
    @StringRes val subRes: Int,
    val fontFamily: FontFamily
)

@Composable
fun AppearancePlatter(
    title: String? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(VittifyTheme.spacing.standard),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(VittifyTheme.spacing.compact),
    content: @Composable ColumnScope.() -> Unit
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes

    VittifyPlatter(
        modifier = modifier.fillMaxWidth(),
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        contentPadding = contentPadding
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = verticalArrangement
        ) {
            if (title != null || subtitle != null) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (contentPadding == PaddingValues(spacing.none)) spacing.standard else spacing.none,
                        vertical = if (contentPadding == PaddingValues(spacing.none)) spacing.compact else spacing.none
                    )
                ) {
                    if (title != null) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = spacing.hairline)
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun AppearanceSegmentedTabBar(
    selectedTab: Int,
    tabs: List<String>,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return

    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    val haptic = rememberAppHapticFeedback()

    val tabIcons = remember {
        listOf(
            Icons.Rounded.Palette,
            Icons.Rounded.Dock,
            Icons.Rounded.Tune
        )
    }

    val containerBorder = VittifyTheme.platterBorder() ?: BorderStroke(
        width = sizes.borderThin,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha.divider)
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sizes.fabSize)
            .clip(shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(containerBorder, shapes.large)
            .padding(spacing.micro)
    ) {
        val slotWidth = maxWidth / tabs.size
        val indicatorOffset by animateDpAsState(
            targetValue = slotWidth * selectedTab.coerceIn(0, tabs.lastIndex),
            animationSpec = motion.snappyDpSpec,
            label = "appearance_tab_offset"
        )
        val indicatorColor by animateColorAsState(
            targetValue = MaterialTheme.colorScheme.primaryContainer,
            animationSpec = motion.snappyColorSpec,
            label = "appearance_tab_color"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(shapes.button)
                    .background(indicatorColor)
                    .border(
                        BorderStroke(
                            sizes.borderThin,
                            MaterialTheme.colorScheme.primary.copy(alpha = alpha.borderOpacity)
                        ),
                        shapes.button
                    )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, label ->
                    val isSelected = idx == selectedTab
                    val contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val formattedLabel = remember(label) {
                        when {
                            label.contains(" & ") -> label.replace(" & ", " &\n")
                            else -> label
                        }
                    }
                    val icon = tabIcons.getOrNull(idx)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .defaultMinSize(minHeight = sizes.fabSize)
                            .clip(shapes.button)
                            .semantics {
                                role = Role.Tab
                                selected = isSelected
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (!isSelected) {
                                    haptic.selection()
                                    onTabSelected(idx)
                                }
                            }
                            .padding(horizontal = spacing.tight, vertical = spacing.tight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.micro, Alignment.CenterVertically)
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(sizes.iconSm)
                            )
                        }
                        Text(
                            text = formattedLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeModeSegmentedControl(
    selectedMode: Boolean?,
    onModeSelected: (Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    val systemLabel = stringResource(R.string.theme_system)
    val lightLabel = stringResource(R.string.theme_light)
    val darkLabel = stringResource(R.string.theme_dark)

    val options = remember(systemLabel, lightLabel, darkLabel) {
        persistentListOf(
            VittifySwitcherOption<Boolean?>(null, systemLabel, Icons.Rounded.AutoAwesome),
            VittifySwitcherOption<Boolean?>(false, lightLabel, Icons.Rounded.LightMode),
            VittifySwitcherOption<Boolean?>(true, darkLabel, Icons.Rounded.DarkMode)
        )
    }

    VittifySegmentedSwitcher(
        options = options,
        selected = selectedMode,
        onSelect = onModeSelected,
        style = VittifySwitcherStyle.Standard,
        modifier = modifier
    )
}

@Composable
fun TwoWaySegmentedPill(
    firstOption: String,
    secondOption: String,
    isFirstSelected: Boolean,
    onFirstSelected: () -> Unit,
    onSecondSelected: () -> Unit,
    modifier: Modifier = Modifier,
    firstIcon: ImageVector? = null,
    secondIcon: ImageVector? = null
) {
    val options = remember(firstOption, secondOption, firstIcon, secondIcon) {
        persistentListOf(
            VittifySwitcherOption(true, firstOption, firstIcon),
            VittifySwitcherOption(false, secondOption, secondIcon)
        )
    }

    VittifySegmentedSwitcher(
        options = options,
        selected = isFirstSelected,
        onSelect = { firstSelected -> if (firstSelected) onFirstSelected() else onSecondSelected() },
        style = VittifySwitcherStyle.Standard,
        modifier = modifier
    )
}

@Composable
fun CuratedPaletteCard(
    accent: AccentColor,
    isDark: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val name = getAccentThemeName(accent)
    val primaryColor = getAccentColorForDisplay(accent, isDark)
    val secondaryColor = getSecondaryColorForDisplay(accent, isDark)
    val tertiaryColor = getTertiaryColorForDisplay(accent, isDark)

    Surface(
        modifier = modifier
            .vittifyPressScale(
                interactionSource = interactionSource,
                pressedScale = motion.cardPressScale,
                reducedMotion = motion.reducedMotion
            )
            .clip(shapes.large)
            .semantics {
                role = Role.Button
                selected = isSelected
            }
            .clickable(interactionSource = interactionSource, indication = null) {
                haptic.click()
                onClick()
            },
        shape = shapes.large,
        color = if (isSelected) {
            primaryColor.copy(alpha = VittifyTheme.alpha.badgeContainer)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (isSelected) sizes.borderSelected else sizes.borderThin,
            color = if (isSelected) primaryColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = VittifyTheme.alpha.divider)
        )
    ) {
        Column(
            modifier = Modifier.padding(spacing.compact),
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.micro)) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconMd)
                            .clip(shapes.pill)
                            .background(primaryColor)
                    )
                    Box(
                        modifier = Modifier
                            .size(sizes.iconMd)
                            .clip(shapes.pill)
                            .background(secondaryColor)
                    )
                    Box(
                        modifier = Modifier
                            .size(sizes.iconMd)
                            .clip(shapes.pill)
                            .background(tertiaryColor)
                    )
                }

                AnimatedVisibility(
                    visible = isSelected,
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconMd)
                            .clip(shapes.pill)
                            .background(primaryColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (primaryColor.luminance() > 0.5f) {
                                MaterialTheme.colorScheme.scrim
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            },
                            modifier = Modifier.size(sizes.iconXxs)
                        )
                    }
                }
            }

            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AppLogoSquircleItem(
    name: String,
    drawableResId: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .width(sizes.avatarInnerLg)
            .vittifyPressScale(
                interactionSource = interactionSource,
                pressedScale = motion.iconPressScale,
                reducedMotion = motion.reducedMotion
            )
            .semantics {
                role = Role.Button
                selected = isSelected
            }
            .clickable(interactionSource = interactionSource, indication = null) {
                haptic.click()
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        Box(
            modifier = Modifier
                .size(sizes.avatarLg - spacing.compact)
                .clip(shapes.hero)
                .border(
                    width = if (isSelected) sizes.borderSelected else sizes.borderThin,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = VittifyTheme.alpha.divider)
                    },
                    shape = shapes.hero
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(drawableResId),
                contentDescription = name,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shapes.hero)
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(spacing.micro)
                        .size(sizes.iconMd)
                        .clip(shapes.pill)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(sizes.iconXxs)
                    )
                }
            }
        }

        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun getAccentColorForDisplay(accent: AccentColor, isDark: Boolean): Color {
    return if (isDark) {
        when (accent) {
            AccentColor.ROSEWATER -> Macchiato_Rosewater_dim
            AccentColor.FLAMINGO -> Macchiato_Flamingo_dim
            AccentColor.PINK -> Macchiato_Pink_dim
            AccentColor.MAUVE -> Macchiato_Mauve_dim
            AccentColor.RED -> Macchiato_Red_dim
            AccentColor.PEACH -> Macchiato_Peach_dim
            AccentColor.YELLOW -> Macchiato_Yellow_dim
            AccentColor.GREEN -> Macchiato_Green_dim
            AccentColor.TEAL -> Macchiato_Teal_dim
            AccentColor.SAPPHIRE -> Macchiato_Sapphire_dim
            AccentColor.BLUE -> Macchiato_Blue_dim
            AccentColor.LAVENDER -> Macchiato_Lavender_dim
            AccentColor.PINE_ROSE -> RosePine_Rose
            AccentColor.PINE_IRIS -> RosePine_Iris
            AccentColor.PINE_PINE -> RosePine_Pine
            AccentColor.PINE_GOLD -> RosePine_Gold
            AccentColor.PINE_LOVE -> RosePine_Love
            AccentColor.PINE_FOAM -> RosePine_Foam
            AccentColor.PINE_MUTED -> RosePine_Muted
            AccentColor.PINE_SUBTLE -> RosePine_Subtle
            AccentColor.PINE_TEXT -> RosePine_Text
            AccentColor.PINE_HIGHLIGHT -> RosePine_Highlight
            AccentColor.PINE_SURFACE -> RosePine_Surface
            AccentColor.PINE_OVERLAY -> RosePine_Overlay
        }
    } else {
        when (accent) {
            AccentColor.ROSEWATER -> Latte_Rosewater
            AccentColor.FLAMINGO -> Latte_Flamingo
            AccentColor.PINK -> Latte_Pink
            AccentColor.MAUVE -> Latte_Mauve
            AccentColor.RED -> Latte_Red
            AccentColor.PEACH -> Latte_Peach
            AccentColor.YELLOW -> Latte_Yellow
            AccentColor.GREEN -> Latte_Green
            AccentColor.TEAL -> Latte_Teal
            AccentColor.SAPPHIRE -> Latte_Sapphire
            AccentColor.BLUE -> Latte_Blue
            AccentColor.LAVENDER -> Latte_Lavender
            AccentColor.PINE_ROSE -> Dawn_Rose
            AccentColor.PINE_IRIS -> Dawn_Iris
            AccentColor.PINE_PINE -> Dawn_Pine
            AccentColor.PINE_GOLD -> Dawn_Gold
            AccentColor.PINE_LOVE -> Dawn_Love
            AccentColor.PINE_FOAM -> Dawn_Foam
            AccentColor.PINE_MUTED -> Dawn_Muted
            AccentColor.PINE_SUBTLE -> Dawn_Subtle
            AccentColor.PINE_TEXT -> Dawn_Text
            AccentColor.PINE_HIGHLIGHT -> Dawn_Highlight
            AccentColor.PINE_SURFACE -> Dawn_Surface
            AccentColor.PINE_OVERLAY -> Dawn_Overlay
        }
    }
}

fun getSecondaryColorForDisplay(accent: AccentColor, isDark: Boolean): Color {
    return if (isDark) {
        when (accent) {
            AccentColor.ROSEWATER -> Macchiato_Rosewater_dim_secondary
            AccentColor.FLAMINGO -> Macchiato_Flamingo_dim_secondary
            AccentColor.PINK -> Macchiato_Pink_dim_secondary
            AccentColor.MAUVE -> Macchiato_Mauve_dim_secondary
            AccentColor.RED -> Macchiato_Red_dim_secondary
            AccentColor.PEACH -> Macchiato_Peach_dim_secondary
            AccentColor.YELLOW -> Macchiato_Yellow_dim_secondary
            AccentColor.GREEN -> Macchiato_Green_dim_secondary
            AccentColor.TEAL -> Macchiato_Teal_dim_secondary
            AccentColor.SAPPHIRE -> Macchiato_Sapphire_dim_secondary
            AccentColor.BLUE -> Macchiato_Blue_dim_secondary
            AccentColor.LAVENDER -> Macchiato_Lavender_dim_secondary
            AccentColor.PINE_ROSE -> RosePine_Rose_secondary
            AccentColor.PINE_IRIS -> RosePine_Iris_secondary
            AccentColor.PINE_PINE -> RosePine_Pine_secondary
            AccentColor.PINE_GOLD -> RosePine_Gold_secondary
            AccentColor.PINE_LOVE -> RosePine_Love_secondary
            AccentColor.PINE_FOAM -> RosePine_Foam_secondary
            AccentColor.PINE_MUTED -> RosePine_Muted_secondary
            AccentColor.PINE_SUBTLE -> RosePine_Subtle_secondary
            AccentColor.PINE_TEXT -> RosePine_Text_secondary
            AccentColor.PINE_HIGHLIGHT -> RosePine_Highlight_secondary
            AccentColor.PINE_SURFACE -> RosePine_Surface_secondary
            AccentColor.PINE_OVERLAY -> RosePine_Overlay_secondary
        }
    } else {
        when (accent) {
            AccentColor.ROSEWATER -> Latte_Rosewater_secondary
            AccentColor.FLAMINGO -> Latte_Flamingo_secondary
            AccentColor.PINK -> Latte_Pink_secondary
            AccentColor.MAUVE -> Latte_Mauve_secondary
            AccentColor.RED -> Latte_Red_secondary
            AccentColor.PEACH -> Latte_Peach_secondary
            AccentColor.YELLOW -> Latte_Yellow_secondary
            AccentColor.GREEN -> Latte_Green_secondary
            AccentColor.TEAL -> Latte_Teal_secondary
            AccentColor.SAPPHIRE -> Latte_Sapphire_secondary
            AccentColor.BLUE -> Latte_Blue_secondary
            AccentColor.LAVENDER -> Latte_Lavender_secondary
            AccentColor.PINE_ROSE -> Dawn_Rose_secondary
            AccentColor.PINE_IRIS -> Dawn_Iris_secondary
            AccentColor.PINE_PINE -> Dawn_Pine_secondary
            AccentColor.PINE_GOLD -> Dawn_Gold_secondary
            AccentColor.PINE_LOVE -> Dawn_Love_secondary
            AccentColor.PINE_FOAM -> Dawn_Foam_secondary
            AccentColor.PINE_MUTED -> Dawn_Muted_secondary
            AccentColor.PINE_SUBTLE -> Dawn_Subtle_secondary
            AccentColor.PINE_TEXT -> Dawn_Text_secondary
            AccentColor.PINE_HIGHLIGHT -> Dawn_Highlight_secondary
            AccentColor.PINE_SURFACE -> Dawn_Surface_secondary
            AccentColor.PINE_OVERLAY -> Dawn_Overlay_secondary
        }
    }
}

fun getTertiaryColorForDisplay(accent: AccentColor, isDark: Boolean): Color {
    return if (isDark) {
        when (accent) {
            AccentColor.ROSEWATER -> Macchiato_Rosewater_dim_tertiary
            AccentColor.FLAMINGO -> Macchiato_Flamingo_dim_tertiary
            AccentColor.PINK -> Macchiato_Pink_dim_tertiary
            AccentColor.MAUVE -> Macchiato_Mauve_dim_tertiary
            AccentColor.RED -> Macchiato_Red_dim_tertiary
            AccentColor.PEACH -> Macchiato_Peach_dim_tertiary
            AccentColor.YELLOW -> Macchiato_Yellow_dim_tertiary
            AccentColor.GREEN -> Macchiato_Green_dim_tertiary
            AccentColor.TEAL -> Macchiato_Teal_dim_tertiary
            AccentColor.SAPPHIRE -> Macchiato_Sapphire_dim_tertiary
            AccentColor.BLUE -> Macchiato_Blue_dim_tertiary
            AccentColor.LAVENDER -> Macchiato_Lavender_dim_tertiary
            AccentColor.PINE_ROSE -> RosePine_Rose_tertiary
            AccentColor.PINE_IRIS -> RosePine_Iris_tertiary
            AccentColor.PINE_PINE -> RosePine_Pine_tertiary
            AccentColor.PINE_GOLD -> RosePine_Gold_tertiary
            AccentColor.PINE_LOVE -> RosePine_Love_tertiary
            AccentColor.PINE_FOAM -> RosePine_Foam_tertiary
            AccentColor.PINE_MUTED -> RosePine_Muted_tertiary
            AccentColor.PINE_SUBTLE -> RosePine_Subtle_tertiary
            AccentColor.PINE_TEXT -> RosePine_Text_tertiary
            AccentColor.PINE_HIGHLIGHT -> RosePine_Highlight_tertiary
            AccentColor.PINE_SURFACE -> RosePine_Surface_tertiary
            AccentColor.PINE_OVERLAY -> RosePine_Overlay_tertiary
        }
    } else {
        when (accent) {
            AccentColor.ROSEWATER -> Latte_Rosewater_tertiary
            AccentColor.FLAMINGO -> Latte_Flamingo_tertiary
            AccentColor.PINK -> Latte_Pink_tertiary
            AccentColor.MAUVE -> Latte_Mauve_tertiary
            AccentColor.RED -> Latte_Red_tertiary
            AccentColor.PEACH -> Latte_Peach_tertiary
            AccentColor.YELLOW -> Latte_Yellow_tertiary
            AccentColor.GREEN -> Latte_Green_tertiary
            AccentColor.TEAL -> Latte_Teal_tertiary
            AccentColor.SAPPHIRE -> Latte_Sapphire_tertiary
            AccentColor.BLUE -> Latte_Blue_tertiary
            AccentColor.LAVENDER -> Latte_Lavender_tertiary
            AccentColor.PINE_ROSE -> Dawn_Rose_tertiary
            AccentColor.PINE_IRIS -> Dawn_Iris_tertiary
            AccentColor.PINE_PINE -> Dawn_Pine_tertiary
            AccentColor.PINE_GOLD -> Dawn_Gold_tertiary
            AccentColor.PINE_LOVE -> Dawn_Love_tertiary
            AccentColor.PINE_FOAM -> Dawn_Foam_tertiary
            AccentColor.PINE_MUTED -> Dawn_Muted_tertiary
            AccentColor.PINE_SUBTLE -> Dawn_Subtle_tertiary
            AccentColor.PINE_TEXT -> Dawn_Text_tertiary
            AccentColor.PINE_HIGHLIGHT -> Dawn_Highlight_tertiary
            AccentColor.PINE_SURFACE -> Dawn_Surface_tertiary
            AccentColor.PINE_OVERLAY -> Dawn_Overlay_tertiary
        }
    }
}

fun getAccentThemeName(accent: AccentColor): String = when (accent) {
    AccentColor.ROSEWATER -> "Rosewater"
    AccentColor.FLAMINGO -> "Flamingo"
    AccentColor.PINK -> "Pink"
    AccentColor.MAUVE -> "Mauve"
    AccentColor.RED -> "Red"
    AccentColor.PEACH -> "Peach"
    AccentColor.YELLOW -> "Yellow"
    AccentColor.GREEN -> "Green"
    AccentColor.TEAL -> "Teal"
    AccentColor.SAPPHIRE -> "Sapphire"
    AccentColor.BLUE -> "Blue"
    AccentColor.LAVENDER -> "Lavender"
    AccentColor.PINE_ROSE -> "Rosé"
    AccentColor.PINE_IRIS -> "Iris"
    AccentColor.PINE_PINE -> "Pine"
    AccentColor.PINE_GOLD -> "Gold"
    AccentColor.PINE_LOVE -> "Love"
    AccentColor.PINE_FOAM -> "Foam"
    AccentColor.PINE_MUTED -> "Muted"
    AccentColor.PINE_SUBTLE -> "Subtle"
    AccentColor.PINE_TEXT -> "Text"
    AccentColor.PINE_HIGHLIGHT -> "Highlight"
    AccentColor.PINE_SURFACE -> "Surface"
    AccentColor.PINE_OVERLAY -> "Overlay"
}
