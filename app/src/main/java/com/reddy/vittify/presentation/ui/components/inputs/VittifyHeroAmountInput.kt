package com.reddy.vittify.presentation.ui.components.inputs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.VittifyCalculatorState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale

/**
 * Hero amount display container for Add Transaction / Edit Amount screens following GEMINI.md Rule 40.
 * Displays the active math expression subtly when calculating, rolling evaluated digits,
 * semantic color tone, and a clickable currency selector pill.
 */
@Composable
fun VittifyHeroAmountInput(
    amountText: String,
    currencyCode: String,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    expressionText: String? = null,
    tone: FinancialTone = FinancialTone.EXPENSE,
    label: String? = null,
    isRequired: Boolean = false,
    onClick: (() -> Unit)? = null,
    onCurrencyClick: (() -> Unit)? = null
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val colors = VittifyTheme.colors
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val amountColor = colors.colorForTone(tone, MaterialTheme.colorScheme.onSurface)
    val displayValue = amountText.ifBlank { "0" }

    val surfaceModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .vittifyPressScale(
                interactionSource = interactionSource,
                pressedScale = motion.cardPressScale,
                reducedMotion = motion.reducedMotion
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.click()
                onClick()
            }
    } else {
        modifier.fillMaxWidth()
    }

    VittifySurface(
        modifier = surfaceModifier,
        shape = shapes.large,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        shadowTier = VittifyShadowTier.Standard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.section),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            if (!label.isNullOrBlank()) {
                Text(
                    text = vittifyRequiredLabel(
                        label = label,
                        isRequired = isRequired
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!expressionText.isNullOrBlank()) {
                Text(
                    text = expressionText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Text(
                    text = currencySymbol,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = amountColor.copy(alpha = VittifyTheme.alpha.mutedText)
                )

                AnimatedContent(
                    targetState = displayValue,
                    transitionSpec = {
                        if (motion.reducedMotion) {
                            fadeIn() togetherWith fadeOut()
                        } else {
                            (slideInVertically { it / 3 } + fadeIn()) togetherWith
                                (slideOutVertically { -it / 3 } + fadeOut())
                        }
                    },
                    label = "hero_amount_digits"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = amountColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onCurrencyClick != null) {
                VittifyChip(
                    label = "$currencyCode • $currencySymbol",
                    variant = VittifyChipVariant.Action,
                    onClick = onCurrencyClick
                )
            }
        }
    }
}

/**
 * Calculator-style numeric keypad matching the existing Vittify NumberPad math operations
 * (`AC`, `()`, `%`, `/`, `*`, `-`, `+`, `.`, `⌫`, `=`) built purely with [VittifyTheme] tokens.
 */
@Composable
fun VittifyNumberPad(
    state: VittifyCalculatorState,
    onStateChange: (VittifyCalculatorState) -> Unit,
    modifier: Modifier = Modifier,
    doneButtonLabel: String? = null,
    onDone: ((String) -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val rows = remember {
        listOf(
            listOf("AC", "()", "%", "/"),
            listOf("7", "8", "9", "*"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "⌫", "=")
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                row.forEach { key ->
                    val role = when (key) {
                        "AC" -> NumberPadKeyRole.Clear
                        "=" -> NumberPadKeyRole.Equals
                        "()", "%", "/", "*", "-", "+", "⌫" -> NumberPadKeyRole.Operator
                        else -> NumberPadKeyRole.Digit
                    }
                    NumberPadKey(
                        keyLabel = key,
                        role = role,
                        modifier = Modifier.weight(1f),
                        onClick = { onStateChange(state.appendKey(key)) }
                    )
                }
            }
        }

        if (doneButtonLabel != null && onDone != null) {
            Spacer(modifier = Modifier.height(spacing.tight))
            VittifyButton(
                text = doneButtonLabel,
                onClick = { onDone(state.result) },
                variant = VittifyButtonVariant.Primary,
                leadingIcon = Icons.Rounded.Done,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private enum class NumberPadKeyRole {
    Digit,
    Operator,
    Clear,
    Equals
}

@Composable
private fun NumberPadKey(
    keyLabel: String,
    role: NumberPadKeyRole,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val (containerColor, contentColor) = when (role) {
        NumberPadKeyRole.Clear -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        NumberPadKeyRole.Equals -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        NumberPadKeyRole.Operator -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        NumberPadKeyRole.Digit -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
    }

    val keyShape = if (role == NumberPadKeyRole.Digit) shapes.input else shapes.pill
    val keyModifier = modifier
        .defaultMinSize(minHeight = sizes.buttonLargeHeight)
        .vittifyPressScale(
            interactionSource = interactionSource,
            pressedScale = motion.pressScale,
            reducedMotion = motion.reducedMotion
        )
    val handleKeyClick = {
        if (role == NumberPadKeyRole.Clear) {
            haptic.warning()
        } else {
            haptic.click()
        }
        onClick()
    }

    if (role == NumberPadKeyRole.Digit) {
        VittifySurface(
            onClick = handleKeyClick,
            interactionSource = interactionSource,
            shape = keyShape,
            containerColor = containerColor,
            contentColor = contentColor,
            shadowTier = VittifyShadowTier.Subtle,
            modifier = keyModifier
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = keyLabel,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    } else {
        Surface(
            onClick = handleKeyClick,
            interactionSource = interactionSource,
            shape = keyShape,
            color = containerColor,
            contentColor = contentColor,
            modifier = keyModifier
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (keyLabel == "⌫") {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        modifier = Modifier.size(sizes.iconLg)
                    )
                } else {
                    Text(
                        text = keyLabel,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
