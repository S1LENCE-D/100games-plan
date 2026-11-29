package com.playbox.app.games.whackamole

import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.playbox.app.domain.model.GameId
import com.playbox.app.domain.repository.GameStatsRepository
import com.playbox.app.games.common.BaseGameViewModel
import com.playbox.app.feedback.FeedbackController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

class WhackAMoleViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.WHACK_A_MOLE,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private val _uiState = MutableStateFlow(WhackAMoleUiState())
    val uiState: StateFlow<WhackAMoleUiState> = _uiState.asStateFlow()

    private var engine = WhackAMoleEngine()
    private var tickJob: Job? = null
    private var hitFlashJob: Job? = null

    init {
        markGameOpenedOnce()
    }

    fun startGame() {
        tickJob?.cancel()
        hitFlashJob?.cancel()
        engine = WhackAMoleEngine(Random.Default)
        _uiState.value = WhackAMoleUiState(phase = WhackPhase.RUNNING)
        startTick()
    }

    fun pauseGame() {
        if (!_uiState.value.isRunning) return
        tickJob?.cancel()
        tickJob = null
        _uiState.value = _uiState.value.copy(phase = WhackPhase.PAUSED)
    }

    fun resumeGame() {
        if (!_uiState.value.isPaused) return
        _uiState.value = _uiState.value.copy(phase = WhackPhase.RUNNING)
        startTick()
    }

    private fun startTick() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(50L)
                val now = SystemClock.elapsedRealtime()
                val delta = (now - last).coerceAtLeast(0L)
                last = now
                engine.update(engine.elapsedMillis + delta)
                syncFromEngine()
                if (engine.isFinished) {
                    finishGame()
                    return@launch
                }
            }
        }
    }

    fun whack(index: Int) {
        val state = _uiState.value
        if (!state.isRunning) return
        val result = engine.whack(index)
        if (result.hit) {
            FeedbackController.drop()
        } else {
            FeedbackController.error()
        }
        _uiState.value = _uiState.value.copy(
            score = engine.score,
            combo = engine.combo,
            hits = engine.hits,
            misses = engine.misses,
            maxCombo = engine.maxCombo,
            activeHoles = engine.activeHoles,
            hitHole = index.takeIf { result.hit },
            hitPoints = result.points,
        )
        val flash = hitFlashJob
        flash?.cancel()
        hitFlashJob = viewModelScope.launch {
            delay(220L)
            _uiState.value = _uiState.value.copy(hitHole = null, hitPoints = 0)
        }
    }

    fun finishGame() {
        if (_uiState.value.phase == WhackPhase.FINISHED) return
        tickJob?.cancel()
        tickJob = null
        hitFlashJob?.cancel()
        engine.update(WHACK_DURATION_MILLIS)
        val finalScore = engine.score
        val newRecord = finalScore > bestScore.value && finalScore > 0
        if (newRecord) {
            viewModelScope.launch { runCatching { persistFinishedGame(finalScore) } }
        }
        _uiState.value = _uiState.value.copy(
            phase = WhackPhase.FINISHED,
            elapsedMillis = engine.elapsedMillis,
            score = finalScore,
            combo = 0,
            hits = engine.hits,
            misses = engine.misses,
            maxCombo = engine.maxCombo,
            activeHoles = emptySet(),
            hitHole = null,
            hitPoints = 0,
            showResult = true,
            isNewRecord = newRecord,
        )
        if (finalScore > 0) FeedbackController.win() else FeedbackController.gameOver()
    }

    fun restartGame() {
        startGame()
    }

    fun dismissResult() {
        _uiState.value = _uiState.value.copy(showResult = false)
    }

    private fun syncFromEngine() {
        _uiState.value = _uiState.value.copy(
            elapsedMillis = engine.elapsedMillis,
            score = engine.score,
            combo = engine.combo,
            hits = engine.hits,
            misses = engine.misses,
            maxCombo = engine.maxCombo,
            activeHoles = engine.activeHoles,
        )
    }

    companion object {
        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    WhackAMoleViewModel(
                        statsRepository = statsRepository,
                        savedStateHandle = createSavedStateHandle(),
                    )
                }
            }
    }
}
