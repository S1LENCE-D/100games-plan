package com.playbox.app.games.reversi

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.playbox.app.domain.model.GameId
import com.playbox.app.domain.repository.GameSaveRepository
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class SavedReversi(
    val snapshot: ReversiSnapshot,
    val mode: ReversiMode,
    val humanColor: Int,
)

class ReversiViewModel(
    statsRepository: GameStatsRepository,
    private val saveRepository: GameSaveRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.REVERSI,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = ReversiEngine()
    private var aiJob: Job? = null
    private var finishHandled = false
    private var pendingSave: SavedReversi? = null
    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(ReversiUiState())

    init {
        viewModelScope.launch { loadPendingSave() }
    }
    val uiState: StateFlow<ReversiUiState> = _uiState.asStateFlow()

    fun selectMode(mode: ReversiMode) {
        if (_uiState.value.hasStarted) return
        _uiState.update { it.copy(mode = mode) }
    }

    fun selectHumanColor(color: Int) {
        if (_uiState.value.hasStarted) return
        _uiState.update { it.copy(humanColor = color) }
    }

    fun startGame() {
        aiJob?.cancel()
        engine = ReversiEngine()
        finishHandled = false
        val state = _uiState.value
        _uiState.value = ReversiUiState(
            board = engine.board,
            mode = state.mode,
            humanColor = state.humanColor,
            currentPlayer = engine.currentPlayer,
            legalMoves = engine.legalMoves,
            blackCount = engine.blackCount,
            whiteCount = engine.whiteCount,
            hasStarted = true,
        )
        markGameOpenedOnce()
        clearPersistentSave()
        if (state.mode == ReversiMode.AI && engine.currentPlayer != state.humanColor) {
            triggerAi()
        }
    }

    fun tapCell(index: Int) {
        val state = _uiState.value
        if (!state.hasStarted || state.gameOver || state.showResult || state.isAiThinking) return
        if (state.mode == ReversiMode.AI && state.currentPlayer != state.humanColor) return
        if (!engine.canPlay(index)) return
        engine.play(index)
        FeedbackController.discDrop()
        syncState()
        val after = _uiState.value
        if (after.gameOver) {
            finishGame()
        } else if (after.mode == ReversiMode.AI && after.currentPlayer != after.humanColor) {
            triggerAi()
        }
    }

    fun undo() {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult || state.blackCount + state.whiteCount <= 4) return
        aiJob?.cancel()
        _uiState.update { it.copy(isAiThinking = false) }
        if (state.mode == ReversiMode.AI) {
            // 人机模式撤回一整轮：至少回到人类上一次落子前。
            engine.undo()
            if (engine.currentPlayer != state.humanColor && !engine.gameOver) engine.undo()
        } else {
            engine.undo()
        }
        FeedbackController.tap()
        syncState()
        _uiState.update { it.copy(showResult = false, isNewRecord = false) }
        val after = _uiState.value
        if (after.mode == ReversiMode.AI && after.currentPlayer != after.humanColor && !after.gameOver) {
            triggerAi()
        }
    }

    fun restart() {
        aiJob?.cancel()
        startGame()
    }

    fun saveGame() {
        val state = _uiState.value
        if (!state.hasStarted || state.gameOver || state.isAiThinking) return
        val saved = SavedReversi(engine.snapshot(), state.mode, state.humanColor)
        viewModelScope.launch {
            runCatching { saveRepository.save(gameId, json.encodeToString(saved)) }
                .onFailure { throwable ->
                    com.playbox.app.diagnostics.AppLogger.warn("Save", "保存黑白棋进度失败", throwable)
                }
        }
    }

    fun resumeSavedGame() {
        val saved = pendingSave ?: return
        pendingSave = null
        applySavedGame(saved)
    }

    fun startNewGameFromSave() {
        pendingSave = null
        _uiState.update { it.copy(showSaveChoice = false) }
        clearPersistentSave()
    }

    fun saveAndExit(onSaved: () -> Unit) {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.hasStarted && !state.gameOver) {
                val saved = SavedReversi(engine.snapshot(), state.mode, state.humanColor)
                runCatching { saveRepository.save(gameId, json.encodeToString(saved)) }
            }
            onSaved()
        }
    }

    private suspend fun loadPendingSave() {
        if (_uiState.value.hasStarted) return
        val raw = runCatching { saveRepository.load(gameId) }.getOrNull() ?: return
        val saved = runCatching { json.decodeFromString<SavedReversi>(raw) }.getOrNull() ?: return
        if (saved.snapshot.gameOver) {
            runCatching { saveRepository.clear(gameId) }
            return
        }
        pendingSave = saved
        _uiState.update { it.copy(showSaveChoice = true) }
    }

    private fun applySavedGame(saved: SavedReversi) {
        engine = ReversiEngine.restore(saved.snapshot)
        syncState(
            base = ReversiUiState(
                mode = saved.mode,
                humanColor = saved.humanColor,
                hasStarted = true,
            ),
        )
        if (saved.mode == ReversiMode.AI && engine.currentPlayer != saved.humanColor && !engine.gameOver) {
            triggerAi()
        }
    }

    private fun clearPersistentSave() {
        viewModelScope.launch { runCatching { saveRepository.clear(gameId) } }
    }

    private fun triggerAi() {
        if (_uiState.value.mode != ReversiMode.AI) return
        aiJob?.cancel()
        _uiState.update { it.copy(isAiThinking = true) }
        aiJob = viewModelScope.launch {
            delay(280)
            while (!engine.gameOver && engine.currentPlayer != _uiState.value.humanColor) {
                engine.advancePassIfNeeded()
                if (engine.gameOver || engine.currentPlayer == _uiState.value.humanColor) break
                val move = engine.chooseAiMove()
                if (move == null) {
                    engine.advancePassIfNeeded()
                    continue
                }
                engine.play(move)
                FeedbackController.discDrop()
            }
            _uiState.update { it.copy(isAiThinking = false) }
            syncState()
            if (_uiState.value.gameOver) finishGame()
        }
    }

    private fun syncState(base: ReversiUiState = _uiState.value) {
        _uiState.value = base.copy(
            board = engine.board,
            currentPlayer = engine.currentPlayer,
            legalMoves = engine.legalMoves,
            blackCount = engine.blackCount,
            whiteCount = engine.whiteCount,
            lastMove = engine.lastMove,
            lastFlipped = engine.lastFlipped,
            passedPlayer = engine.passedPlayer,
            gameOver = engine.gameOver,
            winner = engine.winner,
            isDraw = engine.gameOver && engine.winner == 0,
        )
    }

    private fun finishGame() {
        if (finishHandled) return
        finishHandled = true
        aiJob?.cancel()
        syncState()
        val state = _uiState.value
        val humanWon = state.mode == ReversiMode.AI && state.winner == state.humanColor
        val humanCount = if (state.humanColor == REVERSI_BLACK) state.blackCount else state.whiteCount
        val score = when {
            state.mode != ReversiMode.AI -> 0
            humanWon -> 200 + humanCount * 8
            state.isDraw -> 200
            else -> 0
        }
        _uiState.update { it.copy(score = score, isAiThinking = false) }
        if (state.mode == ReversiMode.AI) {
            viewModelScope.launch {
                clearPersistentSave()
                val isNewRecord = if (score > 0) persistFinishedGame(score) else false
                _uiState.update { it.copy(showResult = true, isNewRecord = isNewRecord) }
            }
        } else {
            clearPersistentSave()
            _uiState.update { it.copy(showResult = true) }
        }
        when {
            state.mode != ReversiMode.AI -> if (state.winner != 0) {
                FeedbackController.win()
            } else {
                FeedbackController.clear()
            }
            state.winner == state.humanColor -> FeedbackController.win()
            state.isDraw -> FeedbackController.clear()
            else -> FeedbackController.gameOver()
        }
    }

    companion object {
        fun factory(
            statsRepository: GameStatsRepository,
            saveRepository: GameSaveRepository,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ReversiViewModel(
                        statsRepository = statsRepository,
                        saveRepository = saveRepository,
                        savedStateHandle = createSavedStateHandle(),
                    )
                }
            }
    }
}
