package com.reddy.vittify.presentation.ui.components.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Immutable
data class VittifyChartPoint(
    val timestamp: LocalDateTime,
    val value: BigDecimal
)

/**
 * Tokenized smooth spline balance chart consuming [VittifyTheme] tokens exclusively.
 */
@Composable
fun VittifyBalanceChart(
    points: ImmutableList<VittifyChartPoint>,
    currencyCode: String,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary
) {
    if (points.isEmpty()) return

    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    val dividerColor = VittifyTheme.dividerColor()

    val sorted = remember(points) { points.sortedBy { it.timestamp } }
    val (minVal, maxVal) = remember(sorted) {
        val rawMin = sorted.minOf { it.value }
        val rawMax = sorted.maxOf { it.value }
        val span = (rawMax - rawMin).takeIf { it > BigDecimal.ZERO } ?: BigDecimal.ONE
        val pad = span * BigDecimal("0.1")
        (rawMin - pad) to (rawMax + pad)
    }

    val minDisplay = remember(minVal, currencyCode) {
        MoneyFormatter.format(minVal, currencyCode, FinancialTone.NEUTRAL)
    }
    val maxDisplay = remember(maxVal, currencyCode) {
        MoneyFormatter.format(maxVal, currencyCode, FinancialTone.NEUTRAL)
    }

    val progress = remember { Animatable(if (motion.reducedMotion) 1f else 0f) }
    LaunchedEffect(sorted, motion.reducedMotion) {
        if (motion.reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = motion.slowDurationMs)
            )
        }
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d") }
    val startLabel = sorted.first().timestamp.format(dateFormatter)
    val endLabel = sorted.last().timestamp.format(dateFormatter)

    VittifyPlatter(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.chartHeight)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = maxDisplay.formattedFull,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$startLabel – $endLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(spacing.tight))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val range = (maxVal - minVal).toFloat().coerceAtLeast(1f)
            val stepX = if (sorted.size > 1) size.width / (sorted.size - 1) else size.width

            // Baseline reference gridlines
            val dashEffect = PathEffect.dashPathEffect(
                floatArrayOf(sizes.dashLength.toPx(), sizes.dashGap.toPx()),
                0f
            )
            drawLine(
                color = dividerColor,
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = sizes.dividerThickness.toPx(),
                pathEffect = dashEffect
            )

            val coords = sorted.mapIndexed { index, pt ->
                val x = if (sorted.size > 1) index * stepX else size.width / 2f
                val normalized = ((pt.value - minVal).toFloat() / range).coerceIn(0f, 1f)
                val y = size.height - (normalized * size.height)
                Offset(x, y)
            }

            val linePath = Path().apply {
                coords.forEachIndexed { idx, offset ->
                    if (idx == 0) {
                        moveTo(offset.x, offset.y)
                    } else {
                        val prev = coords[idx - 1]
                        val midX = (prev.x + offset.x) / 2f
                        cubicTo(midX, prev.y, midX, offset.y, offset.x, offset.y)
                    }
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }

            clipRect(right = size.width * progress.value) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = alpha.badgeContainer),
                            Color.Transparent
                        )
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(
                        width = sizes.chartStrokeWidth.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            if (progress.value >= 0.99f && coords.isNotEmpty()) {
                drawCircle(
                    color = lineColor,
                    radius = sizes.chartDotRadius.toPx(),
                    center = coords.last()
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.micro))

        Text(
            text = minDisplay.formattedFull,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Tokenized spending activity heatmap using [VittifyTheme] cell sizes and semantic colors.
 */
@Composable
fun VittifyHeatmap(
    countsByDate: ImmutableMap<LocalDate, Int>,
    modifier: Modifier = Modifier,
    weeksToShow: Int = 20,
    endDate: LocalDate = LocalDate.now(),
    baseColor: Color = MaterialTheme.colorScheme.primary
) {
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha

    val startDate = remember(endDate, weeksToShow) {
        endDate.minusWeeks((weeksToShow - 1).toLong()).with(DayOfWeek.MONDAY)
    }
    val maxCount = remember(countsByDate) {
        (countsByDate.values.maxOrNull() ?: 1).coerceAtLeast(1)
    }
    val scrollState = rememberScrollState()

    LaunchedEffect(weeksToShow) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    VittifyPlatter(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(sizes.heatmapCellGap)
        ) {
            for (week in 0 until weeksToShow) {
                val weekStart = startDate.plusWeeks(week.toLong())
                Column(verticalArrangement = Arrangement.spacedBy(sizes.heatmapCellGap)) {
                    for (dayOffset in 0 until 7) {
                        val date = weekStart.plusDays(dayOffset.toLong())
                        val count = if (date.isAfter(endDate)) 0 else (countsByDate[date] ?: 0)
                        val intensity = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                        val cellColor = when {
                            date.isAfter(endDate) -> Color.Transparent
                            count == 0 -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha.disabled)
                            intensity < 0.34f -> baseColor.copy(alpha = 0.35f)
                            intensity < 0.67f -> baseColor.copy(alpha = 0.65f)
                            else -> baseColor
                        }
                        Box(
                            modifier = Modifier
                                .size(sizes.heatmapCellSize)
                                .clip(shapes.micro)
                                .background(cellColor)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(spacing.tight))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Less",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.size(spacing.tight))
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha.disabled),
                baseColor.copy(alpha = 0.35f),
                baseColor.copy(alpha = 0.65f),
                baseColor
            ).forEach { swatchColor ->
                Box(
                    modifier = Modifier
                        .size(sizes.heatmapCellSize)
                        .clip(shapes.micro)
                        .background(swatchColor)
                )
                Spacer(modifier = Modifier.size(sizes.heatmapCellGap))
            }
            Text(
                text = "More",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
