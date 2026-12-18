package com.playbox.app.games.klondike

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

class KlondikeViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(GameId.KLONDIKE, statsRepository, savedStateHandle) {

    private var engine = KlondikeEngine()
    private var finishHandled = false

    private val _uiState = MutableStateFlow(KlondikeUiState())
    val uiState: StateFlow<KlondikeUiState> = _uiState.asStateFlow()

    fun startGame() {
        engine = KlondikeEngine()
        finishHandled = false
        _uiState.value = syncState(hasStarted = true)
        markTutorialSeen()
        markGameOpenedOnce()
        FeedbackController.tap()
    }

    fun tapStock() {
        if (!_uiState.value.canPlay) return
        if (engine.tapStock()) {
            FeedbackController.card()
            updateAfterAction()
        }
    }

    fun tapWaste() {
        if (!_uiState.value.canPlay) return
        if (engine.tapWaste()) {
            FeedbackController.tap()
            updateAfterAction()
        }
    }

    fun tapFoundation(index: Int) {
        if (!_uiState.value.canPlay) return
        if (engine.tapFoundation(index)) {
            FeedbackController.card()
            updateAfterAction()
        }
    }

    fun tapTableau(column: Int, cardIndex: Int) {
        if (!_uiState.value.canPlay) return
        if (engine.tapTableau(column, cardIndex)) {
            FeedbackController.tap()
            updateAfterAction()
        }
    }

    fun tapColumnBackground(column: Int) {
        if (!_uiState.value.canPlay) return
        if (engine.tapColumnBackground(column)) {
            FeedbackController.card()
            updateAfterAction()
        }
    }

    fun autoFoundation() {
        if (!_uiState.value.canPlay) return
        if (engine.autoMoveToFoundation()) {
            FeedbackController.card()
            updateAfterAction()
        }
    }

    fun undo() {
        if (!_uiState.value.canPlay) return
        if (engine.undo()) {
            FeedbackController.tap()
            _uiState.value = syncState(hasStarted = true)
        }
    }

    private fun updateAfterAction() {
        val state = syncState(hasStarted = true)
        if (engine.won) {
            finishGame(state)
        } else {
            _uiState.value = state
        }
    }

    private fun finishGame(state: KlondikeUiState) {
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
        engine = KlondikeEngine()
        finishHandled = false
        _uiState.value = KlondikeUiState()
    }

    private fun syncState(hasStarted: Boolean): KlondikeUiState = KlondikeUiState(
        hasStarted = hasStarted,
        stockCount = engine.stockCount,
        waste = engine.wasteCards,
        foundations = engine.foundationCards,
        tableau = engine.tableauCards,
        selected = engine.selected,
        moves = engine.moves,
        foundationCount = engine.foundationCount,
        won = engine.won,
        score = if (engine.won) engine.score() else 0,
        canUndo = engine.canUndo,
        canDraw = engine.canDraw,
        canAutoFoundation = engine.canAutoFoundation,
    )

    companion object {
        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                KlondikeViewModel(
                    statsRepository = statsRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
