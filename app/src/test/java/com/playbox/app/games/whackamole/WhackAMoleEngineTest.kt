package com.playbox.app.games.whackamole

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WhackAMoleEngineTest {
    @Test
    fun `mole appears after initial delay and can be hit`() {
        val engine = WhackAMoleEngine(Random(7))
        engine.update(300)
        assertTrue(engine.activeHoles.isEmpty())
        engine.update(500)
        val hole = engine.activeHoles.single()
        val result = engine.whack(hole, at = 520)
        assertTrue(result.hit)
        assertEquals(10, result.points)
        assertEquals(1, engine.hits)
        assertEquals(1, engine.combo)
        assertTrue(engine.activeHoles.isEmpty())
    }

    @Test
    fun `hitting consecutive moles increases combo and score`() {
        val engine = WhackAMoleEngine(Random(11))
        engine.update(500)
        val first = engine.activeHoles.first()
        engine.whack(first, at = 500)
        engine.update(1_250)
        val second = engine.activeHoles.first { it != first }
        val result = engine.whack(second, at = 1_250)
        assertTrue(result.hit)
        assertEquals(2, engine.combo)
        assertEquals(22, engine.score)
    }

    @Test
    fun `tapping empty hole is a miss and resets combo`() {
        val engine = WhackAMoleEngine(Random(3))
        engine.update(500)
        val hole = engine.activeHoles.first()
        engine.whack(hole, at = 500)
        val empty = (0 until WHACK_HOLE_COUNT).first { it !in engine.activeHoles }
        val miss = engine.whack(empty, at = 550)
        assertFalse(miss.hit)
        assertEquals(0, engine.combo)
        assertEquals(1, engine.misses)
    }

    @Test
    fun `mole disappears when its lifetime expires`() {
        val engine = WhackAMoleEngine(Random(5))
        engine.update(500)
        val hole = engine.activeHoles.first()
        engine.update(1_600)
        assertTrue(hole !in engine.activeHoles)
    }

    @Test
    fun `late tap within hit grace still scores`() {
        val engine = WhackAMoleEngine(Random(5))
        engine.update(500)
        val hole = engine.activeHoles.first()
        engine.update(1_400)
        val result = engine.whack(hole, at = 1_400)
        assertTrue(result.hit)
    }

    @Test
    fun `timer is clamped and game finishes at duration`() {
        val engine = WhackAMoleEngine(Random(1))
        engine.update(WHACK_DURATION_MILLIS + 5_000)
        assertEquals(WHACK_DURATION_MILLIS, engine.elapsedMillis)
        assertEquals(0L, engine.timeLeftMillis)
        assertTrue(engine.isFinished)
    }

    @Test
    fun `accuracy reflects hits and misses`() {
        val engine = WhackAMoleEngine(Random(9))
        engine.update(500)
        val hole = engine.activeHoles.first()
        engine.whack(hole, at = 500)
        val empty = (0 until WHACK_HOLE_COUNT).first { it !in engine.activeHoles }
        engine.whack(empty, at = 510)
        assertEquals(0.5f, engine.accuracy, 0.001f)
    }

    @Test
    fun `spawns do not repeat the same hole consecutively`() {
        val engine = WhackAMoleEngine(Random(7))
        engine.update(450)
        val first = engine.activeHoles.single()
        engine.whack(first, 450)
        engine.update(1210)
        assertNotEquals(first, engine.activeHoles.first())
    }
}
