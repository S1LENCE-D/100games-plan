package com.playbox.app.games

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.playbox.app.ui.components.AppTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import com.playbox.app.AppContainer
import com.playbox.app.domain.model.GameCatalog
import com.playbox.app.domain.model.GameId
import com.playbox.app.games.breakout.BreakoutRouteScreen
import com.playbox.app.games.ballbattle.BallBattleRouteScreen
import com.playbox.app.games.dino.DinoRouteScreen
import com.playbox.app.games.eatcat.EatcatRouteScreen
import com.playbox.app.games.game2048.Game2048RouteScreen
import com.playbox.app.games.chess.ChessRouteScreen
import com.playbox.app.games.xiangqi.XiangqiRouteScreen
import com.playbox.app.games.doudizhu.DdzRouteScreen
import com.playbox.app.games.liquidsort.LiquidSortRouteScreen
import com.playbox.app.games.uno.UnoRouteScreen
import com.playbox.app.games.gomoku.GomokuRouteScreen
import com.playbox.app.games.memory.MemoryRouteScreen
import com.playbox.app.games.minesweeper.MinesweeperRouteScreen
import com.playbox.app.games.tictactoe.TicTacToeRouteScreen
import com.playbox.app.games.connectfour.ConnectFourRouteScreen
import com.playbox.app.games.reversi.ReversiRouteScreen
import com.playbox.app.games.simon.SimonRouteScreen
import com.playbox.app.games.klotski.KlotskiRouteScreen
import com.playbox.app.games.whackamole.WhackAMoleRouteScreen
import com.playbox.app.games.fifteenpuzzle.FifteenPuzzleRouteScreen
import com.playbox.app.games.reaction.ReactionRouteScreen
import com.playbox.app.games.sudoku.SudokuRouteScreen
import com.playbox.app.games.snake.SnakeRouteScreen
import com.playbox.app.games.tetris.TetrisRouteScreen
import com.playbox.app.games.hanoi.HanoiRouteScreen
import com.playbox.app.games.pinball.PinballRouteScreen
import com.playbox.app.games.stacktower.StackTowerRouteScreen
import com.playbox.app.games.spider.SpiderRouteScreen
import com.playbox.app.games.freecell.FreeCellRouteScreen
import com.playbox.app.games.bubbleshooter.BubbleShooterRouteScreen
import com.playbox.app.games.match3.Match3RouteScreen
import com.playbox.app.games.down100.Down100RouteScreen
import com.playbox.app.games.checkers.CheckersRouteScreen
import com.playbox.app.games.lianliankan.LianliankanRouteScreen
import com.playbox.app.games.point24.Point24RouteScreen
import com.playbox.app.games.mastermind.MastermindRouteScreen
import com.playbox.app.games.nonogram.NonogramRouteScreen
import com.playbox.app.games.klondike.KlondikeRouteScreen
import com.playbox.app.ui.components.EmptyState
import com.playbox.app.ui.components.game.SupportPromptDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameHostScreen(
    container: AppContainer,
    gameSlug: String,
    onExit: () -> Unit,
    onSupport: () -> Unit,
) {
    val gameId = GameId.fromSlug(gameSlug)
    if (gameId == null || !GameRegistry.isPlayable(gameId)) {
        val name = gameId?.let(GameCatalog::findById)?.name ?: "该游戏"
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                AppTopBar(
                    title = { Text(text = "游戏") },
                    onBack = onExit,
                    backContentDescription = "返回大厅",
                )
            },
        ) { innerPadding ->
            EmptyState(
                title = "$name 即将开放",
                message = "玩法引擎正在按计划接入，先试试已经开放的游戏吧。",
                actionLabel = "返回大厅",
                onAction = onExit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                icon = Icons.Filled.Construction,
            )
        }
        return
    }

    val scope = rememberCoroutineScope()
    var sessionStart by rememberSaveable(gameSlug) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var supportPromptShown by rememberSaveable(gameSlug) { mutableStateOf(false) }
    var supportPromptChecking by remember { mutableStateOf(false) }
    var showSupportPrompt by rememberSaveable(gameSlug) { mutableStateOf(false) }
    val requestExit: () -> Unit = {
        if (!supportPromptChecking) {
            val playedMillis = SystemClock.elapsedRealtime() - sessionStart
            if (!shouldShowSupportPrompt(playedMillis, supportPromptShown)) {
                onExit()
            } else {
                supportPromptChecking = true
                scope.launch {
                    val shouldShow = try {
                        val settings = container.settingsRepository.settings.first()
                        val now = System.currentTimeMillis()
                        if (
                            settings.supportPromptDisabled ||
                            !isSupportPromptCooldownElapsed(now, settings.supportPromptLastShownAt)
                        ) {
                            false
                        } else {
                            container.settingsRepository.setSupportPromptLastShownAt(now)
                            true
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        false
                    }
                    supportPromptChecking = false
                    if (shouldShow) {
                        supportPromptShown = true
                        showSupportPrompt = true
                    } else {
                        onExit()
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (gameId) {
            GameId.GAME_2048 -> Game2048RouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.TETRIS -> TetrisRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.SNAKE -> SnakeRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.BREAKOUT -> BreakoutRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.MINESWEEPER -> MinesweeperRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.MEMORY -> MemoryRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.SUDOKU -> SudokuRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.TIC_TAC_TOE -> TicTacToeRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.CONNECT_FOUR -> ConnectFourRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.REVERSI -> ReversiRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.SIMON -> SimonRouteScreen(
                container = container,
                onExit = requestExit,
            )
            GameId.KLOTSKI -> KlotskiRouteScreen(
                container = container,
                onExit = requestExit,
            )
            GameId.WHACK_A_MOLE -> WhackAMoleRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.FIFTEEN_PUZZLE -> FifteenPuzzleRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.REACTION -> ReactionRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.DINO -> DinoRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.BALL_BATTLE -> BallBattleRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.GOMOKU -> GomokuRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.CHESS -> ChessRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.XIANGQI -> XiangqiRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.UNO -> UnoRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.DOUDIZHU -> DdzRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.LIQUID_SORT -> LiquidSortRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.HANOI -> HanoiRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.PINBALL -> PinballRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.STACK_TOWER -> StackTowerRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.SPIDER -> SpiderRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.FREECELL -> FreeCellRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.BUBBLE_SHOOTER -> BubbleShooterRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.MATCH3 -> Match3RouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.DOWN_100 -> Down100RouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.CHECKERS -> CheckersRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.LIANLIAN -> LianliankanRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.POINT24 -> Point24RouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.MASTERMIND -> MastermindRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.NONOGRAM -> NonogramRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.KLONDIKE -> KlondikeRouteScreen(
                container = container,
                onExit = requestExit,
            )

            GameId.EATCAT -> EatcatRouteScreen(
                container = container,
                onExit = requestExit,
            )

            else -> onExit()
        }

        if (showSupportPrompt) {
            SupportPromptDialog(
                onSupport = {
                    showSupportPrompt = false
                    onSupport()
                },
                onNotNow = {
                    showSupportPrompt = false
                    onExit()
                },
                onAlreadySupported = {
                    showSupportPrompt = false
                    supportPromptChecking = true
                    scope.launch {
                        runCatching {
                            container.settingsRepository.setSupportPromptDisabled(true)
                        }
                        onExit()
                    }
                },
                onContinuePlaying = { showSupportPrompt = false },
            )
        }
    }
}
