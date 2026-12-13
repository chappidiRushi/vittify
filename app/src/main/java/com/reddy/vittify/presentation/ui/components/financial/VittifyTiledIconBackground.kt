package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Diagonal tiled watermark background for bank/account cards, matching classic Vittify cards.
 * Respects reduced-motion preferences by pausing scroll animation.
 */
@Composable
fun VittifyTiledIconBackground(
    iconSpec: VittifyIconSpec,
    modifier: Modifier = Modifier,
    opacity: Float = 0.055f,
    iconSize: Dp = 56.dp,
    rotation: Float = -20f,
    animationDurationMillis: Int = 15000
) {
    val reducedMotion = VittifyTheme.motion.reducedMotion
    val scrollOffset = if (reducedMotion) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "VittifyTiledBackground")
        val animatedOffset by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(animationDurationMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "TiledScrollOffset"
        )
        animatedOffset
    }

    val fallbackTint = MaterialTheme.colorScheme.onSurfaceVariant
    val painter = when (iconSpec) {
        is VittifyIconSpec.Drawable -> painterResource(id = iconSpec.resId)
        is VittifyIconSpec.RemoteUri -> painterResource(id = iconSpec.fallbackResId)
        is VittifyIconSpec.Vector -> rememberVectorPainter(image = iconSpec.imageVector)
        is VittifyIconSpec.Monogram -> null
    } ?: return

    val isFullDrawable = iconSpec is VittifyIconSpec.Drawable
    val tintColor = when (iconSpec) {
        is VittifyIconSpec.Drawable -> if (iconSpec.preserveOriginalTint) Color.Unspecified else fallbackTint
        is VittifyIconSpec.Vector -> if (iconSpec.preserveOriginalTint) Color.Unspecified else fallbackTint
        else -> Color.Unspecified
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val sizePx = iconSize.toPx()
        val spacingPx = sizePx * 0.4f
        val step = sizePx + spacingPx
        val offsetY = scrollOffset * step

        val columns = (size.width / step).toInt() + 4
        val rows = (size.height / step).toInt() + 4

        rotate(rotation) {
            for (col in -2..columns) {
                for (row in -2..rows) {
                    val x = col * step
                    val y = (row * step) + offsetY

                    translate(left = x, top = y) {
                        val drawSize = if (isFullDrawable) sizePx else sizePx * 0.7f
                        val inset = if (isFullDrawable) 0f else (sizePx - drawSize) / 2f
                        translate(left = inset, top = inset) {
                            with(painter) {
                                draw(
                                    size = Size(drawSize, drawSize),
                                    alpha = opacity,
                                    colorFilter = if (tintColor != Color.Unspecified) {
                                        ColorFilter.tint(tintColor)
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
