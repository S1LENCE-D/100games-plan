package com.playbox.app.games.down100

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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

private val Down100HelpLines = listOf(
    "按住棋盘左右拖动，控制角色移动并落到下一层平台；平台会持续向上滚动。",
    "平台有普通、传送带、弹跳、脆弱和尖刺等类型；脆弱平台踩到会碎裂，尖刺平台踩到即失败。",
    "掉出屏幕底部、被平台顶到天花板或踩到尖刺都会结束本局；到达第 100 层即通关。",
    "每下降一层得 1 分；下得越深，平台生成越快、间距越窄。",
)

@Composable
fun Down100RouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: Down100ViewModel = viewModel(
        factory = Down100ViewModel.factory(container.gameStatsRepository),
    )
    Down100Screen(viewModel = viewModel, onExit = onExit)
}

@Composable
fun Down100Screen(
    viewModel: Down100ViewModel,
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
        gameName = "是男人就下100层",
        score = uiState.floors,
        bestScore = bestScore,
        canPause = uiState.hasStarted && !uiState.isGameOver,
        isPaused = uiState.isPaused,
        onBackRequest = requestBack,
        onTogglePause = viewModel::togglePause,
        scoreLabel = "层数",
        bestScoreLabel = "最高层",
        extraStats = listOf(
            GameStatusItem(label = "目标", value = "${Down100Engine.TARGET_FLOORS} 层"),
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
                val boardHeight = minOf(maxHeight * 0.94f, maxWidth * (Down100Engine.WORLD_HEIGHT / Down100Engine.WORLD_WIDTH))
                val boardWidth = boardHeight * (Down100Engine.WORLD_WIDTH / Down100Engine.WORLD_HEIGHT)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "按住棋盘左右拖动 · 落到下一层平台",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(AppSpacing.sm))
                    GameBoardFrame(
                        modifier = Modifier.size(width = boardWidth, height = boardHeight),
                        contentPadding = AppSpacing.xs,
                    ) {
                        Down100Board(
                            state = uiState,
                            onDragTo = viewModel::dragTo,
                            onDragEnd = viewModel::endDrag,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (!uiState.hasStarted) {
            GameReadyOverlay(
                showTutorial = tutorialSeen == false,
                title = "是男人就下100层",
                description = "控制角色不断向下落到新平台，躲开尖刺和碎裂平台，挑战第 100 层。",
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
        GameHelpSheet("是男人就下100层", Down100HelpLines, onDismiss = { showHelp = false })
    }
    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            onConfirm = onExit,
            onDismiss = { showExitConfirmation = false },
        )
    }
    if (uiState.showResult) {
        GameResultDialog(
            gameName = "是男人就下100层",
            score = uiState.floors,
            bestScore = bestScore,
            isNewRecord = uiState.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            scoreLabel = "下降层数",
            scoreSuffix = " 层",
            details = listOf(
                if (uiState.isWin) "成功到达第 ${Down100Engine.TARGET_FLOORS} 层！"
                else "止步第 ${uiState.floors} 层（${deathReasonText(uiState.deathReason)}）",
                "本机最高层：$bestScore 层",
            ),
            replayLabel = "再下一次",
        )
    }
}

private fun deathReasonText(reason: Down100DeathReason): String = when (reason) {
    Down100DeathReason.NONE -> "已结束"
    Down100DeathReason.FELL -> "掉出屏幕"
    Down100DeathReason.CRUSHED -> "被平台顶到天花板"
    Down100DeathReason.SPIKE -> "踩到尖刺"
}

@Composable
private fun Down100Board(
    state: Down100UiState,
    onDragTo: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val surface = scheme.surface
    val surfaceVariant = scheme.surfaceVariant
    val primary = scheme.primary
    val onPrimary = scheme.onPrimary
    val primaryContainer = scheme.primaryContainer
    val secondaryContainer = scheme.secondaryContainer
    val tertiaryContainer = scheme.tertiaryContainer
    val error = scheme.error
    val errorContainer = scheme.errorContainer
    val onSurfaceVariant = scheme.onSurfaceVariant

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { offset ->
                    if (size.width > 0) onDragTo((offset.x / size.width) * Down100Engine.WORLD_WIDTH)
                },
                onDrag = { change, _ ->
                    change.consume()
                    if (size.width > 0) onDragTo((change.position.x / size.width) * Down100Engine.WORLD_WIDTH)
                },
                onDragEnd = { onDragEnd() },
                onDragCancel = { onDragEnd() },
            )
        },
    ) {
        val scale = size.width / Down100Engine.WORLD_WIDTH
        fun sx(x: Float): Float = x * scale
        fun sy(y: Float): Float = y * scale

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(surface, surfaceVariant.copy(alpha = 0.35f), surface),
            ),
        )

        // 两侧井壁与顶部天花板。
        drawLine(
            color = onSurfaceVariant.copy(alpha = 0.28f),
            start = Offset(sx(1f), 0f),
            end = Offset(sx(1f), size.height),
            strokeWidth = 2f,
        )
        drawLine(
            color = onSurfaceVariant.copy(alpha = 0.28f),
            start = Offset(sx(Down100Engine.WORLD_WIDTH - 1f), 0f),
            end = Offset(sx(Down100Engine.WORLD_WIDTH - 1f), size.height),
            strokeWidth = 2f,
        )
        drawRect(
            color = onSurfaceVariant.copy(alpha = 0.18f),
            topLeft = Offset.Zero,
            size = Size(size.width, sy(4f)),
        )

        state.platforms.forEach { platform ->
            val left = sx(platform.x)
            val top = sy(platform.y)
            val width = sx(platform.width)
            val height = maxOf(sy(Down100Engine.PLATFORM_HEIGHT), 3f)
            val alpha = if (platform.broken) 0.32f else 1f
            val platformColor = when (platform.type) {
                Down100PlatformType.NORMAL -> primaryContainer
                Down100PlatformType.CONVEYOR_LEFT,
                Down100PlatformType.CONVEYOR_RIGHT -> secondaryContainer
                Down100PlatformType.BOUNCE -> tertiaryContainer
                Down100PlatformType.FRAGILE -> errorContainer
                Down100PlatformType.SPIKE -> error
            }.copy(alpha = alpha)

            drawRoundRect(
                color = platformColor,
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(3f * scale, 3f * scale),
            )

            if (platform.type == Down100PlatformType.SPIKE) {
                // 尖刺平台：在上沿画出三角尖刺，提醒这是危险平台。
                val spikeCount = 3
                val spikePath = Path()
                val spikeWidth = width / spikeCount
                for (index in 0 until spikeCount) {
                    val x0 = left + index * spikeWidth
                    spikePath.moveTo(x0, top)
                    spikePath.lineTo(x0 + spikeWidth * 0.5f, top - height * 0.65f)
                    spikePath.lineTo(x0 + spikeWidth, top)
                    spikePath.close()
                }
                drawPath(spikePath, color = error.copy(alpha = alpha))
            } else if (platform.type == Down100PlatformType.CONVEYOR_LEFT ||
                platform.type == Down100PlatformType.CONVEYOR_RIGHT
            ) {
                val direction = if (platform.type == Down100PlatformType.CONVEYOR_LEFT) -1f else 1f
                val centerY = top + height * 0.5f
                for (index in 0..2) {
                    val cx = left + width * (0.25f + index * 0.25f)
                    drawLine(
                        color = onSurfaceVariant.copy(alpha = 0.65f),
                        start = Offset(cx - direction * 3f * scale, centerY),
                        end = Offset(cx + direction * 3f * scale, centerY),
                        strokeWidth = 1.5f * scale,
                        cap = StrokeCap.Round,
                    )
                }
            } else if (platform.type == Down100PlatformType.BOUNCE) {
                drawCircle(
                    color = scheme.tertiary.copy(alpha = 0.55f * alpha),
                    radius = height * 0.55f,
                    center = Offset(left + width * 0.5f, top + height * 0.5f),
                )
            } else if (platform.type == Down100PlatformType.FRAGILE) {
                drawLine(
                    color = onSurfaceVariant.copy(alpha = 0.5f),
                    start = Offset(left + width * 0.35f, top),
                    end = Offset(left + width * 0.5f, top + height),
                    strokeWidth = 1f,
                )
                drawLine(
                    color = onSurfaceVariant.copy(alpha = 0.5f),
                    start = Offset(left + width * 0.65f, top),
                    end = Offset(left + width * 0.5f, top + height),
                    strokeWidth = 1f,
                )
            }
        }

        // 玩家：圆角身体 + 头部与眼睛，脚底位置为 playerY。
        val playerWidth = sx(Down100Engine.PLAYER_WIDTH)
        val playerHeight = sy(Down100Engine.PLAYER_HEIGHT)
        val playerLeft = sx(state.playerX) - playerWidth * 0.5f
        val playerTop = sy(state.playerY) - playerHeight
        val bodyRadius = CornerRadius(playerWidth * 0.32f, playerWidth * 0.32f)
        drawRoundRect(
            color = primary,
            topLeft = Offset(playerLeft, playerTop),
            size = Size(playerWidth, playerHeight),
            cornerRadius = bodyRadius,
        )
        val headRadius = playerWidth * 0.36f
        drawCircle(
            color = primary,
            radius = headRadius,
            center = Offset(sx(state.playerX), playerTop + playerHeight * 0.36f),
        )
        drawCircle(
            color = onPrimary,
            radius = headRadius * 0.62f,
            center = Offset(sx(state.playerX), playerTop + playerHeight * 0.36f),
        )
        drawCircle(
            color = primary,
            radius = headRadius * 0.16f,
            center = Offset(sx(state.playerX) - headRadius * 0.26f, playerTop + playerHeight * 0.34f),
        )
        drawCircle(
            color = primary,
            radius = headRadius * 0.16f,
            center = Offset(sx(state.playerX) + headRadius * 0.26f, playerTop + playerHeight * 0.34f),
        )

        if (!state.isGrounded && state.hasStarted) {
            drawRoundRect(
                color = primary.copy(alpha = 0.28f),
                topLeft = Offset(playerLeft - 2f, playerTop + playerHeight + 2f),
                size = Size(playerWidth + 4f, 3f * scale),
                cornerRadius = CornerRadius(1.5f * scale, 1.5f * scale),
            )
        }

        // 底部危险区提醒。
        drawRect(
            color = error.copy(alpha = 0.06f),
            topLeft = Offset(0f, size.height * 0.92f),
            size = Size(size.width, size.height * 0.08f),
        )
        drawLine(
            color = error.copy(alpha = 0.3f),
            start = Offset(0f, size.height * 0.92f),
            end = Offset(size.width, size.height * 0.92f),
            strokeWidth = 1.5f,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )
    }
}
