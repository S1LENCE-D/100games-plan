package com.playbox.app.games.nonogram

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.feedback.FeedbackController
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem
import com.playbox.app.ui.theme.AppMotion
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.theme.GameTextStyles

@Composable
fun NonogramRouteScreen(container: AppContainer, onExit: () -> Unit) {
    val viewModel: NonogramViewModel = viewModel(
        factory = NonogramViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when {
        !state.hasStarted -> "根据行列数字，填出对应图案"
        state.solved -> "图案完成"
        else -> "点击格子循环切换：填充 → 标记 × → 空白"
    }

    GameScaffold(
        gameName = "数织",
        score = state.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.showResult) showExitConfirmation = true else onExit()
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("已填", "${state.filledCount}"),
            GameStatusItem("步数", "${state.moves}"),
            GameStatusItem("难度", state.difficulty.label),
        ),
        onHelpRequest = { showHelp = true },
    ) {
        GameContentContainer {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(AppSpacing.md))
                NonogramBoard(state = state, onToggle = viewModel::toggleCell)
                Spacer(modifier = Modifier.height(AppSpacing.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    AppButton(
                        onClick = viewModel::resetCurrent,
                        enabled = state.canPlay,
                        variant = AppButtonVariant.Secondary,
                        modifier = Modifier.weight(1f),
                    ) { Text("重置本题") }
                    AppButton(
                        onClick = viewModel::hint,
                        enabled = state.canPlay && state.hintsRemaining > 0,
                        variant = AppButtonVariant.Tonal,
                        modifier = Modifier.weight(1f),
                    ) { Text("提示 ${state.hintsRemaining}/${NonogramUiState.MAX_HINTS}") }
                }
            }
        }
    }

    if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "数织",
            description = "每行、每列左侧和上方的数字，表示该行/列中连续填充格的数量与顺序。点击格子循环切换：填充、标记 ×、空白；每局最多使用 ${NonogramUiState.MAX_HINTS} 次提示，全部行列提示都满足即完成。",
            onStart = viewModel::startGame,
            onDismissRequest = onExit,
            startLabel = "开始图案",
            showTutorial = tutorialSeen != true,
        ) {
            Text(
                text = "选择难度",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(AppSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                NonogramDifficulty.entries.forEach { difficulty ->
                    AppButton(
                        onClick = { viewModel.selectDifficulty(difficulty) },
                        variant = if (state.difficulty == difficulty) {
                            AppButtonVariant.Primary
                        } else {
                            AppButtonVariant.Tonal
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = AppSpacing.xs, vertical = AppSpacing.sm),
                    ) { Text("${difficulty.label} ${difficulty.size}×${difficulty.size}") }
                }
            }
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            Text(
                text = "难度越高，棋盘越大、得分上限越高。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "数织",
            helpLines = listOf(
                "行/列提示按顺序表示连续填充格数量，例如 2 1 表示先连续填 2 格，再空至少 1 格后填 1 格。",
                "点击格子循环切换：未知 → 填充 → 标记 × → 未知。",
                "标记 × 用于记录确定为空的格子，不影响提示校验。",
                "全部行、列提示都满足时完成；步数越少得分越高。",
                "每局最多使用 ${NonogramUiState.MAX_HINTS} 次提示，每次提示会额外增加 2 步。",
            ),
            onDismiss = { showHelp = false },
        )
    }

    if (state.showResult) {
        GameResultDialog(
            gameName = "数织",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            scoreLabel = "本局得分",
            details = listOf(
                "难度 ${state.difficulty.label}（${state.size}×${state.size}）",
                "共 ${state.moves} 步",
                "已填 ${state.filledCount} 格",
            ),
            extraActionLabel = "更换难度",
            onExtraAction = viewModel::showReady,
            replayLabel = "再来一题",
        )
    }

    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            onConfirm = {
                showExitConfirmation = false
                FeedbackController.tap()
                onExit()
            },
            onDismiss = { showExitConfirmation = false },
            autoSave = false,
        )
    }
}

@Composable
private fun NonogramBoard(state: NonogramUiState, onToggle: (Int) -> Unit) {
    if (state.rowClues.isEmpty() || state.colClues.isEmpty()) return
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val clueWidth = 80.dp
        val clueHeight = 86.dp
        val available = (maxWidth - clueWidth - AppSpacing.xl * 2).coerceAtLeast(120.dp)
        val cell: Dp = (available / state.size.toFloat()).coerceIn(18.dp, 40.dp)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Spacer(modifier = Modifier.width(clueWidth).height(clueHeight))
                for (col in 0 until state.size) {
                    Column(
                        modifier = Modifier.width(cell).height(clueHeight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        state.colClues[col].forEach { count ->
                            Text(
                                text = "$count",
                                style = GameTextStyles.clue,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            for (row in 0 until state.size) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.width(clueWidth).height(cell),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Text(
                            text = state.rowClues[row].joinToString(" "),
                            style = GameTextStyles.clue,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            modifier = Modifier.padding(end = AppSpacing.sm),
                        )
                    }
                    for (col in 0 until state.size) {
                        val index = row * state.size + col
                        val value = state.cells.getOrElse(index) { NonogramCell.UNKNOWN }
                        val shape = MaterialTheme.shapes.extraSmall
                        val background by animateColorAsState(
                            targetValue = when (value) {
                                NonogramCell.FILLED -> MaterialTheme.colorScheme.primary
                                NonogramCell.MARKED -> MaterialTheme.colorScheme.surfaceContainerHighest
                                NonogramCell.UNKNOWN -> MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            animationSpec = tween(AppMotion.FAST, easing = AppMotion.standardEasing),
                            label = "nonogramCellBackground",
                        )
                        val outline by animateColorAsState(
                            targetValue = when (value) {
                                NonogramCell.FILLED -> MaterialTheme.colorScheme.primary
                                NonogramCell.MARKED -> MaterialTheme.colorScheme.outlineVariant
                                NonogramCell.UNKNOWN -> MaterialTheme.colorScheme.outlineVariant
                            },
                            animationSpec = tween(AppMotion.FAST, easing = AppMotion.standardEasing),
                            label = "nonogramCellOutline",
                        )
                        val fillScale by animateFloatAsState(
                            targetValue = if (value == NonogramCell.FILLED) 1f else 0.82f,
                            animationSpec = tween(AppMotion.QUICK, easing = AppMotion.standardEasing),
                            label = "nonogramFillScale",
                        )
                        val markAlpha by animateFloatAsState(
                            targetValue = if (value == NonogramCell.MARKED) 1f else 0f,
                            animationSpec = tween(AppMotion.QUICK, easing = AppMotion.standardEasing),
                            label = "nonogramMarkAlpha",
                        )
                        Box(
                            modifier = Modifier
                                .size(cell)
                                .padding(1.dp)
                                .graphicsLayer {
                                    scaleX = if (value == NonogramCell.FILLED) fillScale else 1f
                                    scaleY = if (value == NonogramCell.FILLED) fillScale else 1f
                                }
                                .clip(shape)
                                .background(background)
                                .border(BorderStroke(1.dp, outline), shape)
                                .clickable(enabled = state.canPlay) { onToggle(index) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (value == NonogramCell.MARKED) {
                                Text(
                                    text = "×",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.graphicsLayer { alpha = markAlpha },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
