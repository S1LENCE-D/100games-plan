package com.playbox.app.games.spider

import androidx.compose.runtime.Immutable

/** 蜘蛛纸牌界面状态。 */
@Immutable
data class SpiderUiState(
    val hasStarted: Boolean = false,
    val tableau: List<List<SpiderCard>> = List(SpiderEngine.COLUMN_COUNT) { emptyList() },
    val stockCount: Int = 0,
    val completedSets: Int = 0,
    val selected: SpiderSelection? = null,
    val moves: Int = 0,
    val won: Boolean = false,
    val score: Int = 0,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
    val canUndo: Boolean = false,
    val canDeal: Boolean = false,
) {
    /** 当前是否可以操作牌面：已开局、未获胜且结算弹窗尚未出现。 */
    val canPlay: Boolean
        get() = hasStarted && !won && !showResult

    /** 是否有空列（有空列时不能发牌）。 */
    val hasEmptyColumn: Boolean
        get() = tableau.any { it.isEmpty() }

    /** 当前选中牌组的首张牌。 */
    val selectedCard: SpiderCard?
        get() {
            val current = selected ?: return null
            return tableau.getOrNull(current.column)?.getOrNull(current.cardIndex)
        }

    /** 当前选中牌组包含的张数。 */
    val selectedRunSize: Int
        get() {
            val current = selected ?: return 0
            val pile = tableau.getOrNull(current.column) ?: return 0
            return (pile.size - current.cardIndex).coerceAtLeast(0)
        }
}
