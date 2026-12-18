package com.playbox.app.games.checkers

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/**
 * 西洋跳棋（English draughts）的纯逻辑引擎。
 *
 * 规则要点：
 * - 8×8 棋盘，只有深色格（(row + column) 为奇数）可以落子；白方在下方（row 5..7），黑方在上方（row 0..2）。
 * - 白方先行，向 row 0 方向前进；黑方向 row 7 方向前进；普通棋子只能斜向前进或向前跳吃。
 * - 王（king）可以斜向四个方向移动和吃子。
 * - 吃子为强制：只要存在吃子，就只能走吃子；连续跳吃必须跳到无法继续为止。
 * - 普通棋子到达对方底线即升王；跳吃到达底线时立即升王并结束本回合。
 * - 一方没有合法走法（包括棋子被吃光）即判负。
 *
 * 引擎不持有任何 Android 依赖，AI 搜索会复制棋盘而不是直接修改当前对局状态。
 */
enum class CheckersColor {
    WHITE,
    BLACK;

    fun other(): CheckersColor = if (this == WHITE) BLACK else WHITE
}

@Immutable
data class CheckersPiece(
    val color: CheckersColor,
    val isKing: Boolean = false,
)

@Immutable
data class CheckersPoint(
    val row: Int,
    val column: Int,
) {
    fun isValid(): Boolean = row in 0..7 && column in 0..7

    /** 深色格（可落子格）：(row + column) 为奇数。 */
    fun isPlayable(): Boolean = isValid() && ((row + column) and 1) == 1
}

/**
 * 一次完整的回合动作。普通移动的 [captured] 为空；吃子（含连跳）按跳跃顺序记录被吃掉的棋子位置。
 * 连跳被视为一个完整的 [CheckersMove]：玩家不能在半途停下，因此 [to] 一定是整条连跳链的终点。
 */
@Immutable
data class CheckersMove(
    val from: CheckersPoint,
    val to: CheckersPoint,
    val captured: List<CheckersPoint> = emptyList(),
) {
    val isCapture: Boolean get() = captured.isNotEmpty()
    val jumpCount: Int get() = captured.size
}

enum class CheckersOutcome {
    ONGOING,

    /** 对手的棋子被吃光。 */
    WIN_NO_PIECES,

    /** 对手还有棋子但没有任何合法走法（被堵死）。 */
    WIN_NO_MOVES,
}

@Immutable
data class CheckersStatus(
    val outcome: CheckersOutcome = CheckersOutcome.ONGOING,
    val winner: CheckersColor? = null,
) {
    val isGameOver: Boolean get() = outcome != CheckersOutcome.ONGOING
}

class CheckersEngine private constructor(initialized: Boolean) {
    private var board: Array<CheckersPiece?> = arrayOfNulls(BOARD_CELLS)
    private val history = mutableListOf<CheckersMove>()
    private var searchDeadlineNanos = 0L

    var sideToMove: CheckersColor = CheckersColor.WHITE
        private set
    var lastMove: CheckersMove? = null
        private set
    var status: CheckersStatus = CheckersStatus()
        private set

    val moveCount: Int get() = history.size

    constructor() : this(false)

    init {
        if (!initialized) {
            setupInitial()
            updateStatus()
        }
    }

    private constructor(copy: CheckersEngine) : this(true) {
        board = copy.board.copyOf()
        sideToMove = copy.sideToMove
        lastMove = copy.lastMove
        status = copy.status
        // 搜索副本共享根节点的截止时间，否则副本里的 timeUp() 会立即超时。
        searchDeadlineNanos = copy.searchDeadlineNanos
    }

    fun pieceAt(row: Int, column: Int): CheckersPiece? {
        if (row !in 0..7 || column !in 0..7) return null
        return board[row * BOARD_SIZE + column]
    }

    fun boardList(): List<CheckersPiece?> = board.toList()

    /** 当前行棋方的全部合法走法；存在吃子时只返回吃子走法。 */
    fun legalMoves(): List<CheckersMove> = movesFor(sideToMove)

    fun legalMovesFrom(from: CheckersPoint): List<CheckersMove> =
        legalMoves().filter { it.from == from }

    fun hasMandatoryCapture(): Boolean = legalMoves().any { it.isCapture }

    fun pieceCount(color: CheckersColor): Int = countPieces(color)

    /**
     * 执行一步合法走法（连跳视为一步）。不合法或对局已结束时返回 false。
     */
    fun makeMove(move: CheckersMove): Boolean {
        if (status.isGameOver) return false
        if (move !in legalMoves()) return false
        applyUnchecked(move)
        history.add(move)
        lastMove = move
        updateStatus()
        return true
    }

    /**
     * 为当前行棋方选择一步 AI 走法：迭代加深 + alpha-beta 剪枝 + 强制吃子延伸。
     * 搜索会限制在 [timeLimitMillis] 内，不会修改当前对局状态；无合法走法时返回 null。
     */
    fun chooseAiMove(
        maxDepth: Int = DEFAULT_AI_DEPTH,
        timeLimitMillis: Long = DEFAULT_AI_TIME_MILLIS,
    ): CheckersMove? {
        val rootMoves = legalMoves()
        if (rootMoves.isEmpty()) return null
        searchDeadlineNanos = System.nanoTime() + timeLimitMillis.coerceAtLeast(10L) * 1_000_000L
        var ordered = rootMoves.sortedByDescending { orderScore(it) }
        var best = ordered.first()
        val depthLimit = maxDepth.coerceAtLeast(1)
        for (depth in 1..depthLimit) {
            var alpha = -INF
            var iterationBest: CheckersMove? = null
            var completed = true
            for (move in ordered) {
                if (timeUp()) {
                    completed = false
                    break
                }
                val child = CheckersEngine(this)
                child.applyUnchecked(move)
                val score = -negamax(child, depth - 1, -INF, -alpha, ply = 1)
                if (score > alpha) {
                    alpha = score
                    iterationBest = move
                }
            }
            if (iterationBest != null) best = iterationBest
            if (!completed || timeUp()) break
            ordered = listOf(best) + ordered.filter { it != best }
        }
        return best
    }

    private fun setupInitial() {
        board = arrayOfNulls(BOARD_CELLS)
        for (row in 0..7) {
            for (column in 0..7) {
                if (!isPlayable(row, column)) continue
                when (row) {
                    in 0..2 -> board[index(row, column)] = CheckersPiece(CheckersColor.BLACK)
                    in 5..7 -> board[index(row, column)] = CheckersPiece(CheckersColor.WHITE)
                }
            }
        }
        sideToMove = CheckersColor.WHITE
        lastMove = null
        status = CheckersStatus()
        history.clear()
    }

    private fun applyUnchecked(move: CheckersMove) {
        val fromIndex = index(move.from)
        val piece = board[fromIndex] ?: return
        board[fromIndex] = null
        for (captured in move.captured) {
            board[index(captured)] = null
        }
        val promoted = !piece.isKing && move.to.row == backRank(piece.color)
        board[index(move.to)] = if (promoted) piece.copy(isKing = true) else piece
        sideToMove = sideToMove.other()
    }

    private fun updateStatus() {
        val sideMoves = movesFor(sideToMove)
        status = if (sideMoves.isEmpty()) {
            CheckersStatus(
                outcome = if (countPieces(sideToMove) == 0) {
                    CheckersOutcome.WIN_NO_PIECES
                } else {
                    CheckersOutcome.WIN_NO_MOVES
                },
                winner = sideToMove.other(),
            )
        } else {
            CheckersStatus()
        }
    }

    private fun movesFor(color: CheckersColor): List<CheckersMove> {
        val captures = mutableListOf<CheckersMove>()
        val simpleMoves = mutableListOf<CheckersMove>()
        for (row in 0..7) {
            for (column in 0..7) {
                val piece = board[row * BOARD_SIZE + column] ?: continue
                if (piece.color != color) continue
                val origin = CheckersPoint(row, column)
                collectCaptures(
                    origin = origin,
                    piece = piece,
                    current = origin,
                    capturedSoFar = mutableListOf(),
                    out = captures,
                )
                collectSimpleMoves(origin, piece, simpleMoves)
            }
        }
        return if (captures.isNotEmpty()) captures else simpleMoves
    }

    /**
     * 递归收集从 [origin] 出发的全部完整连跳链。
     * 只要还能继续跳，就不允许在当前落点停下；普通棋子跳到对方底线时立即升王并结束连跳。
     */
    private fun collectCaptures(
        origin: CheckersPoint,
        piece: CheckersPiece,
        current: CheckersPoint,
        capturedSoFar: MutableList<CheckersPoint>,
        out: MutableList<CheckersMove>,
    ) {
        var extended = false
        for ((dr, dc) in directionsFor(piece)) {
            val midRow = current.row + dr
            val midColumn = current.column + dc
            val landRow = current.row + 2 * dr
            val landColumn = current.column + 2 * dc
            if (landRow !in 0..7 || landColumn !in 0..7) continue
            val mid = CheckersPoint(midRow, midColumn)
            val land = CheckersPoint(landRow, landColumn)
            val midPiece = board[midRow * BOARD_SIZE + midColumn] ?: continue
            if (midPiece.color == piece.color) continue
            if (mid in capturedSoFar) continue
            if (board[landRow * BOARD_SIZE + landColumn] != null) continue
            extended = true
            capturedSoFar.add(mid)
            if (!piece.isKing && land.row == backRank(piece.color)) {
                // 普通棋子跳到底线：升王并结束本回合，不再继续连跳。
                out.add(
                    CheckersMove(
                        from = origin,
                        to = land,
                        captured = capturedSoFar.toList(),
                    ),
                )
            } else {
                collectCaptures(origin, piece, land, capturedSoFar, out)
            }
            capturedSoFar.removeAt(capturedSoFar.lastIndex)
        }
        if (!extended && capturedSoFar.isNotEmpty()) {
            out.add(
                CheckersMove(
                    from = origin,
                    to = current,
                    captured = capturedSoFar.toList(),
                ),
            )
        }
    }

    private fun collectSimpleMoves(
        origin: CheckersPoint,
        piece: CheckersPiece,
        out: MutableList<CheckersMove>,
    ) {
        for ((dr, dc) in directionsFor(piece)) {
            val row = origin.row + dr
            val column = origin.column + dc
            if (row !in 0..7 || column !in 0..7) continue
            if (board[row * BOARD_SIZE + column] != null) continue
            out.add(CheckersMove(from = origin, to = CheckersPoint(row, column)))
        }
    }

    private fun directionsFor(piece: CheckersPiece): List<Pair<Int, Int>> =
        if (piece.isKing) ALL_DIRECTIONS else forwardDirections(piece.color)

    private fun countPieces(color: CheckersColor): Int {
        var count = 0
        for (cell in board) {
            if (cell != null && cell.color == color) count += 1
        }
        return count
    }

    // ---- AI 搜索 ----

    private fun timeUp(): Boolean = System.nanoTime() >= searchDeadlineNanos

    private fun negamax(
        engine: CheckersEngine,
        depth: Int,
        alpha: Int,
        beta: Int,
        ply: Int,
    ): Int {
        if (timeUp()) return engine.evaluate()
        val moves = engine.movesFor(engine.sideToMove)
        if (moves.isEmpty()) return -(MATE_SCORE - ply)
        if (depth <= 0) return engine.quiesce(alpha, beta, ply, QUIESCENCE_DEPTH)
        var localAlpha = alpha
        val ordered = moves.sortedByDescending { engine.orderScore(it) }
        for (move in ordered) {
            val child = CheckersEngine(engine)
            child.applyUnchecked(move)
            val score = -negamax(child, depth - 1, -beta, -localAlpha, ply + 1)
            if (score >= beta) return score
            if (score > localAlpha) localAlpha = score
            if (timeUp()) break
        }
        return localAlpha
    }

    /**
     * 吃子延伸：强制吃子规则下，只要当前方有吃子就必须走吃子，
     * 因此沿强制吃子序列继续搜索若干层，避免在吃子中途静态评估造成误判。
     */
    private fun quiesce(alpha: Int, beta: Int, ply: Int, qDepth: Int): Int {
        if (timeUp()) return evaluate()
        val moves = movesFor(sideToMove)
        if (moves.isEmpty()) return -(MATE_SCORE - ply)
        if (moves.first().isCapture.not() || qDepth <= 0) return evaluate()
        var localAlpha = alpha
        val ordered = moves.sortedByDescending { orderScore(it) }
        for (move in ordered) {
            val child = CheckersEngine(this)
            child.applyUnchecked(move)
            val score = -child.quiesce(-beta, -localAlpha, ply + 1, qDepth - 1)
            if (score >= beta) return score
            if (score > localAlpha) localAlpha = score
            if (timeUp()) break
        }
        return localAlpha
    }

    /** 从当前行棋方视角评估局面：子力 + 升王进度 + 中心控制。 */
    private fun evaluate(): Int {
        var score = 0
        for (row in 0..7) {
            for (column in 0..7) {
                val piece = board[row * BOARD_SIZE + column] ?: continue
                val value = pieceValue(piece, row, column)
                score += if (piece.color == sideToMove) value else -value
            }
        }
        return score
    }

    private fun pieceValue(piece: CheckersPiece, row: Int, column: Int): Int {
        val centerBonus = (7 - abs(column * 2 - 7)) * 2
        return if (piece.isKing) {
            KING_VALUE + centerBonus
        } else {
            val advancement = if (piece.color == CheckersColor.WHITE) 7 - row else row
            MAN_VALUE + advancement * 4 + centerBonus
        }
    }

    private fun orderScore(move: CheckersMove): Int {
        val piece = pieceAt(move.from.row, move.from.column)
        var score = move.captured.size * 100
        if (piece != null && !piece.isKing && move.to.row == backRank(piece.color)) {
            score += 60
        }
        return score
    }

    companion object {
        private const val BOARD_SIZE = 8
        private const val BOARD_CELLS = BOARD_SIZE * BOARD_SIZE
        private const val MAN_VALUE = 100
        private const val KING_VALUE = 170
        private const val MATE_SCORE = 100_000
        private const val INF = 1_000_000
        private const val QUIESCENCE_DEPTH = 2
        private const val DEFAULT_AI_DEPTH = 2
        private const val DEFAULT_AI_TIME_MILLIS = 300L

        private val ALL_DIRECTIONS = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
        private val FORWARD_WHITE = listOf(-1 to -1, -1 to 1)
        private val FORWARD_BLACK = listOf(1 to -1, 1 to 1)

        /**
         * 用给定棋子布局构造引擎（供测试与残局分析使用）。
         * 只接受深色格上的棋子；若行棋方一开始就无子可动，状态会立即判负。
         */
        fun fromBoard(
            pieces: Map<CheckersPoint, CheckersPiece>,
            sideToMove: CheckersColor = CheckersColor.WHITE,
        ): CheckersEngine {
            val engine = CheckersEngine(initialized = true)
            engine.board = arrayOfNulls(BOARD_CELLS)
            for ((point, piece) in pieces) {
                require(point.isPlayable()) { "棋子只能放在深色格：$point" }
                engine.board[point.row * BOARD_SIZE + point.column] = piece
            }
            engine.sideToMove = sideToMove
            engine.lastMove = null
            engine.history.clear()
            engine.status = CheckersStatus()
            engine.updateStatus()
            return engine
        }

        private fun isPlayable(row: Int, column: Int): Boolean = ((row + column) and 1) == 1

        private fun backRank(color: CheckersColor): Int = if (color == CheckersColor.WHITE) 0 else 7

        private fun forwardDirections(color: CheckersColor): List<Pair<Int, Int>> =
            if (color == CheckersColor.WHITE) FORWARD_WHITE else FORWARD_BLACK

        private fun index(row: Int, column: Int): Int = row * BOARD_SIZE + column

        private fun index(point: CheckersPoint): Int = point.row * BOARD_SIZE + point.column
    }
}
