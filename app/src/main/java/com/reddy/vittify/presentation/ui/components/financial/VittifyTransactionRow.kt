package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuList
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Immutable
enum class VittifyTransactionBadge {
    Split,
    Recurring,
    Partner,
    HasItems,
    HasAttachment
}

@Immutable
data class TransactionRowUiModel(
    val id: Long,
    val merchantName: String,
    val subtitle: String,
    val money: MoneyDisplay,
    val iconSpec: VittifyIconSpec,
    val badgeTone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL,
    val convertedMoney: MoneyDisplay? = null,
    val balanceAfter: MoneyDisplay? = null,
    val badges: ImmutableList<VittifyTransactionBadge> = persistentListOf(),
    val partnerLabel: String? = null
)

/**
 * Clean, stateless transaction row driven by [TransactionRowUiModel].
 * Supports selection mode, bidirectional swipe actions, and an accessible overflow menu fallback.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VittifyTransactionRow(
    model: TransactionRowUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    position: ListItemPosition? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    isAmountMasked: Boolean = false,
    onSelectionToggle: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onHardDelete: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val colors = VittifyTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    val hasOverflowActions = !isSelectionMode && (onDuplicate != null || onDelete != null || onHardDelete != null || onReport != null)
    val resolvedShape = position?.let { shapes.forListPosition(it) } ?: shapes.platter
    val swipeDeleteAction = onDelete ?: onHardDelete

    VittifySwipeableRow(
        modifier = modifier.fillMaxWidth(),
        enabled = !isSelectionMode && (swipeDeleteAction != null || onDuplicate != null),
        shape = resolvedShape,
        onSwipeLeftDelete = swipeDeleteAction,
        onSwipeRightAction = onDuplicate,
        swipeLeftLabel = "Delete",
        swipeLeftIcon = Icons.Rounded.DeleteOutline,
        swipeRightLabel = "Duplicate",
        swipeRightIcon = Icons.Rounded.ContentCopy,
        tapToExecute = true
    ) {
        VittifyListItem(
            position = position,
            selected = isSelected,
            contentPadding = if (hasOverflowActions) {
                PaddingValues(
                    start = spacing.scaledStandard,
                    end = spacing.micro,
                    top = spacing.scaledCompact,
                    bottom = spacing.scaledCompact
                )
            } else {
                null
            },
            onClick = {
                if (isSelectionMode && onSelectionToggle != null) {
                    onSelectionToggle()
                } else {
                    onClick()
                }
            },
            onLongClick = onLongClick ?: onSelectionToggle,
            leading = {
                if (isSelectionMode) {
                    VittifyCheckbox(
                        checked = isSelected,
                        onCheckedChange = { onSelectionToggle?.invoke() }
                    )
                } else {
                    VittifyCategoryBadge(
                        iconSpec = model.iconSpec,
                        tone = model.badgeTone,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.categoryBadge,
                        iconSize = sizes.iconLg
                    )
                }
            },
            headline = {
                Text(
                    text = model.merchantName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            supporting = if (model.subtitle.isNotBlank() || model.badges.isNotEmpty()) {
                {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                        if (model.subtitle.isNotBlank()) {
                            Text(
                                text = model.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (model.badges.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                                verticalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                model.badges.forEach { badge ->
                                    val (label, icon, accent) = when (badge) {
                                        VittifyTransactionBadge.Split -> Triple("Split", Icons.AutoMirrored.Rounded.CallSplit, colors.transfer)
                                        VittifyTransactionBadge.Recurring -> Triple("Recurring", Icons.Rounded.Autorenew, colors.investment)
                                        VittifyTransactionBadge.Partner -> Triple(model.partnerLabel ?: "Partner", Icons.Rounded.Favorite, MaterialTheme.colorScheme.tertiary)
                                        VittifyTransactionBadge.HasItems -> Triple("Items", Icons.AutoMirrored.Rounded.ReceiptLong, null)
                                        VittifyTransactionBadge.HasAttachment -> Triple("Receipt", Icons.Rounded.AttachFile, null)
                                    }
                                    VittifyChip(
                                        label = label,
                                        variant = VittifyChipVariant.StatusTag,
                                        leadingIcon = icon,
                                        accentColor = accent
                                    )
                                }
                            }
                        }
                    }
                }
            } else null,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(spacing.hairline)
                    ) {
                        VittifyMoneyText(
                            money = model.money,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            isMasked = isAmountMasked
                        )
                        if (model.convertedMoney != null) {
                            VittifyMoneyText(
                                money = model.convertedMoney,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Normal,
                                showDirection = false,
                                isMasked = isAmountMasked,
                                colorOverride = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (model.balanceAfter != null) {
                            VittifyMoneyText(
                                money = model.balanceAfter,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Normal,
                                showDirection = false,
                                isMasked = isAmountMasked,
                                colorOverride = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (hasOverflowActions) {
                        Box {
                            VittifyIconButton(
                                icon = Icons.Rounded.MoreVert,
                                contentDescription = "More actions for ${model.merchantName}",
                                variant = VittifyIconButtonVariant.Standard,
                                compactWidth = true,
                                iconSizeOverride = sizes.iconMd,
                                onClick = { menuExpanded = true }
                            )
                            VittifyDropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                val menuActions = remember(onDuplicate, onReport, onDelete, onHardDelete) {
                                    buildList {
                                        onDuplicate?.let {
                                            add(
                                                VittifyMenuAction(
                                                    text = "Duplicate",
                                                    icon = Icons.Rounded.ContentCopy,
                                                    onClick = it
                                                )
                                            )
                                        }
                                        onReport?.let {
                                            add(
                                                VittifyMenuAction(
                                                    text = "Report parsing issue",
                                                    icon = Icons.Rounded.ReportProblem,
                                                    onClick = it
                                                )
                                            )
                                        }
                                        onDelete?.let {
                                            add(
                                                VittifyMenuAction(
                                                    text = "Archive",
                                                    icon = Icons.Rounded.Archive,
                                                    onClick = it
                                                )
                                            )
                                        }
                                        onHardDelete?.let {
                                            add(
                                                VittifyMenuAction(
                                                    text = "Delete",
                                                    icon = Icons.Rounded.DeleteOutline,
                                                    isDestructive = true,
                                                    onClick = it
                                                )
                                            )
                                        }
                                    }.toImmutableList()
                                }
                                VittifyDropdownMenuList(
                                    actions = menuActions,
                                    onDismiss = { menuExpanded = false }
                                )
                            }
                        }
                    }
                }
            }
        )
    }
}
