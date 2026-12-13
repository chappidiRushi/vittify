package com.reddy.vittify.presentation.ui.theme.tokens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Positional role of a row inside a segmented squircle platter or list group.
 */
@Immutable
enum class ListItemPosition {
    Top,
    Middle,
    Bottom,
    Single;

    companion object {
        fun from(index: Int, size: Int) =
            if (size == 1) Single
            else when (index) {
                0 -> Top
                size - 1 -> Bottom
                else -> Middle
            }
    }
}

/**
 * Immutable squircle shape tokens pre-allocated once per cornerRadiusScale update.
 * Eliminates per-recomposition RoundedCornerShape allocations.
 */
@Immutable
data class VittifyShapeTokens(
    val none: Shape = RectangleShape,
    val pill: CornerBasedShape = CircleShape,
    val micro: CornerBasedShape,
    val xs: CornerBasedShape,
    val small: CornerBasedShape,
    val medium: CornerBasedShape,
    val input: CornerBasedShape,
    val button: CornerBasedShape,
    val badge: CornerBasedShape,
    val large: CornerBasedShape,
    val hero: CornerBasedShape,
    val platter: CornerBasedShape,
    val dialog: CornerBasedShape,
    val bottomSheet: CornerBasedShape,
    val extraLarge: CornerBasedShape,
    val listTop: CornerBasedShape,
    val listMiddle: CornerBasedShape,
    val listBottom: CornerBasedShape,
    val listSingle: CornerBasedShape,
    val splitLeft: CornerBasedShape,
    val splitRight: CornerBasedShape,
    val materialShapes: Shapes
) {
    fun forListPosition(position: ListItemPosition): CornerBasedShape = when (position) {
        ListItemPosition.Top -> listTop
        ListItemPosition.Middle -> listMiddle
        ListItemPosition.Bottom -> listBottom
        ListItemPosition.Single -> listSingle
    }
}

fun createVittifyShapeTokens(cornerRadiusScale: Float = 1.0f): VittifyShapeTokens {
    val scale = cornerRadiusScale.coerceIn(0.0f, 2.0f)
    fun r(dp: Float): Dp = (dp * scale).dp

    val micro = RoundedCornerShape(r(3f))
    val xs = RoundedCornerShape(r(4f))
    val small = RoundedCornerShape(r(8f))
    val badge = RoundedCornerShape(r(14f))
    val input = RoundedCornerShape(r(16f))
    val button = RoundedCornerShape(r(18f))
    val large = RoundedCornerShape(r(24f))
    val hero = RoundedCornerShape(r(28f))
    val platter = RoundedCornerShape(r(28f))
    val dialog = RoundedCornerShape(r(28f))
    val bottomSheetRadius = r(32f)
    val bottomSheet = RoundedCornerShape(topStart = bottomSheetRadius, topEnd = bottomSheetRadius)
    val extraLarge = RoundedCornerShape(r(32f))

    val listLarge = r(24f)
    val listSmall = r(4f)
    val listTop = RoundedCornerShape(
        topStart = listLarge,
        topEnd = listLarge,
        bottomStart = listSmall,
        bottomEnd = listSmall
    )
    val listMiddle = RoundedCornerShape(listSmall)
    val listBottom = RoundedCornerShape(
        topStart = listSmall,
        topEnd = listSmall,
        bottomStart = listLarge,
        bottomEnd = listLarge
    )

    val splitOuter = r(24f)
    val splitInner = r(4f)
    val splitLeft = RoundedCornerShape(
        topStart = splitOuter,
        bottomStart = splitOuter,
        topEnd = splitInner,
        bottomEnd = splitInner
    )
    val splitRight = RoundedCornerShape(
        topStart = splitInner,
        bottomStart = splitInner,
        topEnd = splitOuter,
        bottomEnd = splitOuter
    )

    val materialShapes = Shapes(
        extraSmall = small,
        small = badge,
        medium = RoundedCornerShape(r(20f)),
        large = hero,
        extraLarge = RoundedCornerShape(r(36f))
    )

    return VittifyShapeTokens(
        micro = micro,
        xs = xs,
        small = small,
        medium = input,
        input = input,
        button = button,
        badge = badge,
        large = large,
        hero = hero,
        platter = platter,
        dialog = dialog,
        bottomSheet = bottomSheet,
        extraLarge = extraLarge,
        listTop = listTop,
        listMiddle = listMiddle,
        listBottom = listBottom,
        listSingle = large,
        splitLeft = splitLeft,
        splitRight = splitRight,
        materialShapes = materialShapes
    )
}
