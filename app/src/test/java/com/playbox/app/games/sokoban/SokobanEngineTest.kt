package com.playbox.app.games.sokoban

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SokobanEngineTest {
    @Test
    fun `all built in levels are solvable`() {
        SOKOBAN_LEVELS.forEachIndexed { index, level ->
            assertTrue("level ${index + 1} is not solvable", solve(level))
        }
    }

    @Test
    fun `push box onto target and undo`() {
        val engine = SokobanEngine(SOKOBAN_LEVELS[0])
        assertEquals(SokobanMoveResult.PUSH, engine.move(SokobanDirection.RIGHT))
        assertTrue(engine.isSolved)
        assertEquals(1, engine.moveCount)
        assertEquals(1, engine.pushCount)
        assertTrue(engine.undo())
        assertFalse(engine.isSolved)
        assertEquals(0, engine.pushCount)
    }

    @Test
    fun `wall and blocked moves are rejected`() {
        val level = SokobanLevel(
            name = "blocked",
            width = 4,
            height = 3,
            walls = setOf(0, 1, 2, 3, 4, 7, 8, 9, 10, 11),
            targets = setOf(5),
            startPlayer = 5,
            startBoxes = setOf(6),
        )
        val engine = SokobanEngine(level)
        assertEquals(SokobanMoveResult.WALL, engine.move(SokobanDirection.UP))
        assertEquals(SokobanMoveResult.BLOCKED, engine.move(SokobanDirection.RIGHT))
    }

    @Test
    fun `walk around a corner and take snapshot`() {
        val engine = SokobanEngine(SOKOBAN_LEVELS[2])
        assertEquals(SokobanMoveResult.WALK, engine.move(SokobanDirection.RIGHT))
        val snapshot = engine.snapshot()
        val restored = SokobanEngine.restore(snapshot)
        assertNotNull(restored)
        assertEquals(engine.player, restored!!.player)
        assertEquals(engine.boxPositions, restored.boxPositions)
        assertEquals(engine.moveCount, restored.moveCount)
    }

    @Test
    fun `level score decreases with moves with a floor`() {
        val engine = SokobanEngine(SOKOBAN_LEVELS[0], initialMoves = 0, initialPushes = 0)
        val best = engine.levelScore()
        val tired = SokobanEngine(SOKOBAN_LEVELS[0], initialMoves = 200, initialPushes = 200)
        assertEquals(120, tired.levelScore())
        assertTrue(best > tired.levelScore())
    }

    @Test
    fun `detects a box stuck in a corner`() {
        val level = SokobanLevel(
            name = "corner",
            width = 5,
            height = 5,
            walls = setOf(
                0, 1, 2, 3, 4,
                5, 9,
                10, 14,
                15, 19,
                20, 21, 22, 23, 24,
            ),
            targets = setOf(18),
            startPlayer = 6,
            startBoxes = setOf(7),
        )
        val engine = SokobanEngine(level)
        assertFalse(engine.hasStuckBox)
        assertEquals(SokobanMoveResult.PUSH, engine.move(SokobanDirection.RIGHT))
        assertTrue(engine.hasStuckBox)
    }

    @Test
    fun `restore rejects unknown level`() {
        val bad = SokobanSnapshot(99, 0, listOf(1), 0, 0, 0)
        assertEquals(null, SokobanEngine.restore(bad))
    }

    private fun solve(level: SokobanLevel): Boolean {
        data class State(val player: Int, val boxes: List<Int>)

        var start = State(level.startPlayer, level.startBoxes.sorted())
        val seen = mutableSetOf(start)
        val queue = ArrayDeque<State>()
        queue.add(start)
        var visited = 0
        while (queue.isNotEmpty() && visited < 250_000) {
            val state = queue.removeFirst()
            visited++
            if (state.boxes.isNotEmpty() && state.boxes.all { it in level.targets }) return true
            val row = level.row(state.player)
            val column = level.column(state.player)
            SokobanDirection.entries.forEach { direction ->
                val nextRow = row + direction.dy
                val nextColumn = column + direction.dx
                if (nextRow !in 0 until level.height || nextColumn !in 0 until level.width) return@forEach
                val next = level.index(nextRow, nextColumn)
                if (next in level.walls) return@forEach
                val boxes = state.boxes.toMutableList()
                if (next in boxes) {
                    val beyondRow = nextRow + direction.dy
                    val beyondColumn = nextColumn + direction.dx
                    if (beyondRow !in 0 until level.height || beyondColumn !in 0 until level.width) return@forEach
                    val beyond = level.index(beyondRow, beyondColumn)
                    if (beyond in level.walls || beyond in boxes) return@forEach
                    boxes.remove(next)
                    boxes.add(beyond)
                }
                val nextState = State(next, boxes.sorted())
                if (seen.add(nextState)) queue.add(nextState)
            }
        }
        return false
    }

    @Test
    fun `campaign levels are curated and start unsolved`() {
        assertEquals(SokobanCampaign.LEVEL_COUNT, SOKOBAN_CAMPAIGN_LEVELS.size)
        SOKOBAN_CAMPAIGN_LEVELS.forEach { level ->
            assertTrue("player missing", level.startPlayer in 0 until level.cellCount)
            assertTrue("boxes missing", level.startBoxes.isNotEmpty())
            assertEquals("${level.name} target count", level.startBoxes.size, level.targets.size)
            assertTrue(
                "${level.name} starts with a box already on a target",
                level.startBoxes.none { it in level.targets },
            )
        }
    }

    @Test
    fun `auto levels continue after the curated campaign`() {
        val level = SokobanCampaign.levelAt(12, Random(41))
        assertEquals(11, level.width)
        assertTrue(level.startBoxes.isNotEmpty())
        assertTrue(level.startBoxes.none { it in level.targets })
        assertTrue(level.name.startsWith("自动关卡"))
    }

    @Test
    fun `generated levels get larger and vary between seeds`() {
        val first = SokobanGenerator.generate(0, kotlin.random.Random(11))
        val second = SokobanGenerator.generate(0, kotlin.random.Random(12))
        val hard = SokobanGenerator.generate(11, kotlin.random.Random(13))
        assertEquals(7, first.width)
        assertEquals(10, hard.width)
        assertEquals("hard level target count", 4, hard.targets.size)
        assertTrue(first.startBoxes.none { it in first.targets })
        assertTrue(solve(first))
        assertNotEquals(
            first.startBoxes to first.walls,
            second.startBoxes to second.walls,
        )
    }

    @Test
    fun `all generated starts require every box to be moved`() {
        for (index in 0 until SokobanCampaign.LEVEL_COUNT) {
            val level = SokobanGenerator.generate(index, Random(index * 31 + 7))
            assertTrue(
                "level ${index + 1} starts with a box already on a target",
                level.startBoxes.none { it in level.targets },
            )
        }
    }

    @Test
    fun `generated starts never pre-place a box for random seeds`() {
        repeat(20) { seed ->
            for (index in 0 until SokobanCampaign.LEVEL_COUNT) {
                val level = SokobanGenerator.generate(index, Random(seed * 131 + index))
                assertTrue(
                    "seed $seed level ${index + 1} has a box on a target",
                    level.startBoxes.none { it in level.targets },
                )
            }
        }
    }

    @Test
    fun `generated level snapshot keeps walls targets and reset position`() {
        val level = SokobanGenerator.generate(4, kotlin.random.Random(21))
        val engine = SokobanEngine(level, levelIndex = 4)
        val restored = SokobanEngine.restore(engine.snapshot())
        assertNotNull(restored)
        assertEquals(level.walls, restored!!.level.walls)
        assertEquals(level.targets, restored.level.targets)
        assertEquals(level.startBoxes, restored.level.startBoxes)
        assertEquals(level.startPlayer, restored.level.startPlayer)
    }
}
