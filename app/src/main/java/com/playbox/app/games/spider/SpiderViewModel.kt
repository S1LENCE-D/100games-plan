package com.playbox.app.games.spider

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
 * 蜘蛛纸牌 ViewModel：驱动纯逻辑引擎，把牌面、得分与结算状态同步给界面。
 * 不保存对局进度；获胜时把最终得分写入最高分。
 */
class SpiderViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.SPIDER,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = SpiderEngine()
    private var finishHandled = false

    private val _uiState = MutableStateFlow(SpiderUiState())
    val uiState: StateFlow<SpiderUiState> = _uiState.asStateFlow()

    /** 开始新的一局（随机洗牌发牌）。 */
    fun startGame() {
        engine = SpiderEngine()
        finishHandled = false
        _uiState.value = syncState(hasStarted = true)
        markTutorialSeen()
        markGameOpenedOnce()
        FeedbackController.tap()
    }

    /** 点击牌列中的一张牌：选中/取消选中牌组或移动牌组。 */
    fun tapCard(column: Int, cardIndex: Int) {
        if (!_uiState.value.canPlay) return
        val movesBefore = engine.moves
        val setsBefore = engine.completedSets
        if (!engine.tapCard(column, cardIndex)) {
            FeedbackController.error()
            return
        }
        afterAction(movesBefore, setsBefore)
    }

    /** 点击空列占位：把已选中的牌组放入空列，或点原列取消选中。 */
    fun tapColumnBackground(column: Int) {
        if (!_uiState.value.canPlay) return
        val movesBefore = engine.moves
        val setsBefore = engine.completedSets
        if (!engine.tapColumnBackground(column)) return
        afterAction(movesBefore, setsBefore)
    }

    /** 发牌：给每列各发一张明牌；有空列或牌堆不足时不可发牌。 */
    fun tapStock() {
        if (!_uiState.value.canPlay) return
        val movesBefore = engine.moves
        val setsBefore = engine.completedSets
        if (!engine.tapStock()) {
            FeedbackController.error()
            return
        }
        afterAction(movesBefore, setsBefore)
    }

    /** 撤销上一步；支持无限撤销。 */
    fun undo() {
        val state = _uiState.value
        if (!state.canPlay || !state.canUndo) return
        if (!engine.undo()) return
        FeedbackController.tap()
        _uiState.value = syncState(hasStarted = true)
    }

    /** 放弃当前牌局并重新发牌。 */
    fun restart() {
        if (!_uiState.value.hasStarted) return
        startGame()
    }

    private fun afterAction(movesBefore: Int, setsBefore: Int) {
        val state = syncState(hasStarted = true)
        if (state.won) {
            finishGame(state)
            return
        }
        when {
            engine.moves > movesBefore && engine.completedSets > setsBefore -> FeedbackController.clear()
            engine.moves > movesBefore -> FeedbackController.card()
            else -> FeedbackController.tap()
        }
        _uiState.value = state
    }

    private fun finishGame(state: SpiderUiState) {
        if (finishHandled) return
        finishHandled = true
        FeedbackController.win()
        _uiState.value = state.copy(showResult = true)
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(state.score)
            _uiState.update { it.copy(isNewRecord = isNewRecord) }
        }
    }

    private fun syncState(hasStarted: Boolean): SpiderUiState = SpiderUiState(
        hasStarted = hasStarted,
        tableau = engine.tableau,
        stockCount = engine.stockCount,
        completedSets = engine.completedSets,
        selected = engine.selected,
        moves = engine.moves,
        won = engine.won,
        score = engine.score(),
        canUndo = engine.canUndo,
        canDeal = engine.canDeal,
    )

    companion object {
        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SpiderViewModel(
                    statsRepository = statsRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
