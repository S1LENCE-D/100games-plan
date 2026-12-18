package com.playbox.app.games.mastermind

import androidx.compose.runtime.Immutable
import kotlin.random.Random

enum class MastermindDifficulty(
    val label: String,
    val colorCount: Int,
    val maxAttempts: Int,
) {
    EASY("简单", colorCount = 4, maxAttempts = 10),
    NORMAL("普通", colorCount = 5, maxAttempts = 9),
    HARD("困难", colorCount = 6, maxAttempts = 8),
}

enum class MastermindColor(val label: String) {
    RED("红"),
    ORANGE("橙"),
    YELLOW("黄"),
    GREEN("绿"),
    BLUE("蓝"),
    PURPLE("紫"),
}

@Immutable
data class MastermindFeedback(
    val black: Int,
    val white: Int,
)

@Immutable
data class MastermindGuess(
    val colors: List<MastermindColor>,
    val feedback: MastermindFeedback,
)

/**
 * 珠玑妙算纯逻辑：4 个色位，允许重复颜色；位置对表示颜色与位置都对，颜色对表示颜色正确但位置不对。
 * 评测先匹配位置对，再从剩余颜色中统计颜色对，避免重复颜色导致多算。
 */
class MastermindEngine(
    val difficulty: MastermindDifficulty,
    secret: List<MastermindColor> = generateSecret(difficulty.colorCount, Random.Default),
) {
    val secret: List<MastermindColor> = secret.toList()
    private val _guesses = mutableListOf<MastermindGuess>()

    var won: Boolean = false
        private set
    var lost: Boolean = false
        private set

    val guesses: List<MastermindGuess> get() = _guesses.toList()
    val maxAttempts: Int get() = difficulty.maxAttempts
    val remainingAttempts: Int get() = (maxAttempts - _guesses.size).coerceAtLeast(0)
    val isGameOver: Boolean get() = won || lost

    init {
        require(this.secret.size == PEG_COUNT) { "密码必须由 $PEG_COUNT 个颜色组成" }
        require(this.secret.all { it.ordinal < difficulty.colorCount }) {
            "密码颜色超出当前难度范围"
        }
    }

    fun submit(guess: List<MastermindColor>): MastermindGuess? {
        if (isGameOver || guess.size != PEG_COUNT) return null
        if (guess.any { it.ordinal >= difficulty.colorCount }) return null
        val feedback = feedbackFor(guess)
        val result = MastermindGuess(colors = guess.toList(), feedback = feedback)
        _guesses += result
        won = feedback.black == PEG_COUNT
        lost = !won && _guesses.size >= maxAttempts
        return result
    }

    fun reset() {
        _guesses.clear()
        won = false
        lost = false
    }

    /** 用尽量少的尝试次数获胜时得分更高；失败得 0 分。 */
    fun score(): Int {
        if (!won) return 0
        return (BASE_SCORE - (_guesses.size - 1) * ATTEMPT_PENALTY).coerceAtLeast(MIN_SCORE)
    }

    fun feedbackFor(guess: List<MastermindColor>): MastermindFeedback {
        var black = 0
        val secretRemaining = mutableListOf<MastermindColor>()
        val guessRemaining = mutableListOf<MastermindColor>()
        for (index in 0 until PEG_COUNT) {
            if (secret[index] == guess[index]) {
                black += 1
            } else {
                secretRemaining += secret[index]
                guessRemaining += guess[index]
            }
        }
        var white = 0
        for (color in MastermindColor.entries) {
            val secretCount = secretRemaining.count { it == color }
            val guessCount = guessRemaining.count { it == color }
            white += minOf(secretCount, guessCount)
        }
        return MastermindFeedback(black = black, white = white)
    }

    companion object {
        const val PEG_COUNT = 4
        const val BASE_SCORE = 1000
        const val ATTEMPT_PENALTY = 80
        const val MIN_SCORE = 100

        fun generateSecret(colorCount: Int, random: Random = Random.Default): List<MastermindColor> {
            val pool = MastermindColor.entries.take(colorCount.coerceIn(2, MastermindColor.entries.size))
            return List(PEG_COUNT) { pool[random.nextInt(pool.size)] }
        }
    }
}
