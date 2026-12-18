package com.playbox.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic status colors that are not part of the Material 3 scheme.
 * Each container/content pair keeps text contrast above WCAG AA (4.5:1).
 */
@Immutable
data class AppStatusColors(
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
)

val LightAppStatusColors = AppStatusColors(
    successContainer = Color(0xFFDDF4DF),
    onSuccessContainer = Color(0xFF0B3D16),
    warningContainer = Color(0xFFFFF0C2),
    onWarningContainer = Color(0xFF4A3400),
    dangerContainer = Color(0xFFFFE0DE),
    onDangerContainer = Color(0xFF5F1414),
)

val DarkAppStatusColors = AppStatusColors(
    successContainer = Color(0xFF173B20),
    onSuccessContainer = Color(0xFFA8E6B3),
    warningContainer = Color(0xFF3E3000),
    onWarningContainer = Color(0xFFFFD97A),
    dangerContainer = Color(0xFF4A1414),
    onDangerContainer = Color(0xFFFFB4AB),
)

val LocalAppStatusColors = staticCompositionLocalOf { LightAppStatusColors }
