package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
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
    val utilizationProgress: Float? = null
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
    val isExceeded: Boolean
)

/**
 * Tokenized account/card platter replacing AccountCard and Onboarding LiveAccountPreviewCard.
 */
@Composable
fun VittifyAccountCard(
    model: AccountCardUiModel,
    modifier: Modifier = Modifier,
    isCompactCarouselTile: Boolean = true,
    isMasked: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    val cardModifier = if (isCompactCarouselTile) {
        modifier.width(sizes.carouselCardWidth)
    } else {
        modifier.fillMaxWidth()
    }

    VittifyPlatter(
        modifier = cardModifier,
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        onClick = onClick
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
                iconSize = sizes.iconMd
            )
            VittifyChip(
                label = model.accountTypeLabel,
                variant = VittifyChipVariant.StatusTag
            )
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
            if (model.creditLimit != null) {
                Spacer(modifier = Modifier.height(spacing.micro))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Credit limit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VittifyMoneyText(
                        money = model.creditLimit,
                        style = MaterialTheme.typography.labelSmall,
                        showDirection = false,
                        isMasked = isMasked,
                        colorOverride = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Tokenized budget card with threshold progress coloring and clear remaining amount.
 */
@Composable
fun VittifyBudgetCard(
    model: BudgetCardUiModel,
    modifier: Modifier = Modifier,
    isMasked: Boolean = false,
    onClick: (() -> Unit)? = null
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
            VittifyChip(
                label = if (model.isExceeded) "Over limit" else "${(model.progress * 100).toInt()}%",
                variant = VittifyChipVariant.StatusTag,
                accentColor = if (model.isExceeded) colors.expense else null
            )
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
