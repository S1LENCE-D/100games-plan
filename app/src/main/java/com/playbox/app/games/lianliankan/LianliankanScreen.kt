package com.playbox.app.games.lianliankan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameBoardFrame
import com.playbox.app.ui.components.game.GameButtonContent
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem
import com.playbox.app.ui.theme.AppFontFamily
import com.playbox.app.ui.theme.AppMotion
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.theme.GameColors
import kotlin.math.hypot
import kotlin.math.roundToInt

/** 棋盘外圈空白边占一个格子的比例，用于绘制与点击换算。 */
private const val BORDER_UNITS = 0.65f
private const val TILE_GAP_RATIO = 0.07f
private const val TILE_CORNER_RATIO = 0.22f
private const val SYMBOL_FONT_RATIO = 0.46f
private const val PATH_STROKE_RATIO = 0.10f
private const val RING_STROKE_RATIO = 0.085f
private const val SYMBOL_COUNT = LianliankanEngine.DEFAULT_SYMBOL_COUNT

private val LianliankanHelpLines = listOf(
    "找出两张相同图案（相同字母 A–H）的方块，点击选中后再点击另一张。",
    "若两张方块能用一条不超过两次转弯（三段直线）的线连接，且路线不穿过任何其他方块，即可消除；路线可以绕到棋盘外圈。",
    "每次成功消除一对记 1 步；点错图案或路线被挡不会消除，选中会切换到新点的方块。",
    "消除后如果场上没有可消配对，系统会自动重排剩余方块并提示，不扣分。",
    "「提示」会高亮一对可消方块并展示连线，每次 −${LianliankanScoring.HINT_PENALTY} 分；「洗牌」会重新排列剩余方块，每次 −${LianliankanScoring.SHUFFLE_PENALTY} 分。",
    "得分：基础 ${LianliankanScoring.BASE_SCORE} 分，每消一对 −${LianliankanScoring.MOVE_PENALTY} 分，通关 +${LianliankanScoring.WIN_BONUS} 分，最低 ${LianliankanScoring.MIN_SCORE} 分；全部消除即通关并记录最高分。",
)

/**
 * 连连看路由入口。宿主通过 [AppContainer] 注入数据仓库，退出时回调 [onExit]。
 */
@Composable
fun LianliankanRouteScreen(container: AppContainer, onExit: () -> Unit) {
    val viewModel: LianliankanViewModel = viewModel(
        factory = LianliankanViewModel.factory(container.gameStatsRepository),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }

    val requestBack: () -> Unit = {
        if (uiState.hasStarted && !uiState.isGameOver) {
            showExitConfirmation = true
        } else {
            onExit()
        }
    }

    GameScaffold(
        gameName = "连连看",
        score = uiState.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = requestBack,
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("剩余对数", "${uiState.remainingPairs} / ${uiState.totalPairs}"),
            GameStatusItem("已消对", uiState.moves.toString()),
        ),
        onHelpRequest = { showHelp = true },
    ) {
        GameContentContainer {
            LianliankanContent(
                uiState = uiState,
                onTap = viewModel::tap,
                onHint = viewModel::requestHint,
                onShuffle = viewModel::requestShuffle,
                onRestart = viewModel::restart,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!uiState.hasStarted) {
            GameReadyOverlay(
                title = "连连看",
                description = "找出两张相同的方块，用最多两次转弯的线把它们连起来。全部消完即通关；无解时会自动重排。",
                onStart = {
                    viewModel.markTutorialSeen()
                    viewModel.startGame()
                },
                onDismissRequest = onExit,
                startLabel = "开始挑战",
                showTutorial = tutorialSeen == false,
            )
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "连连看",
            helpLines = LianliankanHelpLines,
            onDismiss = { showHelp = false },
        )
    }
    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            onConfirm = onExit,
            onDismiss = { showExitConfirmation = false },
        )
    }
    if (uiState.showResult) {
        GameResultDialog(
            gameName = "连连看",
            score = uiState.score,
            bestScore = bestScore,
            isNewRecord = uiState.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            details = listOf(
                "消除对数：${uiState.moves}",
                "手动洗牌：${uiState.manualShuffles} 次",
                "使用提示：${uiState.hintsUsed} 次",
            ),
        )
    }
}

@Composable
private fun LianliankanContent(
    uiState: LianliankanUiState,
    onTap: (Int, Int) -> Unit,
    onHint: () -> Unit,
    onShuffle: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canInteract = uiState.canPlay
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val sidePanelWidth = (maxWidth * 0.30f).coerceIn(200.dp, 280.dp)
        if (landscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xl),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LianliankanBoardArea(
                    uiState = uiState,
                    enabled = canInteract,
                    onTap = onTap,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                LianliankanSidePanel(
                    uiState = uiState,
                    canInteract = canInteract,
                    onHint = onHint,
                    onShuffle = onShuffle,
                    onRestart = onRestart,
                    modifier = Modifier.width(sidePanelWidth),
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LianliankanBoardArea(
                    uiState = uiState,
                    enabled = canInteract,
                    onTap = onTap,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                LianliankanStatusText(
                    uiState = uiState,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    AppButton(
                        onClick = onHint,
                        enabled = canInteract,
                        variant = AppButtonVariant.Tonal,
                        contentPadding = PaddingValues(horizontal = AppSpacing.md),
                        modifier = Modifier.weight(1f),
                    ) {
                        GameButtonContent(icon = Icons.Filled.Search, text = "提示")
                    }
                    AppButton(
                        onClick = onShuffle,
                        enabled = canInteract,
                        variant = AppButtonVariant.Tonal,
                        contentPadding = PaddingValues(horizontal = AppSpacing.md),
                        modifier = Modifier.weight(1f),
                    ) {
                        GameButtonContent(icon = Icons.Filled.Refresh, text = "洗牌")
                    }
                    AppButton(
                        onClick = onRestart,
                        enabled = uiState.hasStarted,
                        variant = AppButtonVariant.Secondary,
                        contentPadding = PaddingValues(horizontal = AppSpacing.md),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "重开",
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LianliankanSidePanel(
    uiState: LianliankanUiState,
    canInteract: Boolean,
    onHint: () -> Unit,
    onShuffle: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        LianliankanStatusText(
            uiState = uiState,
            modifier = Modifier.fillMaxWidth(),
        )
        AppButton(
            onClick = onHint,
            enabled = canInteract,
            variant = AppButtonVariant.Tonal,
            modifier = Modifier.fillMaxWidth(),
        ) {
            GameButtonContent(icon = Icons.Filled.Search, text = "提示")
        }
        AppButton(
            onClick = onShuffle,
            enabled = canInteract,
            variant = AppButtonVariant.Tonal,
            modifier = Modifier.fillMaxWidth(),
        ) {
            GameButtonContent(icon = Icons.Filled.Refresh, text = "洗牌")
        }
        AppButton(
            onClick = onRestart,
            enabled = uiState.hasStarted,
            variant = AppButtonVariant.Secondary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "重新开始",
                maxLines = 1,
                softWrap = false,
            )
        }
        Text(
            text = "提示 −${LianliankanScoring.HINT_PENALTY} 分 · 洗牌 −${LianliankanScoring.SHUFFLE_PENALTY} 分",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LianliankanStatusText(
    uiState: LianliankanUiState,
    modifier: Modifier = Modifier,
) {
    val message = uiState.message
    val text = message ?: when {
        !uiState.hasStarted -> "点击「开始挑战」开始游戏"
        uiState.isGameOver -> "全部消除完成！"
        else -> "选两张相同方块，连线最多转两次弯"
    }
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = if (message != null) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun LianliankanBoardArea(
    uiState: LianliankanUiState,
    enabled: Boolean,
    onTap: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val cols = uiState.cols.coerceAtLeast(1)
        val rows = uiState.rows.coerceAtLeast(1)
        val widthUnits = cols + BORDER_UNITS * 2f
        val heightUnits = rows + BORDER_UNITS * 2f
        val cell = minOf(maxWidth / widthUnits, maxHeight / heightUnits)
        val boardWidth = cell * widthUnits
        val boardHeight = cell * heightUnits
        GameBoardFrame(
            modifier = Modifier.size(boardWidth, boardHeight),
            contentPadding = 0.dp,
            clipContent = true,
        ) {
            LianliankanBoard(
                uiState = uiState,
                enabled = enabled,
                onTap = onTap,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun LianliankanBoard(
    uiState: LianliankanUiState,
    enabled: Boolean,
    onTap: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val textMeasurer = rememberTextMeasurer()
    val rows = uiState.rows.coerceAtLeast(1)
    val cols = uiState.cols.coerceAtLeast(1)
    val pulse by rememberInfiniteTransition(label = "lianliankanPulse").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 760, easing = AppMotion.standardEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "lianliankanPulseValue",
    )
    val tileProgress = remember { Animatable(1f) }
    val pathProgress = remember { Animatable(1f) }
    LaunchedEffect(uiState.tiles) {
        tileProgress.snapTo(0.86f)
        tileProgress.animateTo(1f, tween(durationMillis = AppMotion.NORMAL, easing = AppMotion.standardEasing))
    }
    LaunchedEffect(uiState.path) {
        if (uiState.path != null) {
            pathProgress.snapTo(0f)
            pathProgress.animateTo(1f, tween(durationMillis = AppMotion.SLOW, easing = AppMotion.standardEasing))
        }
    }

    Canvas(
        modifier = modifier.pointerInput(enabled, rows, cols) {
            detectTapGestures(
                onTap = { offset ->
                    if (enabled && size.width > 0 && size.height > 0) {
                        val cellX = size.width.toFloat() / (cols + BORDER_UNITS * 2f)
                        val cellY = size.height.toFloat() / (rows + BORDER_UNITS * 2f)
                        val column = (offset.x / cellX - BORDER_UNITS - 0.5f).roundToInt()
                        val row = (offset.y / cellY - BORDER_UNITS - 0.5f).roundToInt()
                        if (row in 0 until rows && column in 0 until cols) {
                            onTap(row, column)
                        }
                    }
                },
            )
        },
    ) {
        val cellX = size.width / (cols + BORDER_UNITS * 2f)
        val cellY = size.height / (rows + BORDER_UNITS * 2f)
        val cornerRadius = CornerRadius(cellX * TILE_CORNER_RATIO, cellY * TILE_CORNER_RATIO)
        val minCell = minOf(cellX, cellY)

        // 外圈（连线可经过的空白边）与内棋盘底色。
        drawRect(color = scheme.surfaceContainerHigh)
        val boardLeft = BORDER_UNITS * cellX
        val boardTop = BORDER_UNITS * cellY
        drawRoundRect(
            color = scheme.surfaceContainerLow,
            topLeft = Offset(boardLeft, boardTop),
            size = Size(cols * cellX, rows * cellY),
            cornerRadius = CornerRadius(cellX * 0.32f, cellY * 0.32f),
        )

        // 淡淡的网格线，帮助辨认空格与连线通道。
        val gridStroke = (minCell * 0.02f).coerceAtLeast(1f)
        val gridColor = scheme.outlineVariant.copy(alpha = 0.35f)
        for (column in 1 until cols) {
            val x = boardLeft + column * cellX
            drawLine(
                color = gridColor,
                start = Offset(x, boardTop),
                end = Offset(x, boardTop + rows * cellY),
                strokeWidth = gridStroke,
            )
        }
        for (row in 1 until rows) {
            val y = boardTop + row * cellY
            drawLine(
                color = gridColor,
                start = Offset(boardLeft, y),
                end = Offset(boardLeft + cols * cellX, y),
                strokeWidth = gridStroke,
            )
        }

        val selected = uiState.selected
        val hint = uiState.hint
        val baseTileWidth = cellX * (1f - TILE_GAP_RATIO * 2f)
        val baseTileHeight = cellY * (1f - TILE_GAP_RATIO * 2f)
        val letterFontSize = (minCell * SYMBOL_FONT_RATIO).sp

        for (row in 0 until rows) {
            for (column in 0 until cols) {
                val symbol = uiState.tiles.getOrNull(row * cols + column) ?: LianliankanEngine.EMPTY
                if (symbol == LianliankanEngine.EMPTY) continue
                val normalized = ((symbol - 1).coerceAtLeast(0) % SYMBOL_COUNT) + 1
                val shapeIndex = normalized - 1
                val tone = toneFor(normalized, scheme)
                val centerX = (BORDER_UNITS + column + 0.5f) * cellX
                val centerY = (BORDER_UNITS + row + 0.5f) * cellY
                val center = Offset(centerX, centerY)
                val isSelected = selected != null && selected.row == row && selected.column == column
                val isHinted = hint != null && (
                    (hint.first.row == row && hint.first.column == column) ||
                        (hint.second.row == row && hint.second.column == column)
                    )
                val tileScale = tileProgress.value * (if (isSelected) 1f + 0.045f * pulse else 1f)
                val tileWidth = baseTileWidth * tileScale
                val tileHeight = baseTileHeight * tileScale
                val topLeft = Offset(centerX - tileWidth / 2f, centerY - tileHeight / 2f)
                val tileSize = Size(tileWidth, tileHeight)

                // 简化图块：只保留纯色底 + 大号字母，不再叠加几何水印。
                drawRoundRect(
                    color = tone.container,
                    topLeft = topLeft,
                    size = tileSize,
                    cornerRadius = cornerRadius,
                )
                val label = ('A' + shapeIndex).toString()
                val layout = textMeasurer.measure(
                    text = label,
                    style = TextStyle(
                        color = tone.content,
                        fontFamily = AppFontFamily,
                        fontSize = letterFontSize,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        x = centerX - layout.size.width / 2f,
                        y = centerY - layout.size.height / 2f,
                    ),
                )

                if (isSelected || isHinted) {
                    val ringWidth = minCell * if (isSelected) RING_STROKE_RATIO * 1.3f else RING_STROKE_RATIO
                    val ringTopLeft = Offset(topLeft.x - ringWidth * 0.5f, topLeft.y - ringWidth * 0.5f)
                    val ringSize = Size(tileSize.width + ringWidth, tileSize.height + ringWidth)
                    val ringCorner = CornerRadius(
                        cornerRadius.x + ringWidth * 0.5f,
                        cornerRadius.y + ringWidth * 0.5f,
                    )
                    val ringAlpha = if (isSelected) 0.78f + 0.22f * pulse else 0.45f + 0.45f * pulse
                    drawRoundRect(
                        color = scheme.scrim.copy(alpha = 0.55f),
                        topLeft = ringTopLeft,
                        size = ringSize,
                        cornerRadius = ringCorner,
                        style = Stroke(width = ringWidth * 2.1f),
                    )
                    drawRoundRect(
                        color = GameColors.CriticalGold.copy(alpha = ringAlpha),
                        topLeft = ringTopLeft,
                        size = ringSize,
                        cornerRadius = ringCorner,
                        style = Stroke(width = ringWidth),
                    )
                }
            }
        }

        // 刚消除的一对之间的连线（含外圈走线），按路径长度逐段画出。
        val path = uiState.path
        if (path != null && path.points.size >= 2) {
            val pixelPoints = path.points.map { point ->
                Offset(
                    laneCenter(point.column, cols, cellX),
                    laneCenter(point.row, rows, cellY),
                )
            }
            val segmentLengths = pixelPoints.zipWithNext { a, b -> hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat() }
            val totalLength = segmentLengths.sum().coerceAtLeast(1f)
            val revealLength = totalLength * pathProgress.value
            val strokeWidth = minCell * PATH_STROKE_RATIO
            var consumed = 0f
            var endPoint = pixelPoints.first()
            for (index in 1 until pixelPoints.size) {
                if (consumed >= revealLength) break
                val start = pixelPoints[index - 1]
                val end = pixelPoints[index]
                val segment = segmentLengths[index - 1]
                val fraction = ((revealLength - consumed) / segment).coerceIn(0f, 1f)
                val drawnEnd = Offset(
                    start.x + (end.x - start.x) * fraction,
                    start.y + (end.y - start.y) * fraction,
                )
                drawLine(
                    color = scheme.scrim.copy(alpha = 0.55f),
                    start = start,
                    end = drawnEnd,
                    strokeWidth = strokeWidth * 2.0f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = GameColors.CriticalGold,
                    start = start,
                    end = drawnEnd,
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                endPoint = drawnEnd
                consumed += segment
            }
            drawCircle(
                color = GameColors.CriticalGold,
                radius = strokeWidth * 0.9f,
                center = pixelPoints.first(),
            )
            drawCircle(
                color = GameColors.CriticalGold,
                radius = strokeWidth * 0.9f,
                center = endPoint,
            )
        }
    }
}

/** 扩展坐标 -> 像素坐标；-1 映射到外圈靠边处，rows/cols 映射到外圈另一侧。 */
private fun laneCenter(index: Int, count: Int, cellSize: Float): Float = when {
    index < 0 -> cellSize * BORDER_UNITS * 0.5f
    index >= count -> cellSize * (count + BORDER_UNITS * 1.5f)
    else -> cellSize * (BORDER_UNITS + index + 0.5f)
}

private data class LianliankanTone(val container: Color, val content: Color)

private fun toneFor(symbol: Int, scheme: ColorScheme): LianliankanTone = when (symbol) {
    1 -> LianliankanTone(scheme.primary, scheme.onPrimary)
    2 -> LianliankanTone(scheme.secondary, scheme.onSecondary)
    3 -> LianliankanTone(scheme.tertiary, scheme.onTertiary)
    4 -> LianliankanTone(scheme.error, scheme.onError)
    5 -> LianliankanTone(scheme.primaryContainer, scheme.onPrimaryContainer)
    6 -> LianliankanTone(scheme.secondaryContainer, scheme.onSecondaryContainer)
    7 -> LianliankanTone(scheme.tertiaryContainer, scheme.onTertiaryContainer)
    else -> LianliankanTone(scheme.inverseSurface, scheme.inverseOnSurface)
}
