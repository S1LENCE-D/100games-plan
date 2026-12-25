package com.playbox.app.games.freecell

import androidx.compose.runtime.Immutable
import kotlin.random.Random

/** 空当接龙中自由单元（free cell）的数量。 */
const val FREE_CELL_COUNT = 4

/** 空当接龙中基础牌堆（foundation）的数量，对应四种花色。 */
const val FOUNDATION_COUNT = 4

/** 空当接龙中牌列（tableau）的数量。 */
const val TABLEAU_COUNT = 8

/** 一副牌的总张数。 */
const val FREECELL_DECK_SIZE = 52

/** 每个花色的点数数量（A=1 到 K=13）。 */
const val RANK_COUNT = 13

/** 通关计分的基准分。 */
const val FREECELL_BASE_SCORE = 1000

/** 每移动一步扣除的分数。 */
const val FREECELL_MOVE_PENALTY = 5

/** 通关后的最低得分。 */
const val FREECELL_MIN_SCORE = 100

/**
 * 空当接龙花色。
 *
 * 枚举顺序与 foundation 下标一一对应：0=红桃、1=方块、2=梅花、3=黑桃。
 */
enum class FreeCellSuit(val symbol: String, val isRed: Boolean) {
    HEARTS("♥", true),
    DIAMONDS("♦", true),
    CLUBS("♣", false),
    SPADES("♠", false),
}

/** 空当接龙中的一张牌。 */
@Immutable
data class FreeCellCard(
    val suit: FreeCellSuit,
    val rank: Int,
) {
    init {
        require(rank in 1..RANK_COUNT) { "点数必须在 1..$RANK_COUNT 之间：$rank" }
    }

    /** 是否为红色花色（红桃/方块）。 */
    val isRed: Boolean get() = suit.isRed

    /** 牌面文字（A、2..10、J、Q、K）。 */
    val label: String
        get() = when (rank) {
            1 -> "A"
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            else -> rank.toString()
        }

    override fun toString(): String = "$label${suit.symbol}"
}

/** 生成一副按花色排序、尚未洗牌的标准 52 张牌。 */
fun defaultFreeCellDeck(): List<FreeCellCard> =
    FreeCellSuit.entries.flatMap { suit ->
        (1..RANK_COUNT).map { rank -> FreeCellCard(suit, rank) }
    }

/** 当前选中的牌（来源位置）。 */
sealed interface FreeCellSelection {
    /** 选中了某牌列顶部的一张牌。 */
    data class Tableau(val column: Int) : FreeCellSelection

    /** 选中了某个自由单元里的牌。 */
    data class FreeCellSlot(val index: Int) : FreeCellSelection

    /** 选中了某个基础牌堆顶部的牌（用于把牌拉回牌列）。 */
    data class Foundation(val index: Int) : FreeCellSelection
}

/** 引擎可序列化快照：自由单元、基础牌堆、牌列与步数。 */
@Immutable
data class FreeCellSnapshot(
    val freeCells: List<FreeCellCard?>,
    val foundations: List<List<FreeCellCard>>,
    val tableau: List<List<FreeCellCard>>,
    val moves: Int,
)

/**
 * 测试/预设用的局面描述。
 *
 * 列表中的最后一张牌视为顶部牌。默认构造即为空局。
 */
@Immutable
data class FreeCellBoard(
    val freeCells: List<FreeCellCard?> = List(FREE_CELL_COUNT) { null },
    val foundations: List<List<FreeCellCard>> = List(FOUNDATION_COUNT) { emptyList() },
    val tableau: List<List<FreeCellCard>> = List(TABLEAU_COUNT) { emptyList() },
)

/** 一次点击操作的结果，便于 UI 播放反馈与测试断言。 */
enum class FreeCellTapResult {
    /** 选中了一张牌。 */
    SELECTED,

    /** 取消选中。 */
    DESELECTED,

    /** 成功移动了一步。 */
    MOVED,

    /** 操作不合法，当前选中保持不变。 */
    INVALID,

    /** 点击位置没有可交互内容，忽略。 */
    IGNORED,
}

/**
 * 空当接龙纯 Kotlin 引擎。
 *
 * 规则：
 * - 8 个牌列，开局发满 52 张牌，全部明牌；前 4 列各 7 张，后 4 列各 6 张。
 * - 4 个自由单元，每个最多放 1 张牌。
 * - 4 个基础牌堆，按花色从 A 到 K 依次叠放，放满即通关。
 * - 牌列中只能把牌叠在比它大 1 点且颜色相反的牌上；空列可以放任意牌。
 * - 只允许移动“单张牌”（牌列顶牌、自由单元牌或基础牌堆顶牌）。
 * - 支持无限撤销；撤销不可跨越通关状态，通关后不能继续操作。
 *
 * 交互约定（两段式点击）：
 * - 点击一张可移动的牌 → 选中；再次点击同一张牌 → 取消选中。
 * - 选中后点击合法目标（牌列空白/顶牌、空自由单元、对应基础牌堆）→ 移动。
 * - 选中后点击不合法的目标：若目标是另一张可移动的牌，则改为选中该牌；
 *   否则保留原选中，返回 [FreeCellTapResult.INVALID]。
 * - `tapTableau` 的 `cardIndex` 仅在选中状态下允许指向非顶牌，用于不合法目标判定；
 *   未选中时点击非顶牌会被忽略。
 */
class FreeCellEngine private constructor(
    random: Random,
    deck: List<FreeCellCard>?,
    preset: FreeCellBoard?,
) {
    private val cellCards: MutableList<FreeCellCard?> = MutableList(FREE_CELL_COUNT) { null }
    private val foundationPiles: MutableList<MutableList<FreeCellCard>> =
        MutableList(FOUNDATION_COUNT) { mutableListOf() }
    private val tableauColumns: MutableList<MutableList<FreeCellCard>> =
        MutableList(TABLEAU_COUNT) { mutableListOf() }
    private val history: ArrayDeque<FreeCellSnapshot> = ArrayDeque()
    private val initialSnapshot: FreeCellSnapshot

    /** 当前选中的牌；没有选中时为 null。 */
    var selected: FreeCellSelection? = null
        private set

    /** 已执行的移动步数（撤销会回退步数）。 */
    var moves: Int = 0
        private set

    /** 四个基础牌堆是否都已完成（A→K）。 */
    var won: Boolean = false
        private set

    init {
        val snapshot = if (preset != null) {
            validateLayout(preset.freeCells, preset.foundations, preset.tableau)
            FreeCellSnapshot(
                freeCells = preset.freeCells.toList(),
                foundations = preset.foundations.map { it.toList() },
                tableau = preset.tableau.map { it.toList() },
                moves = 0,
            )
        } else {
            val source = deck ?: defaultFreeCellDeck()
            require(source.size == FREECELL_DECK_SIZE) {
                "牌堆必须有 $FREECELL_DECK_SIZE 张牌，当前为 ${source.size} 张"
            }
            require(source.toSet().size == FREECELL_DECK_SIZE) { "牌堆中不能有重复的牌" }
            val cards = if (deck == null) source.shuffled(random) else source.toList()
            val columns = MutableList(TABLEAU_COUNT) { mutableListOf<FreeCellCard>() }
            cards.forEachIndexed { index, card ->
                columns[index % TABLEAU_COUNT].add(card)
            }
            FreeCellSnapshot(
                freeCells = List(FREE_CELL_COUNT) { null },
                foundations = List(FOUNDATION_COUNT) { emptyList() },
                tableau = columns.map { it.toList() },
                moves = 0,
            )
        }
        initialSnapshot = snapshot
        applyBoard(snapshot)
        updateWon()
    }

    /** 使用默认随机源洗牌开局。 */
    constructor(random: Random = Random.Default) : this(random, null, null)

    /** 使用指定种子洗牌开局，便于测试复现。 */
    constructor(seed: Long) : this(Random(seed), null, null)

    /** 使用指定的 52 张牌（顺序即发牌顺序，列 0..7 轮流发牌）开局。 */
    constructor(deck: List<FreeCellCard>) : this(Random.Default, deck, null)

    /** 使用预设局面开局（测试/调试用）。 */
    internal constructor(board: FreeCellBoard) : this(Random.Default, null, board)

    // ---------------------------------------------------------------------
    // 状态查询
    // ---------------------------------------------------------------------

    /** 是否可以撤销（通关后不可撤销）。 */
    val canUndo: Boolean get() = !won && history.isNotEmpty()

    /** 已经完成的基础牌堆数量（0..4）。 */
    val foundationCount: Int get() = foundationPiles.count { it.size == RANK_COUNT }

    /** 当前选中的牌；没有选中或选中已失效时返回 null。 */
    fun selectedCard(): FreeCellCard? = selected?.let { cardFor(it) }

    /** 导出当前局面快照。 */
    fun snapshot(): FreeCellSnapshot = FreeCellSnapshot(
        freeCells = cellCards.toList(),
        foundations = foundationPiles.map { it.toList() },
        tableau = tableauColumns.map { it.toList() },
        moves = moves,
    )

    /** 通关得分：`max(100, 1000 - moves * 5)`；未通关为 0。 */
    fun score(): Int = if (won) {
        maxOf(FREECELL_MIN_SCORE, FREECELL_BASE_SCORE - moves * FREECELL_MOVE_PENALTY)
    } else {
        0
    }

    // ---------------------------------------------------------------------
    // 局面恢复 / 重置
    // ---------------------------------------------------------------------

    /** 恢复到指定快照，清空撤销历史与选中状态。 */
    fun restore(snapshot: FreeCellSnapshot) {
        validateLayout(snapshot.freeCells, snapshot.foundations, snapshot.tableau)
        require(snapshot.moves >= 0) { "步数不能为负：${snapshot.moves}" }
        applyBoard(snapshot)
        selected = null
        history.clear()
        updateWon()
    }

    /** 重置为开局牌面，清空步数、选中与撤销历史。 */
    fun reset() {
        applyBoard(initialSnapshot)
        selected = null
        history.clear()
        updateWon()
    }

    /** 撤销上一步；没有可撤销步骤或已通关时返回 false。 */
    fun undo(): Boolean {
        if (won) return false
        val previous = history.removeLastOrNull() ?: return false
        applyBoard(previous)
        selected = null
        updateWon()
        return true
    }

    // ---------------------------------------------------------------------
    // 选牌与点击交互
    // ---------------------------------------------------------------------

    /**
     * 点击某牌列的第 [cardIndex] 张牌（0 为最底部，最后一张为顶部）。
     *
     * 未选中时只能选中顶牌；选中后点击非顶牌会被忽略（保留原选中）。
     */
    fun tapTableau(column: Int, cardIndex: Int): FreeCellTapResult {
        if (won) return FreeCellTapResult.IGNORED
        val pile = tableauColumns.getOrNull(column) ?: return FreeCellTapResult.IGNORED
        if (cardIndex !in pile.indices) return FreeCellTapResult.IGNORED
        val target = FreeCellSelection.Tableau(column)
        val current = selected
        if (current == null) {
            if (cardIndex != pile.lastIndex) return FreeCellTapResult.IGNORED
            selected = target
            return FreeCellTapResult.SELECTED
        }
        if (cardFor(current) == null) {
            selected = null
            return FreeCellTapResult.IGNORED
        }
        if (canMove(current, target)) {
            return if (move(current, target)) FreeCellTapResult.MOVED else FreeCellTapResult.INVALID
        }
        return when {
            cardIndex != pile.lastIndex -> FreeCellTapResult.IGNORED
            current == target -> {
                selected = null
                FreeCellTapResult.DESELECTED
            }
            else -> {
                // 点击了另一列顶牌但无法移动：改为选中该牌。
                selected = target
                FreeCellTapResult.SELECTED
            }
        }
    }

    /**
     * 点击牌列空白区域，尝试把当前选中的牌移到该列；目标不合法时保留原选中。
     */
    fun tapColumnBackground(column: Int): FreeCellTapResult {
        if (won) return FreeCellTapResult.IGNORED
        if (column !in 0 until TABLEAU_COUNT) return FreeCellTapResult.IGNORED
        val current = selected ?: return FreeCellTapResult.IGNORED
        if (cardFor(current) == null) {
            selected = null
            return FreeCellTapResult.IGNORED
        }
        val target = FreeCellSelection.Tableau(column)
        if (current == target) {
            selected = null
            return FreeCellTapResult.DESELECTED
        }
        if (canMove(current, target)) {
            return if (move(current, target)) FreeCellTapResult.MOVED else FreeCellTapResult.INVALID
        }
        return FreeCellTapResult.INVALID
    }

    /**
     * 点击某个自由单元：空单元是落点；非空单元可选中其牌，或在已有选中时切换选中。
     */
    fun tapFreeCell(index: Int): FreeCellTapResult {
        if (won) return FreeCellTapResult.IGNORED
        if (index !in 0 until FREE_CELL_COUNT) return FreeCellTapResult.IGNORED
        val target = FreeCellSelection.FreeCellSlot(index)
        val current = selected
        if (current == null) {
            if (cellCards[index] == null) return FreeCellTapResult.IGNORED
            selected = target
            return FreeCellTapResult.SELECTED
        }
        if (cardFor(current) == null) {
            selected = null
            return FreeCellTapResult.IGNORED
        }
        if (canMove(current, target)) {
            return if (move(current, target)) FreeCellTapResult.MOVED else FreeCellTapResult.INVALID
        }
        return when {
            current == target -> {
                selected = null
                FreeCellTapResult.DESELECTED
            }
            cellCards[index] != null -> {
                selected = target
                FreeCellTapResult.SELECTED
            }
            else -> FreeCellTapResult.INVALID
        }
    }

    /**
     * 点击某个基础牌堆：空堆在未选中时忽略；非空堆在未选中时可选中顶牌（拉回牌列），
     * 在已选中时作为落点（必须同花色且点数正好接上）。
     */
    fun tapFoundation(index: Int): FreeCellTapResult {
        if (won) return FreeCellTapResult.IGNORED
        if (index !in 0 until FOUNDATION_COUNT) return FreeCellTapResult.IGNORED
        val target = FreeCellSelection.Foundation(index)
        val current = selected
        if (current == null) {
            if (foundationPiles[index].isEmpty()) return FreeCellTapResult.IGNORED
            selected = target
            return FreeCellTapResult.SELECTED
        }
        if (cardFor(current) == null) {
            selected = null
            return FreeCellTapResult.IGNORED
        }
        if (current == target) {
            selected = null
            return FreeCellTapResult.DESELECTED
        }
        if (canMove(current, target)) {
            return if (move(current, target)) FreeCellTapResult.MOVED else FreeCellTapResult.INVALID
        }
        return FreeCellTapResult.INVALID
    }

    // ---------------------------------------------------------------------
    // 移动规则
    // ---------------------------------------------------------------------

    /**
     * 判断能否把 [from] 顶部的牌移动到 [to]。
     *
     * 只允许移动单张牌；`from == to`、花色不符、点数不接续或目标已满均返回 false。
     */
    fun canMove(from: FreeCellSelection, to: FreeCellSelection): Boolean {
        if (won || from == to) return false
        val card = cardFor(from) ?: return false
        return when (to) {
            is FreeCellSelection.Tableau -> canMoveToTableau(card, to.column, from)
            is FreeCellSelection.FreeCellSlot -> canMoveToFreeCell(card, to.index)
            is FreeCellSelection.Foundation -> canMoveToFoundation(card, to.index)
        }
    }

    /** 判断某张牌能否放到指定牌列（空列任意牌；否则需比顶牌小 1 且颜色相反）。 */
    fun canMoveToTableau(card: FreeCellCard, column: Int): Boolean {
        if (won) return false
        return canMoveToTableau(card, column, from = null)
    }

    /** 判断某张牌能否放到指定自由单元（目标为空即可）。 */
    fun canMoveToFreeCell(card: FreeCellCard, index: Int): Boolean {
        if (won || index !in 0 until FREE_CELL_COUNT) return false
        return cellCards[index] == null
    }

    /** 判断某张牌能否放到指定基础牌堆（花色匹配，且点数正好是下一张）。 */
    fun canMoveToFoundation(card: FreeCellCard, index: Int): Boolean {
        if (won || index !in 0 until FOUNDATION_COUNT) return false
        if (card.suit.ordinal != index) return false
        val pile = foundationPiles[index]
        return pile.size == card.rank - 1
    }

    /**
     * 执行一步移动；不合法时不做任何修改并返回 false。
     *
     * 成功后清空选中、步数 +1、写入撤销历史；若四个基础牌堆全部完成则 [won] 变为 true。
     */
    fun move(from: FreeCellSelection, to: FreeCellSelection): Boolean {
        if (!canMove(from, to)) return false
        val card = cardFor(from) ?: return false
        val previous = snapshot()
        removeCard(from, card)
        addCard(to, card)
        history.addLast(previous)
        selected = null
        moves += 1
        updateWon()
        return true
    }

    // ---------------------------------------------------------------------
    // 内部实现
    // ---------------------------------------------------------------------

    private fun canMoveToTableau(
        card: FreeCellCard,
        column: Int,
        from: FreeCellSelection?,
    ): Boolean {
        val target = tableauColumns.getOrNull(column) ?: return false
        if (from is FreeCellSelection.Tableau && from.column == column) return false
        val top = target.lastOrNull() ?: return true
        return top.isRed != card.isRed && top.rank == card.rank + 1
    }

    private fun cardFor(selection: FreeCellSelection): FreeCellCard? = when (selection) {
        is FreeCellSelection.Tableau -> tableauColumns.getOrNull(selection.column)?.lastOrNull()
        is FreeCellSelection.FreeCellSlot -> cellCards.getOrNull(selection.index)
        is FreeCellSelection.Foundation -> foundationPiles.getOrNull(selection.index)?.lastOrNull()
    }

    private fun removeCard(from: FreeCellSelection, card: FreeCellCard) {
        when (from) {
            is FreeCellSelection.Tableau -> {
                val column = tableauColumns[from.column]
                require(column.lastOrNull() == card) { "只能移动牌列顶部的牌" }
                column.removeAt(column.lastIndex)
            }
            is FreeCellSelection.FreeCellSlot -> {
                require(cellCards[from.index] == card) { "自由单元中没有这张牌" }
                cellCards[from.index] = null
            }
            is FreeCellSelection.Foundation -> {
                val pile = foundationPiles[from.index]
                require(pile.lastOrNull() == card) { "只能移动基础牌堆顶部的牌" }
                pile.removeAt(pile.lastIndex)
            }
        }
    }

    private fun addCard(to: FreeCellSelection, card: FreeCellCard) {
        when (to) {
            is FreeCellSelection.Tableau -> tableauColumns[to.column].add(card)
            is FreeCellSelection.FreeCellSlot -> cellCards[to.index] = card
            is FreeCellSelection.Foundation -> foundationPiles[to.index].add(card)
        }
    }

    private fun applyBoard(snapshot: FreeCellSnapshot) {
        for (index in 0 until FREE_CELL_COUNT) {
            cellCards[index] = snapshot.freeCells[index]
        }
        for (index in 0 until FOUNDATION_COUNT) {
            foundationPiles[index].clear()
            foundationPiles[index].addAll(snapshot.foundations[index])
        }
        for (index in 0 until TABLEAU_COUNT) {
            tableauColumns[index].clear()
            tableauColumns[index].addAll(snapshot.tableau[index])
        }
        moves = snapshot.moves
    }

    private fun updateWon() {
        won = foundationPiles.all { it.size == RANK_COUNT }
        if (won) selected = null
    }

    /** 校验局面尺寸与牌的唯一性/基础牌堆顺序；不合法时抛出 [IllegalArgumentException]。 */
    private fun validateLayout(
        freeCells: List<FreeCellCard?>,
        foundations: List<List<FreeCellCard>>,
        tableau: List<List<FreeCellCard>>,
    ) {
        require(freeCells.size == FREE_CELL_COUNT) {
            "自由单元数量必须为 $FREE_CELL_COUNT，当前为 ${freeCells.size}"
        }
        require(foundations.size == FOUNDATION_COUNT) {
            "基础牌堆数量必须为 $FOUNDATION_COUNT，当前为 ${foundations.size}"
        }
        require(tableau.size == TABLEAU_COUNT) {
            "牌列数量必须为 $TABLEAU_COUNT，当前为 ${tableau.size}"
        }
        val seen = HashSet<FreeCellCard>()
        for (card in freeCells) {
            if (card != null) {
                require(seen.add(card)) { "牌 $card 重复出现" }
            }
        }
        foundations.forEachIndexed { index, pile ->
            val suit = FreeCellSuit.entries[index]
            pile.forEachIndexed { cardIndex, card ->
                require(seen.add(card)) { "牌 $card 重复出现" }
                require(card.suit == suit) { "基础牌堆 $index 只能放 $suit，不能放 $card" }
                require(card.rank == cardIndex + 1) { "基础牌堆 $index 必须从 A 开始按顺序叠放" }
            }
        }
        for (column in tableau) {
            for (card in column) {
                require(seen.add(card)) { "牌 $card 重复出现" }
            }
        }
    }
}
