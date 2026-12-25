package com.playbox.app.games.down100

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Down100EngineTest {

    @Test
    fun initialStateStartsWithPlayerOnGeneratedPlatforms() {
        val engine = Down100Engine(seed = 20260625L)
        assertEquals(0, engine.floors)
        assertEquals(Down100Engine.WORLD_WIDTH * 0.5f, engine.playerX, 0.001f)
        assertEquals(Down100Engine.START_PLATFORM_Y, engine.playerY, 0.001f)
        assertTrue(engine.isGrounded)
        assertFalse(engine.isGameOver)
        assertFalse(engine.isWin)
        assertTrue(engine.platforms.isNotEmpty())
        val first = engine.platforms.first()
        assertEquals(0, first.floor)
        assertTrue(engine.platforms.any { it.id == first.id && it.floor == 0 })
        assertTrue(first.x <= engine.playerX && engine.playerX <= first.right)
        assertTrue(engine.platforms.drop(1).all { it.floor >= 1 })
    }

    @Test
    fun updatesScrollPlatformsUpAndCarryGroundedPlayer() {
        val engine = Down100Engine(seed = 7L)
        val initialY = engine.platforms.first().y
        repeat(10) { engine.update(0.05f) }
        assertFalse(engine.isGameOver)
        assertTrue(engine.platforms.first().y < initialY)
        assertEquals(engine.platforms.first().y, engine.playerY, 0.01f)
        assertTrue(engine.isGrounded)
    }

    @Test
    fun horizontalInputAndWallClamping() {
        val leftEngine = Down100Engine(seed = 11L)
        leftEngine.pressLeft()
        repeat(40) { leftEngine.update(0.016f) }
        assertTrue(leftEngine.playerX >= Down100Engine.PLAYER_HALF_WIDTH)
        assertEquals(Down100Engine.PLAYER_HALF_WIDTH, leftEngine.playerX, 0.01f)

        val rightEngine = Down100Engine(seed = 11L)
        rightEngine.pressRight()
        repeat(45) { rightEngine.update(0.016f) }
        assertEquals(
            Down100Engine.WORLD_WIDTH - Down100Engine.PLAYER_HALF_WIDTH,
            rightEngine.playerX,
            0.01f,
        )
    }

    @Test
    fun dragMovesTowardTargetAndStops() {
        val engine = Down100Engine(seed = 21L)
        engine.dragTo(300f)
        repeat(8) { engine.update(0.016f) }
        assertTrue(engine.playerX > 180f)
        engine.endDrag()
        val stoppedX = engine.playerX
        repeat(5) { engine.update(0.016f) }
        assertEquals(stoppedX, engine.playerX, 0.01f)
    }

    @Test
    fun walkingOffPlatformLandsOnLaterFloor() {
        val engine = Down100Engine(seed = 20260625L)
        val initial = engine.platforms.first()
        val nextPlatform = engine.platforms.firstOrNull { it.floor >= 1 }
        assertTrue("引擎应生成后续平台", nextPlatform != null)
        val leftSupport = initial.x - Down100Engine.EDGE_GRACE
        val rightSupport = initial.right + Down100Engine.EDGE_GRACE
        // 目标点同时落在下一块平台内、又位于初始平台支撑范围之外，才能走下初始平台并落到下一层。
        val targetX = when {
            nextPlatform!!.right < leftSupport || nextPlatform.x > rightSupport -> nextPlatform.centerX
            nextPlatform.centerX < initial.centerX ->
                maxOf(nextPlatform.x + 6f, leftSupport - 8f)
            else -> minOf(nextPlatform.right - 6f, rightSupport + 8f)
        }
        engine.dragTo(targetX)
        var landedFloor = 0
        var frames = 0
        // 只验证“走下初始平台后第一次落到后续平台”；落到平台后继续站着会被顶部的墙压死。
        while (frames < 240 && landedFloor == 0) {
            engine.update(1f / 60f)
            if (engine.floors > landedFloor) landedFloor = engine.floors
            frames++
        }
        assertTrue(
            "走下初始平台后应能落到后续平台：initial=$initial next=$nextPlatform target=$targetX " +
                "frames=$frames floors=${engine.floors} playerX=${engine.playerX} " +
                "playerY=${engine.playerY} over=${engine.isGameOver} death=${engine.deathReason}",
            landedFloor >= 1,
        )
        assertFalse(engine.isGameOver)
    }

    @Test
    fun stayingOnStartingPlatformIsCrushedByCeiling() {
        val engine = Down100Engine(seed = 33L)
        repeat(140) { engine.update(0.016f) }
        assertTrue(engine.isGameOver)
        assertFalse(engine.isWin)
        assertEquals(Down100DeathReason.CRUSHED, engine.deathReason)
    }

    @Test
    fun sameSeedIsDeterministicAndResetRestoresState() {
        val first = Down100Engine(seed = 99L)
        val second = Down100Engine(seed = 99L)
        assertEquals(first.platforms, second.platforms)
        repeat(10) { first.update(0.016f) }
        repeat(10) { second.update(0.016f) }
        assertEquals(first.platforms, second.platforms)
        assertEquals(first.playerY, second.playerY, 0.001f)

        first.dragTo(300f)
        repeat(10) { first.update(0.016f) }
        first.reset()
        assertFalse(first.isGameOver)
        assertEquals(0, first.floors)
        assertEquals(Down100Engine.START_PLATFORM_Y, first.playerY, 0.001f)
        assertEquals(Down100Engine(seed = 99L).platforms, first.platforms)
    }
}
