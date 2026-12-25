package com.playbox.app.games.match3

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.playbox.app.domain.model.GameId
import com.playbox.app.domain.repository.GameStatsRepository
import com.playbox.app.feedback.FeedbackController
import com.playbox.app.games.common.BaseGameViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 三消页面 ViewModel：把点击 / 滑动手势转发给 [Match3Engine]，
 * 将引擎状态同步为 [Match3UiState]，并负责连击提示、音效触感与结算写入。
 *
 * 一局结束后通过 [BaseGameViewModel.persistFinishedGame] 写入得分，写入完成才弹出结果弹窗。
 * 本游戏不做中途存档，退出即结束本局。
 */
class Match3ViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
    private val random: Random = Random.Default,
) : BaseGameViewModel(
    gameId = GameId.MATCH3,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = Match3Engine(random = random)
    private var finishHandled = false
    private var session = 0
    private var messageJob: Job? = null
    private var animationCounter = 0L
    private var bestCombo = 0

    private val _uiState = MutableStateFlow(buildState(hasStarted = false))
    val uiState: StateFlow<Match3UiState> = _uiState.asStateFlow()

    /** 开始一局新游戏（教程 / 准备浮层点击开始，或结束后重新开始）。 */
    fun startGame() {
        val current = _uiState.value
        if (current.hasStarted && !current.isGameOver) return
        resetGame()
        markGameOpenedOnce()
        FeedbackController.tap()
    }

    /** 重新开始：无论当前是否已结束，都重置棋盘、步数与得分。 */
    fun restart() {
        resetGame()
        FeedbackController.tap()
    }

    /** 点击棋盘格子：选中 / 取消 / 改选 / 与相邻已选格交换。 */
    fun tap(row: Int, col: Int) {
        if (!_uiState.value.canPlay) return
        handleResult(engine.tap(row, col))
    }

    /** 滑动交换：从 (fromRow, fromCol) 滑向相邻格 (toRow, toCol)。 */
    fun swipe(fromRow: Int, fromCol: Int, toRow: Int, toCol: Int) {
        if (!_uiState.value.canPlay) return
        handleResult(engine.swipe(fromRow, fromCol, toRow, toCol))
    }

    private fun resetGame() {
        messageJob?.cancel()
        messageJob = null
        session += 1
        finishHandled = false
        bestCombo = 0
        engine = Match3Engine(random = random)
        _uiState.value = buildState(hasStarted = true)
    }

    private fun handleResult(result: Match3ActionResult) {
        when (result) {
            Match3ActionResult.Ignored -> Unit
            is Match3ActionResult.Selected -> {
                FeedbackController.tap()
                clearMessage()
                _uiState.update { state ->
                    state.copy(selected = result.cell, message = null)
                }
            }
            Match3ActionResult.Deselected -> {
                FeedbackController.tap()
                clearMessage()
                _uiState.update { state -> state.copy(selected = null, message = null) }
            }
            is Match3ActionResult.NoMatch -> {
                FeedbackController.error()
                _uiState.update { state ->
                    state.copy(selected = null, message = "交换后没有三连，已换回")
                }
                scheduleMessageClear()
            }
            is Match3ActionResult.Matched -> applyMatched(result.swap)
        }
    }

    private fun applyMatched(swap: Match3Swap) {
        animationCounter += 1
        val comboCount = swap.cascades.size
        bestCombo = maxOf(bestCombo, comboCount)
        val message = when {
            swap.reshuffled -> "连击 ×$comboCount，+${swap.scoreGained} 分 · 已自动重排"
            comboCount >= 2 -> "连击 ×$comboCount！+${swap.scoreGained} 分"
            else -> "+${swap.scoreGained} 分"
        }
        val firstCleared = swap.cascades.firstOrNull()?.cleared.orEmpty()
        val nextState = _uiState.value.copy(
            grid = engine.grid,
            selected = null,
            movesLeft = engine.movesLeft,
            score = engine.score,
            bestCombo = bestCombo,
            lastCombo = comboCount,
            lastGain = swap.scoreGained,
            lastSwap = listOf(swap.first, swap.second),
            lastCleared = firstCleared,
            animationId = animationCounter,
            reshuffled = swap.reshuffled,
            isGameOver = engine.isGameOver,
            isWon = engine.isWon,
            message = message,
        )
        _uiState.value = nextState

        if (swap.isGameOver) {
            if (engine.isWon) FeedbackController.win() else FeedbackController.gameOver()
            finishGame()
        } else {
            FeedbackController.clear()
            scheduleMessageClear()
        }
    }

    /** 结算写入：写入完成后才弹出结果弹窗；重开一局后旧的回调会被丢弃。 */
    private fun finishGame() {
        if (finishHandled) return
        finishHandled = true
        val finalScore = engine.score
        val finishedSession = session
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(finalScore)
            if (finishedSession != session) return@launch
            _uiState.update { state ->
                state.copy(isNewRecord = isNewRecord, showResult = true)
            }
        }
    }

    private fun scheduleMessageClear() {
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(MESSAGE_DURATION_MILLIS)
            _uiState.update { state -> state.copy(message = null) }
        }
    }

    private fun clearMessage() {
        messageJob?.cancel()
        messageJob = null
    }

    private fun buildState(hasStarted: Boolean): Match3UiState = Match3UiState(
        hasStarted = hasStarted,
        rows = engine.rows,
        cols = engine.cols,
        grid = engine.grid,
        selected = engine.selected,
        movesLeft = engine.movesLeft,
        movesLimit = engine.movesLimit,
        score = engine.score,
        targetScore = engine.targetScore,
        bestCombo = bestCombo,
        isGameOver = engine.isGameOver,
        isWon = engine.isWon,
    )

    override fun onCleared() {
        messageJob?.cancel()
        messageJob = null
        super.onCleared()
    }

    companion object {
        const val MESSAGE_DURATION_MILLIS = 1600L

        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                Match3ViewModel(
                    statsRepository = statsRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
