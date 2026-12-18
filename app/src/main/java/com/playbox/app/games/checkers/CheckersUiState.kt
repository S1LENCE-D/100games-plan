package com.playbox.app.games.checkers

import androidx.compose.runtime.Immutable

/** 西洋跳棋的对局模式：人机对战（玩家执白先行）或本地双人。 */
enum class CheckersMode {
    AI,
    LOCAL,
}

@Immutable
data class CheckersUiState(
    val board: List<CheckersPiece?> = emptyList(),
    val mode: CheckersMode = CheckersMode.AI,
    val sideToMove: CheckersColor = CheckersColor.WHITE,
    val selected: CheckersPoint? = null,
    val legalTargets: List<CheckersPoint> = emptyList(),
    val captureHints: List<CheckersPoint> = emptyList(),
    val lastMove: CheckersMove? = null,
    val outcome: CheckersOutcome = CheckersOutcome.ONGOING,
    val winner: CheckersColor? = null,
    val isAiThinking: Boolean = false,
    val moveCount: Int = 0,
    val mustCapture: Boolean = false,
    val mustContinue: Boolean = false,
    val hasStarted: Boolean = false,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
    val score: Int = 0,
) {
    val isGameOver: Boolean get() = outcome != CheckersOutcome.ONGOING

    /** 当前是否由人类操作（本地双人始终可以操作；人机模式仅白方）。 */
    val humanTurn: Boolean
        get() = !isGameOver && !isAiThinking && (mode == CheckersMode.LOCAL || sideToMove == CheckersColor.WHITE)

    /** 是否轮到真人玩家落子。 */
    val isHumanVsAi: Boolean get() = mode == CheckersMode.AI
}
