package com.reddy.vittify.presentation.ui.components.buttons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlin.math.abs

/**
 * Tokenized slider with formatted value badge and optional animated reset button.
 * Fixes the legacy layout conflict between weight(1f) and fixed size on the reset IconButton.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifySlider(
    title: String,
    state: SliderState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    resetValue: Float? = null,
    resetContentDescription: String = "Reset",
    valueFormatter: (Float) -> String = { it.toInt().toString() },
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val alphaTokens = VittifyTheme.alpha

    val showReset = resetValue != null && abs(state.value - resetValue) > 0.001f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else alphaTokens.disabled),
        verticalArrangement = Arrangement.spacedBy(spacing.hairline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueFormatter(state.value),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = spacing.tight, vertical = spacing.micro)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            Slider(
                state = state,
                enabled = enabled,
                interactionSource = interactionSource,
                modifier = Modifier
                    .weight(1f)
                    .height(sizes.sliderHeight),
                thumb = {
                    SliderDefaults.Thumb(
                        interactionSource = interactionSource,
                        colors = SliderDefaults.colors(),
                        enabled = enabled
                    )
                },
                track = { sliderState ->
                    SliderDefaults.Track(
                        colors = SliderDefaults.colors(),
                        enabled = enabled,
                        sliderState = sliderState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.sliderHeight)
                    )
                }
            )

            AnimatedVisibility(
                visible = showReset && enabled,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                VittifyIconButton(
                    icon = Icons.Rounded.RestartAlt,
                    contentDescription = resetContentDescription,
                    variant = VittifyIconButtonVariant.Tonal,
                    tintOverride = MaterialTheme.colorScheme.primary,
                    onClick = {
                        if (resetValue != null) {
                            state.value = resetValue
                        }
                    }
                )
            }
        }
    }
}

/**
 * Tokenized dual-thumb range slider with formatted value badge and optional animated reset button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyRangeSlider(
    title: String,
    state: RangeSliderState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    resetRange: ClosedFloatingPointRange<Float>? = null,
    onReset: (() -> Unit)? = null,
    resetContentDescription: String = "Reset",
    valueFormatter: (ClosedFloatingPointRange<Float>) -> String = { "${it.start.toInt()} - ${it.endInclusive.toInt()}" }
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val alphaTokens = VittifyTheme.alpha
    val haptic = rememberAppHapticFeedback()

    val currentRange = state.activeRangeStart..state.activeRangeEnd
    val showReset = resetRange != null && (
        abs(state.activeRangeStart - resetRange.start) > 0.01f ||
            abs(state.activeRangeEnd - resetRange.endInclusive) > 0.01f
        )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else alphaTokens.disabled),
        verticalArrangement = Arrangement.spacedBy(spacing.hairline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueFormatter(currentRange),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = spacing.tight, vertical = spacing.micro)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            RangeSlider(
                state = state,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(sizes.sliderHeight),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            )

            AnimatedVisibility(
                visible = showReset && enabled,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                VittifyIconButton(
                    icon = Icons.Rounded.RestartAlt,
                    contentDescription = resetContentDescription,
                    variant = VittifyIconButtonVariant.Tonal,
                    tintOverride = MaterialTheme.colorScheme.primary,
                    onClick = {
                        haptic.selection()
                        if (resetRange != null) {
                            state.activeRangeStart = resetRange.start
                            state.activeRangeEnd = resetRange.endInclusive
                            onReset?.invoke()
                        }
                    }
                )
            }
        }
    }
}
