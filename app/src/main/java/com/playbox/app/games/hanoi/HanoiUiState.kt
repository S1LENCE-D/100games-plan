package com.playbox.app.games.hanoi

import androidx.compose.runtime.Immutable

@Immutable
data class HanoiUiState(
    val hasStarted: Boolean = false,
    val diskCount: Int = 3,
    val pegs: List<List<Int>> = listOf(emptyList(), emptyList(), emptyList()),
    val selectedPeg: Int? = null,
    val moves: Int = 0,
    val minMoves: Int = 7,
    val score: Int = 0,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
) {
    val canUndo: Boolean get() = moves > 0 && !showResult
}
