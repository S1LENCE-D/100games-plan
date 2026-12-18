package com.playbox.app.games.nonogram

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
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NonogramViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(GameId.NONOGRAM, statsRepository, savedStateHandle) {

    private var engine = NonogramEngine(
        difficulty = NonogramDifficulty.NORMAL,
        puzzle = NonogramEngine.generatePuzzle(NonogramDifficulty.NORMAL, Random.Default),
    )
    private var finishHandled = false

    private val _uiState = MutableStateFlow(
        NonogramUiState(
            difficulty = engine.difficulty,
            size = engine.size,
            cells = engine.cells,
            rowClues = engine.rowClues,
            colClues = engine.colClues,
        ),
    )
    val uiState: StateFlow<NonogramUiState> = _uiState.asStateFlow()

    fun selectDifficulty(difficulty: NonogramDifficulty) {
        if (_uiState.value.hasStarted) return
        engine = NonogramEngine(difficulty, NonogramEngine.generatePuzzle(difficulty, Random.Default))
        _uiState.value = NonogramUiState(
            difficulty = difficulty,
            size = engine.size,
            cells = engine.cells,
            rowClues = engine.rowClues,
            colClues = engine.colClues,
        )
        FeedbackController.tap()
    }

    fun startGame() {
        val difficulty = _uiState.value.difficulty
        engine = NonogramEngine(difficulty, NonogramEngine.generatePuzzle(difficulty, Random.Default))
        finishHandled = false
        _uiState.value = NonogramUiState(
            hasStarted = true,
            difficulty = difficulty,
            size = engine.size,
            cells = engine.cells,
            rowClues = engine.rowClues,
            colClues = engine.colClues,
        )
        markTutorialSeen()
        markGameOpenedOnce()
        FeedbackController.tap()
    }

    fun toggleCell(index: Int) {
        if (!_uiState.value.canPlay) return
        val result = engine.toggle(index)
        if (result == NonogramMoveResult.UNCHANGED) return
        val state = _uiState.value.copy(
            cells = engine.cells,
            moves = engine.moves,
            solved = engine.solved,
            score = engine.score(),
        )
        if (engine.solved) {
            finishGame(state)
        } else {
            _uiState.value = state
            when (result) {
                NonogramMoveResult.CHANGED -> FeedbackController.tap()
                NonogramMoveResult.SOLVED -> Unit
                NonogramMoveResult.UNCHANGED -> Unit
            }
        }
    }

    fun hint() {
        val current = _uiState.value
        if (!current.canPlay || current.hintsRemaining <= 0) return
        if (!engine.hint()) return
        val state = current.copy(
            cells = engine.cells,
            moves = engine.moves,
            hintsRemaining = current.hintsRemaining - 1,
            solved = engine.solved,
            score = engine.score(),
        )
        FeedbackController.tap()
        if (engine.solved) finishGame(state) else _uiState.value = state
    }

    private fun finishGame(state: NonogramUiState) {
        if (finishHandled) return
        finishHandled = true
        FeedbackController.win()
        _uiState.value = state
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(state.score)
            _uiState.update { it.copy(showResult = true, isNewRecord = isNewRecord) }
        }
    }

    fun restart() {
        if (!_uiState.value.hasStarted) return
        startGame()
    }

    fun showReady() {
        if (_uiState.value.hasStarted && !_uiState.value.showResult) return
        val difficulty = _uiState.value.difficulty
        engine = NonogramEngine(difficulty, NonogramEngine.generatePuzzle(difficulty, Random.Default))
        finishHandled = false
        _uiState.value = NonogramUiState(
            difficulty = difficulty,
            size = engine.size,
            cells = engine.cells,
            rowClues = engine.rowClues,
            colClues = engine.colClues,
        )
    }

    fun resetCurrent() {
        if (!_uiState.value.canPlay) return
        engine.reset()
        _uiState.value = _uiState.value.copy(
            cells = engine.cells,
            moves = engine.moves,
            solved = engine.solved,
            score = engine.score(),
        )
        FeedbackController.tap()
    }

    companion object {
        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                NonogramViewModel(
                    statsRepository = statsRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
