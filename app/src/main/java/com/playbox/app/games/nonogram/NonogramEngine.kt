package com.playbox.app.games.nonogram

import androidx.compose.runtime.Immutable
import kotlin.random.Random

enum class NonogramDifficulty(
    val label: String,
    val size: Int,
) {
    EASY("简单", 5),
    NORMAL("普通", 8),
    HARD("困难", 10),
}

enum class NonogramCell { UNKNOWN, FILLED, MARKED }

enum class NonogramMoveResult { CHANGED, SOLVED, UNCHANGED }

@Immutable
data class NonogramPuzzle(
    val size: Int,
    val solution: List<Boolean>,
    val rowClues: List<List<Int>>,
    val colClues: List<List<Int>>,
)

/**
 * 数织纯逻辑：数字提示表示该行/列中连续填充格的数量与顺序。
 * 完成条件按当前已填充格计算出的行列提示与原提示一致，因此存在多种填法时任一合法解都算完成。
 */
class NonogramEngine(
    val difficulty: NonogramDifficulty,
    puzzle: NonogramPuzzle = generatePuzzle(difficulty, Random.Default),
) {
    val size: Int = difficulty.size
    val solution: List<Boolean> = puzzle.solution.toList()
    val rowClues: List<List<Int>> = puzzle.rowClues.map { it.toList() }
    val colClues: List<List<Int>> = puzzle.colClues.map { it.toList() }

    private val _cells = MutableList(size * size) { NonogramCell.UNKNOWN }
    var moves: Int = 0
        private set
    var solved: Boolean = false
        private set

    init {
        require(solution.size == size * size) { "数织图案尺寸与难度不符" }
        require(rowClues.size == size && colClues.size == size) { "数织提示数量不足" }
    }

    val cells: List<NonogramCell> get() = _cells.toList()
    val targetFilled: Int get() = solution.count { it }
    val filledCount: Int get() = _cells.count { it == NonogramCell.FILLED }
    val markedCount: Int get() = _cells.count { it == NonogramCell.MARKED }

    /** 点击循环：未知 → 填充 → 标记 → 未知。 */
    fun toggle(index: Int): NonogramMoveResult {
        if (index !in _cells.indices || solved) return NonogramMoveResult.UNCHANGED
        _cells[index] = when (_cells[index]) {
            NonogramCell.UNKNOWN -> NonogramCell.FILLED
            NonogramCell.FILLED -> NonogramCell.MARKED
            NonogramCell.MARKED -> NonogramCell.UNKNOWN
        }
        moves += 1
        if (isCluesSatisfied()) {
            solved = true
            return NonogramMoveResult.SOLVED
        }
        return NonogramMoveResult.CHANGED
    }

    /** 提示会填入/标记一个尚未正确的格子；不会直接完成整题。 */
    fun hint(): Boolean {
        if (solved) return false
        val wrongFilled = _cells.indices.firstOrNull {
            _cells[it] == NonogramCell.FILLED && !solution[it]
        }
        val needFill = _cells.indices.firstOrNull {
            solution[it] && _cells[it] != NonogramCell.FILLED
        }
        val wrongMarked = _cells.indices.firstOrNull {
            _cells[it] == NonogramCell.MARKED && solution[it]
        }
        val needMark = _cells.indices.firstOrNull {
            !solution[it] && _cells[it] != NonogramCell.MARKED
        }
        val index = wrongFilled ?: needFill ?: wrongMarked ?: needMark ?: return false
        _cells[index] = if (solution[index]) NonogramCell.FILLED else NonogramCell.MARKED
        moves += 2
        if (isCluesSatisfied()) solved = true
        return true
    }

    fun isCluesSatisfied(): Boolean {
        val filled = _cells.map { it == NonogramCell.FILLED }
        for (row in 0 until size) {
            val line = (0 until size).map { col -> filled[row * size + col] }
            if (runsOf(line) != rowClues[row]) return false
        }
        for (col in 0 until size) {
            val line = (0 until size).map { row -> filled[row * size + col] }
            if (runsOf(line) != colClues[col]) return false
        }
        return true
    }

    fun reset() {
        _cells.fill(NonogramCell.UNKNOWN)
        moves = 0
        solved = false
    }

    fun score(): Int {
        if (!solved) return 0
        return (difficulty.size * 100 - moves * 3).coerceAtLeast(MIN_SCORE)
    }

    companion object {
        const val MIN_SCORE = 100

        fun runsOf(line: List<Boolean>): List<Int> {
            val runs = mutableListOf<Int>()
            var current = 0
            for (cell in line) {
                if (cell) {
                    current += 1
                } else if (current > 0) {
                    runs += current
                    current = 0
                }
            }
            if (current > 0) runs += current
            return runs.ifEmpty { listOf(0) }
        }

        fun cluesFor(solution: List<Boolean>, size: Int): Pair<List<List<Int>>, List<List<Int>>> {
            val rows = (0 until size).map { row ->
                runsOf((0 until size).map { col -> solution[row * size + col] })
            }
            val cols = (0 until size).map { col ->
                runsOf((0 until size).map { row -> solution[row * size + col] })
            }
            return rows to cols
        }

        fun generatePuzzle(
            difficulty: NonogramDifficulty,
            random: Random = Random.Default,
        ): NonogramPuzzle {
            val size = difficulty.size
            val solution = MutableList(size * size) { false }
            // 随机方块团：先撒若干矩形，再补少量散点，避免完全噪声化的图案。
            repeat(size * 2 + 2) {
                val top = random.nextInt(size)
                val left = random.nextInt(size)
                val height = random.nextInt(1, 3)
                val width = random.nextInt(1, 3)
                for (row in top until minOf(size, top + height)) {
                    for (col in left until minOf(size, left + width)) {
                        solution[row * size + col] = true
                    }
                }
            }
            if (solution.none { it }) solution[random.nextInt(solution.size)] = true
            val (rows, cols) = cluesFor(solution, size)
            return NonogramPuzzle(
                size = size,
                solution = solution,
                rowClues = rows,
                colClues = cols,
            )
        }
    }
}
