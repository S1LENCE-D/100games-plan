package com.playbox.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTopBarActionsTest {
    private fun actions(count: Int): List<Int> = (1..count).toList()

    @Test
    fun upToThreeActionsStayInline() {
        for (count in 0..3) {
            val (inline, overflow) = splitTopBarActions(actions(count))
            assertEquals(actions(count), inline)
            assertTrue(overflow.isEmpty())
        }
    }

    @Test
    fun moreThanThreeActionsKeepTwoInlineAndOverflowTheRest() {
        val (inline, overflow) = splitTopBarActions(actions(4))
        assertEquals(listOf(1, 2), inline)
        assertEquals(listOf(3, 4), overflow)
    }

    @Test
    fun largerActionSetsPreserveOrder() {
        val (inline, overflow) = splitTopBarActions(actions(6))
        assertEquals(listOf(1, 2), inline)
        assertEquals(listOf(3, 4, 5, 6), overflow)
    }
}
