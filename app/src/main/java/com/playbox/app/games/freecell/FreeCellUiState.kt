package com.playbox.app.games.freecell

import androidx.compose.runtime.Immutable

/** 空当接龙界面状态：所有牌面均已明牌，不需要翻牌或牌堆。 */
@Immutable
data class FreeCellUiState(
    val hasStarted: Boolean = false,
    val freeCells: List<FreeCellCard?> = List(FREE_CELL_COUNT) { null },
    val foundations: List<List<FreeCellCard>> = List(FOUNDATION_COUNT) { emptyList() },
    val tableau: List<List<FreeCellCard>> = List(TABLEAU_COUNT) { emptyList() },
    val selected: FreeCellSelection? = null,
    val moves: Int = 0,
    val score: Int = 0,
    val won: Boolean = false,
    val canUndo: Boolean = false,
    val bestScore: Int = 0,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
) {
    /** 是否可以操作牌局（已开始且尚未结算）。 */
    val canPlay: Boolean
        get() = hasStarted && !won && !showResult

    /** 已收进收牌区的牌数（0..52）。 */
    val foundationCount: Int
        get() = foundations.sumOf { it.size }

    /** 当前选中的牌；未选中时为 null。 */
    val selectedCard: FreeCellCard?
        get() = when (val current = selected) {
            is FreeCellSelection.Tableau -> tableau.getOrNull(current.column)?.lastOrNull()
            is FreeCellSelection.FreeCellSlot -> freeCells.getOrNull(current.index)
            is FreeCellSelection.Foundation -> foundations.getOrNull(current.index)?.lastOrNull()
            null -> null
        }
}
