package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.Dp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
fun VittifyHorizontalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = VittifyTheme.sizes.dividerThickness,
    color: Color = VittifyTheme.dividerColor()
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = thickness,
        color = color
    )
}

@Composable
fun VittifyDashedDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = VittifyTheme.sizes.dividerThickness,
    dashLength: Dp = VittifyTheme.sizes.dashLength,
    gapLength: Dp = VittifyTheme.sizes.dashGap,
    color: Color = VittifyTheme.dividerColor()
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
    ) {
        val dashPx = dashLength.toPx()
        val gapPx = gapLength.toPx()
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = thickness.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, gapPx), 0f)
        )
    }
}
