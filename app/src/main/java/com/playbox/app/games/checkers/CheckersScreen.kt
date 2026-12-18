package com.playbox.app.games.checkers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameButtonContent
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameSegmentedOptions
import com.playbox.app.ui.components.game.GameStatusItem
import com.playbox.app.ui.theme.AppControlSize
import com.playbox.app.ui.theme.AppMotion
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.theme.GameColors
import com.playbox.app.ui.theme.GameShapes

private val CheckersHelp = listOf(
    "标准 8×8 西洋跳棋：深色格行棋，白方在下方并先手，黑方在上方。",
    "点击己方棋子查看合法落点，再点击目标格落子；吃子为强制，有吃子时不能走普通步。",
    "普通棋子只能斜向前进或向前跳吃；到达对方底线即升王，王可以斜向四个方向移动和吃子。",
    "连续跳吃必须跳到无法继续为止；普通棋子跳到底线立即升王并结束本回合。",
    "一方棋子被吃光或没有合法走法即判负；人机模式你执白方对阵 AI，获胜得 1000 分。",
)

/** 西洋跳棋入口：由宿主路由调用，负责 ViewModel 创建与弹层编排。 */
@Composable
fun CheckersRouteScreen(container: AppContainer, onExit: () -> Unit) {
    val viewModel: CheckersViewModel = viewModel(
        factory = CheckersViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()

    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    GameScaffold(
        gameName = "西洋跳棋",
        score = state.score,
        bestScore = bestScore,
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
            GameStatusItem(label = "状态", value = statusText(state)),
            GameStatusItem(label = "步数", value = state.moveCount.toString()),
        ),
        onHelpRequest = { showHelp = true },
    ) {
        GameContentContainer {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val isLandscape = maxWidth > maxHeight && maxWidth >= 520.dp
                if (isLandscape) {
                    val sidePanelWidth = 232.dp
                    val boardSize = minOf(
                        maxHeight,
                        maxWidth - sidePanelWidth - AppSpacing.xl,
                        640.dp,
                    ).coerceAtLeast(180.dp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xl),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CheckersBoard(
                            state = state,
                            onPointTap = viewModel::tapPoint,
                            modifier = Modifier.size(boardSize),
                        )
                        Column(
                            modifier = Modifier.width(sidePanelWidth),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                        ) {
                            StatusBanner(state = state, modifier = Modifier.fillMaxWidth())
                            RestartButton(onClick = viewModel::restart)
                            Text(
                                text = "点击己方棋子查看合法落点，再点目标格落子。吃子为强制；出现「必须连跳」时，连跳会一直执行到无法继续为止。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    val boardSize = minOf(
                        maxWidth,
                        maxHeight - 104.dp,
                        640.dp,
                    ).coerceAtLeast(180.dp)
                    Column(
                        modifier = Modifier.width(boardSize),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        StatusBanner(state = state, modifier = Modifier.fillMaxWidth())
                        CheckersBoard(
                            state = state,
                            onPointTap = viewModel::tapPoint,
                            modifier = Modifier.size(boardSize),
                        )
                        RestartButton(onClick = viewModel::restart)
                    }
                }
            }
        }

        if (!state.hasStarted) {
            GameReadyOverlay(
                showTutorial = tutorialSeen == false,
                title = "西洋跳棋",
                description = "标准 8×8 西洋跳棋：强制吃子、连跳到底、到底线升王。吃光对方棋子或让对方无子可动即可获胜。",
                onStart = {
                    viewModel.markTutorialSeen()
                    viewModel.startGame()
                },
                onDismissRequest = onExit,
            ) {
                Text(
                    text = "对局模式",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GameSegmentedOptions(
                    options = CheckersMode.entries,
                    selected = state.mode,
                    label = { mode -> if (mode == CheckersMode.AI) "人机对战" else "本地双人" },
                    onSelect = viewModel::selectMode,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = if (state.mode == CheckersMode.AI) {
                        "你执白方先行，AI 执黑方。获胜得 1000 分。"
                    } else {
                        "白方在下方先行，黑方在上方，轮流在同一设备落子；本地双人不计分。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.showResult) {
            GameResultDialog(
                gameName = "西洋跳棋",
                score = state.score,
                bestScore = bestScore,
                isNewRecord = state.isNewRecord,
                details = resultDetails(state),
                onReplay = viewModel::restart,
                onExit = onExit,
            )
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "西洋跳棋",
            helpLines = CheckersHelp,
            onDismiss = { showHelp = false },
        )
    }

    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            autoSave = false,
            onConfirm = {
                showExitConfirmation = false
                onExit()
            },
            onDismiss = { showExitConfirmation = false },
        )
    }
}

@Composable
private fun RestartButton(onClick: () -> Unit) {
    AppButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppControlSize.minTouch),
        variant = AppButtonVariant.Tonal,
    ) {
        GameButtonContent(icon = Icons.Filled.Refresh, text = "重新开始")
    }
}

@Composable
private fun StatusBanner(state: CheckersUiState, modifier: Modifier = Modifier) {
    val turnColor = when (state.sideToMove) {
        CheckersColor.WHITE -> GameColors.StoneWhite
        CheckersColor.BLACK -> GameColors.StoneBlack
    }
    val showMandatory = state.hasStarted && !state.isGameOver && state.humanTurn &&
        (state.mustContinue || state.mustCapture)
    val mandatoryText = if (state.mustContinue) "必须连跳" else "必须吃子"
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(turnColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            )
            Text(
                text = turnLabel(state),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (showMandatory) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Text(
                        text = mandatoryText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xxs),
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckersBoard(
    state: CheckersUiState,
    onPointTap: (CheckersPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lightSquare = GameColors.ChessLight
    val darkSquare = GameColors.ChessDark
    val whiteFill = GameColors.StoneWhite
    val whiteRim = GameColors.DdzCardEdge
    val blackFill = GameColors.StoneBlack
    val blackRim = GameColors.XiangqiToken
    val gold = GameColors.CriticalGold
    val boardBackground = MaterialTheme.colorScheme.surface
    val tapEnabled = state.hasStarted && !state.isGameOver && !state.isAiThinking && state.humanTurn
    val moveProgress = remember { Animatable(1f) }
    val pulse by rememberInfiniteTransition(label = "checkersPulse").animateFloat(
        initialValue = 0.86f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = AppMotion.standardEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "checkersPulseValue",
    )
    LaunchedEffect(state.moveCount) {
        if (state.lastMove != null) {
            moveProgress.snapTo(0f)
            moveProgress.animateTo(1f, tween(durationMillis = AppMotion.NAV, easing = AppMotion.standardEasing))
        }
    }
    Canvas(
        modifier = modifier
            .clip(GameShapes.CardLarge)
            .pointerInput(state) {
                detectTapGestures { offset ->
                    if (!tapEnabled) return@detectTapGestures
                    val cell = size.width / BOARD_SIDE
                    if (cell <= 0f) return@detectTapGestures
                    val column = (offset.x / cell).toInt().coerceIn(0, BOARD_SIDE - 1)
                    val row = (offset.y / cell).toInt().coerceIn(0, BOARD_SIDE - 1)
                    onPointTap(CheckersPoint(row, column))
                }
            },
    ) {
        val cell = size.width / BOARD_SIDE
        drawRect(color = boardBackground)

        // 棋盘格：深色格可落子。
        for (row in 0 until BOARD_SIDE) {
            for (column in 0 until BOARD_SIDE) {
                val playable = ((row + column) and 1) == 1
                drawRect(
                    color = if (playable) darkSquare else lightSquare,
                    topLeft = Offset(column * cell, row * cell),
                    size = Size(cell, cell),
                )
            }
        }

        // 上一步起止格。
        state.lastMove?.let { move ->
            val tint = gold.copy(alpha = 0.26f)
            drawRect(color = tint, topLeft = cellTopLeft(move.from, cell), size = Size(cell, cell))
            drawRect(color = tint, topLeft = cellTopLeft(move.to, cell), size = Size(cell, cell))
        }

        // 选中棋子所在格。
        state.selected?.let { point ->
            drawRect(
                color = gold.copy(alpha = 0.30f + 0.14f * pulse),
                topLeft = cellTopLeft(point, cell),
                size = Size(cell, cell),
            )
            drawRoundRect(
                color = gold.copy(alpha = 0.76f + 0.24f * pulse),
                topLeft = cellTopLeft(point, cell),
                size = Size(cell, cell),
                cornerRadius = CornerRadius(cell * 0.12f, cell * 0.12f),
                style = Stroke(width = cell * (0.05f + 0.02f * pulse)),
            )
        }

        // 合法落点：普通落点画圆点；吃子落点额外画圆环。
        for (target in state.legalTargets) {
            val center = cellCenter(target, cell)
            if (state.mustCapture) {
                drawCircle(
                    color = gold.copy(alpha = 0.92f),
                    radius = cell * (0.32f + 0.04f * pulse),
                    center = center,
                    style = Stroke(width = cell * 0.07f),
                )
            }
            drawCircle(
                color = gold.copy(alpha = 0.82f + 0.14f * pulse),
                radius = cell * 0.15f,
                center = center,
            )
        }

        // 被吃棋子提示：在候选被吃子上画 ×。
        val crossHalf = cell * 0.23f
        val crossStroke = cell * 0.075f
        for (captured in state.captureHints) {
            val center = cellCenter(captured, cell)
            drawLine(
                color = gold,
                start = Offset(center.x - crossHalf, center.y - crossHalf),
                end = Offset(center.x + crossHalf, center.y + crossHalf),
                strokeWidth = crossStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = gold,
                start = Offset(center.x - crossHalf, center.y + crossHalf),
                end = Offset(center.x + crossHalf, center.y - crossHalf),
                strokeWidth = crossStroke,
                cap = StrokeCap.Round,
            )
        }

        // 棋子：白色圆子代表白方，黑色圆子代表黑方；王带金色王冠。
        val moving = state.lastMove
        val movingPiece = moving?.let { state.board.getOrNull(it.to.row * BOARD_SIDE + it.to.column) }
        for (row in 0 until BOARD_SIDE) {
            for (column in 0 until BOARD_SIDE) {
                val piece = state.board.getOrNull(row * BOARD_SIDE + column) ?: continue
                if (movingPiece != null && moving != null && row == moving.to.row && column == moving.to.column) {
                    continue
                }
                drawCheckerPiece(
                    center = cellCenter(CheckersPoint(row, column), cell),
                    radius = cell * 0.36f,
                    cell = cell,
                    piece = piece,
                    whiteFill = whiteFill,
                    whiteRim = whiteRim,
                    blackFill = blackFill,
                    blackRim = blackRim,
                    gold = gold,
                )
            }
        }
        if (moving != null && movingPiece != null) {
            val from = cellCenter(moving.from, cell)
            val to = cellCenter(moving.to, cell)
            val progress = moveProgress.value
            drawCheckerPiece(
                center = Offset(from.x + (to.x - from.x) * progress, from.y + (to.y - from.y) * progress),
                radius = cell * 0.36f,
                cell = cell,
                piece = movingPiece,
                whiteFill = whiteFill,
                whiteRim = whiteRim,
                blackFill = blackFill,
                blackRim = blackRim,
                gold = gold,
            )
        }
    }
}

private fun DrawScope.drawCheckerPiece(
    center: Offset,
    radius: Float,
    cell: Float,
    piece: CheckersPiece,
    whiteFill: Color,
    whiteRim: Color,
    blackFill: Color,
    blackRim: Color,
    gold: Color,
) {
    val fill = if (piece.color == CheckersColor.WHITE) whiteFill else blackFill
    val rim = if (piece.color == CheckersColor.WHITE) whiteRim else blackRim
    drawCircle(
        color = Color.Black.copy(alpha = 0.32f),
        radius = radius,
        center = Offset(center.x, center.y + cell * 0.07f),
    )
    drawCircle(color = rim, radius = radius, center = center)
    drawCircle(color = fill, radius = radius * 0.84f, center = center)
    drawCircle(
        color = Color.White.copy(alpha = 0.18f),
        radius = radius * 0.36f,
        center = Offset(center.x - radius * 0.28f, center.y - radius * 0.32f),
    )
    if (piece.isKing) {
        drawCrown(center = center, radius = radius, color = gold)
    }
}

private const val BOARD_SIDE = 8

private fun cellTopLeft(point: CheckersPoint, cell: Float): Offset =
    Offset(point.column * cell, point.row * cell)

private fun cellCenter(point: CheckersPoint, cell: Float): Offset =
    Offset((point.column + 0.5f) * cell, (point.row + 0.5f) * cell)

private fun DrawScope.drawCrown(center: Offset, radius: Float, color: Color) {
    val halfWidth = radius * 0.62f
    val height = radius * 0.72f
    val bottom = center.y + radius * 0.46f
    val top = bottom - height
    val path = Path().apply {
        moveTo(center.x - halfWidth, bottom)
        lineTo(center.x - halfWidth, top + height * 0.34f)
        lineTo(center.x - halfWidth * 0.34f, top + height * 0.62f)
        lineTo(center.x, top)
        lineTo(center.x + halfWidth * 0.34f, top + height * 0.62f)
        lineTo(center.x + halfWidth, top + height * 0.34f)
        lineTo(center.x + halfWidth, bottom)
        close()
    }
    drawPath(path = path, color = color)
}

private fun outcomeText(state: CheckersUiState): String = when {
    !state.isGameOver -> ""
    state.mode == CheckersMode.AI -> if (state.winner == CheckersColor.WHITE) "你赢了！" else "你输了"
    state.winner == CheckersColor.WHITE -> "白方获胜"
    else -> "黑方获胜"
}

private fun resultDetails(state: CheckersUiState): List<String> = buildList {
    if (state.isGameOver) {
        val reason = when (state.outcome) {
            CheckersOutcome.WIN_NO_PIECES -> "对方棋子被全部吃掉"
            CheckersOutcome.WIN_NO_MOVES -> "对方无子可动"
            CheckersOutcome.ONGOING -> ""
        }
        if (reason.isNotEmpty()) add("胜负原因：$reason")
    }
    add("共走 ${state.moveCount} 步")
    add(
        when (state.mode) {
            CheckersMode.AI -> "模式：人机对战（你执白方，胜 +1000，负 0 分）"
            CheckersMode.LOCAL -> "模式：本地双人（不计分）"
        },
    )
}

private fun statusText(state: CheckersUiState): String = when {
    !state.hasStarted -> "准备开始"
    state.isGameOver -> outcomeText(state)
    state.isAiThinking -> "AI 思考中…"
    state.humanTurn && state.mustContinue -> "必须连跳"
    state.humanTurn && state.mustCapture -> "必须吃子"
    state.mode == CheckersMode.AI && state.sideToMove == CheckersColor.WHITE -> "轮到你（白方）"
    state.mode == CheckersMode.AI -> "AI 回合（黑方）"
    state.sideToMove == CheckersColor.WHITE -> "白方回合"
    else -> "黑方回合"
}

private fun turnLabel(state: CheckersUiState): String = when {
    !state.hasStarted -> "准备开始"
    state.isGameOver -> outcomeText(state)
    state.isAiThinking -> "AI 思考中…"
    state.mode == CheckersMode.AI && state.sideToMove == CheckersColor.WHITE -> "轮到你 · 白方"
    state.mode == CheckersMode.AI -> "AI 回合 · 黑方"
    state.sideToMove == CheckersColor.WHITE -> "白方回合"
    else -> "黑方回合"
}
