package com.playbox.app.games.down100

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
import kotlin.random.Random

/**
 * 是男人就下100层 ViewModel：固定 16ms 循环推进下落、处理输入与平台事件，并结算最高分。
 */
class Down100ViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.DOWN_100,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = Down100Engine()
    private var finishHandled = false

    private val _uiState = MutableStateFlow(stateFromEngine(hasStarted = false))
    val uiState: StateFlow<Down100UiState> = _uiState.asStateFlow()

    init {
        markGameOpenedOnce()
    }

    fun startGame() {
        engine = Down100Engine(seed = Random.nextLong())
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
        engine.releaseDirection()
        _uiState.update { it.copy(isPaused = !it.isPaused) }
    }

    fun onLifecyclePause() {
        val state = _uiState.value
        if (!state.hasStarted || state.isPaused || state.isGameOver) return
        togglePause()
    }

    fun pressLeft() {
        if (canControl()) engine.pressLeft()
    }

    fun pressRight() {
        if (canControl()) engine.pressRight()
    }

    fun releaseDirection() {
        engine.releaseDirection()
    }

    fun dragTo(worldX: Float) {
        if (canControl()) engine.dragTo(worldX)
    }

    fun endDrag() {
        engine.endDrag()
    }

    private fun canControl(): Boolean {
        val state = _uiState.value
        return state.hasStarted && !state.isPaused && !state.isGameOver
    }

    private fun startLoop() {
        startGameLoop(
            intervalMillis = { 16L },
            onTick = {
                val state = _uiState.value
                if (state.hasStarted && !state.isPaused && !state.isGameOver) {
                    engine.update(TICK_SECONDS)
                    val events = engine.events
                    if (Down100Event.FLOOR_REACHED in events) FeedbackController.drop()
                    if (Down100Event.BOUNCED in events) FeedbackController.merge()
                    if (Down100Event.PLATFORM_BROKE in events) FeedbackController.error()
                    if (engine.isGameOver) {
                        finishGame()
                    } else {
                        _uiState.update {
                            it.copy(
                                floors = engine.floors,
                                playerX = engine.playerX,
                                playerY = engine.playerY,
                                isGrounded = engine.isGrounded,
                                platforms = engine.platforms,
                                deathReason = engine.deathReason,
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
        if (engine.isWin) FeedbackController.win() else FeedbackController.gameOver()
        _uiState.update {
            it.copy(
                isPaused = false,
                isGameOver = true,
                isWin = engine.isWin,
                floors = engine.floors,
                playerX = engine.playerX,
                playerY = engine.playerY,
                isGrounded = engine.isGrounded,
                platforms = engine.platforms,
                deathReason = engine.deathReason,
            )
        }
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(engine.floors)
            _uiState.update { it.copy(isNewRecord = isNewRecord, showResult = true) }
        }
    }

    private fun stateFromEngine(hasStarted: Boolean): Down100UiState = Down100UiState(
        hasStarted = hasStarted,
        floors = engine.floors,
        playerX = engine.playerX,
        playerY = engine.playerY,
        isGrounded = engine.isGrounded,
        platforms = engine.platforms,
        deathReason = engine.deathReason,
    )

    companion object {
        private const val TICK_SECONDS = 0.016f

        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    Down100ViewModel(
                        statsRepository = statsRepository,
                        savedStateHandle = createSavedStateHandle(),
                    )
                }
            }
    }
}
