package com.playbox.app.games.match3

import androidx.compose.runtime.Immutable

/**
 * 三消页面的不可变 UI 状态。
 *
 * 棋盘在 [Match3Engine] 结算完成后整体给出（已包含消除、下落、补充、连锁与必要重排）；
 * [lastSwap] / [lastCleared] / [animationId] 仅用于界面播放交换与消除的反馈动画，
 * 不参与任何规则判断。
 */
@Immutable
data class Match3UiState(
    val hasStarted: Boolean = false,
    val rows: Int = Match3Engine.DEFAULT_ROWS,
    val cols: Int = Match3Engine.DEFAULT_COLS,

    /** 当前棋盘，row-major，值域 1..颜色数。 */
    val grid: List<Int> = emptyList(),

    /** 当前选中的格子（用于高亮）。 */
    val selected: Match3Cell? = null,

    val movesLeft: Int = Match3Engine.DEFAULT_MOVES,
    val movesLimit: Int = Match3Engine.DEFAULT_MOVES,
    val score: Int = 0,
    val targetScore: Int = Match3Engine.DEFAULT_TARGET_SCORE,

    /** 本局最高连击段数。 */
    val bestCombo: Int = 0,

    /** 最近一次成功交换的连击段数 / 得分，用于提示与动画。 */
    val lastCombo: Int = 0,
    val lastGain: Int = 0,

    /** 最近一次成功交换的两个格子；无交换时为空。 */
    val lastSwap: List<Match3Cell> = emptyList(),

    /** 最近一次成功交换中第一段连击被消除的格子；无消除时为空。 */
    val lastCleared: List<Match3Cell> = emptyList(),

    /** 每次成功交换自增，驱动消除反馈动画重新播放。 */
    val animationId: Long = 0L,

    /** 最近一次结算是否触发了自动重排。 */
    val reshuffled: Boolean = false,

    val isGameOver: Boolean = false,

    /** 步数耗尽时是否已达到目标分。 */
    val isWon: Boolean = false,

    /** 结算完成（成绩已写入）后展示结果弹窗。 */
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,

    /** 短暂提示文案（无效交换、连击、重排等）。 */
    val message: String? = null,
) {
    val canPlay: Boolean
        get() = hasStarted && !isGameOver && !showResult
}
