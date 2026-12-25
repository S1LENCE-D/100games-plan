package com.playbox.app.games.match3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameBoardFrame
import com.playbox.app.ui.components.game.GameButtonContent
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem
import com.playbox.app.ui.theme.AppMotion
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.theme.GameColors
import com.playbox.app.ui.theme.GameTextStyles
import com.playbox.app.ui.theme.tabularNumbers
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** 棋盘格之间的间隙占格子边长的比例。 */
private const val CELL_GAP_RATIO = 0.06f

/** 棋盘格圆角占格子边长的比例。 */
private const val CELL_CORNER_RATIO = 0.22f

/** 宝石半径占格子边长的比例。 */
private const val GEM_RADIUS_RATIO = 0.34f

/** 选中时宝石的放大比例。 */
private const val SELECTED_GEM_SCALE = 0.10f

/** 选中高亮呼吸动画周期（毫秒）。 */
private const val PULSE_DURATION_MILLIS = 760

/** 滑动手势触发阈值。 */
private val SWIPE_THRESHOLD = AppSpacing.xl

/** 状态提示文本的最小高度，避免文案长短变化导致棋盘跳动。 */
private val STATUS_MIN_HEIGHT = AppSpacing.xxxl + AppSpacing.sm

private val Match3HelpLines = listOf(
    "点击一枚宝石选中，再点击它上下左右相邻的宝石即可交换；也可以从一枚宝石直接朝相邻格滑动。",
    "只有交换后能形成横向或纵向 3 枚及以上同色连线的交换才会成立；不成立的交换会自动换回，并且不扣步数。",
    "每成功交换一次消耗 1 步。消除后上方宝石下落、顶部补充新宝石，若再次形成连线会继续消除，形成连击。",
    "第 1 段连击中每枚宝石得 ${Match3Engine.BASE_TILE_SCORE} 分，第 2 段起单枚得分逐段翻倍（×2、×3……），连击越长得分越高。",
    "用完 ${Match3Engine.DEFAULT_MOVES} 步后本局结束；最终得分达到目标分 ${Match3Engine.DEFAULT_TARGET_SCORE} 分即挑战成功。",
    "如果消除后棋盘上已没有任何可消除的交换，系统会自动重排棋盘，重排不扣步数。",
)

/**
 * 三消入口：把 ViewModel 状态接到统一的游戏脚手架，并托管准备浮层、帮助、退出确认与结算弹窗。
 */
@Composable
fun Match3RouteScreen(container: AppContainer, onExit: () -> Unit) {
    val viewModel: Match3ViewModel = viewModel(
        factory = Match3ViewModel.factory(container.gameStatsRepository),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()

    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }

    val inProgress = uiState.hasStarted && !uiState.isGameOver
    val requestExit: () -> Unit = {
        if (inProgress) {
            showExitConfirmation = true
        } else {
            onExit()
        }
    }

    GameScaffold(
        gameName = "三消",
        score = uiState.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = requestExit,
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem(label = "剩余步数", value = "${uiState.movesLeft} / ${uiState.movesLimit}"),
            GameStatusItem(label = "目标分", value = "${uiState.targetScore}"),
        ),
        onHelpRequest = { showHelp = true },
    ) {
        GameContentContainer {
            Match3Content(
                uiState = uiState,
                onTap = viewModel::tap,
                onSwipe = viewModel::swipe,
                onRestart = viewModel::restart,
                onExit = requestExit,
                modifier = Modifier.fillMaxSize(),
            )
            if (!uiState.hasStarted) {
                GameReadyOverlay(
                    title = "三消",
                    description = "交换相邻的两枚宝石，凑出横向或纵向三个同色即可消除。在有限步数内达到目标分，连击越长得分越高！",
                    onStart = {
                        viewModel.markTutorialSeen()
                        viewModel.startGame()
                    },
                    onDismissRequest = onExit,
                    startLabel = "开始挑战",
                    showTutorial = tutorialSeen == false,
                    options = {
                        Text(
                            text = "目标 ${uiState.targetScore} 分 · 共 ${uiState.movesLimit} 步",
                            style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    },
                )
            }
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "三消",
            helpLines = Match3HelpLines,
            onDismiss = { showHelp = false },
        )
    }

    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            onConfirm = onExit,
            onDismiss = { showExitConfirmation = false },
        )
    }

    if (uiState.showResult) {
        GameResultDialog(
            gameName = if (uiState.isWon) "三消 · 挑战成功" else "三消 · 步数用尽",
            score = uiState.score,
            bestScore = bestScore,
            isNewRecord = uiState.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            details = listOf(
                if (uiState.isWon) {
                    "目标 ${uiState.targetScore} 分已达成"
                } else {
                    "未达到目标 ${uiState.targetScore} 分"
                },
                if (uiState.bestCombo > 0) "最高连击 ×${uiState.bestCombo}" else "本局没有形成连击",
                "本局共走 ${uiState.movesLimit - uiState.movesLeft} 步",
            ),
        )
    }
}

@Composable
private fun Match3Content(
    uiState: Match3UiState,
    onTap: (Int, Int) -> Unit,
    onSwipe: (Int, Int, Int, Int) -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canPlay = uiState.canPlay
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val sidePanelWidth = (maxWidth * 0.30f).coerceIn(200.dp, 280.dp)
        if (landscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xl),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Match3BoardArea(
                    uiState = uiState,
                    enabled = canPlay,
                    onTap = onTap,
                    onSwipe = onSwipe,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                Match3SidePanel(
                    uiState = uiState,
                    onRestart = onRestart,
                    onExit = onExit,
                    modifier = Modifier.width(sidePanelWidth),
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Match3BoardArea(
                    uiState = uiState,
                    enabled = canPlay,
                    onTap = onTap,
                    onSwipe = onSwipe,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                Match3StatusText(
                    uiState = uiState,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    AppButton(
                        onClick = onRestart,
                        enabled = uiState.hasStarted,
                        variant = AppButtonVariant.Tonal,
                        contentPadding = PaddingValues(horizontal = AppSpacing.md),
                        modifier = Modifier.weight(1f),
                    ) {
                        GameButtonContent(icon = Icons.Filled.Refresh, text = "重开")
                    }
                    AppButton(
                        onClick = onExit,
                        variant = AppButtonVariant.Secondary,
                        contentPadding = PaddingValues(horizontal = AppSpacing.md),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "退出",
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Match3SidePanel(
    uiState: Match3UiState,
    onRestart: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm, Alignment.CenterVertically),
    ) {
        Match3StatusText(
            uiState = uiState,
            modifier = Modifier.fillMaxWidth(),
        )
        AppButton(
            onClick = onRestart,
            enabled = uiState.hasStarted,
            variant = AppButtonVariant.Tonal,
            contentPadding = PaddingValues(horizontal = AppSpacing.md),
            modifier = Modifier.fillMaxWidth(),
        ) {
            GameButtonContent(icon = Icons.Filled.Refresh, text = "重开")
        }
        AppButton(
            onClick = onExit,
            variant = AppButtonVariant.Secondary,
            contentPadding = PaddingValues(horizontal = AppSpacing.md),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "退出",
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun Match3StatusText(uiState: Match3UiState, modifier: Modifier = Modifier) {
    val message = uiState.message
    val emphasizing = message != null && !uiState.isGameOver
    Box(
        modifier = modifier.heightIn(min = STATUS_MIN_HEIGHT),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = statusText(uiState),
            style = MaterialTheme.typography.bodyMedium,
            color = if (emphasizing) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (emphasizing) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

private fun statusText(uiState: Match3UiState): String {
    val selected = uiState.selected
    return when {
        !uiState.hasStarted -> "点击「开始挑战」，交换相邻宝石凑成三连"
        uiState.showResult -> if (uiState.isWon) {
            "挑战成功！最终得分 ${uiState.score} 分"
        } else {
            "本局结束，最终得分 ${uiState.score} 分"
        }
        uiState.isGameOver -> "步数已用完，正在结算成绩……"
        uiState.message != null -> uiState.message
        selected != null -> "已选第 ${selected.row + 1} 行第 ${selected.col + 1} 列，点击相邻宝石或滑动交换"
        else -> "点击两枚相邻宝石交换，或直接滑动；凑出 3 连即可消除"
    }
}

@Composable
private fun Match3BoardArea(
    uiState: Match3UiState,
    enabled: Boolean,
    onTap: (Int, Int) -> Unit,
    onSwipe: (Int, Int, Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        GameBoardFrame(
            modifier = Modifier.size(side, side),
            contentPadding = 0.dp,
            clipContent = true,
        ) {
            Match3Board(
                uiState = uiState,
                enabled = enabled,
                onTap = onTap,
                onSwipe = onSwipe,
                modifier = Modifier.fillMaxSize(),
            )
            Match3GainPopup(
                uiState = uiState,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

/**
 * 交换成功后的飘分提示：从棋盘中央上浮并淡出，连击时显示“连击 ×N”。
 */
@Composable
private fun Match3GainPopup(uiState: Match3UiState, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(uiState.animationId) {
        if (uiState.animationId <= 0L) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = AppMotion.EMPHASIZED + AppMotion.SLOW,
                easing = AppMotion.standardEasing,
            ),
        )
    }
    val gain = uiState.lastGain
    if (gain <= 0) return
    val value = progress.value
    val popupAlpha = when {
        value < 0.18f -> value / 0.18f
        value > 0.62f -> ((1f - value) / 0.38f).coerceIn(0f, 1f)
        else -> 1f
    }
    val combo = uiState.lastCombo
    val scheme = MaterialTheme.colorScheme
    Text(
        text = if (combo >= 2) "连击 ×$combo  +$gain" else "+$gain",
        style = GameTextStyles.eventLarge.copy(
            fontWeight = FontWeight.Black,
            shadow = Shadow(
                color = scheme.scrim.copy(alpha = 0.6f),
                offset = Offset(0f, 4f),
                blurRadius = 12f,
            ),
        ),
        color = if (combo >= 2) scheme.tertiary else scheme.primary,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.graphicsLayer {
            alpha = popupAlpha
            val scale = 0.8f + 0.35f * value
            scaleX = scale
            scaleY = scale
            translationY = -value * 56f
        },
    )
}

/**
 * 棋盘本体：用 Canvas 绘制 8×8 格子与 6 种不同形状/颜色的宝石，
 * 同时处理点击选中与滑动手势；选中高亮、交换描边与消除闪光都走统一的动效 token。
 */
@Composable
private fun Match3Board(
    uiState: Match3UiState,
    enabled: Boolean,
    onTap: (Int, Int) -> Unit,
    onSwipe: (Int, Int, Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val rows = uiState.rows
    val cols = uiState.cols

    val pulse by rememberInfiniteTransition(label = "match3Pulse").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = PULSE_DURATION_MILLIS, easing = AppMotion.standardEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "match3PulseValue",
    )

    // 选中态出现/消失时的缩放与高亮过渡：选中的宝石轻微放大，取消选中后平滑回落。
    val selectedProgress by animateFloatAsState(
        targetValue = if (uiState.selected != null) 1f else 0f,
        animationSpec = tween(durationMillis = AppMotion.FAST, easing = AppMotion.standardEasing),
        label = "match3SelectedProgress",
    )

    // 每次成功交换后播放一次交换描边与消除闪光反馈。
    val effectProgress = remember { Animatable(1f) }
    LaunchedEffect(uiState.animationId) {
        if (uiState.animationId <= 0L) return@LaunchedEffect
        effectProgress.snapTo(0f)
        effectProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = AppMotion.EMPHASIZED, easing = AppMotion.standardEasing),
        )
    }

    Canvas(
        modifier = modifier
            .pointerInput(enabled, rows, cols) {
                if (!enabled) return@pointerInput
                val threshold = SWIPE_THRESHOLD.toPx()
                var start = Offset.Zero
                var total = Offset.Zero
                detectDragGestures(
                    onDragStart = { offset ->
                        start = offset
                        total = Offset.Zero
                    },
                    onDragCancel = { total = Offset.Zero },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        total += dragAmount
                    },
                    onDragEnd = {
                        val width = size.width.toFloat()
                        val height = size.height.toFloat()
                        if (width > 0f && height > 0f && total.getDistance() >= threshold) {
                            val fromRow = (start.y / height * rows).toInt().coerceIn(0, rows - 1)
                            val fromCol = (start.x / width * cols).toInt().coerceIn(0, cols - 1)
                            val horizontal = abs(total.x) >= abs(total.y)
                            val stepRow = if (horizontal) 0 else if (total.y >= 0f) 1 else -1
                            val stepCol = if (horizontal) (if (total.x >= 0f) 1 else -1) else 0
                            val toRow = fromRow + stepRow
                            val toCol = fromCol + stepCol
                            if (toRow in 0 until rows && toCol in 0 until cols) {
                                onSwipe(fromRow, fromCol, toRow, toCol)
                            }
                        }
                    },
                )
            }
            .pointerInput(enabled, rows, cols) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val width = size.width.toFloat()
                    val height = size.height.toFloat()
                    if (width > 0f && height > 0f) {
                        val row = (offset.y / height * rows).toInt().coerceIn(0, rows - 1)
                        val col = (offset.x / width * cols).toInt().coerceIn(0, cols - 1)
                        onTap(row, col)
                    }
                }
            },
    ) {
        val cellWidth = size.width / cols
        val cellHeight = size.height / rows
        if (cellWidth <= 0f || cellHeight <= 0f) return@Canvas
        val gap = minOf(cellWidth, cellHeight) * CELL_GAP_RATIO
        val cellCorner = minOf(cellWidth, cellHeight) * CELL_CORNER_RATIO
        val gemRadius = minOf(cellWidth, cellHeight) * GEM_RADIUS_RATIO
        val selected = uiState.selected

        // 1. 棋盘底色与格子
        drawRect(color = scheme.surfaceContainer, size = size)
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val isSelected = selected != null && selected.row == row && selected.col == col
                drawRoundRect(
                    color = if (isSelected) scheme.surfaceContainerLowest else scheme.surfaceContainerHigh,
                    topLeft = Offset(col * cellWidth + gap * 0.5f, row * cellHeight + gap * 0.5f),
                    size = Size(cellWidth - gap, cellHeight - gap),
                    cornerRadius = CornerRadius(cellCorner),
                )
            }
        }

        // 2. 宝石
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val index = row * cols + col
                if (index >= uiState.grid.size) continue
                val value = uiState.grid[index]
                if (value <= 0) continue
                val isSelected = selected != null && selected.row == row && selected.col == col
                val center = Offset((col + 0.5f) * cellWidth, (row + 0.5f) * cellHeight)
                val scale = if (isSelected) 1f + SELECTED_GEM_SCALE * selectedProgress else 1f
                drawGem(
                    colorIndex = value,
                    center = center,
                    radius = gemRadius,
                    scheme = scheme,
                    scale = scale,
                )
            }
        }

        // 3. 选中高亮：呼吸金色描边 + 半透明底衬
        if (selected != null && selectedProgress > 0f) {
            val left = selected.col * cellWidth + gap * 0.5f
            val top = selected.row * cellHeight + gap * 0.5f
            val cellSize = Size(cellWidth - gap, cellHeight - gap)
            val ringAlpha = ((0.6f + 0.4f * pulse) * selectedProgress).coerceIn(0f, 1f)
            drawRoundRect(
                color = scheme.scrim.copy(alpha = 0.18f * selectedProgress),
                topLeft = Offset(left, top),
                size = cellSize,
                cornerRadius = CornerRadius(cellCorner),
            )
            drawRoundRect(
                color = GameColors.CriticalGold.copy(alpha = ringAlpha),
                topLeft = Offset(left, top),
                size = cellSize,
                cornerRadius = CornerRadius(cellCorner),
                style = Stroke(width = minOf(cellWidth, cellHeight) * 0.075f),
            )
        }

        // 4. 交换描边与消除闪光（每次成功交换播放一次）
        val effect = effectProgress.value
        if (effect < 1f) {
            val swapAlpha = ((1f - effect) * 0.95f).coerceIn(0f, 1f)
            for (cell in uiState.lastSwap) {
                if (cell.row !in 0 until rows || cell.col !in 0 until cols) continue
                drawRoundRect(
                    color = GameColors.CriticalGold.copy(alpha = swapAlpha),
                    topLeft = Offset(cell.col * cellWidth + gap * 0.5f, cell.row * cellHeight + gap * 0.5f),
                    size = Size(cellWidth - gap, cellHeight - gap),
                    cornerRadius = CornerRadius(cellCorner),
                    style = Stroke(width = minOf(cellWidth, cellHeight) * 0.085f),
                )
            }
            val flashAlpha = ((1f - effect) * 0.6f).coerceIn(0f, 1f)
            val burstRadius = gemRadius * (1.2f + 0.9f * effect)
            for (cell in uiState.lastCleared) {
                if (cell.row !in 0 until rows || cell.col !in 0 until cols) continue
                val center = Offset((cell.col + 0.5f) * cellWidth, (cell.row + 0.5f) * cellHeight)
                drawCircle(
                    color = GameColors.CriticalGold.copy(alpha = flashAlpha * 0.5f),
                    radius = burstRadius,
                    center = center,
                )
                drawCircle(
                    color = GameColors.CriticalGold.copy(alpha = flashAlpha),
                    radius = burstRadius * 0.42f,
                    center = center,
                )
            }
        }
    }
}

/**
 * 绘制一枚宝石：颜色全部来自 MaterialTheme.colorScheme，
 * 6 种颜色分别使用圆形、菱形、圆角方形、六边形、同心圆与描边三角形，保证不仅靠颜色区分。
 */
private fun DrawScope.drawGem(
    colorIndex: Int,
    center: Offset,
    radius: Float,
    scheme: ColorScheme,
    scale: Float = 1f,
) {
    val r = radius * scale
    if (r <= 0f) return
    when (colorIndex) {
        1 -> drawCircleGem(scheme.primary, scheme.onPrimary, center, r)
        2 -> drawDiamondGem(scheme.secondary, scheme.onSecondary, center, r)
        3 -> drawRoundedSquareGem(scheme.tertiary, scheme.onTertiary, center, r)
        4 -> drawHexagonGem(scheme.error, scheme.onError, center, r)
        5 -> drawRingGem(scheme.inverseSurface, scheme.inverseOnSurface, center, r)
        6 -> drawTriangleGem(scheme.primaryContainer, scheme.primary, scheme.onPrimaryContainer, center, r)
        else -> drawCircleGem(scheme.secondary, scheme.onSecondary, center, r)
    }
}

/** 圆形宝石：实心圆 + 左上高光点。 */
private fun DrawScope.drawCircleGem(container: Color, content: Color, center: Offset, radius: Float) {
    drawCircle(color = container, radius = radius, center = center)
    drawCircle(
        color = content.copy(alpha = 0.55f),
        radius = radius * 0.2f,
        center = Offset(center.x - radius * 0.3f, center.y - radius * 0.32f),
    )
}

/** 菱形宝石。 */
private fun DrawScope.drawDiamondGem(container: Color, content: Color, center: Offset, radius: Float) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * 0.84f, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * 0.84f, center.y)
        close()
    }
    drawPath(path = path, color = container)
    drawCircle(
        color = content.copy(alpha = 0.55f),
        radius = radius * 0.17f,
        center = Offset(center.x - radius * 0.18f, center.y - radius * 0.24f),
    )
}

/** 圆角方形宝石。 */
private fun DrawScope.drawRoundedSquareGem(container: Color, content: Color, center: Offset, radius: Float) {
    val half = radius * 0.84f
    drawRoundRect(
        color = container,
        topLeft = Offset(center.x - half, center.y - half),
        size = Size(half * 2f, half * 2f),
        cornerRadius = CornerRadius(radius * 0.36f),
    )
    drawCircle(
        color = content.copy(alpha = 0.5f),
        radius = radius * 0.17f,
        center = Offset(center.x - radius * 0.28f, center.y - radius * 0.3f),
    )
}

/** 六边形宝石。 */
private fun DrawScope.drawHexagonGem(container: Color, content: Color, center: Offset, radius: Float) {
    val path = Path()
    val hexRadius = radius * 0.98f
    for (index in 0 until 6) {
        val angle = PI / 3.0 * index - PI / 2.0
        val x = (center.x + hexRadius * cos(angle)).toFloat()
        val y = (center.y + hexRadius * sin(angle)).toFloat()
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = container)
    drawCircle(
        color = content.copy(alpha = 0.55f),
        radius = radius * 0.16f,
        center = Offset(center.x - radius * 0.2f, center.y - radius * 0.22f),
    )
}

/** 同心圆（圆环）宝石。 */
private fun DrawScope.drawRingGem(container: Color, content: Color, center: Offset, radius: Float) {
    drawCircle(color = container, radius = radius, center = center)
    drawCircle(color = content.copy(alpha = 0.92f), radius = radius * 0.42f, center = center)
    drawCircle(color = container, radius = radius * 0.18f, center = center)
}

/** 描边三角形宝石：用主色描边保证浅色容器色也能清晰可见。 */
private fun DrawScope.drawTriangleGem(
    fill: Color,
    outline: Color,
    content: Color,
    center: Offset,
    radius: Float,
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius * 0.92f)
        lineTo(center.x + radius * 0.86f, center.y + radius * 0.66f)
        lineTo(center.x - radius * 0.86f, center.y + radius * 0.66f)
        close()
    }
    drawPath(path = path, color = fill)
    drawPath(
        path = path,
        color = outline,
        style = Stroke(width = radius * 0.16f, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
    drawCircle(
        color = content.copy(alpha = 0.7f),
        radius = radius * 0.17f,
        center = Offset(center.x - radius * 0.12f, center.y + radius * 0.1f),
    )
}
