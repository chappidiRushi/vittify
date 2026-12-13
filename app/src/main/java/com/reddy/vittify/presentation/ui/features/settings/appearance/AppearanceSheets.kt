package com.reddy.vittify.presentation.ui.features.settings.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.R
import com.reddy.vittify.data.preferences.AccentColor
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySlider
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CuratedPalettesSheet(
    sheetState: SheetState,
    selectedAccent: AccentColor,
    isDark: Boolean,
    onAccentSelected: (AccentColor) -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    val paletteEntries = remember(isDark) {
        AccentColor.entries.map { accent ->
            Triple(
                accent,
                getAccentThemeName(accent),
                Triple(
                    getAccentColorForDisplay(accent, isDark),
                    getSecondaryColorForDisplay(accent, isDark),
                    getTertiaryColorForDisplay(accent, isDark)
                )
            )
        }
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.standard, vertical = spacing.tight),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Curated Palettes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Choose from ${paletteEntries.size} harmonious Material 3 themes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sizes.toastMaxWidth),
                verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
                contentPadding = PaddingValues(bottom = spacing.standard)
            ) {
                itemsIndexed(
                    items = paletteEntries,
                    key = { _, (accent, _, _) -> accent.name }
                ) { index, (accent, name, swatchColors) ->
                    val isSelected = selectedAccent == accent
                    val (primarySwatch, secondarySwatch, tertiarySwatch) = swatchColors
                    VittifyListItem(
                        position = ListItemPosition.from(index, paletteEntries.size),
                        isHighlighted = isSelected,
                        onClick = { onAccentSelected(accent) },
                        leading = {
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.micro)) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.iconMd)
                                        .clip(shapes.pill)
                                        .background(primarySwatch)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(sizes.iconMd)
                                        .clip(shapes.pill)
                                        .background(secondarySwatch)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(sizes.iconMd)
                                        .clip(shapes.pill)
                                        .background(tertiarySwatch)
                                )
                            }
                        },
                        headline = {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        trailing = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = primarySwatch
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackgroundEffectsSheet(
    sheetState: SheetState,
    currentStyle: String,
    opacity: Float,
    onStyleSelected: (String) -> Unit,
    onOpacityChanged: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    val styles = remember {
        listOf(
            Triple("WAVY", R.string.bg_style_wavy, Icons.Rounded.Waves),
            Triple("RINGS", R.string.bg_style_rings, Icons.Rounded.BlurCircular),
            Triple("PARTICLES", R.string.bg_style_particles, Icons.Rounded.Grain),
            Triple("SHOOTING_STARS", R.string.bg_style_shooting_stars, Icons.Rounded.AutoAwesome),
            Triple("SPACE", R.string.bg_style_space, Icons.Rounded.DarkMode),
            Triple("CONSTELLATION", R.string.bg_style_constellation, Icons.Rounded.Hub),
            Triple("RIPPLES", R.string.bg_style_ripples, Icons.Rounded.WaterDrop),
            Triple("AURORA", R.string.bg_style_aurora, Icons.Rounded.Gradient)
        )
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.standard, vertical = spacing.tight),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            Column {
                Text(
                    text = "Background Visuals",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.background_style_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DebouncedTokenSlider(
                title = stringResource(R.string.background_opacity),
                value = opacity,
                valueRange = 0.10f..1.00f,
                resetValue = 0.90f,
                valueFormatter = { "${(it * 100).roundToInt()}%" },
                onValueCommitted = onOpacityChanged
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sizes.toastMaxWidth),
                verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
                contentPadding = PaddingValues(bottom = spacing.standard)
            ) {
                itemsIndexed(
                    items = styles,
                    key = { _, (id, _, _) -> id }
                ) { index, (styleId, labelRes, icon) ->
                    val isSelected = currentStyle == styleId
                    VittifyListItem(
                        position = ListItemPosition.from(index, styles.size),
                        isHighlighted = isSelected,
                        onClick = { onStyleSelected(styleId) },
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(icon),
                                tone = if (isSelected) VittifyBadgeTone.BLUE else VittifyBadgeTone.NEUTRAL,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = sizes.avatarSm,
                                iconSize = sizes.iconMd
                            )
                        },
                        headline = {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        trailing = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurfaceGeometrySheet(
    sheetState: SheetState,
    surfaceOpacity: Float,
    borderThickness: Float,
    borderOpacity: Float,
    cornerRadiusScale: Float,
    paddingScale: Float,
    shadowScale: Float,
    onSurfaceOpacityChange: (Float) -> Unit,
    onBorderThicknessChange: (Float) -> Unit,
    onBorderOpacityChange: (Float) -> Unit,
    onCornerRadiusScaleChange: (Float) -> Unit,
    onPaddingScaleChange: (Float) -> Unit,
    onShadowScaleChange: (Float) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes

    val thicknessPresets = remember { listOf(0.0f, 0.5f, 1.0f, 1.5f, 2.0f) }
    val cornerPresets = remember {
        listOf(
            "Sharp" to 0.00f,
            "Subtle" to 0.50f,
            "Compact" to 0.75f,
            "Standard" to 1.00f,
            "Expressive" to 1.25f,
            "Playful" to 1.50f
        )
    }
    val paddingPresets = remember {
        listOf(
            "Compact" to 0.75f,
            "Standard" to 1.00f,
            "Relaxed" to 1.25f,
            "Spacious" to 1.50f
        )
    }
    val shadowPresets = remember {
        listOf(
            "None" to 0.00f,
            "Subtle" to 0.50f,
            "Medium" to 1.00f,
            "Elevated" to 1.50f,
            "Deep" to 2.00f
        )
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.standard, vertical = spacing.tight),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Surface & Geometry",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Fine-tune container opacity, shadows, squircle radii, and borders",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                VittifyButton(
                    text = "Reset",
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Compact,
                    leadingIcon = Icons.Rounded.RestartAlt,
                    onClick = onResetDefaults
                )
            }

            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.hero,
                containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Live Platter Preview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Opacity: ${(surfaceOpacity * 100).roundToInt()}% • Border: ${((borderThickness * 10f).roundToInt() / 10f)}dp • Shadow: ${((shadowScale * 100f).roundToInt() / 100f)}x",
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

            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                DebouncedTokenSlider(
                    title = "Surface Opacity",
                    value = surfaceOpacity,
                    valueRange = 0.40f..1.00f,
                    resetValue = 1.00f,
                    valueFormatter = { "${(it * 100).roundToInt()}%" },
                    onValueCommitted = onSurfaceOpacityChange
                )
            }

            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    Text(
                        text = "Border Thickness",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        thicknessPresets.forEach { preset ->
                            VittifyChip(
                                label = if (preset == 0f) "None" else "${preset}dp",
                                variant = VittifyChipVariant.Filter,
                                selected = abs(borderThickness - preset) < 0.05f,
                                onClick = { onBorderThicknessChange(preset) }
                            )
                        }
                    }
                    DebouncedTokenSlider(
                        title = "Border Opacity",
                        value = borderOpacity,
                        valueRange = 0.00f..1.00f,
                        resetValue = 0.15f,
                        valueFormatter = { "${(it * 100).roundToInt()}%" },
                        onValueCommitted = onBorderOpacityChange
                    )
                }
            }

            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    DebouncedTokenSlider(
                        title = "Corner Radius Scale",
                        value = cornerRadiusScale,
                        valueRange = 0.00f..1.50f,
                        resetValue = 0.50f,
                        valueFormatter = { "${((it * 100f).roundToInt() / 100f)}x" },
                        onValueCommitted = onCornerRadiusScaleChange
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        cornerPresets.forEach { (label, preset) ->
                            VittifyChip(
                                label = label,
                                variant = VittifyChipVariant.Filter,
                                selected = abs(cornerRadiusScale - preset) < 0.05f,
                                onClick = { onCornerRadiusScaleChange(preset) }
                            )
                        }
                    }
                }
            }

            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    DebouncedTokenSlider(
                        title = "Spacing Scale",
                        value = paddingScale,
                        valueRange = 0.00f..1.75f,
                        resetValue = 1.00f,
                        valueFormatter = { "${((it * 100f).roundToInt() / 100f)}x" },
                        onValueCommitted = onPaddingScaleChange
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        paddingPresets.forEach { (label, preset) ->
                            VittifyChip(
                                label = label,
                                variant = VittifyChipVariant.Filter,
                                selected = abs(paddingScale - preset) < 0.05f,
                                onClick = { onPaddingScaleChange(preset) }
                            )
                        }
                    }
                }
            }

            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    DebouncedTokenSlider(
                        title = "Shadow Depth",
                        value = shadowScale,
                        valueRange = 0.00f..2.00f,
                        resetValue = 1.00f,
                        valueFormatter = { "${((it * 100f).roundToInt() / 100f)}x" },
                        onValueCommitted = onShadowScaleChange
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        shadowPresets.forEach { (label, preset) ->
                            VittifyChip(
                                label = label,
                                variant = VittifyChipVariant.Filter,
                                selected = abs(shadowScale - preset) < 0.05f,
                                onClick = { onShadowScaleChange(preset) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
private fun DebouncedTokenSlider(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    resetValue: Float,
    valueFormatter: (Float) -> String,
    onValueCommitted: (Float) -> Unit
) {
    val sliderState = rememberSliderState(
        value = value,
        valueRange = valueRange
    )
    var lastCommitted by remember { mutableFloatStateOf(value) }

    LaunchedEffect(value) {
        if (abs(sliderState.value - value) > 0.002f) {
            sliderState.value = value
            lastCommitted = value
        }
    }

    LaunchedEffect(sliderState) {
        snapshotFlow { sliderState.value }
            .distinctUntilChanged()
            .debounce(80)
            .collect { latest ->
                if (abs(latest - lastCommitted) > 0.002f) {
                    lastCommitted = latest
                    onValueCommitted(latest)
                }
            }
    }

    VittifySlider(
        title = title,
        state = sliderState,
        resetValue = resetValue,
        valueFormatter = valueFormatter
    )
}
