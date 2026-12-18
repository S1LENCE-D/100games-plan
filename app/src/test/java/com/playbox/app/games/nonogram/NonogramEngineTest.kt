package com.playbox.app.games.nonogram

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NonogramEngineTest {

    private val puzzle = run {
        val solution = listOf(
            // 5x5
            false, true, true, false, false,
            false, true, false, true, false,
            false, true, false, true, false,
            false, false, false, true, false,
            false, false, false, false, false,
        )
        val (rows, cols) = NonogramEngine.cluesFor(solution, 5)
        NonogramPuzzle(size = 5, solution = solution, rowClues = rows, colClues = cols)
    }

    private fun engine() = NonogramEngine(NonogramDifficulty.EASY, puzzle)

    @Test
    fun runsOfCountsConsecutiveFilledCells() {
        assertEquals(listOf(2, 1), NonogramEngine.runsOf(listOf(true, true, false, true, false)))
        assertEquals(listOf(0), NonogramEngine.runsOf(listOf(false, false, false)))
        assertEquals(listOf(5), NonogramEngine.runsOf(listOf(true, true, true, true, true)))
    }

    @Test
    fun cluesAreComputedFromSolution() {
        assertEquals(listOf(2), puzzle.rowClues[0])
        assertEquals(listOf(1, 1), puzzle.rowClues[2])
        assertEquals(listOf(0), puzzle.rowClues[4])
        assertEquals(listOf(3), puzzle.colClues[1])
        assertEquals(listOf(3), puzzle.colClues[3])
        assertEquals(listOf(1), puzzle.colClues[2])
    }

    @Test
    fun toggleCyclesUnknownFilledMarkedUnknown() {
        val engine = engine()
        assertEquals(NonogramMoveResult.CHANGED, engine.toggle(0))
        assertEquals(NonogramCell.FILLED, engine.cells[0])
        assertEquals(NonogramMoveResult.CHANGED, engine.toggle(0))
        assertEquals(NonogramCell.MARKED, engine.cells[0])
        assertEquals(NonogramMoveResult.CHANGED, engine.toggle(0))
        assertEquals(NonogramCell.UNKNOWN, engine.cells[0])
        assertEquals(3, engine.moves)
    }

    @Test
    fun completingPatternSolvesPuzzle() {
        val engine = engine()
        val filledIndices = puzzle.solution.indices.filter { puzzle.solution[it] }
        var solved = false
        filledIndices.forEachIndexed { position, index ->
            val result = engine.toggle(index)
            if (position < filledIndices.lastIndex) {
                assertEquals(NonogramMoveResult.CHANGED, result)
                assertFalse(engine.solved)
            } else {
                assertEquals(NonogramMoveResult.SOLVED, result)
                solved = true
            }
        }
        assertTrue(solved)
        assertTrue(engine.solved)
        assertTrue(engine.isCluesSatisfied())
        assertTrue(engine.score() > 0)
    }

    @Test
    fun wrongFillBlocksCompletion() {
        val engine = engine()
        puzzle.solution.indices.filter { puzzle.solution[it] }.forEach { engine.toggle(it) }
        assertTrue(engine.solved)
        val fresh = engine()
        val wrong = puzzle.solution.indexOf(false)
        val filled = puzzle.solution.indices.filter { puzzle.solution[it] }
        fresh.toggle(wrong)
        filled.forEach { fresh.toggle(it) }
        assertFalse(fresh.solved)
        assertFalse(fresh.isCluesSatisfied())
    }

    @Test
    fun markedCellsDoNotCountAsFilled() {
        val engine = engine()
        val firstFilled = puzzle.solution.indexOf(true)
        engine.toggle(firstFilled)
        engine.toggle(firstFilled)
        assertEquals(NonogramCell.MARKED, engine.cells[firstFilled])
        assertFalse(engine.isCluesSatisfied())
        assertEquals(0, engine.filledCount)
        assertEquals(1, engine.markedCount)
    }

    @Test
    fun hintMakesProgressAndChargesExtraMoves() {
        val engine = engine()
        assertTrue(engine.hint())
        assertTrue(engine.filledCount + engine.markedCount > 0)
        assertEquals(2, engine.moves)
        repeat(12) { engine.hint() }
        assertTrue(engine.solved)
    }

    @Test
    fun resetClearsBoardAndMoves() {
        val engine = engine()
        val first = puzzle.solution.indexOf(true)
        engine.toggle(first)
        engine.toggle(first)
        engine.reset()
        assertEquals(0, engine.moves)
        assertFalse(engine.solved)
        assertEquals(0, engine.filledCount)
        assertEquals(0, engine.markedCount)
        assertTrue(engine.cells.all { it == NonogramCell.UNKNOWN })
    }

    @Test
    fun generatedPuzzleHasConsistentCluesAndSize() {
        for (difficulty in NonogramDifficulty.entries) {
            val generated = NonogramEngine.generatePuzzle(difficulty, Random(difficulty.ordinal))
            assertEquals(difficulty.size * difficulty.size, generated.solution.size)
            assertEquals(difficulty.size, generated.rowClues.size)
            assertEquals(difficulty.size, generated.colClues.size)
            assertEquals(puzzle.rowClues.size, 5)
            val (rows, cols) = NonogramEngine.cluesFor(generated.solution, difficulty.size)
            assertEquals(rows, generated.rowClues)
            assertEquals(cols, generated.colClues)
            assertTrue(generated.solution.any { it })
        }
    }
}
