package com.playbox.app.games.checkers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.playbox.app.domain.model.GameId
import com.playbox.app.feedback.FeedbackController
import com.playbox.app.games.common.BaseGameViewModel
import com.playbox.app.domain.repository.GameStatsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 西洋跳棋 ViewModel：负责人机/双人模式、选子与落子、强制吃子提示、AI 调度与结算。
 * 人机模式玩家执白先行，AI 执黑；AI 搜索在 Default 线程执行，不阻塞主线程。
 */
class CheckersViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(GameId.CHECKERS, statsRepository, savedStateHandle) {

    private var engine = CheckersEngine()
    private var aiJob: Job? = null
    private var finishHandled = false

    private val _uiState = MutableStateFlow(CheckersUiState())
    val uiState: StateFlow<CheckersUiState> = _uiState.asStateFlow()

    /** 在准备界面切换模式；对局开始后不可切换。 */
    fun selectMode(mode: CheckersMode) {
        if (_uiState.value.hasStarted) return
        _uiState.update { it.copy(mode = mode) }
        FeedbackController.tap()
    }

    /** 开始对局（准备界面点击开始，或结算后重新开始）。 */
    fun startGame() {
        aiJob?.cancel()
        aiJob = null
        finishHandled = false
        engine = CheckersEngine()
        val mode = _uiState.value.mode
        _uiState.value = CheckersUiState(
            board = engine.boardList(),
            mode = mode,
            sideToMove = engine.sideToMove,
            lastMove = null,
            outcome = engine.status.outcome,
            winner = engine.status.winner,
            moveCount = 0,
            hasStarted = true,
        )
        markGameOpenedOnce()
        FeedbackController.tap()
    }

    /** 重新开局：沿用当前模式。 */
    fun restart() {
        aiJob?.cancel()
        aiJob = null
        startGame()
    }

    /**
     * 处理棋盘点击：先尝试用已选棋子落到目标格；否则选中己方棋子；点空白或非法目标取消选择。
     */
    fun tapPoint(point: CheckersPoint) {
        val state = _uiState.value
        if (!state.hasStarted || state.isGameOver) return
        if (state.mode == CheckersMode.AI && (state.isAiThinking || state.sideToMove != CheckersColor.WHITE)) {
            return
        }
        val piece = engine.pieceAt(point.row, point.column)
        val selected = state.selected
        if (selected != null) {
            val move = engine.legalMovesFrom(selected).firstOrNull { it.to == point }
            if (move != null) {
                performMove(move)
                return
            }
            if (piece != null && piece.color == engine.sideToMove) {
                selectPiece(point)
            } else {
                clearSelection()
            }
            return
        }
        if (piece != null && piece.color == engine.sideToMove) {
            selectPiece(point)
        }
    }

    private fun selectPiece(point: CheckersPoint) {
        val moves = engine.legalMovesFrom(point)
        if (moves.isEmpty()) {
            clearSelection()
            return
        }
        _uiState.update { current ->
            current.copy(
                selected = point,
                legalTargets = moves.map { move -> move.to }.distinct(),
                captureHints = moves.flatMap { move -> move.captured }.distinct(),
                mustCapture = moves.any { move -> move.isCapture },
                mustContinue = moves.all { move -> move.jumpCount > 1 },
            )
        }
        FeedbackController.tap()
    }

    private fun clearSelection() {
        val available = if (engine.status.isGameOver) emptyList() else engine.legalMoves()
        _uiState.update { current ->
            current.copy(
                selected = null,
                legalTargets = emptyList(),
                captureHints = emptyList(),
                mustCapture = available.any { move -> move.isCapture },
                mustContinue = available.isNotEmpty() && available.all { move -> move.jumpCount > 1 },
            )
        }
    }

    private fun performMove(move: CheckersMove) {
        if (!engine.makeMove(move)) return
        if (move.isCapture) FeedbackController.eat() else FeedbackController.move()
        syncState()
        if (_uiState.value.isGameOver) {
            finishGame()
            return
        }
        val next = _uiState.value
        if (next.mode == CheckersMode.AI && next.sideToMove == CheckersColor.BLACK) {
            launchAiMove()
        }
    }

    private fun launchAiMove() {
        aiJob?.cancel()
        _uiState.update { it.copy(isAiThinking = true) }
        val thinkingMode = _uiState.value.mode
        aiJob = viewModelScope.launch {
            delay(AI_THINK_DELAY_MILLIS)
            val aiMove = withContext(Dispatchers.Default) { engine.chooseAiMove() }
            val current = _uiState.value
            if (!current.hasStarted || current.mode != thinkingMode || current.isGameOver) return@launch
            if (aiMove == null || !engine.makeMove(aiMove)) {
                syncState()
                if (_uiState.value.isGameOver) finishGame()
                return@launch
            }
            if (aiMove.isCapture) FeedbackController.eat() else FeedbackController.move()
            syncState()
            if (_uiState.value.isGameOver) finishGame()
        }
    }

    private fun syncState() {
        val available = if (engine.status.isGameOver) emptyList() else engine.legalMoves()
        _uiState.update { current ->
            current.copy(
                board = engine.boardList(),
                sideToMove = engine.sideToMove,
                selected = null,
                legalTargets = emptyList(),
                captureHints = emptyList(),
                lastMove = engine.lastMove,
                outcome = engine.status.outcome,
                winner = engine.status.winner,
                isAiThinking = false,
                moveCount = engine.moveCount,
                mustCapture = available.any { move -> move.isCapture },
                mustContinue = available.isNotEmpty() && available.all { move -> move.jumpCount > 1 },
            )
        }
    }

    private fun finishGame() {
        if (finishHandled) return
        finishHandled = true
        aiJob?.cancel()
        val state = _uiState.value
        val humanWon = state.mode == CheckersMode.AI && state.winner == CheckersColor.WHITE
        val score = if (humanWon) WIN_SCORE else 0
        _uiState.update { it.copy(score = score, isAiThinking = false) }

        if (state.mode == CheckersMode.LOCAL) {
            _uiState.update { it.copy(showResult = true) }
            if (state.winner != null) {
                FeedbackController.win()
            }
            return
        }

        viewModelScope.launch {
            val isNewRecord = if (score > 0) persistFinishedGame(score) else false
            _uiState.update { it.copy(showResult = true, isNewRecord = isNewRecord) }
        }
        if (humanWon) {
            FeedbackController.win()
        } else {
            FeedbackController.gameOver()
        }
    }

    companion object {
        /** 人机模式获胜得分；失败为 0，本地双人不计分。 */
        const val WIN_SCORE = 1000

        private const val AI_THINK_DELAY_MILLIS = 220L

        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    CheckersViewModel(
                        statsRepository = statsRepository,
                        savedStateHandle = createSavedStateHandle(),
                    )
                }
            }
    }
}
