package com.playbox.app.games.lianliankan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 连连看引擎单元测试：覆盖 0/1/2 次转弯路径、被挡路径、外圈绕行、
 * 配对消除与拒绝、死局检测/洗牌、提示、自动洗牌以及通关判定。
 */
class LianliankanEngineTest {

    private fun engine(vararg rows: List<Int>): LianliankanEngine = LianliankanEngine.fromGrid(rows.toList())

    /** 校验路径每段横平竖直，且不穿过任何非空棋盘格。 */
    private fun assertPathClear(engine: LianliankanEngine, path: LianliankanPath) {
        assertTrue("path must have at least two points", path.points.size >= 2)
        for (index in 0 until path.points.size - 1) {
            val from = path.points[index]
            val to = path.points[index + 1]
            assertTrue(
                "path segments must be axis aligned: $from -> $to",
                from.row == to.row || from.column == to.column,
            )
            assertTrue("path points must not repeat", from != to)
            if (from.row == to.row) {
                for (column in minOf(from.column, to.column) + 1 until maxOf(from.column, to.column)) {
                    assertTrue(
                        "path must not cross a tile at (${from.row}, $column)",
                        isFree(engine, from.row, column),
                    )
                }
            } else {
                for (row in minOf(from.row, to.row) + 1 until maxOf(from.row, to.row)) {
                    assertTrue(
                        "path must not cross a tile at ($row, ${from.column})",
                        isFree(engine, row, from.column),
                    )
                }
            }
        }
    }

    private fun isFree(engine: LianliankanEngine, row: Int, column: Int): Boolean {
        if (row !in 0 until engine.rows || column !in 0 until engine.cols) return true
        return engine.tileAt(row, column) == LianliankanEngine.EMPTY
    }

    private fun assertMatched(result: LianliankanTapResult): LianliankanTapResult.Matched {
        assertTrue("expected Matched but was $result", result is LianliankanTapResult.Matched)
        return result as LianliankanTapResult.Matched
    }

    // ---------- 新局生成 ----------

    @Test
    fun newGameCreatesPairedTilesWithAtLeastOneValidPair() {
        val engine = LianliankanEngine.newGame(Random(7))
        assertEquals(8, engine.rows)
        assertEquals(8, engine.cols)
        assertEquals(64, engine.remainingTiles)
        assertEquals(32, engine.remainingPairs)
        assertEquals(0, engine.moves)
        assertEquals(0, engine.misses)
        assertFalse(engine.isWon)
        assertNull(engine.selected)

        val tiles = engine.tilesSnapshot
        assertEquals(64, tiles.size)
        for (symbol in 1..LianliankanEngine.DEFAULT_SYMBOL_COUNT) {
            assertEquals("symbol $symbol should appear 8 times", 8, tiles.count { it == symbol })
        }
        assertNotNull("initial board must expose at least one valid pair", engine.findHint())
    }

    @Test
    fun newGameSupportsRectangularBoards() {
        val engine = LianliankanEngine.newGame(Random(11), rows = 6, cols = 10)
        assertEquals(6, engine.rows)
        assertEquals(10, engine.cols)
        assertEquals(60, engine.remainingTiles)
        assertEquals(30, engine.remainingPairs)
        assertNotNull(engine.findHint())
    }

    @Test
    fun newGameIsDeterministicForSameSeed() {
        val first = LianliankanEngine.newGame(Random(42)).tilesSnapshot
        val second = LianliankanEngine.newGame(Random(42)).tilesSnapshot
        assertEquals(first, second)
    }

    // ---------- 路径搜索 ----------

    @Test
    fun connectsTilesInSameRowWithZeroTurns() {
        val engine = engine(listOf(1, 0, 1), listOf(0, 0, 0))
        val path = engine.findPath(LianliankanCell(0, 0), LianliankanCell(0, 2)) ?: error("expected a direct path")
        assertEquals(0, path.turns)
        assertEquals(listOf(LianliankanPoint(0, 0), LianliankanPoint(0, 2)), path.points)
        assertPathClear(engine, path)
    }

    @Test
    fun connectsTilesInSameColumnWithZeroTurns() {
        val engine = engine(listOf(1, 0), listOf(0, 0), listOf(1, 0))
        val path = engine.findPath(LianliankanCell(0, 0), LianliankanCell(2, 0)) ?: error("expected a direct path")
        assertEquals(0, path.turns)
        assertEquals(listOf(LianliankanPoint(0, 0), LianliankanPoint(2, 0)), path.points)
        assertPathClear(engine, path)
    }

    @Test
    fun connectsTilesWithOneTurnThroughCorner() {
        val engine = engine(listOf(1, 0), listOf(0, 1))
        val path = engine.findPath(LianliankanCell(0, 0), LianliankanCell(1, 1)) ?: error("expected a one-turn path")
        assertEquals(1, path.turns)
        assertEquals(
            listOf(LianliankanPoint(0, 0), LianliankanPoint(0, 1), LianliankanPoint(1, 1)),
            path.points,
        )
        assertPathClear(engine, path)
    }

    @Test
    fun connectsTilesWithTwoTurnsDetouringAroundBlockers() {
        val engine = engine(
            listOf(1, 0, 2),
            listOf(0, 0, 0),
            listOf(2, 0, 1),
        )
        val path = engine.findPath(LianliankanCell(0, 0), LianliankanCell(2, 2)) ?: error("expected a two-turn path")
        assertEquals(2, path.turns)
        assertEquals(4, path.points.size)
        assertEquals(LianliankanPoint(0, 0), path.points.first())
        assertEquals(LianliankanPoint(2, 2), path.points.last())
        // 直连被 (0,2)/(2,0) 挡住，外圈被 (0,2) 与 (2,0) 封住，只能从第 1 行/第 1 列绕行。
        assertEquals(
            listOf(
                LianliankanPoint(0, 0),
                LianliankanPoint(1, 0),
                LianliankanPoint(1, 2),
                LianliankanPoint(2, 2),
            ),
            path.points,
        )
        assertPathClear(engine, path)
    }

    @Test
    fun returnsNullWhenNoPathExists() {
        val engine = engine(listOf(1, 2), listOf(2, 1))
        assertNull(engine.findPath(LianliankanCell(0, 0), LianliankanCell(1, 1)))
        assertNull(engine.findPath(LianliankanCell(0, 1), LianliankanCell(1, 0)))
        // 同一格不构成路径。
        assertNull(engine.findPath(LianliankanCell(0, 0), LianliankanCell(0, 0)))
    }

    @Test
    fun pathMayTravelThroughOuterBorder() {
        val engine = engine(
            listOf(1, 2, 1),
            listOf(2, 0, 2),
        )
        val path = engine.findPath(LianliankanCell(0, 0), LianliankanCell(0, 2)) ?: error("expected a border path")
        assertEquals(2, path.turns)
        assertEquals(
            listOf(
                LianliankanPoint(0, 0),
                LianliankanPoint(-1, 0),
                LianliankanPoint(-1, 2),
                LianliankanPoint(0, 2),
            ),
            path.points,
        )
        assertPathClear(engine, path)
    }

    @Test
    fun borderDetourIsBlockedWhenOtherTilesSealTheEdge() {
        // 整个棋盘铺满时，1 与 1 无法通过任何空隙相连。
        val engine = engine(
            listOf(1, 2, 3),
            listOf(2, 3, 1),
        )
        assertNull(engine.findPath(LianliankanCell(0, 0), LianliankanCell(1, 2)))
    }

    @Test
    fun findHintReturnsConnectablePairWithValidPath() {
        val engine = engine(
            listOf(1, 2, 1),
            listOf(2, 0, 2),
        )
        val hint = engine.findHint() ?: error("expected a hint")
        assertEquals(1, engine.tileAt(hint.first.row, hint.first.column))
        assertEquals(1, engine.tileAt(hint.second.row, hint.second.column))
        assertTrue(hint.path.turns <= 2)
        assertEquals(LianliankanPoint(hint.first.row, hint.first.column), hint.path.points.first())
        assertEquals(LianliankanPoint(hint.second.row, hint.second.column), hint.path.points.last())
        assertPathClear(engine, hint.path)
    }

    // ---------- 点击 / 配对 / 拒绝 ----------

    @Test
    fun matchingSamePairRemovesBothTilesAndCountsMove() {
        val engine = engine(listOf(1, 1), listOf(2, 2))
        assertEquals(LianliankanTapResult.Selected, engine.tap(0, 0))
        assertEquals(LianliankanCell(0, 0), engine.selected)

        val result = assertMatched(engine.tap(0, 1))
        assertEquals(LianliankanCell(0, 0), result.first)
        assertEquals(LianliankanCell(0, 1), result.second)
        assertEquals(0, result.path.turns)
        assertFalse(result.autoShuffled)
        assertFalse(result.cleared)

        assertEquals(LianliankanEngine.EMPTY, engine.tileAt(0, 0))
        assertEquals(LianliankanEngine.EMPTY, engine.tileAt(0, 1))
        assertEquals(1, engine.moves)
        assertEquals(0, engine.misses)
        assertEquals(2, engine.remainingTiles)
        assertEquals(1, engine.remainingPairs)
        assertNull(engine.selected)

        val hint = engine.findHint() ?: error("remaining pair should still be connectable")
        assertEquals(LianliankanCell(1, 0), hint.first)
        assertEquals(LianliankanCell(1, 1), hint.second)
    }

    @Test
    fun tappingDifferentSymbolsReportsMismatchAndMovesSelection() {
        val engine = engine(listOf(1, 2), listOf(2, 2))
        assertEquals(LianliankanTapResult.Selected, engine.tap(0, 0))
        assertEquals(LianliankanTapResult.Mismatch, engine.tap(0, 1))
        assertEquals(LianliankanCell(0, 1), engine.selected)
        assertEquals(1, engine.misses)
        assertEquals(0, engine.moves)
        assertEquals(1, engine.tileAt(0, 0))
        assertEquals(2, engine.tileAt(0, 1))
        assertEquals(4, engine.remainingTiles)
    }

    @Test
    fun tappingUnconnectableSamePairReportsBlockedAndMovesSelection() {
        val engine = engine(listOf(1, 2), listOf(2, 1))
        assertEquals(LianliankanTapResult.Selected, engine.tap(0, 0))
        assertEquals(LianliankanTapResult.Blocked, engine.tap(1, 1))
        assertEquals(LianliankanCell(1, 1), engine.selected)
        assertEquals(1, engine.misses)
        assertEquals(0, engine.moves)
        assertEquals(4, engine.remainingTiles)
        assertEquals(1, engine.tileAt(0, 0))
        assertEquals(1, engine.tileAt(1, 1))
    }

    @Test
    fun tappingSelectedTileAgainDeselectsIt() {
        val engine = engine(listOf(1, 1), listOf(2, 2))
        assertEquals(LianliankanTapResult.Selected, engine.tap(0, 0))
        assertEquals(LianliankanTapResult.Deselected, engine.tap(0, 0))
        assertNull(engine.selected)
        assertEquals(0, engine.misses)
        assertEquals(0, engine.moves)
        assertEquals(4, engine.remainingTiles)
    }

    @Test
    fun tappingEmptyCellClearsSelection() {
        val engine = engine(listOf(1, 0), listOf(2, 2))
        assertEquals(LianliankanTapResult.Selected, engine.tap(0, 0))
        assertEquals(LianliankanTapResult.Deselected, engine.tap(0, 1))
        assertNull(engine.selected)
        assertEquals(0, engine.misses)
        assertEquals(3, engine.remainingTiles)
    }

    @Test
    fun tappingEmptyOrOutOfBoundsCellWithoutSelectionIsIgnored() {
        val engine = engine(listOf(1, 0), listOf(2, 2))
        assertEquals(LianliankanTapResult.Ignored, engine.tap(0, 1))
        assertEquals(LianliankanTapResult.Ignored, engine.tap(-1, 0))
        assertEquals(LianliankanTapResult.Ignored, engine.tap(0, 9))
        assertEquals(LianliankanTapResult.Ignored, engine.tap(9, 0))
        assertNull(engine.selected)
        assertEquals(0, engine.misses)
    }

    // ---------- 死局 / 洗牌 ----------

    @Test
    fun findHintReturnsNullOnDeadlockedBoard() {
        val engine = engine(listOf(1, 2), listOf(2, 1))
        assertNull(engine.findHint())
    }

    @Test
    fun manualShuffleRearrangesDeadlockedBoardAndPreservesTiles() {
        val engine = engine(listOf(1, 2), listOf(2, 1))
        assertNull(engine.findHint())

        assertTrue(engine.shuffle())
        assertEquals(1, engine.manualShuffles)
        assertEquals(0, engine.autoShuffles)
        assertEquals(4, engine.remainingTiles)
        assertEquals(2, engine.remainingPairs)

        val tiles = engine.tilesSnapshot
        assertEquals(2, tiles.count { it == 1 })
        assertEquals(2, tiles.count { it == 2 })
        val hint = engine.findHint() ?: error("shuffle must leave at least one valid pair")
        assertTrue(hint.path.turns <= 2)
        assertPathClear(engine, hint.path)
    }

    @Test
    fun manualShuffleClearsSelection() {
        val engine = engine(listOf(1, 2), listOf(2, 1))
        engine.tap(0, 0)
        assertNotNull(engine.selected)
        assertTrue(engine.shuffle())
        assertNull(engine.selected)
    }

    @Test
    fun manualShuffleOnConnectableBoardStillLeavesAValidPairAndKeepsTiles() {
        val engine = engine(listOf(1, 2), listOf(2, 2))
        assertTrue(engine.shuffle())
        assertEquals(1, engine.manualShuffles)
        assertEquals(0, engine.autoShuffles)
        val tiles = engine.tilesSnapshot
        assertEquals(1, tiles.count { it == 1 })
        assertEquals(3, tiles.count { it == 2 })
        assertEquals(4, engine.remainingTiles)
        assertNotNull(engine.findHint())
    }

    @Test
    fun shuffleReturnsFalseWhenFewerThanTwoTilesRemain() {
        val engine = engine(listOf(1, 1), listOf(0, 0))
        engine.tap(0, 0)
        val matched = assertMatched(engine.tap(0, 1))
        assertTrue(matched.cleared)
        assertTrue(engine.isWon)

        assertFalse(engine.shuffle())
        assertEquals(0, engine.manualShuffles)
        assertEquals(0, engine.autoShuffles)
        assertNull(engine.findHint())
    }

    @Test
    fun matchingPairThatDeadlocksBoardTriggersAutoShuffleWithValidPair() {
        // 消去右上/右下的 3 之后，剩下的 2×2 块 [[1,2],[2,1]] 是死局。
        val engine = engine(
            listOf(1, 2, 3),
            listOf(2, 1, 3),
        )
        assertEquals(LianliankanTapResult.Selected, engine.tap(0, 2))
        val result = assertMatched(engine.tap(1, 2))
        assertTrue("auto shuffle should be triggered after the board deadlocks", result.autoShuffled)
        assertFalse(result.cleared)

        assertEquals(1, engine.moves)
        assertEquals(1, engine.autoShuffles)
        assertEquals(0, engine.manualShuffles)
        assertEquals(4, engine.remainingTiles)
        assertEquals(2, engine.remainingPairs)

        val tiles = engine.tilesSnapshot
        assertEquals("symbol 1 count must be preserved", 2, tiles.count { it == 1 })
        assertEquals("symbol 2 count must be preserved", 2, tiles.count { it == 2 })
        assertEquals("symbol 3 must be gone", 0, tiles.count { it == 3 })

        val hint = engine.findHint() ?: error("auto shuffle must leave at least one valid pair")
        assertEquals(0, engine.moves - 1)
        assertPathClear(engine, hint.path)
    }

    // ---------- 通关 ----------

    @Test
    fun matchingFinalPairDetectsWin() {
        val engine = engine(listOf(1, 1), listOf(2, 2))
        engine.tap(0, 0)
        assertFalse(assertMatched(engine.tap(0, 1)).cleared)
        assertFalse(engine.isWon)

        engine.tap(1, 0)
        val finalResult = assertMatched(engine.tap(1, 1))
        assertTrue(finalResult.cleared)
        assertFalse(finalResult.autoShuffled)
        assertTrue(engine.isWon)
        assertEquals(2, engine.moves)
        assertEquals(0, engine.remainingTiles)
        assertEquals(0, engine.remainingPairs)
        assertNull(engine.findHint())
    }

    @Test
    fun newGameCanBeClearedByFollowingHints() {
        val engine = LianliankanEngine.newGame(Random(2025))
        var steps = 0
        while (!engine.isWon && steps < 80) {
            val hint = engine.findHint() ?: error("board without a hint before win at step $steps")
            assertTrue("hint path must use at most two turns", hint.path.turns <= 2)
            assertPathClear(engine, hint.path)
            assertEquals(LianliankanTapResult.Selected, engine.tap(hint.first.row, hint.first.column))
            val result = engine.tap(hint.second.row, hint.second.column)
            assertTrue("hint pair must connect at step $steps, got $result", result is LianliankanTapResult.Matched)
            steps++
        }
        assertTrue("board should be cleared by following hints", engine.isWon)
        assertEquals(32, engine.moves)
        assertEquals(0, engine.misses)
        assertEquals(0, engine.remainingTiles)
        assertEquals(0, engine.remainingPairs)
    }

    // ---------- 计分 ----------

    @Test
    fun scoringStartsAtBaseAndAppliesPenalties() {
        assertEquals(1000, LianliankanScoring.scoreFor(moves = 0, manualShuffles = 0, hints = 0, won = false))
        assertEquals(970, LianliankanScoring.scoreFor(moves = 10, manualShuffles = 0, hints = 0, won = false))
        assertEquals(960, LianliankanScoring.scoreFor(moves = 0, manualShuffles = 2, hints = 0, won = false))
        assertEquals(970, LianliankanScoring.scoreFor(moves = 0, manualShuffles = 0, hints = 1, won = false))
        assertEquals(
            984,
            LianliankanScoring.scoreFor(moves = 32, manualShuffles = 3, hints = 2, won = true),
        )
    }

    @Test
    fun scoringAddsWinBonusAndClampsAtMinimum() {
        assertEquals(1200, LianliankanScoring.scoreFor(moves = 0, manualShuffles = 0, hints = 0, won = true))
        assertEquals(1104, LianliankanScoring.scoreFor(moves = 32, manualShuffles = 0, hints = 0, won = true))
        assertEquals(
            100,
            LianliankanScoring.scoreFor(moves = 100, manualShuffles = 50, hints = 10, won = false),
        )
        assertEquals(
            300,
            LianliankanScoring.scoreFor(moves = 100, manualShuffles = 50, hints = 100, won = true),
        )
    }
}
