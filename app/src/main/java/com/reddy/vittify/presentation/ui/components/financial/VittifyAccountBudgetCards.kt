package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    val accentColor: Color? = null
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
        onClick = if (onLongClick == null) onClick else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VittifyCategoryBadge(
                iconSpec = model.iconSpec,
                tone = model.badgeTone,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = sizes.avatarSm,
                iconSize = sizes.iconMd,
                containerColorOverride = model.accentColor?.copy(alpha = VittifyTheme.alpha.badgeContainer)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (model.isPrimary) {
                    VittifyChip(
                        label = "Primary",
                        variant = VittifyChipVariant.StatusTag,
                        leadingIcon = Icons.Rounded.Star,
                        accentColor = colors.income,
                        compact = true
                    )
                }
                if (model.isHidden) {
                    VittifyChip(
                        label = "Hidden",
                        variant = VittifyChipVariant.StatusTag,
                        leadingIcon = Icons.Rounded.VisibilityOff,
                        compact = true
                    )
                }
                VittifyChip(
                    label = model.accountTypeLabel,
                    variant = VittifyChipVariant.StatusTag,
                    compact = model.isPrimary || model.isHidden
                )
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
        }

        Spacer(modifier = Modifier.height(spacing.compact))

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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(spacing.compact))

        VittifyMoneyText(
            money = model.balance,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            showDirection = false,
            isMasked = isMasked
        )

        if (model.utilizationProgress != null) {
            Spacer(modifier = Modifier.height(spacing.tight))
            VittifyProgressBar(progress = model.utilizationProgress)
            if (model.availableCredit != null || model.creditLimit != null) {
                Spacer(modifier = Modifier.height(spacing.micro))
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

        if (footerContent != null) {
            Spacer(modifier = Modifier.height(spacing.compact))
            footerContent()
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
                VittifyChip(
                    label = if (model.isExceeded) "Over limit" else "${(model.progress * 100).toInt()}%",
                    variant = VittifyChipVariant.StatusTag,
                    accentColor = if (model.isExceeded) colors.expense else model.accentColor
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

        VittifyProgressBar(progress = model.progress)

        Spacer(modifier = Modifier.height(spacing.compact))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VittifyMoneyText(
                    money = model.spent,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    showDirection = false,
                    isMasked = isMasked
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (model.isExceeded) "Exceeded by" else "Remaining",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VittifyMoneyText(
                    money = model.remaining,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    showDirection = false,
                    isMasked = isMasked,
                    colorOverride = if (model.isExceeded) colors.expense else colors.income
                )
            }
        }
    }
}
