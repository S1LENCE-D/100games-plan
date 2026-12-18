package com.playbox.app.games.klondike

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KlondikeEngineTest {

    private fun card(suit: KlondikeSuit, rank: Int, faceUp: Boolean = true) =
        KlondikeCard(suit = suit, rank = rank, faceUp = faceUp)

    private fun board(
        stock: List<KlondikeCard> = emptyList(),
        waste: List<KlondikeCard> = emptyList(),
        foundations: List<List<KlondikeCard>> = List(4) { emptyList() },
        tableau: List<List<KlondikeCard>> = List(7) { emptyList() },
    ) = KlondikeBoard(stock = stock, waste = waste, foundations = foundations, tableau = tableau)

    private fun fullFoundationWithoutKings(suit: KlondikeSuit): List<KlondikeCard> =
        (1..12).map { card(suit, it) }

    @Test
    fun newGameDealsSevenColumnsAnd24StockCards() {
        val engine = KlondikeEngine(Random(7))
        assertEquals(24, engine.stockCount)
        assertEquals(7, engine.tableauCards.size)
        engine.tableauCards.forEachIndexed { column, pile ->
            assertEquals(column + 1, pile.size)
            assertEquals(1, pile.count { it.faceUp })
            assertEquals(true, pile.last().faceUp)
            assertTrue(pile.dropLast(1).all { !it.faceUp })
        }
        assertEquals(0, engine.foundationCount)
        assertEquals(52, engine.tableauCards.sumOf { it.size } + engine.stockCount)
    }

    @Test
    fun drawingAndRecyclingWasteMovesCardsInOrder() {
        val engine = KlondikeEngine(Random(3))
        assertTrue(engine.tapStock())
        assertEquals(23, engine.stockCount)
        assertEquals(1, engine.wasteCards.size)
        assertEquals(1, engine.moves)

        repeat(23) { assertTrue(engine.tapStock()) }
        assertEquals(0, engine.stockCount)
        assertEquals(24, engine.wasteCards.size)
        assertEquals(24, engine.moves)

        assertTrue(engine.tapStock())
        assertEquals(24, engine.stockCount)
        assertEquals(0, engine.wasteCards.size)
        assertEquals(25, engine.moves)
        assertTrue(engine.wasteTop == null)
    }

    @Test
    fun wasteTopCanBeSelectedAndDeselected() {
        val engine = KlondikeEngine(
            board(
                waste = listOf(card(KlondikeSuit.HEARTS, 5), card(KlondikeSuit.HEARTS, 6)),
            ),
        )
        assertTrue(engine.tapWaste())
        assertEquals(KlondikeSelection.Waste, engine.selected)
        assertTrue(engine.tapWaste())
        assertNull(engine.selected)
    }

    @Test
    fun alternatingStackMovesOntoHigherOppositeColor() {
        val engine = KlondikeEngine(
            board(
                tableau = listOf(
                    listOf(
                        card(KlondikeSuit.SPADES, 13),
                        card(KlondikeSuit.HEARTS, 12),
                        card(KlondikeSuit.CLUBS, 11),
                    ),
                    listOf(card(KlondikeSuit.CLUBS, 13)),
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(engine.tapTableau(0, 1))
        assertEquals(KlondikeSelection.Tableau(0, 1), engine.selected)
        assertTrue(engine.tapTableau(1, 0))
        assertEquals(1, engine.moves)
        assertNull(engine.selected)
        assertEquals(listOf(card(KlondikeSuit.SPADES, 13)), engine.tableauCards[0])
        assertEquals(
            listOf(
                card(KlondikeSuit.CLUBS, 13),
                card(KlondikeSuit.HEARTS, 12),
                card(KlondikeSuit.CLUBS, 11),
            ),
            engine.tableauCards[1],
        )
    }

    @Test
    fun sameColorOrWrongRankIsRejectedAndSelectionStays() {
        val engine = KlondikeEngine(
            board(
                tableau = listOf(
                    listOf(card(KlondikeSuit.HEARTS, 12)),
                    listOf(card(KlondikeSuit.DIAMONDS, 13)),
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(engine.tapTableau(0, 0))
        assertFalse(engine.tapTableau(1, 0))
        assertEquals(KlondikeSelection.Tableau(0, 0), engine.selected)
        assertEquals(0, engine.moves)
        assertEquals(1, engine.tableauCards[0].size)
        assertEquals(1, engine.tableauCards[1].size)
    }

    @Test
    fun clickingNonTopFaceUpCardSelectsNewStack() {
        val engine = KlondikeEngine(
            board(
                tableau = listOf(
                    listOf(card(KlondikeSuit.SPADES, 13), card(KlondikeSuit.HEARTS, 12)),
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(engine.tapTableau(0, 0))
        assertEquals(KlondikeSelection.Tableau(0, 0), engine.selected)
        assertTrue(engine.tapTableau(0, 1))
        assertEquals(KlondikeSelection.Tableau(0, 1), engine.selected)
    }

    @Test
    fun topFaceDownCardFlipsAndCountsAsMove() {
        val engine = KlondikeEngine(
            board(
                tableau = listOf(
                    listOf(card(KlondikeSuit.SPADES, 13), card(KlondikeSuit.HEARTS, 12, faceUp = false)),
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(engine.tapTableau(0, 0))
        assertTrue(engine.tapTableau(0, 1))
        assertTrue(engine.tableauCards[0][1].faceUp)
        assertEquals(1, engine.moves)
    }

    @Test
    fun onlyKingCanMoveToEmptyColumn() {
        val engine = KlondikeEngine(
            board(
                tableau = listOf(
                    listOf(card(KlondikeSuit.SPADES, 13)),
                    listOf(card(KlondikeSuit.HEARTS, 12)),
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(engine.tapTableau(0, 0))
        assertTrue(engine.tapColumnBackground(2))
        assertEquals(1, engine.tableauCards[2].size)
        assertTrue(engine.tableauCards[0].isEmpty())

        val cannot = KlondikeEngine(
            board(
                tableau = listOf(
                    listOf(card(KlondikeSuit.HEARTS, 12)),
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(cannot.tapTableau(0, 0))
        assertFalse(cannot.tapColumnBackground(1))
        assertTrue(cannot.tableauCards[1].isEmpty())
    }

    @Test
    fun foundationAcceptsAscendingSameSuitOnly() {
        val engine = KlondikeEngine(
            board(
                waste = listOf(card(KlondikeSuit.HEARTS, 2), card(KlondikeSuit.HEARTS, 1)),
            ),
        )
        assertTrue(engine.tapWaste())
        assertTrue(engine.tapFoundation(KlondikeSuit.HEARTS.ordinal))
        assertEquals(listOf(card(KlondikeSuit.HEARTS, 1)), engine.foundationCards[0])
        assertEquals(1, engine.moves)

        assertTrue(engine.tapWaste())
        assertTrue(engine.tapFoundation(KlondikeSuit.HEARTS.ordinal))
        assertEquals(listOf(card(KlondikeSuit.HEARTS, 1), card(KlondikeSuit.HEARTS, 2)), engine.foundationCards[0])
        assertEquals(2, engine.moves)
    }

    @Test
    fun wrongSuitFoundationMoveIsRejected() {
        val engine = KlondikeEngine(
            board(waste = listOf(card(KlondikeSuit.HEARTS, 1))),
        )
        assertTrue(engine.tapWaste())
        assertFalse(engine.tapFoundation(KlondikeSuit.SPADES.ordinal))
        assertEquals(0, engine.foundationCount)
        assertEquals(KlondikeSelection.Waste, engine.selected)
    }

    @Test
    fun autoFoundationCollectsAvailableCardsUntilStuck() {
        val engine = KlondikeEngine(
            board(
                waste = listOf(card(KlondikeSuit.SPADES, 2)),
                foundations = listOf(
                    emptyList(),
                    emptyList(),
                    emptyList(),
                    listOf(card(KlondikeSuit.SPADES, 1)),
                ),
                tableau = listOf(
                    listOf(card(KlondikeSuit.HEARTS, 1)),
                    listOf(card(KlondikeSuit.HEARTS, 2)),
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(engine.autoMoveToFoundation())
        assertEquals(4, engine.foundationCount)
        assertEquals(3, engine.moves)
        assertEquals(0, engine.wasteCards.size)
        assertFalse(engine.autoMoveToFoundation())
        assertFalse(engine.won)
    }

    @Test
    fun undoRestoresBoardAndMoves() {
        val engine = KlondikeEngine(Random(11))
        val before = engine.boardSnapshot()
        assertTrue(engine.tapStock())
        assertTrue(engine.moves == 1)
        assertTrue(engine.undo())
        assertEquals(0, engine.moves)
        assertEquals(before, engine.boardSnapshot())
        assertFalse(engine.canUndo)
        assertFalse(engine.undo())
    }

    @Test
    fun undoRestoresFlipAndTableauMove() {
        val engine = KlondikeEngine(
            board(
                tableau = listOf(
                    listOf(card(KlondikeSuit.SPADES, 13), card(KlondikeSuit.HEARTS, 12, faceUp = false)),
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(engine.tapTableau(0, 1))
        assertTrue(engine.tableauCards[0][1].faceUp)
        assertTrue(engine.undo())
        assertFalse(engine.tableauCards[0][1].faceUp)
        assertEquals(0, engine.moves)
    }

    @Test
    fun collectingAllKingsWinsWithScore() {
        val foundations = listOf(
            fullFoundationWithoutKings(KlondikeSuit.HEARTS),
            fullFoundationWithoutKings(KlondikeSuit.DIAMONDS),
            fullFoundationWithoutKings(KlondikeSuit.CLUBS),
            fullFoundationWithoutKings(KlondikeSuit.SPADES),
        )
        val engine = KlondikeEngine(
            board(
                waste = listOf(card(KlondikeSuit.HEARTS, 13)),
                foundations = foundations,
                tableau = listOf(
                    listOf(card(KlondikeSuit.SPADES, 13)),
                    listOf(card(KlondikeSuit.DIAMONDS, 13)),
                    listOf(card(KlondikeSuit.CLUBS, 13)),
                    emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(engine.autoMoveToFoundation())
        assertTrue(engine.won)
        assertEquals(52, engine.foundationCount)
        assertEquals(4, engine.moves)
        assertEquals(1200 - 4 * 4, engine.score())
        assertFalse(engine.tapStock())
        assertFalse(engine.tapWaste())
        assertFalse(engine.tapTableau(0, 0))
    }

    @Test
    fun failedMoveDoesNotAddHistoryOrConsumeSelection() {
        val engine = KlondikeEngine(
            board(
                tableau = listOf(
                    listOf(card(KlondikeSuit.HEARTS, 5)),
                    listOf(card(KlondikeSuit.HEARTS, 7)),
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                ),
            ),
        )
        assertTrue(engine.tapTableau(0, 0))
        assertFalse(engine.tapTableau(1, 0))
        assertEquals(KlondikeSelection.Tableau(0, 0), engine.selected)
        assertFalse(engine.canUndo)
    }
}
