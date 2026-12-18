package com.playbox.app.games.mastermind

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MastermindEngineTest {

    private fun engine(
        secret: List<MastermindColor> = listOf(
            MastermindColor.RED,
            MastermindColor.GREEN,
            MastermindColor.BLUE,
            MastermindColor.YELLOW,
        ),
        difficulty: MastermindDifficulty = MastermindDifficulty.NORMAL,
    ) = MastermindEngine(difficulty, secret)

    @Test
    fun exactGuessScoresFourBlackAndWins() {
        val engine = engine()
        val guess = listOf(
            MastermindColor.RED,
            MastermindColor.GREEN,
            MastermindColor.BLUE,
            MastermindColor.YELLOW,
        )
        val result = engine.submit(guess)
        assertNotNull(result)
        assertEquals(4, result!!.feedback.black)
        assertEquals(0, result.feedback.white)
        assertTrue(engine.won)
        assertFalse(engine.lost)
    }

    @Test
    fun whitePegsCountColorsInWrongPositions() {
        val engine = engine()
        val guess = listOf(
            MastermindColor.GREEN,
            MastermindColor.RED,
            MastermindColor.YELLOW,
            MastermindColor.BLUE,
        )
        val result = engine.submit(guess)!!
        assertEquals(0, result.feedback.black)
        assertEquals(4, result.feedback.white)
    }

    @Test
    fun duplicateColorsDoNotOvercountWhitePegs() {
        val engine = engine(
            secret = listOf(
                MastermindColor.RED,
                MastermindColor.RED,
                MastermindColor.BLUE,
                MastermindColor.GREEN,
            ),
        )
        val result = engine.submit(
            listOf(
                MastermindColor.BLUE,
                MastermindColor.RED,
                MastermindColor.RED,
                MastermindColor.YELLOW,
            ),
        )!!
        assertEquals(1, result.feedback.black)
        assertEquals(2, result.feedback.white)
    }

    @Test
    fun repeatedGuessWithNoMatchesIsZeroZero() {
        val engine = engine(
            secret = listOf(
                MastermindColor.RED,
                MastermindColor.RED,
                MastermindColor.RED,
                MastermindColor.RED,
            ),
        )
        val result = engine.submit(
            listOf(
                MastermindColor.YELLOW,
                MastermindColor.YELLOW,
                MastermindColor.YELLOW,
                MastermindColor.YELLOW,
            ),
        )!!
        assertEquals(0, result.feedback.black)
        assertEquals(0, result.feedback.white)
    }

    @Test
    fun wrongPegCountIsRejected() {
        val engine = engine()
        assertNull(engine.submit(listOf(MastermindColor.RED, MastermindColor.RED, MastermindColor.RED)))
        assertTrue(engine.guesses.isEmpty())
        assertFalse(engine.won)
    }

    @Test
    fun runsOutOfAttemptsAndLoses() {
        val engine = engine(difficulty = MastermindDifficulty.HARD)
        val wrong = listOf(
            MastermindColor.RED,
            MastermindColor.RED,
            MastermindColor.RED,
            MastermindColor.RED,
        )
        repeat(engine.maxAttempts) { index ->
            assertNotNull(engine.submit(wrong))
            if (index < engine.maxAttempts - 1) {
                assertFalse(engine.isGameOver)
            }
        }
        assertTrue(engine.lost)
        assertTrue(engine.isGameOver)
        assertEquals(0, engine.remainingAttempts)
        assertEquals(0, engine.score())
        assertNull(engine.submit(wrong))
    }

    @Test
    fun scoreRewardsFewerAttempts() {
        val fast = engine()
        fast.submit(
            listOf(
                MastermindColor.RED,
                MastermindColor.GREEN,
                MastermindColor.BLUE,
                MastermindColor.YELLOW,
            ),
        )
        val slow = engine()
        slow.submit(
            listOf(
                MastermindColor.RED,
                MastermindColor.RED,
                MastermindColor.RED,
                MastermindColor.RED,
            ),
        )
        slow.submit(
            listOf(
                MastermindColor.RED,
                MastermindColor.GREEN,
                MastermindColor.BLUE,
                MastermindColor.YELLOW,
            ),
        )
        assertEquals(1000, fast.score())
        assertEquals(920, slow.score())
        assertTrue(fast.score() > slow.score())
    }

    @Test
    fun resetClearsHistoryAndOutcome() {
        val engine = engine()
        engine.submit(
            listOf(
                MastermindColor.RED,
                MastermindColor.GREEN,
                MastermindColor.BLUE,
                MastermindColor.YELLOW,
            ),
        )
        assertTrue(engine.won)
        engine.reset()
        assertFalse(engine.won)
        assertFalse(engine.lost)
        assertTrue(engine.guesses.isEmpty())
        assertEquals(engine.maxAttempts, engine.remainingAttempts)
    }

    @Test
    fun generatedSecretRespectsDifficultyPalette() {
        repeat(20) { seed ->
            val secret = MastermindEngine.generateSecret(4, Random(seed))
            assertEquals(4, secret.size)
            assertTrue(secret.all { it.ordinal < 4 })
        }
        val secret = MastermindEngine.generateSecret(6, Random(1))
        assertTrue(secret.all { it.ordinal < 6 })
    }

    @Test
    fun difficultyPresetsMatchRules() {
        assertEquals(4, MastermindDifficulty.EASY.colorCount)
        assertEquals(10, MastermindDifficulty.EASY.maxAttempts)
        assertEquals(5, MastermindDifficulty.NORMAL.colorCount)
        assertEquals(9, MastermindDifficulty.NORMAL.maxAttempts)
        assertEquals(6, MastermindDifficulty.HARD.colorCount)
        assertEquals(8, MastermindDifficulty.HARD.maxAttempts)
    }
}
