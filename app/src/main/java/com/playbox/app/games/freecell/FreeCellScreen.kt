package com.playbox.app.games.freecell

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.feedback.FeedbackController
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.AppConfirmDialog
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.theme.GameColors
import com.playbox.app.ui.theme.GameTextStyles

/**
 * 空当接龙入口页：接入游戏大厅的路由与退出回调。
 *
 * 交互采用两段点击：先点选一张牌（牌列顶牌 / 空当格里的牌 / 收牌区顶牌），
 * 再点目标牌列、空当格或对应花色的收牌区完成移动。
 */
@Composable
fun FreeCellRouteScreen(container: AppContainer, onExit: () -> Unit) {
    val viewModel: FreeCellViewModel = viewModel(
        factory = FreeCellViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }
    var showRestartConfirmation by rememberSaveable { mutableStateOf(false) }

    val selectedCard = state.selectedCard
    val statusText = when {
        !state.hasStarted -> "点选一张牌，再点目标牌列、空当格或收牌区"
        state.won -> "四个花色全部收齐，通关成功！"
        selectedCard != null -> "已选中 ${selectedCard.label}${selectedCard.suit.symbol}，再点目标牌列、空当格或收牌区"
        else -> "点选一张牌，再点目标牌列、空当格或收牌区"
    }

    GameScaffold(
        gameName = "空当接龙",
        score = state.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.showResult) showExitConfirmation = true else onExit()
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("步数", "${state.moves}"),
            GameStatusItem("已收", "${state.foundationCount}"),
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
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                FreeCellTable(
                    state = state,
                    onTapTableau = viewModel::tapTableau,
                    onTapColumnBackground = viewModel::tapColumnBackground,
                    onTapFreeCell = viewModel::tapFreeCell,
                    onTapFoundation = viewModel::tapFoundation,
                )
                Spacer(modifier = Modifier.height(AppSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    AppButton(
                        onClick = viewModel::undo,
                        enabled = state.canPlay && state.canUndo,
                        variant = AppButtonVariant.Secondary,
                        modifier = Modifier.weight(1f),
                    ) { Text("撤销") }
                    AppButton(
                        onClick = { showRestartConfirmation = true },
                        enabled = state.canPlay,
                        variant = AppButtonVariant.Secondary,
                        modifier = Modifier.weight(1f),
                    ) { Text("重新发牌") }
                }
            }
        }
    }

    if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "空当接龙",
            description = "经典 52 张空当接龙：开局全部明牌分成 8 列，顶部左侧 4 格是空当格（每格只能暂存 1 张牌），右侧 4 格是收牌区。点选一张牌，再点目标牌列、空当格或收牌区移动；牌列按红黑交替递减叠放，四个花色从 A 到 K 收齐即获胜。",
            onStart = viewModel::startGame,
            onDismissRequest = onExit,
            startLabel = "开始发牌",
            showTutorial = tutorialSeen != true,
        ) {
            Text(
                text = "只有牌列顶牌可以移动；步数越少得分越高。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "空当接龙",
            helpLines = listOf(
                "目标：把四种花色的牌从 A 到 K 依次收进顶部右侧的收牌区。",
                "开局 52 张牌全部明牌、平均分成 8 列；顶部左侧 4 格为空当格（每格只能暂存 1 张牌），右侧 4 格为收牌区。",
                "牌列中只能移动每列最上面的一张牌；移到另一列时，必须比目标牌小 1 且红黑交替；空列可以放任意牌。",
                "点选一张牌后，再点目标牌列、空当格或对应花色的收牌区即可移动；收牌区必须从 A 开始按顺序收。",
                "可以把牌列顶牌或空当格里的牌移回收牌区/牌列，也可以把收牌区顶牌取回；点“撤销”可无限回退。",
                "所有牌都收进收牌区即获胜；步数越少得分越高（1000 - 步数×5，最低 100 分）。",
            ),
            onDismiss = { showHelp = false },
        )
    }

    if (state.showResult) {
        GameResultDialog(
            gameName = "空当接龙",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            scoreLabel = "本局得分",
            details = listOf(
                "共 ${state.moves} 步",
                "收齐 ${state.foundationCount} / 52 张牌",
            ),
            replayLabel = "再来一局",
        )
    }

    if (showRestartConfirmation) {
        AppConfirmDialog(
            title = "重新发牌？",
            text = "当前牌局会丢失，并重新洗牌开始新的一局。",
            confirmLabel = "重新发牌",
            dismissLabel = "继续当前牌局",
            onConfirm = {
                showRestartConfirmation = false
                viewModel.restart()
            },
            onDismiss = { showRestartConfirmation = false },
            destructive = true,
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
private fun FreeCellTable(
    state: FreeCellUiState,
    onTapTableau: (Int, Int) -> Unit,
    onTapColumnBackground: (Int) -> Unit,
    onTapFreeCell: (Int) -> Unit,
    onTapFoundation: (Int) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gap = AppSpacing.xs
        val cardWidth: Dp = ((maxWidth - gap * 7) / 8f).coerceIn(30.dp, 52.dp)
        val cardHeight: Dp = cardWidth * 1.42f
        val step: Dp = (cardHeight * 0.4f).coerceAtLeast(18.dp)
        val maxCards = state.tableau.maxOfOrNull { it.size } ?: 0
        val tableauHeight: Dp = cardHeight + step * (maxCards - 1).coerceAtLeast(0).toFloat()
        val shape = MaterialTheme.shapes.small

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "空当格",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "收牌区 A→K",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                for (index in 0 until FREE_CELL_COUNT) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        FreeCellSlot(
                            index = index,
                            state = state,
                            cardWidth = cardWidth,
                            cardHeight = cardHeight,
                            shape = shape,
                            onTap = { onTapFreeCell(index) },
                        )
                    }
                }
                for (index in 0 until FOUNDATION_COUNT) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        FoundationSlot(
                            index = index,
                            state = state,
                            cardWidth = cardWidth,
                            cardHeight = cardHeight,
                            shape = shape,
                            onTap = { onTapFoundation(index) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(AppSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Top,
            ) {
                for (column in 0 until TABLEAU_COUNT) {
                    val pile = state.tableau.getOrNull(column).orEmpty()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(tableauHeight)
                            .clickable(enabled = state.canPlay) { onTapColumnBackground(column) },
                    ) {
                        if (pile.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .size(cardWidth, cardHeight)
                                    .clip(shape)
                                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "空",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier.align(Alignment.TopCenter),
                                verticalArrangement = Arrangement.spacedBy(-(cardHeight - step)),
                            ) {
                                pile.forEachIndexed { index, card ->
                                    val selected = state.selected == FreeCellSelection.Tableau(column) &&
                                        index == pile.lastIndex
                                    FreeCellCardView(
                                        card = card,
                                        cardWidth = cardWidth,
                                        cardHeight = cardHeight,
                                        shape = shape,
                                        selected = selected,
                                        onClick = { onTapTableau(column, index) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FreeCellSlot(
    index: Int,
    state: FreeCellUiState,
    cardWidth: Dp,
    cardHeight: Dp,
    shape: Shape,
    onTap: () -> Unit,
) {
    val card = state.freeCells.getOrNull(index)
    if (card != null) {
        FreeCellCardView(
            card = card,
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            shape = shape,
            selected = state.selected == FreeCellSelection.FreeCellSlot(index),
            onClick = onTap,
        )
    } else {
        Box(
            modifier = Modifier
                .size(cardWidth, cardHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape)
                .clickable(enabled = state.canPlay, onClick = onTap),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "空",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

@Composable
private fun FoundationSlot(
    index: Int,
    state: FreeCellUiState,
    cardWidth: Dp,
    cardHeight: Dp,
    shape: Shape,
    onTap: () -> Unit,
) {
    val top = state.foundations.getOrNull(index)?.lastOrNull()
    if (top != null) {
        FreeCellCardView(
            card = top,
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            shape = shape,
            selected = state.selected == FreeCellSelection.Foundation(index),
            onClick = onTap,
        )
    } else {
        Box(
            modifier = Modifier
                .size(cardWidth, cardHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape)
                .clickable(enabled = state.canPlay, onClick = onTap),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = FreeCellSuit.entries[index].symbol,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

@Composable
private fun FreeCellCardView(
    card: FreeCellCard,
    cardWidth: Dp,
    cardHeight: Dp,
    shape: Shape,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        GameColors.KlondikeFaceBorder
    }
    val borderWidth = if (selected) 2.dp else 1.dp
    Box(
        modifier = Modifier
            .size(cardWidth, cardHeight)
            .clip(shape)
            .background(GameColors.KlondikeFace)
            .border(BorderStroke(borderWidth, borderColor), shape)
            .clickable(enabled = true, onClick = onClick)
            .padding(3.dp),
    ) {
        val color = if (card.isRed) GameColors.KlondikeRed else GameColors.KlondikeInk
        Text(
            text = "${card.label}${card.suit.symbol}",
            style = GameTextStyles.cardRankSmall,
            color = color,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = card.suit.symbol,
            style = GameTextStyles.cardSuit,
            color = color,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}
