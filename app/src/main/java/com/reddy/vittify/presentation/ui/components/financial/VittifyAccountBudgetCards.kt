package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.charts.VittifyProgressBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Immutable
data class AccountCardUiModel(
    val id: String,
    val bankName: String,
    val accountMask: String,
    val accountTypeLabel: String,
    val balance: MoneyDisplay,
    val iconSpec: VittifyIconSpec,
    val badgeTone: VittifyBadgeTone = VittifyBadgeTone.BLUE,
    val creditLimit: MoneyDisplay? = null,
    val availableCredit: MoneyDisplay? = null,
    val utilizationProgress: Float? = null,
    val isPrimary: Boolean = false,
    val isHidden: Boolean = false,
    val isCreditCard: Boolean = false,
    val isWallet: Boolean = false,
    val accentColor: Color? = null
)

@Immutable
data class BudgetCardUiModel(
    val id: Long,
    val name: String,
    val periodLabel: String,
    val spent: MoneyDisplay,
    val limit: MoneyDisplay,
    val remaining: MoneyDisplay,
    val progress: Float,
    val isExceeded: Boolean,
    val accentColor: Color? = null,
    val isSavings: Boolean = false
)

/**
 * Tokenized account/card platter replacing AccountCard and Onboarding LiveAccountPreviewCard.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VittifyAccountCard(
    model: AccountCardUiModel,
    modifier: Modifier = Modifier,
    isCompactCarouselTile: Boolean = true,
    isMasked: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    moreContentDescription: String = "Account options",
    footerContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val colors = VittifyTheme.colors

    val baseModifier = if (isCompactCarouselTile) {
        modifier.width(sizes.carouselCardWidth)
    } else {
        modifier.fillMaxWidth()
    }
    val interactiveModifier = if (onLongClick != null) {
        baseModifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick
        )
    } else {
        baseModifier
    }

    VittifyPlatter(
        modifier = interactiveModifier,
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(
            if (model.isHidden) MaterialTheme.colorScheme.surfaceContainerLow
            else MaterialTheme.colorScheme.surfaceContainer
        ),
        contentPadding = PaddingValues(spacing.none),
        onClick = if (onLongClick == null) onClick else null
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            VittifyTiledIconBackground(
                iconSpec = model.iconSpec,
                modifier = Modifier.matchParentSize(),
                opacity = 0.055f,
                iconSize = if (isCompactCarouselTile) sizes.avatarMd else sizes.fabSize
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Row: Balance / Outstanding label on left, "..." / Hidden badge on right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = spacing.standard,
                            end = if (onMoreClick != null) spacing.tight else spacing.standard,
                            top = spacing.compact
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        Text(
                            text = model.accountTypeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (model.isHidden) {
                            VittifyChip(
                                label = "Hidden",
                                variant = VittifyChipVariant.StatusTag,
                                leadingIcon = Icons.Rounded.VisibilityOff,
                                compact = true
                            )
                        }
                    }
                    if (onMoreClick != null) {
                        VittifyIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = moreContentDescription,
                            onClick = onMoreClick,
                            variant = VittifyIconButtonVariant.Tonal,
                            compactWidth = true
                        )
                    }
                }

                // Hero Balance
                VittifyMoneyText(
                    money = model.balance,
                    style = if (isCompactCarouselTile) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    showDirection = false,
                    isMasked = isMasked,
                    modifier = Modifier.padding(
                        horizontal = spacing.standard,
                        vertical = spacing.micro
                    )
                )

                // Bottom Bank Info
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.standard, vertical = spacing.compact)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = spacing.tight)
                            ) {
                                Text(
                                    text = model.bankName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (model.accountMask.isNotBlank()) {
                                    Text(
                                        text = model.accountMask,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = VittifyTheme.alpha.mutedText),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (model.isPrimary) {
                                    Surface(
                                        shape = shapes.pill,
                                        color = colors.warning.copy(alpha = VittifyTheme.alpha.badgeContainer),
                                        border = BorderStroke(
                                            sizes.borderThin,
                                            colors.warning.copy(alpha = VittifyTheme.alpha.hairlineDivider)
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Primary account",
                                            tint = colors.warning,
                                            modifier = Modifier
                                                .padding(spacing.micro)
                                                .size(sizes.iconXs)
                                        )
                                    }
                                }

                                val badgeSize = if (isCompactCarouselTile) sizes.avatarSm else sizes.avatarMd
                                val iconSize = if (isCompactCarouselTile) sizes.iconMd else sizes.iconLg
                                val badgeContentTint = model.accentColor?.let {
                                    if (it.luminance() > 0.5f) MaterialTheme.colorScheme.scrim
                                    else MaterialTheme.colorScheme.onPrimary
                                }
                                val isFullBleedDrawable = model.iconSpec is VittifyIconSpec.Drawable && model.iconSpec.fillContainer
                                Box(
                                    modifier = if (isFullBleedDrawable && model.accentColor != null) {
                                        Modifier.border(
                                            BorderStroke(sizes.borderSelected, model.accentColor),
                                            VittifyBadgeShape.Circle.toComposeShape()
                                        )
                                    } else {
                                        Modifier
                                    }
                                ) {
                                    VittifyCategoryBadge(
                                        iconSpec = model.iconSpec,
                                        tone = model.badgeTone,
                                        badgeShape = VittifyBadgeShape.Circle,
                                        badgeSize = badgeSize,
                                        iconSize = iconSize,
                                        containerColorOverride = model.accentColor,
                                        contentColorOverride = badgeContentTint
                                    )
                                }
                            }
                        }
                    }

                    if (model.utilizationProgress != null || footerContent != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = spacing.standard,
                                    end = spacing.standard,
                                    bottom = spacing.compact
                                ),
                            verticalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            if (model.utilizationProgress != null) {
                                VittifyProgressBar(progress = model.utilizationProgress)
                                if (model.availableCredit != null || model.creditLimit != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        if (model.availableCredit != null) {
                                            Column {
                                                Text(
                                                    text = "Available",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                VittifyMoneyText(
                                                    money = model.availableCredit,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    showDirection = false,
                                                    isMasked = isMasked
                                                )
                                            }
                                        }
                                        if (model.creditLimit != null) {
                                            Column(
                                                horizontalAlignment = if (model.availableCredit != null) Alignment.End else Alignment.Start
                                            ) {
                                                Text(
                                                    text = "Credit limit",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                VittifyMoneyText(
                                                    money = model.creditLimit,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    showDirection = false,
                                                    isMasked = isMasked,
                                                    colorOverride = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            footerContent?.invoke(this)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tokenized budget card with threshold progress coloring, optional history action, and clear remaining amount.
 */
@Composable
fun VittifyBudgetCard(
    model: BudgetCardUiModel,
    modifier: Modifier = Modifier,
    isMasked: Boolean = false,
    onClick: (() -> Unit)? = null,
    onHistoryClick: (() -> Unit)? = null,
    historyContentDescription: String = "Budget history"
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val colors = VittifyTheme.colors

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = model.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = model.periodLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val statusLabel = when {
                    model.isSavings && model.isExceeded -> "Goal reached"
                    model.isExceeded -> "Over limit"
                    else -> "${(model.progress * 100).toInt()}%"
                }
                val statusAccent = when {
                    model.isSavings && model.isExceeded -> colors.income
                    model.isExceeded -> colors.expense
                    else -> model.accentColor
                }
                VittifyChip(
                    label = statusLabel,
                    variant = VittifyChipVariant.StatusTag,
                    accentColor = statusAccent
                )
                if (onHistoryClick != null) {
                    VittifyIconButton(
                        icon = Icons.Rounded.History,
                        contentDescription = historyContentDescription,
                        onClick = onHistoryClick,
                        variant = VittifyIconButtonVariant.Tonal,
                        compactWidth = true
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(spacing.compact))

        VittifyProgressBar(
            progress = model.progress,
            useThresholdColors = !model.isSavings,
            fillColorOverride = if (model.isSavings) colors.income else null
        )

        Spacer(modifier = Modifier.height(spacing.compact))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (model.isSavings) "Saved" else "Spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                    verticalAlignment = Alignment.Bottom
                ) {
                    VittifyMoneyText(
                        money = model.spent,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        showDirection = false,
                        isMasked = isMasked
                    )
                    Text(
                        text = if (isMasked) "of ••••" else "of ${model.limit.formattedFull}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                val trailingLabel = when {
                    model.isSavings && model.isExceeded -> "Above goal by"
                    model.isSavings -> "To go"
                    model.isExceeded -> "Exceeded by"
                    else -> "Remaining"
                }
                val trailingColor = when {
                    model.isSavings -> colors.income
                    model.isExceeded -> colors.expense
                    else -> colors.income
                }
                Text(
                    text = trailingLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VittifyMoneyText(
                    money = model.remaining,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    showDirection = false,
                    isMasked = isMasked,
                    colorOverride = trailingColor
                )
            }
        }
    }
}
