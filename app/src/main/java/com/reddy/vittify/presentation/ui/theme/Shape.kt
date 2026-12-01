package com.reddy.vittify.presentation.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

val Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Deprecated("Use VittifyTheme.shapes instead", ReplaceWith("VittifyTheme.shapes", "com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme"))
object ExpressiveShapes {
    val SquircleCard: RoundedCornerShape @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.platter as RoundedCornerShape
    val HeroCard: RoundedCornerShape @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.hero as RoundedCornerShape
    val BottomSheetTop: RoundedCornerShape @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.bottomSheet as RoundedCornerShape
    val PillTag = CircleShape
    val TouchTargetButton: RoundedCornerShape @Composable @ReadOnlyComposable get() = VittifyTheme.shapes.button as RoundedCornerShape
}
