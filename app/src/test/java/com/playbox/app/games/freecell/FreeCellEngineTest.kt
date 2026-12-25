package com.playbox.app.games.freecell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FreeCellEngine 单元测试：覆盖发牌、牌列移动、自由单元、基础牌堆、通关计分、
 * 撤销、快照/重置与点击交互语义。
 */
class FreeCellEngineTest {

    // ---------------------------------------------------------------------
    // 辅助构造
    // ---------------------------------------------------------------------

    private fun hearts(rank: Int) = FreeCellCard(FreeCellSuit.HEARTS, rank)
    private fun diamonds(rank: Int) = FreeCellCard(FreeCellSuit.DIAMONDS, rank)
    private fun clubs(rank: Int) = FreeCellCard(FreeCellSuit.CLUBS, rank)
    private fun spades(rank: Int) = FreeCellCard(FreeCellSuit.SPADES, rank)

    /** 用若干牌列构造预设局面，其余牌列自动补空。 */
    private fun board(vararg columns: List<FreeCellCard>): FreeCellBoard = FreeCellBoard(
        tableau = columns.toList() + List(TABLEAU_COUNT - columns.size) { emptyList<FreeCellCard>() },
    )

    // ---------------------------------------------------------------------
    // 测试
    // ---------------------------------------------------------------------

    @Test
    fun dealIsDeterministicAndDealsRoundRobinAcrossColumns() {
        val first = FreeCellEngine(seed = 2024L)
        val second = FreeCellEngine(seed = 2024L)
        val third = FreeCellEngine(seed = 2025L)

        assertEquals(first.snapshot(), second.snapshot())
        assertNotEquals(first.snapshot().tableau, third.snapshot().tableau)

        val snapshot = first.snapshot()
        assertEquals(listOf(7, 7, 7, 7, 6, 6, 6, 6), snapshot.tableau.map { it.size })
        assertEquals(FREE_CELL_COUNT, snapshot.freeCells.size)
        assertTrue(snapshot.freeCells.all { it == null })
        assertTrue(snapshot.foundations.all { it.isEmpty() })

        val allCards = snapshot.tableau.flatten()
        assertEquals(FREECELL_DECK_SIZE, allCards.size)
        assertEquals(FREECELL_DECK_SIZE, allCards.toSet().size)
        assertEquals(FreeCellSuit.entries.toSet(), allCards.map { it.suit }.toSet())

        assertEquals(0, first.moves)
        assertFalse(first.won)
        assertFalse(first.canUndo)
        assertEquals(0, first.score())
        assertNull(first.selected)

        // 指定发牌顺序时按行轮流发到 8 列：列 0 拿到下标 0, 8, 16, 24, 32, 40, 48。
        val engine = FreeCellEngine(defaultFreeCellDeck())
        val tableau = engine.snapshot().tableau
        assertEquals(
            listOf(hearts(1), hearts(9), diamonds(4), diamonds(12), clubs(7), spades(2), spades(10)),
            tableau[0],
        )
        // 列 5 拿到牌堆下标 5, 13, 21, 29, 37, 45。
        assertEquals(
            listOf(hearts(6), diamonds(1), diamonds(9), clubs(4), clubs(12), spades(7)),
            tableau[5],
        )
        assertEquals(7, tableau[3].size)
        assertEquals(6, tableau[7].size)
    }

    @Test
    fun tableauMovesFollowAlternatingColorDescendingRule() {
        // 列 0: [7♦]；列 1: [6♠]；列 2: [8♠]；列 3: [7♥]
        val engine = FreeCellEngine(
            board(listOf(diamonds(7)), listOf(spades(6)), listOf(spades(8)), listOf(hearts(7))),
        )

        // 6♠ 可以放到 7♦ 上（小 1 点且颜色相反）。
        assertTrue(engine.canMove(FreeCellSelection.Tableau(1), FreeCellSelection.Tableau(0)))
        // 6♠ 不能放到 8♠ 上（同色且点数不接续）。
        assertFalse(engine.canMove(FreeCellSelection.Tableau(1), FreeCellSelection.Tableau(2)))
        assertFalse(engine.move(FreeCellSelection.Tableau(1), FreeCellSelection.Tableau(2)))
        assertEquals(0, engine.moves)

        // 点击选牌后点目标列空白处：不合法时保留选中。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(1, 0))
        assertEquals(FreeCellSelection.Tableau(1), engine.selected)
        assertEquals(FreeCellTapResult.INVALID, engine.tapColumnBackground(2))
        assertEquals(FreeCellSelection.Tableau(1), engine.selected)
        assertEquals(0, engine.moves)

        // 点击合法的目标列：完成移动并清空选中。
        assertEquals(FreeCellTapResult.MOVED, engine.tapColumnBackground(0))
        assertNull(engine.selected)
        assertEquals(1, engine.moves)
        assertEquals(listOf(diamonds(7), spades(6)), engine.snapshot().tableau[0])
        assertTrue(engine.snapshot().tableau[1].isEmpty())

        // 7♥ 可以放到 8♠ 上（红 7 放到黑 8）。
        assertTrue(engine.canMove(FreeCellSelection.Tableau(3), FreeCellSelection.Tableau(2)))
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(3, 0))
        assertEquals(FreeCellTapResult.MOVED, engine.tapTableau(2, 0))
        assertEquals(listOf(spades(8), hearts(7)), engine.snapshot().tableau[2])
        assertEquals(2, engine.moves)
    }

    @Test
    fun freeCellHoldsOnlyOneCardAndCanReturnToTableau() {
        val engine = FreeCellEngine(board(listOf(clubs(5)), listOf(diamonds(9))))

        // 空自由单元在未选中时点击无效。
        assertEquals(FreeCellTapResult.IGNORED, engine.tapFreeCell(0))

        // 5♣ 放入自由单元 0。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(0, 0))
        assertEquals(FreeCellTapResult.MOVED, engine.tapFreeCell(0))
        assertEquals(clubs(5), engine.snapshot().freeCells[0])
        assertTrue(engine.snapshot().tableau[0].isEmpty())
        assertEquals(1, engine.moves)

        // 已占用的自由单元不能再放牌。
        assertFalse(engine.canMoveToFreeCell(diamonds(9), 0))
        assertFalse(engine.move(FreeCellSelection.Tableau(1), FreeCellSelection.FreeCellSlot(0)))
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(1, 0))
        assertEquals(FreeCellTapResult.SELECTED, engine.tapFreeCell(0))
        // 点击已占用的自由单元会改为选中其中的牌。
        assertEquals(FreeCellSelection.FreeCellSlot(0), engine.selected)
        assertEquals(1, engine.moves)

        // 另一个空自由单元可以放 9♦。
        assertEquals(FreeCellTapResult.DESELECTED, engine.tapFreeCell(0))
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(1, 0))
        assertEquals(FreeCellTapResult.MOVED, engine.tapFreeCell(1))
        assertEquals(diamonds(9), engine.snapshot().freeCells[1])
        assertEquals(2, engine.moves)

        // 自由单元里的牌可以拿回空牌列。
        assertNull(engine.selected)
        assertEquals(FreeCellTapResult.SELECTED, engine.tapFreeCell(0))
        assertEquals(FreeCellTapResult.MOVED, engine.tapColumnBackground(2))
        assertNull(engine.snapshot().freeCells[0])
        assertEquals(listOf(clubs(5)), engine.snapshot().tableau[2])
        assertEquals(3, engine.moves)
    }

    @Test
    fun foundationsAcceptNextCardOfMatchingSuitAndAllowPullBack() {
        // 列 0: [A♥]；列 1: [2♥]；列 2: [2♦]；列 3: [A♠]
        val engine = FreeCellEngine(
            board(listOf(hearts(1)), listOf(hearts(2)), listOf(diamonds(2)), listOf(spades(1))),
        )

        assertTrue(engine.canMoveToFoundation(hearts(1), 0))
        assertFalse(engine.canMoveToFoundation(hearts(1), 1))
        assertFalse(engine.canMoveToFoundation(hearts(2), 0))

        // 基础牌堆为空时，未选中点击无效。
        assertEquals(FreeCellTapResult.IGNORED, engine.tapFoundation(2))
        // A♥ 不能放进方块基础牌堆。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(0, 0))
        assertEquals(FreeCellTapResult.INVALID, engine.tapFoundation(1))
        assertEquals(FreeCellSelection.Tableau(0), engine.selected)
        // A♥ 放入红桃基础牌堆。
        assertEquals(FreeCellTapResult.MOVED, engine.tapFoundation(0))
        assertEquals(listOf(hearts(1)), engine.snapshot().foundations[0])
        assertEquals(1, engine.moves)

        // 2♥ 只有先有 A♥ 才能放。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(1, 0))
        assertEquals(FreeCellTapResult.MOVED, engine.tapFoundation(0))
        assertEquals(listOf(hearts(1), hearts(2)), engine.snapshot().foundations[0])
        assertEquals(2, engine.moves)

        // A♠ 放入黑桃基础牌堆。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(3, 0))
        assertEquals(FreeCellTapResult.MOVED, engine.tapFoundation(3))
        assertEquals(listOf(spades(1)), engine.snapshot().foundations[3])
        assertEquals(3, engine.moves)

        // 未选中时点击非空基础牌堆可选中顶牌，再点空牌列把它拉回来。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapFoundation(0))
        assertEquals(FreeCellSelection.Foundation(0), engine.selected)
        assertEquals(hearts(2), engine.selectedCard())
        assertEquals(FreeCellTapResult.MOVED, engine.tapColumnBackground(4))
        assertEquals(listOf(hearts(1)), engine.snapshot().foundations[0])
        assertEquals(listOf(hearts(2)), engine.snapshot().tableau[4])
        assertEquals(4, engine.moves)

        // 再次点击同一基础牌堆：第一次选中，第二次取消。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapFoundation(3))
        assertEquals(FreeCellTapResult.DESELECTED, engine.tapFoundation(3))
        assertNull(engine.selected)
    }

    @Test
    fun completingAllFoundationsWinsAndScores() {
        // 四个基础牌堆各已放好 A..Q，四张 K 分别位于列 0..3 顶部。
        val foundations = FreeCellSuit.entries.map { suit ->
            (1..12).map { rank -> FreeCellCard(suit, rank) }
        }
        val tableau = List(TABLEAU_COUNT) { index ->
            if (index < FOUNDATION_COUNT) {
                listOf(FreeCellCard(FreeCellSuit.entries[index], 13))
            } else {
                emptyList<FreeCellCard>()
            }
        }
        val engine = FreeCellEngine(FreeCellBoard(foundations = foundations, tableau = tableau))

        assertFalse(engine.won)
        assertEquals(0, engine.foundationCount)
        assertEquals(0, engine.score())

        for (index in 0 until 4) {
            assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(index, 0))
            assertEquals(FreeCellTapResult.MOVED, engine.tapFoundation(index))
            assertEquals(index + 1, engine.foundationCount)
            assertEquals(index + 1, engine.moves)
        }

        assertTrue(engine.won)
        assertEquals(4, engine.foundationCount)
        assertEquals(FreeCellSuit.entries.toSet(), engine.snapshot().foundations.map { it.last().suit }.toSet())
        // 4 步通关：1000 - 4 * 5 = 980。
        assertEquals(980, engine.score())
        assertNull(engine.selected)
        assertFalse(engine.canUndo)
        assertFalse(engine.undo())

        // 通关后所有交互与移动都被忽略。
        assertEquals(FreeCellTapResult.IGNORED, engine.tapTableau(0, 0))
        assertEquals(FreeCellTapResult.IGNORED, engine.tapFreeCell(0))
        assertEquals(FreeCellTapResult.IGNORED, engine.tapFoundation(0))
        assertEquals(FreeCellTapResult.IGNORED, engine.tapColumnBackground(4))
        assertFalse(engine.move(FreeCellSelection.Foundation(0), FreeCellSelection.Tableau(4)))

        // 重置回到预设开局，之后可重新通关。
        engine.reset()
        assertFalse(engine.won)
        assertEquals(0, engine.moves)
        assertEquals(0, engine.foundationCount)
        assertEquals(0, engine.score())
        assertTrue(engine.snapshot().foundations.all { it.size == 12 })

        // 步数很多时得分保底 100：先恢复一个步数为 300 的残局，再走 4 步通关。
        engine.restore(engine.snapshot().copy(moves = 300))
        for (index in 0 until 4) {
            assertTrue(engine.move(FreeCellSelection.Tableau(index), FreeCellSelection.Foundation(index)))
        }
        assertTrue(engine.won)
        assertEquals(304, engine.moves)
        assertEquals(100, engine.score())
    }

    @Test
    fun undoRestoresBoardMovesAndClearsSelection() {
        val engine = FreeCellEngine(
            board(listOf(diamonds(7)), listOf(spades(6)), listOf(clubs(9))),
        )

        // 6♠ -> 7♦；9♣ -> 自由单元 0。
        assertTrue(engine.move(FreeCellSelection.Tableau(1), FreeCellSelection.Tableau(0)))
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(2, 0))
        assertEquals(FreeCellTapResult.MOVED, engine.tapFreeCell(0))
        assertEquals(2, engine.moves)
        assertEquals(clubs(9), engine.snapshot().freeCells[0])

        // 选中一张牌后撤销：撤销成功且选中被清空。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(0, 1))
        assertEquals(FreeCellSelection.Tableau(0), engine.selected)
        assertTrue(engine.canUndo)
        assertTrue(engine.undo())
        assertNull(engine.selected)
        assertEquals(1, engine.moves)
        assertNull(engine.snapshot().freeCells[0])
        assertEquals(listOf(clubs(9)), engine.snapshot().tableau[2])

        // 再撤销回到开局。
        assertTrue(engine.undo())
        assertEquals(0, engine.moves)
        assertEquals(listOf(diamonds(7)), engine.snapshot().tableau[0])
        assertEquals(listOf(spades(6)), engine.snapshot().tableau[1])
        assertFalse(engine.canUndo)
        assertFalse(engine.undo())
    }

    @Test
    fun snapshotRestoreResetAndInvalidInputs() {
        val engine = FreeCellEngine(
            board(listOf(diamonds(7)), listOf(spades(6)), listOf(clubs(9))),
        )
        val initial = engine.snapshot()

        assertTrue(engine.move(FreeCellSelection.Tableau(1), FreeCellSelection.Tableau(0)))
        val afterMove = engine.snapshot()
        assertNotEquals(initial, afterMove)
        assertEquals(1, afterMove.moves)
        assertEquals(listOf(diamonds(7), spades(6)), afterMove.tableau[0])

        // 继续改变状态，再恢复到 afterMove。
        assertTrue(engine.move(FreeCellSelection.Tableau(2), FreeCellSelection.FreeCellSlot(0)))
        assertEquals(2, engine.moves)
        engine.restore(afterMove)
        assertEquals(afterMove, engine.snapshot())
        assertEquals(1, engine.moves)
        assertNull(engine.selected)
        assertFalse(engine.canUndo)
        assertFalse(engine.undo())

        // reset 回到初始预设局面。
        engine.reset()
        assertEquals(initial, engine.snapshot())
        assertFalse(engine.won)
        assertEquals(0, engine.moves)

        // 非法牌局：重复的牌。
        val duplicated = List(TABLEAU_COUNT) { index ->
            when (index) {
                0 -> listOf(hearts(1))
                1 -> listOf(hearts(1))
                else -> emptyList<FreeCellCard>()
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            FreeCellEngine(FreeCellBoard(tableau = duplicated))
        }

        // 非法牌堆：张数不对。
        assertThrows(IllegalArgumentException::class.java) {
            FreeCellEngine(deck = listOf(hearts(1), hearts(2)))
        }

        // 非法牌局：基础牌堆花色或顺序不对。
        val wrongOrder = List(FOUNDATION_COUNT) { index ->
            if (index == 0) listOf(hearts(2)) else emptyList()
        }
        assertThrows(IllegalArgumentException::class.java) {
            FreeCellEngine(
                FreeCellBoard(
                    foundations = wrongOrder,
                    tableau = List(TABLEAU_COUNT) { emptyList() },
                ),
            )
        }
    }

    @Test
    fun tapSelectionSemanticsAndReselectOnInvalidTarget() {
        // 列 0: [4♣, 5♥]；列 1: [9♣]；列 2: 空；列 3: [9♥]
        val engine = FreeCellEngine(
            board(listOf(clubs(4), hearts(5)), listOf(clubs(9)), emptyList(), listOf(hearts(9))),
        )

        // 未选中时点击非顶牌或空牌列无效。
        assertEquals(FreeCellTapResult.IGNORED, engine.tapTableau(0, 0))
        assertEquals(FreeCellTapResult.IGNORED, engine.tapTableau(2, 0))
        assertNull(engine.selected)
        // 越界与未选中时的背景/自由单元/基础牌堆点击均无效。
        assertEquals(FreeCellTapResult.IGNORED, engine.tapTableau(8, 0))
        assertEquals(FreeCellTapResult.IGNORED, engine.tapFreeCell(4))
        assertEquals(FreeCellTapResult.IGNORED, engine.tapFoundation(-1))
        assertEquals(FreeCellTapResult.IGNORED, engine.tapColumnBackground(1))
        assertNull(engine.selected)

        // 选中顶牌；再次点击顶牌取消。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(0, 1))
        assertEquals(FreeCellSelection.Tableau(0), engine.selected)
        assertEquals(hearts(5), engine.selectedCard())
        assertEquals(FreeCellTapResult.DESELECTED, engine.tapTableau(0, 1))
        assertNull(engine.selected)

        // 点击另一列的顶牌：先选中 9♣，再点 5♥（不合法）会改为选中 5♥。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(1, 0))
        assertEquals(FreeCellSelection.Tableau(1), engine.selected)
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(0, 1))
        assertEquals(FreeCellSelection.Tableau(0), engine.selected)
        assertEquals(0, engine.moves)

        // 9♥ 移到空列 2。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(3, 0))
        assertEquals(FreeCellTapResult.MOVED, engine.tapColumnBackground(2))
        assertEquals(listOf(hearts(9)), engine.snapshot().tableau[2])
        assertEquals(1, engine.moves)

        // 选中 5♥ 后点已占用的自由单元：先尝试移动（失败），再切换选中到自由单元里的牌。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(1, 0))
        assertEquals(FreeCellTapResult.MOVED, engine.tapFreeCell(0))
        assertEquals(clubs(9), engine.snapshot().freeCells[0])
        assertEquals(FreeCellTapResult.SELECTED, engine.tapTableau(0, 1))
        assertEquals(FreeCellTapResult.SELECTED, engine.tapFreeCell(0))
        assertEquals(FreeCellSelection.FreeCellSlot(0), engine.selected)
        assertEquals(FreeCellTapResult.DESELECTED, engine.tapFreeCell(0))
        assertNull(engine.selected)

        // 自由单元里的 9♣ 不能放到 9♥ 上（点数不接续），但可以拉回空列 1。
        assertEquals(FreeCellTapResult.SELECTED, engine.tapFreeCell(0))
        assertEquals(FreeCellTapResult.INVALID, engine.tapColumnBackground(2))
        assertEquals(FreeCellSelection.FreeCellSlot(0), engine.selected)
        assertEquals(FreeCellTapResult.MOVED, engine.tapColumnBackground(1))
        assertEquals(listOf(clubs(9)), engine.snapshot().tableau[1])
        assertNull(engine.snapshot().freeCells[0])
        assertEquals(3, engine.moves)
    }
}
