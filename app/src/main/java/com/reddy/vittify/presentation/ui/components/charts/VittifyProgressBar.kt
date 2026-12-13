package com.reddy.vittify.presentation.ui.components.charts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlin.math.roundToInt

/**
 * Capsule progress track with semantic threshold coloring (primary -> warning at 80% -> expense at 100%+),
 * smooth spring animation (respecting reducedMotion), and accessible percentage semantics.
 */
@Composable
fun VittifyProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    useThresholdColors: Boolean = true,
    warningThreshold: Float = 0.8f,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    fillColorOverride: Color? = null
) {
    val sizes = VittifyTheme.sizes
    val motion = VittifyTheme.motion
    val colors = VittifyTheme.colors

    val clamped = progress.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = clamped,
        animationSpec = motion.smoothFloatSpec,
        label = "vittify_progress_fraction"
    )

    val targetFillColor = fillColorOverride ?: when {
        !useThresholdColors -> MaterialTheme.colorScheme.primary
        progress >= 1f -> colors.expense
        progress >= warningThreshold -> colors.warning
        else -> MaterialTheme.colorScheme.primary
    }
    val animatedFillColor by animateColorAsState(
        targetValue = targetFillColor,
        animationSpec = motion.snappyColorSpec,
        label = "vittify_progress_color"
    )

    val percentText = "${(progress.coerceAtLeast(0f) * 100f).roundToInt()}%"

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.progressTrackHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
                stateDescription = percentText
            }
            .drawBehind {
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = corner
                )
                val fillWidth = (size.width * animatedFraction).coerceIn(0f, size.width)
                if (fillWidth > 0f) {
                    drawRoundRect(
                        color = animatedFillColor,
                        size = Size(fillWidth, size.height),
                        cornerRadius = corner
                    )
                }
            }
    )
}
