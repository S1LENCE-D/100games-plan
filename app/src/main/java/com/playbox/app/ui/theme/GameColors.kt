package com.playbox.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 棋牌与玩法内的固定识别色。
 *
 * 这些颜色用于传达棋盘、棋子、卡牌和游戏状态，不随主题或动态取色变化。
 * 本地与附近联机共用同一组数值，避免同一玩法出现两套配色。
 */
object GameColors {
    // 通用棋子与状态
    val StoneBlack = Color(0xFF0A0D12)
    val StoneWhite = Color(0xFFF2EEE4)
    val CriticalGold = Color(0xFFFFC857)

    // 四子棋
    val ConnectFourFrame = Color(0xFF1F4E79)
    val ConnectFourRed = Color(0xFFE05A62)
    val ConnectFourYellow = Color(0xFFF0C64F)

    // 黑白棋
    val ReversiFelt = Color(0xFF2E6B50)
    val ReversiGrid = Color(0xFF173D2D)
    val ReversiBlack = Color(0xFF0B0E12)
    val ReversiWhite = Color(0xFFF4EFE4)

    // 国际象棋
    val ChessLight = Color(0xFFC7B18C)
    val ChessDark = Color(0xFF67503D)
    val ChessWhite = Color(0xFFF7F0E2)
    val ChessBlack = Color(0xFF0C0E12)

    // 中国象棋
    val XiangqiBoard = Color(0xFF2B211A)
    val XiangqiLine = Color(0xFFC8A96E)
    val XiangqiRed = Color(0xFFB73731)
    val XiangqiBlack = Color(0xFF17191E)
    val XiangqiToken = Color(0xFFE8DCC4)

    // 斗地主
    val DdzCardFace = Color(0xFFF6F0E5)
    val DdzCardInk = Color(0xFF17191E)
    val DdzCardRed = Color(0xFFC62828)
    val DdzCardEdge = Color(0xFF6D6254)
    val DdzCardBack = Color(0xFF252833)
    val DdzCardBackGold = Color(0xFFE1B96A)

    // UNO
    val UnoCardFace = Color(0xFFF6EEE2)
    val UnoCardInk = Color(0xFF17191E)
    val UnoCardBack = Color(0xFF17191F)
    val UnoCardBackGold = Color(0xFFF2C14E)
    val UnoWild = Color(0xFF202126)
    val UnoRed = Color(0xFFD7263D)
    val UnoYellow = Color(0xFFF2C14E)
    val UnoGreen = Color(0xFF2A9D5C)
    val UnoBlue = Color(0xFF246EB9)

    // 彩液分瓶
    val LiquidPalette = listOf(
        Color(0xFFE45B78),
        Color(0xFFF2C14E),
        Color(0xFF43B581),
        Color(0xFF4B8BE5),
        Color(0xFFB26AD4),
        Color(0xFFE8834A),
        Color(0xFF49B6C9),
        Color(0xFFD56A9A),
        Color(0xFF8A9A5B),
        Color(0xFF7A78D6),
    )

    // 西蒙说
    val SimonGreen = Color(0xFF2E9A68)
    val SimonRed = Color(0xFFD5545D)
    val SimonYellow = Color(0xFFE3B94C)
    val SimonBlue = Color(0xFF4E88C7)
    val SimonGreenBright = Color(0xFF58D69A)
    val SimonRedBright = Color(0xFFF17780)
    val SimonYellowBright = Color(0xFFF6D978)
    val SimonBlueBright = Color(0xFF84B7EF)

    // 华容道
    val KlotskiBoard = Color(0xFF11161D)
    val KlotskiLine = Color(0xFF26303B)
    val KlotskiGold = Color(0xFFD9B56D)
    val KlotskiCao = Color(0xFFB4514B)
    val KlotskiHorizontal = Color(0xFF3F6E62)
    val KlotskiVertical = Color(0xFF35506B)
    val KlotskiSoldier = Color(0xFF6C5B4A)
    val KlotskiSelected = Color(0xFFFFD79A)
    val KlotskiText = Color(0xFFF6EEDD)

    // 打地鼠
    val WhackBoard = Color(0xFF294738)
    val WhackHitGold = Color(0xFFFFD27A)

    // 纸牌接龙
    val KlondikeRed = Color(0xFFC9343B)
    val KlondikeInk = Color(0xFF20242B)
    val KlondikeFace = Color(0xFFFBF7EC)
    val KlondikeFaceBorder = Color(0xFFB8A98C)
    val KlondikeBack = Color(0xFF28527A)
    val KlondikeBackPattern = Color(0xFF7AA7C7)

    // 珠玑妙算
    val MastermindColors = listOf(
        Color(0xFFE45B5B),
        Color(0xFFE8834A),
        Color(0xFFF2C14E),
        Color(0xFF43B581),
        Color(0xFF4B8BE5),
        Color(0xFFB26AD4),
    )
}
