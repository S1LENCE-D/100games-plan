package com.playbox.app.games.freecell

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
 * 空当接龙 ViewModel：负责开局、选牌/移动、撤销、结算与最高分。
 *
 * 不保存进行中的牌局（与纸牌接龙一致），退出后进度不保留。
 */
class FreeCellViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
) : BaseGameViewModel(
    gameId = GameId.FREECELL,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine = FreeCellEngine()
    private var finishHandled = false

    private val _uiState = MutableStateFlow(initialUiState())
    val uiState: StateFlow<FreeCellUiState> = _uiState.asStateFlow()

    /** 开始一局新的空当接龙（随机洗牌）。 */
    fun startGame() {
        engine = FreeCellEngine()
        finishHandled = false
        markTutorialSeen()
        markGameOpenedOnce()
        _uiState.value = initialUiState(hasStarted = true)
    }

    /** 点选牌列中的一张牌；只有顶牌可被选中，也可作为目标牌列。 */
    fun tapTableau(column: Int, cardIndex: Int) {
        if (!_uiState.value.canPlay) return
        applyResult(engine.tapTableau(column, cardIndex))
    }

    /** 点击牌列空白处；选中牌时可把牌移到空列或目标牌列。 */
    fun tapColumnBackground(column: Int) {
        if (!_uiState.value.canPlay) return
        applyResult(engine.tapColumnBackground(column))
    }

    /** 点击自由单元；选中牌时可把牌暂存到空单元，或把单元里的牌取回。 */
    fun tapFreeCell(index: Int) {
        if (!_uiState.value.canPlay) return
        applyResult(engine.tapFreeCell(index))
    }

    /** 点击收牌区；选中牌时按花色收牌，也可点收牌区顶牌取回。 */
    fun tapFoundation(index: Int) {
        if (!_uiState.value.canPlay) return
        applyResult(engine.tapFoundation(index))
    }

    /** 撤销上一步移动。 */
    fun undo() {
        val state = _uiState.value
        if (!state.canPlay || !state.canUndo) return
        if (!engine.undo()) return
        FeedbackController.tap()
        syncFromEngine()
    }

    /** 放弃当前牌局，重新洗牌开始新的一局。 */
    fun restart() {
        val state = _uiState.value
        if (!state.hasStarted) return
        engine = FreeCellEngine()
        finishHandled = false
        FeedbackController.tap()
        _uiState.value = initialUiState(hasStarted = true)
    }

    /** 回到开局准备界面（尚未开始）。 */
    fun showReady() {
        engine = FreeCellEngine()
        finishHandled = false
        _uiState.value = initialUiState()
    }

    private fun initialUiState(hasStarted: Boolean = false): FreeCellUiState {
        val snapshot = engine.snapshot()
        return FreeCellUiState(
            hasStarted = hasStarted,
            freeCells = snapshot.freeCells,
            foundations = snapshot.foundations,
            tableau = snapshot.tableau,
            moves = snapshot.moves,
            score = engine.score(),
            won = engine.won,
            canUndo = engine.canUndo,
        )
    }

    private fun applyResult(result: FreeCellTapResult) {
        when (result) {
            FreeCellTapResult.INVALID -> FeedbackController.error()
            FreeCellTapResult.SELECTED, FreeCellTapResult.DESELECTED -> FeedbackController.tap()
            FreeCellTapResult.MOVED -> FeedbackController.card()
            FreeCellTapResult.IGNORED -> Unit
        }
        syncFromEngine()
        if (result == FreeCellTapResult.MOVED && engine.won) {
            completeGame()
        }
    }

    private fun syncFromEngine() {
        val snapshot = engine.snapshot()
        _uiState.update {
            it.copy(
                freeCells = snapshot.freeCells,
                foundations = snapshot.foundations,
                tableau = snapshot.tableau,
                selected = engine.selected,
                moves = snapshot.moves,
                score = engine.score(),
                won = engine.won,
                canUndo = engine.canUndo,
            )
        }
    }

    private fun completeGame() {
        if (finishHandled) return
        finishHandled = true
        val finalScore = engine.score()
        FeedbackController.win()
        val snapshot = engine.snapshot()
        _uiState.update {
            it.copy(
                freeCells = snapshot.freeCells,
                foundations = snapshot.foundations,
                tableau = snapshot.tableau,
                selected = null,
                moves = snapshot.moves,
                score = finalScore,
                won = true,
                canUndo = false,
                showResult = true,
            )
        }
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(finalScore)
            _uiState.update { it.copy(isNewRecord = isNewRecord) }
        }
    }

    companion object {
        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                FreeCellViewModel(
                    statsRepository = statsRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
