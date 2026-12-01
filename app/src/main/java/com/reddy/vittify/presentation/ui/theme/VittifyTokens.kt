package com.reddy.vittify.presentation.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Legacy surface token model retained for un-migrated screens.
 * New components must consume [VittifyTheme] directly.
 */
data class VittifySurfaceTokens(
    val surfaceOpacity: Float = 0.85f,
    val borderThickness: Dp = 0.dp,
    val borderOpacity: Float = 0.15f,
    val cornerRadiusScale: Float = 1.0f,
    val paddingScale: Float = 1.0f
)

val LocalVittifyTokens = compositionLocalOf { VittifySurfaceTokens() }

@Deprecated("Use VittifyTheme.spacing instead", ReplaceWith("VittifyTheme.spacing", "com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme"))
object VittifySpacing {
    val micro = 4.dp
    val tight = 8.dp
    val compact = 12.dp
    val standard = 16.dp
    val comfortable = 20.dp
    val section = 24.dp
    val expressive = 28.dp
    val hero = 32.dp
    val huge = 48.dp

    val scaledMicro: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledMicro
    val scaledTight: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledTight
    val scaledCompact: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledCompact
    val scaledStandard: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledStandard
    val scaledComfortable: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledComfortable
    val scaledSection: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledSection
    val scaledExpressive: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledExpressive
    val scaledHero: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledHero
    val scaledHuge: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledHuge

    @Composable
    @ReadOnlyComposable
    fun scaled(base: Dp): Dp = VittifyTheme.spacing.scaled(base)
}

@Deprecated("Use VittifyTheme.shapes instead", ReplaceWith("VittifyTheme.shapes", "com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme"))
object VittifyShapes {
    val hero: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.hero as RoundedCornerShape
    val platter: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.platter as RoundedCornerShape
    val input: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.input as RoundedCornerShape
    val button: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.button as RoundedCornerShape
    val pill = CircleShape
    val bottomSheet: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.bottomSheet as RoundedCornerShape
    val dialog: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.dialog as RoundedCornerShape
    val small: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.small as RoundedCornerShape
    val medium: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.medium as RoundedCornerShape
    val large: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.large as RoundedCornerShape
    val extraLarge: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.extraLarge as RoundedCornerShape
    val card: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.platter as RoundedCornerShape

    val listTop: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.listTop as RoundedCornerShape
    val listMiddle: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.listMiddle as RoundedCornerShape
    val listBottom: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.listBottom as RoundedCornerShape
    val listSingle: RoundedCornerShape
        @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.listSingle as RoundedCornerShape

    @Composable
    @ReadOnlyComposable
    fun scaled(radius: Dp): RoundedCornerShape {
        val scale = LocalVittifyTokens.current.cornerRadiusScale
        return RoundedCornerShape((radius.value * scale).dp)
    }

    @Composable
    @ReadOnlyComposable
    fun scaled(
        topStart: Dp = 0.dp,
        topEnd: Dp = 0.dp,
        bottomStart: Dp = 0.dp,
        bottomEnd: Dp = 0.dp
    ): RoundedCornerShape {
        val scale = LocalVittifyTokens.current.cornerRadiusScale
        return RoundedCornerShape(
            topStart = (topStart.value * scale).dp,
            topEnd = (topEnd.value * scale).dp,
            bottomStart = (bottomStart.value * scale).dp,
            bottomEnd = (bottomEnd.value * scale).dp
        )
    }
}

@Deprecated("Use VittifyTheme surface helpers instead", ReplaceWith("VittifyTheme", "com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme"))
object VittifySurface {
    val platterAlpha: Float @Composable @ReadOnlyComposable get() = VittifyTheme.alpha.surfaceOpacity
    val platterCardAlpha: Float @Composable @ReadOnlyComposable get() = VittifyTheme.alpha.surfaceOpacity
    val borderThickness: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.current.borderThickness
    val borderOpacity: Float @Composable @ReadOnlyComposable get() = VittifyTheme.alpha.borderOpacity
    val cornerRadiusScale: Float @Composable @ReadOnlyComposable get() = LocalVittifyTokens.current.cornerRadiusScale
    val paddingScale: Float @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.paddingScale
    val dividerAlpha = 0.20f

    @Composable @ReadOnlyComposable
    fun surfaceContainerLowestColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLowest)

    @Composable @ReadOnlyComposable
    fun surfaceContainerLowColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow)

    @Composable @ReadOnlyComposable
    fun platterContainerColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)

    @Composable @ReadOnlyComposable
    fun platterCardColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerHigh)

    @Composable @ReadOnlyComposable
    fun surfaceContainerColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)

    @Composable @ReadOnlyComposable
    fun surfaceContainerHighColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerHigh)

    @Composable @ReadOnlyComposable
    fun surfaceContainerHighestColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerHighest)

    @Composable @ReadOnlyComposable
    fun surfaceColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.surface)

    @Composable @ReadOnlyComposable
    fun primaryContainerColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.primaryContainer)

    @Composable @ReadOnlyComposable
    fun secondaryContainerColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.secondaryContainer)

    @Composable @ReadOnlyComposable
    fun tertiaryContainerColor(): Color = VittifyTheme.platterColor(MaterialTheme.colorScheme.tertiaryContainer)

    @Composable @ReadOnlyComposable
    fun platterBorder(strokeColor: Color? = null): BorderStroke? = VittifyTheme.platterBorder(strokeColor)

    @Composable @ReadOnlyComposable
    fun cardBorder(strokeColor: Color? = null): BorderStroke? = VittifyTheme.platterBorder(strokeColor)

    @Composable @ReadOnlyComposable
    fun inputBorder(strokeColor: Color? = null): BorderStroke? = VittifyTheme.platterBorder(strokeColor)

    @Composable
    fun cardColors(
        containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor: Color = MaterialTheme.colorScheme.onSurface
    ): CardColors = CardDefaults.cardColors(
        containerColor = VittifyTheme.platterColor(containerColor),
        contentColor = contentColor
    )

    @Composable @ReadOnlyComposable
    fun dividerColor(): Color = VittifyTheme.dividerColor()
}
