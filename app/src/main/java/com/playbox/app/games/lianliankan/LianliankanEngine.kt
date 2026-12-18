package com.playbox.app.games.lianliankan

import kotlin.math.abs
import kotlin.random.Random

/** 棋盘上的一个格子（0 起始的棋盘坐标，不含外圈）。 */
data class LianliankanCell(val row: Int, val column: Int)

/**
 * 路径上的一个点，使用扩展坐标：-1 或 rows/cols 表示棋盘外圈的空白边。
 */
data class LianliankanPoint(val row: Int, val column: Int)

/** 连接两个方块的折线路径；[turns] 为转弯次数（0..2）。 */
data class LianliankanPath(val points: List<LianliankanPoint>) {
    val turns: Int
        get() = (points.size - 2).coerceAtLeast(0)
}

/** 一组可消除的配对及连接路径。 */
data class LianliankanHint(
    val first: LianliankanCell,
    val second: LianliankanCell,
    val path: LianliankanPath,
)

sealed interface LianliankanTapResult {
    /** 点击了空白、越界，或当前不允许操作。 */
    data object Ignored : LianliankanTapResult

    /** 选中了第一张方块。 */
    data object Selected : LianliankanTapResult

    /** 取消选中，或点击空白清除了选中。 */
    data object Deselected : LianliankanTapResult

    /** 两张方块图案不同。 */
    data object Mismatch : LianliankanTapResult

    /** 两张方块图案相同，但无法在两次转弯内相连。 */
    data object Blocked : LianliankanTapResult

    /**
     * 成功消除一对。
     * [autoShuffled] 表示消除后场上已无可消配对，引擎自动重排了剩余方块；
     * [cleared] 表示这是最后一对，棋盘已清空。
     */
    data class Matched(
        val first: LianliankanCell,
        val second: LianliankanCell,
        val path: LianliankanPath,
        val autoShuffled: Boolean,
        val cleared: Boolean,
    ) : LianliankanTapResult
}

/**
 * 得分规则：基础分 1000，每消一对扣 3 分，手动洗牌每次扣 20 分，每次提示扣 30 分，
 * 最低保底 100 分；全部消除额外加 200 分。分越高越好。
 */
object LianliankanScoring {
    const val BASE_SCORE = 1000
    const val MOVE_PENALTY = 3
    const val SHUFFLE_PENALTY = 20
    const val HINT_PENALTY = 30
    const val MIN_SCORE = 100
    const val WIN_BONUS = 200

    fun scoreFor(
        moves: Int,
        manualShuffles: Int,
        hints: Int,
        won: Boolean,
    ): Int {
        val raw = BASE_SCORE - moves * MOVE_PENALTY - manualShuffles * SHUFFLE_PENALTY - hints * HINT_PENALTY
        return raw.coerceAtLeast(MIN_SCORE) + if (won) WIN_BONUS else 0
    }
}

/**
 * 连连看核心引擎：8×8 棋盘上成对出现的方块，点击两张相同图案，
 * 若能用一条最多转弯两次（三段直线）且不穿过其他方块的路线相连，则消去。
 *
 * 路径可经过棋盘外圈（扩展坐标 -1 与 rows/cols），因此任何剩余方块不少于 2 张的局面
 * 都至少存在一对几何上可连接的格子；自动洗牌会把相同图案放到这样的一对格子上，
 * 从而保证不会死局。
 */
class LianliankanEngine private constructor(
    val rows: Int,
    val cols: Int,
    val symbolCount: Int,
    initialTiles: IntArray,
    private val random: Random,
) {
    private val tiles: IntArray = initialTiles.copyOf()

    /** 当前选中的第一张方块；无选中时为 null。 */
    var selected: LianliankanCell? = null
        private set

    /** 成功消除的对数。 */
    var moves: Int = 0
        private set

    /** 选错图案或路线被挡的次数（仅用于反馈，不计入扣分）。 */
    var misses: Int = 0
        private set

    /** 玩家手动洗牌次数（每次扣分）。 */
    var manualShuffles: Int = 0
        private set

    /** 消除后无解触发的自动洗牌次数（不扣分）。 */
    var autoShuffles: Int = 0
        private set

    val remainingTiles: Int
        get() = countOccupied()

    val remainingPairs: Int
        get() = remainingTiles / 2

    val isWon: Boolean
        get() = remainingTiles == 0

    val tilesSnapshot: List<Int>
        get() = tiles.toList()

    fun tileAt(row: Int, column: Int): Int =
        if (row in 0 until rows && column in 0 until cols) tiles[row * cols + column] else EMPTY

    fun clearSelection() {
        selected = null
    }

    /**
     * 处理一次点击。不会替调用方判断是否已开始/结束，调用方需自行把关。
     * 选中第一张后，第二次点击：
     * - 图案不同 -> [LianliankanTapResult.Mismatch]，选中移到新方块；
     * - 图案相同但无合法路径 -> [LianliankanTapResult.Blocked]，选中移到新方块；
     * - 图案相同且有合法路径 -> 消除，并按需自动洗牌/判定胜利。
     */
    fun tap(row: Int, column: Int): LianliankanTapResult {
        if (row !in 0 until rows || column !in 0 until cols) return LianliankanTapResult.Ignored
        if (tiles[row * cols + column] == EMPTY) {
            if (selected == null) return LianliankanTapResult.Ignored
            selected = null
            return LianliankanTapResult.Deselected
        }
        val current = selected?.takeIf { tiles[it.row * cols + it.column] != EMPTY }
        if (current == null) {
            selected = LianliankanCell(row, column)
            return LianliankanTapResult.Selected
        }
        if (current.row == row && current.column == column) {
            selected = null
            return LianliankanTapResult.Deselected
        }
        val second = LianliankanCell(row, column)
        val firstSymbol = tiles[current.row * cols + current.column]
        val secondSymbol = tiles[row * cols + column]
        if (firstSymbol != secondSymbol) {
            misses++
            selected = second
            return LianliankanTapResult.Mismatch
        }
        val path = findPath(current, second)
        if (path == null) {
            misses++
            selected = second
            return LianliankanTapResult.Blocked
        }
        tiles[current.row * cols + current.column] = EMPTY
        tiles[row * cols + column] = EMPTY
        selected = null
        moves++
        val cleared = remainingTiles == 0
        var autoShuffled = false
        if (!cleared && findHint() == null) {
            shuffleTiles()
            autoShuffles++
            autoShuffled = true
        }
        return LianliankanTapResult.Matched(
            first = current,
            second = second,
            path = path,
            autoShuffled = autoShuffled,
            cleared = cleared,
        )
    }

    /** 查找一组当前可消除的配对；没有则返回 null。 */
    fun findHint(): LianliankanHint? {
        val occupied = occupiedPositions()
        for (i in occupied.indices) {
            val firstIndex = occupied[i]
            val first = LianliankanCell(firstIndex / cols, firstIndex % cols)
            val symbol = tiles[firstIndex]
            for (j in i + 1 until occupied.size) {
                val secondIndex = occupied[j]
                if (tiles[secondIndex] != symbol) continue
                val second = LianliankanCell(secondIndex / cols, secondIndex % cols)
                val path = findPath(first, second) ?: continue
                return LianliankanHint(first = first, second = second, path = path)
            }
        }
        return null
    }

    /**
     * 手动洗牌：保持剩余方块的多重集合不变，随机重排，并保证至少存在一组可消配对。
     * 会清除当前选中并计入 [manualShuffles]。剩余不足两张时返回 false。
     */
    fun shuffle(): Boolean {
        if (remainingTiles < 2) return false
        selected = null
        shuffleTiles()
        manualShuffles++
        return findHint() != null
    }

    /**
     * 计算 [from] 到 [to] 的合法路径（最多两次转弯、不穿过其他方块，可走外圈）。
     * 只检查占位，不要求两端图案相同；用于连通性判定。
     */
    fun findPath(from: LianliankanCell, to: LianliankanCell): LianliankanPath? {
        if (!inBoard(from) || !inBoard(to) || from == to) return null
        val start = LianliankanPoint(from.row, from.column)
        val end = LianliankanPoint(to.row, to.column)
        var best: List<LianliankanPoint>? = null
        var bestLength = Int.MAX_VALUE

        fun consider(points: List<LianliankanPoint>) {
            val simplified = simplify(points)
            val length = pathLength(simplified)
            val currentBest = best
            val better = currentBest == null ||
                simplified.size < currentBest.size ||
                (simplified.size == currentBest.size && length < bestLength)
            if (better) {
                best = simplified
                bestLength = length
            }
        }

        // 0 次转弯：同行或同列直达。
        if (start.row == end.row || start.column == end.column) {
            if (segmentClear(start, end)) consider(listOf(start, end))
        }

        // 1 次转弯：经过两个可能的直角拐点。
        val cornerA = LianliankanPoint(start.row, end.column)
        val cornerB = LianliankanPoint(end.row, start.column)
        if (cornerA != start && cornerA != end && isFree(cornerA) &&
            segmentClear(start, cornerA) && segmentClear(cornerA, end)
        ) {
            consider(listOf(start, cornerA, end))
        }
        if (cornerB != start && cornerB != end && isFree(cornerB) &&
            segmentClear(start, cornerB) && segmentClear(cornerB, end)
        ) {
            consider(listOf(start, cornerB, end))
        }

        // 2 次转弯（横-竖-横）：枚举中间横线，包括上下外圈。
        for (middleRow in -1..rows) {
            val first = LianliankanPoint(middleRow, start.column)
            val second = LianliankanPoint(middleRow, end.column)
            if (first == second) {
                if (first != start && first != end && isFree(first) &&
                    segmentClear(start, first) && segmentClear(first, end)
                ) {
                    consider(listOf(start, first, end))
                }
                continue
            }
            if (first != start && first != end && second != start && second != end &&
                isFree(first) && isFree(second) &&
                segmentClear(start, first) && segmentClear(first, second) && segmentClear(second, end)
            ) {
                consider(listOf(start, first, second, end))
            }
        }

        // 2 次转弯（竖-横-竖）：枚举中间竖线，包括左右外圈。
        for (middleColumn in -1..cols) {
            val first = LianliankanPoint(start.row, middleColumn)
            val second = LianliankanPoint(end.row, middleColumn)
            if (first == second) {
                if (first != start && first != end && isFree(first) &&
                    segmentClear(start, first) && segmentClear(first, end)
                ) {
                    consider(listOf(start, first, end))
                }
                continue
            }
            if (first != start && first != end && second != start && second != end &&
                isFree(first) && isFree(second) &&
                segmentClear(start, first) && segmentClear(first, second) && segmentClear(second, end)
            ) {
                consider(listOf(start, first, second, end))
            }
        }

        return best?.let { LianliankanPath(it) }
    }

    private fun inBoard(cell: LianliankanCell): Boolean =
        cell.row in 0 until rows && cell.column in 0 until cols

    private fun countOccupied(): Int {
        var count = 0
        for (value in tiles) if (value != EMPTY) count++
        return count
    }

    private fun occupiedPositions(): List<Int> {
        val positions = ArrayList<Int>()
        for (index in tiles.indices) if (tiles[index] != EMPTY) positions.add(index)
        return positions
    }

    /** 扩展坐标是否空闲：外圈恒为空，棋盘内要求为空格。 */
    private fun isFree(point: LianliankanPoint): Boolean = isFree(point.row, point.column)

    private fun isFree(row: Int, column: Int): Boolean {
        if (row < -1 || row > rows || column < -1 || column > cols) return false
        if (row == -1 || row == rows || column == -1 || column == cols) return true
        return tiles[row * cols + column] == EMPTY
    }

    /** 两个同行/同列点之间的格子（不含端点）是否全部为空。 */
    private fun segmentClear(from: LianliankanPoint, to: LianliankanPoint): Boolean {
        if (from == to) return true
        if (from.row == to.row) {
            val step = if (to.column > from.column) 1 else -1
            var column = from.column + step
            while (column != to.column) {
                if (!isFree(from.row, column)) return false
                column += step
            }
            return true
        }
        if (from.column == to.column) {
            val step = if (to.row > from.row) 1 else -1
            var row = from.row + step
            while (row != to.row) {
                if (!isFree(row, from.column)) return false
                row += step
            }
            return true
        }
        return false
    }

    /** 去掉重复点与共线的中间点，得到真正的最少拐点折线。 */
    private fun simplify(points: List<LianliankanPoint>): List<LianliankanPoint> {
        val deduped = ArrayList<LianliankanPoint>(points.size)
        for (point in points) {
            if (deduped.isEmpty() || deduped.last() != point) deduped.add(point)
        }
        if (deduped.size <= 2) return deduped
        val result = ArrayList<LianliankanPoint>(deduped.size)
        result.add(deduped.first())
        for (index in 1 until deduped.size - 1) {
            val previous = result.last()
            val current = deduped[index]
            val next = deduped[index + 1]
            val sameRow = previous.row == current.row && current.row == next.row
            val sameColumn = previous.column == current.column && current.column == next.column
            if (!sameRow && !sameColumn) result.add(current)
        }
        result.add(deduped.last())
        return result
    }

    private fun pathLength(points: List<LianliankanPoint>): Int {
        var total = 0
        for (index in 0 until points.size - 1) {
            val current = points[index]
            val next = points[index + 1]
            total += abs(next.row - current.row) + abs(next.column - current.column)
        }
        return total
    }

    /**
     * 保持剩余方块的多重集合不变，随机重排并保证至少有一组同图案的可连接配对。
     * 先随机重试；若极端情况下始终没有可消配对，则找一对几何上可连接的占用格，
     * 把某个数量不少于 2 的图案放到这两格上（占用关系不变，因此仍然连通）。
     */
    private fun shuffleTiles() {
        val positions = occupiedPositions()
        if (positions.size < 2) return
        val pool = ArrayList<Int>(positions.size)
        for (index in positions) pool.add(tiles[index])
        repeat(MAX_SHUFFLE_ATTEMPTS) {
            pool.shuffle(random)
            for (i in positions.indices) tiles[positions[i]] = pool[i]
            if (findHint() != null) return
        }
        forceConnectablePair(positions, pool)
    }

    private fun forceConnectablePair(
        positions: List<Int>,
        pool: MutableList<Int>,
    ) {
        val pair = findConnectableOccupiedPair(positions) ?: return
        val symbol = (1..symbolCount).firstOrNull { candidate -> pool.count { it == candidate } >= 2 } ?: return
        val remaining = ArrayList<Int>(pool.size - 2)
        var skipped = 0
        for (value in pool) {
            if (value == symbol && skipped < 2) {
                skipped++
                continue
            }
            remaining.add(value)
        }
        remaining.shuffle(random)
        val firstIndex = pair.first
        val secondIndex = pair.second
        tiles[firstIndex] = symbol
        tiles[secondIndex] = symbol
        var cursor = 0
        for (index in positions) {
            if (index == firstIndex || index == secondIndex) continue
            tiles[index] = remaining[cursor]
            cursor++
        }
    }

    private fun findConnectableOccupiedPair(positions: List<Int>): Pair<Int, Int>? {
        for (i in positions.indices) {
            val firstIndex = positions[i]
            val first = LianliankanCell(firstIndex / cols, firstIndex % cols)
            for (j in i + 1 until positions.size) {
                val secondIndex = positions[j]
                val second = LianliankanCell(secondIndex / cols, secondIndex % cols)
                if (findPath(first, second) != null) return Pair(firstIndex, secondIndex)
            }
        }
        return null
    }

    companion object {
        const val EMPTY = 0
        const val DEFAULT_ROWS = 8
        const val DEFAULT_COLS = 8
        const val DEFAULT_SYMBOL_COUNT = 8
        private const val MAX_SHUFFLE_ATTEMPTS = 48

        /**
         * 生成一局新游戏：成对的图案均匀分布后随机打乱，并确保至少存在一组可消配对。
         * 传入固定种子的 [random] 可得到确定性的棋盘（用于测试）。
         */
        fun newGame(
            random: Random = Random.Default,
            rows: Int = DEFAULT_ROWS,
            cols: Int = DEFAULT_COLS,
            symbolCount: Int = DEFAULT_SYMBOL_COUNT,
        ): LianliankanEngine {
            require(rows >= 2 && cols >= 2) { "rows and cols must be at least 2" }
            require(rows * cols % 2 == 0) { "board cell count must be even" }
            val totalPairs = rows * cols / 2
            val symbols = symbolCount.coerceIn(1, totalPairs)
            val tiles = IntArray(rows * cols)
            val pairsPerSymbol = totalPairs / symbols
            val extraSymbols = totalPairs % symbols
            var cursor = 0
            for (symbol in 1..symbols) {
                val pairCount = pairsPerSymbol + if (symbol <= extraSymbols) 1 else 0
                repeat(pairCount * 2) {
                    tiles[cursor] = symbol
                    cursor++
                }
            }
            tiles.shuffle(random)
            val engine = LianliankanEngine(rows, cols, symbols, tiles, random)
            if (engine.findHint() == null) {
                engine.shuffleTiles()
            }
            return engine
        }

        /**
         * 按给定布局构造引擎（0 表示空格，正整数表示图案 id），不自动洗牌或补齐配对。
         * 主要用于测试与回放确定性的局面。
         */
        fun fromGrid(
            grid: List<List<Int>>,
            random: Random = Random(0),
        ): LianliankanEngine {
            require(grid.isNotEmpty()) { "grid must not be empty" }
            val cols = grid.first().size
            require(cols > 0) { "grid rows must not be empty" }
            require(grid.all { it.size == cols }) { "grid rows must have the same length" }
            val rows = grid.size
            val tiles = IntArray(rows * cols)
            var maxSymbol = 0
            for (row in 0 until rows) {
                for (column in 0 until cols) {
                    val value = grid[row][column]
                    require(value >= 0) { "grid values must be non-negative" }
                    tiles[row * cols + column] = value
                    if (value > maxSymbol) maxSymbol = value
                }
            }
            return LianliankanEngine(
                rows = rows,
                cols = cols,
                symbolCount = maxOf(1, maxSymbol),
                initialTiles = tiles,
                random = random,
            )
        }
    }
}
