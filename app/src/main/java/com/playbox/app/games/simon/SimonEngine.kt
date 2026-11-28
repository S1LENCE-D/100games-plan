package com.playbox.app.games.simon

import kotlin.random.Random

enum class SimonColor {
    GREEN,
    RED,
    YELLOW,
    BLUE,
}

enum class SimonInputResult {
    IGNORED,
    PROGRESS,
    ROUND_COMPLETE,
    WRONG,
}

/**
 * 西蒙说序列引擎。只负责序列生成与输入校验，播放节奏由界面控制。
 */
class SimonEngine(
    private val random: Random = Random.Default,
) {
    var sequence: List<SimonColor> = emptyList()
        private set
    var round: Int = 0
        private set
    var inputIndex: Int = 0
        private set
    var gameOver: Boolean = false
        private set
    var roundComplete: Boolean = false
        private set

    val expectedColor: SimonColor?
        get() = sequence.getOrNull(inputIndex)

    val inputCount: Int get() = inputIndex

    fun start() {
        sequence = listOf(randomColor())
        round = 1
        inputIndex = 0
        gameOver = false
        roundComplete = false
    }

    /** 当前关通过后追加一个颜色，进入下一关。 */
    fun nextRound(): Boolean {
        if (gameOver || !roundComplete) return false
        sequence = sequence + randomColor()
        round += 1
        inputIndex = 0
        roundComplete = false
        return true
    }

    fun submit(color: SimonColor): SimonInputResult {
        if (gameOver || roundComplete) return SimonInputResult.IGNORED
        val expected = expectedColor ?: return SimonInputResult.IGNORED
        if (color != expected) {
            gameOver = true
            return SimonInputResult.WRONG
        }
        inputIndex += 1
        if (inputIndex >= sequence.size) {
            roundComplete = true
            return SimonInputResult.ROUND_COMPLETE
        }
        return SimonInputResult.PROGRESS
    }

    private fun randomColor(): SimonColor =
        SimonColor.entries[random.nextInt(SimonColor.entries.size)]

    companion object {
        /** 每关得分：越靠后的关卡分值越高。 */
        fun scoreForRound(round: Int): Int = round * 100
    }
}
