package com.playbox.app.games.klotski

data class KlotskiUiState(
    val levelIndex: Int = 0,
    val pieces: List<KlotskiPiece> = emptyList(),
    val selectedId: String? = null,
    val legalDirections: Set<KlotskiDirection> = emptySet(),
    val moves: Int = 0,
    val score: Int = 0,
    val lastLevelScore: Int = 0,
    val hasStarted: Boolean = false,
    val isSolved: Boolean = false,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
    val showSaveChoice: Boolean = false,
    val canUndo: Boolean = false,
) {
    val levelCount: Int get() = KlotskiEngine.KLOTSKI_LEVEL_COUNT
    val levelNumber: Int get() = levelIndex + 1
    val isLastLevel: Boolean get() = levelIndex >= levelCount - 1
    val selectedPiece: KlotskiPiece? get() = pieces.firstOrNull { it.id == selectedId }
    val selectedName: String get() = selectedPiece?.name ?: "未选择方块"
}
