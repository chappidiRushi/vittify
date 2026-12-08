package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuList
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

@Immutable
data class VittifyListGroup<G, K, T>(
    val id: G,
    val title: String,
    val items: ImmutableList<T>,
    val keyOf: (T) -> K,
    val subtitle: String? = null,
    val badgeText: String? = null
)

@Immutable
data class VittifyListAction(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
    val isDestructive: Boolean = false,
    val enabledWhenEmptySelection: Boolean = false
)

/**
 * Pure, immutable, JVM-testable state & reducer for reusable list selection, range selection,
 * select-all, deselect-all, invert, and group collapsing.
 */
@Immutable
data class VittifyListState<K>(
    val isSelectionMode: Boolean = false,
    val selectedKeys: ImmutableSet<K> = persistentSetOf(),
    val lastAnchorKey: K? = null,
    val collapsedGroupIds: ImmutableSet<Any> = persistentSetOf()
) {
    fun enterSelection(initialKey: K? = null): VittifyListState<K> = copy(
        isSelectionMode = true,
        selectedKeys = if (initialKey != null) (selectedKeys + initialKey).toImmutableSet() else selectedKeys,
        lastAnchorKey = initialKey ?: lastAnchorKey
    )

    fun exitSelection(): VittifyListState<K> = copy(
        isSelectionMode = false,
        selectedKeys = persistentSetOf(),
        lastAnchorKey = null
    )

    fun toggleItem(key: K, exitWhenEmpty: Boolean = false): VittifyListState<K> {
        val next = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
        val stillSelecting = if (exitWhenEmpty && next.isEmpty()) false else true
        return copy(
            isSelectionMode = stillSelecting,
            selectedKeys = next.toImmutableSet(),
            lastAnchorKey = if (key in next) key else lastAnchorKey
        )
    }

    fun selectAll(orderedKeys: List<K>): VittifyListState<K> = copy(
        isSelectionMode = true,
        selectedKeys = orderedKeys.toImmutableSet(),
        lastAnchorKey = orderedKeys.lastOrNull()
    )

    fun deselectAll(): VittifyListState<K> = copy(
        selectedKeys = persistentSetOf(),
        lastAnchorKey = null
    )

    fun invertSelection(orderedKeys: List<K>): VittifyListState<K> {
        val inverted = orderedKeys.filterNot { it in selectedKeys }.toImmutableSet()
        return copy(
            isSelectionMode = true,
            selectedKeys = inverted,
            lastAnchorKey = inverted.lastOrNull()
        )
    }

    /**
     * Fills the inclusive range between the earliest and latest currently selected keys in [orderedKeys].
     */
    fun selectRangeBetweenSelected(orderedKeys: List<K>): VittifyListState<K> {
        val indices = orderedKeys.mapIndexedNotNull { idx, key -> if (key in selectedKeys) idx else null }
        if (indices.size < 2) return this
        val start = indices.first()
        val end = indices.last()
        val rangeKeys = orderedKeys.subList(start, end + 1)
        return copy(
            isSelectionMode = true,
            selectedKeys = (selectedKeys + rangeKeys).toImmutableSet(),
            lastAnchorKey = orderedKeys[end]
        )
    }

    /**
     * Selects the inclusive slice from [lastAnchorKey] (or [fromKey]) to [targetKey] in [orderedKeys].
     */
    fun selectRangeTo(
        orderedKeys: List<K>,
        targetKey: K,
        fromKey: K? = lastAnchorKey
    ): VittifyListState<K> {
        val targetIndex = orderedKeys.indexOf(targetKey)
        if (targetIndex < 0) return this
        val anchorIndex = fromKey?.let { orderedKeys.indexOf(it) }?.takeIf { it >= 0 } ?: targetIndex
        val start = minOf(anchorIndex, targetIndex)
        val end = maxOf(anchorIndex, targetIndex)
        val rangeKeys = orderedKeys.subList(start, end + 1)
        return copy(
            isSelectionMode = true,
            selectedKeys = (selectedKeys + rangeKeys).toImmutableSet(),
            lastAnchorKey = targetKey
        )
    }

    fun toggleGroupSelection(groupKeys: List<K>): VittifyListState<K> {
        if (groupKeys.isEmpty()) return this
        val allInGroupSelected = groupKeys.all { it in selectedKeys }
        val next = if (allInGroupSelected) {
            selectedKeys - groupKeys.toSet()
        } else {
            selectedKeys + groupKeys
        }
        return copy(
            isSelectionMode = true,
            selectedKeys = next.toImmutableSet(),
            lastAnchorKey = if (allInGroupSelected) lastAnchorKey else groupKeys.last()
        )
    }

    fun canFillRange(orderedKeys: List<K>): Boolean {
        val indices = orderedKeys.mapIndexedNotNull { idx, key -> if (key in selectedKeys) idx else null }
        if (indices.size < 2) return false
        val start = indices.first()
        val end = indices.last()
        return (end - start + 1) > indices.size
    }

    fun toggleGroupCollapsed(groupId: Any): VittifyListState<K> {
        val next = if (groupId in collapsedGroupIds) {
            collapsedGroupIds - groupId
        } else {
            collapsedGroupIds + groupId
        }
        return copy(collapsedGroupIds = next.toImmutableSet())
    }

    fun collapseAll(groupIds: Collection<Any>): VittifyListState<K> = copy(
        collapsedGroupIds = groupIds.toImmutableSet()
    )

    fun expandAll(): VittifyListState<K> = copy(
        collapsedGroupIds = persistentSetOf()
    )
}

@Composable
fun <K> rememberVittifyListState(
    initial: VittifyListState<K> = VittifyListState()
): androidx.compose.runtime.MutableState<VittifyListState<K>> = remember { mutableStateOf(initial) }

/**
 * List-level contextual action bar providing Select All, Deselect All, Select Range,
 * Invert Selection, Collapse/Expand All, and custom actions.
 */
@Composable
fun <K> VittifyListActionBar(
    state: VittifyListState<K>,
    orderedKeys: List<K>,
    groupIds: List<Any>,
    onStateChange: (VittifyListState<K>) -> Unit,
    modifier: Modifier = Modifier,
    showCollapseControls: Boolean = groupIds.size > 1,
    alwaysShowControls: Boolean = false,
    customActions: ImmutableList<VittifyListAction> = persistentListOf(),
    onCustomAction: (action: VittifyListAction, selectedKeys: ImmutableSet<K>) -> Unit = { _, _ -> }
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val hasCollapsedGroups = state.collapsedGroupIds.isNotEmpty()
    val canFillRange = state.canFillRange(orderedKeys)
    val allSelected = orderedKeys.isNotEmpty() && state.selectedKeys.size == orderedKeys.size
    var overflowExpanded by remember { mutableStateOf(false) }

    val showBar = state.isSelectionMode || alwaysShowControls || (showCollapseControls && groupIds.isNotEmpty())

    AnimatedVisibility(
        visible = showBar,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        VittifySurface(
            modifier = Modifier.fillMaxWidth(),
            shape = shapes.platter,
            containerColor = if (state.isSelectionMode) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                Color.Transparent
            },
            border = if (state.isSelectionMode) VittifyTheme.platterBorder() else null,
            applyDefaultSpecularBorder = state.isSelectionMode
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (state.isSelectionMode) spacing.compact else spacing.micro,
                        vertical = if (state.isSelectionMode) spacing.tight else spacing.hairline
                    ),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.isSelectionMode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            VittifyIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Exit selection",
                                variant = VittifyIconButtonVariant.ClosePill,
                                onClick = { onStateChange(state.exitSelection()) }
                            )
                            Text(
                                text = "${state.selectedKeys.size} / ${orderedKeys.size} selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    } else {
                        Text(
                            text = "${orderedKeys.size} items",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = spacing.micro)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                    ) {
                        if (showCollapseControls && groupIds.isNotEmpty()) {
                            VittifyIconButton(
                                icon = if (hasCollapsedGroups) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess,
                                contentDescription = if (hasCollapsedGroups) "Expand all groups" else "Collapse all groups",
                                variant = VittifyIconButtonVariant.Tonal,
                                onClick = {
                                    val next = if (hasCollapsedGroups) {
                                        state.expandAll()
                                    } else {
                                        state.collapseAll(groupIds)
                                    }
                                    onStateChange(next)
                                }
                            )
                        }

                        if (!state.isSelectionMode) {
                            VittifyButton(
                                text = "Select",
                                onClick = { onStateChange(state.enterSelection()) },
                                variant = VittifyButtonVariant.Tonal,
                                size = VittifyButtonSize.Compact,
                                leadingIcon = Icons.Rounded.Checklist
                            )
                        } else if (customActions.isNotEmpty()) {
                            Box {
                                VittifyIconButton(
                                    icon = Icons.Rounded.MoreVert,
                                    contentDescription = "More list actions",
                                    variant = VittifyIconButtonVariant.Tonal,
                                    onClick = { overflowExpanded = true }
                                )
                                VittifyDropdownMenu(
                                    expanded = overflowExpanded,
                                    onDismissRequest = { overflowExpanded = false }
                                ) {
                                    val menuActions = remember(customActions, state.selectedKeys) {
                                        customActions.map { action ->
                                            VittifyMenuAction(
                                                text = action.label,
                                                icon = action.icon,
                                                enabled = state.selectedKeys.isNotEmpty() || action.enabledWhenEmptySelection,
                                                isDestructive = action.isDestructive,
                                                onClick = { onCustomAction(action, state.selectedKeys) }
                                            )
                                        }.toImmutableList()
                                    }
                                    VittifyDropdownMenuList(
                                        actions = menuActions,
                                        onDismiss = { overflowExpanded = false }
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.isSelectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VittifyChip(
                            label = if (allSelected) "All selected" else "Select all",
                            variant = VittifyChipVariant.Action,
                            selected = allSelected,
                            leadingIcon = Icons.Rounded.SelectAll,
                            onClick = { onStateChange(state.selectAll(orderedKeys)) }
                        )

                        if (state.selectedKeys.isNotEmpty()) {
                            VittifyChip(
                                label = "Deselect",
                                variant = VittifyChipVariant.Action,
                                leadingIcon = Icons.Rounded.Deselect,
                                onClick = { onStateChange(state.deselectAll()) }
                            )
                        }

                        if (canFillRange) {
                            VittifyChip(
                                label = "Select range",
                                variant = VittifyChipVariant.Action,
                                leadingIcon = Icons.Rounded.LinearScale,
                                accentColor = MaterialTheme.colorScheme.primary,
                                onClick = { onStateChange(state.selectRangeBetweenSelected(orderedKeys)) }
                            )
                        }

                        VittifyChip(
                            label = "Invert",
                            variant = VittifyChipVariant.Action,
                            leadingIcon = Icons.Rounded.SwapHoriz,
                            onClick = { onStateChange(state.invertSelection(orderedKeys)) }
                        )

                        customActions.take(2).forEach { action ->
                            val enabled = state.selectedKeys.isNotEmpty() || action.enabledWhenEmptySelection
                            if (enabled) {
                                VittifyChip(
                                    label = action.label,
                                    variant = VittifyChipVariant.Action,
                                    leadingIcon = action.icon,
                                    accentColor = if (action.isDestructive) MaterialTheme.colorScheme.error else null,
                                    onClick = { onCustomAction(action, state.selectedKeys) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable grouped, collapsible, multi-selectable list component with range selection,
 * select-all, deselect-all, invert, and custom list-level options.
 */
@Composable
fun <G : Any, K : Any, T> VittifySelectableList(
    groups: ImmutableList<VittifyListGroup<G, K, T>>,
    state: VittifyListState<K>,
    onStateChange: (VittifyListState<K>) -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    isScrollable: Boolean = false,
    collapsibleGroups: Boolean = true,
    alwaysShowToolbar: Boolean = false,
    showGroupHeaders: Boolean = groups.size > 1 || collapsibleGroups,
    customActions: ImmutableList<VittifyListAction> = persistentListOf(),
    onCustomAction: (action: VittifyListAction, selectedKeys: ImmutableSet<K>) -> Unit = { _, _ -> },
    contentPadding: PaddingValues = PaddingValues(VittifyTheme.spacing.none),
    lazyListState: LazyListState = rememberLazyListState(),
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    itemContentType: (T) -> Any? = { null },
    headerContent: (@Composable () -> Unit)? = null,
    footerContent: (@Composable () -> Unit)? = null,
    loadingContent: @Composable () -> Unit = {
        VittifyTransactionPlatterSkeleton(count = 4)
    },
    emptyContent: @Composable () -> Unit = {
        VittifyStateView(
            title = "Nothing here yet",
            message = "Matching items will appear here."
        )
    },
    itemContent: @Composable (
        item: T,
        key: K,
        position: ListItemPosition,
        isSelectionMode: Boolean,
        isSelected: Boolean,
        onToggleSelection: () -> Unit,
        onRangeSelect: () -> Unit
    ) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val orderedKeys = remember(groups) {
        groups.flatMap { group -> group.items.map(group.keyOf) }
    }
    val groupIds: List<Any> = remember(groups) { groups.map { it.id } }

    if (isLoading) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            loadingContent()
        }
        return
    }

    if (orderedKeys.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            emptyContent()
        }
        return
    }

    @Composable
    fun GroupTrailingContent(
        groupKeys: List<K>,
        allGroupSelected: Boolean,
        badgeText: String?
    ) {
        if (state.isSelectionMode) {
            VittifyChip(
                label = if (allGroupSelected) "Clear group" else "Select group",
                variant = VittifyChipVariant.Action,
                selected = allGroupSelected,
                onClick = { onStateChange(state.toggleGroupSelection(groupKeys)) }
            )
        } else if (!badgeText.isNullOrBlank()) {
            VittifyChip(
                label = badgeText,
                variant = VittifyChipVariant.StatusTag
            )
        }
    }

    if (isScrollable) {
        LazyColumn(
            state = lazyListState,
            flingBehavior = flingBehavior,
            modifier = modifier.fillMaxWidth(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
        ) {
            if (headerContent != null) {
                item(key = "__list_header_content__") {
                    Box(modifier = Modifier.padding(bottom = spacing.micro)) {
                        headerContent()
                    }
                }
            }

            item(key = "__list_action_bar__") {
                VittifyListActionBar(
                    state = state,
                    orderedKeys = orderedKeys,
                    groupIds = groupIds,
                    onStateChange = onStateChange,
                    showCollapseControls = collapsibleGroups && groups.size > 1,
                    alwaysShowControls = alwaysShowToolbar,
                    customActions = customActions,
                    onCustomAction = onCustomAction
                )
            }

            groups.forEach { group ->
                val isExpanded = !collapsibleGroups || group.id !in state.collapsedGroupIds

                if (showGroupHeaders) {
                    item(key = "__group_header_${group.id}__") {
                        val groupKeys = remember(state.isSelectionMode, group) {
                            if (state.isSelectionMode) group.items.map(group.keyOf) else emptyList()
                        }
                        val allGroupSelected = remember(state.isSelectionMode, state.selectedKeys, groupKeys) {
                            state.isSelectionMode &&
                                groupKeys.isNotEmpty() &&
                                groupKeys.all { it in state.selectedKeys }
                        }
                        if (collapsibleGroups) {
                            VittifyFoldableSectionHeader(
                                title = group.title,
                                subtitle = group.subtitle,
                                expanded = isExpanded,
                                onToggle = { onStateChange(state.toggleGroupCollapsed(group.id)) },
                                trailingContent = {
                                    GroupTrailingContent(
                                        groupKeys = groupKeys,
                                        allGroupSelected = allGroupSelected,
                                        badgeText = group.badgeText
                                    )
                                },
                                modifier = Modifier.padding(top = spacing.micro)
                            )
                        } else {
                            VittifySectionHeader(
                                title = group.title,
                                subtitle = group.subtitle,
                                trailingContent = {
                                    GroupTrailingContent(
                                        groupKeys = groupKeys,
                                        allGroupSelected = allGroupSelected,
                                        badgeText = group.badgeText
                                    )
                                },
                                modifier = Modifier.padding(top = spacing.micro)
                            )
                        }
                    }
                }

                if (isExpanded) {
                    itemsIndexed(
                        items = group.items,
                        key = { _, item -> group.keyOf(item) },
                        contentType = { _, item -> itemContentType(item) }
                    ) { index, item ->
                        val key = group.keyOf(item)
                        val position = ListItemPosition.from(index, group.items.size)
                        val isSelected = key in state.selectedKeys
                        itemContent(
                            item,
                            key,
                            position,
                            state.isSelectionMode,
                            isSelected,
                            { onStateChange(state.toggleItem(key)) },
                            { onStateChange(state.selectRangeTo(orderedKeys, targetKey = key)) }
                        )
                    }
                }
            }

            if (footerContent != null) {
                item(key = "__list_footer_content__") {
                    footerContent()
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            headerContent?.invoke()

            VittifyListActionBar(
                state = state,
                orderedKeys = orderedKeys,
                groupIds = groupIds,
                onStateChange = onStateChange,
                showCollapseControls = collapsibleGroups && groups.size > 1,
                alwaysShowControls = alwaysShowToolbar,
                customActions = customActions,
                onCustomAction = onCustomAction
            )

            groups.forEach { group ->
                val isExpanded = !collapsibleGroups || group.id !in state.collapsedGroupIds
                val groupKeys = group.items.map(group.keyOf)
                val allGroupSelected = groupKeys.isNotEmpty() && groupKeys.all { it in state.selectedKeys }

                val groupPlatterContent: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
                    ) {
                        group.items.forEachIndexed { index, item ->
                            val key = group.keyOf(item)
                            val position = ListItemPosition.from(index, group.items.size)
                            val isSelected = key in state.selectedKeys
                            itemContent(
                                item,
                                key,
                                position,
                                state.isSelectionMode,
                                isSelected,
                                { onStateChange(state.toggleItem(key)) },
                                { onStateChange(state.selectRangeTo(orderedKeys, targetKey = key)) }
                            )
                        }
                    }
                }

                if (showGroupHeaders && collapsibleGroups) {
                    VittifyFoldableSection(
                        title = group.title,
                        subtitle = group.subtitle,
                        expanded = isExpanded,
                        onToggle = { onStateChange(state.toggleGroupCollapsed(group.id)) },
                        trailingContent = {
                            GroupTrailingContent(
                                groupKeys = groupKeys,
                                allGroupSelected = allGroupSelected,
                                badgeText = group.badgeText
                            )
                        }
                    ) {
                        groupPlatterContent()
                    }
                } else if (showGroupHeaders) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        VittifySectionHeader(
                            title = group.title,
                            subtitle = group.subtitle,
                            trailingContent = {
                                GroupTrailingContent(
                                    groupKeys = groupKeys,
                                    allGroupSelected = allGroupSelected,
                                    badgeText = group.badgeText
                                )
                            }
                        )
                        groupPlatterContent()
                    }
                } else {
                    groupPlatterContent()
                }
            }

            footerContent?.invoke()
            Spacer(modifier = Modifier.height(spacing.micro))
        }
    }
}
