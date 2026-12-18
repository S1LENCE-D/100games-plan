package com.playbox.app.games.connectfour

import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.ui.theme.GameColors
import com.playbox.app.ui.theme.AppMotion
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameBoardFrame
import com.playbox.app.ui.components.game.GameButtonContent
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameSaveChoiceDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameSegmentedOptions
import com.playbox.app.ui.components.game.GameStatusItem
import kotlin.math.min

private val ConnectFourHelp = listOf(
    "7×6 竖立棋盘，红方先手；点击任意一列，棋子会落到该列最底部。",
    "横、竖、斜任意方向先连成四子即获胜；棋盘填满仍无人连成四子时平局。",
    "支持人机对战与双人同屏；人机模式可以选择先手或后手。",
    "棋子落下后不能移动，落子前先观察对手的连线与封堵点。",
)

@Composable
fun ConnectFourRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: ConnectFourViewModel = viewModel(
        factory = ConnectFourViewModel.factory(container.gameStatsRepository, container.gameSaveRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when {
        !state.hasStarted -> "准备开始"
        state.isGameOver -> state.winnerLabel
        state.mode == ConnectFourMode.AI && state.isAiThinking -> "AI 思考中…"
        state.mode == ConnectFourMode.AI && state.humanTurn -> "轮到你落子"
        state.mode == ConnectFourMode.AI -> "AI 回合"
        else -> "${state.currentPlayerLabel}回合"
    }

    GameScaffold(
        gameName = "四子棋",
        score = state.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.showResult) showExitConfirmation = true else onExit()
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("状态", statusText),
            GameStatusItem("手数", state.moveCount.toString()),
        ),
        onHelpRequest = { showHelp = true },
        onSaveRequest = if (state.hasStarted && !state.isGameOver && !state.isAiThinking) {
            viewModel::saveGame
        } else {
            null
        },
    ) {
        GameContentContainer {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val landscape = maxWidth > maxHeight
                val boardWidth = if (landscape) {
                    minOf(maxWidth * 0.54f, maxHeight - 72.dp, 620.dp)
                } else {
                    minOf(maxWidth, maxHeight - 250.dp, 620.dp).coerceAtLeast(260.dp)
                }
                val boardHeight = boardWidth * 6f / 7f
                val sideWidth = (maxWidth * 0.34f).coerceAtLeast(220.dp)
                if (landscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BoardArea(
                            state = state,
                            viewModel = viewModel,
                            width = boardWidth,
                            height = boardHeight,
                            modifier = Modifier.weight(1f),
                        )
                        ConnectFourSidePanel(
                            state = state,
                            viewModel = viewModel,
                            modifier = Modifier.width(sideWidth),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BoardArea(
                            state = state,
                            viewModel = viewModel,
                            width = boardWidth,
                            height = boardHeight,
                        )
                        Spacer(Modifier.height(16.dp))
                        ConnectFourControls(state = state, viewModel = viewModel)
                    }
                }
            }
        }

        if (!state.hasStarted && !state.showSaveChoice) {
            GameReadyOverlay(
                showTutorial = tutorialSeen == false,
                title = "四子棋",
                description = "7×6 竖立棋盘，红方先手。挑战 AI，或与身边的人轮流落子。",
                onStart = {
                    viewModel.markTutorialSeen()
                    viewModel.startGame()
                },
                onDismissRequest = onExit,
            ) {
                GameSegmentedOptions(
                    options = ConnectFourMode.entries,
                    selected = state.mode,
                    label = {
                        when (it) {
                            ConnectFourMode.AI -> "人机对战"
                            ConnectFourMode.LOCAL -> "双人同屏"
                        }
                    },
                    onSelect = viewModel::selectMode,
                )
                if (state.mode == ConnectFourMode.AI) {
                    GameSegmentedOptions(
                        options = listOf(CONNECT_FOUR_RED, CONNECT_FOUR_YELLOW),
                        selected = state.humanPlayer,
                        label = { if (it == CONNECT_FOUR_RED) "执红先手" else "执黄后手" },
                        onSelect = viewModel::selectHumanPlayer,
                    )
                }
            }
        }
    }

    if (showHelp) GameHelpSheet("四子棋", ConnectFourHelp, onDismiss = { showHelp = false })
    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            autoSave = true,
            onConfirm = {
                showExitConfirmation = false
                viewModel.saveAndExit(onExit)
            },
            onDismiss = { showExitConfirmation = false },
        )
    }
    if (state.showSaveChoice) {
        GameSaveChoiceDialog(
            gameName = "四子棋",
            onResume = viewModel::resumeSavedGame,
            onNewGame = viewModel::startNewGameFromSave,
            onExit = onExit,
        )
    }
    if (state.showResult) {
        val title = when {
            state.isDraw -> "平局"
            state.mode == ConnectFourMode.AI && state.winner == state.humanPlayer -> "你赢了"
            state.mode == ConnectFourMode.AI -> "AI 获胜"
            else -> state.winnerLabel
        }
        GameResultDialog(
            gameName = "四子棋",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            details = listOf(
                title,
                "共 ${state.moveCount} 手",
                if (state.mode == ConnectFourMode.AI) {
                    "人机对战 · 你执${if (state.humanPlayer == CONNECT_FOUR_RED) "红" else "黄"}"
                } else {
                    "双人同屏"
                },
            ),
        )
    }
}

@Composable
private fun BoardArea(
    state: ConnectFourUiState,
    viewModel: ConnectFourViewModel,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = when {
                state.mode == ConnectFourMode.AI -> "人机对战 · 你执${if (state.humanPlayer == CONNECT_FOUR_RED) "红" else "黄"}"
                else -> "双人同屏 · 红方先手"
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        GameBoardFrame(
            modifier = Modifier
                .width(width)
                .height(height),
            contentPadding = 0.dp,
            clipContent = true,
        ) {
            ConnectFourBoard(
                state = state,
                onColumnTap = viewModel::drop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ConnectFourControls(
    state: ConnectFourUiState,
    viewModel: ConnectFourViewModel,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppButton(
            variant = AppButtonVariant.Secondary,
            onClick = viewModel::undo,
            enabled = state.moveCount > 0 && !state.isAiThinking && !state.isGameOver && !state.showResult,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
        ) {
            GameButtonContent(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "悔棋")
        }
        AppButton(
            variant = AppButtonVariant.Tonal,
            onClick = viewModel::restart,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
        ) {
            GameButtonContent(Icons.Filled.Refresh, "重新开局")
        }
    }
}

@Composable
private fun ConnectFourSidePanel(
    state: ConnectFourUiState,
    viewModel: ConnectFourViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = when {
                state.mode == ConnectFourMode.AI -> "人机对战 · 你执${if (state.humanPlayer == CONNECT_FOUR_RED) "红" else "黄"}"
                else -> "双人同屏 · 红方先手"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "点击一列落子，先把四枚同色棋子连成一线的一方获胜。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        ConnectFourControls(state = state, viewModel = viewModel)
    }
}

@Composable
private fun ConnectFourBoard(
    state: ConnectFourUiState,
    onColumnTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val frameColor = GameColors.ConnectFourFrame
    val emptyHole = scheme.surfaceContainerLowest
    val red = GameColors.ConnectFourRed
    val yellow = GameColors.ConnectFourYellow
    val enabled = state.hasStarted && state.humanTurn && !state.isGameOver && !state.isAiThinking && !state.showResult
    var pressedColumn by remember { mutableIntStateOf(-1) }
    val fall = remember { Animatable(1f) }
    var fallingMove by remember { mutableStateOf<ConnectFourMove?>(null) }
    var lastMoveCount by remember { mutableIntStateOf(state.moveCount) }
    LaunchedEffect(state.moveCount) {
        if (state.moveCount > lastMoveCount) {
            state.lastMove?.let { move ->
                fallingMove = move
                fall.snapTo(0f)
                fall.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = AppMotion.EMPHASIZED, easing = AppMotion.standardEasing),
                )
                fallingMove = null
            }
        } else if (state.moveCount < lastMoveCount) {
            fallingMove = null
            fall.snapTo(1f)
        }
        lastMoveCount = state.moveCount
    }
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(color = frameColor, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.035f))
            val cellWidth = size.width / CONNECT_FOUR_COLUMNS
            val cellHeight = size.height / CONNECT_FOUR_ROWS
            val radius = min(cellWidth, cellHeight) * 0.37f
            if (pressedColumn in 0 until CONNECT_FOUR_COLUMNS) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.08f),
                    topLeft = Offset(cellWidth * pressedColumn, 0f),
                    size = Size(cellWidth, size.height),
                )
            }
            for (row in 0 until CONNECT_FOUR_ROWS) {
                for (column in 0 until CONNECT_FOUR_COLUMNS) {
                    val center = Offset(
                        x = cellWidth * (column + 0.5f),
                        y = cellHeight * (row + 0.5f),
                    )
                    drawCircle(color = Color.Black.copy(alpha = 0.22f), radius = radius, center = center + Offset(0f, radius * 0.08f))
                    drawCircle(color = emptyHole, radius = radius, center = center)
                }
            }
            fallingMove?.let { move ->
                val player = state.board[move.row * CONNECT_FOUR_COLUMNS + move.column]
                if (player != 0) {
                    val x = cellWidth * (move.column + 0.5f)
                    val endY = cellHeight * (move.row + 0.5f)
                    val startY = -cellHeight * 0.8f
                    val y = startY + (endY - startY) * fall.value
                    val center = Offset(x, y)
                    val mouthMask = Path().apply {
                        for (row in 0 until CONNECT_FOUR_ROWS) {
                            val holeCenter = Offset(x, cellHeight * (row + 0.5f))
                            addOval(
                                Rect(
                                    left = holeCenter.x - radius,
                                    top = holeCenter.y - radius,
                                    right = holeCenter.x + radius,
                                    bottom = holeCenter.y + radius,
                                ),
                            )
                        }
                    }
                    clipPath(mouthMask) {
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.22f),
                            radius = radius,
                            center = center + Offset(0f, radius * 0.08f),
                        )
                        drawCircle(
                            color = if (player == CONNECT_FOUR_RED) red else yellow,
                            radius = radius * 0.92f,
                            center = center,
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.2f),
                            radius = radius * 0.92f,
                            center = center,
                            style = Stroke(width = 1.2f),
                        )
                    }
                }
            }
            for (row in 0 until CONNECT_FOUR_ROWS) {
                for (column in 0 until CONNECT_FOUR_COLUMNS) {
                    val center = Offset(
                        x = cellWidth * (column + 0.5f),
                        y = cellHeight * (row + 0.5f),
                    )
                    val cellIndex = row * CONNECT_FOUR_COLUMNS + column
                    val animatingThisCell = fallingMove?.let {
                        it.row * CONNECT_FOUR_COLUMNS + it.column == cellIndex
                    } == true
                    val player = state.board[cellIndex]
                    if (player != 0 && !animatingThisCell) {
                        drawCircle(
                            color = if (player == CONNECT_FOUR_RED) red else yellow,
                            radius = radius * 0.92f,
                            center = center,
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.2f),
                            radius = radius * 0.92f,
                            center = center,
                            style = Stroke(width = 1.2f),
                        )
                    }
                    if (cellIndex in state.winningCells && fallingMove == null) {
                        drawCircle(
                            color = scheme.tertiary,
                            radius = radius * 1.06f,
                            center = center,
                            style = Stroke(width = 3f),
                        )
                    }
                }
            }
            if (fallingMove == null) {
                state.lastMove?.let { last ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.75f),
                        radius = radius * 0.18f,
                        center = Offset(
                            x = cellWidth * (last.column + 0.5f),
                            y = cellHeight * (last.row + 0.5f),
                        ),
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxSize()) {
            repeat(CONNECT_FOUR_COLUMNS) { column ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(enabled, column) {
                            detectTapGestures(
                                onPress = {
                                    if (!enabled) return@detectTapGestures
                                    pressedColumn = column
                                    tryAwaitRelease()
                                    pressedColumn = -1
                                },
                                onTap = {
                                    if (enabled) onColumnTap(column)
                                },
                            )
                        },
                )
            }
        }
    }
}
