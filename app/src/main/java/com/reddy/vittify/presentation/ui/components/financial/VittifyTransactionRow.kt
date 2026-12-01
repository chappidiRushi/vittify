package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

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
    onReport: (() -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val colors = VittifyTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    val hasOverflowActions = !isSelectionMode && (onDuplicate != null || onDelete != null || onReport != null)
    val resolvedShape = position?.let { shapes.forListPosition(it) } ?: shapes.platter

    VittifySwipeableRow(
        modifier = modifier.fillMaxWidth(),
        enabled = !isSelectionMode && (onDelete != null || onDuplicate != null),
        shape = resolvedShape,
        onSwipeLeftDelete = onDelete,
        onSwipeRightAction = onDuplicate
    ) {
        VittifyListItem(
            position = position,
            selected = isSelected,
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
                                onClick = { menuExpanded = true }
                            )
                            val border = VittifyTheme.platterBorder()
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                shape = shapes.platter,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .clip(shapes.platter)
                                    .then(if (border != null) Modifier.border(border, shapes.platter) else Modifier)
                            ) {
                                if (onDuplicate != null) {
                                    DropdownMenuItem(
                                        text = { Text("Duplicate") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onDuplicate()
                                        }
                                    )
                                }
                                if (onReport != null) {
                                    DropdownMenuItem(
                                        text = { Text("Report parsing issue") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.ReportProblem, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onReport()
                                        }
                                    )
                                }
                                if (onDelete != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Delete",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onDelete()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        )
    }
}
