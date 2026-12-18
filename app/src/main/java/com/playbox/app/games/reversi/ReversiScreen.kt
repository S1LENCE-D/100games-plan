package com.playbox.app.games.reversi

import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.ui.theme.GameColors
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

private val ReversiHelp = listOf(
    "8×8 棋盘，黑棋先手；只能在能夹住对方棋子的位置落子。",
    "落子后，横、竖、斜方向被夹住的对手棋子全部翻成己方颜色。",
    "无子可下时自动跳过；双方都无法落子时，棋子多的一方获胜。",
    "支持人机对战与双人同屏；人机模式可以选择执黑或执白。",
)

@Composable
fun ReversiRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: ReversiViewModel = viewModel(
        factory = ReversiViewModel.factory(container.gameStatsRepository, container.gameSaveRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when {
        !state.hasStarted -> "准备开始"
        state.gameOver -> when {
            state.winner == REVERSI_BLACK -> "黑棋获胜"
            state.winner == REVERSI_WHITE -> "白棋获胜"
            else -> "平局"
        }
        state.mode == ReversiMode.AI && state.isAiThinking -> "AI 思考中…"
        state.passedPlayer != 0 -> "${if (state.passedPlayer == REVERSI_BLACK) "黑方" else "白方"}无子可下，跳过"
        state.mode == ReversiMode.AI && state.humanTurn -> "轮到你落子"
        state.mode == ReversiMode.AI -> "AI 回合"
        else -> "${state.currentColorLabel}回合"
    }

    GameScaffold(
        gameName = "黑白棋",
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
            GameStatusItem("比分", "黑 ${state.blackCount} : 白 ${state.whiteCount}"),
        ),
        onHelpRequest = { showHelp = true },
        onSaveRequest = if (state.hasStarted && !state.gameOver && !state.isAiThinking) {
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
                val boardSize = if (landscape) {
                    minOf(maxHeight - 64.dp, maxWidth * 0.58f, 640.dp).coerceAtLeast(240.dp)
                } else {
                    minOf(maxWidth, maxHeight - 250.dp, 640.dp).coerceAtLeast(240.dp)
                }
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
                            boardSize = boardSize,
                            modifier = Modifier.weight(1f),
                        )
                        ReversiSidePanel(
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
                        BoardArea(state = state, viewModel = viewModel, boardSize = boardSize)
                        Spacer(Modifier.height(16.dp))
                        ReversiControls(state = state, viewModel = viewModel)
                    }
                }
            }
        }

        if (!state.hasStarted && !state.showSaveChoice) {
            GameReadyOverlay(
                showTutorial = tutorialSeen == false,
                title = "黑白棋",
                description = "8×8 棋盘，黑棋先手。夹住对手的棋子，终局时占据更多格子。",
                onStart = {
                    viewModel.markTutorialSeen()
                    viewModel.startGame()
                },
                onDismissRequest = onExit,
            ) {
                GameSegmentedOptions(
                    options = ReversiMode.entries,
                    selected = state.mode,
                    label = {
                        when (it) {
                            ReversiMode.AI -> "人机对战"
                            ReversiMode.LOCAL -> "双人同屏"
                        }
                    },
                    onSelect = viewModel::selectMode,
                )
                if (state.mode == ReversiMode.AI) {
                    GameSegmentedOptions(
                        options = listOf(REVERSI_BLACK, REVERSI_WHITE),
                        selected = state.humanColor,
                        label = { if (it == REVERSI_BLACK) "执黑先手" else "执白后手" },
                        onSelect = viewModel::selectHumanColor,
                    )
                }
            }
        }
    }

    if (showHelp) GameHelpSheet("黑白棋", ReversiHelp, onDismiss = { showHelp = false })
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
            gameName = "黑白棋",
            onResume = viewModel::resumeSavedGame,
            onNewGame = viewModel::startNewGameFromSave,
            onExit = onExit,
        )
    }
    if (state.showResult) {
        val title = when {
            state.isDraw -> "平局"
            state.mode == ReversiMode.AI && state.winner == state.humanColor -> "你赢了"
            state.mode == ReversiMode.AI -> "AI 获胜"
            state.winner == REVERSI_BLACK -> "黑棋获胜"
            else -> "白棋获胜"
        }
        GameResultDialog(
            gameName = "黑白棋",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            details = listOf(
                title,
                "黑 ${state.blackCount} : 白 ${state.whiteCount}",
                if (state.mode == ReversiMode.AI) "人机对战 · 你执${state.humanColorLabel}" else "双人同屏",
            ),
        )
    }
}

@Composable
private fun BoardArea(
    state: ReversiUiState,
    viewModel: ReversiViewModel,
    boardSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = when {
                state.mode == ReversiMode.AI -> "人机对战 · 你执${state.humanColorLabel}"
                else -> "双人同屏 · 黑棋先手"
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        GameBoardFrame(
            modifier = Modifier
                .width(boardSize)
                .height(boardSize),
            contentPadding = 0.dp,
            clipContent = true,
        ) {
            ReversiBoard(
                state = state,
                onCellTap = viewModel::tapCell,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ReversiControls(
    state: ReversiUiState,
    viewModel: ReversiViewModel,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppButton(
            variant = AppButtonVariant.Secondary,
            onClick = viewModel::undo,
            enabled = state.hasStarted && !state.gameOver && !state.isAiThinking &&
                state.blackCount + state.whiteCount > 4,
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
private fun ReversiSidePanel(
    state: ReversiUiState,
    viewModel: ReversiViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = when {
                state.mode == ReversiMode.AI -> "人机对战 · 你执${state.humanColorLabel}"
                else -> "双人同屏 · 黑棋先手"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "只能在能夹住对方棋子的位置落子。把对手的棋子翻成自己的颜色，终局占据更多格子的一方获胜。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "黑 ${state.blackCount}    白 ${state.whiteCount}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(20.dp))
        ReversiControls(state = state, viewModel = viewModel)
    }
}

@Composable
private fun ReversiBoard(
    state: ReversiUiState,
    onCellTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val felt = GameColors.ReversiFelt
    val grid = GameColors.ReversiGrid
    val black = GameColors.ReversiBlack
    val white = GameColors.ReversiWhite
    val enabled = state.hasStarted && state.humanTurn && !state.gameOver && !state.isAiThinking && !state.showResult
    Canvas(
        modifier = modifier.pointerInput(enabled, state.mode) {
            detectTapGestures { offset ->
                if (!enabled) return@detectTapGestures
                val cell = size.width / REVERSI_SIZE
                val column = (offset.x / cell).toInt().coerceIn(0, REVERSI_SIZE - 1)
                val row = (offset.y / cell).toInt().coerceIn(0, REVERSI_SIZE - 1)
                onCellTap(row * REVERSI_SIZE + column)
            }
        },
    ) {
        drawRect(felt)
        val cell = size.width / REVERSI_SIZE
        for (index in 0..REVERSI_SIZE) {
            val position = index * cell
            drawLine(grid, Offset(position, 0f), Offset(position, size.height), strokeWidth = 1.2f)
            drawLine(grid, Offset(0f, position), Offset(size.width, position), strokeWidth = 1.2f)
        }
        for (row in 0 until REVERSI_SIZE) {
            for (column in 0 until REVERSI_SIZE) {
                val index = row * REVERSI_SIZE + column
                val value = state.board.getOrElse(index) { 0 }
                val center = Offset(cell * (column + 0.5f), cell * (row + 0.5f))
                if (value == 0 && index in state.legalMoves && enabled) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f),
                        radius = cell * 0.1f,
                        center = center,
                    )
                }
                if (value != 0) {
                    val radius = cell * 0.41f
                    drawCircle(Color.Black.copy(alpha = 0.28f), radius, center + Offset(0f, cell * 0.04f))
                    drawCircle(if (value == REVERSI_BLACK) black else white, radius, center)
                    drawCircle(
                        color = if (value == REVERSI_BLACK) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.22f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.2f),
                    )
                }
                if (index == state.lastMove) {
                    drawCircle(
                        color = scheme.tertiary,
                        radius = cell * 0.47f,
                        center = center,
                        style = Stroke(width = 2.4f),
                    )
                }
            }
        }
    }
}
