package com.playbox.app.games.reversi

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlin.random.Random

const val REVERSI_SIZE = 8
const val REVERSI_EMPTY = 0
const val REVERSI_BLACK = 1
const val REVERSI_WHITE = 2

@Serializable
enum class ReversiMode {
    AI,
    LOCAL,
}

@Serializable
@Immutable
data class ReversiMove(
    val index: Int,
    val player: Int,
    val flipped: List<Int>,
)

@Serializable
data class ReversiSnapshot(
    val board: List<Int>,
    val currentPlayer: Int,
    val gameOver: Boolean,
    val lastMove: Int?,
    val passedPlayer: Int,
    val blackCount: Int,
    val whiteCount: Int,
)

/**
 * 8×8 黑白棋。黑方先手，落子必须夹住至少一枚对手棋子。
 * row 0 是棋盘顶部；无子可下时自动跳过，双方都无法落子时结束。
 */
class ReversiEngine(
    private val random: Random = Random.Default,
) {
    private val cells = IntArray(REVERSI_SIZE * REVERSI_SIZE)
    private val undoStack = ArrayDeque<BoardState>()

    var currentPlayer: Int = REVERSI_BLACK
        private set
    var gameOver: Boolean = false
        private set
    var lastMove: Int? = null
        private set
    var passedPlayer: Int = 0
        private set
    var lastFlipped: List<Int> = emptyList()
        private set

    val board: List<Int> get() = cells.toList()
    val legalMoves: List<Int> get() = legalMovesFor(currentPlayer)
    val blackCount: Int get() = cells.count { it == REVERSI_BLACK }
    val whiteCount: Int get() = cells.count { it == REVERSI_WHITE }
    val moveCount: Int get() = cells.count { it != REVERSI_EMPTY }
    val isGameOver: Boolean get() = gameOver
    val winner: Int
        get() = when {
            !gameOver -> 0
            blackCount > whiteCount -> REVERSI_BLACK
            whiteCount > blackCount -> REVERSI_WHITE
            else -> 0
        }
    val lastAction: ReversiMove? get() = lastMove?.let { ReversiMove(it, cells[it], lastFlipped) }

    init {
        reset()
    }

    fun cell(row: Int, column: Int): Int {
        if (row !in 0 until REVERSI_SIZE || column !in 0 until REVERSI_SIZE) return -1
        return cells[row * REVERSI_SIZE + column]
    }

    fun cell(index: Int): Int = if (index in cells.indices) cells[index] else -1

    fun canPlay(index: Int): Boolean {
        if (gameOver || index !in cells.indices || cells[index] != REVERSI_EMPTY) return false
        return flipsFor(index, currentPlayer).isNotEmpty()
    }

    /** 落子并处理翻子、跳过回合与终局。返回被翻掉的棋子位置。 */
    fun play(index: Int): List<Int> {
        if (gameOver || index !in cells.indices || cells[index] != REVERSI_EMPTY) return emptyList()
        val player = currentPlayer
        val flips = flipsFor(index, player)
        if (flips.isEmpty()) return emptyList()
        undoStack.addLast(BoardState(cells.copyOf(), player, gameOver, lastMove, passedPlayer, lastFlipped))
        cells[index] = player
        flips.forEach { cells[it] = player }
        lastMove = index
        lastFlipped = flips
        passedPlayer = 0
        currentPlayer = other(player)
        resolvePasses()
        return flips
    }

    fun undo(): Boolean {
        val state = undoStack.removeLastOrNull() ?: return false
        state.board.copyInto(cells)
        currentPlayer = state.player
        gameOver = state.gameOver
        lastMove = state.lastMove
        passedPlayer = state.passedPlayer
        lastFlipped = state.flipped
        return true
    }

    fun reset() {
        cells.fill(REVERSI_EMPTY)
        cells[3 * REVERSI_SIZE + 3] = REVERSI_WHITE
        cells[3 * REVERSI_SIZE + 4] = REVERSI_BLACK
        cells[4 * REVERSI_SIZE + 3] = REVERSI_BLACK
        cells[4 * REVERSI_SIZE + 4] = REVERSI_WHITE
        currentPlayer = REVERSI_BLACK
        gameOver = false
        lastMove = null
        passedPlayer = 0
        lastFlipped = emptyList()
        undoStack.clear()
    }

    /** 当前方无子可下时自动跳过；用于恢复存档或 AI 前置检查。 */
    fun advancePassIfNeeded(): Int {
        if (gameOver) return 0
        if (legalMovesFor(currentPlayer).isNotEmpty()) return 0
        val skipped = currentPlayer
        val fallback = other(skipped)
        if (legalMovesFor(fallback).isEmpty()) {
            gameOver = true
            passedPlayer = skipped
            currentPlayer = skipped
        } else {
            passedPlayer = skipped
            currentPlayer = fallback
        }
        return skipped
    }

    fun snapshot(): ReversiSnapshot = ReversiSnapshot(
        board = board,
        currentPlayer = currentPlayer,
        gameOver = gameOver,
        lastMove = lastMove,
        passedPlayer = passedPlayer,
        blackCount = blackCount,
        whiteCount = whiteCount,
    )

    /** AI 选择落子位置；优先角位，再考虑翻子数与行动力。 */
    fun chooseAiMove(): Int? {
        if (gameOver) return null
        val legal = legalMoves
        if (legal.isEmpty()) return null
        val me = currentPlayer
        val corners = legal.filter { it in CORNER_CELLS }
        if (corners.isNotEmpty()) {
            return corners.maxByOrNull { flipsFor(it, me).size } ?: corners.randomOrNull(random)
        }
        var bestScore = Int.MIN_VALUE
        val best = mutableListOf<Int>()
        for (index in legal) {
            val flips = flipsFor(index, me)
            val nextBoard = cells.copyOf()
            nextBoard[index] = me
            flips.forEach { nextBoard[it] = me }
            val score = minimax(
                board = nextBoard,
                player = other(me),
                depth = 3,
                alpha = Int.MIN_VALUE + 1,
                beta = Int.MAX_VALUE - 1,
                me = me,
            ) + positionalWeight(index) + flips.size * 3
            when {
                score > bestScore -> {
                    bestScore = score
                    best.clear()
                    best += index
                }
                score == bestScore -> best += index
            }
        }
        return best.randomOrNull(random) ?: legal.randomOrNull(random)
    }

    private fun minimax(board: IntArray, player: Int, depth: Int, alpha: Int, beta: Int, me: Int): Int {
        if (depth <= 0 || isTerminal(board)) return evaluate(board, me)
        val moves = legalMovesOn(board, player)
        if (moves.isEmpty()) return evaluate(board, me)
        var localAlpha = alpha
        var localBeta = beta
        if (player == me) {
            var best = Int.MIN_VALUE
            for (index in moves) {
                val next = applyMove(board, index, player)
                val score = minimax(next, other(player), depth - 1, localAlpha, localBeta, me)
                if (score > best) best = score
                if (best > localAlpha) localAlpha = best
                if (localAlpha >= localBeta) break
            }
            return best
        }
        var best = Int.MAX_VALUE
        for (index in moves) {
            val next = applyMove(board, index, player)
            val score = minimax(next, other(player), depth - 1, localAlpha, localBeta, me)
            if (score < best) best = score
            if (best < localBeta) localBeta = best
            if (localAlpha >= localBeta) break
        }
        return best
    }

    private fun evaluate(board: IntArray, me: Int): Int {
        val opponent = other(me)
        var score = 0
        board.forEachIndexed { index, value ->
            when (value) {
                me -> score += if (index in CORNER_CELLS) 35 else 1
                opponent -> score -= if (index in CORNER_CELLS) 35 else 1
            }
        }
        score += (legalMovesOn(board, me).size - legalMovesOn(board, opponent).size) * 8
        return score
    }

    private fun isTerminal(board: IntArray): Boolean =
        legalMovesOn(board, REVERSI_BLACK).isEmpty() && legalMovesOn(board, REVERSI_WHITE).isEmpty()

    private fun applyMove(board: IntArray, index: Int, player: Int): IntArray {
        val next = board.copyOf()
        next[index] = player
        flipsOn(next, index, player).forEach { next[it] = player }
        return next
    }

    private fun legalMovesFor(player: Int): List<Int> =
        cells.indices.filter { cells[it] == REVERSI_EMPTY && flipsFor(it, player).isNotEmpty() }

    private fun legalMovesOn(board: IntArray, player: Int): List<Int> =
        board.indices.filter { board[it] == REVERSI_EMPTY && flipsOn(board, it, player).isNotEmpty() }

    fun flipsFor(index: Int, player: Int): List<Int> = flipsOn(cells, index, player)

    private fun flipsOn(board: IntArray, index: Int, player: Int): List<Int> {
        if (index !in board.indices || board[index] != REVERSI_EMPTY) return emptyList()
        val row = index / REVERSI_SIZE
        val column = index % REVERSI_SIZE
        val opponent = other(player)
        val result = mutableListOf<Int>()
        for ((dr, dc) in DIRECTIONS) {
            var r = row + dr
            var c = column + dc
            val line = mutableListOf<Int>()
            while (r in 0 until REVERSI_SIZE && c in 0 until REVERSI_SIZE) {
                val at = r * REVERSI_SIZE + c
                when (board[at]) {
                    opponent -> line += at
                    player -> {
                        if (line.isNotEmpty()) result += line
                        break
                    }
                    else -> break
                }
                r += dr
                c += dc
            }
        }
        return result
    }

    private fun resolvePasses() {
        if (legalMovesFor(currentPlayer).isNotEmpty()) return
        val skipped = currentPlayer
        val fallback = other(skipped)
        if (legalMovesFor(fallback).isEmpty()) {
            gameOver = true
            passedPlayer = skipped
            currentPlayer = skipped
        } else {
            passedPlayer = skipped
            currentPlayer = fallback
        }
    }

    private fun positionalWeight(index: Int): Int {
        val row = index / REVERSI_SIZE
        val column = index % REVERSI_SIZE
        val distance = minOf(row, REVERSI_SIZE - 1 - row, column, REVERSI_SIZE - 1 - column)
        return when (distance) {
            0 -> 40
            1 -> -8
            else -> 0
        }
    }

    private data class BoardState(
        val board: IntArray,
        val player: Int,
        val gameOver: Boolean,
        val lastMove: Int?,
        val passedPlayer: Int,
        val flipped: List<Int>,
    )

    companion object {
        private val DIRECTIONS = listOf(
            -1 to -1, -1 to 0, -1 to 1,
            0 to -1, 0 to 1,
            1 to -1, 1 to 0, 1 to 1,
        )
        private val CORNER_CELLS = setOf(0, 7, 56, 63)

        fun other(player: Int): Int = if (player == REVERSI_BLACK) REVERSI_WHITE else REVERSI_BLACK

        fun restore(snapshot: ReversiSnapshot): ReversiEngine {
            val engine = ReversiEngine()
            snapshot.board.forEachIndexed { index, value ->
                if (index in engine.cells.indices) engine.cells[index] = value
            }
            engine.currentPlayer = snapshot.currentPlayer
            engine.gameOver = snapshot.gameOver
            engine.lastMove = snapshot.lastMove
            engine.passedPlayer = snapshot.passedPlayer
            engine.lastFlipped = emptyList()
            engine.undoStack.clear()
            return engine
        }
    }
}
