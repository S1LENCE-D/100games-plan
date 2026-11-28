package com.playbox.app.games.connectfour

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
private data class SavedConnectFour(
    val snapshot: ConnectFourSnapshot,
    val mode: ConnectFourMode,
    val humanPlayer: Int,
)

class ConnectFourViewModel(
    statsRepository: GameStatsRepository,
    private val saveRepository: GameSaveRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.CONNECT_FOUR,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = ConnectFourEngine()
    private var aiJob: Job? = null
    private var finishHandled = false
    private var pendingSave: SavedConnectFour? = null
    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(ConnectFourUiState())

    init {
        viewModelScope.launch { loadPendingSave() }
    }
    val uiState: StateFlow<ConnectFourUiState> = _uiState.asStateFlow()

    fun selectMode(mode: ConnectFourMode) {
        if (_uiState.value.hasStarted) return
        _uiState.update { it.copy(mode = mode) }
    }

    fun selectHumanPlayer(player: Int) {
        if (_uiState.value.hasStarted) return
        _uiState.update { it.copy(humanPlayer = player) }
    }

    fun startGame() {
        aiJob?.cancel()
        engine = ConnectFourEngine()
        finishHandled = false
        val state = _uiState.value
        _uiState.value = ConnectFourUiState(
            board = engine.board,
            mode = state.mode,
            humanPlayer = state.humanPlayer,
            currentPlayer = engine.currentPlayer,
            hasStarted = true,
        )
        markGameOpenedOnce()
        clearPersistentSave()
        if (state.mode == ConnectFourMode.AI && state.humanPlayer == CONNECT_FOUR_YELLOW) {
            triggerAi()
        }
    }

    fun drop(column: Int) {
        val state = _uiState.value
        if (!state.hasStarted || state.isGameOver || state.showResult || state.isAiThinking) return
        if (state.mode == ConnectFourMode.AI && state.currentPlayer != state.humanPlayer) return
        if (engine.drop(column) < 0) return
        FeedbackController.discDrop()
        syncState()
        val after = _uiState.value
        if (after.isGameOver) {
            finishGame()
        } else if (after.mode == ConnectFourMode.AI && after.currentPlayer != after.humanPlayer) {
            triggerAi()
        }
    }

    fun undo() {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult || state.moveCount == 0) return
        aiJob?.cancel()
        _uiState.update { it.copy(isAiThinking = false) }
        if (state.mode == ConnectFourMode.AI) {
            if (state.lastMove?.player == state.humanPlayer) {
                engine.undo()
            } else {
                engine.undo()
                if (engine.moveCount > 0) engine.undo()
            }
        } else {
            engine.undo()
        }
        FeedbackController.tap()
        syncState()
        _uiState.update { it.copy(showResult = false, isNewRecord = false) }
        val after = _uiState.value
        if (after.mode == ConnectFourMode.AI && after.currentPlayer != after.humanPlayer && !after.isGameOver) {
            triggerAi()
        }
    }

    fun restart() {
        aiJob?.cancel()
        startGame()
    }

    fun saveGame() {
        val state = _uiState.value
        if (!state.hasStarted || state.isGameOver || state.isAiThinking) return
        val saved = SavedConnectFour(engine.snapshot(), state.mode, state.humanPlayer)
        viewModelScope.launch {
            runCatching { saveRepository.save(gameId, json.encodeToString(saved)) }
                .onFailure { throwable ->
                    com.playbox.app.diagnostics.AppLogger.warn("Save", "保存四子棋进度失败", throwable)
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
            if (state.hasStarted && !state.isGameOver) {
                val saved = SavedConnectFour(engine.snapshot(), state.mode, state.humanPlayer)
                runCatching { saveRepository.save(gameId, json.encodeToString(saved)) }
            }
            onSaved()
        }
    }

    private suspend fun loadPendingSave() {
        if (_uiState.value.hasStarted) return
        val raw = runCatching { saveRepository.load(gameId) }.getOrNull() ?: return
        val saved = runCatching { json.decodeFromString<SavedConnectFour>(raw) }.getOrNull() ?: return
        if (saved.snapshot.winner != 0) {
            runCatching { saveRepository.clear(gameId) }
            return
        }
        pendingSave = saved
        _uiState.update { it.copy(showSaveChoice = true) }
    }

    private fun applySavedGame(saved: SavedConnectFour) {
        engine = ConnectFourEngine.restore(saved.snapshot)
        _uiState.value = ConnectFourUiState(
            board = engine.board,
            mode = saved.mode,
            humanPlayer = saved.humanPlayer,
            currentPlayer = engine.currentPlayer,
            winner = engine.winner,
            winningCells = engine.winningCells,
            lastMove = engine.lastDrop,
            moveCount = engine.moveCount,
            isDraw = engine.isDraw,
            hasStarted = true,
        )
        if (saved.mode == ConnectFourMode.AI && engine.currentPlayer != saved.humanPlayer && !engine.isGameOver) {
            triggerAi()
        }
    }

    private fun clearPersistentSave() {
        viewModelScope.launch { runCatching { saveRepository.clear(gameId) } }
    }

    private fun triggerAi() {
        if (_uiState.value.mode != ConnectFourMode.AI) return
        aiJob?.cancel()
        _uiState.update { it.copy(isAiThinking = true) }
        aiJob = viewModelScope.launch {
            delay(460)
            if (_uiState.value.currentPlayer == _uiState.value.humanPlayer) {
                _uiState.update { it.copy(isAiThinking = false) }
                return@launch
            }
            val column = engine.chooseAiMove()
            if (column != null) {
                engine.drop(column)
                FeedbackController.discDrop()
            }
            _uiState.update { it.copy(isAiThinking = false) }
            syncState()
            if (_uiState.value.isGameOver) finishGame()
        }
    }

    private fun syncState() {
        _uiState.update {
            it.copy(
                board = engine.board,
                currentPlayer = engine.currentPlayer,
                winner = engine.winner,
                winningCells = engine.winningCells,
                lastMove = engine.lastDrop,
                moveCount = engine.moveCount,
                isDraw = engine.isDraw,
            )
        }
    }

    private fun finishGame() {
        if (finishHandled) return
        finishHandled = true
        aiJob?.cancel()
        val state = _uiState.value
        val humanWon = state.mode == ConnectFourMode.AI && state.winner == state.humanPlayer
        val score = when {
            state.mode != ConnectFourMode.AI -> 0
            humanWon -> (1000 - state.moveCount * 8).coerceAtLeast(100)
            state.isDraw -> 300
            else -> 0
        }
        _uiState.update { it.copy(score = score, isAiThinking = false) }
        if (state.mode == ConnectFourMode.AI) {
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
            state.mode != ConnectFourMode.AI -> if (state.winner != 0) {
                FeedbackController.win()
            } else {
                FeedbackController.clear()
            }
            state.winner == state.humanPlayer -> FeedbackController.win()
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
                    ConnectFourViewModel(
                        statsRepository = statsRepository,
                        saveRepository = saveRepository,
                        savedStateHandle = createSavedStateHandle(),
                    )
                }
            }
    }
}
