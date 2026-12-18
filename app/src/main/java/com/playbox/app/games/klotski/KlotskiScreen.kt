package com.playbox.app.games.klotski

import com.playbox.app.ui.theme.GameShapes

import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.ui.theme.GameTextStyles
import com.playbox.app.ui.theme.GameColors
import com.playbox.app.ui.theme.AppElevation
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
import kotlin.math.max

@Composable
fun KlotskiRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: KlotskiViewModel = viewModel(
        factory = KlotskiViewModel.factory(container.gameStatsRepository, container.gameSaveRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when {
        !state.hasStarted -> "准备开始"
        state.isSolved -> if (state.isLastLevel) "全部关卡完成" else "曹操已从出口脱身"
        state.selectedId == null -> "滑动方块，或点选后用方向键移动"
        else -> "已选中 ${state.selectedName}，再滑动或点方向键"
    }

    GameScaffold(
        gameName = "华容道",
        score = state.score,
        bestScore = bestScore,
        scoreLabel = "累计得分",
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.showResult) showExitConfirmation = true else onExit()
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("关卡", "第 ${state.levelNumber} / ${state.levelCount} 关"),
            GameStatusItem("步数", "${state.moves}"),
            GameStatusItem("选中", state.selectedName),
        ),
        onHelpRequest = { showHelp = true },
        onSaveRequest = if (state.hasStarted && !state.isSolved) viewModel::saveGame else null,
    ) {
        GameContentContainer {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val landscape = maxWidth > maxHeight
                val boardHeight = if (landscape) {
                    minOf(maxHeight - 92.dp, maxWidth * 0.50f * 1.25f, 680.dp).coerceAtLeast(280.dp)
                } else {
                    minOf((maxHeight - 245.dp), (maxWidth / 0.8f), 680.dp).coerceAtLeast(280.dp)
                }
                val boardWidth = boardHeight * 0.8f
                val sideWidth = (maxWidth * 0.34f).coerceAtLeast(230.dp)

                if (landscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KlotskiBoardArea(
                            state = state,
                            viewModel = viewModel,
                            width = boardWidth,
                            height = boardHeight,
                            statusText = statusText,
                            modifier = Modifier.weight(1f),
                        )
                        KlotskiSidePanel(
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
                        KlotskiBoardArea(
                            state = state,
                            viewModel = viewModel,
                            width = boardWidth,
                            height = boardHeight,
                            statusText = statusText,
                        )
                        Spacer(Modifier.height(14.dp))
                        KlotskiControls(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (state.showSaveChoice) {
        GameSaveChoiceDialog(
            gameName = "华容道",
            onResume = viewModel::resumeSavedGame,
            onNewGame = viewModel::startNewGameFromSave,
            onExit = onExit,
        )
    } else if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "华容道",
            description = "移动方块，让 2×2 的曹操从底部中央出口脱身。",
            onStart = viewModel::startGame,
            onDismissRequest = onExit,
            startLabel = "开始华容道",
            showTutorial = tutorialSeen != true,
        ) {
            Text(
                text = "滑动木块，或点选后用方向键移动；方块只能滑进空位。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showHelp) {
        GameReadyOverlay(
            title = "玩法说明",
            description = "华容道 · 第 ${state.levelNumber} 关\n\n1. 直接滑动木块，或点选后使用方向键。\n2. 方块只能沿空格移动，不能重叠。\n3. 把 2×2 的曹操移到底部中央出口。\n4. 可撤回一步或重开本关。",
            onStart = { showHelp = false },
            onDismissRequest = { showHelp = false },
            startLabel = "知道了",
            showTutorial = false,
        )
    }

    if (state.showResult) {
        GameResultDialog(
            gameName = "华容道",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = {
                if (state.isLastLevel) viewModel.startGame() else viewModel.restartLevel()
            },
            onExit = onExit,
            scoreLabel = "累计得分",
            details = listOf(
                if (state.isLastLevel) "全部关卡完成" else "第 ${state.levelNumber} 关完成",
                "本关得分 ${state.lastLevelScore}",
                "步数 ${state.moves}",
            ),
            extraActionLabel = if (!state.isLastLevel) "下一关" else null,
            onExtraAction = if (!state.isLastLevel) viewModel::nextLevel else null,
            replayLabel = if (state.isLastLevel) "从头再来" else "重玩本关",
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
private fun KlotskiBoardArea(
    state: KlotskiUiState,
    viewModel: KlotskiViewModel,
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
            KlotskiBoard(
                state = state,
                onSelect = viewModel::selectPiece,
                onMove = viewModel::move,
                onMovePiece = viewModel::movePiece,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun KlotskiBoard(
    state: KlotskiUiState,
    onSelect: (String) -> Unit,
    onMove: (KlotskiDirection) -> Unit,
    onMovePiece: (String, KlotskiDirection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val selected = state.selectedPiece
    Canvas(
        modifier = modifier
            .pointerInput(state.levelIndex, state.selectedId) {
                var total = Offset.Zero
                var draggedPieceId: String? = null
                fun pieceAt(point: Offset): String? {
                    val cellWidth = size.width / KlotskiEngine.KLOTSKI_WIDTH
                    val cellHeight = size.height / KlotskiEngine.KLOTSKI_HEIGHT
                    val row = (point.y / cellHeight).toInt().coerceIn(0, KlotskiEngine.KLOTSKI_HEIGHT - 1)
                    val col = (point.x / cellWidth).toInt().coerceIn(0, KlotskiEngine.KLOTSKI_WIDTH - 1)
                    return state.pieces.firstOrNull {
                        row in it.row until it.row + it.height && col in it.col until it.col + it.width
                    }?.id
                }
                detectDragGestures(
                    onDragStart = { start ->
                        total = Offset.Zero
                        draggedPieceId = pieceAt(start)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        total += dragAmount
                    },
                    onDragEnd = {
                        val threshold = size.width / KlotskiEngine.KLOTSKI_WIDTH * 0.32f
                        if (max(abs(total.x), abs(total.y)) < threshold) return@detectDragGestures
                        val direction = if (abs(total.x) > abs(total.y)) {
                            if (total.x > 0) KlotskiDirection.RIGHT else KlotskiDirection.LEFT
                        } else {
                            if (total.y > 0) KlotskiDirection.DOWN else KlotskiDirection.UP
                        }
                        val directId = draggedPieceId
                        if (directId != null) {
                            onMovePiece(directId, direction)
                        } else {
                            val selectedPiece = state.selectedPiece ?: return@detectDragGestures
                            if (direction in state.legalDirections) onMove(direction)
                        }
                    },
                )
            }
            .pointerInput(state.levelIndex, state.selectedId) {
            detectTapGestures { offset ->
                val cellWidth = size.width / KlotskiEngine.KLOTSKI_WIDTH
                val cellHeight = size.height / KlotskiEngine.KLOTSKI_HEIGHT
                val row = (offset.y / cellHeight).toInt().coerceIn(0, KlotskiEngine.KLOTSKI_HEIGHT - 1)
                val col = (offset.x / cellWidth).toInt().coerceIn(0, KlotskiEngine.KLOTSKI_WIDTH - 1)
                val piece = state.pieces.firstOrNull {
                    row in it.row until it.row + it.height && col in it.col until it.col + it.width
                }
                if (piece != null) {
                    onSelect(piece.id)
                } else if (selected != null) {
                    val direction = when {
                        row < selected.row && col in selected.col until selected.col + selected.width -> KlotskiDirection.UP
                        row >= selected.row + selected.height && col in selected.col until selected.col + selected.width -> KlotskiDirection.DOWN
                        col < selected.col && row in selected.row until selected.row + selected.height -> KlotskiDirection.LEFT
                        col >= selected.col + selected.width && row in selected.row until selected.row + selected.height -> KlotskiDirection.RIGHT
                        else -> null
                    }
                    if (direction != null && direction in state.legalDirections) onMove(direction)
                }
            }
        },
    ) {
        val gap = size.minDimension * 0.018f
        val cellWidth = size.width / KlotskiEngine.KLOTSKI_WIDTH
        val cellHeight = size.height / KlotskiEngine.KLOTSKI_HEIGHT

        drawRoundRect(
            color = GameColors.KlotskiBoard,
            cornerRadius = CornerRadius(size.minDimension * 0.025f, size.minDimension * 0.025f),
        )
        for (r in 0..KlotskiEngine.KLOTSKI_HEIGHT) {
            val y = r * cellHeight
            drawLine(GameColors.KlotskiLine, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        for (c in 0..KlotskiEngine.KLOTSKI_WIDTH) {
            val x = c * cellWidth
            drawLine(GameColors.KlotskiLine, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        }

        // 目标出口：底部中央 2×2 区域
        drawRect(
            color = GameColors.KlotskiGold.copy(alpha = 0.18f),
            topLeft = Offset(cellWidth, cellHeight * 3f),
            size = Size(cellWidth * 2f, cellHeight * 2f),
        )
        drawRoundRect(
            color = GameColors.KlotskiGold.copy(alpha = 0.55f),
            topLeft = Offset(cellWidth + gap, cellHeight * 3f + gap),
            size = Size(cellWidth * 2f - gap * 2f, cellHeight * 2f - gap * 2f),
            cornerRadius = CornerRadius(gap * 1.5f, gap * 1.5f),
            style = Stroke(width = max(1.5f, gap * 0.3f)),
        )
        drawLine(
            color = GameColors.KlotskiGold,
            start = Offset(cellWidth * 1.15f, size.height - 2f),
            end = Offset(cellWidth * 2.85f, size.height - 2f),
            strokeWidth = max(2f, gap * 0.5f),
        )

        state.pieces.forEach { piece ->
            val topLeft = Offset(
                x = piece.col * cellWidth + gap,
                y = piece.row * cellHeight + gap,
            )
            val pieceSize = Size(
                width = piece.width * cellWidth - gap * 2f,
                height = piece.height * cellHeight - gap * 2f,
            )
            val fill = when {
                piece.id == KlotskiEngine.CAO_ID -> GameColors.KlotskiCao
                piece.width > piece.height -> GameColors.KlotskiHorizontal
                piece.height > piece.width -> GameColors.KlotskiVertical
                else -> GameColors.KlotskiSoldier
            }
            val isSelected = piece.id == state.selectedId
            drawRoundRect(
                color = fill,
                topLeft = topLeft,
                size = pieceSize,
                cornerRadius = CornerRadius(gap * 1.6f, gap * 1.6f),
            )
            drawRoundRect(
                color = if (isSelected) GameColors.KlotskiSelected else fill.copy(alpha = 0.45f),
                topLeft = topLeft,
                size = pieceSize,
                cornerRadius = CornerRadius(gap * 1.6f, gap * 1.6f),
                style = Stroke(width = if (isSelected) max(3f, gap * 0.55f) else max(1f, gap * 0.2f)),
            )
            val baseStyle = if (piece.id == KlotskiEngine.CAO_ID) {
                GameTextStyles.klotskiCao
            } else {
                GameTextStyles.klotskiPiece
            }
            val layout = textMeasurer.measure(
                text = piece.name,
                style = baseStyle.copy(color = GameColors.KlotskiText),
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    x = topLeft.x + (pieceSize.width - layout.size.width) / 2f,
                    y = topLeft.y + (pieceSize.height - layout.size.height) / 2f,
                ),
            )
            if (isSelected) {
                drawCircle(
                    color = GameColors.KlotskiSelected,
                    radius = max(2.5f, gap * 0.35f),
                    center = Offset(topLeft.x + pieceSize.width - gap, topLeft.y + gap),
                )
            }
        }
    }
}

@Composable
private fun KlotskiControls(
    state: KlotskiUiState,
    viewModel: KlotskiViewModel,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (state.selectedId == null) "滑动任意木块，或先点选" else "选中：${state.selectedName}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        KlotskiDirectionPad(state = state, onMove = viewModel::move)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionButton(label = "撤回", icon = Icons.AutoMirrored.Filled.Undo, enabled = state.canUndo) {
                viewModel.undo()
            }
            ActionButton(label = "重开本关", icon = Icons.Filled.Refresh, enabled = state.hasStarted) {
                viewModel.restartLevel()
            }
        }
    }
}

@Composable
private fun KlotskiSidePanel(
    state: KlotskiUiState,
    viewModel: KlotskiViewModel,
    statusText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = GameShapes.BoardLarge,
            tonalElevation = AppElevation.subtle,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(statusText, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    "第 ${state.levelNumber} / ${state.levelCount} 关 · ${state.moves} 步",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "目标：曹操到底部中央",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            shape = GameShapes.BoardLarge,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (state.selectedId == null) "滑动任意木块，或先点选" else "选中：${state.selectedName}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.height(8.dp))
                KlotskiDirectionPad(state = state, onMove = viewModel::move)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionButton(label = "撤回", icon = Icons.AutoMirrored.Filled.Undo, enabled = state.canUndo) {
                viewModel.undo()
            }
            ActionButton(label = "重开", icon = Icons.Filled.Refresh, enabled = state.hasStarted) {
                viewModel.restartLevel()
            }
        }
    }
}

@Composable
private fun KlotskiDirectionPad(
    state: KlotskiUiState,
    onMove: (KlotskiDirection) -> Unit,
) {
    val selected = state.selectedId != null
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        DirectionButton(
            direction = KlotskiDirection.UP,
            icon = Icons.Filled.KeyboardArrowUp,
            enabled = selected && KlotskiDirection.UP in state.legalDirections,
        ) { onMove(KlotskiDirection.UP) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            DirectionButton(
                direction = KlotskiDirection.LEFT,
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                enabled = selected && KlotskiDirection.LEFT in state.legalDirections,
            ) { onMove(KlotskiDirection.LEFT) }
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "曹操",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DirectionButton(
                direction = KlotskiDirection.RIGHT,
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                enabled = selected && KlotskiDirection.RIGHT in state.legalDirections,
            ) { onMove(KlotskiDirection.RIGHT) }
        }
        DirectionButton(
            direction = KlotskiDirection.DOWN,
            icon = Icons.Filled.KeyboardArrowDown,
            enabled = selected && KlotskiDirection.DOWN in state.legalDirections,
        ) { onMove(KlotskiDirection.DOWN) }
    }
}

@Composable
private fun DirectionButton(
    direction: KlotskiDirection,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AppButton(
        variant = AppButtonVariant.Tonal,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(52.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        shape = GameShapes.Panel,
    ) {
        Icon(icon, contentDescription = direction.name)
    }
}

@Composable
private fun ActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AppButton(variant = AppButtonVariant.Tonal, onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}
