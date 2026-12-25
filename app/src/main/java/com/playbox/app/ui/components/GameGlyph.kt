package com.playbox.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.playbox.app.R
import kotlin.math.roundToInt
import com.playbox.app.domain.model.GameId

/**
 * 游戏大厅统一图标：所有图标使用同一个 primaryContainer 容器、
 * 同一笔触和 24×24 的绘制网格，保证视觉风格与光学居中一致。
 */
@Composable
fun GameGlyph(
    gameId: GameId,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    val accent = MaterialTheme.colorScheme.tertiary
    val secondaryAccent = MaterialTheme.colorScheme.primary
    val dinoSprite = if (gameId == GameId.DINO) {
        ImageBitmap.imageResource(R.drawable.dino_sprite_sheet)
    } else {
        null
    }
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.28f),
        color = container,
        contentColor = ink,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(size * 0.18f),
        ) {
            drawUnifiedGlyph(
                gameId = gameId,
                ink = ink,
                accent = accent,
                secondaryAccent = secondaryAccent,
                container = container,
                dinoSprite = dinoSprite,
            )
        }

    }
}

private fun DrawScope.drawUnifiedGlyph(
    gameId: GameId,
    ink: androidx.compose.ui.graphics.Color,
    accent: androidx.compose.ui.graphics.Color,
    secondaryAccent: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color,
    dinoSprite: ImageBitmap?,
) {
    val unit = size.minDimension / 24f
    val stroke = unit * 1.8f
    fun p(x: Float, y: Float) = Offset(x * unit, y * unit)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        drawLine(
            color = ink,
            start = p(x1, y1),
            end = p(x2, y2),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
    fun block(x: Float, y: Float, w: Float, h: Float, alpha: Float = 1f) {
        drawRoundRect(
            color = ink.copy(alpha = alpha),
            topLeft = p(x, y),
            size = Size(w * unit, h * unit),
            cornerRadius = CornerRadius(unit * 1.2f, unit * 1.2f),
        )
    }

    when (gameId) {
        GameId.GAME_2048 -> {
            block(4f, 4f, 7f, 7f, 1f)
            block(13f, 4f, 7f, 7f, 0.74f)
            block(4f, 13f, 7f, 7f, 0.52f)
            block(13f, 13f, 7f, 7f, 0.34f)
        }

        GameId.TETRIS -> {
            block(5f, 4f, 5f, 5f)
            block(10f, 4f, 5f, 5f)
            block(15f, 4f, 5f, 5f)
            block(10f, 9f, 5f, 5f)
            block(10f, 14f, 5f, 4f, 0.45f)
        }

        GameId.SNAKE -> {
            val path = Path().apply {
                moveTo(18f * unit, 7f * unit)
                cubicTo(18f * unit, 3f * unit, 6f * unit, 3f * unit, 6f * unit, 7f * unit)
                cubicTo(6f * unit, 11f * unit, 18f * unit, 11f * unit, 18f * unit, 15f * unit)
                cubicTo(18f * unit, 19f * unit, 6f * unit, 19f * unit, 6f * unit, 15f * unit)
            }
            drawPath(
                path = path,
                color = ink,
                style = Stroke(
                    width = stroke * 1.35f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            drawCircle(color = ink, radius = unit * 2.2f, center = p(6f, 15f))
        }

        GameId.BREAKOUT -> {
            block(4f, 5f, 5f, 3f, 0.85f)
            block(10f, 5f, 5f, 3f, 0.62f)
            block(16f, 5f, 4f, 3f, 0.85f)
            drawCircle(color = ink, radius = unit * 2.1f, center = p(12f, 13f))
            drawLine(
                color = ink,
                start = p(6f, 19f),
                end = p(18f, 19f),
                strokeWidth = stroke * 1.4f,
                cap = StrokeCap.Round,
            )
        }

        GameId.MINESWEEPER -> {
            line(8f, 5f, 8f, 20f)
            val flag = Path().apply {
                moveTo(8f * unit, 6f * unit)
                lineTo(18f * unit, 9f * unit)
                lineTo(8f * unit, 12f * unit)
                close()
            }
            drawPath(path = flag, color = ink)
            line(5f, 20f, 11f, 20f)
        }

        GameId.MEMORY -> {
            drawRoundRect(
                color = ink.copy(alpha = 0.42f),
                topLeft = p(4f, 7f),
                size = Size(9f * unit, 12f * unit),
                cornerRadius = CornerRadius(unit * 1.5f, unit * 1.5f),
            )
            drawRoundRect(
                color = ink,
                topLeft = p(10f, 4f),
                size = Size(10f * unit, 13f * unit),
                cornerRadius = CornerRadius(unit * 1.5f, unit * 1.5f),
            )
            line(13f, 8f, 17f, 8f)
            line(13f, 12f, 17f, 12f)
        }

        GameId.SUDOKU -> {
            val grid = listOf(4f, 9.33f, 14.66f, 20f)
            grid.forEach { coordinate ->
                line(coordinate, 4f, coordinate, 20f)
                line(4f, coordinate, 20f, coordinate)
            }
            block(9.33f, 9.33f, 5.33f, 5.33f, 0.34f)
        }

        GameId.TIC_TAC_TOE -> {
            drawLine(
                color = ink,
                start = p(5f, 5f),
                end = p(19f, 19f),
                strokeWidth = stroke * 1.5f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = ink,
                start = p(19f, 5f),
                end = p(5f, 19f),
                strokeWidth = stroke * 1.5f,
                cap = StrokeCap.Round,
            )
        }

        GameId.CONNECT_FOUR -> {
            listOf(5f, 10f, 15f, 20f).forEach { y ->
                drawCircle(color = ink, radius = unit * 2.2f, center = p(9f, y))
            }
            drawCircle(color = ink.copy(alpha = 0.55f), radius = unit * 2.2f, center = p(15f, 20f))
        }

        GameId.REVERSI -> {
            drawCircle(color = ink, radius = unit * 5.2f, center = p(9f, 12f))
            drawCircle(
                color = ink,
                radius = unit * 5.2f,
                center = p(15f, 12f),
                style = Stroke(width = stroke * 1.2f),
            )
            drawCircle(color = ink.copy(alpha = 0.25f), radius = unit * 2.4f, center = p(15f, 12f))
        }

        GameId.SIMON -> {
            drawCircle(color = ink.copy(alpha = 0.9f), radius = unit * 3.2f, center = p(8.5f, 8.5f))
            drawCircle(color = ink.copy(alpha = 0.65f), radius = unit * 3.2f, center = p(15.5f, 8.5f))
            drawCircle(color = ink.copy(alpha = 0.4f), radius = unit * 3.2f, center = p(8.5f, 15.5f))
            drawCircle(color = ink.copy(alpha = 0.75f), radius = unit * 3.2f, center = p(15.5f, 15.5f))
        }

        GameId.KLOTSKI -> {
            block(4f, 3f, 7f, 10f, 0.82f)
            block(13f, 3f, 7f, 7f, 0.46f)
            block(13f, 12f, 7f, 7f, 0.68f)
            block(4f, 15f, 7f, 4f, 0.46f)
        }

        GameId.WHACK_A_MOLE -> {
            drawOval(
                color = ink.copy(alpha = 0.22f),
                topLeft = p(3f, 14f),
                size = Size(18f * unit, 6f * unit),
            )
            drawCircle(color = ink.copy(alpha = 0.78f), radius = unit * 4.4f, center = p(12f, 11f))
            drawCircle(color = ink.copy(alpha = 0.7f), radius = unit * 1.7f, center = p(7f, 7f))
            drawCircle(color = ink.copy(alpha = 0.7f), radius = unit * 1.7f, center = p(17f, 7f))
            drawCircle(color = ink, radius = unit * 0.8f, center = p(9.5f, 10f))
            drawCircle(color = ink, radius = unit * 0.8f, center = p(14.5f, 10f))
        }

        GameId.FIFTEEN_PUZZLE -> {
            val coordinates = listOf(4f, 9.66f, 15.33f)
            coordinates.forEachIndexed { row, y ->
                coordinates.forEachIndexed { column, x ->
                    if (row == 2 && column == 2) return@forEachIndexed
                    drawRoundRect(
                        color = ink.copy(alpha = if (row == 0) 0.9f else 0.55f),
                        topLeft = p(x, y),
                        size = Size(4.66f * unit, 4.66f * unit),
                        cornerRadius = CornerRadius(unit, unit),
                    )
                }
            }
        }

        GameId.BALL_BATTLE -> {
            drawCircle(color = accent, radius = 6.2f * unit, center = p(8.7f, 12.8f))
            drawCircle(color = secondaryAccent, radius = 3.6f * unit, center = p(17.3f, 8.8f))
        }

        GameId.GOMOKU -> {
            line(4.5f, 4.5f, 19.5f, 4.5f)
            line(4.5f, 12f, 19.5f, 12f)
            line(4.5f, 19.5f, 19.5f, 19.5f)
            line(4.5f, 4.5f, 4.5f, 19.5f)
            line(12f, 4.5f, 12f, 19.5f)
            line(19.5f, 4.5f, 19.5f, 19.5f)
            drawCircle(color = accent, radius = 3.4f * unit, center = p(12f, 12f))
            drawCircle(color = secondaryAccent, radius = 2.4f * unit, center = p(4.5f, 4.5f))
            drawCircle(color = ink, radius = 2.4f * unit, center = p(19.5f, 19.5f))
        }

        GameId.CHESS -> {
            val crown = Path().apply {
                moveTo(4.5f * unit, 18.5f * unit)
                lineTo(4.5f * unit, 9.5f * unit)
                lineTo(8.2f * unit, 12.8f * unit)
                lineTo(11.5f * unit, 6.5f * unit)
                lineTo(14.8f * unit, 12.8f * unit)
                lineTo(18.5f * unit, 9.5f * unit)
                lineTo(18.5f * unit, 18.5f * unit)
                close()
            }
            drawPath(crown, accent)
            line(4.5f, 20.5f, 18.5f, 20.5f)
            drawCircle(color = secondaryAccent, radius = 1.2f * unit, center = p(11.5f, 5f))
            line(11.5f, 3.8f, 11.5f, 6.2f)
            line(10.3f, 5f, 12.7f, 5f)
        }

        GameId.XIANGQI -> {
            line(4f, 5f, 20f, 5f)
            line(4f, 12f, 20f, 12f)
            line(4f, 19f, 20f, 19f)
            line(4f, 5f, 4f, 19f)
            line(12f, 5f, 12f, 19f)
            line(20f, 5f, 20f, 19f)
            drawCircle(color = accent, radius = 4.2f * unit, center = p(8f, 8.5f))
            drawCircle(color = ink, radius = 2.2f * unit, center = p(8f, 8.5f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f * unit))
            drawCircle(color = secondaryAccent, radius = 4.2f * unit, center = p(16f, 15.5f))
        }

        GameId.UNO -> {
            drawRoundRect(
                color = ink.copy(alpha = 0.12f),
                topLeft = p(5f, 3.5f),
                size = Size(14f * unit, 17f * unit),
                cornerRadius = CornerRadius(3f * unit),
            )
            drawRoundRect(
                color = ink,
                topLeft = p(5f, 3.5f),
                size = Size(14f * unit, 17f * unit),
                cornerRadius = CornerRadius(3f * unit),
                style = Stroke(width = 1.3f * unit),
            )
            drawCircle(color = accent, radius = 2.1f * unit, center = p(9.2f, 8.2f))
            drawCircle(color = secondaryAccent, radius = 2.1f * unit, center = p(14.8f, 8.2f))
            drawCircle(color = accent.copy(alpha = 0.55f), radius = 2.1f * unit, center = p(9.2f, 15.8f))
            drawCircle(color = secondaryAccent.copy(alpha = 0.55f), radius = 2.1f * unit, center = p(14.8f, 15.8f))
        }

        GameId.DOUDIZHU -> {
            drawRoundRect(
                color = accent.copy(alpha = 0.55f),
                topLeft = p(4f, 7f),
                size = Size(9f * unit, 13f * unit),
                cornerRadius = CornerRadius(2f * unit),
            )
            drawRoundRect(
                color = secondaryAccent.copy(alpha = 0.8f),
                topLeft = p(10f, 4f),
                size = Size(9f * unit, 13f * unit),
                cornerRadius = CornerRadius(2f * unit),
            )
            drawRoundRect(
                color = ink,
                topLeft = p(10f, 4f),
                size = Size(9f * unit, 13f * unit),
                cornerRadius = CornerRadius(2f * unit),
                style = Stroke(width = 1.2f * unit),
            )
            drawCircle(color = ink, radius = 1.4f * unit, center = p(14.5f, 10.5f))
        }

        GameId.LIQUID_SORT -> {
            val glass = Path().apply {
                moveTo(8f * unit, 3f * unit)
                lineTo(16f * unit, 3f * unit)
                lineTo(16f * unit, 18.5f * unit)
                lineTo(15f * unit, 21f * unit)
                lineTo(9f * unit, 21f * unit)
                lineTo(8f * unit, 18.5f * unit)
                close()
            }
            drawPath(glass, ink.copy(alpha = 0.10f))
            drawPath(glass, ink, style = Stroke(width = 1.4f * unit))
            line(8f, 5.2f, 16f, 5.2f)
            val layerColors = listOf(
                accent,
                secondaryAccent,
                accent.copy(alpha = 0.45f),
            )
            layerColors.forEachIndexed { index, color ->
                drawRoundRect(
                    color = color,
                    topLeft = p(9.2f, 17.4f - index * 3.9f),
                    size = Size(5.6f * unit, 3.8f * unit),
                    cornerRadius = CornerRadius(0.7f * unit),
                )
            }
            line(10f, 7.2f, 10f, 16.2f)
        }

        GameId.EATCAT -> {
            val leftEar = Path().apply {
                moveTo(5.5f * unit, 9f * unit)
                lineTo(7.5f * unit, 3f * unit)
                lineTo(11f * unit, 7f * unit)
                close()
            }
            val rightEar = Path().apply {
                moveTo(13f * unit, 7f * unit)
                lineTo(16.5f * unit, 3f * unit)
                lineTo(18.5f * unit, 9f * unit)
                close()
            }
            drawPath(leftEar, color = ink)
            drawPath(rightEar, color = ink)
            drawCircle(
                color = ink,
                radius = 7f * unit,
                center = p(12f, 13.5f),
            )
            drawCircle(
                color = container,
                radius = 1f * unit,
                center = p(9.2f, 12.5f),
            )
            drawCircle(
                color = container,
                radius = 1f * unit,
                center = p(14.8f, 12.5f),
            )
            block(11.2f, 15f, 1.6f, 1.4f, 0.7f)
            line(3f, 14f, 6.5f, 15f)
            line(3f, 17f, 6.5f, 16f)
            line(21f, 14f, 17.5f, 15f)
            line(21f, 17f, 17.5f, 16f)
        }

        GameId.DINO -> {
            if (dinoSprite != null) {
                val dstWidth = size.width * 0.66f
                val dstHeight = dstWidth * 47f / 44f
                drawImage(
                    image = dinoSprite,
                    srcOffset = IntOffset(765, 2),
                    srcSize = IntSize(44, 47),
                    dstOffset = IntOffset(
                        ((size.width - dstWidth) / 2f).roundToInt(),
                        ((size.height - dstHeight) / 2f).roundToInt(),
                    ),
                    dstSize = IntSize(dstWidth.roundToInt(), dstHeight.roundToInt()),
                    colorFilter = ColorFilter.tint(ink, BlendMode.SrcIn),
                    filterQuality = FilterQuality.None,
                )
            }
        }

        GameId.REACTION -> {
            val bolt = Path().apply {
                moveTo(13f * unit, 3f * unit)
                lineTo(6.5f * unit, 13f * unit)
                lineTo(11.2f * unit, 13f * unit)
                lineTo(9.5f * unit, 21f * unit)
                lineTo(17.5f * unit, 10.5f * unit)
                lineTo(12.6f * unit, 10.5f * unit)
                close()
            }
            drawPath(path = bolt, color = ink)
        }

        GameId.CHECKERS -> {
            line(4f, 6f, 20f, 6f)
            line(4f, 12f, 20f, 12f)
            line(4f, 18f, 20f, 18f)
            line(6f, 4f, 6f, 20f)
            line(12f, 4f, 12f, 20f)
            line(18f, 4f, 18f, 20f)
            drawCircle(color = accent, radius = 3.2f * unit, center = p(9f, 9f))
            drawCircle(color = secondaryAccent, radius = 3.2f * unit, center = p(15f, 15f))
            drawCircle(color = ink, radius = 1.2f * unit, center = p(9f, 9f))
            drawCircle(color = ink, radius = 1.2f * unit, center = p(15f, 15f))
        }

        GameId.KLONDIKE -> {
            drawRoundRect(
                color = accent.copy(alpha = 0.55f),
                topLeft = p(4f, 6f),
                size = Size(10f * unit, 14f * unit),
                cornerRadius = CornerRadius(2f * unit),
            )
            drawRoundRect(
                color = ink,
                topLeft = p(8f, 4f),
                size = Size(11f * unit, 15f * unit),
                cornerRadius = CornerRadius(2f * unit),
                style = Stroke(width = 1.2f * unit),
            )
            drawCircle(color = secondaryAccent, radius = 2f * unit, center = p(13.5f, 11.5f))
        }

        GameId.NONOGRAM -> {
            val filled = listOf(0 to 1, 0 to 2, 1 to 0, 1 to 2, 2 to 1, 2 to 2)
            for (row in 0..2) {
                for (column in 0..2) {
                    val isFilled = (column to row) in filled
                    drawRoundRect(
                        color = if (isFilled) ink else ink.copy(alpha = 0.18f),
                        topLeft = p(4f + column * 5.4f, 4f + row * 5.4f),
                        size = Size(4.6f * unit, 4.6f * unit),
                        cornerRadius = CornerRadius(0.8f * unit),
                    )
                }
            }
        }

        GameId.LIANLIAN -> {
            for (row in 0..1) {
                for (column in 0..1) {
                    val x = 4f + column * 8f
                    val y = 4f + row * 8f
                    drawRoundRect(
                        color = if ((row + column) % 2 == 0) ink else secondaryAccent,
                        topLeft = p(x, y),
                        size = Size(7f * unit, 7f * unit),
                        cornerRadius = CornerRadius(1.6f * unit),
                    )
                    drawCircle(
                        color = container,
                        radius = 1.6f * unit,
                        center = p(x + 3.5f, y + 3.5f),
                    )
                }
            }
            line(3f, 12f, 21f, 12f)
        }

        GameId.MASTERMIND -> {
            val colors = listOf(ink, accent, secondaryAccent, ink.copy(alpha = 0.5f))
            colors.forEachIndexed { index, color ->
                drawCircle(color = color, radius = 2.2f * unit, center = p(5.2f + index * 4.55f, 9f))
            }
            drawCircle(color = ink, radius = 1.4f * unit, center = p(9.5f, 17f))
            drawCircle(color = ink.copy(alpha = 0.35f), radius = 1.4f * unit, center = p(14.5f, 17f))
            line(4f, 20.5f, 20f, 20.5f)
        }

        GameId.POINT24 -> {
            // 叠放的牌堆 + 一张写有 24 的牌面。
            drawRoundRect(
                color = ink.copy(alpha = 0.20f),
                topLeft = p(6.8f, 2.4f),
                size = Size(12.2f * unit, 14.6f * unit),
                cornerRadius = CornerRadius(2f * unit, 2f * unit),
            )
            drawRoundRect(
                color = ink.copy(alpha = 0.36f),
                topLeft = p(5.2f, 3.5f),
                size = Size(12.2f * unit, 14.6f * unit),
                cornerRadius = CornerRadius(2f * unit, 2f * unit),
            )
            drawRoundRect(
                color = container,
                topLeft = p(3.6f, 4.8f),
                size = Size(16.8f * unit, 16.4f * unit),
                cornerRadius = CornerRadius(2.4f * unit, 2.4f * unit),
            )
            drawRoundRect(
                color = ink,
                topLeft = p(3.6f, 4.8f),
                size = Size(16.8f * unit, 16.4f * unit),
                cornerRadius = CornerRadius(2.4f * unit, 2.4f * unit),
                style = Stroke(width = stroke * 0.85f),
            )
            // "2"
            line(6.6f, 8.2f, 10f, 8.2f)
            line(10f, 8.2f, 10f, 12.4f)
            line(10f, 12.4f, 6.6f, 12.4f)
            line(6.6f, 12.4f, 6.6f, 17f)
            line(6.6f, 17f, 10f, 17f)
            // "4"
            line(15.5f, 8.2f, 12.3f, 13.2f)
            line(12.3f, 13.2f, 16.5f, 13.2f)
            line(15.5f, 8.2f, 15.5f, 17.1f)
        }

        GameId.HANOI -> {
            // 三根细柱 + 左侧递减的圆盘塔，避免看成柱状图。
            line(3f, 20.4f, 21f, 20.4f)
            line(6f, 20.4f, 6f, 8.4f)
            line(12f, 20.4f, 12f, 8.4f)
            line(18f, 20.4f, 18f, 8.4f)
            block(1.6f, 16.6f, 8.8f, 2.2f, 1f)
            block(2.8f, 14f, 6.4f, 2.2f, 0.82f)
            drawRoundRect(
                color = accent,
                topLeft = p(4.2f, 11.4f),
                size = Size(3.6f * unit, 2.2f * unit),
                cornerRadius = CornerRadius(unit * 1.2f, unit * 1.2f),
            )
        }


        GameId.FREECELL -> {
            // 四个空当格 + 下方两列纸牌。
            for (column in 0..3) {
                drawRoundRect(
                    color = ink.copy(alpha = 0.35f),
                    topLeft = p(2.5f + column * 5.2f, 3.5f),
                    size = Size(4.2f * unit, 5.2f * unit),
                    cornerRadius = CornerRadius(1f * unit),
                    style = Stroke(width = stroke * 0.7f),
                )
            }
            drawRoundRect(
                color = ink,
                topLeft = p(3.5f, 11f),
                size = Size(7.5f * unit, 10f * unit),
                cornerRadius = CornerRadius(1.4f * unit),
                style = Stroke(width = stroke * 0.8f),
            )
            drawRoundRect(
                color = accent,
                topLeft = p(13f, 11f),
                size = Size(7.5f * unit, 10f * unit),
                cornerRadius = CornerRadius(1.4f * unit),
            )
        }

        GameId.SPIDER -> {
            // 三列递减的纸牌，表示蜘蛛纸牌的多列牌堆。
            for (column in 0..2) {
                val height = 9f + column * 2f
                drawRoundRect(
                    color = if (column == 1) accent else ink,
                    topLeft = p(3.5f + column * 6.2f, 4f + (13f - height) * 0.3f),
                    size = Size(5.2f * unit, height * unit),
                    cornerRadius = CornerRadius(1.2f * unit),
                    style = Stroke(width = stroke * 0.8f, join = StrokeJoin.Round),
                )
            }
        }

        GameId.BUBBLE_SHOOTER -> {
            val bubbles = listOf(5f to 6.5f, 11.8f to 6.5f, 18.6f to 6.5f, 8.4f to 12f, 15.2f to 12f)
            bubbles.forEachIndexed { index, (x, y) ->
                drawCircle(
                    color = if (index % 2 == 0) accent else ink,
                    radius = 2.7f * unit,
                    center = p(x, y),
                )
                drawCircle(
                    color = container,
                    radius = 0.9f * unit,
                    center = p(x - 0.9f, y - 0.9f),
                )
            }
            drawLine(ink, p(12f, 21f), p(14.5f, 16.5f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawCircle(ink, radius = 1.8f * unit, center = p(12f, 21f))
        }

        GameId.PINBALL -> {
            // 两个缓冲柱 + 小球 + 下方两块挡板。
            drawCircle(ink, radius = 2.8f * unit, center = p(7f, 8f))
            drawCircle(accent, radius = 2.8f * unit, center = p(17f, 8f))
            drawCircle(secondaryAccent, radius = 1.8f * unit, center = p(12.2f, 14.5f))
            drawLine(ink, p(4f, 20f), p(9.8f, 17.8f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
            drawLine(ink, p(20f, 20f), p(14.2f, 17.8f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
        }

        GameId.STACK_TOWER -> {
            // 叠叠塔：三层错落的长条 + 顶部吊钩。
            block(3.8f, 15.6f, 9.6f, 3.4f, 0.45f)
            block(7.4f, 11.6f, 10.4f, 3.4f, 0.7f)
            block(5.2f, 7.6f, 9.4f, 3.4f, 0.9f)
            drawCircle(accent, radius = 1.7f * unit, center = p(12f, 4.8f))
            line(12f, 6.5f, 12f, 9.4f)
        }

        GameId.DOWN_100 -> {
            // 梯子平台 + 向下箭头与小球。
            line(4f, 6f, 20f, 6f)
            line(4f, 11f, 20f, 11f)
            line(4f, 16f, 20f, 16f)
            line(7f, 6f, 7f, 16f)
            line(17f, 6f, 17f, 16f)
            drawLine(ink, p(12f, 7.8f), p(12f, 14.2f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(ink, p(12f, 14.2f), p(9.4f, 11.6f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(ink, p(12f, 14.2f), p(14.6f, 11.6f), strokeWidth = stroke, cap = StrokeCap.Round)
        }

        GameId.MATCH3 -> {
            // 三个可交换的彩色宝石与消除小光点。
            drawCircle(accent, radius = 3.2f * unit, center = p(6.5f, 8f))
            drawCircle(ink, radius = 3.2f * unit, center = p(12f, 14f))
            drawCircle(secondaryAccent, radius = 3.2f * unit, center = p(17.5f, 8f))
            drawCircle(ink, radius = 0.9f * unit, center = p(5.2f, 6.7f))
            drawCircle(ink, radius = 0.9f * unit, center = p(16.2f, 6.7f))
            drawCircle(accent, radius = 0.9f * unit, center = p(10.8f, 12.8f))
        }

    }
}
