package com.playbox.app.games.sokoban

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

class SokobanViewModel(
    statsRepository: GameStatsRepository,
    private val saveRepository: GameSaveRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.SOKOBAN,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = SokobanEngine(SokobanGenerator.generate(0))
    private var pendingSave: SokobanSnapshot? = null
    private var finishHandled = false
    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(SokobanUiState().withLevel(engine))
    val uiState: StateFlow<SokobanUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { loadPendingSave() }
    }

    fun startGame() {
        engine = SokobanEngine(SokobanGenerator.generate(0))
        finishHandled = false
        _uiState.value = SokobanUiState(hasStarted = true).withLevel(engine)
        markGameOpenedOnce()
        clearPersistentSave()
    }

    fun move(direction: SokobanDirection) {
        val state = _uiState.value
        if (!state.hasStarted || state.showResult || state.isSolved) return
        val result = engine.move(direction)
        when (result) {
            SokobanMoveResult.WALK -> Unit
            SokobanMoveResult.PUSH -> FeedbackController.stonePlace()
            SokobanMoveResult.WALL, SokobanMoveResult.BLOCKED -> return
        }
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
            (state.totalScore - state.lastLevelScore).coerceAtLeast(0)
        } else {
            state.totalScore
        }
        engine = SokobanEngine(
            level = SokobanLevel(
                name = state.levelName,
                width = state.width,
                height = state.height,
                walls = state.walls,
                targets = state.targets,
                startPlayer = state.startPlayer,
                startBoxes = state.startBoxes,
            ),
            levelIndex = state.levelIndex,
            initialTotalScore = adjustedTotal,
        )
        finishHandled = false
        _uiState.value = SokobanUiState(
            hasStarted = true,
            levelIndex = state.levelIndex,
            totalScore = adjustedTotal,
        ).withLevel(engine)
        FeedbackController.tap()
    }

    fun nextLevel() {
        val state = _uiState.value
        if (!state.isSolved || state.isLastLevel) return
        val nextIndex = (state.levelIndex + 1).coerceAtMost(SokobanGenerator.LEVEL_COUNT - 1)
        engine = SokobanEngine(
            level = SokobanGenerator.generate(nextIndex),
            levelIndex = nextIndex,
            initialTotalScore = state.totalScore,
        )
        finishHandled = false
        _uiState.value = SokobanUiState(
            hasStarted = true,
            levelIndex = nextIndex,
            totalScore = state.totalScore,
        ).withLevel(engine)
    }

    fun saveGame() {
        val state = _uiState.value
        if (!state.hasStarted || state.isSolved) return
        val snapshot = engine.snapshot()
        viewModelScope.launch {
            runCatching { saveRepository.save(gameId, json.encodeToString(snapshot)) }
                .onFailure { AppLogger.warn("Save", "保存推箱子进度失败", it) }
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
                    .onFailure { AppLogger.warn("Save", "退出时保存推箱子进度失败", it) }
            }
            onSaved()
        }
    }

    private suspend fun loadPendingSave() {
        if (_uiState.value.hasStarted) return
        val raw = runCatching { saveRepository.load(gameId) }.getOrNull() ?: return
        val snapshot = runCatching { json.decodeFromString<SokobanSnapshot>(raw) }.getOrNull() ?: return
        val restored = SokobanEngine.restore(snapshot) ?: run {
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

    private fun applySavedGame(snapshot: SokobanSnapshot) {
        val restored = SokobanEngine.restore(snapshot) ?: return
        engine = restored
        finishHandled = false
        _uiState.value = SokobanUiState(
            hasStarted = true,
            levelIndex = engine.levelIndex,
            totalScore = engine.score,
        ).withLevel(engine)
        markGameOpenedOnce()
    }

    private fun completeLevel() {
        if (finishHandled) return
        finishHandled = true
        val levelScore = engine.levelScore()
        engine.addLevelScore(levelScore)
        val last = engine.levelIndex >= SokobanGenerator.LEVEL_COUNT - 1
        val total = engine.score
        _uiState.update {
            it.copy(
                totalScore = total,
                lastLevelScore = levelScore,
                boxesOnTargets = engine.boxesOnTargets,
                isSolved = true,
                isLastLevel = last,
                showResult = true,
                isNewRecord = false,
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
        _uiState.update {
            it.copy(
                levelIndex = engine.levelIndex,
                levelName = engine.level.name,
                width = engine.level.width,
                height = engine.level.height,
                walls = engine.level.walls,
                targets = engine.level.targets,
                startPlayer = engine.level.startPlayer,
                startBoxes = engine.level.startBoxes,
                player = engine.player,
                boxes = engine.boxPositions,
                moves = engine.moveCount,
                pushes = engine.pushCount,
                totalScore = engine.score,
                boxesOnTargets = engine.boxesOnTargets,
                isSolved = engine.isSolved,
                isLastLevel = engine.levelIndex >= SokobanGenerator.LEVEL_COUNT - 1,
            )
        }
    }

    private fun clearPersistentSave() {
        viewModelScope.launch { runCatching { saveRepository.clear(gameId) } }
    }

    private fun SokobanUiState.withLevel(engine: SokobanEngine): SokobanUiState = copy(
        levelIndex = engine.levelIndex,
        levelName = engine.level.name,
        width = engine.level.width,
        height = engine.level.height,
        walls = engine.level.walls,
        targets = engine.level.targets,
        startPlayer = engine.level.startPlayer,
        startBoxes = engine.level.startBoxes,
        player = engine.player,
        boxes = engine.boxPositions,
        moves = engine.moveCount,
        pushes = engine.pushCount,
        totalScore = engine.score,
        boxesOnTargets = engine.boxesOnTargets,
        isSolved = engine.isSolved,
        isLastLevel = engine.levelIndex >= SokobanGenerator.LEVEL_COUNT - 1,
    )

    companion object {
        fun factory(
            statsRepository: GameStatsRepository,
            saveRepository: GameSaveRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SokobanViewModel(
                    statsRepository = statsRepository,
                    saveRepository = saveRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
