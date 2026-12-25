package com.playbox.app.games.match3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class Match3EngineTest {

    /**
     * 3x4 测试棋盘：初始无三连。
     * 交换 (0,2)=2 与 (1,2)=1 后，第 0 行变成 1,1,1,1（四连）；交换 (0,0) 与 (1,0) 不产生三连。
     */
    private fun fourRunSwapGrid(): List<List<Int>> = listOf(
        listOf(1, 1, 2, 1),
        listOf(2, 3, 1, 3),
        listOf(3, 2, 3, 2),
    )

    /**
     * 6x4 连锁测试棋盘：初始无三连。
     * 交换 (3,3)=1 与 (4,3)=2 后，第 3 行第 1..3 列形成 2,2,2 消除；
     * 下落补充后第 3 行第 0..2 列必然形成 3,3,3 的第二段连锁（与随机补充无关）。
     */
    private fun cascadeGrid(): List<List<Int>> = listOf(
        listOf(4, 1, 2, 5),
        listOf(1, 2, 4, 3),
        listOf(2, 3, 3, 1),
        listOf(3, 2, 2, 1),
        listOf(4, 4, 1, 2),
        listOf(5, 5, 3, 4),
    )

    @Test
    fun `new game starts clean playable and deterministic for a seed`() {
        for (seed in listOf(0, 1, 7, 42, 123, 2026)) {
            val engine = Match3Engine(seed = seed)
            assertEquals(8, engine.rows)
            assertEquals(8, engine.cols)
            assertEquals(64, engine.grid.size)
            assertEquals(6, engine.colorCount)
            assertTrue("seed=$seed 颜色越界", engine.grid.all { it in 1..Match3Engine.DEFAULT_COLOR_COUNT })
            assertEquals(Match3Engine.DEFAULT_MOVES, engine.movesLeft)
            assertEquals(0, engine.score)
            assertFalse(engine.isGameOver)
            assertTrue("seed=$seed 初始棋盘不应有现成三连", engine.findMatches().isEmpty())
            assertFalse(engine.hasMatch())
            assertNotNull("seed=$seed 初始棋盘应至少有一步可行交换", engine.findValidMove())
            assertTrue("seed=$seed 初始棋盘应至少有一步可行交换", engine.hasValidMove)
        }

        // 相同种子（或等价的 Random(seed)）得到完全相同的开局与后续结果
        assertEquals(Match3Engine(seed = 7).grid, Match3Engine(seed = 7).grid)
        assertEquals(Match3Engine(seed = 7).grid, Match3Engine(random = Random(7)).grid)
        assertEquals(Match3Engine.newGame(Random(7)).grid, Match3Engine(seed = 7).grid)
        assertNotEquals(Match3Engine(seed = 7).grid, Match3Engine(seed = 8).grid)
    }

    @Test
    fun `findMatches detects horizontal vertical and long runs`() {
        val runs = Match3Engine.fromGrid(
            listOf(
                listOf(1, 1, 1, 2, 3, 4),
                listOf(2, 3, 4, 1, 2, 3),
                listOf(3, 5, 1, 2, 3, 4),
                listOf(4, 5, 2, 3, 4, 1),
                listOf(5, 5, 3, 4, 1, 2),
            ),
        )
        assertEquals(
            setOf(
                Match3Cell(0, 0), Match3Cell(0, 1), Match3Cell(0, 2),
                Match3Cell(2, 1), Match3Cell(3, 1), Match3Cell(4, 1),
            ),
            runs.findMatches(),
        )
        assertTrue(runs.hasMatch())

        val fourRun = Match3Engine.fromGrid(
            listOf(
                listOf(2, 2, 2, 2, 3),
                listOf(1, 3, 1, 3, 1),
                listOf(3, 1, 3, 1, 2),
            ),
        )
        assertEquals(
            setOf(Match3Cell(0, 0), Match3Cell(0, 1), Match3Cell(0, 2), Match3Cell(0, 3)),
            fourRun.findMatches(),
        )

        val clean = Match3Engine.fromGrid(
            listOf(
                listOf(1, 2, 3),
                listOf(2, 3, 1),
                listOf(3, 1, 2),
            ),
        )
        assertTrue(clean.findMatches().isEmpty())
        assertFalse(clean.hasMatch())
        assertNull(clean.findValidMove())
    }

    @Test
    fun `invalid swap is reverted without spending a move and bad inputs are ignored`() {
        val engine = Match3Engine.fromGrid(fourRunSwapGrid(), random = Random(0), movesLimit = 10)
        val initial = engine.grid

        val result = engine.swap(Match3Cell(0, 0), Match3Cell(1, 0))
        assertTrue(result is Match3ActionResult.NoMatch)
        val noMatch = result as Match3ActionResult.NoMatch
        assertEquals(Match3Cell(0, 0), noMatch.first)
        assertEquals(Match3Cell(1, 0), noMatch.second)
        assertEquals("无效交换后棋盘必须恢复原样", initial, engine.grid)
        assertEquals(10, engine.movesLeft)
        assertEquals(0, engine.score)
        assertNull(engine.selected)

        // 非相邻 / 原地 / 越界 / 空滑动一律忽略
        assertEquals(Match3ActionResult.Ignored, engine.swap(Match3Cell(0, 0), Match3Cell(0, 2)))
        assertEquals(Match3ActionResult.Ignored, engine.swap(Match3Cell(0, 2), Match3Cell(0, 2)))
        assertEquals(Match3ActionResult.Ignored, engine.swap(Match3Cell(0, 0), Match3Cell(0, -1)))
        assertEquals(Match3ActionResult.Ignored, engine.swap(Match3Cell(2, 3), Match3Cell(3, 3)))
        assertEquals(Match3ActionResult.Ignored, engine.tap(3, 0))
        assertEquals(Match3ActionResult.Ignored, engine.swipe(0, 0, 2, 0))
        assertEquals(Match3ActionResult.Ignored, engine.swipe(0, 0, 0, 0))
        assertEquals(Match3ActionResult.Ignored, engine.swipe(-1, 0, 0, 0))

        assertNull(engine.selected)
        assertEquals(initial, engine.grid)
        assertEquals(10, engine.movesLeft)
        assertEquals(0, engine.score)
        assertNotNull(engine.findValidMove())
    }

    @Test
    fun `valid swap clears four tiles refills the board and spends one move`() {
        val engine = Match3Engine.fromGrid(fourRunSwapGrid(), random = Random(0), movesLimit = 10)
        val result = engine.swap(Match3Cell(0, 2), Match3Cell(1, 2))
        assertTrue(result is Match3ActionResult.Matched)
        val swap = (result as Match3ActionResult.Matched).swap

        assertEquals(Match3Cell(0, 2), swap.first)
        assertEquals(Match3Cell(1, 2), swap.second)
        assertTrue(swap.cascades.isNotEmpty())
        assertEquals(1, swap.cascades.first().combo)
        assertEquals(
            "首次结算应清除第 0 行四连 1",
            listOf(Match3Cell(0, 0), Match3Cell(0, 1), Match3Cell(0, 2), Match3Cell(0, 3)),
            swap.cascades.first().cleared,
        )
        assertEquals("四连基础得分为 4 × 10", 40, swap.cascades.first().scoreGained)

        swap.cascades.forEachIndexed { index, cascade ->
            assertEquals(index + 1, cascade.combo)
            assertTrue(cascade.cleared.isNotEmpty())
            assertEquals(
                "第 ${index + 1} 段连击每格 ${Match3Engine.BASE_TILE_SCORE * (index + 1)} 分",
                cascade.cleared.size * Match3Engine.BASE_TILE_SCORE * (index + 1),
                cascade.scoreGained,
            )
        }
        assertEquals(swap.cascades.sumOf { it.scoreGained }, swap.scoreGained)
        assertTrue(swap.scoreGained >= 40)
        assertEquals(swap.scoreGained, engine.score)
        assertEquals(9, swap.movesLeft)
        assertEquals(9, engine.movesLeft)
        assertFalse(swap.isGameOver)

        // 补充与全部连锁结束后：无空位、无残留三连、仍可继续游戏
        assertTrue(engine.grid.none { it == Match3Engine.EMPTY })
        assertTrue(engine.grid.all { it in 1..3 })
        assertTrue(engine.findMatches().isEmpty())
        assertTrue(engine.hasValidMove)
        assertFalse(engine.isGameOver)
    }

    @Test
    fun `cascade chain keeps clearing refilled runs with increasing combo multiplier`() {
        val engine = Match3Engine.fromGrid(cascadeGrid(), random = Random(0), movesLimit = 5)
        val result = engine.swap(Match3Cell(3, 3), Match3Cell(4, 3))
        assertTrue(result is Match3ActionResult.Matched)
        val swap = (result as Match3ActionResult.Matched).swap

        assertTrue("应至少触发两段连锁，实际 ${swap.cascades.size}", swap.cascades.size >= 2)

        assertEquals(1, swap.cascades[0].combo)
        assertEquals(
            listOf(Match3Cell(3, 1), Match3Cell(3, 2), Match3Cell(3, 3)),
            swap.cascades[0].cleared,
        )
        assertEquals(30, swap.cascades[0].scoreGained)

        // 下落补充后，原有棋子必然在第 3 行第 0..2 列形成第二段三连
        val second = swap.cascades[1]
        assertEquals(2, second.combo)
        assertTrue(second.cleared.contains(Match3Cell(3, 0)))
        assertTrue(second.cleared.contains(Match3Cell(3, 1)))
        assertTrue(second.cleared.contains(Match3Cell(3, 2)))
        assertEquals(second.cleared.size * 20, second.scoreGained)
        assertTrue(second.scoreGained >= 60)

        swap.cascades.forEachIndexed { index, cascade ->
            assertEquals(index + 1, cascade.combo)
            assertEquals(
                cascade.cleared.size * Match3Engine.BASE_TILE_SCORE * (index + 1),
                cascade.scoreGained,
            )
        }
        assertEquals(swap.cascades.sumOf { it.scoreGained }, swap.scoreGained)
        assertEquals(swap.scoreGained, engine.score)
        assertEquals(4, swap.movesLeft)
        assertEquals(4, engine.movesLeft)
        assertFalse(swap.isGameOver)

        assertTrue(engine.grid.none { it == Match3Engine.EMPTY })
        assertTrue(engine.grid.all { it in 1..5 })
        assertTrue(engine.findMatches().isEmpty())
        assertTrue(engine.hasValidMove)
        assertFalse(engine.isGameOver)
    }

    @Test
    fun `tap selects deselects and swaps adjacent tiles`() {
        val engine = Match3Engine.fromGrid(fourRunSwapGrid(), random = Random(0), movesLimit = 10)
        val initial = engine.grid

        assertEquals(Match3ActionResult.Selected(Match3Cell(0, 0)), engine.tap(0, 0))
        assertEquals(Match3Cell(0, 0), engine.selected)

        // 相邻但无三连：换回、不扣步数、清空选中
        val invalid = engine.tap(1, 0)
        assertTrue(invalid is Match3ActionResult.NoMatch)
        assertEquals(initial, engine.grid)
        assertEquals(10, engine.movesLeft)
        assertEquals(0, engine.score)
        assertNull(engine.selected)

        // 选中 → 点不相邻格子改为选中新格 → 再点同一格取消
        assertEquals(Match3ActionResult.Selected(Match3Cell(0, 0)), engine.tap(0, 0))
        assertEquals(Match3ActionResult.Selected(Match3Cell(0, 3)), engine.tap(0, 3))
        assertEquals(Match3Cell(0, 3), engine.selected)
        assertEquals(Match3ActionResult.Deselected, engine.tap(0, 3))
        assertNull(engine.selected)

        // 选中 (0,2) 后点相邻的 (1,2)：触发四连消除
        assertEquals(Match3ActionResult.Selected(Match3Cell(0, 2)), engine.tap(0, 2))
        val result = engine.tap(1, 2)
        assertTrue(result is Match3ActionResult.Matched)
        val swap = (result as Match3ActionResult.Matched).swap
        assertEquals(Match3Cell(0, 2), swap.first)
        assertEquals(Match3Cell(1, 2), swap.second)
        assertNull(engine.selected)
        assertEquals(9, engine.movesLeft)
        assertTrue(engine.score >= 40)
        assertFalse(engine.isGameOver)
    }

    @Test
    fun `swipe swaps adjacent tiles and ignores invalid gestures`() {
        val engine = Match3Engine.fromGrid(fourRunSwapGrid(), random = Random(0), movesLimit = 10)
        val initial = engine.grid

        // 非相邻 / 原地 / 越界滑动：忽略
        assertEquals(Match3ActionResult.Ignored, engine.swipe(0, 0, 2, 0))
        assertEquals(Match3ActionResult.Ignored, engine.swipe(0, 0, 0, 0))
        assertEquals(Match3ActionResult.Ignored, engine.swipe(0, -1, 0, 0))
        assertNull(engine.selected)
        assertEquals(initial, engine.grid)
        assertEquals(10, engine.movesLeft)

        // 相邻但无三连：换回且不扣步数
        val invalid = engine.swipe(0, 0, 1, 0)
        assertTrue(invalid is Match3ActionResult.NoMatch)
        assertEquals(initial, engine.grid)
        assertEquals(10, engine.movesLeft)
        assertEquals(0, engine.score)
        assertNull(engine.selected)

        // 向上滑：起点 (1,2) 作为第一格，终点 (0,2) 作为第二格
        val valid = engine.swipe(1, 2, 0, 2)
        assertTrue(valid is Match3ActionResult.Matched)
        val swap = (valid as Match3ActionResult.Matched).swap
        assertEquals(Match3Cell(1, 2), swap.first)
        assertEquals(Match3Cell(0, 2), swap.second)
        assertEquals(9, engine.movesLeft)
        assertTrue(engine.score >= 40)
        assertNull(engine.selected)
        assertFalse(engine.isGameOver)
    }

    @Test
    fun `moves exhausted ends the game and target score decides win or loss`() {
        val winEngine = Match3Engine.fromGrid(
            fourRunSwapGrid(),
            random = Random(0),
            movesLimit = 1,
            targetScore = 40,
        )
        assertEquals(1, winEngine.movesLeft)
        assertNotNull(winEngine.findValidMove())

        val winResult = winEngine.swap(Match3Cell(0, 2), Match3Cell(1, 2))
        assertTrue(winResult is Match3ActionResult.Matched)
        val winSwap = (winResult as Match3ActionResult.Matched).swap
        assertTrue(winSwap.scoreGained >= 40)
        assertEquals(0, winSwap.movesLeft)
        assertEquals(0, winEngine.movesLeft)
        assertTrue(winSwap.isGameOver)
        assertFalse("步数耗尽时不再触发重排", winSwap.reshuffled)
        assertTrue(winEngine.isGameOver)
        assertTrue("得分达到目标分即挑战成功", winEngine.isWon)
        assertEquals(winSwap.scoreGained, winEngine.score)

        // 步数耗尽后任何操作都被忽略，棋盘与分数不再变化
        val finalGrid = winEngine.grid
        assertEquals(Match3ActionResult.Ignored, winEngine.tap(0, 0))
        assertEquals(Match3ActionResult.Ignored, winEngine.swipe(0, 2, 1, 2))
        assertEquals(Match3ActionResult.Ignored, winEngine.swap(Match3Cell(0, 2), Match3Cell(1, 2)))
        assertNull(winEngine.findValidMove())
        assertFalse(winEngine.hasValidMove)
        assertEquals(finalGrid, winEngine.grid)
        assertEquals(0, winEngine.movesLeft)
        assertEquals(winSwap.scoreGained, winEngine.score)

        // 同一盘面、目标分极高：步数耗尽但未达标，不判定胜利
        val loseEngine = Match3Engine.fromGrid(
            fourRunSwapGrid(),
            random = Random(0),
            movesLimit = 1,
            targetScore = 100_000,
        )
        val loseResult = loseEngine.swap(Match3Cell(0, 2), Match3Cell(1, 2))
        assertTrue(loseResult is Match3ActionResult.Matched)
        val loseSwap = (loseResult as Match3ActionResult.Matched).swap
        assertTrue(loseSwap.isGameOver)
        assertTrue(loseEngine.isGameOver)
        assertFalse(loseEngine.isWon)
        assertTrue(loseEngine.score < 100_000)
    }
}
