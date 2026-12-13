package com.reddy.vittify.presentation.ui.components.foundation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VittifyListStateTest {

    private val orderedKeys = listOf(1L, 2L, 3L, 4L, 5L)

    @Test
    fun `selectRangeBetweenSelected fills gap between earliest and latest selected items`() {
        val initial = VittifyListState<Long>()
            .enterSelection(2L)
            .toggleItem(5L)

        assertTrue(initial.canFillRange(orderedKeys))

        val filled = initial.selectRangeBetweenSelected(orderedKeys)
        assertEquals(setOf(2L, 3L, 4L, 5L), filled.selectedKeys)
        assertFalse(filled.canFillRange(orderedKeys))
    }

    @Test
    fun `selectRangeTo selects inclusive range from anchor forward and backward`() {
        val anchorAtFour = VittifyListState<Long>().enterSelection(4L)
        val backwardRange = anchorAtFour.selectRangeTo(orderedKeys, targetKey = 2L)
        assertEquals(setOf(2L, 3L, 4L), backwardRange.selectedKeys)

        val anchorAtTwo = VittifyListState<Long>().enterSelection(2L)
        val forwardRange = anchorAtTwo.selectRangeTo(orderedKeys, targetKey = 4L)
        assertEquals(setOf(2L, 3L, 4L), forwardRange.selectedKeys)
    }

    @Test
    fun `selectAll deselectAll and invertSelection work deterministically`() {
        val all = VittifyListState<Long>().selectAll(orderedKeys)
        assertEquals(orderedKeys.toSet(), all.selectedKeys)
        assertTrue(all.isSelectionMode)

        val cleared = all.deselectAll()
        assertTrue(cleared.selectedKeys.isEmpty())
        assertTrue(cleared.isSelectionMode)

        val partial = VittifyListState<Long>().enterSelection(1L).toggleItem(3L)
        val inverted = partial.invertSelection(orderedKeys)
        assertEquals(setOf(2L, 4L, 5L), inverted.selectedKeys)
    }

    @Test
    fun `group selection and collapse expand all update cleanly`() {
        val groupKeys = listOf(1L, 2L, 3L)
        val selectedGroup = VittifyListState<Long>().toggleGroupSelection(groupKeys)
        assertEquals(setOf(1L, 2L, 3L), selectedGroup.selectedKeys)

        val deselectedGroup = selectedGroup.toggleGroupSelection(groupKeys)
        assertTrue(deselectedGroup.selectedKeys.isEmpty())

        val collapsed = deselectedGroup.collapseAll(listOf("today", "yesterday"))
        assertEquals(setOf<Any>("today", "yesterday"), collapsed.collapsedGroupIds)

        val toggledOne = collapsed.toggleGroupCollapsed("today")
        assertEquals(setOf<Any>("yesterday"), toggledOne.collapsedGroupIds)

        val expanded = toggledOne.expandAll()
        assertTrue(expanded.collapsedGroupIds.isEmpty())
    }

    @Test
    fun `toggleItem with exitWhenEmpty exits selection mode when last item deselected`() {
        val state = VittifyListState<Long>().enterSelection(1L)
        val next = state.toggleItem(1L, exitWhenEmpty = true)
        assertFalse(next.isSelectionMode)
        assertTrue(next.selectedKeys.isEmpty())
    }
}
