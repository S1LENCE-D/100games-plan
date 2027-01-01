package com.playbox.app.games.bubbleshooter

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameBackgroundPauseEffect
import com.playbox.app.ui.components.game.GameBoardFrame
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GamePauseOverlay
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.theme.GameColors
import kotlin.math.min

private val BubbleShooterHelpLines = listOf(
    "拖动或点击棋盘来瞄准，松手发射当前泡泡；虚线瞄准线会显示预计落点。",
    "三颗及以上同色泡泡相连即可消除，每颗 10 分；悬空不连顶部的泡泡会一起掉落，每颗 20 分。",
    "泡泡落到最下方的红色警戒线即本局结束；清空全部泡泡可额外获得 100 分。",
)

/** 点击位置离发射器太近时不发射，避免误触。单位为泡泡半径。 */
private const val TAP_SHOOT_MIN_DISTANCE_SQUARED = 6.25f

/** 状态行预留高度，保证棋盘能完整显示在内容区内。 */
private val STATUS_ROW_RESERVE = 30.dp

@Composable
fun BubbleShooterRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: BubbleShooterViewModel = viewModel(
        factory = BubbleShooterViewModel.factory(container.gameStatsRepository),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }

    GameBackgroundPauseEffect(onBackgroundPause = viewModel::onLifecyclePause)

    val requestBack: () -> Unit = {
        if (uiState.hasStarted && !uiState.isGameOver) {
            if (!uiState.isPaused) viewModel.togglePause()
            showExitConfirmation = true
        } else {
            onExit()
        }
    }

    val remainingBubbles = uiState.rows.sumOf { row -> row.count { it != null } }

    GameScaffold(
        gameName = "泡泡龙",
        score = uiState.score,
        bestScore = bestScore,
        canPause = uiState.hasStarted && !uiState.isGameOver,
        isPaused = uiState.isPaused,
        onBackRequest = requestBack,
        onTogglePause = viewModel::togglePause,
        extraStats = listOf(
            GameStatusItem(label = "剩余泡泡", value = remainingBubbles.toString()),
            GameStatusItem(label = "已发射", value = uiState.shotsFired.toString()),
        ),
        onHelpRequest = {
            if (uiState.hasStarted && !uiState.isGameOver && !uiState.isPaused) {
                viewModel.togglePause()
            }
            showHelp = true
        },
    ) {
        GameContentContainer {
            BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val availableHeight = (maxHeight - STATUS_ROW_RESERVE).coerceAtLeast(0.dp)
                val boardWidth = minOf(
                    maxWidth,
                    availableHeight * (BubbleShooterEngine.GRID_WIDTH / BubbleShooterEngine.PLAYFIELD_HEIGHT),
                )
                val boardHeight = boardWidth *
                    (BubbleShooterEngine.PLAYFIELD_HEIGHT / BubbleShooterEngine.GRID_WIDTH)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BubbleStatusRow(
                        currentColor = uiState.currentColor,
                        nextColor = uiState.nextColor,
                    )
                    Spacer(modifier = Modifier.height(AppSpacing.xs))
                    GameBoardFrame(modifier = Modifier.size(boardWidth, boardHeight)) {
                        BubbleShooterBoard(
                            state = uiState,
                            onAim = viewModel::onAim,
                            onShoot = viewModel::shoot,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (!uiState.hasStarted) {
            GameReadyOverlay(
                showTutorial = tutorialSeen == false,
                title = "泡泡龙",
                description = "拖动或点击瞄准，松手发射泡泡。三颗及以上同色相连即可消除，悬空的泡泡会一起掉落；泡泡落到警戒线即本局结束。",
                onStart = {
                    viewModel.markTutorialSeen()
                    viewModel.startGame()
                },
                onDismissRequest = onExit,
            )
        }

        GamePauseOverlay(
            visible = uiState.hasStarted && uiState.isPaused && !uiState.isGameOver &&
                !uiState.showResult && !showHelp && !showExitConfirmation,
            onResume = viewModel::togglePause,
            onRestart = viewModel::restart,
            onExitRequest = { showExitConfirmation = true },
            onHelpRequest = { showHelp = true },
        )
    }

    if (showHelp) {
        GameHelpSheet("泡泡龙", BubbleShooterHelpLines, onDismiss = { showHelp = false })
    }
    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            onConfirm = onExit,
            onDismiss = { showExitConfirmation = false },
        )
    }
    if (uiState.showResult) {
        GameResultDialog(
            gameName = "泡泡龙",
            score = uiState.score,
            bestScore = bestScore,
            isNewRecord = uiState.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            details = listOf(
                "消除泡泡 ${uiState.poppedCount} 颗",
                "掉落泡泡 ${uiState.fallenCount} 颗",
                "发射次数 ${uiState.shotsFired} 次",
            ),
        )
    }
}

@Composable
private fun BubbleStatusRow(
    currentColor: Int,
    nextColor: Int,
    modifier: Modifier = Modifier,
) {
    val palette = GameColors.LiquidPalette
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        Text(
            text = "当前",
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
        )
        BubbleDot(color = palette.getOrElse(currentColor) { palette.first() })
        Text(
            text = "下一颗",
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
        )
        BubbleDot(color = palette.getOrElse(nextColor) { palette.first() })
        Spacer(modifier = Modifier.width(AppSpacing.sm))
        Text(
            text = "拖动瞄准 · 松手发射",
            style = MaterialTheme.typography.labelSmall,
            color = labelColor.copy(alpha = 0.82f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BubbleDot(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(16.dp)
            .background(color = color, shape = CircleShape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape = CircleShape,
            ),
    )
}

@Composable
private fun BubbleShooterBoard(
    state: BubbleShooterUiState,
    onAim: (Float, Float) -> Unit,
    onShoot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = GameColors.LiquidPalette
    val latestState = rememberUpdatedState(state)
    Canvas(
        modifier = modifier.pointerInput(Unit) {
            val boardSize = size
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val current = latestState.value
                if (!current.hasStarted || current.isPaused || current.isGameOver ||
                    current.projectile != null
                ) {
                    return@awaitEachGesture
                }
                // 按下即瞄准；拖动持续更新方向，松手发射。
                val startWorld = boardPointOf(down.position, boardSize)
                onAim(startWorld.x, startWorld.y)
                var lastPosition = down.position
                var dragged = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        lastPosition = change.position
                        break
                    }
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        dragged = true
                    }
                    if (change.position != lastPosition) {
                        lastPosition = change.position
                        val world = boardPointOf(change.position, boardSize)
                        onAim(world.x, world.y)
                    }
                    change.consume()
                }
                val endWorld = boardPointOf(lastPosition, boardSize)
                val dx = endWorld.x - BubbleShooterEngine.SHOOTER_X
                val dy = endWorld.y - BubbleShooterEngine.SHOOTER_Y
                val farEnough = dx * dx + dy * dy > TAP_SHOOT_MIN_DISTANCE_SQUARED
                if (dragged || farEnough) {
                    onAim(endWorld.x, endWorld.y)
                    onShoot()
                }
            }
        },
    ) {
        drawBubbleShooterField(state = state, scheme = scheme, palette = palette)
    }
}

/** 将画布像素坐标映射为棋盘世界坐标（半径 = 1 的坐标系，x 向右、y 向下）。 */
private fun boardPointOf(position: Offset, boardSize: IntSize): AimPoint {
    if (boardSize.width <= 0 || boardSize.height <= 0) {
        return AimPoint(BubbleShooterEngine.SHOOTER_X, BubbleShooterEngine.SHOOTER_Y)
    }
    val cellSize = min(
        boardSize.width.toFloat() / BubbleShooterEngine.GRID_WIDTH,
        boardSize.height.toFloat() / BubbleShooterEngine.PLAYFIELD_HEIGHT,
    )
    if (cellSize <= 0f) {
        return AimPoint(BubbleShooterEngine.SHOOTER_X, BubbleShooterEngine.SHOOTER_Y)
    }
    val offsetX = (boardSize.width - BubbleShooterEngine.GRID_WIDTH * cellSize) / 2f
    val offsetY = (boardSize.height - BubbleShooterEngine.PLAYFIELD_HEIGHT * cellSize) / 2f
    val worldX = ((position.x - offsetX) / cellSize).coerceIn(0f, BubbleShooterEngine.GRID_WIDTH)
    val worldY = ((position.y - offsetY) / cellSize).coerceIn(0f, BubbleShooterEngine.PLAYFIELD_HEIGHT)
    return AimPoint(worldX, worldY)
}

private fun DrawScope.drawBubbleShooterField(
    state: BubbleShooterUiState,
    scheme: ColorScheme,
    palette: List<Color>,
) {
    val cellSize = min(
        size.width / BubbleShooterEngine.GRID_WIDTH,
        size.height / BubbleShooterEngine.PLAYFIELD_HEIGHT,
    )
    if (cellSize <= 0f) return
    val offsetX = (size.width - BubbleShooterEngine.GRID_WIDTH * cellSize) / 2f
    val offsetY = (size.height - BubbleShooterEngine.PLAYFIELD_HEIGHT * cellSize) / 2f
    fun worldToX(worldX: Float): Float = offsetX + worldX * cellSize
    fun worldToY(worldY: Float): Float = offsetY + worldY * cellSize

    val bubbleRadius = BubbleShooterEngine.BUBBLE_RADIUS * cellSize
    val thinStroke = 1.5.dp.toPx()
    val guideStroke = 2.dp.toPx()
    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))

    fun colorOf(index: Int): Color = palette.getOrElse(index) { scheme.primary }

    fun drawBubble(centerX: Float, centerY: Float, color: Color, radius: Float, alpha: Float = 1f) {
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = radius,
            center = Offset(centerX, centerY),
        )
        // 高光与描边让泡泡更有体积感，同时在深浅主题下都能看清边界。
        drawCircle(
            color = Color.White.copy(alpha = 0.34f * alpha),
            radius = radius * 0.40f,
            center = Offset(centerX - radius * 0.30f, centerY - radius * 0.34f),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.16f * alpha),
            radius = radius,
            center = Offset(centerX, centerY),
            style = Stroke(width = radius * 0.10f),
        )
    }

    // 棋盘底衬
    drawRect(
        color = scheme.surfaceContainerLowest.copy(alpha = 0.55f),
        topLeft = Offset(worldToX(0f), worldToY(0f)),
        size = Size(
            width = BubbleShooterEngine.GRID_WIDTH * cellSize,
            height = BubbleShooterEngine.PLAYFIELD_HEIGHT * cellSize,
        ),
    )

    // 警戒线：泡泡落到该行及以下即本局结束
    drawLine(
        color = scheme.error.copy(alpha = 0.55f),
        start = Offset(
            worldToX(0.4f),
            worldToY(BubbleShooterEngine.DEATH_LINE_Y),
        ),
        end = Offset(
            worldToX(BubbleShooterEngine.GRID_WIDTH - 0.4f),
            worldToY(BubbleShooterEngine.DEATH_LINE_Y),
        ),
        strokeWidth = thinStroke,
        pathEffect = dashEffect,
    )

    // 瞄准辅助线：沿预瞄折线画虚线，并在预计落点画半透明幽灵泡泡
    if (state.aimPreview.size >= 2 && state.projectile == null && !state.isGameOver) {
        val guideColor = scheme.primary.copy(alpha = 0.65f)
        for (index in 0 until state.aimPreview.size - 1) {
            val from = state.aimPreview[index]
            val to = state.aimPreview[index + 1]
            drawLine(
                color = guideColor,
                start = Offset(worldToX(from.x), worldToY(from.y)),
                end = Offset(worldToX(to.x), worldToY(to.y)),
                strokeWidth = guideStroke,
                cap = StrokeCap.Round,
                pathEffect = dashEffect,
            )
        }
        val target = state.aimPreview.last()
        val ghostCenter = Offset(worldToX(target.x), worldToY(target.y))
        val ghostColor = colorOf(state.currentColor)
        drawCircle(
            color = ghostColor.copy(alpha = 0.24f),
            radius = bubbleRadius,
            center = ghostCenter,
        )
        drawCircle(
            color = ghostColor.copy(alpha = 0.85f),
            radius = bubbleRadius,
            center = ghostCenter,
            style = Stroke(width = guideStroke),
        )
    }

    // 棋盘上的泡泡
    for (row in state.rows.indices) {
        val rowColors = state.rows[row]
        for (col in rowColors.indices) {
            val colorIndex = rowColors[col] ?: continue
            drawBubble(
                centerX = worldToX(BubbleShooterEngine.cellCenterX(row, col)),
                centerY = worldToY(BubbleShooterEngine.cellCenterY(row)),
                color = colorOf(colorIndex),
                radius = bubbleRadius,
            )
        }
    }

    // 悬空掉落的泡泡：加速下坠并逐渐透明消失，动画结束前不会立即弹出结算。
    state.fallingBubbles.forEach { bubble ->
        val progress = bubble.progress.coerceIn(0f, 1f)
        val startX = BubbleShooterEngine.cellCenterX(bubble.row, bubble.col)
        val startY = BubbleShooterEngine.cellCenterY(bubble.row)
        val fallDistance = 2f * progress + 8f * progress * progress
        drawBubble(
            centerX = worldToX(startX),
            centerY = worldToY(startY + fallDistance),
            color = colorOf(bubble.color),
            radius = bubbleRadius * (1f - 0.22f * progress),
            alpha = (1f - progress).coerceIn(0f, 1f),
        )
    }

    // 飞行中的泡泡
    state.projectile?.let { projectile ->
        drawBubble(
            centerX = worldToX(projectile.x),
            centerY = worldToY(projectile.y),
            color = colorOf(projectile.color),
            radius = bubbleRadius,
        )
    }

    // 发射器底座与当前泡泡
    val shooterX = worldToX(BubbleShooterEngine.SHOOTER_X)
    val shooterY = worldToY(BubbleShooterEngine.SHOOTER_Y)
    val mountRadius = bubbleRadius * 1.38f
    drawCircle(
        color = scheme.surfaceContainerHighest,
        radius = mountRadius,
        center = Offset(shooterX, shooterY),
    )
    drawCircle(
        color = scheme.outlineVariant.copy(alpha = 0.75f),
        radius = mountRadius,
        center = Offset(shooterX, shooterY),
        style = Stroke(width = thinStroke),
    )
    if (state.projectile == null && !state.isGameOver) {
        drawBubble(shooterX, shooterY, colorOf(state.currentColor), bubbleRadius)
    }

    // 右下角的下一颗预告
    val nextX = worldToX(BubbleShooterEngine.GRID_WIDTH - 2.4f)
    val nextY = worldToY(BubbleShooterEngine.SHOOTER_Y)
    drawCircle(
        color = scheme.surfaceContainerHighest,
        radius = mountRadius,
        center = Offset(nextX, nextY),
    )
    drawCircle(
        color = scheme.outlineVariant.copy(alpha = 0.75f),
        radius = mountRadius,
        center = Offset(nextX, nextY),
        style = Stroke(width = thinStroke),
    )
    drawBubble(nextX, nextY, colorOf(state.nextColor), bubbleRadius * 0.86f)
}
