package com.playbox.app.games.pinball

/** 弹球界面状态：只暴露渲染所需的只读快照。 */
data class PinballUiState(
    val hasStarted: Boolean = false,
    val isPaused: Boolean = false,
    val isGameOver: Boolean = false,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
    val score: Int = 0,
    val ballsLeft: Int = PinballEngine.START_BALLS,
    val ball: PinballBall = PinballBall(50f, 132f, 0f, 0f),
    val bumpers: List<PinballBumper> = PinballEngine.BUMPERS,
    val targets: List<PinballTarget> = PinballEngine.TARGETS,
    val multiplier: Int = 1,
    val leftFlipper: PinballSegment = PinballSegment(22f, 146f, 40.5f, 153.4f),
    val rightFlipper: PinballSegment = PinballSegment(78f, 146f, 59.5f, 153.4f),
    val leftFlipperActive: Boolean = false,
    val rightFlipperActive: Boolean = false,
)
