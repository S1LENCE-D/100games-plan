package com.playbox.app.games.down100

import androidx.compose.runtime.Immutable

/** 是男人就下100层界面状态：只暴露渲染所需数据。 */
@Immutable
data class Down100UiState(
    val hasStarted: Boolean = false,
    val isPaused: Boolean = false,
    val isGameOver: Boolean = false,
    val isWin: Boolean = false,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
    val floors: Int = 0,
    val playerX: Float = Down100Engine.WORLD_WIDTH * 0.5f,
    val playerY: Float = Down100Engine.START_PLATFORM_Y,
    val isGrounded: Boolean = true,
    val platforms: List<Down100Platform> = emptyList(),
    val deathReason: Down100DeathReason = Down100DeathReason.NONE,
) {
    val canPlay: Boolean get() = hasStarted && !isGameOver && !showResult
}
