package com.playbox.app.games.hanoi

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

class HanoiViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.HANOI,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = HanoiEngine(3)
    private var finishHandled = false

    private val _uiState = MutableStateFlow(
        HanoiUiState(
            pegs = engine.pegs,
            minMoves = engine.minimumMoves,
        ),
    )
    val uiState: StateFlow<HanoiUiState> = _uiState.asStateFlow()

    fun startGame(diskCount: Int) {
        val safeCount = diskCount.coerceIn(HanoiEngine.MIN_DISKS, HanoiEngine.MAX_DISKS)
        engine = HanoiEngine(safeCount)
        finishHandled = false
        markTutorialSeen()
        markGameOpenedOnce()
        _uiState.value = HanoiUiState(
            hasStarted = true,
            diskCount = safeCount,
            pegs = engine.pegs,
            minMoves = engine.minimumMoves,
        )
    }

    fun tapPeg(peg: Int) {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult) return
        val result = engine.tapPeg(peg)
        when (result) {
            HanoiTapResult.INVALID -> FeedbackController.error()
            HanoiTapResult.SELECTED, HanoiTapResult.DESELECTED -> FeedbackController.tap()
            HanoiTapResult.MOVED -> FeedbackController.stonePlace()
            HanoiTapResult.SOLVED -> FeedbackController.stonePlace()
        }
        syncFromEngine()
        if (result == HanoiTapResult.SOLVED || engine.isSolved()) {
            completeGame()
        }
    }

    fun undo() {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult || !state.canUndo) return
        if (!engine.undo()) return
        FeedbackController.tap()
        syncFromEngine()
    }

    fun restart() {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult) return
        engine.reset()
        FeedbackController.tap()
        syncFromEngine()
    }

    fun showReady() {
        val count = engine.diskCount
        engine = HanoiEngine(count)
        _uiState.value = HanoiUiState(
            hasStarted = false,
            diskCount = count,
            pegs = engine.pegs,
            minMoves = engine.minimumMoves,
        )
    }

    private fun syncFromEngine() {
        _uiState.update {
            it.copy(
                pegs = engine.pegs,
                selectedPeg = engine.selectedPeg,
                moves = engine.moves,
                minMoves = engine.minimumMoves,
                score = engine.score(),
            )
        }
    }

    private fun completeGame() {
        if (finishHandled) return
        finishHandled = true
        val finalScore = engine.score()
        FeedbackController.win()
        _uiState.update {
            it.copy(
                pegs = engine.pegs,
                selectedPeg = null,
                moves = engine.moves,
                score = finalScore,
                showResult = true,
            )
        }
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(finalScore)
            _uiState.update { it.copy(isNewRecord = isNewRecord) }
        }
    }

    companion object {
        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HanoiViewModel(
                    statsRepository = statsRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
