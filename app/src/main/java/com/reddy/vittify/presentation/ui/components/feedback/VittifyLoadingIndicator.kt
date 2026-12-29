package com.reddy.vittify.presentation.ui.components.feedback

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Material 3 Expressive morphing loading indicator for full-screen or major operation states.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VittifyLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        LoadingIndicator(
            polygons = LoadingIndicatorDefaults.IndeterminateIndicatorPolygons,
            color = color
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VittifyLinearProgress(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    if (progress != null) {
        val clamped = progress.coerceIn(0f, 1f)
        LinearWavyProgressIndicator(
            progress = { clamped },
            modifier = modifier.fillMaxWidth(),
            color = color,
            trackColor = trackColor
        )
    } else {
        LinearWavyProgressIndicator(
            modifier = modifier.fillMaxWidth(),
            color = color,
            trackColor = trackColor
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VittifyCircularProgress(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    if (progress != null) {
        val clamped = progress.coerceIn(0f, 1f)
        CircularWavyProgressIndicator(
            progress = { clamped },
            modifier = modifier,
            color = color,
            trackColor = trackColor
        )
    } else {
        CircularWavyProgressIndicator(
            modifier = modifier,
            color = color,
            trackColor = trackColor
        )
    }
}

/**
 * Tokenized segmented step progress header shared by multi-step flows (Onboarding, Import Wizard).
 */
@Composable
fun VittifyStepProgressBar(
    currentStep: Int,
    totalSteps: Int,
    stepTitle: String,
    modifier: Modifier = Modifier,
    stepLabel: String = "STEP $currentStep OF $totalSteps",
    leadingAction: (@Composable () -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val safeTotal = totalSteps.coerceAtLeast(1)
    val safeStep = currentStep.coerceIn(1, safeTotal)
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val alpha = VittifyTheme.alpha
    val motion = VittifyTheme.motion

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.standard, vertical = spacing.tight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = safeStep.toFloat(),
                    range = 1f..safeTotal.toFloat(),
                    steps = (safeTotal - 2).coerceAtLeast(0)
                )
                contentDescription = "$stepLabel: $stepTitle"
            }
    ) {
        var lastLeadingAction by remember { mutableStateOf(leadingAction) }
        if (leadingAction != null) lastLeadingAction = leadingAction

        var lastTrailingAction by remember { mutableStateOf(trailingAction) }
        if (trailingAction != null) lastTrailingAction = trailingAction

        val actionEnter = if (motion.reducedMotion) {
            fadeIn(motion.quickTweenFloatSpec)
        } else {
            fadeIn(motion.quickTweenFloatSpec) + scaleIn(
                initialScale = 0.88f,
                animationSpec = motion.snappyFloatSpec
            )
        }
        val actionExit = if (motion.reducedMotion) {
            fadeOut(motion.quickTweenFloatSpec)
        } else {
            fadeOut(motion.quickTweenFloatSpec) + scaleOut(
                targetScale = 0.88f,
                animationSpec = motion.snappyFloatSpec
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = leadingAction != null,
                    enter = actionEnter,
                    exit = actionExit,
                    label = "step_leading_action"
                ) {
                    lastLeadingAction?.invoke()
                }
            }

            AnimatedContent(
                targetState = Triple(safeStep, stepLabel, stepTitle),
                transitionSpec = {
                    if (motion.reducedMotion) {
                        fadeIn(motion.quickTweenFloatSpec) togetherWith fadeOut(motion.quickTweenFloatSpec)
                    } else {
                        val direction = if (targetState.first >= initialState.first) 1 else -1
                        (slideInVertically { direction * it / 3 } + fadeIn(motion.quickTweenFloatSpec)) togetherWith
                            (slideOutVertically { -direction * it / 3 } + fadeOut(motion.quickTweenFloatSpec))
                    }
                },
                label = "step_header_title",
                modifier = Modifier.weight(2f)
            ) { (_, label, title) ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = trailingAction != null,
                    enter = actionEnter,
                    exit = actionExit,
                    label = "step_trailing_action"
                ) {
                    lastTrailingAction?.invoke()
                }
            }
        }

        Spacer(modifier = Modifier.height(spacing.compact))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (step in 1..safeTotal) {
                val isCompleted = step < safeStep
                val isActive = step == safeStep

                val targetColor = when {
                    isCompleted || isActive -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha.focusedBorder)
                }
                val animatedColor by animateColorAsState(
                    targetValue = targetColor,
                    animationSpec = motion.snappyColorSpec,
                    label = "step_pill_color_$step"
                )
                val targetWeight = if (isActive) 1.8f else 1f
                val animatedWeight by animateFloatAsState(
                    targetValue = targetWeight,
                    animationSpec = motion.bouncyFloatSpec,
                    label = "step_pill_weight_$step"
                )

                Box(
                    modifier = Modifier
                        .weight(animatedWeight)
                        .height(sizes.stepPillHeight)
                        .clip(VittifyTheme.shapes.pill)
                        .background(animatedColor)
                )
            }
        }
    }
}
