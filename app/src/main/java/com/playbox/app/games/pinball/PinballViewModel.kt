package com.playbox.app.games.pinball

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 弹球 ViewModel：负责固定 16ms tick、挡板输入、三条球的生命周期与最高分结算。
 */
class PinballViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.PINBALL,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = PinballEngine()
    private var finishHandled = false

    private val _uiState = MutableStateFlow(
        PinballUiState(
            bumpers = engine.bumpers,
            leftFlipper = engine.leftFlipperSegment(),
            rightFlipper = engine.rightFlipperSegment(),
        ),
    )
    val uiState: StateFlow<PinballUiState> = _uiState.asStateFlow()

    init {
        markGameOpenedOnce()
    }

    fun startGame() {
        engine = PinballEngine()
        engine.startGame()
        finishHandled = false
        _uiState.value = stateFromEngine(hasStarted = true)
        startLoop()
    }

    fun restart() {
        startGame()
    }

    fun togglePause() {
        val state = _uiState.value
        if (!state.hasStarted || state.isGameOver) return
        val nextPaused = !state.isPaused
        if (nextPaused) {
            engine.setFlippers(false, false)
            _uiState.update {
                it.copy(
                    isPaused = true,
                    leftFlipperActive = false,
                    rightFlipperActive = false,
                    leftFlipper = engine.leftFlipperSegment(),
                    rightFlipper = engine.rightFlipperSegment(),
                )
            }
        } else {
            _uiState.update { it.copy(isPaused = false) }
        }
    }

    fun onLifecyclePause() {
        val state = _uiState.value
        if (!state.hasStarted || state.isPaused || state.isGameOver) return
        togglePause()
    }

    fun setFlippers(left: Boolean, right: Boolean) {
        val state = _uiState.value
        if (!state.hasStarted || state.isPaused || state.isGameOver) return
        engine.setFlippers(left, right)
        _uiState.update {
            it.copy(
                leftFlipperActive = left,
                rightFlipperActive = right,
                leftFlipper = engine.leftFlipperSegment(),
                rightFlipper = engine.rightFlipperSegment(),
            )
        }
    }

    private fun startLoop() {
        startGameLoop(
            intervalMillis = { 16L },
            onTick = {
                val state = _uiState.value
                if (state.hasStarted && !state.isPaused && !state.isGameOver) {
                    val previousScore = engine.score
                    val previousBalls = engine.ballsLeft
                    engine.update(TICK_SECONDS)
                    if (engine.score > previousScore) FeedbackController.merge()
                    if (engine.ballsLeft < previousBalls && engine.ballsLeft > 0) FeedbackController.error()
                    if (engine.isGameOver) {
                        finishGame()
                    } else {
                        _uiState.update {
                            it.copy(
                                score = engine.score,
                                ballsLeft = engine.ballsLeft,
                                ball = engine.ball,
                                targets = engine.targets,
                                multiplier = engine.multiplier,
                                leftFlipper = engine.leftFlipperSegment(),
                                rightFlipper = engine.rightFlipperSegment(),
                                leftFlipperActive = engine.leftFlipperActive,
                                rightFlipperActive = engine.rightFlipperActive,
                            )
                        }
                    }
                }
            },
        )
    }

    private fun finishGame() {
        if (finishHandled) return
        finishHandled = true
        stopGameLoop()
        engine.setFlippers(false, false)
        FeedbackController.gameOver()
        _uiState.update {
            it.copy(
                isPaused = false,
                isGameOver = true,
                score = engine.score,
                ballsLeft = engine.ballsLeft,
                leftFlipperActive = false,
                rightFlipperActive = false,
                leftFlipper = engine.leftFlipperSegment(),
                rightFlipper = engine.rightFlipperSegment(),
            )
        }
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(engine.score)
            _uiState.update { it.copy(isNewRecord = isNewRecord, showResult = true) }
        }
    }

    private fun stateFromEngine(hasStarted: Boolean): PinballUiState = PinballUiState(
        hasStarted = hasStarted,
        score = engine.score,
        ballsLeft = engine.ballsLeft,
        ball = engine.ball,
        bumpers = engine.bumpers,
        targets = engine.targets,
        multiplier = engine.multiplier,
        leftFlipper = engine.leftFlipperSegment(),
        rightFlipper = engine.rightFlipperSegment(),
        leftFlipperActive = engine.leftFlipperActive,
        rightFlipperActive = engine.rightFlipperActive,
        isGameOver = engine.isGameOver,
    )

    companion object {
        private const val TICK_SECONDS = 0.016f

        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    PinballViewModel(
                        statsRepository = statsRepository,
                        savedStateHandle = createSavedStateHandle(),
                    )
                }
            }
    }
}
