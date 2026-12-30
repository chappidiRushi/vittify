package com.reddy.vittify.presentation.ui.features.settings.appearance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.preferences.AccentColor
import com.reddy.vittify.data.preferences.AppFont
import com.reddy.vittify.data.preferences.AppIcon
import com.reddy.vittify.data.preferences.NavigationBarStyle
import com.reddy.vittify.data.preferences.ThemeStyle
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyRadio
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitch
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.features.globalsearch.GlobalSearchViewModel
import com.reddy.vittify.presentation.ui.features.settings.customization.GlobalSearchSettingsBottomSheet
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifyColorPicker
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.theme.SNProFontFamily
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import com.reddy.vittify.utils.IconSwitchingUtils
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    themeViewModel: ThemeViewModel = hiltViewModel()
) {
    val themeUiState by themeViewModel.themeUiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabTitles = remember { listOf("Themes & Colors", "Navigation & Icons", "Effects & Geometry") }

    val bringIntoViewRequesters = remember {
        listOf(
            "dynamic-theme", "theme-mode", "amoled-black", "curated-palette", "custom-seed",
            "navigation-style", "hide-nav-labels", "hide-pill-indicator", "profile-switcher-footer", "app-logo", "global-search",
            "playful-animation", "background-effects", "app-font", "surface-geometry"
        ).associateWith { BringIntoViewRequester() }
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            val id = com.reddy.vittify.presentation.navigation.SettingsDeepLink.normalizeOptionSlug("appearance", rawId)
            selectedTabIndex = when (id) {
                "navigation-style", "hide-nav-labels", "hide-pill-indicator", "profile-switcher-footer", "app-logo", "global-search" -> 1
                "playful-animation", "background-effects", "app-font", "surface-geometry" -> 2
                else -> 0
            }
            delay(350)
            bringIntoViewRequesters[id]?.bringIntoView()
            highlightedOptionId = id
            delay(2500)
            highlightedOptionId = null
        }
    }

    var showGlobalSearchSheet by remember { mutableStateOf(false) }
    val globalSearchViewModel: GlobalSearchViewModel = hiltViewModel()

    var showCuratedPalettesSheet by remember { mutableStateOf(false) }
    val curatedPalettesSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showBackgroundEffectsSheet by remember { mutableStateOf(false) }
    val backgroundEffectsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showSurfaceGeometrySheet by remember { mutableStateOf(false) }
    val surfaceGeometrySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showColorPicker by remember { mutableStateOf(false) }
    val isDark = themeUiState.isDarkTheme ?: isSystemInDarkTheme()

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { themeViewModel.importFontFromUri(context, it) }
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "Appearance & Navigation",
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.tight,
                bottom = spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            item(key = "appearance_tabs") {
                AppearanceSegmentedTabBar(
                    selectedTab = selectedTabIndex,
                    tabs = tabTitles,
                    onTabSelected = { selectedTabIndex = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "appearance_tab_content") {
                AnimatedContent(
                    targetState = selectedTabIndex,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "AppearanceTabs"
                ) { tabIndex ->
                    when (tabIndex) {
                        0 -> ThemesAndColorsTab(
                            themeUiState = themeUiState,
                            isDark = isDark,
                            themeViewModel = themeViewModel,
                            onOpenColorPicker = { showColorPicker = true },
                            onOpenCuratedPalettesSheet = { showCuratedPalettesSheet = true },
                            bringIntoViewRequesters = bringIntoViewRequesters,
                            highlightedOptionId = highlightedOptionId
                        )
                        1 -> NavigationAndIconsTab(
                            themeUiState = themeUiState,
                            themeViewModel = themeViewModel,
                            onOpenGlobalSearchSettings = { showGlobalSearchSheet = true },
                            bringIntoViewRequesters = bringIntoViewRequesters,
                            highlightedOptionId = highlightedOptionId
                        )
                        2 -> EffectsAndGeometryTab(
                            themeUiState = themeUiState,
                            themeViewModel = themeViewModel,
                            onOpenBackgroundEffectsSheet = { showBackgroundEffectsSheet = true },
                            onOpenSurfaceGeometrySheet = { showSurfaceGeometrySheet = true },
                            onPickFontFromDevice = {
                                fontPickerLauncher.launch(arrayOf("font/ttf", "font/otf", "application/octet-stream"))
                            },
                            bringIntoViewRequesters = bringIntoViewRequesters,
                            highlightedOptionId = highlightedOptionId
                        )
                    }
                }
            }
        }
    }

    if (showCuratedPalettesSheet) {
        CuratedPalettesSheet(
            sheetState = curatedPalettesSheetState,
            selectedAccent = themeUiState.accentColor,
            isDark = isDark,
            onAccentSelected = { accent ->
                themeViewModel.updateThemeStyle(ThemeStyle.DEFAULT)
                themeViewModel.updateAccentColor(accent)
            },
            onDismiss = { showCuratedPalettesSheet = false }
        )
    }

    if (showBackgroundEffectsSheet) {
        BackgroundEffectsSheet(
            sheetState = backgroundEffectsSheetState,
            currentStyle = themeUiState.backgroundStyle,
            opacity = themeUiState.backgroundOpacity,
            onStyleSelected = themeViewModel::updateBackgroundStyle,
            onOpacityChanged = themeViewModel::updateBackgroundOpacity,
            onDismiss = { showBackgroundEffectsSheet = false }
        )
    }

    if (showSurfaceGeometrySheet) {
        SurfaceGeometrySheet(
            sheetState = surfaceGeometrySheetState,
            surfaceOpacity = themeUiState.surfaceOpacity,
            borderThickness = themeUiState.borderThickness,
            borderOpacity = themeUiState.borderOpacity,
            cornerRadiusScale = themeUiState.cornerRadiusScale,
            paddingScale = themeUiState.paddingScale,
            shadowScale = themeUiState.shadowScale,
            onSurfaceOpacityChange = themeViewModel::updateSurfaceOpacity,
            onBorderThicknessChange = themeViewModel::updateBorderThickness,
            onBorderOpacityChange = themeViewModel::updateBorderOpacity,
            onCornerRadiusScaleChange = themeViewModel::updateCornerRadiusScale,
            onPaddingScaleChange = themeViewModel::updatePaddingScale,
            onShadowScaleChange = themeViewModel::updateShadowScale,
            onResetDefaults = themeViewModel::resetSurfaceTokens,
            onDismiss = { showSurfaceGeometrySheet = false }
        )
    }

    if (showColorPicker) {
        val defaultSeed = MaterialTheme.colorScheme.primary.toArgb()
        var pendingSeed by remember(themeUiState.dynamicSeedColor) {
            mutableIntStateOf(
                if (themeUiState.dynamicSeedColor != -1) themeUiState.dynamicSeedColor else defaultSeed
            )
        }
        VittifyDialog(
            title = stringResource(R.string.pick_seed_color),
            tone = VittifyDialogTone.Info,
            icon = Icons.Rounded.ColorLens,
            confirmLabel = stringResource(R.string.save),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                themeViewModel.updateDynamicSeedColor(pendingSeed)
                themeViewModel.updateThemeStyle(ThemeStyle.DYNAMIC)
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false }
        ) {
            VittifyColorPicker(
                initialColor = pendingSeed,
                onColorChanged = { pendingSeed = it },
                title = null,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showGlobalSearchSheet) {
        GlobalSearchSettingsBottomSheet(
            viewModel = globalSearchViewModel,
            onDismiss = { showGlobalSearchSheet = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemesAndColorsTab(
    themeUiState: ThemeUiState,
    isDark: Boolean,
    themeViewModel: ThemeViewModel,
    onOpenColorPicker: () -> Unit,
    onOpenCuratedPalettesSheet: () -> Unit,
    bringIntoViewRequesters: Map<String, BringIntoViewRequester>,
    highlightedOptionId: String?
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()

    val curatedSeedOptions = remember(isDark) {
        listOf(
            AccentColor.BLUE,
            AccentColor.TEAL,
            AccentColor.GREEN,
            AccentColor.PEACH,
            AccentColor.RED,
            AccentColor.PINE_ROSE,
            AccentColor.LAVENDER,
            AccentColor.SAPPHIRE
        ).map { getAccentColorForDisplay(it, isDark) }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        AppearancePlatter(
            title = "Theme Mode",
            subtitle = "Choose light, dark, or follow system setting",
            modifier = Modifier.settingOptionHighlight(
                id = "theme-mode",
                requester = bringIntoViewRequesters["theme-mode"],
                highlightedId = highlightedOptionId,
                shape = shapes.hero
            )
        ) {
            ThemeModeSegmentedControl(
                selectedMode = themeUiState.isDarkTheme,
                onModeSelected = themeViewModel::updateDarkTheme
            )

            if (themeUiState.isDarkTheme != false) {
                VittifyHorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.input)
                        .settingOptionHighlight(
                            id = "amoled-black",
                            requester = bringIntoViewRequesters["amoled-black"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.input
                        )
                        .clickable { themeViewModel.updateAmoledMode(!themeUiState.isAmoledMode) }
                        .padding(vertical = spacing.micro),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.DarkMode),
                        tone = VittifyBadgeTone.NEUTRAL,
                        badgeShape = VittifyBadgeShape.Circle,
                        badgeSize = VittifyTheme.sizes.settingsBadge
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.hairline)
                    ) {
                        Text(
                            text = stringResource(R.string.amoled_black),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = stringResource(R.string.amoled_black_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    VittifySwitch(
                        checked = themeUiState.isAmoledMode,
                        onCheckedChange = themeViewModel::updateAmoledMode
                    )
                }
            }
        }

        val isDynamic = themeUiState.themeStyle == ThemeStyle.DYNAMIC
        AppearancePlatter(
            title = "Color Source",
            subtitle = if (isDynamic) "Material You wallpaper & custom seed"
            else "Curated theme: ${getAccentThemeName(themeUiState.accentColor)}",
            modifier = Modifier.settingOptionHighlight(
                id = if (isDynamic) "dynamic-theme" else "curated-palette",
                requester = bringIntoViewRequesters[if (isDynamic) "dynamic-theme" else "curated-palette"],
                highlightedId = highlightedOptionId,
                shape = shapes.hero
            )
        ) {
            TwoWaySegmentedPill(
                firstOption = stringResource(R.string.style_dynamic),
                secondOption = "Curated",
                isFirstSelected = isDynamic,
                onFirstSelected = { themeViewModel.updateThemeStyle(ThemeStyle.DYNAMIC) },
                onSecondSelected = { themeViewModel.updateThemeStyle(ThemeStyle.DEFAULT) },
                firstIcon = Icons.Rounded.Palette,
                secondIcon = Icons.Rounded.ColorLens
            )

            if (isDynamic) {
                var showCustomSeedPalette by rememberSaveable(themeUiState.dynamicSeedColor) {
                    mutableStateOf(themeUiState.dynamicSeedColor != -1)
                }

                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        val isWallpaperSelected = !showCustomSeedPalette && themeUiState.dynamicSeedColor == -1
                        VittifyButton(
                            text = stringResource(R.string.dynamic_wallpaper),
                            variant = if (isWallpaperSelected) VittifyButtonVariant.Tonal else VittifyButtonVariant.Outlined,
                            size = VittifyButtonSize.Medium,
                            leadingIcon = Icons.Rounded.Wallpaper,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showCustomSeedPalette = false
                                themeViewModel.updateDynamicSeedColor(-1)
                            }
                        )

                        val isCustomSeed = showCustomSeedPalette || themeUiState.dynamicSeedColor != -1
                        VittifyButton(
                            text = stringResource(R.string.dynamic_custom_seed),
                            variant = if (isCustomSeed) VittifyButtonVariant.Tonal else VittifyButtonVariant.Outlined,
                            size = VittifyButtonSize.Medium,
                            leadingIcon = Icons.Rounded.ColorLens,
                            modifier = Modifier
                                .weight(1f)
                                .settingOptionHighlight(
                                    id = "custom-seed",
                                    requester = bringIntoViewRequesters["custom-seed"],
                                    highlightedId = highlightedOptionId,
                                    shape = shapes.button
                                ),
                            onClick = {
                                showCustomSeedPalette = true
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = showCustomSeedPalette || themeUiState.dynamicSeedColor != -1,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val isCustomNonPreset = themeUiState.dynamicSeedColor != -1 &&
                            curatedSeedOptions.none { it.toArgb() == themeUiState.dynamicSeedColor }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            curatedSeedOptions.forEach { seed ->
                                val isCurrent = themeUiState.dynamicSeedColor == seed.toArgb()
                                val interactionSource = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .size(sizes.switcherCompactHeight)
                                        .vittifyPressScale(
                                            interactionSource = interactionSource,
                                            pressedScale = motion.iconPressScale,
                                            reducedMotion = motion.reducedMotion
                                        )
                                        .clip(shapes.small)
                                        .background(seed)
                                        .then(
                                            if (isCurrent) {
                                                Modifier.border(
                                                    sizes.borderSelected,
                                                    MaterialTheme.colorScheme.onSurface,
                                                    shapes.small
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .semantics {
                                            role = Role.Button
                                            selected = isCurrent
                                        }
                                        .clickable(interactionSource = interactionSource, indication = null) {
                                            haptic.click()
                                            themeViewModel.updateDynamicSeedColor(seed.toArgb())
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = isCurrent,
                                        enter = scaleIn() + fadeIn(),
                                        exit = scaleOut() + fadeOut()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = if (seed.luminance() > 0.5f) {
                                                MaterialTheme.colorScheme.scrim
                                            } else {
                                                MaterialTheme.colorScheme.onPrimary
                                            },
                                            modifier = Modifier.size(sizes.iconXs)
                                        )
                                    }
                                }
                            }

                            run {
                                val interactionSource = remember { MutableInteractionSource() }
                                val tileBg = if (isCustomNonPreset) {
                                    Color(themeUiState.dynamicSeedColor)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                                val iconTint = if (isCustomNonPreset) {
                                    if (tileBg.luminance() > 0.5f) MaterialTheme.colorScheme.scrim
                                    else MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                                Box(
                                    modifier = Modifier
                                        .size(sizes.switcherCompactHeight)
                                        .vittifyPressScale(
                                            interactionSource = interactionSource,
                                            pressedScale = motion.iconPressScale,
                                            reducedMotion = motion.reducedMotion
                                        )
                                        .clip(shapes.small)
                                        .background(tileBg)
                                        .border(
                                            width = if (isCustomNonPreset) sizes.borderSelected else sizes.borderThin,
                                            color = if (isCustomNonPreset) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                            shape = shapes.small
                                        )
                                        .semantics {
                                            role = Role.Button
                                            selected = isCustomNonPreset
                                        }
                                        .clickable(interactionSource = interactionSource, indication = null) {
                                            haptic.click()
                                            onOpenColorPicker()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Colorize,
                                        contentDescription = stringResource(R.string.pick_seed_color),
                                        tint = iconTint,
                                        modifier = Modifier.size(sizes.iconMd)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val previewAccents = remember {
                    listOf(
                        AccentColor.PINE_ROSE,
                        AccentColor.TEAL,
                        AccentColor.LAVENDER,
                        AccentColor.SAPPHIRE,
                        AccentColor.PEACH,
                        AccentColor.GREEN
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        items(previewAccents, key = { it.name }) { accent ->
                            CuratedPaletteCard(
                                accent = accent,
                                isDark = isDark,
                                isSelected = themeUiState.accentColor == accent,
                                onClick = {
                                    themeViewModel.updateThemeStyle(ThemeStyle.DEFAULT)
                                    themeViewModel.updateAccentColor(accent)
                                },
                                modifier = Modifier.width(sizes.skeletonWidthLg)
                            )
                        }
                    }

                    VittifyButton(
                        text = "Browse All ${AccentColor.entries.size} Palettes",
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Medium,
                        leadingIcon = Icons.Rounded.GridView,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenCuratedPalettesSheet
                    )
                }
            }
        }
    }
}

@Composable
private fun NavigationAndIconsTab(
    themeUiState: ThemeUiState,
    themeViewModel: ThemeViewModel,
    onOpenGlobalSearchSettings: () -> Unit,
    bringIntoViewRequesters: Map<String, BringIntoViewRequester>,
    highlightedOptionId: String?
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val isFloating = themeUiState.navigationBarStyle == NavigationBarStyle.FLOATING

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        AppearancePlatter(
            title = stringResource(R.string.navigation_style),
            subtitle = "Switch between floating bar and docked M3 navigation",
            modifier = Modifier.settingOptionHighlight(
                id = "navigation-style",
                requester = bringIntoViewRequesters["navigation-style"],
                highlightedId = highlightedOptionId,
                shape = shapes.hero
            )
        ) {
            TwoWaySegmentedPill(
                firstOption = stringResource(R.string.nav_floating),
                secondOption = stringResource(R.string.nav_normal),
                isFirstSelected = isFloating,
                onFirstSelected = { themeViewModel.updateNavigationBarStyle(NavigationBarStyle.FLOATING) },
                onSecondSelected = { themeViewModel.updateNavigationBarStyle(NavigationBarStyle.NORMAL) },
                firstIcon = Icons.Rounded.ViewCarousel,
                secondIcon = Icons.Rounded.Dock
            )

            VittifyHorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                if (!isFloating) {
                    VittifyPreferenceSwitch(
                        modifier = Modifier.settingOptionHighlight(
                            id = "hide-nav-labels",
                            requester = bringIntoViewRequesters["hide-nav-labels"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.forListPosition(ListItemPosition.Top)
                        ),
                        title = stringResource(R.string.hide_nav_labels),
                        subtitle = stringResource(R.string.hide_nav_labels_desc),
                        checked = themeUiState.hideNavigationLabels,
                        onCheckedChange = themeViewModel::updateHideNavigationLabels,
                        position = ListItemPosition.Top
                    )
                    VittifyPreferenceSwitch(
                        modifier = Modifier.settingOptionHighlight(
                            id = "hide-pill-indicator",
                            requester = bringIntoViewRequesters["hide-pill-indicator"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.forListPosition(ListItemPosition.Middle)
                        ),
                        title = stringResource(R.string.hide_pill_indicator),
                        subtitle = stringResource(R.string.hide_pill_indicator_desc),
                        checked = themeUiState.hidePillIndicator,
                        onCheckedChange = themeViewModel::updateHidePillIndicator,
                        position = ListItemPosition.Middle
                    )
                }

                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "profile-switcher-footer",
                        requester = bringIntoViewRequesters["profile-switcher-footer"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(
                            if (isFloating) ListItemPosition.Single else ListItemPosition.Bottom
                        )
                    ),
                    title = stringResource(R.string.move_profile_switcher_to_footer),
                    subtitle = stringResource(R.string.move_profile_switcher_to_footer_desc),
                    checked = themeUiState.profileSwitcherInFooter,
                    onCheckedChange = themeViewModel::updateProfileSwitcherInFooter,
                    position = if (isFloating) ListItemPosition.Single else ListItemPosition.Bottom
                )
            }
        }

        AppearancePlatter(
            title = "App Logo",
            subtitle = "Customize the home screen launcher icon",
            modifier = Modifier.settingOptionHighlight(
                id = "app-logo",
                requester = bringIntoViewRequesters["app-logo"],
                highlightedId = highlightedOptionId,
                shape = shapes.hero
            )
        ) {
            val appIcons = listOf(
                Pair(stringResource(R.string.logo_original), AppIcon.ORIGINAL to R.drawable.vittify_original),
                Pair(stringResource(R.string.logo_anarchy), AppIcon.ANARCHY to R.drawable.vittify_anarchy),
                Pair(stringResource(R.string.logo_comic), AppIcon.COMIC to R.drawable.vittify_comic),
                Pair(stringResource(R.string.logo_zenith), AppIcon.ZENITH to R.drawable.vittify_zenith),
                Pair(stringResource(R.string.logo_monochrome), AppIcon.MONOCHROME to R.drawable.vittify_pastel)
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                items(appIcons, key = { (_, pair) -> pair.first.name }) { (name, iconData) ->
                    val (icon, drawableRes) = iconData
                    AppLogoSquircleItem(
                        name = name,
                        drawableResId = drawableRes,
                        isSelected = themeUiState.currentAppIcon == icon,
                        onClick = {
                            IconSwitchingUtils.switchAppIcon(context, icon)
                            themeViewModel.updateAppIcon(icon)
                        }
                    )
                }
            }
        }

        VittifyListItem(
            modifier = Modifier.settingOptionHighlight(
                id = "global-search",
                requester = bringIntoViewRequesters["global-search"],
                highlightedId = highlightedOptionId,
                shape = shapes.forListPosition(ListItemPosition.Single)
            ),
            position = ListItemPosition.Single,
            onClick = onOpenGlobalSearchSettings,
            leading = {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Search),
                    tone = VittifyBadgeTone.ORANGE,
                    badgeShape = VittifyBadgeShape.Scallop,
                    badgeSize = VittifyTheme.sizes.settingsBadge
                )
            },
            headline = {
                Text(
                    text = stringResource(R.string.global_search_settings),
                    fontWeight = FontWeight.Medium
                )
            },
            supporting = {
                Text(text = stringResource(R.string.global_search_settings_subtitle))
            },
            trailing = {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    }
}

@Composable
private fun EffectsAndGeometryTab(
    themeUiState: ThemeUiState,
    themeViewModel: ThemeViewModel,
    onOpenBackgroundEffectsSheet: () -> Unit,
    onOpenSurfaceGeometrySheet: () -> Unit,
    onPickFontFromDevice: () -> Unit,
    bringIntoViewRequesters: Map<String, BringIntoViewRequester>,
    highlightedOptionId: String?
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes

    val availableFonts = remember(themeUiState.customFontPath) {
        buildList {
            add(FontOptionItem(AppFont.SYSTEM, R.string.style_default, R.string.font_default_sub, FontFamily.Default))
            add(FontOptionItem(AppFont.SN_PRO, R.string.font_snpro, R.string.font_snpro_sub, SNProFontFamily))
            add(FontOptionItem(AppFont.SANS_SERIF, R.string.font_sans_serif, R.string.font_default_sub, FontFamily.SansSerif))
            add(FontOptionItem(AppFont.SERIF, R.string.font_serif, R.string.font_default_sub, FontFamily.Serif))
            add(FontOptionItem(AppFont.MONOSPACE, R.string.font_monospace, R.string.font_default_sub, FontFamily.Monospace))
            add(FontOptionItem(AppFont.CURSIVE, R.string.font_cursive, R.string.font_default_sub, FontFamily.Cursive))
            if (themeUiState.customFontPath != null) {
                add(FontOptionItem(AppFont.CUSTOM, R.string.font_custom, R.string.font_custom, FontFamily.Default))
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        AppearancePlatter(
            title = "Surface & Geometry",
            subtitle = "Live platter preview and custom token tuning",
            modifier = Modifier.settingOptionHighlight(
                id = "surface-geometry",
                requester = bringIntoViewRequesters["surface-geometry"],
                highlightedId = highlightedOptionId,
                shape = shapes.hero
            )
        ) {
            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sample Platter Card",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Opacity: ${(themeUiState.surfaceOpacity * 100).toInt()}% • Border: ${themeUiState.borderThickness}dp • Radius: ${themeUiState.cornerRadiusScale}x • Shadow: ${((themeUiState.shadowScale * 100).toInt() / 100f)}x",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    VittifyButton(
                        text = "CTA",
                        variant = VittifyButtonVariant.Primary,
                        size = VittifyButtonSize.Compact,
                        onClick = {}
                    )
                }
            }

            VittifyButton(
                text = "Tune Geometry & Spacing",
                variant = VittifyButtonVariant.Tonal,
                size = VittifyButtonSize.Medium,
                leadingIcon = Icons.Rounded.Tune,
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenSurfaceGeometrySheet
            )
        }

        AppearancePlatter(
            title = "Visual Effects",
            subtitle = "Motion and animated canvas particles"
        ) {
            VittifyPreferenceSwitch(
                modifier = Modifier.settingOptionHighlight(
                    id = "playful-animation",
                    requester = bringIntoViewRequesters["playful-animation"],
                    highlightedId = highlightedOptionId,
                    shape = shapes.forListPosition(ListItemPosition.Single)
                ),
                title = stringResource(R.string.playful_animation),
                subtitle = stringResource(R.string.playful_animation_desc),
                checked = themeUiState.isPlayfulAnimationEnabled,
                onCheckedChange = themeViewModel::updatePlayfulAnimation,
                position = ListItemPosition.Single
            )

            if (themeUiState.isPlayfulAnimationEnabled) {
                VittifyButton(
                    text = "Customize Effect: ${themeUiState.backgroundStyle} (${(themeUiState.backgroundOpacity * 100).toInt()}%)",
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Medium,
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingOptionHighlight(
                            id = "background-effects",
                            requester = bringIntoViewRequesters["background-effects"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.button
                        ),
                    onClick = onOpenBackgroundEffectsSheet
                )
            }
        }

        AppearancePlatter(
            title = stringResource(R.string.fonts_title),
            subtitle = "Select app font or load custom typeface",
            modifier = Modifier.settingOptionHighlight(
                id = "app-font",
                requester = bringIntoViewRequesters["app-font"],
                highlightedId = highlightedOptionId,
                shape = shapes.hero
            )
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                availableFonts.forEachIndexed { index, option ->
                    val isSelected = themeUiState.appFont == option.font
                    VittifyListItem(
                        position = ListItemPosition.from(index, availableFonts.size),
                        isHighlighted = isSelected,
                        onClick = { themeViewModel.updateAppFont(option.font) },
                        headline = {
                            Text(
                                text = stringResource(option.nameRes),
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = option.fontFamily),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        supporting = {
                            Text(
                                text = stringResource(option.subRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailing = {
                            VittifyRadio(
                                selected = isSelected,
                                onClick = { themeViewModel.updateAppFont(option.font) }
                            )
                        }
                    )
                }
            }

            VittifyButton(
                text = if (!themeUiState.customFontName.isNullOrBlank() && themeUiState.appFont == AppFont.CUSTOM) {
                    "Active Font: ${themeUiState.customFontName}"
                } else {
                    stringResource(R.string.pick_font_from_device)
                },
                variant = VittifyButtonVariant.Tonal,
                size = VittifyButtonSize.Medium,
                leadingIcon = Icons.Rounded.FontDownload,
                modifier = Modifier.fillMaxWidth(),
                onClick = onPickFontFromDevice
            )
        }
    }
}
