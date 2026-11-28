package com.playbox.app.games.connectfour

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlin.random.Random

const val CONNECT_FOUR_COLUMNS = 7
const val CONNECT_FOUR_ROWS = 6
const val CONNECT_FOUR_RED = 1
const val CONNECT_FOUR_YELLOW = 2

@Serializable
enum class ConnectFourMode {
    AI,
    LOCAL,
}

@Serializable
@Immutable
data class ConnectFourMove(
    val column: Int,
    val row: Int,
    val player: Int,
)

@Serializable
data class ConnectFourSnapshot(
    val board: List<Int>,
    val moves: List<Int>,
    val currentPlayer: Int,
    val winner: Int,
    val winningCells: List<Int>,
    val lastMove: ConnectFourMove?,
)

/**
 * 7×6 四子棋。红方先手，棋子落到所选列的最底部。
 * 0=空，1=红，2=黄；row 0 是棋盘顶部。
 */
class ConnectFourEngine(
    private val random: Random = Random.Default,
) {
    private val cells = IntArray(CONNECT_FOUR_COLUMNS * CONNECT_FOUR_ROWS)
    private val history = mutableListOf<Int>()
    private var lastMove: ConnectFourMove? = null

    var currentPlayer: Int = CONNECT_FOUR_RED
        private set
    var winner: Int = 0
        private set
    var winningCells: List<Int> = emptyList()
        private set

    val board: List<Int> get() = cells.toList()
    val moveCount: Int get() = history.size
    val isDraw: Boolean get() = winner == 0 && history.size >= CONNECT_FOUR_COLUMNS * CONNECT_FOUR_ROWS
    val isGameOver: Boolean get() = winner != 0 || isDraw
    val columns: Int get() = CONNECT_FOUR_COLUMNS
    val rows: Int get() = CONNECT_FOUR_ROWS
    val lastDrop: ConnectFourMove? get() = lastMove

    fun cell(row: Int, column: Int): Int {
        if (row !in 0 until CONNECT_FOUR_ROWS || column !in 0 until CONNECT_FOUR_COLUMNS) return -1
        return cells[row * CONNECT_FOUR_COLUMNS + column]
    }

    fun canDrop(column: Int): Boolean {
        if (column !in 0 until CONNECT_FOUR_COLUMNS) return false
        return !isGameOver && cells[column] == 0
    }

    fun drop(column: Int): Int {
        if (!canDrop(column)) return -1
        val row = landingRow(column)
        if (row < 0) return -1
        val player = currentPlayer
        cells[row * CONNECT_FOUR_COLUMNS + column] = player
        history += column
        lastMove = ConnectFourMove(column, row, player)
        val win = findWin(row, column, player)
        if (win.isNotEmpty()) {
            winner = player
            winningCells = win
        } else if (history.size < CONNECT_FOUR_COLUMNS * CONNECT_FOUR_ROWS) {
            currentPlayer = other(player)
        }
        return row
    }

    fun undo(): Boolean {
        val column = history.removeLastOrNull() ?: return false
        val row = topRow(column)
        if (row < 0) return false
        val player = cells[row * CONNECT_FOUR_COLUMNS + column]
        cells[row * CONNECT_FOUR_COLUMNS + column] = 0
        winner = 0
        winningCells = emptyList()
        currentPlayer = player
        lastMove = history.lastOrNull()?.let { lastColumn ->
            val lastRow = topRow(lastColumn)
            if (lastRow < 0) null else ConnectFourMove(
                column = lastColumn,
                row = lastRow,
                player = cells[lastRow * CONNECT_FOUR_COLUMNS + lastColumn],
            )
        }
        return true
    }

    fun reset() {
        cells.fill(0)
        history.clear()
        lastMove = null
        currentPlayer = CONNECT_FOUR_RED
        winner = 0
        winningCells = emptyList()
    }

    fun snapshot(): ConnectFourSnapshot = ConnectFourSnapshot(
        board = board,
        moves = history.toList(),
        currentPlayer = currentPlayer,
        winner = winner,
        winningCells = winningCells,
        lastMove = lastMove,
    )

    /** AI 选择落子列。会优先取胜，其次封堵，再用有限深度搜索。 */
    fun chooseAiMove(): Int? {
        if (isGameOver) return null
        val me = currentPlayer
        val opponent = other(me)
        val legal = (0 until CONNECT_FOUR_COLUMNS).filter { canDrop(it) }
        if (legal.isEmpty()) return null
        legal.firstOrNull { column -> wouldWin(column, me) }?.let { return it }
        legal.firstOrNull { column -> wouldWin(column, opponent) }?.let { return it }

        var bestScore = Int.MIN_VALUE
        val bestColumns = mutableListOf<Int>()
        for (column in legal.sortedBy { kotlin.math.abs(it - 3) }) {
            val row = landingRow(column)
            cells[row * CONNECT_FOUR_COLUMNS + column] = me
            val score = minimax(
                depth = 4,
                player = opponent,
                alpha = Int.MIN_VALUE + 1,
                beta = Int.MAX_VALUE - 1,
                me = me,
            )
            cells[row * CONNECT_FOUR_COLUMNS + column] = 0
            when {
                score > bestScore -> {
                    bestScore = score
                    bestColumns.clear()
                    bestColumns += column
                }
                score == bestScore -> bestColumns += column
            }
        }
        return bestColumns.randomOrNull(random) ?: legal.first()
    }

    private fun minimax(depth: Int, player: Int, alpha: Int, beta: Int, me: Int): Int {
        if (winner != 0) return if (winner == me) 1_000_000 + depth else -1_000_000 - depth
        if (isDraw) return 0
        if (depth <= 0) return evaluate(me)

        val legal = (0 until CONNECT_FOUR_COLUMNS).filter { canDrop(it) }
        if (legal.isEmpty()) return evaluate(me)
        var localAlpha = alpha
        var localBeta = beta
        if (player == me) {
            var best = Int.MIN_VALUE
            for (column in legal) {
                val row = landingRow(column)
                cells[row * CONNECT_FOUR_COLUMNS + column] = player
                val score = minimax(depth - 1, other(player), localAlpha, localBeta, me)
                cells[row * CONNECT_FOUR_COLUMNS + column] = 0
                if (score > best) best = score
                if (best > localAlpha) localAlpha = best
                if (localAlpha >= localBeta) break
            }
            return best
        }
        var best = Int.MAX_VALUE
        for (column in legal) {
            val row = landingRow(column)
            cells[row * CONNECT_FOUR_COLUMNS + column] = player
            val score = minimax(depth - 1, other(player), localAlpha, localBeta, me)
            cells[row * CONNECT_FOUR_COLUMNS + column] = 0
            if (score < best) best = score
            if (best < localBeta) localBeta = best
            if (localAlpha >= localBeta) break
        }
        return best
    }

    private fun evaluate(me: Int): Int {
        val opponent = other(me)
        var score = 0
        for (row in 0 until CONNECT_FOUR_ROWS) {
            for (column in 0 until 4) {
                score += windowScore(me, opponent, row, column, 0, 1)
            }
        }
        for (row in 0 until 3) {
            for (column in 0 until CONNECT_FOUR_COLUMNS) {
                score += windowScore(me, opponent, row, column, 1, 0)
            }
        }
        for (row in 0 until 3) {
            for (column in 0 until 4) {
                score += windowScore(me, opponent, row, column, 1, 1)
            }
        }
        for (row in 0 until 3) {
            for (column in 3 until CONNECT_FOUR_COLUMNS) {
                score += windowScore(me, opponent, row, column, 1, -1)
            }
        }
        for (row in 0 until CONNECT_FOUR_ROWS) {
            if (cells[row * CONNECT_FOUR_COLUMNS + 3] == me) score += 5
            if (cells[row * CONNECT_FOUR_COLUMNS + 3] == opponent) score -= 5
        }
        return score
    }

    private fun windowScore(me: Int, opponent: Int, startRow: Int, startColumn: Int, dr: Int, dc: Int): Int {
        var mine = 0
        var theirs = 0
        var empty = 0
        repeat(4) { offset ->
            when (cells[(startRow + dr * offset) * CONNECT_FOUR_COLUMNS + startColumn + dc * offset]) {
                me -> mine += 1
                opponent -> theirs += 1
                else -> empty += 1
            }
        }
        return when {
            mine == 4 -> 100_000
            theirs == 4 -> -100_000
            mine == 3 && empty == 1 -> 1_000
            theirs == 3 && empty == 1 -> -1_000
            mine == 2 && empty == 2 -> 40
            theirs == 2 && empty == 2 -> -40
            else -> 0
        }
    }

    private fun wouldWin(column: Int, player: Int): Boolean {
        val row = landingRow(column)
        if (row < 0) return false
        val index = row * CONNECT_FOUR_COLUMNS + column
        cells[index] = player
        val win = findWin(row, column, player).isNotEmpty()
        cells[index] = 0
        return win
    }

    private fun landingRow(column: Int): Int {
        for (row in CONNECT_FOUR_ROWS - 1 downTo 0) {
            if (cells[row * CONNECT_FOUR_COLUMNS + column] == 0) return row
        }
        return -1
    }

    private fun topRow(column: Int): Int {
        for (row in 0 until CONNECT_FOUR_ROWS) {
            if (cells[row * CONNECT_FOUR_COLUMNS + column] != 0) return row
        }
        return -1
    }

    private fun findWin(row: Int, column: Int, player: Int): List<Int> {
        for ((dr, dc) in DIRECTIONS) {
            val line = mutableListOf<Int>()
            var r = row
            var c = column
            while (r in 0 until CONNECT_FOUR_ROWS && c in 0 until CONNECT_FOUR_COLUMNS &&
                cells[r * CONNECT_FOUR_COLUMNS + c] == player
            ) {
                line += r * CONNECT_FOUR_COLUMNS + c
                r -= dr
                c -= dc
            }
            line.reverse()
            r = row + dr
            c = column + dc
            while (r in 0 until CONNECT_FOUR_ROWS && c in 0 until CONNECT_FOUR_COLUMNS &&
                cells[r * CONNECT_FOUR_COLUMNS + c] == player
            ) {
                line += r * CONNECT_FOUR_COLUMNS + c
                r += dr
                c += dc
            }
            if (line.size >= 4) return line
        }
        return emptyList()
    }

    companion object {
        private val DIRECTIONS = listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1)

        fun other(player: Int): Int = if (player == CONNECT_FOUR_RED) CONNECT_FOUR_YELLOW else CONNECT_FOUR_RED

        fun restore(snapshot: ConnectFourSnapshot): ConnectFourEngine {
            val engine = ConnectFourEngine()
            snapshot.board.forEachIndexed { index, value ->
                if (index in engine.cells.indices) engine.cells[index] = value
            }
            engine.history.clear()
            engine.history.addAll(snapshot.moves)
            engine.currentPlayer = snapshot.currentPlayer
            engine.winner = snapshot.winner
            engine.winningCells = snapshot.winningCells
            engine.lastMove = snapshot.lastMove
            return engine
        }
    }
}
