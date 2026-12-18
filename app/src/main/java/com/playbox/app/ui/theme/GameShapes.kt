package com.playbox.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * 游戏与联机棋盘域的形状令牌。
 *
 * 游戏内容需要比页面更紧凑、可辨识的圆角：卡牌、面板、棋盘与点击垫按语义复用，
 * 不再在各个 Screen 里散落 `RoundedCornerShape(14.dp)` 之类的魔法数字。
 * 随格子尺寸变化的动态圆角（拼图块、图标）仍由绘制代码按尺寸计算。
 */
internal object GameShapes {
    val CardTiny = RoundedCornerShape(6.dp)
    val Card = RoundedCornerShape(10.dp)
    val CardLarge = RoundedCornerShape(12.dp)
    val PanelSmall = RoundedCornerShape(14.dp)
    val Panel = RoundedCornerShape(16.dp)
    val PanelLarge = RoundedCornerShape(18.dp)
    val Board = RoundedCornerShape(20.dp)
    val BoardLarge = RoundedCornerShape(22.dp)
    val Control = RoundedCornerShape(24.dp)
    val Pad = RoundedCornerShape(28.dp)
}
