package com.playbox.app.games.lianliankan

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
 * 连连看 ViewModel：包装 [LianliankanEngine]，负责提示/洗牌、得分、计时器无关的瞬态反馈，
 * 以及通关后通过 [persistFinishedGame] 写入最佳成绩。
 */
class LianliankanViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
    private val random: Random = Random.Default,
) : BaseGameViewModel(
    gameId = GameId.LIANLIAN,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = LianliankanEngine.newGame(random)
    private var hintsUsed = 0
    private var finishHandled = false
    private var session = 0
    private var pathJob: Job? = null
    private var messageJob: Job? = null

    private val _uiState = MutableStateFlow(buildState(hasStarted = false))
    val uiState: StateFlow<LianliankanUiState> = _uiState.asStateFlow()

    /** 开始新一局（仅在未开始或已结束时生效）。 */
    fun startGame() {
        val current = _uiState.value
        if (current.hasStarted && !current.isGameOver) return
        resetGame()
        markGameOpenedOnce()
        FeedbackController.tap()
    }

    /** 重开一局，无论当前进行中还是已结束。 */
    fun restart() {
        resetGame()
        FeedbackController.tap()
    }

    private fun resetGame() {
        cancelTransientJobs()
        session++
        finishHandled = false
        hintsUsed = 0
        engine = LianliankanEngine.newGame(random)
        _uiState.value = buildState(hasStarted = true)
    }

    /** 点击棋盘格子。 */
    fun tap(row: Int, column: Int) {
        if (!_uiState.value.canPlay) return
        pathJob?.cancel()
        messageJob?.cancel()
        when (val result = engine.tap(row, column)) {
            LianliankanTapResult.Ignored -> Unit
            LianliankanTapResult.Selected,
            LianliankanTapResult.Deselected,
            -> {
                FeedbackController.tap()
                syncState(hint = null)
            }

            LianliankanTapResult.Mismatch -> {
                FeedbackController.error()
                syncState(hint = null)
                showMessage("图案不同，换一张试试")
            }

            LianliankanTapResult.Blocked -> {
                FeedbackController.error()
                syncState(hint = null)
                showMessage("两张方块无法在两次转弯内相连")
            }

            is LianliankanTapResult.Matched -> {
                FeedbackController.merge()
                syncState(hint = null, path = result.path)
                if (result.cleared) {
                    finishGame()
                } else {
                    if (result.autoShuffled) {
                        FeedbackController.clear()
                        showMessage("已无可消配对，自动重排了剩余方块")
                    } else {
                        showMessage("消除成功！")
                    }
                    schedulePathClear()
                }
            }
        }
    }

    /** 提示：高亮一组可消配对并展示连线；每次提示扣分。 */
    fun requestHint() {
        if (!_uiState.value.canPlay) return
        pathJob?.cancel()
        messageJob?.cancel()
        hintsUsed++
        if (engine.findHint() == null) {
            // 正常流程下消除后的自动洗牌已保证有解，这里仅作兜底。
            engine.shuffle()
        }
        val hint = engine.findHint()
        FeedbackController.tap()
        syncState(hint = hint, path = hint?.path)
        showMessage("提示：高亮的两个方块可以相连（−${LianliankanScoring.HINT_PENALTY} 分）")
    }

    /** 手动洗牌：随机重排剩余方块并保证有解；每次扣分。 */
    fun requestShuffle() {
        if (!_uiState.value.canPlay) return
        pathJob?.cancel()
        messageJob?.cancel()
        if (!engine.shuffle()) return
        FeedbackController.clear()
        syncState()
        showMessage("已重新排列剩余方块（−${LianliankanScoring.SHUFFLE_PENALTY} 分）")
    }

    private fun finishGame() {
        if (finishHandled) return
        finishHandled = true
        val finalScore = LianliankanScoring.scoreFor(
            moves = engine.moves,
            manualShuffles = engine.manualShuffles,
            hints = hintsUsed,
            won = true,
        )
        _uiState.update { it.copy(isGameOver = true, score = finalScore) }
        FeedbackController.win()
        val finishedSession = session
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(finalScore)
            if (finishedSession != session) return@launch
            _uiState.update { it.copy(isNewRecord = isNewRecord, showResult = true) }
        }
    }

    private fun buildState(hasStarted: Boolean): LianliankanUiState = LianliankanUiState(
        hasStarted = hasStarted,
        tiles = engine.tilesSnapshot,
        rows = engine.rows,
        cols = engine.cols,
        selected = engine.selected,
        moves = engine.moves,
        remainingPairs = engine.remainingPairs,
        totalPairs = engine.rows * engine.cols / 2,
        hintsUsed = hintsUsed,
        manualShuffles = engine.manualShuffles,
        autoShuffles = engine.autoShuffles,
        score = LianliankanScoring.scoreFor(
            moves = engine.moves,
            manualShuffles = engine.manualShuffles,
            hints = hintsUsed,
            won = false,
        ),
    )

    private fun syncState(
        hint: LianliankanHint? = null,
        path: LianliankanPath? = null,
    ) {
        _uiState.update { current ->
            current.copy(
                tiles = engine.tilesSnapshot,
                selected = engine.selected,
                hint = hint,
                path = path,
                moves = engine.moves,
                remainingPairs = engine.remainingPairs,
                hintsUsed = hintsUsed,
                manualShuffles = engine.manualShuffles,
                autoShuffles = engine.autoShuffles,
                score = LianliankanScoring.scoreFor(
                    moves = engine.moves,
                    manualShuffles = engine.manualShuffles,
                    hints = hintsUsed,
                    won = false,
                ),
                message = null,
                isGameOver = engine.isWon,
            )
        }
    }

    private fun showMessage(text: String) {
        _uiState.update { it.copy(message = text) }
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(MESSAGE_DURATION_MILLIS)
            _uiState.update { it.copy(message = null) }
        }
    }

    private fun schedulePathClear() {
        pathJob?.cancel()
        pathJob = viewModelScope.launch {
            delay(PATH_FLASH_MILLIS)
            _uiState.update { it.copy(path = null) }
        }
    }

    private fun cancelTransientJobs() {
        pathJob?.cancel()
        messageJob?.cancel()
        pathJob = null
        messageJob = null
    }

    companion object {
        const val PATH_FLASH_MILLIS = 320L
        const val MESSAGE_DURATION_MILLIS = 1600L

        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    LianliankanViewModel(
                        statsRepository = statsRepository,
                        savedStateHandle = createSavedStateHandle(),
                    )
                }
            }
    }
}
