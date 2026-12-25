package com.playbox.app.games.spider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 蜘蛛纸牌引擎测试：覆盖发牌结构、固定种子洗牌、合法/非法移动、选牌交互、
 * 空列与发牌规则、K→A 收牌、计分、获胜与无限撤销。
 */
class SpiderEngineTest {

    @Test
    fun `initial deal has spider shape and only top cards are face up`() {
        val engine = SpiderEngine(seed = 42L)
        val snapshot = engine.snapshot()

        assertEquals(listOf(6, 6, 6, 6, 5, 5, 5, 5, 5, 5), snapshot.tableau.map { it.size })
        assertEquals(SpiderEngine.STOCK_CARDS, engine.stockCount)
        assertEquals(SpiderEngine.STOCK_CARDS, snapshot.stock.size)

        val dealt = snapshot.tableau.flatten()
        assertEquals(SpiderEngine.TABLEAU_CARDS, dealt.size)
        val allCards = dealt + snapshot.stock
        assertEquals(SpiderEngine.CARD_COUNT, allCards.size)
        assertTrue(allCards.all { it.suit == SpiderSuit.SPADES })

        val rankCounts = allCards.groupingBy { it.rank }.eachCount()
        SpiderRank.entries.forEach { rank -> assertEquals(8, rankCounts[rank] ?: 0) }

        snapshot.tableau.forEach { column ->
            assertTrue(column.last().faceUp)
            assertTrue(column.dropLast(1).none { it.faceUp })
        }

        assertEquals(0, engine.moves)
        assertEquals(0, engine.completedSets)
        assertFalse(engine.won)
        assertFalse(engine.canUndo)
        assertTrue(engine.canDeal)
        assertNull(engine.selected)
    }

    @Test
    fun `seeded shuffle is deterministic and reset reproduces the same deal`() {
        val first = SpiderEngine(seed = 2024L)
        val second = SpiderEngine(seed = 2024L)
        assertEquals(first.snapshot(), second.snapshot())
        assertEquals(first.tableau, second.tableau)

        val other = SpiderEngine(seed = 2025L)
        assertTrue(first.snapshot() != other.snapshot())

        val engine = SpiderEngine(seed = 7L)
        val initial = engine.snapshot()

        assertTrue(engine.tapStock())
        assertTrue(initial != engine.snapshot())
        engine.restore(initial)
        assertEquals(initial, engine.snapshot())
        assertFalse(engine.canUndo)

        engine.reset(seed = 7L)
        assertEquals(initial, engine.snapshot())
        assertEquals(0, engine.moves)
        assertEquals(0, engine.completedSets)
        assertFalse(engine.canUndo)
    }

    @Test
    fun `stack moves follow descending run and rank rules and expose the card underneath`() {
        val engine = SpiderEngine(
            board(
                tableau = listOf(
                    listOf(card(3, faceUp = false), card(9), card(8), card(7)),
                    pile(10),
                    pile(7, 6),
                    pile(9, 7, 6),
                    emptyList(),
                    pile(9),
                ),
            ),
        )

        // [9,8,7] onto 10；[8,7] onto 9；单张 7 不能放到 9 上。
        assertTrue(engine.canMove(0, 1, 1))
        assertTrue(engine.canMove(0, 2, 5))
        assertFalse(engine.canMove(0, 3, 5))
        // 8 不能放到 6 上；不能移动含暗牌的牌组；不能移到原列。
        assertFalse(engine.canMove(0, 2, 2))
        assertFalse(engine.canMove(0, 0, 1))
        assertFalse(engine.canMove(0, 1, 0))
        // 空列可以接收任意合法牌组，但 [9,7,6] 不是连续递减牌组。
        assertTrue(engine.canMove(0, 1, 4))
        assertFalse(engine.canMove(3, 0, 4))
        assertTrue(engine.canMove(3, 1, 4))
        assertFalse(engine.canMove(3, 2, 5))
        assertEquals(0, engine.moves)

        val initial = engine.snapshot()
        assertTrue(engine.move(0, 1, 1))
        assertEquals(listOf(card(3)), engine.tableau[0])
        assertEquals(pile(10, 9, 8, 7), engine.tableau[1])
        assertEquals(1, engine.moves)
        assertNull(engine.selected)
        assertTrue(engine.canUndo)

        // 非法移动不改变牌面，也不增加步数。
        val afterMove = engine.snapshot()
        assertFalse(engine.move(0, 0, 2))
        assertEquals(afterMove, engine.snapshot())
        assertEquals(1, engine.moves)

        // 撤销恢复全部状态，撤销栈清空后再撤销返回 false。
        assertTrue(engine.undo())
        assertEquals(initial, engine.snapshot())
        assertFalse(engine.canUndo)
        assertFalse(engine.undo())

        // 移动 [7,6] 到空列：来源列剩余牌保持原样。
        assertTrue(engine.move(3, 1, 4))
        assertEquals(pile(9), engine.tableau[3])
        assertEquals(pile(7, 6), engine.tableau[4])
        assertEquals(1, engine.moves)

        // 撤销后移动部分牌组 [8,7] 到 9 上：露出的 9 本来就是明牌，不改变其朝向。
        assertTrue(engine.undo())
        assertTrue(engine.move(0, 2, 5))
        assertEquals(listOf(card(3, faceUp = false), card(9)), engine.tableau[0])
        assertEquals(pile(9, 8, 7), engine.tableau[5])
        assertEquals(1, engine.moves)
    }

    @Test
    fun `tap flow selects and reselects runs, cancels, and moves to targets`() {
        val engine = SpiderEngine(
            board(
                tableau = listOf(
                    pile(8, 7),
                    pile(9),
                    pile(6, 5),
                    emptyList(),
                    listOf(card(2, faceUp = false), card(4)),
                ),
            ),
        )

        assertFalse(engine.tapCard(0, 5))
        assertFalse(engine.tapCard(4, 0))

        // 选整段 [8,7]，再点同列下方 7 改选 [7]，点回 8 改选 [8,7]，再点一次取消。
        assertTrue(engine.tapCard(0, 0))
        assertEquals(SpiderSelection(0, 0), engine.selected)
        assertTrue(engine.tapCard(0, 1))
        assertEquals(SpiderSelection(0, 1), engine.selected)
        assertTrue(engine.tapCard(0, 0))
        assertEquals(SpiderSelection(0, 0), engine.selected)
        assertTrue(engine.tapCard(0, 0))
        assertNull(engine.selected)

        assertTrue(engine.tapCard(0, 0))
        // 目标列顶为 4，不能放 [8,7]；点中的是暗牌，无法改选，保持原选中。
        assertFalse(engine.tapCard(4, 0))
        assertEquals(SpiderSelection(0, 0), engine.selected)
        assertEquals(0, engine.moves)

        // 目标列顶为 5，不能放 [8,7]；点中的 [6,5] 本身可选，改选第 2 列。
        assertTrue(engine.tapCard(2, 0))
        assertEquals(SpiderSelection(2, 0), engine.selected)
        assertEquals(0, engine.moves)

        // 点原列空白处取消选中，再选 [6,5] 并放入空列。
        assertTrue(engine.tapColumnBackground(2))
        assertNull(engine.selected)
        assertTrue(engine.tapCard(2, 0))
        assertTrue(engine.tapColumnBackground(3))
        assertNull(engine.selected)
        assertEquals(1, engine.moves)
        assertTrue(engine.tableau[2].isEmpty())
        assertEquals(pile(6, 5), engine.tableau[3])

        // 选中 [8,7]，点第 1 列（列顶 9）整组移过去。
        assertTrue(engine.tapCard(0, 0))
        assertTrue(engine.tapCard(1, 0))
        assertNull(engine.selected)
        assertEquals(2, engine.moves)
        assertTrue(engine.tableau[0].isEmpty())
        assertEquals(pile(9, 8, 7), engine.tableau[1])

        // 没有选中牌组时点空列不产生操作。
        assertFalse(engine.tapColumnBackground(0))

        // 选中第 1 列的 [8,7]，点空列放入。
        assertTrue(engine.tapCard(1, 1))
        assertEquals(SpiderSelection(1, 1), engine.selected)
        assertTrue(engine.tapColumnBackground(0))
        assertEquals(3, engine.moves)
        assertEquals(pile(8, 7), engine.tableau[0])
        assertEquals(pile(9), engine.tableau[1])
    }

    @Test
    fun `stock deal needs no empty column and deals one card to each column`() {
        // 发牌顺序：每列依次拿到牌堆顶的牌；牌堆顶在列表末尾。
        val first = SpiderEngine(
            board(
                tableau = List(SpiderEngine.COLUMN_COUNT) { pile(5) },
                stock = (1..10).map { card(it) },
            ),
        )
        assertTrue(first.canDeal)
        assertTrue(first.tapStock())
        assertEquals(0, first.stockCount)
        assertEquals(1, first.moves)
        assertEquals(0, first.completedSets)
        assertFalse(first.canDeal)
        assertFalse(first.tapStock())
        first.tableau.forEach { column ->
            assertEquals(2, column.size)
            assertTrue(column.last().faceUp)
        }
        assertEquals(SpiderRank.TEN, first.tableau[0].last().rank)
        assertEquals(SpiderRank.ACE, first.tableau[SpiderEngine.COLUMN_COUNT - 1].last().rank)

        // 有空列时禁止发牌；把牌组移入空列后即可发牌。
        val blocked = SpiderEngine(
            board(
                tableau = listOf(emptyList(), pile(6, 5)) + List(8) { pile(7) },
                stock = List(10) { card(4) },
            ),
        )
        assertFalse(blocked.canDeal)
        assertFalse(blocked.tapStock())
        assertEquals(10, blocked.stockCount)
        assertEquals(0, blocked.moves)
        assertTrue(blocked.move(1, 1, 0))
        assertEquals(pile(5), blocked.tableau[0])
        assertEquals(pile(6), blocked.tableau[1])
        assertTrue(blocked.canDeal)
        assertTrue(blocked.tapStock())
        assertEquals(0, blocked.stockCount)
        assertEquals(2, blocked.moves)
        assertTrue(blocked.tableau.none { it.isEmpty() })

        // 牌堆不足 10 张时不能发牌。
        val short = SpiderEngine(
            board(
                tableau = List(SpiderEngine.COLUMN_COUNT) { pile(5) },
                stock = List(9) { card(4) },
            ),
        )
        assertFalse(short.canDeal)
        assertFalse(short.tapStock())
        assertEquals(9, short.stockCount)

        // 发牌同样会触发 K→A 收牌：第 0 列拿到牌堆顶的 A，凑成 K→A 后收走。
        val completing = SpiderEngine(
            board(
                tableau = listOf(pile(13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2)) + List(9) { pile(9) },
                stock = List(9) { card(5) } + card(1),
            ),
        )
        assertTrue(completing.canDeal)
        assertTrue(completing.tapStock())
        assertTrue(completing.tableau[0].isEmpty())
        assertEquals(1, completing.completedSets)
        assertEquals(0, completing.stockCount)
        assertEquals(1, completing.moves)
        assertFalse(completing.won)
        assertEquals(pile(9, 5), completing.tableau[1])
        assertEquals(
            SpiderEngine.BASE_SCORE + SpiderEngine.SET_BONUS - SpiderEngine.MOVE_PENALTY,
            completing.score(),
        )
    }

    @Test
    fun `completed K to A run is removed and scores a set while exposing cards below`() {
        val engine = SpiderEngine(
            board(
                tableau = listOf(
                    listOf(card(5, faceUp = false)) + pile(13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3),
                    pile(2),
                    pile(1),
                ),
            ),
        )
        assertEquals(0, engine.completedSets)
        assertFalse(engine.won)

        // 先把 2 放到 3 上：组成 K→2，还差 A，不触发收牌。
        assertTrue(engine.move(1, 0, 0))
        assertEquals(13, engine.tableau[0].size)
        assertEquals(0, engine.completedSets)
        assertEquals(1, engine.moves)
        assertEquals(SpiderEngine.BASE_SCORE - SpiderEngine.MOVE_PENALTY, engine.score())

        // 再把 A 放到 2 上：K→A 收走，下方的暗牌 5 自动翻开。
        assertTrue(engine.move(2, 0, 0))
        assertEquals(listOf(card(5)), engine.tableau[0])
        assertTrue(engine.tableau[1].isEmpty())
        assertTrue(engine.tableau[2].isEmpty())
        assertEquals(1, engine.completedSets)
        assertEquals(2, engine.moves)
        assertFalse(engine.won)
        assertEquals(
            SpiderEngine.BASE_SCORE + SpiderEngine.SET_BONUS - 2 * SpiderEngine.MOVE_PENALTY,
            engine.score(),
        )

        // 撤销收牌这一步，恢复到 K→2 与 A 的状态。
        assertTrue(engine.undo())
        assertEquals(0, engine.completedSets)
        assertEquals(1, engine.moves)
        assertEquals(13, engine.tableau[0].size)
        assertEquals(pile(1), engine.tableau[2])

        // 得分公式：基础分 + 每组奖励 - 每步扣分；步数过多时不低于最低分。
        val partial = SpiderEngine(SpiderBoard(completedSets = 3, moves = 10))
        assertEquals(
            SpiderEngine.BASE_SCORE + 3 * SpiderEngine.SET_BONUS - 10 * SpiderEngine.MOVE_PENALTY,
            partial.score(),
        )
        val floor = SpiderEngine(SpiderBoard(moves = 1000))
        assertEquals(SpiderEngine.MIN_SCORE, floor.score())
    }

    @Test
    fun `winning at eight sets blocks further play and undo restores the position`() {
        val engine = SpiderEngine(
            board(
                tableau = listOf(
                    listOf(card(5, faceUp = false)) + pile(13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2),
                    pile(1),
                ),
                completedSets = 7,
            ),
        )
        assertFalse(engine.won)
        assertEquals(7, engine.completedSets)

        // 把 A 放到 2 上：收齐第 8 组。
        assertTrue(engine.move(1, 0, 0))
        assertTrue(engine.won)
        assertEquals(8, engine.completedSets)
        assertEquals(1, engine.moves)
        assertEquals(listOf(card(5)), engine.tableau[0])
        assertTrue(engine.tableau[1].isEmpty())
        assertEquals(
            SpiderEngine.BASE_SCORE + SpiderEngine.SETS_TO_WIN * SpiderEngine.SET_BONUS - SpiderEngine.MOVE_PENALTY,
            engine.score(),
        )

        // 获胜后拒绝一切操作。
        assertFalse(engine.tapStock())
        assertFalse(engine.tapCard(0, 0))
        assertFalse(engine.tapColumnBackground(0))
        assertFalse(engine.canMove(0, 0, 1))
        assertFalse(engine.move(0, 0, 1))
        assertFalse(engine.canDeal)
        assertEquals(1, engine.moves)
        assertTrue(engine.canUndo)

        // 撤销最后一步，回到 7 组完成的状态，可以再次获胜。
        assertTrue(engine.undo())
        assertFalse(engine.won)
        assertEquals(7, engine.completedSets)
        assertEquals(0, engine.moves)
        assertEquals(13, engine.tableau[0].size)
        assertEquals(pile(1), engine.tableau[1])
        assertFalse(engine.canUndo)
        assertFalse(engine.undo())

        assertTrue(engine.move(1, 0, 0))
        assertTrue(engine.won)
        assertEquals(8, engine.completedSets)

        // 预设已完成 8 组的牌面直接视为获胜。
        val presetWin = SpiderEngine(SpiderBoard(completedSets = 8))
        assertTrue(presetWin.won)
        assertFalse(presetWin.canDeal)
    }

    @Test
    fun `undo stack is unlimited and restores more than one hundred operations`() {
        val engine = SpiderEngine(
            board(
                tableau = listOf(pile(9, 8, 7), emptyList()),
            ),
        )
        val initial = engine.snapshot()

        // 整段 [9,8,7] 在两列之间来回移动 60 个来回，共 120 步。
        repeat(60) {
            assertTrue(engine.move(0, 0, 1))
            assertTrue(engine.move(1, 0, 0))
        }
        assertEquals(120, engine.moves)
        assertTrue(engine.canUndo)

        repeat(120) { assertTrue(engine.undo()) }
        assertFalse(engine.canUndo)
        assertFalse(engine.undo())
        assertEquals(0, engine.moves)
        assertFalse(engine.won)
        assertEquals(0, engine.completedSets)
        assertEquals(initial, engine.snapshot())
    }

    private fun card(rank: Int, faceUp: Boolean = true): SpiderCard =
        SpiderCard(SpiderSuit.SPADES, SpiderRank.fromValue(rank), faceUp = faceUp)

    private fun pile(vararg ranks: Int): List<SpiderCard> = ranks.map { card(it) }

    private fun board(
        tableau: List<List<SpiderCard>>,
        stock: List<SpiderCard> = emptyList(),
        completedSets: Int = 0,
        moves: Int = 0,
    ): SpiderBoard = SpiderBoard(
        tableau = tableau + List((SpiderEngine.COLUMN_COUNT - tableau.size).coerceAtLeast(0)) {
            emptyList<SpiderCard>()
        },
        stock = stock,
        completedSets = completedSets,
        moves = moves,
    )
}
