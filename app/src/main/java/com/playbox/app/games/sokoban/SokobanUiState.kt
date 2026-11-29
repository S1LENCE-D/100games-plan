package com.playbox.app.games.sokoban

/**
 * 推箱子的界面状态。棋盘尺寸和目标/墙体来自当前关卡，箱子和玩家来自引擎。
 */
data class SokobanUiState(
    val levelIndex: Int = 0,
    val levelName: String = SOKOBAN_LEVELS[0].name,
    val width: Int = SOKOBAN_LEVELS[0].width,
    val height: Int = SOKOBAN_LEVELS[0].height,
    val walls: Set<Int> = SOKOBAN_LEVELS[0].walls,
    val targets: Set<Int> = SOKOBAN_LEVELS[0].targets,
    val startPlayer: Int = SOKOBAN_LEVELS[0].startPlayer,
    val startBoxes: Set<Int> = SOKOBAN_LEVELS[0].startBoxes,
    val player: Int = SOKOBAN_LEVELS[0].startPlayer,
    val boxes: Set<Int> = SOKOBAN_LEVELS[0].startBoxes,
    val moves: Int = 0,
    val pushes: Int = 0,
    val totalScore: Int = 0,
    val lastLevelScore: Int = 0,
    val boxesOnTargets: Int = 0,
    val isSolved: Boolean = false,
    val isLastLevel: Boolean = false,
    val hasStarted: Boolean = false,
    val showResult: Boolean = false,
    val showSaveChoice: Boolean = false,
    val isNewRecord: Boolean = false,
) {
    val levelLabel: String get() = "第 ${levelIndex + 1} / ${SokobanGenerator.LEVEL_COUNT} 关"
    val progressLabel: String get() = "$boxesOnTargets / ${targets.size} 箱"
}
