package com.playbox.app.games.simon

import androidx.compose.runtime.Immutable

enum class SimonPhase {
    READY,
    PLAYBACK,
    INPUT,
    GAME_OVER,
}

@Immutable
data class SimonUiState(
    val sequence: List<SimonColor> = emptyList(),
    val phase: SimonPhase = SimonPhase.READY,
    val activePad: SimonColor? = null,
    val wrongPad: SimonColor? = null,
    val round: Int = 0,
    val score: Int = 0,
    val lastRoundScore: Int = 0,
    val hasStarted: Boolean = false,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
)
