package com.playbox.app.games.hanoi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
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
import com.playbox.app.ui.theme.AppControlSize
import com.playbox.app.ui.theme.AppSpacing

@Composable
fun HanoiRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: HanoiViewModel = viewModel(
        factory = HanoiViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var selectedDiskCount by rememberSaveable { mutableIntStateOf(3) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when {
        !state.hasStarted -> "选择圆盘数量后开始"
        state.showResult -> "全部圆盘已移到目标柱"
        state.selectedPeg != null -> "已选中第 ${"ABC"[state.selectedPeg ?: 0]} 根柱子，再点击目标柱"
        else -> "点击柱子拿起顶部圆盘，再点击目标柱子"
    }

    GameScaffold(
        gameName = "汉诺塔",
        score = state.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.showResult) showExitConfirmation = true else onExit()
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("圆盘", "${state.diskCount}"),
            GameStatusItem("步数", "${state.moves}"),
            GameStatusItem("最少", "${state.minMoves}"),
        ),
        onHelpRequest = { showHelp = true },
    ) {
        GameContentContainer {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(AppSpacing.md))
                HanoiBoard(
                    state = state,
                    onPegTap = viewModel::tapPeg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    listOf("起始", "辅助", "目标").forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(AppSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    AppButton(
                        onClick = viewModel::undo,
                        enabled = state.canUndo,
                        variant = AppButtonVariant.Secondary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("撤回")
                    }
                    AppButton(
                        onClick = viewModel::restart,
                        enabled = state.hasStarted && !state.showResult,
                        variant = AppButtonVariant.Tonal,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("重开")
                    }
                    AppButton(
                        onClick = viewModel::showReady,
                        enabled = state.hasStarted && !state.showResult,
                        variant = AppButtonVariant.Text,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("换难度")
                    }
                }
            }
        }
    }

    if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "汉诺塔",
            description = "把所有圆盘从起始柱移到目标柱。每次只能移动一只最上方的圆盘，大盘不能压在小盘上。",
            onStart = { viewModel.startGame(selectedDiskCount) },
            onDismissRequest = onExit,
            startLabel = "开始汉诺塔",
            showTutorial = tutorialSeen != true,
        ) {
            Text(
                text = "圆盘数量（越多越难）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(AppSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs, Alignment.CenterHorizontally),
            ) {
                HanoiEngine.SUPPORTED_DISKS.forEach { count ->
                    AppButton(
                        onClick = {
                            FeedbackController.tap()
                            selectedDiskCount = count
                        },
                        variant = if (selectedDiskCount == count) {
                            AppButtonVariant.Primary
                        } else {
                            AppButtonVariant.Tonal
                        },
                        contentPadding = PaddingValues(
                            horizontal = AppSpacing.sm,
                            vertical = AppSpacing.xs,
                        ),
                    ) {
                        Text("$count")
                    }
                }
            }
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "汉诺塔",
            helpLines = listOf(
                "点击一根柱子，拿起它最上方的圆盘；再点击另一根柱子放下。",
                "大盘不能放在小盘上，只能把圆盘放到空柱或更大的圆盘上。",
                "把全部圆盘移到最右侧的目标柱即获胜。",
                "最少步数为 2ⁿ−1；可以用撤回或重开调整思路。",
            ),
            onDismiss = { showHelp = false },
        )
    }

    if (state.showResult) {
        GameResultDialog(
            gameName = "汉诺塔",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = { viewModel.startGame(state.diskCount) },
            onExit = onExit,
            scoreLabel = "本局得分",
            details = listOf(
                "圆盘数 ${state.diskCount}",
                "步数 ${state.moves} / 最少 ${state.minMoves}",
                "本局得分 ${state.score}",
            ),
            extraActionLabel = "更换难度",
            onExtraAction = {
                selectedDiskCount = state.diskCount
                viewModel.showReady()
            },
            replayLabel = "再来一局",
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
private fun HanoiBoard(
    state: HanoiUiState,
    onPegTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outlineVariant
    val highlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    val diskPalette = remember(primary, secondary, tertiary, primaryContainer, secondaryContainer, tertiaryContainer) {
        listOf(primary, secondary, tertiary, primaryContainer, secondaryContainer, tertiaryContainer)
    }

    BoxWithConstraints(modifier = modifier) {
        val boardWidth = constraints.maxWidth.toFloat()
        val boardHeight = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val columnWidth = boardWidth / 3f
        val baseTop = boardHeight * 0.84f
        val baseHeight = boardHeight * 0.07f
        val pegTop = boardHeight * 0.17f
        val diskHeight = minOf(boardHeight * 0.075f, columnWidth * 0.16f).coerceAtLeast(18f)
        val pegRadius = (columnWidth * 0.07f).coerceIn(3f, 10f)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(state.hasStarted, state.showResult) {
                    detectTapGestures { offset ->
                        if (!state.hasStarted || state.showResult) return@detectTapGestures
                        val peg = (offset.x / (size.width / 3f)).toInt().coerceIn(0, 2)
                        onPegTap(peg)
                    }
                },
        ) {
            for (peg in 0..2) {
                val left = peg * columnWidth
                if (state.selectedPeg == peg) {
                    drawRoundRect(
                        color = highlight,
                        topLeft = Offset(left + columnWidth * 0.06f, boardHeight * 0.06f),
                        size = Size(columnWidth * 0.88f, boardHeight * 0.86f),
                        cornerRadius = CornerRadius(columnWidth * 0.10f),
                    )
                }
                val centerX = left + columnWidth / 2f
                drawRoundRect(
                    color = surfaceVariant,
                    topLeft = Offset(left + columnWidth * 0.06f, baseTop),
                    size = Size(columnWidth * 0.88f, baseHeight),
                    cornerRadius = CornerRadius(baseHeight * 0.35f),
                )
                drawLine(
                    color = outline,
                    start = Offset(centerX, pegTop),
                    end = Offset(centerX, baseTop),
                    strokeWidth = pegRadius,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
                val pegDisks = state.pegs.getOrNull(peg).orEmpty()
                pegDisks.forEachIndexed { index, disk ->
                    val widthFraction = 0.26f + 0.66f * (disk.toFloat() / state.diskCount)
                    val diskWidth = columnWidth * widthFraction
                    val diskTop = baseTop - (index + 1) * (diskHeight + 3f)
                    drawRoundRect(
                        color = diskPalette[(disk - 1) % diskPalette.size],
                        topLeft = Offset(centerX - diskWidth / 2f, diskTop),
                        size = Size(diskWidth, diskHeight),
                        cornerRadius = CornerRadius(diskHeight * 0.45f),
                    )
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.12f),
                        topLeft = Offset(centerX - diskWidth / 2f, diskTop + diskHeight * 0.62f),
                        size = Size(diskWidth, diskHeight * 0.38f),
                        cornerRadius = CornerRadius(diskHeight * 0.2f),
                    )
                }
            }
        }
    }
}
