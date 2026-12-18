package com.playbox.app.games.nonogram

import androidx.compose.runtime.Immutable

@Immutable
data class NonogramUiState(
    val hasStarted: Boolean = false,
    val difficulty: NonogramDifficulty = NonogramDifficulty.NORMAL,
    val size: Int = NonogramDifficulty.NORMAL.size,
    val cells: List<NonogramCell> = List(size * size) { NonogramCell.UNKNOWN },
    val rowClues: List<List<Int>> = emptyList(),
    val colClues: List<List<Int>> = emptyList(),
    val moves: Int = 0,
    val hintsRemaining: Int = MAX_HINTS,
    val solved: Boolean = false,
    val score: Int = 0,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
) {
    val filledCount: Int get() = cells.count { it == NonogramCell.FILLED }
    val markedCount: Int get() = cells.count { it == NonogramCell.MARKED }
    val canPlay: Boolean get() = hasStarted && !solved && !showResult

    companion object {
        const val MAX_HINTS: Int = 3
    }
}
