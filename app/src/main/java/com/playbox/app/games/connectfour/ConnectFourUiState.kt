package com.playbox.app.games.connectfour

import androidx.compose.runtime.Immutable

@Immutable
data class ConnectFourUiState(
    val board: List<Int> = List(CONNECT_FOUR_COLUMNS * CONNECT_FOUR_ROWS) { 0 },
    val mode: ConnectFourMode = ConnectFourMode.AI,
    val humanPlayer: Int = CONNECT_FOUR_RED,
    val currentPlayer: Int = CONNECT_FOUR_RED,
    val winner: Int = 0,
    val winningCells: List<Int> = emptyList(),
    val lastMove: ConnectFourMove? = null,
    val moveCount: Int = 0,
    val isAiThinking: Boolean = false,
    val isDraw: Boolean = false,
    val hasStarted: Boolean = false,
    val showSaveChoice: Boolean = false,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
    val score: Int = 0,
) {
    val isGameOver: Boolean get() = winner != 0 || isDraw
    val humanTurn: Boolean
        get() = mode == ConnectFourMode.LOCAL || currentPlayer == humanPlayer
    val currentPlayerLabel: String
        get() = if (currentPlayer == CONNECT_FOUR_RED) "红方" else "黄方"
    val winnerLabel: String
        get() = when {
            isDraw -> "平局"
            winner == CONNECT_FOUR_RED -> "红方获胜"
            winner == CONNECT_FOUR_YELLOW -> "黄方获胜"
            else -> "对局结束"
        }
}
