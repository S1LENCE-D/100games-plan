package com.playbox.app.games.mastermind

import androidx.compose.runtime.Immutable

@Immutable
data class MastermindUiState(
    val hasStarted: Boolean = false,
    val difficulty: MastermindDifficulty = MastermindDifficulty.NORMAL,
    val current: List<MastermindColor> = emptyList(),
    val guesses: List<MastermindGuess> = emptyList(),
    val maxAttempts: Int = MastermindDifficulty.NORMAL.maxAttempts,
    val won: Boolean = false,
    val lost: Boolean = false,
    val score: Int = 0,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
) {
    val remainingAttempts: Int get() = (maxAttempts - guesses.size).coerceAtLeast(0)
    val canPlay: Boolean get() = hasStarted && !won && !lost && !showResult
    val canSubmit: Boolean get() = canPlay && current.size == MastermindEngine.PEG_COUNT
    val canPickColor: Boolean get() = canPlay && current.size < MastermindEngine.PEG_COUNT
}
