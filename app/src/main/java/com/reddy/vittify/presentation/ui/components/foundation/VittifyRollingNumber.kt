package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Reusable odometer-style rolling numeric counter for integers.
 *
 * Rolls digits upward on increment and downward on decrement using tabular figures (`tnum`)
 * to prevent horizontal layout jitter, and degrades gracefully to a cross-fade when reduced
 * motion is enabled.
 */
@Composable
fun VittifyRollingNumber(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelMedium,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = MaterialTheme.colorScheme.onSurface,
    minDigits: Int = 1,
    contentDescription: String? = null
) {
    val formatted = remember(value, minDigits) {
        if (value < 0) {
            "-${(-value).toString().padStart(minDigits.coerceAtLeast(1), '0')}"
        } else {
            value.toString().padStart(minDigits.coerceAtLeast(1), '0')
        }
    }

    VittifyRollingNumber(
        formattedValue = formatted,
        modifier = modifier,
        numericValueForDirection = value.toDouble(),
        style = style,
        fontWeight = fontWeight,
        color = color,
        contentDescription = contentDescription
    )
}

/**
 * Reusable odometer-style rolling numeric display for pre-formatted numbers (counts, percentages,
 * currency fragments, or delimited values).
 */
@Composable
fun VittifyRollingNumber(
    formattedValue: String,
    modifier: Modifier = Modifier,
    numericValueForDirection: Double? = null,
    style: TextStyle = MaterialTheme.typography.labelMedium,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = MaterialTheme.colorScheme.onSurface,
    contentDescription: String? = null
) {
    val motion = VittifyTheme.motion
    val numericValue = remember(formattedValue, numericValueForDirection) {
        numericValueForDirection
            ?: formattedValue.filter { it.isDigit() || it == '.' || it == '-' }.toDoubleOrNull()
            ?: 0.0
    }

    var previousValue by remember { mutableDoubleStateOf(numericValue) }
    val rollingUp = remember(numericValue) { numericValue >= previousValue }
    SideEffect {
        previousValue = numericValue
    }

    val tabularStyle = remember(style) {
        val mergedFeatures = if (style.fontFeatureSettings.isNullOrBlank()) {
            "tnum"
        } else {
            "${style.fontFeatureSettings}, tnum"
        }
        style.copy(fontFeatureSettings = mergedFeatures)
    }

    val chars = formattedValue.toList()

    Row(
        modifier = modifier
            .clipToBounds()
            .clearAndSetSemantics {
                this.contentDescription = contentDescription ?: formattedValue
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        chars.forEachIndexed { indexFromLeft, char ->
            // Key from the right edge so adding a tens/hundreds digit preserves slots cleanly.
            val slotKey = chars.size - indexFromLeft
            key(slotKey) {
                if (!char.isDigit()) {
                    Text(
                        text = char.toString(),
                        style = tabularStyle,
                        fontWeight = fontWeight,
                        color = color,
                        maxLines = 1
                    )
                } else {
                    AnimatedContent(
                        targetState = char,
                        transitionSpec = {
                            if (motion.reducedMotion) {
                                (fadeIn(motion.quickTweenFloatSpec) togetherWith
                                    fadeOut(motion.quickTweenFloatSpec))
                                    .using(SizeTransform(clip = true))
                            } else {
                                val dir = if (rollingUp) 1 else -1
                                (slideInVertically(
                                    animationSpec = tween(durationMillis = motion.standardDurationMs),
                                    initialOffsetY = { height -> dir * height }
                                ) + fadeIn(tween(durationMillis = motion.quickDurationMs)) togetherWith
                                    slideOutVertically(
                                        animationSpec = tween(durationMillis = motion.standardDurationMs),
                                        targetOffsetY = { height -> -dir * height }
                                    ) + fadeOut(tween(durationMillis = motion.quickDurationMs)))
                                    .using(SizeTransform(clip = true))
                            }
                        },
                        label = "rolling_digit_$slotKey"
                    ) { targetChar ->
                        Text(
                            text = targetChar.toString(),
                            style = tabularStyle,
                            fontWeight = fontWeight,
                            color = color,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
