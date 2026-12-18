package com.playbox.app.ui.theme

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration

/**
 * 由 Activity 提供的 Material 3 窗口尺寸分类。
 * Preview / 非 Activity 场景没有该值，此时回退到 [LocalConfiguration]。
 */
val LocalAppWindowSize = staticCompositionLocalOf<WindowSizeClass?> { null }

/**
 * 当前窗口是否属于 Material 3 的 compact 宽度（手机竖屏）。
 * 页面优先读取 WindowSizeClass，保证与系统窗口分类一致；Preview 才回退到配置宽度。
 */
@Composable
fun isCompactAppWidth(): Boolean {
    val windowSizeClass = LocalAppWindowSize.current
    return if (windowSizeClass != null) {
        windowSizeClass.widthSizeClass == WindowWidthSizeClass.Compact
    } else {
        LocalConfiguration.current.screenWidthDp < AppBreakpoints.Compact
    }
}
