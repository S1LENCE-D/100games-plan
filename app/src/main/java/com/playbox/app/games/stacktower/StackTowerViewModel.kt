package com.playbox.app.games.stacktower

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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class StackTowerViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.STACK_TOWER,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = StackTowerEngine()
    private var finishHandled = false

    private val _uiState = MutableStateFlow(stateFromEngine(hasStarted = false))
    val uiState: StateFlow<StackTowerUiState> = _uiState.asStateFlow()

    /** 从准备浮层开始一局。 */
    fun startGame() {
        val state = _uiState.value
        if (state.hasStarted && !state.isGameOver) return
        engine = StackTowerEngine()
        finishHandled = false
        markTutorialSeen()
        markGameOpenedOnce()
        _uiState.value = stateFromEngine(hasStarted = true)
        startLoop()
    }

    /** 在当前横坐标落下方块：重叠则切掉悬空部分并得分，完全错开则结束本局。 */
    fun drop() {
        if (!_uiState.value.canPlay) return
        when (engine.drop()) {
            StackDropResult.PLACED -> {
                FeedbackController.drop()
                syncFromEngine()
            }
            StackDropResult.MISSED -> {
                syncFromEngine()
                finishGame()
            }
            StackDropResult.IGNORED -> Unit
        }
    }

    /** 立即重开一局；不重复播放点击反馈，由入口负责。 */
    fun restart() {
        stopGameLoop()
        engine = StackTowerEngine()
        finishHandled = false
        _uiState.value = stateFromEngine(hasStarted = true)
        startLoop()
    }

    /** 应用到后台时停掉循环；方块只会在点击时落下，停掉不会影响局面。 */
    fun onLifecyclePause() {
        stopGameLoop()
    }

    /** 回到前台时恢复循环；只有对局进行中才需要恢复。 */
    fun onLifecycleResume() {
        if (_uiState.value.canPlay) startLoop()
    }

    private fun startLoop() {
        startGameLoop(
            intervalMillis = { TICK_MILLIS },
            onTick = {
                if (_uiState.value.canPlay) {
                    engine.advance(TICK_SECONDS)
                    syncFromEngine()
                }
            },
        )
    }

    private fun finishGame() {
        if (finishHandled) return
        finishHandled = true
        stopGameLoop()
        val finalScore = engine.score
        FeedbackController.gameOver()
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(finalScore)
            // 稍等片刻再弹结算，让落空方块的坠落动画能被看到。
            delay(RESULT_DELAY_MILLIS)
            _uiState.update { state ->
                if (state.isGameOver && state.score == finalScore) {
                    state.copy(isNewRecord = isNewRecord, showResult = true)
                } else {
                    state
                }
            }
        }
    }

    private fun syncFromEngine() {
        _uiState.update { state ->
            state.copy(
                tower = engine.blocks,
                movingCenter = engine.movingCenter,
                movingWidth = engine.movingWidth,
                score = engine.score,
                speed = engine.speed,
                isGameOver = engine.isGameOver,
                missedBlock = engine.missedBlock,
                lastDrop = engine.lastDrop,
            )
        }
    }

    private fun stateFromEngine(hasStarted: Boolean): StackTowerUiState = StackTowerUiState(
        hasStarted = hasStarted,
        tower = engine.blocks,
        movingCenter = engine.movingCenter,
        movingWidth = engine.movingWidth,
        score = engine.score,
        speed = engine.speed,
        isGameOver = engine.isGameOver,
        missedBlock = engine.missedBlock,
        lastDrop = engine.lastDrop,
    )

    companion object {
        private const val TICK_MILLIS = 16L
        private const val TICK_SECONDS = 0.016f
        private const val RESULT_DELAY_MILLIS = 320L

        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                StackTowerViewModel(
                    statsRepository = statsRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
