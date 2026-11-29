package com.playbox.app.games.whackamole

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.R
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameBoardFrame
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem

private val BoardGreen = Color(0xFF294738)
private val HoleDark = Color(0xFF101B16)
private val HoleRim = Color(0xFF7B6A4E)
private val MoleBrown = Color(0xFF9B6A4A)
private val MoleLight = Color(0xFFD7A477)
private val MoleDark = Color(0xFF3A241B)
private val HitGold = Color(0xFFFFD27A)

@Composable
fun WhackAMoleRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: WhackAMoleViewModel = viewModel(
        factory = WhackAMoleViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }
    var resumeAfterExit by rememberSaveable { mutableStateOf(false) }
    var resumeAfterHelp by rememberSaveable { mutableStateOf(false) }

    val statusText = when (state.phase) {
        WhackPhase.READY -> "准备好敲地鼠了吗？"
        WhackPhase.PAUSED -> "已暂停"
        WhackPhase.FINISHED -> "时间到"
        WhackPhase.RUNNING -> if (state.combo > 1) "连击 x${state.combo}！" else "敲击冒头的地鼠"
    }

    GameScaffold(
        gameName = "打地鼠",
        score = state.score,
        bestScore = bestScore,
        canPause = state.isRunning || state.isPaused,
        isPaused = state.isPaused,
        onBackRequest = {
            if (state.isRunning) {
                resumeAfterExit = true
                viewModel.pauseGame()
                showExitConfirmation = true
            } else if (state.isPaused) {
                resumeAfterExit = false
                showExitConfirmation = true
            } else {
                onExit()
            }
        },
        onTogglePause = {
            if (state.isPaused) viewModel.resumeGame() else viewModel.pauseGame()
        },
        extraStats = listOf(
            GameStatusItem("剩余", "${state.timeLeftSeconds}s"),
            GameStatusItem("连击", "x${state.combo}"),
            GameStatusItem("命中", "${state.hits}"),
        ),
        onHelpRequest = {
            if (state.isRunning) {
                resumeAfterHelp = true
                viewModel.pauseGame()
            }
            showHelp = true
        },
    ) {
        GameContentContainer {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val landscape = maxWidth > maxHeight
                val boardSize = if (landscape) {
                    minOf(maxHeight - 72.dp, maxWidth * 0.62f, 600.dp).coerceAtLeast(220.dp)
                } else {
                    minOf(maxWidth, maxHeight - 220.dp, 600.dp).coerceAtLeast(220.dp)
                }
                if (landscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WhackBoardArea(
                            state = state,
                            onWhack = viewModel::whack,
                            boardSize = boardSize,
                            statusText = statusText,
                            modifier = Modifier.weight(1f),
                        )
                        WhackSidePanel(
                            state = state,
                            modifier = Modifier.width(260.dp),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        WhackBoardArea(
                            state = state,
                            onWhack = viewModel::whack,
                            boardSize = boardSize,
                            statusText = statusText,
                        )
                        Spacer(Modifier.height(18.dp))
                        WhackStatsRow(state)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "点击冒头的地鼠；连续命中可提高单次得分。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    if (showHelp) {
        GameReadyOverlay(
            title = "打地鼠",
            description = "45 秒内敲击冒头的地鼠。\n\n1. 地鼠会从洞里冒出，点击地鼠即可得分。\n2. 连续命中会提升连击倍率。\n3. 点空会中断连击，但不扣分。\n4. 时间结束后按总分结算。",
            onStart = {
                showHelp = false
                if (resumeAfterHelp) {
                    resumeAfterHelp = false
                    viewModel.resumeGame()
                }
            },
            onDismissRequest = {
                showHelp = false
                if (resumeAfterHelp) {
                    resumeAfterHelp = false
                    viewModel.resumeGame()
                }
            },
            startLabel = "知道了",
            showTutorial = false,
        )
    }

    if (!state.hasStarted && !state.showResult) {
        GameReadyOverlay(
            title = "打地鼠",
            description = "地鼠冒头时快速敲下。连续命中可累积连击，45 秒内争取更高分。",
            onStart = viewModel::startGame,
            onDismissRequest = onExit,
            startLabel = "开始打地鼠",
            showTutorial = tutorialSeen != true,
        ) {
            Text(
                text = "提示：点空会中断连击，但不会扣分。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (state.showResult) {
        GameResultDialog(
            gameName = "打地鼠",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            details = listOf(
                "命中 ${state.hits} 次 · 命中率 ${state.accuracyPercent}%",
                "最高连击 x${state.maxCombo}",
            ),
            onReplay = viewModel::restartGame,
            onExit = onExit,
        )
    }

    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            onConfirm = {
                showExitConfirmation = false
                onExit()
            },
            onDismiss = {
                showExitConfirmation = false
                if (resumeAfterExit) {
                    resumeAfterExit = false
                    viewModel.resumeGame()
                }
            },
        )
    }
}

@Composable
private fun WhackBoardArea(
    state: WhackAMoleUiState,
    onWhack: (Int) -> Unit,
    boardSize: Dp,
    statusText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        GameBoardFrame(
            modifier = Modifier.size(boardSize),
            contentPadding = 0.dp,
            clipContent = true,
        ) {
            WhackBoard(
                state = state,
                onWhack = onWhack,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun WhackBoard(
    state: WhackAMoleUiState,
    onWhack: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bob by rememberInfiniteTransition(label = "mole-bob").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mole-bob-value",
    )
    val holeBitmap = ImageBitmap.imageResource(R.drawable.whack_hole)
    val moleBitmap = ImageBitmap.imageResource(R.drawable.whack_mole)
    val visibility = (0 until WHACK_HOLE_COUNT).map { index ->
        animateFloatAsState(
            targetValue = if (index in state.activeHoles) 1f else 0f,
            animationSpec = tween(durationMillis = 150),
            label = "hole-$index",
        ).value
    }
    Canvas(
        modifier = modifier.pointerInput(state.phase, state.activeHoles) {
            detectTapGestures { offset ->
                if (state.phase != WhackPhase.RUNNING) return@detectTapGestures
                val cellWidth = size.width / WHACK_COLUMNS
                val cellHeight = size.height / WHACK_ROWS
                // Give the active mole a circular hit target that reaches into
                // neighbouring cells; exact cell mapping alone feels too strict.
                val hitRadius = minOf(cellWidth, cellHeight) * 0.85f
                val nearestActive = state.activeHoles.minByOrNull { hole ->
                    val row = hole / WHACK_COLUMNS
                    val column = hole % WHACK_COLUMNS
                    val dx = offset.x - (column + 0.5f) * cellWidth
                    val dy = offset.y - (row + 0.5f) * cellHeight
                    dx * dx + dy * dy
                }
                if (nearestActive != null) {
                    val row = nearestActive / WHACK_COLUMNS
                    val column = nearestActive % WHACK_COLUMNS
                    val dx = offset.x - (column + 0.5f) * cellWidth
                    val dy = offset.y - (row + 0.5f) * cellHeight
                    if (dx * dx + dy * dy <= hitRadius * hitRadius) {
                        onWhack(nearestActive)
                        return@detectTapGestures
                    }
                }
                val column = (offset.x / cellWidth).toInt()
                    .coerceIn(0, WHACK_COLUMNS - 1)
                val row = (offset.y / cellHeight).toInt()
                    .coerceIn(0, WHACK_ROWS - 1)
                onWhack(row * WHACK_COLUMNS + column)
            }
        },
    ) {
        val cellWidth = size.width / WHACK_COLUMNS
        val cellHeight = size.height / WHACK_ROWS
        drawRoundRect(
            color = BoardGreen,
            cornerRadius = CornerRadius(cellWidth * 0.16f, cellWidth * 0.16f),
        )
        repeat(WHACK_ROWS) { row ->
            repeat(WHACK_COLUMNS) { column ->
                val index = row * WHACK_COLUMNS + column
                val centerX = (column + 0.5f) * cellWidth
                val centerY = (row + 0.5f) * cellHeight
                val holeSize = cellWidth * 0.74f
                val holeCenterY = centerY + cellHeight * 0.10f
                drawImage(
                    image = holeBitmap,
                    dstOffset = IntOffset(
                        (centerX - holeSize / 2f).toInt(),
                        (holeCenterY - holeSize / 2f).toInt(),
                    ),
                    dstSize = IntSize(holeSize.toInt(), holeSize.toInt()),
                    filterQuality = FilterQuality.Medium,
                )
                val rise = visibility[index]
                if (rise > 0.001f) {
                    val moleWidth = cellWidth * 0.92f
                    val moleHeight = moleWidth * moleBitmap.height / moleBitmap.width
                    val bottom = holeCenterY + holeSize * 0.30f
                    val top = bottom - moleHeight + (1f - rise) * moleHeight * 0.82f -
                        bob * cellHeight * 0.015f
                    drawImage(
                        image = moleBitmap,
                        dstOffset = IntOffset(
                            (centerX - moleWidth / 2f).toInt(),
                            top.toInt(),
                        ),
                        dstSize = IntSize(moleWidth.toInt(), moleHeight.toInt()),
                        alpha = rise.coerceIn(0f, 1f),
                        filterQuality = FilterQuality.Medium,
                    )
                }
                if (state.hitHole == index) {
                    drawCircle(
                        color = HitGold.copy(alpha = 0.30f),
                        radius = cellWidth * 0.38f,
                        center = Offset(centerX, centerY),
                        style = Stroke(width = cellWidth * 0.035f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WhackStatsRow(state: WhackAMoleUiState) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatPill("剩余", "${state.timeLeftSeconds}s")
        StatPill("连击", "x${state.combo}")
        StatPill("命中率", "${state.accuracyPercent}%")
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WhackSidePanel(state: WhackAMoleUiState, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "打地鼠",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (state.combo > 1) "连击 x${state.combo}" else "保持连击",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            StatLine("得分", "${state.score}")
            StatLine("命中", "${state.hits} 次")
            StatLine("命中率", "${state.accuracyPercent}%")
            StatLine("剩余", "${state.timeLeftSeconds} 秒")
            LinearProgressIndicator(
                progress = { 1f - state.progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                text = "点击冒头的地鼠。\n连击越高，单次得分越高。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}
