package com.playbox.app.games.mastermind

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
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
import com.playbox.app.ui.theme.AppElevation
import com.playbox.app.ui.theme.AppMotion
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.theme.GameColors

@Composable
fun MastermindRouteScreen(container: AppContainer, onExit: () -> Unit) {
    val viewModel: MastermindViewModel = viewModel(
        factory = MastermindViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when {
        !state.hasStarted -> "选 4 个颜色，再提交猜测"
        state.won -> "密码破解成功"
        state.lost -> "猜测次数已用完"
        else -> "点击颜色填入色位，再提交；点击已填色位可移除"
    }

    GameScaffold(
        gameName = "珠玑妙算",
        score = state.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.showResult) showExitConfirmation = true else onExit()
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("剩余次数", "${state.remainingAttempts}"),
            GameStatusItem("已猜", "${state.guesses.size}"),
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

                Text(
                    text = "当前猜测（点击圆点移除）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md, Alignment.CenterHorizontally),
                ) {
                    repeat(MastermindEngine.PEG_COUNT) { index ->
                        val color = state.current.getOrNull(index)
                        val slotScale by animateFloatAsState(
                            targetValue = if (color != null) 1f else 0.86f,
                            animationSpec = tween(AppMotion.QUICK, easing = AppMotion.standardEasing),
                            label = "mastermindSlotScale",
                        )
                        Box(
                            modifier = Modifier
                                .size(AppControlSize.minTouch)
                                .graphicsLayer {
                                    scaleX = slotScale
                                    scaleY = slotScale
                                }
                                .clip(CircleShape)
                                .background(
                                    if (color != null) {
                                        GameColors.MastermindColors[color.ordinal]
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                )
                                .border(
                                    BorderStroke(
                                        width = 2.dp,
                                        color = if (color != null) {
                                            MaterialTheme.colorScheme.outline
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                    ),
                                    CircleShape,
                                )
                                .clickable(enabled = state.canPlay && index < state.current.size) {
                                    viewModel.removeSlot(index)
                                },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(AppSpacing.md))

                Text(
                    text = "可选颜色",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    MastermindColor.entries.take(state.difficulty.colorCount).forEach { color ->
                        AppButton(
                            onClick = { viewModel.selectColor(color) },
                            enabled = state.canPickColor,
                            variant = AppButtonVariant.Tonal,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = AppSpacing.xs),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(GameColors.MastermindColors[color.ordinal]),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(color.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(AppSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    AppButton(
                        onClick = viewModel::clearCurrent,
                        enabled = state.canPlay && state.current.isNotEmpty(),
                        variant = AppButtonVariant.Secondary,
                        modifier = Modifier.weight(1f),
                    ) { Text("清空") }
                    AppButton(
                        onClick = viewModel::submit,
                        enabled = state.canSubmit,
                        variant = AppButtonVariant.Primary,
                        modifier = Modifier.weight(2f),
                    ) { Text("提交猜测") }
                }

                Spacer(modifier = Modifier.height(AppSpacing.lg))
                Text(
                    text = "猜测记录",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                if (state.guesses.isEmpty()) {
                    Text(
                        text = "还没有猜测记录。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "位置对 = 颜色和位置都正确\n颜色对 = 颜色正确，但位置不对",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = AppSpacing.sm),
                    )
                    state.guesses.forEachIndexed { index, guess ->
                        GuessRecordRow(index = index, guess = guess)
                    }
                }
            }
        }
    }

    if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "珠玑妙算",
            description = "密码由 4 个彩色圆珠组成，颜色可以重复。每次提交后，位置对表示颜色和位置都正确，颜色对表示颜色正确但位置不对；在限定次数内猜中全部位置即获胜。",
            onStart = viewModel::startGame,
            onDismissRequest = onExit,
            startLabel = "开始猜密码",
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
                MastermindDifficulty.entries.forEach { difficulty ->
                    AppButton(
                        onClick = { viewModel.selectDifficulty(difficulty) },
                        variant = if (state.difficulty == difficulty) {
                            AppButtonVariant.Primary
                        } else {
                            AppButtonVariant.Tonal
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = AppSpacing.xs, vertical = AppSpacing.sm),
                    ) { Text("${difficulty.label} ${difficulty.maxAttempts}次") }
                }
            }
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            Text(
                text = "难度越高可用颜色越多，猜测次数越少。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "珠玑妙算",
            helpLines = listOf(
                "密码由 4 个彩色圆珠组成，颜色可以重复。",
                "每轮选择 4 个颜色并提交；点击已填色位可以移除，再重新选择。",
                "位置对 = 颜色和位置都正确；颜色对 = 颜色正确但位置不同。",
                "在限定次数内让位置对达到 4 个即破解密码；尝试次数越少得分越高。",
            ),
            onDismiss = { showHelp = false },
        )
    }

    if (state.showResult) {
        val secretLabels = viewModel.revealSecret().joinToString(" ") { it.label }
        GameResultDialog(
            gameName = "珠玑妙算",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            scoreLabel = "本局得分",
            details = listOf(
                "难度 ${state.difficulty.label}",
                "密码 $secretLabels",
                "共猜 ${state.guesses.size} 次",
            ),
            extraActionLabel = "更换难度",
            onExtraAction = viewModel::showReady,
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
private fun GuessRecordRow(index: Int, guess: MastermindGuess) {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }
    val alpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(AppMotion.NORMAL, easing = AppMotion.standardEasing),
        label = "mastermindGuessAlpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.88f,
        animationSpec = tween(AppMotion.NORMAL, easing = AppMotion.standardEasing),
        label = "mastermindGuessScale",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            },
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${index + 1}.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
            guess.colors.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(GameColors.MastermindColors[color.ordinal]),
                )
            }
        }
        FeedbackChip(
            label = "位置对",
            count = guess.feedback.black,
            container = MaterialTheme.colorScheme.primary,
            content = MaterialTheme.colorScheme.onPrimary,
        )
        FeedbackChip(
            label = "颜色对",
            count = guess.feedback.white,
            container = MaterialTheme.colorScheme.tertiaryContainer,
            content = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

@Composable
private fun FeedbackChip(
    label: String,
    count: Int,
    container: Color,
    content: Color,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = container,
        contentColor = content,
        tonalElevation = AppElevation.flat,
    ) {
        Text(
            text = "$label $count",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = AppSpacing.xs, vertical = AppSpacing.xxs),
        )
    }
}
