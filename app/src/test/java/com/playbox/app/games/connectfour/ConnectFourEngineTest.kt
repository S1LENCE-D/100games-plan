package com.playbox.app.games.connectfour

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectFourEngineTest {

    @Test
    fun `pieces fall to the bottom and stack`() {
        val engine = ConnectFourEngine()
        assertEquals(5, engine.drop(3))
        assertEquals(4, engine.drop(3))
        assertEquals(CONNECT_FOUR_RED, engine.cell(5, 3))
        assertEquals(CONNECT_FOUR_YELLOW, engine.cell(4, 3))
    }

    @Test
    fun `horizontal four wins`() {
        val engine = ConnectFourEngine()
        repeat(3) { index ->
            engine.drop(1 + index)
            engine.drop(0)
        }
        engine.drop(4)
        assertEquals(CONNECT_FOUR_RED, engine.winner)
        assertTrue(engine.winningCells.size >= 4)
    }

    @Test
    fun `vertical four wins`() {
        val engine = ConnectFourEngine()
        repeat(3) {
            engine.drop(2)
            engine.drop(3)
        }
        engine.drop(2)
        assertEquals(CONNECT_FOUR_RED, engine.winner)
    }

    @Test
    fun `diagonal four wins`() {
        val engine = ConnectFourEngine()
        // Red: (5,0), (4,1), (3,2), (2,3). Yellow fills other columns.
        repeat(3) { index ->
            engine.drop(index)
            engine.drop(6)
        }
        engine.drop(3)
        assertEquals(CONNECT_FOUR_RED, engine.winner)
    }

    @Test
    fun `full column is rejected`() {
        val engine = ConnectFourEngine()
        repeat(6) { engine.drop(0) }
        assertFalse(engine.canDrop(0))
        assertEquals(-1, engine.drop(0))
    }

    @Test
    fun `undo removes the top piece and restores turn`() {
        val engine = ConnectFourEngine()
        engine.drop(0)
        engine.drop(1)
        assertTrue(engine.undo())
        assertEquals(0, engine.cell(5, 1))
        assertEquals(CONNECT_FOUR_YELLOW, engine.currentPlayer)
        assertEquals(1, engine.moveCount)
    }

    @Test
    fun `ai takes an immediate win`() {
        val engine = ConnectFourEngine(random = Random(1))
        repeat(3) { index ->
            engine.drop(index)
            engine.drop(6)
        }
        val aiColumn = engine.chooseAiMove()
        assertNotNull(aiColumn)
        assertEquals(3, aiColumn)
    }

    @Test
    fun `ai blocks an immediate loss`() {
        val engine = ConnectFourEngine(random = Random(2))
        // Build a red threat while yellow plays elsewhere.
        engine.drop(0)
        engine.drop(6)
        engine.drop(1)
        engine.drop(6)
        engine.drop(2)
        engine.drop(6)
        val aiColumn = engine.chooseAiMove()
        assertNotNull(aiColumn)
        assertEquals(3, aiColumn)
    }

    @Test
    fun `snapshot restores the board`() {
        val engine = ConnectFourEngine()
        engine.drop(2)
        engine.drop(4)
        val restored = ConnectFourEngine.restore(engine.snapshot())
        assertEquals(engine.board, restored.board)
        assertEquals(engine.currentPlayer, restored.currentPlayer)
        assertEquals(engine.moveCount, restored.moveCount)
    }
}
