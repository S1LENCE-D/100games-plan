package com.playbox.app.games.klotski

import kotlinx.serialization.Serializable
import kotlin.random.Random

enum class KlotskiDirection(val dRow: Int, val dCol: Int) {
    UP(-1, 0),
    DOWN(1, 0),
    LEFT(0, -1),
    RIGHT(0, 1),
}

@Serializable
data class KlotskiPieceState(
    val id: String,
    val row: Int,
    val col: Int,
)

@Serializable
data class KlotskiSnapshot(
    val levelIndex: Int,
    val pieces: List<KlotskiPieceState>,
    val moves: Int,
    val totalScore: Int,
)

data class KlotskiPiece(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val row: Int,
    val col: Int,
) {
    val cells: List<Pair<Int, Int>>
        get() = buildList {
            for (r in row until row + height) {
                for (c in col until col + width) add(r to c)
            }
        }
}

/**
 * 4×5 华容道。棋盘坐标左上为 (0,0)，曹操为 2×2，移到底部中央即过关。
 *
 * 关卡由目标局面反向随机滑动生成，因此每一关都保证存在回到目标局面的解。
 */
class KlotskiEngine(
    val levelIndex: Int = 0,
    initialPieces: List<KlotskiPiece>? = null,
    private val resetPieces: List<KlotskiPiece>? = null,
    initialMoves: Int = 0,
    initialTotalScore: Int = 0,
) {
    private val startPieces: List<KlotskiPiece> = resetPieces ?: initialPieces ?: generateStart(levelIndex)
    private var pieces: MutableList<KlotskiPiece> = (initialPieces ?: startPieces).toMutableList()
    private var moves = initialMoves
    private var totalScore = initialTotalScore
    private val history = ArrayDeque<KlotskiHistory>()

    val boardWidth: Int get() = KLOTSKI_WIDTH
    val boardHeight: Int get() = KLOTSKI_HEIGHT
    val pieceStates: List<KlotskiPiece> get() = pieces
    val moveCount: Int get() = moves
    val score: Int get() = totalScore
    val canUndo: Boolean get() = history.isNotEmpty()
    val cao: KlotskiPiece get() = pieces.first { it.id == CAO_ID }
    val isSolved: Boolean get() = cao.row == 3 && cao.col == 1

    fun piece(id: String): KlotskiPiece? = pieces.firstOrNull { it.id == id }

    fun pieceAt(row: Int, col: Int): KlotskiPiece? =
        pieces.firstOrNull { row in it.row until it.row + it.height && col in it.col until it.col + it.width }

    fun canMove(id: String, direction: KlotskiDirection): Boolean {
        val piece = piece(id) ?: return false
        val nextRow = piece.row + direction.dRow
        val nextCol = piece.col + direction.dCol
        if (nextRow < 0 || nextCol < 0 || nextRow + piece.height > boardHeight || nextCol + piece.width > boardWidth) {
            return false
        }
        val occupied = occupiedCells(excluding = id)
        for (row in nextRow until nextRow + piece.height) {
            for (col in nextCol until nextCol + piece.width) {
                if (row to col in occupied) return false
            }
        }
        return true
    }

    fun legalMoves(id: String): List<KlotskiDirection> =
        KlotskiDirection.entries.filter { canMove(id, it) }

    fun move(id: String, direction: KlotskiDirection): Boolean {
        if (isSolved || !canMove(id, direction)) return false
        val piece = piece(id) ?: return false
        history.addLast(KlotskiHistory(pieces.toList(), moves))
        pieces = pieces.map {
            if (it.id == id) it.copy(row = it.row + direction.dRow, col = it.col + direction.dCol) else it
        }.toMutableList()
        moves++
        return true
    }

    fun undo(): Boolean {
        val previous = history.removeLastOrNull() ?: return false
        pieces = previous.pieces.toMutableList()
        moves = previous.moves
        return true
    }

    fun reset() {
        pieces = startPieces.toMutableList()
        moves = 0
        history.clear()
    }

    fun addLevelScore(levelScore: Int) {
        totalScore += levelScore
    }

    fun levelScore(): Int = (900 - moves * 8).coerceAtLeast(100)

    fun snapshot(): KlotskiSnapshot = KlotskiSnapshot(
        levelIndex = levelIndex,
        pieces = pieces.map { KlotskiPieceState(it.id, it.row, it.col) },
        moves = moves,
        totalScore = totalScore,
    )

    private fun occupiedCells(excluding: String? = null): Set<Pair<Int, Int>> = buildSet {
        for (piece in pieces) {
            if (piece.id == excluding) continue
            addAll(piece.cells)
        }
    }

    companion object {
        const val KLOTSKI_WIDTH = 4
        const val KLOTSKI_HEIGHT = 5
        const val KLOTSKI_LEVEL_COUNT = 4
        const val CAO_ID = "cao"

        private val seedByLevel = intArrayOf(17, 43, 71, 101)
        private val stepsByLevel = intArrayOf(9, 14, 20, 26)

        private fun goalPieces(): List<KlotskiPiece> = listOf(
            KlotskiPiece("v0", "张飞", 1, 2, 0, 0),
            KlotskiPiece("v1", "赵云", 1, 2, 0, 3),
            KlotskiPiece("v2", "马超", 1, 2, 2, 0),
            KlotskiPiece("v3", "黄忠", 1, 2, 2, 3),
            KlotskiPiece("h0", "关羽", 2, 1, 0, 1),
            KlotskiPiece("h1", "军师", 2, 1, 1, 1),
            KlotskiPiece("s0", "兵", 1, 1, 4, 0),
            KlotskiPiece("s1", "兵", 1, 1, 4, 3),
            KlotskiPiece(CAO_ID, "曹操", 2, 2, 3, 1),
        )

        private fun generateStart(levelIndex: Int): List<KlotskiPiece> {
            val safeIndex = levelIndex.coerceIn(0, KLOTSKI_LEVEL_COUNT - 1)
            var result: List<KlotskiPiece>? = null
            for (attempt in 0..30) {
                val random = Random(seedByLevel[safeIndex] + attempt * 113)
                var current = goalPieces()
                var lastMoved = ""
                repeat(stepsByLevel[safeIndex]) {
                    val candidates = current.flatMap { piece ->
                        KlotskiDirection.entries.mapNotNull { direction ->
                            if (canMoveOn(current, piece.id, direction) && piece.id != lastMoved) {
                                piece.id to direction
                            } else {
                                null
                            }
                        }
                    }
                    val chosen = candidates.randomOrNull(random) ?: return@repeat
                    current = moveOn(current, chosen.first, chosen.second)
                    lastMoved = chosen.first
                }
                if (isGoal(current)) continue
                if (current.none { piece -> KlotskiDirection.entries.any { canMoveOn(current, piece.id, it) } }) continue
                result = current
                break
            }
            return result ?: goalPieces()
        }

        private fun isGoal(pieces: List<KlotskiPiece>): Boolean {
            val cao = pieces.firstOrNull { it.id == CAO_ID } ?: return false
            return cao.row == 3 && cao.col == 1
        }

        private fun canMoveOn(pieces: List<KlotskiPiece>, id: String, direction: KlotskiDirection): Boolean {
            val piece = pieces.firstOrNull { it.id == id } ?: return false
            val nextRow = piece.row + direction.dRow
            val nextCol = piece.col + direction.dCol
            if (nextRow < 0 || nextCol < 0 || nextRow + piece.height > KLOTSKI_HEIGHT || nextCol + piece.width > KLOTSKI_WIDTH) return false
            val occupied = pieces.filter { it.id != id }.flatMap { it.cells }.toSet()
            for (row in nextRow until nextRow + piece.height) {
                for (col in nextCol until nextCol + piece.width) {
                    if (row to col in occupied) return false
                }
            }
            return true
        }

        private fun moveOn(
            pieces: List<KlotskiPiece>,
            id: String,
            direction: KlotskiDirection,
        ): List<KlotskiPiece> = pieces.map {
            if (it.id == id) it.copy(row = it.row + direction.dRow, col = it.col + direction.dCol) else it
        }

        fun restore(snapshot: KlotskiSnapshot): KlotskiEngine? {
            if (snapshot.levelIndex !in 0 until KLOTSKI_LEVEL_COUNT) return null
            val known = goalPieces().associateBy { it.id }
            if (snapshot.pieces.size != known.size) return null
            val occupied = mutableSetOf<Pair<Int, Int>>()
            val restored = snapshot.pieces.map { state ->
                val base = known[state.id] ?: return null
                if (state.row < 0 || state.col < 0) return null
                if (state.row + base.height > KLOTSKI_HEIGHT || state.col + base.width > KLOTSKI_WIDTH) return null
                val piece = base.copy(row = state.row, col = state.col)
                for (cell in piece.cells) if (!occupied.add(cell)) return null
                piece
            }
            return KlotskiEngine(
                levelIndex = snapshot.levelIndex,
                initialPieces = restored,
                resetPieces = generateStart(snapshot.levelIndex),
                initialMoves = snapshot.moves,
                initialTotalScore = snapshot.totalScore,
            )
        }
    }
}

private data class KlotskiHistory(
    val pieces: List<KlotskiPiece>,
    val moves: Int,
)
