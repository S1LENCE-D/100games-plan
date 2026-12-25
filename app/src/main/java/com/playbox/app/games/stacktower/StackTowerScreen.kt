package com.playbox.app.games.stacktower

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.feedback.FeedbackController
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameBackgroundPauseEffect
import com.playbox.app.ui.components.game.GameBoardFrame
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem
import com.playbox.app.ui.theme.AppMotion
import com.playbox.app.ui.theme.AppSpacing
import kotlin.math.roundToInt

/** 画面里同时显示的塔身层数；超过后塔身整体下移，移动方块固定在顶部槽位。 */
private const val VISIBLE_SLOTS = 7

/** 悬空宽度不超过该值（占游戏区宽度比例）视为“完美对齐”。 */
private const val PERFECT_OVERHANG = 0.008f

@Composable
fun StackTowerRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: StackTowerViewModel = viewModel(
        factory = StackTowerViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    GameBackgroundPauseEffect(onBackgroundPause = viewModel::onLifecyclePause)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onLifecycleResume()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val lastDrop = state.lastDrop
    val perfectDrop = lastDrop != null &&
        lastDrop.result == StackDropResult.PLACED &&
        lastDrop.leftOverhang + lastDrop.rightOverhang <= PERFECT_OVERHANG
    val statusText = when {
        !state.hasStarted -> "点击开始，叠出更高的塔"
        state.isGameOver -> "没有对齐，塔倒了"
        perfectDrop -> "完美对齐！点击继续叠高"
        state.score == 0 -> "点击任意位置，落下第一块"
        else -> "点击任意位置落下方块，切掉悬空部分"
    }

    GameScaffold(
        gameName = "叠叠塔",
        score = state.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.isGameOver && !state.showResult) {
                showExitConfirmation = true
            } else {
                onExit()
            }
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem(label = "高度", value = "${state.towerHeight} 层"),
            GameStatusItem(label = "速度", value = speedLabel(state.speed)),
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
                Spacer(modifier = Modifier.height(AppSpacing.sm))
                GameBoardFrame(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = 0.dp,
                    clipContent = true,
                ) {
                    StackTowerBoard(
                        state = state,
                        onDrop = viewModel::drop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(modifier = Modifier.height(AppSpacing.md))
                AppButton(
                    onClick = {
                        FeedbackController.tap()
                        viewModel.restart()
                    },
                    enabled = state.hasStarted && !state.isGameOver && !state.showResult,
                    variant = AppButtonVariant.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "重新开始")
                }
            }
        }

        if (!state.hasStarted && !state.showResult) {
            GameReadyOverlay(
                title = "叠叠塔",
                description = "方块在塔顶上方左右滑动，点击任意位置让它落下。与塔顶重叠的部分会保留，悬空部分会被切掉；完全错开就会塔倒。叠得越高，方块滑得越快。",
                onStart = { viewModel.startGame() },
                onDismissRequest = onExit,
                startLabel = "开始叠塔",
                showTutorial = tutorialSeen != true,
            )
        }
    }

    if (showHelp) {
        GameHelpSheet(
            gameName = "叠叠塔",
            helpLines = listOf(
                "方块在塔顶上方左右滑动，点击游戏区任意位置让它落下。",
                "与塔顶重叠的部分会保留下来成为新的塔顶，悬空的部分被切掉坠落。",
                "如果方块与塔顶完全没有重叠，塔就倒塌，本局结束。",
                "每叠上一块得 1 分，叠得越高滑得越快；对得越准，塔顶越宽越稳。",
            ),
            onDismiss = { showHelp = false },
        )
    }

    if (state.showResult) {
        GameResultDialog(
            gameName = "叠叠塔",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            scoreLabel = "叠起层数",
            scoreSuffix = " 层",
            details = listOf("塔高 ${state.towerHeight} 层（含底座）"),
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

/** 速度倍率文案，例如初始速度显示为“1.0×”。 */
private fun speedLabel(speed: Float): String {
    val tenths = (speed / StackTowerEngine.BASE_SPEED * 10f).roundToInt()
    return "${tenths / 10}.${tenths % 10}×"
}

@Composable
private fun StackTowerBoard(
    state: StackTowerUiState,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baseFill = scheme.primaryContainer
    val baseEdge = scheme.primary
    val fillOdd = scheme.secondaryContainer
    val edgeOdd = scheme.secondary
    val fillEven = scheme.tertiaryContainer
    val edgeEven = scheme.tertiary
    val movingFill = scheme.primary
    val movingEdge = scheme.onPrimary
    val guideColor = scheme.outlineVariant.copy(alpha = 0.45f)
    val floorColor = scheme.outlineVariant.copy(alpha = 0.35f)

    val cameraTarget = (state.tower.size - VISIBLE_SLOTS).coerceAtLeast(0).toFloat()
    val cameraShift by animateFloatAsState(
        targetValue = cameraTarget,
        animationSpec = tween(durationMillis = AppMotion.SLOW, easing = AppMotion.standardEasing),
        label = "stack-tower-camera",
    )

    // 每次落块（得分变化或落空）都重放一次坠落动画；0 表示尚未落块 / 已重开。
    val dropKey = state.score * 2 + if (state.isGameOver) 1 else 0
    val fall = remember { Animatable(1f) }
    LaunchedEffect(dropKey) {
        if (dropKey > 0) {
            fall.snapTo(0f)
            fall.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = AppMotion.EMPHASIZED, easing = AppMotion.standardEasing),
            )
        }
    }

    Canvas(
        modifier = modifier.pointerInput(state.canPlay) {
            detectTapGestures {
                if (state.canPlay) onDrop()
            }
        },
    ) {
        val horizontalPad = AppSpacing.xl.toPx()
        val topPad = AppSpacing.lg.toPx()
        val bottomPad = AppSpacing.md.toPx()
        val fieldLeft = horizontalPad
        val fieldWidth = (size.width - horizontalPad * 2f).coerceAtLeast(1f)
        val fieldTop = topPad
        val fieldBottom = (size.height - bottomPad).coerceAtLeast(fieldTop + 1f)
        // 顶部预留一个槽位给移动方块，其余槽位显示塔身。
        val slotHeight = (fieldBottom - fieldTop) / (VISIBLE_SLOTS + 1f)
        val blockGap = slotHeight * 0.09f
        val blockHeight = slotHeight - blockGap * 2f
        val strokeWidth = 1.5.dp.toPx()
        val cornerLimit = slotHeight * 0.22f
        // 在绘制阶段读取动画值：坠落动画只触发重绘，不触发重组。
        val fallProgress = fall.value

        val topBlockTop = fieldBottom - (state.tower.size - cameraShift) * slotHeight
        val movingSlotBottom = maxOf(topBlockTop, fieldTop + slotHeight)
        val movingTop = movingSlotBottom - slotHeight + blockGap

        // 落点参考线与地面线都画在塔身下面，避免滑动时压住方块。
        drawLine(
            color = guideColor,
            start = Offset(fieldLeft, movingSlotBottom - blockGap),
            end = Offset(fieldLeft + fieldWidth, movingSlotBottom - blockGap),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = floorColor,
            start = Offset(fieldLeft, fieldBottom + 1.dp.toPx()),
            end = Offset(fieldLeft + fieldWidth, fieldBottom + 1.dp.toPx()),
            strokeWidth = 1.5.dp.toPx(),
        )

        // 塔身：从底座向上绘制；超过可见层数后由 cameraShift 整体下移。
        state.tower.forEachIndexed { index, block ->
            val bottom = fieldBottom - (index - cameraShift) * slotHeight
            val top = bottom - slotHeight + blockGap
            if (top > size.height || bottom < 0f) return@forEachIndexed
            val left = fieldLeft + block.left * fieldWidth
            val width = block.width * fieldWidth
            val isBase = index == 0
            val fill = when {
                isBase -> baseFill
                index % 2 == 0 -> fillEven
                else -> fillOdd
            }
            val edge = when {
                isBase -> baseEdge
                index % 2 == 0 -> edgeEven
                else -> edgeOdd
            }
            drawBlock(
                left = left,
                top = top,
                width = width,
                height = blockHeight,
                fill = fill,
                edge = edge,
                corner = blockCorner(cornerLimit, width, blockHeight),
                strokeWidth = strokeWidth,
            )
        }

        // 被切掉的悬空部分（或落空的整块）从落点位置加速坠落并淡出。
        val drop = state.lastDrop
        if (drop != null && fallProgress < 1f) {
            val fade = (1f - fallProgress).coerceIn(0f, 1f)
            val startTop = if (drop.result == StackDropResult.MISSED) {
                movingTop
            } else {
                topBlockTop + blockGap
            }
            val fallTop = startTop + slotHeight * 4.5f * fallProgress * fallProgress
            if (drop.result == StackDropResult.MISSED) {
                val width = drop.sourceWidth * fieldWidth
                drawBlock(
                    left = fieldLeft + drop.sourceLeft * fieldWidth,
                    top = fallTop,
                    width = width,
                    height = blockHeight,
                    fill = movingFill,
                    edge = movingEdge,
                    corner = blockCorner(cornerLimit, width, blockHeight),
                    strokeWidth = strokeWidth,
                    alpha = fade,
                    shadowAlpha = 0f,
                    highlightAlpha = 0.8f,
                )
            } else {
                if (drop.leftOverhang > 0.002f) {
                    val width = drop.leftOverhang * fieldWidth
                    drawBlock(
                        left = fieldLeft + drop.sourceLeft * fieldWidth,
                        top = fallTop,
                        width = width,
                        height = blockHeight,
                        fill = movingFill,
                        edge = movingEdge,
                        corner = blockCorner(cornerLimit, width, blockHeight),
                        strokeWidth = strokeWidth,
                        alpha = fade,
                        shadowAlpha = 0f,
                        highlightAlpha = 0.8f,
                    )
                }
                if (drop.rightOverhang > 0.002f) {
                    val width = drop.rightOverhang * fieldWidth
                    drawBlock(
                        left = fieldLeft + drop.placedRight * fieldWidth,
                        top = fallTop,
                        width = width,
                        height = blockHeight,
                        fill = movingFill,
                        edge = movingEdge,
                        corner = blockCorner(cornerLimit, width, blockHeight),
                        strokeWidth = strokeWidth,
                        alpha = fade,
                        shadowAlpha = 0f,
                        highlightAlpha = 0.8f,
                    )
                }
            }
        }

        // 当前移动方块：落空后整块交由坠落动画绘制，不再重复画。
        if (!state.isGameOver) {
            val left = fieldLeft + (state.movingCenter - state.movingWidth / 2f) * fieldWidth
            val width = state.movingWidth * fieldWidth
            drawBlock(
                left = left,
                top = movingTop,
                width = width,
                height = blockHeight,
                fill = movingFill,
                edge = movingEdge,
                corner = blockCorner(cornerLimit, width, blockHeight),
                strokeWidth = strokeWidth,
            )
        }
    }
}

private fun blockCorner(limit: Float, width: Float, height: Float): Float =
    minOf(limit, width * 0.35f, height * 0.35f).coerceAtLeast(1f)

/**
 * 画一块圆角方块：投影、填充、顶部高光与描边。颜色全部来自主题色，通过 alpha 控制淡出。
 */
private fun DrawScope.drawBlock(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    fill: Color,
    edge: Color,
    corner: Float,
    strokeWidth: Float,
    alpha: Float = 1f,
    shadowAlpha: Float = 1f,
    highlightAlpha: Float = 1f,
) {
    if (width <= 0.5f || alpha <= 0.01f) return
    val safeWidth = width.coerceAtLeast(1f)
    val radius = CornerRadius(corner, corner)
    if (shadowAlpha > 0.01f) {
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.16f * alpha * shadowAlpha),
            topLeft = Offset(left + 1.dp.toPx(), top + 2.5.dp.toPx()),
            size = Size(safeWidth, height),
            cornerRadius = radius,
        )
    }
    drawRoundRect(
        color = fill.copy(alpha = fill.alpha * alpha),
        topLeft = Offset(left, top),
        size = Size(safeWidth, height),
        cornerRadius = radius,
    )
    if (highlightAlpha > 0.01f && safeWidth > 16.dp.toPx()) {
        drawRoundRect(
            color = Color.White.copy(alpha = 0.26f * alpha * highlightAlpha),
            topLeft = Offset(left + 4.dp.toPx(), top + 3.dp.toPx()),
            size = Size((safeWidth - 8.dp.toPx()).coerceAtLeast(0f), 2.dp.toPx()),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
    }
    drawRoundRect(
        color = edge.copy(alpha = edge.alpha * alpha),
        topLeft = Offset(left, top),
        size = Size(safeWidth, height),
        cornerRadius = radius,
        style = Stroke(width = strokeWidth),
    )
}
