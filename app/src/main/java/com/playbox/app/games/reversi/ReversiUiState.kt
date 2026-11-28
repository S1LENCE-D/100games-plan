package com.playbox.app.games.reversi

import androidx.compose.runtime.Immutable

@Immutable
data class ReversiUiState(
    val board: List<Int> = List(REVERSI_SIZE * REVERSI_SIZE) { 0 },
    val mode: ReversiMode = ReversiMode.AI,
    val humanColor: Int = REVERSI_BLACK,
    val currentPlayer: Int = REVERSI_BLACK,
    val legalMoves: List<Int> = emptyList(),
    val blackCount: Int = 2,
    val whiteCount: Int = 2,
    val lastMove: Int? = null,
    val lastFlipped: List<Int> = emptyList(),
    val passedPlayer: Int = 0,
    val gameOver: Boolean = false,
    val isDraw: Boolean = false,
    val winner: Int = 0,
    val isAiThinking: Boolean = false,
    val hasStarted: Boolean = false,
    val showSaveChoice: Boolean = false,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
    val score: Int = 0,
) {
    val humanTurn: Boolean
        get() = mode == ReversiMode.LOCAL || currentPlayer == humanColor
    val currentColorLabel: String get() = if (currentPlayer == REVERSI_BLACK) "黑方" else "白方"
    val humanColorLabel: String get() = if (humanColor == REVERSI_BLACK) "黑" else "白"
}
