package com.playbox.app.games.hanoi

import androidx.compose.runtime.Immutable

enum class HanoiTapResult {
    SELECTED,
    DESELECTED,
    MOVED,
    SOLVED,
    INVALID,
}

@Immutable
data class HanoiSnapshot(
    val diskCount: Int,
    val pegs: List<List<Int>>,
    val moves: Int,
)

/**
 * 汉诺塔纯逻辑：pegs 中的数字从底到顶排列，数字越大圆盘越大。
 * 每次只能移动柱子顶部圆盘，且大盘不能放在小盘上。
 */
class HanoiEngine(val diskCount: Int = 3) {
    init {
        require(diskCount in MIN_DISKS..MAX_DISKS) { "Unsupported disk count: $diskCount" }
    }

    private val pegState = MutableList(3) { mutableListOf<Int>() }
    private val history = ArrayDeque<HanoiSnapshot>()

    var moves: Int = 0
        private set

    var selectedPeg: Int? = null
        private set

    val minimumMoves: Int
        get() = (1 shl diskCount) - 1

    val pegs: List<List<Int>>
        get() = pegState.map { it.toList() }

    init {
        reset()
    }

    fun reset() {
        pegState.forEach { it.clear() }
        pegState[0].addAll(diskCount downTo 1)
        history.clear()
        moves = 0
        selectedPeg = null
    }

    fun tapPeg(peg: Int): HanoiTapResult {
        if (peg !in 0..2 || isSolved()) return HanoiTapResult.INVALID
        val current = selectedPeg
        if (current == null) {
            if (pegState[peg].isEmpty()) return HanoiTapResult.INVALID
            selectedPeg = peg
            return HanoiTapResult.SELECTED
        }
        if (current == peg) {
            selectedPeg = null
            return HanoiTapResult.DESELECTED
        }
        if (!canMove(current, peg)) {
            selectedPeg = null
            return HanoiTapResult.INVALID
        }
        move(current, peg)
        selectedPeg = null
        return if (isSolved()) HanoiTapResult.SOLVED else HanoiTapResult.MOVED
    }

    fun canMove(from: Int, to: Int): Boolean {
        if (from !in 0..2 || to !in 0..2 || from == to) return false
        val source = pegState[from]
        if (source.isEmpty()) return false
        val target = pegState[to]
        return target.isEmpty() || source.last() < target.last()
    }

    fun move(from: Int, to: Int): Boolean {
        if (!canMove(from, to)) return false
        history.addLast(snapshot())
        val disk = pegState[from].removeAt(pegState[from].lastIndex)
        pegState[to].add(disk)
        moves += 1
        return true
    }

    fun undo(): Boolean {
        val previous = history.removeLastOrNull() ?: return false
        applySnapshot(previous)
        selectedPeg = null
        return true
    }

    fun isSolved(): Boolean = pegState[2].size == diskCount

    fun score(): Int {
        val extraMoves = (moves - minimumMoves).coerceAtLeast(0)
        return (1000 - extraMoves * 8).coerceAtLeast(100)
    }

    fun snapshot(): HanoiSnapshot = HanoiSnapshot(
        diskCount = diskCount,
        pegs = pegs,
        moves = moves,
    )

    fun restore(snapshot: HanoiSnapshot) {
        applySnapshot(snapshot)
        history.clear()
    }

    private fun applySnapshot(snapshot: HanoiSnapshot) {
        require(snapshot.diskCount == diskCount) { "Snapshot disk count mismatch" }
        pegState.forEach { it.clear() }
        snapshot.pegs.forEachIndexed { index, disks ->
            if (index in 0..2) pegState[index].addAll(disks)
        }
        moves = snapshot.moves
        selectedPeg = null
    }

    companion object {
        const val MIN_DISKS = 3
        const val MAX_DISKS = 7
        val SUPPORTED_DISKS = MIN_DISKS..MAX_DISKS
    }
}
