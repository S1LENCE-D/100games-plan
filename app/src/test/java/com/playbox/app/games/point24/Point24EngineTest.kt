package com.playbox.app.games.point24

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Point24EngineTest {
    @Test
    fun fractionArithmeticIsExactAndNormalized() {
        val oneThird = Fraction.of(1, 3)
        val twoThirds = Fraction.of(2, 3)
        assertEquals(Fraction.of(1), oneThird + twoThirds)
        assertEquals(Fraction.of(1, 3), oneThird * Fraction.of(1))
        assertEquals(Fraction.of(-1, 3), Fraction.of(1, 3) - Fraction.of(2, 3))
        assertEquals(Fraction.of(8, 3), Fraction.of(8, 1) / Fraction.of(3, 1))
        assertEquals("8/3", Fraction.of(8, 3).display)
        assertEquals("0", Fraction.ZERO.display)
    }

    @Test
    fun solverFindsKnownTwentyFourFor3388() {
        val solution = Point24Solver.solveNumbers(listOf(3, 3, 8, 8))
        assertNotNull(solution)
        assertEquals(3, solution!!.steps.size)
        assertEquals(Fraction.of(24), solution.steps.last().result)
        assertTrue(Point24Solver.isSolvableNumbers(listOf(1, 2, 3, 4)))
        assertFalse(Point24Solver.isSolvableNumbers(listOf(1, 1, 1, 1)))
    }

    @Test
    fun combineUsesFirstSelectedAsLeftOperand() {
        val engine = Point24Engine(listOf(1, 2, 3, 4))
        assertTrue(engine.toggleSelection(0))
        assertTrue(engine.toggleSelection(1))
        assertEquals(Point24CombineResult.SUCCESS, engine.combine(Point24Operator.ADD))
        assertEquals(3, engine.remaining.size)
        assertEquals(Fraction.of(3), engine.remaining.first().value)
        assertEquals(1, engine.combines)
        assertEquals("1 + 2 = 3", engine.lastStep?.text)
    }

    @Test
    fun undoRestoresPreviousBoardButKeepsCombineCost() {
        val engine = Point24Engine(listOf(1, 2, 3, 4))
        engine.toggleSelection(0)
        engine.toggleSelection(1)
        engine.combine(Point24Operator.ADD)
        assertTrue(engine.undo())
        assertEquals(4, engine.remaining.size)
        assertEquals(1, engine.combines)
        assertNull(engine.lastStep)
        assertFalse(engine.canUndo)
    }

    @Test
    fun divisionByZeroIsRejectedWithoutChangingBoard() {
        val engine = Point24Engine(listOf(1, 1, 2, 3))
        engine.toggleSelection(0)
        engine.toggleSelection(1)
        engine.combine(Point24Operator.SUBTRACT)
        val zero = engine.remaining.first { it.value.isZero }
        val two = engine.remaining.first { it.value == Fraction.of(2) }
        engine.toggleSelection(two.id)
        engine.toggleSelection(zero.id)
        assertEquals(Point24CombineResult.DIVISION_BY_ZERO, engine.combine(Point24Operator.DIVIDE))
        assertEquals(3, engine.remaining.size)
        assertEquals(1, engine.combines)
    }

    @Test
    fun winningRequiresFinalValueTwentyFourAndScoresWithPenalties() {
        val engine = Point24Engine(listOf(1, 2, 3, 4))
        // 1 + 2 = 3, 3 + 3 = 6, 6 * 4 = 24
        engine.toggleSelection(0)
        engine.toggleSelection(1)
        assertEquals(Point24CombineResult.SUCCESS, engine.combine(Point24Operator.ADD))
        val three = engine.remaining.first { it.value == Fraction.of(3) }
        val originalThree = engine.remaining.first { it.id == 2 }
        engine.toggleSelection(three.id)
        engine.toggleSelection(originalThree.id)
        assertEquals(Point24CombineResult.SUCCESS, engine.combine(Point24Operator.ADD))
        val six = engine.remaining.first { it.value == Fraction.of(6) }
        val four = engine.remaining.first { it.value == Fraction.of(4) }
        engine.toggleSelection(six.id)
        engine.toggleSelection(four.id)
        assertEquals(Point24CombineResult.SUCCESS, engine.combine(Point24Operator.MULTIPLY))
        assertTrue(engine.isWon)
        assertEquals(Point24Engine.scoreFor(3, 0), engine.scoreIfWon())
        assertEquals(880, engine.scoreIfWon())
        assertFalse(engine.canUndo)
    }

    @Test
    fun resetRestoresPuzzleButKeepsCounters() {
        val engine = Point24Engine(listOf(1, 2, 3, 4))
        engine.toggleSelection(0)
        engine.toggleSelection(1)
        engine.combine(Point24Operator.ADD)
        engine.toggleSelection(0)
        assertTrue(engine.canReset)
        assertTrue(engine.reset())
        assertEquals(listOf(1, 2, 3, 4), engine.remaining.map { it.value.numerator })
        assertEquals(1, engine.combines)
        assertTrue(engine.selectedIds.isEmpty())
    }

    @Test
    fun hintIsChargedOncePerBoardState() {
        val engine = Point24Engine(listOf(1, 2, 3, 4))
        val hint = engine.hint()
        assertNotNull(hint)
        assertFalse(hint!!.isDeadEnd)
        assertTrue(hint.text.startsWith("提示：先算 "))
        assertEquals(1, engine.hintsUsed)
        engine.hint()
        assertEquals(1, engine.hintsUsed)
    }

    @Test
    fun hintReportsDeadEndForUnsolvableBoard() {
        val engine = Point24Engine(listOf(1, 1, 1, 1))
        val hint = engine.hint()
        assertNotNull(hint)
        assertTrue(hint!!.isDeadEnd)
        assertEquals(Point24Hint.DEAD_END_TEXT, hint.text)
        assertEquals(0, engine.hintsUsed)
    }

    @Test
    fun tappingThirdCardKeepsLaterSelection() {
        val engine = Point24Engine(listOf(1, 2, 3, 4))
        engine.toggleSelection(0)
        engine.toggleSelection(1)
        engine.toggleSelection(2)
        assertEquals(listOf(1, 2), engine.selectedIds)
    }

    @Test
    fun generatorAlwaysReturnsSolvablePuzzleAndAvoidsPrevious() {
        val random = Random(7)
        val first = Point24PuzzleGenerator.nextPuzzle(random = random)
        assertEquals(4, first.size)
        assertTrue(first.all { it in 1..13 })
        assertTrue(Point24Solver.isSolvableNumbers(first))
        val second = Point24PuzzleGenerator.nextPuzzle(random = random, previous = first)
        assertFalse(second == first)
        assertTrue(Point24Solver.isSolvableNumbers(second))
    }

    @Test
    fun scoreFormulaHasMinimum() {
        assertEquals(1000, Point24Engine.scoreFor(0, 0))
        assertEquals(880, Point24Engine.scoreFor(3, 0))
        assertEquals(100, Point24Engine.scoreFor(100, 100))
    }
}
