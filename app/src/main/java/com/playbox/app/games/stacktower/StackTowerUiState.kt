package com.playbox.app.games.stacktower

import androidx.compose.runtime.Immutable

/**
 * 叠叠塔界面状态。塔身与移动方块的横向坐标均以游戏区宽度归一化到 0..1。
 */
@Immutable
data class StackTowerUiState(
    val hasStarted: Boolean = false,
    val tower: List<StackBlock> = emptyList(),
    val movingCenter: Float = StackTowerEngine.BASE_CENTER,
    val movingWidth: Float = StackTowerEngine.BASE_WIDTH,
    val score: Int = 0,
    val speed: Float = StackTowerEngine.BASE_SPEED,
    val isGameOver: Boolean = false,
    val missedBlock: StackBlock? = null,
    val lastDrop: StackDropInfo? = null,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
) {
    /** 塔身方块数（含底座）。 */
    val towerHeight: Int get() = tower.size

    /** 当前是否可以点击落块。 */
    val canPlay: Boolean get() = hasStarted && !isGameOver && !showResult
}
