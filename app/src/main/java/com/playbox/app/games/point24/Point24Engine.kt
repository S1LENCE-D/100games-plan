package com.playbox.app.games.point24

import kotlin.random.Random

/** 牌面上的一张牌。[id] 在单局内唯一，用来稳定跟踪选中状态。 */
data class Point24Card(
    val id: Int,
    val value: Fraction,
) {
    val display: String get() = value.display
}

/** 一次合成请求的结果。 */
enum class Point24CombineResult {
    /** 合成成功，牌面已更新。 */
    SUCCESS,

    /** 当前没有恰好选中两张有效牌。 */
    INVALID_SELECTION,

    /** 除数为 0，本次合成被拒绝，牌面与选中状态保持不变。 */
    DIVISION_BY_ZERO,

    /** 牌面已经只剩一张，无法继续合成。 */
    FINISHED,
}

/**
 * 提示结果：从当前牌面出发的一条完整解法。
 * 当前牌面已无解时 [isDeadEnd] 为 true、[steps] 为空。
 */
data class Point24Hint(
    val steps: List<Point24Step>,
    val isDeadEnd: Boolean,
) {
    val firstStep: Point24Step? get() = steps.firstOrNull()

    /** 给玩家看的提示文案。 */
    val text: String
        get() = if (isDeadEnd) {
            DEAD_END_TEXT
        } else {
            firstStep?.let { "提示：先算 ${it.text}" } ?: ""
        }

    companion object {
        const val DEAD_END_TEXT = "当前数字已无法凑出 24，撤销或重置再试"
    }
}

/**
 * 24 点单题引擎：管理牌面、选牌合成、撤销、重置、提示与计分。纯 Kotlin，不依赖 Android。
 *
 * 计分约定：同一题内“合成次数”和“提示次数”只增不减——撤销只退回牌面，重置只还原牌面，
 * 都不会返还已消耗的次数；换一题会放弃本题成绩并重新计数。因此综合得分如实反映本题的尝试成本。
 */
class Point24Engine(puzzle: List<Int>) {
    val puzzle: List<Int> = puzzle.toList()

    private val initialCards: List<Point24Card>
    private val history = ArrayDeque<List<Point24Card>>()
    private val hintedStates = mutableSetOf<List<Fraction>>()
    private var nextCardId: Int

    /** 当前剩余牌面，按展示顺序排列。 */
    var remaining: List<Point24Card>
        private set

    /** 已选中的牌 id，按点选顺序排列，最多两张；第一张是左数。 */
    var selectedIds: List<Int> = emptyList()
        private set

    /** 本题累计成功合成的次数（撤销不返还）。 */
    var combines: Int = 0
        private set

    /** 本题累计消耗的提示次数（同一局面重复查看不重复计费）。 */
    var hintsUsed: Int = 0
        private set

    /** 最近一次成功合成的算式，用于展示“上一步”；撤销、重置、换题后清空。 */
    var lastStep: Point24Step? = null
        private set

    init {
        require(puzzle.size == CARD_COUNT) {
            "24 点需要 $CARD_COUNT 个数字，实际为 ${puzzle.size} 个"
        }
        require(puzzle.all { it in MIN_NUMBER..MAX_NUMBER }) {
            "24 点的初始数字必须在 $MIN_NUMBER..$MAX_NUMBER 之间"
        }
        initialCards = puzzle.mapIndexed { index, value -> Point24Card(id = index, value = Fraction.of(value)) }
        remaining = initialCards
        nextCardId = initialCards.size
    }

    /** 是否已只剩一张牌（获胜或最终结果不是 24）。 */
    val isFinished: Boolean get() = remaining.size <= 1

    /** 是否已获胜：只剩一张牌且正好是 24。 */
    val isWon: Boolean get() = remaining.size == 1 && remaining.single().value == Fraction.TARGET

    /** 当前牌面是否已经不可能凑出 24（只剩一张但不是 24 也视为无解）。 */
    val isDeadEnd: Boolean
        get() = remaining.isNotEmpty() && !Point24Solver.isSolvable(remaining.map { it.value })

    /** 是否可以撤销上一步；获胜后不再允许撤销。 */
    val canUndo: Boolean get() = history.isNotEmpty() && !isWon

    /** 重置是否有意义：牌面不在初始状态或已选牌；获胜后不再允许重置。 */
    val canReset: Boolean get() = !isWon && (remaining != initialCards || selectedIds.isNotEmpty())

    /**
     * 点选或取消一张牌。
     *
     * 规则：已选中的牌再点一次会取消；选满两张后再点第三张时，丢弃先选的那张、保留后选的那张。
     * 第一张选中的牌是左数（被减数 / 被除数）。
     *
     * @return 选中状态是否发生变化。
     */
    fun toggleSelection(cardId: Int): Boolean {
        if (isFinished) return false
        if (remaining.none { it.id == cardId }) return false
        selectedIds = when {
            cardId in selectedIds -> selectedIds - cardId
            selectedIds.size < 2 -> selectedIds + cardId
            else -> listOf(selectedIds[1], cardId)
        }
        return true
    }

    /**
     * 用 [operator] 合成当前选中的两张牌：第一张为左操作数，第二张为右操作数。
     * 两张牌会替换为一张结果牌，插入位置沿用两张牌中靠前的位置。
     */
    fun combine(operator: Point24Operator): Point24CombineResult {
        if (isFinished) return Point24CombineResult.FINISHED
        if (selectedIds.size != 2) return Point24CombineResult.INVALID_SELECTION
        val left = remaining.firstOrNull { it.id == selectedIds[0] }
            ?: return Point24CombineResult.INVALID_SELECTION
        val right = remaining.firstOrNull { it.id == selectedIds[1] }
            ?: return Point24CombineResult.INVALID_SELECTION
        val resultValue = operator.apply(left.value, right.value)
            ?: return Point24CombineResult.DIVISION_BY_ZERO

        val leftIndex = remaining.indexOfFirst { it.id == left.id }
        val rightIndex = remaining.indexOfFirst { it.id == right.id }
        history.addLast(remaining)

        val updated = ArrayList<Point24Card>(remaining.size - 1)
        for (card in remaining) {
            if (card.id != left.id && card.id != right.id) updated.add(card)
        }
        val insertIndex = minOf(leftIndex, rightIndex).coerceAtMost(updated.size)
        updated.add(insertIndex, Point24Card(id = nextCardId, value = resultValue))
        nextCardId += 1

        remaining = updated
        selectedIds = emptyList()
        combines += 1
        lastStep = Point24Step(left = left.value, operator = operator, right = right.value, result = resultValue)
        return Point24CombineResult.SUCCESS
    }

    /**
     * 撤销最近一次成功合成，恢复合成前的牌面并清空选中状态。
     * 已消耗的合成/提示次数不返还。
     *
     * @return 是否确实撤销了一步。
     */
    fun undo(): Boolean {
        if (isWon) return false
        val previous = history.removeLastOrNull() ?: return false
        remaining = previous
        selectedIds = emptyList()
        lastStep = null
        return true
    }

    /**
     * 把牌面还原为本题初始的四张牌，清空选中与撤销历史；已消耗的合成/提示次数保留。
     *
     * @return 是否确实重置了牌面。
     */
    fun reset(): Boolean {
        if (isWon || !canReset) return false
        remaining = initialCards
        selectedIds = emptyList()
        history.clear()
        nextCardId = initialCards.size
        lastStep = null
        return true
    }

    /**
     * 请求提示：返回从当前牌面出发的一条完整解法的第一步。
     * 同一个牌面（按剩余数字集合计）重复请求提示不会重复计费；无解时不扣分。
     *
     * @return 提示；已经获胜时返回 null。
     */
    fun hint(): Point24Hint? {
        if (isWon) return null
        val values = remaining.map { it.value }
        val solution = Point24Solver.solve(values)
            ?: return Point24Hint(steps = emptyList(), isDeadEnd = true)
        val firstStep = solution.steps.firstOrNull() ?: return null
        if (hintedStates.add(values)) {
            hintsUsed += 1
        }
        return Point24Hint(steps = solution.steps, isDeadEnd = false)
    }

    /** 当前若已获胜应得多少分；未获胜返回 0。 */
    fun scoreIfWon(): Int = if (isWon) scoreFor(combines, hintsUsed) else 0

    companion object {
        const val CARD_COUNT = 4
        const val MIN_NUMBER = 1
        const val MAX_NUMBER = 13
        const val BASE_SCORE = 1000
        const val COMBINE_PENALTY = 40
        const val HINT_PENALTY = 80
        const val MIN_SCORE = 100

        /** 计分公式：1000 − 合成次数×40 − 提示次数×80，最低 100 分。 */
        fun scoreFor(combines: Int, hintsUsed: Int): Int =
            (BASE_SCORE - combines * COMBINE_PENALTY - hintsUsed * HINT_PENALTY).coerceAtLeast(MIN_SCORE)
    }
}

/**
 * 题目生成器：从 1..13 中随机取 4 个数，用精确求解器验证有解后返回（升序）。
 * 相邻两题不会出现完全相同的数字集合。
 */
object Point24PuzzleGenerator {
    private const val MAX_ATTEMPTS = 256

    /** 极端随机源（例如测试里写死的 Random）反复给出无解集合时的兜底题库，全部经过验证有解。 */
    private val FALLBACK_PUZZLES = listOf(
        listOf(3, 3, 8, 8),
        listOf(1, 1, 1, 8),
        listOf(1, 3, 4, 6),
        listOf(1, 5, 5, 5),
        listOf(4, 4, 10, 10),
        listOf(2, 3, 4, 5),
    )

    /**
     * 生成一道保证有解的 24 点题目。
     *
     * @param random 随机源；测试可传入固定种子。
     * @param previous 上一题的数字（顺序不限），用于避免相邻重复。
     */
    fun nextPuzzle(
        random: Random = Random.Default,
        previous: List<Int>? = null,
    ): List<Int> {
        val previousSorted = previous?.sorted()
        repeat(MAX_ATTEMPTS) {
            val candidate = List(Point24Engine.CARD_COUNT) {
                random.nextInt(Point24Engine.MIN_NUMBER, Point24Engine.MAX_NUMBER + 1)
            }.sorted()
            if (candidate == previousSorted) return@repeat
            if (Point24Solver.isSolvableNumbers(candidate)) return candidate
        }
        return FALLBACK_PUZZLES.firstOrNull { it != previousSorted } ?: FALLBACK_PUZZLES.first()
    }
}
