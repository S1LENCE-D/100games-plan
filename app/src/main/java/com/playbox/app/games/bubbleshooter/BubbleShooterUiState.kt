package com.playbox.app.games.bubbleshooter

/**
 * 泡泡龙界面状态。
 *
 * [rows] 与引擎网格同构（下标即行、列，null 表示空格），Canvas 可直接遍历绘制；
 * [aimPreview] 仅在泡泡可发射时存在，是包含起点与预计落点格心的世界坐标折线。
 */
data class BubbleShooterUiState(
    val rows: List<List<Int?>> = emptyList(),
    val currentColor: Int = 0,
    val nextColor: Int = 1,
    val aimAngle: Float = 0f,
    val projectile: Projectile? = null,
    val aimPreview: List<AimPoint> = emptyList(),
    val score: Int = 0,
    val shotsFired: Int = 0,
    val poppedCount: Int = 0,
    val fallenCount: Int = 0,
    val isGameOver: Boolean = false,
    val isCleared: Boolean = false,
    val isPaused: Boolean = false,
    val hasStarted: Boolean = false,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
)
