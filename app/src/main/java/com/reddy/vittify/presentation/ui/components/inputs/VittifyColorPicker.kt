package com.reddy.vittify.presentation.ui.components.inputs

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.graphics.toColorInt
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

private val PresetAccentColors = listOf(
    Color(0xFF33B5E5),
    Color(0xFFF44336),
    Color(0xFFE91E63),
    Color(0xFFFF4081),
    Color(0xFF9C27B0),
    Color(0xFF673AB7),
    Color(0xFF3F51B5),
    Color(0xFF2196F3),
    Color(0xFF03A9F4),
    Color(0xFF00BCD4),
    Color(0xFF009688),
    Color(0xFF4CAF50),
    Color(0xFF8BC34A),
    Color(0xFFCDDC39),
    Color(0xFFFFEB3B),
    Color(0xFFFFC107),
    Color(0xFFFF9800),
    Color(0xFFFF5722),
    Color(0xFF795548),
    Color(0xFF607D8B),
    Color(0xFF9E9E9E),
)

/**
 * Tokenized inline color picker with curated presets, tonal shade row, expandable HSV canvas,
 * and hex input. Replaces legacy `ColorPickerContent` and `ColorPickerDialog`.
 */
@Composable
fun VittifyColorPicker(
    initialColor: Int,
    onColorChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = stringResource(R.string.colors),
    showCustomOnly: Boolean = false
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val haptic = rememberAppHapticFeedback()

    var showCustomPicker by remember(showCustomOnly) { mutableStateOf(showCustomOnly) }
    var selectedColor by remember(initialColor) { mutableIntStateOf(initialColor) }

    val initialHsv = remember(initialColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColor, it) }
    }
    var hue by remember(initialColor) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(initialColor) { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember(selectedColor) {
        mutableStateOf(Integer.toHexString(selectedColor).uppercase().padStart(8, '0').takeLast(6))
    }

    fun selectColorInt(colorInt: Int) {
        selectedColor = colorInt
        val updated = FloatArray(3)
        AndroidColor.colorToHSV(colorInt, updated)
        hue = updated[0]
        saturation = updated[1]
        value = updated[2]
        onColorChanged(colorInt)
    }

    fun updateFromHsv() {
        val colorInt = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value))
        selectedColor = colorInt
        onColorChanged(colorInt)
    }

    val shadeColors = remember(selectedColor) {
        val baseHsv = FloatArray(3)
        AndroidColor.colorToHSV(selectedColor, baseHsv)
        listOf(0.25f, 0.45f, 0.65f, 0.82f, 1.0f).map { v ->
            Color(AndroidColor.HSVToColor(floatArrayOf(baseHsv[0], baseHsv[1], v)))
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        if (!title.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!showCustomOnly) {
                    VittifyChip(
                        label = stringResource(R.string.custom_label),
                        variant = VittifyChipVariant.Action,
                        selected = showCustomPicker,
                        leadingIcon = Icons.Rounded.Colorize,
                        onClick = { showCustomPicker = !showCustomPicker }
                    )
                }
            }
        }

        if (!showCustomOnly) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.micro),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(PresetAccentColors) { color ->
                    val argb = color.toArgb()
                    val isSelected = argb == selectedColor
                    val tint = if (color.luminance() > 0.55f) Color.Black else Color.White
                    Box(
                        modifier = Modifier
                            .size(sizes.minTouchTarget)
                            .clip(shapes.pill)
                            .background(color)
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        sizes.borderSelected,
                                        MaterialTheme.colorScheme.primary,
                                        shapes.pill
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .semantics {
                                role = Role.RadioButton
                                selected = isSelected
                            }
                            .clickable {
                                haptic.selection()
                                selectColorInt(argb)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.selected_cd),
                                tint = tint,
                                modifier = Modifier.size(sizes.iconMd)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                shadeColors.forEach { shade ->
                    val argb = shade.toArgb()
                    val isSelected = argb == selectedColor
                    Box(
                        modifier = Modifier
                            .size(sizes.avatarSm)
                            .clip(shapes.input)
                            .background(shade)
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        sizes.borderSelected,
                                        MaterialTheme.colorScheme.primary,
                                        shapes.input
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                haptic.selection()
                                selectColorInt(argb)
                            }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showCustomPicker || showCustomOnly,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                val strokePx = sizes.borderSelected
                val hairlinePx = sizes.dividerThickness

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.6f)
                        .clip(shapes.input)
                        .pointerInput(hue) {
                            detectTapGestures { offset ->
                                saturation = (offset.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                                updateFromHsv()
                            }
                        }
                        .pointerInput(hue) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                saturation = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                                updateFromHsv()
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val hueColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                        drawRect(Brush.horizontalGradient(listOf(Color.White, hueColor)))
                        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val cx = saturation * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(
                            color = Color.White,
                            radius = (sizes.iconXs / 2).toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = strokePx.toPx())
                        )
                        drawCircle(
                            color = Color.Black,
                            radius = (sizes.iconXs / 2 - hairlinePx).toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = hairlinePx.toPx())
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.iconLg)
                        .clip(shapes.pill)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                hue = (offset.x / size.width * 360f).coerceIn(0f, 360f)
                                updateFromHsv()
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                hue = (change.position.x / size.width * 360f).coerceIn(0f, 360f)
                                updateFromHsv()
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val hueColors = (0..360 step 30).map { h ->
                            Color(AndroidColor.HSVToColor(floatArrayOf(h.toFloat(), 1f, 1f)))
                        }
                        drawRect(Brush.horizontalGradient(hueColors))
                        val handleRadius = size.height / 2f
                        val cx = ((hue / 360f) * size.width).coerceIn(handleRadius, size.width - handleRadius)
                        drawCircle(
                            color = Color.White,
                            radius = handleRadius - hairlinePx.toPx(),
                            center = Offset(cx, size.height / 2f),
                            style = Stroke(width = strokePx.toPx())
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val previewDesc = stringResource(R.string.color_picker_button_desc)
                    Box(
                        modifier = Modifier
                            .size(sizes.minTouchTarget)
                            .clip(shapes.input)
                            .background(Color(selectedColor))
                            .semantics { contentDescription = previewDesc }
                    )
                    VittifyTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val filtered = raw.uppercase().filter { it.isDigit() || it in 'A'..'F' }.take(6)
                            hexInput = filtered
                            if (filtered.length == 6) {
                                runCatching { "#$filtered".toColorInt() }
                                    .onSuccess(::selectColorInt)
                            }
                        },
                        prefix = "#",
                        singleLine = true,
                        showClearButton = false,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            capitalization = KeyboardCapitalization.Characters
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyColorPickerSheet(
    initialColor: Int,
    onColorSelected: (Int) -> Unit,
    onDismissRequest: () -> Unit,
    title: String = stringResource(R.string.color_picker_button_desc),
    showCustomOnly: Boolean = false
) {
    val spacing = VittifyTheme.spacing
    var workingColor by remember(initialColor) { mutableIntStateOf(initialColor) }

    VittifyModalBottomSheet(
        onDismissRequest = onDismissRequest,
        title = title,
        footerContent = {
            VittifyButton(
                text = stringResource(R.string.done),
                onClick = {
                    onColorSelected(workingColor)
                    onDismissRequest()
                },
                leadingIcon = Icons.Rounded.Palette,
                variant = VittifyButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        VittifyColorPicker(
            initialColor = workingColor,
            onColorChanged = { workingColor = it },
            title = null,
            showCustomOnly = showCustomOnly,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard, vertical = spacing.tight)
        )
    }
}
