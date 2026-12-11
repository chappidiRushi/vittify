package com.reddy.vittify.presentation.ui.theme.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class VittifyAlphaTokens(
    val surfaceOpacity: Float = 0.85f,
    val borderOpacity: Float = 0.15f,
    val divider: Float = 0.20f,
    val hairlineDivider: Float = 0.35f,
    val focusedBorder: Float = 0.60f,
    val disabled: Float = 0.38f,
    val mutedText: Float = 0.70f,
    val subtleText: Float = 0.60f,
    val badgeContainer: Float = 0.14f,
    val pressedOverlay: Float = 0.12f,
    val scrim: Float = 0.32f
)

@Immutable
data class VittifyElevationTokens(
    val none: Dp = 0.dp,
    val platter: Dp = 0.dp,
    val card: Dp = 1.dp,
    val floatingBar: Dp = 3.dp,
    val dialog: Dp = 6.dp,
    val toast: Dp = 8.dp
)
