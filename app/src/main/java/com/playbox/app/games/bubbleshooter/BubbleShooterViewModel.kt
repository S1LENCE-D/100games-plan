package com.playbox.app.games.bubbleshooter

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

/**
 * 泡泡龙 ViewModel：管理一局的生命周期、瞄准/发射输入、固定帧推进与结算写入。
 * 棋盘规则全部由 [BubbleShooterEngine] 负责，本类只做暂停、状态映射与反馈。
 */
class BubbleShooterViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
    startSeed: Long? = null,
) : BaseGameViewModel(GameId.BUBBLE_SHOOTER, statsRepository, savedStateHandle) {

    private val initialSeed: Long = startSeed ?: System.nanoTime()
    private val engine = BubbleShooterEngine(seed = initialSeed)

    private val _uiState = MutableStateFlow(BubbleShooterUiState())
    val uiState: StateFlow<BubbleShooterUiState> = _uiState.asStateFlow()

    private var gameOverHandled = false
    private var nextFallingId = 0

    /** 开局：重置棋盘与分数并启动固定帧循环。 */
    fun startGame() {
        val state = _uiState.value
        if (state.hasStarted && !state.isGameOver) return
        stopGameLoop()
        gameOverHandled = false
        nextFallingId = 0
        engine.reset(seed = initialSeed)
        markGameOpenedOnce()
        _uiState.value = stateFromEngine(hasStarted = true)
        startGameLoop(intervalMillis = { TICK_MILLIS }) { tick(TICK_MILLIS) }
    }

    /** 瞄准：把棋盘坐标中的目标点映射为方向，并刷新瞄准线与预计落点。 */
    fun onAim(targetX: Float, targetY: Float) {
        val state = _uiState.value
        if (!state.hasStarted || state.isPaused || state.isGameOver || state.projectile != null) return
        engine.aimAt(targetX, targetY)
        publish(engine.snapshot())
    }

    /** 发射当前泡泡；已有泡泡在飞行或本局结束时忽略。 */
    fun shoot() {
        val state = _uiState.value
        if (!state.hasStarted || state.isPaused || state.isGameOver || state.projectile != null) return
        if (engine.shoot()) {
            FeedbackController.tap()
            publish(engine.snapshot())
        }
    }

    fun togglePause() {
        val state = _uiState.value
        if (!state.hasStarted || state.isGameOver || state.showResult) return
        if (state.isPaused) {
            _uiState.update { it.copy(isPaused = false) }
            startGameLoop(intervalMillis = { TICK_MILLIS }) { tick(TICK_MILLIS) }
        } else {
            stopGameLoop()
            _uiState.update { it.copy(isPaused = true) }
        }
    }

    /** 应用退到后台时自动暂停，避免后台继续推进。 */
    fun onLifecyclePause() {
        val state = _uiState.value
        if (!state.hasStarted || state.isGameOver || state.isPaused || state.showResult) return
        stopGameLoop()
        _uiState.update { it.copy(isPaused = true) }
    }

    /** 用同一初始种子重开一局。 */
    fun restart() {
        stopGameLoop()
        gameOverHandled = false
        nextFallingId = 0
        engine.reset(seed = initialSeed)
        _uiState.value = stateFromEngine(hasStarted = true)
        startGameLoop(intervalMillis = { TICK_MILLIS }) { tick(TICK_MILLIS) }
    }

    private fun tick(deltaMillis: Long) {
        val state = _uiState.value
        if (!state.hasStarted || state.isPaused) return
        if (state.fallingBubbles.isNotEmpty()) {
            updateFalling(deltaMillis)
            if (state.projectile == null) return
        }
        if (state.isGameOver) return
        if (state.projectile == null) return
        val previousRows = state.rows
        engine.advance(deltaMillis / 1000f)
        val outcome = engine.lastOutcome
        if (outcome != null) {
            when {
                outcome.popped.isNotEmpty() -> FeedbackController.clear()
                outcome.attached != null -> FeedbackController.drop()
            }
        }
        val falling = outcome?.fallen.orEmpty().mapNotNull { cell ->
            val color = previousRows.getOrNull(cell.row)?.getOrNull(cell.col)
                ?: return@mapNotNull null
            FallingBubble(
                id = nextFallingId++,
                row = cell.row,
                col = cell.col,
                color = color,
            )
        }
        publish(engine.snapshot())
        if (falling.isNotEmpty()) {
            _uiState.update { it.copy(fallingBubbles = falling) }
            return
        }
        if (engine.isGameOver) finishGame(engine.isCleared)
    }

    private fun updateFalling(deltaMillis: Long) {
        val state = _uiState.value
        if (state.fallingBubbles.isEmpty()) return
        val remaining = advanceFallingBubbles(state.fallingBubbles, deltaMillis)
        _uiState.update { it.copy(fallingBubbles = remaining) }
        if (remaining.isEmpty() && engine.isGameOver) {
            finishGame(engine.isCleared)
        }
    }

    private fun finishGame(cleared: Boolean) {
        if (gameOverHandled) return
        gameOverHandled = true
        stopGameLoop()
        if (cleared) FeedbackController.win() else FeedbackController.gameOver()
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(engine.score)
            _uiState.update {
                it.copy(
                    isPaused = false,
                    isGameOver = true,
                    showResult = true,
                    isNewRecord = isNewRecord,
                )
            }
        }
    }

    private fun publish(snapshot: BubbleShooterSnapshot) {
        _uiState.update { current ->
            current.copy(
                rows = snapshot.rows,
                currentColor = snapshot.currentColor,
                nextColor = snapshot.nextColor,
                aimAngle = snapshot.aimAngle,
                projectile = snapshot.projectile,
                aimPreview = aimPreviewFor(snapshot),
                score = snapshot.score,
                shotsFired = snapshot.shotsFired,
                poppedCount = snapshot.poppedCount,
                fallenCount = snapshot.fallenCount,
                isGameOver = snapshot.isGameOver,
                isCleared = snapshot.isCleared,
            )
        }
    }

    private fun stateFromEngine(hasStarted: Boolean): BubbleShooterUiState {
        val snapshot = engine.snapshot()
        return BubbleShooterUiState(
            rows = snapshot.rows,
            currentColor = snapshot.currentColor,
            nextColor = snapshot.nextColor,
            aimAngle = snapshot.aimAngle,
            projectile = snapshot.projectile,
            aimPreview = aimPreviewFor(snapshot),
            score = snapshot.score,
            shotsFired = snapshot.shotsFired,
            poppedCount = snapshot.poppedCount,
            fallenCount = snapshot.fallenCount,
            isGameOver = snapshot.isGameOver,
            isCleared = snapshot.isCleared,
            isPaused = false,
            hasStarted = hasStarted,
            showResult = false,
            isNewRecord = false,
        )
    }

    private fun aimPreviewFor(snapshot: BubbleShooterSnapshot): List<AimPoint> =
        if (snapshot.projectile == null && !snapshot.isGameOver) engine.previewAim() else emptyList()

    companion object {
        private const val TICK_MILLIS = 16L

        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                BubbleShooterViewModel(
                    statsRepository = statsRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
