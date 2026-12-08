package com.reddy.vittify.presentation.ui.features.settings.importwizard.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.data.backup.importwizard.ImportSubscriptionItem
import com.reddy.vittify.data.backup.importwizard.RangeSelectionTracker
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.features.settings.importwizard.components.SelectionActionBar
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter

@Composable
fun SubscriptionsPreviewStep(
    subscriptions: List<ImportSubscriptionItem>,
    rangeTracker: RangeSelectionTracker,
    onToggleSubscription: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onApplyRange: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val selectedCount = remember(subscriptions) { subscriptions.count { it.isSelected } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.standard, vertical = spacing.tight),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
            Text(
                text = "Preview Subscriptions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Select recurring subscriptions to import.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SelectionActionBar(
            totalCount = subscriptions.size,
            selectedCount = selectedCount,
            rangeTracker = rangeTracker,
            onSelectAll = onSelectAll,
            onDeselectAll = onDeselectAll,
            onApplyRange = onApplyRange
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
            contentPadding = PaddingValues(vertical = spacing.micro)
        ) {
            itemsIndexed(subscriptions, key = { index, sub -> "${index}_${sub.merchantName}" }) { index, subscription ->
                VittifyListItem(
                    position = ListItemPosition.from(index, subscriptions.size),
                    isHighlighted = subscription.isSelected,
                    onClick = { onToggleSubscription(index) },
                    leading = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            VittifyCheckbox(
                                checked = subscription.isSelected,
                                onCheckedChange = { onToggleSubscription(index) }
                            )
                            val context = LocalContext.current
                            val iconSpec = remember(subscription.merchantName, subscription.categoryName) {
                                IconProvider.getIconForTransaction(
                                    context = context,
                                    merchantName = subscription.merchantName,
                                    category = subscription.categoryName
                                ).toVittifyIconSpec()
                            }
                            VittifyCategoryBadge(
                                iconSpec = iconSpec,
                                tone = VittifyBadgeTone.PURPLE,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = sizes.categoryBadge
                            )
                        }
                    },
                    headline = {
                        Text(
                            text = subscription.merchantName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    supporting = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VittifyChip(
                                label = subscription.billingCycle,
                                selected = false,
                                variant = VittifyChipVariant.StatusTag,
                                compact = true
                            )
                            if (!subscription.categoryName.isNullOrBlank()) {
                                Text(
                                    text = subscription.categoryName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    trailing = {
                        Text(
                            text = CurrencyFormatter.formatCurrency(subscription.amount, subscription.currency),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                )
            }
        }
    }
}
