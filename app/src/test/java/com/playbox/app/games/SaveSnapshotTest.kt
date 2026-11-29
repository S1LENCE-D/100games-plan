package com.playbox.app.games

import com.playbox.app.games.chess.ChessColor
import com.playbox.app.games.connectfour.ConnectFourEngine
import com.playbox.app.games.connectfour.ConnectFourSnapshot
import com.playbox.app.games.reversi.ReversiEngine
import com.playbox.app.games.reversi.ReversiSnapshot
import com.playbox.app.games.chess.ChessEngine
import com.playbox.app.games.chess.ChessMove
import com.playbox.app.games.chess.ChessSnapshot
import com.playbox.app.games.chess.ChessSquare
import com.playbox.app.games.gomoku.GomokuEngine
import com.playbox.app.games.klotski.KlotskiEngine
import com.playbox.app.games.klotski.KlotskiSnapshot
import com.playbox.app.games.sokoban.SOKOBAN_LEVELS
import com.playbox.app.games.sokoban.SokobanDirection
import com.playbox.app.games.sokoban.SokobanEngine
import com.playbox.app.games.sokoban.SokobanMoveResult
import com.playbox.app.games.sokoban.SokobanSnapshot
import com.playbox.app.games.gomoku.GomokuSnapshot
import com.playbox.app.games.sudoku.SudokuEngine
import com.playbox.app.games.sudoku.SudokuSnapshot
import com.playbox.app.games.xiangqi.XiangqiEngine
import com.playbox.app.games.xiangqi.XiangqiMove
import com.playbox.app.games.xiangqi.XiangqiPoint
import com.playbox.app.games.xiangqi.XiangqiSnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveSnapshotTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `gomoku snapshot round trips`() {
        val engine = GomokuEngine()
        engine.place(7, 7)
        val restored = GomokuEngine.restore(
            json.decodeFromString<GomokuSnapshot>(json.encodeToString(engine.snapshot())),
        )
        assertEquals(engine.board, restored.board)
        assertEquals(engine.currentPlayer, restored.currentPlayer)
    }

    @Test
    fun `chess snapshot restores the side to move`() {
        val engine = ChessEngine()
        assertTrue(engine.makeMove(ChessMove(ChessSquare(6, 4), ChessSquare(4, 4))))
        val restored = ChessEngine.restore(
            json.decodeFromString<ChessSnapshot>(json.encodeToString(engine.snapshot())),
        )
        assertEquals(ChessColor.BLACK, restored.sideToMove)
        assertEquals(engine.pieceAt(4, 4), restored.pieceAt(4, 4))
    }

    @Test
    fun `xiangqi snapshot restores the position`() {
        val engine = XiangqiEngine()
        assertTrue(engine.makeMove(XiangqiMove(XiangqiPoint(6, 4), XiangqiPoint(5, 4))))
        val restored = XiangqiEngine.restore(
            json.decodeFromString<XiangqiSnapshot>(json.encodeToString(engine.snapshot())),
        )
        assertEquals(engine.sideToMove, restored.sideToMove)
        assertEquals(engine.pieceAt(5, 4), restored.pieceAt(5, 4))
    }

    @Test
    fun `connect four snapshot restores the dropped pieces`() {
        val engine = ConnectFourEngine()
        assertEquals(5, engine.drop(3))
        val restored = ConnectFourEngine.restore(
            json.decodeFromString<ConnectFourSnapshot>(json.encodeToString(engine.snapshot())),
        )
        assertEquals(engine.board, restored.board)
        assertEquals(engine.currentPlayer, restored.currentPlayer)
        assertEquals(1, restored.moveCount)
    }

    @Test
    fun `reversi snapshot restores the board and side to move`() {
        val engine = ReversiEngine()
        assertTrue(engine.play(19).isNotEmpty())
        val restored = ReversiEngine.restore(
            json.decodeFromString<ReversiSnapshot>(json.encodeToString(engine.snapshot())),
        )
        assertEquals(engine.board, restored.board)
        assertEquals(engine.currentPlayer, restored.currentPlayer)
        assertEquals(engine.blackCount, restored.blackCount)
    }

    @Test
    fun `sudoku snapshot restores cells`() {
        val engine = SudokuEngine.newGame()
        val restored = SudokuEngine.restore(
            json.decodeFromString<SudokuSnapshot>(json.encodeToString(engine.snapshot())),
        )
        assertEquals(engine.currentCells, restored.currentCells)
    }

    @Test
    fun `sokoban snapshot restores the player boxes and move count`() {
        val engine = SokobanEngine(SOKOBAN_LEVELS.first())
        val moved = SokobanDirection.entries.any { direction ->
            val result = engine.move(direction)
            result == SokobanMoveResult.WALK || result == SokobanMoveResult.PUSH
        }
        assertTrue(moved)
        val restored = SokobanEngine.restore(
            json.decodeFromString<SokobanSnapshot>(json.encodeToString(engine.snapshot())),
        )
        assertNotNull(restored)
        assertEquals(engine.player, restored!!.player)
        assertEquals(engine.boxPositions, restored.boxPositions)
        assertEquals(engine.moveCount, restored.moveCount)
    }

    @Test
    fun `klotski snapshot restores piece positions`() {
        val engine = KlotskiEngine()
        val piece = engine.pieceStates.first()
        val direction = engine.legalMoves(piece.id).first()
        assertTrue(engine.move(piece.id, direction))
        val restored = KlotskiEngine.restore(
            json.decodeFromString<KlotskiSnapshot>(json.encodeToString(engine.snapshot())),
        )
        assertNotNull(restored)
        assertEquals(engine.pieceStates.map { it.id to (it.row to it.col) }, restored!!.pieceStates.map { it.id to (it.row to it.col) })
        assertEquals(engine.moveCount, restored.moveCount)
    }
}
