package com.playbox.app.games.klondike

import androidx.compose.runtime.Immutable
import kotlin.random.Random

enum class KlondikeSuit(val symbol: String, val isRed: Boolean) {
    HEARTS("♥", true),
    DIAMONDS("♦", true),
    CLUBS("♣", false),
    SPADES("♠", false),
}

@Immutable
data class KlondikeCard(
    val suit: KlondikeSuit,
    val rank: Int,
    val faceUp: Boolean = true,
) {
    init {
        require(rank in 1..13) { "牌面点数必须在 A(1) 到 K(13) 之间" }
    }

    val label: String
        get() = when (rank) {
            1 -> "A"
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            else -> "$rank"
        }

    val red: Boolean get() = suit.isRed
}

@Immutable
data class KlondikeBoard(
    val stock: List<KlondikeCard> = emptyList(),
    val waste: List<KlondikeCard> = emptyList(),
    val foundations: List<List<KlondikeCard>> = List(4) { emptyList() },
    val tableau: List<List<KlondikeCard>> = List(7) { emptyList() },
)

sealed interface KlondikeSelection {
    data object Waste : KlondikeSelection
    data class Tableau(val column: Int, val cardIndex: Int) : KlondikeSelection
}

/**
 * 纸牌接龙（Klondike）纯逻辑：点击牌堆抽牌/回收，点击明牌选择牌叠，再点击目标牌叠移动。
 * 支持点击空列/K 移动、点击收牌区收牌、自动收牌、撤销和翻牌。
 */
class KlondikeEngine private constructor(
    random: Random,
    deck: List<KlondikeCard>?,
    preset: KlondikeBoard?,
) {
    constructor(random: Random = Random.Default) : this(random, null, null)
    constructor(deck: List<KlondikeCard>) : this(Random(0), deck, null)
    internal constructor(board: KlondikeBoard) : this(Random(0), null, board)

    private val stock = mutableListOf<KlondikeCard>()
    private val waste = mutableListOf<KlondikeCard>()
    private val foundations = MutableList(4) { mutableListOf<KlondikeCard>() }
    private val tableau = MutableList(7) { mutableListOf<KlondikeCard>() }
    private val history = ArrayDeque<Snapshot>()

    var selected: KlondikeSelection? = null
        private set

    var moves: Int = 0
        private set

    var won: Boolean = false
        private set

    init {
        if (preset != null) {
            stock += preset.stock
            waste += preset.waste
            require(preset.foundations.size == 4) { "收牌区必须有 4 组" }
            require(preset.tableau.size == 7) { "牌桌必须有 7 列" }
            preset.foundations.forEachIndexed { index, pile -> foundations[index] += pile }
            preset.tableau.forEachIndexed { index, pile -> tableau[index] += pile }
            won = foundations.all { it.size == 13 }
        } else {
            val cards = (deck ?: defaultDeck()).toList().also {
                require(it.size == 52) { "纸牌接龙需要 52 张牌" }
            }
            val shuffled = if (deck != null) cards else cards.shuffled(random)
            val drawPile = shuffled.toMutableList()
            for (column in 0 until 7) {
                repeat(column + 1) { row ->
                    val card = drawPile.removeAt(drawPile.lastIndex)
                    tableau[column] += card.copy(faceUp = row == column)
                }
            }
            stock += drawPile.map { it.copy(faceUp = false) }
        }
    }

    val stockCount: Int get() = stock.size
    val wasteCards: List<KlondikeCard> get() = waste.toList()
    val wasteTop: KlondikeCard? get() = waste.lastOrNull()
    val tableauCards: List<List<KlondikeCard>> get() = tableau.map { it.toList() }
    val foundationCards: List<List<KlondikeCard>> get() = foundations.map { it.toList() }
    val foundationCount: Int get() = foundations.sumOf { it.size }
    val canUndo: Boolean get() = history.isNotEmpty()
    val canDraw: Boolean get() = stock.isNotEmpty() || waste.isNotEmpty()
    val canAutoFoundation: Boolean get() = !won && availableFoundationCards().isNotEmpty()

    fun boardSnapshot(): KlondikeBoard = KlondikeBoard(
        stock = stock.toList(),
        waste = waste.toList(),
        foundations = foundations.map { it.toList() },
        tableau = tableau.map { it.toList() },
    )

    fun score(): Int {
        if (!won) return 0
        return (BASE_SCORE - moves * MOVE_PENALTY).coerceAtLeast(MIN_SCORE)
    }

    fun tapStock(): Boolean {
        if (won) return false
        if (stock.isNotEmpty()) {
            pushHistory()
            val card = stock.removeAt(stock.lastIndex)
            waste += card.copy(faceUp = true)
            moves += 1
            selected = null
            return true
        }
        if (waste.isNotEmpty()) {
            pushHistory()
            val recycled = waste.reversed().map { it.copy(faceUp = false) }
            stock += recycled
            waste.clear()
            moves += 1
            selected = null
            return true
        }
        return false
    }

    fun tapWaste(): Boolean {
        if (won || waste.isEmpty()) return false
        selected = when (selected) {
            null -> KlondikeSelection.Waste
            KlondikeSelection.Waste -> null
            is KlondikeSelection.Tableau -> KlondikeSelection.Waste
        }
        return true
    }

    fun tapFoundation(index: Int): Boolean {
        if (won || index !in 0 until 4) return false
        val source = selected ?: return false
        val card = singleSelectedCard(source) ?: return false
        if (card.suit.ordinal != index || !canPutOnFoundation(card, index)) return false
        pushHistory()
        removeSingle(source)
        foundations[index] += card.copy(faceUp = true)
        moves += 1
        onBoardChanged()
        return true
    }

    fun tapTableau(column: Int, cardIndex: Int): Boolean {
        if (won || column !in 0 until 7) return false
        val pile = tableau[column]
        if (cardIndex !in pile.indices) return false
        val card = pile[cardIndex]
        if (!card.faceUp) {
            if (cardIndex == pile.lastIndex) {
                pushHistory()
                pile[cardIndex] = card.copy(faceUp = true)
                moves += 1
                selected = null
                return true
            }
            return false
        }
        val current = selected
        if (current == null) {
            selected = KlondikeSelection.Tableau(column, cardIndex)
            return true
        }
        if (current == KlondikeSelection.Tableau(column, cardIndex)) {
            selected = null
            return true
        }
        if (current is KlondikeSelection.Tableau && current.column == column) {
            selected = KlondikeSelection.Tableau(column, cardIndex)
            return true
        }
        if (cardIndex != pile.lastIndex) {
            selected = KlondikeSelection.Tableau(column, cardIndex)
            return true
        }
        return moveSelectedToColumn(column, card)
    }

    /** 点击牌列空白区域：空列时把选中的 K 叠移入空列，否则尝试移动到该列顶牌。 */
    fun tapColumnBackground(column: Int): Boolean {
        if (won || column !in 0 until 7) return false
        val source = selected ?: return false
        val pile = tableau[column]
        return if (pile.isEmpty()) {
            moveSelectedToEmptyColumn(column)
        } else {
            val top = pile.last()
            if (!top.faceUp) return false
            if (source is KlondikeSelection.Tableau && source.column == column) {
                selected = null
                return true
            }
            moveSelectedToColumn(column, top)
        }
    }

    fun autoMoveToFoundation(): Boolean {
        if (won) return false
        if (availableFoundationCards().isEmpty()) return false
        pushHistory()
        var movedAny = false
        var safety = 0
        while (safety < 60) {
            safety += 1
            val candidate = availableFoundationCards().firstOrNull() ?: break
            val source = candidate.second
            val card = candidate.first
            val index = card.suit.ordinal
            removeSingle(source)
            foundations[index] += card.copy(faceUp = true)
            moves += 1
            movedAny = true
            if (foundations[index].size == 13) {
                // 继续尝试其他花色
            }
        }
        if (!movedAny) {
            history.removeLastOrNull()
            return false
        }
        onBoardChanged()
        return true
    }

    fun undo(): Boolean {
        val snapshot = history.removeLastOrNull() ?: return false
        restore(snapshot)
        selected = null
        return true
    }

    private fun moveSelectedToColumn(targetColumn: Int, targetCard: KlondikeCard): Boolean {
        val source = selected ?: return false
        val moving = selectedStack(source) ?: return false
        if (moving.isEmpty() || !canPlaceOnTableau(moving.first(), targetCard)) return false
        pushHistory()
        removeMovingStack(source)
        tableau[targetColumn] += moving
        flipExposedTop(source)
        moves += 1
        onBoardChanged()
        return true
    }

    private fun moveSelectedToEmptyColumn(targetColumn: Int): Boolean {
        val source = selected ?: return false
        val moving = selectedStack(source) ?: return false
        if (moving.isEmpty() || moving.first().rank != 13) return false
        if (tableau[targetColumn].isNotEmpty()) return false
        pushHistory()
        removeMovingStack(source)
        tableau[targetColumn] += moving
        flipExposedTop(source)
        moves += 1
        onBoardChanged()
        return true
    }

    private fun selectedStack(source: KlondikeSelection): List<KlondikeCard>? {
        return when (source) {
            KlondikeSelection.Waste -> waste.lastOrNull()?.let { listOf(it) }
            is KlondikeSelection.Tableau -> {
                val pile = tableau.getOrNull(source.column) ?: return null
                if (source.cardIndex !in pile.indices) return null
                val stack = pile.subList(source.cardIndex, pile.size).toList()
                if (stack.any { !it.faceUp }) return null
                if (!isAlternatingDescending(stack)) return null
                stack
            }
        }
    }

    private fun singleSelectedCard(source: KlondikeSelection): KlondikeCard? =
        selectedStack(source)?.takeIf { it.size == 1 }?.firstOrNull()

    private fun removeSingle(source: KlondikeSelection) {
        when (source) {
            KlondikeSelection.Waste -> waste.removeAt(waste.lastIndex)
            is KlondikeSelection.Tableau -> {
                val pile = tableau[source.column]
                pile.removeAt(pile.lastIndex)
                flipExposedTop(source)
            }
        }
    }

    private fun removeMovingStack(source: KlondikeSelection) {
        when (source) {
            KlondikeSelection.Waste -> waste.removeAt(waste.lastIndex)
            is KlondikeSelection.Tableau -> {
                val pile = tableau[source.column]
                repeat(pile.size - source.cardIndex) { pile.removeAt(pile.lastIndex) }
                flipExposedTop(source)
            }
        }
    }

    private fun flipExposedTop(source: KlondikeSelection) {
        if (source is KlondikeSelection.Tableau) {
            val pile = tableau[source.column]
            val top = pile.lastOrNull()
            if (top != null && !top.faceUp) {
                pile[pile.lastIndex] = top.copy(faceUp = true)
            }
        }
    }

    private fun onBoardChanged() {
        selected = null
        won = foundations.all { it.size == 13 }
    }

    private fun availableFoundationCards(): List<Pair<KlondikeCard, KlondikeSelection>> {
        val result = mutableListOf<Pair<KlondikeCard, KlondikeSelection>>()
        waste.lastOrNull()?.takeIf { canPutOnFoundation(it, it.suit.ordinal) }?.let {
            result += it to KlondikeSelection.Waste
        }
        for (column in 0 until 7) {
            val top = tableau[column].lastOrNull() ?: continue
            if (top.faceUp && canPutOnFoundation(top, top.suit.ordinal)) {
                result += top to KlondikeSelection.Tableau(column, tableau[column].lastIndex)
            }
        }
        return result
    }

    private fun canPutOnFoundation(card: KlondikeCard, index: Int): Boolean {
        if (!card.faceUp) return false
        return foundations[index].size == card.rank - 1
    }

    private fun canPlaceOnTableau(card: KlondikeCard, target: KlondikeCard): Boolean {
        if (!target.faceUp) return false
        return card.rank == target.rank - 1 && card.red != target.red
    }

    private fun isAlternatingDescending(stack: List<KlondikeCard>): Boolean {
        for (index in 0 until stack.lastIndex) {
            val upper = stack[index]
            val lower = stack[index + 1]
            if (upper.rank != lower.rank + 1 || upper.red == lower.red) return false
        }
        return true
    }

    private fun pushHistory() {
        history.addLast(snapshot())
        while (history.size > MAX_HISTORY) history.removeFirst()
    }

    private fun snapshot(): Snapshot = Snapshot(
        stock = stock.toList(),
        waste = waste.toList(),
        foundations = foundations.map { it.toList() },
        tableau = tableau.map { it.toList() },
        moves = moves,
        won = won,
    )

    private fun restore(snapshot: Snapshot) {
        stock.clear(); stock += snapshot.stock
        waste.clear(); waste += snapshot.waste
        foundations.forEachIndexed { index, pile ->
            pile.clear(); pile += snapshot.foundations[index]
        }
        tableau.forEachIndexed { index, pile ->
            pile.clear(); pile += snapshot.tableau[index]
        }
        moves = snapshot.moves
        won = snapshot.won
    }

    private data class Snapshot(
        val stock: List<KlondikeCard>,
        val waste: List<KlondikeCard>,
        val foundations: List<List<KlondikeCard>>,
        val tableau: List<List<KlondikeCard>>,
        val moves: Int,
        val won: Boolean,
    )

    companion object {
        const val BASE_SCORE = 1200
        const val MOVE_PENALTY = 4
        const val MIN_SCORE = 200
        private const val MAX_HISTORY = 100

        fun defaultDeck(): List<KlondikeCard> = KlondikeSuit.entries.flatMap { suit ->
            (1..13).map { rank -> KlondikeCard(suit = suit, rank = rank, faceUp = true) }
        }
    }
}
