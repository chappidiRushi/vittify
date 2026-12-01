package com.reddy.vittify.presentation.ui.theme.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Immutable spacing tokens computed once per theme configuration.
 * Fixed tokens match the GEMINI.md 4dp-based scale; scaled tokens respond to user paddingScale.
 */
@Immutable
data class VittifySpacingTokens(
    val none: Dp = 0.dp,
    val hairline: Dp = 1.5.dp,
    val segmentedGap: Dp = 3.dp,
    val micro: Dp = 4.dp,
    val tight: Dp = 8.dp,
    val compact: Dp = 12.dp,
    val standard: Dp = 16.dp,
    val comfortable: Dp = 20.dp,
    val section: Dp = 24.dp,
    val expressive: Dp = 28.dp,
    val hero: Dp = 32.dp,
    val huge: Dp = 48.dp,
    val paddingScale: Float = 1.0f,
    val scaledMicro: Dp = 4.dp,
    val scaledTight: Dp = 8.dp,
    val scaledCompact: Dp = 12.dp,
    val scaledStandard: Dp = 16.dp,
    val scaledComfortable: Dp = 20.dp,
    val scaledSection: Dp = 24.dp,
    val scaledExpressive: Dp = 28.dp,
    val scaledHero: Dp = 32.dp,
    val scaledHuge: Dp = 48.dp
) {
    fun scaled(base: Dp): Dp = (base.value * paddingScale).dp
}

fun createVittifySpacingTokens(paddingScale: Float = 1.0f): VittifySpacingTokens {
    val safeScale = paddingScale.coerceIn(0.5f, 2.0f)
    return VittifySpacingTokens(
        paddingScale = safeScale,
        scaledMicro = (4f * safeScale).dp,
        scaledTight = (8f * safeScale).dp,
        scaledCompact = (12f * safeScale).dp,
        scaledStandard = (16f * safeScale).dp,
        scaledComfortable = (20f * safeScale).dp,
        scaledSection = (24f * safeScale).dp,
        scaledExpressive = (28f * safeScale).dp,
        scaledHero = (32f * safeScale).dp,
        scaledHuge = (48f * safeScale).dp
    )
}
