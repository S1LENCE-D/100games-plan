package com.playbox.app.games.simon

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

class SimonViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.SIMON,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private val engine = SimonEngine()
    private var job: Job? = null
    private var finishHandled = false

    private val _uiState = MutableStateFlow(SimonUiState())
    val uiState: StateFlow<SimonUiState> = _uiState.asStateFlow()

    fun startGame() {
        job?.cancel()
        finishHandled = false
        engine.start()
        _uiState.value = SimonUiState(
            sequence = engine.sequence,
            round = engine.round,
            hasStarted = true,
            phase = SimonPhase.PLAYBACK,
        )
        markGameOpenedOnce()
        job = viewModelScope.launch {
            delay(300)
            runPlayback()
        }
    }

    fun tap(color: SimonColor) {
        val state = _uiState.value
        if (!state.hasStarted || state.phase != SimonPhase.INPUT) return
        val result = engine.submit(color)
        when (result) {
            SimonInputResult.IGNORED -> Unit
            SimonInputResult.PROGRESS -> {
                playPad(color)
                _uiState.update { it.copy(activePad = color) }
                job?.cancel()
                job = viewModelScope.launch {
                    delay(140)
                    _uiState.update { it.copy(activePad = null) }
                }
            }
            SimonInputResult.ROUND_COMPLETE -> {
                FeedbackController.clear()
                val gained = SimonEngine.scoreForRound(engine.round)
                _uiState.update {
                    it.copy(
                        score = it.score + gained,
                        lastRoundScore = gained,
                        activePad = color,
                        sequence = engine.sequence,
                        phase = SimonPhase.PLAYBACK,
                    )
                }
                job?.cancel()
                job = viewModelScope.launch {
                    delay(380)
                    _uiState.update { it.copy(activePad = null) }
                    engine.nextRound()
                    _uiState.update {
                        it.copy(
                            sequence = engine.sequence,
                            round = engine.round,
                            phase = SimonPhase.PLAYBACK,
                        )
                    }
                    runPlayback()
                }
            }
            SimonInputResult.WRONG -> {
                FeedbackController.gameOver()
                _uiState.update {
                    it.copy(activePad = color, wrongPad = color, phase = SimonPhase.GAME_OVER)
                }
                finishGame()
            }
        }
    }

    fun restart() {
        startGame()
    }

    private suspend fun runPlayback() {
        _uiState.update { it.copy(phase = SimonPhase.PLAYBACK, activePad = null, wrongPad = null) }
        delay(260)
        for (color in engine.sequence) {
            _uiState.update { it.copy(activePad = color) }
            playPad(color)
            delay(430)
            _uiState.update { it.copy(activePad = null) }
            delay(150)
        }
        _uiState.update { it.copy(phase = SimonPhase.INPUT) }
    }

    private fun playPad(color: SimonColor) {
        when (color) {
            SimonColor.GREEN -> FeedbackController.simonGreen()
            SimonColor.RED -> FeedbackController.simonRed()
            SimonColor.YELLOW -> FeedbackController.simonYellow()
            SimonColor.BLUE -> FeedbackController.simonBlue()
        }
    }

    private fun finishGame() {
        if (finishHandled) return
        finishHandled = true
        val score = _uiState.value.score
        viewModelScope.launch {
            delay(350)
            val isNewRecord = if (score > 0) persistFinishedGame(score) else false
            _uiState.update { it.copy(showResult = true, isNewRecord = isNewRecord) }
        }
    }

    companion object {
        fun factory(
            statsRepository: GameStatsRepository,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    SimonViewModel(
                        statsRepository = statsRepository,
                        savedStateHandle = createSavedStateHandle(),
                    )
                }
            }
    }
}
