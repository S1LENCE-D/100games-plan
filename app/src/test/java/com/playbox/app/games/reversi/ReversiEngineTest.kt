package com.playbox.app.games.reversi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReversiEngineTest {
    @Test
    fun openingHasFourLegalMoves() {
        val engine = ReversiEngine()
        assertEquals(4, engine.legalMoves.size)
        assertEquals(REVERSI_BLACK, engine.currentPlayer)
        assertEquals(2, engine.blackCount)
        assertEquals(2, engine.whiteCount)
    }

    @Test
    fun playFlipsOpponentAndPassesTurn() {
        val engine = ReversiEngine()
        val index = 2 * REVERSI_SIZE + 3
        val flipped = engine.play(index)
        assertEquals(listOf(3 * REVERSI_SIZE + 3), flipped)
        assertEquals(REVERSI_BLACK, engine.cell(index))
        assertEquals(REVERSI_BLACK, engine.cell(3 * REVERSI_SIZE + 3))
        assertEquals(REVERSI_WHITE, engine.currentPlayer)
    }

    @Test
    fun invalidOrOccupiedMoveIsRejected() {
        val engine = ReversiEngine()
        assertTrue(engine.play(0).isEmpty())
        assertTrue(engine.play(3 * REVERSI_SIZE + 3).isEmpty())
    }

    @Test
    fun undoRestoresBoardAndTurn() {
        val engine = ReversiEngine()
        val before = engine.snapshot()
        engine.play(2 * REVERSI_SIZE + 3)
        assertTrue(engine.undo())
        assertEquals(before.board, engine.board)
        assertEquals(REVERSI_BLACK, engine.currentPlayer)
        assertEquals(before.blackCount, engine.blackCount)
    }

    @Test
    fun aiChoosesLegalMove() {
        val engine = ReversiEngine()
        val move = engine.chooseAiMove()
        assertNotNull(move)
        assertTrue(move!! in engine.legalMoves)
    }

    @Test
    fun snapshotRestoresGame() {
        val engine = ReversiEngine()
        engine.play(2 * REVERSI_SIZE + 3)
        val restored = ReversiEngine.restore(engine.snapshot())
        assertEquals(engine.board, restored.board)
        assertEquals(engine.currentPlayer, restored.currentPlayer)
        assertEquals(engine.legalMoves, restored.legalMoves)
    }
}
