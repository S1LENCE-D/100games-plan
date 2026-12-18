package com.playbox.app.games.simon

import com.playbox.app.ui.theme.GameShapes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.ui.theme.GameColors
import com.playbox.app.ui.components.game.ExitGameConfirmDialog
import com.playbox.app.ui.components.game.GameButtonContent
import com.playbox.app.ui.components.game.GameContentContainer
import com.playbox.app.ui.components.game.GameHelpSheet
import com.playbox.app.ui.components.game.GameReadyOverlay
import com.playbox.app.ui.components.game.GameResultDialog
import com.playbox.app.ui.components.game.GameScaffold
import com.playbox.app.ui.components.game.GameStatusItem
import com.playbox.app.ui.theme.AppElevation
import kotlin.math.min

private val SimonHelp = listOf(
    "屏幕上会依次亮起四种颜色，记住它们的顺序。",
    "轮到你时，按相同顺序点击颜色块；每过一关会追加一个新颜色。",
    "点错颜色即结束；连续复现的关卡越多，得分越高。",
    "播放序列时请先观察，等颜色块全部熄灭后再开始点击。",
)

private fun SimonColor.label(): String = when (this) {
    SimonColor.GREEN -> "绿"
    SimonColor.RED -> "红"
    SimonColor.YELLOW -> "黄"
    SimonColor.BLUE -> "蓝"
}

private fun SimonColor.baseColor(): Color = when (this) {
    SimonColor.GREEN -> GameColors.SimonGreen
    SimonColor.RED -> GameColors.SimonRed
    SimonColor.YELLOW -> GameColors.SimonYellow
    SimonColor.BLUE -> GameColors.SimonBlue
}

private fun SimonColor.brightColor(): Color = when (this) {
    SimonColor.GREEN -> GameColors.SimonGreenBright
    SimonColor.RED -> GameColors.SimonRedBright
    SimonColor.YELLOW -> GameColors.SimonYellowBright
    SimonColor.BLUE -> GameColors.SimonBlueBright
}

@Composable
fun SimonRouteScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val viewModel: SimonViewModel = viewModel(
        factory = SimonViewModel.factory(container.gameStatsRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val tutorialSeen by viewModel.tutorialSeen.collectAsStateWithLifecycle()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExitConfirmation by rememberSaveable { mutableStateOf(false) }

    val statusText = when (state.phase) {
        SimonPhase.READY -> "准备开始"
        SimonPhase.PLAYBACK -> "观察序列…"
        SimonPhase.INPUT -> "轮到你复现"
        SimonPhase.GAME_OVER -> "本局结束"
    }

    GameScaffold(
        gameName = "西蒙说",
        score = state.score,
        bestScore = bestScore,
        canPause = false,
        isPaused = false,
        onBackRequest = {
            if (state.hasStarted && !state.showResult) showExitConfirmation = true else onExit()
        },
        onTogglePause = {},
        extraStats = listOf(
            GameStatusItem("状态", statusText),
            GameStatusItem("关卡", state.round.toString()),
        ),
        onHelpRequest = { showHelp = true },
        onSaveRequest = null,
    ) {
        GameContentContainer {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val landscape = maxWidth > maxHeight
                val boardSize = if (landscape) {
                    minOf(maxHeight - 84.dp, maxWidth * 0.52f, 560.dp).coerceAtLeast(220.dp)
                } else {
                    minOf(maxWidth, maxHeight - 270.dp, 560.dp).coerceAtLeast(220.dp)
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = when (state.phase) {
                            SimonPhase.PLAYBACK -> "先看，再按顺序点击"
                            SimonPhase.INPUT -> "按顺序点击颜色块"
                            SimonPhase.GAME_OVER -> "序列中断"
                            SimonPhase.READY -> "记住颜色出现的顺序"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    SimonPadGrid(
                        state = state,
                        onTap = viewModel::tap,
                        size = boardSize,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (state.lastRoundScore > 0) {
                            "最近一关 +${state.lastRoundScore} 分"
                        } else {
                            "每通过一关，序列会再增加一个颜色"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        if (!state.hasStarted && !state.showResult) {
            GameReadyOverlay(
                showTutorial = tutorialSeen == false,
                title = "西蒙说",
                description = "看清颜色亮起的顺序，再按同样的顺序点击。每过一关，序列会增加一个颜色。",
                onStart = {
                    viewModel.markTutorialSeen()
                    viewModel.startGame()
                },
                onDismissRequest = onExit,
            )
        }
    }

    if (showHelp) GameHelpSheet("西蒙说", SimonHelp, onDismiss = { showHelp = false })
    if (showExitConfirmation) {
        ExitGameConfirmDialog(
            autoSave = false,
            onConfirm = {
                showExitConfirmation = false
                onExit()
            },
            onDismiss = { showExitConfirmation = false },
        )
    }
    if (state.showResult) {
        GameResultDialog(
            gameName = "西蒙说",
            score = state.score,
            bestScore = bestScore,
            isNewRecord = state.isNewRecord,
            onReplay = viewModel::restart,
            onExit = onExit,
            details = listOf(
                "复现到第 ${state.round} 关",
                "累计 ${state.score} 分",
            ),
            replayLabel = "再来一局",
        )
    }
}

@Composable
private fun SimonPadGrid(
    state: SimonUiState,
    onTap: (SimonColor) -> Unit,
    size: androidx.compose.ui.unit.Dp,
) {
    val enabled = state.phase == SimonPhase.INPUT
    Column(
        modifier = Modifier
            .width(size)
            .aspectRatio(1f)
            .padding(4.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SimonPad(
                color = SimonColor.GREEN,
                state = state,
                enabled = enabled,
                onTap = onTap,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            SimonPad(
                color = SimonColor.RED,
                state = state,
                enabled = enabled,
                onTap = onTap,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SimonPad(
                color = SimonColor.YELLOW,
                state = state,
                enabled = enabled,
                onTap = onTap,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            SimonPad(
                color = SimonColor.BLUE,
                state = state,
                enabled = enabled,
                onTap = onTap,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun SimonPad(
    color: SimonColor,
    state: SimonUiState,
    enabled: Boolean,
    onTap: (SimonColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = state.activePad == color
    val wrong = state.wrongPad == color
    val base = if (active) color.brightColor() else color.baseColor()
    Surface(
        onClick = { onTap(color) },
        enabled = enabled,
        modifier = modifier.alpha(if (enabled || active) 1f else 0.72f),
        shape = GameShapes.Pad,
        color = base,
        tonalElevation = if (active) AppElevation.active else AppElevation.raised,
        border = if (wrong) BorderStroke(4.dp, Color.White) else null,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = color.label(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = if (active) 1f else 0.8f),
            )
        }
    }
}
