package com.playbox.app.games.lianliankan

import androidx.compose.runtime.Immutable

/**
 * 连连看界面状态。棋盘用一维 [tiles] 表示，索引为 row * cols + column，
 * 值为 0 表示空格，1..8 表示图案 id。
 */
@Immutable
data class LianliankanUiState(
    val hasStarted: Boolean = false,
    val tiles: List<Int> = emptyList(),
    val rows: Int = LianliankanEngine.DEFAULT_ROWS,
    val cols: Int = LianliankanEngine.DEFAULT_COLS,
    /** 当前选中的第一张方块。 */
    val selected: LianliankanCell? = null,
    /** 当前提示展示的一对可消方块；点击下一步后清除。 */
    val hint: LianliankanHint? = null,
    /** 刚消除的一对之间的连线，短暂展示后清除。 */
    val path: LianliankanPath? = null,
    /** 已成功消除的对数。 */
    val moves: Int = 0,
    val remainingPairs: Int = 0,
    val totalPairs: Int = LianliankanEngine.DEFAULT_ROWS * LianliankanEngine.DEFAULT_COLS / 2,
    val hintsUsed: Int = 0,
    val manualShuffles: Int = 0,
    val autoShuffles: Int = 0,
    /** 进行中的估算分数（胜利时再加上通关奖励）。 */
    val score: Int = LianliankanScoring.BASE_SCORE,
    /** 短暂展示的反馈文案，例如不匹配、自动洗牌、提示扣分。 */
    val message: String? = null,
    val isGameOver: Boolean = false,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
) {
    val canPlay: Boolean
        get() = hasStarted && !isGameOver && !showResult
}
