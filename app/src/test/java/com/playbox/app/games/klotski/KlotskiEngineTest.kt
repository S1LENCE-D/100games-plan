package com.playbox.app.games.klotski

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KlotskiEngineTest {
    @Test
    fun allLevelsStartUnsolvedAndMovable() {
        val starts = mutableSetOf<String>()
        repeat(KlotskiEngine.KLOTSKI_LEVEL_COUNT) { index ->
            val engine = KlotskiEngine(levelIndex = index)
            assertEquals(9, engine.pieceStates.size)
            assertFalse("level $index starts solved", engine.isSolved)
            assertTrue(
                "level $index has no legal move",
                engine.pieceStates.any { engine.legalMoves(it.id).isNotEmpty() },
            )
            starts += engine.pieceStates.joinToString { "${it.id}:${it.row},${it.col}" }
        }
        assertEquals(KlotskiEngine.KLOTSKI_LEVEL_COUNT, starts.size)
    }

    @Test
    fun moveAndUndoRestoreBoard() {
        val engine = KlotskiEngine(levelIndex = 0)
        val piece = engine.pieceStates.first { engine.legalMoves(it.id).isNotEmpty() }
        val direction = engine.legalMoves(piece.id).first()
        val before = engine.snapshot()

        assertTrue(engine.move(piece.id, direction))
        assertEquals(1, engine.moveCount)
        assertTrue(engine.snapshot() != before)

        assertTrue(engine.undo())
        assertEquals(before.pieces, engine.snapshot().pieces)
        assertEquals(0, engine.moveCount)
    }

    @Test
    fun cannotMoveOutsideBoardOrOverlap() {
        val onlyCao = listOf(KlotskiPiece(KlotskiEngine.CAO_ID, "曹操", 2, 2, 0, 0))
        val engine = KlotskiEngine(levelIndex = 0, initialPieces = onlyCao)
        assertFalse(engine.canMove(KlotskiEngine.CAO_ID, KlotskiDirection.UP))
        assertFalse(engine.canMove(KlotskiEngine.CAO_ID, KlotskiDirection.LEFT))
        assertTrue(engine.canMove(KlotskiEngine.CAO_ID, KlotskiDirection.RIGHT))
        assertTrue(engine.canMove(KlotskiEngine.CAO_ID, KlotskiDirection.DOWN))
    }

    @Test
    fun snapshotRestoresAndResetReturnsToLevelStart() {
        val engine = KlotskiEngine(levelIndex = 1)
        val piece = engine.pieceStates.first { engine.legalMoves(it.id).isNotEmpty() }
        engine.move(piece.id, engine.legalMoves(piece.id).first())
        engine.addLevelScore(321)
        val snapshot = engine.snapshot()

        val restored = KlotskiEngine.restore(snapshot)
        assertNotNull(restored)
        assertEquals(snapshot.pieces, restored!!.snapshot().pieces)
        assertEquals(321, restored.score)
        restored.reset()
        assertEquals(KlotskiEngine(levelIndex = 1).snapshot().pieces, restored.snapshot().pieces)
        assertEquals(0, restored.moveCount)
    }

    @Test
    fun invalidSnapshotRejected() {
        val engine = KlotskiEngine()
        val broken = engine.snapshot().copy(pieces = engine.snapshot().pieces.drop(1))
        assertEquals(null, KlotskiEngine.restore(broken))
    }

    @Test
    fun scoreUsesMoveCount() {
        val engine = KlotskiEngine()
        assertEquals(900, engine.levelScore())
        engine.addLevelScore(engine.levelScore())
        assertEquals(900, engine.score)
    }
}
