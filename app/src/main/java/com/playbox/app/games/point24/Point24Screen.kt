package com.playbox.app.games.point24

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.feedback.FeedbackController
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.AppCard
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem
import com.playbox.app.ui.theme.AppSpacing

@Composable
fun Point24RouteScreen(container: AppContainer, onExit: () -> Unit) {
    val viewModel: Point24ViewModel = viewModel(
        factory = Point24ViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when {
        !state.hasStarted -> "选两张牌，再选一个运算符"
        state.isWon -> "已凑出 24 点"
        state.isDeadEnd -> "当前牌面已无法凑出 24"
        state.selectedIds.isEmpty() -> "先选第一张牌"
        state.selectedIds.size == 1 -> "再选第二张牌（第一张作为左数）"
        else -> "两张牌已选好，选择一个运算符"
    }

    GameScaffold(
        gameName = "24 点",
        score = state.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.showResult) showExitConfirmation = true else onExit()
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("合成", "${state.combines}"),
            GameStatusItem("提示", "${state.hintsUsed}"),
            GameStatusItem("步数", "${state.combines + state.hintsUsed}"),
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
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    state.cards.chunked(2).forEach { rowCards ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            rowCards.forEach { card ->
                                val order = state.selectedIds.indexOf(card.id)
                                AppCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 140.dp),
                                    containerColor = if (order >= 0) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    onClick = if (state.canPick) {
                                        { viewModel.selectCard(card.id) }
                                    } else {
                                        null
                                    },
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = AppSpacing.sm),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = card.display,
                                            style = MaterialTheme.typography.displaySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (order >= 0) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (order >= 0) {
                                            Text(
                                                text = if (order == 0) "左数" else "右数",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowCards.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AppSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    Point24Operator.entries.forEach { operator ->
                        AppButton(
                            onClick = {
                                FeedbackController.tap()
                                viewModel.combine(operator)
                            },
                            enabled = state.canCombine,
                            variant = AppButtonVariant.Primary,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(
                                horizontal = AppSpacing.xs,
                                vertical = AppSpacing.sm,
                            ),
                        ) {
                            Text(
                                text = operator.symbol,
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        }
                    }
                }

                if (state.lastOperation != null) {
                    Spacer(modifier = Modifier.height(AppSpacing.sm))
                    Text(
                        text = "上一步：${state.lastOperation}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.hintText != null) {
                    Spacer(modifier = Modifier.height(AppSpacing.sm))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ) {
                        Text(
                            text = state.hintText + if (state.hintHasMoreSteps) "（照做后可再点提示）" else "",
                            modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                if (state.notice != null) {
                    Spacer(modifier = Modifier.height(AppSpacing.sm))
                    Text(
                        text = state.notice.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                if (state.isDeadEnd) {
                    Spacer(modifier = Modifier.height(AppSpacing.sm))
                    Text(
                        text = "可以撤销一步、重置本题，或换一题重新开始。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(AppSpacing.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    AppButton(
                        onClick = viewModel::undo,
                        enabled = state.canUndo,
                        variant = AppButtonVariant.Secondary,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = AppSpacing.xs, vertical = AppSpacing.sm),
                    ) { Text("撤销") }
                    AppButton(
                        onClick = viewModel::reset,
                        enabled = state.canReset,
                        variant = AppButtonVariant.Tonal,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = AppSpacing.xs, vertical = AppSpacing.sm),
                    ) { Text("重置") }
                    AppButton(
                        onClick = viewModel::requestHint,
                        enabled = state.canHint,
                        variant = AppButtonVariant.Tonal,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = AppSpacing.xs, vertical = AppSpacing.sm),
                    ) { Text("提示") }
                    AppButton(
                        onClick = viewModel::nextPuzzle,
                        enabled = state.hasStarted && !state.showResult,
                        variant = AppButtonVariant.Text,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = AppSpacing.xs, vertical = AppSpacing.sm),
                    ) { Text("换一题") }
                }
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                Text(
                    text = "得分 = 1000 − 合成次数×40 − 提示次数×80，最低 100 分",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "24点",
            description = "用四张牌上的数字，通过加、减、乘、除算出 24。每步合成两张牌，第一张作为左数。",
            onStart = viewModel::startGame,
            onDismissRequest = onExit,
            startLabel = "开始算 24",
            showTutorial = tutorialSeen != true,
        )
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "24 点",
            helpLines = listOf(
                "先点一张牌，再点第二张牌；第一张是左数，第二张是右数。",
                "选好两张后，点击 +、−、×、÷ 合成成一张新牌。",
                "合成结果会留在牌面中，直到只剩一张牌；结果为 24 即获胜。",
                "除数为 0 的操作不会生效；撤销只退回牌面，不返还已用的合成或提示次数。",
                "同一牌面重复查看提示不重复扣分；每用一次合成或提示都会降低本题得分。",
            ),
            onDismiss = { showHelp = false },
        )
    }

    if (state.showResult) {
        GameResultDialog(
            gameName = "24 点",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::nextPuzzle,
            onExit = onExit,
            scoreLabel = "本局得分",
            details = listOf(
                "题目 ${state.puzzle.joinToString(" ")}",
                "合成 ${state.combines} 次",
                "提示 ${state.hintsUsed} 次",
            ),
            replayLabel = "下一题",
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
