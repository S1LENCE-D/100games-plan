package com.playbox.app.games.simon

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimonEngineTest {
    @Test
    fun startCreatesOneColorRound() {
        val engine = SimonEngine(Random(7))
        engine.start()
        assertEquals(1, engine.sequence.size)
        assertEquals(1, engine.round)
        assertFalse(engine.gameOver)
        assertEquals(engine.sequence[0], engine.expectedColor)
    }

    @Test
    fun correctInputCompletesRoundAndNextRoundAddsColor() {
        val engine = SimonEngine(Random(3))
        engine.start()
        val first = engine.expectedColor!!
        assertEquals(SimonInputResult.ROUND_COMPLETE, engine.submit(first))
        assertTrue(engine.roundComplete)
        assertTrue(engine.nextRound())
        assertEquals(2, engine.sequence.size)
        assertEquals(2, engine.round)
        assertEquals(0, engine.inputIndex)
    }

    @Test
    fun wrongInputEndsGame() {
        val engine = SimonEngine(Random(5))
        engine.start()
        val wrong = SimonColor.entries.first { it != engine.expectedColor }
        assertEquals(SimonInputResult.WRONG, engine.submit(wrong))
        assertTrue(engine.gameOver)
    }

    @Test
    fun inputAfterWrongIsIgnored() {
        val engine = SimonEngine(Random(5))
        engine.start()
        val wrong = SimonColor.entries.first { it != engine.expectedColor }
        engine.submit(wrong)
        assertEquals(SimonInputResult.IGNORED, engine.submit(engine.sequence[0]))
    }

    @Test
    fun scoringIncreasesWithRound() {
        assertEquals(100, SimonEngine.scoreForRound(1))
        assertTrue(SimonEngine.scoreForRound(5) > SimonEngine.scoreForRound(2))
    }
}
