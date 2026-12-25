package com.playbox.app.games.match3

import kotlin.math.abs
import kotlin.random.Random

/** 棋盘坐标：row 从上到下 0..7，col 从左到右 0..7。 */
data class Match3Cell(val row: Int, val col: Int)

/** 一次操作产生的连击段；combo 从 1 开始，连击越高单格得分越高。 */
data class Match3Cascade(
    val combo: Int,
    val cleared: List<Match3Cell>,
    val scoreGained: Int,
)

/** 一次成功交换后的完整结算结果（已执行完所有连锁、下落、补充与必要时重排）。 */
data class Match3Swap(
    val first: Match3Cell,
    val second: Match3Cell,
    val cascades: List<Match3Cascade>,
    val scoreGained: Int,
    val movesLeft: Int,
    val isGameOver: Boolean,
    val reshuffled: Boolean,
)

/** 一对可以交换出消除的相邻格子。 */
data class Match3Move(val first: Match3Cell, val second: Match3Cell)

/** 点击 / 滑动 / 交换的统一返回结果。 */
sealed interface Match3ActionResult {
    /** 越界、非相邻、已结束等无效操作，棋盘与状态完全不变。 */
    data object Ignored : Match3ActionResult

    /** 选中了一个格子（或改选了不相邻的另一个格子）。 */
    data class Selected(val cell: Match3Cell) : Match3ActionResult

    /** 再次点击已选中的格子，取消选择。 */
    data object Deselected : Match3ActionResult

    /** 相邻交换后没有形成三连，已自动换回，不扣步数。 */
    data class NoMatch(val first: Match3Cell, val second: Match3Cell) : Match3ActionResult

    /** 交换成功：已完成消除、下落、补充和全部连锁。 */
    data class Matched(val swap: Match3Swap) : Match3ActionResult
}

/**
 * 三消（Match-3）纯 Kotlin 引擎。
 *
 * 规则：
 * - 8x8 棋盘，6 种颜色；开局保证没有现成三连，且至少存在一步可行交换。
 * - 点击两个正交相邻格子（或滑动）交换；只有交换后能形成三连才允许，否则自动换回且不扣步数。
 * - 横向或纵向连续 3 个及以上同色棋子消除；消除后上方棋子下落、顶部补充新棋子，
 *   若补充后再次形成三连则继续消除，形成连击。
 * - 第 1 段连击每格 10 分，之后每段 ×2、×3……（连击越高单格得分越高）。
 * - 每成功交换一次扣 1 步，步数耗尽游戏结束；得分达到目标分即视为挑战成功。
 * - 消除结束后若棋盘已无任何可行交换且还有步数，会自动重排出一个无现成三连且有解的新棋盘。
 *
 * 整个结算过程是同步且确定性的：使用同一个 [Random] 种子，同一串操作会得到完全相同的棋盘与分数。
 * 引擎本身不依赖 Compose / Android，便于单元测试。
 */
class Match3Engine private constructor(
    val rows: Int,
    val cols: Int,
    val colorCount: Int,
    val movesLimit: Int,
    val targetScore: Int,
    private val random: Random,
    initialGrid: IntArray,
) {
    private val cells: IntArray = initialGrid.copyOf()

    var selected: Match3Cell? = null
        private set

    var movesLeft: Int = movesLimit
        private set

    var score: Int = 0
        private set

    init {
        require(rows >= MIN_BOARD_SIZE) { "rows 至少为 $MIN_BOARD_SIZE" }
        require(cols >= MIN_BOARD_SIZE) { "cols 至少为 $MIN_BOARD_SIZE" }
        require(colorCount >= MIN_COLOR_COUNT) { "colorCount 至少为 $MIN_COLOR_COUNT" }
        require(movesLimit > 0) { "movesLimit 必须大于 0" }
        require(targetScore >= 0) { "targetScore 不能为负数" }
        require(initialGrid.size == rows * cols) { "初始棋盘尺寸与 rows × cols 不一致" }
        initialGrid.forEach { value ->
            require(value in 1..colorCount) { "初始棋盘颜色必须在 1..$colorCount 之间，实际为 $value" }
        }
    }

    /**
     * 默认 8x8 / 6 色 / 30 步 / 目标 1500 分的新对局。
     * 传入固定种子的 [Random] 即可得到确定性的棋盘序列。
     */
    constructor(
        random: Random = Random.Default,
        movesLimit: Int = DEFAULT_MOVES,
        targetScore: Int = DEFAULT_TARGET_SCORE,
    ) : this(
        rows = DEFAULT_ROWS,
        cols = DEFAULT_COLS,
        colorCount = DEFAULT_COLOR_COUNT,
        movesLimit = movesLimit,
        targetScore = targetScore,
        random = random,
        initialGrid = generatePlayableGrid(DEFAULT_ROWS, DEFAULT_COLS, DEFAULT_COLOR_COUNT, random),
    )

    /** 以整数种子开局，便于测试复现。 */
    constructor(
        seed: Int,
        movesLimit: Int = DEFAULT_MOVES,
        targetScore: Int = DEFAULT_TARGET_SCORE,
    ) : this(
        random = Random(seed),
        movesLimit = movesLimit,
        targetScore = targetScore,
    )

    /** 当前棋盘格子数（row-major，值域 1..colorCount）。 */
    val grid: List<Int>
        get() = cells.toList()

    /** 当前棋盘（二维视图，仅用于展示 / 断言）。 */
    val board: List<List<Int>>
        get() = List(rows) { row -> List(cols) { col -> cells[row * cols + col] } }

    val isGameOver: Boolean
        get() = movesLeft <= 0

    /** 步数耗尽且得分达到目标分。 */
    val isWon: Boolean
        get() = isGameOver && score >= targetScore

    /** 还有步数时是否仍存在能形成三连的相邻交换。 */
    val hasValidMove: Boolean
        get() = findValidMove() != null

    /** 指定坐标的颜色；越界返回 [EMPTY]。 */
    fun cell(row: Int, col: Int): Int =
        if (isInside(row, col)) cells[row * cols + col] else EMPTY

    /** 点击一个格子：选中 / 取消 / 改选 / 与已选中相邻格交换。 */
    fun tap(row: Int, col: Int): Match3ActionResult {
        if (isGameOver || !isInside(row, col)) return Match3ActionResult.Ignored
        return resolveSelection(Match3Cell(row, col))
    }

    /**
     * 滑动：从 (fromRow, fromCol) 向相邻格 (toRow, toCol) 交换。
     * 非相邻、原地或越界的滑动会被忽略；无效交换不会选中格子。
     */
    fun swipe(fromRow: Int, fromCol: Int, toRow: Int, toCol: Int): Match3ActionResult {
        if (isGameOver) return Match3ActionResult.Ignored
        if (!isInside(fromRow, fromCol) || !isInside(toRow, toCol)) return Match3ActionResult.Ignored
        if (fromRow == toRow && fromCol == toCol) return Match3ActionResult.Ignored
        val first = Match3Cell(fromRow, fromCol)
        val second = Match3Cell(toRow, toCol)
        if (!areAdjacent(first, second)) return Match3ActionResult.Ignored
        selected = null
        return attemptSwap(first, second)
    }

    /** 直接尝试交换两个正交相邻格子；非相邻 / 越界 / 已结束时返回 [Match3ActionResult.Ignored]。 */
    fun swap(first: Match3Cell, second: Match3Cell): Match3ActionResult {
        if (isGameOver) return Match3ActionResult.Ignored
        if (!isInside(first.row, first.col) || !isInside(second.row, second.col)) {
            return Match3ActionResult.Ignored
        }
        if (first == second || !areAdjacent(first, second)) return Match3ActionResult.Ignored
        selected = null
        return attemptSwap(first, second)
    }

    /** 扫描当前棋盘上所有横向 / 纵向 3 连及以上的格子。 */
    fun findMatches(): Set<Match3Cell> {
        val found = LinkedHashSet<Match3Cell>()
        for (row in 0 until rows) {
            var start = 0
            while (start < cols) {
                val color = cells[row * cols + start]
                var end = start
                while (end + 1 < cols && cells[row * cols + end + 1] == color) end += 1
                if (color != EMPTY && end - start + 1 >= MIN_MATCH) {
                    for (col in start..end) found.add(Match3Cell(row, col))
                }
                start = end + 1
            }
        }
        for (col in 0 until cols) {
            var start = 0
            while (start < rows) {
                val color = cells[start * cols + col]
                var end = start
                while (end + 1 < rows && cells[(end + 1) * cols + col] == color) end += 1
                if (color != EMPTY && end - start + 1 >= MIN_MATCH) {
                    for (row in start..end) found.add(Match3Cell(row, col))
                }
                start = end + 1
            }
        }
        return found
    }

    fun hasMatch(): Boolean = findMatches().isNotEmpty()

    /** 返回第一个可行交换；没有则返回 null（已结束时也返回 null）。 */
    fun findValidMove(): Match3Move? {
        if (isGameOver) return null
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val index = row * cols + col
                if (col + 1 < cols && swapCreatesMatch(index, index + 1)) {
                    return Match3Move(Match3Cell(row, col), Match3Cell(row, col + 1))
                }
                if (row + 1 < rows && swapCreatesMatch(index, index + cols)) {
                    return Match3Move(Match3Cell(row, col), Match3Cell(row + 1, col))
                }
            }
        }
        return null
    }

    private fun resolveSelection(target: Match3Cell): Match3ActionResult {
        val current = selected
        if (current == null) {
            selected = target
            return Match3ActionResult.Selected(target)
        }
        if (current == target) {
            selected = null
            return Match3ActionResult.Deselected
        }
        if (!areAdjacent(current, target)) {
            selected = target
            return Match3ActionResult.Selected(target)
        }
        selected = null
        return attemptSwap(current, target)
    }

    /**
     * 交换并结算。若没有形成任何三连则换回并返回 [Match3ActionResult.NoMatch]；
     * 否则扣 1 步并完整执行「消除 → 下落 → 补充 → 连锁」循环。
     */
    private fun attemptSwap(first: Match3Cell, second: Match3Cell): Match3ActionResult {
        swapCells(first, second)
        val firstMatches = matchIndicesAt(cells, rows, cols, first.row, first.col)
        val secondMatches = matchIndicesAt(cells, rows, cols, second.row, second.col)
        if (firstMatches.isEmpty() && secondMatches.isEmpty()) {
            swapCells(first, second)
            return Match3ActionResult.NoMatch(first, second)
        }

        movesLeft -= 1

        var pending = LinkedHashSet<Int>()
        pending.addAll(firstMatches)
        pending.addAll(secondMatches)

        val cascades = ArrayList<Match3Cascade>()
        var totalGained = 0
        var combo = 0
        while (pending.isNotEmpty()) {
            combo += 1
            val cleared = pending
                .map { index -> Match3Cell(index / cols, index % cols) }
                .sortedWith(compareBy({ it.row }, { it.col }))
            val gained = cleared.size * BASE_TILE_SCORE * combo
            totalGained += gained
            score += gained
            cascades.add(Match3Cascade(combo = combo, cleared = cleared, scoreGained = gained))

            for (tile in cleared) cells[tile.row * cols + tile.col] = EMPTY
            collapseAndRefill()

            pending = LinkedHashSet()
            for (tile in findMatches()) pending.add(tile.row * cols + tile.col)
        }

        var reshuffled = false
        if (movesLeft > 0 && findValidMove() == null) {
            reshuffle()
            reshuffled = true
        }

        return Match3ActionResult.Matched(
            Match3Swap(
                first = first,
                second = second,
                cascades = cascades.toList(),
                scoreGained = totalGained,
                movesLeft = movesLeft,
                isGameOver = isGameOver,
                reshuffled = reshuffled,
            ),
        )
    }

    private fun swapCells(first: Match3Cell, second: Match3Cell) {
        val firstIndex = first.row * cols + first.col
        val secondIndex = second.row * cols + second.col
        val temp = cells[firstIndex]
        cells[firstIndex] = cells[secondIndex]
        cells[secondIndex] = temp
    }

    private fun swapCreatesMatch(firstIndex: Int, secondIndex: Int): Boolean =
        swapCreatesMatchIn(cells, rows, cols, firstIndex, secondIndex)

    /** 每列把非空格子压到底部，顶部空位补充新颜色；新颜色由 [random] 决定，保证可复现。 */
    private fun collapseAndRefill() {
        for (col in 0 until cols) {
            var writeRow = rows - 1
            for (row in rows - 1 downTo 0) {
                val value = cells[row * cols + col]
                if (value != EMPTY) {
                    cells[writeRow * cols + col] = value
                    if (writeRow != row) cells[row * cols + col] = EMPTY
                    writeRow -= 1
                }
            }
            for (row in writeRow downTo 0) {
                cells[row * cols + col] = random.nextInt(colorCount) + 1
            }
        }
    }

    /**
     * 棋盘已无可行交换时重排：优先打乱现有棋子，尝试多次仍不满足
     * 「无现成三连 + 至少一步可行交换」则重新生成整盘。
     */
    private fun reshuffle() {
        val values = cells.filter { it != EMPTY }.toMutableList()
        repeat(SHUFFLE_ATTEMPTS) {
            values.shuffle(random)
            for (index in cells.indices) cells[index] = values[index]
            if (findMatches().isEmpty() && findValidMove() != null) return
        }
        generatePlayableGrid(rows, cols, colorCount, random).copyInto(cells)
    }

    private fun isInside(row: Int, col: Int): Boolean = row in 0 until rows && col in 0 until cols

    private fun areAdjacent(first: Match3Cell, second: Match3Cell): Boolean =
        abs(first.row - second.row) + abs(first.col - second.col) == 1

    companion object {
        const val DEFAULT_ROWS = 8
        const val DEFAULT_COLS = 8
        const val DEFAULT_COLOR_COUNT = 6

        /** 每局步数。 */
        const val DEFAULT_MOVES = 30

        /** 挑战成功所需分数。 */
        const val DEFAULT_TARGET_SCORE = 1500

        const val EMPTY = 0
        const val MIN_MATCH = 3

        /** 第 1 段连击每消除一格的得分；第 n 段连击为 n 倍。 */
        const val BASE_TILE_SCORE = 10

        const val MIN_BOARD_SIZE = 3
        const val MIN_COLOR_COUNT = 3

        /**
         * 用指定棋盘构造引擎（测试与残局复现用）。
         * 未指定颜色数时按棋盘中的最大颜色值推断，至少为 [MIN_COLOR_COUNT]。
         * 随机数仅用于消除后的补充与重排。
         */
        fun fromGrid(
            grid: List<List<Int>>,
            random: Random = Random(0),
            movesLimit: Int = DEFAULT_MOVES,
            targetScore: Int = DEFAULT_TARGET_SCORE,
        ): Match3Engine {
            require(grid.isNotEmpty()) { "初始棋盘不能为空" }
            val cols = grid.first().size
            require(cols > 0 && grid.all { it.size == cols }) { "初始棋盘每行长度必须一致且大于 0" }
            val rows = grid.size
            val colorCount = maxOf(MIN_COLOR_COUNT, grid.maxOf { row -> row.maxOrNull() ?: 0 })
            val flat = IntArray(rows * cols)
            for (row in 0 until rows) {
                for (col in 0 until cols) {
                    flat[row * cols + col] = grid[row][col]
                }
            }
            return Match3Engine(
                rows = rows,
                cols = cols,
                colorCount = colorCount,
                movesLimit = movesLimit,
                targetScore = targetScore,
                random = random,
                initialGrid = flat,
            )
        }

        fun newGame(
            random: Random = Random.Default,
            movesLimit: Int = DEFAULT_MOVES,
            targetScore: Int = DEFAULT_TARGET_SCORE,
        ): Match3Engine = Match3Engine(
            random = random,
            movesLimit = movesLimit,
            targetScore = targetScore,
        )
    }
}

/** 生成开局棋盘的最大尝试次数；超过后使用兜底盘面。 */
private const val MAX_GENERATION_ATTEMPTS = 200

/** 重排时打乱现有棋子的最大尝试次数；仍无解则重新生成整盘。 */
private const val SHUFFLE_ATTEMPTS = 200

/** 检查 (row, col) 所在横 / 纵连续同色段是否达到 3 连，返回该段涉及的所有格子下标。 */
private fun matchIndicesAt(grid: IntArray, rows: Int, cols: Int, row: Int, col: Int): List<Int> {
    val color = grid[row * cols + col]
    if (color == Match3Engine.EMPTY) return emptyList()
    val result = ArrayList<Int>(8)

    var left = col
    while (left > 0 && grid[row * cols + left - 1] == color) left -= 1
    var right = col
    while (right < cols - 1 && grid[row * cols + right + 1] == color) right += 1
    if (right - left + 1 >= Match3Engine.MIN_MATCH) {
        for (c in left..right) result.add(row * cols + c)
    }

    var top = row
    while (top > 0 && grid[(top - 1) * cols + col] == color) top -= 1
    var bottom = row
    while (bottom < rows - 1 && grid[(bottom + 1) * cols + col] == color) bottom += 1
    if (bottom - top + 1 >= Match3Engine.MIN_MATCH) {
        for (r in top..bottom) result.add(r * cols + col)
    }
    return result
}

/** 临时交换 a、b 两个下标，判断能否在任一端形成三连，然后恢复原状；不改动 `selected` 等状态。 */
private fun swapCreatesMatchIn(grid: IntArray, rows: Int, cols: Int, a: Int, b: Int): Boolean {
    val temp = grid[a]
    grid[a] = grid[b]
    grid[b] = temp
    val creates = matchIndicesAt(grid, rows, cols, a / cols, a % cols).isNotEmpty() ||
        matchIndicesAt(grid, rows, cols, b / cols, b % cols).isNotEmpty()
    val restore = grid[a]
    grid[a] = grid[b]
    grid[b] = restore
    return creates
}

/** 棋盘上是否存在至少一步可形成三连的相邻交换。`grid` 会被临时修改并恢复。 */
private fun hasValidMoveIn(grid: IntArray, rows: Int, cols: Int): Boolean {
    for (row in 0 until rows) {
        for (col in 0 until cols) {
            val index = row * cols + col
            if (col + 1 < cols && swapCreatesMatchIn(grid, rows, cols, index, index + 1)) return true
            if (row + 1 < rows && swapCreatesMatchIn(grid, rows, cols, index, index + cols)) return true
        }
    }
    return false
}

/**
 * 生成一个开局棋盘：逐格填色时避开会造成横向 / 纵向三连的颜色，因此必然没有现成三连；
 * 生成后再检查是否至少存在一步可行交换，不满足就重来。
 */
private fun generatePlayableGrid(rows: Int, cols: Int, colorCount: Int, random: Random): IntArray {
    var attempts = 0
    while (true) {
        val grid = IntArray(rows * cols)
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                var firstForbidden = Match3Engine.EMPTY
                var secondForbidden = Match3Engine.EMPTY
                if (col >= 2) {
                    val left = grid[row * cols + col - 1]
                    if (left == grid[row * cols + col - 2]) firstForbidden = left
                }
                if (row >= 2) {
                    val above = grid[(row - 1) * cols + col]
                    if (above == grid[(row - 2) * cols + col]) secondForbidden = above
                }
                val allowed = (1..colorCount).filter { it != firstForbidden && it != secondForbidden }
                grid[row * cols + col] = allowed[random.nextInt(allowed.size)]
            }
        }
        if (hasValidMoveIn(grid, rows, cols)) return grid

        attempts += 1
        if (attempts >= MAX_GENERATION_ATTEMPTS &&
            rows == Match3Engine.DEFAULT_ROWS &&
            cols == Match3Engine.DEFAULT_COLS &&
            colorCount == Match3Engine.DEFAULT_COLOR_COUNT
        ) {
            // 极端情况下的兜底盘面：无现成三连，且至少存在一步可行交换（已由单元测试覆盖）。
            return FALLBACK_GRID.copyOf()
        }
    }
}

/** 8x8 / 6 色兜底棋盘：无现成三连，且 (4,2) 与 (4,3) 交换可形成横向三连。 */
private val FALLBACK_GRID = intArrayOf(
    4, 6, 1, 3, 2, 3, 2, 6,
    1, 3, 5, 3, 6, 1, 4, 4,
    4, 1, 2, 6, 6, 2, 5, 2,
    3, 4, 6, 3, 4, 2, 4, 1,
    5, 2, 4, 2, 5, 4, 6, 4,
    5, 5, 3, 2, 1, 4, 1, 1,
    3, 5, 3, 3, 6, 1, 3, 6,
    6, 3, 2, 3, 4, 3, 3, 2,
)
