package com.playbox.app.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val TABULAR_NUMBERS = "tnum"

/** 分数、时间、步数等动态数字使用等宽数字，避免刷新时宽度跳动。 */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = TABULAR_NUMBERS)

/**
 * 游戏内固定文本样式：卡牌点数/花色、牌背、华容道棋子。
 * 棋盘比例字号仍由画布尺寸计算，不在这里硬编码。
 */
object GameTextStyles {
    val cardRankSmall = TextStyle(fontFamily = AppFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val cardRank = TextStyle(fontFamily = AppFontFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val cardSuitSmall = TextStyle(fontFamily = AppFontFamily,
        fontSize = 11.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val cardSuit = TextStyle(fontFamily = AppFontFamily,
        fontSize = 14.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val jokerSmall = TextStyle(fontFamily = AppFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    val joker = TextStyle(fontFamily = AppFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    val cardBackSmall = TextStyle(fontFamily = AppFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    val cardBack = TextStyle(fontFamily = AppFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    val unoBackLabel = TextStyle(fontFamily = AppFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Black)
    val unoNumber = TextStyle(fontFamily = AppFontFamily, fontSize = 26.sp, fontWeight = FontWeight.Black)
    val unoAction = TextStyle(fontFamily = AppFontFamily, fontSize = 21.sp, fontWeight = FontWeight.Black)
    val eventSmall = TextStyle(fontFamily = AppFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    val eventLarge = TextStyle(fontFamily = AppFontFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    val battleEventSmall = TextStyle(fontFamily = AppFontFamily, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    val battleEventLarge = TextStyle(fontFamily = AppFontFamily, fontSize = 23.sp, fontWeight = FontWeight.Bold)
    val klotskiPiece = TextStyle(fontFamily = AppFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    val klotskiCao = TextStyle(fontFamily = AppFontFamily, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    val clue = TextStyle(
        fontFamily = AppFontFamily,
        fontSize = 10.sp,
        lineHeight = 11.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
}
