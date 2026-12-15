package com.example.liquidsurf.hostile

import com.example.liquidsurf.ui.BarItem
import com.example.liquidsurf.ui.TabSlot
import com.example.liquidsurf.ui.barItems
import com.example.liquidsurf.ui.groupChipActive
import com.example.liquidsurf.ui.groupChipLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Next-10: collapsible groups in the tab bar. */
class TabBarGroupsTest {
    data class G(val id: Long, val name: String)
    private val work = G(1, "Work")
    private val members = mapOf(1L to listOf("w1", "w2", "w3", "w4"))
    private val slots: List<TabSlot<String, G>> = listOf(TabSlot.One("a"), TabSlot.Many(work), TabSlot.One("b"))

    private fun items(open: Set<Long>) = barItems(slots, { it.id }, { members[it.id].orEmpty() }, open)

    @Test fun toggling_shows_or_hides_the_group_tabs() {
        val collapsed = items(emptySet())
        assertEquals(listOf("a", "g", "b", "+"), collapsed.map { label(it) })
        val expanded = items(setOf(1L))
        assertEquals(listOf("a", "g", "w1", "w2", "w3", "w4", "b", "+"), expanded.map { label(it) })
        // Expanded tabs belong to their group; toggling back hides them again.
        assertTrue(expanded.filterIsInstance<BarItem.Tab<String>>().filter { it.tab.startsWith("w") }.all { it.inGroup == 1L })
        assertEquals(collapsed, items(emptySet()))
    }

    @Test fun collapsed_chip_shows_the_count() {
        assertEquals("Work (4)", groupChipLabel("Work", 4, open = false))
        assertEquals("Work", groupChipLabel("Work", 4, open = true))
        assertEquals("Work (0)", groupChipLabel("Work", -2, open = false))
        assertEquals("Work (5)", groupChipLabel("Work", members.getValue(1).size + 1, open = false))   // a tab joined
    }

    @Test fun toggling_never_changes_where_you_are() {
        // The tab in front ("w2") is in the group. Collapsed: its chip is hidden and the group's chip is marked;
        // expanded: the tab's own chip shows (the group chip is not marked). The front tab is the same either way.
        val front = "w2"
        assertTrue(groupChipActive(frontGroup = 1L, groupId = 1L, open = false))
        assertFalse(groupChipActive(1L, 1L, open = true))
        assertFalse(groupChipActive(null, 1L, open = false))
        assertFalse(groupChipActive(2L, 1L, open = false))
        assertTrue(items(setOf(1L)).any { it is BarItem.Tab && it.tab == front })
        assertFalse(items(emptySet()).any { it is BarItem.Tab && it.tab == front })
    }

    private fun label(i: BarItem<String, G>) = when (i) { is BarItem.Tab -> i.tab; is BarItem.Group -> "g"; BarItem.New -> "+" }
}
