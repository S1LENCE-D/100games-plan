package com.playbox.app.games.mastermind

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

class MastermindViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(GameId.MASTERMIND, statsRepository, savedStateHandle) {

    private var engine = MastermindEngine(MastermindDifficulty.NORMAL)
    private var finishHandled = false

    private val _uiState = MutableStateFlow(
        MastermindUiState(maxAttempts = engine.maxAttempts),
    )
    val uiState: StateFlow<MastermindUiState> = _uiState.asStateFlow()

    /** 在准备界面切换难度；开局后不可切换。 */
    fun selectDifficulty(difficulty: MastermindDifficulty) {
        if (_uiState.value.hasStarted) return
        engine = MastermindEngine(difficulty)
        _uiState.update {
            it.copy(
                difficulty = difficulty,
                maxAttempts = engine.maxAttempts,
                current = emptyList(),
                guesses = emptyList(),
            )
        }
        FeedbackController.tap()
    }

    fun startGame() {
        val difficulty = _uiState.value.difficulty
        engine = MastermindEngine(difficulty)
        finishHandled = false
        _uiState.value = MastermindUiState(
            hasStarted = true,
            difficulty = difficulty,
            maxAttempts = engine.maxAttempts,
        )
        markTutorialSeen()
        markGameOpenedOnce()
        FeedbackController.tap()
    }

    fun selectColor(color: MastermindColor) {
        val state = _uiState.value
        if (!state.canPickColor) return
        if (color.ordinal >= state.difficulty.colorCount) return
        _uiState.update { it.copy(current = it.current + color) }
        FeedbackController.tap()
    }

    fun removeSlot(index: Int) {
        val state = _uiState.value
        if (!state.canPlay || index !in state.current.indices) return
        _uiState.update {
            it.copy(current = it.current.filterIndexed { position, _ -> position != index })
        }
        FeedbackController.tap()
    }

    fun clearCurrent() {
        if (!_uiState.value.canPlay || _uiState.value.current.isEmpty()) return
        _uiState.update { it.copy(current = emptyList()) }
        FeedbackController.tap()
    }

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        engine.submit(state.current) ?: return
        val updated = state.copy(
            current = emptyList(),
            guesses = engine.guesses,
            won = engine.won,
            lost = engine.lost,
            score = engine.score(),
        )
        if (engine.isGameOver) {
            finishGame(updated)
        } else {
            _uiState.value = updated
            FeedbackController.card()
        }
    }

    private fun finishGame(updated: MastermindUiState) {
        if (finishHandled) return
        finishHandled = true
        if (engine.won) FeedbackController.win() else FeedbackController.gameOver()
        _uiState.value = updated
        viewModelScope.launch {
            val isNewRecord = if (engine.won) persistFinishedGame(updated.score) else false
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
        engine = MastermindEngine(difficulty)
        finishHandled = false
        _uiState.value = MastermindUiState(
            difficulty = difficulty,
            maxAttempts = engine.maxAttempts,
        )
    }

    /** 结算弹窗展示用：胜负揭晓后的密码。 */
    fun revealSecret(): List<MastermindColor> = engine.secret

    companion object {
        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MastermindViewModel(
                    statsRepository = statsRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
