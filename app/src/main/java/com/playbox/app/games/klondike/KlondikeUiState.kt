package com.playbox.app.games.klondike

import androidx.compose.runtime.Immutable

@Immutable
data class KlondikeUiState(
    val hasStarted: Boolean = false,
    val stockCount: Int = 0,
    val waste: List<KlondikeCard> = emptyList(),
    val foundations: List<List<KlondikeCard>> = List(4) { emptyList() },
    val tableau: List<List<KlondikeCard>> = List(7) { emptyList() },
    val selected: KlondikeSelection? = null,
    val moves: Int = 0,
    val foundationCount: Int = 0,
    val won: Boolean = false,
    val score: Int = 0,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
    val canUndo: Boolean = false,
    val canDraw: Boolean = false,
    val canAutoFoundation: Boolean = false,
) {
    val canPlay: Boolean get() = hasStarted && !won && !showResult
    val wasteTop: KlondikeCard? get() = waste.lastOrNull()
}
