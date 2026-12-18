package com.playbox.app.games.klondike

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

@Composable
fun KlondikeRouteScreen(container: AppContainer, onExit: () -> Unit) {
    val viewModel: KlondikeViewModel = viewModel(
        factory = KlondikeViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }
    var showRestartConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when {
        !state.hasStarted -> "点击牌堆抽牌，点选明牌后再点目标牌列"
        state.won -> "全部花色已收齐"
        else -> "点牌堆抽牌；点选明牌后点目标牌列或收牌区；点空列移动 K"
    }

    GameScaffold(
        gameName = "纸牌接龙",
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
            GameStatusItem("牌堆", "${state.stockCount}"),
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
                Spacer(modifier = Modifier.height(AppSpacing.md))
                KlondikeTable(
                    state = state,
                    onTapStock = viewModel::tapStock,
                    onTapWaste = viewModel::tapWaste,
                    onTapFoundation = viewModel::tapFoundation,
                    onTapTableau = viewModel::tapTableau,
                    onTapColumnBackground = viewModel::tapColumnBackground,
                )
                Spacer(modifier = Modifier.height(AppSpacing.lg))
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
                        onClick = viewModel::autoFoundation,
                        enabled = state.canPlay && state.canAutoFoundation,
                        variant = AppButtonVariant.Tonal,
                        modifier = Modifier.weight(1f),
                    ) { Text("自动收牌") }
                    AppButton(
                        onClick = { showRestartConfirmation = true },
                        enabled = state.canPlay,
                        variant = AppButtonVariant.Secondary,
                        modifier = Modifier.weight(1f),
                    ) { Text("换一局") }
                }
            }
        }
    }

    if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "纸牌接龙",
            description = "把四种花色的牌从 A 到 K 依次收进右上角收牌区。点击牌堆抽牌，牌堆抽完可回收；点选一张明牌或一组交替颜色的牌叠，再点目标牌列或收牌区移动；K 可以移入空列。",
            onStart = viewModel::startGame,
            onDismissRequest = onExit,
            startLabel = "开始发牌",
            showTutorial = tutorialSeen != true,
        ) {
            Text(
                text = "红色与黑色交替递减的牌叠可以整组移动。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "纸牌接龙",
            helpLines = listOf(
                "目标：把四种花色从 A 到 K 依次放进右上角收牌区。",
                "点击左上角牌堆抽一张牌到废牌堆；牌堆抽完后点击可回收废牌。",
                "点击一张明牌（或一组连续交替颜色的牌叠）选中，再点目标牌列顶牌移动；目标需比移入牌大 1 且颜色相反。",
                "只有 K 可以移入空列；点击牌列空白处也可以作为目标。",
                "点击收牌区可以放入当前选中的单张牌；不够点数时不能放。",
                "“自动收牌”会把当前可收的牌依次收走；步数越少得分越高。",
            ),
            onDismiss = { showHelp = false },
        )
    }

    if (state.showResult) {
        GameResultDialog(
            gameName = "纸牌接龙",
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
            title = "换一局？",
            text = "当前牌局会丢失，并重新发牌。",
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
private fun KlondikeTable(
    state: KlondikeUiState,
    onTapStock: () -> Unit,
    onTapWaste: () -> Unit,
    onTapFoundation: (Int) -> Unit,
    onTapTableau: (Int, Int) -> Unit,
    onTapColumnBackground: (Int) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gap = AppSpacing.xs
        val cardWidth: Dp = ((maxWidth - gap * 6) / 7f).coerceIn(36.dp, 56.dp)
        val cardHeight: Dp = cardWidth * 1.42f
        val step: Dp = 22.dp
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
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                StockPile(
                    state = state,
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    shape = shape,
                    onTap = onTapStock,
                )
                WastePile(
                    state = state,
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    shape = shape,
                    onTap = onTapWaste,
                )
                Spacer(modifier = Modifier.weight(1f))
                for (index in 0 until 4) {
                    FoundationPile(
                        index = index,
                        state = state,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        shape = shape,
                        onTap = { onTapFoundation(index) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(AppSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Top,
            ) {
                for (column in 0 until 7) {
                    val pile = state.tableau[column]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(tableauHeight)
                            .clickable(enabled = state.canPlay) { onTapColumnBackground(column) },
                    ) {
                        if (pile.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(cardHeight)
                                    .clip(shape)
                                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "K",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(-(cardHeight - step)),
                            ) {
                                pile.forEachIndexed { index, card ->
                                    val selected = when (val selection = state.selected) {
                                        is KlondikeSelection.Tableau ->
                                            selection.column == column && index >= selection.cardIndex
                                        else -> false
                                    }
                                    KlondikeCardView(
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
private fun StockPile(
    state: KlondikeUiState,
    cardWidth: Dp,
    cardHeight: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    onTap: () -> Unit,
) {
    val canDraw = state.canPlay && state.canDraw
    Box(
        modifier = Modifier
            .size(cardWidth, cardHeight)
            .clip(shape)
            .background(GameColors.KlondikeBack)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(enabled = canDraw, onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        when {
            state.stockCount > 0 -> Text(
                text = "${state.stockCount}",
                style = GameTextStyles.cardRankSmall,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            state.waste.isNotEmpty() -> Text(
                text = "↻",
                style = GameTextStyles.cardRank,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            else -> Text(
                text = "空",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun WastePile(
    state: KlondikeUiState,
    cardWidth: Dp,
    cardHeight: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    onTap: () -> Unit,
) {
    val top = state.wasteTop
    if (top == null) {
        Box(
            modifier = Modifier
                .size(cardWidth, cardHeight)
                .clip(shape)
                .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape),
        )
    } else {
        KlondikeCardView(
            card = top,
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            shape = shape,
            selected = state.selected == KlondikeSelection.Waste,
            onClick = onTap,
        )
    }
}

@Composable
private fun FoundationPile(
    index: Int,
    state: KlondikeUiState,
    cardWidth: Dp,
    cardHeight: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    onTap: () -> Unit,
) {
    val top = state.foundations.getOrNull(index)?.lastOrNull()
    if (top != null) {
        KlondikeCardView(
            card = top,
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            shape = shape,
            selected = false,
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
                text = KlondikeSuit.entries[index].symbol,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

@Composable
private fun KlondikeCardView(
    card: KlondikeCard,
    cardWidth: Dp,
    cardHeight: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        GameColors.KlondikeFaceBorder
    }
    val borderWidth = if (selected) 2.dp else 1.dp
    if (!card.faceUp) {
        Box(
            modifier = Modifier
                .size(cardWidth, cardHeight)
                .clip(shape)
                .background(GameColors.KlondikeBack)
                .border(BorderStroke(1.dp, GameColors.KlondikeBackPattern), shape)
                .clickable(enabled = true, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(cardWidth * 0.55f, cardHeight * 0.55f)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .border(BorderStroke(1.dp, GameColors.KlondikeBackPattern), MaterialTheme.shapes.extraSmall),
            )
        }
        return
    }
    Box(
        modifier = Modifier
            .size(cardWidth, cardHeight)
            .clip(shape)
            .background(GameColors.KlondikeFace)
            .border(BorderStroke(borderWidth, borderColor), shape)
            .clickable(enabled = true, onClick = onClick)
            .padding(3.dp),
    ) {
        val color = if (card.red) GameColors.KlondikeRed else GameColors.KlondikeInk
        Text(
            text = "${card.label}${card.suit.symbol}",
            style = GameTextStyles.cardRankSmall,
            color = color,
            maxLines = 1,
        )
        Text(
            text = card.suit.symbol,
            style = GameTextStyles.cardSuit,
            color = color,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}
