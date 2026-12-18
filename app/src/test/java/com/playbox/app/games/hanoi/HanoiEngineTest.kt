package com.playbox.app.games.hanoi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HanoiEngineTest {
    @Test
    fun `initial state has all disks on first peg`() {
        val engine = HanoiEngine(4)
        assertEquals(listOf(4, 3, 2, 1), engine.pegs[0])
        assertTrue(engine.pegs[1].isEmpty())
        assertTrue(engine.pegs[2].isEmpty())
        assertEquals(15, engine.minimumMoves)
        assertFalse(engine.isSolved())
    }

    @Test
    fun `tap selects then moves a legal disk`() {
        val engine = HanoiEngine(3)
        assertEquals(HanoiTapResult.SELECTED, engine.tapPeg(0))
        assertEquals(HanoiTapResult.MOVED, engine.tapPeg(2))
        assertEquals(listOf(3, 2), engine.pegs[0])
        assertEquals(listOf(1), engine.pegs[2])
        assertEquals(1, engine.moves)
    }

    @Test
    fun `larger disk cannot be placed on smaller disk`() {
        val engine = HanoiEngine(3)
        engine.move(0, 1)
        engine.move(0, 2)
        assertFalse(engine.canMove(2, 1))
        assertEquals(HanoiTapResult.SELECTED, engine.tapPeg(2))
        assertEquals(HanoiTapResult.INVALID, engine.tapPeg(1))
        assertEquals(listOf(1), engine.pegs[1])
        assertEquals(listOf(2), engine.pegs[2])
    }

    @Test
    fun `selecting same peg deselects it`() {
        val engine = HanoiEngine(3)
        assertEquals(HanoiTapResult.SELECTED, engine.tapPeg(0))
        assertEquals(HanoiTapResult.DESELECTED, engine.tapPeg(0))
        assertEquals(null, engine.selectedPeg)
    }

    @Test
    fun `undo restores previous state`() {
        val engine = HanoiEngine(3)
        engine.move(0, 1)
        engine.move(0, 2)
        assertTrue(engine.undo())
        assertEquals(listOf(3, 2), engine.pegs[0])
        assertTrue(engine.pegs[2].isEmpty())
        assertEquals(1, engine.moves)
        assertTrue(engine.undo())
        assertEquals(listOf(3, 2, 1), engine.pegs[0])
        assertEquals(0, engine.moves)
        assertFalse(engine.undo())
    }

    @Test
    fun `solved state is detected and perfect score is 1000`() {
        val engine = HanoiEngine(3)
        // Optimal solution for 3 disks: move 2-stack to peg 1, disk 3 to peg 2, 2-stack to peg 2.
        listOf(0 to 2, 0 to 1, 2 to 1, 0 to 2, 1 to 0, 1 to 2, 0 to 2).forEach { (from, to) ->
            assertTrue(engine.move(from, to))
        }
        assertTrue(engine.isSolved())
        assertEquals(7, engine.moves)
        assertEquals(1000, engine.score())
        assertEquals(HanoiTapResult.INVALID, engine.tapPeg(0))
    }

    @Test
    fun `score decreases for extra moves but never below 100`() {
        val engine = HanoiEngine(3)
        engine.move(0, 2)
        engine.move(0, 1)
        engine.move(2, 1)
        engine.move(0, 2)
        engine.move(1, 0)
        engine.move(1, 2)
        engine.move(0, 2)
        assertTrue(engine.isSolved())
        assertEquals(1000, engine.score())

        val slow = HanoiEngine(3)
        listOf(0 to 2, 0 to 1, 2 to 1, 0 to 2, 1 to 0, 1 to 2, 0 to 2).forEach { (from, to) ->
            slow.move(from, to)
        }
        // Move disks back and forth after solving is not allowed by tapPeg, but engine.move still allows it.
        slow.move(2, 0)
        slow.move(0, 2)
        assertEquals(984, slow.score())
        assertTrue(slow.score() >= 100)
    }
}
