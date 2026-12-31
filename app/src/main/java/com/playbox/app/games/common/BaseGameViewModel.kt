package com.playbox.app.games.common

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.playbox.app.domain.model.GameId
import com.playbox.app.diagnostics.AppLogger
import com.playbox.app.domain.repository.GameStatsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 游戏 ViewModel 的公共职责：最高分订阅、最近游玩、一局结束后的结算写入、
 * 以及游戏循环的生命周期管理。具体棋盘规则仍由各游戏纯逻辑引擎负责。
 *
 * 循环分两种：
 * - [startGameLoop]：固定间隔 tick，给贪吃蛇、俄罗斯方块、计时类游戏用；
 * - [startFrameLoop]：跟随 vsync 的逐帧循环，给打砖块、小恐龙、小球对对碰这类实时游戏用。
 */
abstract class BaseGameViewModel(
    val gameId: GameId,
    private val statsRepository: GameStatsRepository,
    protected val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val bestScore: StateFlow<Int> = statsRepository.stats
        .map { stats -> stats.highScoreFor(gameId) }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = 0,
        )

    private var gameLoopJob: Job? = null
    private var frameLoop: FrameLoop? = null
    private var openedMarked = false

    private val _tutorialSeen = MutableStateFlow<Boolean?>(null)
    val tutorialSeen: StateFlow<Boolean?> = _tutorialSeen.asStateFlow()

    init {
        viewModelScope.launch {
            _tutorialSeen.value = runCatching { statsRepository.hasSeenTutorial(gameId) }
                .onFailure { throwable ->
                    AppLogger.warn("Tutorial", "读取教程状态失败：${gameId.slug}", throwable)
                }
                .getOrDefault(true)
        }
    }

    fun markTutorialSeen() {
        if (_tutorialSeen.value == true) return
        _tutorialSeen.value = true
        viewModelScope.launch {
            runCatching { statsRepository.markTutorialSeen(gameId) }
                .onFailure { throwable ->
                    AppLogger.warn("Tutorial", "写入教程状态失败：${gameId.slug}", throwable)
                }
        }
    }

    protected fun markGameOpenedOnce() {
        if (openedMarked) return
        openedMarked = true
        viewModelScope.launch {
            runCatching { statsRepository.markGameOpened(gameId) }
                .onFailure { throwable ->
                    AppLogger.warn("Game", "更新最近游玩失败：${gameId.slug}", throwable)
                }
        }
    }

    /**
     * 写入本局成绩，并返回是否刷新了本机最高分。写入失败时不阻塞游戏结算。
     */
    protected suspend fun persistFinishedGame(
        score: Int,
        lowerIsBetter: Boolean = false,
    ): Boolean = runCatching {
        val previousBest = statsRepository.stats.first().highScoreFor(gameId)
        val isNewRecord = when {
            score <= 0 -> false
            previousBest <= 0 -> true
            lowerIsBetter -> score < previousBest
            else -> score > previousBest
        }
        statsRepository.recordGameFinished(
            gameId = gameId,
            score = score,
            lowerIsBetter = lowerIsBetter,
        )
        isNewRecord
    }.onFailure { throwable ->
        AppLogger.error("Game", "写入本局成绩失败：${gameId.slug}", throwable)
    }.getOrDefault(false)

    protected fun startGameLoop(
        intervalMillis: () -> Long,
        onTick: () -> Unit,
    ) {
        stopGameLoop()
        gameLoopJob = viewModelScope.launch {
            try {
                GameLoop(
                    tickIntervalMillis = intervalMillis,
                    onTick = onTick,
                ).run()
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppLogger.error("GameLoop", "游戏循环异常：${gameId.slug}", throwable)
            }
        }
    }

    /**
     * 启动跟随屏幕刷新（vsync）的实时游戏循环。
     * 每次帧回调把这一帧的真实间隔（毫秒）交给 [onFrame] 推进引擎。
     */
    protected fun startFrameLoop(onFrame: (deltaMillis: Long) -> Unit) {
        stopGameLoop()
        val loop = FrameLoop { deltaMillis ->
            try {
                onFrame(deltaMillis)
            } catch (throwable: Throwable) {
                AppLogger.error("GameLoop", "游戏帧循环异常：${gameId.slug}", throwable)
                stopGameLoop()
            }
        }
        frameLoop = loop
        loop.start()
    }

    protected fun stopGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = null
        frameLoop?.stop()
        frameLoop = null
    }

    override fun onCleared() {
        stopGameLoop()
        super.onCleared()
    }
}
