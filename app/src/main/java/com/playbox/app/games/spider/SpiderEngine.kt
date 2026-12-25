package com.playbox.app.games.spider

import androidx.compose.runtime.Immutable
import kotlin.random.Random

/** 蜘蛛纸牌花色。单花色入门玩法只用黑桃，保留完整花色便于展示与后续扩展。 */
enum class SpiderSuit(val symbol: String, val isRed: Boolean) {
    SPADES("♠", false),
    HEARTS("♥", true),
    DIAMONDS("♦", true),
    CLUBS("♣", false),
}

/** 蜘蛛纸牌点数：A 为 1，K 为 13。 */
enum class SpiderRank(val value: Int, val label: String) {
    ACE(1, "A"),
    TWO(2, "2"),
    THREE(3, "3"),
    FOUR(4, "4"),
    FIVE(5, "5"),
    SIX(6, "6"),
    SEVEN(7, "7"),
    EIGHT(8, "8"),
    NINE(9, "9"),
    TEN(10, "10"),
    JACK(11, "J"),
    QUEEN(12, "Q"),
    KING(13, "K"),
    ;

    companion object {
        fun fromValue(value: Int): SpiderRank = entries.first { it.value == value }
    }
}

/** 一张牌。默认正面朝上；牌列中未翻开的牌 faceUp 为 false。 */
@Immutable
data class SpiderCard(
    val suit: SpiderSuit,
    val rank: SpiderRank,
    val faceUp: Boolean = true,
) {
    val label: String get() = rank.label
    val isRed: Boolean get() = suit.isRed
}

/** 当前选中的连续牌组：从 [cardIndex] 到所在牌列顶部。 */
@Immutable
data class SpiderSelection(
    val column: Int,
    val cardIndex: Int,
)

/**
 * 测试或自定义局面使用的预设牌面。
 * [tableau] 每列从底到顶排列；[stock] 从底到顶排列，最后一张是牌堆顶。
 */
@Immutable
data class SpiderBoard(
    val tableau: List<List<SpiderCard>> = List(SpiderEngine.COLUMN_COUNT) { emptyList() },
    val stock: List<SpiderCard> = emptyList(),
    val completedSets: Int = 0,
    val moves: Int = 0,
)

/** 可恢复的完整牌面快照；不含当前选中状态与撤销历史。 */
@Immutable
data class SpiderSnapshot(
    val tableau: List<List<SpiderCard>>,
    val stock: List<SpiderCard>,
    val completedSets: Int,
    val moves: Int,
)

/**
 * 单花色蜘蛛纸牌纯逻辑引擎。
 *
 * 规则：
 * - 104 张牌（8 副黑桃 A-K）；10 列牌列，前 4 列 6 张、后 6 列 5 张，每列只有顶牌明牌；
 *   其余 50 张进牌堆，每次发牌给每列各发 1 张明牌，且仅当没有空列时可以发牌。
 * - 明牌中从某张牌到列顶连续递减（同花色、点数依次减 1）的整段牌可以一起移动；
 *   目标为空列，或目标顶牌比整段牌的首张牌大 1。移走后新露出的顶牌自动翻开。
 * - 牌列顶部出现 K→A 的同花色连续 13 张时自动收走，计入完成组数；收齐 8 组获胜。
 * - 每次移动或发牌记 1 步，可无限撤销；得分与完成组数、步数相关，最低 100 分。
 */
class SpiderEngine private constructor(
    random: Random,
    preset: SpiderBoard?,
) {
    private var dealRandom: Random = random
    private val columns = MutableList(COLUMN_COUNT) { mutableListOf<SpiderCard>() }
    private val stockPile = mutableListOf<SpiderCard>()
    private val history = ArrayDeque<SpiderSnapshot>()

    /** 已收走的 K→A 组数，达到 [SETS_TO_WIN] 即获胜。 */
    var completedSets: Int = 0
        private set

    /** 已进行的操作步数：每次牌组移动或发牌各记 1 步。 */
    var moves: Int = 0
        private set

    /** 当前选中的牌组；未选中时为 null。 */
    var selected: SpiderSelection? = null
        private set

    init {
        if (preset != null) {
            applySnapshot(
                SpiderSnapshot(
                    tableau = preset.tableau,
                    stock = preset.stock,
                    completedSets = preset.completedSets,
                    moves = preset.moves,
                ),
            )
        } else {
            reset()
        }
    }

    /** 随机发牌开局。 */
    constructor(random: Random = Random.Default) : this(random, null)

    /** 使用固定种子洗牌，便于测试复现。 */
    constructor(seed: Long) : this(Random(seed), null)

    /** 使用预设牌面开局（通常用于测试或残局）。 */
    constructor(board: SpiderBoard) : this(Random(0), board)

    val tableau: List<List<SpiderCard>>
        get() = columns.map { it.toList() }

    val stockCount: Int
        get() = stockPile.size

    val canUndo: Boolean
        get() = history.isNotEmpty()

    val won: Boolean
        get() = completedSets >= SETS_TO_WIN

    /** 牌堆足够且没有空列时才能发牌。 */
    val canDeal: Boolean
        get() = !won && stockPile.size >= COLUMN_COUNT && columns.none { it.isEmpty() }

    /** 重新洗牌发一副新牌，清空撤销历史与选中状态。 */
    fun reset() {
        reset(dealRandom)
    }

    /** 用指定种子重新发牌。 */
    fun reset(seed: Long) {
        reset(Random(seed))
    }

    /** 用指定随机源重新洗牌发牌。 */
    fun reset(random: Random) {
        dealRandom = random
        history.clear()
        selected = null
        completedSets = 0
        moves = 0
        dealFromDeck(freshDeck().shuffled(random))
    }

    /**
     * 点选牌列中的一张牌。
     *
     * 未选中时：选中该明牌到列顶的连续牌组（不合法返回 false）。
     * 已选中时：点同一张牌取消选中；点同列另一张可选的牌改选该段；
     * 点其他列优先尝试把已选牌组移过去，不合法时若点中的明牌本身可选则改选它。
     */
    fun tapCard(column: Int, cardIndex: Int): Boolean {
        if (won) return false
        val pile = columns.getOrNull(column) ?: return false
        if (cardIndex !in pile.indices) return false
        val current = selected
        if (current == null) {
            if (!isRunStart(pile, cardIndex)) return false
            selected = SpiderSelection(column, cardIndex)
            return true
        }
        if (current.column == column) {
            if (current.cardIndex == cardIndex) {
                selected = null
                return true
            }
            if (isRunStart(pile, cardIndex)) {
                selected = SpiderSelection(column, cardIndex)
                return true
            }
            return false
        }
        if (canMove(current.column, current.cardIndex, column)) {
            return move(current.column, current.cardIndex, column)
        }
        if (isRunStart(pile, cardIndex)) {
            selected = SpiderSelection(column, cardIndex)
            return true
        }
        return false
    }

    /**
     * 点击牌列空白区域（空列占位）。
     * 已选中牌组时：点原列取消选中；点其他列尝试移动过去。未选中时返回 false。
     */
    fun tapColumnBackground(column: Int): Boolean {
        if (won) return false
        if (column !in 0 until COLUMN_COUNT) return false
        val current = selected ?: return false
        if (current.column == column) {
            selected = null
            return true
        }
        if (canMove(current.column, current.cardIndex, column)) {
            return move(current.column, current.cardIndex, column)
        }
        return false
    }

    /** 发牌：给 10 列各发 1 张明牌；有空列或牌堆不足时返回 false。 */
    fun tapStock(): Boolean {
        if (!canDeal) return false
        history.addLast(snapshot())
        for (column in 0 until COLUMN_COUNT) {
            val card = stockPile.removeAt(stockPile.lastIndex)
            columns[column].add(card.copy(faceUp = true))
        }
        moves += 1
        selected = null
        resolveCompletedSets()
        return true
    }

    /** 判断能否把 [fromColumn] 中从 [fromIndex] 到列顶的牌组移到 [toColumn]。 */
    fun canMove(fromColumn: Int, fromIndex: Int, toColumn: Int): Boolean {
        if (won) return false
        if (fromColumn !in 0 until COLUMN_COUNT || toColumn !in 0 until COLUMN_COUNT) return false
        if (fromColumn == toColumn) return false
        val source = columns[fromColumn]
        if (!isRunStart(source, fromIndex)) return false
        val target = columns[toColumn]
        if (target.isEmpty()) return true
        val targetTop = target.last()
        if (!targetTop.faceUp) return false
        return targetTop.rank.value == source[fromIndex].rank.value + 1
    }

    /**
     * 移动牌组：把 [fromColumn] 中从 [fromIndex] 到列顶的连续递减明牌组移到 [toColumn]。
     * 成功返回 true；不合法或已获胜时返回 false 且不改变牌面。
     */
    fun move(fromColumn: Int, fromIndex: Int, toColumn: Int): Boolean {
        if (!canMove(fromColumn, fromIndex, toColumn)) return false
        history.addLast(snapshot())
        val source = columns[fromColumn]
        val moving = source.drop(fromIndex)
        repeat(moving.size) { source.removeAt(source.lastIndex) }
        columns[toColumn].addAll(moving)
        moves += 1
        selected = null
        flipExposed(fromColumn)
        resolveCompletedSets()
        return true
    }

    /** 撤销上一步操作；没有可撤销的操作时返回 false。支持无限撤销。 */
    fun undo(): Boolean {
        val previous = history.removeLastOrNull() ?: return false
        applySnapshot(previous)
        return true
    }

    /** 当前牌面快照，可用于保存或恢复。 */
    fun snapshot(): SpiderSnapshot = SpiderSnapshot(
        tableau = tableau,
        stock = stockPile.toList(),
        completedSets = completedSets,
        moves = moves,
    )

    /** 恢复快照并清空撤销历史与选中状态。 */
    fun restore(snapshot: SpiderSnapshot) {
        applySnapshot(snapshot)
        history.clear()
    }

    /**
     * 当前得分：基础分 + 完成组奖励 - 步数扣分，最低 [MIN_SCORE] 分。
     * 对局中实时变化，获胜时作为最终得分写入成绩。
     */
    fun score(): Int {
        val raw = BASE_SCORE + completedSets * SET_BONUS - moves * MOVE_PENALTY
        return raw.coerceAtLeast(MIN_SCORE)
    }

    private fun freshDeck(): List<SpiderCard> = buildList {
        repeat(DECKS) {
            for (rank in SpiderRank.entries) {
                add(SpiderCard(SpiderSuit.SPADES, rank))
            }
        }
    }

    /**
     * 发牌：先轮流给 10 列各发 5 张暗牌，再给前 4 列各补 1 张暗牌，
     * 最后把每列顶牌翻开；剩余 50 张按顺序叠成牌堆（列表末尾为牌堆顶）。
     */
    private fun dealFromDeck(deck: List<SpiderCard>) {
        columns.forEach { it.clear() }
        stockPile.clear()
        val cards = deck.toMutableList()
        repeat(INITIAL_DEAL_ROUNDS) {
            for (column in 0 until COLUMN_COUNT) {
                columns[column].add(cards.removeAt(cards.lastIndex).copy(faceUp = false))
            }
        }
        repeat(INITIAL_COLUMNS_WITH_SIX) { column ->
            columns[column].add(cards.removeAt(cards.lastIndex).copy(faceUp = false))
        }
        for (column in 0 until COLUMN_COUNT) {
            val top = columns[column].removeAt(columns[column].lastIndex)
            columns[column].add(top.copy(faceUp = true))
        }
        stockPile.addAll(cards.map { it.copy(faceUp = false) })
    }

    /** 从 [index] 到列顶是否构成一段可整体移动的连续递减同花色明牌组。 */
    private fun isRunStart(pile: List<SpiderCard>, index: Int): Boolean {
        if (index !in pile.indices) return false
        if (!pile[index].faceUp) return false
        for (position in index until pile.lastIndex) {
            val current = pile[position]
            val next = pile[position + 1]
            if (!next.faceUp || current.suit != next.suit || current.rank.value != next.rank.value + 1) {
                return false
            }
        }
        return true
    }

    /** 移走牌后，若列顶变为暗牌则自动翻开。 */
    private fun flipExposed(column: Int) {
        val pile = columns[column]
        if (pile.isNotEmpty() && !pile.last().faceUp) {
            pile[pile.lastIndex] = pile.last().copy(faceUp = true)
        }
    }

    /** 检查并收走所有列顶部的 K→A 连续牌组，可能一次收走多组。 */
    private fun resolveCompletedSets() {
        var changed = true
        while (changed) {
            changed = false
            for (column in 0 until COLUMN_COUNT) {
                val pile = columns[column]
                if (!isCompletedRun(pile)) continue
                repeat(RUN_LENGTH) { pile.removeAt(pile.lastIndex) }
                completedSets += 1
                flipExposed(column)
                changed = true
            }
        }
    }

    /** 列顶是否正好是 K→A 的同花色 13 张明牌（允许下方还有别的牌）。 */
    private fun isCompletedRun(pile: List<SpiderCard>): Boolean {
        if (pile.size < RUN_LENGTH) return false
        val start = pile.size - RUN_LENGTH
        val suit = pile[start].suit
        for (offset in 0 until RUN_LENGTH) {
            val card = pile[start + offset]
            if (!card.faceUp || card.suit != suit || card.rank.value != KING_VALUE - offset) {
                return false
            }
        }
        return true
    }

    private fun applySnapshot(snapshot: SpiderSnapshot) {
        columns.forEach { it.clear() }
        for (column in 0 until COLUMN_COUNT) {
            columns[column].addAll(snapshot.tableau.getOrNull(column).orEmpty())
        }
        stockPile.clear()
        stockPile.addAll(snapshot.stock)
        completedSets = snapshot.completedSets.coerceIn(0, SETS_TO_WIN)
        moves = snapshot.moves.coerceAtLeast(0)
        selected = null
    }

    companion object {
        /** 牌列数量。 */
        const val COLUMN_COUNT = 10

        /** 一副 K→A 连续牌组的张数。 */
        const val RUN_LENGTH = 13

        /** 单花色玩法使用的牌副数，也是需要收齐的组数。 */
        const val DECKS = 8

        /** 开局发到牌列的牌数：前 4 列 6 张、后 6 列 5 张。 */
        const val TABLEAU_CARDS = 54

        /** 开局牌堆剩余的牌数。 */
        const val STOCK_CARDS = 50

        /** 开局先轮流给每列发暗牌的轮数（每轮 10 张，共 50 张）。 */
        const val INITIAL_DEAL_ROUNDS = 5

        /** 开局前 4 列各多发的 1 张牌。 */
        const val INITIAL_COLUMNS_WITH_SIX = 4

        /** 获胜需要收齐的 K→A 组数。 */
        const val SETS_TO_WIN = DECKS

        /** 总牌数：8 副 × 13 张。 */
        const val CARD_COUNT = DECKS * RUN_LENGTH

        /** K 的点数，用于判断 K→A 连续牌组。 */
        const val KING_VALUE = 13

        /** 得分基础分。 */
        const val BASE_SCORE = 1000

        /** 每步（移动或发牌）扣分。 */
        const val MOVE_PENALTY = 4

        /** 每完成一组 K→A 的奖励分。 */
        const val SET_BONUS = 100

        /** 最低得分。 */
        const val MIN_SCORE = 100
    }
}
