package com.reddy.vittify.presentation.ui.components.feedback

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
fun rememberVittifyShimmerBrush(): Brush {
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha.disabled)

    if (motion.reducedMotion) {
        return SolidColor(baseColor)
    }

    val highlightColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha.mutedText)
    val transition = rememberInfiniteTransition(label = "vittify_shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = -300f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = motion.shimmerDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vittify_shimmer_translate"
    )

    return Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim - 300f, translateAnim - 300f),
        end = Offset(translateAnim, translateAnim)
    )
}

@Composable
fun VittifySkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = VittifyTheme.shapes.pill,
    brush: Brush = rememberVittifyShimmerBrush()
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun VittifyTransactionRowSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberVittifyShimmerBrush()
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.standard, vertical = spacing.tight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        VittifySkeletonBox(
            modifier = Modifier.size(sizes.categoryBadge),
            shape = shapes.input,
            brush = brush
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            VittifySkeletonBox(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(sizes.skeletonLineMd),
                brush = brush
            )
            VittifySkeletonBox(
                modifier = Modifier
                    .fillMaxWidth(0.35f)
                    .height(sizes.skeletonLineSm),
                brush = brush
            )
        }
        VittifySkeletonBox(
            modifier = Modifier
                .width(sizes.skeletonWidthSm)
                .height(sizes.skeletonLineMd),
            brush = brush
        )
    }
}

@Composable
fun VittifyTransactionPlatterSkeleton(
    modifier: Modifier = Modifier,
    count: Int = 3
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val safeCount = count.coerceAtLeast(1)
    val sharedBrush = rememberVittifyShimmerBrush()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
    ) {
        repeat(safeCount) { index ->
            val shape = shapes.forListPosition(ListItemPosition.from(index, safeCount))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                color = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow),
                border = VittifyTheme.platterBorder()
            ) {
                VittifyTransactionRowSkeleton(brush = sharedBrush)
            }
        }
    }
}

@Composable
fun VittifyAccountCardSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberVittifyShimmerBrush()
) {
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing

    Surface(
        modifier = modifier
            .width(sizes.carouselCardWidth)
            .height(sizes.carouselCardHeight),
        shape = shapes.hero,
        color = VittifyTheme.platterColor(),
        border = VittifyTheme.platterBorder()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.standard),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifySkeletonBox(
                    modifier = Modifier.size(sizes.avatarSm),
                    shape = shapes.input,
                    brush = brush
                )
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthSm)
                        .height(sizes.skeletonLineSm),
                    brush = brush
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthMd)
                        .height(sizes.skeletonLineSm),
                    brush = brush
                )
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthLg)
                        .height(sizes.skeletonLineLg),
                    brush = brush
                )
            }
        }
    }
}

@Composable
fun VittifyAccountCarouselSkeleton(
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sharedBrush = rememberVittifyShimmerBrush()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.scaledStandard),
        horizontalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        VittifyAccountCardSkeleton(modifier = Modifier.weight(1f), brush = sharedBrush)
        VittifyAccountCardSkeleton(modifier = Modifier.weight(1f), brush = sharedBrush)
    }
}

@Composable
fun VittifyTransactionTotalsSkeleton(
    modifier: Modifier = Modifier
) {
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val sharedBrush = rememberVittifyShimmerBrush()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.totalsSkeletonHeight),
        shape = shapes.hero,
        color = VittifyTheme.platterColor(),
        border = VittifyTheme.platterBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.standard),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    VittifySkeletonBox(modifier = Modifier.size(sizes.iconLg), brush = sharedBrush)
                    VittifySkeletonBox(
                        modifier = Modifier
                            .width(sizes.skeletonWidthSm)
                            .height(sizes.skeletonLineSm),
                        brush = sharedBrush
                    )
                    VittifySkeletonBox(
                        modifier = Modifier
                            .width(sizes.skeletonWidthMd)
                            .height(sizes.skeletonLineMd),
                        brush = sharedBrush
                    )
                }
            }
        }
    }
}

@Composable
fun VittifyDetailHeroSkeleton(
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val sharedBrush = rememberVittifyShimmerBrush()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shapes.hero,
            color = VittifyTheme.platterColor(),
            border = VittifyTheme.platterBorder()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.section),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifySkeletonBox(
                    modifier = Modifier.size(sizes.settingsBadge),
                    shape = shapes.badge,
                    brush = sharedBrush
                )
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthMd)
                        .height(sizes.skeletonLineMd),
                    brush = sharedBrush
                )
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthLg)
                        .height(sizes.skeletonLineLg),
                    brush = sharedBrush
                )
            }
        }
        VittifyTransactionPlatterSkeleton(count = 4)
    }
}

@Composable
fun VittifyChartCardSkeleton(
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val sharedBrush = rememberVittifyShimmerBrush()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.chartHeight),
        shape = shapes.hero,
        color = VittifyTheme.platterColor(),
        border = VittifyTheme.platterBorder()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.standard),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthMd)
                        .height(sizes.skeletonLineSm),
                    brush = sharedBrush
                )
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthSm)
                        .height(sizes.skeletonLineSm),
                    brush = sharedBrush
                )
            }
            VittifySkeletonBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sizes.totalsSkeletonHeight),
                shape = shapes.input,
                brush = sharedBrush
            )
        }
    }
}

@Composable
fun VittifyReceiptSkeleton(
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val sharedBrush = rememberVittifyShimmerBrush()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shapes.hero,
            color = VittifyTheme.platterColor(),
            border = VittifyTheme.platterBorder()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.section),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifySkeletonBox(
                    modifier = Modifier.size(sizes.settingsBadge),
                    shape = shapes.badge,
                    brush = sharedBrush
                )
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthMd)
                        .height(sizes.skeletonLineMd),
                    brush = sharedBrush
                )
                VittifySkeletonBox(
                    modifier = Modifier
                        .width(sizes.skeletonWidthLg)
                        .height(sizes.skeletonLineLg),
                    brush = sharedBrush
                )
                repeat(4) {
                    VittifySkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.skeletonLineMd),
                        shape = shapes.small,
                        brush = sharedBrush
                    )
                }
            }
        }
    }
}
