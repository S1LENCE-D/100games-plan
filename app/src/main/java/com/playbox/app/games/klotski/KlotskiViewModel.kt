package com.playbox.app.games.klotski

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.playbox.app.diagnostics.AppLogger
import com.playbox.app.domain.model.GameId
import com.playbox.app.domain.repository.GameSaveRepository
import com.playbox.app.domain.repository.GameStatsRepository
import com.playbox.app.feedback.FeedbackController
import com.playbox.app.games.common.BaseGameViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class KlotskiViewModel(
    statsRepository: GameStatsRepository,
    private val saveRepository: GameSaveRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.KLOTSKI,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = KlotskiEngine()
    private var pendingSave: KlotskiSnapshot? = null
    private var finishHandled = false
    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(KlotskiUiState().withEngine(engine))
    val uiState: StateFlow<KlotskiUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { loadPendingSave() }
    }

    fun startGame() {
        engine = KlotskiEngine()
        finishHandled = false
        _uiState.value = KlotskiUiState(hasStarted = true).withEngine(engine)
        markGameOpenedOnce()
        clearPersistentSave()
    }

    fun selectPiece(id: String) {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult || state.isSolved) return
        if (engine.piece(id) == null) return
        if (state.selectedId == id) return
        FeedbackController.tap()
        _uiState.update {
            it.copy(
                selectedId = id,
                legalDirections = engine.legalMoves(id).toSet(),
            )
        }
    }

    fun clearSelection() {
        val state = _uiState.value
        if (!state.hasStarted || state.selectedId == null) return
        _uiState.update { it.copy(selectedId = null, legalDirections = emptySet()) }
    }

    /** 直接滑动某个方块时调用，不要求先点选。 */
    fun movePiece(id: String, direction: KlotskiDirection) {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult || state.isSolved) return
        if (engine.piece(id) == null) return
        if (!engine.move(id, direction)) return
        _uiState.update { it.copy(selectedId = id) }
        FeedbackController.stonePlace()
        syncFromEngine()
        if (engine.isSolved) completeLevel()
    }

    fun move(direction: KlotskiDirection) {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult || state.isSolved) return
        val id = state.selectedId ?: return
        if (!engine.move(id, direction)) return
        FeedbackController.stonePlace()
        syncFromEngine()
        if (engine.isSolved) completeLevel()
    }

    fun undo() {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult || state.isSolved) return
        if (!engine.undo()) return
        FeedbackController.tap()
        syncFromEngine()
    }

    fun restartLevel() {
        val state = _uiState.value
        if (!state.hasStarted) return
        val adjustedTotal = if (state.isSolved) {
            (state.score - state.lastLevelScore).coerceAtLeast(0)
        } else {
            state.score
        }
        engine = KlotskiEngine(
            levelIndex = state.levelIndex,
            initialTotalScore = adjustedTotal,
        )
        finishHandled = false
        _uiState.value = KlotskiUiState(
            hasStarted = true,
            levelIndex = state.levelIndex,
            score = adjustedTotal,
        ).withEngine(engine)
        FeedbackController.tap()
    }

    fun nextLevel() {
        val state = _uiState.value
        if (!state.isSolved || state.isLastLevel) return
        val nextIndex = (state.levelIndex + 1).coerceAtMost(KlotskiEngine.KLOTSKI_LEVEL_COUNT - 1)
        engine = KlotskiEngine(
            levelIndex = nextIndex,
            initialTotalScore = state.score,
        )
        finishHandled = false
        _uiState.value = KlotskiUiState(
            hasStarted = true,
            levelIndex = nextIndex,
            score = state.score,
        ).withEngine(engine)
    }

    fun saveGame() {
        val state = _uiState.value
        if (!state.hasStarted || state.isSolved) return
        viewModelScope.launch {
            runCatching { saveRepository.save(gameId, json.encodeToString(engine.snapshot())) }
                .onFailure { AppLogger.warn("Save", "保存华容道进度失败", it) }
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
            if (state.hasStarted && !state.isSolved) {
                runCatching { saveRepository.save(gameId, json.encodeToString(engine.snapshot())) }
                    .onFailure { AppLogger.warn("Save", "退出时保存华容道进度失败", it) }
            }
            onSaved()
        }
    }

    private suspend fun loadPendingSave() {
        if (_uiState.value.hasStarted) return
        val raw = runCatching { saveRepository.load(gameId) }.getOrNull() ?: return
        val snapshot = runCatching { json.decodeFromString<KlotskiSnapshot>(raw) }.getOrNull() ?: return
        val restored = KlotskiEngine.restore(snapshot) ?: run {
            runCatching { saveRepository.clear(gameId) }
            return
        }
        if (restored.isSolved) {
            runCatching { saveRepository.clear(gameId) }
            return
        }
        pendingSave = snapshot
        _uiState.update { it.copy(showSaveChoice = true) }
    }

    private fun applySavedGame(snapshot: KlotskiSnapshot) {
        val restored = KlotskiEngine.restore(snapshot) ?: return
        engine = restored
        finishHandled = false
        _uiState.value = KlotskiUiState(
            hasStarted = true,
            levelIndex = engine.levelIndex,
            score = engine.score,
        ).withEngine(engine)
        markGameOpenedOnce()
    }

    private fun completeLevel() {
        if (finishHandled) return
        finishHandled = true
        val levelScore = engine.levelScore()
        engine.addLevelScore(levelScore)
        val last = engine.levelIndex >= KlotskiEngine.KLOTSKI_LEVEL_COUNT - 1
        val total = engine.score
        _uiState.update {
            it.copy(
                score = total,
                lastLevelScore = levelScore,
                isSolved = true,
                showResult = true,
                isNewRecord = false,
                canUndo = engine.canUndo,
            )
        }
        if (last) {
            viewModelScope.launch {
                clearPersistentSave()
                val record = persistFinishedGame(total)
                _uiState.update { it.copy(isNewRecord = record) }
            }
        } else {
            clearPersistentSave()
        }
        FeedbackController.win()
    }

    private fun syncFromEngine() {
        val state = _uiState.value
        val selected = state.selectedId?.takeIf { engine.piece(it) != null }
        _uiState.update {
            it.copy(
                levelIndex = engine.levelIndex,
                pieces = engine.pieceStates,
                selectedId = selected,
                legalDirections = selected?.let { id -> engine.legalMoves(id).toSet() } ?: emptySet(),
                moves = engine.moveCount,
                score = engine.score,
                isSolved = engine.isSolved,
                canUndo = engine.canUndo,
            )
        }
    }

    private fun clearPersistentSave() {
        viewModelScope.launch { runCatching { saveRepository.clear(gameId) } }
    }

    private fun KlotskiUiState.withEngine(engine: KlotskiEngine): KlotskiUiState = copy(
        levelIndex = engine.levelIndex,
        pieces = engine.pieceStates,
        selectedId = null,
        legalDirections = emptySet(),
        moves = engine.moveCount,
        score = engine.score,
        isSolved = engine.isSolved,
        canUndo = engine.canUndo,
    )

    companion object {
        fun factory(
            statsRepository: GameStatsRepository,
            saveRepository: GameSaveRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                KlotskiViewModel(
                    statsRepository = statsRepository,
                    saveRepository = saveRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
