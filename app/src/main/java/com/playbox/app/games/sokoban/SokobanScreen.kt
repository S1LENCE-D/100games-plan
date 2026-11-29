package com.playbox.app.games.sokoban

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.feedback.FeedbackController
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameBoardFrame
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameSaveChoiceDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem
import kotlin.math.abs

@Composable
fun SokobanRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: SokobanViewModel = viewModel(
        factory = SokobanViewModel.factory(container.gameStatsRepository, container.gameSaveRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when {
        !state.hasStarted -> "准备开始"
        state.isSolved -> if (state.isFinalCampaignLevel) "主线完成 · 可继续挑战" else "过关！"
        state.hasStuckBox -> "有箱子卡在角落，可撤回或重开本关"
        else -> "把 ${state.targets.size} 个箱子推到目标点"
    }

    GameScaffold(
        gameName = "推箱子",
        score = state.totalScore,
        bestScore = bestScore,
        scoreLabel = "累计得分",
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.showResult) {
                showExitConfirmation = true
            } else {
                onExit()
            }
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("关卡", state.levelLabel),
            GameStatusItem("步数", "${state.moves}"),
            GameStatusItem("进度", state.progressLabel),
        ),
        onHelpRequest = { showHelp = true },
        onSaveRequest = if (state.hasStarted && !state.isSolved) viewModel::saveGame else null,
    ) {
        GameContentContainer {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val landscape = maxWidth > maxHeight
                val boardWidth = if (landscape) {
                    minOf(maxHeight - 92.dp, maxWidth * 0.56f, 620.dp).coerceAtLeast(220.dp)
                } else {
                    minOf(maxWidth, (maxHeight - 245.dp) * state.width / state.height, 620.dp)
                        .coerceAtLeast(220.dp)
                }
                val boardHeight = boardWidth * state.height / state.width
                val sideWidth = (maxWidth * 0.34f).coerceAtLeast(220.dp)

                if (landscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SokobanBoardArea(
                            state = state,
                            viewModel = viewModel,
                            width = boardWidth,
                            height = boardHeight,
                            statusText = statusText,
                            modifier = Modifier.weight(1f),
                        )
                        SokobanSidePanel(
                            state = state,
                            viewModel = viewModel,
                            statusText = statusText,
                            modifier = Modifier.width(sideWidth),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SokobanBoardArea(
                            state = state,
                            viewModel = viewModel,
                            width = boardWidth,
                            height = boardHeight,
                            statusText = statusText,
                        )
                        Spacer(Modifier.height(14.dp))
                        SokobanControls(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (state.showSaveChoice) {
        GameSaveChoiceDialog(
            gameName = "推箱子",
            onResume = viewModel::resumeSavedGame,
            onNewGame = viewModel::startNewGameFromSave,
            onExit = onExit,
        )
    } else if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "推箱子",
            description = "把箱子推到目标点，全部箱子到位即可过关。",
            onStart = viewModel::startGame,
            onDismissRequest = onExit,
            startLabel = "开始推箱子",
            showTutorial = tutorialSeen != true,
        ) {
            Text(
                text = "滑动屏幕或使用方向键移动；只能推，不能拉。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showHelp) {
        GameReadyOverlay(
            title = "玩法说明",
            description = "推箱子 · 第 ${state.levelIndex + 1} 关\n\n1. 滑动或使用方向键移动。\n2. 只能推动箱子，不能拉。\n3. 所有箱子进入目标点即过关。\n4. 可撤回一步或重开本关。",
            onStart = { showHelp = false },
            onDismissRequest = { showHelp = false },
            startLabel = "知道了",
            showTutorial = false,
        )
    }

    if (state.showResult) {
        GameResultDialog(
            gameName = "推箱子",
            score = state.totalScore,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::restartLevel,
            onExit = onExit,
            scoreLabel = "累计得分",
            details = listOf(
                if (state.isFinalCampaignLevel) {
                    "12 关主线完成，接下来是自动生成关卡"
                } else {
                    "第 ${state.levelIndex + 1} 关完成"
                },
                "本关得分 ${state.lastLevelScore}",
                "步数 ${state.moves} · 推动 ${state.pushes} 次",
            ),
            extraActionLabel = if (state.isFinalCampaignLevel) "进入无尽" else "下一关",
            onExtraAction = viewModel::nextLevel,
            replayLabel = "重玩本关",
        )
    }

    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            onConfirm = {
                showExitConfirmation = false
                viewModel.saveAndExit(onExit)
            },
            onDismiss = { showExitConfirmation = false },
            autoSave = true,
        )
    }
}

@Composable
private fun SokobanBoardArea(
    state: SokobanUiState,
    viewModel: SokobanViewModel,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    statusText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        GameBoardFrame(
            modifier = Modifier.width(width).height(height),
            contentPadding = 0.dp,
            clipContent = true,
        ) {
            SokobanBoard(
                state = state,
                onMove = viewModel::move,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SokobanBoard(
    state: SokobanUiState,
    onMove: (SokobanDirection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var dragX by remember { mutableStateOf(0f) }
    var dragY by remember { mutableStateOf(0f) }
    val enabled = state.hasStarted && !state.showResult && !state.isSolved

    Canvas(
        modifier = modifier.pointerInput(state.levelIndex, enabled) {
            if (!enabled) return@pointerInput
            detectDragGestures(
                onDragStart = {
                    dragX = 0f
                    dragY = 0f
                },
                onDrag = { change, amount ->
                    change.consume()
                    dragX += amount.x
                    dragY += amount.y
                },
                onDragEnd = {
                    if (abs(dragX) < 18f && abs(dragY) < 18f) return@detectDragGestures
                    if (abs(dragX) > abs(dragY)) {
                        onMove(if (dragX > 0) SokobanDirection.RIGHT else SokobanDirection.LEFT)
                    } else {
                        onMove(if (dragY > 0) SokobanDirection.DOWN else SokobanDirection.UP)
                    }
                },
            )
        },
    ) {
        if (state.width <= 0 || state.height <= 0) return@Canvas
        val cell = minOf(size.width / state.width, size.height / state.height)
        val left = (size.width - cell * state.width) / 2f
        val top = (size.height - cell * state.height) / 2f
        val wallColor = colors.surfaceVariant
        val floorColor = colors.surfaceContainerLowest
        val targetColor = colors.tertiary
        val boxColor = colors.secondaryContainer
        val boxEdge = colors.secondary
        val playerColor = colors.primary
        val inset = cell * 0.12f

        drawRect(color = floorColor, topLeft = Offset(left, top), size = Size(cell * state.width, cell * state.height))
        for (index in 0 until state.width * state.height) {
            val row = index / state.width
            val column = index % state.width
            val x = left + column * cell
            val y = top + row * cell
            if (index in state.walls) {
                drawRoundRect(
                    color = wallColor,
                    topLeft = Offset(x + 1f, y + 1f),
                    size = Size(cell - 2f, cell - 2f),
                    cornerRadius = CornerRadius(cell * 0.16f, cell * 0.16f),
                )
                drawLine(
                    color = colors.outlineVariant.copy(alpha = 0.5f),
                    start = Offset(x + cell * 0.2f, y + cell * 0.2f),
                    end = Offset(x + cell * 0.8f, y + cell * 0.8f),
                    strokeWidth = cell * 0.04f,
                )
            } else {
                drawRoundRect(
                    color = floorColor,
                    topLeft = Offset(x + 1f, y + 1f),
                    size = Size(cell - 2f, cell - 2f),
                    cornerRadius = CornerRadius(cell * 0.14f, cell * 0.14f),
                )
                if (index in state.targets) {
                    drawCircle(
                        color = targetColor.copy(alpha = 0.8f),
                        radius = cell * 0.20f,
                        center = Offset(x + cell / 2f, y + cell / 2f),
                        style = Stroke(width = cell * 0.06f),
                    )
                    drawCircle(
                        color = targetColor.copy(alpha = 0.18f),
                        radius = cell * 0.14f,
                        center = Offset(x + cell / 2f, y + cell / 2f),
                    )
                }
            }
        }

        for (box in state.boxes) {
            val row = box / state.width
            val column = box % state.width
            val x = left + column * cell
            val y = top + row * cell
            drawRoundRect(
                color = boxColor,
                topLeft = Offset(x + inset, y + inset),
                size = Size(cell - inset * 2, cell - inset * 2),
                cornerRadius = CornerRadius(cell * 0.16f, cell * 0.16f),
            )
            drawRoundRect(
                color = boxEdge,
                topLeft = Offset(x + inset, y + inset),
                size = Size(cell - inset * 2, cell - inset * 2),
                cornerRadius = CornerRadius(cell * 0.16f, cell * 0.16f),
                style = Stroke(width = cell * 0.055f),
            )
            drawLine(
                color = boxEdge.copy(alpha = 0.8f),
                start = Offset(x + inset * 2.2f, y + cell / 2f),
                end = Offset(x + cell - inset * 2.2f, y + cell / 2f),
                strokeWidth = cell * 0.05f,
            )
            drawLine(
                color = boxEdge.copy(alpha = 0.8f),
                start = Offset(x + cell / 2f, y + inset * 2.2f),
                end = Offset(x + cell / 2f, y + cell - inset * 2.2f),
                strokeWidth = cell * 0.05f,
            )
        }

        val playerRow = state.player / state.width
        val playerColumn = state.player % state.width
        val playerX = left + playerColumn * cell
        val playerY = top + playerRow * cell
        drawCircle(
            color = playerColor.copy(alpha = 0.18f),
            radius = cell * 0.34f,
            center = Offset(playerX + cell / 2f, playerY + cell / 2f),
        )
        drawCircle(
            color = playerColor,
            radius = cell * 0.27f,
            center = Offset(playerX + cell / 2f, playerY + cell / 2f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = cell * 0.055f,
            center = Offset(playerX + cell * 0.40f, playerY + cell * 0.44f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = cell * 0.055f,
            center = Offset(playerX + cell * 0.60f, playerY + cell * 0.44f),
        )
    }
}

@Composable
private fun SokobanControls(
    state: SokobanUiState,
    viewModel: SokobanViewModel,
) {
    val enabled = state.hasStarted && !state.showResult && !state.isSolved
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalButton(
            onClick = { FeedbackController.tap(); viewModel.move(SokobanDirection.UP) },
            enabled = enabled,
            modifier = Modifier.size(56.dp),
        ) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "向上")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { FeedbackController.tap(); viewModel.move(SokobanDirection.LEFT) },
                enabled = enabled,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "向左")
            }
            FilledTonalButton(
                onClick = { FeedbackController.tap(); viewModel.move(SokobanDirection.DOWN) },
                enabled = enabled,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "向下")
            }
            FilledTonalButton(
                onClick = { FeedbackController.tap(); viewModel.move(SokobanDirection.RIGHT) },
                enabled = enabled,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "向右")
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(onClick = { FeedbackController.tap(); viewModel.undo() }) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("撤回")
            }
            FilledTonalButton(onClick = { FeedbackController.tap(); viewModel.restartLevel() }) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("重开")
            }
        }
    }
}

@Composable
private fun SokobanSidePanel(
    state: SokobanUiState,
    viewModel: SokobanViewModel,
    statusText: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = state.levelName,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Stat("步数", "${state.moves}")
                Stat("推动", "${state.pushes}")
                Stat("箱子", state.progressLabel)
            }
            Spacer(Modifier.height(14.dp))
            SokobanControls(state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
