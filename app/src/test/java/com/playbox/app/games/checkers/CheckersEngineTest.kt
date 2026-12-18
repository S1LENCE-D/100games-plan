package com.playbox.app.games.checkers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 西洋跳棋引擎单元测试（纯 JVM，无需 Android/Robolectric）：
 * 初始布局、强制吃子、连跳、升王、无子可动/无子判负与 AI 合法性。
 */
class CheckersEngineTest {

    private fun p(row: Int, column: Int) = CheckersPoint(row, column)

    private fun redMan(row: Int, column: Int) =
        p(row, column) to CheckersPiece(CheckersColor.WHITE)

    private fun redKing(row: Int, column: Int) =
        p(row, column) to CheckersPiece(CheckersColor.WHITE, isKing = true)

    private fun blackMan(row: Int, column: Int) =
        p(row, column) to CheckersPiece(CheckersColor.BLACK)

    private fun blackKing(row: Int, column: Int) =
        p(row, column) to CheckersPiece(CheckersColor.BLACK, isKing = true)

    @Test
    fun initialSetup_hasTwelvePiecesEachOnDarkSquares() {
        val engine = CheckersEngine()
        var red = 0
        var black = 0
        var total = 0
        for (row in 0..7) {
            for (column in 0..7) {
                val piece = engine.pieceAt(row, column) ?: continue
                total += 1
                assertTrue("棋子只能出现在深色格：$row,$column", CheckersPoint(row, column).isPlayable())
                when (piece.color) {
                    CheckersColor.WHITE -> {
                        red += 1
                        assertTrue("白方棋子应位于第 5..7 行", row in 5..7)
                    }
                    CheckersColor.BLACK -> {
                        black += 1
                        assertTrue("黑方棋子应位于第 0..2 行", row in 0..2)
                    }
                }
                assertFalse("开局不应有王", piece.isKing)
            }
        }
        assertEquals(12, red)
        assertEquals(12, black)
        assertEquals(24, total)
        assertEquals(12, engine.pieceCount(CheckersColor.WHITE))
        assertEquals(12, engine.pieceCount(CheckersColor.BLACK))
        assertEquals(CheckersColor.WHITE, engine.sideToMove)
        assertFalse(engine.status.isGameOver)
        assertEquals(CheckersOutcome.ONGOING, engine.status.outcome)
        assertNull(engine.lastMove)
        assertEquals(0, engine.moveCount)
    }

    @Test
    fun initialSetup_redMovesFirstWithSevenOpeningMoves() {
        val engine = CheckersEngine()
        val moves = engine.legalMoves()
        assertEquals(7, moves.size)
        assertTrue(moves.all { !it.isCapture })
        assertTrue(moves.all { it.from.row == 5 && it.to.row == 4 })
        assertFalse(engine.hasMandatoryCapture())
    }

    @Test
    fun simpleMove_alternatesTurnAndUpdatesBoard() {
        val engine = CheckersEngine()
        val move = engine.legalMoves().first { it.from == p(5, 0) }
        assertEquals(p(4, 1), move.to)
        assertFalse(move.isCapture)
        assertEquals(0, move.jumpCount)

        assertTrue(engine.makeMove(move))
        assertNull(engine.pieceAt(5, 0))
        assertEquals(CheckersPiece(CheckersColor.WHITE), engine.pieceAt(4, 1))
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
        assertEquals(1, engine.moveCount)
        assertEquals(move, engine.lastMove)
        assertFalse(engine.status.isGameOver)

        // 黑方开局同样有 7 步普通走法。
        val blackMoves = engine.legalMoves()
        assertEquals(7, blackMoves.size)
        assertTrue(blackMoves.all { it.from.row == 2 && it.to.row == 3 })
        assertTrue(blackMoves.all { !it.isCapture })

        // 已走过/不属于当前方的走法不能重复执行。
        assertFalse(engine.makeMove(move))
        assertFalse(engine.makeMove(CheckersMove(from = p(2, 1), to = p(1, 0))))
    }

    @Test
    fun mandatoryCapture_forbidsQuietMoveAndReturnsOnlyCaptures() {
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redMan(5, 0),
                redMan(7, 4),
                blackMan(4, 1),
                blackMan(0, 7),
            ),
        )
        assertTrue(engine.hasMandatoryCapture())

        val moves = engine.legalMoves()
        assertEquals(1, moves.size)
        val capture = moves.single()
        assertTrue(capture.isCapture)
        assertEquals(p(5, 0), capture.from)
        assertEquals(p(3, 2), capture.to)
        assertEquals(listOf(p(4, 1)), capture.captured)

        // 有吃子时，其他棋子的普通走法不合法，也不能在棋盘上执行。
        assertTrue(engine.legalMovesFrom(p(7, 4)).isEmpty())
        assertFalse(engine.makeMove(CheckersMove(from = p(7, 4), to = p(6, 3))))
        assertFalse(engine.makeMove(CheckersMove(from = p(7, 4), to = p(6, 5))))
        assertTrue(engine.makeMove(capture))

        assertNull(engine.pieceAt(4, 1))
        assertEquals(CheckersPiece(CheckersColor.WHITE), engine.pieceAt(3, 2))
        assertNull(engine.pieceAt(5, 0))
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
        assertFalse(engine.status.isGameOver)
    }

    @Test
    fun multiJump_isReturnedAsSingleForcedChainAndExecutedAtomically() {
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redMan(5, 0),
                redMan(7, 6),
                blackMan(4, 1),
                blackMan(2, 3),
                blackMan(0, 5),
            ),
        )

        val moves = engine.legalMoves()
        assertEquals(1, moves.size)
        val chain = moves.single()
        assertTrue(chain.isCapture)
        assertEquals(2, chain.jumpCount)
        assertEquals(p(5, 0), chain.from)
        assertEquals(p(1, 4), chain.to)
        assertEquals(listOf(p(4, 1), p(2, 3)), chain.captured)
        // 连跳中途不允许停下：不存在只吃第一子的半截走法。
        assertTrue(moves.none { it.to == p(3, 2) })

        assertTrue(engine.makeMove(chain))
        assertNull(engine.pieceAt(5, 0))
        assertNull(engine.pieceAt(4, 1))
        assertNull(engine.pieceAt(2, 3))
        assertEquals(CheckersPiece(CheckersColor.WHITE), engine.pieceAt(1, 4))
        assertNotNull(engine.pieceAt(0, 5))
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
        assertFalse(engine.status.isGameOver)
    }

    @Test
    fun jumpReachingBackRank_promotesAndEndsTurnEvenIfKingCouldContinue() {
        // 红兵从 (2,1) 跳过 (1,2) 落到 (0,3) 升王；
        // 若升王后继续连跳，本可跳过 (1,4) 落到 (2,5)，但规则要求立即结束回合。
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redMan(2, 1),
                blackMan(1, 2),
                blackMan(1, 4),
            ),
        )
        val moves = engine.legalMoves()
        assertEquals(1, moves.size)
        val move = moves.single()
        assertEquals(p(2, 1), move.from)
        assertEquals(p(0, 3), move.to)
        assertEquals(listOf(p(1, 2)), move.captured)
        assertTrue(moves.none { it.to == p(2, 5) })

        assertTrue(engine.makeMove(move))
        val promoted = engine.pieceAt(0, 3)
        assertNotNull(promoted)
        assertTrue(promoted!!.isKing)
        assertEquals(CheckersColor.WHITE, promoted.color)
        assertNull(engine.pieceAt(1, 2))
        assertNotNull("升王后回合结束，(1,4) 的黑子不应被继续吃掉", engine.pieceAt(1, 4))
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
        assertFalse(engine.status.isGameOver)
    }

    @Test
    fun simpleMoveReachingBackRank_promotesToKing() {
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redMan(1, 0),
                blackMan(0, 7),
            ),
        )
        val moves = engine.legalMoves()
        assertEquals(1, moves.size)
        val move = moves.single()
        assertEquals(p(1, 0), move.from)
        assertEquals(p(0, 1), move.to)
        assertFalse(move.isCapture)

        assertTrue(engine.makeMove(move))
        val promoted = engine.pieceAt(0, 1)
        assertNotNull(promoted)
        assertTrue(promoted!!.isKing)
        assertEquals(CheckersColor.WHITE, promoted.color)
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
        assertFalse(engine.status.isGameOver)
    }

    @Test
    fun king_movesInAllFourDirections() {
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redKing(4, 3),
                blackKing(0, 7),
            ),
        )
        val moves = engine.legalMoves()
        assertEquals(4, moves.size)
        assertEquals(
            setOf(p(3, 2), p(3, 4), p(5, 2), p(5, 4)),
            moves.map { it.to }.toSet(),
        )
        assertTrue(moves.all { !it.isCapture && it.from == p(4, 3) })

        val backwards = moves.first { it.to == p(5, 4) }
        assertTrue(engine.makeMove(backwards))
        assertEquals(CheckersPiece(CheckersColor.WHITE, isKing = true), engine.pieceAt(5, 4))
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
    }

    @Test
    fun king_canCaptureBackwards() {
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redKing(4, 3),
                blackMan(5, 4),
                blackMan(0, 7),
            ),
        )
        val moves = engine.legalMoves()
        assertEquals(1, moves.size)
        val capture = moves.single()
        assertTrue(capture.isCapture)
        assertEquals(p(6, 5), capture.to)
        assertEquals(listOf(p(5, 4)), capture.captured)

        assertTrue(engine.makeMove(capture))
        assertEquals(CheckersPiece(CheckersColor.WHITE, isKing = true), engine.pieceAt(6, 5))
        assertNull(engine.pieceAt(5, 4))
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
        assertFalse(engine.status.isGameOver)
    }

    @Test
    fun capturingLastEnemyPiece_winsByNoPieces() {
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redMan(5, 0),
                blackMan(4, 1),
            ),
        )
        assertFalse(engine.status.isGameOver)
        val capture = engine.legalMoves().single()
        assertTrue(capture.isCapture)

        assertTrue(engine.makeMove(capture))
        assertEquals(0, engine.pieceCount(CheckersColor.BLACK))
        assertTrue(engine.status.isGameOver)
        assertEquals(CheckersOutcome.WIN_NO_PIECES, engine.status.outcome)
        assertEquals(CheckersColor.WHITE, engine.status.winner)
        assertTrue("对局结束后不再有合法走法", engine.legalMoves().isEmpty())
        assertFalse("对局结束后不能再走子", engine.makeMove(CheckersMove(from = p(3, 2), to = p(2, 3))))
        assertNull("对局结束后 AI 不应返回走法", engine.chooseAiMove(maxDepth = 2, timeLimitMillis = 500L))
    }

    @Test
    fun blockingAllEnemyMoves_winsByNoLegalMoves() {
        // 白方把黑方最后一子 (0,1) 的两条前进路线堵死，并让两个吃子落点都不可用：
        // 跳 (1,0) 会出界，跳 (1,2) 的落点 (2,3) 被白子占据。
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redMan(1, 0),
                redMan(1, 2),
                redMan(2, 3),
                redMan(6, 3),
                blackMan(0, 1),
            ),
        )
        assertFalse(engine.status.isGameOver)
        val quietMove = engine.legalMoves().first { it.from == p(6, 3) && it.to == p(5, 2) }
        assertFalse(quietMove.isCapture)

        assertTrue(engine.makeMove(quietMove))
        assertEquals(1, engine.pieceCount(CheckersColor.BLACK))
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
        assertTrue(engine.legalMoves().isEmpty())
        assertTrue(engine.status.isGameOver)
        assertEquals(CheckersOutcome.WIN_NO_MOVES, engine.status.outcome)
        assertEquals(CheckersColor.WHITE, engine.status.winner)
    }

    @Test
    fun sideWithNoLegalMovesAtStart_losesByNoLegalMoves() {
        // 黑子 (6,1) 与 (5,2) 把白方最后一子 (7,0) 堵死：既不能前进，跳 (6,1) 的落点 (5,2) 也被占。
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redMan(7, 0),
                blackMan(6, 1),
                blackMan(5, 2),
            ),
        )
        assertTrue(engine.status.isGameOver)
        assertEquals(CheckersOutcome.WIN_NO_MOVES, engine.status.outcome)
        assertEquals(CheckersColor.BLACK, engine.status.winner)
        assertEquals(CheckersColor.WHITE, engine.sideToMove)
        assertTrue(engine.legalMoves().isEmpty())
        assertFalse(engine.makeMove(CheckersMove(from = p(7, 0), to = p(6, 1))))
    }

    @Test
    fun ai_returnsLegalMoveOnInitialBoardWithoutMutatingState() {
        val engine = CheckersEngine()
        val aiMove = engine.chooseAiMove(maxDepth = 3, timeLimitMillis = 2_000L)
        assertNotNull(aiMove)
        assertTrue("AI 必须返回合法走法", aiMove!! in engine.legalMoves())
        assertTrue(aiMove.from.row == 5)

        // 搜索不能修改当前对局状态。
        assertEquals(0, engine.moveCount)
        assertEquals(CheckersColor.WHITE, engine.sideToMove)
        assertNull(engine.lastMove)
        assertFalse(engine.status.isGameOver)

        assertTrue(engine.makeMove(aiMove))
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
    }

    @Test
    fun ai_returnsLegalBlackMoveAfterRedOpening() {
        val engine = CheckersEngine()
        val opening = engine.legalMoves().first { it.from == p(5, 0) }
        assertTrue(engine.makeMove(opening))

        val aiMove = engine.chooseAiMove(maxDepth = 3, timeLimitMillis = 2_000L)
        assertNotNull(aiMove)
        assertTrue(aiMove!! in engine.legalMoves())
        assertEquals("AI 应走黑方棋子", 2, aiMove.from.row)
        assertTrue(engine.makeMove(aiMove))
        assertEquals(CheckersColor.WHITE, engine.sideToMove)
    }

    @Test
    fun ai_capturesWhenCaptureIsAvailable() {
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redMan(5, 0),
                redMan(7, 6),
                blackMan(4, 1),
                blackMan(0, 5),
            ),
        )
        val aiMove = engine.chooseAiMove(maxDepth = 3, timeLimitMillis = 2_000L)
        assertNotNull(aiMove)
        assertTrue("AI 必须遵守强制吃子", aiMove!!.isCapture)
        assertEquals(p(5, 0), aiMove.from)
        assertEquals(p(3, 2), aiMove.to)
        assertEquals(listOf(p(4, 1)), aiMove.captured)
        assertTrue(aiMove in engine.legalMoves())

        assertTrue(engine.makeMove(aiMove))
        assertNull(engine.pieceAt(4, 1))
        assertEquals(CheckersColor.BLACK, engine.sideToMove)
    }

    @Test
    fun ai_takesImmediateWinningCapture() {
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redKing(4, 3),
                blackKing(3, 4),
            ),
        )
        val aiMove = engine.chooseAiMove(maxDepth = 3, timeLimitMillis = 2_000L)
        assertNotNull(aiMove)
        assertTrue(aiMove!!.isCapture)
        assertEquals(p(2, 5), aiMove.to)
        assertEquals(listOf(p(3, 4)), aiMove.captured)

        assertTrue(engine.makeMove(aiMove))
        assertTrue(engine.status.isGameOver)
        assertEquals(CheckersOutcome.WIN_NO_PIECES, engine.status.outcome)
        assertEquals(CheckersColor.WHITE, engine.status.winner)
    }

    @Test
    fun ai_prefersMultiJumpThatWinsMoreMaterial() {
        // 白方有两步吃子可选：
        // - (5,0) 跳过 (4,1) 再跳过 (2,3) 到 (1,4)，吃 2 子并逼近升王；
        // - (5,4) 跳过 (4,5) 到 (3,6)，只吃 1 子。
        // 深度 3 搜索应选择连吃两子的连跳。
        val engine = CheckersEngine.fromBoard(
            mapOf(
                redMan(5, 0),
                redMan(5, 4),
                blackMan(4, 1),
                blackMan(2, 3),
                blackMan(4, 5),
            ),
        )
        val moves = engine.legalMoves()
        assertEquals(2, moves.size)
        assertEquals(1, moves.count { it.jumpCount == 2 && it.from == p(5, 0) })
        assertEquals(1, moves.count { it.jumpCount == 1 && it.from == p(5, 4) })

        val aiMove = engine.chooseAiMove(maxDepth = 3, timeLimitMillis = 3_000L)
        assertNotNull(aiMove)
        assertTrue("AI 应选择吃两子的连跳", aiMove!! in moves)
        assertEquals(p(5, 0), aiMove.from)
        assertEquals(2, aiMove.jumpCount)
        assertEquals(p(1, 4), aiMove.to)
        assertEquals(listOf(p(4, 1), p(2, 3)), aiMove.captured)
    }
}
