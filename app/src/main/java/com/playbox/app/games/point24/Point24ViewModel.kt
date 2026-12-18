package com.playbox.app.games.point24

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
import kotlin.random.Random

/**
 * 24 点界面状态。牌面与计数字段全部由 [Point24Engine] 派生，这里只补充界面展示所需的派生字段。
 */
data class Point24UiState(
    val hasStarted: Boolean = false,
    val puzzle: List<Int> = emptyList(),
    val cards: List<Point24Card> = emptyList(),
    val selectedIds: List<Int> = emptyList(),
    val combines: Int = 0,
    val hintsUsed: Int = 0,
    /** 实时得分：1000 − 合成次数×40 − 提示次数×80，最低 100；获胜时即为最终成绩。 */
    val score: Int = Point24Engine.BASE_SCORE,
    val isWon: Boolean = false,
    val isDeadEnd: Boolean = false,
    val canUndo: Boolean = false,
    val canReset: Boolean = false,
    /** 当前提示文案（“提示：先算 …”）；仅在仍可求解时存在。 */
    val hintText: String? = null,
    /** 当前提示之后是否还有后续步骤（用于展示“照做后再点提示”）。 */
    val hintHasMoreSteps: Boolean = false,
    /** 一次性操作提示（如除数为 0），下一次操作时清除。 */
    val notice: String? = null,
    /** 最近一次合成的算式，展示为“上一步：…”。 */
    val lastOperation: String? = null,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
) {
    /** 已选中的牌，顺序与点选顺序一致；第一张是左数。 */
    val selectedCards: List<Point24Card>
        get() = selectedIds.mapNotNull { id -> cards.firstOrNull { it.id == id } }

    /** 是否可以点选牌：未获胜、未陷入无解，且至少还有两张牌。 */
    val canPick: Boolean
        get() = !isWon && !isDeadEnd && cards.size >= 2

    /** 是否可以合成：已选两张牌且牌面仍可操作。 */
    val canCombine: Boolean
        get() = canPick && selectedIds.size == 2

    /** 是否可以请求提示：牌面仍可求解。 */
    val canHint: Boolean
        get() = !isWon && !isDeadEnd
}

/**
 * 24 点 ViewModel：负责生成题目、响应选牌/合成/撤销/重置/提示/换题，并在获胜时写入成绩。
 * 本题没有倒计时与中途保存，因此不需要游戏循环和存档逻辑。
 */
class Point24ViewModel(
    statsRepository: GameStatsRepository,
    savedStateHandle: SavedStateHandle,
    private val random: Random = Random.Default,
) : BaseGameViewModel(
    gameId = GameId.POINT24,
    statsRepository = statsRepository,
    savedStateHandle = savedStateHandle,
) {
    private var engine: Point24Engine = Point24Engine(
        Point24PuzzleGenerator.nextPuzzle(random = random),
    )

    private val _uiState = MutableStateFlow(Point24UiState())
    val uiState: StateFlow<Point24UiState> = _uiState.asStateFlow()

    init {
        markGameOpenedOnce()
        _uiState.value = Point24UiState().fromEngine()
    }

    /** 关闭准备弹层后开始本题；准备阶段已经生成好牌面，不额外换题。 */
    fun startGame() {
        if (_uiState.value.hasStarted) return
        FeedbackController.tap()
        _uiState.update { it.copy(hasStarted = true).fromEngine() }
    }

    /** 点选或取消一张牌；第一张选中的是左数。 */
    fun selectCard(cardId: Int) {
        val state = _uiState.value
        if (!state.hasStarted || state.isWon || state.isDeadEnd) return
        if (!engine.toggleSelection(cardId)) return
        FeedbackController.tap()
        _uiState.update {
            it.copy(
                selectedIds = engine.selectedIds,
                notice = null,
            )
        }
    }

    /**
     * 用运算符合成已选的两张牌。
     * 获胜时按 1000 − 合成×40 − 提示×80（最低 100）结算并持久化最高分；未获胜时只更新牌面。
     */
    fun combine(operator: Point24Operator) {
        val state = _uiState.value
        if (!state.hasStarted || state.isWon || state.isDeadEnd) return
        when (engine.combine(operator)) {
            Point24CombineResult.SUCCESS -> {
                val updated = state.fromEngine()
                if (updated.isWon) {
                    FeedbackController.win()
                    _uiState.value = updated
                    finishWin(finalScore = updated.score)
                } else {
                    if (updated.isDeadEnd) {
                        FeedbackController.error()
                    } else {
                        FeedbackController.merge()
                    }
                    _uiState.value = updated
                }
            }

            Point24CombineResult.DIVISION_BY_ZERO -> {
                FeedbackController.error()
                _uiState.update { it.copy(notice = "不能除以 0，请换一个运算符或重新选牌。") }
            }

            Point24CombineResult.INVALID_SELECTION -> {
                _uiState.update { it.copy(notice = "请先选两张牌，再点运算符。") }
            }

            Point24CombineResult.FINISHED -> Unit
        }
    }

    /** 撤销最近一次合成；不返还已消耗的合成与提示次数。 */
    fun undo() {
        if (!engine.undo()) return
        FeedbackController.tap()
        _uiState.update { it.fromEngine() }
    }

    /** 还原本题初始牌面；不返还已消耗的合成与提示次数。 */
    fun reset() {
        if (!engine.reset()) return
        FeedbackController.tap()
        _uiState.update { it.fromEngine() }
    }

    /**
     * 请求提示：展示当前局面的下一步。
     * 同一局面重复查看不重复扣分；无解状态由界面直接提示，不消耗提示次数。
     */
    fun requestHint() {
        val state = _uiState.value
        if (!state.hasStarted || state.isWon || state.isDeadEnd) return
        val hint = engine.hint() ?: return
        if (hint.isDeadEnd) {
            FeedbackController.error()
            _uiState.update {
                it.copy(
                    hintText = null,
                    hintHasMoreSteps = false,
                    notice = hint.text,
                )
            }
            return
        }
        FeedbackController.card()
        _uiState.update {
            it.copy(
                hintsUsed = engine.hintsUsed,
                score = Point24Engine.scoreFor(engine.combines, engine.hintsUsed),
                hintText = hint.text,
                hintHasMoreSteps = hint.steps.size > 1,
                notice = null,
            )
        }
    }

    /** 换一题：放弃当前未完成或已完成的题目，新题不计分、不写入成绩；已保存的最高分不变。 */
    fun nextPuzzle() {
        val previous = engine.puzzle
        engine = Point24Engine(
            Point24PuzzleGenerator.nextPuzzle(random = random, previous = previous),
        )
        FeedbackController.tap()
        _uiState.update { it.fromEngine() }
    }

    private fun finishWin(finalScore: Int) {
        viewModelScope.launch {
            val isNewRecord = persistFinishedGame(finalScore)
            // 结算写入期间玩家可能已点“下一题”或退出，此时不要再弹出旧题的结果。
            if (!_uiState.value.isWon) return@launch
            _uiState.update {
                it.copy(
                    showResult = true,
                    isNewRecord = isNewRecord,
                    score = finalScore,
                )
            }
        }
    }

    /** 用引擎当前状态刷新界面；默认清空提示、错误与结果弹层等一次性字段。 */
    private fun Point24UiState.fromEngine(
        hintText: String? = null,
        hintHasMoreSteps: Boolean = false,
        notice: String? = null,
    ): Point24UiState = copy(
        puzzle = engine.puzzle,
        cards = engine.remaining,
        selectedIds = engine.selectedIds,
        combines = engine.combines,
        hintsUsed = engine.hintsUsed,
        score = Point24Engine.scoreFor(engine.combines, engine.hintsUsed),
        isWon = engine.isWon,
        isDeadEnd = engine.isDeadEnd,
        canUndo = engine.canUndo,
        canReset = engine.canReset,
        hintText = hintText,
        hintHasMoreSteps = hintHasMoreSteps,
        notice = notice,
        lastOperation = engine.lastStep?.text,
        showResult = false,
        isNewRecord = false,
    )

    companion object {
        fun factory(statsRepository: GameStatsRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    Point24ViewModel(
                        statsRepository = statsRepository,
                        savedStateHandle = createSavedStateHandle(),
                    )
                }
            }
    }
}
