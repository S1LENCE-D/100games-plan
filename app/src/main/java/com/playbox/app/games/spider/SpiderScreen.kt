package com.playbox.app.games.spider

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.text.style.TextOverflow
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

/** 手机竖屏下 10 列并排的最小牌宽；更窄时改用横向滚动，保证点数可读。 */
private val MIN_CARD_WIDTH = 30.dp

/** 牌宽高比，接近标准扑克牌比例。 */
private const val CARD_HEIGHT_RATIO = 1.4f

/** 暗牌之间露出的高度比例（只露出牌背顶部一条）。 */
private const val FACE_DOWN_STEP_RATIO = 0.2f

/** 明牌之间露出的高度比例，保证每张明牌都能被点到。 */
private const val FACE_UP_STEP_RATIO = 0.42f

@Composable
fun SpiderRouteScreen(container: AppContainer, onExit: () -> Unit) {
    val viewModel: SpiderViewModel = viewModel(
        factory = SpiderViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }
    var showRestartConfirmation by rememberSaveable { mutableStateOf(false) }

    GameScaffold(
        gameName = "蜘蛛纸牌",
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
            GameStatusItem("已完成", "${state.completedSets}/${SpiderEngine.SETS_TO_WIN}"),
        ),
        onHelpRequest = { showHelp = true },
    ) {
        GameContentContainer {
            Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = spiderStatusText(state),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                SpiderTableau(
                    state = state,
                    onTapCard = viewModel::tapCard,
                    onTapColumnBackground = viewModel::tapColumnBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                Spacer(modifier = Modifier.height(AppSpacing.sm))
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
                        onClick = viewModel::tapStock,
                        enabled = state.canPlay && state.canDeal,
                        variant = AppButtonVariant.Primary,
                        modifier = Modifier.weight(1.2f),
                    ) { Text(if (state.stockCount > 0) "发牌" else "牌堆已空") }
                    AppButton(
                        onClick = { showRestartConfirmation = true },
                        enabled = state.hasStarted && !state.showResult,
                        variant = AppButtonVariant.Secondary,
                        modifier = Modifier.weight(1f),
                    ) { Text("换一局") }
                }
            }
        }
    }

    if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "蜘蛛纸牌",
            description = "104 张黑桃分成 10 列，目标是收齐 8 组从 K 到 A 的连续牌。点一张明牌会选中它到列顶的连续牌组，再点目标牌列放下；空列可以放任意牌组，牌堆每次给每列各发 1 张，有空列时不能发牌。",
            onStart = viewModel::startGame,
            onDismissRequest = onExit,
            startLabel = "开始发牌",
            showTutorial = tutorialSeen != true,
        ) {
            Text(
                text = "单花色（黑桃）· 8 组 K→A 获胜 · 无限撤销",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "蜘蛛纸牌",
            helpLines = listOf(
                "目标：把 8 组从 K 到 A 的连续牌收进完成区，收齐 8 组即获胜。",
                "本玩法为单花色（黑桃）入门版，共 104 张牌；牌列中从某张明牌到列顶连续递减的整段牌可以一起移动。",
                "移动：把选中的牌组放到比组头大 1 的牌上（例如 8、7 放到 9 上）；空列可以放任意牌组。",
                "选牌：先点牌列中的一张明牌选中整段牌组，再点目标牌列的顶牌或空列放下；再点一次已选中的牌可取消选中，点其他可选的明牌会改选该段。",
                "发牌：点“发牌”给 10 列各发 1 张明牌；有空列时不能发牌，牌堆发完为止。",
                "收牌：牌列顶部出现 K→A 的连续 13 张同花色牌时会自动收走，并计为完成 1 组；下方若有牌会自动翻开。",
                "计分：基础 1000 分，每完成 1 组 +${SpiderEngine.SET_BONUS} 分，每移动或发牌一次 -${SpiderEngine.MOVE_PENALTY} 分，最低 ${SpiderEngine.MIN_SCORE} 分。",
                "支持无限撤销；换一局或退出会放弃当前进度。",
            ),
            onDismiss = { showHelp = false },
        )
    }

    if (showRestartConfirmation) {
        AppConfirmDialog(
            title = "换一局？",
            text = "当前牌局会被放弃，并重新洗牌发一副新的蜘蛛纸牌。",
            confirmLabel = "重新发牌",
            dismissLabel = "继续当前牌局",
            onConfirm = {
                showRestartConfirmation = false
                FeedbackController.tap()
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

    if (state.showResult) {
        GameResultDialog(
            gameName = "蜘蛛纸牌",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            scoreLabel = "本局得分",
            details = listOf(
                "完成牌组：${state.completedSets} / ${SpiderEngine.SETS_TO_WIN} 组",
                "共走：${state.moves} 步",
                "剩余牌堆：${state.stockCount} 张",
            ),
            replayLabel = "再来一局",
        )
    }
}

/** 根据当前牌面生成一行操作提示，固定两行高度避免牌面跳动。 */
private fun spiderStatusText(state: SpiderUiState): String = when {
    !state.hasStarted -> "单花色蜘蛛纸牌：收齐 8 组 K→A 即获胜"
    state.won -> "8 组 K→A 全部收齐，恭喜通关！"
    state.selected != null -> {
        val card = state.selectedCard
        if (card != null) {
            "已选中 ${card.label}${card.suit.symbol} 起的 ${state.selectedRunSize} 张，点击目标牌列放下"
        } else {
            "已选中一段牌组，点击目标牌列放下"
        }
    }
    state.hasEmptyColumn && state.stockCount > 0 -> "有空列时不能发牌，先移动牌组把空列填上"
    state.stockCount == 0 -> "牌堆已发完，继续整理牌列或撤销"
    else -> "点明牌选中连续牌组，再点目标牌列；发牌会给每列各发 1 张"
}

/**
 * 10 列牌列。竖屏优先让 10 列一屏放下：按可用宽度计算窄牌宽，
 * 极窄屏幕才启用横向滚动；牌列过长时牌面区域可纵向滚动。
 */
@Composable
private fun SpiderTableau(
    state: SpiderUiState,
    onTapCard: (Int, Int) -> Unit,
    onTapColumnBackground: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selection = state.selected
    val selectedColumn = selection?.column
    val targetRank = selection?.let { current ->
        state.tableau.getOrNull(current.column)?.getOrNull(current.cardIndex)?.rank?.value
    }?.plus(1)
    BoxWithConstraints(modifier = modifier) {
        val gap = AppSpacing.xxs
        val columnCount = SpiderEngine.COLUMN_COUNT
        val fitWidth = (maxWidth - gap * (columnCount - 1)) / columnCount.toFloat()
        val cardWidth = fitWidth.coerceAtLeast(MIN_CARD_WIDTH)
        val scrollable = fitWidth < MIN_CARD_WIDTH
        val cardHeight = cardWidth * CARD_HEIGHT_RATIO
        val faceDownStep = cardHeight * FACE_DOWN_STEP_RATIO
        val faceUpStep = cardHeight * FACE_UP_STEP_RATIO
        val boardHeight = state.tableau.maxOfOrNull { pile ->
            columnHeight(pile, cardHeight, faceDownStep, faceUpStep)
        } ?: cardHeight
        val verticalScrollState = rememberScrollState()
        val horizontalScrollState = rememberScrollState()
        val rowModifier = if (scrollable) {
            Modifier.horizontalScroll(horizontalScrollState)
        } else {
            Modifier.fillMaxWidth()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScrollState),
        ) {
            Row(
                modifier = rowModifier.height(boardHeight),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Top,
            ) {
                state.tableau.forEachIndexed { column, pile ->
                    val isTarget = selectedColumn != null &&
                        targetRank != null &&
                        column != selectedColumn &&
                        (pile.isEmpty() || (pile.last().faceUp && pile.last().rank.value == targetRank))
                    SpiderColumn(
                        pile = pile,
                        column = column,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        faceDownStep = faceDownStep,
                        faceUpStep = faceUpStep,
                        selection = selection,
                        isTarget = isTarget,
                        canPlay = state.canPlay,
                        onTapCard = onTapCard,
                        onTapColumnBackground = onTapColumnBackground,
                    )
                }
            }
            Spacer(modifier = Modifier.height(AppSpacing.sm))
        }
    }
}

/** 单列牌列：从底到顶按重叠步长绝对定位每张牌，后画的牌压在先画的牌上。 */
@Composable
private fun SpiderColumn(
    pile: List<SpiderCard>,
    column: Int,
    cardWidth: Dp,
    cardHeight: Dp,
    faceDownStep: Dp,
    faceUpStep: Dp,
    selection: SpiderSelection?,
    isTarget: Boolean,
    canPlay: Boolean,
    onTapCard: (Int, Int) -> Unit,
    onTapColumnBackground: (Int) -> Unit,
) {
    val pileHeight = columnHeight(pile, cardHeight, faceDownStep, faceUpStep)
    Box(modifier = Modifier.width(cardWidth).height(pileHeight)) {
        if (pile.isEmpty()) {
            EmptyColumn(
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                isTarget = isTarget,
                enabled = canPlay,
                onClick = { onTapColumnBackground(column) },
            )
        } else {
            var offsetY = 0.dp
            pile.forEachIndexed { index, card ->
                val selected = selection != null && selection.column == column && index >= selection.cardIndex
                val targetTop = isTarget && index == pile.lastIndex
                SpiderCardView(
                    card = card,
                    width = cardWidth,
                    height = cardHeight,
                    selected = selected,
                    targetTop = targetTop,
                    enabled = canPlay,
                    onClick = { onTapCard(column, index) },
                    modifier = Modifier.offset(y = offsetY),
                )
                if (index < pile.lastIndex) {
                    offsetY += if (card.faceUp) faceUpStep else faceDownStep
                }
            }
        }
    }
}

/** 牌列总高度：除最后一张牌外，每张牌只露出一个步长的高度。 */
private fun columnHeight(
    pile: List<SpiderCard>,
    cardHeight: Dp,
    faceDownStep: Dp,
    faceUpStep: Dp,
): Dp {
    if (pile.isEmpty()) return cardHeight
    var height = 0.dp
    pile.forEachIndexed { index, card ->
        height += when {
            index == pile.lastIndex -> cardHeight
            card.faceUp -> faceUpStep
            else -> faceDownStep
        }
    }
    return height
}

/** 一张牌：正面显示点数和花色，背面显示牌背与顶部装饰条。 */
@Composable
private fun SpiderCardView(
    card: SpiderCard,
    width: Dp,
    height: Dp,
    selected: Boolean,
    targetTop: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.extraSmall
    val borderWidth = if (selected || targetTop) 2.dp else 1.dp
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        targetTop -> MaterialTheme.colorScheme.tertiary
        card.faceUp -> GameColors.KlondikeFaceBorder
        else -> GameColors.KlondikeBackPattern
    }
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(if (card.faceUp) GameColors.KlondikeFace else GameColors.KlondikeBack)
            .border(BorderStroke(borderWidth, borderColor), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(AppSpacing.xxs),
    ) {
        if (card.faceUp) {
            val ink = if (card.isRed) GameColors.KlondikeRed else GameColors.KlondikeInk
            Text(
                text = card.label,
                style = GameTextStyles.cardRankSmall,
                color = ink,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.align(Alignment.TopStart),
            )
            Text(
                text = card.suit.symbol,
                style = GameTextStyles.cardSuitSmall,
                color = ink,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(GameColors.KlondikeBackPattern, MaterialTheme.shapes.extraSmall),
            )
        }
    }
}

/** 空列占位：提示可把选中牌组放到这里；被选为目标时高亮边框。 */
@Composable
private fun EmptyColumn(
    cardWidth: Dp,
    cardHeight: Dp,
    isTarget: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.extraSmall
    Box(
        modifier = Modifier
            .size(width = cardWidth, height = cardHeight)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
            .border(
                BorderStroke(
                    if (isTarget) 2.dp else 1.dp,
                    if (isTarget) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
                ),
                shape,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "空列",
            style = MaterialTheme.typography.labelSmall,
            color = if (isTarget) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}
