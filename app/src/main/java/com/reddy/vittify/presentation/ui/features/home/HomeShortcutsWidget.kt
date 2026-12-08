package com.reddy.vittify.presentation.ui.features.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyAdaptiveGrid
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ReceiptSearch
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList

private val SHORTCUT_SHAPES = listOf(
    VittifyBadgeShape.Squircle,
    VittifyBadgeShape.Clover,
    VittifyBadgeShape.Flower,
    VittifyBadgeShape.Scallop,
    VittifyBadgeShape.Pentagon,
    VittifyBadgeShape.TiltedOval
)

enum class HomeShortcutItem(
    val key: String,
    val title: String,
    val icon: ImageVector
) {
    PROFILE("PROFILE", "Profile", Icons.Rounded.Person),
    BACKUP_SYNC("BACKUP_SYNC", "Backup", Icons.Rounded.CloudUpload),
    ACCOUNTS("ACCOUNTS", "Accounts", Icons.Rounded.AccountBalance),
    CATEGORIES("CATEGORIES", "Categories", Icons.Rounded.Category),
    BUDGETS("BUDGETS", "Budgets", Icons.Rounded.AccountBalanceWallet),
    RULES("RULES", "Rules", Icons.AutoMirrored.Rounded.Rule),
    ANALYTICS("ANALYTICS", "Analytics", Icons.Rounded.BarChart),
    SMS("SMS", "SMS Rules", Icons.Rounded.Sms),
    REPORTS("REPORTS", "Reports", Icons.Rounded.Description),
    COUPLE("COUPLE", "Couple", Icons.Rounded.Favorite),
    SCAN_RECEIPT("SCAN_RECEIPT", "Scan Receipt", Iconax.ReceiptSearch)
}

@Composable
fun HomeShortcutsWidget(
    activeShortcuts: ImmutableSet<String>,
    onShortcutClick: (HomeShortcutItem) -> Unit,
    onUpdateShortcuts: (Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    var showCustomizeDialog by remember { mutableStateOf(false) }

    val enabledItems = remember(activeShortcuts) {
        HomeShortcutItem.entries.filter { activeShortcuts.contains(it.key) }.toImmutableList()
    }

    VittifyPlatter(
        modifier = modifier.padding(horizontal = spacing.scaledStandard),
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        VittifySectionHeader(
            title = "Quick Shortcuts",
            trailingContent = {
                VittifyIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "Customize Shortcuts",
                    variant = VittifyIconButtonVariant.Standard,
                    onClick = { showCustomizeDialog = true }
                )
            }
        )

        Spacer(modifier = Modifier.height(spacing.compact))

        if (enabledItems.isEmpty()) {
            Text(
                text = "No shortcuts selected. Tap options above to add.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = spacing.tight)
            )
        } else {
            VittifyAdaptiveGrid(
                items = enabledItems,
                compactColumns = 4,
                mediumColumns = 6,
                expandedColumns = 8
            ) { index, item ->
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.badge)
                        .vittifyPressScale(
                            interactionSource = interactionSource,
                            pressedScale = motion.cardPressScale,
                            reducedMotion = motion.reducedMotion
                        )
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = interactionSource, indication = null) {
                            haptic.click()
                            onShortcutClick(item)
                        }
                        .padding(vertical = spacing.micro)
                ) {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(item.icon),
                        tone = VittifyBadgeTone.BLUE,
                        badgeShape = SHORTCUT_SHAPES[index % SHORTCUT_SHAPES.size],
                        badgeSize = sizes.categoryBadge,
                        iconSize = sizes.iconMd,
                        contentDescription = item.title
                    )
                    Spacer(modifier = Modifier.height(spacing.tight))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showCustomizeDialog) {
        CustomizeShortcutsDialog(
            currentShortcuts = activeShortcuts,
            onDismiss = { showCustomizeDialog = false },
            onSave = { updated ->
                onUpdateShortcuts(updated)
                showCustomizeDialog = false
            }
        )
    }
}

@Composable
private fun CustomizeShortcutsDialog(
    currentShortcuts: ImmutableSet<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    var selectedKeys by remember(currentShortcuts) { mutableStateOf(currentShortcuts.toSet()) }
    val allEntries = remember { HomeShortcutItem.entries }

    VittifyDialog(
        title = "Customize Shortcuts",
        tone = VittifyDialogTone.Info,
        icon = Icons.Rounded.Tune,
        confirmLabel = stringResource(R.string.save),
        dismissLabel = stringResource(R.string.cancel),
        onDismiss = onDismiss,
        onConfirm = { onSave(selectedKeys) }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = sizes.chartHeight + sizes.topBarExpandedHeight),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
        ) {
            itemsIndexed(allEntries, key = { _, item -> item.key }) { index, item ->
                val isChecked = selectedKeys.contains(item.key)
                val position = when {
                    allEntries.size == 1 -> ListItemPosition.Single
                    index == 0 -> ListItemPosition.Top
                    index == allEntries.lastIndex -> ListItemPosition.Bottom
                    else -> ListItemPosition.Middle
                }
                VittifyPreferenceSwitch(
                    title = item.title,
                    checked = isChecked,
                    onCheckedChange = { checked ->
                        selectedKeys = if (checked) selectedKeys + item.key else selectedKeys - item.key
                    },
                    iconSpec = VittifyIconSpec.Vector(item.icon),
                    badgeTone = VittifyBadgeTone.BLUE,
                    position = position
                )
            }
        }
    }
}
