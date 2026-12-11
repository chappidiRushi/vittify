package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class VittifyStatItem(
    val label: String,
    val money: MoneyDisplay
)

/**
 * Hero summary platter for Net Worth / Monthly Total with optional delta chip and expandable breakdown.
 */
@Composable
fun VittifySummaryCard(
    title: String,
    heroAmount: MoneyDisplay,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    deltaLabel: String? = null,
    isExpanded: Boolean = false,
    isMasked: Boolean = false,
    onToggleExpand: (() -> Unit)? = null,
    headerTrailing: (@Composable () -> Unit)? = null,
    expandedContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val motion = VittifyTheme.motion

    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = motion.snappyFloatSpec,
        label = "summary_card_chevron"
    )

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        onClick = onToggleExpand
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                headerTrailing?.invoke()
                if (onToggleExpand != null) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse details" else "Expand details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(sizes.iconMd)
                            .rotate(rotation)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(spacing.tight))

        VittifyHeroBalanceText(
            money = heroAmount,
            isMasked = isMasked
        )

        if (!subtitle.isNullOrBlank() || !deltaLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(spacing.tight))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                if (!deltaLabel.isNullOrBlank()) {
                    VittifyChip(
                        label = deltaLabel,
                        variant = VittifyChipVariant.StatusTag,
                        accentColor = VittifyTheme.colors.colorForTone(
                            heroAmount.tone,
                            MaterialTheme.colorScheme.primary
                        )
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (expandedContent != null) {
            AnimatedVisibility(
                visible = isExpanded,
                enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(spacing.standard))
                    VittifyHorizontalDivider()
                    Spacer(modifier = Modifier.height(spacing.standard))
                    expandedContent()
                }
            }
        }
    }
}

/**
 * Horizontal multi-stat platter strip (e.g., Income / Expenses / Net) replacing TransactionTotalsCard.
 */
@Composable
fun VittifyStatStrip(
    stats: ImmutableList<VittifyStatItem>,
    modifier: Modifier = Modifier,
    isMasked: Boolean = false,
    wrappedInPlatter: Boolean = true
) {
    if (stats.isEmpty()) return

    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            stats.forEachIndexed { index, stat ->
                val tileShape = when {
                    stats.size == 1 -> shapes.input
                    index == 0 -> shapes.splitLeft
                    index == stats.lastIndex -> shapes.splitRight
                    else -> shapes.xs
                }
                VittifySurface(
                    modifier = Modifier.weight(1f),
                    shape = tileShape,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowTier = VittifyShadowTier.Subtle
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = spacing.tight, vertical = spacing.tight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.hairline)
                    ) {
                        Text(
                            text = stat.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        VittifyMoneyText(
                            money = stat.money,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            isMasked = isMasked
                        )
                    }
                }
            }
        }
    }

    if (wrappedInPlatter) {
        VittifyPlatter(
            modifier = modifier,
            shape = shapes.hero,
            containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.compact)
        ) {
            rowContent()
        }
    } else {
        androidx.compose.foundation.layout.Box(modifier = modifier.fillMaxWidth()) {
            rowContent()
        }
    }
}
