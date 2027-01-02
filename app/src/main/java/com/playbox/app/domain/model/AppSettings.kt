package com.playbox.app.domain.model

import androidx.compose.runtime.Immutable

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class SnakeControlMode {
    BOTH,
    SWIPE,
    BUTTONS,
}

enum class SnakeControlSide {
    LEFT,
    RIGHT,
}

enum class SnakeButtonSize {
    SMALL,
    MEDIUM,
    LARGE,
}

enum class AppColorPalette {
    BRAND,
    OCEAN,
    FOREST,
    SUNSET,
    BERRY,
    IMAGE,
}

@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = true,
    val colorPalette: AppColorPalette = AppColorPalette.BRAND,
    /** 用户是否手动选过调色板；否则有自定义背景时默认按图片取色。 */
    val paletteUserSelected: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val predictiveBackEnabled: Boolean = true,
    val snakeControlMode: SnakeControlMode = SnakeControlMode.BOTH,
    val snakeControlSide: SnakeControlSide = SnakeControlSide.RIGHT,
    val snakeButtonSize: SnakeButtonSize = SnakeButtonSize.MEDIUM,
    val reactionLatencyOffsetMs: Int = 0,
    val reactionCalibrationSaved: Boolean = false,
    val nearbyRoomName: String = "我的房间",
    val supportPromptLastShownAt: Long = 0L,
    val supportPromptDisabled: Boolean = false,
    val customBackgroundPath: String = "",
)
