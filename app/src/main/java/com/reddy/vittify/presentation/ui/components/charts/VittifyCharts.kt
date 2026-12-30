package com.reddy.vittify.presentation.ui.components.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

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
        if (rawMin.compareTo(rawMax) == 0) {
            when {
                rawMax > BigDecimal.ZERO -> BigDecimal.ZERO to rawMax.multiply(BigDecimal("1.2")).setScale(2, RoundingMode.HALF_UP)
                rawMax < BigDecimal.ZERO -> rawMax.multiply(BigDecimal("1.2")).setScale(2, RoundingMode.HALF_UP) to BigDecimal.ZERO
                else -> BigDecimal.ZERO to BigDecimal("100")
            }
        } else {
            val span = rawMax - rawMin
            val pad = span * BigDecimal("0.1")
            val paddedMin = if (rawMin >= BigDecimal.ZERO) {
                (rawMin - pad).coerceAtLeast(BigDecimal.ZERO)
            } else {
                rawMin - pad
            }
            paddedMin to (rawMax + pad)
        }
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
                text = if (sorted.size == 1 || startLabel == endLabel) startLabel else "$startLabel – $endLabel",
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
            val range = (maxVal - minVal).toFloat().coerceAtLeast(1e-6f)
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
 * Single-Canvas spending activity heatmap using [VittifyTheme] cell sizes and semantic colors.
 */
@Composable
fun VittifyHeatmap(
    countsByDate: ImmutableMap<LocalDate, Int>,
    modifier: Modifier = Modifier,
    weeksToShow: Int = 20,
    endDate: LocalDate = LocalDate.now(),
    baseColor: Color = MaterialTheme.colorScheme.primary,
    intensityByDate: ImmutableMap<LocalDate, Float>? = null
) {
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha
    val density = LocalDensity.current

    val safeWeeks = weeksToShow.coerceIn(1, 53)
    val startDate = remember(endDate, safeWeeks) {
        endDate.minusWeeks((safeWeeks - 1).toLong()).with(DayOfWeek.MONDAY)
    }
    val maxCount = remember(countsByDate) {
        (countsByDate.values.maxOrNull() ?: 1).coerceAtLeast(1)
    }
    val scrollState = rememberScrollState()

    LaunchedEffect(safeWeeks) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    val emptyCellColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha.disabled)
    val lowColor = baseColor.copy(alpha = 0.35f)
    val midColor = baseColor.copy(alpha = 0.65f)
    val cellStepDp = sizes.heatmapCellSize + sizes.heatmapCellGap
    val canvasWidthDp = cellStepDp * safeWeeks - sizes.heatmapCellGap
    val canvasHeightDp = cellStepDp * 7 - sizes.heatmapCellGap
    val cellCornerRadiusPx = with(density) { spacing.hairline.toPx() * 2f }

    VittifyPlatter(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
        ) {
            Canvas(
                modifier = Modifier
                    .width(canvasWidthDp)
                    .height(canvasHeightDp)
            ) {
                val cellPx = sizes.heatmapCellSize.toPx()
                val stepPx = cellStepDp.toPx()
                val corner = CornerRadius(cellCornerRadiusPx, cellCornerRadiusPx)
                val cellSize = Size(cellPx, cellPx)

                for (week in 0 until safeWeeks) {
                    val weekStart = startDate.plusWeeks(week.toLong())
                    val x = week * stepPx
                    for (dayOffset in 0 until 7) {
                        val date = weekStart.plusDays(dayOffset.toLong())
                        if (date.isAfter(endDate)) continue
                        val intensity = if (intensityByDate != null) {
                            (intensityByDate[date] ?: 0f).coerceIn(0f, 1f)
                        } else {
                            val count = countsByDate[date] ?: 0
                            (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                        }
                        val color = when {
                            intensity <= 0f -> emptyCellColor
                            intensity < 0.34f -> lowColor
                            intensity < 0.67f -> midColor
                            else -> baseColor
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(x, dayOffset * stepPx),
                            size = cellSize,
                            cornerRadius = corner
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
            listOf(emptyCellColor, lowColor, midColor, baseColor).forEach { swatchColor ->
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

@Immutable
data class VittifyChartBar(
    val label: String,
    val value: BigDecimal,
    val color: Color? = null
)

/**
 * Single-Canvas bar chart consuming [VittifyTheme] tokens cleanly without heavyweight third-party wrappers.
 */
@Composable
fun VittifyBarChart(
    bars: ImmutableList<VittifyChartBar>,
    currencyCode: String,
    modifier: Modifier = Modifier,
    defaultBarColor: Color = MaterialTheme.colorScheme.primary
) {
    if (bars.isEmpty()) return

    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val dividerColor = VittifyTheme.dividerColor()
    val colors = VittifyTheme.colors
    val rawMax = remember(bars) { bars.maxOfOrNull { it.value } ?: BigDecimal.ZERO }
    val rawMin = remember(bars) { bars.minOfOrNull { it.value } ?: BigDecimal.ZERO }
    val hasNegative = rawMin < BigDecimal.ZERO
    val maxVal = remember(rawMax, rawMin) {
        if (rawMax > BigDecimal.ZERO) rawMax else if (rawMin < BigDecimal.ZERO) BigDecimal.ZERO else BigDecimal.ONE
    }
    val minVal = remember(rawMin) {
        if (rawMin < BigDecimal.ZERO) rawMin else BigDecimal.ZERO
    }
    val maxDisplay = remember(maxVal, currencyCode) {
        MoneyFormatter.format(maxVal, currencyCode, FinancialTone.NEUTRAL)
    }
    val minDisplay = remember(minVal, currencyCode) {
        MoneyFormatter.format(minVal, currencyCode, FinancialTone.NEUTRAL)
    }

    val progress = remember { Animatable(if (motion.reducedMotion) 1f else 0f) }
    LaunchedEffect(bars, motion.reducedMotion) {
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

    val needsScroll = bars.size > 9
    val scrollState = rememberScrollState()
    LaunchedEffect(bars.size) {
        if (needsScroll) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    val contentWidth = if (needsScroll) {
        (sizes.barWidth + sizes.barSpacing) * bars.size
    } else null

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
            if (bars.size > 1) {
                Text(
                    text = "${bars.first().label} – ${bars.last().label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.tight))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .then(if (needsScroll) Modifier.horizontalScroll(scrollState) else Modifier)
        ) {
            val rowWidthModifier = if (contentWidth != null) {
                Modifier.width(contentWidth)
            } else {
                Modifier.fillMaxWidth()
            }

            Canvas(
                modifier = rowWidthModifier
                    .weight(1f)
            ) {
                val dashEffect = PathEffect.dashPathEffect(
                    floatArrayOf(sizes.dashLength.toPx(), sizes.dashGap.toPx()),
                    0f
                )
                val span = (maxVal - minVal).toFloat().coerceAtLeast(1e-6f)
                val zeroY = ((maxVal.toFloat() - 0f) / span).coerceIn(0f, 1f) * size.height
                drawLine(
                    color = dividerColor,
                    start = Offset(0f, if (hasNegative) zeroY else size.height * 0.5f),
                    end = Offset(size.width, if (hasNegative) zeroY else size.height * 0.5f),
                    strokeWidth = sizes.dividerThickness.toPx(),
                    pathEffect = dashEffect
                )

                val slotWidth = size.width / bars.size.coerceAtLeast(1)
                val barW = minOf(sizes.barWidth.toPx(), slotWidth * 0.65f)
                val cornerPx = (barW * 0.28f).coerceAtLeast(4f)
                val corner = CornerRadius(cornerPx, cornerPx)

                bars.forEachIndexed { index, bar ->
                    val valFloat = bar.value.toFloat()
                    if (valFloat != 0f) {
                        val rawHeight = (kotlin.math.abs(valFloat) / span) * size.height * progress.value
                        val barHeight = rawHeight.coerceAtLeast(cornerPx).coerceAtMost(size.height)
                        val left = index * slotWidth + (slotWidth - barW) / 2f
                        val isNeg = valFloat < 0f
                        val topY = if (isNeg) {
                            zeroY.coerceAtMost(size.height - barHeight)
                        } else {
                            (zeroY - barHeight).coerceAtLeast(0f)
                        }
                        val resolvedColor = bar.color ?: if (hasNegative) {
                            if (isNeg) colors.expense else colors.income
                        } else {
                            defaultBarColor
                        }
                        drawRoundRect(
                            color = resolvedColor,
                            topLeft = Offset(left, topY),
                            size = Size(barW, barHeight),
                            cornerRadius = corner
                        )
                    }
                }
            }

            if (hasNegative) {
                Text(
                    text = minDisplay.formattedFull,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(spacing.micro))

            Row(
                modifier = rowWidthModifier,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val labelStep = if (!needsScroll && bars.size > 7) 2 else 1
                bars.forEachIndexed { idx, bar ->
                    val showLabel = idx % labelStep == 0 || idx == bars.lastIndex
                    Text(
                        text = if (showLabel) bar.label else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = if (contentWidth != null) {
                            Modifier.width(sizes.barWidth + sizes.barSpacing)
                        } else {
                            Modifier.weight(1f)
                        }
                    )
                }
            }
        }
    }
}

@Immutable
data class VittifyChartSlice(
    val id: String,
    val label: String,
    val formattedAmount: String,
    val percentage: Float,
    val color: Color,
    val iconSpec: VittifyIconSpec? = null
)

/**
 * Pure-Canvas Donut breakdown chart with interactive slice highlight and compact legend rows.
 */
@Composable
fun VittifyDonutChart(
    slices: ImmutableList<VittifyChartSlice>,
    totalFormatted: String,
    totalLabel: String,
    modifier: Modifier = Modifier,
    onSliceClick: ((VittifyChartSlice) -> Unit)? = null
) {
    if (slices.isEmpty()) return

    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    var selectedId by remember(slices) { mutableStateOf<String?>(null) }

    val progress = remember { Animatable(if (motion.reducedMotion) 1f else 0f) }
    LaunchedEffect(slices, motion.reducedMotion) {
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

    val activeSlice = remember(slices, selectedId) {
        slices.firstOrNull { it.id == selectedId }
    }

    VittifyPlatter(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = spacing.tight),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(sizes.donutChartSize),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = sizes.donutStrokeWidth.toPx()
                    val selectedExtra = strokePx * 0.2f
                    val inset = strokePx / 2f + selectedExtra
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)
                    val totalPct = slices.sumOf { it.percentage.toDouble() }.toFloat().coerceAtLeast(1f)
                    var startAngle = -90f
                    val sweepScale = progress.value

                    slices.forEach { slice ->
                        val fullSweep = (slice.percentage / totalPct) * 360f
                        val gap = if (slices.size > 1 && fullSweep > 6f) 2.5f else 0f
                        val sweep = (fullSweep - gap).coerceAtLeast(0.5f) * sweepScale
                        val isSelected = selectedId == slice.id
                        drawArc(
                            color = slice.color.copy(alpha = if (selectedId == null || isSelected) 1f else 0.45f),
                            startAngle = startAngle + gap / 2f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(
                                width = if (isSelected) strokePx + selectedExtra else strokePx,
                                cap = StrokeCap.Round
                            )
                        )
                        startAngle += fullSweep
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.hairline),
                    modifier = Modifier.padding(horizontal = spacing.standard)
                ) {
                    Text(
                        text = activeSlice?.label ?: totalLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeSlice?.formattedAmount ?: totalFormatted,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeSlice != null) {
                        Text(
                            text = "${activeSlice.percentage.roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = activeSlice.color,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        VittifyHorizontalDivider()
        Spacer(modifier = Modifier.height(spacing.tight))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            slices.forEach { slice ->
                val isSelected = selectedId == slice.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.small)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent
                        )
                        .clickable {
                            if (selectedId == slice.id) {
                                onSliceClick?.invoke(slice)
                            } else {
                                selectedId = slice.id
                            }
                        }
                        .padding(horizontal = spacing.tight, vertical = spacing.tight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    if (slice.iconSpec != null) {
                        VittifyCategoryBadge(
                            iconSpec = slice.iconSpec,
                            containerColorOverride = slice.color.copy(alpha = 0.16f),
                            badgeSize = sizes.iconXl,
                            iconSize = sizes.iconSm
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(sizes.legendDotSize)
                                .clip(shapes.pill)
                                .background(slice.color)
                        )
                    }
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${slice.percentage.roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = slice.formattedAmount,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
