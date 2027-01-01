package com.playbox.app.games.pinball

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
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
import kotlin.math.min

private val PinballHelpLines = listOf(
    "按住棋盘左半边或右半边，控制左右挡板。",
    "小球撞击三个缓冲柱会得分，每个缓冲柱分值不同。",
    "击中桌面中部的三个目标会点亮它们；一轮全部点亮可提升倍率，最高 ×5，并首次奖励一条额外球。",
    "每局三条球，小球从底部漏出会失去一条球。",
    "挡板尽量向上弹球，利用倍率争取更高分。",
)

@Composable
fun PinballRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: PinballViewModel = viewModel(
        factory = PinballViewModel.factory(container.gameStatsRepository),
    )
    PinballScreen(viewModel = viewModel, onExit = onExit)
}

@Composable
fun PinballScreen(
    viewModel: PinballViewModel,
    onExit: () -> Unit,
) {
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

    GameScaffold(
        gameName = "弹球",
        score = uiState.score,
        bestScore = bestScore,
        canPause = uiState.hasStarted && !uiState.isGameOver,
        isPaused = uiState.isPaused,
        onBackRequest = requestBack,
        onTogglePause = viewModel::togglePause,
        extraStats = listOf(
            GameStatusItem(label = "剩余球", value = uiState.ballsLeft.toString()),
            GameStatusItem(
                label = "目标 · 倍率",
                value = "${uiState.targets.count { it.lit }}/${uiState.targets.size} · ×${uiState.multiplier}",
            ),
        ),
        onHelpRequest = {
            if (uiState.hasStarted && !uiState.isGameOver && !uiState.isPaused) {
                viewModel.togglePause()
            }
            showHelp = true
        },
    ) {
        GameContentContainer {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val boardHeight = minOf(maxHeight * 0.94f, maxWidth * 1.6f)
                val boardWidth = boardHeight * (PinballEngine.WORLD_WIDTH / PinballEngine.WORLD_HEIGHT)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "按住左 / 右半边 · 控制挡板",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(AppSpacing.sm))
                    GameBoardFrame(
                        modifier = Modifier.size(width = boardWidth, height = boardHeight),
                        contentPadding = AppSpacing.xs,
                    ) {
                        PinballBoard(
                            state = uiState,
                            onFlippers = viewModel::setFlippers,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (!uiState.hasStarted) {
            GameReadyOverlay(
                showTutorial = tutorialSeen == false,
                title = "弹球",
                description = "按住棋盘左半边或右半边控制挡板，点亮三个目标可提升倍率，集齐一轮还会奖励额外球。每局三条球，漏球会失去一条。",
                onStart = {
                    viewModel.markTutorialSeen()
                    viewModel.startGame()
                },
                onDismissRequest = onExit,
            )
        }

        GamePauseOverlay(
            visible = uiState.hasStarted && uiState.isPaused && !uiState.isGameOver && !showHelp && !showExitConfirmation,
            onResume = viewModel::togglePause,
            onRestart = viewModel::restart,
            onExitRequest = { showExitConfirmation = true },
            onHelpRequest = { showHelp = true },
        )
    }

    if (showHelp) {
        GameHelpSheet("弹球", PinballHelpLines, onDismiss = { showHelp = false })
    }
    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            onConfirm = onExit,
            onDismiss = { showExitConfirmation = false },
        )
    }
    if (uiState.showResult) {
        GameResultDialog(
            gameName = "弹球",
            score = uiState.score,
            bestScore = bestScore,
            isNewRecord = uiState.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
        )
    }
}

@Composable
private fun PinballBoard(
    state: PinballUiState,
    onFlippers: (Boolean, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val backdrop = scheme.surfaceContainerLow
    val wallColor = scheme.outline
    val bumperFill = scheme.primaryContainer
    val bumperRim = scheme.primary
    val bumperCenter = scheme.primary
    val ballColor = scheme.tertiary
    val ballShine = scheme.onTertiary
    val flipperRest = scheme.primary
    val flipperActive = scheme.tertiary
    val pivotColor = scheme.onPrimaryContainer
    val targetUnlit = scheme.outline
    val targetLit = scheme.tertiary

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = { offset ->
                    val left = offset.x < size.width / 2f
                    onFlippers(left, !left)
                    tryAwaitRelease()
                    onFlippers(false, false)
                },
            )
        },
    ) {
        val scale = min(size.width / PinballEngine.WORLD_WIDTH, size.height / PinballEngine.WORLD_HEIGHT)
        val offsetX = (size.width - PinballEngine.WORLD_WIDTH * scale) / 2f
        val offsetY = (size.height - PinballEngine.WORLD_HEIGHT * scale) / 2f

        fun x(value: Float): Float = offsetX + value * scale
        fun y(value: Float): Float = offsetY + value * scale

        drawRect(color = backdrop)

        // 桌面边界：左右与顶部墙，底部留出漏球口。
        val wallWidth = 1.6f * scale
        drawLine(wallColor, Offset(x(PinballEngine.WALL_X), y(0f)), Offset(x(PinballEngine.WALL_X), y(PinballEngine.WORLD_HEIGHT)), strokeWidth = wallWidth)
        drawLine(
            wallColor,
            Offset(x(PinballEngine.WORLD_WIDTH - PinballEngine.WALL_X), y(0f)),
            Offset(x(PinballEngine.WORLD_WIDTH - PinballEngine.WALL_X), y(PinballEngine.WORLD_HEIGHT)),
            strokeWidth = wallWidth,
        )
        drawLine(wallColor, Offset(x(0f), y(PinballEngine.WALL_X)), Offset(x(PinballEngine.WORLD_WIDTH), y(PinballEngine.WALL_X)), strokeWidth = wallWidth)
        drawLine(wallColor, Offset(x(0f), y(PinballEngine.WORLD_HEIGHT - PinballEngine.WALL_X)), Offset(x(36f), y(PinballEngine.WORLD_HEIGHT - PinballEngine.WALL_X)), strokeWidth = wallWidth)
        drawLine(
            wallColor,
            Offset(x(64f), y(PinballEngine.WORLD_HEIGHT - PinballEngine.WALL_X)),
            Offset(x(PinballEngine.WORLD_WIDTH), y(PinballEngine.WORLD_HEIGHT - PinballEngine.WALL_X)),
            strokeWidth = wallWidth,
        )

        state.bumpers.forEach { bumper ->
            val center = Offset(x(bumper.x), y(bumper.y))
            drawCircle(bumperFill, radius = bumper.radius * scale, center = center)
            drawCircle(
                bumperRim,
                radius = bumper.radius * scale,
                center = center,
                style = Stroke(width = 1.8f * scale),
            )
            drawCircle(bumperCenter, radius = bumper.radius * 0.32f * scale, center = center)
        }

        state.targets.forEach { target ->
            val center = Offset(x(target.x), y(target.y))
            if (target.lit) {
                drawCircle(
                    color = targetLit.copy(alpha = 0.24f),
                    radius = target.radius * 1.55f * scale,
                    center = center,
                )
            }
            drawCircle(
                color = if (target.lit) targetLit else scheme.surfaceContainerHigh,
                radius = target.radius * scale,
                center = center,
            )
            drawCircle(
                color = if (target.lit) targetLit else targetUnlit,
                radius = target.radius * scale,
                center = center,
                style = Stroke(width = 1.8f * scale),
            )
            drawCircle(
                color = if (target.lit) scheme.onTertiary else targetUnlit,
                radius = target.radius * 0.34f * scale,
                center = center,
            )
        }

        fun drawFlipper(segment: PinballSegment, active: Boolean) {
            val color = if (active) flipperActive else flipperRest
            val start = Offset(x(segment.pivotX), y(segment.pivotY))
            val end = Offset(x(segment.tipX), y(segment.tipY))
            drawLine(color, start, end, strokeWidth = 4.8f * scale, cap = StrokeCap.Round)
            drawCircle(pivotColor, radius = 2.7f * scale, center = start)
        }
        drawFlipper(state.leftFlipper, state.leftFlipperActive)
        drawFlipper(state.rightFlipper, state.rightFlipperActive)

        val ballCenter = Offset(x(state.ball.x), y(state.ball.y))
        drawCircle(ballColor, radius = PinballEngine.BALL_RADIUS * scale, center = ballCenter)
        drawCircle(
            ballShine,
            radius = PinballEngine.BALL_RADIUS * 0.35f * scale,
            center = Offset(ballCenter.x - PinballEngine.BALL_RADIUS * 0.3f * scale, ballCenter.y - PinballEngine.BALL_RADIUS * 0.3f * scale),
        )
    }
}
